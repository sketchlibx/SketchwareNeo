package com.besome.sketch.tools;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Pair;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.PopupMenu;

import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.beans.EventBean;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ViewBean;
import com.besome.sketch.design.DesignActivity;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import a.a.a.jC;
import a.a.a.yq;
import mod.hey.studios.project.ProjectSettings;
import mod.sketchlibx.sync.SourceMapRegistry;
import a.a.a.wq;
import mod.hey.studios.util.CompileLogHelper;
import mod.hey.studios.util.Helper;
import mod.jbk.diagnostic.CompileErrorSaver;
import mod.jbk.util.AddMarginOnApplyWindowInsetsListener;
import neo.sketchware.ai.ErrorFixCallback;
import neo.sketchware.ai.ErrorFixResult;
import neo.sketchware.ai.ErrorFixTask;
import pro.sketchware.databinding.CompileLogBinding;
import pro.sketchware.menu.ExtraMenuBean;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;
import pro.sketchware.R;
import android.widget.ScrollView;
import java.io.File;
import java.nio.file.Path;

public class CompileLogActivity extends BaseAppCompatActivity {

    private static final String PREFERENCE_WRAPPED_TEXT = "wrapped_text";
    private static final String PREFERENCE_USE_MONOSPACED_FONT = "use_monospaced_font";
    private static final String PREFERENCE_FONT_SIZE = "font_size";
    private CompileErrorSaver compileErrorSaver;
    private String scId;
    private SharedPreferences logViewerPreferences;

    private CompileLogBinding binding;
    private String currentErrorText;
    private androidx.appcompat.app.AlertDialog autoFixDialog;
    private LinearLayout autoFixBody;
    private LinearLayout autoFixActions;
    private ScrollView autoFixScroll;
    private boolean analysisInFlight;
    private boolean listMode;
    private CompileErrorAdapter errorAdapter;
    private static final int BUTTON_FILLED = 0;
    private static final int BUTTON_TONAL = 1;
    private static final int BUTTON_TEXT = 2;

