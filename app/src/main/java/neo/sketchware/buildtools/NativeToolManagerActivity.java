package neo.sketchware.buildtools;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.Config;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import pro.sketchware.R;
import pro.sketchware.databinding.ActivityNativeToolManagerBinding;
import pro.sketchware.utility.ThemeUtils;

public class NativeToolManagerActivity extends BaseAppCompatActivity {
    private static final int REQUEST_GRADLE_IMPORT = 4813;
    private static final int REQUEST_JDK_IMPORT = 4814;

    private ActivityNativeToolManagerBinding binding;
    private String pendingGradleVersion;
    private boolean operationInProgress;
    private boolean initialStatusPending = true;

    @Override
    public void onCreate(Bundle state) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(state);
        binding = ActivityNativeToolManagerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        BuildToolsUi.reveal(binding.getRoot());

        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.downloadGradle.setOnClickListener(view -> chooseGradleDownload());
        binding.importGradle.setOnClickListener(view -> chooseGradleImport());
        binding.importJdk.setOnClickListener(view -> chooseJdkImport());
        binding.downloadJdk.setOnClickListener(view -> promptJdkDownload());
        binding.deleteJdk.setOnClickListener(view -> confirmDeleteJdk());
        binding.validateJdkPath.setOnClickListener(view -> validateCustomJdkPath());
        binding.resetJdkPath.setOnClickListener(view -> {
            NativeToolStore.setSelectedJavac(this, null);
            binding.jdkPath.setText(NativeToolStore.getBundledJavac(this).getAbsolutePath());
            binding.jdkPathStatus.setText("Using Neo's detected native JDK location.");
            refreshJdkStatus();
        });
        binding.openAapt2.setOnClickListener(view ->
                startActivity(new Intent(this, Aapt2ManagerActivity.class)));
        binding.openSdk.setOnClickListener(view ->
                startActivity(new Intent(this, AndroidSdkManagerActivity.class)));

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.toolbar.setPadding(binding.toolbar.getPaddingLeft(), bars.top,
                    binding.toolbar.getPaddingRight(), binding.toolbar.getPaddingBottom());
            binding.toolbar.getLayoutParams().height = dp(64) + bars.top;
            binding.getRoot().setPadding(0, 0, 0, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        binding.jdkPath.setText(NativeToolStore.getSelectedJavac(this).getAbsolutePath());
        applyMode(getIntent().getStringExtra(EXTRA_MODE));
    }

    public static final String EXTRA_MODE = "mode";
    public static final String MODE_JAVA_COMPILER = "java_compiler";

