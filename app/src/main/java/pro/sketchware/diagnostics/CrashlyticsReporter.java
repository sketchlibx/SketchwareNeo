package pro.sketchware.diagnostics;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import com.google.firebase.crashlytics.FirebaseCrashlytics;

public final class CrashlyticsReporter {
    private static final String TAG = "CrashlyticsReporter";

    private CrashlyticsReporter() {
    }

    public static void record(Context context, Throwable error, String component, String projectId) {
        if (error == null || isLegacyAaptCachePermissionFailure(error)) return;
        try {
            FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
            if (component != null) crashlytics.setCustomKey("failure_component", component);
            if (projectId != null) crashlytics.setCustomKey("project_id", projectId);
            if (context != null) crashlytics.setCustomKey("device_api", Build.VERSION.SDK_INT);
            crashlytics.recordException(error);
        } catch (Throwable reportingError) {
            Log.w(TAG, "Could not send a non-fatal error to Crashlytics", reportingError);
        }
    }
    private static boolean isLegacyAaptCachePermissionFailure(Throwable error) {
        StringBuilder messages = new StringBuilder();
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current.getMessage() != null) messages.append(current.getMessage()).append('\n');
        }
        String text = messages.toString().toLowerCase(java.util.Locale.ROOT);
        return text.contains("aapt2.selected.new")
                && text.contains("permission denied")
                && (text.contains("/cache/") || text.contains("\\cache\\"));
    }

}
