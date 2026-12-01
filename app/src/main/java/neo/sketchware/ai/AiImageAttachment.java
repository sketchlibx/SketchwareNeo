package neo.sketchware.ai;

/** One image prepared for a vision-capable model request (already downscaled and base64 encoded). */
public final class AiImageAttachment {
    public final String name;
    public final String mimeType;
    public final String base64Data;

    public AiImageAttachment(String name, String mimeType, String base64Data) {
        this.name = name;
        this.mimeType = mimeType;
        this.base64Data = base64Data;
    }

    public String toDataUrl() {
        return "data:" + mimeType + ";base64," + base64Data;
    }
}
