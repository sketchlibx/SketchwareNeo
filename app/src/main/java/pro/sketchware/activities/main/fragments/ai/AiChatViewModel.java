package pro.sketchware.activities.main.fragments.ai;

import android.app.ActivityManager;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.FileInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import neo.sketchware.ai.AiTaskRunner;
import neo.sketchware.ai.AiManager;
import neo.sketchware.ai.AiModelConfig;
import pro.sketchware.R;
import pro.sketchware.activities.main.activities.MainActivity;
import neo.sketchware.ai.api.NeoAiClient;
import neo.sketchware.ai.generator.AiProjectBackup;
import neo.sketchware.ai.generator.AiProjectGenerator;
import neo.sketchware.ai.generator.AiSpecException;
import neo.sketchware.ai.generator.GeneratedFile;

/** Chat state and project generation survive tab/view recreation; chats are persisted privately. */
public class AiChatViewModel extends AndroidViewModel {
    private static final String SESSION_FILE = "ai_chat_sessions.json";
    private static final String PREFS = "ai_chat_preferences";
    public static final String KEY_NOTIFY_BACKGROUND = "notify_when_response_or_error";
    private static final String CHANNEL_ID = "ai_project_responses";
    private static final int MAX_SESSIONS = 30;
    private static final long MAX_SESSION_FILE_BYTES = 16L * 1024L * 1024L;
    private static final ExecutorService STORAGE = Executors.newSingleThreadExecutor();
    private static final Gson GSON = new Gson();
    private static final Type CHAT_ITEM_LIST = new TypeToken<ArrayList<ChatItem>>() {}.getType();
    private static final Type SESSION_LIST = new TypeToken<ArrayList<ChatSession>>() {}.getType();

    private final AiTaskRunner taskRunner = new AiTaskRunner();
    private final List<ChatItem> items = new ArrayList<>();
    private final List<ChatSession> sessions = new ArrayList<>();
    private final MutableLiveData<List<ChatItem>> itemsData = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<AttachedProject> attachedProject = new MutableLiveData<>();
    private final MutableLiveData<String> changedProject = new MutableLiveData<>();
    private String currentSessionId = UUID.randomUUID().toString();
    private long nextId;

    public AiChatViewModel(@NonNull Application application) {
        super(application);
        loadSessions();
        String savedId = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("current_session", null);
        ChatSession current = findSession(savedId);
        if (current != null) {
            restoreSession(current);
            // ViewModel observers are attached after construction. Publish the restored
            // transcript now so returning to the AI tab immediately shows the saved chat.
            itemsData.setValue(new ArrayList<>(items));
        } else {
            application.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("current_session", currentSessionId).apply();
        }
    }

    @NonNull public LiveData<List<ChatItem>> getItems() { return itemsData; }
    @NonNull public LiveData<Boolean> isBusy() { return busy; }
    @NonNull public LiveData<AttachedProject> getAttachedProject() { return attachedProject; }
    @NonNull public LiveData<String> getChangedProject() { return changedProject; }

    public void attach(@Nullable AttachedProject project) {
        attachedProject.setValue(project);
        saveCurrentSession();
    }

    /** Saves the current transcript before creating a blank session. */
    public void newChat() {
        if (isWorking()) return;
        saveCurrentSession();
        items.clear();
        attachedProject.setValue(null);
        currentSessionId = UUID.randomUUID().toString();
        getApplication().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("current_session", currentSessionId).apply();
        publish();
    }

