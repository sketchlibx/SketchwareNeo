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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class Aapt2BinaryManager {
    private static final Object LOCK = new Object();
    private static final AtomicInteger ACTIVE_BUILDS = new AtomicInteger();
    private static final String RELEASE_VERSION = "v35.0.2";
    private static final String RELEASES_API = "https://api.github.com/repos/lzhiyong/android-sdk-tools/releases?per_page=30";
    private static final String VERSION_PREFS = "aapt2_version_selection";
    private static final String RELEASE_BASE_URL = "https://github.com/lzhiyong/android-sdk-tools/releases/download/" + RELEASE_VERSION + "/";
    private static final int CONNECT_TIMEOUT = 20000;
    private static final int READ_TIMEOUT = 30000;
    private static final long MAX_ARCHIVE_SIZE = 50L * 1024L * 1024L;
    private static final long PLATFORM_TEST_TIMEOUT_SECONDS = 45L;

    private Aapt2BinaryManager() {
    }

    public static File getVersionsDirectory(Context context) {
        return new File(context.getFilesDir(), "aapt2/versions");
    }

    public static final class ReleaseAsset {
        public final String version;
        public final String downloadUrl;

        ReleaseAsset(String version, String downloadUrl) {
            this.version = version;
            this.downloadUrl = downloadUrl;
        }

        @Override
        public String toString() {
            return version;
        }
    }

    public static List<ReleaseAsset> fetchAvailableReleases() throws Exception {
        String architecture = getReleaseArchitecture();
        HttpURLConnection connection = (HttpURLConnection) new URL(RELEASES_API).openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT);
        connection.setReadTimeout(READ_TIMEOUT);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "SketchwareNeo-BuildTools");
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            connection.connect();
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("AAPT2 release catalogue returned HTTP " + connection.getResponseCode());
            }
            byte[] data;
            try (InputStream input = connection.getInputStream();
                 java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > 2 * 1024 * 1024) throw new IllegalStateException("AAPT2 release catalogue is too large.");
                    output.write(buffer, 0, count);
                }
                data = output.toByteArray();
            }
            JSONArray releases = new JSONArray(new String(data, StandardCharsets.UTF_8));
            List<ReleaseAsset> result = new ArrayList<>();
            String requiredAsset = "android-sdk-tools-static-" + architecture + ".zip";
            for (int i = 0; i < releases.length(); i++) {
                JSONObject release = releases.optJSONObject(i);
                if (release == null || release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) continue;
                String version = release.optString("tag_name", "").trim();
                JSONArray assets = release.optJSONArray("assets");
                if (version.isEmpty() || assets == null) continue;
                for (int j = 0; j < assets.length(); j++) {
                    JSONObject asset = assets.optJSONObject(j);
                    if (asset == null || !requiredAsset.equals(asset.optString("name"))) continue;
                    String uri = asset.optString("browser_download_url", "");
                    if (uri.startsWith("https://github.com/")) result.add(new ReleaseAsset(version, uri));
                    break;
                }
            }
            return result;
        } finally {
            connection.disconnect();
        }
    }

    public static boolean isVersionInstalled(Context context, String version) {
        File binary = getVersionBinary(context, version);
        return binary != null && binary.isFile() && binary.canExecute() && binary.length() > 1024 * 1024;
    }

    public static List<String> getInstalledVersions(Context context) {
        List<String> versions = new ArrayList<>();
        File directory = getVersionsDirectory(context);
        File[] children = directory.listFiles();
        if (children != null) {
            for (File child : children) {
                File binary = new File(child, "aapt2");
                if (child.isDirectory() && isValidVersionId(child.getName())
                        && binary.isFile() && binary.canExecute() && binary.length() > 1024 * 1024) {
                    versions.add(child.getName());
                }
            }
        }
        Collections.sort(versions, Aapt2BinaryManager::compareVersionsDescending);
        return versions;
    }

    private static int compareVersionsDescending(String left, String right) {
        String[] a = left.replaceFirst("^[vV]", "").split("[.-]");
        String[] b = right.replaceFirst("^[vV]", "").split("[.-]");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int av = i < a.length ? parseVersionPart(a[i]) : 0;
            int bv = i < b.length ? parseVersionPart(b[i]) : 0;
            if (av != bv) return Integer.compare(bv, av);
        }
        return left.compareTo(right);
    }

    private static int parseVersionPart(String value) {
        try { return Integer.parseInt(value.replaceAll("[^0-9].*$", "")); }
        catch (Exception ignored) { return 0; }
    }

    private static boolean isValidVersionId(String version) {
        return version != null && version.matches("v?[A-Za-z0-9][A-Za-z0-9._-]{0,39}")
                && !".".equals(version) && !"..".equals(version);
    }

    public static File getVersionBinary(Context context, String version) {
        if (!isValidVersionId(version)) return null;
        return new File(new File(getVersionsDirectory(context), version), "aapt2");
    }

    public static void installRelease(Context context, ReleaseAsset release) throws Exception {
        if (release == null || !isValidVersionId(release.version) || release.downloadUrl == null
                || !release.downloadUrl.startsWith("https://github.com/lzhiyong/android-sdk-tools/releases/download/")) {
            throw new IllegalArgumentException("Choose a valid AAPT2 release first.");
        }
        synchronized (LOCK) {
            ensureNotInUse();
            File versionDirectory = new File(getVersionsDirectory(context), release.version);
            if (!versionDirectory.isDirectory() && !versionDirectory.mkdirs()) throw new IllegalStateException("Could not create the AAPT2 version directory.");
            File archive = new File(context.getCacheDir(), "aapt2-" + safeVersion(release.version) + ".zip.part");
            File staged = getStagingFile(context, "aapt2-" + safeVersion(release.version) + ".new");
            try {
                downloadReleaseBinary(release.downloadUrl, archive, staged);
                BinaryResult startup = runBinary(staged, new String[]{"version"}, 15L);
                if (!startup.success) throw new IllegalStateException("AAPT2 " + release.version + " failed its startup check.\n" + startup.output);
                File destination = getVersionBinary(context, release.version);
                File versionStaged = new File(versionDirectory, "aapt2.new");
                copyFile(staged, versionStaged);
                installStagedBinary(versionStaged, destination);
            } finally {
                archive.delete();
                staged.delete();
            }
        }
    }

    public static List<Integer> selectForCompatiblePlatforms(Context context, String version) {
        File binary = getVersionBinary(context, version);
        if (binary == null || !binary.isFile()) throw new IllegalStateException("Install this AAPT2 release before selecting it.");
        List<Integer> selected = new ArrayList<>();
        for (Integer api : AndroidSdkPlatformManager.getInstalledApiLevels()) {
            File jar = AndroidSdkPlatformManager.getPlatformJar(api);
            if (isCompatible(context, binary, jar)) {
                context.getSharedPreferences(VERSION_PREFS, Context.MODE_PRIVATE).edit()
                        .putString("api_" + api, version).apply();
                selected.add(api);
            }
        }
        if (selected.isEmpty() && !AndroidSdkPlatformManager.getInstalledApiLevels().isEmpty()) {
            throw new IllegalStateException("AAPT2 " + version + " is not compatible with any installed Android SDK platform.");
        }
        return selected;
    }

    public static String getSelectedVersion(Context context, int apiLevel) {
        return context.getSharedPreferences(VERSION_PREFS, Context.MODE_PRIVATE)
                .getString("api_" + apiLevel, "");
    }

    public static String getStatusSummary(Context context) {
        StringBuilder summary = new StringBuilder();
        List<String> installed = getInstalledVersions(context);
        summary.append(installed.isEmpty() ? "No AAPT2 release installed" : "Installed releases: " + String.join(", ", installed));
        List<Integer> apis = AndroidSdkPlatformManager.getInstalledApiLevels();
        if (apis.isEmpty()) summary.append("\nNo Android SDK platforms detected; compatibility will be checked after a platform is installed.");
        for (Integer api : apis) {
            String selected = getSelectedVersion(context, api);
            if (!selected.isEmpty()) summary.append("\nAndroid API ").append(api).append(" → ")
                    .append("bundled".equals(selected) ? "Sketchware Neo bundled AAPT2" : selected);
        }
        return summary.toString();
    }

    private static String safeVersion(String version) {
        return version.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static void copyFile(File source, File destination) throws Exception {
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new IllegalStateException("Could not create the AAPT2 staging directory.");
        try (InputStream input = new BufferedInputStream(new FileInputStream(source));
             FileOutputStream output = new FileOutputStream(destination)) {
            copy(input, output, 25L * 1024L * 1024L);
            output.getFD().sync();
        }
    }

    public static String getSupportedAsset(Context context) throws Exception {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis == null || abis.length == 0) throw new IllegalStateException("No supported device ABI was reported.");
        for (String abi : abis) {
            String asset = "aapt/aapt2-" + abi;
            try (InputStream input = context.getAssets().open(asset)) {
                if (input.read() >= 0) return asset;
            } catch (Exception ignored) {
            }
        }
        throw new IllegalStateException("AAPT2 is not bundled for this device architecture.");
    }

    public static boolean isSupportedArchitecture() {
        try {
            getReleaseArchitecture();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static File getDestination(Context context) {
        return new File(new File(context.getFilesDir(), "aapt2/runtime"), "aapt2");
    }

    private static File getBundledBinary(Context context) {
        return new File(new File(context.getFilesDir(), "aapt2/bundled"), "aapt2");
    }

    private static File getStagingFile(Context context, String name) throws Exception {
        File directory = new File(context.getFilesDir(), "aapt2/staging");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IllegalStateException("Could not create the AAPT2 executable staging directory.");
        }
        return new File(directory, name);
    }

    public static File installBundled(Context context) throws Exception {
        Context app = context.getApplicationContext();
        synchronized (LOCK) {
            ensureNotInUse();
            File staged = getStagingFile(app, "aapt2.bundled.manual.new");
            try {
                extractBundledBinary(app, staged);
                BinaryResult startup = runBinary(staged, new String[]{"version"}, 15L);
                if (!startup.success) {
                    throw new IllegalStateException("Sketchware Neo's bundled AAPT2 failed its startup check.\n" + startup.output);
                }
                List<Integer> installedApis = AndroidSdkPlatformManager.getInstalledApiLevels();
                List<Integer> compatibleApis = new ArrayList<>();
                for (Integer api : installedApis) {
                    if (isCompatible(app, staged, AndroidSdkPlatformManager.getPlatformJar(api))) {
                        compatibleApis.add(api);
                    }
                }
                if (!installedApis.isEmpty() && compatibleApis.isEmpty()) {
                    throw new IllegalStateException("Sketchware Neo's bundled AAPT2 cannot read any installed Android SDK platform. Select a compatible downloaded release instead.");
                }
                File bundledBinary = getBundledBinary(app);
                installStagedBinary(staged, bundledBinary);
                copyCompatibleBinary(bundledBinary, getDestination(app));
                android.content.SharedPreferences.Editor preferences = app.getSharedPreferences(VERSION_PREFS, Context.MODE_PRIVATE).edit();
                for (Integer api : compatibleApis) preferences.putString("api_" + api, "bundled");
                preferences.apply();
                return getDestination(app);
            } finally {
                staged.delete();
            }
        }
    }

    public static boolean isInstalled(Context context) {
        File binary = getDestination(context);
        return binary.isFile() && binary.canExecute() && binary.length() > 1024 * 1024;
    }

    public static File install(Context context) throws Exception {
        synchronized (LOCK) {
            ensureNotInUse();
            File bundled = getStagingFile(context, "aapt2.bundled.new");
            File staged = getStagingFile(context, "aapt2.release.new");
            File archive = new File(context.getCacheDir(), "aapt2-release.zip.part");
            File validationJar = getValidationPlatformJar();
            Exception bundledError = null;
            try {
                try {
                    extractBundledBinary(context, bundled);
                    BinaryResult startup = runBinary(bundled, new String[]{"version"}, 15L);
                    if (!startup.success) {
                        throw new IllegalStateException("The bundled AAPT2 binary could not start on this device.\n" + startup.output);
                    }
                    if (validationJar != null && !isCompatible(context, bundled, validationJar)) {
                        throw new IllegalStateException("The bundled AAPT2 binary cannot read Android "
                                + getApiLevel(validationJar) + ".");
                    }
                    ensureNotInUse();
                    installStagedBinary(bundled, getDestination(context));
                    return getDestination(context);
                } catch (Exception error) {
                    bundledError = error;
                } finally {
                    bundled.delete();
                }

                try {
                    downloadReleaseBinary(context, archive, staged);
                    BinaryResult startup = runBinary(staged, new String[]{"version"}, 15L);
                    if (!startup.success) {
                        throw new IllegalStateException("The downloaded AAPT2 binary could not start on this device.\n" + startup.output);
                    }
                    if (validationJar != null && !isCompatible(context, staged, validationJar)) {
                        throw new IllegalStateException("The downloaded AAPT2 could not read Android "
                                + getApiLevel(validationJar) + ". Check the platform JAR or try a newer AAPT2 release.");
                    }
                    ensureNotInUse();
                    installStagedBinary(staged, getDestination(context));
                    return getDestination(context);
                } catch (Exception error) {
                    if (bundledError != null) error.addSuppressed(bundledError);
                    throw error;
                }
            } finally {
                archive.delete();
                staged.delete();
                bundled.delete();
            }
        }
    }

    public static File importBinary(Context context, InputStream source) throws Exception {
        if (source == null) throw new IllegalArgumentException("No AAPT2 binary was selected.");
        synchronized (LOCK) {
            ensureNotInUse();
            File staged = getStagingFile(context, "aapt2.import.new");
            if (staged.exists() && !staged.delete()) {
                throw new IllegalStateException("Could not prepare the temporary AAPT2 file.");
            }
            try (InputStream input = new BufferedInputStream(source);
                 FileOutputStream output = new FileOutputStream(staged)) {
                copy(input, output, 25L * 1024L * 1024L);
                output.getFD().sync();
            } catch (Exception error) {
                staged.delete();
                throw error;
            }

            try {
                if (staged.length() <= 1024L * 1024L) {
                    throw new IllegalArgumentException("The selected AAPT2 binary is too small or incomplete.");
                }
                Os.chmod(staged.getAbsolutePath(), 0700);
                BinaryResult version = runBinary(staged, new String[]{"version"}, 15L);
                if (!version.success) {
                    throw new IllegalArgumentException("The selected file is not a working AAPT2 executable.\n" + version.output);
                }
                File validationJar = getValidationPlatformJar();
                if (validationJar != null && !isCompatible(context, staged, validationJar)) {
                    throw new IllegalArgumentException("The selected AAPT2 binary cannot read installed Android API "
                            + getApiLevel(validationJar) + ".");
                }
                ensureNotInUse();
                installStagedBinary(staged, getDestination(context));
                return getDestination(context);
            } finally {
                staged.delete();
            }
        }
    }

    public static void deleteInstalled(Context context) throws Exception {
        synchronized (LOCK) {
            if (ACTIVE_BUILDS.get() > 0) {
                throw new IllegalStateException("AAPT2 is currently being used by an active resource build.");
            }
            File binary = getDestination(context);
            if (binary.exists() && !binary.delete()) {
                throw new IllegalStateException("Could not remove the installed AAPT2 binary.");
            }
            File legacyBinary = new File(context.getCacheDir(), "aapt2");
            if (legacyBinary.exists()) legacyBinary.delete();
            File[] markers = context.getCacheDir().listFiles();
            if (markers != null) {
                for (File marker : markers) {
                    if (marker.getName().startsWith("aapt2-compatible-")) marker.delete();
                }
            }
        }
    }

    public static void beginBuildUse() {
        synchronized (LOCK) {
            ACTIVE_BUILDS.incrementAndGet();
        }
    }

    public static void endBuildUse() {
        synchronized (LOCK) {
            ACTIVE_BUILDS.updateAndGet(value -> Math.max(0, value - 1));
        }
    }

    private static void ensureNotInUse() {
        if (ACTIVE_BUILDS.get() > 0) {
            throw new IllegalStateException("AAPT2 cannot be replaced while an active resource build is using it.");
        }
    }

    public static File ensureCompatible(Context context, File androidJar) throws Exception {
        if (!AndroidSdkPlatformManager.isValidPlatformJar(androidJar)) {
            throw new IllegalStateException("The Android platform JAR is not a readable SDK archive or its resources.arsc is missing.");
        }

        synchronized (LOCK) {
            File destination = getDestination(context);
            int apiLevel = getApiLevel(androidJar);
            String preferredVersion = apiLevel > 0 ? getSelectedVersion(context, apiLevel) : "";
            if ("bundled".equals(preferredVersion)) {
                File bundledPreferred = getBundledBinary(context);
                if (isCompatible(context, bundledPreferred, androidJar)) {
                    copyCompatibleBinary(bundledPreferred, destination);
                    return destination;
                }
                context.getSharedPreferences(VERSION_PREFS, Context.MODE_PRIVATE).edit()
                        .remove("api_" + apiLevel).apply();
                preferredVersion = "";
            } else if (!preferredVersion.isEmpty()) {
                File preferred = getVersionBinary(context, preferredVersion);
                if (isCompatible(context, preferred, androidJar)) {
                    copyCompatibleBinary(preferred, destination);
                    return destination;
                }
            }

            List<String> installedVersions = getInstalledVersions(context);
            for (String version : installedVersions) {
                if (version.equals(preferredVersion)) continue;
                File candidate = getVersionBinary(context, version);
                if (isCompatible(context, candidate, androidJar)) {
                    if (apiLevel > 0) context.getSharedPreferences(VERSION_PREFS, Context.MODE_PRIVATE)
                            .edit().putString("api_" + apiLevel, version).apply();
                    copyCompatibleBinary(candidate, destination);
                    return destination;
                }
            }

            if (isCompatible(context, destination, androidJar)) return destination;
            ensureNotInUse();

            File bundled = getStagingFile(context, "aapt2.bundled.new");
            try {
                extractBundledBinary(context, bundled);
                if (isCompatible(context, bundled, androidJar)) {
                    ensureNotInUse();
                    installStagedBinary(bundled, destination);
                    return destination;
                }
            } catch (Exception ignored) {
            } finally {
                bundled.delete();
            }

            File staged = getStagingFile(context, "aapt2.release.new");
            File archive = new File(context.getCacheDir(), "aapt2-release.zip.part");
            try {
                downloadReleaseBinary(context, archive, staged);
                if (!isCompatible(context, staged, androidJar)) {
                    throw new IllegalStateException("No installed AAPT2 release can read Android API " + apiLevel
                            + ". Download a different AAPT2 version from Build Tools → AAPT2 Versions.");
                }
                ensureNotInUse();
                installStagedBinary(staged, destination);
                return destination;
            } finally {
                archive.delete();
                staged.delete();
            }
        }
    }

    private static void copyCompatibleBinary(File source, File destination) throws Exception {
        if (source == null || !source.isFile()) throw new IllegalStateException("The selected AAPT2 executable is missing.");
        if (source.getAbsolutePath().equals(destination.getAbsolutePath())) return;
        ensureNotInUse();
        File staged = new File(destination.getParentFile(), "aapt2.selected.new");
        try {
            copyFile(source, staged);
            Os.chmod(staged.getAbsolutePath(), 0700);
            BinaryResult startup = runBinary(staged, new String[]{"version"}, 15L);
            if (!startup.success) throw new IllegalStateException("Selected AAPT2 failed its startup check.\n" + startup.output);
            installStagedBinary(staged, destination);
        } finally {
            staged.delete();
        }
    }


    private static File getValidationPlatformJar() {
        File api36 = AndroidSdkPlatformManager.getPlatformJar(36);
        if (AndroidSdkPlatformManager.isValidPlatformJar(api36)) return api36;
        List<Integer> installed = AndroidSdkPlatformManager.getInstalledApiLevels();
        for (Integer apiLevel : installed) {
            File jar = AndroidSdkPlatformManager.getPlatformJar(apiLevel);
            if (AndroidSdkPlatformManager.isValidPlatformJar(jar)) return jar;
        }
        return null;
    }

    private static int getApiLevel(File jar) {
        String name = jar == null ? "" : jar.getName();
        if (name.matches("android-\\d+\\.jar")) {
            try {
                return Integer.parseInt(name.substring(8, name.length() - 4));
            } catch (NumberFormatException ignored) {
            }
        }
        return -1;
    }

    private static boolean isCompatible(Context context, File binary, File androidJar) {
        if (binary == null || !binary.isFile() || !binary.canExecute() || binary.length() <= 1024 * 1024) return false;
        if (!AndroidSdkPlatformManager.isValidPlatformJar(androidJar)) return false;

        File marker = getCompatibilityMarker(context, binary, androidJar);
        if (marker.isFile()) return true;

        BinaryResult result = runBinary(binary,
                new String[]{"dump", "resources", androidJar.getAbsolutePath()}, PLATFORM_TEST_TIMEOUT_SECONDS);
        if (!result.success) return false;
        try {
            if (!marker.createNewFile() && !marker.isFile()) return false;
            File[] markers = context.getCacheDir().listFiles();
            if (markers != null) {
                for (File file : markers) {
                    if (file.getName().startsWith("aapt2-compatible-") && !file.equals(marker)) file.delete();
                }
            }
        } catch (Exception ignored) {
        }
        return true;
    }

    private static File getCompatibilityMarker(Context context, File binary, File androidJar) {
        String fingerprint = binary.length() + "-" + binary.lastModified()
                + "-" + androidJar.length() + "-" + androidJar.lastModified();
        return new File(context.getCacheDir(), "aapt2-compatible-" + fingerprint + ".ok");
    }

    private static void extractBundledBinary(Context context, File destination) throws Exception {
        if (destination.exists() && !destination.delete()) {
            throw new IllegalStateException("Could not prepare the temporary AAPT2 file.");
        }
        String asset = getSupportedAsset(context);
        try (InputStream input = new BufferedInputStream(context.getAssets().open(asset));
             FileOutputStream output = new FileOutputStream(destination)) {
            copy(input, output, MAX_ARCHIVE_SIZE);
            output.getFD().sync();
        }
        if (destination.length() <= 1024 * 1024) {
            destination.delete();
            throw new IllegalStateException("The bundled AAPT2 binary is incomplete.");
        }
        Os.chmod(destination.getAbsolutePath(), 0700);
    }

    private static void downloadReleaseBinary(Context context, File archive, File destination) throws Exception {
        String architecture = getReleaseArchitecture();
        String url = RELEASE_BASE_URL + "android-sdk-tools-static-" + architecture + ".zip";
        downloadReleaseBinary(url, archive, destination);
    }

    private static void downloadReleaseBinary(String url, File archive, File destination) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT);
        connection.setReadTimeout(READ_TIMEOUT);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "SketchwareNeo-BuildTools");
        try {
            connection.connect();
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("AAPT2 download failed: HTTP " + connection.getResponseCode());
            }
            long contentLength = connection.getContentLengthLong();
            if (contentLength > MAX_ARCHIVE_SIZE) {
                throw new IllegalStateException("The AAPT2 release archive is larger than the allowed download size.");
            }
            try (InputStream input = new BufferedInputStream(connection.getInputStream());
                 FileOutputStream output = new FileOutputStream(archive)) {
                copy(input, output, MAX_ARCHIVE_SIZE);
                output.getFD().sync();
            }
        } finally {
            connection.disconnect();
        }

        if (archive.length() < 1024 * 1024) {
            throw new IllegalStateException("The downloaded AAPT2 release archive is incomplete.");
        }
        extractAapt2(archive, destination);
        Os.chmod(destination.getAbsolutePath(), 0700);
        BinaryResult version = runBinary(destination, new String[]{"version"}, 15L);
        if (!version.success) {
            throw new IllegalStateException("The downloaded AAPT2 executable failed its startup check.\n" + version.output);
        }
    }

    private static String getReleaseArchitecture() {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis != null) {
            for (String abi : abis) {
                if ("arm64-v8a".equals(abi)) return "aarch64";
                if ("armeabi-v7a".equals(abi) || "armeabi".equals(abi)) return "arm";
                if ("x86_64".equals(abi)) return "x86_64";
                if ("x86".equals(abi)) return "i686";
            }
        }
        throw new IllegalStateException("No compatible AAPT2 binary is published for this device architecture.");
    }

    private static void extractAapt2(File archive, File destination) throws Exception {
        if (destination.exists() && !destination.delete()) {
            throw new IllegalStateException("Could not prepare the downloaded AAPT2 file.");
        }
        try (ZipInputStream input = new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
            ZipEntry entry;
            byte[] buffer = new byte[65536];
            while ((entry = input.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');
                if (entry.isDirectory() || !"build-tools/aapt2".equals(name)) continue;
                try (FileOutputStream output = new FileOutputStream(destination)) {
                    int count;
                    long extracted = 0;
                    while ((count = input.read(buffer)) != -1) {
                        extracted += count;
                        if (extracted > 25L * 1024L * 1024L) {
                            throw new IllegalStateException("The AAPT2 executable in the release archive is unexpectedly large.");
                        }
                        output.write(buffer, 0, count);
                    }
                    output.getFD().sync();
                }
                break;
            }
        }
        if (!destination.isFile() || destination.length() <= 1024 * 1024) {
            destination.delete();
            throw new IllegalStateException("The AAPT2 executable was not found in the release archive.");
        }
    }

    private static void installStagedBinary(File staged, File destination) throws Exception {
        if (!staged.isFile() || staged.length() <= 1024 * 1024) {
            throw new IllegalStateException("The temporary AAPT2 binary is incomplete.");
        }
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IllegalStateException("Could not create the persistent AAPT2 runtime directory.");
        }
        Os.chmod(staged.getAbsolutePath(), 0700);
        Os.rename(staged.getAbsolutePath(), destination.getAbsolutePath());
        Os.chmod(destination.getAbsolutePath(), 0700);
        if (!destination.isFile() || !destination.canExecute() || destination.length() <= 1024 * 1024) {
            throw new IllegalStateException("The installed AAPT2 binary failed validation.");
        }
    }

    private static BinaryResult runBinary(File binary, String[] arguments, long timeoutSeconds) {
        File output = new File(binary.getParentFile(), "aapt2-check-" + Thread.currentThread().getId() + ".log");
        try {
            List<String> command = new ArrayList<>();
            command.add(binary.getAbsolutePath());
            for (String argument : arguments) command.add(argument);
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(output)
                    .start();
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return new BinaryResult(false, "AAPT2 check timed out after " + timeoutSeconds + " seconds.");
            }
            int exitCode = process.exitValue();
            return new BinaryResult(exitCode == 0, readOutput(output));
        } catch (Exception error) {
            return new BinaryResult(false, error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
        } finally {
            output.delete();
        }
    }

    private static String readOutput(File output) {
        if (output == null || !output.isFile()) return "";
        StringBuilder result = new StringBuilder();
        try (InputStream input = new FileInputStream(output)) {
            byte[] buffer = new byte[1024];
            int count;
            while ((count = input.read(buffer)) != -1 && result.length() < 4096) {
                int remaining = 4096 - result.length();
                result.append(new String(buffer, 0, Math.min(count, remaining), StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
        }
        return result.toString().trim();
    }

    private static void copy(InputStream input, FileOutputStream output, long maxSize) throws Exception {
        byte[] buffer = new byte[65536];
        long total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > maxSize) throw new IllegalStateException("The downloaded file exceeds the allowed size.");
            output.write(buffer, 0, count);
        }
    }

    private static final class BinaryResult {
        final boolean success;
        final String output;

        BinaryResult(boolean success, String output) {
            this.success = success;
            this.output = output;
        }
    }
}
