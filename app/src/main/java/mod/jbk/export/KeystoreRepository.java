package mod.jbk.export;

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Stores imported and Sketchware Neo-created signing keystores in app-private storage. */
public final class KeystoreRepository {
    public static final String SOURCE_IMPORTED = "imported";
    public static final String SOURCE_CREATED = "created";

    public static final String EXTRA_ENTRY_ID = "keystore_entry_id";
    public static final String EXTRA_TARGET_PATH = "keystore_target_path";

    private static final String TAG = "KeystoreRepository";
    private static final String LEGACY_ENTRY_ID = "legacy-neo-keystore";
    private static final String INDEX_FILE = "index.json";

    private final File directory;
    private final File indexFile;

    public KeystoreRepository(Context context) {
        Context appContext = context.getApplicationContext();
        directory = new File(appContext.getNoBackupFilesDir(), "keystores");
        indexFile = new File(directory, INDEX_FILE);
        ensureDirectory();
        migrateLegacyStorage(new File(appContext.getFilesDir(), "keystores"));
    }


    /** Moves keystore files out of the historical backup-enabled files directory. */
    private void migrateLegacyStorage(File legacyDirectory) {
        if (!legacyDirectory.isDirectory()) return;
        File[] legacyFiles = legacyDirectory.listFiles();
        if (legacyFiles == null) return;
        boolean migrated = true;
        for (File legacyFile : legacyFiles) {
            if (!legacyFile.isFile()) continue;
            File destination = new File(directory, legacyFile.getName());
            try {
                if (!destination.exists()) copyFile(legacyFile, destination);
            } catch (IOException exception) {
                migrated = false;
                Log.e(TAG, "Could not move legacy keystore data into non-backed-up storage", exception);
                break;
            }
        }
        if (migrated) {
            for (File legacyFile : legacyFiles) {
                if (legacyFile.isFile()) legacyFile.delete();
            }
            legacyDirectory.delete();
        }
    }

    public String createEntryId() {
        return UUID.randomUUID().toString();
    }

    public String getTargetPath(String entryId) {
        return new File(directory, entryId + ".jks").getAbsolutePath();
    }

    public List<Entry> getEntries() {
        ArrayList<Entry> entries = new ArrayList<>();
        if (!indexFile.isFile()) return entries;

        try {
            JSONArray stored = new JSONArray(readText(indexFile));
            for (int i = 0; i < stored.length(); i++) {
                JSONObject item = stored.optJSONObject(i);
                if (item == null) continue;

                String id = item.optString("id", "");
                String fileName = item.optString("file", "");
                String name = item.optString("name", "");
                String alias = item.optString("alias", "");
                String source = item.optString("source", "");
                if (TextUtils.isEmpty(id) || TextUtils.isEmpty(fileName)
                        || TextUtils.isEmpty(name) || TextUtils.isEmpty(source)) {
                    continue;
                }

                File keyStoreFile = new File(directory, fileName);
                if (!keyStoreFile.isFile() || keyStoreFile.length() == 0L) continue;
                entries.add(new Entry(id, name, alias, source, keyStoreFile));
            }
        } catch (Exception e) {
            Log.e(TAG, "Unable to read the keystore index", e);
        }

        Collections.sort(entries, Comparator.comparing(Entry::getName, String.CASE_INSENSITIVE_ORDER));
        return entries;
    }

    public Entry findById(String entryId) {
        if (TextUtils.isEmpty(entryId)) return null;
        for (Entry entry : getEntries()) {
            if (entryId.equals(entry.getId())) return entry;
        }
        return null;
    }