    public List<ChatSession> getHistorySessions() {
        ArrayList<ChatSession> result = new ArrayList<>(sessions);
        result.sort((a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        return result;
    }

    public void loadSession(@NonNull String id) {
        if (isWorking()) return;
        ChatSession session = findSession(id);
        if (session == null) return;
        restoreSession(session);
        getApplication().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("current_session", currentSessionId).apply();
        itemsData.setValue(new ArrayList<>(items));
        attachedProject.setValue(session.attachedProjectId == null ? null
                : new AttachedProject(session.attachedProjectId, session.attachedProjectName == null ? "Project" : session.attachedProjectName));
    }

    public void send(@NonNull String prompt, @NonNull AiModelConfig configuration) {
        if (isWorking()) return;
        busy.setValue(true);
        AttachedProject target = attachedProject.getValue();
        add(ChatItem.user(nextId++, prompt, target == null ? null : target.name()));
        long progressId = nextId++;
        String modelName = configuration.displayName == null || configuration.displayName.trim().isEmpty()
                ? configuration.modelName : configuration.displayName + " · " + configuration.modelName;
        AiProjectGenerator.Stage firstStage = target == null
                ? AiProjectGenerator.stageForPrompt(prompt, false) : AiProjectGenerator.Stage.READING;
        add(ChatItem.progress(progressId, firstStage, modelName));

        Application application = getApplication();
        taskRunner.run(mainThread -> {
                    AiProjectGenerator generator = new AiProjectGenerator(application, new NeoAiClient(application, configuration));
                    AiProjectGenerator.ProgressListener listener = stage -> mainThread.post(() ->
                            replace(progressId, ChatItem.progress(progressId, stage, modelName)));
                    return target == null ? generator.generate(prompt, listener) : generator.edit(target.sc_id(), prompt, listener);
                },
                new AiTaskRunner.Callback<>() {
                    @Override public void onSuccess(AiProjectGenerator.Result result) {
                        if (result.isReply()) {
                            replace(progressId, ChatItem.info(progressId, result.getReply()));
                            busy.setValue(false);
                            notifyBackground("AI response ready", "Your AI agent has finished responding.");
                            return;
                        }
                        completeGeneration(progressId, result);
                        changedProject.setValue(result.getScId());
                        if (!result.isUpdate()) attachedProject.setValue(new AttachedProject(result.getScId(), result.getSpec().appName));
                        notifyBackground(result.isUpdate() ? "Project update ready" : "New project created",
                                result.isUpdate() ? "Your AI project update is ready." : "Your AI-generated project is ready.");
                    }
                    @Override public void onError(@NonNull Exception e) {
                        String message = e instanceof AiSpecException
                                ? application.getString(R.string.ai_error_unusable_answer, e.getMessage())
                                : String.valueOf(e.getMessage());
                        replace(progressId, ChatItem.error(progressId, message, prompt));
                        busy.setValue(false);
                        notifyBackground("AI response failed", message);
                    }
                });
    }

    public void undo(@NonNull String sc_id, @NonNull String projectName) {
        if (isWorking()) return;
        busy.setValue(true);
        Application application = getApplication();
        taskRunner.run(mainThread -> {
            new AiProjectBackup(sc_id).restore();
            return sc_id;
        }, new AiTaskRunner.Callback<>() {
            @Override public void onSuccess(String restored) {
                add(ChatItem.info(nextId++, application.getString(R.string.ai_chat_undone, projectName)));
                changedProject.setValue(restored);
                busy.setValue(false);
            }
            @Override public void onError(@NonNull Exception e) {
                add(ChatItem.info(nextId++, application.getString(R.string.ai_chat_undo_failed, e.getMessage())));
                busy.setValue(false);
            }
        });
    }

    private boolean isWorking() { return Boolean.TRUE.equals(busy.getValue()); }

    /** Completes one response atomically so generated files stay after the response text. */
    private void completeGeneration(long progressId, AiProjectGenerator.Result result) {
        int resultIndex = -1;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId() == progressId) {
                resultIndex = i;
                break;
            }
        }
        ChatItem response = ChatItem.result(progressId, result);
        if (resultIndex < 0) {
            items.add(response);
            resultIndex = items.size() - 1;
        } else {
            items.set(resultIndex, response);
        }
        List<GeneratedFile> files = result.getFiles();
        if (files != null && !files.isEmpty()) {
            List<ChatItem> fileItems = new ArrayList<>(files.size());
            for (GeneratedFile file : files) {
                if (file != null) fileItems.add(ChatItem.file(nextId++, file));
            }
            items.addAll(resultIndex + 1, fileItems);
        }
        busy.setValue(false);
        publish();
    }

    private void add(ChatItem item) { items.add(item); publish(); }
    private void replace(long id, ChatItem item) {
        for (int i = 0; i < items.size(); i++) if (items.get(i).getId() == id) { items.set(i, item); publish(); return; }
    }

    private void publish() {
        itemsData.setValue(new ArrayList<>(items));
        saveCurrentSession();
    }

