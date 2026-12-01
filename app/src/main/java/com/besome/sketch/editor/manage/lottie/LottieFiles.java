package com.besome.sketch.editor.manage.lottie;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import org.json.JSONObject;

import com.airbnb.lottie.LottieComposition;
import com.airbnb.lottie.LottieCompositionFactory;
import com.airbnb.lottie.LottieResult;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import a.a.a.wq;
import pro.sketchware.utility.FileUtil;

/** Shared locations and safe file operations for Lottie animation JSON files. */
public final class LottieFiles {
    private static final String INDEX_FILE = ".lottie-resources.enc";
    private static final String KEY_PREFIX = "sketchware_lottie_";
    private static final int MAX_FILE_SIZE = 20 * 1024 * 1024;

    private LottieFiles() { }

    public static File collectionDirectory() {
        return new File(wq.a() + File.separator + "lottie" + File.separator + "data");
    }

    /** User-editable project resources use the same per-project resource layout as other managers. */
    public static File projectDirectory(String scId) {
        if (!isSafeProjectId(scId)) return null;
        File directory = projectDirectoryRaw(scId);
        if (!directory.exists() && !directory.mkdirs()) return directory;
        migrateLegacyFiles(scId, directory);
        syncProjectFilesToBuildAssets(scId, directory);
        return directory;
    }

    private static boolean isSafeProjectId(String scId) {
        return scId != null && scId.matches("[A-Za-z0-9_-]{1,128}");
    }

    private static File projectDirectoryRaw(String scId) {
        return new File(FileUtil.getExternalStorageDir(), ".sketchware/resources/lottie/" + scId);
    }

    /** Existing LottieAnimationView references still resolve from the build assets directory. */
    public static File legacyProjectDirectory(String scId) {
        if (!isSafeProjectId(scId)) return null;
        return new File(FileUtil.getExternalStorageDir(), ".sketchware/data/" + scId + "/files/assets/lottie");
    }

    private static void migrateLegacyFiles(String scId, File destination) {
        File legacy = legacyProjectDirectory(scId);
        if (legacy == null || !legacy.isDirectory()) return;
        for (File oldFile : list(legacy)) {
            File target = new File(destination, oldFile.getName());
            if (!target.isFile()) {
                try (FileInputStream input = new FileInputStream(oldFile)) {
                    copy(input, target);
                } catch (IOException ignored) {
                    continue;
                }
            }
            try {
                JSONObject index = readIndex(scId, destination);
                if (!index.has(target.getName())) {
                    index.put(target.getName(), baseName(target.getName()));
                    writeIndex(scId, destination, index);
                }
            } catch (Exception ignored) {
                // The JSON animation remains usable even if its optional display-name index cannot be read.
            }
        }
    }

    private static void syncProjectFilesToBuildAssets(String scId, File sourceDirectory) {
        File legacy = legacyProjectDirectory(scId);
        if (legacy == null || (!legacy.exists() && !legacy.mkdirs())) return;
        for (File source : list(sourceDirectory)) {
            File target = new File(legacy, source.getName());
            if (target.isFile() && target.length() == source.length()
                    && target.lastModified() >= source.lastModified()) continue;
            try (FileInputStream input = new FileInputStream(source)) {
                copy(input, target);
                // Keep source timestamps stable enough for the next synchronization check.
                target.setLastModified(source.lastModified());
            } catch (IOException ignored) {
            }
        }
    }

    public static boolean isSupported(File file) {
        return file != null && file.isFile() && file.length() > 0 && file.length() <= MAX_FILE_SIZE
                && file.getName().toLowerCase(Locale.ROOT).endsWith(".json");
    }

