package pro.sketchware.activities.ide;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.documentfile.provider.DocumentFile;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.editor.manage.library.ManageLibraryActivity;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import io.github.rosemoe.sora.event.ContentChangeEvent;
import io.github.rosemoe.sora.widget.CodeEditor;
import io.github.rosemoe.sora.widget.EditorSearcher;
import mod.agus.jcoderz.editor.manage.permission.ManagePermissionActivity;
import mod.hey.studios.code.SrcCodeEditor;
import mod.hey.studios.ide.diagnostics.Diagnostic;
import mod.hey.studios.ide.diagnostics.GradleLogParser;
import mod.sketchlibx.importer.GradleParser;
import mod.sketchlibx.terminal.TerminalBuildBridge;
import pro.sketchware.R;
import pro.sketchware.activities.editor.gradle.CustomGradleBuildManager;
import pro.sketchware.activities.editor.gradle.GradleFileValidator;
import pro.sketchware.activities.editor.gradle.GradleSyncEngine;
import pro.sketchware.activities.editor.gradle.ManageGradleActivity;
import pro.sketchware.activities.preview.LayoutPreviewActivity;
import pro.sketchware.databinding.ActivityNeoIdeBinding;
import pro.sketchware.databinding.ItemIdeLogBinding;
import pro.sketchware.databinding.ItemIdeNodeBinding;
import pro.sketchware.databinding.ItemIdeTabBinding;
import pro.sketchware.utility.EditorUtils;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;

public class NeoIdeActivity extends BaseAppCompatActivity {

    private static final String[] SYMBOLS = {
            "    ", "{", "}", "(", ")", ";", "=", "\"", ".", "<", ">", "/", "[", "]", "!", "&", "|", "+", "-", "*", ":"
    };

    private final List<IdeTab> tabs = new ArrayList<>();
    private final List<Row> visibleNodes = new ArrayList<>();
    private final List<LogLine> logLines = new ArrayList<>();
    private final Set<String> loadingKeys = new HashSet<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final TreeAdapter treeAdapter = new TreeAdapter();
    private final LogAdapter logAdapter = new LogAdapter();

    private ActivityNeoIdeBinding binding;
    private IdeProject project;
    private IdeNode root;
    private IdeTab activeTab;
    private ExplorerFileActions fileActions;
    private ActivityResultLauncher<String[]> importLauncher;
    private File importTarget;
    private File selectedFolder;
    private boolean compactFolders = true;
    private boolean showHidden = true;
    private boolean sortByType;
    private boolean wordWrap;
    private boolean building;
    private boolean buildExpanded;
    private String builtApkPath;
    private String buildOutput;
    private long buildStartedAt;
    private boolean cancelling;
    private AtomicBoolean syncCancel;
    private final Runnable buildTimer = new Runnable() {
        @Override
        public void run() {
            if (!building) return;
            long seconds = (SystemClock.elapsedRealtime() - buildStartedAt) / 1000;
            binding.buildTime.setText(String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60));
            binding.buildTime.postDelayed(this, 1000);
        }
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ActivityNeoIdeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        project = new IdeProject(this, getIntent().getStringExtra("sc_id"));

