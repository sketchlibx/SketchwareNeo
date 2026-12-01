package neo.sketchware.ai.local;

import android.content.Context;
import android.net.Uri;
import android.os.StatFs;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Manages imported GGUF models in Sketchware Neo's private app storage. */
public final class LocalModelManager {
    private static final long MINIMUM_REMAINING_BYTES = 64L * 1024L * 1024L;

    private LocalModelManager() {}

    public static File getDirectory(Context context) {
        if (context == null) throw new IllegalArgumentException("Application context is unavailable.");
        Context appContext = context.getApplicationContext();
        if (appContext == null) appContext = context;
        File directory = new File(appContext.getFilesDir(), "local_models");
        if (!directory.exists() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IllegalStateException("Unable to create private local-model storage.");
        }
        if (!directory.isDirectory()) {
            throw new IllegalStateException("Private local-model storage is not a directory.");
        }
        return directory;
    }

    /** Reserved for a future catalogue backed by verified model metadata and download URLs. */
    public static List<LocalModel> catalog() {
        return new ArrayList<>();
    }

    /** Returns GGUF files, including invalid legacy imports so users can remove or re-import them. */
    public static List<File> installed(Context context) {
        File[] files = getDirectory(context).listFiles(
                (dir, name) -> name != null && name.toLowerCase(Locale.ROOT).endsWith(".gguf"));
        List<File> result = new ArrayList<>();
        if (files != null) {
            for (File file : files) {
                if (file != null && file.isFile()) result.add(file);
            }
        }
        return result;
    }