    private void applyMode(String mode) {
        boolean compiler = MODE_JAVA_COMPILER.equals(mode);
        int gradleSections = compiler ? View.GONE : View.VISIBLE;
        int compilerSections = compiler ? View.VISIBLE : View.GONE;
        binding.cardGradle.setVisibility(gradleSections);
        binding.cardAgp.setVisibility(gradleSections);
        binding.cardComponents.setVisibility(gradleSections);
        binding.cardJdk.setVisibility(compilerSections);
        binding.cardJdkPath.setVisibility(compilerSections);
        binding.toolbar.setTitle(compiler ? "Embedded Java Compiler" : "Gradle & Android Gradle Plugin");
        BuildToolsUi.setTextAnimated(binding.summary, compiler
                ? "Sketchware Neo compiles project Java on this device with the embedded Eclipse compiler (ECJ), which is bundled with the app. OpenJDK 17 is optional: install it only for tools that need a real javac."
                : "Optional tools for generated Gradle projects. Normal Sketchware builds do not need them.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) refreshAll();
    }

    @Override
    public void onDestroy() {
        binding = null;
        super.onDestroy();
    }

    private void refreshAll() {
        if (initialStatusPending) k();
        try {
            renderGradleVersions();
            renderAgpVersions();
            refreshJdkStatus();
        } catch (Exception error) {
            if (initialStatusPending) {
                initialStatusPending = false;
                h();
            }
            if (binding != null) BuildToolsUi.setTextAnimated(binding.summary,
                    error.getMessage() == null ? "Could not inspect the installed development tools." : error.getMessage());
        }
    }

    private void renderGradleVersions() {
        if (binding == null) return;
        binding.gradleList.removeAllViews();
        String defaultVersion = BuildToolVersions.getDefaultGradleVersion(this);
        BuildToolsUi.setTextAnimated(binding.gradleStatus, "Default target: Gradle " + defaultVersion
                + (NativeToolStore.isGradleInstalled(this, defaultVersion) ? " · installed" : " · not installed")
                + "\nManaged location: files/native/gradle/gradle-[version]");

        for (String version : BuildToolVersions.GRADLE_VERSIONS) {
            boolean installed = NativeToolStore.isGradleInstalled(this, version);
            boolean selected = version.equals(defaultVersion);
            addToolRow(binding.gradleList,
                    "Gradle " + version,
                    installed ? (selected ? "Installed · current default target" : "Installed") : "Available · not installed",
                    installed ? (selected ? "Default" : "Make default") : "Download",
                    selected,
                    () -> {
                        if (installed) {
                            BuildToolVersions.setDefaultGradleVersion(this, version);
                            renderGradleVersions();
                        } else {
                            downloadGradle(version);
                        }
                    },
                    installed && !selected ? "Delete" : null,
                    installed && !selected ? () -> confirmDeleteGradle(version) : null);
        }
        BuildToolsUi.reveal(binding.gradleList);
    }

    private void renderAgpVersions() {
        if (binding == null) return;
        binding.agpList.removeAllViews();
        String selected = BuildToolVersions.getSelectedAgpVersion(this);
        String minGradle = BuildToolVersions.getMinimumGradleForAgp(selected);
        String defaultGradle = BuildToolVersions.getDefaultGradleVersion(this);
        boolean compatible = BuildToolVersions.isGradleAtLeast(defaultGradle, minGradle);
        String minimumAgpForDefaultSdk = BuildToolVersions.getMinimumAgpForCompileSdk(
                Config.VAR_DEFAULT_COMPILE_SDK_VERSION);
        boolean compileSdkCompatible = minimumAgpForDefaultSdk == null
                || BuildToolVersions.isGradleAtLeast(selected, minimumAgpForDefaultSdk);
        BuildToolsUi.setTextAnimated(binding.agpStatus, "Template default: AGP " + selected + " · minimum Gradle " + minGradle
                + (compatible ? "\nSelected Gradle target meets this minimum." : "\nWarning: selected Gradle target is older than this AGP minimum.")
                + (compileSdkCompatible ? "" : "\nWarning: new projects default to Android API "
                        + Config.VAR_DEFAULT_COMPILE_SDK_VERSION + ", which requires AGP "
                        + minimumAgpForDefaultSdk + " or newer. None of the listed AGP versions meets that API-level minimum.")
                + "\nAGP artifacts are resolved from Google's Maven repository when a generated Gradle project syncs.");

        for (String version : BuildToolVersions.AGP_VERSIONS) {
            boolean active = version.equals(selected);
            boolean cached = BuildToolVersions.isAgpArtifactCached(this, version);
            String subtitle = (active ? "Selected for newly generated projects" : "Supported template version")
                    + " · " + (cached ? "AGP plugin artifact cached" : "Available from Google Maven on project sync")
                    + " · requires Gradle " + BuildToolVersions.getMinimumGradleForAgp(version) + "+";
            addToolRow(binding.agpList, "AGP " + version, subtitle,
                    active ? "Selected" : "Use version", active,
                    () -> selectAgpVersion(version), null, null);
        }
        BuildToolsUi.reveal(binding.agpList);
    }

    private void selectAgpVersion(String version) {
        String requiredGradle = BuildToolVersions.getMinimumGradleForAgp(version);
        String currentGradle = BuildToolVersions.getDefaultGradleVersion(this);
        if (!BuildToolVersions.isGradleAtLeast(currentGradle, requiredGradle)) {
            String compatibleGradle = null;
            for (String candidate : BuildToolVersions.GRADLE_VERSIONS) {
                if (BuildToolVersions.isGradleAtLeast(candidate, requiredGradle)) {
                    compatibleGradle = candidate;
                    break;
                }
            }
            if (compatibleGradle == null) {
                showError("Unsupported AGP combination", new IllegalStateException(
                        "No supported Gradle distribution satisfies AGP " + version + "."));
                return;
            }
            String nextGradle = compatibleGradle;
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Update Gradle target")
                    .setMessage("AGP " + version + " requires Gradle " + requiredGradle
                            + " or newer. The current target is Gradle " + currentGradle
                            + ". Switch the default target to Gradle " + nextGradle
                            + " so newly generated projects use a compatible pair?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Switch and select", (dialog, which) -> {
                        BuildToolVersions.setDefaultGradleVersion(this, nextGradle);
                        BuildToolVersions.setSelectedAgpVersion(this, version);
                        renderGradleVersions();
                        renderAgpVersions();
                    })
                    .show();
            return;
        }
        BuildToolVersions.setSelectedAgpVersion(this, version);
        renderAgpVersions();
    }

    private void refreshJdkStatus() {
        if (binding == null) return;
        File bundled = NativeToolStore.getBundledJavac(this);
        File selected = NativeToolStore.getSelectedJavac(this);
        BuildToolsUi.setTextAnimated(binding.jdkStatus, "Managed OpenJDK home: " + NativeToolStore.getBundledJdkHome(this).getAbsolutePath()
                + "\nSelected javac: " + selected.getAbsolutePath()
                + "\n" + (bundled.isFile() ? "Managed compiler file detected." : "No managed OpenJDK 17 compiler detected."));
        binding.deleteJdk.setEnabled(bundled.isFile());
        if (selected.isFile()) {
            binding.jdkPath.setText(selected.getAbsolutePath());
            BuildToolsUi.setTextAnimated(binding.jdkPathStatus, "Checking javac version…");
            new Thread(() -> {
                String result;
                try {
                    result = NativeToolStore.getJavacVersion(selected);
                    if (!isOpenJdk17(result)) {
                        result = "Unsupported compiler: " + result + " · OpenJDK 17 is required.";
                    }
                } catch (Exception error) {
                    result = error.getMessage() == null ? "javac validation failed." : error.getMessage();
                }
                final String output = result;
                runOnUiThread(() -> {
                    if (binding == null || isFinishing() || isDestroyed()) return;
                    BuildToolsUi.setTextAnimated(binding.jdkPathStatus, output);
                    if (initialStatusPending) {
                        initialStatusPending = false;
                        h();
                    }
                });
            }, "JavacStatusCheck").start();
        } else {
            BuildToolsUi.setTextAnimated(binding.jdkPathStatus, "The configured javac file was not found. Choose a valid executable path or import OpenJDK 17.");
            if (initialStatusPending) {
                initialStatusPending = false;
                h();
            }
        }
    }

    private void addToolRow(LinearLayout parent, String titleText, String subtitleText,
                            String actionText, boolean selected, Runnable action,
                            String secondaryText, Runnable secondaryAction) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(ThemeUtils.getColor(this,
                selected ? R.attr.colorSecondaryContainer : R.attr.colorSurfaceContainerHigh));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        card.setRadius(dp(16));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(4);
        parent.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(8), dp(10));
        card.addView(row);

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        row.addView(details, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = text(titleText, 14,
                ThemeUtils.getColor(this, selected ? R.attr.colorOnSecondaryContainer : R.attr.colorOnSurface));
        title.setTypeface(null, Typeface.BOLD);
        details.addView(title);
        TextView subtitle = text(subtitleText, 11,
                ThemeUtils.getColor(this, selected ? R.attr.colorOnSecondaryContainer : R.attr.colorOnSurfaceVariant));
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(2);
        details.addView(subtitle, subtitleParams);

        MaterialButton primary = new MaterialButton(this);
        primary.setText(actionText);
        primary.setTextSize(12);
        primary.setMinHeight(dp(36));
        primary.setInsetTop(0);
        primary.setInsetBottom(0);
        primary.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams primaryParams = new LinearLayout.LayoutParams(-2, dp(40));
        primaryParams.leftMargin = dp(8);
        row.addView(primary, primaryParams);

        if (secondaryText != null && secondaryAction != null) {
            MaterialButton secondary = new MaterialButton(this);
            secondary.setText(secondaryText);
            secondary.setTextSize(11);
            secondary.setMinHeight(dp(36));
            secondary.setInsetTop(0);
            secondary.setInsetBottom(0);
            secondary.setBackgroundTintList(ColorStateList.valueOf(
                    ThemeUtils.getColor(this, R.attr.colorSurface)));
            secondary.setOnClickListener(view -> secondaryAction.run());
            LinearLayout.LayoutParams secondaryParams = new LinearLayout.LayoutParams(-2, dp(40));
            secondaryParams.leftMargin = dp(4);
            row.addView(secondary, secondaryParams);
        }
    }

