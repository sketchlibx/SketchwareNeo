package neo.sketchware.diagnostics;

import com.google.firebase.crashlytics.FirebaseCrashlytics;

/** Small diagnostic bridge for beta-only workflow failures. Never pass user prompts or secrets. */
public final class CrashDiagnostics {
    private CrashDiagnostics() { }

    public static void record(String stage, Throwable error) {
        try {
            FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
            crashlytics.setCustomKey("neo_workflow_stage", safeStage(stage));
            if (error != null) {
                // Keep the original stack frames but discard the exception message/cause,
                // which may contain a provider response or user-authored content.
                RuntimeException diagnostic = new RuntimeException(
                        safeStage(stage) + " failed (" + error.getClass().getSimpleName() + ")");
                diagnostic.setStackTrace(error.getStackTrace());
                crashlytics.recordException(diagnostic);
            }
        } catch (RuntimeException ignored) {
            // Crashlytics may be unavailable before Firebase initialization.
        }
    }

    public static void log(String stage, String message) {
        try {
            FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
            crashlytics.setCustomKey("neo_workflow_stage", safeStage(stage));
            if (message != null && !message.isEmpty()) crashlytics.log(message);
        } catch (RuntimeException ignored) {
            // Diagnostics must never interrupt the primary build or AI workflow.
        }
    }

    private static String safeStage(String stage) {
        if (stage == null || stage.trim().isEmpty()) return "unknown";
        String value = stage.trim().replaceAll("[^A-Za-z0-9_.-]", "_");
        return value.length() > 64 ? value.substring(0, 64) : value;
    }
}
