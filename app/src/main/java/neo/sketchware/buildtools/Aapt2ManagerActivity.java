package neo.sketchware.buildtools;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import java.io.InputStream;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import pro.sketchware.databinding.ActivityAapt2ManagerBinding;
import pro.sketchware.diagnostics.CrashlyticsReporter;
import pro.sketchware.utility.SketchwareUtil;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class Aapt2ManagerActivity extends BaseAppCompatActivity {
    private ActivityAapt2ManagerBinding binding;
    private boolean operationInProgress;
    private boolean initialStatusPending = true;
    private final ExecutorService statusExecutor = Executors.newSingleThreadExecutor();
    private final AtomicInteger statusGeneration = new AtomicInteger();

    @Override
    public void onCreate(Bundle state) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(state);
        binding = ActivityAapt2ManagerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        BuildToolsUi.reveal(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.action.setOnClickListener(view -> install());
        binding.bundledButton.setOnClickListener(view -> installBundled());
        binding.importButton.setOnClickListener(view -> chooseImport());
        binding.deleteButton.setOnClickListener(view -> confirmDelete());
        binding.versionsButton.setOnClickListener(view -> showVersionCatalogue());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.toolbar.setPadding(0, bars.top, 0, 0);
            binding.toolbar.getLayoutParams().height = dp(64) + bars.top;
            binding.getRoot().setPadding(0, 0, 0, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        refresh();
    }

    @Override
    public void onDestroy() {
        statusGeneration.incrementAndGet();
        statusExecutor.shutdownNow();
        binding = null;
        super.onDestroy();
    }

    private void refresh() {
        if (binding == null) return;
        if (initialStatusPending) k();
        int generation = statusGeneration.incrementAndGet();
        android.content.Context app = getApplicationContext();
        statusExecutor.execute(() -> {
            boolean installed = false;
            String status;
            String versions;
            try {
                installed = Aapt2BinaryManager.isInstalled(app);
                status = installed
                        ? "Runtime executable is ready\n" + Aapt2BinaryManager.getDestination(app).getAbsolutePath()
                                + "\nThe builder validates and stages the compatible release for each Android API."
                        : "No runtime copy is staged yet. An installed release will be selected and staged automatically when you build.";
                versions = Aapt2BinaryManager.getStatusSummary(app);
            } catch (Exception error) {
                status = error.getMessage() == null ? "Could not inspect the AAPT2 runtime." : error.getMessage();
                versions = "Installed releases will be checked again before the next build.";
            }
            final boolean runtimeInstalled = installed;
            final String statusText = status;
            final String versionsText = versions;
            runOnUiThread(() -> {
                if (!isUsable() || generation != statusGeneration.get()) return;
                BuildToolsUi.setTextAnimated(binding.status, statusText);
                BuildToolsUi.setTextAnimated(binding.versionsStatus, versionsText);
                if (initialStatusPending) {
                    initialStatusPending = false;
                    h();
                }
                binding.action.setText(runtimeInstalled ? "Repair runtime copy" : "Install device-compatible copy");
                binding.deleteButton.setEnabled(!operationInProgress && runtimeInstalled);
            });
        });
    }

    private void installBundled() {
        if (operationInProgress || binding == null) return;
        setBusy(true);
        new Thread(() -> {
            try {
                Aapt2BinaryManager.installBundled(getApplicationContext());
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    refresh();
                    SketchwareUtil.toast("Sketchware Neo's bundled AAPT2 is ready");
                });
            } catch (Exception error) {
                CrashlyticsReporter.record(getApplicationContext(), error, "aapt2_bundled_install", "");
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    new MaterialAlertDialogBuilder(this).setTitle("Bundled AAPT2 unavailable")
                            .setMessage(error.getMessage() == null ? "The bundled AAPT2 could not be installed." : error.getMessage())
                            .setPositiveButton("OK", null).show();
                });
            }
        }, "Aapt2BundledInstall").start();
    }

    private void install() {
        if (operationInProgress || binding == null) return;
        setBusy(true);
        new Thread(() -> {
            try {
                Aapt2BinaryManager.install(getApplicationContext());
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    refresh();
                    SketchwareUtil.toast("AAPT2 is ready");
                });
            } catch (Exception error) {
                CrashlyticsReporter.record(getApplicationContext(), error, "aapt2_install", "");
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("AAPT2 installation failed")
                            .setMessage(error.getMessage() == null ? "Could not install AAPT2." : error.getMessage())
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        }, "Aapt2Install").start();
    }


    private static final int REQUEST_IMPORT_AAPT2 = 4812;

    private void chooseImport() {
        if (operationInProgress) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        startActivityForResult(intent, REQUEST_IMPORT_AAPT2);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT_AAPT2 || resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null || operationInProgress || binding == null) return;
        setBusy(true);
        new Thread(() -> {
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) throw new IllegalStateException("Could not open the selected AAPT2 file.");
                Aapt2BinaryManager.importBinary(getApplicationContext(), input);
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    refresh();
                    SketchwareUtil.toast("AAPT2 imported and validated");
                });
            } catch (Exception error) {
                CrashlyticsReporter.record(getApplicationContext(), error, "aapt2_import", "");
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("AAPT2 import failed")
                            .setMessage(error.getMessage() == null ? "The selected file is not a valid AAPT2 executable." : error.getMessage())
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        }, "Aapt2Import").start();
    }

    private void showVersionCatalogue() {
        if (operationInProgress || binding == null) return;
        setBusy(true);
        new Thread(() -> {
            try {
                java.util.List<Aapt2BinaryManager.ReleaseAsset> releases = Aapt2BinaryManager.fetchAvailableReleases();
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    if (releases.isEmpty()) {
                        new MaterialAlertDialogBuilder(this).setTitle("No AAPT2 releases found")
                                .setMessage("No compatible release asset was found for this device architecture.")
                                .setPositiveButton("OK", null).show();
                        return;
                    }
                    String[] labels = new String[releases.size()];
                    for (int i = 0; i < releases.size(); i++) {
                        Aapt2BinaryManager.ReleaseAsset release = releases.get(i);
                        labels[i] = release.version + (Aapt2BinaryManager.isVersionInstalled(this, release.version)
                                ? "  ·  Installed" : "  ·  Download");
                    }
                    new MaterialAlertDialogBuilder(this).setTitle("Choose AAPT2 release")
                            .setItems(labels, (dialog, which) -> installOrSelectRelease(releases.get(which)))
                            .setNegativeButton("Cancel", null).show();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    new MaterialAlertDialogBuilder(this).setTitle("Could not load AAPT2 releases")
                            .setMessage(error.getMessage() == null ? "Check your network connection and try again." : error.getMessage())
                            .setPositiveButton("OK", null).show();
                });
            }
        }, "Aapt2Catalogue").start();
    }

    private void installOrSelectRelease(Aapt2BinaryManager.ReleaseAsset release) {
        if (operationInProgress || binding == null) return;
        setBusy(true);
        new Thread(() -> {
            try {
                if (!Aapt2BinaryManager.isVersionInstalled(getApplicationContext(), release.version)) {
                    Aapt2BinaryManager.installRelease(getApplicationContext(), release);
                }
                java.util.List<Integer> selectedApis = Aapt2BinaryManager.selectForCompatiblePlatforms(
                        getApplicationContext(), release.version);
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    refresh();
                    if (selectedApis.isEmpty()) {
                        SketchwareUtil.toast("AAPT2 " + release.version
                                + " installed. Compatibility will be checked after an Android SDK platform is installed.");
                    } else {
                        SketchwareUtil.toast("AAPT2 " + release.version + " installed and selected for Android "
                                + join(selectedApis));
                    }
                });
            } catch (Exception error) {
                CrashlyticsReporter.record(getApplicationContext(), error, "aapt2_release_install", release.version);
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false);
                    refresh();
                    new MaterialAlertDialogBuilder(this).setTitle("AAPT2 release unavailable")
                            .setMessage(error.getMessage() == null ? "The selected release could not be installed or is not compatible." : error.getMessage())
                            .setPositiveButton("OK", null).show();
                });
            }
        }, "Aapt2ReleaseInstall").start();
    }

    private String join(java.util.List<Integer> values) {
        StringBuilder builder = new StringBuilder();
        for (Integer value : values) {
            if (builder.length() > 0) builder.append(", ");
            builder.append(value);
        }
        return builder.toString();
    }

    private void confirmDelete() {
        if (operationInProgress) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete installed AAPT2?")
                .setMessage("This removes the managed runtime executable. Installed AAPT2 releases remain available and a compatible bundled or downloaded copy can be staged again when a project is built.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    try {
                        Aapt2BinaryManager.deleteInstalled(getApplicationContext());
                        refresh();
                    } catch (Exception error) {
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("AAPT2 is in use")
                                .setMessage(error.getMessage())
                                .setPositiveButton("OK", null)
                                .show();
                    }
                })
                .show();
    }

    private void setBusy(boolean busy) {
        operationInProgress = busy;
        if (busy) k(); else h();
        if (binding == null) return;
        binding.action.setEnabled(!busy);
        binding.bundledButton.setEnabled(!busy);
        binding.importButton.setEnabled(!busy);
        binding.deleteButton.setEnabled(!busy && Aapt2BinaryManager.isInstalled(this));
        binding.versionsButton.setEnabled(!busy);
        binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.progress.setIndeterminate(true);
    }

    private boolean isUsable() {
        return binding != null && !isFinishing() && !isDestroyed();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
