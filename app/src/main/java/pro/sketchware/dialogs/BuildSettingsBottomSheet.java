package pro.sketchware.dialogs;

import static mod.hey.studios.build.BuildSettings.SETTING_ANDROID_JAR_PATH;
import static mod.hey.studios.build.BuildSettings.SETTING_CLASSPATH;
import static mod.hey.studios.build.BuildSettings.SETTING_DEXER;
import static mod.hey.studios.build.BuildSettings.SETTING_ENABLE_LOGCAT;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_10;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_11;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_17;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_1_7;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_1_8;
import static mod.hey.studios.build.BuildSettings.SETTING_JAVA_VERSION_1_9;
import static mod.hey.studios.build.BuildSettings.SETTING_NO_HTTP_LEGACY;
import static mod.hey.studios.build.BuildSettings.SETTING_NO_WARNINGS;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import pro.sketchware.R;
import androidx.transition.TransitionManager;
import androidx.transition.AutoTransition;
import androidx.core.content.ContextCompat;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import com.besome.sketch.tools.KeyStoreManagerActivity;
import mod.hey.studios.build.BuildSettings;
import mod.jbk.export.KeystoreRepository;

import java.util.ArrayList;
import java.util.List;

import pro.sketchware.databinding.ProjectConfigLayoutBinding;
import pro.sketchware.utility.SketchwareUtil;

public class BuildSettingsBottomSheet extends BottomSheetDialogFragment {
    private static final int REQUEST_IMPORT_KEYSTORE = 7341;
    public static final String TAG = BuildSettingsBottomSheet.class.getSimpleName();
    private static int totalViews = 0;

    private static final int VIEW_ANDROIR_JAR_PATH = totalViews++;
    private static final int VIEW_CLASS_PATH = totalViews++;
    private static final int VIEW_DEXER = totalViews++;
    private static final int VIEW_JAVA_VERSION = totalViews++;
    private static final int VIEW_NO_WARNINGS = totalViews++;
    private static final int VIEW_NO_HTTP_LEGACY = totalViews++;
    private static final int VIEW_ENABLE_LOGCAT = totalViews++;

    private static final long TAB_ANIMATION_DURATION = 220L;
    private static final long TAB_EXIT_DURATION = 180L;

    private View[] views;
    private ProjectConfigLayoutBinding binding;
    private BuildSettings projectSettings;
    private KeystoreRepository keystoreRepository;
    private List<KeystoreRepository.Entry> keystoreEntries;
    private String selectedDebugKeystoreId = BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID;
    private String selectedReleaseKeystoreId = "";
    private boolean pendingReleaseKeystoreImport;
    private boolean settingsTabsInitialized;
    private int tabTransitionGeneration;

    public static BuildSettingsBottomSheet newInstance(String sc_id) {
        BuildSettingsBottomSheet sheet = new BuildSettingsBottomSheet();
        Bundle arguments = new Bundle();
        arguments.putString("sc_id", sc_id);
        sheet.setArguments(arguments);
        return sheet;
    }

    public static String[] getAvailableJavaVersions() {
        return new String[]{
                SETTING_JAVA_VERSION_1_7,
                SETTING_JAVA_VERSION_1_8,
                SETTING_JAVA_VERSION_1_9,
                SETTING_JAVA_VERSION_10,
                SETTING_JAVA_VERSION_11,
                SETTING_JAVA_VERSION_17
        };
    }

