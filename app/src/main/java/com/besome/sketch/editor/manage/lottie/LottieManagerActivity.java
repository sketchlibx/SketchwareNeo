package com.besome.sketch.editor.manage.lottie;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.CheckBox;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.airbnb.lottie.LottieAnimationView;
import com.airbnb.lottie.LottieCompositionFactory;
import com.airbnb.lottie.LottieDrawable;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.tabs.TabLayout;

import com.besome.sketch.lib.base.BaseAppCompatActivity;

import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.R;
import pro.sketchware.databinding.ActivityLottieManagerBinding;
import pro.sketchware.databinding.DialogLottiePreviewBinding;
import pro.sketchware.databinding.DialogLottieAddBinding;
import pro.sketchware.databinding.ItemLottieFileBinding;
import pro.sketchware.utility.FileUtil;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import dev.sketchlibx.filepicker.FilePickerCallback;
import dev.sketchlibx.filepicker.FilePickerDialogFragment;
import dev.sketchlibx.filepicker.FilePickerOptions;

public class LottieManagerActivity extends BaseAppCompatActivity {
    private ActivityLottieManagerBinding binding;
    private String scId;
    private int selectedTab;
    private boolean autoPlay = true;
    private RecyclerView recyclerView;
    private TextView emptyView;
    private SwitchMaterial autoPlaySwitch;
    private FloatingActionButton fab;
    private MaterialButton importSelectedButton;
    private View importSelectedContainer;
    private View autoPlayCard;
    private View deleteSelectedContainer;
    private MaterialButton deleteSelectedButton;
    private MaterialButton cancelSelectionButton;
    private MenuItem deleteMenuItem;
    private boolean isSelecting;
    private LottieAdapter adapter;
    private final ArrayList<File> files = new ArrayList<>();
    /** Collection imports remain independent from delete-mode selections. */
    private final Set<String> selectedPaths = new HashSet<>();
    private final Set<String> deleteSelectedPaths = new HashSet<>();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLottieManagerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        scId = savedInstanceState == null ? getIntent().getStringExtra("sc_id") : savedInstanceState.getString("sc_id");
        selectedTab = savedInstanceState == null ? 0 : savedInstanceState.getInt("selected_tab", 0);
        selectedTab = Math.max(0, Math.min(1, selectedTab));
        if (savedInstanceState != null) {
            ArrayList<String> restoredPaths = savedInstanceState.getStringArrayList("selected_paths");
            if (restoredPaths != null) selectedPaths.addAll(restoredPaths);
            ArrayList<String> restoredDeletePaths = savedInstanceState.getStringArrayList("delete_selected_paths");
            if (restoredDeletePaths != null) deleteSelectedPaths.addAll(restoredDeletePaths);
            isSelecting = savedInstanceState.getBoolean("is_selecting", false);
        }

        MaterialToolbar toolbar = binding.topAppBar;
        toolbar.setTitle(R.string.design_actionbar_title_manager_lottie);
        toolbar.setNavigationIcon(R.drawable.ic_mtrl_arrow_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.manage_lottie_menu);
        deleteMenuItem = toolbar.getMenu().findItem(R.id.menu_lottie_delete);
        toolbar.setOnMenuItemClickListener(this::onToolbarMenuItemClick);
        deleteMenuItem.setVisible(!isSelecting);
        TabLayout tabs = binding.tabLayout;
        recyclerView = binding.recyclerView;
        emptyView = binding.emptyView;
        autoPlaySwitch = binding.switchAutoPlay;
        fab = binding.fab;
        importSelectedButton = binding.btnImportSelected;
        importSelectedContainer = binding.layoutImportSelected;
        autoPlayCard = binding.cardAutoPlay;
        deleteSelectedContainer = binding.layoutDeleteSelected;
        deleteSelectedButton = binding.btnDeleteSelected;
        cancelSelectionButton = binding.btnCancelSelection;
        deleteSelectedButton.setOnClickListener(v -> deleteSelectedFiles());
        cancelSelectionButton.setOnClickListener(v -> setSelecting(false, null));

