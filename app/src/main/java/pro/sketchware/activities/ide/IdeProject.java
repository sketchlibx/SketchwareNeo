package pro.sketchware.activities.ide;

import android.content.Context;

import com.besome.sketch.Config;
import com.besome.sketch.beans.HistoryViewBean;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.SrcCodeBean;
import com.besome.sketch.beans.ViewBean;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import a.a.a.Jx;
import a.a.a.Lx;
import a.a.a.Ox;
import a.a.a.ProjectBuilder;
import a.a.a.cC;
import a.a.a.eC;
import a.a.a.jC;
import a.a.a.jq;
import a.a.a.lC;
import a.a.a.yq;
import mod.hey.studios.project.ProjectSettings;
import neo.sketchware.buildtools.BuildToolVersions;
import pro.sketchware.activities.editor.gradle.CustomGradleBuildManager;
import pro.sketchware.managers.inject.InjectRootLayoutManager;
import pro.sketchware.tools.ViewBeanParser;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.relativelayout.CircularDependencyDetector;

public class IdeProject {

    public final String scId;
    public final File dataDirectory;
    public final String packageName;
    private final Context context;

    public IdeProject(Context context, String scId) {
        this.context = context.getApplicationContext();
        this.scId = scId;
        dataDirectory = new File(FileUtil.getExternalStorageDir() + "/.sketchware/data/" + scId);
        packageName = String.valueOf(lC.b(scId).get("my_sc_pkg_name"));
    }

    public File data(String relativePath) {
        return new File(dataDirectory, relativePath);
    }

    public List<File> editableRoots() {
        return new ArrayList<>(Arrays.asList(data("files/java"), data("files/resource"), data("files/assets"),
                data("files/native_libs"), data("files/jni")));
    }

    public boolean isOverridden(IdeNode node) {
        if (node.file == null || !node.file.isFile()) return false;
        return switch (node.kind) {
            case SCREEN_JAVA -> isCustomJavaEnabled();
            case MANIFEST -> isEnabled(ProjectSettings.SETTING_ENABLE_CUSTOM_MANIFEST);
            case GRADLE -> isEnabled(ProjectSettings.SETTING_ENABLE_CUSTOM_GRADLE);
            default -> true;
        };
    }

    public IdeNode buildTree() {
        IdeNode root = new IdeNode(scId, scId, IdeNode.Kind.FOLDER, -1, null);
        IdeNode app = root.child("app", IdeNode.Kind.FOLDER, null);
        app.expanded = true;
        IdeNode manifests = app.child("manifests", IdeNode.Kind.FOLDER, null);
        manifests.expanded = true;
        IdeNode java = app.child("java", IdeNode.Kind.FOLDER, data("files/java"));
        java.expanded = true;
        IdeNode packageFolder = java;
        for (String part : packageName.split("\\.")) {
            packageFolder = packageFolder.child(part, IdeNode.Kind.FOLDER, new File(packageFolder.file, part));
        }
        IdeNode res = app.child("res", IdeNode.Kind.FOLDER, data("files/resource"));
        IdeNode gradle = root.child("Gradle Scripts", IdeNode.Kind.FOLDER, null);

        addGenerated(manifests, packageFolder, res);
        addGradle(gradle);
        addDisk(java, data("files/java"));
        addDisk(res, data("files/resource"));
        addOptional(app, "assets", data("files/assets"));
        addOptional(app, "jniLibs", data("files/native_libs"));
        addOptional(app, "cpp", data("files/jni"));
        File proguard = data("proguard.pro");
        if (proguard.isFile()) app.child("proguard-rules.pro", IdeNode.Kind.FILE, proguard);
        return root;
    }

    private void addOptional(IdeNode parent, String name, File directory) {
        addDisk(parent.child(name, IdeNode.Kind.FOLDER, directory), directory);
    }

    private yq loadGenerator() {
        yq generator = new yq(context, scId);
        generator.a(jC.c(scId), jC.b(scId), jC.a(scId), yq.ExportType.SOURCE_CODE_VIEWING);
        return generator;
    }