    private void chooseGradleDownload() {
        String[] versions = BuildToolVersions.GRADLE_VERSIONS.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Download official Gradle distribution")
                .setItems(versions, (dialog, which) -> downloadGradle(versions[which]))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void chooseGradleImport() {
        String[] versions = BuildToolVersions.GRADLE_VERSIONS.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Import Gradle ZIP for version")
                .setItems(versions, (dialog, which) -> {
                    pendingGradleVersion = versions[which];
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("application/zip");
                    startActivityForResult(intent, REQUEST_GRADLE_IMPORT);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static final String JDK_SOURCE_PREFS = "native_tool_jdk_source";

    private void promptJdkDownload() {
        if (operationInProgress) return;
        android.content.SharedPreferences prefs = getSharedPreferences(JDK_SOURCE_PREFS, MODE_PRIVATE);
        com.google.android.material.textfield.TextInputLayout urlLayout = new com.google.android.material.textfield.TextInputLayout(this);
        urlLayout.setHint("HTTPS link to a JDK 17 ZIP");
        com.google.android.material.textfield.TextInputEditText urlInput = new com.google.android.material.textfield.TextInputEditText(urlLayout.getContext());
        urlInput.setSingleLine(true);
        urlInput.setText(prefs.getString("url", ""));
        urlLayout.addView(urlInput);
        com.google.android.material.textfield.TextInputLayout shaLayout = new com.google.android.material.textfield.TextInputLayout(this);
        shaLayout.setHint("SHA-256 (optional, recommended)");
        com.google.android.material.textfield.TextInputEditText shaInput = new com.google.android.material.textfield.TextInputEditText(shaLayout.getContext());
        shaInput.setSingleLine(true);
        shaInput.setText(prefs.getString("sha256", ""));
        shaLayout.addView(shaInput);
        android.widget.LinearLayout form = new android.widget.LinearLayout(this);
        form.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = dp(24);
        form.setPadding(pad, dp(8), pad, 0);
        form.addView(urlLayout);
        form.addView(shaLayout);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Download OpenJDK 17")
                .setMessage("The ZIP must contain a Termux-compatible JDK with bin/javac and lib. It is verified, then replaces the managed JDK.")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Download", (dialog, which) -> {
                    String url = urlInput.getText() == null ? "" : urlInput.getText().toString().trim();
                    String sha = shaInput.getText() == null ? "" : shaInput.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
                    if (!url.startsWith("https://")) {
                        setBusy(false, "Enter an HTTPS link to a JDK 17 ZIP.");
                        return;
                    }
                    if (!sha.isEmpty() && !sha.matches("[a-f0-9]{64}")) {
                        setBusy(false, "The SHA-256 value must be 64 hexadecimal characters.");
                        return;
                    }
                    prefs.edit().putString("url", url).putString("sha256", sha).apply();
                    downloadJdk(url, sha);
                }).show();
    }

    private void downloadJdk(String address, String expectedSha) {
        if (operationInProgress) return;
        setBusy(true, "Downloading OpenJDK 17…", false);
        new Thread(() -> {
            File archive = new File(getCacheDir(), "openjdk17.zip.part");
            boolean globalLoadingStarted = false;
            try {
                URL current = new URL(address);
                HttpURLConnection connection = null;
                for (int redirects = 0; redirects <= 5; redirects++) {
                    if (!"https".equalsIgnoreCase(current.getProtocol())) throw new SecurityException("The JDK download must use HTTPS.");
                    connection = (HttpURLConnection) current.openConnection();
                    connection.setConnectTimeout(20000);
                    connection.setReadTimeout(30000);
                    connection.setInstanceFollowRedirects(false);
                    connection.setRequestProperty("User-Agent", "SketchwareNeo/NativeToolManager");
                    int status = connection.getResponseCode();
                    if (status >= 300 && status < 400) {
                        String location = connection.getHeaderField("Location");
                        connection.disconnect();
                        if (location == null || location.isEmpty()) throw new IllegalStateException("The server redirected without a destination.");
                        current = new URL(current, location);
                        connection = null;
                        continue;
                    }
                    if (status != HttpURLConnection.HTTP_OK) {
                        connection.disconnect();
                        throw new IllegalStateException("JDK download returned HTTP " + status + ".");
                    }
                    break;
                }
                if (connection == null) throw new IllegalStateException("Too many redirects while downloading the JDK.");
                final long limit = 600L * 1024L * 1024L;
                java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
                try {
                    long length = connection.getContentLengthLong();
                    if (length > limit) throw new IllegalStateException("The JDK ZIP exceeds the 600 MB download limit.");
                    try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(archive)) {
                        byte[] buffer = new byte[65536];
                        long total = 0;
                        int count;
                        int lastPercent = -1;
                        while ((count = input.read(buffer)) != -1) {
                            total += count;
                            if (total > limit) throw new IllegalStateException("The JDK ZIP exceeds the 600 MB download limit.");
                            output.write(buffer, 0, count);
                            digest.update(buffer, 0, count);
                            if (length > 0) {
                                int percent = (int) (total * 100 / length);
                                if (percent != lastPercent) {
                                    lastPercent = percent;
                                    final int shown = percent;
                                    final long done = total;
                                    runOnUiThread(() -> {
                                        if (!isUsable()) return;
                                        binding.progress.setIndeterminate(false);
                                        binding.progress.setProgressCompat(shown, true);
                                        BuildToolsUi.setTextAnimated(binding.summary, "Downloading OpenJDK 17… " + shown + "% (" + (done / 1048576L) + " MB)");
                                    });
                                }
                            }
                        }
                        output.getFD().sync();
                    }
                } finally {
                    connection.disconnect();
                }
                StringBuilder actual = new StringBuilder();
                for (byte value : digest.digest()) actual.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
                if (!expectedSha.isEmpty() && !expectedSha.equals(actual.toString())) {
                    throw new SecurityException("The downloaded JDK does not match the SHA-256 you entered. Nothing was installed.");
                }
                String archiveReport = NativeToolStore.analyzeJdkArchive(archive);
                if (archiveReport == null || !archiveReport.startsWith("The ZIP structure contains bin/javac, bin/java and lib/")) {
                    throw new IllegalArgumentException(archiveReport == null
                            ? "The downloaded file is not a supported OpenJDK 17 ZIP."
                            : archiveReport);
                }
                globalLoadingStarted = true;
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(true, "Extracting and verifying OpenJDK 17…", true);
                    binding.progress.setIndeterminate(true);
                });
                try (InputStream input = new FileInputStream(archive)) {
                    NativeToolStore.importJdkArchive(getApplicationContext(), input);
                }
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false, "OpenJDK 17 downloaded, verified and installed. SHA-256: " + actual.substring(0, 16) + "…", true);
                    refreshAll();
                });
            } catch (Exception error) {
                String detail = error.getMessage() == null ? "JDK download failed." : error.getMessage();
                String diagnosis = NativeToolStore.analyzeJdkArchive(archive);
                if (diagnosis != null && !diagnosis.isBlank() && archive.isFile()) detail += "\n\nArchive analysis: " + diagnosis;
                final String diagnosticMessage = detail;
                final boolean hideGlobalLoading = globalLoadingStarted;
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false, diagnosticMessage, hideGlobalLoading);
                });
            } finally {
                archive.delete();
            }
        }, "JdkDownload").start();
    }

    private void chooseJdkImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        startActivityForResult(intent, REQUEST_JDK_IMPORT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQUEST_GRADLE_IMPORT && pendingGradleVersion != null) {
            String version = pendingGradleVersion;
            pendingGradleVersion = null;
            runArchiveImport(uri, version, false);
        } else if (requestCode == REQUEST_JDK_IMPORT) {
            runArchiveImport(uri, null, true);
        }
    }

    private void downloadGradle(String version) {
        if (operationInProgress) return;
        setBusy(true, "Downloading Gradle " + version + " from services.gradle.org…");
        new Thread(() -> {
            File archive = new File(getCacheDir(), "gradle-" + version + ".zip.part");
            try {
                URL url = new URL("https://services.gradle.org/distributions/gradle-" + version + "-bin.zip");
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(60000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", "SketchwareNeo/NativeToolManager");
                try {
                    connection.connect();
                    int status = connection.getResponseCode();
                    if (status != HttpURLConnection.HTTP_OK) {
                        throw new IllegalStateException("Gradle download returned HTTP " + status + ".");
                    }
                    long length = connection.getContentLengthLong();
                    if (length > 350L * 1024L * 1024L) {
                        throw new IllegalStateException("The Gradle ZIP exceeds the 350 MB download limit.");
                    }
                    try (InputStream input = connection.getInputStream();
                         FileOutputStream output = new FileOutputStream(archive)) {
                        byte[] buffer = new byte[65536];
                        long total = 0;
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            total += count;
                            if (total > 350L * 1024L * 1024L) {
                                throw new IllegalStateException("The Gradle ZIP exceeds the 350 MB download limit.");
                            }
                            output.write(buffer, 0, count);
                        }
                        output.getFD().sync();
                    }
                } finally {
                    connection.disconnect();
                }
                try (InputStream input = new FileInputStream(archive)) {
                    NativeToolStore.installGradleArchive(getApplicationContext(), input, version);
                }
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false, "Gradle " + version + " installed and validated.");
                    renderGradleVersions();
                });
            } catch (Exception error) {
                archive.delete();
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false, error.getMessage() == null ? "Gradle download failed." : error.getMessage());
                });
            } finally {
                archive.delete();
            }
        }, "GradleDistributionDownload").start();
    }

    private void runArchiveImport(Uri uri, String gradleVersion, boolean jdk) {
        if (operationInProgress) return;
        setBusy(true, jdk ? "Importing OpenJDK 17…" : "Importing Gradle " + gradleVersion + "…");
        new Thread(() -> {
            String success;
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) throw new IllegalStateException("Could not open the selected archive.");
                if (jdk) {
                    NativeToolStore.importJdkArchive(getApplicationContext(), input);
                    success = "OpenJDK 17 imported and its javac executable passed the version check.";
                } else {
                    NativeToolStore.installGradleArchive(getApplicationContext(), input, gradleVersion);
                    success = "Gradle " + gradleVersion + " imported and its installation layout validated.";
                }
                final String message = success;
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false, message);
                    refreshAll();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false, error.getMessage() == null ? "Archive import failed." : error.getMessage());
                });
            }
        }, jdk ? "JdkArchiveImport" : "GradleArchiveImport").start();
    }

    private void validateCustomJdkPath() {
        if (operationInProgress) return;
        String value = binding.jdkPath.getText() == null ? "" : binding.jdkPath.getText().toString().trim();
        if (value.isEmpty()) {
            binding.jdkPath.setError("Enter an absolute javac path");
            return;
        }
        File javac = new File(value);
        if (!javac.isAbsolute()) {
            binding.jdkPath.setError("Enter an absolute path");
            return;
        }
        binding.validateJdkPath.setEnabled(false);
        k();
        BuildToolsUi.setTextAnimated(binding.jdkPathStatus, "Validating javac…");
        new Thread(() -> {
            String result;
            boolean valid = false;
            try {
                result = NativeToolStore.getJavacVersion(javac);
                valid = isOpenJdk17(result);
                if (!valid) result = "Unsupported compiler: " + result + " · OpenJDK 17 is required.";
            } catch (Exception error) {
                result = error.getMessage() == null ? "The selected JDK could not be validated." : error.getMessage();
            }
            final boolean success = valid;
            final String message = result;
            runOnUiThread(() -> {
                if (!isUsable()) return;
                binding.validateJdkPath.setEnabled(true);
                BuildToolsUi.setTextAnimated(binding.jdkPathStatus, message);
                h();
                if (success) {
                    NativeToolStore.setSelectedJavac(this, javac.getAbsolutePath());
                    BuildToolsUi.setTextAnimated(binding.jdkStatus, "Selected JDK: " + javac.getAbsolutePath() + "\n" + message);
                }
            });
        }, "CustomJdkValidation").start();
    }

    private void confirmDeleteGradle(String version) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Gradle " + version + "?")
                .setMessage("The current default target cannot be deleted. Projects using this distribution will need it imported or downloaded again.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    setBusy(true, "Removing Gradle " + version + "…");
                    new Thread(() -> {
                        try {
                            NativeToolStore.deleteGradle(getApplicationContext(), version);
                            runOnUiThread(() -> {
                                if (!isUsable()) return;
                                setBusy(false, "Gradle " + version + " removed.");
                                renderGradleVersions();
                            });
                        } catch (Exception error) {
                            runOnUiThread(() -> {
                                if (!isUsable()) return;
                                setBusy(false, error.getMessage() == null ? "Could not delete Gradle." : error.getMessage());
                                showError("Could not delete Gradle", error);
                            });
                        }
                    }, "GradleRemoval").start();
                })
                .show();
    }

    private void confirmDeleteJdk() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Remove managed OpenJDK 17?")
                .setMessage("This removes only files/native/jdk. It will not delete external JDK installations. The managed JDK cannot be removed while the custom javac path points inside it.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    setBusy(true, "Removing managed OpenJDK 17…");
                    new Thread(() -> {
                        try {
                            NativeToolStore.deleteManagedJdk(getApplicationContext());
                            runOnUiThread(() -> {
                                if (!isUsable()) return;
                                setBusy(false, "Managed OpenJDK 17 removed.");
                                refreshJdkStatus();
                            });
                        } catch (Exception error) {
                            runOnUiThread(() -> {
                                if (!isUsable()) return;
                                setBusy(false, error.getMessage() == null ? "Could not remove JDK." : error.getMessage());
                                showError("Could not remove JDK", error);
                            });
                        }
                    }, "JdkRemoval").start();
                })
                .show();
    }

    private void setBusy(boolean busy, String message) {
        setBusy(busy, message, true);
    }

    private void setBusy(boolean busy, String message, boolean useGlobalLoading) {
        operationInProgress = busy;
        if (useGlobalLoading) {
            if (busy) k(); else h();
        }
        if (binding == null) return;
        binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.progress.setIndeterminate(true);
        if (message != null) BuildToolsUi.setTextAnimated(binding.summary, message);
        binding.downloadGradle.setEnabled(!busy);
        binding.importGradle.setEnabled(!busy);
        binding.importJdk.setEnabled(!busy);
        binding.downloadJdk.setEnabled(!busy);
        binding.validateJdkPath.setEnabled(!busy);
        binding.resetJdkPath.setEnabled(!busy);
        binding.deleteJdk.setEnabled(!busy && NativeToolStore.getBundledJavac(this).isFile());
        binding.openAapt2.setEnabled(!busy);
        binding.openSdk.setEnabled(!busy);
        setViewTreeEnabled(binding.gradleList, !busy);
        setViewTreeEnabled(binding.agpList, !busy);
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

    private void showError(String title, Exception error) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(error.getMessage() == null ? "The operation could not be completed." : error.getMessage())
                .setPositiveButton("OK", null)
                .show();
    }

    private boolean isOpenJdk17(String version) {
        return version != null && version.matches("(?is).*\\bjavac\\s+17(?:[.+-]|\\s|$).*");
    }

    private boolean isUsable() {
        return binding != null && !isFinishing() && !isDestroyed();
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
