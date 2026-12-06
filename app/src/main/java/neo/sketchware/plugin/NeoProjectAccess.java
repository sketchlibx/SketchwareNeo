package neo.sketchware.plugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import a.a.a.hC;
import a.a.a.jC;
import com.besome.sketch.beans.ProjectFileBean;
import pro.sketchware.utility.FileUtil;

public final class NeoProjectAccess {

    private static final int MAX_PROJECT_ENTRIES = 10000;
    private static final int MAX_DIRECTORY_DEPTH = 32;
    private static final int MAX_TEXT_FILE_BYTES = 2 * 1024 * 1024;
    private static final Pattern PROJECT_ID_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,127}");

    private final String scId;
    private final boolean canWrite;
    private final File projectRoot;
    private final File canonicalProjectRoot;

    NeoProjectAccess(String scId, boolean canWrite) {
        if (scId == null || !PROJECT_ID_PATTERN.matcher(scId).matches()
                || ".".equals(scId) || "..".equals(scId)) {
            throw new IllegalArgumentException("Invalid project ID");
        }
        this.scId = scId;
        this.canWrite = canWrite;
        File externalStorage = new File(FileUtil.getExternalStorageDir());
        File sketchwareRoot = new File(externalStorage, ".sketchware");
        File dataDirectory = new File(sketchwareRoot, "data");
        this.projectRoot = new File(dataDirectory, scId);
        if (Files.isSymbolicLink(sketchwareRoot.toPath())
                || Files.isSymbolicLink(dataDirectory.toPath())
                || Files.isSymbolicLink(projectRoot.toPath())) {
            throw new SecurityException("Sketchware project directories cannot be symbolic links");
        }
        try {
            File dataRoot = dataDirectory.getCanonicalFile();
            this.canonicalProjectRoot = projectRoot.getCanonicalFile();
            if (!isContainedChild(dataRoot, canonicalProjectRoot)) {
                throw new SecurityException("Project directory is outside the Sketchware data directory");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot resolve the project directory", e);
        }
    }

    private void requireWritePermission() {
        if (!canWrite) {
            throw new SecurityException("This plugin does not have the 'project.write' permission");
        }
    }

    public String getScId() {
        return scId;
    }

    public List<String> listActivities() {
        List<String> names = new ArrayList<>();
        hC files = jC.b(scId);
        if (files == null) return names;

        List<ProjectFileBean> activities = files.b();
        if (activities == null) return names;

        for (ProjectFileBean bean : activities) {
            if (bean != null && bean.fileName != null) names.add(bean.fileName);
        }
        return names;
    }

    public String readJavaFile(String activityFileName) {
        File file = resolveProjectPath("files/java/" + activityFileName + ".java", false);
        if (!file.exists() || !file.isFile()) return null;
        return FileUtil.readFile(file.getAbsolutePath());
    }

    public boolean writeJavaFile(String activityFileName, String content) {
        requireWritePermission();
        File file = resolveProjectPath("files/java/" + activityFileName + ".java", false);
        try {
            FileUtil.writeFile(file.getAbsolutePath(), content);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public String readLayoutXml(String xmlFileName) {
        File file = resolveProjectPath("files/resource/" + xmlFileName, false);
        if (!file.exists() || !file.isFile()) return null;
        return FileUtil.readFile(file.getAbsolutePath());
    }

    public boolean writeLayoutXml(String xmlFileName, String content) {
        requireWritePermission();
        File file = resolveProjectPath("files/resource/" + xmlFileName, false);
        try {
            FileUtil.writeFile(file.getAbsolutePath(), content);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Lists regular files below a project-relative directory. The empty string selects the
     * project root. Returned paths are relative to the project root and use '/' separators.
     * Symbolic links are never followed; results are capped to protect the host from huge trees.
     */
    public List<String> listProjectFiles(String relativeDirectory) {
        List<String> result = new ArrayList<>();
        File directory = resolveProjectPath(relativeDirectory, true);
        if (!directory.exists()) return result;
        if (!directory.isDirectory()) throw new IllegalArgumentException("The selected project path is not a directory");
        if (collectProjectFiles(directory, result, 0, new int[]{0})) {
            throw new IllegalStateException("Project file listing exceeded the safety limits");
        }
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    /**
     * Reads a UTF-8 text file relative to the project root. Binary files and files larger than
     * 2 MiB are rejected. The method never creates missing files and never follows symbolic links.
     */
    public String readProjectFile(String relativePath) {
        File file = resolveProjectPath(relativePath, false);
        if (!file.exists() || !file.isFile()) return null;
        if (!isTextFile(file.getName())) {
            throw new IllegalArgumentException("Only supported text files can be read through this API");
        }
        if (file.length() > MAX_TEXT_FILE_BYTES) {
            throw new IllegalArgumentException("Project text file exceeds the 2 MiB read limit");
        }
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            if (bytes.length > MAX_TEXT_FILE_BYTES) {
                throw new IllegalArgumentException("Project text file exceeds the 2 MiB read limit");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read project file: " + relativePath, e);
        }
    }

    /**
     * Returns a bounded snapshot of the project tree. File paths are relative to the project
     * root; directory paths end with '/'. No file contents are read and symbolic links are skipped.
     */
    public List<String> getProjectStructure() {
        List<String> result = new ArrayList<>();
        if (!canonicalProjectRoot.isDirectory() || Files.isSymbolicLink(canonicalProjectRoot.toPath())) {
            return result;
        }
        if (collectProjectStructure(canonicalProjectRoot, result, 0)) {
            throw new IllegalStateException("Project structure listing exceeded the safety limits");
        }
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    public File getProjectDataDir() {
        return projectRoot;
    }

    private File resolveProjectPath(String relativePath, boolean allowRoot) {
        if (relativePath == null) throw new IllegalArgumentException("Project-relative path is required");
        String path = relativePath.trim();
        if (path.isEmpty()) {
            if (allowRoot) return canonicalProjectRoot;
            throw new IllegalArgumentException("A project-relative file path is required");
        }
        if (path.startsWith("/") || path.startsWith("\\") || path.indexOf(':') >= 0) {
            throw new SecurityException("Absolute project paths are not allowed");
        }
        String[] segments = path.replace('\\', '/').split("/", -1);
        File target = canonicalProjectRoot;
        for (String segment : segments) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                throw new SecurityException("Invalid project-relative path segment");
            }
            target = new File(target, segment);
        }
        try {
            File canonicalTarget = target.getCanonicalFile();
            if (!isContainedOrSame(canonicalProjectRoot, canonicalTarget)) {
                throw new SecurityException("Project path escapes the project directory");
            }
            File current = canonicalProjectRoot;
            for (String segment : segments) {
                current = new File(current, segment);
                if (Files.isSymbolicLink(current.toPath())) {
                    throw new SecurityException("Symbolic links are not accessible through the project API");
                }
            }
            return canonicalTarget;
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid project-relative path", e);
        }
    }

    private boolean collectProjectFiles(File directory, List<String> result, int depth, int[] entryCount) {
        if (Files.isSymbolicLink(directory.toPath())) return false;
        if (depth > MAX_DIRECTORY_DEPTH) return true;
        File[] children = directory.listFiles();
        if (children == null) return false;
        Arrays.sort(children, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        for (File child : children) {
            if (Files.isSymbolicLink(child.toPath()) || !isInsideProject(child)) continue;
            if (++entryCount[0] > MAX_PROJECT_ENTRIES) return true;
            if (child.isDirectory()) {
                if (collectProjectFiles(child, result, depth + 1, entryCount)) return true;
            } else if (child.isFile()) {
                result.add(toRelativePath(child));
            }
        }
        return false;
    }

    private boolean collectProjectStructure(File directory, List<String> result, int depth) {
        if (Files.isSymbolicLink(directory.toPath())) return false;
        if (depth > MAX_DIRECTORY_DEPTH || result.size() >= MAX_PROJECT_ENTRIES) return true;
        File[] children = directory.listFiles();
        if (children == null) return false;
        Arrays.sort(children, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        for (File child : children) {
            if (Files.isSymbolicLink(child.toPath()) || !isInsideProject(child)) continue;
            if (result.size() >= MAX_PROJECT_ENTRIES) return true;
            String relativePath = toRelativePath(child);
            if (child.isDirectory()) {
                result.add(relativePath + "/");
                if (collectProjectStructure(child, result, depth + 1)) return true;
            } else if (child.isFile()) {
                result.add(relativePath);
            }
        }
        return false;
    }

    private boolean isInsideProject(File file) {
        try {
            return isContainedOrSame(canonicalProjectRoot, file.getCanonicalFile());
        } catch (IOException e) {
            return false;
        }
    }

    private String toRelativePath(File file) {
        String rootPath = canonicalProjectRoot.getAbsolutePath();
        String filePath = file.getAbsolutePath();
        if (!filePath.startsWith(rootPath + File.separator)) return "";
        return filePath.substring(rootPath.length() + 1).replace(File.separatorChar, '/');
    }

    private static boolean isTextFile(String fileName) {
        String name = fileName.toLowerCase(Locale.ROOT);
        String[] extensions = {
                ".java", ".kt", ".xml", ".json", ".txt", ".gradle", ".pro", ".properties",
                ".cpp", ".cc", ".cxx", ".c", ".h", ".hpp", ".md", ".yaml", ".yml",
                ".html", ".css", ".js", ".aidl", ".sh", ".cmake"
        };
        for (String extension : extensions) if (name.endsWith(extension)) return true;
        return false;
    }

    private static boolean isContainedChild(File root, File child) {
        return isContainedOrSame(root, child) && !root.equals(child);
    }

    private static boolean isContainedOrSame(File root, File child) {
        String rootPath = root.getAbsolutePath();
        String childPath = child.getAbsolutePath();
        return childPath.equals(rootPath) || childPath.startsWith(rootPath.endsWith(File.separator)
                ? rootPath : rootPath + File.separator);
    }
}
