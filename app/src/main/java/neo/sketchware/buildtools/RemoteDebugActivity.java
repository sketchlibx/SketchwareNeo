package neo.sketchware.buildtools;

import androidx.transition.AutoTransition;
import androidx.transition.TransitionManager;
import android.content.Intent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import mod.khaled.logcat.LogReaderActivity;
import pro.sketchware.R;
import pro.sketchware.databinding.ActivityRemoteDebugBinding;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;

public class RemoteDebugActivity extends BaseAppCompatActivity {
    private static final String CONNECT_SERVICE = "_adb-tls-connect._tcp.";
    private static final String PAIR_SERVICE = "_adb-tls-pairing._tcp.";

    private ActivityRemoteDebugBinding binding;
    private NsdManager nsdManager;
    private NsdManager.DiscoveryListener connectDiscovery;
    private NsdManager.DiscoveryListener pairingDiscovery;
    private boolean connectDiscoveryStarted;
    private boolean pairingDiscoveryStarted;
    private boolean busy;
    private boolean updatingRemoteRunSwitch;
    private boolean deviceOnline;
    private final AtomicInteger deviceStatusGeneration = new AtomicInteger();
    private String scId;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private String pendingPairedHost;
    private long pendingPairDeadline;
    private final Runnable pendingConnectPoll = new Runnable() {
        @Override public void run() {
            if (pendingPairedHost == null || binding == null || isFinishing()) return;
            for (Endpoint endpoint : endpoints.values()) {
                if (!endpoint.pairing && endpoint.host.equals(pendingPairedHost)) {
                    pendingPairedHost = null;
                    connect(endpoint.host, endpoint.port);
                    return;
                }
            }
            if (System.currentTimeMillis() >= pendingPairDeadline) {
                pendingPairedHost = null;
                SketchwareUtil.toast("Device paired. Enter the separate connection port shown on the Wireless debugging screen.");
                if (binding != null) binding.connectionPort.requestFocus();
                return;
            }
            mainHandler.postDelayed(this, 500L);
        }
    };
    private final Map<String, Endpoint> endpoints = new LinkedHashMap<>();

    private static final class Endpoint {
        final String name;
        final String host;
        final int port;
        final boolean pairing;
        Endpoint(String name, String host, int port, boolean pairing) {
            this.name = name;
            this.host = host;
            this.port = port;
            this.pairing = pairing;
        }
        String key() { return (pairing ? "pair:" : "connect:") + host + ":" + port; }
    }