    private void addGenerated(IdeNode manifests, IdeNode javaFolder, IdeNode res) {
        yq generator = loadGenerator();
        var fileManager = jC.b(scId);
        var dataManager = jC.a(scId);
        ProjectBuilder builder = new ProjectBuilder(context, generator);
        builder.buildBuiltInLibraryInformation();
        ArrayList<SrcCodeBean> sources = generator.a(fileManager, dataManager, builder.getBuiltInLibraryManager());

        Set<String> screens = new HashSet<>();
        Set<String> layouts = new HashSet<>();
        for (ProjectFileBean bean : screenFiles()) {
            if (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) screens.add(bean.getJavaName());
            layouts.add(bean.getXmlName());
        }

        for (SrcCodeBean bean : sources) {
            String name = bean.srcFileName;
            IdeNode node;
            if (screens.contains(name)) {
                node = javaFolder.child(name, IdeNode.Kind.SCREEN_JAVA, data("custom_java/" + name));
            } else if (name.endsWith(".java")) {
                node = javaFolder.child(name, IdeNode.Kind.READ_ONLY, null);
            } else if (name.equals("AndroidManifest.xml")) {
                node = manifests.child(name, IdeNode.Kind.MANIFEST, data("custom_manifest.xml"));
            } else if (layouts.contains(name)) {
                node = res.child("layout", IdeNode.Kind.FOLDER, data("files/resource/layout"))
                        .child(name, IdeNode.Kind.LAYOUT, null);
            } else if (name.equals("colors.xml") || name.equals("strings.xml") || name.equals("styles.xml")) {
                node = res.child("values", IdeNode.Kind.FOLDER, data("files/resource/values"))
                        .child(name, IdeNode.Kind.RESOURCE, data("files/resource/values/" + name));
            } else if (name.endsWith(".xml")) {
                node = res.child("xml", IdeNode.Kind.FOLDER, data("files/resource/xml"))
                        .child(name, IdeNode.Kind.RESOURCE, data("files/resource/xml/" + name));
            } else {
                continue;
            }
            node.source = bean.source;
        }
    }

    private List<ProjectFileBean> screenFiles() {
        List<ProjectFileBean> beans = new ArrayList<>(jC.b(scId).b());
        beans.addAll(jC.b(scId).c());
        return beans;
    }

    public ProjectFileBean screen(String javaName) {
        for (ProjectFileBean bean : screenFiles()) {
            if (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY && bean.getJavaName().equals(javaName)) {
                return bean;
            }
        }
        return null;
    }

    public void ensureGradleFiles() throws IOException {
        IdeNode gradle = new IdeNode("Gradle Scripts", scId, IdeNode.Kind.FOLDER, 0, null);
        addGradle(gradle);
        for (IdeNode node : gradle.children) {
            if (!node.file.isFile()) write(node.file, node.source);
        }
    }

    public String generateFromBlocks(ProjectFileBean bean) {
        yq generator = loadGenerator();
        return new Jx(generator.N, bean, jC.a(scId)).generateCode(false, scId);
    }

    private void addGradle(IdeNode gradle) {
        yq generator = loadGenerator();
        ProjectSettings settings = new ProjectSettings(scId);
        int minSdk = settings.getMinSdkVersion();
        if (generator.N.isGoogleBillingEnabled) minSdk = Math.max(minSdk, 23);
        String appGradle = Lx.getBuildGradleString(settings.getCompileSdkVersion(), minSdk,
                settings.getValue(ProjectSettings.SETTING_TARGET_SDK_VERSION,
                        String.valueOf(Config.VAR_DEFAULT_TARGET_SDK_VERSION)),
                generator.N, isEnabled(ProjectSettings.SETTING_ENABLE_VIEWBINDING), true);

        addGradleFile(gradle, "build.gradle (Module: app)", CustomGradleBuildManager.FILE_APP_BUILD, appGradle);
        addGradleFile(gradle, "build.gradle (Project)", CustomGradleBuildManager.FILE_BUILD,
                Lx.c(BuildToolVersions.getSelectedAgpVersion(context), "4.4.3"));
        addGradleFile(gradle, "gradle.properties", CustomGradleBuildManager.FILE_PROPERTIES,
                "android.enableR8.fullMode=false\nandroid.enableJetifier=true\nandroid.useAndroidX=true\n");
        addGradleFile(gradle, "settings.gradle", CustomGradleBuildManager.FILE_SETTINGS, Lx.a());
    }

    private void addGradleFile(IdeNode parent, String label, String fileName, String generated) {
        IdeNode node = parent.child(label, IdeNode.Kind.GRADLE, data("custom_gradle/" + fileName));
        node.source = generated;
    }

