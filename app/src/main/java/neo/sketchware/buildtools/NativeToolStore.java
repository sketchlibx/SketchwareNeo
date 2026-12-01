package neo.sketchware.buildtools;

import android.content.Context;
import android.content.SharedPreferences;
import android.system.Os;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipFile;
import java.util.Enumeration;

public final class NativeToolStore {
    private static final String PREFS = "native_tool_manager";
    private static final String KEY_JAVAC_PATH = "custom_javac_path";
    private static final long MAX_GRADLE_UNPACKED = 1024L * 1024L * 1024L;
    private static final long MAX_JDK_UNPACKED = 1200L * 1024L * 1024L;
    private static final int MAX_ARCHIVE_ENTRIES = 100000;

    private NativeToolStore() {
    }

    public static File getGradleRoot(Context context) {
        return new File(context.getFilesDir(), "native/gradle");
    }

    public static File getGradleHome(Context context, String version) {
        return new File(getGradleRoot(context), "gradle-" + version);
    }

    public static boolean isGradleInstalled(Context context, String version) {
        File home = getGradleHome(context, version);
        File launcher = new File(home, "bin/gradle");
        File launcherJar = new File(home, "lib/gradle-launcher-" + version + ".jar");
        return home.isDirectory() && launcher.isFile() && launcher.canExecute()
                && new File(home, "lib").isDirectory() && launcherJar.isFile() && launcherJar.length() > 0;
    }

    public static File installGradleArchive(Context context, InputStream source, String version) throws Exception {
        if (!BuildToolVersions.GRADLE_VERSIONS.contains(version)) {
            throw new IllegalArgumentException("Unsupported Gradle version.");
        }
        if (source == null) throw new IllegalArgumentException("No Gradle archive was selected.");

        synchronized (NativeToolStore.class) {
            File root = getGradleRoot(context);
            if (!root.isDirectory() && !root.mkdirs()) throw new IllegalStateException("Could not create the Gradle storage directory.");
            File staging = new File(root, "gradle-" + version + ".staging");
            deleteRecursively(staging);
            if (!staging.mkdirs()) throw new IllegalStateException("Could not prepare the Gradle import directory.");
            try {
                extractZip(source, staging, MAX_GRADLE_UNPACKED, true);
                File launcher = findFile(staging, "gradle", 5);
                if (launcher == null || !"bin".equals(launcher.getParentFile().getName())) {
                    throw new IllegalArgumentException("The archive does not contain Gradle's bin/gradle launcher.");
                }
                File candidate = launcher.getParentFile().getParentFile();
                File launcherJar = candidate == null ? null
                        : new File(candidate, "lib/gradle-launcher-" + version + ".jar");
                if (candidate == null || !new File(candidate, "lib").isDirectory()
                        || launcherJar == null || !launcherJar.isFile() || launcherJar.length() == 0) {
                    throw new IllegalArgumentException("The archive does not contain a complete Gradle "
                            + version + " distribution.");
                }
                Os.chmod(launcher.getAbsolutePath(), 0700);
                File destination = getGradleHome(context, version);
                replaceDirectory(candidate, destination, new File(root, "gradle-" + version + ".backup"));
                deleteRecursively(staging);
                return destination;
            } catch (Exception error) {
                deleteRecursively(staging);
                throw error;
            }
        }
    }

    public static void deleteGradle(Context context, String version) throws Exception {
        synchronized (NativeToolStore.class) {
            if (BuildToolVersions.getDefaultGradleVersion(context).equals(version)) {
                throw new IllegalStateException("Switch the default Gradle target before deleting this distribution.");
            }
            File home = getGradleHome(context, version);
            if (!home.exists()) return;
            deleteRecursively(home);
            if (home.exists()) throw new IllegalStateException("Could not completely remove Gradle " + version + ".");
        }
    }

    public static File getBundledJdkHome(Context context) {
        return new File(context.getFilesDir(), "native/jdk");
    }

    public static File getBundledJavac(Context context) {
        return new File(getBundledJdkHome(context), "bin/javac");
    }

    public static File getSelectedJavac(Context context) {
        String selected = preferences(context).getString(KEY_JAVAC_PATH, null);
        if (selected == null || selected.trim().isEmpty()) return getBundledJavac(context);
        return new File(selected);
    }

    public static boolean hasCustomJavacPath(Context context) {
        String selected = preferences(context).getString(KEY_JAVAC_PATH, null);
        return selected != null && !selected.trim().isEmpty();
    }

