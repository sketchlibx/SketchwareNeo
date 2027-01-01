package <?package_name?>;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.system.Os;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SketchLogger {
    private static final String TAG = "SketchLogger";
    private static final String LOG_ACTION = "neo.sketchware.ACTION_NEW_DEBUG_LOG";
    private static final String HISTORY_REQUEST_ACTION = "neo.sketchware.REQUEST_DEBUG_LOGS";
    private static final int MAX_BUFFERED_LOGS = 1500;
    private static final Deque<String> recentLogs = new ArrayDeque<>();
    private static volatile boolean running;
    private static volatile Process logcatProcess;
    private static ExecutorService executor;
    private static Context appContext;
    private static BroadcastReceiver historyReceiver;

    private SketchLogger() {
    }

    public static synchronized void startLogging(Context context) {
        if (context == null) return;
        appContext = context.getApplicationContext();
        if (running) return;
        running = true;
        historyReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                sendRecentLogs();
            }
        };
        IntentFilter filter = new IntentFilter(HISTORY_REQUEST_ACTION);
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                Method registerReceiver = Context.class.getMethod(
                        "registerReceiver", BroadcastReceiver.class, IntentFilter.class, int.class);
                registerReceiver.invoke(appContext, historyReceiver, filter, 2);
            } catch (Exception error) {
                Log.e(TAG, "Could not register the log history receiver", error);
            }
        } else {
            appContext.registerReceiver(historyReceiver, filter);
        }
        executor = Executors.newSingleThreadExecutor();
        executor.execute(SketchLogger::readLogcat);
    }

    private static void readLogcat() {
        int processId = Os.getpid();
        while (running) {
            try {
                readLogcatProcess(processId, true);
            } catch (Exception primaryError) {
                if (!running) break;
                Log.w(TAG, "PID-filtered logcat is unavailable; using a threadtime fallback", primaryError);
                try {
                    readLogcatProcess(processId, false);
                } catch (Exception fallbackError) {
                    if (running) Log.e(TAG, "Fallback logcat reader failed", fallbackError);
                }
            }
            if (running) {
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    running = false;
                }
            }
        }
    }

    private static void readLogcatProcess(int processId, boolean usePidFilter) throws Exception {
        ProcessBuilder builder = usePidFilter
                ? new ProcessBuilder("logcat", "-v", "threadtime", "--pid=" + processId)
                : new ProcessBuilder("logcat", "-v", "threadtime");
        builder.redirectErrorStream(true);
        Process process = builder.start();
        logcatProcess = process;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while (running && (line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--------- beginning")) continue;
                String lower = trimmed.toLowerCase(Locale.ROOT);
                if (!Character.isDigit(trimmed.charAt(0)) && (lower.startsWith("logcat:") || lower.contains("unknown option")
                        || lower.contains("unrecognized option") || lower.contains("permission denied"))) {
                    throw new IOException(trimmed);
                }
                if (!usePidFilter && !belongsToProcess(trimmed, processId)) continue;
                captureLog(line);
            }
        } finally {
            logcatProcess = null;
            process.destroy();
        }
        if (running) {
            int exitCode = process.waitFor();
            if (exitCode != 0) throw new IOException("logcat exited with code " + exitCode);
        }
    }

    private static boolean belongsToProcess(String line, int processId) {
        String[] columns = line.trim().split("\\s+");
        if (columns.length < 5) return false;
        try {
            return Integer.parseInt(columns[2]) == processId;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static void captureLog(String line) {
        synchronized (recentLogs) {
            recentLogs.addLast(line);
            while (recentLogs.size() > MAX_BUFFERED_LOGS) recentLogs.removeFirst();
        }
        broadcastLog(line);
    }

    private static void sendRecentLogs() {
        ArrayList<String> snapshot;
        synchronized (recentLogs) {
            snapshot = new ArrayList<>(recentLogs);
        }
        new Thread(() -> {
            for (String line : snapshot) broadcastLog(line);
        }, "SketchLoggerHistory").start();
    }

    public static synchronized void stopLogging() {
        running = false;
        Process process = logcatProcess;
        logcatProcess = null;
        if (process != null) process.destroy();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        Context context = appContext;
        if (context != null && historyReceiver != null) {
            try {
                context.unregisterReceiver(historyReceiver);
            } catch (IllegalArgumentException ignored) {
            }
        }
        historyReceiver = null;
    }

    public static void d(String tag, String message) {
        Log.d(tag, message);
    }

    public static void i(String tag, String message) {
        Log.i(tag, message);
    }

    public static void w(String tag, String message) {
        Log.w(tag, message);
    }

    public static void e(String tag, String message) {
        Log.e(tag, message);
    }

    public static void v(String tag, String message) {
        Log.v(tag, message);
    }

    public static void broadcastLog(String log) {
        Context context = appContext;
        if (context == null || log == null) return;
        Intent intent = new Intent(LOG_ACTION);
        intent.setPackage("neo.sketchware");
        intent.putExtra("log", log);
        intent.putExtra("packageName", context.getPackageName());
        context.sendBroadcast(intent);
    }
}
