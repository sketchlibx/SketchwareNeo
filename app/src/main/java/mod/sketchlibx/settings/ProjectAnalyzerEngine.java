package mod.sketchlibx.settings;

import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ProjectResourceBean;
import com.besome.sketch.beans.ViewBean;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import a.a.a.eC;
import a.a.a.hC;
import a.a.a.jC;
import a.a.a.kC;
import a.a.a.yq;
import mod.hey.studios.project.ProjectSettings;
import pro.sketchware.SketchApplication;
import pro.sketchware.utility.FileUtil;

public class ProjectAnalyzerEngine {

    public static class UnusedResource {
        public int type;
        public String name;
        public String detail;
        public Object reference;

        public UnusedResource(int type, String name, String detail, Object reference) {
            this.type = type;
            this.name = name;
            this.detail = detail;
            this.reference = reference;
        }
    }

    public static List<UnusedResource> scanForUnusedResources(String sc_id) {
        return scanForUnusedResourcesInternal(sc_id);
    }

    private static List<UnusedResource> scanForUnusedResourcesInternal(String sc_id) {
        List<UnusedResource> unusedList = new ArrayList<>();
        hC projectRegistry = jC.b(sc_id);
        eC projectData = jC.a(sc_id);
        kC resourceRegistry = jC.d(sc_id);
        if (projectRegistry == null || projectData == null || resourceRegistry == null) {
            throw new IllegalStateException("Project resource data is not available. Reopen the project and try again.");
        }

        ArrayList<ProjectFileBean> allFiles = new ArrayList<>();
        if (projectRegistry.b() != null) allFiles.addAll(projectRegistry.b());
        if (projectRegistry.c() != null) allFiles.addAll(projectRegistry.c());
        boolean hasMainActivity = false;
        for (ProjectFileBean file : allFiles) {
            if (file != null && "main".equals(file.fileName)
                    && file.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) {
                hasMainActivity = true;
                break;
            }
        }
        ProjectFileBean syntheticMain = null;
        if (!hasMainActivity) {
            syntheticMain = new ProjectFileBean(ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY, "main");
            allFiles.add(0, syntheticMain);
        }

        Set<String> usedResources = new HashSet<>();
        Set<String> usedCustomViews = new HashSet<>();
        boolean scanIncomplete = false;

        yq javaCodeGenerator = new yq(SketchApplication.getContext(), sc_id);
        StringBuilder deepScanTextBuilder = new StringBuilder();

        for (ProjectFileBean file : allFiles) {
            if (file == null) {
                scanIncomplete = true;
                continue;
            }
            String xmlName = file.getXmlName();
            String javaName = file.getJavaName();
            String targetFileName = xmlName == null || xmlName.isEmpty() ? javaName : xmlName;
            if (targetFileName == null || targetFileName.isEmpty()) {
                scanIncomplete = true;
                continue;
            }
            ArrayList<ViewBean> views = projectData.d(targetFileName);
            if (views == null) scanIncomplete = true;
            if (javaName != null && !javaName.isEmpty()) {
                try {
                    String source = javaCodeGenerator.getFileSrc(javaName, projectRegistry, projectData, jC.c(sc_id));
                    if (source == null) scanIncomplete = true;
                    else deepScanTextBuilder.append(source).append("\n");
                } catch (Exception exception) {
                    scanIncomplete = true;
                }
            }

            if (file != syntheticMain && xmlName != null && !xmlName.isEmpty()) {
                try {
                    String layoutSource = javaCodeGenerator.getFileSrc(xmlName, projectRegistry, projectData, jC.c(sc_id));
                    if (layoutSource == null || layoutSource.isEmpty()) scanIncomplete = true;
                    else deepScanTextBuilder.append(layoutSource).append("\n");
                } catch (Exception exception) {
                    scanIncomplete = true;
                }
            }

            if (views != null) {
                for (ViewBean view : views) {
                    if (view == null) {
                        scanIncomplete = true;
                        continue;
                    }
                    if (view.inject != null && !view.inject.isEmpty()) {
                        deepScanTextBuilder.append(view.inject).append("\n");
                    }
                    if (view.image != null && view.image.resName != null && !view.image.resName.equals("NONE")) {
                        usedResources.add(view.image.resName);
                    }
                    if (view.layout != null && view.layout.backgroundResource != null && !view.layout.backgroundResource.equals("NONE")) {
                        usedResources.add(view.layout.backgroundResource);
                    }
                    if (view.text != null && view.text.textFont != null && !view.text.textFont.equals("default_font")) {
                        usedResources.add(view.text.textFont);
                    }
                    if (view.customView != null && !view.customView.isEmpty()) {
                        usedCustomViews.add(view.customView);
                    }
                }
            }
        }

        String basePath = FileUtil.getExternalStorageDir() + "/.sketchware/";
        File dataDir = new File(basePath + "data/" + sc_id);
        ProjectSettings projectSettings = new ProjectSettings(sc_id);
        boolean customJavaEnabled = "true".equals(projectSettings.getValue(
                ProjectSettings.SETTING_ENABLE_CUSTOM_JAVA, "false"));
        boolean customManifestEnabled = "true".equals(projectSettings.getValue(
                ProjectSettings.SETTING_ENABLE_CUSTOM_MANIFEST, "false"));

        scanIncomplete |= !appendDeepScanFiles(new File(dataDir, "files/java"), deepScanTextBuilder);
        scanIncomplete |= !appendDeepScanFiles(new File(dataDir, "files/resource"), deepScanTextBuilder);
        if (customJavaEnabled) {
            scanIncomplete |= !appendDeepScanFiles(new File(dataDir, "custom_java"), deepScanTextBuilder);
        }
        if (customManifestEnabled) {
            scanIncomplete |= !appendDeepScanFile(new File(dataDir, "custom_manifest.xml"), deepScanTextBuilder);
        }

        String fullDeepText = deepScanTextBuilder.toString();
        if (scanIncomplete) {
            throw new IllegalStateException("The project scan could not read every active source file. No resources were marked unused.");
        }
        if (hasDynamicResourceTypeLookup(fullDeepText)) {
            throw new IllegalStateException("The project uses a dynamic resource type lookup. No resources were marked unused because their usage cannot be verified safely.");
        }

        ArrayList<ProjectResourceBean> images = resourceRegistry.b;
        if (images != null) {
            for (ProjectResourceBean img : images) {
                if (img == null || img.resName == null || img.resName.equals("app_icon") || img.resName.equals("NONE")) continue;

                if (!usedResources.contains(img.resName)
                        && !isReferenced(fullDeepText, img.resName, "@drawable/", "@mipmap/", "R.drawable.", "R.mipmap.", "getIdentifier:drawable", "getIdentifier:mipmap")) {
                    unusedList.add(new UnusedResource(1, img.resName, "Unused Image Drawable", img));
                }
            }
        }

        ArrayList<ProjectResourceBean> sounds = resourceRegistry.c;
        if (sounds != null) {
            for (ProjectResourceBean snd : sounds) {
                if (snd == null) continue;
                if (snd.resName != null && !usedResources.contains(snd.resName)
                        && !isReferenced(fullDeepText, snd.resName, "@raw/", "R.raw.", "getIdentifier:raw")) {
                    unusedList.add(new UnusedResource(2, snd.resName, "Unused Audio File", snd));
                }
            }
        }

        ArrayList<ProjectResourceBean> fonts = resourceRegistry.d;
        if (fonts != null) {
            for (ProjectResourceBean fnt : fonts) {
                if (fnt == null) continue;
                if (fnt.resName != null && !usedResources.contains(fnt.resName)
                        && !isReferenced(fullDeepText, fnt.resName, "@font/", "R.font.", "getIdentifier:font")) {
                    unusedList.add(new UnusedResource(3, fnt.resName, "Unused Font File", fnt));
                }
            }
        }

        ArrayList<ProjectFileBean> customViews = projectRegistry.c();
        if (!scanIncomplete && customViews != null) {
            for (ProjectFileBean cv : customViews) {
                if (cv == null || cv.fileName == null) continue;
                String rawName = cv.fileName.replace(".xml", "");
                if (!usedCustomViews.contains(cv.fileName) && !usedCustomViews.contains(cv.getXmlName())
                        && !isReferenced(fullDeepText, rawName, "@layout/", "R.layout.")) {
                    unusedList.add(new UnusedResource(4, cv.getXmlName(), "Unused Custom Layout", cv));
                }
            }
        }

        return unusedList;
    }

