package mod.hey.studios.project.proguard;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;

import mod.agus.jcoderz.editor.manage.library.locallibrary.ManageLocalLibrary;
import mod.hey.studios.code.SrcCodeEditor;
import mod.hey.studios.project.stringfog.StringfogHandler;
import pro.sketchware.R;
import pro.sketchware.databinding.ManageProguardBinding;
import pro.sketchware.utility.SketchwareUtil;

public class ManageProguardActivity extends BaseAppCompatActivity {

    private ProguardHandler pg;
    private StringfogHandler stringfogHandler;
    private ManageProguardBinding binding;
    private String sc_id;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ManageProguardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        sc_id = getIntent().getStringExtra("sc_id");
        if (sc_id == null || sc_id.isEmpty()) {
            SketchwareUtil.toast("Project ID not found", Toast.LENGTH_SHORT);
            finish();
            return;
        }

        pg = new ProguardHandler(sc_id);
        stringfogHandler = new StringfogHandler(sc_id);

        _initToolbar();
        initializeSwitches();
        initializeClickListeners();
    }

    private void _initToolbar() {
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Code Protection");
        }
        binding.toolbar.setNavigationOnClickListener(view -> onBackPressed());
    }

    private void initializeSwitches() {
        binding.swPgEnabled.setChecked(pg.isShrinkingEnabled());
        binding.swPgDebug.setChecked(pg.isDebugFilesEnabled());
        binding.r8Enabled.setChecked(pg.isR8Enabled());
        binding.swKeepLineNumbers.setChecked(pg.isKeepLineNumbersEnabled());
        binding.switchStringFog.setChecked(stringfogHandler.isStringfogEnabled());
        updateStringFogStatus(stringfogHandler.isStringfogEnabled());
        binding.switchStringFog.setOnCheckedChangeListener((buttonView, isChecked) -> {
            stringfogHandler.setStringfogEnabled(isChecked);
            updateStringFogStatus(isChecked);
        });

        binding.swPgEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            pg.setProguardEnabled(isChecked);
            updateDependentControls();
        });
        binding.swPgDebug.setOnCheckedChangeListener((buttonView, isChecked) -> pg.setDebugEnabled(isChecked));
        binding.r8Enabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            pg.setR8Enabled(isChecked);
            updateDependentControls();
        });
        binding.swKeepLineNumbers.setOnCheckedChangeListener((buttonView, isChecked) -> pg.setKeepLineNumbersEnabled(isChecked));
        updateDependentControls();
    }

    private void updateStringFogStatus(boolean enabled) {
        binding.textStringFogStatus.setText(enabled
                ? "StringFog is enabled for the next build."
                : "StringFog is disabled.");
    }

    private void initializeClickListeners() {
        binding.rowPgEnabled.setOnClickListener(v -> binding.swPgEnabled.performClick());
        binding.rowPgDebug.setOnClickListener(v -> binding.swPgDebug.performClick());
        binding.rowR8Enabled.setOnClickListener(v -> binding.r8Enabled.performClick());
        binding.rowKeepLineNumbers.setOnClickListener(v -> binding.swKeepLineNumbers.performClick());

        binding.lnPgRules.setOnClickListener(v -> {
            Intent intent = new Intent(this, SrcCodeEditor.class);
            intent.putExtra("title", "proguard-rules.pro");
            intent.putExtra("content", pg.getCustomProguardRules());
            startActivity(intent);
        });

        binding.lnPgFm.setOnClickListener(v -> showFullModeDialog());

        binding.lnKeepRuleTemplate.setOnClickListener(v -> showKeepRuleTemplateDialog());

        binding.lnAnalyzeLibraries.setOnClickListener(v -> {
            Intent intent = new Intent(this, AnalyzeLibrariesActivity.class);
            intent.putExtra("sc_id", sc_id);
            startActivity(intent);
        });
    }


    private void updateDependentControls() {
        boolean shrinkingEnabled = pg.isShrinkingEnabled();
        boolean r8Enabled = shrinkingEnabled && pg.isR8Enabled();
        setControlState(binding.rowPgDebug, binding.swPgDebug, shrinkingEnabled);
        setControlState(binding.rowKeepLineNumbers, binding.swKeepLineNumbers, shrinkingEnabled);
        setControlState(binding.rowR8Enabled, binding.r8Enabled, shrinkingEnabled);
        setRowState(binding.lnPgFm, r8Enabled);
        setRowState(binding.lnAnalyzeLibraries, shrinkingEnabled);
    }

    private void setControlState(View row, View control, boolean enabled) {
        row.setEnabled(enabled);
        row.setClickable(enabled);
        row.setAlpha(enabled ? 1f : 0.45f);
        control.setEnabled(enabled);
        control.setAlpha(enabled ? 1f : 0.7f);
        row.setImportantForAccessibility(enabled
                ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                : View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void setRowState(View row, boolean enabled) {
        row.setEnabled(enabled);
        row.setClickable(enabled);
        row.setAlpha(enabled ? 1f : 0.45f);
        row.setImportantForAccessibility(enabled
                ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                : View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void showKeepRuleTemplateDialog() {
        String[] names = ProguardHandler.KEEP_RULE_TEMPLATES.keySet().toArray(new String[0]);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Add Keep-Rule Template")
                .setItems(names, (dialog, which) -> {
                    pg.appendKeepRuleTemplate(names[which]);

                    Intent intent = new Intent(this, SrcCodeEditor.class);
                    intent.putExtra("title", "proguard-rules.pro");
                    intent.putExtra("content", pg.getCustomProguardRules());
                    startActivity(intent);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showFullModeDialog() {
        ManageLocalLibrary mll = new ManageLocalLibrary(sc_id);

        if (mll.list.isEmpty()) {
            SketchwareUtil.toast("No local libraries found in this project.", Toast.LENGTH_SHORT);
            return;
        }

        String[] libraries = new String[mll.list.size()];
        boolean[] enabledLibraries = new boolean[mll.list.size()];

        for (int i = 0; i < mll.list.size(); i++) {
            HashMap<String, Object> current = mll.list.get(i);

            Object name = current.get("name");
            if (name instanceof String) {
                libraries[i] = (String) name;
                enabledLibraries[i] = pg.libIsProguardFMEnabled(libraries[i]);
            } else {
                libraries[i] = "(broken library configuration)";
                enabledLibraries[i] = false;
            }
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Select Local Libraries")
                .setMultiChoiceItems(
                        libraries,
                        enabledLibraries,
                        (dialog, which, isChecked) -> enabledLibraries[which] = isChecked)
                .setPositiveButton(
                        R.string.common_word_save,
                        (dialog, which) -> {
                            ArrayList<String> finalList = new ArrayList<>();
                            for (int i = 0; i < libraries.length; i++) {
                                if (enabledLibraries[i] && !libraries[i].equals("(broken library configuration)")) {
                                    finalList.add(libraries[i]);
                                }
                            }
                            pg.setProguardFMLibs(finalList);
                        })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }
}
