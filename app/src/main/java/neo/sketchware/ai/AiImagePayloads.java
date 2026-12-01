package neo.sketchware.ai;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/** Builds provider-specific message content for text plus attached images. */
public final class AiImagePayloads {
    private AiImagePayloads() {}

    private static boolean isEmpty(List<AiImageAttachment> images) {
        return images == null || images.isEmpty();
    }

    /** OpenAI Chat Completions and compatible endpoints: a plain string without images, a content array with them. */
    public static Object chatCompletionContent(String text, List<AiImageAttachment> images) throws JSONException {
        String safeText = text == null ? "" : text;
        if (isEmpty(images)) return safeText;
        JSONArray content = new JSONArray();
        content.put(new JSONObject().put("type", "text").put("text", safeText));
        for (AiImageAttachment image : images) {
            content.put(new JSONObject()
                    .put("type", "image_url")
                    .put("image_url", new JSONObject().put("url", image.toDataUrl())));
        }
        return content;
    }

    /** OpenAI Responses API input. */
    public static Object responsesInput(String text, List<AiImageAttachment> images) throws JSONException {
        String safeText = text == null ? "" : text;
        if (isEmpty(images)) return safeText;
        JSONArray content = new JSONArray();
        content.put(new JSONObject().put("type", "input_text").put("text", safeText));
        for (AiImageAttachment image : images) {
            content.put(new JSONObject().put("type", "input_image").put("image_url", image.toDataUrl()));
        }
        return new JSONArray().put(new JSONObject().put("role", "user").put("content", content));
    }

    /** Anthropic Messages API: images first, then the text block. */
    public static Object claudeContent(String text, List<AiImageAttachment> images) throws JSONException {
        String safeText = text == null ? "" : text;
        if (isEmpty(images)) return safeText;
        JSONArray content = new JSONArray();
        for (AiImageAttachment image : images) {
            content.put(new JSONObject()
                    .put("type", "image")
                    .put("source", new JSONObject()
                            .put("type", "base64")
                            .put("media_type", image.mimeType)
                            .put("data", image.base64Data)));
        }
        content.put(new JSONObject().put("type", "text").put("text", safeText));
        return content;
    }

    /** Gemini generateContent: appends inlineData parts after the text part. */
    public static void appendGeminiParts(JSONArray parts, List<AiImageAttachment> images) throws JSONException {
        if (isEmpty(images)) return;
        for (AiImageAttachment image : images) {
            parts.put(new JSONObject().put("inlineData", new JSONObject()
                    .put("mimeType", image.mimeType)
                    .put("data", image.base64Data)));
        }
    }
}
