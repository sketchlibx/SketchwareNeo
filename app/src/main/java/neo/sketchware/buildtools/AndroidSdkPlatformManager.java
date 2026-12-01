package neo.sketchware.buildtools;

import android.content.Context;
import android.system.Os;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipFile;

import mod.jbk.build.BuiltInLibraries;

public final class AndroidSdkPlatformManager {
    private static final String REPOSITORY_URL = "https://dl.google.com/android/repository/repository2-3.xml";
    private static final int CONNECT_TIMEOUT = 20000;
    private static final int READ_TIMEOUT = 30000;
    private static final long MAX_PLATFORM_ARCHIVE_SIZE = 300L * 1024L * 1024L;
    private static final long MAX_ANDROID_JAR_SIZE = 250L * 1024L * 1024L;
    private static final ConcurrentHashMap<String, AtomicInteger> ACTIVE_PLATFORMS = new ConcurrentHashMap<>();
    private static final Object PLATFORM_LOCK = new Object();

    private AndroidSdkPlatformManager() {
    }

    public interface Callback {
        void onProgress(String message, int progress);
        void onSuccess(int apiLevel, File androidJar);
        void onError(String message, Throwable error);
    }

    public static final class PlatformPackage {
        public final int apiLevel;
        public final String url;
        public final String checksum;
        public final String checksumType;

        PlatformPackage(int apiLevel, String url, String checksum, String checksumType) {
            this.apiLevel = apiLevel;
            this.url = url;
            this.checksum = checksum;
            this.checksumType = checksumType;
        }

        @Override
        public String toString() {
            return "Android " + apiLevel;
        }
    }

