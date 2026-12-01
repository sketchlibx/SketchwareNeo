package neo.sketchware.ai;

import android.content.Context;

/**
 * Stage 2 of block generation. Generates full block JSON for ONE CHUNK of an already-produced
 * BlockPlanTask plan - never the whole SDK in one call - so large requests stay within provider
 * token limits. The chunk's plan entries are included so names/roles/relationships are already
 * decided; this stage only has to fill in spec/code/type/color/imports for them.
 *
 * The system prompt teaches the real Sketchware event/callback pattern via one actual verified
 * example pulled from this app's own block.json (the Facebook Ads interstitial listener), not
 * just a description - this is the fix for Phase B's wrong "'h' type for events" guess.
 */
public final class MultiBlockGenTask {

    private static final String SYSTEM_PROMPT =
            "Generate complete JSON definitions for ONLY the planned block entries supplied in the request. Return ONLY {\"blocks\":[...]}; no prose/fences. " +
            "Verified listener pattern from this app: wrapper {\"name\":\"InterstitialAdsListener\",\"type\":\"c\",\"spec\":\"%m.FBAdsInterstitial setListener\",\"code\":\"%1$s.setAdListener(new InterstitialAdListener() {\\n%2$s\\n});\"}; " +
            "callback {\"name\":\"IntersOnAdsLoaded\",\"type\":\"c\",\"spec\":\"IntersOnAdsLoaded\",\"code\":\"@Override public void onAdLoaded(Ad ad) {\\n%1$s\\n}\"}. " +
            "For a callback with exposesValue, declare that exact Java local variable before its %1$s substack; the app creates its getter block automatically. " +
            "Roles map to types: init/action/other=regular or the matching value type; listener_wrapper/callback=c. " +
            "Spec: %s/%b/%d inputs, %s.inputOnly text, %m.<kind> typed handle. Reuse the planned objectKind. " +
            "A wrapper spec contains only real inputs (never its substack socket); callback spec is its bare name. " +
            "Code uses numbered %s substitutions for all spec inputs, in order; even boolean/number/typed inputs use %s in Java templates. " +
            "Add one extra trailing numbered %s for each wrapper/callback substack. Never use %b or %d in code. " +
            "Keep a consistent hex color, include required fully-qualified imports, and never reuse any existing block name.";

    private MultiBlockGenTask() {}

    public static void generateChunk(Context context, String planJson, String chunkBlocksJson,
                                     String existingNames, AiResponseCallback callback) {
        generateChunk(context, planJson, chunkBlocksJson, existingNames, null, callback);
    }

    /** A compact one-shot repair hint is used when the model returns incomplete/invalid JSON. */
    public static void generateChunk(Context context, String planJson, String chunkBlocksJson,
                                     String existingNames, String repairHint, AiResponseCallback callback) {
        if (callback == null) return;
        if (chunkBlocksJson == null || chunkBlocksJson.trim().isEmpty()) {
            callback.onFailure("No planned blocks were supplied for generation.");
            return;
        }
        String objectKind = "";
        try {
            org.json.JSONObject plan = new org.json.JSONObject(planJson == null ? "{}" : planJson.trim());
            if (!plan.isNull("objectKind")) objectKind = plan.optString("objectKind", "");
        } catch (Exception ignored) {
            // This context is optional; the exact chunk always contains the required role metadata.
        }
        StringBuilder prompt = new StringBuilder(512 + chunkBlocksJson.length());
        prompt.append("Generate full JSON definitions only for these planned blocks. Do not output prose.\n")
                .append("Object handle type: ").append(objectKind.isEmpty() ? "none" : objectKind).append("\n")
                .append("Required block entries: ").append(chunkBlocksJson);
        if (existingNames != null && !existingNames.trim().isEmpty()) {
            String names = existingNames.trim();
            AiProvider activeProvider = AiManager.getActiveProvider(context);
            int namesLimit = activeProvider != null && activeProvider.isLocal() ? 350 : 1800;
            if (names.length() > namesLimit) names = names.substring(Math.max(0, names.length() - namesLimit));
            prompt.append("\nAlready-used names (never reuse): ").append(names);
        }
        if (repairHint != null && !repairHint.trim().isEmpty()) {
            prompt.append("\nCorrection required: ").append(repairHint.trim())
                    .append(" Return every requested block, all schema fields, and valid JSON only.");
        }
        AiManager.sendPrompt(context, SYSTEM_PROMPT, prompt.toString(), AiManager.Feature.BLOCKS, callback);
    }

}
