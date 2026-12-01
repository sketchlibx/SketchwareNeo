package neo.sketchware.buildtools;

import android.content.Context;
import android.os.Build;
import android.system.Os;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class AdbBinaryManager {
    private static final long MAX_ARCHIVE_BYTES = 180L * 1024L * 1024L;
    private static final long MAX_ADB_BYTES = 45L * 1024L * 1024L;
    private static final int CONNECT_TIMEOUT_MS = 25000;
    private static final int READ_TIMEOUT_MS = 45000;

    private AdbBinaryManager() { }

    public static File getAdbDirectory(Context context) {
        return new File(context.getFilesDir(), "remote-debug/platform-tools");
    }

    public static File getAdbFile(Context context) {
        return new File(getAdbDirectory(context), "adb");
    }

    public static boolean isInstalled(Context context) {
        File adb = getAdbFile(context);
        return adb.isFile() && adb.canExecute() && adb.length() > 1024L * 1024L;
    }

    public static synchronized File ensureInstalled(Context context) throws Exception {
        Context app = context.getApplicationContext();
        File destination = getAdbFile(app);
        if (isInstalled(app) && checkVersion(destination)) return destination;

        Aapt2BinaryManager.ReleaseAsset release;
        java.util.List<Aapt2BinaryManager.ReleaseAsset> releases = Aapt2BinaryManager.fetchAvailableReleases();
        if (releases == null || releases.isEmpty()) {
            throw new IllegalStateException("No Android SDK tools release is available for this device architecture.");
        }
        // The release ZIP ships both build-tools/aapt2 and platform-tools/adb.
        release = releases.get(0);
        File directory = getAdbDirectory(app);
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IllegalStateException("Could not create the wireless debugging tools directory.");
        }
        File archive = new File(app.getCacheDir(), "android-sdk-tools-" + safe(release.version) + ".zip.part");
        File staged = new File(directory, "adb.new");
        try {
            download(release.downloadUrl, archive);
            extractAdb(archive, staged);
            Os.chmod(staged.getAbsolutePath(), 0700);
            if (!checkVersion(staged)) {
                throw new IllegalStateException("The downloaded adb executable could not start on this device.");
            }
            File backup = new File(directory, "adb.backup");
            if (backup.exists()) backup.delete();
            if (destination.exists() && !destination.renameTo(backup)) {
                throw new IllegalStateException("Could not stage the previous adb executable.");
            }
            if (!staged.renameTo(destination)) {
                if (backup.exists()) backup.renameTo(destination);
                throw new IllegalStateException("Could not install the adb executable.");
            }
            Os.chmod(destination.getAbsolutePath(), 0700);
            backup.delete();
            if (!isInstalled(app) || !checkVersion(destination)) {
                destination.delete();
                if (backup.exists()) backup.renameTo(destination);
                throw new IllegalStateException("The installed adb executable failed validation.");
            }
            return destination;
        } finally {
            archive.delete();
            staged.delete();
        }
    }

    private static String safe(String value) {
        return value == null ? "release" : value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static void download(String uri, File destination) throws Exception {
        if (uri == null || !uri.startsWith("https://github.com/")) {
            throw new SecurityException("The adb release URL is not trusted.");
        }
        HttpURLConnection connection = (HttpURLConnection) new URL(uri).openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "SketchwareNeo-WirelessDebug");
        try {
            connection.connect();
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("adb download failed: HTTP " + connection.getResponseCode());
            }
            long contentLength = connection.getContentLengthLong();
            if (contentLength > MAX_ARCHIVE_BYTES) throw new IllegalStateException("The Android tools archive is too large.");
            try (InputStream input = new BufferedInputStream(connection.getInputStream());
                 FileOutputStream output = new FileOutputStream(destination)) {
                byte[] buffer = new byte[65536];
                int count;
                long total = 0;
                while ((count = input.read(buffer)) != -1) {
                    total += count;
                    if (total > MAX_ARCHIVE_BYTES) throw new IllegalStateException("The Android tools archive exceeded the download limit.");
                    output.write(buffer, 0, count);
                }
                output.getFD().sync();
            }
        } finally {
            connection.disconnect();
        }
        if (!destination.isFile() || destination.length() < 1024L * 1024L) {
            throw new IllegalStateException("The Android tools archive is incomplete.");
        }
    }

    private static void extractAdb(File archive, File destination) throws Exception {
        if (destination.exists() && !destination.delete()) throw new IllegalStateException("Could not prepare the adb staging file.");
        boolean found = false;
        try (ZipInputStream input = new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
            ZipEntry entry;
            byte[] buffer = new byte[65536];
            while ((entry = input.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');
                if (entry.isDirectory() || !"platform-tools/adb".equals(name)) continue;
                try (FileOutputStream output = new FileOutputStream(destination)) {
                    int count;
                    long total = 0;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > MAX_ADB_BYTES) throw new IllegalStateException("The adb executable is unexpectedly large.");
                        output.write(buffer, 0, count);
                    }
                    output.getFD().sync();
                }
                found = true;
                break;
            }
        }
        if (!found || !destination.isFile() || destination.length() < 1024L * 1024L) {
            destination.delete();
            throw new IllegalStateException("platform-tools/adb was not found in the downloaded archive.");
        }
    }

    private static boolean checkVersion(File adb) {
        if (adb == null || !adb.isFile() || !adb.canExecute()) return false;
        File output = new File(adb.getParentFile(), "adb-version-check.log");
        try {
            Process process = new ProcessBuilder(adb.getAbsolutePath(), "version")
                    .redirectErrorStream(true).redirectOutput(output).start();
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }
            String text = readText(output, 8192);
            return process.exitValue() == 0 && text.contains("Android Debug Bridge");
        } catch (Exception ignored) {
            return false;
        } finally {
            output.delete();
        }
    }

    private static String readText(File file, int maxBytes) {
        if (file == null || !file.isFile()) return "";
        try (InputStream input = new FileInputStream(file);
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[2048];
            int count;
            while ((count = input.read(buffer)) != -1 && output.size() < maxBytes) {
                output.write(buffer, 0, Math.min(count, maxBytes - output.size()));
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return "";
        }
    }
}