        fileActions = new ExplorerFileActions(this, project.editableRoots(), project.packageName, fileListener());
        importLauncher = registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(),
                this::importFiles);
        setupInsets();
        setupToolbar();
        setupTabs();
        setupExplorer();
        setupFindPanel();
        setupBuildPanel();
        setupSyncCard();
        setupSymbolBar();
        updateActions();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                leave();
            }
        });

        reloadTree(true);
    }

    private void setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.drawer, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets keyboard = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottom = Math.max(bars.bottom, keyboard.bottom);
            binding.content.setPadding(bars.left, bars.top, bars.right, bottom);
            binding.drawerPanel.setPadding(bars.left, bars.top, 0, bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewGroup.LayoutParams params = binding.drawerPanel.getLayoutParams();
        params.width = Math.min(SketchwareUtil.dpToPx(320),
                getResources().getDisplayMetrics().widthPixels - SketchwareUtil.dpToPx(48));
        binding.drawerPanel.setLayoutParams(params);
    }

    private void setupToolbar() {
        binding.title.setText("Neo IDE [" + project.scId + "]");
        binding.menu.setOnClickListener(v -> binding.drawer.openDrawer(GravityCompat.START));
        binding.undo.setOnClickListener(v -> {
            if (activeTab != null) activeTab.editor.undo();
            updateActions();
        });
        binding.redo.setOnClickListener(v -> {
            if (activeTab != null) activeTab.editor.redo();
            updateActions();
        });
        binding.save.setOnClickListener(v -> {
            if (activeTab != null) save(activeTab);
        });
        binding.more.setOnClickListener(this::showMoreOptions);
        binding.run.setOnClickListener(v -> toggleBuild());
        binding.openFiles.setOnClickListener(v -> showOpenFiles());
        binding.path.setOnClickListener(v -> showFileInfo());
        styleRunButton();
    }

    private void showMoreOptions(View anchor) {
        List<IdePopup.Item> items = new ArrayList<>();
        items.add(new IdePopup.Item("Save all", R.drawable.ic_mtrl_save, this::saveAll));
        items.add(new IdePopup.Item("Find & replace", R.drawable.ic_mtrl_search,
                () -> binding.findPanel.setVisibility(View.VISIBLE)));
        items.add(new IdePopup.Item("Find in files", R.drawable.ic_mtrl_search, () -> searchProject("")));
        items.add(new IdePopup.Item("Find usages of file", R.drawable.ic_mtrl_preview, () -> {
            if (activeTab != null) searchProject(baseName(activeTab.node.name));
        }));
        if (activeTab != null && activeTab.node.kind == IdeNode.Kind.SCREEN_JAVA) {
            items.add(new IdePopup.Item("Convert code to blocks", R.drawable.ic_mtrl_sync, this::convertActiveTab));
        }
        if (activeTab != null && (activeTab.node.kind == IdeNode.Kind.LAYOUT || isLayoutFile(activeTab.node))) {
            items.add(new IdePopup.Item("Layout preview", R.drawable.ic_mtrl_preview, this::previewLayout));
        }
        if (activeTab != null && activeTab.editor.isEditable()) {
            items.add(new IdePopup.Item("Format code", R.drawable.ic_mtrl_formattext, this::formatCode));
        }
        if (activeTab != null && activeTab.node.kind == IdeNode.Kind.GRADLE) {
            items.add(new IdePopup.Item("Sync Gradle", R.drawable.ic_mtrl_sync, this::startSync));
        }
        items.add(new IdePopup.Item("Word wrap", R.drawable.ic_mtrl_formattext, wordWrap, () -> {
            wordWrap = !wordWrap;
            for (IdeTab tab : tabs) tab.editor.setWordwrap(wordWrap);
        }));
        items.add(new IdePopup.Item("Permission manager", R.drawable.ic_mtrl_shield_check,
                () -> openScreen(ManagePermissionActivity.class)));
        items.add(new IdePopup.Item("Gradle manager", R.drawable.ic_mtrl_gradle,
                () -> openScreen(ManageGradleActivity.class)));
        items.add(new IdePopup.Item("Library manager", R.drawable.ic_mtrl_import,
                () -> openScreen(ManageLibraryActivity.class)));
        items.add(new IdePopup.Item("Close other files", R.drawable.ic_mtrl_close, () -> {
            for (IdeTab tab : new ArrayList<>(tabs)) {
                if (tab != activeTab && !tab.modified) removeTab(tab);
            }
        }));
        IdePopup.show(anchor, items);
    }

    private void updateActions() {
        CodeEditor editor = activeTab == null ? null : activeTab.editor;
        setEnabled(binding.undo, editor != null && editor.isEditable() && editor.canUndo());
        setEnabled(binding.redo, editor != null && editor.isEditable() && editor.canRedo());
        setEnabled(binding.save, activeTab != null && activeTab.modified);
    }

    private void setEnabled(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : 0.32f);
    }

    private void showFileInfo() {
        if (activeTab == null) return;
        IdeNode node = activeTab.node;
        boolean onDisk = node.file != null && node.file.isFile();
        String origin = onDisk ? "Custom file (.sketchware/data/" + project.scId + "/…)"
                : "Generated by Sketchware Neo from the project";
        String path = onDisk ? node.file.getAbsolutePath() : "Not written to disk (generated)";
        IdeDialogs.fileInfo(this, node.name, displayPath(node), origin, path);
    }

    private String displayPath(IdeNode node) {
        String path;
        if (node.file != null && node.file.isFile()) {
            String full = node.file.getAbsolutePath();
            String data = project.dataDirectory.getAbsolutePath();
            path = full.startsWith(data) ? "data" + full.substring(data.length()) : full;
        } else {
            path = node.path.substring(node.path.indexOf('/') + 1);
        }
        return "{" + project.scId + "}\\" + path.replace('/', '\\');
    }

    private void openScreen(Class<?> screen) {
        Intent intent = new Intent(this, screen);
        intent.putExtra("sc_id", project.scId);
        startActivity(intent);
    }

    private String baseName(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private void searchProject(String query) {
        new ProjectSearchDialog(this, project.dataDirectory,
                new HashSet<>(Arrays.asList("logic", "view", "file", "resource", "library")), this::openFile).show(query);
    }

    private CodeEditor createEditor(IdeNode node, String text) {
        CodeEditor editor = new CodeEditor(this);
        binding.editors.addView(editor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        editor.setTypefaceText(EditorUtils.getTypeface(this));
        editor.setTextSize(12);
        editor.setPinLineNumber(true);
        editor.setWordwrap(wordWrap);
        IdeLanguages.apply(editor, node.file != null ? node.file.getName() : node.name);
        editor.setText(text);
        editor.setEditable(node.kind != IdeNode.Kind.READ_ONLY);
        return editor;
    }

    private void setupTabs() {
        binding.bannerClose.setOnClickListener(v -> binding.banner.setVisibility(View.GONE));
    }

    private void addTabView(IdeTab tab) {
        ItemIdeTabBinding view = ItemIdeTabBinding.inflate(getLayoutInflater(), binding.tabs, false);
        view.icon.setImageResource(iconFor(tab.node));
        view.icon.setColorFilter(colorFor(tab.node));
        view.name.setText(tab.node.name);
        view.getRoot().setOnClickListener(v -> show(tab));
        view.close.setOnClickListener(v -> closeTab(tab));
        tab.view = view;
        binding.tabs.addView(view.getRoot());
    }

    private void styleTabs() {
        for (IdeTab tab : tabs) {
            boolean selected = tab == activeTab;
            tab.view.getRoot().setCardBackgroundColor(ThemeUtils.getColor(this,
                    selected ? R.attr.colorSecondaryContainer : R.attr.colorSurfaceContainer));
            tab.view.getRoot().setStrokeWidth(selected ? SketchwareUtil.dpToPx(1) : 0);
            tab.view.getRoot().setStrokeColor(ThemeUtils.getColor(this, R.attr.colorPrimary));
            tab.view.name.setTextColor(ThemeUtils.getColor(this,
                    selected ? R.attr.colorOnSecondaryContainer : R.attr.colorOnSurfaceVariant));
        }
    }

    private void showOpenFiles() {
        if (tabs.isEmpty()) return;
        List<IdePopup.Item> items = new ArrayList<>();
        for (IdeTab tab : tabs) {
            items.add(new IdePopup.Item(tab.node.name, iconFor(tab.node), tab == activeTab, () -> show(tab)));
        }
        IdePopup.show(binding.openFiles, items);
    }

    private void setupExplorer() {
        binding.tree.setLayoutManager(new LinearLayoutManager(this));
        binding.tree.setAdapter(treeAdapter);
        binding.projectTitle.setText("Project " + project.scId);
        binding.refresh.setOnClickListener(v -> reloadTree(false));
        binding.searchProject.setOnClickListener(v -> searchProject(""));
        binding.add.setOnClickListener(v -> fileActions.newFile(
                selectedFolder != null ? selectedFolder : project.data("files/java")));
        binding.treeOptions.setOnClickListener(this::showTreeOptions);
        binding.filter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                rebuildVisibleNodes();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void showTreeOptions(View anchor) {
        List<IdePopup.Item> items = new ArrayList<>();
        items.add(new IdePopup.Item("Compact package folders", R.drawable.ic_mtrl_folder, compactFolders, () -> {
            compactFolders = !compactFolders;
            rebuildVisibleNodes();
        }));
        items.add(new IdePopup.Item("Show hidden files", R.drawable.ic_mtrl_preview, showHidden, () -> {
            showHidden = !showHidden;
            rebuildVisibleNodes();
        }));
        items.add(new IdePopup.Item("Sort by type", R.drawable.ic_mtrl_file, sortByType, () -> {
            sortByType = !sortByType;
            rebuildVisibleNodes();
        }));
        items.add(new IdePopup.Item("Expand all", R.drawable.ic_mtrl_arrow_down, () -> {
            setExpanded(root, true);
            rebuildVisibleNodes();
        }));
        items.add(new IdePopup.Item("Collapse all", R.drawable.ic_mtrl_arrow_right, () -> {
            setExpanded(root, false);
            rebuildVisibleNodes();
        }));
        items.add(new IdePopup.Item("Import files", R.drawable.ic_mtrl_import,
                () -> pickFiles(selectedFolder != null ? selectedFolder : project.data("files/assets"))));
        IdePopup.show(anchor, items);
    }

    private void setExpanded(IdeNode node, boolean expanded) {
        if (node == null) return;
        if (node.isFolder()) node.expanded = expanded;
        for (IdeNode child : node.children) setExpanded(child, expanded);
    }

    private void pickFiles(File folder) {
        importTarget = folder;
        importLauncher.launch(new String[]{"*/*"});
    }

    private void importFiles(List<Uri> uris) {
        if (importTarget == null || uris.isEmpty()) return;
        if (!importTarget.isDirectory() && !importTarget.mkdirs()) {
            SketchwareUtil.toastError("Could not create " + importTarget.getName());
            return;
        }
        for (Uri uri : uris) {
            DocumentFile document = DocumentFile.fromSingleUri(this, uri);
            String name = document == null ? null : document.getName();
            if (name == null || name.contains("/")) continue;
            File destination = new File(importTarget, name);
            if (destination.exists()) {
                SketchwareUtil.toastError(name + " already exists");
                continue;
            }
            try (InputStream input = getContentResolver().openInputStream(uri);
                 OutputStream output = new FileOutputStream(destination)) {
                if (input == null) throw new IOException("No data");
                byte[] buffer = new byte[8192];
                int length;
                while ((length = input.read(buffer)) != -1) {
                    output.write(buffer, 0, length);
                }
            } catch (IOException e) {
                SketchwareUtil.toastError("Could not import " + name);
            }
        }
        reloadTree(false);
    }

    private void setLoading(boolean loading) {
        binding.loading.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
    }

    private <T> void runInBackground(Callable<T> task, Consumer<T> onResult, String failure) {
        setLoading(true);
        executor.execute(() -> {
            T value = null;
            Exception error = null;
            try {
                value = task.call();
            } catch (Exception e) {
                error = e;
            }
            T result = value;
            Exception exception = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false);
                if (exception != null) {
                    SketchwareUtil.toastError(failure + ": " + exception.getMessage());
                    loadingKeys.clear();
                } else {
                    onResult.accept(result);
                }
            });
        });
    }

    private void reloadTree(boolean openFirst) {
        List<String> expanded = new ArrayList<>();
        if (root != null) collectExpanded(root, expanded);
        runInBackground(project::buildTree, tree -> {
            root = tree;
            if (expanded.isEmpty()) {
                setExpanded(root, true);
            } else {
                restoreExpanded(root, expanded);
            }
            rebuildVisibleNodes();
            binding.fileCount.setText(countFiles(root) + " files");
            String openPath = getIntent().getStringExtra("open_path");
            if (openFirst && openPath != null) {
                openFile(new File(openPath), 0);
            } else if (openFirst) {
                IdeNode main = find(root, "main.xml");
                if (main != null) open(main, 0);
            }
        }, "Could not load project");
    }

    private void collectExpanded(IdeNode node, List<String> expanded) {
        if (node.expanded) expanded.add(node.path);
        for (IdeNode child : node.children) collectExpanded(child, expanded);
    }

    private void restoreExpanded(IdeNode node, List<String> expanded) {
        if (!expanded.isEmpty()) node.expanded = expanded.contains(node.path);
        for (IdeNode child : node.children) restoreExpanded(child, expanded);
    }

    private void rebuildVisibleNodes() {
        if (root == null) return;
        visibleNodes.clear();
        String query = String.valueOf(binding.filter.getText()).trim().toLowerCase(Locale.ROOT);
        for (IdeNode child : sorted(root)) addVisible(child, "", 0, query);
        treeAdapter.notifyDataSetChanged();
    }

    private List<IdeNode> sorted(IdeNode node) {
        List<IdeNode> children = new ArrayList<>(node.children);
        if (node == root) return children;
        Comparator<IdeNode> order = Comparator.comparing(child -> !child.isFolder());
        if (sortByType) {
            order = order.thenComparing(child -> child.name.substring(child.name.lastIndexOf('.') + 1));
        }
        if (!"app".equals(node.name)) {
            children.sort(order.thenComparing(child -> child.name.toLowerCase(Locale.ROOT)));
        }
        return children;
    }

    private boolean isPackagePath(IdeNode node) {
        if (!node.isFolder() || node.file == null) return false;
        File packageFolder = project.data("files/java/" + project.packageName.replace('.', '/'));
        return packageFolder.getAbsolutePath().startsWith(node.file.getAbsolutePath() + File.separator);
    }

    private void addVisible(IdeNode node, String prefix, int depth, String query) {
        if (!showHidden && node.name.startsWith(".")) return;
        List<IdeNode> children = sorted(node);
        if (compactFolders && query.isEmpty() && children.size() == 1 && children.get(0).isFolder()
                && isPackagePath(node)) {
            addVisible(children.get(0), prefix + node.name + "/", depth, query);
            return;
        }
        boolean filtering = !query.isEmpty();
        if (!filtering || (!node.isFolder() && node.name.toLowerCase(Locale.ROOT).contains(query))) {
            visibleNodes.add(new Row(node, prefix + node.name, filtering ? 0 : depth));
        }
        if (filtering || node.expanded) {
            for (IdeNode child : children) addVisible(child, "", depth + 1, query);
        }
    }

    private int countFiles(IdeNode node) {
        if (!node.isFolder()) return 1;
        int count = 0;
        for (IdeNode child : node.children) count += countFiles(child);
        return count;
    }

    private int iconFor(IdeNode node) {
        if (node.kind == IdeNode.Kind.GRADLE) return R.drawable.ic_mtrl_gradle;
        if (node.kind == IdeNode.Kind.MANIFEST) return R.drawable.ic_mtrl_devices;
        if (node.name.endsWith(".java")) return R.drawable.ic_mtrl_java;
        if (node.name.endsWith(".xml")) return R.drawable.ic_mtrl_code;
        return R.drawable.ic_mtrl_file;
    }

    private int colorFor(IdeNode node) {
        int color = R.color.ide_file;
        if (node.isFolder()) color = R.color.ide_folder;
        else if (node.kind == IdeNode.Kind.GRADLE) color = R.color.ide_gradle;
        else if (node.kind == IdeNode.Kind.MANIFEST) color = R.color.ide_manifest;
        else if (node.name.endsWith(".java")) color = R.color.ide_java;
        else if (node.name.endsWith(".xml")) color = R.color.ide_xml;
        return ContextCompat.getColor(this, color);
    }

    private void open(IdeNode node, int line) {
        binding.drawer.closeDrawer(GravityCompat.START);
        String key = node.kind == IdeNode.Kind.FILE ? node.file.getAbsolutePath() : node.path;
        for (IdeTab tab : tabs) {
            if (tab.key.equals(key)) {
                show(tab);
                goToLine(line);
                return;
            }
        }
        if (node.kind == IdeNode.Kind.FILE && isBinary(node.file)) {
            SketchwareUtil.toast("This file is not a text file");
            return;
        }
        if (!loadingKeys.add(key)) return;
        runInBackground(() -> project.read(node), text -> {
            loadingKeys.remove(key);
            String content = text == null ? "" : text;
            IdeTab tab = new IdeTab(key, node, createEditor(node, content), content);
            tab.editor.subscribeEvent(ContentChangeEvent.class, (event, unsubscribe) -> onTextChanged(tab));
            tabs.add(tab);
            addTabView(tab);
            show(tab);
            goToLine(line);
        }, "Could not open " + node.name);
    }

    private void onTextChanged(IdeTab tab) {
        tab.editor.post(() -> {
            if (!tabs.contains(tab)) return;
            boolean wasModified = tab.modified;
            tab.modified = !tab.saved.equals(tab.editor.getText().toString());
            if (tab.modified && !wasModified && tab.node.kind == IdeNode.Kind.GRADLE) showSyncNeeded();
            updateTabTitle(tab);
            updateActions();
        });
    }

    private void openFile(File file, int line) {
        open(new IdeNode(file.getName(), file.getAbsolutePath(), IdeNode.Kind.FILE, 0, file), line);
    }

    private boolean isBinary(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return name.matches(".*\\.(png|jpg|jpeg|webp|gif|ttf|otf|mp3|wav|ogg|mp4|so|jar|aar|apk|zip|dex|keystore|jks)$")
                || file.length() > 2 * 1024 * 1024;
    }

    private void show(IdeTab tab) {
        activeTab = tab;
        for (IdeTab other : tabs) {
            other.editor.setVisibility(other == tab ? View.VISIBLE : View.GONE);
        }
        binding.empty.setVisibility(View.GONE);
        binding.path.setText(displayPath(tab.node));
        binding.pathIcon.setImageResource(iconFor(tab.node));
        binding.pathIcon.setColorFilter(colorFor(tab.node));
        styleTabs();
        showBanner(tab);
        updateActions();
        treeAdapter.notifyDataSetChanged();
    }

    private void showBanner(IdeTab tab) {
        binding.banner.setVisibility(View.VISIBLE);
        binding.bannerPrimary.setVisibility(View.GONE);
        binding.bannerSecondary.setVisibility(View.GONE);
        binding.bannerActions.setVisibility(View.GONE);
        switch (tab.node.kind) {
            case SCREEN_JAVA -> {
                boolean custom = project.isOverridden(tab.node);
                setBanner(custom ? "Custom Java File" : "Generated Block File", custom
                        ? "The build uses this file. Blocks do not change it."
                        : "Convert your edits to blocks, or keep them as custom Java.");
                setButton(binding.bannerPrimary, "Convert to Block", this::convertActiveTab);
                setButton(binding.bannerSecondary, custom ? "Revert" : "Save as custom", () -> {
                    if (custom) confirmRevert(tab.node);
                    else write(tab);
                });
            }
            case LAYOUT -> setBanner("Live Layout XML Sync",
                    "Saving this XML updates the visual designer.");
            case MANIFEST -> setBanner("Android Manifest", "Saving an edit switches to a custom manifest.");
            case RESOURCE -> setBanner("Resource File", "Saving writes this file into the project resources.");
            case GRADLE -> {
                setBanner("Gradle Configuration", "Saving an edit enables custom Gradle for this project.");
                setButton(binding.bannerPrimary, "Open Gradle Manager",
                        () -> openScreen(ManageGradleActivity.class));
            }
            case READ_ONLY -> setBanner("Generated File", "Created at build time. Read only.");
            default -> binding.banner.setVisibility(View.GONE);
        }
    }

    private void setBanner(String title, String message) {
        binding.bannerTitle.setText(title);
        binding.bannerMessage.setText(message);
    }

    private void setButton(MaterialButton button, String text, Runnable action) {
        binding.bannerActions.setVisibility(View.VISIBLE);
        button.setText(text);
        button.setVisibility(View.VISIBLE);
        button.setOnClickListener(v -> action.run());
    }

    private void convertActiveTab() {
        IdeTab tab = activeTab;
        ProjectFileBean screen = tab == null ? null : project.screen(tab.node.name);
        if (screen == null || tab.node.kind != IdeNode.Kind.SCREEN_JAVA) {
            SketchwareUtil.toast("Open a screen's Java file first");
            return;
        }
        boolean overridden = project.isOverridden(tab.node);
        runInBackground(() -> overridden ? project.generateFromBlocks(screen) : tab.node.source, original ->
                new IdeConvertSheet(this, new IdeBlockSync(project.scId, screen), tab.node.name, original,
                        tab.editor.getText().toString(),
                        count -> onConverted(tab, screen, original, count)).show(), "Could not generate code");
    }

    private void onConverted(IdeTab tab, ProjectFileBean screen, String original, int count) {
        setResult(RESULT_OK);
        SketchwareUtil.toast(count + " event(s) converted to blocks");
        IdeBlockSync sync = new IdeBlockSync(project.scId, screen);
        if (sync.changedOutsideEvents(original, tab.editor.getText().toString())) {
            SketchwareUtil.toast("Other edits are still unsaved in the editor");
            reloadTree(false);
            return;
        }
        if (tab.node.file.isFile()) {
            IdeDialogs.confirm(this, "Delete the custom copy?",
                    "The build uses the custom file until it is deleted.", "Delete", () -> {
                        if (tab.node.file.delete()) refreshScreenTab(tab, screen);
                    });
        } else {
            refreshScreenTab(tab, screen);
        }
    }

    private void refreshScreenTab(IdeTab tab, ProjectFileBean screen) {
        runInBackground(() -> project.generateFromBlocks(screen), source -> {
            tab.node.source = source;
            tab.saved = source;
            tab.editor.setText(source);
            tab.modified = false;
            updateTabTitle(tab);
            if (tab == activeTab) show(tab);
            reloadTree(false);
        }, "Could not generate code");
    }

    private void goToLine(int line) {
        if (line <= 0 || activeTab == null) return;
        CodeEditor editor = activeTab.editor;
        editor.post(() -> {
            if (line <= editor.getText().getLineCount()) {
                editor.setSelection(line - 1, 0);
                editor.ensureSelectionVisible();
            }
        });
    }

    private void updateTabTitle(IdeTab tab) {
        tab.view.name.setText(tab.modified ? "● " + tab.node.name : tab.node.name);
    }

    private void closeTab(IdeTab tab) {
        if (!tab.modified) {
            removeTab(tab);
            return;
        }
        IdeDialogs.unsaved(this, tab.node.name, "This file has unsaved changes.",
                () -> removeTab(tab), () -> {
                    if (save(tab)) removeTab(tab);
                });
    }

    private void removeTab(IdeTab tab) {
        int index = tabs.indexOf(tab);
        if (index < 0) return;
        tabs.remove(index);
        binding.tabs.removeView(tab.view.getRoot());
        binding.editors.removeView(tab.editor);
        tab.editor.release();
        if (tab != activeTab) return;
        if (!tabs.isEmpty()) {
            show(tabs.get(Math.max(0, index - 1)));
            return;
        }
        activeTab = null;
        binding.empty.setVisibility(View.VISIBLE);
        binding.path.setText("");
        binding.pathIcon.setImageDrawable(null);
        binding.banner.setVisibility(View.GONE);
        updateActions();
    }

    private boolean save(IdeTab tab) {
        if (!tab.modified) return true;
        if (tab.node.kind == IdeNode.Kind.SCREEN_JAVA && !project.isOverridden(tab.node)) {
            show(tab);
            new MaterialAlertDialogBuilder(this)
                    .setTitle(tab.node.name)
                    .setMessage("How should this edit be saved?")
                    .setPositiveButton("Convert to blocks", (dialog, which) -> convertActiveTab())
                    .setNegativeButton("Custom Java", (dialog, which) -> write(tab))
                    .setNeutralButton("Cancel", null)
                    .show();
            return false;
        }
        return write(tab);
    }

    private boolean write(IdeTab tab) {
        try {
            String text = tab.editor.getText().toString();
            project.save(tab.node, text);
            tab.saved = text;
            tab.modified = false;
            updateTabTitle(tab);
            setResult(RESULT_OK);
            if (tab == activeTab) showBanner(tab);
            updateActions();
            treeAdapter.notifyDataSetChanged();
            return true;
        } catch (Exception e) {
            SketchwareUtil.toastError(tab.node.name + ": " + e.getMessage());
            return false;
        }
    }

    private boolean saveAll() {
        for (IdeTab tab : tabs) {
            if (!save(tab)) return false;
        }
        return true;
    }

    private void leave() {
        if (binding.drawer.isDrawerOpen(GravityCompat.START)) {
            binding.drawer.closeDrawer(GravityCompat.START);
            return;
        }
        if (tabs.stream().noneMatch(tab -> tab.modified)) {
            finish();
            return;
        }
        IdeDialogs.unsaved(this, "Unsaved changes", "Some files have unsaved changes.",
                this::finish, () -> {
                    if (saveAll()) finish();
                });
    }

    @Override
    public void onDestroy() {
        if (syncCancel != null) syncCancel.set(true);
        building = false;
        executor.shutdown();
        for (IdeTab tab : tabs) tab.editor.release();
        super.onDestroy();
    }

    private void formatCode() {
        if (activeTab == null || !activeTab.editor.isEditable()) return;
        CodeEditor editor = activeTab.editor;
        String name = activeTab.node.file != null ? activeTab.node.file.getName() : activeTab.node.name;
        String code = editor.getText().toString();
        try {
            String formatted = name.toLowerCase(Locale.ROOT).endsWith(".xml")
                    ? SrcCodeEditor.prettifyXml(code, 4, getIntent())
                    : IdeLanguages.format(name, code);
            if (formatted.equals(code)) {
                SketchwareUtil.toast("Already formatted");
                return;
            }
            var text = editor.getText();
            int lastLine = text.getLineCount() - 1;
            text.replace(0, 0, lastLine, text.getColumnCount(lastLine), formatted);
        } catch (Exception e) {
            SketchwareUtil.toastError("Could not format: " + e.getMessage());
        }
    }

    private boolean isLayoutFile(IdeNode node) {
        if (node.file == null || !node.name.endsWith(".xml")) return false;
        File folder = node.file.getParentFile();
        return folder != null && folder.getName().startsWith("layout");
    }

    private void previewLayout() {
        if (activeTab == null) return;
        Intent intent = new Intent(this, LayoutPreviewActivity.class);
        intent.putExtra("sc_id", project.scId);
        intent.putExtra("title", activeTab.node.name);
        intent.putExtra("xml", activeTab.editor.getText().toString());
        startActivity(intent);
    }

    private void setupSyncCard() {
        binding.syncDismiss.setOnClickListener(v -> {
            if (syncCancel != null) {
                syncCancel.set(true);
                binding.syncTitle.setText("Cancelling sync…");
                binding.syncDismiss.setEnabled(false);
            } else {
                binding.syncCard.setVisibility(View.GONE);
            }
        });
        binding.syncAction.setOnClickListener(v -> startSync());
    }

    private void showSync(String title, String status, boolean running, int icon, int color) {
        binding.syncCard.setVisibility(View.VISIBLE);
        binding.syncTitle.setText(title);
        binding.syncStatus.setText(status);
        binding.syncProgress.setVisibility(running ? View.VISIBLE : View.INVISIBLE);
        binding.syncIcon.setImageResource(icon);
        binding.syncIcon.setColorFilter(ThemeUtils.getColor(this, color));
        binding.syncDismiss.setVisibility(View.VISIBLE);
        binding.syncDismiss.setEnabled(true);
        binding.syncDismiss.setText(running ? "Cancel" : "Close");
        binding.syncAction.setVisibility(running ? View.GONE : View.VISIBLE);
    }

    private void showSyncNeeded() {
        if (syncCancel != null) return;
        showSync("Gradle files changed", "Sync to apply the changes to this project.", false,
                R.drawable.ic_mtrl_sync, R.attr.colorPrimary);
        binding.syncDismiss.setText("Later");
        binding.syncAction.setText("Sync Now");
    }

    private void startSync() {
        if (syncCancel != null) return;
        for (IdeTab tab : tabs) {
            if (tab.node.kind == IdeNode.Kind.GRADLE && !save(tab)) return;
        }
        AtomicBoolean cancel = new AtomicBoolean();
        syncCancel = cancel;
        showSync("Syncing Gradle", "Checking Gradle files", true, R.drawable.ic_mtrl_gradle, R.attr.colorPrimary);
        new Thread(() -> {
            try {
                project.ensureGradleFiles();
                File directory = CustomGradleBuildManager.getDirectory(project.scId);
                for (GradleFileValidator.Issue issue : GradleFileValidator.validate(directory)) {
                    if (issue.severity == GradleFileValidator.Severity.ERROR) {
                        finishSync(false, issue.toString());
                        return;
                    }
                }
                String content = FileUtil.readFile(
                        new File(directory, CustomGradleBuildManager.FILE_APP_BUILD).getAbsolutePath());
                GradleSyncEngine.Result result = GradleSyncEngine.sync(getApplicationContext(), project.scId,
                        new GradleParser().parseDependencyList(content), null, content,
                        new GradleSyncEngine.Listener() {
                            @Override
                            public void onStatus(String message, int done, int total) {
                                runOnUiThread(() -> binding.syncStatus.setText(
                                        total > 0 ? done + "/" + total + "  " + message : message));
                            }

                            @Override
                            public void onDependencyState(String key, GradleSyncEngine.DepState state,
                                                          String error) {
                            }

                            @Override
                            public void onLog(String line) {
                            }
                        }, cancel);
                finishSync(result.success, result.message);
            } catch (Exception e) {
                finishSync(false, String.valueOf(e.getMessage()));
            }
        }).start();
    }

    private void finishSync(boolean success, String message) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            boolean cancelled = syncCancel != null && syncCancel.get();
            syncCancel = null;
            if (cancelled) {
                showSync("Sync cancelled", "Nothing else will be downloaded.", false,
                        R.drawable.ic_mtrl_close, R.attr.colorOnSurfaceVariant);
            } else if (success) {
                showSync("Sync successful", message, false, R.drawable.ic_mtrl_check, R.attr.colorPrimary);
            } else {
                showSync("Sync failed", message, false, R.drawable.ic_mtrl_error_outline, R.attr.colorError);
            }
            binding.syncAction.setVisibility(success ? View.GONE : View.VISIBLE);
            binding.syncAction.setText("Retry");
            reloadTree(false);
        });
    }

    private void setupFindPanel() {
        binding.findNext.setOnClickListener(v -> {
            if (startSearch()) activeTab.editor.getSearcher().gotoNext();
        });
        binding.replaceAll.setOnClickListener(v -> {
            if (!startSearch() || !activeTab.editor.isEditable()) return;
            CodeEditor editor = activeTab.editor;
            editor.postDelayed(() -> {
                if (editor.getSearcher().hasQuery()) {
                    editor.getSearcher().replaceAll(String.valueOf(binding.replaceText.getText()));
                }
            }, 300);
        });
        binding.closeFind.setOnClickListener(v -> {
            if (activeTab != null) activeTab.editor.getSearcher().stopSearch();
            binding.findPanel.setVisibility(View.GONE);
        });
    }

    private boolean startSearch() {
        String query = String.valueOf(binding.findText.getText());
        if (query.isEmpty() || activeTab == null) return false;
        activeTab.editor.getSearcher().search(query,
                new EditorSearcher.SearchOptions(EditorSearcher.SearchOptions.TYPE_NORMAL, true));
        return true;
    }

    private void setupSymbolBar() {
        addKey("◀", () -> moveCursor(0, -1));
        addKey("▲", () -> moveCursor(-1, 0));
        addKey("▼", () -> moveCursor(1, 0));
        addKey("▶", () -> moveCursor(0, 1));
        for (String symbol : SYMBOLS) {
            addKey(symbol.isBlank() ? "TAB" : symbol, () -> {
                if (activeTab != null && activeTab.editor.isEditable()) {
                    activeTab.editor.insertText(symbol, symbol.length());
                }
            });
        }
    }

    private void moveCursor(int lineOffset, int columnOffset) {
        if (activeTab == null) return;
        CodeEditor editor = activeTab.editor;
        var cursor = editor.getCursor();
        int line = Math.max(0, Math.min(cursor.getLeftLine() + lineOffset, editor.getText().getLineCount() - 1));
        int column = Math.max(0, Math.min(cursor.getLeftColumn() + columnOffset,
                editor.getText().getColumnCount(line)));
        editor.setSelection(line, column);
        editor.ensureSelectionVisible();
    }

    private void addKey(String label, Runnable action) {
        TextView key = new TextView(this);
        key.setText(label);
        key.setTextSize(13);
        key.setTypeface(Typeface.MONOSPACE);
        key.setGravity(Gravity.CENTER);
        key.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurface));
        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        key.setBackgroundResource(ripple.resourceId);
        key.setOnClickListener(v -> action.run());
        binding.symbols.addView(key, new ViewGroup.LayoutParams(
                SketchwareUtil.dpToPx(40), ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void setupBuildPanel() {
        binding.buildLog.setLayoutManager(new LinearLayoutManager(this));
        binding.buildLog.setAdapter(logAdapter);
        binding.closeBuild.setOnClickListener(v -> binding.buildPanel.setVisibility(View.GONE));
        binding.expandBuild.setOnClickListener(v -> {
            buildExpanded = !buildExpanded;
            binding.buildLog.setVisibility(buildExpanded ? View.VISIBLE : View.GONE);
        });
        binding.stop.setOnClickListener(v -> cancelBuild());
        binding.stop.setBackgroundTintList(ColorStateList.valueOf(
                ThemeUtils.getColor(this, R.attr.colorErrorContainer)));
        binding.stop.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnErrorContainer));
        binding.fullLog.setOnClickListener(v -> {
            logLines.add(new LogLine(buildOutput, null));
            logAdapter.notifyItemInserted(logLines.size() - 1);
            binding.fullLog.setVisibility(View.GONE);
            showLog();
            binding.buildLog.scrollToPosition(logLines.size() - 1);
        });
        binding.install.setOnClickListener(v -> install());
    }

    private void showLog() {
        buildExpanded = true;
        binding.buildLog.setVisibility(View.VISIBLE);
    }

    private void cancelBuild() {
        TerminalBuildBridge.Host host = TerminalBuildBridge.get(project.scId);
        if (host == null || !building) return;
        cancelling = true;
        binding.buildTitle.setText("Cancelling…");
        binding.buildStatus.setText("Waiting for the current build step to stop");
        binding.buildProgress.setIndicatorColor(ThemeUtils.getColor(this, R.attr.colorError));
        binding.stop.setEnabled(false);
        binding.run.setEnabled(false);
        host.cancelBuild();
    }

    private IdeNode find(IdeNode node, String fileName) {
        if (!node.isFolder() && node.name.equals(fileName)) return node;
        for (IdeNode child : node.children) {
            IdeNode found = find(child, fileName);
            if (found != null) return found;
        }
        return null;
    }

    private void toggleBuild() {
        TerminalBuildBridge.Host host = TerminalBuildBridge.get(project.scId);
        if (host == null) {
            SketchwareUtil.toastError("Reopen the project to build it");
            return;
        }
        if (building) {
            cancelBuild();
            return;
        }
        if (!saveAll()) return;

        logLines.clear();
        logAdapter.notifyDataSetChanged();
        builtApkPath = null;
        buildOutput = null;
        cancelling = false;
        buildExpanded = false;

        binding.buildPanel.setVisibility(View.VISIBLE);
        binding.buildLog.setVisibility(View.GONE);
        binding.install.setVisibility(View.GONE);
        binding.fullLog.setVisibility(View.GONE);
        binding.closeBuild.setVisibility(View.GONE);
        binding.stop.setVisibility(View.VISIBLE);
        binding.stop.setEnabled(true);
        binding.buildProgress.setVisibility(View.VISIBLE);
        binding.buildProgress.setIndicatorColor(ThemeUtils.getColor(this, R.attr.colorPrimary));
        binding.buildIcon.setImageResource(R.drawable.ic_mtrl_build_tools);
        binding.buildIcon.setColorFilter(ThemeUtils.getColor(this, R.attr.colorPrimary));
        binding.buildTitle.setText("Building");
        binding.buildStatus.setText("Starting build");
        binding.buildTime.setText("0:00");

        boolean started = host.startBuild(new TerminalBuildBridge.Listener() {
            @Override
            public void onProgress(String message) {
                runOnUiThread(() -> {
                    if (!cancelling) binding.buildStatus.setText(message);
                    addLog(new LogLine(message, null));
                });
            }

            @Override
            public void onSuccess(String apkPath) {
                runOnUiThread(() -> {
                    finishBuild("Build successful", "APK is ready to install", R.drawable.ic_mtrl_check,
                            R.attr.colorPrimary);
                    builtApkPath = apkPath;
                    binding.install.setVisibility(View.VISIBLE);
                });
            }

            @Override
            public void onFailure(String message) {
                runOnUiThread(() -> showFailure(message));
            }

            @Override
            public void onCanceled() {
                runOnUiThread(() -> finishBuild("Build cancelled", "The build was stopped",
                        R.drawable.ic_mtrl_close, R.attr.colorOnSurfaceVariant));
            }
        });

        if (started) {
            setBuilding(true);
            buildStartedAt = SystemClock.elapsedRealtime();
            binding.buildTime.post(buildTimer);
        } else {
            finishBuild("Not started", "A build is already running", R.drawable.ic_mtrl_info,
                    R.attr.colorOnSurfaceVariant);
        }
    }

    private void addLog(LogLine line) {
        logLines.add(line);
        logAdapter.notifyItemInserted(logLines.size() - 1);
        if (buildExpanded) binding.buildLog.scrollToPosition(logLines.size() - 1);
    }

    private void showFailure(String message) {
        buildOutput = message == null ? "Unknown error" : message;
        logLines.clear();
        int errors = 0;
        for (Diagnostic diagnostic : GradleLogParser.parseLogs(buildOutput)) {
            logLines.add(new LogLine(diagnostic.fileName + " : " + diagnostic.line + "\n" + diagnostic.message,
                    diagnostic));
            errors++;
        }
        logAdapter.notifyDataSetChanged();
        finishBuild("Build failed", errors > 0 ? errors + " problem(s). Tap one to open it." : buildOutput,
                R.drawable.ic_mtrl_error_outline, R.attr.colorError);
        if (errors > 0) {
            showLog();
            binding.buildLog.scrollToPosition(0);
        }
        binding.fullLog.setVisibility(View.VISIBLE);
    }

    private void finishBuild(String title, String status, int icon, int color) {
        setBuilding(false);
        cancelling = false;
        binding.buildTitle.setText(title);
        binding.buildStatus.setText(status);
        binding.buildProgress.setVisibility(View.INVISIBLE);
        binding.buildIcon.setImageResource(icon);
        binding.buildIcon.setColorFilter(ThemeUtils.getColor(this, color));
        binding.stop.setVisibility(View.GONE);
        binding.closeBuild.setVisibility(View.VISIBLE);
    }

    private void setBuilding(boolean value) {
        building = value;
        styleRunButton();
    }

    private void styleRunButton() {
        binding.run.setEnabled(true);
        if (building) {
            binding.run.hide();
        } else {
            binding.run.show();
        }
    }

    private void install() {
        if (builtApkPath == null) return;
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", new File(builtApkPath));
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(intent);
    }

    private boolean showFileActions(View anchor, IdeNode node) {
        List<IdePopup.Item> extras = new ArrayList<>();
        if (!node.isFolder()) {
            extras.add(new IdePopup.Item("Open", R.drawable.ic_mtrl_file, () -> open(node, 0)));
            extras.add(new IdePopup.Item("Find usages", R.drawable.ic_mtrl_search,
                    () -> searchProject(baseName(node.name))));
        } else if (node.file != null) {
            extras.add(new IdePopup.Item("Import files here", R.drawable.ic_mtrl_import,
                    () -> pickFiles(node.file)));
        }
        if (node.kind != IdeNode.Kind.FILE && !node.isFolder() && project.isOverridden(node)) {
            extras.add(new IdePopup.Item("Revert to generated", R.drawable.ic_mtrl_refresh,
                    () -> confirmRevert(node)));
        }
        File target = node.isFolder() || node.kind == IdeNode.Kind.FILE ? node.file : null;
        return fileActions.show(anchor, target, node.isFolder(), extras);
    }

    private ExplorerFileActions.Listener fileListener() {
        return new ExplorerFileActions.Listener() {
            @Override
            public boolean prepare(File target) {
                for (IdeTab tab : tabsUnder(target)) {
                    if (tab.modified) {
                        SketchwareUtil.toastError("Save or close " + tab.node.name + " first");
                        return false;
                    }
                }
                return true;
            }

            @Override
            public void onCompleted(File removed) {
                if (removed != null) tabsUnder(removed).forEach(NeoIdeActivity.this::removeTab);
                reloadTree(false);
            }
        };
    }

    private void confirmRevert(IdeNode node) {
        IdeDialogs.confirm(this, "Revert " + node.name + "?",
                "Manual changes will be deleted and the generated version will be used.", "Revert", () -> {
                    if (!node.file.delete()) return;
                    for (IdeTab tab : new ArrayList<>(tabs)) {
                        if (tab.key.equals(node.path)) removeTab(tab);
                    }
                    setResult(RESULT_OK);
                    reloadTree(false);
                });
    }

    private List<IdeTab> tabsUnder(File target) {
        String path = target.getAbsolutePath();
        List<IdeTab> matches = new ArrayList<>();
        for (IdeTab tab : tabs) {
            if (tab.node.file == null) continue;
            String tabPath = tab.node.file.getAbsolutePath();
            if (tabPath.equals(path) || tabPath.startsWith(path + File.separator)) matches.add(tab);
        }
        return matches;
    }

    private record Row(IdeNode node, String label, int depth) {
    }

    private static class IdeTab {
        private final String key;
        private final IdeNode node;
        private final CodeEditor editor;
        private String saved;
        private boolean modified;
        private ItemIdeTabBinding view;

        private IdeTab(String key, IdeNode node, CodeEditor editor, String content) {
            this.key = key;
            this.node = node;
            this.editor = editor;
            saved = content;
        }
    }

    private record LogLine(String text, Diagnostic diagnostic) {
    }

    private class LogAdapter extends RecyclerView.Adapter<LogAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemIdeLogBinding.inflate(getLayoutInflater(), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            LogLine line = logLines.get(position);
            holder.row.message.setText(line.text());
            boolean error = line.diagnostic() != null;
            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(SketchwareUtil.dpToPx(10));
            background.setColor(error ? ThemeUtils.getColor(NeoIdeActivity.this, R.attr.colorErrorContainer)
                    : Color.TRANSPARENT);
            holder.row.getRoot().setBackground(background);
            holder.row.message.setTextColor(ThemeUtils.getColor(NeoIdeActivity.this,
                    error ? R.attr.colorOnErrorContainer : R.attr.colorOnSurfaceVariant));
            holder.row.marker.setBackgroundColor(ThemeUtils.getColor(NeoIdeActivity.this,
                    error ? R.attr.colorError : R.attr.colorOutlineVariant));
            holder.row.getRoot().setOnClickListener(v -> {
                Diagnostic diagnostic = line.diagnostic();
                if (diagnostic == null || root == null) return;
                IdeNode node = find(root, diagnostic.fileName);
                if (node == null) {
                    SketchwareUtil.toast("File not found: " + diagnostic.fileName);
                } else {
                    open(node, diagnostic.line);
                }
            });
        }

        @Override
        public int getItemCount() {
            return logLines.size();
        }

        private class Holder extends RecyclerView.ViewHolder {
            private final ItemIdeLogBinding row;

            private Holder(ItemIdeLogBinding row) {
                super(row.getRoot());
                this.row = row;
            }
        }
    }

    private class TreeAdapter extends RecyclerView.Adapter<TreeAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemIdeNodeBinding.inflate(getLayoutInflater(), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Row item = visibleNodes.get(position);
            IdeNode node = item.node();
            ItemIdeNodeBinding row = holder.row;
            row.getRoot().setPaddingRelative(SketchwareUtil.dpToPx(8 + item.depth() * 14), 0,
                    SketchwareUtil.dpToPx(4), 0);
            row.chevron.setVisibility(node.isFolder() ? View.VISIBLE : View.INVISIBLE);
            row.chevron.setImageResource(node.expanded ? R.drawable.ic_mtrl_arrow_down : R.drawable.ic_mtrl_arrow_right);
            row.icon.setImageResource(node.isFolder()
                    ? node.expanded ? R.drawable.ic_mtrl_folder_open : R.drawable.ic_mtrl_folder
                    : iconFor(node));
            row.icon.setColorFilter(colorFor(node));
            row.name.setText(item.label());
            row.name.setTypeface(null, node.isFolder() ? Typeface.BOLD : Typeface.NORMAL);
            bindBadge(row.badge, node);
            row.more.setVisibility(node.isFolder() && node.file == null ? View.INVISIBLE : View.VISIBLE);

            boolean selected = activeTab != null && activeTab.node.path.equals(node.path);
            row.name.setTextColor(ThemeUtils.getColor(NeoIdeActivity.this,
                    selected ? R.attr.colorPrimary : R.attr.colorOnSurface));

            row.more.setOnClickListener(v -> showFileActions(v, node));
            row.getRoot().setOnLongClickListener(v -> showFileActions(v, node));
            row.getRoot().setOnClickListener(v -> {
                if (node.isFolder()) {
                    node.expanded = !node.expanded;
                    selectedFolder = node.file;
                    rebuildVisibleNodes();
                } else {
                    open(node, 0);
                }
            });
        }

        private void bindBadge(TextView view, IdeNode node) {
            String badge = switch (node.kind) {
                case SCREEN_JAVA, RESOURCE -> project.isOverridden(node) ? "CUSTOM" : "GEN";
                case MANIFEST, GRADLE -> project.isOverridden(node) ? "CUSTOM" : "CONFIG";
                case LAYOUT, READ_ONLY -> "GEN";
                default -> "";
            };
            view.setVisibility(badge.isEmpty() ? View.GONE : View.VISIBLE);
            if (badge.isEmpty()) return;
            int container = R.attr.colorTertiaryContainer;
            int content = R.attr.colorOnTertiaryContainer;
            if (badge.equals("CUSTOM")) {
                container = R.attr.colorPrimaryContainer;
                content = R.attr.colorOnPrimaryContainer;
            } else if (badge.equals("CONFIG")) {
                container = R.attr.colorSecondaryContainer;
                content = R.attr.colorOnSecondaryContainer;
            }
            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(SketchwareUtil.dpToPx(6));
            background.setColor(ThemeUtils.getColor(NeoIdeActivity.this, container));
            view.setBackground(background);
            view.setTextColor(ThemeUtils.getColor(NeoIdeActivity.this, content));
            view.setText(badge);
        }

        @Override
        public int getItemCount() {
            return visibleNodes.size();
        }

        private class Holder extends RecyclerView.ViewHolder {
            private final ItemIdeNodeBinding row;

            private Holder(ItemIdeNodeBinding row) {
                super(row.getRoot());
                this.row = row;
            }
        }
    }
}