        recyclerView.setLayoutManager(new GridLayoutManager(this, getLottieGridColumnCount()));
        adapter = new LottieAdapter();
        recyclerView.setAdapter(adapter);
        autoPlaySwitch.setChecked(autoPlay);
        autoPlaySwitch.setOnCheckedChangeListener((button, checked) -> {
            autoPlay = checked;
            adapter.setAutoPlay(checked);
        });

        tabs.addTab(tabs.newTab().setText(R.string.design_manager_tab_title_this_project));
        tabs.addTab(tabs.newTab().setText(R.string.design_manager_tab_title_my_collection));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(@NonNull TabLayout.Tab tab) {
                selectedTab = tab.getPosition();
                if (selectedTab == 0) selectedPaths.clear();
                setSelecting(false, null);
                adapter.stopAll();
                updatePrimaryActions();
                refreshFiles();
            }

            @Override
            public void onTabUnselected(@NonNull TabLayout.Tab tab) {
                adapter.stopAll();
            }

            @Override
            public void onTabReselected(@NonNull TabLayout.Tab tab) {
            }
        });
        tabs.selectTab(tabs.getTabAt(selectedTab));
        fab.setOnClickListener(v -> showAddAnimationDialog());
        importSelectedButton.setOnClickListener(v -> copySelectedToProject());
        updatePrimaryActions();
        refreshFiles();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshFiles();
    }

    @Override
    protected void onPause() {
        if (adapter != null) adapter.stopAll();
        if (fab != null) fab.animate().cancel();
        super.onPause();
    }

    private int getLottieGridColumnCount() {
        float density = getResources().getDisplayMetrics().density;
        int widthDp = Math.round(getResources().getDisplayMetrics().widthPixels / density);
        return Math.max(2, Math.min(4, widthDp / 156));
    }

    private boolean onToolbarMenuItemClick(MenuItem item) {
        if (item.getItemId() == R.id.menu_lottie_delete) {
            setSelecting(!isSelecting, null);
            return true;
        }
        return false;
    }

    private void setSelecting(boolean selecting, File initialFile) {
        isSelecting = selecting;
        if (selecting) {
            deleteSelectedPaths.clear();
            if (initialFile != null) deleteSelectedPaths.add(initialFile.getAbsolutePath());
        } else {
            deleteSelectedPaths.clear();
        }
        if (deleteMenuItem != null) deleteMenuItem.setVisible(!isSelecting);
        if (adapter != null) adapter.notifyDataSetChanged();
        updatePrimaryActions();
    }

    private void updatePrimaryActions() {
        boolean projectTab = selectedTab == 0;
        fab.setVisibility(projectTab && !isSelecting ? View.VISIBLE : View.GONE);
        fab.setImageResource(R.drawable.ic_mtrl_add);
        fab.setContentDescription(getString(R.string.lottie_add_animation));
        importSelectedContainer.setVisibility(!isSelecting && !projectTab && !selectedPaths.isEmpty() ? View.VISIBLE : View.GONE);
        autoPlayCard.setVisibility(projectTab && !isSelecting ? View.VISIBLE : View.GONE);
        deleteSelectedContainer.setVisibility(isSelecting ? View.VISIBLE : View.GONE);
        deleteSelectedButton.setEnabled(!deleteSelectedPaths.isEmpty());
        deleteSelectedButton.setText(getString(R.string.common_word_delete) + " (" + deleteSelectedPaths.size() + ")");
        importSelectedButton.setText(getString(R.string.lottie_add_to_project) + " (" + selectedPaths.size() + ")");
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString("sc_id", scId);
        outState.putInt("selected_tab", selectedTab);
        outState.putStringArrayList("selected_paths", new ArrayList<>(selectedPaths));
        outState.putStringArrayList("delete_selected_paths", new ArrayList<>(deleteSelectedPaths));
        outState.putBoolean("is_selecting", isSelecting);
        super.onSaveInstanceState(outState);
    }

    private void refreshFiles() {
        if (adapter == null || recyclerView == null) return;
        adapter.stopAll();
        File directory = selectedTab == 0 ? LottieFiles.projectDirectory(scId) : LottieFiles.collectionDirectory();
        files.clear();
        files.addAll(LottieFiles.list(directory));
        selectedPaths.retainAll(getFilePaths(files));
        deleteSelectedPaths.retainAll(getFilePaths(files));
        adapter.prepareForVisibleItems();
        adapter.notifyDataSetChanged();
        recyclerView.scrollToPosition(0);
        emptyView.setVisibility(files.isEmpty() ? View.VISIBLE : View.GONE);
        emptyView.setText(selectedTab == 0 ? R.string.lottie_empty_project : R.string.lottie_empty_collection);
        updatePrimaryActions();
    }

    private Set<String> getFilePaths(List<File> source) {
        Set<String> paths = new HashSet<>();
        for (File file : source) paths.add(file.getAbsolutePath());
        return paths;
    }

    private void showAddAnimationDialog() {
        DialogLottieAddBinding dialogBinding = DialogLottieAddBinding.inflate(getLayoutInflater());
        File[] selectedFile = new File[1];
        boolean[] selectedFileValid = {false};
        LottieAnimationView preview = dialogBinding.selectedPreview;
        preview.setRepeatCount(LottieDrawable.INFINITE);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.lottie_add_animation)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_save, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                File source = selectedFile[0];
                if (!LottieFiles.isSupported(source) || !selectedFileValid[0]) {
                    SketchwareUtil.toastError("Choose a valid Lottie animation JSON file first.");
                    return;
                }
                String requestedName = dialogBinding.animationName.getText() == null
                        ? "" : dialogBinding.animationName.getText().toString().trim();
                if (requestedName.isEmpty()) {
                    dialogBinding.animationName.setError(getString(R.string.lottie_name_hint));
                    return;
                }
                try {
                    String safeName = LottieFiles.safeFileName(requestedName);
                    File projectTarget = copyAnimationWithName(source, LottieFiles.projectDirectory(scId), safeName);
                    LottieFiles.saveDisplayName(scId, projectTarget.getName(), requestedName);
                    LottieFiles.syncProjectFileToBuildAssets(scId, projectTarget);
                    if (dialogBinding.addToCollection.isChecked()) {
                        File collectionDirectory = LottieFiles.collectionDirectory();
                        boolean alreadyInCollection = source.getParentFile() != null
                                && source.getParentFile().getCanonicalFile().equals(collectionDirectory.getCanonicalFile())
                                && source.getName().equals(projectTarget.getName());
                        if (!alreadyInCollection) copyAnimationWithName(source, collectionDirectory, safeName);
                    }
                    SketchwareUtil.toast(getString(R.string.lottie_copied_to_project));
                    preview.cancelAnimation();
                    dialog.dismiss();
                    refreshFiles();
                } catch (Exception error) {
                    SketchwareUtil.toastError(getString(R.string.lottie_import_failed, error.getMessage()));
                }
            });
        });
        dialogBinding.filePickerTile.setOnClickListener(view -> {
            FilePickerOptions options = new FilePickerOptions();
            options.setExtensions(new String[]{"json"});
            options.setTitle(getString(R.string.lottie_add_animation));
            FilePickerCallback callback = new FilePickerCallback() {
                @Override
                public void onFileSelected(File file) {
                    if (!LottieFiles.isSupported(file)) {
                        SketchwareUtil.toastError(getString(R.string.lottie_only_json));
                        return;
                    }
                    selectedFile[0] = file;
                    selectedFileValid[0] = false;
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    String baseName = stripJsonExtension(file.getName());
                    dialogBinding.animationName.setText(baseName);
                    dialogBinding.animationName.setError(null);
                    dialogBinding.emptyState.setVisibility(View.VISIBLE);
                    dialogBinding.emptyStateMessage.setText("Validating Lottie JSON…");
                    dialogBinding.selectedPreview.setVisibility(View.VISIBLE);
                    dialogBinding.selectedFileName.setVisibility(View.VISIBLE);
                    dialogBinding.selectedFileName.setText(file.getName());
                    validateLottieFile(file, preview, valid -> {
                        if (selectedFile[0] == null || !file.getAbsolutePath().equals(selectedFile[0].getAbsolutePath())) return;
                        selectedFileValid[0] = valid;
                        dialogBinding.emptyState.setVisibility(valid ? View.GONE : View.VISIBLE);
                        if (!valid) {
                            dialogBinding.emptyStateMessage.setText("This JSON is not a valid Lottie animation.");
                            dialogBinding.selectedPreview.setVisibility(View.GONE);
                            dialogBinding.selectedFileName.setVisibility(View.GONE);
                            SketchwareUtil.toastError("This file is JSON, but it is not a valid Lottie animation.");
                        }
                        if (dialog.isShowing()) dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(valid);
                    });
                }
            };
            new FilePickerDialogFragment(options, callback)
                    .show(getSupportFragmentManager(), "lottie_add_file_picker");
        });
        dialog.setOnDismissListener(ignored -> preview.cancelAnimation());
        dialog.show();
    }

    private void showEditAnimationDialog(File file) {
        if (!LottieFiles.isSupported(file)) return;
        File projectDirectory = LottieFiles.projectDirectory(scId);
        boolean projectFile = false;
        try {
            projectFile = file.getParentFile() != null && projectDirectory != null
                    && file.getParentFile().getCanonicalFile().equals(projectDirectory.getCanonicalFile());
        } catch (Exception ignored) { }

        final boolean editingProjectFile = projectFile;
        final File[] selectedFile = new File[]{file};
        final boolean[] selectedFileValid = {false};
        DialogLottieAddBinding dialogBinding = DialogLottieAddBinding.inflate(getLayoutInflater());
        dialogBinding.animationName.setText(editingProjectFile
                ? LottieFiles.getDisplayName(scId, file) : stripJsonExtension(file.getName()));
        dialogBinding.addToCollection.setVisibility(editingProjectFile ? View.VISIBLE : View.GONE);
        dialogBinding.emptyState.setVisibility(View.GONE);
        dialogBinding.selectedPreview.setVisibility(View.VISIBLE);
        dialogBinding.selectedFileName.setVisibility(View.VISIBLE);
        dialogBinding.selectedFileName.setText(file.getName());
        LottieAnimationView preview = dialogBinding.selectedPreview;
        preview.setRepeatCount(LottieDrawable.INFINITE);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.lottie_edit_animation)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_save, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            validateLottieFile(file, preview, valid -> {
                selectedFileValid[0] = valid;
                dialogBinding.emptyState.setVisibility(valid ? View.GONE : View.VISIBLE);
                if (!valid) {
                    dialogBinding.emptyStateMessage.setText("This JSON is not a valid Lottie animation.");
                    dialogBinding.selectedPreview.setVisibility(View.GONE);
                }
                if (dialog.isShowing()) dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(valid);
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String requestedName = dialogBinding.animationName.getText() == null
                    ? "" : dialogBinding.animationName.getText().toString().trim();
            if (requestedName.isEmpty()) {
                dialogBinding.animationName.setError(getString(R.string.lottie_name_hint));
                return;
            }
            if (!LottieFiles.isSupported(selectedFile[0]) || !selectedFileValid[0]) {
                SketchwareUtil.toastError("Choose a valid Lottie animation JSON file first.");
                return;
            }
            try {
                if (editingProjectFile) {
                    LottieFiles.replaceProjectFile(selectedFile[0], file, scId);
                    LottieFiles.saveDisplayName(scId, file.getName(), requestedName);
                    if (dialogBinding.addToCollection.isChecked()) {
                        copyAnimationWithName(file, LottieFiles.collectionDirectory(), LottieFiles.safeFileName(requestedName));
                    }
                } else {
                    String targetName = LottieFiles.safeFileName(requestedName);
                    boolean sameName = file.getName().equals(targetName);
                    if (sameName) {
                        LottieFiles.replace(selectedFile[0], file);
                    } else {
                        File target = LottieFiles.uniqueFile(LottieFiles.collectionDirectory(), targetName);
                        LottieFiles.replace(selectedFile[0], target);
                        file.delete();
                    }
                }
                preview.cancelAnimation();
                dialog.dismiss();
                refreshFiles();
                SketchwareUtil.toast(getString(R.string.design_manager_message_edit_complete));
            } catch (Exception error) {
                SketchwareUtil.toastError(getString(R.string.lottie_import_failed, error.getMessage()));
            }
            });
        });
        dialogBinding.filePickerTile.setOnClickListener(view -> {
            FilePickerOptions options = new FilePickerOptions();
            options.setExtensions(new String[]{"json"});
            options.setTitle(getString(R.string.lottie_edit_animation));
            FilePickerCallback callback = new FilePickerCallback() {
                @Override
                public void onFileSelected(File replacement) {
                    if (!LottieFiles.isSupported(replacement)) {
                        SketchwareUtil.toastError(getString(R.string.lottie_only_json));
                        return;
                    }
                    selectedFile[0] = replacement;
                    selectedFileValid[0] = false;
                    if (dialog.isShowing()) dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    dialogBinding.selectedFileName.setText(replacement.getName());
                    dialogBinding.selectedFileName.setVisibility(View.VISIBLE);
                    dialogBinding.selectedPreview.setVisibility(View.VISIBLE);
                    dialogBinding.emptyState.setVisibility(View.VISIBLE);
                    dialogBinding.emptyStateMessage.setText("Validating Lottie JSON…");
                    dialogBinding.selectedPreview.setVisibility(View.VISIBLE);
                    validateLottieFile(replacement, preview, valid -> {
                        if (selectedFile[0] == null || !replacement.getAbsolutePath().equals(selectedFile[0].getAbsolutePath())) return;
                        selectedFileValid[0] = valid;
                        dialogBinding.emptyState.setVisibility(valid ? View.GONE : View.VISIBLE);
                        if (!valid) {
                            dialogBinding.emptyStateMessage.setText("This JSON is not a valid Lottie animation.");
                            dialogBinding.selectedPreview.setVisibility(View.GONE);
                            dialogBinding.selectedFileName.setVisibility(View.GONE);
                        }
                        if (dialog.isShowing()) dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(valid);
                    });
                }
            };
            new FilePickerDialogFragment(options, callback)
                    .show(getSupportFragmentManager(), "lottie_edit_file_picker");
        });
        dialog.setOnDismissListener(ignored -> preview.cancelAnimation());
        dialog.show();
    }

    private interface LottieValidationCallback {
        void onValidated(boolean valid);
    }

    private void validateLottieFile(File file, LottieAnimationView preview, LottieValidationCallback callback) {
        if (!LottieFiles.isSupported(file)) {
            callback.onValidated(false);
            return;
        }
        try {
            LottieCompositionFactory.fromJsonInputStream(new FileInputStream(file), null)
                    .addListener(composition -> {
                        preview.setComposition(composition);
                        preview.playAnimation();
                        callback.onValidated(true);
                    })
                    .addFailureListener(error -> {
                        preview.cancelAnimation();
                        callback.onValidated(false);
                    });
        } catch (Exception error) {
            preview.cancelAnimation();
            callback.onValidated(false);
        }
    }

    private String stripJsonExtension(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith(".json")
                ? name.substring(0, name.length() - 5) : name;
    }

    private File copyAnimationWithName(File source, File directory, String outputName) throws Exception {
        if (source == null || !LottieFiles.isSupported(source)) {
            throw new IllegalArgumentException("Select a valid Lottie animation JSON file.");
        }
        if (directory == null) throw new IllegalStateException("No destination folder is available.");
        File target = LottieFiles.uniqueFile(directory, outputName);
        try (InputStream input = new FileInputStream(source)) {
            LottieFiles.copy(input, target);
        }
        return target;
    }

    private void showAnimationPreview(File file) {
        if (!LottieFiles.isSupported(file)) {
            SketchwareUtil.toastError(getString(R.string.lottie_only_json));
            return;
        }
        new Thread(() -> {
            boolean valid = LottieFiles.isValidAnimation(file);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (!valid) {
                    SketchwareUtil.toastError("This file is not a valid Lottie animation JSON.");
                    return;
                }
                showValidatedAnimationPreview(file);
            });
        }, "lottie-preview-validation").start();
    }

    private void showValidatedAnimationPreview(File file) {
        DialogLottiePreviewBinding previewBinding = DialogLottiePreviewBinding.inflate(getLayoutInflater());
        LottieAnimationView preview = previewBinding.dialogLottiePreview;
        MaterialButton play = previewBinding.dialogLottiePlay;
        previewBinding.dialogLottieName.setText(file.getName());
        preview.setRepeatCount(LottieDrawable.INFINITE);
        try {
            InputStream input = new FileInputStream(file);
            LottieCompositionFactory.fromJsonInputStream(input, file.getAbsolutePath())
                    .addListener(composition -> {
                        preview.setComposition(composition);
                        preview.playAnimation();
                    })
                    .addFailureListener(error -> SketchwareUtil.toastError("Could not preview this animation."));
        } catch (Exception exception) {
            SketchwareUtil.toastError("Could not preview this animation.");
        }
        play.setOnClickListener(v -> {
            if (preview.isAnimating()) {
                preview.pauseAnimation();
                play.setText("Play");
                play.setIconResource(R.drawable.ic_mtrl_circle_play);
            } else {
                preview.playAnimation();
                play.setText("Pause");
                play.setIconResource(R.drawable.ic_mtrl_circle_pause);
            }
        });
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.lottie_add_animation)
                .setView(previewBinding.getRoot())
                .setNegativeButton(R.string.common_word_cancel, (dialog, which) -> preview.cancelAnimation())
                .setNeutralButton("Save to collection", (dialog, which) -> {
                    try {
                        File destination = LottieFiles.uniqueFile(LottieFiles.collectionDirectory(), file.getName());
                        try (FileInputStream stream = new FileInputStream(file)) {
                            LottieFiles.copy(stream, destination);
                        }
                        SketchwareUtil.toast(getString(R.string.lottie_animation_added));
                    } catch (Exception exception) {
                        SketchwareUtil.toastError(getString(R.string.lottie_import_failed, exception.getMessage()));
                    }
                    preview.cancelAnimation();
                })
                .setPositiveButton(R.string.lottie_add_to_project, (dialog, which) -> {
                    try {
                        LottieFiles.copyToProject(file, scId);
                        SketchwareUtil.toast(getString(R.string.lottie_copied_to_project));
                        refreshFiles();
                    } catch (Exception exception) {
                        SketchwareUtil.toastError(getString(R.string.lottie_import_failed, exception.getMessage()));
                    }
                    preview.cancelAnimation();
                })
                .setOnCancelListener(dialog -> preview.cancelAnimation())
                .show();
    }

    private void toggleImportSelection(File file) {
        String path = file.getAbsolutePath();
        if (!selectedPaths.add(path)) selectedPaths.remove(path);
        adapter.notifyDataSetChanged();
        updatePrimaryActions();
    }

    private void toggleDeleteSelection(File file) {
        String path = file.getAbsolutePath();
        if (!deleteSelectedPaths.add(path)) deleteSelectedPaths.remove(path);
        adapter.notifyDataSetChanged();
        updatePrimaryActions();
    }

    private void deleteSelectedFiles() {
        if (deleteSelectedPaths.isEmpty()) return;
        ArrayList<File> targets = new ArrayList<>();
        for (File file : files) {
            if (deleteSelectedPaths.contains(file.getAbsolutePath())) targets.add(file);
        }
        if (targets.isEmpty()) {
            setSelecting(false, null);
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.common_word_delete)
                .setMessage("Delete " + targets.size() + " selected animation(s)? This cannot be undone.")
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_delete, (dialog, which) -> {
                    int deleted = 0;
                    for (File file : targets) {
                        try {
                            boolean projectFile = selectedTab == 0;
                            boolean success = projectFile
                                    ? LottieFiles.deleteProjectFile(scId, file)
                                    : (file.delete() || !file.exists());
                            if (success) deleted++;
                        } catch (Exception error) {
                            SketchwareUtil.toastError("Could not delete " + file.getName() + ": " + error.getMessage());
                        }
                    }
                    setSelecting(false, null);
                    refreshFiles();
                    if (deleted > 0) SketchwareUtil.toast(deleted + " animation(s) deleted.");
                }).show();
    }

    private void copySelectedToProject() {
        if (selectedPaths.isEmpty()) return;
        ArrayList<File> selectedFiles = new ArrayList<>();
        for (File file : files) if (selectedPaths.contains(file.getAbsolutePath())) selectedFiles.add(file);
        selectedPaths.clear();
        updatePrimaryActions();
        new Thread(() -> {
            int imported = 0;
            int invalid = 0;
            ArrayList<String> errors = new ArrayList<>();
            for (File file : selectedFiles) {
                try {
                    if (!LottieFiles.isValidAnimation(file)) {
                        invalid++;
                        continue;
                    }
                    LottieFiles.copyToProject(file, scId);
                    imported++;
                } catch (Exception exception) {
                    errors.add(file.getName() + ": " + exception.getMessage());
                }
            }
            final int importedCount = imported;
            final int invalidCount = invalid;
            final ArrayList<String> failureMessages = errors;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshFiles();
                if (importedCount > 0) SketchwareUtil.toast(importedCount + " animation(s) imported into this project.");
                if (invalidCount > 0) SketchwareUtil.toastError(invalidCount + " invalid Lottie JSON file(s) were skipped.");
                if (!failureMessages.isEmpty()) SketchwareUtil.toastError("Some animations could not be imported: " + failureMessages.get(0));
            });
        }, "lottie-bulk-import").start();
    }

    private final class LottieAdapter extends RecyclerView.Adapter<LottieHolder> {
        private final List<LottieAnimationView> activePreviews = new ArrayList<>();
        private boolean play = true;
        private boolean previewsEnabled = true;

        void setAutoPlay(boolean enabled) {
            play = enabled;
            for (LottieAnimationView view : activePreviews) {
                if (enabled && previewsEnabled) view.playAnimation(); else view.pauseAnimation();
            }
        }

        void prepareForVisibleItems() {
            previewsEnabled = true;
        }

        void stopAll() {
            previewsEnabled = false;
            for (LottieAnimationView view : activePreviews) {
                view.pauseAnimation();
                view.cancelAnimation();
            }
            activePreviews.clear();
        }

        @NonNull
        @Override
        public LottieHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new LottieHolder(ItemLottieFileBinding.inflate(getLayoutInflater(), parent, false));
        }

        @Override
        public void onViewAttachedToWindow(@NonNull LottieHolder holder) {
            super.onViewAttachedToWindow(holder);
            if (previewsEnabled && holder.binding.lottiePreview.getComposition() != null) {
                if (!activePreviews.contains(holder.binding.lottiePreview)) activePreviews.add(holder.binding.lottiePreview);
                if (play) holder.binding.lottiePreview.playAnimation();
                else holder.binding.lottiePreview.pauseAnimation();
            }
        }

        @Override
        public void onViewDetachedFromWindow(@NonNull LottieHolder holder) {
            holder.binding.lottiePreview.pauseAnimation();
            activePreviews.remove(holder.binding.lottiePreview);
            super.onViewDetachedFromWindow(holder);
        }

        @Override
        public void onBindViewHolder(@NonNull LottieHolder holder, int position) {
            File file = files.get(position);
            boolean collectionTab = selectedTab == 1;
            holder.binding.fileName.setText(collectionTab
                    ? stripJsonExtension(file.getName()) : LottieFiles.getDisplayName(scId, file));
            holder.binding.fileSize.setText(FileUtil.formatFileSize(file.length()));
            holder.binding.lottiePreview.cancelAnimation();
            holder.binding.lottiePreview.setImageDrawable(null);
            holder.binding.lottiePreview.setProgress(0f);
            holder.boundPath = file.getAbsolutePath();
            boolean showCheckbox = isSelecting || collectionTab;
            boolean deleteChecked = deleteSelectedPaths.contains(holder.boundPath);
            boolean importChecked = selectedPaths.contains(holder.boundPath);
            holder.binding.checkSelect.setVisibility(showCheckbox ? View.VISIBLE : View.GONE);
            holder.binding.checkSelect.setChecked(isSelecting ? deleteChecked : importChecked);
            holder.binding.selectionOverlay.setVisibility(isSelecting && deleteChecked ? View.VISIBLE : View.GONE);
            holder.binding.deleteImgContainer.setVisibility(isSelecting ? View.VISIBLE : View.GONE);
            holder.binding.imgDelete.setImageResource(deleteChecked
                    ? R.drawable.ic_checkmark_green_48dp : R.drawable.ic_trashcan_white_48dp);
            holder.binding.actionButton.setVisibility(View.GONE);
            holder.itemView.setOnLongClickListener(v -> {
                if (!isSelecting) setSelecting(true, file);
                else toggleDeleteSelection(file);
                return true;
            });
            holder.itemView.setOnClickListener(v -> {
                if (isSelecting) toggleDeleteSelection(file);
                else showEditAnimationDialog(file);
            });
            holder.binding.checkSelect.setOnClickListener(v -> {
                if (isSelecting) toggleDeleteSelection(file);
                else if (collectionTab) toggleImportSelection(file);
            });
            holder.binding.lottiePreview.setRepeatCount(LottieDrawable.INFINITE);
            try {
                InputStream input = new FileInputStream(file);
                LottieCompositionFactory.fromJsonInputStream(input, holder.boundPath)
                        .addListener(composition -> {
                            if (!file.getAbsolutePath().equals(holder.boundPath)
                                    || holder.getBindingAdapterPosition() == RecyclerView.NO_POSITION) return;
                            holder.binding.lottiePreview.setComposition(composition);
                            if (previewsEnabled && holder.binding.lottiePreview.isAttachedToWindow()) {
                                if (!activePreviews.contains(holder.binding.lottiePreview)) activePreviews.add(holder.binding.lottiePreview);
                                if (play) holder.binding.lottiePreview.playAnimation(); else holder.binding.lottiePreview.pauseAnimation();
                            } else {
                                activePreviews.remove(holder.binding.lottiePreview);
                                holder.binding.lottiePreview.pauseAnimation();
                            }
                        })
                        .addFailureListener(error -> {
                            if (file.getAbsolutePath().equals(holder.boundPath)) holder.binding.lottiePreview.setImageResource(R.drawable.ic_mtrl_warning);
                        });
            } catch (Exception exception) {
                holder.binding.lottiePreview.setImageResource(R.drawable.ic_mtrl_warning);
            }
        }

        @Override
        public void onViewRecycled(@NonNull LottieHolder holder) {
            holder.binding.lottiePreview.cancelAnimation();
            activePreviews.remove(holder.binding.lottiePreview);
            holder.boundPath = null;
            super.onViewRecycled(holder);
        }

        @Override
        public int getItemCount() {
            return files.size();
        }
    }

    private static final class LottieHolder extends RecyclerView.ViewHolder {
        final ItemLottieFileBinding binding;
        String boundPath;

        LottieHolder(@NonNull ItemLottieFileBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
