package neo.sketchware.ai;

import neo.sketchware.diagnostics.CrashDiagnostics;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.ForegroundInfo;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import pro.sketchware.R;

/**
 * Executes a persistent Planner -> Builder -> Reviewer task outside the UI lifecycle.
 * The worker records only concise stage summaries and final deliverables, not private chain-of-thought.
 */
public class AgentRunWorker extends Worker {
    private static final long CLOUD_REQUEST_TIMEOUT_SECONDS = 180L;
    private static final long LOCAL_REQUEST_TIMEOUT_SECONDS = 480L;
    private static final String NOTIFICATION_CHANNEL_ID = "neo_ai_agent_runs";
    private static final String RESULT_NOTIFICATION_CHANNEL_ID = "neo_ai_agent_results";
    private final Context appContext;
    private volatile AiModelConfig activeRequestConfig;
    private volatile String activeRequestId;
    private volatile AgentRun activeRun;

    public AgentRunWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
        appContext = context.getApplicationContext();
    }

    @NonNull
    @Override
    public Result doWork() {
        String runId = getInputData().getString("run_id");
        if (TextUtils.isEmpty(runId)) return Result.failure();
        AgentRun run = AgentRunStore.get(appContext, runId);
        activeRun = run;
        if (run == null) return Result.failure();
        if (AgentRun.COMPLETED.equals(run.status)) return Result.success();
        if (isStopped() || AgentRun.CANCELLED.equals(run.status)) return Result.failure();

        // WorkManager may restart a worker after process death. Keep durable stage outputs and
        // resume from the last persisted stage instead of unnecessarily repeating successful calls.
        run.status = AgentRun.RUNNING;
        run.progress = Math.max(1, run.progress);
        run.errorMessage = "";
        run.record("Preparing", "Loading saved task and agent configuration.");
        persist(run);

        try {
            if (TextUtils.isEmpty(run.prompt) || run.prompt.trim().isEmpty()) {
                return fail(run, "The task description is empty. Open the workspace and submit a task.");
            }
            if (run.prompt.length() > 24000) {
                return fail(run, "The task is too long. Keep the prompt under 24,000 characters.");
            }

            List<AiModelConfig> configs = AiManager.getConfigs(appContext);
            AiModelConfig fallback = AiManager.getActiveConfig(appContext);
            if (fallback == null && configs != null && !configs.isEmpty()) fallback = configs.get(0);
            AiModelConfig planner = findAgent(configs, run.plannerAgentId, fallback);
            AiModelConfig builder = findAgent(configs, run.builderAgentId, planner != null ? planner : fallback);
            AiModelConfig reviewer = findAgent(configs, run.reviewerAgentId, builder != null ? builder : fallback);
            if (planner == null || AiProviderRegistry.get(planner.providerId) == null) {
                return fail(run, "No valid AI agent is configured. Add an agent and test its connection first.");
            }
            if (builder == null || AiProviderRegistry.get(builder.providerId) == null) builder = planner;
            if (reviewer == null || AiProviderRegistry.get(reviewer.providerId) == null) reviewer = builder;

            boolean onDeviceWorkflow = isOnDevice(planner) || isOnDevice(builder) || isOnDevice(reviewer);
            if (onDeviceWorkflow && !run.multiAgent) {
                AiModelConfig localAgent = isOnDevice(builder) ? builder : isOnDevice(planner) ? planner : reviewer;
                run.record("Working", localAgent.displayName + " is handling the original request on-device.");
                run.progress = Math.max(run.progress, 12);
                persist(run);
                String answer = request(localAgent,
                        "You are a precise Sketchware Neo Android Java/XML implementation agent. Follow the ORIGINAL USER TASK exactly. " +
                                "Preserve the exact product category and purpose named by the user; do not turn an earning app into an accounting app, or substitute any unrelated template. " +
                                "Do not return generic Android Studio setup instructions, an Empty Activity checklist, or a project type the user did not request. Return concrete native Java/XML implementation details and clearly distinguish generated guidance from files actually changed. " +
                                "Never claim a build or test passed unless it was actually run.",
                        taskEnvelope(localAgent, run.prompt,
                                "Implement the original request directly. Keep the response compact and focused on files, code, and verification limits."));
                if (answer == null) return stoppedOrFailed(run, "The on-device agent did not return a response.");
                run.finalOutput = "Response ready — no project files have been changed yet.\n\n" + answer;
                run.progress = 100;
                run.status = AgentRun.COMPLETED;
                run.record("Response ready", "The on-device agent returned a response. No project files were created or modified. Use Build project from run to generate and validate project files.");
                persist(run);
                return Result.success();
            }

            if (!run.multiAgent) {
                run.record("Working", "" + planner.displayName + " is handling the task.");
                run.progress = 12;
                persist(run);
                String answer = request(planner,
                        "You are an experienced Sketchware Neo project agent. Produce a useful, actionable deliverable. " +
                                "Treat the original user task as the source of truth; preserve its product domain, and never substitute an unrelated app, generic template, login or account flow. " +
                                "For app-creation requests, describe the actual requested app's screens, user actions, data model and concrete Java/XML logic instead of generic Android Studio setup steps. " +
                                "State assumptions and verification limits explicitly. Do not reveal private chain-of-thought; summarize decisions only.",
                        taskEnvelope(planner, run.prompt, "Handle the task directly. Organize the response with a concise summary, concrete steps, and relevant code or project artifacts."));
                if (answer == null) return stoppedOrFailed(run, "The agent did not return a response.");
                run.finalOutput = "Response ready — no project files have been changed yet.\n\n" + answer;
                run.progress = 100;
                run.status = AgentRun.COMPLETED;
                run.record("Response ready", "The single agent returned a response. No project files were created or modified. Use Build project from run to generate and validate project files.");
                persist(run);
                return Result.success();
            }

            String plan = run.planOutput == null ? "" : run.planOutput.trim();
            if (plan.isEmpty()) {
                run.record("Plan", planner.displayName + " is preparing the implementation plan.");
                run.progress = Math.max(run.progress, 10);
                persist(run);
                plan = request(planner,
                        "You are the Planner agent in a Sketchware Neo software-building team. " +
                                "The original user task is authoritative. Preserve its exact app category and requested features; do not substitute accounting, login, account or any unrelated template for the requested product. " +
                                "Return a compact implementation plan with: goal, constraints, ordered milestones, files/systems likely involved, validation checklist, and unresolved assumptions. " +
                                "Do not pretend to inspect files that were not supplied. Do not reveal private chain-of-thought; provide concise conclusions only.",
                        taskEnvelope(planner, run.prompt, "Produce the plan only. Keep the plan compact and treat the user request as authoritative."));
                if (plan == null) return stoppedOrFailed(run, "Planner did not return a response.");
                run.planOutput = plan;
                run.progress = Math.max(run.progress, 35);
                run.record("Plan ready", "Planner returned a task plan.");
                persist(run);
            } else {
                run.progress = Math.max(run.progress, 35);
                run.record("Plan restored", "Reusing the saved planner output after a background restart.");
                persist(run);
            }

            if (isStopped()) return cancel(run);
            String draft = run.draftOutput == null ? "" : run.draftOutput.trim();
            if (draft.isEmpty()) {
                run.record("Build", builder.displayName + " is creating the deliverable from the plan.");
                run.progress = Math.max(run.progress, 42);
                persist(run);
                draft = request(builder,
                        "You are the Builder agent in a multi-agent Sketchware Neo workflow. Follow the original user task first and use the planner only as supporting guidance. " +
                                "Do not implement unrelated screens or features. Produce the best complete deliverable you can: concrete implementation/code/specification, integration notes, and test checklist. " +
                                "Keep code in fenced blocks where useful. Call out anything that genuinely requires unavailable tools. " +
                                "Do not reveal private chain-of-thought; show results and brief rationale only.",
                        taskEnvelope(builder, run.prompt, "Planner summary:\n" + compactForEnvelope(plan, 900) + "\n\nImplement the original request. Do not add features the user did not request."));
                if (draft == null) return stoppedOrFailed(run, "Builder did not return a response.");
                run.draftOutput = draft;
                run.progress = Math.max(run.progress, 72);
                run.record("Draft ready", "Builder returned a draft deliverable.");
                persist(run);
            } else {
                run.progress = Math.max(run.progress, 72);
                run.record("Draft restored", "Reusing the saved builder output after a background restart.");
                persist(run);
            }

            if (isStopped()) return cancel(run);
            String review = run.reviewOutput == null ? "" : run.reviewOutput.trim();
            if (review.isEmpty()) {
                run.record("Review", reviewer.displayName + " is checking the draft for gaps and contradictions.");
                run.progress = Math.max(run.progress, 78);
                persist(run);
                review = request(reviewer,
                        "You are the Reviewer agent for a software task in Sketchware Neo. Verify the draft against the original user request first, then the planner brief. " +
                                "Reject and correct any draft that changes the requested app type or invents login/accounts. Look for missing requirements, likely build/runtime risks, unsafe assumptions, broken APIs, and unsupported claims. " +
                                "Return a short list of concrete defects and exact corrections instead of rewriting the deliverable, and no hidden chain-of-thought. If something cannot be verified, label it clearly.",
                        taskEnvelope(reviewer, run.prompt, "Planner summary:\n" + compactForEnvelope(plan, 450) + "\n\nBuilder draft summary:\n" + compactForEnvelope(draft, isOnDevice(reviewer) ? 850 : 7000) +
                                "\n\nReview against the original request. List only concrete problems and the exact corrections needed, as short bullet points. Do not rewrite the full deliverable and do not change the app type."));
                if (review == null) return stoppedOrFailed(run, "Reviewer did not return a response.");
                run.reviewOutput = review;
                persist(run);
            } else {
                run.record("Review restored", "Reusing the saved reviewer output after a background restart.");
                persist(run);
            }
            run.finalOutput = draft + "\n\n---\n\n## Reviewer notes\n\n" + review;
            run.progress = 100;
            run.status = AgentRun.COMPLETED;
            run.record("Completed", "Planner, Builder and Reviewer stages completed.");
            persist(run);
            return Result.success();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return cancel(run);
        } catch (Exception e) {
            CrashDiagnostics.record("ai_agent_response", e);
            String message = e.getMessage();
            return fail(run, TextUtils.isEmpty(message) ? "Agent workflow failed unexpectedly." : message);
        }
    }

    private AiModelConfig findAgent(List<AiModelConfig> configs, String id, AiModelConfig fallback) {
        if (!TextUtils.isEmpty(id) && configs != null) {
            for (AiModelConfig config : configs) if (config != null && id.equals(config.id)) return config;
        }
        return fallback;
    }

    private boolean isOnDevice(AiModelConfig config) {
        if (config == null) return false;
        AiProvider provider = AiProviderRegistry.get(config.providerId);
        return provider != null && provider.requiresLocalModelSelection();
    }

    private String compactForEnvelope(String value, int maxChars) {
        if (value == null) return "";
        String compact = AiPromptOptimizer.compact(value);
        if (compact.length() <= maxChars) return compact;
        return compact.substring(0, maxChars).trim() + "…";
    }

    private String taskEnvelope(AiModelConfig config, String userTask, String extra) {
        String task = userTask == null ? "" : userTask.trim();
        if (isOnDevice(config)) {
            String envelope = "USER TASK (authoritative):\n" + task +
                    "\n\nWORKFLOW: " + extra +
                    "\nDo not add unrelated features or claim unverified work.";
            if (envelope.length() > 1800) {
                throw new IllegalArgumentException("This task is too large for the selected 2K-context on-device model (" +
                        envelope.length() + " characters). Shorten the task or use a cloud agent. Nothing was truncated.");
            }
            return envelope;
        }

        StringBuilder context = new StringBuilder();
        String runId = getInputData().getString("run_id");
        AgentRun run = TextUtils.isEmpty(runId) ? null : AgentRunStore.get(appContext, runId);
        if (run != null && !TextUtils.isEmpty(run.reusableContext)) {
            context.append("\n\nREUSABLE PROJECT / AGENT CONTEXT:\n").append(run.reusableContext.trim());
        }
        if (run != null && !TextUtils.isEmpty(run.projectContext)) {
            context.append("\n\nCURRENT DESIGN ACTIVITY CONTEXT:\n").append(run.projectContext.trim());
        }
        return "USER TASK (authoritative):\n" + task + context + "\n\nWORKFLOW INSTRUCTIONS:\n" + extra +
                "\n\nEnvironment: Sketchware Neo on Android. Do not claim files were changed, a project was built, or tests passed unless the current workflow actually performed and verified those actions.";
    }

    private String request(AiModelConfig config, String systemPrompt, String userPrompt) throws InterruptedException {
        if (isStopped()) return null;
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> response = new AtomicReference<>();
        AtomicReference<String> failure = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        AtomicBoolean delivered = new AtomicBoolean(false);
        activeRequestConfig = config;
        activeRequestId = null;
        AiManager.sendPrompt(appContext, config, systemPrompt, userPrompt, new AiResponseCallback() {
            @Override public void onStart(String id) {
                requestId.set(id);
                activeRequestId = id;
                if (isStopped()) AiManager.cancelRequest(appContext, config, id);
            }
            @Override public void onSuccess(String value) {
                if (delivered.compareAndSet(false, true)) { response.set(value); latch.countDown(); }
            }
            @Override public void onFailure(String error) {
                if (delivered.compareAndSet(false, true)) { failure.set(error); latch.countDown(); }
            }
            @Override public void onError(String id, String error) { onFailure(error); }
            @Override public void onComplete(String id, String fullText) { onSuccess(fullText); }
            @Override public void onCancelled(String id) {
                if (delivered.compareAndSet(false, true)) {
                    failure.set("The request was cancelled.");
                    latch.countDown();
                }
            }
        });
        long timeoutSeconds = isOnDevice(config) ? LOCAL_REQUEST_TIMEOUT_SECONDS : CLOUD_REQUEST_TIMEOUT_SECONDS;
        long waited = 0L;
        long lastProgressPersist = 0L;
        while (waited < timeoutSeconds && !isStopped()) {
            if (latch.await(5, TimeUnit.SECONDS)) break;
            waited += 5L;
            if (waited - lastProgressPersist >= 10L) {
                AgentRun run = activeRun;
                if (run != null && AgentRun.RUNNING.equals(run.status)) {
                    run.record(run.currentStage, "Still generating · " + (waited / 60L) + "m " + (waited % 60L) + "s");
                    persist(run);
                }
                lastProgressPersist = waited;
            }
        }
        String id = requestId.get();
        if (isStopped()) {
            cancelActiveRequest(config, id);
            activeRequestId = null;
            activeRequestConfig = null;
            return null;
        }
        if (latch.getCount() != 0) {
            cancelActiveRequest(config, id);
            activeRequestId = null;
            activeRequestConfig = null;
            throw new IllegalStateException(config.displayName + " timed out after " + timeoutSeconds +
                    " seconds. The request was cancelled. Try a shorter task or a smaller model/context workload.");
        }
        activeRequestId = null;
        activeRequestConfig = null;
        if (!TextUtils.isEmpty(failure.get())) throw new IllegalStateException(config.displayName + ": " + failure.get());
        String value = response.get();
        if (TextUtils.isEmpty(value) || value.trim().isEmpty()) throw new IllegalStateException(config.displayName + " returned an empty response.");
        return value.trim();
    }

    private void cancelActiveRequest(AiModelConfig config, String requestId) {
        if (!TextUtils.isEmpty(requestId)) AiManager.cancelRequest(appContext, config, requestId);
    }

    @Override
    public void onStopped() {
        AiModelConfig config = activeRequestConfig;
        String requestId = activeRequestId;
        cancelActiveRequest(config, requestId);
        super.onStopped();
    }

    private Result stoppedOrFailed(AgentRun run, String message) {
        if (isStopped()) return cancel(run);
        return fail(run, message);
    }

    private Result cancel(AgentRun run) {
        if (!AgentRun.CANCELLED.equals(run.status)) {
            run.status = AgentRun.CANCELLED;
            run.record("Cancelled", "Task was stopped before all stages finished.");
        }
        persist(run);
        return Result.failure();
    }

    private Result fail(AgentRun run, String message) {
        CrashDiagnostics.log("ai_agent_response", "Agent workflow returned a failure result.");
        run.status = AgentRun.FAILED;
        run.errorMessage = message == null ? "Unknown AI workflow error" : message;
        run.record("Failed", run.errorMessage);
        persist(run);
        return Result.failure();
    }

    private void persist(AgentRun run) {
        try { AgentRunStore.save(appContext, run); }
        catch (RuntimeException e) {
            Log.e("AgentRunWorker", "Could not persist agent run state", e);
        }
        if (isTerminal(run.status)) notifyTerminalResult(appContext, run);
        else publishForeground(run);
    }

    private boolean isTerminal(String status) {
        return AgentRun.COMPLETED.equals(status) || AgentRun.FAILED.equals(status) || AgentRun.CANCELLED.equals(status);
    }

    public static void ensureNotificationChannels(Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        Context appContext = context.getApplicationContext();
        if (appContext == null) appContext = context;
        NotificationManager manager = (NotificationManager) appContext.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
            NotificationChannel progressChannel = new NotificationChannel(NOTIFICATION_CHANNEL_ID,
                    "AI agent progress", NotificationManager.IMPORTANCE_LOW);
            progressChannel.setDescription("Ongoing progress for AI agent tasks running in the background.");
            manager.createNotificationChannel(progressChannel);
        }
        if (manager.getNotificationChannel(RESULT_NOTIFICATION_CHANNEL_ID) == null) {
            NotificationChannel resultChannel = new NotificationChannel(RESULT_NOTIFICATION_CHANNEL_ID,
                    "AI agent results", NotificationManager.IMPORTANCE_DEFAULT);
            resultChannel.setDescription("Completion, failure and stop notifications for AI agent tasks.");
            manager.createNotificationChannel(resultChannel);
        }
    }

    public static void notifyTerminalResult(Context context, AgentRun run) {
        if (context == null || run == null) return;
        Context appContext = context.getApplicationContext();
        if (appContext == null) appContext = context;
        try {
            NotificationManager manager = (NotificationManager) appContext.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return;
            ensureNotificationChannels(appContext);
            int notificationId = resultNotificationId(run);
            Intent openWorkspace = new Intent(appContext, AiAgentSettingsActivity.class);
            PendingIntent contentIntent = PendingIntent.getActivity(appContext, notificationId, openWorkspace,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            boolean completed = AgentRun.COMPLETED.equals(run.status);
            boolean cancelled = AgentRun.CANCELLED.equals(run.status);
            String title = completed ? "AI task completed" : cancelled ? "AI task stopped" : "AI task failed";
            String detail = completed ? "Your agent result is ready." : cancelled ? "The task was stopped." :
                    (TextUtils.isEmpty(run.errorMessage) ? "Open AI Configuration to review your models." : run.errorMessage);
            NotificationCompat.Builder builder = new NotificationCompat.Builder(appContext, RESULT_NOTIFICATION_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_mtrl_ai)
                    .setContentTitle(title)
                    .setContentText(detail)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(detail))
                    .setContentIntent(contentIntent)
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setOngoing(false);
            if (!TextUtils.isEmpty(run.title)) builder.setSubText(run.title);
            manager.notify(notificationId, builder.build());
        } catch (Exception e) {
            Log.w("AgentRunWorker", "Could not post terminal result notification", e);
        }
    }

    private void publishForeground(AgentRun run) {
        if (run == null || isStopped()) return;
        try {
            NotificationManager manager = (NotificationManager) appContext.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return;
            ensureNotificationChannels(appContext);

            int notificationId = notificationId(run);
            Intent openWorkspace = new Intent(appContext, AiAgentSettingsActivity.class);
            PendingIntent contentIntent = PendingIntent.getActivity(appContext, notificationId, openWorkspace,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String title = "Sketchware Neo · AI task running";
            String detail = TextUtils.isEmpty(run.currentStage) ? "Working on your task" : run.currentStage;
            Intent stopIntent = new Intent(appContext, AgentRunActionReceiver.class)
                    .setAction(AgentRunActionReceiver.ACTION_STOP_RUN)
                    .putExtra(AgentRunActionReceiver.EXTRA_RUN_ID, run.id);
            PendingIntent stopPendingIntent = PendingIntent.getBroadcast(appContext, notificationId ^ 0x005A5A5A,
                    stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            NotificationCompat.Builder builder = new NotificationCompat.Builder(appContext, NOTIFICATION_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_mtrl_ai)
                    .setContentTitle(title)
                    .setContentText(detail)
                    .setContentIntent(contentIntent)
                    .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setOnlyAlertOnce(true)
                    .setOngoing(true)
                    .setProgress(100, Math.max(0, Math.min(100, run.progress)), run.progress <= 0)
                    .addAction(new NotificationCompat.Action.Builder(R.drawable.ic_mtrl_stop, "Stop", stopPendingIntent).build());
            if (!TextUtils.isEmpty(run.title)) builder.setSubText(run.title);
            setForegroundAsync(new ForegroundInfo(notificationId, builder.build())).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Log.w("AgentRunWorker", "Could not update foreground notification", e);
        }
    }

    static void cancelRunningNotification(Context context, AgentRun run) {
        if (context == null || run == null) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.cancel(notificationId(run));
    }

    private static int notificationId(AgentRun run) {
        return 0x0A100000 | (run.id == null ? 1 : (run.id.hashCode() & 0x000FFFFF));
    }

    private static int resultNotificationId(AgentRun run) {
        return 0x0B100000 | (run.id == null ? 1 : (run.id.hashCode() & 0x000FFFFF));
    }

}
