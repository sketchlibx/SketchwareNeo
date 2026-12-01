package neo.sketchware.ai;

import android.content.Context;
import android.text.TextUtils;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Builds a compact event-generation request and rejects structurally broken Java before conversion. */
public final class LogicGenTask {
    private static final String SYSTEM_PROMPT =
            "Generate the complete Java body for one Sketchware Neo event. Return Java statements only: no fences, imports, " +
            "class/method wrapper or setContentView. Use only supplied binding.<id> views. Preserve unrelated existing behavior. " +
            "Do not invent IDs, dependencies, permissions or credentials. " +
            "Write plain statements that convert to blocks: always use braces for if/else/else if, no lambdas, " +
            "use SketchwareUtil.showMessage(getApplicationContext(), text) for toasts and an explicit Intent with setClass for navigation.";

    private static final Pattern BINDING_REFERENCE = Pattern.compile("\\bbinding\\.([A-Za-z_][A-Za-z0-9_]*)");

    private LogicGenTask() {}

    public static void generate(Context context, String activityName, String eventName, String viewContext,
                                String existingCode, String userPrompt, AiResponseCallback callback) {
        if (callback == null) return;
        if (TextUtils.isEmpty(userPrompt) || userPrompt.trim().isEmpty()) {
            callback.onFailure("Describe what this event should do first.");
            return;
        }

        StringBuilder request = new StringBuilder(1024);
        request.append("Activity: ").append(safeLabel(activityName)).append('\n')
                .append("Event: ").append(safeLabel(eventName)).append("\n\n");
        if (!TextUtils.isEmpty(viewContext)) {
            request.append("Views available in the current layout (id: type). Use ONLY these IDs as binding.<id>:\n")
                    .append(viewContext.trim()).append("\n\n");
        } else {
            request.append("No current layout view IDs were found. Do not reference binding IDs unless the request explicitly asks to create/use a view.\n\n");
        }
        if (!TextUtils.isEmpty(existingCode) && !existingCode.trim().isEmpty()) {
            request.append("Current event body (update it, do not discard unrelated behavior):\n")
                    .append(existingCode.trim()).append("\n\n");
        } else {
            request.append("The event currently has no logic. Write it from scratch.\n\n");
        }
        request.append("User's requested change (highest priority):\n").append(userPrompt.trim());

        send(context, request.toString(), parseViewIds(viewContext), true, callback);
    }

    private static void send(Context context, String request, Set<String> allowedIds, boolean allowRetry,
                             AiResponseCallback callback) {
        AiManager.sendPrompt(context, SYSTEM_PROMPT, request, AiManager.Feature.LOGIC, new AiResponseCallback() {
            @Override public void onSuccess(String responseText) {
                String code = stripCodeFences(responseText);
                String issue = JavaSnippetValidator.validate(code);
                if (issue == null) issue = findUnknownViewIds(code, allowedIds);
                if (issue != null) {
                    if (allowRetry) {
                        send(context, request + "\n\nThe previous answer was rejected: " + issue +
                                " Return corrected Java statements only.", allowedIds, false, callback);
                    } else {
                        callback.onFailure("Generated event code was rejected: " + issue + " Please retry with a more specific request.");
                    }
                    return;
                }
                callback.onSuccess(code);
            }

            @Override public void onFailure(String errorMessage) {
                callback.onFailure(errorMessage);
            }
        });
    }

    private static Set<String> parseViewIds(String viewContext) {
        Set<String> ids = new LinkedHashSet<>();
        if (viewContext == null) return ids;
        for (String line : viewContext.split("\n")) {
            int colon = line.indexOf(':');
            if (colon > 0) ids.add(line.substring(0, colon).trim());
        }
        return ids;
    }

    private static String findUnknownViewIds(String code, Set<String> allowedIds) {
        Matcher matcher = BINDING_REFERENCE.matcher(code);
        Set<String> unknown = new LinkedHashSet<>();
        while (matcher.find()) {
            String id = matcher.group(1);
            if (!allowedIds.contains(id) && !"getRoot".equals(id) && !"root".equals(id)) unknown.add(id);
        }
        if (unknown.isEmpty()) return null;
        return "It referenced view IDs that do not exist in this layout: " + TextUtils.join(", ", unknown) +
                ". Available IDs: " + (allowedIds.isEmpty() ? "none" : TextUtils.join(", ", allowedIds)) + ".";
    }

    private static String safeLabel(String value) {
        return value == null || value.trim().isEmpty() ? "unknown" : value.trim().replace('\n', ' ').replace('\r', ' ');
    }

    private static String stripCodeFences(String text) {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline != -1) trimmed = trimmed.substring(firstNewline + 1);
            if (trimmed.endsWith("```")) trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }
}
