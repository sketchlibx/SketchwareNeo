package neo.sketchware.ai;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class AiSkillStore {
    private static final int DEFAULT_MAX_SKILL_CHARS = 7200;
    private static final int PROJECT_MAX_SKILL_CHARS = 11000;

    private AiSkillStore() {}

    public static String getInstructions(Context context, AiManager.Feature feature) {
        if (context == null) return "";
        StringBuilder result = new StringBuilder();
        appendAsset(context, result, "ai_skills/sketchware_core.md", PROJECT_MAX_SKILL_CHARS);
        if (feature == AiManager.Feature.PROJECT) {
            appendAsset(context, result, "ai_skills/project_generation.md", PROJECT_MAX_SKILL_CHARS);
            appendAsset(context, result, "ai_skills/swb_project_generation.md", PROJECT_MAX_SKILL_CHARS);
        } else if (feature == AiManager.Feature.PROJECT_SCREEN) {
            appendAsset(context, result, "ai_skills/project_generation.md", DEFAULT_MAX_SKILL_CHARS);
            appendAsset(context, result, "ai_skills/sketchware_xml_layout.md", DEFAULT_MAX_SKILL_CHARS);
            appendAsset(context, result, "ai_skills/activity_generation.md", DEFAULT_MAX_SKILL_CHARS);
        } else if (feature == AiManager.Feature.LAYOUTS) {
            appendAsset(context, result, "ai_skills/sketchware_xml_layout.md", DEFAULT_MAX_SKILL_CHARS);
        } else if (feature == AiManager.Feature.BLOCKS || feature == AiManager.Feature.LOGIC
                || feature == AiManager.Feature.CUSTOM_BLOCKS || feature == AiManager.Feature.ERROR_FIX
                || feature == AiManager.Feature.GENERAL || feature == AiManager.Feature.CHAT) {
            appendAsset(context, result, "ai_skills/agent_workflow.md", DEFAULT_MAX_SKILL_CHARS);
        }
        int limit = feature == AiManager.Feature.PROJECT ? PROJECT_MAX_SKILL_CHARS : DEFAULT_MAX_SKILL_CHARS;
        String value = result.toString().trim();
        if (value.length() > limit) value = value.substring(0, limit);
        return value;
    }

    /** Compact built-in guidance for the 2K-context on-device model. */
    public static String getLocalInstructions(AiManager.Feature feature) {
        if (feature == null) feature = AiManager.Feature.GENERAL;
        switch (feature) {
            case CHAT:
                return "Sketchware Neo targets native Android Java/XML. Reuse supplied project APIs and IDs; never invent dependencies, permissions or endpoints.";
            case BLOCKS:
                return "Follow the supplied Sketchware block schema and real API documentation. Include real callbacks; do not invent methods or events.";
            case CUSTOM_BLOCKS:
                return "Follow the supplied block type, socket and Java placeholder contract exactly. Return valid JSON only.";
            case LOGIC:
                return "Return Java event-body statements only. Use supplied binding IDs and preserve unrelated existing behavior.";
            case LAYOUTS:
                return "Return complete standard Android XML. Preserve existing IDs/views unless asked; do not invent resources or dependencies.";
            case ERROR_FIX:
                return "Use only supplied project paths and source. Prefer the smallest safe complete fix; never claim an unrun build passed.";
            case PROJECT:
                return "Create a small native Android MVP. Honor auth, storage, backend and offline requirements; never invent credentials or endpoints.";
            case PROJECT_SCREEN:
                return "Generate one native Android screen with standard XML and Java. Reuse declared IDs and project requirements; no undeclared resources.";
            default:
                return "Use native Sketchware Neo Android Java/XML conventions. Preserve existing behavior and do not invent project APIs or dependencies.";
        }
    }

    public static String getFullSwbGenerationReference(Context context) {
        if (context == null) return "";
        StringBuilder result = new StringBuilder();
        appendAsset(context, result, "ai_skills/sketchware_swb_generation.md", 32000);
        return result.toString().trim();
    }

    private static void appendAsset(Context context, StringBuilder target, String path, int maximum) {
        if (target.length() >= maximum) return;
        try (InputStream input = context.getAssets().open(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null && target.length() < maximum) {
                if (target.length() > 0) target.append('\n');
                target.append(line);
            }
        } catch (Exception ignored) {
        }
    }
}