    public static List<Integer> getInstalledApiLevels() {
        File[] files = BuiltInLibraries.EXTRACTED_COMPILE_ASSETS_PATH.listFiles();
        List<Integer> versions = new ArrayList<>();
        if (files == null) return versions;
        for (File file : files) {
            String name = file.getName();
            if (file.isFile() && name.startsWith("android-") && name.endsWith(".jar")) {
                try {
                    int api = Integer.parseInt(name.substring(8, name.length() - 4));
                    if (api >= 21 && isValidPlatformJar(file)) versions.add(api);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        Collections.sort(versions, Comparator.reverseOrder());
        return versions;
    }

    public static File getPlatformJar(int apiLevel) {
        return new File(BuiltInLibraries.EXTRACTED_COMPILE_ASSETS_PATH, "android-" + apiLevel + ".jar");
    }

    public static boolean isPlatformInstalled(int apiLevel) {
        File jar = getPlatformJar(apiLevel);
        return isValidPlatformJar(jar);
    }

    public static void beginPlatformUse(File jar) {
        int apiLevel = getApiLevel(jar);
        if (apiLevel < 21) return;
        String key = getPlatformJar(apiLevel).getAbsolutePath();
        synchronized (PLATFORM_LOCK) {
            ACTIVE_PLATFORMS.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet();
        }
    }

    public static void endPlatformUse(File jar) {
        int apiLevel = getApiLevel(jar);
        if (apiLevel < 21) return;
        String key = getPlatformJar(apiLevel).getAbsolutePath();
        synchronized (PLATFORM_LOCK) {
            AtomicInteger count = ACTIVE_PLATFORMS.get(key);
            if (count == null) return;
            if (count.decrementAndGet() <= 0) ACTIVE_PLATFORMS.remove(key, count);
        }
    }

    private static void ensurePlatformNotInUse(int apiLevel) {
        String key = getPlatformJar(apiLevel).getAbsolutePath();
        AtomicInteger count = ACTIVE_PLATFORMS.get(key);
        if (count != null && count.get() > 0) {
            throw new IllegalStateException("Android API " + apiLevel
                    + " is currently being used by an active build and cannot be replaced or removed.");
        }
    }

    private static int getApiLevel(File jar) {
        if (jar == null) return -1;
        String name = jar.getName();
        if (!name.matches("android-\\d+\\.jar")) return -1;
        try {
            return Integer.parseInt(name.substring(8, name.length() - 4));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static boolean isValidPlatformJar(File jar) {
        if (jar == null || !jar.isFile() || !jar.canRead() || jar.length() < 1024 * 1024) return false;
        try (ZipFile zip = new ZipFile(jar)) {
            ZipEntry manifest = zip.getEntry("android/Manifest.class");
            ZipEntry activity = zip.getEntry("android/app/Activity.class");
            ZipEntry bundle = zip.getEntry("android/os/Bundle.class");
            ZipEntry resources = zip.getEntry("resources.arsc");
            if (manifest == null || activity == null || bundle == null || resources == null || resources.getSize() < 12) {
                return false;
            }
            try (InputStream input = zip.getInputStream(resources)) {
                int typeLow = input.read();
                int typeHigh = input.read();
                int headerSizeLow = input.read();
                int headerSizeHigh = input.read();
                return typeLow == 0x02 && typeHigh == 0x00
                        && headerSizeLow == 0x0c && headerSizeHigh == 0x00;
            }
        } catch (Exception ignored) {
            return false;
        }
    }

    public static List<PlatformPackage> fetchAvailablePlatforms() throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(REPOSITORY_URL).openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT);
        connection.setReadTimeout(READ_TIMEOUT);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "SketchwareNeo/BuildTools");

        try {
            connection.connect();
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("Android SDK repository returned HTTP " + responseCode);
            }

            List<PlatformPackage> result = new ArrayList<>();
            try (InputStream stream = new BufferedInputStream(connection.getInputStream())) {
                XmlPullParser parser = Xml.newPullParser();
                parser.setInput(stream, "UTF-8");
                int event;
                int packageApi = -1;
                boolean inComplete = false;
                String archiveUrl = null;
                String checksum = null;
                String checksumType = "sha1";
                while ((event = parser.next()) != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        String tag = parser.getName();
                        if ("remotePackage".equals(tag)) {
                            String path = parser.getAttributeValue(null, "path");
                            packageApi = parsePlatformApi(path);
                            archiveUrl = null;
                            checksum = null;
                            checksumType = "sha1";
                        } else if (packageApi >= 21 && "complete".equals(tag)) {
                            inComplete = true;
                        } else if (inComplete && "url".equals(tag)) {
                            archiveUrl = parser.nextText().trim();
                        } else if (inComplete && "checksum".equals(tag)) {
                            checksumType = parser.getAttributeValue(null, "type");
                            checksum = parser.nextText().trim();
                        }
                    } else if (event == XmlPullParser.END_TAG) {
                        String tag = parser.getName();
                        if ("complete".equals(tag)) inComplete = false;
                        if ("remotePackage".equals(tag)) {
                            if (packageApi >= 21 && archiveUrl != null && !archiveUrl.isEmpty()) {
                                if (archiveUrl.startsWith("http://")) {
                                    throw new SecurityException("The Android SDK repository returned an insecure archive URL.");
                                }
                                String resolvedUrl = archiveUrl.startsWith("https://")
                                        ? archiveUrl
                                        : "https://dl.google.com/android/repository/" + archiveUrl;
                                result.add(new PlatformPackage(packageApi, resolvedUrl, checksum, checksumType));
                            }
                            packageApi = -1;
                        }
                    }
                }
            }
            result.sort((left, right) -> Integer.compare(right.apiLevel, left.apiLevel));
            List<PlatformPackage> unique = new ArrayList<>();
            java.util.Set<Integer> seenLevels = new java.util.HashSet<>();
            for (PlatformPackage candidate : result) {
                if (seenLevels.add(candidate.apiLevel)) unique.add(candidate);
            }
            return unique;
        } finally {
            connection.disconnect();
        }
    }