    /**
     * Parses the document with Lottie's own composition parser. This rejects plain JSON files
     * that are not actually Lottie animation documents.
     * Call from a worker thread because parsing can be expensive for larger animations.
     */
    public static boolean isValidAnimation(File file) {
        if (!isSupported(file)) return false;
        try (FileInputStream input = new FileInputStream(file)) {
            LottieResult<LottieComposition> result =
                    LottieCompositionFactory.fromJsonInputStreamSync(input, null);
            return result != null && result.getValue() != null;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static ArrayList<File> list(File directory) {
        ArrayList<File> files = new ArrayList<>();
        if (directory == null || !directory.isDirectory()) return files;
        File[] children = directory.listFiles();
        if (children == null) return files;
        Arrays.sort(children, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        for (File file : children) if (isSupported(file)) files.add(file);
        return files;
    }

    public static String safeFileName(String name) {
        if (name == null) return "animation.json";
        String safe = name.trim().replaceAll("[^A-Za-z0-9._-]", "_");
        if (safe.isEmpty()) safe = "animation";
        if (!safe.toLowerCase(Locale.ROOT).endsWith(".json")) safe += ".json";
        return safe;
    }

    public static File uniqueFile(File directory, String name) throws IOException {
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Unable to create Lottie folder");
        }
        String safe = safeFileName(name);
        File destination = new File(directory, safe);
        if (!destination.exists()) return destination;
        String base = safe.substring(0, safe.length() - 5);
        for (int index = 2; index < 10000; index++) {
            destination = new File(directory, base + "_" + index + ".json");
            if (!destination.exists()) return destination;
        }
        throw new IOException("Could not create a unique animation filename");
    }

    public static void copy(InputStream input, File destination) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Unable to create animation directory");
        }
        long copied = 0L;
        try (InputStream in = input; FileOutputStream out = new FileOutputStream(destination)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                copied += count;
                if (copied > MAX_FILE_SIZE) throw new IOException("Animation files must not exceed 20 MB");
                out.write(buffer, 0, count);
            }
            out.flush();
        } catch (IOException error) {
            destination.delete();
            throw error;
        }
    }

    public static void replace(File source, File destination) throws IOException {
        if (source == null || !source.isFile()) throw new IOException("Animation source was not found");
        if (destination == null) throw new IOException("No destination folder is available");
        if (source.getCanonicalFile().equals(destination.getCanonicalFile())) return;
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("Unable to create animation directory");
        File temporary = new File(parent, destination.getName() + ".tmp");
        try (FileInputStream input = new FileInputStream(source)) {
            copy(input, temporary);
        }
        if (destination.exists() && !destination.delete()) {
            temporary.delete();
            throw new IOException("Unable to replace the existing animation");
        }
        if (!temporary.renameTo(destination)) {
            try (FileInputStream input = new FileInputStream(temporary)) {
                copy(input, destination);
            }
            temporary.delete();
        }
    }

    public static File copyToProject(File source, String scId) throws IOException {
        if (!isSupported(source)) throw new IOException("Unsupported animation file");
        File directory = projectDirectory(scId);
        if (directory == null) throw new IOException("No active project");
        File target = uniqueFile(directory, source.getName());
        try (FileInputStream input = new FileInputStream(source)) {
            copy(input, target);
        }
        saveDisplayName(scId, target.getName(), baseName(target.getName()));
        syncProjectFileToBuildAssets(scId, target);
        return target;
    }

    public static void replaceProjectFile(File source, File destination, String scId) throws IOException {
        if (!isSupported(source) || destination == null) throw new IOException("Unsupported animation file");
        replace(source, destination);
        syncProjectFileToBuildAssets(scId, destination);
    }

    /** Removes a project animation and all references used by the encrypted index/build assets. */
    public static boolean deleteProjectFile(String scId, File file) throws IOException {
        if (!isSafeProjectId(scId) || file == null) return false;
        File directory = projectDirectoryRaw(scId);
        if (!isChildOf(directory, file)) return false;
        if (file.exists() && !file.delete()) return false;

        File legacyDirectory = legacyProjectDirectory(scId);
        if (legacyDirectory != null) {
            File legacy = new File(legacyDirectory, file.getName());
            if (legacy.exists() && !legacy.delete()) {
                throw new IOException("Could not remove the animation from build assets");
            }
        }
        try {
            JSONObject index = readIndex(scId, directory);
            if (index.has(file.getName())) {
                index.remove(file.getName());
                writeIndex(scId, directory, index);
            }
        } catch (Exception error) {
            throw new IOException("Could not update encrypted Lottie metadata", error);
        }
        return true;
    }

    private static boolean isChildOf(File directory, File file) {
        if (directory == null || file == null) return false;
        try {
            return file.getCanonicalFile().getParentFile().equals(directory.getCanonicalFile());
        } catch (IOException ignored) {
            return false;
        }
    }

    public static void syncProjectFileToBuildAssets(String scId, File source) throws IOException {
        if (!isSupported(source)) throw new IOException("Unsupported animation file");
        File legacy = legacyProjectDirectory(scId);
        if (legacy == null) throw new IOException("No active project");
        File target = new File(legacy, source.getName());
        replace(source, target);
        target.setLastModified(source.lastModified());
    }

    public static String getDisplayName(String scId, File file) {
        if (file == null) return "";
        String fallback = baseName(file.getName());
        try {
            return readIndex(scId, projectDirectoryRaw(scId)).optString(file.getName(), fallback);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    public static void saveDisplayName(String scId, String fileName, String displayName) throws IOException {
        if (!isSafeProjectId(scId) || fileName == null || fileName.trim().isEmpty()) return;
        File directory = projectDirectoryRaw(scId);
        if (!directory.exists() && !directory.mkdirs()) throw new IOException("Unable to create Lottie resource directory");
        try {
            JSONObject index = readIndex(scId, directory);
            index.put(fileName, displayName == null || displayName.trim().isEmpty() ? baseName(fileName) : displayName.trim());
            writeIndex(scId, directory, index);
        } catch (Exception error) {
            throw new IOException("Unable to save encrypted Lottie resource metadata", error);
        }
    }

    private static String baseName(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.toLowerCase(Locale.ROOT).lastIndexOf(".json");
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static JSONObject readIndex(String scId, File directory) throws Exception {
        File file = new File(directory, INDEX_FILE);
        if (!file.isFile()) return new JSONObject();
        byte[] stored;
        try (FileInputStream input = new FileInputStream(file); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            stored = output.toByteArray();
        }
        if (stored.length < 13) return new JSONObject();
        int ivLength = stored[0] & 0xff;
        if (ivLength <= 0 || stored.length <= 1 + ivLength) return new JSONObject();
        byte[] iv = Arrays.copyOfRange(stored, 1, 1 + ivLength);
        byte[] encrypted = Arrays.copyOfRange(stored, 1 + ivLength, stored.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getKey(scId), new GCMParameterSpec(128, iv));
        byte[] clear = cipher.doFinal(encrypted);
        return new JSONObject(new String(clear, StandardCharsets.UTF_8));
    }

    private static void writeIndex(String scId, File directory, JSONObject index) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKey(scId));
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(index.toString().getBytes(StandardCharsets.UTF_8));
        File target = new File(directory, INDEX_FILE);
        File temporary = new File(directory, INDEX_FILE + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            output.write(iv.length);
            output.write(iv);
            output.write(encrypted);
            output.flush();
        }
        if (target.exists() && !target.delete()) {
            temporary.delete();
            throw new IOException("Unable to update encrypted Lottie metadata");
        }
        if (!temporary.renameTo(target)) {
            try (FileInputStream input = new FileInputStream(temporary)) {
                copyRaw(input, target);
            }
            temporary.delete();
        }
    }

    private static void copyRaw(InputStream input, File destination) throws IOException {
        try (InputStream in = input; FileOutputStream out = new FileOutputStream(destination)) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
        }
    }

    private static SecretKey getKey(String scId) throws Exception {
        String alias = KEY_PREFIX + sha256(scId);
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(alias)) return (SecretKey) keyStore.getKey(alias, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private static String sha256(String value) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder(hash.length * 2);
        for (byte item : hash) result.append(String.format(Locale.ROOT, "%02x", item & 0xff));
        return result.toString();
    }
}
