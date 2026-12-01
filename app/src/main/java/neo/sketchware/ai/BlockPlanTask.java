package neo.sketchware.ai;

import android.content.Context;

/**
 * Stage 1 of block generation: asks the AI for a compact structural PLAN only (names, roles,
 * relationships, one-line purpose) - no code, no spec, no color. This is deliberately small so
 * it never hits token limits even for a big SDK, and it lets the generation stage below
 * (MultiBlockGenTask) know which blocks belong together (e.g. which callbacks nest inside which
 * listener-wrapper block) before any full block JSON is produced.
 *
 * Plan JSON contract: {"objectKind": "<ShortTypeName>"|null, "blocks": [
 *   {"name":"...", "role":"init|action|listener_wrapper|callback|other",
 *    "purpose":"one line", "category":"...", "parentListener":"<name>"|null,
 *    "exposesValue":{"name":"...","typeName":"String|boolean|...”}|null}
 * ]}
 */
public final class BlockPlanTask {

    private static final String SYSTEM_PROMPT =
            "Plan Sketchware Neo custom palette blocks for the supplied library/SDK/API. Plan structure only; no code or block specs. " +
            "Use only documented APIs. Include required initialization, object handles, actions and every real callback/event; " +
            "create one listener_wrapper per distinct callback group. Never invent methods or events. Limit to 32 essential blocks. " +
            "Return ONLY JSON: {\"objectKind\":string|null,\"blocks\":[{\"name\":string,\"role\":\"init|action|listener_wrapper|callback|other\",\"purpose\":string,\"category\":string,\"parentListener\":string|null,\"exposesValue\":{\"name\":string,\"typeName\":string}|null}]}. " +
            "Names are unique camelCase. objectKind is one shared PascalCase handle type, or null for static APIs. " +
            "Every role MUST be exactly one lowercase value: init, action, listener_wrapper, callback, or other. " +
            "Never return role aliases, plural roles, slashes, hyphenated labels, or a list of roles. " +
            "Each callback must reference its exact listener_wrapper in parentListener; all other roles use null. " +
            "Set exposesValue only when a callback returns a real value; use its Java local-variable name and type. " +
            "Keep purposes to one short sentence and categories consistent across related blocks.";

    private BlockPlanTask() {}

    public static void plan(Context context, String libraryOrTopic, String userPrompt, AiResponseCallback callback) {
        if (callback == null) return;
        if (userPrompt == null || userPrompt.trim().isEmpty()) {
            callback.onFailure("Describe the library, SDK or API blocks to generate first.");
            return;
        }
        StringBuilder prompt = new StringBuilder();
        if (libraryOrTopic != null && !libraryOrTopic.trim().isEmpty()) {
            prompt.append("Library/SDK/API or topic: ").append(libraryOrTopic.trim()).append("\n\n");
        }
        prompt.append(userPrompt);
        AiManager.sendPrompt(context, SYSTEM_PROMPT, prompt.toString(), AiManager.Feature.BLOCKS, callback);
    }
}
