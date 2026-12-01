package neo.sketchware.templates;

import android.content.Context;

import java.io.File;
import java.text.DateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

public final class DownloadedTemplates {
    private static final String DIRECTORY = "sketchlib-templates";
    private static final String SCREEN_EXTENSION = ".swnscreen";
    private static final String CUSTOM_VIEW_EXTENSION = ".swnview";

    private DownloadedTemplates() {
    }

    public static File directory(Context context) {
        return new File(context.getApplicationContext().getFilesDir(), DIRECTORY);
    }


    public static File find(Context context, String templateId) {
        if (context == null || templateId == null || !templateId.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")) return null;
        File[] files = directory(context).listFiles((dir, name) ->
                name.startsWith(templateId + "-") && name.toLowerCase(Locale.ROOT).endsWith(SCREEN_EXTENSION));
        if (files == null || files.length == 0) return null;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return files[0].isFile() ? files[0] : null;
    }

    public static boolean delete(Context context, String templateId) {
        if (context == null || templateId == null || !templateId.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")) return false;
        File dir = directory(context);
        File[] files = dir.listFiles((folder, name) -> name.equals(templateId + ".part")
                || (name.startsWith(templateId + "-") && name.toLowerCase(Locale.ROOT).endsWith(SCREEN_EXTENSION)));
        if (files == null || files.length == 0) return true;
        boolean deleted = true;
        for (File file : files) if (file.exists() && !file.delete()) deleted = false;
        return deleted;
    }

    public static File[] list(Context context) {
        File[] files = directory(context).listFiles((dir, name) -> {
            String lower = name.toLowerCase(Locale.ROOT);
            return lower.endsWith(SCREEN_EXTENSION) || lower.endsWith(CUSTOM_VIEW_EXTENSION);
        });
        if (files == null) return new File[0];
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return files;
    }

    public static String label(File file) {
        String name = file.getName();
        String lower = name.toLowerCase(Locale.ROOT);
        String type = "Screen package";
        String extension = SCREEN_EXTENSION;
        if (lower.endsWith(CUSTOM_VIEW_EXTENSION)) {
            type = "Custom view package";
            extension = CUSTOM_VIEW_EXTENSION;
        }
        if (lower.endsWith(extension)) name = name.substring(0, name.length() - extension.length());
        return name + " · " + type + "\n" + Math.max(1, file.length() / 1024) + " KB · "
                + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(file.lastModified()));
    }
}