    private void addDisk(IdeNode parent, File directory) {
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.isDirectory()) {
                IdeNode folder = parent.child(file.getName(), IdeNode.Kind.FOLDER, file);
                if (folder.file == null) folder.file = file;
                addDisk(folder, file);
            } else {
                parent.child(file.getName(), IdeNode.Kind.FILE, file);
            }
        }
    }

    public boolean isCustomJavaEnabled() {
        return isEnabled(ProjectSettings.SETTING_ENABLE_CUSTOM_JAVA);
    }

    private boolean isEnabled(String key) {
        return "true".equals(new ProjectSettings(scId).getValue(key, "false"));
    }

    public String read(IdeNode node) {
        return switch (node.kind) {
            case LAYOUT -> generateLayout(node.name);
            case SCREEN_JAVA, MANIFEST, RESOURCE, GRADLE -> isOverridden(node)
                    ? FileUtil.readFile(node.file.getAbsolutePath()) : node.source;
            case READ_ONLY -> node.source;
            default -> FileUtil.readFile(node.file.getAbsolutePath());
        };
    }

    public void save(IdeNode node, String text) throws Exception {
        if (node.kind == IdeNode.Kind.LAYOUT) {
            saveLayout(node.name, text);
            return;
        }
        write(node.file, text);
        if (node.kind == IdeNode.Kind.SCREEN_JAVA) {
            new ProjectSettings(scId).setValue(ProjectSettings.SETTING_ENABLE_CUSTOM_JAVA, "true");
        } else if (node.kind == IdeNode.Kind.GRADLE) {
            ensureGradleFiles();
            new ProjectSettings(scId).setValue(ProjectSettings.SETTING_ENABLE_CUSTOM_GRADLE, "true");
        } else if (node.kind == IdeNode.Kind.MANIFEST) {
            new ProjectSettings(scId).setValue(ProjectSettings.SETTING_ENABLE_CUSTOM_MANIFEST, "true");
        }
    }

    private void write(File file, String text) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create " + parent.getName());
        }
        try (OutputStream output = new FileOutputStream(file)) {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String generateLayout(String name) {
        ArrayList<ProjectFileBean> beans = new ArrayList<>(jC.b(scId).b());
        beans.addAll(jC.b(scId).c());
        for (ProjectFileBean bean : beans) {
            if (!name.equals(bean.getXmlName())) continue;
            Ox generator = new Ox(new jq(), bean);
            generator.setExcludeAppCompat(true);
            generator.a(eC.a(jC.a(scId).d(name)), jC.a(scId).h(name));
            return generator.b();
        }
        return "";
    }

    private void saveLayout(String name, String xml) throws Exception {
        ArrayList<ViewBean> oldLayout = jC.a(scId).d(name);
        ViewBeanParser parser = new ViewBeanParser(xml, oldLayout);
        parser.setSkipRoot(true);
        ArrayList<ViewBean> layout = parser.parse();

        for (ViewBean bean : layout) {
            boolean constraint = isConstraint(bean);
            for (ViewBean old : oldLayout) {
                if (!bean.id.equals(old.id)) continue;
                if (old.type == ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT || isConstraint(old)) {
                    constraint = true;
                    bean.customView = old.customView;
                } else if (bean.type == 0 || bean.type == 14) {
                    bean.type = old.type;
                    bean.clearClassInfo();
                }
                break;
            }
            if (constraint) {
                bean.type = ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT;
                bean.convert = "androidx.constraintlayout.widget.ConstraintLayout";
                bean.isCustomWidget = false;
            }
        }

        for (ViewBean child : layout) {
            for (ViewBean parent : layout) {
                if (!"root".equals(child.parent) && child.parent.equals(parent.id)) {
                    child.parentType = parent.type;
                    break;
                }
            }
            child.parentClassInfo = null;
        }

        for (ViewBean bean : layout) {
            if (bean.parentAttributes == null) continue;
            CircularDependencyDetector detector = new CircularDependencyDetector(layout, bean);
            for (String attribute : bean.parentAttributes.keySet()) {
                if (!detector.isLegalAttribute(bean.parentAttributes.get(attribute), attribute)) {
                    throw new IllegalStateException("Circular dependency in " + bean.name);
                }
            }
        }

        new InjectRootLayoutManager(scId).set(name, InjectRootLayoutManager.toRoot(parser.getRootAttributes()));
        HistoryViewBean history = new HistoryViewBean();
        history.actionOverride(layout, oldLayout);
        var historyManager = cC.c(scId);
        if (!historyManager.c.containsKey(name)) historyManager.e(name);
        historyManager.a(name);
        historyManager.a(name, history);
        jC.a(scId).c.put(name, layout);
    }

    private boolean isConstraint(ViewBean bean) {
        return bean.convert != null && bean.convert.contains("ConstraintLayout");
    }
}