    private void loadSessions() {
        File file = new File(getApplication().getFilesDir(), SESSION_FILE);
        if (!file.isFile()) return;
        if (file.length() > MAX_SESSION_FILE_BYTES) {
            // Do not allocate an unbounded buffer or parse a silently truncated JSON snapshot.
            return;
        }
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream bytes = new ByteArrayOutputStream((int) Math.max(1024L, file.length()))) {
            byte[] buffer = new byte[8192];
            int count;
            long total = 0;
            while ((count = in.read(buffer)) != -1) {
                total += count;
                if (total > MAX_SESSION_FILE_BYTES) {
                    return;
                }
                bytes.write(buffer, 0, count);
            }
            List<ChatSession> saved = GSON.fromJson(
                    new String(bytes.toByteArray(), StandardCharsets.UTF_8), SESSION_LIST);
            if (saved != null) sessions.addAll(saved);
        } catch (Exception ignored) {
            sessions.clear();
        }
    }

    private ChatSession findSession(String id) {
        if (id == null) return null;
        for (ChatSession session : sessions) if (id.equals(session.id)) return session;
        return null;
    }

    private void restoreSession(ChatSession session) {
        currentSessionId = session.id;
        items.clear();
        try {
            List<ChatItem> restored = GSON.fromJson(session.itemsJson, CHAT_ITEM_LIST);
            if (restored != null) {
                for (ChatItem item : restored) {
                    if (item != null && item.getType() == ChatItem.Type.PROGRESS) {
                        items.add(ChatItem.info(item.getId(), "The previous generation was interrupted. Send your request again to retry."));
                    } else if (item != null) {
                        items.add(item);
                    }
                }
            }
        } catch (Exception ignored) { items.clear(); }
        nextId = 0;
        for (ChatItem item : items) nextId = Math.max(nextId, item.getId() + 1);
        attachedProject.setValue(session.attachedProjectId == null ? null
                : new AttachedProject(session.attachedProjectId, session.attachedProjectName == null ? "Project" : session.attachedProjectName));
    }

    private void saveCurrentSession() {
        if (items.isEmpty()) return;
        AttachedProject attached = attachedProject.getValue();
        String title = "New chat";
        for (ChatItem item : items) {
            if (item.getType() == ChatItem.Type.USER && item.getText() != null && !item.getText().trim().isEmpty()) {
                title = item.getText().trim().replace('\n', ' ');
                if (title.length() > 52) title = title.substring(0, 49) + "…";
                break;
            }
        }
        ChatSession value = new ChatSession();
        value.id = currentSessionId;
        value.title = title;
        value.updatedAt = System.currentTimeMillis();
        value.attachedProjectId = attached == null ? null : attached.sc_id();
        value.attachedProjectName = attached == null ? null : attached.name();
        value.itemsJson = GSON.toJson(new ArrayList<>(items));
        sessions.removeIf(existing -> value.id.equals(existing.id));
        sessions.add(value);
        sessions.sort((a, b) -> Long.compare(b.updatedAt, a.updatedAt));
        while (sessions.size() > MAX_SESSIONS) sessions.remove(sessions.size() - 1);
        String snapshot = GSON.toJson(new ArrayList<>(sessions));
        File destination = new File(getApplication().getFilesDir(), SESSION_FILE);
        STORAGE.execute(() -> {
            File temp = new File(destination.getParentFile(), SESSION_FILE + ".tmp");
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(snapshot.getBytes(StandardCharsets.UTF_8));
                out.flush();
                if (!temp.renameTo(destination)) {
                    try (FileInputStream in = new FileInputStream(temp); FileOutputStream fallback = new FileOutputStream(destination)) {
                        byte[] buffer = new byte[8192]; int read;
                        while ((read = in.read(buffer)) != -1) fallback.write(buffer, 0, read);
                    }
                    temp.delete();
                }
            } catch (Exception ignored) { temp.delete(); }
        });
    }

    private void notifyBackground(String title, String message) {
        Application app = getApplication();
        if (!app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_NOTIFY_BACKGROUND, false)) return;
        ActivityManager.RunningAppProcessInfo process = new ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(process);
        if (process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) return;
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;
        NotificationManager manager = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "AI responses", NotificationManager.IMPORTANCE_DEFAULT));
        Intent launch = new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pending = PendingIntent.getActivity(app, 5401, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        NotificationCompat.Builder notification = new NotificationCompat.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_mtrl_ai).setContentTitle(title).setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message)).setContentIntent(pending)
                .setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_DEFAULT);
        try { manager.notify((int) (System.currentTimeMillis() & 0x7fffffff), notification.build()); } catch (SecurityException ignored) { }
    }

    @Override protected void onCleared() { super.onCleared(); taskRunner.cancel(); }

    public static final class ChatSession {
        public String id;
        public String title;
        public long updatedAt;
        public String attachedProjectId;
        public String attachedProjectName;
        public String itemsJson;
    }

    public static final class AttachedProject {
        private final String sc_id;
        private final String name;
        public AttachedProject(@NonNull String sc_id, @NonNull String name) { this.sc_id = sc_id; this.name = name; }
        @NonNull public String sc_id() { return sc_id; }
        @NonNull public String name() { return name; }
    }
}