    /** Finds a valid model by its stored filename without allowing path traversal. */
    public static File findInstalled(Context context, String fileName) {
        if (context == null || fileName == null || fileName.trim().isEmpty()
                || fileName.contains("/") || fileName.contains("\\")
                || !fileName.toLowerCase(Locale.ROOT).endsWith(".gguf")) {
            return null;
        }
        try {
            File directory = getDirectory(context).getCanonicalFile();
            File candidate = new File(directory, fileName).getCanonicalFile();
            File parent = candidate.getParentFile();
            if (parent == null || !directory.equals(parent)) return null;
            return isValidGguf(candidate) ? candidate : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Validates the GGUF magic, supported version, and fixed-header counts. */
    public static boolean isValidGguf(File file) {
        return hasGgufHeader(file);
    }

    /** Imports a Storage Access Framework URI into private storage. */
    public static File importModel(Context context, Uri uri, String displayName) throws Exception {
        if (context == null || uri == null) {
            throw new IllegalArgumentException("Choose a model file first.");
        }
        Context appContext = context.getApplicationContext();
        if (appContext == null) appContext = context;
        try (InputStream input = appContext.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IllegalStateException("Android could not open the selected file.");
            }
            return importStream(appContext, input, displayName);
        }
    }

    /** Backwards-compatible File overload used by AI Settings. */
    public static File importModel(Context context, File source) throws Exception {
        return importModel(context, source, source == null ? null : source.getName());
    }

    /** File overload used by Local Models; validates and imports through the same atomic path. */
    public static File importModel(Context context, File source, String displayName) throws Exception {
        if (context == null || source == null || !source.isFile() || !source.canRead()) {
            throw new IllegalArgumentException("Choose a readable GGUF file first.");
        }
        if (!source.getName().toLowerCase(Locale.ROOT).endsWith(".gguf")) {
            throw new IllegalArgumentException("Choose a file with the .gguf extension.");
        }
        ensureAvailableStorage(context, source.length());
        Context appContext = context.getApplicationContext();
        if (appContext == null) appContext = context;
        try (InputStream input = new FileInputStream(source)) {
            return importStream(appContext, input, displayName);
        }
    }

    /** Writes to a temporary file, validates it, then atomically renames it into place. */
    private static File importStream(Context context, InputStream input, String displayName) throws Exception {
        if (context == null || input == null) {
            throw new IllegalArgumentException("The selected model file could not be opened.");
        }
        File directory = getDirectory(context);
        String safeName = sanitizeFileName(displayName);
        if (!safeName.toLowerCase(Locale.ROOT).endsWith(".gguf")) safeName += ".gguf";

        File target = uniqueTarget(directory, safeName);
        File part = new File(directory, target.getName() + ".part");
        if (part.exists() && !part.delete()) {
            throw new IllegalStateException("Could not clear a previous incomplete model import.");
        }

        boolean committed = false;
        try (FileOutputStream output = new FileOutputStream(part)) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (count > 0) output.write(buffer, 0, count);
            }
            output.flush();
            output.getFD().sync();

            if (!hasGgufHeader(part)) {
                throw new IllegalArgumentException(
                        "The selected file does not have a valid GGUF header. Choose a complete .gguf model file.");
            }
            if (!part.renameTo(target)) {
                throw new IllegalStateException("Unable to finalize the model file in private storage.");
            }
            committed = true;
            return target;
        } finally {
            if (!committed && part.exists()) part.delete();
        }
    }

    private static boolean hasGgufHeader(File file) {
        if (file == null || !file.isFile() || file.length() < 24L) return false;
        byte[] header = new byte[24];
        try (FileInputStream input = new FileInputStream(file)) {
            int offset = 0;
            while (offset < header.length) {
                int count = input.read(header, offset, header.length - offset);
                if (count < 0) return false;
                if (count == 0) continue;
                offset += count;
            }
            if (header[0] != 'G' || header[1] != 'G' || header[2] != 'U' || header[3] != 'F') {
                return false;
            }
            ByteBuffer buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            buffer.position(4);
            long version = Integer.toUnsignedLong(buffer.getInt());
            long tensorCount = buffer.getLong();
            long metadataCount = buffer.getLong();
            return version >= 1L && version <= 3L
                    && tensorCount > 0L && tensorCount <= 10_000_000L
                    && metadataCount >= 0L && metadataCount <= 1_000_000L;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void ensureAvailableStorage(Context context, long modelBytes) {
        if (modelBytes <= 0L) {
            throw new IllegalArgumentException("The selected GGUF file is empty.");
        }
        try {
            StatFs stats = new StatFs(getDirectory(context).getAbsolutePath());
            long available = stats.getAvailableBytes();
            long required = Math.addExact(modelBytes, MINIMUM_REMAINING_BYTES);
            if (required > available) {
                throw new IllegalStateException(
                        "Not enough free storage to import this model. Keep at least 64 MB free after the import.");
            }
        } catch (ArithmeticException overflow) {
            throw new IllegalArgumentException("The selected GGUF file is too large to import safely.");
        }
    }

    private static String sanitizeFileName(String input) {
        String name = input == null ? "model.gguf" : input.trim();
        name = name.replace('\\', '_').replace('/', '_')
                .replaceAll("[^A-Za-z0-9._() -]", "_");
        name = name.replaceAll("\\.{2,}", ".").trim();
        if (name.isEmpty() || name.equals(".")) name = "model.gguf";
        if (name.length() > 100) name = name.substring(0, 100);
        return name;
    }

    private static File uniqueTarget(File directory, String name) {
        File result = new File(directory, name);
        if (!result.exists()) return result;
        String base = name.toLowerCase(Locale.ROOT).endsWith(".gguf")
                ? name.substring(0, name.length() - 5) : name;
        for (int i = 2; i < 10000; i++) {
            result = new File(directory, base + " (" + i + ").gguf");
            if (!result.exists()) return result;
        }
        throw new IllegalStateException("Too many model files with the same name.");
    }

    /** Refuses to delete a model that is currently loaded by the native inference engine. */
    public static boolean delete(Context context, String name) {
        if (context == null || name == null || name.trim().isEmpty()
                || name.contains("/") || name.contains("\\")) {
            return false;
        }
        File target = new File(getDirectory(context), name);
        if (!target.isFile() || NativeLlamaEngine.getInstance().isLoadedModel(target)) return false;
        return target.delete();
    }
}