    public void handleJavaVersionChange(String choice) {
        if (choice.equals(SETTING_JAVA_VERSION_1_7)) {
            SketchwareUtil.toast("Warning: Java 1.7 does not support modern AndroidX libraries.");
        } else if (choice.equals(SETTING_JAVA_VERSION_11) || choice.equals(SETTING_JAVA_VERSION_17)) {
            for (int i = 0; i < binding.rgDexer.getChildCount(); i++) {
                RadioButton rb = (RadioButton) binding.rgDexer.getChildAt(i);
                if (rb.getText().toString().equals("D8")) {
                    rb.setChecked(true);
                    break;
                }
            }
            SketchwareUtil.toast("D8 compiler auto-selected. Dx does not support Java " + choice + ".");
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle arguments = getArguments();
        projectSettings = new BuildSettings(arguments.getString("sc_id"));
        keystoreRepository = new KeystoreRepository(requireContext());
        keystoreEntries = keystoreRepository.getEntries();
        views = new View[totalViews];
    }

    @Override
    public void onResume() {
        super.onResume();
        if (keystoreRepository != null) {
            keystoreEntries = keystoreRepository.getEntries();
            if (binding != null) updateKeystoreButtonLabels();
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() == null) return;

        View bottomSheet = getDialog().findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (bottomSheet == null) return;

        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int minHeight = SketchwareUtil.dpToPx(280);
        int screenInset = SketchwareUtil.dpToPx(48);
        int sheetHeight = Math.max(minHeight, Math.round(screenHeight * 0.88f));

        ViewGroup.LayoutParams params = bottomSheet.getLayoutParams();
        params.height = Math.min(sheetHeight, Math.max(1, screenHeight - screenInset));
        bottomSheet.setLayoutParams(params);

        BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(bottomSheet);
        behavior.setSkipCollapsed(true);
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState) {
        binding = ProjectConfigLayoutBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initializeViews();
        initializeBuildModeSettings();
        initializeSettingsTabs();

        binding.noWarnings.setOnClickListener(v -> binding.cbNoWarnings.performClick());
        binding.noHttpLegacy.setOnClickListener(v -> binding.cbNoHttpLegacy.performClick());
        binding.enableLogcat.setOnClickListener(v -> binding.cbEnableLogcat.performClick());

        binding.tilAndroidJar.getEditText().setText(
                projectSettings.getValue(SETTING_ANDROID_JAR_PATH, ""));
        binding.tilClasspath.getEditText().setText(
                projectSettings.getValue(SETTING_CLASSPATH, ""));

        setRadioGroupOptions(
                binding.rgDexer,
                new String[]{"Dx", "D8"},
                SETTING_DEXER,
                "D8");

        setRadioGroupOptions(
                binding.rgJavaVersion,
                getAvailableJavaVersions(),
                SETTING_JAVA_VERSION,
                "1.8");

        setSwitchValue(binding.cbNoWarnings, SETTING_NO_WARNINGS, true);
        setSwitchValue(binding.cbNoHttpLegacy, SETTING_NO_HTTP_LEGACY, false);
        setSwitchValue(binding.cbEnableLogcat, SETTING_ENABLE_LOGCAT, true);

        binding.btnCancel.setOnClickListener(v -> dismiss());

        binding.btnSave.setOnClickListener(v -> {
            if (isReleaseModeSelected() && !isValidReleaseKeystoreSelected()) {
                binding.tvReleaseKeystoreError.setVisibility(View.VISIBLE);
                return;
            }

            projectSettings.setValues(views);
            projectSettings.setValue(
                    BuildSettings.SETTING_BUILD_MODE,
                    isReleaseModeSelected()
                            ? BuildSettings.BUILD_MODE_RELEASE
                            : BuildSettings.BUILD_MODE_DEBUG);

            projectSettings.setValue(
                    BuildSettings.SETTING_DEBUG_KEYSTORE_ID,
                    selectedDebugKeystoreId);

            projectSettings.setValue(
                    BuildSettings.SETTING_RELEASE_KEYSTORE_ID,
                    selectedReleaseKeystoreId);

            dismiss();
        });
    }

    private void initializeSettingsTabs() {
        MaterialButtonToggleGroup tabs = binding.buildSettingsTabs;
        MaterialButton environmentTab = binding.tabEnvironmentMode;
        MaterialButton compilerTab = binding.tabCompilerFlags;

        environmentTab.setCheckable(true);
        compilerTab.setCheckable(true);

        tabs.check(environmentTab.getId());

        tabs.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                showSettingsTab(checkedId == compilerTab.getId());
            }
        });

        showSettingsTab(false);
    }

    private void showSettingsTab(boolean compilerTab) {
        int generation = ++tabTransitionGeneration;

        if (!settingsTabsInitialized) {
            setSectionVisibilityImmediately(binding.buildEnvironmentHeading, !compilerTab);
            setSectionVisibilityImmediately(binding.tilAndroidJar, !compilerTab);
            setSectionVisibilityImmediately(binding.tilClasspath, !compilerTab);
            setSectionVisibilityImmediately(binding.buildModeHeading, !compilerTab);
            setSectionVisibilityImmediately(binding.buildModeCard, !compilerTab);

            setSectionVisibilityImmediately(binding.buildCompilerHeading, compilerTab);
            setSectionVisibilityImmediately(binding.compilerEngineCard, compilerTab);
            setSectionVisibilityImmediately(binding.buildFlagsHeading, compilerTab);
            setSectionVisibilityImmediately(binding.buildFlagsCard, compilerTab);

            settingsTabsInitialized = true;
            return;
        }

        setSectionVisible(binding.buildEnvironmentHeading, !compilerTab, generation);
        setSectionVisible(binding.tilAndroidJar, !compilerTab, generation);
        setSectionVisible(binding.tilClasspath, !compilerTab, generation);
        setSectionVisible(binding.buildModeHeading, !compilerTab, generation);
        setSectionVisible(binding.buildModeCard, !compilerTab, generation);

        setSectionVisible(binding.buildCompilerHeading, compilerTab, generation);
        setSectionVisible(binding.compilerEngineCard, compilerTab, generation);
        setSectionVisible(binding.buildFlagsHeading, compilerTab, generation);
        setSectionVisible(binding.buildFlagsCard, compilerTab, generation);
    }

    private void setSectionVisibilityImmediately(View section, boolean visible) {
        if (section == null) return;

        section.animate().cancel();
        section.setAlpha(1f);
        section.setTranslationY(0f);
        section.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void setSectionVisible(View section, boolean visible, int generation) {
        if (section == null) return;

        section.animate().cancel();

        if (visible) {
            if (section.getVisibility() != View.VISIBLE) {
                section.setVisibility(View.VISIBLE);
                section.setAlpha(0f);
                section.setTranslationY(SketchwareUtil.dpToPx(8));
            }

            section.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(TAB_ANIMATION_DURATION)
                    .setInterpolator(new AccelerateDecelerateInterpolator())
                    .start();
        } else {
            if (section.getVisibility() != View.VISIBLE) return;

            section.animate()
                    .alpha(0f)
                    .translationY(-SketchwareUtil.dpToPx(4))
                    .setDuration(TAB_EXIT_DURATION)
                    .setInterpolator(new AccelerateDecelerateInterpolator())
                    .withEndAction(() -> {
                        if (generation != tabTransitionGeneration) return;

                        section.setVisibility(View.GONE);
                        section.setAlpha(1f);
                        section.setTranslationY(0f);
                    })
                    .start();
        }
    }

    private void initializeBuildModeSettings() {
        selectedDebugKeystoreId = projectSettings.getValue(
                BuildSettings.SETTING_DEBUG_KEYSTORE_ID,
                BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID);

        selectedReleaseKeystoreId = projectSettings.getValue(
                BuildSettings.SETTING_RELEASE_KEYSTORE_ID,
                "");

        if (selectedDebugKeystoreId == null || selectedDebugKeystoreId.isEmpty()) {
            selectedDebugKeystoreId = BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID;
        }

        if (selectedReleaseKeystoreId == null) {
            selectedReleaseKeystoreId = "";
        }

        if (!BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID.equals(selectedDebugKeystoreId)
                && findKeystore(selectedDebugKeystoreId) == null) {
            selectedDebugKeystoreId = BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID;
        }

        if (!selectedReleaseKeystoreId.isEmpty()
                && findKeystore(selectedReleaseKeystoreId) == null) {
            selectedReleaseKeystoreId = "";
        }

        binding.rgBuildMode.check(
                projectSettings.isReleaseBuildMode()
                        ? binding.rbBuildRelease.getId()
                        : binding.rbBuildDebug.getId());

        binding.rgBuildMode.setOnCheckedChangeListener((group, checkedId) -> {
            updateBuildModeVisibility();
            binding.tvReleaseKeystoreError.setVisibility(View.GONE);
        });

        binding.btnDebugKeystore.setOnClickListener(v -> showKeystoreChooser(false));
        binding.btnReleaseKeystore.setOnClickListener(v -> showKeystoreChooser(true));

        binding.btnManageKeystores.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), KeyStoreManagerActivity.class)));

        updateKeystoreButtonLabels();
        updateBuildModeVisibility();
    }

    private void updateBuildModeVisibility() {
        boolean release = isReleaseModeSelected();
        TransitionManager.beginDelayedTransition((ViewGroup) binding.preferenceContainer,
                new AutoTransition().setDuration(200));

        int debugVisibility = release ? View.GONE : View.VISIBLE;
        int releaseVisibility = release ? View.VISIBLE : View.GONE;

        binding.debugKeystoreLabel.setVisibility(debugVisibility);
        binding.debugKeystoreHint.setVisibility(debugVisibility);
        binding.btnDebugKeystore.setVisibility(debugVisibility);

        binding.releaseKeystoreLabel.setVisibility(releaseVisibility);
        binding.releaseKeystoreHint.setVisibility(releaseVisibility);
        binding.btnReleaseKeystore.setVisibility(releaseVisibility);
    }

    private void openKeystoreImport(boolean release) {
        pendingReleaseKeystoreImport = release;

        Intent intent = new Intent(requireContext(), KeyStoreManagerActivity.class);
        intent.putExtra(KeyStoreManagerActivity.EXTRA_RETURN_AFTER_IMPORT, true);

        startActivityForResult(intent, REQUEST_IMPORT_KEYSTORE);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode != REQUEST_IMPORT_KEYSTORE
                || resultCode != Activity.RESULT_OK
                || data == null) {
            return;
        }

        String importedId = data.getStringExtra(
                KeyStoreManagerActivity.EXTRA_IMPORTED_ENTRY_ID);

        if (importedId == null) return;

        keystoreEntries = keystoreRepository.getEntries();

        if (findKeystore(importedId) == null) return;

        if (pendingReleaseKeystoreImport) {
            selectedReleaseKeystoreId = importedId;
        } else {
            selectedDebugKeystoreId = importedId;
        }

        updateKeystoreButtonLabels();

        if (binding != null) {
            binding.tvReleaseKeystoreError.setVisibility(View.GONE);
        }
    }

    private boolean isReleaseModeSelected() {
        return binding.rbBuildRelease.isChecked();
    }

    private boolean isValidReleaseKeystoreSelected() {
        KeystoreRepository.Entry entry = findKeystore(selectedReleaseKeystoreId);
        return entry != null && entry.getFile().isFile() && entry.getFile().length() > 0L;
    }

    private KeystoreRepository.Entry findKeystore(String id) {
        if (id == null || id.isEmpty()) return null;

        for (KeystoreRepository.Entry entry : keystoreEntries) {
            if (id.equals(entry.getId())) {
                return entry;
            }
        }

        return null;
    }

    private void updateKeystoreButtonLabels() {
        if (BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID.equals(selectedDebugKeystoreId)) {
            binding.btnDebugKeystore.setText("Default debug key");
        } else {
            KeystoreRepository.Entry entry = findKeystore(selectedDebugKeystoreId);

            binding.btnDebugKeystore.setText(
                    entry == null ? "Default debug key" : entry.getName());
        }

        KeystoreRepository.Entry releaseEntry = findKeystore(selectedReleaseKeystoreId);

        binding.btnReleaseKeystore.setText(
                releaseEntry == null ? "Select a keystore" : releaseEntry.getName());
    }

    private void showKeystoreChooser(boolean release) {
        if (release && keystoreEntries.isEmpty()) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("No custom keystore available")
                    .setMessage("Import a JKS file or create a certificate from Key Stores before selecting a release key.")
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton("Import signing key",
                            (dialog, which) -> openKeystoreImport(true))
                    .show();
            return;
        }

        ArrayList<String> labels = new ArrayList<>();
        ArrayList<String> ids = new ArrayList<>();
        int selectedIndex = -1;

        if (!release) {
            labels.add("Default debug key");
            ids.add(BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID);

            if (BuildSettings.DEFAULT_DEBUG_KEYSTORE_ID.equals(selectedDebugKeystoreId)) {
                selectedIndex = 0;
            }
        }

        for (KeystoreRepository.Entry entry : keystoreEntries) {
            labels.add(entry.getName()
                    + (entry.isImported() ? " · Imported" : " · Sketchware Neo"));

            ids.add(entry.getId());

            String selectedId = release
                    ? selectedReleaseKeystoreId
                    : selectedDebugKeystoreId;

            if (entry.getId().equals(selectedId)) {
                selectedIndex = ids.size() - 1;
            }
        }

        int importIndex = labels.size();
        labels.add("Import signing key…");

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(release ? "Release signing key" : "Debug signing key")
                .setSingleChoiceItems(
                        labels.toArray(new String[0]),
                        selectedIndex,
                        (dialog, which) -> {
                            if (which == importIndex) {
                                dialog.dismiss();
                                openKeystoreImport(release);
                                return;
                            }

                            if (which < 0 || which >= ids.size()) return;

                            if (release) {
                                selectedReleaseKeystoreId = ids.get(which);
                            } else {
                                selectedDebugKeystoreId = ids.get(which);
                            }

                            updateKeystoreButtonLabels();
                            binding.tvReleaseKeystoreError.setVisibility(View.GONE);
                            dialog.dismiss();
                        })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        tabTransitionGeneration++;
        settingsTabsInitialized = false;

        if (binding != null) {
            View[] animatedSections = {
                    binding.buildEnvironmentHeading,
                    binding.tilAndroidJar,
                    binding.tilClasspath,
                    binding.buildModeHeading,
                    binding.buildModeCard,
                    binding.buildCompilerHeading,
                    binding.compilerEngineCard,
                    binding.buildFlagsHeading,
                    binding.buildFlagsCard
            };

            for (View section : animatedSections) {
                if (section != null) {
                    section.animate().cancel();
                }
            }
        }

        super.onDestroyView();
        binding = null;
    }

    private void initializeViews() {
        binding.tilAndroidJar.getEditText().setTag(SETTING_ANDROID_JAR_PATH);
        binding.tilClasspath.getEditText().setTag(SETTING_CLASSPATH);

        binding.rgDexer.setTag(SETTING_DEXER);
        binding.rgJavaVersion.setTag(SETTING_JAVA_VERSION);

        binding.cbNoWarnings.setTag(SETTING_NO_WARNINGS);
        binding.cbNoHttpLegacy.setTag(SETTING_NO_HTTP_LEGACY);
        binding.cbEnableLogcat.setTag(SETTING_ENABLE_LOGCAT);

        views[VIEW_ANDROIR_JAR_PATH] = binding.tilAndroidJar.getEditText();
        views[VIEW_CLASS_PATH] = binding.tilClasspath.getEditText();
        views[VIEW_DEXER] = binding.rgDexer;
        views[VIEW_ENABLE_LOGCAT] = binding.cbEnableLogcat;
        views[VIEW_JAVA_VERSION] = binding.rgJavaVersion;
        views[VIEW_NO_HTTP_LEGACY] = binding.cbNoHttpLegacy;
        views[VIEW_NO_WARNINGS] = binding.cbNoWarnings;
    }

    private void setRadioGroupOptions(
            RadioGroup radioGroup,
            String[] options,
            String key,
            String defaultValue) {

        radioGroup.removeAllViews();

        String value = projectSettings.getValue(key, defaultValue);

        for (String option : options) {
            RadioButton radioButton = new RadioButton(radioGroup.getContext());

            radioButton.setText(option);
            radioButton.setButtonDrawable(null);
            radioButton.setBackgroundResource(R.drawable.bg_segment);
            radioButton.setTextColor(ContextCompat.getColorStateList(radioGroup.getContext(), R.color.segment_text));
            radioButton.setGravity(Gravity.CENTER);
            radioButton.setMinWidth(SketchwareUtil.dpToPx(64));
            radioButton.setId(View.generateViewId());

            radioButton.setPadding(
                    SketchwareUtil.dpToPx(8),
                    SketchwareUtil.dpToPx(8),
                    SketchwareUtil.dpToPx(8),
                    SketchwareUtil.dpToPx(8));

            RadioGroup.LayoutParams params = new RadioGroup.LayoutParams(
                    RadioGroup.LayoutParams.WRAP_CONTENT,
                    RadioGroup.LayoutParams.WRAP_CONTENT);
            params.setMargins(0, SketchwareUtil.dpToPx(8), SketchwareUtil.dpToPx(8), 0);

            radioButton.setLayoutParams(params);

            if (value.equals(option)) {
                radioButton.setChecked(true);
            }

            radioButton.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!isChecked) return;

                if (key.equals(SETTING_JAVA_VERSION)) {
                    handleJavaVersionChange(option);
                } else if (key.equals(SETTING_DEXER)) {
                    String activeJava = projectSettings.getValue(
                            SETTING_JAVA_VERSION,
                            "1.8");

                    if (option.equals("Dx")
                            && (activeJava.equals(SETTING_JAVA_VERSION_11)
                            || activeJava.equals(SETTING_JAVA_VERSION_17))) {

                        SketchwareUtil.toast(
                                "Dx cannot be used with Java " + activeJava + ".");

                        radioButton.setChecked(false);

                        for (int i = 0; i < radioGroup.getChildCount(); i++) {
                            RadioButton rb = (RadioButton) radioGroup.getChildAt(i);

                            if (rb.getText().toString().equals("D8")) {
                                rb.setChecked(true);
                            }
                        }
                    }
                }
            });

            radioGroup.addView(radioButton);
        }
    }

    private void setSwitchValue(
            MaterialSwitch materialSwitch,
            String key,
            boolean defaultValue) {

        String value = projectSettings.getValue(
                key,
                defaultValue ? "true" : "false");

        materialSwitch.setChecked(value.equals("true"));

        materialSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked && key.equals(SETTING_NO_HTTP_LEGACY)) {
                SketchwareUtil.toast(
                        "Note that this option may cause issues if RequestNetwork component is used");
            }
        });
    }
}
