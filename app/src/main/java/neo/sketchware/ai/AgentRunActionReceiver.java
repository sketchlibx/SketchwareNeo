package neo.sketchware.ai;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import androidx.work.WorkManager;

public final class AgentRunActionReceiver extends BroadcastReceiver {
    public static final String ACTION_STOP_RUN = "neo.sketchware.ai.action.STOP_RUN";
    public static final String EXTRA_RUN_ID = "run_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null || !ACTION_STOP_RUN.equals(intent.getAction())) return;
        String runId = intent.getStringExtra(EXTRA_RUN_ID);
        if (TextUtils.isEmpty(runId) || !runId.matches("[A-Za-z0-9_-]{1,80}")) return;
        Context appContext = context.getApplicationContext();
        if (appContext == null) appContext = context;
        WorkManager.getInstance(appContext).cancelUniqueWork("neo-ai-agent-run-" + runId);
        AgentRun run = AgentRunStore.get(appContext, runId);
        if (run == null || !(AgentRun.QUEUED.equals(run.status)
                || AgentRun.RUNNING.equals(run.status) || AgentRun.CANCELLING.equals(run.status))) return;
        run.status = AgentRun.CANCELLED;
        run.errorMessage = "";
        run.record("Cancelled", "Stopped from the task notification.");
        try {
            AgentRunStore.save(appContext, run);
        } catch (Exception ignored) {
        }
        AgentRunWorker.cancelRunningNotification(appContext, run);
        AgentRunWorker.notifyTerminalResult(appContext, run);
    }
}