    public Entry importKeystore(File sourceFile) throws IOException {
        if (sourceFile == null || !sourceFile.isFile() || !sourceFile.canRead()) {
            throw new IOException("The selected keystore file cannot be read.");
        }
        String lowerName = sourceFile.getName().toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".jks") && !lowerName.endsWith(".keystore")
                && !lowerName.endsWith(".bks") && !lowerName.endsWith(".p12")
                && !lowerName.endsWith(".pfx")) {
            throw new IOException("Choose a JKS, BKS or PKCS#12 keystore (.jks, .keystore, .bks, .p12 or .pfx).");
        }
        if (sourceFile.length() <= 0L) {
            throw new IOException("The selected keystore file is empty.");
        }

        String id = createEntryId();
        String name = sourceFile.getName();
        int extension = name.lastIndexOf('.');
        if (extension > 0) name = name.substring(0, extension);
        String managedExtension = lowerName.endsWith(".bks") ? ".bks"
                : (lowerName.endsWith(".p12") || lowerName.endsWith(".pfx")) ? ".p12" : ".jks";
        File pendingDirectory = new File(directory, ".pending");
        if (!pendingDirectory.isDirectory() && !pendingDirectory.mkdirs() && !pendingDirectory.isDirectory()) {
            throw new IOException("Unable to create the temporary keystore import folder.");
        }
        File destination = new File(pendingDirectory, id + managedExtension);
        copyFile(sourceFile, destination);
        return new Entry(id, name, "", SOURCE_IMPORTED, destination);
    }

    public Entry commitImportedEntry(Entry pendingEntry, String alias) throws IOException {
        if (pendingEntry == null || !pendingEntry.isImported()) {
            throw new IOException("The imported keystore is not available for verification.");
        }
        File pendingDirectory = new File(directory, ".pending");
        File pendingFile = pendingEntry.getFile();
        String pendingRoot = pendingDirectory.getCanonicalPath() + File.separator;
        if (!pendingFile.getCanonicalPath().startsWith(pendingRoot)
                || !pendingFile.getName().startsWith(pendingEntry.getId() + ".")
                || !pendingFile.isFile() || pendingFile.length() == 0L) {
            throw new IOException("The temporary keystore file is missing or invalid.");
        }
        String extension = pendingFile.getName().substring(pendingFile.getName().lastIndexOf('.'));
        File destination = new File(directory, pendingEntry.getId() + extension);
        if (destination.exists()) throw new IOException("This keystore entry already exists.");
        try {
            copyFile(pendingFile, destination);
            Entry committed = new Entry(pendingEntry.getId(), pendingEntry.getName(),
                    alias == null ? "" : alias.trim(), SOURCE_IMPORTED, destination);
            addEntry(committed);
            if (pendingFile.exists()) pendingFile.delete();
            return committed;
        } catch (IOException error) {
            if (destination.exists()) destination.delete();
            throw error;
        }
    }

    public void discardPendingImport(Entry pendingEntry) {
        if (pendingEntry == null || !pendingEntry.isImported()) return;
        try {
            File pendingDirectory = new File(directory, ".pending");
            String pendingRoot = pendingDirectory.getCanonicalPath() + File.separator;
            File pendingFile = pendingEntry.getFile();
            if (pendingFile.getCanonicalPath().startsWith(pendingRoot)
                    && pendingFile.getName().startsWith(pendingEntry.getId() + ".")
                    && pendingFile.isFile()) {
                pendingFile.delete();
            }
        } catch (IOException ignored) {
        }
    }

    public Entry addCreatedKeystore(String entryId, String name, String alias, String path) throws IOException {
        if (TextUtils.isEmpty(entryId) || TextUtils.isEmpty(name) || TextUtils.isEmpty(path)) {
            throw new IOException("The certificate information is incomplete.");
        }

        File target = new File(getTargetPath(entryId));
        File supplied = new File(path);
        if (!target.getCanonicalPath().equals(supplied.getCanonicalPath())) {
            throw new IOException("The certificate was not written to the keystore library.");
        }
        if (!target.isFile() || target.length() == 0L) {
            throw new IOException("The generated keystore file is missing or empty.");
        }

        Entry entry = new Entry(entryId, name.trim(), alias == null ? "" : alias.trim(), SOURCE_CREATED, target);
        addEntry(entry);
        return entry;
    }

    /** Removes an entry from the managed library before deleting its private file. */
    public void deleteEntry(String entryId) throws IOException {
        if (TextUtils.isEmpty(entryId)) return;
        Entry target = findById(entryId);
        if (target == null) return;

        ArrayList<Entry> entries = new ArrayList<>(getEntries());
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entryId.equals(entries.get(i).getId())) entries.remove(i);
        }
        // Persist the index first. If file deletion fails, the orphan stays private and
        // cannot be selected or used for signing through the application UI.
        saveEntries(entries);
        if (target.getFile().exists() && !target.getFile().delete()) {
            Log.w(TAG, "Removed keystore index entry but could not delete private file: " + target.getFile());
        }
    }

    public void updateAlias(String entryId, String alias) throws IOException {
        if (TextUtils.isEmpty(entryId)) return;
        ArrayList<Entry> entries = new ArrayList<>(getEntries());
        boolean updated = false;
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (entryId.equals(entry.getId())) {
                entries.set(i, new Entry(entry.getId(), entry.getName(),
                        alias == null ? "" : alias.trim(), entry.getSource(), entry.getFile()));
                updated = true;
                break;
            }
        }
        if (updated) saveEntries(entries);
    }

    /** Copies a certificate made by older Sketchware Neo versions into the managed library. */
    public void migrateLegacyKeystore(String legacyPath) {
        File legacyFile = new File(legacyPath);
        if (!legacyFile.isFile() || legacyFile.length() == 0L || findById(LEGACY_ENTRY_ID) != null) return;

        File destination = new File(directory, LEGACY_ENTRY_ID + ".jks");
        try {
            copyFile(legacyFile, destination);
            addEntry(new Entry(LEGACY_ENTRY_ID, "Legacy Sketchware Neo certificate", "",
                    SOURCE_CREATED, destination));
        } catch (IOException e) {
            destination.delete();
            Log.e(TAG, "Unable to migrate the legacy keystore", e);
        }
    }

    private void addEntry(Entry newEntry) throws IOException {
        ArrayList<Entry> entries = new ArrayList<>(getEntries());
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entries.get(i).getId().equals(newEntry.getId())) {
                entries.remove(i);
            }
        }
        entries.add(newEntry);
        saveEntries(entries);
    }

    private void saveEntries(List<Entry> entries) throws IOException {
        JSONArray array = new JSONArray();
        try {
            for (Entry entry : entries) {
                JSONObject object = new JSONObject();
                object.put("id", entry.getId());
                object.put("name", entry.getName());
                object.put("alias", entry.getAlias());
                object.put("source", entry.getSource());
                object.put("file", entry.getFile().getName());
                array.put(object);
            }
        } catch (JSONException e) {
            throw new IOException("Could not save the keystore list.", e);
        }

        File temporary = new File(directory, INDEX_FILE + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary, false)) {
            output.write(array.toString(2).getBytes(StandardCharsets.UTF_8));
            output.getFD().sync();
        } catch (Exception e) {
            temporary.delete();
            throw new IOException("Could not write the keystore list.", e);
        }
        File backup = new File(directory, INDEX_FILE + ".bak");
        if (backup.exists() && !backup.delete()) {
            temporary.delete();
            throw new IOException("Could not prepare the keystore list update.");
        }
        boolean hadPreviousIndex = indexFile.isFile();
        if (hadPreviousIndex && !indexFile.renameTo(backup)) {
            temporary.delete();
            throw new IOException("Could not preserve the previous keystore list.");
        }
        if (!temporary.renameTo(indexFile)) {
            if (hadPreviousIndex) backup.renameTo(indexFile);
            temporary.delete();
            throw new IOException("Could not finalize the keystore list.");
        }
        if (backup.exists()) backup.delete();
    }

    private void ensureDirectory() {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            Log.e(TAG, "Unable to create keystore directory: " + directory.getAbsolutePath());
        }
    }

    private static String readText(File file) throws IOException {
        StringBuilder text = new StringBuilder();
        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                text.append(new String(buffer, 0, count, StandardCharsets.UTF_8));
            }
        }
        return text.toString();
    }

    private static void copyFile(File source, File destination) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Unable to create the keystore storage directory.");
        }
        try (InputStream input = new FileInputStream(source);
             OutputStream output = new FileOutputStream(destination, false)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
        }
    }

    public static final class Entry {
        private final String id;
        private final String name;
        private final String alias;
        private final String source;
        private final File file;

        Entry(String id, String name, String alias, String source, File file) {
            this.id = id;
            this.name = name;
            this.alias = alias;
            this.source = source;
            this.file = file;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getAlias() { return alias; }
        public String getSource() { return source; }
        public File getFile() { return file; }
        public String getPath() { return file.getAbsolutePath(); }
        public boolean isImported() { return SOURCE_IMPORTED.equals(source); }
    }
}
