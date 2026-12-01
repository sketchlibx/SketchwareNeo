package neo.sketchware.buildtools;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.io.File;
import java.io.InputStream;
import java.util.List;

import pro.sketchware.R;
import pro.sketchware.databinding.ActivityAndroidSdkManagerBinding;
import pro.sketchware.diagnostics.CrashlyticsReporter;
import pro.sketchware.utility.ThemeUtils;

public class AndroidSdkManagerActivity extends BaseAppCompatActivity {
    private static final int REQUEST_IMPORT_PLATFORM = 4711;

    private ActivityAndroidSdkManagerBinding binding;
    private List<AndroidSdkPlatformManager.PlatformPackage> packages;
    private AlertDialog activeProgressDialog;
    private boolean operationInProgress;
    private List<Integer> installedApiLevels = new java.util.ArrayList<>();

    @Override
    public void onCreate(Bundle state) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(state);
        binding = ActivityAndroidSdkManagerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        BuildToolsUi.reveal(binding.getRoot());

        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.importButton.setOnClickListener(view -> choosePlatformImport());
        binding.deleteButton.setOnClickListener(view -> choosePlatformDelete());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.toolbar.setPadding(0, bars.top, 0, 0);
            binding.toolbar.getLayoutParams().height = dp(64) + bars.top;
            binding.getRoot().setPadding(0, 0, 0, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        loadPlatforms();
    }

    @Override
    public void onDestroy() {
        if (activeProgressDialog != null && activeProgressDialog.isShowing()) {
            activeProgressDialog.dismiss();
            activeProgressDialog = null;
        }
        binding = null;
        super.onDestroy();
    }

