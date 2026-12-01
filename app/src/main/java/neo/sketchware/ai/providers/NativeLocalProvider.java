package neo.sketchware.ai.providers;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import java.io.File;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicLong;

import neo.sketchware.ai.AiModelConfig;
import neo.sketchware.ai.AiProvider;
import neo.sketchware.ai.AiResponseCallback;
import neo.sketchware.ai.local.LocalModelManager;
import neo.sketchware.ai.local.NativeLlamaEngine;

/** Serial, cancellable, bounded on-device GGUF inference provider. */
public final class NativeLocalProvider implements AiProvider {

    private static final int MAX_QUEUED_REQUESTS = 4;
    private static final AtomicLong NEXT_ID = new AtomicLong();
    private static final ThreadPoolExecutor EXECUTOR = new ThreadPoolExecutor(
            1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(MAX_QUEUED_REQUESTS),
            runnable -> {
                Thread thread = new Thread(runnable, "neo-on-device-inference");
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, RequestState> ACTIVE = new ConcurrentHashMap<>();
    private static final AtomicReference<RequestState> RUNNING = new AtomicReference<>();
    private static final NativeLlamaEngine ENGINE = NativeLlamaEngine.getInstance();

    private static final class RequestState {
        final String id;
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        final AtomicBoolean started = new AtomicBoolean(false);
        final AtomicBoolean terminal = new AtomicBoolean(false);
        final AiResponseCallback callback;
        volatile Future<?> future;

        RequestState(String id, AiResponseCallback callback) {
            this.id = id;
            this.callback = callback;
        }
    }

    @Override public String getProviderId() { return "on_device"; }
    @Override public String getProviderName() { return "On-device GGUF"; }
    @Override public boolean requiresCustomEndpoint() { return false; }
    @Override public boolean requiresApiKey() { return false; }
    @Override public boolean isLocal() { return true; }
    @Override public boolean supportsThreads() { return true; }
    @Override public boolean requiresLocalModelSelection() { return true; }

    @Override
    public void sendRequest(AiModelConfig config, String systemPrompt, String userPrompt, AiResponseCallback callback) {
        dispatch(null, config, systemPrompt, userPrompt, callback);
    }

    @Override
    public void sendRequest(Context context, AiModelConfig config, String systemPrompt,
                            String userPrompt, AiResponseCallback callback) {
        dispatch(context, config, systemPrompt, userPrompt, callback);
    }

    private void dispatch(Context context, AiModelConfig config, String systemPrompt,
                          String userPrompt, AiResponseCallback callback) {
        if (callback == null) return;
        String id = Long.toHexString(System.nanoTime()) + "-" + NEXT_ID.incrementAndGet();
        RequestState state = new RequestState(id, callback);

        if (context == null) {
            postError(callback, state, "Application context is unavailable for on-device inference.");
            return;
        }
        if (!NativeLlamaEngine.isNativeAvailable()) {
            postError(callback, state, "The native GGUF engine is not available for this device ABI: "
                    + NativeLlamaEngine.getNativeLoadError());
            return;
        }
        if (config == null || TextUtils.isEmpty(config.modelName)) {
            postError(callback, state, "Select an imported GGUF model in this On-device GGUF agent.");
            return;
        }
        if (TextUtils.isEmpty(userPrompt)) {
            postError(callback, state, "Enter a message to send.");
            return;
        }

        Context appContext = context.getApplicationContext();
        if (appContext == null) appContext = context;
        ACTIVE.put(state.id, state);
        postStart(callback, state.id);
        final Context requestContext = appContext;
        try {
            state.future = EXECUTOR.submit(() -> runRequest(requestContext, config,
                    systemPrompt, userPrompt, callback, state));
            // If cancellation arrived before submit() returned, honour it after the Future is stored.
            if (state.cancelled.get()) cancelRequest(state.id);
        } catch (RejectedExecutionException error) {
            ACTIVE.remove(state.id, state);
            postError(callback, state, "The on-device request queue is full. Stop a running request or wait for one of the queued requests to finish.");
        }
    }

    private void runRequest(Context context, AiModelConfig config, String systemPrompt,
                            String userPrompt, AiResponseCallback callback, RequestState state) {
        if (state.cancelled.get()) {
            postCancelled(callback, state);
            ACTIVE.remove(state.id, state);
            return;
        }

        state.started.set(true);
        RUNNING.set(state);
        try {
            if (state.cancelled.get()) {
                postCancelled(callback, state);
                return;
            }

            File modelFile = LocalModelManager.findInstalled(context, config.modelName);
            if (modelFile == null) {
                throw new IllegalStateException("The selected GGUF model is no longer installed. Import it again and edit this agent.");
            }
            int threads = config.threads > 0 ? config.threads
                    : Math.max(1, Runtime.getRuntime().availableProcessors() / 2);
            ENGINE.ensureLoaded(context, modelFile, 2048, threads);
            if (state.cancelled.get()) {
                ENGINE.cancelGeneration();
                postCancelled(callback, state);
                return;
            }

            int outputTokenLimit = config.maxTokens > 0 ? Math.min(768, config.maxTokens) : 512;
            String response = ENGINE.generate(systemPrompt, userPrompt,
                    outputTokenLimit,
                    config.temperature, config.topP,
                    new NativeLlamaEngine.TokenCallback() {
                        @Override public void onToken(String token) {
                            if (state.cancelled.get() || token == null || token.isEmpty()) return;
                            MAIN.post(() -> {
                                if (!state.cancelled.get() && !state.terminal.get()) callback.onChunk(state.id, token);
                            });
                        }
                        @Override public boolean isCancelled() { return state.cancelled.get(); }
                    });

            if (state.cancelled.get()) {
                postCancelled(callback, state);
            } else if (TextUtils.isEmpty(response)) {
                postError(callback, state, "The model returned no text. Try a shorter prompt or a GGUF instruct model with a compatible chat template.");
            } else {
                postComplete(callback, state, response);
            }
        } catch (OutOfMemoryError error) {
            if (state.cancelled.get()) postCancelled(callback, state);
            else postError(callback, state, "The device ran out of memory while loading or running this model. Unload it and try a smaller quantized GGUF model with a shorter prompt.");
        } catch (Throwable error) {
            if (state.cancelled.get()) {
                postCancelled(callback, state);
            } else {
                String message = error.getMessage();
                postError(callback, state, TextUtils.isEmpty(message) ? "On-device inference failed." : message);
            }
        } finally {
            ACTIVE.remove(state.id, state);
            RUNNING.compareAndSet(state, null);
        }
    }

    @Override
    public void cancelActive() {
        for (String requestId : ACTIVE.keySet()) cancelRequest(requestId);
    }

    @Override
    public void cancelRequest(String requestId) {
        cancelRequestStatic(requestId);
    }

    private static void cancelRequestStatic(String requestId) {
        if (TextUtils.isEmpty(requestId)) return;
        RequestState state = ACTIVE.get(requestId);
        if (state == null) return;
        state.cancelled.set(true);

        Future<?> future = state.future;
        if (!state.started.get() && future != null && future.cancel(false)) {
            ACTIVE.remove(state.id, state);
            EXECUTOR.purge();
            postCancelledForState(state);
            return;
        }
        if (RUNNING.get() == state) ENGINE.cancelGeneration();
    }

    public static void unloadModelAsync(Runnable onComplete) {
        for (String requestId : ACTIVE.keySet()) cancelRequestStatic(requestId);
        Runnable unload = () -> {
            ENGINE.unloadModel();
            if (onComplete != null) MAIN.post(onComplete);
        };
        try {
            EXECUTOR.execute(unload);
        } catch (RejectedExecutionException error) {
            Thread thread = new Thread(unload, "neo-on-device-unload");
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            thread.start();
        }
    }

    @Override
    public void testConnection(AiModelConfig config, AiResponseCallback callback) {
        if (callback == null) return;
        postError(callback, "on_device_test", "Open AI Configuration to run an on-device model test for this agent.");
    }

    @Override
    public void testConnection(Context context, AiModelConfig config, AiResponseCallback callback) {
        if (callback == null) return;
        sendRequest(context, config, "Connection test. Reply with exactly OK.", "OK", new AiResponseCallback() {
            @Override public void onSuccess(String responseText) { callback.onSuccess("On-device model loaded and generated a response."); }
            @Override public void onFailure(String errorMessage) { callback.onFailure(errorMessage); }
            @Override public void onStart(String requestId) { callback.onStart(requestId); }
            @Override public void onChunk(String requestId, String chunk) { }
            @Override public void onComplete(String requestId, String fullText) { callback.onSuccess("On-device model loaded and generated a response."); }
            @Override public void onError(String requestId, String errorMessage) { callback.onFailure(errorMessage); }
            @Override public void onCancelled(String requestId) { callback.onFailure("Model test was cancelled."); }
        });
    }

    private static void postStart(AiResponseCallback callback, String id) {
        MAIN.post(() -> callback.onStart(id));
    }

    private static void postComplete(AiResponseCallback callback, RequestState state, String response) {
        if (!state.terminal.compareAndSet(false, true)) return;
        MAIN.post(() -> callback.onComplete(state.id, response));
    }

    private static void postError(AiResponseCallback callback, RequestState state, String message) {
        if (!state.terminal.compareAndSet(false, true)) return;
        MAIN.post(() -> callback.onError(state.id, message));
    }

    private static void postCancelled(AiResponseCallback callback, RequestState state) {
        if (!state.terminal.compareAndSet(false, true)) return;
        MAIN.post(() -> callback.onCancelled(state.id));
    }

    private static void postCancelledForState(RequestState state) {
        if (!state.terminal.compareAndSet(false, true)) return;
        MAIN.post(() -> state.callback.onCancelled(state.id));
    }

    private static void postError(AiResponseCallback callback, String id, String message) {
        if (callback == null) return;
        MAIN.post(() -> callback.onError(id, message));
    }
}
