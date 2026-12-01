package neo.sketchware.ai.local;

import android.app.ActivityManager;
import android.content.Context;

import java.io.File;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public final class NativeLlamaEngine {

    public interface TokenCallback {
        void onToken(String token);
        boolean isCancelled();
    }

    private static final NativeLlamaEngine INSTANCE = new NativeLlamaEngine();
    private static volatile boolean nativeAvailable;
    private static volatile String nativeLoadError = "Native inference library is not available in this build.";

    static {
        try {
            System.loadLibrary("sketchware_llama");
            nativeInit();
            nativeAvailable = true;
            nativeLoadError = "";
        } catch (Throwable error) {
            nativeAvailable = false;
            String message = error.getMessage();
            nativeLoadError = message == null || message.trim().isEmpty()
                    ? error.getClass().getSimpleName()
                    : message;
        }
    }

    private final ReentrantReadWriteLock sessionLock = new ReentrantReadWriteLock();
    private volatile long sessionHandle;
    private volatile String loadedPath;
    private volatile int loadedContextSize;
    private volatile int loadedThreads;

    private NativeLlamaEngine() {}

    public static NativeLlamaEngine getInstance() {
        return INSTANCE;
    }

    public static boolean isNativeAvailable() {
        return nativeAvailable;
    }

    public static String getNativeLoadError() {
        return nativeLoadError;
    }

    public void ensureLoaded(Context context, File modelFile, int contextSize, int threads) throws Exception {
        if (!nativeAvailable) throw new IllegalStateException("On-device inference is unavailable: " + nativeLoadError);
        if (context == null || modelFile == null) throw new IllegalArgumentException("Choose an imported GGUF model.");
        File canonical = modelFile.getCanonicalFile();
        File modelDirectory = LocalModelManager.getDirectory(context).getCanonicalFile();
        if (!canonical.isFile() || !canonical.getParentFile().equals(modelDirectory) || !LocalModelManager.isValidGguf(canonical)) {
            throw new IllegalArgumentException("The selected GGUF file is missing or invalid. Import it again from Local Models.");
        }
        int safeContext = Math.max(512, Math.min(4096, contextSize));
        int safeThreads = Math.max(1, Math.min(4, threads <= 0 ? Math.max(1, Runtime.getRuntime().availableProcessors() / 2) : threads));
        sessionLock.writeLock().lock();
        try {
            if (sessionHandle != 0L && canonical.getAbsolutePath().equals(loadedPath)
                    && safeContext == loadedContextSize && safeThreads == loadedThreads) return;
            unloadLocked();
            checkAvailableMemory(context, canonical, safeContext);
            long handle = nativeLoadModel(canonical.getAbsolutePath(), safeContext, safeThreads);
            if (handle == 0L) throw new IllegalStateException("Native model loading failed without an error message.");
            sessionHandle = handle;
            loadedPath = canonical.getAbsolutePath();
            loadedContextSize = safeContext;
            loadedThreads = safeThreads;
        } finally {
            sessionLock.writeLock().unlock();
        }
    }

    public String generate(String systemPrompt, String userPrompt, int maxTokens,
                           double temperature, double topP, TokenCallback callback) throws Exception {
        if (callback == null) throw new IllegalArgumentException("Generation callback is required.");
        sessionLock.readLock().lock();
        try {
            long handle = sessionHandle;
            if (handle == 0L) throw new IllegalStateException("Load an on-device GGUF model before sending a message.");
            return nativeGenerate(handle,
                    systemPrompt == null ? "" : systemPrompt,
                    userPrompt == null ? "" : userPrompt,
                    Math.max(1, Math.min(4096, maxTokens)),
                    (float) Math.max(0.05, Math.min(2.0, temperature)),
                    (float) Math.max(0.05, Math.min(1.0, topP)), callback);
        } finally {
            sessionLock.readLock().unlock();
        }
    }

    public void cancelGeneration() {
        if (!sessionLock.readLock().tryLock()) return;
        try {
            long handle = sessionHandle;
            if (handle != 0L) nativeCancel(handle);
        } finally {
            sessionLock.readLock().unlock();
        }
    }

    public boolean isLoadedModel(File modelFile) {
        if (modelFile == null || loadedPath == null) return false;
        try {
            return modelFile.getCanonicalPath().equals(loadedPath);
        } catch (Exception ignored) {
            return false;
        }
    }

    public void unloadModel() {
        sessionLock.writeLock().lock();
        try {
            unloadLocked();
        } finally {
            sessionLock.writeLock().unlock();
        }
    }

    private void unloadLocked() {
        long oldHandle = sessionHandle;
        if (oldHandle != 0L && nativeAvailable) nativeUnload(oldHandle);
        sessionHandle = 0L;
        loadedPath = null;
        loadedContextSize = 0;
        loadedThreads = 0;
    }

    private static void checkAvailableMemory(Context context, File modelFile, int contextSize) {
        ActivityManager manager = (ActivityManager) context.getApplicationContext().getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return;
        ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(memoryInfo);
        long available = memoryInfo.availMem;
        long contextReserve = Math.max(192L * 1024L * 1024L,
                (long) contextSize * 192L * 1024L);
        long runtimeReserve = 192L * 1024L * 1024L;
        long estimated;
        try {
            estimated = Math.addExact(modelFile.length(), Math.addExact(contextReserve, runtimeReserve));
        } catch (ArithmeticException overflow) {
            throw new IllegalStateException("The selected GGUF model is too large for this device.");
        }
        long safetyBudget = (long) (available * 0.82d);
        if (available < 512L * 1024L * 1024L || estimated > safetyBudget) {
            long requiredMb = (estimated + (1024L * 1024L) - 1L) / (1024L * 1024L);
            long availableMb = available / (1024L * 1024L);
            throw new IllegalStateException("This GGUF model may exceed available memory. Estimated budget: "
                    + requiredMb + " MB; currently available: " + availableMb
                    + " MB. Close other apps or choose a smaller quantized model.");
        }
    }

    private static native void nativeInit();
    private static native long nativeLoadModel(String modelPath, int contextSize, int threads);
    private static native String nativeGenerate(long handle, String systemPrompt, String userPrompt,
                                                int maxTokens, float temperature, float topP,
                                                TokenCallback callback);
    private static native void nativeCancel(long handle);
    private static native void nativeUnload(long handle);
}