    private void loadPlatforms() {
        if (binding == null) return;
        k();
        BuildToolsUi.setTextAnimated(binding.status, "Checking Google's Android SDK repository…");
        binding.importButton.setEnabled(false);
        binding.deleteButton.setEnabled(false);
        new Thread(() -> {
            List<Integer> installedResult = new java.util.ArrayList<>();
            try {
                installedResult.addAll(AndroidSdkPlatformManager.getInstalledApiLevels());
                List<Integer> installed = new java.util.ArrayList<>(installedResult);
                List<AndroidSdkPlatformManager.PlatformPackage> result = AndroidSdkPlatformManager.fetchAvailablePlatforms();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    h();
                    packages = result;
                    installedApiLevels = new java.util.ArrayList<>(installed);
                    renderPlatforms(installed);
                    binding.importButton.setEnabled(true);
                    binding.deleteButton.setEnabled(!installed.isEmpty());
                });
            } catch (Exception error) {
                List<Integer> installed = new java.util.ArrayList<>(installedResult);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    h();
                    BuildToolsUi.setTextAnimated(binding.status, error.getMessage() == null
                            ? "Could not load the SDK repository. Imported platforms remain available."
                            : error.getMessage());
                    binding.importButton.setEnabled(true);
                    binding.deleteButton.setEnabled(!installed.isEmpty());
                    CrashlyticsReporter.record(getApplicationContext(), error, "sdk_platform_list", "");
                    renderInstalledOnly(installed);
                });
            }
        }, "SdkPlatformLookup").start();
    }

    private void renderPlatforms(List<Integer> installedApis) {
        if (packages == null || packages.isEmpty()) {
            renderInstalledOnly(installedApis);
            return;
        }
        binding.list.removeAllViews();
        BuildToolsUi.setTextAnimated(binding.status, "Available Android platforms · API 36 is the default for new projects.");
        for (AndroidSdkPlatformManager.PlatformPackage item : packages) {
            boolean installed = installedApis.contains(item.apiLevel);
            addPlatformRow(item.apiLevel, installed, () -> download(item));
        }
        for (Integer api : installedApis) {
            boolean listed = false;
            for (AndroidSdkPlatformManager.PlatformPackage item : packages) {
                if (item.apiLevel == api) {
                    listed = true;
                    break;
                }
            }
            if (!listed) addPlatformRow(api, true, null);
        }
        BuildToolsUi.reveal(binding.list);
    }

    private void renderInstalledOnly(List<Integer> installed) {
        if (binding == null) return;
        installedApiLevels = new java.util.ArrayList<>(installed);
        binding.list.removeAllViews();
        if (installed.isEmpty()) {
            BuildToolsUi.setTextAnimated(binding.status, "No valid Android platform is installed. Import an android.jar or reconnect to download from Google's repository.");
            return;
        }
        BuildToolsUi.setTextAnimated(binding.status, "Installed Android platforms · Repository list is currently unavailable.");
        for (Integer api : installed) addPlatformRow(api, true, null);
        BuildToolsUi.reveal(binding.list);
    }

    private void addPlatformRow(int apiLevel, boolean installed, Runnable downloadAction) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(ThemeUtils.getColor(this, R.attr.colorSurfaceContainerLow));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        card.setRadius(dp(24));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(4);
        binding.list.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(12), dp(14));
        card.addView(row);

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        row.addView(details, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = text("Android API " + apiLevel, 16, ThemeUtils.getColor(this, R.attr.colorOnSurface));
        title.setTypeface(null, Typeface.BOLD);
        details.addView(title);
        String location = installed
                ? "Installed · files/libs/android-" + apiLevel + ".jar"
                : "Not installed";
        TextView subtitle = text(location, 12, ThemeUtils.getColor(this, R.attr.colorOnSurfaceVariant));
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(3);
        details.addView(subtitle, subtitleParams);

        MaterialButton button = new MaterialButton(this);
        button.setText(installed ? "Replace" : "Download");
        if (downloadAction == null) button.setEnabled(false);
        else button.setOnClickListener(view -> downloadAction.run());
        row.addView(button);
    }

    private void choosePlatformImport() {
        EditText apiInput = new EditText(this);
        apiInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        apiInput.setSingleLine(true);
        apiInput.setHint("Android API level, for example 35");
        apiInput.setText("36");
        int pad = dp(24);
        LinearLayout container = new LinearLayout(this);
        container.setPadding(pad, dp(8), pad, 0);
        container.addView(apiInput, new LinearLayout.LayoutParams(-1, -2));

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Import Android platform")
                .setMessage("Choose an android.jar from an existing Android SDK platform. The archive is validated before replacing an installed version.")
                .setView(container)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Choose file", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String value = apiInput.getText() == null ? "" : apiInput.getText().toString().trim();
            int api;
            try {
                api = Integer.parseInt(value);
                if (api < 21 || api > 100) throw new NumberFormatException();
            } catch (NumberFormatException error) {
                apiInput.setError("Enter an API level from 21 to 100");
                return;
            }
            pendingImportApi = api;
            dialog.dismiss();
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/java-archive");
            startActivityForResult(intent, REQUEST_IMPORT_PLATFORM);
        }));
        dialog.show();
    }

    private int pendingImportApi = -1;

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT_PLATFORM || resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null || pendingImportApi < 21) return;
        final int apiLevel = pendingImportApi;
        pendingImportApi = -1;
        showImportProgress(apiLevel, uri);
    }

    private void showImportProgress(int apiLevel, Uri uri) {
        if (operationInProgress) return;
        setOperationInProgress(true);
        BuildToolsUi.setTextAnimated(binding.status, "Importing Android API " + apiLevel + "…");
        new Thread(() -> {
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) throw new IllegalStateException("Could not open the selected file.");
                AndroidSdkPlatformManager.importPlatformJar(input, apiLevel);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    setOperationInProgress(false);
                    BuildToolsUi.setTextAnimated(binding.status, "Android API " + apiLevel + " imported and validated.");
                    new Thread(() -> {
                        List<Integer> installed = AndroidSdkPlatformManager.getInstalledApiLevels();
                        runOnUiThread(() -> {
                            if (binding != null && !isFinishing() && !isDestroyed()) renderInstalledOnly(installed);
                        });
                    }, "SdkPlatformRefresh").start();
                });
            } catch (Exception error) {
                CrashlyticsReporter.record(getApplicationContext(), error, "sdk_platform_import", "");
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    setOperationInProgress(false);
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("SDK import failed")
                            .setMessage(error.getMessage() == null ? "The selected Android platform could not be imported." : error.getMessage())
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        }, "SdkPlatformImport").start();
    }

    private void choosePlatformDelete() {
        List<Integer> installed = new java.util.ArrayList<>(installedApiLevels);
        installed.remove(Integer.valueOf(36));
        if (installed.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage("There are no removable platforms. Android API 36 is protected because new projects use it by default.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        String[] labels = new String[installed.size()];
        for (int i = 0; i < installed.size(); i++) labels[i] = "Android API " + installed.get(i);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Remove installed platform")
                .setItems(labels, (dialog, which) -> confirmDelete(installed.get(which)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDelete(int apiLevel) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Remove Android API " + apiLevel + "?")
                .setMessage("Projects configured to use this API level will no longer build until the platform is imported or downloaded again.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    setOperationInProgress(true);
                    new Thread(() -> {
                        try {
                            AndroidSdkPlatformManager.deletePlatform(apiLevel);
                            runOnUiThread(() -> {
                                if (binding == null || isFinishing() || isDestroyed()) return;
                                setOperationInProgress(false);
                                loadPlatforms();
                            });
                        } catch (Exception error) {
                            runOnUiThread(() -> {
                                if (binding == null || isFinishing() || isDestroyed()) return;
                                setOperationInProgress(false);
                                new MaterialAlertDialogBuilder(this)
                                        .setTitle("Could not remove platform")
                                        .setMessage(error.getMessage())
                                        .setPositiveButton("OK", null)
                                        .show();
                            });
                        }
                    }, "SdkPlatformDelete").start();
                })
                .show();
    }

    private void download(AndroidSdkPlatformManager.PlatformPackage platform) {
        if (operationInProgress) return;
        setOperationInProgress(true);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(12), dp(24), dp(12));
        TextView message = text("Preparing download…", 14, ThemeUtils.getColor(this, R.attr.colorOnSurface));
        LinearProgressIndicator progress = new LinearProgressIndicator(this);
        progress.setIndeterminate(true);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, -2);
        progressParams.topMargin = dp(16);
        panel.addView(message);
        panel.addView(progress, progressParams);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Android API " + platform.apiLevel)
                .setView(panel)
                .setCancelable(false)
                .show();
        activeProgressDialog = dialog;

        AndroidSdkPlatformManager.downloadPlatform(getApplicationContext(), platform, new AndroidSdkPlatformManager.Callback() {
            @Override
            public void onProgress(String text, int value) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    BuildToolsUi.setTextAnimated(message, text);
                    if (value > 0 && progress.isIndeterminate()) progress.setIndeterminate(false);
                    if (!progress.isIndeterminate()) progress.setProgressCompat(value, true);
                });
            }

            @Override
            public void onSuccess(int apiLevel, File jar) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    dialog.dismiss();
                    activeProgressDialog = null;
                    setOperationInProgress(false);
                    loadPlatforms();
                    new MaterialAlertDialogBuilder(AndroidSdkManagerActivity.this)
                            .setTitle("Download complete")
                            .setMessage("Android API " + apiLevel + " is installed at:\n" + jar.getAbsolutePath())
                            .setPositiveButton("OK", null)
                            .show();
                });
            }

            @Override
            public void onError(String message, Throwable error) {
                CrashlyticsReporter.record(getApplicationContext(), error, "sdk_platform_install", "");
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || binding == null) return;
                    dialog.dismiss();
                    activeProgressDialog = null;
                    setOperationInProgress(false);
                    new MaterialAlertDialogBuilder(AndroidSdkManagerActivity.this)
                            .setTitle("SDK installation failed")
                            .setMessage(message)
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        });
    }

    private void setOperationInProgress(boolean inProgress) {
        operationInProgress = inProgress;
        if (inProgress) k(); else h();
        if (binding == null) return;
        binding.importButton.setEnabled(!inProgress);
        binding.deleteButton.setEnabled(!inProgress
                && !AndroidSdkPlatformManager.getInstalledApiLevels().isEmpty());
        setViewTreeEnabled(binding.list, !inProgress);
    }

    private void setViewTreeEnabled(View view, boolean enabled) {
        view.setEnabled(enabled);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                setViewTreeEnabled(group.getChildAt(index), enabled);
            }
        }
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
