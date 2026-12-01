package neo.sketchware.buildtools;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.jar.JarFile;

public final class BuildToolVersions {
    public static final List<String> GRADLE_VERSIONS = Collections.unmodifiableList(Arrays.asList(
            "8.10.2", "8.7", "8.4", "7.6.4"));
    public static final List<String> AGP_VERSIONS = Collections.unmodifiableList(Arrays.asList(
            "8.8.2", "8.7.3", "8.5.2", "8.4.2", "7.4.2"));

    private static final String PREFS = "native_tool_manager";
    private static final String KEY_GRADLE = "default_gradle_distribution";
    private static final String KEY_AGP = "default_android_gradle_plugin";

    private BuildToolVersions() {
    }

    public static String getDefaultGradleVersion(Context context) {
        String value = preferences(context).getString(KEY_GRADLE, "8.10.2");
        return GRADLE_VERSIONS.contains(value) ? value : "8.10.2";
    }

    public static void setDefaultGradleVersion(Context context, String version) {
        requireSupported(GRADLE_VERSIONS, version, "Gradle");
        preferences(context).edit().putString(KEY_GRADLE, version).apply();
    }

    public static String getSelectedAgpVersion(Context context) {
        String value = preferences(context).getString(KEY_AGP, "8.8.2");
        return AGP_VERSIONS.contains(value) ? value : "8.8.2";
    }

    public static void setSelectedAgpVersion(Context context, String version) {
        requireSupported(AGP_VERSIONS, version, "Android Gradle Plugin");
        preferences(context).edit().putString(KEY_AGP, version).apply();
    }

    public static String getMinimumAgpForCompileSdk(int compileSdk) {
        if (compileSdk >= 36) return "8.9.1";
        if (compileSdk >= 35) return "8.6.0";
        if (compileSdk >= 34) return "8.1.1";
        if (compileSdk >= 33) return "7.2.0";
        return null;
    }

    public static String getMinimumGradleForAgp(String agpVersion) {
        switch (agpVersion) {
            case "8.8.2": return "8.10.2";
            case "8.7.3": return "8.9";
            case "8.5.2": return "8.7";
            case "8.4.2": return "8.6";
            case "7.4.2": return "7.5";
            default: return "unknown";
        }
    }

    public static boolean isGradleAtLeast(String actual, String minimum) {
        if (actual == null || minimum == null || "unknown".equals(minimum)) return false;
        String[] actualParts = actual.split("\\.");
        String[] minimumParts = minimum.split("\\.");
        int count = Math.max(actualParts.length, minimumParts.length);
        for (int i = 0; i < count; i++) {
            int a = part(actualParts, i);
            int b = part(minimumParts, i);
            if (a != b) return a > b;
        }
        return true;
    }

    public static boolean isAgpArtifactCached(Context context, String version) {
        File files = context.getFilesDir();
        File[] roots = new File[]{
                new File(files, ".gradle/caches/modules-2/files-2.1/com.android.tools.build/gradle/" + version),
                new File(context.getCacheDir(), "gradle/caches/modules-2/files-2.1/com.android.tools.build/gradle/" + version),
                new File(context.getNoBackupFilesDir(), ".gradle/caches/modules-2/files-2.1/com.android.tools.build/gradle/" + version)
        };
        for (File root : roots) {
            if (containsAgpPluginJar(root)) return true;
        }
        return false;
    }

    private static boolean containsAgpPluginJar(File root) {
        if (root == null || !root.isDirectory()) return false;
        File[] children = root.listFiles();
        if (children == null) return false;
        for (File child : children) {
            if (child.isDirectory() && containsAgpPluginJar(child)) return true;
            if (child.isFile() && child.getName().endsWith(".jar") && child.length() > 0) {
                try (JarFile jar = new JarFile(child)) {
                    if (jar.getJarEntry("com/android/build/gradle/AppPlugin.class") != null) return true;
                } catch (Exception ignored) {
                }
            }
        }
        return false;
    }

    private static int part(String[] parts, int index) {
        if (index >= parts.length) return 0;
        try {
            return Integer.parseInt(parts[index]);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static void requireSupported(List<String> versions, String version, String label) {
        if (!versions.contains(version)) throw new IllegalArgumentException("Unsupported " + label + " version: " + version);
    }
}
