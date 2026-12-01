package pro.sketchware.build;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.UUID;

import a.a.a.lC;
import a.a.a.yB;

public final class BuildHistoryStore {
    private static final String PREFS = "neo_build_history";
    private static final String KEY_ENTRIES = "entries";
    private static final String KEY_READ_AT = "read_at";
    private static final int MAX_ENTRIES = 120;
    private static final Gson GSON = new Gson();
    private static final Type LIST_TYPE = new TypeToken<ArrayList<Entry>>() {}.getType();

    private BuildHistoryStore() { }

    public static synchronized void record(Context context, String projectId, boolean success,
                                           long startedAt, String apkPath, String error) {
        if (context == null || projectId == null || projectId.trim().isEmpty()) return;
        SharedPreferences preferences = preferences(context);
        List<Entry> entries = read(preferences);
        HashMap<String, Object> project = findProject(projectId);

        Entry entry = new Entry();
        entry.id = UUID.randomUUID().toString();
        entry.projectId = projectId;
        entry.projectName = project == null ? projectId : yB.c(project, "my_app_name");
        entry.packageName = project == null ? "" : yB.c(project, "my_sc_pkg_name");
        entry.versionName = project == null ? "1.0" : yB.c(project, "sc_ver_name");
        entry.versionCode = project == null ? "1" : yB.c(project, "sc_ver_code");
        entry.success = success;
        entry.startedAt = startedAt > 0 ? startedAt : System.currentTimeMillis();
        entry.finishedAt = System.currentTimeMillis();
        entry.apkPath = apkPath == null ? "" : apkPath;
        entry.error = error == null ? "" : error;
        File apk = entry.apkPath.isEmpty() ? null : new File(entry.apkPath);
        entry.apkBytes = apk != null && apk.isFile() ? apk.length() : 0L;
        entries.add(0, entry);
        while (entries.size() > MAX_ENTRIES) entries.remove(entries.size() - 1);
        preferences.edit().putString(KEY_ENTRIES, GSON.toJson(entries)).apply();
    }

    public static synchronized List<Entry> getEntries(Context context) {
        List<Entry> entries = read(preferences(context));
        entries.sort((first, second) -> Long.compare(second.finishedAt, first.finishedAt));
        return entries;
    }

    public static synchronized Entry latestForProject(Context context, String projectId) {
        for (Entry entry : getEntries(context)) {
            if (projectId != null && projectId.equals(entry.projectId)) return entry;
        }
        return null;
    }

    public static synchronized boolean hasUnreadFailures(Context context) {
        SharedPreferences preferences = preferences(context);
        long readAt = preferences.getLong(KEY_READ_AT, 0L);
        for (Entry entry : read(preferences)) {
            if (!entry.success && entry.finishedAt > readAt) return true;
        }
        return false;
    }

    public static synchronized int getUnreadFailureProjectCount(Context context) {
        SharedPreferences preferences = preferences(context);
        long readAt = preferences.getLong(KEY_READ_AT, 0L);
        Set<String> projectIds = new HashSet<>();
        for (Entry entry : read(preferences)) {
            if (!entry.success && entry.finishedAt > readAt
                    && entry.projectId != null && !entry.projectId.trim().isEmpty()) {
                projectIds.add(entry.projectId);
            }
        }
        return projectIds.size();
    }

    public static void markViewed(Context context) {
        preferences(context).edit().putLong(KEY_READ_AT, System.currentTimeMillis()).apply();
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static List<Entry> read(SharedPreferences preferences) {
        String json = preferences.getString(KEY_ENTRIES, null);
        if (json == null || json.isEmpty()) return new ArrayList<>();
        try {
            List<Entry> entries = GSON.fromJson(json, LIST_TYPE);
            return entries == null ? new ArrayList<>() : new ArrayList<>(entries);
        } catch (RuntimeException error) {
            return new ArrayList<>();
        }
    }

    private static HashMap<String, Object> findProject(String projectId) {
        try {
            for (HashMap<String, Object> project : lC.a()) {
                if (projectId.equals(yB.c(project, "sc_id"))) return project;
            }
        } catch (RuntimeException ignored) { }
        return null;
    }

    public static final class Entry {
        public String id;
        public String projectId;
        public String projectName;
        public String packageName;
        public String versionName;
        public String versionCode;
        public boolean success;
        public long startedAt;
        public long finishedAt;
        public String apkPath;
        public long apkBytes;
        public String error;

        public long durationMillis() {
            return Math.max(0L, finishedAt - startedAt);
        }
    }
}
