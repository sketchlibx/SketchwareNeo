package neo.sketchware.buildtools;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class RemoteAdbManager {
    private static final String PREFS = "neo_remote_debug";
    private static final int SERVER_PORT = 5038;

    private RemoteAdbManager() { }

    public static final class CommandResult {
        public final boolean success;
        public final int exitCode;
        public final String output;
        CommandResult(boolean success, int exitCode, String output) {
            this.success = success;
            this.exitCode = exitCode;
            this.output = output == null ? "" : output.trim();
        }
    }

    public static boolean isRemoteRunEnabled(Context context, String scId) {
        if (scId == null || scId.trim().isEmpty()) return false;
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean("run_remote_" + scId, false);
    }

    public static void setRemoteRunEnabled(Context context, String scId, boolean enabled) {
        if (scId == null || scId.trim().isEmpty()) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("run_remote_" + scId, enabled).apply();
    }

    public static String getSelectedDevice(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("selected_device", "");
    }

    public static String getSelectedDeviceName(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("selected_device_name", "Android device");
    }

    public static void setSelectedDevice(Context context, String serial) {
        setSelectedDevice(context, serial, "Android device");
    }

    public static void setSelectedDevice(Context context, String serial, String displayName) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("selected_device", serial == null ? "" : serial.trim())
                .putString("selected_device_name", displayName == null || displayName.trim().isEmpty()
                        ? "Android device" : displayName.trim()).apply();
    }

    public static CommandResult run(Context context, String... arguments) throws Exception {
        File adb = AdbBinaryManager.ensureInstalled(context.getApplicationContext());
        return execute(adb, context.getApplicationContext(), arguments, 90);
    }

    private static CommandResult execute(File adb, Context context, String[] arguments, long timeoutSeconds) throws Exception {
        File home = new File(context.getFilesDir(), "remote-debug/home");
        File androidHome = new File(home, ".android");
        File temporary = new File(context.getCacheDir(), "remote-adb");
        if (!androidHome.isDirectory() && !androidHome.mkdirs()) throw new IllegalStateException("Could not create the adb key directory.");
        if (!temporary.isDirectory() && !temporary.mkdirs()) throw new IllegalStateException("Could not create the adb temporary directory.");

        List<String> command = new ArrayList<>();
        command.add(adb.getAbsolutePath());
        command.add("-P");
        command.add(String.valueOf(SERVER_PORT));
        for (String argument : arguments) command.add(argument);

        File output = new File(temporary, "adb-" + System.nanoTime() + ".log");
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(output);
        builder.environment().put("HOME", home.getAbsolutePath());
        builder.environment().put("ANDROID_USER_HOME", androidHome.getAbsolutePath());
        builder.environment().put("TMPDIR", temporary.getAbsolutePath());
        builder.environment().remove("ADB_SERVER_SOCKET");
        builder.environment().remove("ANDROID_ADB_SERVER_ADDRESS");
        Process process = builder.start();
        boolean finished;
        try {
            finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new IllegalStateException("adb command timed out. Check that both devices are on the same Wi-Fi network.");
            }
            int exitCode = process.exitValue();
            return new CommandResult(exitCode == 0, exitCode, readOutput(output, 1024 * 1024));
        } finally {
            output.delete();
        }
    }

    private static String readOutput(File output, int limit) {
        if (output == null || !output.isFile()) return "";
        try (InputStream input = new FileInputStream(output);
             java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1 && bytes.size() < limit) {
                bytes.write(buffer, 0, Math.min(count, limit - bytes.size()));
            }
            return new String(bytes.toByteArray(), StandardCharsets.UTF_8).trim();
        } catch (Exception ignored) {
            return "";
        }
    }

    public static CommandResult pair(Context context, String host, int pairingPort, String pairingCode) throws Exception {
        validateHostPort(host, pairingPort);
        String code = pairingCode == null ? "" : pairingCode.replaceAll("\\s", "");
        if (!code.matches("[0-9]{6}")) throw new IllegalArgumentException("Enter the six-digit pairing code shown on the test device.");
        CommandResult result = run(context, "pair", formatEndpoint(host, pairingPort), code);
        String output = result.output.toLowerCase(java.util.Locale.ROOT);
        if (!result.success || !(output.contains("successfully paired") || output.contains("already paired"))) {
            throw new IllegalStateException(result.output.isEmpty() ? "ADB pairing failed. Check the pairing code and pairing port." : result.output);
        }
        return result;
    }

    public static CommandResult connect(Context context, String host, int connectionPort) throws Exception {
        validateHostPort(host, connectionPort);
        String endpoint = formatEndpoint(host, connectionPort);
        CommandResult result = run(context, "connect", endpoint);
        String output = result.output.toLowerCase(java.util.Locale.ROOT);
        if (!result.success || !(output.contains("connected to") || output.contains("already connected to"))) {
            throw new IllegalStateException(result.output.isEmpty() ? "ADB could not connect to the test device." : result.output);
        }
        boolean online = false;
        long deadline = System.currentTimeMillis() + 5000L;
        while (System.currentTimeMillis() < deadline) {
            CommandResult devices = run(context, "devices", "-l");
            if (isDeviceOnline(devices.output, endpoint)) {
                online = true;
                break;
            }
            Thread.sleep(250L);
        }
        if (!online) throw new IllegalStateException("ADB reached " + endpoint
                + " but the device did not enter the online state. Keep Wireless debugging enabled and reconnect using the current connection port.");
        setSelectedDevice(context, endpoint, resolveDeviceName(context, endpoint));
        return result;
    }

    private static String resolveDeviceName(Context context, String serial) {
        String marketName = readProperty(context, serial, "ro.product.marketname");
        if (!marketName.isEmpty()) return marketName;
        String manufacturer = readProperty(context, serial, "ro.product.manufacturer");
        String model = readProperty(context, serial, "ro.product.model");
        String combined = (manufacturer + " " + model).trim();
        return combined.isEmpty() ? "Android device" : combined;
    }

    private static String readProperty(Context context, String serial, String property) {
        try {
            CommandResult result = run(context, "-s", serial, "shell", "getprop", property);
            if (!result.success) return "";
            String value = result.output.replaceAll("[\r\n\t]+", " ").trim();
            if (value.isEmpty() || "unknown".equalsIgnoreCase(value) || "null".equalsIgnoreCase(value)) return "";
            return value;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static boolean isDeviceOnline(String output, String serial) {
        if (output == null || serial == null) return false;
        for (String line : output.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.startsWith(serial)) continue;
            String[] columns = trimmed.split("\\s+");
            if (columns.length > 1 && "device".equals(columns[1])) return true;
        }
        return false;
    }

    public static String getDevices(Context context) throws Exception {
        return run(context, "devices", "-l").output;
    }

    public static boolean isDeviceOnline(Context context, String serial) {
        if (serial == null || serial.trim().isEmpty()) return false;
        try {
            CommandResult result = run(context, "devices", "-l");
            return result.success && isDeviceOnline(result.output, serial.trim());
        } catch (Exception ignored) {
            return false;
        }
    }

    public static String getRecentLogcat(Context context, String serial) throws Exception {
        if (serial == null || serial.trim().isEmpty()) throw new IllegalStateException("Connect a test device first.");
        CommandResult result = run(context, "-s", serial, "logcat", "-d", "-t", "350");
        if (!result.success) throw new IllegalStateException(result.output.isEmpty() ? "Could not read Logcat from the selected device." : result.output);
        return result.output;
    }

    public static void deploy(Context context, String apkPath, String packageName) throws Exception {
        String serial = getSelectedDevice(context);
        if (serial.isEmpty()) throw new IllegalStateException("No wireless test device is selected. Open Build Tools → Wireless debugging first.");
        File apk = new File(apkPath == null ? "" : apkPath);
        if (!apk.isFile() || apk.length() == 0) throw new IllegalStateException("The built APK could not be found.");
        if (packageName == null || !packageName.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")) {
            throw new IllegalArgumentException("The project's application ID is invalid.");
        }
        CommandResult connection = run(context, "connect", serial);
        String connectionText = connection.output.toLowerCase(java.util.Locale.ROOT);
        if (!connection.success || !(connectionText.contains("connected to") || connectionText.contains("already connected to"))) {
            throw new IllegalStateException(connection.output.isEmpty() ? "The selected wireless device is no longer connected." : connection.output);
        }
        if (!isDeviceOnline(getDevices(context), serial)) {
            throw new IllegalStateException("The selected wireless device is not online. Reconnect it from Build Tools → Wireless debugging.");
        }
        CommandResult install = run(context, "-s", serial, "install", "-r", "-t", apk.getAbsolutePath());
        if (!install.success || !install.output.toLowerCase(java.util.Locale.ROOT).contains("success")) {
            throw new IllegalStateException(install.output.isEmpty() ? "APK installation failed on the wireless test device." : install.output);
        }
        CommandResult launch = run(context, "-s", serial, "shell", "monkey", "-p", packageName, "-c",
                "android.intent.category.LAUNCHER", "1");
        if (!launch.success) throw new IllegalStateException("APK installed, but the app could not be launched.\n" + launch.output);
    }

    private static void validateHostPort(String host, int port) {
        if (host == null || host.trim().isEmpty() || host.contains("/") || host.contains(" ")) {
            throw new IllegalArgumentException("Enter the test device's IP address.");
        }
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Port must be between 1 and 65535.");
    }

    private static String formatEndpoint(String host, int port) {
        String clean = host.trim();
        if (clean.startsWith("[") && clean.endsWith("]")) return clean + ":" + port;
        if (clean.indexOf(':') >= 0) return "[" + clean + "]:" + port;
        return clean + ":" + port;
    }
}
