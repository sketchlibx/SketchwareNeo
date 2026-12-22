package pro.sketchware.activities.settings;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.CompoundButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.listitem.ListItemCardView;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import mod.agus.jcoderz.editor.manage.library.locallibrary.ManageLocalLibrary;
import mod.hey.studios.code.SrcCodeEditor;
import mod.hey.studios.project.proguard.AnalyzeLibrariesActivity;
import mod.hey.studios.project.proguard.ProguardHandler;
import mod.hey.studios.project.stringfog.StringfogHandler;
import pro.sketchware.R;
import pro.sketchware.databinding.ActivityCodeShrinkingBinding;
import pro.sketchware.databinding.DialogFullModeLibrariesBinding;
import pro.sketchware.databinding.ItemFullModeLibraryBinding;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;

public class CodeShrinkingActivity extends BaseAppCompatActivity
        implements View.OnClickListener, CompoundButton.OnCheckedChangeListener {

    private ActivityCodeShrinkingBinding binding;
    private ProguardHandler proguard;
    private StringfogHandler stringfog;
    private String projectId;
    private ConfigSnapshot snapshot;
    private boolean updatingUi;
    private boolean initialUiUpdate = true;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final HashMap<View, ValueAnimator> heightAnimators = new HashMap<>();

    private static final class ConfigSnapshot {
        boolean shrinkingEnabled;
        boolean r8Enabled;
        boolean shrinkEnabled;
        boolean obfuscateEnabled;
        boolean optimizeEnabled;
        boolean stringfogEnabled;
        boolean debugEnabled;
        boolean keepLineNumbers;
        String customRulesPath;
        final ArrayList<String> conflicts = new ArrayList<>();
        final ArrayList<String> fullModeLibraries = new ArrayList<>();
        final ArrayList<String> libraryNames = new ArrayList<>();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCodeShrinkingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        projectId = getIntent().getStringExtra("sc_id");
        if (projectId == null || projectId.trim().isEmpty()) {
            SketchwareUtil.toast("Project ID not found", Toast.LENGTH_SHORT);
            finish();
            return;
        }

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.design_drawer_menu_proguard);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        binding.shrinkerGroup.addOnButtonCheckedListener(this::onProtectionModeChanged);
        binding.shrinkSwitch.setOnCheckedChangeListener(this);
        binding.obfuscateSwitch.setOnCheckedChangeListener(this);
        binding.optimizeSwitch.setOnCheckedChangeListener(this);
        binding.stringfogSwitch.setOnCheckedChangeListener(this);
        binding.debugSwitch.setOnCheckedChangeListener(this);
        binding.keepLinesSwitch.setOnCheckedChangeListener(this);

        binding.shrinkRow.setOnClickListener(this);
        binding.fullModeRow.setOnClickListener(this);
        binding.obfuscateRow.setOnClickListener(this);
        binding.optimizeRow.setOnClickListener(this);
        binding.rulesRow.setOnClickListener(this);
        binding.keepRuleTemplatesRow.setOnClickListener(this);
        binding.analyzeLibraries.setOnClickListener(this);
        binding.stringfogRow.setOnClickListener(this);
        binding.debugRow.setOnClickListener(this);
        binding.keepLinesRow.setOnClickListener(this);

        loadConfiguration();
    }

    private void loadConfiguration() {
        ioExecutor.execute(() -> {
            ConfigSnapshot loaded;
            try {
                proguard = new ProguardHandler(projectId);
                stringfog = new StringfogHandler(projectId);
                loaded = readConfiguration();
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    SketchwareUtil.toastError(getString(R.string.code_shrinking_load_failed));
                    finish();
                });
                return;
            }
            runOnUiThread(() -> {
                if (binding == null || isFinishing() || isDestroyed()) return;
                snapshot = loaded;
                renderSnapshot(loaded);
                initialUiUpdate = false;
            });
        });
    }

    private ConfigSnapshot readConfiguration() {
        ConfigSnapshot result = new ConfigSnapshot();
        result.shrinkingEnabled = proguard.isShrinkingEnabled();
        result.r8Enabled = proguard.isR8Enabled();
        result.shrinkEnabled = proguard.isShrinkEnabled();
        result.obfuscateEnabled = proguard.isObfuscateEnabled();
        result.optimizeEnabled = proguard.isOptimizeEnabled();
        result.stringfogEnabled = stringfog.isStringfogEnabled();
        result.debugEnabled = proguard.isDebugModeEnabled();
        result.keepLineNumbers = proguard.isKeepLineNumbersEnabled();
        result.customRulesPath = proguard.getCustomProguardRules();
        result.conflicts.addAll(proguard.getConflictingDontRules());
        result.fullModeLibraries.addAll(proguard.getFullModeLibs());

        LinkedHashSet<String> uniqueNames = new LinkedHashSet<>();
        ManageLocalLibrary localLibraries = new ManageLocalLibrary(projectId);
        if (localLibraries.list != null) {
            for (HashMap<String, Object> library : localLibraries.list) {
                if (library == null) continue;
                Object value = library.get("name");
                if (value instanceof String) {
                    String name = ((String) value).trim();
                    if (!name.isEmpty()) uniqueNames.add(name);
                }
            }
        }
        result.libraryNames.addAll(uniqueNames);
        return result;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshRuleWarnings();
    }

    private void refreshRuleWarnings() {
        if (proguard == null || snapshot == null || ioExecutor.isShutdown()) return;
        ioExecutor.execute(() -> {
            ArrayList<String> conflicts = new ArrayList<>(proguard.getConflictingDontRules());
            runOnUiThread(() -> {
                if (binding == null || snapshot == null || isFinishing() || isDestroyed()) return;
                snapshot.conflicts.clear();
                snapshot.conflicts.addAll(conflicts);
                renderRuleWarnings(conflicts);
            });
        });
    }

    private void onProtectionModeChanged(MaterialButtonToggleGroup group, int checkedId,
                                         boolean isChecked) {
        if (!isChecked || updatingUi || snapshot == null || proguard == null) return;

        boolean enabled = checkedId != R.id.btn_disabled;
        boolean useR8 = checkedId == R.id.btn_r8;
        snapshot.shrinkingEnabled = enabled;
        snapshot.r8Enabled = useR8;
        renderSnapshot(snapshot);

        executeSetting(() -> {
            proguard.setProguardEnabled(enabled);
            proguard.setR8Enabled(useR8);
        });
    }

    private void renderSnapshot(ConfigSnapshot state) {
        if (binding == null) return;
        updatingUi = true;

        boolean enabled = state.shrinkingEnabled;
        boolean useR8 = enabled && state.r8Enabled;
        int selectedMode = useR8 ? R.id.btn_r8
                : enabled ? R.id.btn_proguard : R.id.btn_disabled;

        if (binding.shrinkerGroup.getCheckedButtonId() != selectedMode) {
            binding.shrinkerGroup.check(selectedMode);
        }
        applyProtectionButtonColors(selectedMode);
        binding.modeHint.setText(selectedMode == R.id.btn_r8
                ? R.string.code_shrinking_mode_hint_r8
                : selectedMode == R.id.btn_proguard
                ? R.string.code_shrinking_mode_hint_proguard
                : R.string.code_shrinking_mode_hint_disabled);

        renderModeVisibility(enabled, useR8);
        setCheckedIfChanged(binding.shrinkSwitch, state.shrinkEnabled);
        setCheckedIfChanged(binding.obfuscateSwitch, state.obfuscateEnabled);
        setCheckedIfChanged(binding.optimizeSwitch, state.optimizeEnabled);
        setCheckedIfChanged(binding.stringfogSwitch, state.stringfogEnabled);
        setCheckedIfChanged(binding.debugSwitch, state.debugEnabled);
        setCheckedIfChanged(binding.keepLinesSwitch, state.keepLineNumbers);

        setRulesExpanded(state.shrinkEnabled);
        updateFullModeTitle(state.fullModeLibraries.size());
        renderRuleWarnings(state.conflicts);
        updatingUi = false;
    }

    private void renderModeVisibility(boolean enabled, boolean useR8) {
        int shrinkerVisibility = enabled ? View.VISIBLE : View.GONE;
        boolean showDebugFiles = enabled && !useR8;

        binding.optionsSection.setVisibility(shrinkerVisibility);
        binding.debugHeader.setVisibility(shrinkerVisibility);
        binding.keepLinesRow.setVisibility(shrinkerVisibility);
        binding.debugRow.setVisibility(showDebugFiles ? View.VISIBLE : View.GONE);

        ShapeAppearanceModel keepLinesShape = ShapeAppearanceModel.builder(this,
                showDebugFiles ? R.style.ShapeAppearance_CodeShrinking_Last
                        : R.style.ShapeAppearance_CodeShrinking_Single, 0).build();
        ((ListItemCardView) binding.keepLinesRow.getChildAt(0))
                .setShapeAppearanceModel(keepLinesShape);
        ViewGroup.MarginLayoutParams params =
                (ViewGroup.MarginLayoutParams) binding.keepLinesRow.getLayoutParams();
        params.topMargin = dp(showDebugFiles ? 3 : 8);
        binding.keepLinesRow.setLayoutParams(params);
    }

    private void applyProtectionButtonColors(int selectedId) {
        applyProtectionButtonColor(binding.btnDisabled, selectedId == R.id.btn_disabled);
        applyProtectionButtonColor(binding.btnProguard, selectedId == R.id.btn_proguard);
        applyProtectionButtonColor(binding.btnR8, selectedId == R.id.btn_r8);
    }

    private void applyProtectionButtonColor(MaterialButton button, boolean selected) {
        int background = ThemeUtils.getColor(this,
                selected ? R.attr.colorSecondaryContainer : R.attr.colorSurface);
        int foreground = ThemeUtils.getColor(this,
                selected ? R.attr.colorOnSecondaryContainer : R.attr.colorOnSurface);
        button.setBackgroundTintList(ColorStateList.valueOf(background));
        button.setTextColor(foreground);
    }

    private static void setCheckedIfChanged(CompoundButton button, boolean checked) {
        if (button.isChecked() != checked) button.setChecked(checked);
    }


    private void updateFullModeTitle(int selectedCount) {
        if (binding == null) return;
        if (selectedCount == 0) {
            binding.fullModeTitle.setText(R.string.code_shrinking_full_mode_none);
        } else {
            binding.fullModeTitle.setText(
                    getString(R.string.code_shrinking_full_mode_count, selectedCount));
        }
    }

    private void renderRuleWarnings(ArrayList<String> conflicts) {
        if (binding == null) return;
        boolean hasConflicts = conflicts != null && !conflicts.isEmpty();
        binding.rulesWarning.setVisibility(hasConflicts ? View.VISIBLE : View.GONE);
        if (hasConflicts) {
            binding.rulesWarning.setText(getString(R.string.code_shrinking_rules_conflict,
                    TextUtils.join(", ", conflicts)));
        }
    }

    private void setRulesExpanded(boolean expanded) {
        View panel = binding.rulesPanel;
        if (initialUiUpdate) {
            panel.setVisibility(expanded ? View.VISIBLE : View.GONE);
            ViewGroup.LayoutParams params = panel.getLayoutParams();
            params.height = expanded ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
            panel.setLayoutParams(params);
            return;
        }

        boolean currentlyExpanded = panel.getVisibility() == View.VISIBLE
                && panel.getLayoutParams().height != 0;
        if (currentlyExpanded == expanded) return;
        animateHeight(panel, expanded);
    }

    private void animateHeight(View view, boolean expand) {
        ValueAnimator previous = heightAnimators.remove(view);
        if (previous != null) previous.cancel();

        int startHeight = view.getVisibility() == View.VISIBLE ? view.getHeight() : 0;
        if (expand) {
            view.setVisibility(View.VISIBLE);
            ViewGroup.LayoutParams params = view.getLayoutParams();
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            view.setLayoutParams(params);
            int width = Math.max(1, binding.getRoot().getWidth());
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int targetHeight = view.getMeasuredHeight();
            params.height = startHeight;
            view.setLayoutParams(params);
            startHeight = Math.max(0, startHeight);
            ValueAnimator animator = ValueAnimator.ofInt(startHeight, targetHeight);
            startHeightAnimation(view, animator, true);
        } else {
            ValueAnimator animator = ValueAnimator.ofInt(startHeight, 0);
            startHeightAnimation(view, animator, false);
        }
    }

    private void startHeightAnimation(View view, ValueAnimator animator, boolean expand) {
        heightAnimators.put(view, animator);
        animator.setDuration(230L);
        animator.setInterpolator(new FastOutSlowInInterpolator());
        animator.addUpdateListener(value -> {
            ViewGroup.LayoutParams params = view.getLayoutParams();
            params.height = (int) value.getAnimatedValue();
            view.setLayoutParams(params);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (heightAnimators.get(view) != animation) return;
                heightAnimators.remove(view);
                ViewGroup.LayoutParams params = view.getLayoutParams();
                params.height = expand ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
                view.setLayoutParams(params);
                if (!expand) view.setVisibility(View.GONE);
            }
        });
        animator.start();
    }

    @Override
    public void onClick(View view) {
        if (snapshot == null || proguard == null) return;
        if (view == binding.shrinkRow) {
            binding.shrinkSwitch.toggle();
        } else if (view == binding.fullModeRow) {
            showFullModeDialog();
        } else if (view == binding.obfuscateRow) {
            binding.obfuscateSwitch.toggle();
        } else if (view == binding.optimizeRow) {
            binding.optimizeSwitch.toggle();
        } else if (view == binding.rulesRow) {
            openRulesEditor();
        } else if (view == binding.keepRuleTemplatesRow) {
            showKeepRuleTemplateDialog();
        } else if (view == binding.analyzeLibraries) {
            Intent intent = new Intent(this, AnalyzeLibrariesActivity.class);
            intent.putExtra("sc_id", projectId);
            startActivity(intent);
        } else if (view == binding.stringfogRow) {
            binding.stringfogSwitch.toggle();
        } else if (view == binding.debugRow) {
            binding.debugSwitch.toggle();
        } else if (view == binding.keepLinesRow) {
            binding.keepLinesSwitch.toggle();
        }
    }

    private void openRulesEditor() {
        if (snapshot == null || snapshot.customRulesPath == null) return;
        Intent intent = new Intent(this, SrcCodeEditor.class);
        intent.putExtra("title", "proguard-rules.pro");
        intent.putExtra("content", snapshot.customRulesPath);
        startActivity(intent);
    }

    private void showKeepRuleTemplateDialog() {
        if (proguard == null) return;
        String[] names = ProguardHandler.KEEP_RULE_TEMPLATES.keySet().toArray(new String[0]);
        if (names.length == 0) {
            SketchwareUtil.toast(getString(R.string.code_shrinking_no_templates), Toast.LENGTH_SHORT);
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.code_shrinking_keep_rule_templates)
                .setItems(names, (dialog, which) -> {
                    String selectedName = names[which];
                    ioExecutor.execute(() -> {
                        proguard.appendKeepRuleTemplate(selectedName);
                        String rulesPath = proguard.getCustomProguardRules();
                        runOnUiThread(() -> {
                            if (binding == null || isFinishing() || isDestroyed()) return;
                            Intent intent = new Intent(this, SrcCodeEditor.class);
                            intent.putExtra("title", "proguard-rules.pro");
                            intent.putExtra("content", rulesPath);
                            startActivity(intent);
                        });
                    });
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showFullModeDialog() {
        if (snapshot == null) return;
        if (snapshot.libraryNames.isEmpty()) {
            SketchwareUtil.toast(getString(R.string.code_shrinking_full_mode_empty), Toast.LENGTH_LONG);
            return;
        }

        DialogFullModeLibrariesBinding dialogBinding =
                DialogFullModeLibrariesBinding.inflate(LayoutInflater.from(this));
        ArrayList<String> allLibraries = new ArrayList<>(snapshot.libraryNames);
        LibraryAdapter adapter = new LibraryAdapter(allLibraries, snapshot.fullModeLibraries,
                count -> updateLibrarySelectionUi(dialogBinding, count));
        dialogBinding.librariesRecycler.setLayoutManager(new LinearLayoutManager(this));
        dialogBinding.librariesRecycler.setAdapter(adapter);
        updateLibraryListHeight(dialogBinding.librariesRecycler, adapter.getItemCount());
        dialogBinding.librariesEmpty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        updateLibrarySelectionUi(dialogBinding, adapter.getSelectedLibraries().size());

        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(dialogBinding.getRoot());
        sheet.setCancelable(true);
        sheet.setCanceledOnTouchOutside(true);

        dialogBinding.searchButton.setOnClickListener(v -> {
            boolean show = dialogBinding.searchField.getVisibility() != View.VISIBLE;
            if (show) {
                expandSearchField(dialogBinding.searchField, dialogBinding.searchInput);
            } else {
                collapseSearchField(dialogBinding.searchField, dialogBinding.searchInput, adapter);
            }
        });

        dialogBinding.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
                dialogBinding.librariesRecycler.scrollToPosition(0);
                updateLibraryListHeight(dialogBinding.librariesRecycler, adapter.getItemCount());
                boolean empty = adapter.getItemCount() == 0;
                dialogBinding.librariesRecycler.setVisibility(empty ? View.GONE : View.VISIBLE);
                dialogBinding.librariesEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        dialogBinding.searchInput.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                hideKeyboard(dialogBinding.searchInput);
                dialogBinding.searchInput.clearFocus();
                return true;
            }
            return false;
        });

        dialogBinding.selectAll.setOnClickListener(v -> adapter.selectAll());
        dialogBinding.clearSelection.setOnClickListener(v -> adapter.clearSelection());
        dialogBinding.sheetCancel.setOnClickListener(v -> sheet.dismiss());
        dialogBinding.sheetSave.setOnClickListener(v -> {
            ArrayList<String> selected = adapter.getSelectedLibraries();
            snapshot.fullModeLibraries.clear();
            snapshot.fullModeLibraries.addAll(selected);
            updateFullModeTitle(selected.size());
            renderRuleWarnings(snapshot.conflicts);
            executeSetting(() -> proguard.setProguardFMLibs(selected));
            hideKeyboard(dialogBinding.searchInput);
            sheet.dismiss();
        });

        sheet.setOnShowListener(dialog -> {
            View sheetView = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheetView != null) {
                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheetView);
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
            if (sheet.getWindow() != null) {
                sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                sheet.getWindow().setNavigationBarColor(ThemeUtils.getColor(this, R.attr.colorSurface));
            }
        });

        sheet.setOnDismissListener(dialog -> {
            ValueAnimator animator = heightAnimators.remove(dialogBinding.searchField);
            if (animator != null) animator.cancel();
            hideKeyboard(dialogBinding.searchInput);
        });
        sheet.show();
    }

    private void updateLibrarySelectionUi(DialogFullModeLibrariesBinding dialogBinding, int count) {
        if (dialogBinding == null) return;
        dialogBinding.selectionCount.setText(
                getString(R.string.code_shrinking_full_mode_selected_count, count));
        dialogBinding.clearSelection.setEnabled(count > 0);
    }

    private void updateLibraryListHeight(RecyclerView recyclerView, int count) {
        if (recyclerView == null || recyclerView.getLayoutParams() == null) return;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int maxHeight = Math.min(dp(420), Math.round(screenHeight * 0.48f));
        int itemHeight = dp(48);
        int desiredHeight = count <= 0 ? 0 : Math.min(count * itemHeight, maxHeight);
        ViewGroup.LayoutParams params = recyclerView.getLayoutParams();
        params.height = desiredHeight;
        recyclerView.setLayoutParams(params);
    }

    private void expandSearchField(View searchField, TextView searchInput) {
        if (searchField.getVisibility() == View.VISIBLE) return;
        searchField.setVisibility(View.VISIBLE);
        ViewGroup.LayoutParams params = searchField.getLayoutParams();
        params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        searchField.setLayoutParams(params);
        int width = Math.max(dp(200), getResources().getDisplayMetrics().widthPixels - dp(32));
        searchField.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int targetHeight = searchField.getMeasuredHeight();
        params.height = 0;
        searchField.setLayoutParams(params);
        animateSearchField(searchField, 0, targetHeight, true);
        searchInput.requestFocus();
        searchInput.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private void collapseSearchField(View searchField, TextView searchInput, LibraryAdapter adapter) {
        hideKeyboard(searchInput);
        searchInput.clearFocus();
        searchInput.setText("");
        adapter.filter("");
        searchField.setVisibility(View.VISIBLE);
        animateSearchField(searchField, searchField.getHeight(), 0, false);
    }

    private void animateSearchField(View searchField, int from, int to, boolean expand) {
        ValueAnimator previous = heightAnimators.remove(searchField);
        if (previous != null) previous.cancel();
        ValueAnimator animator = ValueAnimator.ofInt(Math.max(0, from), Math.max(0, to));
        heightAnimators.put(searchField, animator);
        animator.setDuration(220L);
        animator.setInterpolator(new FastOutSlowInInterpolator());
        animator.addUpdateListener(animation -> {
            ViewGroup.LayoutParams params = searchField.getLayoutParams();
            params.height = (int) animation.getAnimatedValue();
            searchField.setLayoutParams(params);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (heightAnimators.get(searchField) != animation) return;
                heightAnimators.remove(searchField);
                ViewGroup.LayoutParams params = searchField.getLayoutParams();
                params.height = expand ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
                searchField.setLayoutParams(params);
                if (!expand) searchField.setVisibility(View.GONE);
            }
        });
        animator.start();
    }

    private void hideKeyboard(View view) {
        if (view == null) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void executeSetting(Runnable update) {
        if (ioExecutor.isShutdown()) return;
        ioExecutor.execute(() -> {
            try {
                update.run();
                ArrayList<String> conflicts = new ArrayList<>(proguard.getConflictingDontRules());
                runOnUiThread(() -> {
                    if (binding == null || snapshot == null || isFinishing() || isDestroyed()) return;
                    snapshot.conflicts.clear();
                    snapshot.conflicts.addAll(conflicts);
                    renderRuleWarnings(conflicts);
                });
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (binding == null || isFinishing() || isDestroyed()) return;
                    SketchwareUtil.toastError(getString(R.string.code_shrinking_save_failed));
                });
            }
        });
    }

    private enum Setting {
        SHRINK,
        OBFUSCATE,
        OPTIMIZE,
        STRINGFOG,
        DEBUG,
        KEEP_LINE_NUMBERS
    }

    @Override
    public void onCheckedChanged(CompoundButton button, boolean isChecked) {
        if (updatingUi || snapshot == null || proguard == null || stringfog == null) return;

        Setting setting;
        if (button == binding.shrinkSwitch) setting = Setting.SHRINK;
        else if (button == binding.obfuscateSwitch) setting = Setting.OBFUSCATE;
        else if (button == binding.optimizeSwitch) setting = Setting.OPTIMIZE;
        else if (button == binding.stringfogSwitch) setting = Setting.STRINGFOG;
        else if (button == binding.debugSwitch) setting = Setting.DEBUG;
        else if (button == binding.keepLinesSwitch) setting = Setting.KEEP_LINE_NUMBERS;
        else return;
        final Setting selectedSetting = setting;

        switch (selectedSetting) {
            case SHRINK:
                snapshot.shrinkEnabled = isChecked;
                break;
            case OBFUSCATE:
                snapshot.obfuscateEnabled = isChecked;
                break;
            case OPTIMIZE:
                snapshot.optimizeEnabled = isChecked;
                break;
            case STRINGFOG:
                snapshot.stringfogEnabled = isChecked;
                break;
            case DEBUG:
                snapshot.debugEnabled = isChecked;
                break;
            case KEEP_LINE_NUMBERS:
                snapshot.keepLineNumbers = isChecked;
                break;
        }
        renderSnapshot(snapshot);
        executeSetting(() -> {
            switch (selectedSetting) {
                case SHRINK:
                    proguard.setShrinkEnabled(isChecked);
                    break;
                case OBFUSCATE:
                    proguard.setObfuscateEnabled(isChecked);
                    break;
                case OPTIMIZE:
                    proguard.setOptimizeEnabled(isChecked);
                    break;
                case STRINGFOG:
                    stringfog.setStringfogEnabled(isChecked);
                    break;
                case DEBUG:
                    proguard.setDebugModeEnabled(isChecked);
                    break;
                case KEEP_LINE_NUMBERS:
                    proguard.setKeepLineNumbersEnabled(isChecked);
                    break;
            }
        });
    }

    @Override
    public void onDestroy() {
        ArrayList<ValueAnimator> runningAnimators = new ArrayList<>(heightAnimators.values());
        heightAnimators.clear();
        for (ValueAnimator animator : runningAnimators) {
            if (animator != null) animator.cancel();
        }
        ioExecutor.shutdown();
        binding = null;
        super.onDestroy();
    }

    private interface SelectionListener {
        void onSelectionChanged(int count);
    }

    private static final class LibraryAdapter extends RecyclerView.Adapter<LibraryAdapter.LibraryViewHolder> {
        private final ArrayList<String> allLibraries = new ArrayList<>();
        private final ArrayList<String> visibleLibraries = new ArrayList<>();
        private final Set<String> selectedLibraries = new HashSet<>();
        private final SelectionListener listener;

        LibraryAdapter(ArrayList<String> libraries, ArrayList<String> selected,
                       SelectionListener listener) {
            allLibraries.addAll(libraries);
            visibleLibraries.addAll(libraries);
            selectedLibraries.addAll(selected);
            this.listener = listener;
        }

        void filter(String query) {
            String normalized = query == null ? "" : query.trim().toLowerCase(Locale.getDefault());
            visibleLibraries.clear();
            for (String name : allLibraries) {
                if (name.toLowerCase(Locale.getDefault()).contains(normalized)) {
                    visibleLibraries.add(name);
                }
            }
            notifyDataSetChanged();
        }

        void selectAll() {
            selectedLibraries.addAll(allLibraries);
            notifyDataSetChanged();
            dispatchCount();
        }

        void clearSelection() {
            selectedLibraries.clear();
            notifyDataSetChanged();
            dispatchCount();
        }

        ArrayList<String> getSelectedLibraries() {
            ArrayList<String> result = new ArrayList<>();
            for (String name : allLibraries) {
                if (selectedLibraries.contains(name)) result.add(name);
            }
            return result;
        }

        private void dispatchCount() {
            if (listener != null) listener.onSelectionChanged(selectedLibraries.size());
        }

        private void toggleLibrary(String name) {
            if (selectedLibraries.contains(name)) selectedLibraries.remove(name);
            else selectedLibraries.add(name);
            notifyDataSetChanged();
            dispatchCount();
        }

        @Override
        public long getItemId(int position) {
            return visibleLibraries.get(position).hashCode();
        }

        @NonNull
        @Override
        public LibraryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemFullModeLibraryBinding rowBinding = ItemFullModeLibraryBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false);
            return new LibraryViewHolder(rowBinding);
        }

        @Override
        public void onBindViewHolder(@NonNull LibraryViewHolder holder, int position) {
            String name = visibleLibraries.get(position);
            holder.binding.libraryName.setText(name);
            holder.binding.libraryName.setSelected(true);
            holder.binding.libraryCheck.setOnCheckedChangeListener(null);
            holder.binding.libraryCheck.setChecked(selectedLibraries.contains(name));
            holder.itemView.setOnClickListener(v -> toggleLibrary(name));
        }

        @Override
        public int getItemCount() {
            return visibleLibraries.size();
        }

        static final class LibraryViewHolder extends RecyclerView.ViewHolder {
            final ItemFullModeLibraryBinding binding;

            LibraryViewHolder(ItemFullModeLibraryBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
