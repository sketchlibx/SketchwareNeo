package neo.sketchware.buildtools;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.system.Os;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import mod.hey.studios.activity.managers.cpp.InbuiltNdkManager;
import pro.sketchware.R;
import pro.sketchware.databinding.ActivityNativeToolchainBinding;
import pro.sketchware.utility.ThemeUtils;

public class NativeToolchainActivity extends BaseAppCompatActivity {
    private static final String PREFS = "native_toolchain_prefs";
    private static final String KEY_SELECTED = "selected_ndk";
    private static final String DEFAULT_NDK_URL = "https://github.com/MrIkso/AndroidIDE-NDK/releases/download/ndk/android-ndk-r26b-aarch64.zip";

    private ActivityNativeToolchainBinding binding;
    private boolean busy;
    private boolean initialScanPending = true;
    private final ExecutorService scanExecutor = Executors.newSingleThreadExecutor();
    private final AtomicInteger scanGeneration = new AtomicInteger();
    private Future<?> scanTask;

    @Override
    public void onCreate(Bundle state) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(state);
        binding = ActivityNativeToolchainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        BuildToolsUi.reveal(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        applySystemBarInsets(binding.getRoot());
        binding.installButton.setOnClickListener(v -> promptInstall());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onPause() {
        scanGeneration.incrementAndGet();
        if (scanTask != null) scanTask.cancel(true);
        if (initialScanPending) h();
        super.onPause();
    }

    @Override
    public void onDestroy() {
        scanGeneration.incrementAndGet();
        if (scanTask != null) scanTask.cancel(true);
        scanExecutor.shutdownNow();
        binding = null;
        super.onDestroy();
    }

    private boolean usable() {
        return binding != null && !isFinishing() && !isDestroyed();
    }

    private void runToolOperation(String message, Runnable operation, Runnable onSuccess) {
        if (busy || binding == null) return;
        setBusy(true, message);
        new Thread(() -> {
            try {
                operation.run();
                runOnUiThread(() -> {
                    if (!usable()) return;
                    setBusy(false, "Toolchain updated.");
                    if (onSuccess != null) onSuccess.run();
                    refresh();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!usable()) return;
                    setBusy(false, error.getMessage() == null ? "The toolchain operation failed." : error.getMessage());
                    new MaterialAlertDialogBuilder(this).setTitle("Toolchain operation failed")
                            .setMessage(error.getMessage() == null ? "The selected operation could not be completed." : error.getMessage())
                            .setPositiveButton(android.R.string.ok, null).show();
                    refresh();
                });
            }
        }, "NdkToolchainOperation").start();
    }

    private void setBusy(boolean value, String message) {
        busy = value;
        if (value) k(); else h();
        if (binding == null) return;
        binding.installButton.setEnabled(!value);
        binding.progress.setVisibility(value ? View.VISIBLE : View.GONE);
        binding.progress.setIndeterminate(true);
        if (message != null) BuildToolsUi.setTextAnimated(binding.statusDetail, message);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void refresh() {
        final Context app = getApplicationContext();
        final int generation = scanGeneration.incrementAndGet();
        if (scanTask != null) scanTask.cancel(true);
        if (initialScanPending) k();
        scanTask = scanExecutor.submit(() -> {
            try {
                List<String> ndk = InbuiltNdkManager.listInstalledNdkVersions(app);
                Collections.sort(ndk);
                List<File> cmake = listCmake(app);
                File selected = InbuiltNdkManager.getInstalledNdkDir(app);
                boolean ready = InbuiltNdkManager.isNdkInstalled(app);
                List<File> foundNdk = new ArrayList<>();
                List<File> foundCmake = new ArrayList<>();
                scanForToolchains(app.getFilesDir(), 0, app, foundNdk, foundCmake);
                File external = app.getExternalFilesDir(null);
                if (external != null) scanForToolchains(external, 0, app, foundNdk, foundCmake);
                if (Thread.currentThread().isInterrupted()) return;
                List<String> ndkSizes = new ArrayList<>();
                for (String version : ndk) {
                    if (Thread.currentThread().isInterrupted()) return;
                    ndkSizes.add(size(new File(new File(app.getFilesDir(), "ndk"), version)));
                }
                List<String> cmakeSizes = new ArrayList<>();
                for (File dir : cmake) {
                    if (Thread.currentThread().isInterrupted()) return;
                    cmakeSizes.add(size(dir));
                }
                runOnUiThread(() -> {
                    if (!usable() || generation != scanGeneration.get()) return;
                    if (initialScanPending) {
                        initialScanPending = false;
                        h();
                    }
                    render(ndk, ndkSizes, selected == null ? "" : selected.getName(), cmake, cmakeSizes, ready, foundNdk, foundCmake);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!usable() || generation != scanGeneration.get()) return;
                    if (initialScanPending) {
                        initialScanPending = false;
                        h();
                    }
                    BuildToolsUi.setTextAnimated(binding.statusTitle, "Toolchain scan failed");
                    BuildToolsUi.setTextAnimated(binding.statusDetail,
                            error.getMessage() == null ? "Could not inspect the installed NDK and CMake files." : error.getMessage());
                });
            }
        });
    }

