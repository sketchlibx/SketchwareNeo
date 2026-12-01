package neo.sketchware.ai.api;

import android.content.Context;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;

import neo.sketchware.ai.AiManager;
import neo.sketchware.ai.AiModelConfig;
import neo.sketchware.ai.AiResponseCallback;
import neo.sketchware.ai.AiProvider;
import neo.sketchware.ai.AiProviderRegistry;

/** Bridges the project generator to the single encrypted agent configuration used by Sketchware Neo. */
public final class NeoAiClient implements AiClient {
    private static final long REQUEST_TIMEOUT_SECONDS = 360L;
    private final Context context;
    private final AiModelConfig config;
    private final AtomicInteger requestCount = new AtomicInteger();

    public NeoAiClient(Context context, AiModelConfig config) {
        Context app = context == null ? null : context.getApplicationContext();
        this.context = app == null ? context : app;
        this.config = config;
    }

    @Override public List<String> fetchModels() throws AiException {
        ArrayList<String> models = new ArrayList<>();
        if (config != null && !TextUtils.isEmpty(config.modelName)) models.add(config.modelName);
        return models;
    }

    @Override public String complete(String systemPrompt, List<AiMessage> messages) throws AiException {
        if (context == null || config == null) throw new AiException("No Sketchware Neo AI agent is selected.");
        if (!config.enableChat) throw new AiException("Chat is disabled for this AI agent. Enable it in AI Agent settings.");
        StringBuilder prompt = new StringBuilder();
        if (messages != null) {
            for (AiMessage message : messages) {
                if (message == null || TextUtils.isEmpty(message.getContent())) continue;
                prompt.append(message.getRole() == AiMessage.Role.ASSISTANT ? "Assistant:\n" : "User:\n")
                        .append(message.getContent()).append("\n\n");
            }
        }
        if (prompt.length() == 0) throw new AiException("The project request is empty.");

        AiModelConfig requestConfig = createRequestConfig();
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<String> response = new AtomicReference<>();
        AtomicReference<String> failure = new AtomicReference<>();
        AiManager.sendPrompt(context, requestConfig, systemPrompt, prompt.toString().trim(), AiManager.Feature.PROJECT,
                new AiResponseCallback() {
                    @Override public void onSuccess(String value) {
                        response.set(value);
                        completed.countDown();
                    }
                    @Override public void onFailure(String message) {
                        failure.set(message);
                        completed.countDown();
                    }
                    @Override public void onCancelled(String requestId) {
                        failure.set("The AI request was cancelled.");
                        completed.countDown();
                    }
                });
        try {
            if (!completed.await(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                AiManager.cancelActive(context, requestConfig);
                throw new AiException("The AI request timed out after six minutes.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            AiManager.cancelActive(context, requestConfig);
            throw new AiException("The AI request was interrupted.", e);
        }
        if (!TextUtils.isEmpty(failure.get())) throw new AiException(failure.get());
        if (TextUtils.isEmpty(response.get())) throw new AiException("The AI agent returned an empty response.");
        return response.get();
    }

    private AiModelConfig createRequestConfig() {
        AiModelConfig copy = new AiModelConfig();
        copy.id = config.id;
        copy.providerId = config.providerId;
        copy.displayName = config.displayName;
        copy.apiKey = config.apiKey;
        copy.modelName = config.modelName;
        copy.customEndpoint = config.customEndpoint;
        copy.isActive = config.isActive;
        copy.temperature = config.temperature;
        copy.threads = config.threads;
        copy.maxTokens = config.maxTokens;
        copy.topP = config.topP;
        copy.enableChat = config.enableChat;
        copy.enableBlocks = config.enableBlocks;
        copy.enableLogic = config.enableLogic;
        copy.enableLayouts = config.enableLayouts;
        copy.enableCustomBlocks = config.enableCustomBlocks;
        copy.enableErrorFix = config.enableErrorFix;
        copy.systemPrompt = config.systemPrompt;

        AiProvider provider = AiProviderRegistry.get(config.providerId);
        android.net.Uri endpointUri = android.net.Uri.parse(config.customEndpoint == null ? "" : config.customEndpoint);
        String host = endpointUri.getHost();
        host = host == null ? "" : host.toLowerCase(java.util.Locale.ROOT);
        boolean localEndpoint = "localhost".equals(host) || "127.0.0.1".equals(host)
                || "10.0.2.2".equals(host) || host.matches("10(?:\\.\\d{1,3}){3}")
                || host.matches("192\\.168(?:\\.\\d{1,3}){2}")
                || host.matches("172\\.(?:1[6-9]|2[0-9]|3[01])(?:\\.\\d{1,3}){2}");
        boolean local = (provider != null && (provider.isLocal() || provider.requiresLocalModelSelection()))
                || localEndpoint;
        if (!local) {
            int attempt = requestCount.getAndIncrement();
            int base = Math.min(32768, Math.max(16384, config.maxTokens));
            int requested = attempt == 0 ? base
                    : attempt == 1 ? Math.max(24576, base) : 32768;
            copy.maxTokens = Math.min(32768, requested);
        } else {
            requestCount.incrementAndGet();
        }
        return copy;
    }
}
