package neo.sketchware.buildtools;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

public final class BuildCacheCleaner {
    private BuildCacheCleaner() {
    }

    public static Result cleanAfterSuccessfulBuild(String projectDirectory, String projectId, String apkPath) {
        if (projectDirectory == null || projectId == null
                || !projectId.matches("[A-Za-z0-9_-]{1,40}")
                || apkPath == null || apkPath.trim().isEmpty()) {
            return Result.failure("Invalid project or APK path.");
        }
        try {
            File root = new File(projectDirectory).getCanonicalFile();
            File mysc = root.getParentFile();
            File sketchware = mysc == null ? null : mysc.getParentFile();
            if (!root.isDirectory() || !projectId.equals(root.getName()) || mysc == null
                    || !"mysc".equals(mysc.getName()) || sketchware == null
                    || !".sketchware".equals(sketchware.getName())
                    || !new File(mysc, projectId).getCanonicalFile().equals(root)) {
                return Result.failure("The cache path is not this project's .sketchware/mysc/<projectId> directory.");
            }

            File apk = new File(apkPath).getCanonicalFile();
            File bin = new File(root, "bin").getCanonicalFile();
            if (!apk.isFile() || !apk.getName().toLowerCase(Locale.ROOT).endsWith(".apk")
                    || !bin.equals(apk.getParentFile()) || !isWithin(root, apk)) {
                return Result.failure("The finished APK could not be verified inside this project's bin directory. Nothing was cleaned.");
            }
            long apkLength = apk.length();
            long apkModified = apk.lastModified();
            if (apkLength <= 0L) {
                return Result.failure("The finished APK is empty. Nothing was cleaned.");
            }

            int[] deleted = {0};
            int[] skipped = {0};
            cleanDirectoryContents(root, root, apk, deleted, skipped);

            if (!root.isDirectory() || !apk.isFile() || apk.length() != apkLength
                    || apk.lastModified() != apkModified) {
                return Result.failure("Cleanup stopped because the project cache or APK changed unexpectedly.", deleted[0], skipped[0]);
            }
            return Result.success(deleted[0], skipped[0]);
        } catch (IOException | SecurityException error) {
            String message = error.getMessage();
            return Result.failure(message == null ? error.getClass().getSimpleName() : message);
        }
    }

    private static void cleanDirectoryContents(File directory, File root, File apk,
                                               int[] deleted, int[] skipped) throws IOException {
        File[] children = directory.listFiles();
        if (children == null) {
            skipped[0]++;
            return;
        }
        for (File child : children) {
            File canonical = child.getCanonicalFile();
            if (!canonical.equals(child.getAbsoluteFile()) || !isWithin(root, canonical)) {
                skipped[0]++;
                continue;
            }
            if (canonical.equals(apk)) {
                continue;
            }
            if (child.isDirectory()) {
                cleanDirectoryContents(child, root, apk, deleted, skipped);
                removeIfEmpty(child, root, apk, deleted, skipped);
            } else if (child.exists()) {
                if (child.delete()) deleted[0]++;
                else skipped[0]++;
            }
        }
    }

    private static void removeIfEmpty(File directory, File root, File apk,
                                      int[] deleted, int[] skipped) throws IOException {
        File canonical = directory.getCanonicalFile();
        if (canonical.equals(root) || isSameOrParent(canonical, apk)) {
            return;
        }
        File[] remaining = directory.listFiles();
        if (remaining != null && remaining.length == 0) {
            if (directory.delete()) deleted[0]++;
            else skipped[0]++;
        }
    }

    private static boolean isWithin(File root, File candidate) throws IOException {
        String rootPath = root.getCanonicalPath();
        String candidatePath = candidate.getCanonicalPath();
        return candidatePath.startsWith(rootPath + File.separator);
    }

    private static boolean isSameOrParent(File possibleParent, File child) throws IOException {
        String parentPath = possibleParent.getCanonicalPath();
        String childPath = child.getCanonicalPath();
        return childPath.equals(parentPath) || childPath.startsWith(parentPath + File.separator);
    }

    public static final class Result {
        public final boolean success;
        public final int deletedEntries;
        public final int skippedEntries;
        public final String message;

        private Result(boolean success, int deletedEntries, int skippedEntries, String message) {
            this.success = success;
            this.deletedEntries = deletedEntries;
            this.skippedEntries = skippedEntries;
            this.message = message;
        }

        private static Result success(int deleted, int skipped) {
            return new Result(true, deleted, skipped, "Removed " + deleted + " cache entries; kept the verified APK and its parent folders."
                    + (skipped > 0 ? " Skipped " + skipped + " protected or unavailable entries." : ""));
        }

        private static Result failure(String message) {
            return failure(message, 0, 0);
        }

        private static Result failure(String message, int deleted, int skipped) {
            return new Result(false, deleted, skipped, message);
        }
    }
}