    private List<File> listCmake(Context context) {
        List<File> result = new ArrayList<>();
        File[] dirs = new File(context.getFilesDir(), "cmake").listFiles(File::isDirectory);
        if (dirs != null) {
            for (File dir : dirs) if (new File(dir, "bin/cmake").isFile()) result.add(dir);
        }
        Collections.sort(result);
        return result;
    }

    private void scanForToolchains(File dir, int depth, Context context, List<File> ndk, List<File> cmake) {
        if (Thread.currentThread().isInterrupted() || depth > 5 || dir == null) return;
        File[] children = dir.listFiles(File::isDirectory);
        if (children == null) return;
        File ownNdk = new File(context.getFilesDir(), "ndk");
        File ownCmake = new File(context.getFilesDir(), "cmake");
        for (File child : children) {
            if (Thread.currentThread().isInterrupted()) return;
            try {
                if (!child.getCanonicalFile().equals(child.getAbsoluteFile())) continue;
            } catch (Exception e) {
                continue;
            }
            if (child.equals(ownNdk) || child.equals(ownCmake)) continue;
            if (new File(child, "build/cmake/android.toolchain.cmake").isFile()) {
                ndk.add(child);
                continue;
            }
            if (new File(child, "bin/cmake").isFile() && new File(child, "share").isDirectory()) {
                cmake.add(child);
                continue;
            }
            scanForToolchains(child, depth + 1, context, ndk, cmake);
        }
    }

    private String size(File dir) {
        long total = 0;
        List<File> stack = new ArrayList<>();
        stack.add(dir);
        while (!stack.isEmpty()) {
            if (Thread.currentThread().isInterrupted()) return "Checking…";
            File current = stack.remove(stack.size() - 1);
            File[] children = current.listFiles();
            if (children == null) continue;
            for (File child : children) {
                if (child.isDirectory()) stack.add(child);
                else total += child.length();
            }
        }
        if (total <= 0) return "0 MB";
        return new DecimalFormat("#.#").format(total / 1048576.0) + " MB";
    }

    private void render(List<String> ndk, List<String> ndkSizes, String selected, List<File> cmake, List<String> cmakeSizes,
                        boolean ready, List<File> foundNdk, List<File> foundCmake) {
        BuildToolsUi.setTextAnimated(binding.statusTitle, ready ? "Ready to build C/C++" : "Not set up yet");
        BuildToolsUi.setTextAnimated(binding.statusDetail, ready
                ? "An NDK and CMake 3.22.1 are installed. Builds use the selected NDK below."
                : (ndk.isEmpty() ? "No NDK is installed. " : "An NDK is installed. ")
                + (new File(getFilesDir(), "cmake/3.22.1/bin/cmake").isFile() ? "" : "CMake 3.22.1 is missing. ")
                + "Download both to compile C/C++ source on this device.");
        binding.installButton.setText(ready ? "Download another NDK" : "Download NDK & CMake");
        binding.installButton.setEnabled(!busy);

        binding.ndkContainer.removeAllViews();
        if (ndk.isEmpty()) binding.ndkContainer.addView(emptyRow("No NDK installed."));
        for (int i = 0; i < ndk.size(); i++) {
            String version = ndk.get(i);
            boolean isSelected = version.equals(selected);
            binding.ndkContainer.addView(row(version, "Installed · " + ndkSizes.get(i) + (isSelected ? " · Selected for builds" : ""),
                    isSelected ? null : "Select", () -> {
                        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_SELECTED, version).apply();
                        refresh();
                    }, "Repair", () -> runToolOperation("Repairing NDK " + version + "…",
                            () -> InbuiltNdkManager.repairInstalledNdk(getApplicationContext(), version), null),
                    "Delete", () -> confirmDelete(version)));
        }

        binding.cmakeContainer.removeAllViews();
        if (cmake.isEmpty()) binding.cmakeContainer.addView(emptyRow("No CMake installed."));
        for (int i = 0; i < cmake.size(); i++) {
            binding.cmakeContainer.addView(row("CMake " + cmake.get(i).getName(), "Installed · " + cmakeSizes.get(i)
                    + (cmake.get(i).getName().equals("3.22.1") ? " · Used by builds" : ""), null, null, null, null, null, null));
        }