    public static void setSelectedJavac(Context context, String path) {
        if (path == null || path.trim().isEmpty()) {
            preferences(context).edit().remove(KEY_JAVAC_PATH).apply();
        } else {
            preferences(context).edit().putString(KEY_JAVAC_PATH, path.trim()).apply();
        }
    }

    public static String getJavacVersion(File javac) throws Exception {
    if (javac == null || !javac.isFile() || !javac.canRead()) {
        throw new IllegalArgumentException("The javac path does not point to a readable file.");
    }

    if (!javac.canExecute()) {
        throw new IllegalArgumentException("The selected javac file is not executable.");
    }

    File bin = javac.getParentFile();
    File jdkHome = bin == null ? null : bin.getParentFile();

    if (jdkHome == null || !"bin".equals(bin.getName())) {
        throw new IllegalArgumentException("Invalid JDK directory structure.");
    }

    File nativeLibs = new File(jdkHome, "native-libs");
    File javaLib = new File(jdkHome, "lib");
    File serverLib = new File(javaLib, "server");

    ProcessBuilder builder = new ProcessBuilder(
            javac.getAbsolutePath(),
            "-version"
    );

    builder.directory(jdkHome);
    builder.redirectErrorStream(true);

    java.util.Map<String, String> environment = builder.environment();

    environment.put("JAVA_HOME", jdkHome.getAbsolutePath());

    environment.put(
            "PATH",
            bin.getAbsolutePath() + ":" + environment.get("PATH")
    );

    StringBuilder libraryPath = new StringBuilder();

    if (nativeLibs.isDirectory()) {
        libraryPath.append(nativeLibs.getAbsolutePath()).append(":");
    }

    libraryPath.append(javaLib.getAbsolutePath())
            .append(":")
            .append(serverLib.getAbsolutePath());

    File jvmDirectory = jdkHome.getParentFile();
    if (jvmDirectory != null && "jvm".equalsIgnoreCase(jvmDirectory.getName())
            && jvmDirectory.getParentFile() != null) {
        libraryPath.append(":").append(jvmDirectory.getParentFile().getAbsolutePath());
    }

    environment.put("LD_LIBRARY_PATH", libraryPath.toString());

    Process process = builder.start();

    boolean finished = process.waitFor(20, TimeUnit.SECONDS);

    if (!finished) {
        process.destroyForcibly();
        throw new IllegalStateException("javac did not respond within 20 seconds.");
    }

    byte[] output = readLimited(process.getInputStream(), 8192);
    String result = new String(output, StandardCharsets.UTF_8).trim();

    if (process.exitValue() != 0) {
        throw new IllegalStateException(
                result.isEmpty()
                        ? "javac could not be executed on this device."
                        : result
        );
    }

    return result;
    }