    /**
     * Match actual resource references, not arbitrary occurrences of a resource's name.
     * A plain word match creates false positives (for example a Java variable named "logo")
     * and makes it impossible to trust the unused-resource list.
     */
    private static boolean isReferenced(String fullDeepText, String resName, String... prefixes) {
        if (fullDeepText == null || fullDeepText.isEmpty() || resName == null || resName.isEmpty()) return false;
        String escapedName = Pattern.quote(resName);
        for (String prefix : prefixes) {
            if (prefix.startsWith("getIdentifier:")) {
                String type = prefix.substring("getIdentifier:".length());
                if (hasGetIdentifierReference(fullDeepText, resName, type)) return true;
                continue;
            }
            Pattern reference = Pattern.compile(
                    Pattern.quote(prefix) + escapedName + "(?![A-Za-z0-9_])");
            if (reference.matcher(fullDeepText).find()) return true;
        }
        return false;
    }

    private static boolean hasDynamicResourceTypeLookup(String source) {
        for (List<String> arguments : getIdentifierArguments(source)) {
            if (arguments.size() < 3 || getStringLiteral(arguments.get(1)) == null) return true;
        }
        return false;
    }

    private static boolean hasGetIdentifierReference(String source, String resourceName, String resourceType) {
        for (List<String> arguments : getIdentifierArguments(source)) {
            if (arguments.size() < 3) return true;
            String type = getStringLiteral(arguments.get(1));
            if (!resourceType.equals(type)) continue;
            String name = getStringLiteral(arguments.get(0));
            if (name == null || resourceName.equals(name)) return true;
        }
        return false;
    }