        binding.detectedContainer.removeAllViews();
        boolean any = !foundNdk.isEmpty() || !foundCmake.isEmpty();
        binding.detectedHeader.setVisibility(any ? View.VISIBLE : View.GONE);
        binding.detectedHint.setVisibility(any ? View.VISIBLE : View.GONE);
        for (File dir : foundNdk) {
            binding.detectedContainer.addView(row("NDK " + dir.getName(), dir.getAbsolutePath(), "Link", () -> link(dir, new File(getFilesDir(), "ndk")),
                    null, null, null, null));
        }
        for (File dir : foundCmake) {
            binding.detectedContainer.addView(row("CMake " + dir.getName(), dir.getAbsolutePath(), "Link", () -> link(dir, new File(getFilesDir(), "cmake")),
                    null, null, null, null));
        }
        BuildToolsUi.reveal(binding.getRoot());
    }

    private void link(File source, File parent) {
        try {
            if (!parent.isDirectory() && !parent.mkdirs()) throw new IllegalStateException("Could not create " + parent.getName() + " directory.");
            File target = new File(parent, source.getName());
            if (target.exists()) throw new IllegalStateException(source.getName() + " is already installed.");
            Os.symlink(source.getAbsolutePath(), target.getAbsolutePath());
            refresh();
        } catch (Exception error) {
            new MaterialAlertDialogBuilder(this).setTitle("Could not link toolchain")
                    .setMessage(error.getMessage() == null ? "The toolchain could not be linked." : error.getMessage())
                    .setPositiveButton(android.R.string.ok, null).show();
        }
    }

    private void confirmDelete(String version) {
        new MaterialAlertDialogBuilder(this).setTitle("Delete NDK " + version + "?")
                .setMessage("This removes the files from Neo's storage. You can download it again later.")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Delete", (d, w) -> runToolOperation("Removing NDK " + version + "…",
                        () -> InbuiltNdkManager.deleteNdkVersion(getApplicationContext(), version), () -> {
                            SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
                            if (version.equals(prefs.getString(KEY_SELECTED, ""))) prefs.edit().remove(KEY_SELECTED).apply();
                        })).show();
    }

    private View emptyRow(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextAppearance(R.style.TextAppearance_Material3_BodyMedium);
        view.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurfaceVariant));
        view.setPadding(dp(8), dp(8), dp(8), dp(8));
        return view;
    }

    private View row(String title, String subtitle, String a1, Runnable r1, String a2, Runnable r2, String a3, Runnable r3) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(ThemeUtils.getColor(this, R.attr.colorSurfaceContainerLow));
        card.setRadius(dp(24));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(4);
        card.setLayoutParams(cardParams);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(10));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextAppearance(R.style.TextAppearance_Material3_TitleSmall);
        t.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurface));
        TextView sub = new TextView(this);
        sub.setText(subtitle);
        sub.setTextAppearance(R.style.TextAppearance_Material3_BodySmall);
        sub.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurfaceVariant));
        box.addView(t);
        box.addView(sub);
        if (a1 != null || a2 != null || a3 != null) {
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(android.view.Gravity.END);
            if (a3 != null) actions.addView(button(a3, R.layout.button_autofix_text, r3));
            if (a2 != null) actions.addView(button(a2, R.layout.button_autofix_text, r2));
            if (a1 != null) actions.addView(button(a1, R.layout.button_autofix_tonal, r1));
            box.addView(actions);
        }
        card.addView(box);
        return card;
    }

    private MaterialButton button(String label, int layout, Runnable action) {
        MaterialButton button = (MaterialButton) getLayoutInflater().inflate(layout, null, false);
        button.setText(label);
        button.setEnabled(!busy);
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMarginStart(dp(8));
        button.setLayoutParams(params);
        return button;
    }

    private void promptInstall() {
        if (busy) return;
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint("Link to an aarch64 NDK ZIP");
        TextInputEditText input = new TextInputEditText(layout.getContext());
        input.setSingleLine(true);
        input.setText(DEFAULT_NDK_URL);
        layout.addView(input);
        LinearLayout form = new LinearLayout(this);
        form.setPadding(dp(24), dp(8), dp(24), 0);
        form.addView(layout, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new MaterialAlertDialogBuilder(this)
                .setTitle("Download NDK & CMake")
                .setMessage("Neo downloads the NDK from this link and installs CMake 3.22.1 together with it. Large download: use Wi-Fi.")
                .setView(form)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Download", (d, w) -> {
                    String url = input.getText() == null ? "" : input.getText().toString().trim();
                    if (url.startsWith("https://")) install(url);
                }).show();
    }

    private void install(String url) {
        if (busy || binding == null) return;
        setBusy(true, "Preparing the NDK and CMake download…");
        InbuiltNdkManager.installNdkAndCmake(this, url, new InbuiltNdkManager.InstallCallback() {
            @Override
            public void onProgress(String message, int progress, boolean isIndeterminate) {
                runOnUiThread(() -> {
                    if (!usable()) return;
                    BuildToolsUi.setTextAnimated(binding.statusDetail, message);
                    if (isIndeterminate) {
                        if (!binding.progress.isIndeterminate()) binding.progress.setIndeterminate(true);
                    } else {
                        if (binding.progress.isIndeterminate()) binding.progress.setIndeterminate(false);
                        binding.progress.setProgressCompat(progress, true);
                    }
                });
            }

            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    if (!usable()) return;
                    setBusy(false, "NDK and CMake installation complete.");
                    refresh();
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    if (!usable()) return;
                    setBusy(false, error);
                    refresh();
                    new MaterialAlertDialogBuilder(NativeToolchainActivity.this).setTitle("Installation failed")
                            .setMessage(error).setPositiveButton(android.R.string.ok, null).show();
                });
            }
        });
    }
}