    public static String analyzeJdkArchive(File archive) {
        if (archive == null || !archive.isFile()) return "No downloaded archive is available to inspect.";
        if (archive.length() == 0) return "The downloaded file is empty. Check the URL and the server response.";
        byte[] header = new byte[8];
        int headerLength = 0;
        try (InputStream input = new FileInputStream(archive)) {
            headerLength = input.read(header);
        } catch (Exception error) {
            return "The downloaded archive could not be read: " + error.getMessage();
        }
        boolean zipSignature = headerLength >= 4 && header[0] == 'P' && header[1] == 'K'
                && (header[2] == 3 && header[3] == 4 || header[2] == 5 && header[3] == 6
                || header[2] == 7 && header[3] == 8);
        if (!zipSignature) {
            if (headerLength >= 8 && header[0] == '!' && header[1] == '<'
                    && header[2] == 'a' && header[3] == 'r' && header[4] == 'c'
                    && header[5] == 'h' && header[6] == '>' && header[7] == '\n') {
                return "The URL returned a Debian/Termux .deb package (ar archive), not a ZIP. This importer accepts a self-contained JDK ZIP with bin/javac, bin/java and lib/. A .deb package must be installed with its Termux package dependencies and cannot be copied into the managed JDK folder as-is.";
            }
            if (headerLength >= 6 && (header[0] & 0xff) == 0xfd && header[1] == '7'
                    && header[2] == 'z' && header[3] == 'X' && header[4] == 'Z' && header[5] == 0) {
                return "The URL returned an XZ-compressed archive (commonly data.tar.xz inside a Termux .deb), not a ZIP. Download a self-contained JDK ZIP rather than the raw package payload.";
            }
            if (headerLength >= 4 && (header[0] & 0xff) == 0x28 && (header[1] & 0xff) == 0xb5
                    && (header[2] & 0xff) == 0x2f && (header[3] & 0xff) == 0xfd) {
                return "The URL returned a Zstandard-compressed archive, not a ZIP. This importer currently accepts ZIP bundles only.";
            }
            if (headerLength > 0 && (header[0] == '<' || header[0] == '{')) {
                return "The URL returned a web page or API response, not a ZIP archive. Use the direct HTTPS asset URL for the Android-compatible OpenJDK 17 ZIP.";
            }
            if (headerLength >= 2 && (header[0] & 0xff) == 0x1f && (header[1] & 0xff) == 0x8b) {
                return "The URL returned a gzip/tar archive. This importer currently accepts ZIP archives only.";
            }
            return "The downloaded file does not have a ZIP signature. Verify the URL, redirects, and file format.";
        }
        try (ZipFile zip = new ZipFile(archive)) {
            boolean javac = false;
            boolean java = false;
            boolean lib = false;
            String root = null;
            String release = "";
            Enumeration<? extends ZipEntry> entries = zip.entries();
            int count = 0;
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                count++;
                if (count > MAX_ARCHIVE_ENTRIES) return "The ZIP contains too many entries and was rejected for safety.";
                String name = entry.getName().replace('\\', '/');
                if (name.endsWith("/bin/javac") || "bin/javac".equals(name)) {
                    javac = true;
                    root = name.substring(0, name.length() - "bin/javac".length());
                }
            }
            if (root == null) return "This ZIP is valid, but it does not contain bin/javac. It may be a JRE, source bundle, Gradle archive, or the wrong platform build.";
            entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName().replace('\\', '/');
                if ((root + "bin/java").equals(name)) java = true;
                if (name.startsWith(root + "lib/")) lib = true;
                if ((root + "release").equals(name) && entry.getSize() >= 0 && entry.getSize() <= 16384) {
                    try (InputStream input = zip.getInputStream(entry)) {
                        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                        byte[] buffer = new byte[2048];
                        int read;
                        while ((read = input.read(buffer)) != -1 && bytes.size() <= 16384) bytes.write(buffer, 0, read);
                        release = bytes.toString(StandardCharsets.UTF_8.name()).replace('\n', ' ').trim();
                    } catch (Exception ignored) {
                    }
                }
            }
            String version = release.contains("JAVA_VERSION") ? release.replaceAll(".*JAVA_VERSION=\"?([^ \";]+).*", "$1") : "unknown";
            if (!javac || !java || !lib) {
                return "The ZIP is readable and contains javac, but it is incomplete: "
                        + (!java ? "bin/java is missing. " : "") + (!lib ? "the JDK lib/ directory is missing. " : "")
                        + "Import requires a complete JDK 17 runtime, not a standalone compiler.";
            }
            return "The ZIP structure contains bin/javac, bin/java and lib/ (JDK version " + version + "). "
                    + "The importer will still verify that javac is version 17 and executable on this Android device. "
                    + "A desktop Linux/macOS JDK may have a valid ZIP layout but cannot run on Android; use a Termux/Android-compatible build for this CPU architecture.";
        } catch (Exception error) {
            return "The file starts like a ZIP but its central directory or entries are invalid: "
                    + (error.getMessage() == null ? "archive read failed" : error.getMessage());
        }
    }

    public static File importJdkArchive(Context context, InputStream source) throws Exception {
        if (source == null) throw new IllegalArgumentException("No JDK archive was selected.");
        synchronized (NativeToolStore.class) {
            File parent = getBundledJdkHome(context).getParentFile();
            if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
                throw new IllegalStateException("Could not create the JDK storage directory.");
            }
            File staging = new File(parent, "jdk.importing");
            deleteRecursively(staging);
            if (!staging.mkdirs()) throw new IllegalStateException("Could not prepare the JDK import directory.");
            try {
                extractZip(source, staging, MAX_JDK_UNPACKED, false);
                File candidate = findJdkHome(staging, 16);
                if (candidate == null) {
                    throw new IllegalArgumentException("The ZIP was extracted, but no complete JDK home was found. It must contain the same JDK directory with bin/javac, bin/java and lib/. Termux packages nested under usr/lib/jvm are supported.");
                }
                File javac = new File(candidate, "bin/javac");
                File java = new File(candidate, "bin/java");
                Os.chmod(javac.getAbsolutePath(), 0700);
                Os.chmod(java.getAbsolutePath(), 0700);
                String version = getJavacVersion(javac);
                if (!version.matches("(?is).*\\bjavac\\s+17(?:[.+-]|\\s|$).*")) {
                    throw new IllegalArgumentException("The selected compiler is not OpenJDK 17: " + version);
                }
                File destination = getBundledJdkHome(context);
                replaceDirectory(candidate, destination, new File(parent, "jdk.backup"));
                deleteRecursively(staging);
                return getBundledJavac(context);
            } catch (Exception error) {
                deleteRecursively(staging);
                throw error;
            }
        }
    }


    public static void deleteManagedJdk(Context context) throws Exception {
        synchronized (NativeToolStore.class) {
            File managed = getBundledJdkHome(context).getCanonicalFile();
            if (hasCustomJavacPath(context)) {
                File selected = getSelectedJavac(context).getCanonicalFile();
                String managedPrefix = managed.getPath() + File.separator;
                if (selected.getPath().equals(managed.getPath()) || selected.getPath().startsWith(managedPrefix)) {
                    throw new IllegalStateException("The managed JDK is explicitly selected as the custom javac path. "
                            + "Reset or change the path before removing it.");
                }
            }
            deleteRecursively(managed);
            if (managed.exists()) throw new IllegalStateException("Could not remove the managed JDK directory.");
        }
    }

    private static void extractZip(InputStream source, File destination, long maxBytes, boolean stripRoot) throws Exception {
        long total = 0;
        int entries = 0;
        String commonRoot = null;
        byte[] buffer = new byte[65536];
        try (ZipInputStream input = new ZipInputStream(new BufferedInputStream(source))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                if (++entries > MAX_ARCHIVE_ENTRIES) throw new IllegalArgumentException("The archive contains too many entries.");
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("/") || name.contains("../") || name.equals("..") || name.contains("/..")) {
                    throw new SecurityException("The archive contains an unsafe path.");
                }
                if (stripRoot) {
                    int slash = name.indexOf('/');
                    String first = slash < 0 ? name : name.substring(0, slash);
                    if (commonRoot == null) commonRoot = first;
                    if (!first.equals(commonRoot)) commonRoot = "";
                    if (commonRoot != null && !commonRoot.isEmpty() && slash >= 0) name = name.substring(slash + 1);
                }
                if (name.isEmpty()) continue;
                File target = new File(destination, name);
                String base = destination.getCanonicalPath() + File.separator;
                String canonical = target.getCanonicalPath();
                if (!canonical.startsWith(base) && !canonical.equals(destination.getCanonicalPath())) {
                    throw new SecurityException("The archive attempts to write outside its installation directory.");
                }
                if (entry.isDirectory()) {
                    if (!target.isDirectory() && !target.mkdirs()) throw new IllegalStateException("Could not create archive directory.");
                    continue;
                }
                File parent = target.getParentFile();
                if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) throw new IllegalStateException("Could not extract archive entry.");
                try (BufferedOutputStream output = new BufferedOutputStream(new FileOutputStream(target))) {
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > maxBytes) throw new IllegalArgumentException("The expanded archive exceeds the installation size limit.");
                        output.write(buffer, 0, count);
                    }
                }
            }
        }
    }

    private static File findJdkHome(File root, int maxDepth) {
        if (root == null || maxDepth < 0 || !root.isDirectory()) return null;
        File[] children = root.listFiles();
        if (children != null) {
            for (File child : children) {
                if (!child.isDirectory()) continue;
                File found = findJdkHome(child, maxDepth - 1);
                if (found != null) return found;
            }
        }
        File bin = new File(root, "bin");
        File javac = new File(bin, "javac");
        File java = new File(bin, "java");
        File lib = new File(root, "lib");
        return bin.isDirectory() && javac.isFile() && java.isFile() && lib.isDirectory() ? root : null;
    }

    private static File findFile(File root, String name, int maxDepth) {
        if (root == null || maxDepth < 0) return null;
        if (root.isFile() && name.equals(root.getName())) return root;
        File[] children = root.listFiles();
        if (children == null) return null;
        for (File child : children) {
            if (child.isFile() && name.equals(child.getName())) return child;
            if (child.isDirectory()) {
                File found = findFile(child, name, maxDepth - 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void replaceDirectory(File candidate, File destination, File backup) throws Exception {
        deleteRecursively(backup);
        boolean hadOld = destination.exists();
        if (hadOld && !destination.renameTo(backup)) throw new IllegalStateException("Could not safely stage the existing tool for replacement.");
        if (!candidate.renameTo(destination)) {
            if (hadOld) backup.renameTo(destination);
            throw new IllegalStateException("Could not activate the imported tool directory.");
        }
        deleteRecursively(backup);
    }

    private static byte[] readLimited(InputStream input, int maximum) throws Exception {
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                if (output.size() + count > maximum) break;
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteRecursively(child);
        file.delete();
    }
}