    @SuppressLint("SetTextI18n")
    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = CompileLogBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.optionsLayout,
                new AddMarginOnApplyWindowInsetsListener(WindowInsetsCompat.Type.navigationBars(), WindowInsetsCompat.CONSUMED));

        logViewerPreferences = getPreferences(Context.MODE_PRIVATE);

        binding.topAppBar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));

        if (getIntent().getBooleanExtra("showingLastError", false)) {
            binding.topAppBar.setTitle("Last compile log");
        } else {
            binding.topAppBar.setTitle("Compile log");
        }

        String sc_id = getIntent().getStringExtra("sc_id");
        if (sc_id == null) {
            finish();
            return;
        }
        this.scId = sc_id;

        compileErrorSaver = new CompileErrorSaver(sc_id);

        if (compileErrorSaver.logFileExists()) {
            binding.clearButton.setOnClickListener(v -> {
                if (compileErrorSaver.logFileExists()) {
                    compileErrorSaver.deleteSavedLogs();
                    getIntent().removeExtra("error");
                    SketchwareUtil.toast("Compile logs have been cleared.");
                } else {
                    SketchwareUtil.toast("No compile logs found.");
                }

                setErrorText();
            });
        }

        final String wrapTextLabel = "Wrap text";
        final String monospacedFontLabel = "Monospaced font";
        final String fontSizeLabel = "Font size";

        PopupMenu options = new PopupMenu(this, binding.formatButton);
        options.getMenu().add(wrapTextLabel).setCheckable(true).setChecked(getWrappedTextPreference());
        options.getMenu().add(monospacedFontLabel).setCheckable(true).setChecked(getMonospacedFontPreference());
        options.getMenu().add(fontSizeLabel);

        options.setOnMenuItemClickListener(menuItem -> {
            switch (menuItem.getTitle().toString()) {
                case wrapTextLabel -> {
                    menuItem.setChecked(!menuItem.isChecked());
                    toggleWrapText(menuItem.isChecked());
                }
                case monospacedFontLabel -> {
                    menuItem.setChecked(!menuItem.isChecked());
                    toggleMonospacedText(menuItem.isChecked());
                }
                case fontSizeLabel -> changeFontSizeDialog();
                default -> {
                    return false;
                }
            }

            return true;
        });

        binding.formatButton.setOnClickListener(v -> options.show());

        binding.analyzeAiButton.setOnClickListener(v -> analyzeErrorWithAi());
        binding.copyLogButton.setOnClickListener(v -> copyLogToClipboard());

        errorAdapter = new CompileErrorAdapter(this::openErrorEntry);
        binding.errorList.setLayoutManager(new LinearLayoutManager(this));
        binding.errorList.setAdapter(errorAdapter);
        binding.modeToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) showListMode(checkedId == R.id.modeListButton);
        });

        applyLogViewerPreferences();

        setErrorText();
    }

    @Override
    public void onDestroy() {
        if (autoFixDialog != null) autoFixDialog.dismiss();
        super.onDestroy();
    }

    private void showListMode(boolean list) {
        listMode = list;
        binding.errorList.setVisibility(list ? View.VISIBLE : View.GONE);
        binding.errVScroll.setVisibility(list ? View.GONE : View.VISIBLE);
        binding.formatButton.setVisibility(list ? View.GONE : View.VISIBLE);
    }

    private File projectDataRoot() {
        return new File(wq.b(scId));
    }

    private File findProjectSource(CompileErrorParser.Entry entry) {
        if (entry.filePath.isEmpty()) return null;
        String normalized = entry.filePath.replace('\\', '/');
        File direct = new File(entry.filePath);
        File root = projectDataRoot();
        try {
            String rootPath = root.getCanonicalPath() + File.separator;
            if (direct.isFile() && direct.getCanonicalPath().startsWith(rootPath)) return direct;
        } catch (Exception ignored) {
        }
        String relative = null;
        for (String marker : new String[]{"/app/src/main/java/", "/app/src/main/res/", "/files/java/", "/custom_java/", "/files/resource/"}) {
            int index = normalized.indexOf(marker);
            if (index >= 0) {
                relative = normalized.substring(index + marker.length());
                break;
            }
        }
        List<File> candidates = new ArrayList<>();
        if (relative != null) {
            candidates.add(new File(root, "files/java/" + relative));
            candidates.add(new File(root, "custom_java/" + relative));
            candidates.add(new File(root, "files/resource/" + relative));
        }
        for (File candidate : candidates) {
            if (candidate.isFile() && (!candidate.getPath().contains("/custom_java/") || isCustomJavaEnabled())) return candidate;
        }
        if (entry.isJava()) {
            File found = findByName(new File(root, "files/java"), entry.fileName, 0);
            if (found == null && isCustomJavaEnabled()) found = findByName(new File(root, "custom_java"), entry.fileName, 0);
            return found;
        }
        return null;
    }

    private boolean isCustomJavaEnabled() {
        return "true".equals(new ProjectSettings(scId).getValue(ProjectSettings.SETTING_ENABLE_CUSTOM_JAVA, "false"));
    }

    private File findByName(File dir, String name, int depth) {
        File[] children = dir.listFiles();
        if (children == null || depth > 8) return null;
        for (File child : children) {
            if (child.isFile() && child.getName().equals(name)) return child;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                File found = findByName(child, name, depth + 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    private ProjectFileBean findLayoutOwner(String xmlName) {
        ArrayList<ProjectFileBean> files = jC.b(scId).b();
        if (files == null) return null;
        for (ProjectFileBean bean : files) {
            if (bean != null && (xmlName.equals(bean.getXmlName()) || (xmlName + ".xml").equals(bean.getXmlName()))) return bean;
        }
        return null;
    }

    private void openErrorEntry(CompileErrorParser.Entry entry) {
        if (!entry.hasLocation()) return;
        File source = findProjectSource(entry);
        if (source != null) {
            openInCodeEditor(source, entry);
            return;
        }
        String normalized = entry.filePath.replace('\\', '/');
        if (entry.isXml() && normalized.contains("/res/layout")) {
            ProjectFileBean owner = findLayoutOwner(entry.fileName.substring(0, entry.fileName.length() - 4));
            if (owner != null) {
                openLayoutEditor(owner, entry);
                return;
            }
        }
        if (entry.isJava()) {
            String javaName = entry.fileName.substring(0, entry.fileName.length() - 5);
            ProjectFileBean activity = jC.b(scId).a(javaName);
            if (activity != null) {
                openLogicForJavaError(activity, javaName, entry);
                return;
            }
            File generated = new File(entry.filePath);
            if (generated.isFile()) {
                openInCodeEditor(generated, entry);
                return;
            }
        }
        SketchwareUtil.toastError("This file is not part of the editable project: " + entry.fileName);
    }

    private void openInCodeEditor(File file, CompileErrorParser.Entry entry) {
        Intent intent = new Intent(this, mod.hey.studios.code.SrcCodeEditor.class);
        intent.putExtra("title", file.getName());
        intent.putExtra("content", file.getAbsolutePath());
        intent.putExtra("sc_id", scId);
        intent.putExtra(entry.isXml() ? "xml" : "java", "");
        intent.putExtra("go_to_line", entry.line);
        intent.putExtra("go_to_message", entry.message);
        startActivity(intent);
    }

    private void openLayoutEditor(ProjectFileBean owner, CompileErrorParser.Entry entry) {
        new Thread(() -> {
            try {
                String content = neo.sketchware.ai.AiProjectApplier.readActivityLayout(scId, owner.fileName);
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    Intent intent = new Intent(this, pro.sketchware.activities.editor.view.ViewCodeEditorActivity.class);
                    intent.putExtra("sc_id", scId);
                    intent.putExtra("title", owner.getXmlName());
                    intent.putExtra("content", content);
                    intent.putExtra("go_to_line", entry.line);
                    startActivity(intent);
                });
            } catch (Exception e) {
                runOnUiThread(() -> SketchwareUtil.toastError("Could not open the layout: " + e.getMessage()));
            }
        }, "neo-open-layout-error").start();
    }

    private void openLogicEditor(ProjectFileBean activity, String targetId, String eventId, String blockId) {
        Intent intent = new Intent(this, com.besome.sketch.editor.LogicEditorActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("sc_id", scId);
        intent.putExtra("id", targetId);
        intent.putExtra("event", eventId);
        intent.putExtra("project_file", activity);
        intent.putExtra("event_text", eventId);
        if (blockId != null) intent.putExtra("highlight_block_id", blockId);
        startActivity(intent);
    }

    private static String stripWhitespace(String value) {
        return value == null ? "" : value.replaceAll("\\s+", "");
    }

    private void openLogicForJavaError(ProjectFileBean activity, String javaName, CompileErrorParser.Entry entry) {
        File generated = new File(entry.filePath);
        if (isCustomJavaEnabled() && findProjectSource(entry) != null) {
            openInCodeEditor(findProjectSource(entry), entry);
            return;
        }
        String errorLine = entry.errorLine;
        int snippetIndex = entry.line - entry.snippetFirstLine;
        if (snippetIndex >= 0 && snippetIndex < entry.snippet.size()) errorLine = entry.snippet.get(snippetIndex);
        final String needle = stripWhitespace(errorLine);
        new Thread(() -> {
            String targetId = null;
            String eventId = null;
            String blockId = null;
            try {
                new yq(getApplicationContext(), scId).getFileSrc(javaName + ".java", jC.b(scId), jC.a(scId), jC.c(scId));
                java.util.Map<String, java.util.List<SourceMapRegistry.BlockRecord>> events = null;
                java.util.Map<String, java.util.Map<String, java.util.List<SourceMapRegistry.BlockRecord>>> files = SourceMapRegistry.registry.get(scId);
                if (files != null) events = files.get(javaName);
                int bestLength = Integer.MAX_VALUE;
                if (events != null && needle.length() >= 4) {
                    for (java.util.Map.Entry<String, java.util.List<SourceMapRegistry.BlockRecord>> event : events.entrySet()) {
                        for (SourceMapRegistry.BlockRecord record : event.getValue()) {
                            String code = stripWhitespace(record.generatedCode);
                            if (code.contains(needle) && code.length() < bestLength) {
                                bestLength = code.length();
                                int split = event.getKey().lastIndexOf('_');
                                if (split > 0) {
                                    targetId = event.getKey().substring(0, split);
                                    eventId = event.getKey().substring(split + 1);
                                    blockId = record.blockId;
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            final String finalTarget = targetId;
            final String finalEvent = eventId;
            final String finalBlock = blockId;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (finalTarget != null) {
                    openLogicEditor(activity, finalTarget, finalEvent, finalBlock);
                    return;
                }
                if (generated.isFile()) {
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(entry.fileName)
                            .setMessage("The block that produced this line could not be found, because the project changed since the build or the line is not from a block. You can open the generated code read-only.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("View generated code", (d, w) -> openInCodeEditor(generated, entry))
                            .show();
                } else {
                    SketchwareUtil.toastError("Could not find the block for this error. Rebuild and try again.");
                }
            });
        }, "neo-error-to-block").start();
    }

    private void setErrorText() {
        String error = getIntent().getStringExtra("error");
        if (error == null) error = compileErrorSaver.getLogsFromFile();
        currentErrorText = error;
        if (error == null) {
            binding.noContentLayout.setVisibility(View.VISIBLE);
            binding.optionsLayout.setVisibility(View.GONE);
            binding.modeToggle.setVisibility(View.GONE);
            binding.errorSummary.setVisibility(View.GONE);
            binding.errorList.setVisibility(View.GONE);
            binding.errVScroll.setVisibility(View.GONE);
            return;
        }

        binding.optionsLayout.setVisibility(View.VISIBLE);
        binding.noContentLayout.setVisibility(View.GONE);

        binding.tvCompileLog.setText(CompileLogHelper.getColoredLogs(this, error));
        binding.tvCompileLog.setTextIsSelectable(true);

        List<CompileErrorParser.Entry> entries = CompileErrorParser.parse(error);
        int errors = 0;
        int warnings = 0;
        for (CompileErrorParser.Entry entry : entries) {
            if (entry.warning) warnings++;
            else errors++;
            CompileErrorParser.loadSnippet(entry, findProjectSource(entry) != null ? findProjectSource(entry) : new File(entry.filePath), 2);
        }
        boolean hasEntries = !entries.isEmpty();
        errorAdapter.setItems(entries);
        binding.modeToggle.setVisibility(hasEntries ? View.VISIBLE : View.GONE);
        binding.errorSummary.setVisibility(hasEntries ? View.VISIBLE : View.GONE);
        binding.errorSummary.setText(errors + (errors == 1 ? " error" : " errors") + (warnings > 0 ? " · " + warnings + (warnings == 1 ? " warning" : " warnings") : ""));
        if (hasEntries) {
            binding.modeToggle.check(R.id.modeListButton);
            showListMode(true);
        } else {
            showListMode(false);
        }
    }

    private void copyLogToClipboard() {
        if (currentErrorText == null) {
            SketchwareUtil.toast("No log to copy.");
            return;
        }
        Helper.copyToClipboard(currentErrorText);
        SketchwareUtil.toast("Log copied to clipboard.");
    }

    private void analyzeErrorWithAi() {
        if (currentErrorText == null) {
            SketchwareUtil.toast("No error to analyze.");
            return;
        }
        if (autoFixDialog != null && autoFixDialog.isShowing()) return;
        buildAutoFixDialog();
        autoFixDialog.show();
        ErrorFixResult cached = ErrorFixTask.getCachedAnalysis(scId, currentErrorText);
        if (cached != null) {
            showAutoFixResult(cached, true);
        } else {
            runAutoFixAnalysis(false);
        }
    }

    private void runAutoFixAnalysis(boolean forceRefresh) {
        if (analysisInFlight) return;
        analysisInFlight = true;
        showAutoFixLoading();
        final String analyzedLog = currentErrorText;
        ErrorFixTask.analyze(this, scId, analyzedLog, forceRefresh, new ErrorFixCallback() {
            @Override
            public void onResult(ErrorFixResult result) {
                runOnUiThread(() -> {
                    analysisInFlight = false;
                    if (isFinishing() || autoFixDialog == null || !autoFixDialog.isShowing()) return;
                    showAutoFixResult(result, false);
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    analysisInFlight = false;
                    if (isFinishing() || autoFixDialog == null || !autoFixDialog.isShowing()) return;
                    showAutoFixError(message);
                });
            }
        });
    }

    private void buildAutoFixDialog() {
        float density = getResources().getDisplayMetrics().density;
        int pad = (int) (24 * density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("AI analysis");
        title.setTextAppearance(R.style.TextAppearance_Material3_HeadlineSmall);
        title.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurface));
        title.setPadding(pad, pad, pad, (int) (8 * density));
        root.addView(title);

        autoFixScroll = new ScrollView(this);
        autoFixBody = new LinearLayout(this);
        autoFixBody.setOrientation(LinearLayout.VERTICAL);
        autoFixBody.setPadding(pad, 0, pad, 0);
        autoFixScroll.addView(autoFixBody);
        root.addView(autoFixScroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        autoFixActions = new LinearLayout(this);
        autoFixActions.setOrientation(LinearLayout.HORIZONTAL);
        autoFixActions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        autoFixActions.setPadding(pad, (int) (16 * density), pad, pad);
        root.addView(autoFixActions);

        autoFixDialog = new MaterialAlertDialogBuilder(this).setView(root).setCancelable(false).create();
        autoFixDialog.setOnDismissListener(d -> {
            autoFixDialog = null;
            autoFixBody = null;
            autoFixActions = null;
            autoFixScroll = null;
        });
    }

    private TextView autoFixText(CharSequence text, int appearance, int colorAttr) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextAppearance(appearance);
        view.setTextColor(ThemeUtils.getColor(this, colorAttr));
        view.setTextIsSelectable(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = (int) (8 * getResources().getDisplayMetrics().density);
        view.setLayoutParams(params);
        return view;
    }

    private void addAutoFixChatMessage(String sender, CharSequence message, boolean userMessage, boolean code) {
        if (autoFixBody == null) return;
        float density = getResources().getDisplayMetrics().density;
        com.google.android.material.card.MaterialCardView card = new com.google.android.material.card.MaterialCardView(this);
        card.setRadius(20 * density);
        card.setCardElevation(0f);
        card.setStrokeWidth(0);
        int background = ThemeUtils.getColor(this, userMessage ? R.attr.colorSecondaryContainer : R.attr.colorSurfaceContainerHigh);
        card.setCardBackgroundColor(background);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                userMessage ? (int) (getResources().getDisplayMetrics().widthPixels * 0.86f) : -1, -2);
        cardParams.gravity = userMessage ? Gravity.END : Gravity.START;
        cardParams.bottomMargin = (int) (12 * density);
        card.setLayoutParams(cardParams);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding((int) (16 * density), (int) (12 * density), (int) (16 * density), (int) (14 * density));
        TextView name = new TextView(this);
        name.setText(sender);
        name.setTextAppearance(R.style.TextAppearance_Material3_LabelLarge);
        name.setTextColor(ThemeUtils.getColor(this, userMessage ? R.attr.colorOnSecondaryContainer : R.attr.colorPrimary));
        content.addView(name);
        TextView body = new TextView(this);
        body.setText(message);
        body.setTextAppearance(R.style.TextAppearance_Material3_BodyMedium);
        body.setTextColor(ThemeUtils.getColor(this, userMessage ? R.attr.colorOnSecondaryContainer : R.attr.colorOnSurface));
        body.setTextIsSelectable(true);
        if (code) {
            body.setTypeface(Typeface.MONOSPACE);
            body.setTextSize(12);
        }
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(-1, -2);
        bodyParams.topMargin = (int) (6 * density);
        content.addView(body, bodyParams);
        card.addView(content);
        autoFixBody.addView(card);
    }

    private MaterialButton autoFixButton(String label, int styleKind, View.OnClickListener listener) {
        int layout = styleKind == BUTTON_FILLED ? R.layout.button_autofix_filled
                : styleKind == BUTTON_TONAL ? R.layout.button_autofix_tonal : R.layout.button_autofix_text;
        MaterialButton button = (MaterialButton) getLayoutInflater().inflate(layout, autoFixActions, false);
        button.setText(label);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMarginStart((int) (8 * getResources().getDisplayMetrics().density));
        button.setLayoutParams(params);
        return button;
    }

    private void closeAutoFixDialog() {
        if (autoFixDialog != null) autoFixDialog.dismiss();
    }

    private void showAutoFixLoading() {
        if (autoFixBody == null) return;
        autoFixBody.removeAllViews();
        autoFixActions.removeAllViews();
        addAutoFixChatMessage("Sketchware AI", "I’m reading the compiler output and checking it against the current project files.", false, false);
        com.google.android.material.progressindicator.LinearProgressIndicator progress =
                new com.google.android.material.progressindicator.LinearProgressIndicator(this);
        progress.setIndeterminate(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = (int) (8 * getResources().getDisplayMetrics().density);
        params.bottomMargin = params.topMargin;
        autoFixBody.addView(progress, params);
        autoFixBody.addView(autoFixText("Analysis can take a moment. No project files are changed until you review and approve a proposed fix.",
                R.style.TextAppearance_Material3_BodySmall, R.attr.colorOnSurfaceVariant));
        autoFixActions.addView(autoFixButton("Close", BUTTON_TEXT, v -> closeAutoFixDialog()));
    }

    private void showAutoFixError(String message) {
        if (autoFixBody == null) return;
        autoFixBody.removeAllViews();
        autoFixActions.removeAllViews();
        addAutoFixChatMessage("Sketchware AI", TextUtils.isEmpty(message) ? "I couldn’t analyze this error. Check the AI configuration and network, then retry." : message,
                false, false);
        autoFixActions.addView(autoFixButton("Close", BUTTON_TEXT, v -> closeAutoFixDialog()));
        autoFixActions.addView(autoFixButton("Try again", BUTTON_TONAL, v -> runAutoFixAnalysis(true)));
    }

    private void showAutoFixResult(ErrorFixResult result, boolean fromCache) {
        if (autoFixBody == null || result == null) return;
        autoFixBody.removeAllViews();
        autoFixActions.removeAllViews();
        int body = R.style.TextAppearance_Material3_BodyMedium;
        int labelStyle = R.style.TextAppearance_Material3_TitleMedium;
        String answer = TextUtils.isEmpty(result.summary) ? "Analysis complete." : result.summary;
        if (!TextUtils.isEmpty(result.explanation)) answer += "\n\n" + result.explanation;
        addAutoFixChatMessage("Sketchware AI", answer, false, false);

        if (!TextUtils.isEmpty(result.createVariableName)) {
            String typeName = result.createVariableType == ExtraMenuBean.VARIABLE_TYPE_NUMBER ? "Number"
                    : result.createVariableType == ExtraMenuBean.VARIABLE_TYPE_FLOAT ? "Float"
                    : result.createVariableType == ExtraMenuBean.VARIABLE_TYPE_BOOLEAN ? "Boolean"
                    : result.createVariableType == ExtraMenuBean.VARIABLE_TYPE_STRING ? "String" : "Map";
            autoFixBody.addView(autoFixText("Proposed fix: create a " + typeName + " variable named '" + result.createVariableName
                    + "' for " + result.createVariableJavaName + ". This updates Sketchware's variable registry; generated Java is regenerated on the next build.",
                    body, R.attr.colorOnSurface));
        }
        if (result.needsManualEvent && !TextUtils.isEmpty(result.manualEventHint)) {
            autoFixBody.addView(autoFixText("This needs a new event to be created manually:\n" + result.manualEventHint, body, R.attr.colorOnSurface));
        }
        boolean hasPatches = TextUtils.isEmpty(result.createVariableName) && result.patches != null && !result.patches.isEmpty();
        if (hasPatches && !result.patchable) {
            autoFixBody.addView(autoFixText("Some proposed edits could not be matched safely against the current files, so applying is disabled. "
                    + "You can still read the suggestions, or analyze again.", body, R.attr.colorError));
        }
        if (fromCache) {
            autoFixBody.addView(autoFixText("Showing the saved analysis for this exact error. No new AI request was made.", 
                    R.style.TextAppearance_Material3_BodySmall, R.attr.colorOnSurfaceVariant));
        }

        final LinearLayout review = new LinearLayout(this);
        review.setOrientation(LinearLayout.VERTICAL);
        review.setVisibility(View.GONE);
        if (hasPatches) {
            populateReview(review, result);
            autoFixBody.addView(review);
        }

        autoFixActions.addView(autoFixButton("Close", BUTTON_TEXT, v -> closeAutoFixDialog()));
        autoFixActions.addView(autoFixButton("Analyze again", BUTTON_TEXT, v -> runAutoFixAnalysis(true)));

        if (!TextUtils.isEmpty(result.createVariableName)) {
            autoFixActions.addView(autoFixButton("Create variable", BUTTON_FILLED,
                    v -> createMissingVariableAndRebuild(result)));
        } else if (!TextUtils.isEmpty(result.createActivityEventName)) {
            autoFixActions.addView(autoFixButton("Create \"" + result.createActivityEventName + "\" event",
                    BUTTON_FILLED,
                    v -> createActivityEvent(result.filePath, result.createActivityEventName)));
        } else if (!TextUtils.isEmpty(result.createViewEventTargetId) && !TextUtils.isEmpty(result.createViewEventName)) {
            autoFixActions.addView(autoFixButton("Create \"" + result.createViewEventName + "\" event",
                    BUTTON_FILLED,
                    v -> createViewEvent(result.filePath, result.createViewEventTargetId, result.createViewEventName)));
        } else if (hasPatches) {
            final MaterialButton apply = autoFixButton(result.patchable ? "Review & apply" : "Review changes",
                    result.patchable ? BUTTON_FILLED : BUTTON_TONAL, null);
            apply.setOnClickListener(v -> {
                if (review.getVisibility() != View.VISIBLE) {
                    review.setVisibility(View.VISIBLE);
                    autoFixScroll.post(() -> autoFixScroll.smoothScrollTo(0, review.getTop()));
                    apply.setText(result.patchable ? "Confirm & apply" : "Hide changes");
                    return;
                }
                if (!result.patchable) {
                    review.setVisibility(View.GONE);
                    apply.setText("Review changes");
                    return;
                }
                applyAutoFix(result, apply);
            });
            autoFixActions.addView(apply);
        }
    }

    private void populateReview(LinearLayout root, ErrorFixResult result) {
        float density = getResources().getDisplayMetrics().density;
        int dp8 = (int) (8 * density);
        int dp12 = (int) (12 * density);
        int onSurface = ThemeUtils.getColor(this, R.attr.colorOnSurface);
        int onSurfaceVariant = ThemeUtils.getColor(this, R.attr.colorOnSurfaceVariant);
        int errorContainer = ThemeUtils.getColor(this, R.attr.colorErrorContainer);
        int primaryContainer = ThemeUtils.getColor(this, R.attr.colorPrimaryContainer);
        int surface = ThemeUtils.getColor(this, R.attr.colorSurfaceContainerHighest);

        TextView heading = new TextView(this);
        heading.setText(result.patches.size() == 1 ? "1 change to review" : result.patches.size() + " changes to review");
        heading.setTextAppearance(R.style.TextAppearance_Material3_TitleMedium);
        heading.setTextColor(onSurface);
        heading.setPadding(0, dp12, 0, dp8);
        root.addView(heading);

        int index = 1;
        for (ErrorFixResult.Patch patch : result.patches) {
            boolean isAddition = patch.originalSnippet == null || patch.originalSnippet.isEmpty();
            boolean isRemoval = patch.fixedSnippet == null || patch.fixedSnippet.isEmpty();
            String kind = isAddition ? "Addition" : isRemoval ? "Removal" : "Edit";
            TextView label = new TextView(this);
            label.setText("Change " + index + " · " + kind + "\n" + relativeProjectPath(result.projectRootPath, patch.filePath));
            label.setTextAppearance(R.style.TextAppearance_Material3_LabelLarge);
            label.setTextColor(onSurfaceVariant);
            label.setPadding(0, dp8, 0, dp8 / 2);
            root.addView(label);
            if (!isAddition) root.addView(buildCodeBlock(this, "Before", patch.originalSnippet, errorContainer, onSurface, surface, dp8));
            if (!isRemoval) {
                View after = buildCodeBlock(this, isAddition ? "New code" : "After", patch.fixedSnippet, primaryContainer, onSurface, surface, dp8);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                params.topMargin = isAddition ? 0 : dp8 / 2;
                after.setLayoutParams(params);
                root.addView(after);
            }
            index++;
        }
    }

    private void applyAutoFix(ErrorFixResult result, MaterialButton apply) {
        apply.setEnabled(false);
        apply.setText("Applying…");
        new Thread(() -> {
            boolean applied = ErrorFixTask.applyFix(result);
            String problem = applied ? ErrorFixTask.verifyApplied(result) : "The source files may have changed since analysis, or a proposed path or snippet failed validation. No partial set of edits was kept.";
            runOnUiThread(() -> {
                if (isFinishing() || autoFixBody == null) return;
                if (applied && problem == null) {
                    Set<String> modified = new LinkedHashSet<>();
                    for (ErrorFixResult.Patch patch : result.patches) modified.add(relativeProjectPath(result.projectRootPath, patch.filePath));
                    showAutoFixApplied(modified);
                } else {
                    apply.setEnabled(true);
                    apply.setText("Confirm & apply");
                    autoFixBody.addView(autoFixText(applied ? "Saved, but verification failed: " + problem
                                    : problem + " Analyze the latest build log again.",
                            R.style.TextAppearance_Material3_BodyMedium, R.attr.colorError));
                }
            });
        }, "neo-autofix-apply").start();
    }

    private void showAutoFixApplied(Set<String> modified) {
        autoFixBody.removeAllViews();
        autoFixActions.removeAllViews();
        autoFixBody.addView(autoFixText("Fix applied", R.style.TextAppearance_Material3_TitleMedium, R.attr.colorOnSurface));
        autoFixBody.addView(autoFixText("Saved and verified on disk: " + TextUtils.join(", ", modified)
                        + ".\n\nThe project has not been compiled yet, so the error is not confirmed as resolved. Rebuild to check; if the build still fails, its new log will appear here.",
                R.style.TextAppearance_Material3_BodyMedium, R.attr.colorOnSurfaceVariant));
        autoFixActions.addView(autoFixButton("Close", BUTTON_TEXT, v -> closeAutoFixDialog()));
        autoFixActions.addView(autoFixButton("Rebuild to verify", BUTTON_FILLED, v -> {
            Intent buildIntent = new Intent(CompileLogActivity.this, DesignActivity.class);
            buildIntent.putExtra("sc_id", scId);
            buildIntent.putExtra("auto_build", true);
            buildIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(buildIntent);
        }));
    }

    private void createMissingVariableAndRebuild(ErrorFixResult result) {
        if (result == null || TextUtils.isEmpty(scId) || !scId.equals(result.projectId) || TextUtils.isEmpty(result.createVariableJavaName)
                || TextUtils.isEmpty(result.createVariableName) || result.createVariableType < 0) {
            SketchwareUtil.toastError("The proposed variable fix is incomplete. Analyze the latest build log again.");
            return;
        }
        String javaName = result.createVariableJavaName;
        String variableName = result.createVariableName;
        if (jC.b(scId).a(javaName) == null) {
            SketchwareUtil.toastError("The target Activity no longer exists. Refresh the project and analyze again.");
            return;
        }
        ArrayList<Pair<Integer, String>> variables = jC.a(scId).k(javaName);
        if (variables != null) {
            for (Pair<Integer, String> variable : variables) {
                if (variable != null && variableName.equals(variable.second)) {
                    SketchwareUtil.toastError("Variable '" + variableName + "' already exists. Rebuild the project to refresh generated source.");
                    return;
                }
            }
        }
        for (int extraType : new int[]{ExtraMenuBean.VARIABLE_TYPE_FLOAT, ExtraMenuBean.VARIABLE_TYPE_INT_NUM}) {
            List<String> extraVariables = jC.a(scId).e(javaName, extraType);
            if (extraVariables != null && extraVariables.contains(variableName)) {
                SketchwareUtil.toastError("Variable '" + variableName + "' already exists. Rebuild the project to refresh generated source.");
                return;
            }
        }
        try {
            jC.a(scId).c(javaName, result.createVariableType, variableName);
            jC.a(scId).k();
            SketchwareUtil.toast("Created '" + variableName + "' in " + javaName + ". Starting a fresh build…");
            Intent buildIntent = new Intent(this, DesignActivity.class);
            buildIntent.putExtra("sc_id", scId);
            buildIntent.putExtra("auto_build", true);
            buildIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(buildIntent);
        } catch (Exception error) {
            SketchwareUtil.toastError("Could not create the variable: "
                    + (error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage()));
        }
    }

    private void createActivityEvent(String filePath, String eventName) {
        if (filePath == null) {
            SketchwareUtil.toastError("Couldn't tell which file this event belongs to.");
            return;
        }

        String javaName = ErrorFixTask.javaNameFromFilePath(filePath);

        ArrayList<EventBean> existingEvents = jC.a(scId).g(javaName);
        if (existingEvents != null) {
            for (EventBean existing : existingEvents) {
                if (existing.eventType == EventBean.EVENT_TYPE_ACTIVITY
                        && eventName.equals(existing.eventName)) {
                    SketchwareUtil.toast("\"" + eventName + "\" already exists for " + javaName + ".");
                    return;
                }
            }
        }

        EventBean eventBean = new EventBean(
                EventBean.EVENT_TYPE_ACTIVITY, 0, eventName, eventName);
        jC.a(scId).a(javaName, eventBean);
        jC.a(scId).k();

        SketchwareUtil.toast("\"" + eventName + "\" created for " + javaName + ". Open Logic Editor and use \"Generate with AI\" to add the logic.");
    }

    private void createViewEvent(String filePath, String targetId, String eventName) {
        if (filePath == null) {
            SketchwareUtil.toastError("Couldn't tell which file this event belongs to.");
            return;
        }

        String javaName = ErrorFixTask.javaNameFromFilePath(filePath);

        ProjectFileBean projectFile = jC.b(scId).a(javaName);
        if (projectFile == null) {
            SketchwareUtil.toastError("Couldn't find the layout for " + javaName + ".");
            return;
        }

        ArrayList<ViewBean> views = jC.a(scId).d(projectFile.getXmlName());
        ViewBean targetView = null;
        if (views != null) {
            for (ViewBean view : views) {
                if (targetId.equals(view.id)) {
                    targetView = view;
                    break;
                }
            }
        }

        if (targetView == null) {
            SketchwareUtil.toastError("Couldn't find a view with id \"" + targetId + "\" in this layout.");
            return;
        }

        ArrayList<EventBean> existingEvents = jC.a(scId).g(javaName);
        if (existingEvents != null) {
            for (EventBean existing : existingEvents) {
                if (existing.eventType == EventBean.EVENT_TYPE_VIEW
                        && targetId.equals(existing.targetId)
                        && eventName.equals(existing.eventName)) {
                    SketchwareUtil.toast("\"" + eventName + "\" already exists for " + targetId + ".");
                    return;
                }
            }
        }

        EventBean eventBean = new EventBean(
                EventBean.EVENT_TYPE_VIEW, targetView.type, targetId, eventName);
        jC.a(scId).a(javaName, eventBean);
        jC.a(scId).k();

        SketchwareUtil.toast("\"" + eventName + "\" created for \"" + targetId + "\". Open Logic Editor and use \"Generate with AI\" to add the logic.");
    }

    private static String relativeProjectPath(String projectRoot, String targetPath) {
        if (targetPath == null || targetPath.isEmpty()) return "Unknown project file";
        try {
            if (projectRoot != null && !projectRoot.isEmpty()) {
                Path root = new File(projectRoot).getCanonicalFile().toPath();
                Path target = new File(targetPath).getCanonicalFile().toPath();
                if (target.startsWith(root)) return root.relativize(target).toString().replace(File.separatorChar, '/');
            }
            return new File(targetPath).getName();
        } catch (Exception ignored) {
            return new File(targetPath).getName();
        }
    }

    private static View buildCodeBlock(Context context, String label, String code, int accentColor, int textColor, int borderColor, int dp8) {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(11);
        labelView.setTypeface(null, Typeface.BOLD);
        labelView.setTextColor(textColor);
        labelView.setPadding(dp8, dp8 / 2, dp8, dp8 / 2);
        labelView.setBackgroundColor(accentColor);
        container.addView(labelView);

        TextView codeView = new TextView(context);
        codeView.setText(code == null || code.isEmpty() ? "(empty)" : code);
        codeView.setTextSize(12);
        codeView.setTypeface(Typeface.MONOSPACE);
        codeView.setTextColor(textColor);
        codeView.setPadding(dp8, dp8, dp8, dp8);
        codeView.setTextIsSelectable(true);
        container.addView(codeView);

        GradientDrawable background = new GradientDrawable();
        background.setColor(borderColor);
        background.setCornerRadius(dp8 * 1.5f);
        container.setBackground(background);
        container.setClipToOutline(true);

        return container;
    }

    private void applyLogViewerPreferences() {
        toggleWrapText(getWrappedTextPreference());
        toggleMonospacedText(getMonospacedFontPreference());
        binding.tvCompileLog.setTextSize(getFontSizePreference());
    }

    private boolean getWrappedTextPreference() {
        return logViewerPreferences.getBoolean(PREFERENCE_WRAPPED_TEXT, false);
    }

    private boolean getMonospacedFontPreference() {
        return logViewerPreferences.getBoolean(PREFERENCE_USE_MONOSPACED_FONT, true);
    }

    private int getFontSizePreference() {
        return logViewerPreferences.getInt(PREFERENCE_FONT_SIZE, 11);
    }

    private void toggleWrapText(boolean isChecked) {
        logViewerPreferences.edit().putBoolean(PREFERENCE_WRAPPED_TEXT, isChecked).apply();

        if (isChecked) {
            binding.errVScroll.removeAllViews();
            if (binding.tvCompileLog.getParent() != null) {
                ((ViewGroup) binding.tvCompileLog.getParent()).removeView(binding.tvCompileLog);
            }
            binding.errVScroll.addView(binding.tvCompileLog);
        } else {
            binding.errVScroll.removeAllViews();
            if (binding.tvCompileLog.getParent() != null) {
                ((ViewGroup) binding.tvCompileLog.getParent()).removeView(binding.tvCompileLog);
            }
            binding.errHScroll.removeAllViews();
            binding.errHScroll.addView(binding.tvCompileLog);
            binding.errVScroll.addView(binding.errHScroll);
        }
    }

    private void toggleMonospacedText(boolean isChecked) {
        logViewerPreferences.edit().putBoolean(PREFERENCE_USE_MONOSPACED_FONT, isChecked).apply();

        if (isChecked) {
            binding.tvCompileLog.setTypeface(Typeface.MONOSPACE);
        } else {
            binding.tvCompileLog.setTypeface(Typeface.DEFAULT);
        }
    }

    private void changeFontSizeDialog() {
        NumberPicker picker = new NumberPicker(this);
        picker.setMinValue(10); //Must not be less than setValue(), which is currently 11 in compile_log.xml
        picker.setMaxValue(70);
        picker.setWrapSelectorWheel(false);
        picker.setValue(getFontSizePreference());

        LinearLayout layout = new LinearLayout(this);
        layout.addView(picker, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        new MaterialAlertDialogBuilder(this)
                .setTitle("Select font size")
                .setView(layout)
                .setPositiveButton("Save", (dialog, which) -> {
                    logViewerPreferences.edit().putInt(PREFERENCE_FONT_SIZE, picker.getValue()).apply();

                    binding.tvCompileLog.setTextSize((float) picker.getValue());
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
