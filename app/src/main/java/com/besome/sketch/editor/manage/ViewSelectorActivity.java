package com.besome.sketch.editor.manage;

import android.content.Intent;
import android.content.ClipData;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextWatcher;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.text.InputType;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ViewBean;
import com.besome.sketch.editor.manage.view.AddCustomViewActivity;
import com.besome.sketch.editor.manage.view.AddViewActivity;
import com.besome.sketch.editor.manage.view.PresetSettingActivity;
import com.besome.sketch.editor.manage.view.ScreenPackageManager;
import com.besome.sketch.editor.manage.view.ScreenImportActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.besome.sketch.lib.base.BaseAppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;

import org.jetbrains.annotations.NotNull;

import dev.sketchlibx.filepicker.FilePickerCallback;
import dev.sketchlibx.filepicker.FilePickerDialogFragment;
import dev.sketchlibx.filepicker.FilePickerOptions;
import neo.sketchware.templates.DownloadedTemplates;
import com.besome.sketch.editor.manage.view.ScreenPackageImportActivity;

import a.a.a.eC;
import a.a.a.hC;
import a.a.a.jC;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.activities.ide.NeoIdeActivity;
import a.a.a.jq;
import a.a.a.Ox;
import a.a.a.mB;
import a.a.a.rq;
import a.a.a.wq;
import pro.sketchware.R;
import pro.sketchware.databinding.FileSelectorPopupSelectXmlActivityItemBinding;
import pro.sketchware.databinding.FileSelectorPopupSelectXmlBinding;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;
import pro.sketchware.utility.UI;

public class ViewSelectorActivity extends BaseAppCompatActivity {
    private final int[] x = new int[19];
    private final int TAB_ACTIVITY = ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY;
    private final int TAB_CUSTOM_VIEW = ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW;
    private final int TAB_FRAGMENT = ProjectFileBean.PROJECT_FILE_TYPE_FRAGMENT;
    private final int TAB_RESPONSIVE = 100;
    private String searchQuery = "";
    private ViewSelectorAdapter viewSelectorAdapter;
    private String sc_id;
    private ProjectFileBean projectFile;
    private String currentXml;
    private int selectedTab;
    private boolean isCustomView = false;
    private FileSelectorPopupSelectXmlBinding binding;
    private final Set<String> selectedForExport = new LinkedHashSet<>();
    private final Map<Integer, Boolean> fabVisibilityTargets = new LinkedHashMap<>();
    private boolean fabScrollHidden;