    private static int parsePlatformApi(String path) {
        if (path == null || !path.startsWith("platforms;android-")) return -1;
        try {
            return Integer.parseInt(path.substring("platforms;android-".length()));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static void downloadPlatform(Context context, PlatformPackage platform, Callback callback) {
        Context appContext = context.getApplicationContext();
        new Thread(() -> {
            File downloadFile = new File(appContext.getCacheDir(), "platform-" + platform.apiLevel + ".zip.part");
            File tempDir = new File(appContext.getCacheDir(), "platform-" + platform.apiLevel + "-extract");
            try {
                callback.onProgress("Downloading Android " + platform.apiLevel + " platform...", 0);
                HttpURLConnection connection = (HttpURLConnection) new URL(platform.url).openConnection();
                try {
                    connection.setConnectTimeout(CONNECT_TIMEOUT);
                    connection.setReadTimeout(READ_TIMEOUT);
                    connection.setInstanceFollowRedirects(true);
                    connection.setRequestProperty("User-Agent", "SketchwareNeo/BuildTools");
                    connection.connect();
                    int responseCode = connection.getResponseCode();
                    if (responseCode != HttpURLConnection.HTTP_OK) {
                        throw new IllegalStateException("Platform download failed: HTTP " + responseCode);
                    }
                    long total = connection.getContentLengthLong();
                    if (total > MAX_PLATFORM_ARCHIVE_SIZE) {
                        throw new IllegalStateException("The Android SDK archive exceeds the 300 MB download limit.");
                    }
                    try (InputStream input = new BufferedInputStream(connection.getInputStream());
                         FileOutputStream output = new FileOutputStream(downloadFile)) {
                        byte[] buffer = new byte[65536];
                        long copied = 0;
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            copied += count;
                            if (copied > MAX_PLATFORM_ARCHIVE_SIZE) {
                                throw new IllegalStateException("The Android SDK archive exceeds the 300 MB download limit.");
                            }
                            output.write(buffer, 0, count);
                            int progress = total > 0 ? (int) Math.min(90, copied * 90L / total) : 0;
                            callback.onProgress("Downloading Android " + platform.apiLevel + " platform...", progress);
                        }
                        output.getFD().sync();
                    }
                } finally {
                    connection.disconnect();
                }
                if (downloadFile.length() < 1024 * 1024) throw new IllegalStateException("The downloaded platform archive is incomplete.");
                verifyChecksum(downloadFile, platform.checksum, platform.checksumType);
                callback.onProgress("Extracting android.jar...", 92);
                if (tempDir.exists()) deleteRecursively(tempDir);
                if (!tempDir.mkdirs() && !tempDir.isDirectory()) throw new IllegalStateException("Could not create extraction directory.");
                File extractedJar = extractAndroidJar(downloadFile, tempDir);
                if (!isValidPlatformJar(extractedJar)) {
                    throw new IllegalStateException("The SDK archive contains an invalid android.jar or a missing Android resource table.");
                }
                File destination = getPlatformJar(platform.apiLevel);
                File parent = destination.getParentFile();
                if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
                    throw new IllegalStateException("Could not prepare the SDK platform directory.");
                }
                File staged = new File(parent, destination.getName() + ".new");
                if (staged.exists() && !staged.delete()) {
                    throw new IllegalStateException("Could not clear the previous temporary SDK platform file.");
                }
                copyFile(extractedJar, staged);
                if (!isValidPlatformJar(staged)) {
                    staged.delete();
                    throw new IllegalStateException("The extracted Android platform JAR failed integrity validation.");
                }
                try {
                    synchronized (PLATFORM_LOCK) {
                        ensurePlatformNotInUse(platform.apiLevel);
                        Os.rename(staged.getAbsolutePath(), destination.getAbsolutePath());
                    }
                } catch (Exception error) {
                    staged.delete();
                    throw error;
                }
                if (!isValidPlatformJar(destination)) {
                    throw new IllegalStateException("The installed Android platform JAR failed validation.");
                }
                callback.onProgress("Android " + platform.apiLevel + " platform installed.", 100);
                callback.onSuccess(platform.apiLevel, destination);
            } catch (Throwable error) {
                downloadFile.delete();
                callback.onError(error.getMessage() == null ? "Android platform installation failed." : error.getMessage(), error);
            } finally {
                downloadFile.delete();
                deleteRecursively(tempDir);
            }
        }, "AndroidSdkPlatformDownload").start();
    }