    @Override
    public void onCreate(Bundle state) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(state);
        binding = ActivityRemoteDebugBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        BuildToolsUi.reveal(binding.getRoot());
        scId = getIntent().getStringExtra("sc_id");
        nsdManager = (NsdManager) getSystemService(Context.NSD_SERVICE);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.searchAgain.setOnClickListener(v -> restartDiscovery());
        binding.advancedHeader.setOnClickListener(v -> {
            boolean expand = binding.advancedContent.getVisibility() != View.VISIBLE;
            TransitionManager.beginDelayedTransition(binding.content, new AutoTransition().setDuration(220L));
            binding.advancedContent.setVisibility(expand ? View.VISIBLE : View.GONE);
            binding.advancedChevron.animate().rotation(expand ? 180f : 0f).setDuration(220L).start();
        });
        binding.connectButton.setOnClickListener(v -> connectManual());
        binding.pairButton.setOnClickListener(v -> showPairDialog(
                text(binding.hostAddress), -1, ""));
        binding.openLogcat.setOnClickListener(v -> openLogcat());
        boolean hasProject = scId != null && !scId.trim().isEmpty();
        binding.remoteRunSwitch.setVisibility(hasProject ? View.VISIBLE : View.GONE);
        binding.remoteRunNote.setVisibility(hasProject ? View.VISIBLE : View.GONE);
        if (hasProject) {
            binding.remoteRunSwitch.setChecked(RemoteAdbManager.isRemoteRunEnabled(this, scId));
            binding.remoteRunSwitch.setOnCheckedChangeListener((button, checked) -> {
                RemoteAdbManager.setRemoteRunEnabled(this, scId, checked);
                if (!updatingRemoteRunSwitch) {
                    SketchwareUtil.toast(checked
                            ? "This project's builds will be installed on the selected wireless device."
                            : "Remote install is disabled for this project.");
                }
            });
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.toolbar.setPadding(binding.toolbar.getPaddingLeft(), bars.top,
                    binding.toolbar.getPaddingRight(), binding.toolbar.getPaddingBottom());
            binding.toolbar.getLayoutParams().height = dp(64) + bars.top;
            binding.content.setPadding(dp(16), dp(10), dp(16), bars.bottom + dp(24));
            return WindowInsetsCompat.CONSUMED;
        });
        refreshSelectedDevice();
        showNearbyEmpty("Search for the test device's wireless debugging service.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        startDiscovery();
        refreshSelectedDevice();
    }

    @Override
    protected void onPause() {
        stopDiscovery();
        super.onPause();
    }

    @Override
    public void onDestroy() {
        deviceStatusGeneration.incrementAndGet();
        stopDiscovery();
        mainHandler.removeCallbacks(pendingConnectPoll);
        pendingPairedHost = null;
        binding = null;
        super.onDestroy();
    }

    private void startDiscovery() {
        if (nsdManager == null || binding == null) {
            showNearbyEmpty("Network service discovery is not available on this device.");
            return;
        }
        stopDiscovery();
        endpoints.clear();
        renderEndpoints();
        connectDiscovery = createDiscoveryListener(false);
        pairingDiscovery = createDiscoveryListener(true);
        try {
            nsdManager.discoverServices(CONNECT_SERVICE, NsdManager.PROTOCOL_DNS_SD, connectDiscovery);
            connectDiscoveryStarted = true;
        } catch (Exception error) {
            showNearbyEmpty("Could not search for connect services: " + safeMessage(error));
        }
        try {
            nsdManager.discoverServices(PAIR_SERVICE, NsdManager.PROTOCOL_DNS_SD, pairingDiscovery);
            pairingDiscoveryStarted = true;
        } catch (Exception error) {
            // Some Android NSD implementations permit only one active discovery listener.
            if (!connectDiscoveryStarted) showNearbyEmpty("Could not search for pairing services: " + safeMessage(error));
        }
        binding.discoveryHelp.setText("Connect both devices to the same Wi-Fi network or hotspot. On the test device (Android 11+), open Developer options → Wireless debugging → Pair device with pairing code and keep the dialog open.");
    }

    private NsdManager.DiscoveryListener createDiscoveryListener(boolean pairing) {
        return new NsdManager.DiscoveryListener() {
            @Override public void onDiscoveryStarted(String serviceType) { }
            @Override public void onServiceFound(NsdServiceInfo serviceInfo) {
                if (nsdManager == null) return;
                try {
                    nsdManager.resolveService(serviceInfo, new NsdManager.ResolveListener() {
                        @Override public void onResolveFailed(NsdServiceInfo service, int errorCode) { }
                        @Override public void onServiceResolved(NsdServiceInfo service) {
                            InetAddress address = service.getHost();
                            if (address == null || binding == null) return;
                            Endpoint endpoint = new Endpoint(service.getServiceName(),
                                    address.getHostAddress(), service.getPort(), pairing);
                            runOnUiThread(() -> {
                                if (binding == null) return;
                                endpoints.put(endpoint.key(), endpoint);
                                renderEndpoints();
                                if (!endpoint.pairing) mainHandler.removeCallbacks(pendingConnectPoll);
                                attemptPendingConnection();
                            });
                        }
                    });
                } catch (Exception ignored) { }
            }
            @Override public void onServiceLost(NsdServiceInfo serviceInfo) {
                if (binding == null) return;
                runOnUiThread(() -> {
                    String name = serviceInfo.getServiceName();
                    endpoints.entrySet().removeIf(entry -> entry.getValue().name.equals(name)
                            && entry.getValue().pairing == pairing);
                    renderEndpoints();
                });
            }
            @Override public void onStopDiscoveryFailed(String serviceType, int errorCode) { }
            @Override public void onStartDiscoveryFailed(String serviceType, int errorCode) {
                try { nsdManager.stopServiceDiscovery(this); } catch (Exception ignored) { }
                runOnUiThread(() -> showNearbyEmpty("Nearby search failed. Use Advanced connection with the IP address and port shown on the test device."));
            }
            @Override public void onDiscoveryStopped(String serviceType) { }
        };
    }

    private void stopDiscovery() {
        if (nsdManager == null) return;
        if (connectDiscoveryStarted && connectDiscovery != null) {
            try { nsdManager.stopServiceDiscovery(connectDiscovery); } catch (Exception ignored) { }
        }
        if (pairingDiscoveryStarted && pairingDiscovery != null) {
            try { nsdManager.stopServiceDiscovery(pairingDiscovery); } catch (Exception ignored) { }
        }
        connectDiscoveryStarted = false;
        pairingDiscoveryStarted = false;
        connectDiscovery = null;
        pairingDiscovery = null;
    }

    private void restartDiscovery() {
        if (busy) return;
        showNearbyEmpty("Searching again…");
        startDiscovery();
    }

    private void attemptPendingConnection() {
        if (pendingPairedHost == null || busy || binding == null) return;
        for (Endpoint endpoint : endpoints.values()) {
            if (!endpoint.pairing && endpoint.host.equals(pendingPairedHost)) {
                mainHandler.removeCallbacks(pendingConnectPoll);
                pendingPairedHost = null;
                binding.hostAddress.setText(endpoint.host);
                binding.connectionPort.setText(String.valueOf(endpoint.port));
                connect(endpoint.host, endpoint.port);
                return;
            }
        }
        mainHandler.removeCallbacks(pendingConnectPoll);
        mainHandler.postDelayed(pendingConnectPoll, 500L);
    }

    private void renderEndpoints() {
        if (binding == null) return;
        TransitionManager.beginDelayedTransition(binding.content, new AutoTransition().setDuration(200L));
        binding.nearbyDevices.removeAllViews();
        binding.nearbyEmpty.setVisibility(endpoints.isEmpty() ? View.VISIBLE : View.GONE);
        for (Endpoint endpoint : new ArrayList<>(endpoints.values())) {
            MaterialCardView card = new MaterialCardView(this);
            card.setRadius(dp(18));
            card.setCardElevation(0);
            card.setStrokeWidth(0);
            card.setCardBackgroundColor(ThemeUtils.getColor(this, R.attr.colorSurfaceContainerLow));
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(10), dp(12));
            card.addView(row);

            LinearLayout details = new LinearLayout(this);
            details.setOrientation(LinearLayout.VERTICAL);
            row.addView(details, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = new TextView(this);
            title.setText("Android test device");
            title.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurface));
            title.setTextSize(14);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            details.addView(title);
            TextView subtitle = new TextView(this);
            subtitle.setText((endpoint.pairing ? "Pairing service" : "Wireless debugging enabled")
                    + " · " + endpoint.host + ":" + endpoint.port);
            subtitle.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurfaceVariant));
            subtitle.setTextSize(12);
            LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
            subParams.topMargin = dp(3);
            details.addView(subtitle, subParams);

            MaterialButton action = new MaterialButton(this);
            action.setText(endpoint.pairing ? "Pair" : "Connect");
            action.setTextSize(12);
            action.setMinWidth(dp(84));
            action.setOnClickListener(v -> {
                binding.hostAddress.setText(endpoint.host);
                if (!endpoint.pairing) {
                    binding.connectionPort.setText(String.valueOf(endpoint.port));
                    connect(endpoint.host, endpoint.port);
                } else {
                    showPairDialog(endpoint.host, endpoint.port, "");
                }
            });
            row.addView(action);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
            cardParams.bottomMargin = dp(8);
            binding.nearbyDevices.addView(card, cardParams);
        }
        BuildToolsUi.reveal(binding.nearbyDevices);
    }

    private void showNearbyEmpty(String message) {
        if (binding == null) return;
        binding.nearbyEmpty.setVisibility(endpoints.isEmpty() ? View.VISIBLE : View.GONE);
        binding.nearbyEmpty.setText(message);
    }

    private void connectManual() {
        String host = text(binding.hostAddress);
        int port = parsePort(text(binding.connectionPort));
        connect(host, port);
    }

    private void connect(String host, int port) {
        if (busy) return;
        runOperation("Connecting to " + host + ":" + port + "…", () ->
                RemoteAdbManager.connect(getApplicationContext(), host, port), result -> {
                    if (scId != null && !scId.trim().isEmpty()) {
                        RemoteAdbManager.setRemoteRunEnabled(this, scId, true);
                        updatingRemoteRunSwitch = true;
                        binding.remoteRunSwitch.setChecked(true);
                        updatingRemoteRunSwitch = false;
                    }
                    refreshSelectedDevice();
                    SketchwareUtil.toast("Connected to " + RemoteAdbManager.getSelectedDeviceName(this)
                            + ". The next debug build will install and launch on this device.");
                });
    }

    private void showPairDialog(String host, int suggestedPort, String suggestedCode) {
        if (busy) return;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int horizontal = dp(22);
        form.setPadding(horizontal, dp(8), horizontal, 0);

        TextInputLayout portLayout = new TextInputLayout(this);
        portLayout.setHint("Pairing port");
        portLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText portInput = new TextInputEditText(portLayout.getContext());
        portInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        portInput.setSingleLine(true);
        if (suggestedPort > 0) portInput.setText(String.valueOf(suggestedPort));
        portLayout.addView(portInput);
        form.addView(portLayout);

        TextInputLayout codeLayout = new TextInputLayout(this);
        codeLayout.setHint("Six-digit pairing code");
        codeLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText codeInput = new TextInputEditText(codeLayout.getContext());
        codeInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        codeInput.setSingleLine(true);
        if (suggestedCode != null && !suggestedCode.isEmpty()) codeInput.setText(suggestedCode);
        codeLayout.addView(codeInput);
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(-1, -2);
        codeParams.topMargin = dp(10);
        form.addView(codeLayout, codeParams);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Pair test device")
                .setMessage("Keep the pairing dialog open on the Android test device while entering its code here.")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Pair", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int port = parsePort(portInput.getText() == null ? "" : portInput.getText().toString());
            String code = codeInput.getText() == null ? "" : codeInput.getText().toString();
            try {
                validateManualHost(host);
                if (port <= 0) throw new IllegalArgumentException("Enter the pairing port shown in Wireless debugging.");
                if (!code.replaceAll("\\s", "").matches("[0-9]{6}")) throw new IllegalArgumentException("Enter the six-digit pairing code.");
            } catch (Exception error) {
                codeLayout.setError(error.getMessage());
                return;
            }
            dialog.dismiss();
            runOperation("Pairing with " + host + ":" + port + "…", () ->
                    RemoteAdbManager.pair(getApplicationContext(), host, port, code), result -> {
                        pendingPairedHost = host;
                        pendingPairDeadline = System.currentTimeMillis() + 15000L;
                        binding.deviceSubtitle.setText("Paired successfully. Finding the separate connection service…");
                        attemptPendingConnection();
                    });
        }));
        dialog.show();
    }

    private void validateManualHost(String host) {
        if (host == null || host.trim().isEmpty() || host.contains(" ") || host.contains("/")) {
            throw new IllegalArgumentException("Enter the test device IP address above first.");
        }
    }

    private interface Work { RemoteAdbManager.CommandResult run() throws Exception; }
    private interface Success { void onSuccess(RemoteAdbManager.CommandResult result); }

    private void runOperation(String message, Work work, Success success) {
        if (busy || binding == null) return;
        setBusy(true, message);
        new Thread(() -> {
            try {
                RemoteAdbManager.CommandResult result = work.run();
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false, null);
                    success.onSuccess(result);
                });
            } catch (Exception error) {
                String failure = safeMessage(error);
                runOnUiThread(() -> {
                    if (!isUsable()) return;
                    setBusy(false, null);
                    refreshSelectedDevice();
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Wireless debugging failed")
                            .setMessage(failure)
                            .setPositiveButton("OK", null)
                            .show();
                });
            }
        }, "RemoteAdbOperation").start();
    }

    private void openLogcat() {
        String serial = RemoteAdbManager.getSelectedDevice(this);
        if (serial.isEmpty() || !deviceOnline) {
            SketchwareUtil.toastError("The wireless device is offline. Reconnect it before opening Logcat.");
            refreshSelectedDevice();
            return;
        }
        runOperation("Reading recent device Logcat…", () -> new RemoteAdbManager.CommandResult(true, 0,
                RemoteAdbManager.getRecentLogcat(getApplicationContext(), serial)), result -> {
            Intent intent = new Intent(this, LogReaderActivity.class);
            intent.putExtra(LogReaderActivity.EXTRA_INITIAL_DEVICE_LOGCAT, result.output);
            intent.putExtra(LogReaderActivity.EXTRA_DEVICE_NAME, RemoteAdbManager.getSelectedDeviceName(this));
            intent.putExtra("project_package", "");
            startActivity(intent);
        });
    }

    private void refreshSelectedDevice() {
        if (binding == null) return;
        String serial = RemoteAdbManager.getSelectedDevice(this);
        int generation = deviceStatusGeneration.incrementAndGet();
        if (serial == null || serial.isEmpty()) {
            deviceOnline = false;
            BuildToolsUi.setTextAnimated(binding.deviceStatus, "No device selected");
            BuildToolsUi.setTextAnimated(binding.deviceSubtitle, "Choose a nearby device below to pair or connect.");
            binding.openLogcat.setEnabled(false);
            return;
        }
        deviceOnline = false;
        binding.openLogcat.setEnabled(false);
        BuildToolsUi.setTextAnimated(binding.deviceStatus, RemoteAdbManager.getSelectedDeviceName(this));
        BuildToolsUi.setTextAnimated(binding.deviceSubtitle, "Checking ADB connection…\n" + serial);
        Context app = getApplicationContext();
        new Thread(() -> {
            boolean online = RemoteAdbManager.isDeviceOnline(app, serial);
            mainHandler.post(() -> {
                if (!isUsable() || generation != deviceStatusGeneration.get()) return;
                String currentSerial = RemoteAdbManager.getSelectedDevice(this);
                if (!serial.equals(currentSerial)) return;
                deviceOnline = online;
                if (online) {
                    BuildToolsUi.setTextAnimated(binding.deviceSubtitle, "Online · Wireless ADB\n" + serial + " · server port 5038");
                } else {
                    BuildToolsUi.setTextAnimated(binding.deviceSubtitle, "Saved device · Offline or unreachable\nReconnect from this screen to restore Logcat and remote install.");
                }
                binding.openLogcat.setEnabled(online && !busy);
            });
        }, "RemoteAdbStatusCheck").start();
    }

    private void setBusy(boolean value, String message) {
        busy = value;
        if (value) k(); else h();
        if (binding == null) return;
        binding.progress.setVisibility(value ? View.VISIBLE : View.GONE);
        binding.progress.setIndeterminate(true);
        binding.connectButton.setEnabled(!value);
        binding.pairButton.setEnabled(!value);
        binding.searchAgain.setEnabled(!value);
        binding.openLogcat.setEnabled(!value && deviceOnline);
        if (message != null) BuildToolsUi.setTextAnimated(binding.deviceSubtitle, message);
    }

    private boolean isUsable() { return binding != null && !isFinishing() && !isDestroyed(); }
    private String text(TextInputEditText edit) { return edit.getText() == null ? "" : edit.getText().toString().trim(); }
    private int parsePort(String value) {
        try {
            int port = Integer.parseInt(value.trim());
            return port >= 1 && port <= 65535 ? port : -1;
        } catch (Exception ignored) { return -1; }
    }
    private String safeMessage(Throwable error) {
        return error.getMessage() == null || error.getMessage().trim().isEmpty()
                ? error.getClass().getSimpleName() : error.getMessage();
    }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