    private int getViewIcon(int i) {
        String replace = String.format("%4s", Integer.toBinaryString(i)).replace(' ', '0');
        return getApplicationContext().getResources().getIdentifier("activity_" + replace, "drawable", getApplicationContext().getPackageName());
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.ani_fade_in, R.anim.ani_fade_out);
    }

    private ArrayList<String> getScreenNames() {
        ArrayList<String> screenNames = new ArrayList<>();
        ArrayList<ProjectFileBean> activities = jC.b(sc_id).b();
        if (activities != null) {
            for (ProjectFileBean projectFileBean : activities) {
                screenNames.add(projectFileBean.fileName);
            }
        }
        ArrayList<ProjectFileBean> customViews = jC.b(sc_id).c();
        if (customViews != null) {
            for (ProjectFileBean projectFileBean : customViews) {
                screenNames.add(projectFileBean.fileName);
            }
        }
        return screenNames;
    }

    private void copyAdvancedActivityOptions(ProjectFileBean source, ProjectFileBean target) {
        target.showWhenLocked = source.showWhenLocked;
        target.turnScreenOn = source.turnScreenOn;
        target.excludeFromRecents = source.excludeFromRecents;
        target.noHistory = source.noHistory;
        target.supportsPictureInPicture = source.supportsPictureInPicture;
        target.disableHardwareAcceleration = source.disableHardwareAcceleration;
        target.handleConfigChanges = source.handleConfigChanges;
        target.edgeToEdge = source.edgeToEdge;
    }

    private boolean isFragmentItem(ProjectFileBean bean) {
        if (bean == null) return false;
        if (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_FRAGMENT
                || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_SHEET
                || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DIALOG_FRAGMENT) return true;
        String name = bean.fileName == null ? "" : bean.fileName.toLowerCase(java.util.Locale.ROOT);
        return name.endsWith("_fragment") || name.endsWith("_dialog_fragment")
                || name.endsWith("_bottomdialog_fragment");
    }

    private int resolveInitialTab() {
        if (currentXml != null && !currentXml.trim().isEmpty()) {
            hC registry = jC.b(sc_id);
            if (registry != null) {
                ArrayList<ProjectFileBean> screens = registry.b();
                if (screens != null) {
                    for (ProjectFileBean bean : screens) {
                        if (bean != null && currentXml.equals(bean.getXmlName())) {
                            return isFragmentItem(bean) ? TAB_FRAGMENT : TAB_ACTIVITY;
                        }
                    }
                }
                ArrayList<ProjectFileBean> otherFiles = registry.c();
                if (otherFiles != null) {
                    for (ProjectFileBean bean : otherFiles) {
                        if (bean != null && currentXml.equals(bean.getXmlName())
                                && (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW
                                || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DRAWER)) {
                            return TAB_CUSTOM_VIEW;
                        }
                    }
                }
            }
        }
        return isCustomView ? TAB_CUSTOM_VIEW : TAB_ACTIVITY;
    }

    private void repairFragments() {
        hC registry = jC.b(sc_id);
        if (registry == null || registry.b() == null || registry.c() == null) return;
        ArrayList<ProjectFileBean> hidden = new ArrayList<>();
        for (ProjectFileBean bean : registry.c()) {
            if (bean != null && (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_FRAGMENT
                    || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DIALOG_FRAGMENT
                    || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_SHEET)) {
                hidden.add(bean);
            }
        }
        if (hidden.isEmpty()) return;
        registry.c().removeAll(hidden);
        for (ProjectFileBean bean : hidden) {
            bean.fileType = ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY;
            registry.b().add(bean);
        }
        registry.l();
        registry.j();
    }

    private String variantSummary(ProjectFileBean item) {
        boolean land = variantFile("layout-land", item).isFile();
        boolean tablet = variantFile("layout-sw600dp", item).isFile();
        if (land && tablet) return "  •  landscape, tablet";
        if (land) return "  •  landscape";
        return tablet ? "  •  tablet" : "  •  no variants";
    }

    private File variantFile(String folder, ProjectFileBean item) {
        return new File(FileUtil.getExternalStorageDir() + "/.sketchware/data/" + sc_id
                + "/files/resource/" + folder + "/" + item.getXmlName());
    }

    private void showVariantDialog(ProjectFileBean item) {
        String[] labels = {"Landscape layout", "Tablet layout (600dp and wider)"};
        String[] folders = {"layout-land", "layout-sw600dp"};
        new MaterialAlertDialogBuilder(this)
                .setTitle(item.getXmlName())
                .setItems(labels, (dialog, which) -> openVariant(folders[which], item))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openVariant(String folder, ProjectFileBean item) {
        File file = variantFile(folder, item);
        if (!file.isFile()) {
            Ox generator = new Ox(new jq(), item);
            generator.setExcludeAppCompat(true);
            generator.a(eC.a(jC.a(sc_id).d(item.getXmlName())), jC.a(sc_id).h(item.getXmlName()));
            FileUtil.writeFile(file.getAbsolutePath(), generator.b());
            SketchwareUtil.toast("Created " + folder + "/" + item.getXmlName() + ". Keep the same view ids.");
        }
        Intent intent = new Intent(this, NeoIdeActivity.class);
        intent.putExtra("sc_id", sc_id);
        intent.putExtra("open_path", file.getAbsolutePath());
        startActivity(intent);
    }

    private ArrayList<ProjectFileBean> getCurrentItems() {
        ArrayList<ProjectFileBean> items = getTabItems();
        if (!searchQuery.isEmpty()) {
            items.removeIf(item -> item.fileName == null
                    || !item.fileName.toLowerCase(Locale.ROOT).contains(searchQuery));
        }
        return items;
    }

    private ArrayList<ProjectFileBean> getTabItems() {
        hC registry = jC.b(sc_id);
        ArrayList<ProjectFileBean> result = new ArrayList<>();
        if (registry == null) return result;
        if (selectedTab == TAB_RESPONSIVE) {
            if (registry.b() != null) result.addAll(registry.b());
            if (registry.c() != null) result.addAll(registry.c());
            return result;
        }
        if (selectedTab == TAB_CUSTOM_VIEW) {
            ArrayList<ProjectFileBean> customViews = registry.c();
            if (customViews != null) {
                for (ProjectFileBean bean : customViews) {
                    // Drawer XML is stored with the project's other files but is part of the
                    // Activity's view resources. Show it beside reusable custom layouts here.
                    if (bean != null && (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW
                            || bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DRAWER)) result.add(bean);
                }
            }
            return result;
        }
        ArrayList<ProjectFileBean> screens = registry.b();
        if (screens != null) {
            for (ProjectFileBean bean : screens) {
                if (bean == null) continue;
                boolean fragment = isFragmentItem(bean);
                if (selectedTab == TAB_FRAGMENT ? fragment
                        : bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY && !fragment) {
                    result.add(bean);
                }
            }
        }
        return result;
    }

    /** Shows the active tab's item count without adding badges or counts to inactive tabs. */
    private void updateTabCounts() {
        if (binding == null || selectedTab < 0) return;
        int previous = selectedTab;
        selectedTab = TAB_ACTIVITY;
        binding.optionView.setText("Activity (" + getTabItems().size() + ")");
        selectedTab = TAB_FRAGMENT;
        binding.optionFragment.setText("Fragment (" + getTabItems().size() + ")");
        selectedTab = TAB_CUSTOM_VIEW;
        binding.optionCustomView.setText("Custom View (" + getTabItems().size() + ")");
        selectedTab = TAB_RESPONSIVE;
        binding.optionResponsive.setText("Responsive (" + getTabItems().size() + ")");
        selectedTab = previous;
    }

    private ArrayList<ProjectFileBean> getAllScreenItems() {
        hC registry = jC.b(sc_id);
        ArrayList<ProjectFileBean> result = new ArrayList<>();
        if (registry != null && registry.b() != null) {
            for (ProjectFileBean bean : registry.b()) {
                if (bean != null && (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY || isFragmentItem(bean))) result.add(bean);
            }
        }
        return result;
    }

    private ProjectFileBean getItemAt(int position) {
        ArrayList<ProjectFileBean> items = getCurrentItems();
        if (position < 0 || position >= items.size()) return null;
        return items.get(position);
    }

    private void showItemActions(ProjectFileBean item) {
        if (item == null) return;
        boolean customView = item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW;
        boolean screen = item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY || isFragmentItem(item);
        if (!screen && !customView) return;

        String suffix = customView ? "" : getFragmentSuffix(item);
        String suggestedName = reserveCopyNames(item.fileName, 1, suffix).get(0);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontalPadding = SketchwareUtil.dpToPx(24f);
        int verticalPadding = SketchwareUtil.dpToPx(8f);
        content.setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding);

        TextView description = new TextView(this);
        description.setText("Create an independent copy of this " + (customView ? "custom view" : "screen")
                + ". Its layout and logic will be copied; the original remains unchanged.");
        description.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurfaceVariant));
        description.setTextSize(14f);
        content.addView(description, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextInputLayout nameLayout = new TextInputLayout(this);
        nameLayout.setHint("New " + (customView ? "custom view" : "screen") + " name");
        nameLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.topMargin = SketchwareUtil.dpToPx(16f);
        nameLayout.setLayoutParams(inputParams);

        TextInputEditText nameInput = new TextInputEditText(nameLayout.getContext());
        nameInput.setSingleLine(true);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        nameInput.setText(suggestedName);
        nameInput.setSelection(nameInput.length());
        nameLayout.addView(nameInput);
        content.addView(nameLayout);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(customView ? "Clone custom view" : "Clone screen")
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Clone", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String enteredName = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
            String targetName = enteredName;
            if (!suffix.isEmpty() && !targetName.endsWith(suffix)) targetName += suffix;
            String baseName = suffix.isEmpty() ? targetName : targetName.substring(0, targetName.length() - suffix.length());
            if (!baseName.matches("[A-Za-z][A-Za-z0-9_]{0,99}")) {
                nameLayout.setError("Use a letter first, followed by letters, numbers or underscores.");
                return;
            }
            for (String existingName : getScreenNames()) {
                if (targetName.equalsIgnoreCase(existingName)) {
                    nameLayout.setError("A screen or custom view with this name already exists.");
                    return;
                }
            }
            nameLayout.setError(null);
            dialog.dismiss();
            if (customView) cloneCustomView(item, targetName);
            else cloneActivity(item, targetName);
        }));
        dialog.show();
        nameInput.requestFocus();
    }

    private void showMultiCloneDialog(ProjectFileBean source) {
        EditText countInput = new EditText(this);
        countInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        countInput.setSingleLine(true);
        countInput.setText("2");
        countInput.setSelection(countInput.length());
        int padding = SketchwareUtil.dpToPx(20f);
        countInput.setPadding(padding, padding, padding, padding);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Create multiple copies")
                .setMessage("Choose how many copies to create (1–10).")
                .setView(countInput)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Create", (dialog, which) -> {
                    int count;
                    try {
                        count = Integer.parseInt(countInput.getText().toString().trim());
                    } catch (Exception exception) {
                        count = 0;
                    }
                    if (count < 1 || count > 10) {
                        SketchwareUtil.toastError("Enter a number from 1 to 10.");
                        return;
                    }
                    if (source.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW) cloneCustomView(source, count);
                    else cloneActivity(source, count);
                }).show();
    }

    private ArrayList<String> reserveCopyNames(String baseName, int count, String typeSuffix) {
        String root = baseName == null ? "screen" : baseName.trim();
        if (root.isEmpty()) root = "screen";
        String suffix = typeSuffix == null ? "" : typeSuffix;
        if (!suffix.isEmpty() && root.endsWith(suffix)) {
            root = root.substring(0, root.length() - suffix.length());
        }
        ArrayList<String> existing = getScreenNames();
        ArrayList<String> result = new ArrayList<>();
        int index = 1;
        while (result.size() < count) {
            String candidate = root + "_copy" + index++ + suffix;
            if (!existing.contains(candidate)) {
                existing.add(candidate);
                result.add(candidate);
            }
        }
        return result;
    }

    private String getFragmentSuffix(ProjectFileBean bean) {
        if (bean == null || !isFragmentItem(bean)) return "";
        String name = bean.fileName == null ? "" : bean.fileName;
        if (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_SHEET || name.endsWith("_bottomdialog_fragment")) {
            return "_bottomdialog_fragment";
        }
        if (bean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DIALOG_FRAGMENT || name.endsWith("_dialog_fragment")) {
            return "_dialog_fragment";
        }
        return "_fragment";
    }

    private void cloneActivity(ProjectFileBean source, int count) {
        cloneActivityWithNames(source, reserveCopyNames(source.fileName, count, getFragmentSuffix(source)));
    }

    private void cloneActivity(ProjectFileBean source, String targetName) {
        ArrayList<String> names = new ArrayList<>();
        names.add(targetName);
        cloneActivityWithNames(source, names);
    }

    private void cloneActivityWithNames(ProjectFileBean source, ArrayList<String> targetNames) {
        final String sourceName = source.fileName;
        new Thread(() -> {
            int completed = 0;
            String failure = null;
            File packageFile = null;
            try {
                packageFile = ScreenPackageManager.createExportFile(this, sc_id,
                        Collections.singletonList(sourceName), new ScreenPackageManager.ExportOptions(true, false));
                ScreenPackageManager.PackageContent content = ScreenPackageManager.readPackage(packageFile);
                for (String targetName : targetNames) {
                    Map<String, String> rename = new LinkedHashMap<>();
                    rename.put(sourceName, targetName);
                    ScreenPackageManager.Result result = ScreenPackageManager.importScreens(this, sc_id, content, rename, true, false);
                    if (!result.success) throw new IllegalStateException(result.message);
                    completed++;
                }
            } catch (Exception exception) {
                failure = exception.getMessage() == null ? "Could not clone this screen." : exception.getMessage();
            } finally {
                if (packageFile != null && packageFile.exists()) packageFile.delete();
            }
            final int copied = completed;
            final String error = failure;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                viewSelectorAdapter.notifyDataSetChanged();
                updateTabCounts();
                String message = copied > 0 ? copied + " screen cop" + (copied == 1 ? "y" : "ies") + " created." : error;
                if (error != null && copied > 0) message += " Remaining copies were skipped: " + error;
                SketchwareUtil.toast(message == null ? "Screen clone failed." : message);
            });
        }, "screen-clone").start();
    }

    private void cloneCustomView(ProjectFileBean source, int count) {
        cloneCustomViewWithNames(source, reserveCopyNames(source.fileName, count, ""));
    }

    private void cloneCustomView(ProjectFileBean source, String targetName) {
        ArrayList<String> names = new ArrayList<>();
        names.add(targetName);
        cloneCustomViewWithNames(source, names);
    }

    private void cloneCustomViewWithNames(ProjectFileBean source, ArrayList<String> targetNames) {
        final String sourceName = source.fileName;
        new Thread(() -> {
            int completed = 0;
            String failure = null;
            try {
                ArrayList<ViewBean> sourceViews = jC.a(sc_id).d(source.getXmlName());
                if (sourceViews == null) sourceViews = new ArrayList<>();
                for (String targetName : targetNames) {
                    ProjectFileBean clone = new ProjectFileBean(source.fileType, source.fileName);
                    clone.copy(source);
                    clone.fileName = targetName;
                    jC.b(sc_id).a(clone);
                    for (ViewBean view : eC.a(sourceViews)) {
                        jC.a(sc_id).a(clone.getXmlName(), view);
                    }
                    completed++;
                }
                if (completed > 0) {
                    jC.b(sc_id).j();
                    jC.b(sc_id).l();
                }
            } catch (Exception exception) {
                failure = exception.getMessage() == null ? "Could not clone this custom view." : exception.getMessage();
            }
            final int copied = completed;
            final String error = failure;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                viewSelectorAdapter.notifyDataSetChanged();
                updateTabCounts();
                String message = copied > 0 ? copied + " custom view" + (copied == 1 ? "" : "s") + " created." : error;
                if (error != null && copied > 0) message += " Remaining copies were skipped: " + error;
                SketchwareUtil.toast(message == null ? "Custom view clone failed." : message);
            });
        }, "custom-view-clone").start();
    }

    private void exportActivity(ProjectFileBean source) {
        new Thread(() -> {
            File output = null;
            String failure = null;
            try {
                output = ScreenPackageManager.createExportFile(this, sc_id,
                        Collections.singletonList(source.fileName), new ScreenPackageManager.ExportOptions(true, false));
            } catch (Exception exception) {
                failure = exception.getMessage();
            }
            File exported = output;
            String error = failure;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (exported == null) {
                    SketchwareUtil.toastError(error == null ? "Screen export failed." : error);
                    return;
                }
                shareExportedFile(exported, ScreenPackageManager.MIME_TYPE, "Export encrypted screen");
            });
        }, "screen-export").start();
    }

    private void exportCustomView(ProjectFileBean source) {
        new Thread(() -> {
            File output = null;
            String failure = null;
            try {
                output = ScreenPackageManager.createCustomViewExportFile(this, sc_id, source.fileName);
            } catch (Exception exception) {
                failure = exception.getMessage();
            }
            File exported = output;
            String error = failure;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (exported == null) {
                    SketchwareUtil.toastError(error == null ? "Custom view export failed." : error);
                    return;
                }
                shareExportedFile(exported, ScreenPackageManager.CUSTOM_VIEW_MIME_TYPE, "Export encrypted custom view");
            });
        }, "custom-view-export").start();
    }

    private void shareExportedFile(File exported, String mimeType, String chooserTitle) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", exported);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(mimeType);
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, chooserTitle));
        } catch (Exception exception) {
            SketchwareUtil.toastError("Could not share export: " + exception.getMessage());
        }
    }

    private String getExportKey(ProjectFileBean item) {
        if (item == null || item.fileName == null || selectedTab == TAB_RESPONSIVE) return "";
        if (item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW) return "custom:" + item.fileName;
        if (isFragmentItem(item)) return "fragment:" + item.fileType + ":" + item.fileName;
        if (item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) return "activity:" + item.fileName;
        return "";
    }

    private void setFabShown(ExtendedFloatingActionButton fab, boolean requestedVisible) {
        boolean shouldShow = requestedVisible && !fabScrollHidden;
        Boolean previousTarget = fabVisibilityTargets.put(fab.getId(), shouldShow);
        fab.setEnabled(shouldShow);
        if (previousTarget != null && previousTarget == shouldShow) return;

        // Use one cancellable animation path. Repeated selection/scroll callbacks must not
        // overlap ExtendedFloatingActionButton's internal show/hide animations.
        fab.animate().cancel();
        if (shouldShow) {
            if (fab.getVisibility() != View.VISIBLE) {
                fab.setVisibility(View.VISIBLE);
                fab.setAlpha(0f);
                fab.setScaleX(0.92f);
                fab.setScaleY(0.92f);
            }
            fab.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150L).start();
        } else if (fab.getVisibility() == View.VISIBLE) {
            fab.animate().alpha(0f).scaleX(0.92f).scaleY(0.92f).setDuration(120L)
                    .withEndAction(() -> {
                        Boolean latestTarget = fabVisibilityTargets.get(fab.getId());
                        if (latestTarget != null && !latestTarget) fab.setVisibility(View.GONE);
                    }).start();
        } else {
            fab.setVisibility(View.GONE);
        }
    }

    private ArrayList<String> getCurrentExportKeys() {
        ArrayList<String> keys = new ArrayList<>();
        for (ProjectFileBean item : getCurrentItems()) {
            String key = getExportKey(item);
            if (!key.isEmpty()) keys.add(key);
        }
        return keys;
    }

    private void toggleSelectAll() {
        ArrayList<String> keys = getCurrentExportKeys();
        if (selectedForExport.containsAll(keys)) {
            selectedForExport.removeAll(keys);
        } else {
            selectedForExport.addAll(keys);
        }
        viewSelectorAdapter.notifyDataSetChanged();
        updateExportActions();
    }

    private void updateExportActions() {
        ArrayList<String> keys = getCurrentExportKeys();
        binding.selectAll.setEnabled(!keys.isEmpty());
        binding.selectAll.setText(!keys.isEmpty() && selectedForExport.containsAll(keys)
                ? "Deselect all" : "Select all");
        boolean hasSelection = !selectedForExport.isEmpty();
        boolean showCreate = !hasSelection;
        binding.createNewView.setText(selectedTab == TAB_ACTIVITY ? "Create new activity"
                : selectedTab == TAB_FRAGMENT ? "Create new fragment" : "Create custom view");
        boolean responsive = selectedTab == TAB_RESPONSIVE;
        binding.selectAll.setVisibility(responsive ? View.GONE : View.VISIBLE);
        setFabShown(binding.createNewView, showCreate && !responsive);
        setFabShown(binding.fabImportViews, !hasSelection && !responsive);
        setFabShown(binding.fabExportSelected, hasSelection && !responsive);
    }

    private void startProjectImport() {
        Intent intent = new Intent(this, ScreenImportActivity.class);
        intent.putExtra(ScreenImportActivity.EXTRA_TARGET_PROJECT_ID, sc_id);
        intent.putExtra(ScreenImportActivity.EXTRA_CLONE_MODE, false);
        startActivity(intent);
    }

    private void startScreenPackageImport(File file) {
        Intent intent = new Intent(this, ScreenPackageImportActivity.class);
        intent.putExtra(ScreenPackageImportActivity.EXTRA_TARGET_PROJECT_ID, sc_id);
        intent.putExtra(ScreenPackageImportActivity.EXTRA_PACKAGE_PATH, file.getAbsolutePath());
        startActivity(intent);
    }

    private void openImportPicker() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Import items")
                .setItems(new String[]{"From another project", "Downloaded template", "From device"}, (dialog, which) -> {
                    if (which == 0) {
                        startProjectImport();
                    } else if (which == 1) {
                        openDownloadedTemplates();
                    } else {
                        openLocalPackagePicker();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openDownloadedTemplates() {
        File[] templates = DownloadedTemplates.list(this);
        if (templates.length == 0) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Downloaded templates")
                    .setMessage("No downloaded screen templates were found. Download a template first, then import it here.")
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        String[] labels = new String[templates.length];
        for (int i = 0; i < templates.length; i++) labels[i] = DownloadedTemplates.label(templates[i]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Choose downloaded template")
                .setItems(labels, (dialog, which) -> {
                    File selectedTemplate = templates[which];
                    String name = selectedTemplate.getName().toLowerCase(java.util.Locale.ROOT);
                    if (name.endsWith(ScreenPackageManager.CUSTOM_VIEW_FILE_EXTENSION)) {
                        importCustomViewPackage(selectedTemplate);
                    } else {
                        startScreenPackageImport(selectedTemplate);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openLocalPackagePicker() {
        FilePickerOptions options = new FilePickerOptions();
        options.setExtensions(new String[]{"swnscreen", "swnview"});
        options.setTitle("Import Sketchware Neo screen or custom view");
        FilePickerCallback callback = new FilePickerCallback() {
            @Override
            public void onFileSelected(@NotNull File file) {
                String name = file.getName().toLowerCase(java.util.Locale.ROOT);
                if (name.endsWith(ScreenPackageManager.CUSTOM_VIEW_FILE_EXTENSION)) {
                    importCustomViewPackage(file);
                } else if (name.endsWith(ScreenPackageManager.FILE_EXTENSION)) {
                    startScreenPackageImport(file);
                } else {
                    SketchwareUtil.toastError("Choose a .swnscreen or .swnview package.");
                }
            }
        };
        new FilePickerDialogFragment(options, callback).show(getSupportFragmentManager(), "view_package_import_picker");
    }

    private void importCustomViewPackage(File file) {
        new Thread(() -> {
            ScreenPackageManager.CustomViewPackageContent content = null;
            String error = null;
            try {
                content = ScreenPackageManager.readCustomViewPackage(file);
            } catch (Exception exception) {
                error = exception.getMessage() == null ? "This custom view package is invalid." : exception.getMessage();
            }
            final ScreenPackageManager.CustomViewPackageContent parsed = content;
            final String message = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (message != null || parsed == null) {
                    SketchwareUtil.toastError(message == null ? "This custom view package is invalid." : message);
                    return;
                }
                EditText nameInput = new EditText(this);
                nameInput.setSingleLine(true);
                nameInput.setText(parsed.fileName);
                nameInput.setSelection(nameInput.length());
                int padding = SketchwareUtil.dpToPx(16f);
                nameInput.setPadding(padding, padding, padding, padding);
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Import custom view")
                        .setMessage("Choose the name for this custom view in the current project.")
                        .setView(nameInput)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton("Import", (dialog, which) -> {
                            String targetName = nameInput.getText().toString().trim();
                            new Thread(() -> {
                                ScreenPackageManager.Result result = ScreenPackageManager.importCustomView(
                                        this, sc_id, targetName, parsed);
                                runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    if (result.success) {
                                        selectedForExport.remove("custom:" + parsed.fileName);
                                        if (viewSelectorAdapter != null) viewSelectorAdapter.notifyDataSetChanged();
                                        updateTabCounts();
                                        updateExportActions();
                                        SketchwareUtil.toast(result.message);
                                    } else {
                                        SketchwareUtil.toastError(result.message);
                                    }
                                });
                            }, "custom-view-import").start();
                        }).show();
            });
        }, "custom-view-package-read").start();
    }

    private void exportSelectedItems() {
        if (selectedForExport.isEmpty()) return;
        ArrayList<String> screenNames = new ArrayList<>();
        ArrayList<String> customViewNames = new ArrayList<>();
        for (ProjectFileBean item : getAllScreenItems()) {
            if (selectedForExport.contains(getExportKey(item))) screenNames.add(item.fileName);
        }
        ArrayList<ProjectFileBean> customViews = jC.b(sc_id).c();
        if (customViews != null) {
            for (ProjectFileBean item : customViews) {
                if (item != null && item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW
                        && selectedForExport.contains(getExportKey(item))) customViewNames.add(item.fileName);
            }
        }
        if (screenNames.isEmpty() && customViewNames.isEmpty()) {
            selectedForExport.clear();
            updateExportActions();
            viewSelectorAdapter.notifyDataSetChanged();
            SketchwareUtil.toastError("The selected items are no longer available.");
            return;
        }

        binding.fabExportSelected.setEnabled(false);
        new Thread(() -> {
            ArrayList<File> exports = new ArrayList<>();
            String failure = null;
            try {
                if (!screenNames.isEmpty()) {
                    exports.add(ScreenPackageManager.createExportFile(this, sc_id, screenNames,
                            new ScreenPackageManager.ExportOptions(true, false)));
                }
                for (String customViewName : customViewNames) {
                    exports.add(ScreenPackageManager.createCustomViewExportFile(this, sc_id, customViewName));
                }
            } catch (Exception exception) {
                for (File partial : exports) {
                    if (partial != null && partial.exists()) partial.delete();
                }
                exports.clear();
                failure = exception.getMessage() == null ? "Could not export the selected items." : exception.getMessage();
            }
            ArrayList<File> resultFiles = exports;
            String error = failure;
            runOnUiThread(() -> {
                binding.fabExportSelected.setEnabled(true);
                if (isFinishing() || isDestroyed()) return;
                if (error != null || resultFiles.isEmpty()) {
                    SketchwareUtil.toastError(error == null ? "No export files were created." : error);
                    return;
                }
                shareExportedFiles(resultFiles);
            });
        }, "view-multi-export").start();
    }

    private void shareExportedFiles(List<File> files) {
        try {
            ArrayList<Uri> uris = new ArrayList<>();
            for (File file : files) {
                if (file != null && file.isFile()) {
                    uris.add(FileProvider.getUriForFile(this, getPackageName() + ".provider", file));
                }
            }
            if (uris.isEmpty()) throw new IllegalStateException("No exported files are available.");
            Intent share = new Intent(Intent.ACTION_SEND_MULTIPLE);
            share.setType("*/*");
            share.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ClipData clipData = ClipData.newUri(getContentResolver(), "Selected screen and view exports", uris.get(0));
            for (int i = 1; i < uris.size(); i++) clipData.addItem(new ClipData.Item(uris.get(i)));
            share.setClipData(clipData);
            startActivity(Intent.createChooser(share, "Export selected items"));
        } catch (Exception exception) {
            SketchwareUtil.toastError("Could not share exports: " + exception.getMessage());
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        switch (requestCode) {
            case 264:
                if (resultCode == RESULT_OK && data != null) {
                    ProjectFileBean projectFile = data.getParcelableExtra("project_file");
                    if (projectFile == null) break;
                    jC.b(sc_id).a(projectFile);
                    if (projectFile.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_DRAWER)) {
                        jC.b(sc_id).a(2, projectFile.getDrawerName());
                    }
                    if (data.hasExtra("preset_views")) {
                        a(projectFile, data.getParcelableArrayListExtra("preset_views"));
                    }
                    jC.b(sc_id).j();
                    jC.b(sc_id).l();
                    viewSelectorAdapter.notifyDataSetChanged();
                }
                break;
            case 265:
                if (resultCode == RESULT_OK && data != null) {
                    ProjectFileBean projectFile = data.getParcelableExtra("project_file");
                    ProjectFileBean activity = getItemAt(viewSelectorAdapter.selectedItem);
                    if (projectFile == null || activity == null) break;
                    activity.keyboardSetting = projectFile.keyboardSetting;
                    activity.orientation = projectFile.orientation;
                    activity.options = projectFile.options;
                    copyAdvancedActivityOptions(projectFile, activity);
                    if (projectFile.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_DRAWER)) {
                        if (jC.b(sc_id).b(projectFile.getDrawerXmlName()) == null) {
                            jC.b(sc_id).a(2, projectFile.getDrawerName());
                        }
                    } else {
                        jC.b(sc_id).b(2, projectFile.getDrawerName());
                    }
                    if (projectFile.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_DRAWER)
                            || projectFile.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_FAB)) {
                        jC.c(sc_id).c().useYn = "Y";
                    }
                    viewSelectorAdapter.notifyItemChanged(viewSelectorAdapter.selectedItem);
                    updateTabCounts();
                    Intent intent = new Intent();
                    intent.putExtra("project_file", projectFile);
                    setResult(RESULT_OK, intent);
                }
                break;
            case 266:
                if (resultCode == RESULT_OK && data != null) {
                    ProjectFileBean projectFile = data.getParcelableExtra("project_file");
                    if (projectFile == null) break;
                    jC.b(sc_id).a(projectFile);
                    if (data.hasExtra("preset_views")) {
                        a(projectFile, data.getParcelableArrayListExtra("preset_views"));
                    }
                    jC.b(sc_id).j();
                    jC.b(sc_id).l();
                    viewSelectorAdapter.notifyDataSetChanged();
                }
                break;
            case 276:
                if (resultCode == RESULT_OK && data != null) {
                    ProjectFileBean presetData = data.getParcelableExtra("preset_data");
                    ProjectFileBean activity = getItemAt(viewSelectorAdapter.selectedItem);
                    if (presetData == null || activity == null) break;
                    activity.keyboardSetting = presetData.keyboardSetting;
                    activity.orientation = presetData.orientation;
                    activity.options = presetData.options;
                    copyAdvancedActivityOptions(presetData, activity);
                    if (presetData.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_DRAWER)
                            || presetData.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_FAB)) {
                        jC.c(sc_id).c().useYn = "Y";
                    }
                    a(presetData, activity, requestCode);
                    jC.b(sc_id).j();
                    viewSelectorAdapter.notifyDataSetChanged();
                    Intent intent2 = new Intent();
                    intent2.putExtra("project_file", activity);
                    setResult(RESULT_OK, intent2);
                }
                break;
            case 277:
            case 278:
                if (resultCode == RESULT_OK && data != null) {
                    ProjectFileBean presetData = data.getParcelableExtra("preset_data");
                    ProjectFileBean selectedFile = getItemAt(viewSelectorAdapter.selectedItem);
                    if (selectedFile == null || presetData == null) break;
                    a(presetData, selectedFile, requestCode);
                    jC.b(sc_id).j();
                    viewSelectorAdapter.notifyDataSetChanged();
                    Intent intent3 = new Intent();
                    intent3.putExtra("project_file", selectedFile);
                    setResult(RESULT_OK, intent3);
                }
                break;
            default:
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = FileSelectorPopupSelectXmlBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState == null) {
            Intent intent = getIntent();
            sc_id = intent.getStringExtra("sc_id");
            currentXml = intent.getStringExtra("current_xml");
            isCustomView = intent.getBooleanExtra("is_custom_view", false);
        } else {
            sc_id = savedInstanceState.getString("sc_id");
            currentXml = savedInstanceState.getString("current_xml");
            isCustomView = savedInstanceState.getBoolean("is_custom_view");
            selectedTab = savedInstanceState.getInt("selected_tab", isCustomView ? TAB_CUSTOM_VIEW : TAB_ACTIVITY);
            ArrayList<String> restoredSelection = savedInstanceState.getStringArrayList("selected_for_export");
            if (restoredSelection != null) selectedForExport.addAll(restoredSelection);
        }

        if (savedInstanceState == null) {
            selectedTab = resolveInitialTab();
        }

        repairFragments();
        binding.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                searchQuery = text.toString().trim().toLowerCase(Locale.ROOT);
                if (viewSelectorAdapter != null) {
                    viewSelectorAdapter.notifyDataSetChanged();
                    updateExportActions();
                }
            }

            @Override
            public void afterTextChanged(Editable text) {
            }
        });
        binding.optionsSelector.check(selectedTab == TAB_RESPONSIVE ? R.id.option_responsive
                : selectedTab == TAB_CUSTOM_VIEW ? R.id.option_custom_view
                : selectedTab == TAB_FRAGMENT ? R.id.option_fragment : R.id.option_view);
        binding.emptyMessage.setText(R.string.design_manager_view_message_no_view);
        viewSelectorAdapter = new ViewSelectorAdapter();
        binding.listXml.setHasFixedSize(true);
        binding.listXml.setAdapter(viewSelectorAdapter);
        binding.listXml.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy > 2) {
                    fabScrollHidden = true;
                } else if (dy < -2) {
                    fabScrollHidden = false;
                }
                if (!recyclerView.canScrollVertically(1) && !recyclerView.canScrollVertically(-1)) {
                    fabScrollHidden = false;
                }
                updateExportActions();
            }
        });
        binding.optionsSelector.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                if (checkedId == R.id.option_view) selectedTab = TAB_ACTIVITY;
                else if (checkedId == R.id.option_fragment) selectedTab = TAB_FRAGMENT;
                else if (checkedId == R.id.option_custom_view) selectedTab = TAB_CUSTOM_VIEW;
                else if (checkedId == R.id.option_responsive) selectedTab = TAB_RESPONSIVE;
                fabScrollHidden = false;
                binding.listXml.stopScroll();
                binding.listXml.scrollToPosition(0);
                viewSelectorAdapter.notifyDataSetChanged();
                binding.emptyMessage.setVisibility(viewSelectorAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                updateTabCounts();
                updateExportActions();
            }
        });
        binding.fabImportViews.setOnClickListener(v -> {
            if (!mB.a()) openImportPicker();
        });
        binding.fabExportSelected.setOnClickListener(v -> {
            if (!mB.a()) exportSelectedItems();
        });
        fabScrollHidden = false;
        updateTabCounts();
        updateExportActions();
        binding.createNewView.setOnClickListener(v -> {
            if (!mB.a()) {
                if (selectedTab == TAB_ACTIVITY || selectedTab == TAB_FRAGMENT) {
                    Intent intent = new Intent(getApplicationContext(), AddViewActivity.class);
                    intent.putStringArrayListExtra("screen_names", getScreenNames());
                    intent.putExtra("request_code", AddViewActivity.REQUEST_CODE_ADD);
                    intent.putExtra("sc_id", sc_id);
                    if (selectedTab == TAB_FRAGMENT) {
                        intent.putExtra("initial_view_type", AddViewActivity.VIEW_TYPE_FRAGMENT);
                    }
                    startActivityForResult(intent, AddViewActivity.REQUEST_CODE_ADD);
                } else if (selectedTab == TAB_CUSTOM_VIEW) {
                    Intent intent = new Intent(getApplicationContext(), AddCustomViewActivity.class);
                    intent.putStringArrayListExtra("screen_names", getScreenNames());
                    startActivityForResult(intent, 266);

                }
            }
        });
        binding.close.setOnClickListener(v -> finish());
        binding.selectAll.setOnClickListener(v -> toggleSelectAll());
        overridePendingTransition(R.anim.ani_fade_in, R.anim.ani_fade_out);

        UI.addSystemWindowInsetToPadding(binding.container, true, true, true, false);
        UI.addSystemWindowInsetToMargin(binding.selectorFabRow, false, false, false, true);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewSelectorAdapter != null) {
            fabScrollHidden = false;
            viewSelectorAdapter.notifyDataSetChanged();
            updateTabCounts();
            updateExportActions();
        }
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        outState.putString("sc_id", sc_id);
        outState.putString("current_xml", currentXml);
        outState.putBoolean("is_custom_view", isCustomView);
        outState.putInt("selected_tab", selectedTab);
        outState.putStringArrayList("selected_for_export", new ArrayList<>(selectedForExport));
        super.onSaveInstanceState(outState);
    }

    private void a(ProjectFileBean projectFile, ArrayList<ViewBean> presetViews) {
        jC.a(sc_id);
        for (ViewBean view : eC.a(presetViews)) {
            view.id = a(view.type, projectFile.getXmlName());
            jC.a(sc_id).a(projectFile.getXmlName(), view);
            if (view.type == ViewBean.VIEW_TYPE_WIDGET_BUTTON
                    && projectFile.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) {
                jC.a(sc_id).a(projectFile.getJavaName(), 1, view.type, view.id, "onClick");
            }
        }
    }

    private void a(ProjectFileBean presetData, ProjectFileBean projectFile, int requestCode) {
        ArrayList<ViewBean> d = jC.a(sc_id).d(projectFile.getXmlName());
        for (int size = d.size() - 1; size >= 0; size--) {
            jC.a(sc_id).a(projectFile, d.get(size));
        }
        ArrayList<ViewBean> a = a(presetData.presetName, requestCode);
        jC.a(sc_id);
        for (ViewBean view : eC.a(a)) {
            view.id = a(view.type, projectFile.getXmlName());
            jC.a(sc_id).a(projectFile.getXmlName(), view);
            if (view.type == ViewBean.VIEW_TYPE_WIDGET_BUTTON
                    && projectFile.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) {
                jC.a(sc_id).a(projectFile.getJavaName(), 1, view.type, view.id, "onClick");
            }
        }
    }

    private ArrayList<ViewBean> a(String presetName, int requestCode) {
        ArrayList<ViewBean> views = new ArrayList<>();
        return switch (requestCode) {
            case 276 -> rq.f(presetName);
            case 277 -> rq.b(presetName);
            case 278 -> rq.d(presetName);
            default -> views;
        };
    }

    private String a(int viewType, String xmlName) {
        String b = wq.b(viewType);
        StringBuilder sb = new StringBuilder();
        sb.append(b);
        int i2 = x[viewType] + 1;
        x[viewType] = i2;
        sb.append(i2);
        String sb2 = sb.toString();
        ArrayList<ViewBean> d = jC.a(sc_id).d(xmlName);
        while (true) {
            boolean z = false;
            for (ViewBean viewBean : d) {
                if (sb2.equals(viewBean.id)) {
                    z = true;
                    break;
                }
            }
            if (!z) {
                return sb2;
            }
            sb = new StringBuilder();
            sb.append(b);
            i2 = x[viewType] + 1;
            x[viewType] = i2;
            sb.append(i2);
            sb2 = sb.toString();
        }
    }

    private int a(ProjectFileBean projectFileBean) {
        if (projectFileBean == null) return 276;
        if (projectFileBean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) return 276;
        return projectFileBean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW ? 277 : 278;
    }


    private class ViewSelectorAdapter extends RecyclerView.Adapter<ViewSelectorAdapter.ViewHolder> {
        private int selectedItem = -1;

        @Override
        public int getItemViewType(int position) {
            return 0;
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            ProjectFileBean item = getItemAt(position);
            if (item == null) return;
            String exportKey = getExportKey(item);
            boolean checked = !exportKey.isEmpty() && selectedForExport.contains(exportKey);
            boolean current = currentXml != null && currentXml.equals(item.getXmlName());
            int background = ThemeUtils.getColor(ViewSelectorActivity.this,
                    current ? R.attr.colorSecondaryContainer : R.attr.colorSurfaceContainerLow);
            FileSelectorPopupSelectXmlActivityItemBinding row = holder.binding;
            row.cardView.setStrokeColor(ThemeUtils.getColor(ViewSelectorActivity.this,
                    current ? R.attr.colorPrimary : R.attr.colorOutlineVariant));
            row.cardView.setStrokeWidth(current ? SketchwareUtil.dpToPx(2.5f)
                    : checked ? SketchwareUtil.dpToPx(2f) : 0);
            row.cardView.setCardBackgroundColor(background);
            row.tvFilename.setVisibility(View.VISIBLE);
            row.tvLinkedFilename.setVisibility(View.VISIBLE);
            row.imgView.setBackgroundResource(R.drawable.bg_view_selector_thumbnail);
            if (item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DRAWER) {
                row.imgView.setImageResource(getViewIcon(ProjectFileBean.OPTION_ACTIVITY_TOOLBAR
                        | ProjectFileBean.OPTION_ACTIVITY_DRAWER));
                row.tvLinkedFilename.setText("Navigation drawer");
                row.imgEdit.setVisibility(View.VISIBLE);
            } else if (item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW) {
                row.imgView.setImageResource(getViewIcon(3));
                row.tvLinkedFilename.setText("Custom view");
                row.imgEdit.setVisibility(View.VISIBLE);
            } else {
                row.imgView.setImageResource(item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY
                        ? getViewIcon(item.options) : getViewIcon(3));
                row.tvLinkedFilename.setText(ProjectFileBean.getJavaName(item.fileName));
                row.imgEdit.setVisibility(View.VISIBLE);
            }
            row.actionContainer.setVisibility(View.VISIBLE);
            row.tvFilename.setText(item.getXmlName());
            bindSelection(row.chkSelect, exportKey, checked);
            if (selectedTab == TAB_RESPONSIVE) {
                row.imgEdit.setVisibility(View.GONE);
                row.tvFilename.setText(item.getXmlName() + variantSummary(item));
            } else {
                row.imgEdit.setVisibility(View.VISIBLE);
            }
        }

        private void bindSelection(CompoundButton checkbox, String exportKey, boolean checked) {
            checkbox.setVisibility(exportKey.isEmpty() ? View.GONE : View.VISIBLE);
            checkbox.setOnCheckedChangeListener(null);
            checkbox.setChecked(checked);
            checkbox.setOnCheckedChangeListener((button, isChecked) -> {
                if (exportKey.isEmpty()) return;
                if (isChecked) selectedForExport.add(exportKey);
                else selectedForExport.remove(exportKey);
                updateExportActions();
                notifyDataSetChanged();
            });
        }

        @Override
        @NonNull
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            FileSelectorPopupSelectXmlActivityItemBinding row =
                    FileSelectorPopupSelectXmlActivityItemBinding.inflate(
                            LayoutInflater.from(parent.getContext()), parent, false);
            return new ViewHolder(row);
        }

        @Override
        public int getItemCount() {
            ArrayList<ProjectFileBean> items = getCurrentItems();
            binding.emptyMessage.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            if (selectedTab == TAB_FRAGMENT) {
                binding.emptyMessage.setText("No fragments found in this project.");
            } else if (selectedTab == TAB_CUSTOM_VIEW) {
                binding.emptyMessage.setText("No custom views found in this project.");
            } else {
                binding.emptyMessage.setText(R.string.design_manager_view_message_no_view);
            }
            return items.size();
        }

        private class ViewHolder extends RecyclerView.ViewHolder {
            final FileSelectorPopupSelectXmlActivityItemBinding binding;

            ViewHolder(@NonNull FileSelectorPopupSelectXmlActivityItemBinding row) {
                super(row.getRoot());
                binding = row;
                attachActions(row);
            }

            private void openScreenOptions(ProjectFileBean item, boolean openEditDetails) {
                if (item == null || (item.fileType != ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY
                        && !isFragmentItem(item))) return;
                int targetTab = isFragmentItem(item) ? TAB_FRAGMENT : TAB_ACTIVITY;
                if (selectedTab != targetTab) {
                    ViewSelectorActivity.this.binding.optionsSelector.check(targetTab == TAB_FRAGMENT ? R.id.option_fragment : R.id.option_view);
                }
                viewSelectorAdapter.selectedItem = getCurrentItems().indexOf(item);
                if (viewSelectorAdapter.selectedItem >= 0) ViewSelectorActivity.this.binding.listXml.scrollToPosition(viewSelectorAdapter.selectedItem);
                Intent intent = new Intent(getApplicationContext(), AddViewActivity.class);
                intent.putExtra("project_file", item);
                intent.putExtra("request_code", AddViewActivity.REQUEST_CODE_EDIT);
                intent.putExtra("sc_id", sc_id);
                intent.putExtra("open_edit_details", openEditDetails);
                intent.putStringArrayListExtra("screen_names", getScreenNames());
                startActivityForResult(intent, AddViewActivity.REQUEST_CODE_EDIT);
            }

            private void attachActions(FileSelectorPopupSelectXmlActivityItemBinding row) {
                row.getRoot().setOnLongClickListener(v -> {
                    if (mB.a()) return false;
                    int position = getBindingAdapterPosition();
                    ProjectFileBean selected = getItemAt(position);
                    if (selected == null) return false;
                    selectedItem = position;
                    showItemActions(selected);
                    return true;
                });
                row.getRoot().setOnClickListener(v -> {
                    if (mB.a()) return;
                    int position = getBindingAdapterPosition();
                    ProjectFileBean clickedFile = getItemAt(position);
                    if (clickedFile == null) return;
                    if (selectedTab == TAB_RESPONSIVE) {
                        showVariantDialog(clickedFile);
                        return;
                    }
                    selectedItem = position;
                    projectFile = clickedFile;
                    Intent intent = new Intent();
                    intent.putExtra("project_file", projectFile);
                    setResult(RESULT_OK, intent);
                    finish();
                });
                row.imgEdit.setOnClickListener(v -> {
                    if (mB.a()) return;
                    int position = getBindingAdapterPosition();
                    ProjectFileBean item = getItemAt(position);
                    if (item == null) return;
                    selectedItem = position;
                    if (item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW) {
                        showRenameCustomViewDialog(item);
                    } else if (item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DRAWER) {
                        ProjectFileBean owner = findDrawerOwner(item);
                        if (owner == null) {
                            SketchwareUtil.toastError("The activity linked to this drawer could not be found.");
                        } else {
                            openScreenOptions(owner, true);
                        }
                    } else {
                        openScreenOptions(item, true);
                    }
                });
                row.actionContainer.setOnClickListener(v -> {
                    if (mB.a()) return;
                    int position = getBindingAdapterPosition();
                    ProjectFileBean item = getItemAt(position);
                    if (item == null) return;
                    if (item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW
                            || item.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DRAWER) {
                        row.getRoot().performClick();
                    } else {
                        selectedItem = position;
                        openScreenOptions(item, false);
                    }
                });
            }
        }
    }

    private ProjectFileBean findDrawerOwner(ProjectFileBean drawer) {
        if (drawer == null || drawer.fileType != ProjectFileBean.PROJECT_FILE_TYPE_DRAWER) return null;
        hC registry = jC.b(sc_id);
        if (registry == null || registry.b() == null) return null;
        for (ProjectFileBean activity : registry.b()) {
            if (activity != null && activity.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY
                    && drawer.fileName != null && drawer.fileName.equals(activity.getDrawerName())) {
                return activity;
            }
        }
        return null;
    }

    private void showRenameCustomViewDialog(ProjectFileBean item) {
        if (item == null || item.fileType != ProjectFileBean.PROJECT_FILE_TYPE_CUSTOM_VIEW) return;
        String originalName = item.fileName == null ? "" : item.fileName;
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontal = SketchwareUtil.dpToPx(22f);
        content.setPadding(horizontal, SketchwareUtil.dpToPx(8f), horizontal, 0);

        TextInputLayout nameLayout = new TextInputLayout(this);
        nameLayout.setHint("Custom view name");
        nameLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText nameInput = new TextInputEditText(nameLayout.getContext());
        nameInput.setSingleLine(true);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        nameInput.setText(originalName);
        nameInput.setSelection(nameInput.length());
        nameLayout.addView(nameInput);
        content.addView(nameLayout);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Edit custom view")
                .setMessage("Use a name starting with a letter. Letters, numbers and underscores are supported.")
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Save", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    String newName = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
                    if (!newName.matches("[A-Za-z][A-Za-z0-9_]{0,99}")) {
                        nameLayout.setError("Enter a valid custom view name.");
                        return;
                    }
                    for (String existing : getScreenNames()) {
                        if (!existing.equalsIgnoreCase(originalName) && newName.equalsIgnoreCase(existing)) {
                            nameLayout.setError("A view or screen with this name already exists.");
                            return;
                        }
                    }
                    nameLayout.setError(null);
                    if (newName.equals(originalName)) {
                        dialog.dismiss();
                        return;
                    }
                    String oldXml = item.getXmlName();
                    String newXml = ProjectFileBean.getXmlName(newName);
                    eC data = jC.a(sc_id);
                    if (data != null && data.c != null && data.c.containsKey(oldXml)) {
                        data.c.put(newXml, data.c.remove(oldXml));
                    }
                    item.fileName = newName;
                    hC registry = jC.b(sc_id);
                    if (registry != null) {
                        registry.a(registry.b());
                        registry.b(registry.c());
                        registry.l();
                        registry.j();
                        if (data != null) {
                            data.j();
                            data.a(registry);
                        }
                    }
                    currentXml = currentXml != null && currentXml.equals(oldXml) ? newXml : currentXml;
                    viewSelectorAdapter.notifyDataSetChanged();
                    updateTabCounts();
                    dialog.dismiss();
                    SketchwareUtil.toast("Custom view renamed");
                }));
        dialog.show();
        nameInput.requestFocus();
    }
}
