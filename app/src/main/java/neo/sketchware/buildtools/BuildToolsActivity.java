package neo.sketchware.buildtools;

import android.content.Intent;
import android.os.Bundle;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import mod.hey.studios.activity.managers.cpp.NativeToolsActivity;
import pro.sketchware.databinding.ActivityBuildToolsBinding;

public class BuildToolsActivity extends BaseAppCompatActivity {
    private ActivityBuildToolsBinding binding;
    private final ExecutorService statusExecutor = Executors.newSingleThreadExecutor();
    private final AtomicInteger statusGeneration = new AtomicInteger();
    private boolean hasLoadedStatus;

    @Override
    public void onCreate(Bundle state) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(state);
        binding = ActivityBuildToolsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        BuildToolsUi.reveal(binding.getRoot());

        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.sdkButton.setOnClickListener(view ->
                startActivity(new Intent(this, AndroidSdkManagerActivity.class)));
        binding.aaptButton.setOnClickListener(view ->
                startActivity(new Intent(this, Aapt2ManagerActivity.class)));
        binding.compilerButton.setOnClickListener(view ->
                startActivity(new Intent(this, NativeToolManagerActivity.class)
                        .putExtra(NativeToolManagerActivity.EXTRA_MODE, NativeToolManagerActivity.MODE_JAVA_COMPILER)));
        binding.runtimeButton.setOnClickListener(view ->
                startActivity(new Intent(this, NativeToolManagerActivity.class)));
        binding.toolchainButton.setOnClickListener(view ->
                startActivity(new Intent(this, NativeToolchainActivity.class)));
        binding.wirelessButton.setOnClickListener(view ->
                startActivity(new Intent(this, RemoteDebugActivity.class)
                        .putExtra("sc_id", getIntent().getStringExtra("sc_id"))));

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.toolbar.setPadding(
                    binding.toolbar.getPaddingLeft(), bars.top,
                    binding.toolbar.getPaddingRight(), binding.toolbar.getPaddingBottom());
            binding.toolbar.getLayoutParams().height = dp(64) + bars.top;
            binding.content.setPadding(dp(16), dp(12), dp(16), bars.bottom + dp(24));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) refreshStatus();
    }

    private void refreshStatus() {
        if (binding == null) return;
        if (!hasLoadedStatus) k();
        int generation = statusGeneration.incrementAndGet();
        android.content.Context app = getApplicationContext();
        String scId = getIntent().getStringExtra("sc_id");
        statusExecutor.execute(() -> {
            try {
            List<Integer> installed = AndroidSdkPlatformManager.getInstalledApiLevels();
            String sdkStatus = installed.isEmpty()
                    ? "No valid Android SDK platform installed. Install API 36 to build new projects."
                    : "Installed API levels: " + join(installed) + "\nStorage: files/libs/android-[API].jar";
            boolean api36 = AndroidSdkPlatformManager.isPlatformInstalled(36);
            boolean aaptReady = Aapt2BinaryManager.isInstalled(app);
            String aaptStatus = Aapt2BinaryManager.getStatusSummary(app)
                    + (aaptReady ? "\nRuntime copy: " + Aapt2BinaryManager.getDestination(app).getAbsolutePath()
                    : "\nA compatible runtime copy will be staged when the project is built.");
            boolean jdkReady = NativeToolStore.getBundledJavac(app).isFile();
            List<String> ndk = mod.hey.studios.activity.managers.cpp.InbuiltNdkManager.listInstalledNdkVersions(app);
            boolean ndkReady = mod.hey.studios.activity.managers.cpp.InbuiltNdkManager.isNdkInstalled(app);
            String selectedDevice = RemoteAdbManager.getSelectedDevice(app);
            boolean deviceOnline = selectedDevice != null && !selectedDevice.isEmpty()
                    && RemoteAdbManager.isDeviceOnline(app, selectedDevice);
            String deviceStatus = selectedDevice == null || selectedDevice.isEmpty()
                    ? "No test device connected yet."
                    : deviceOnline
                    ? "Connected test device: " + RemoteAdbManager.getSelectedDeviceName(app) + " · " + selectedDevice
                    : "Saved device is offline. Reconnect it from Wireless debugging before using remote run or Logcat.";
            String wirelessStatus = (scId == null || scId.trim().isEmpty()
                    ? "Pair over Wi-Fi and connect a test device. Open Build Tools from a project to enable automatic remote run."
                    : "Pair a nearby Android device and optionally install and launch this project's debug build after each build.")
                    + "\n" + deviceStatus;
            runOnUiThread(() -> {
                if (binding == null || isFinishing() || isDestroyed() || generation != statusGeneration.get()) return;
                BuildToolsUi.setTextAnimated(binding.sdkStatus, sdkStatus);
                binding.sdkButton.setText(api36 ? "Manage platforms" : "Install API 36");
                BuildToolsUi.setTextAnimated(binding.aaptStatus, aaptStatus);
                binding.aaptButton.setText("Manage AAPT2 versions");
                BuildToolsUi.setTextAnimated(binding.compilerStatus, "Ready · Project Java is compiled on this device by the bundled Eclipse compiler (ECJ)."
                        + (jdkReady ? "\nOpenJDK 17 is installed." : "\nOpenJDK 17 is optional and not installed."));
                BuildToolsUi.setTextAnimated(binding.runtimeStatus, "Optional · Only needed for generated Gradle projects. Normal Sketchware builds do not use them.");
                BuildToolsUi.setTextAnimated(binding.toolchainStatus, ndkReady
                        ? "Ready · NDK " + String.join(", ", ndk) + " and CMake installed."
                        : "Optional · NDK and CMake are only needed for projects with C/C++ source.");
                BuildToolsUi.setTextAnimated(binding.wirelessStatus, wirelessStatus);
                hasLoadedStatus = true;
                h();
            });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (binding == null || isFinishing() || isDestroyed() || generation != statusGeneration.get()) return;
                    hasLoadedStatus = true;
                    BuildToolsUi.setTextAnimated(binding.sdkStatus, "Could not read installed Android SDK platforms.");
                    BuildToolsUi.setTextAnimated(binding.aaptStatus,
                            error.getMessage() == null ? "Build tool status is temporarily unavailable." : error.getMessage());
                    h();
                });
            }
        });
    }

    @Override
    public void onDestroy() {
        statusGeneration.incrementAndGet();
        statusExecutor.shutdownNow();
        binding = null;
        super.onDestroy();
    }

    private String join(List<Integer> values) {
        StringBuilder result = new StringBuilder();
        for (int value : values) {
            if (result.length() > 0) result.append(", ");
            result.append(value);
        }
        return result.toString();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
