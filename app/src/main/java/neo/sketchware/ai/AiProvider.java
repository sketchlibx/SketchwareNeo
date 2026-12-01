package neo.sketchware.ai;

import android.content.Context;

import java.util.List;

public interface AiProvider {
    String getProviderId();
    String getProviderName();
    boolean requiresCustomEndpoint();
    void sendRequest(AiModelConfig config, String systemPrompt, String userPrompt, AiResponseCallback callback);

    default void sendRequest(Context context, AiModelConfig config, String systemPrompt,
                             String userPrompt, AiResponseCallback callback) {
        sendRequest(config, systemPrompt, userPrompt, callback);
    }

    /** True when this provider can send {@link AiImageAttachment}s to its model. */
    default boolean supportsImages() { return false; }

    default void sendRequest(Context context, AiModelConfig config, String systemPrompt, String userPrompt,
                             List<AiImageAttachment> images, AiResponseCallback callback) {
        if (images == null || images.isEmpty()) {
            sendRequest(context, config, systemPrompt, userPrompt, callback);
        } else {
            callback.onFailure(getProviderName() + " cannot receive images in this app.");
        }
    }

    default boolean supportsTemperature() { return true; }
    default boolean supportsThreads() { return false; }
    default boolean requiresApiKey() { return !isLocal(); }
    default boolean isLocal() { return false; }
    default String getDefaultEndpoint() { return ""; }
    default boolean requiresLocalModelSelection() { return false; }
    default void cancelActive() {}

    /** Cancels one request when the provider supports request-level cancellation. */
    default void cancelRequest(String requestId) { cancelActive(); }

    default void testConnection(Context context, AiModelConfig config, AiResponseCallback callback) {
        testConnection(config, callback);
    }

    /** Provider test uses a real request unless the implementation overrides it. */
    default void testConnection(AiModelConfig config, AiResponseCallback callback) {
        sendRequest(config,
                "Connection test. Reply with exactly OK.",
                "OK",
                new AiResponseCallback() {
                    @Override public void onSuccess(String response) { callback.onSuccess("Connection successful"); }
                    @Override public void onFailure(String errorMessage) { callback.onFailure(errorMessage); }
                });
    }
}