    public static File importPlatformJar(InputStream source, int apiLevel) throws Exception {
        if (source == null) throw new IllegalArgumentException("No Android platform JAR was selected.");
        if (apiLevel < 21 || apiLevel > 100) throw new IllegalArgumentException("Enter a valid Android API level.");

        File destination = getPlatformJar(apiLevel);
        File parent = destination.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            throw new IllegalStateException("Could not prepare the Android SDK platform directory.");
        }

        File staged = new File(parent, destination.getName() + ".importing");
        if (staged.exists() && !staged.delete()) {
            throw new IllegalStateException("Could not clear the previous import temporary file.");
        }

        try (InputStream input = new BufferedInputStream(source);
             FileOutputStream output = new FileOutputStream(staged)) {
            byte[] buffer = new byte[65536];
            long total = 0;
            int count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > 200L * 1024L * 1024L) {
                    throw new IllegalStateException("The selected platform JAR exceeds the 200 MB import limit.");
                }
                output.write(buffer, 0, count);
            }
            output.getFD().sync();
        } catch (Exception error) {
            staged.delete();
            throw error;
        }

        if (!isValidPlatformJar(staged)) {
            staged.delete();
            throw new IllegalArgumentException("The selected file is not a valid Android platform android.jar.");
        }
        try {
            synchronized (PLATFORM_LOCK) {
                ensurePlatformNotInUse(apiLevel);
                Os.rename(staged.getAbsolutePath(), destination.getAbsolutePath());
            }
        } catch (Exception error) {
            staged.delete();
            throw error;
        }
        if (!isValidPlatformJar(destination)) {
            destination.delete();
            throw new IllegalStateException("The imported Android platform failed its final validation.");
        }
        return destination;
    }

    public static void deletePlatform(int apiLevel) throws Exception {
        if (apiLevel == 36) {
            throw new IllegalStateException("Android API 36 is protected because new Sketchware Neo projects currently use it by default.");
        }
        synchronized (PLATFORM_LOCK) {
            ensurePlatformNotInUse(apiLevel);
            File platform = getPlatformJar(apiLevel);
            if (!platform.exists()) return;
            if (!platform.isFile() || !platform.delete()) {
                throw new IllegalStateException("Could not remove Android API " + apiLevel + ".");
            }
        }
    }

    private static File extractAndroidJar(File archive, File destination) throws Exception {
        try (ZipInputStream input = new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
            ZipEntry entry;
            byte[] buffer = new byte[65536];
            while ((entry = input.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');
                if (entry.isDirectory() || !name.endsWith("/android.jar") && !"android.jar".equals(name)) continue;
                File file = new File(destination, "android.jar");
                long extractedBytes = 0;
                try (BufferedOutputStream output = new BufferedOutputStream(new FileOutputStream(file))) {
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        extractedBytes += count;
                        if (extractedBytes > MAX_ANDROID_JAR_SIZE) {
                            throw new IllegalStateException("The extracted android.jar exceeds the 250 MB safety limit.");
                        }
                        output.write(buffer, 0, count);
                    }
                }
                return file;
            }
        }
        return null;
    }

    private static void verifyChecksum(File file, String expected, String type) throws Exception {
        if (expected == null || expected.isEmpty()) return;
        String algorithm = "sha256".equalsIgnoreCase(type) ? "SHA-256" : "SHA-1";
        MessageDigest digest = MessageDigest.getInstance(algorithm);
        try (InputStream input = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder actual = new StringBuilder();
        for (byte value : digest.digest()) actual.append(String.format(Locale.US, "%02x", value & 0xff));
        if (!actual.toString().equalsIgnoreCase(expected)) throw new SecurityException("Android SDK platform checksum verification failed.");
    }

    private static void copyFile(File source, File destination) throws Exception {
        try (InputStream input = new BufferedInputStream(new FileInputStream(source));
             FileOutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.getFD().sync();
        }
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteRecursively(child);
        file.delete();
    }
}