    private static List<List<String>> getIdentifierArguments(String source) {
        List<List<String>> calls = new ArrayList<>();
        if (source == null || source.isEmpty()) return calls;

        String methodName = "getIdentifier";
        int searchFrom = 0;
        while (searchFrom < source.length()) {
            int methodStart = source.indexOf(methodName, searchFrom);
            if (methodStart < 0) break;
            int methodEnd = methodStart + methodName.length();
            searchFrom = methodEnd;
            if ((methodStart > 0 && Character.isJavaIdentifierPart(source.charAt(methodStart - 1)))
                    || (methodEnd < source.length() && Character.isJavaIdentifierPart(source.charAt(methodEnd)))) {
                continue;
            }

            int open = methodEnd;
            while (open < source.length() && Character.isWhitespace(source.charAt(open))) open++;
            if (open >= source.length() || source.charAt(open) != '(') continue;

            List<String> arguments = new ArrayList<>();
            int argumentStart = open + 1;
            int nesting = 0;
            char quote = 0;
            boolean escaped = false;
            boolean closed = false;

            for (int i = argumentStart; i < source.length(); i++) {
                char current = source.charAt(i);
                if (quote != 0) {
                    if (escaped) {
                        escaped = false;
                    } else if (current == '\\') {
                        escaped = true;
                    } else if (current == quote) {
                        quote = 0;
                    }
                    continue;
                }
                if (current == '"' || current == '\'' || current == '`') {
                    quote = current;
                } else if (current == '(' || current == '[' || current == '{') {
                    nesting++;
                } else if (current == ')' || current == ']' || current == '}') {
                    if (current == ')' && nesting == 0) {
                        arguments.add(source.substring(argumentStart, i).trim());
                        calls.add(arguments);
                        closed = true;
                        break;
                    }
                    nesting--;
                    if (nesting < 0) break;
                } else if (current == ',' && nesting == 0) {
                    arguments.add(source.substring(argumentStart, i).trim());
                    argumentStart = i + 1;
                }
            }
            if (!closed) calls.add(new ArrayList<>());
        }
        return calls;
    }

    private static String getStringLiteral(String value) {
        if (value == null || value.length() < 2) return null;
        char first = value.charAt(0);
        char last = value.charAt(value.length() - 1);
        if ((first == '"' || first == '\'') && first == last) {
            return value.substring(1, value.length() - 1);
        }
        return null;
    }

    private static boolean appendDeepScanFiles(File dir, StringBuilder builder) {
        try {
            if (dir == null || !dir.exists()) return true;
            if (!dir.isDirectory()) return false;
            File[] files = dir.listFiles();
            if (files == null) return false;

            boolean complete = true;
            for (File file : files) {
                if (file.isDirectory()) complete &= appendDeepScanFiles(file, builder);
                else complete &= appendDeepScanFile(file, builder);
            }
            return complete;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static boolean appendDeepScanFile(File file, StringBuilder builder) {
        try {
            if (file == null || !file.exists()) return false;
            if (!file.isFile()) return true;
            String name = file.getName().toLowerCase(Locale.ROOT);
            if (name.endsWith(".xml") || name.endsWith(".java") || name.endsWith(".kt")
                    || name.endsWith(".json") || name.endsWith(".gradle") || name.endsWith(".pro")) {
                if (!file.canRead()) return false;
                String contents = FileUtil.readFile(file.getAbsolutePath());
                if (contents == null || (contents.isEmpty() && file.length() > 0)) return false;
                builder.append(contents).append("\n");
            }
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

}
