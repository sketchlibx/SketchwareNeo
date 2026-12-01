package neo.sketchware.ai;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import neo.sketchware.ai.local.LocalModelManager;
import neo.sketchware.ai.local.NativeLlamaEngine;
import neo.sketchware.ai.providers.LocalProvider;
import neo.sketchware.ai.api.AiClient;
import neo.sketchware.ai.api.AiClientFactory;
import neo.sketchware.ai.api.AiException;
import neo.sketchware.ai.config.AiConfiguration;
import neo.sketchware.ai.config.AiProviderType;

import pro.sketchware.R;
import pro.sketchware.databinding.ActivityAiModelEditBinding;

public class AiModelEditActivity extends BaseAppCompatActivity {
    public static final String EXTRA_CONFIG = "config";
    public static final String EXTRA_PROVIDER_ID = "provider_id";
    public static final String EXTRA_MODEL_NAME = "model_name";

    private ActivityAiModelEditBinding binding;

    private AiModelConfig existingConfig;
    private List<String> providerIds;
    private Map<String, AiProvider> providers;
    private int cpuCores;
    private int threadLimit;
    private AiModelConfig activeTestConfig;
    private boolean testInProgress;
    private final ExecutorService modelDiscoveryExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private int modelFetchGeneration;
    private boolean modelFetchInProgress;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAiModelEditBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (getIntent().getSerializableExtra(EXTRA_CONFIG) instanceof AiModelConfig) {
            existingConfig = (AiModelConfig) getIntent().getSerializableExtra(EXTRA_CONFIG);
        } else {
            existingConfig = null;
        }

        boolean edit = existingConfig != null;
        binding.topAppBar.setTitle(edit ? "Edit AI Agent" : "Add AI Agent");
        binding.topAppBar.setNavigationOnClickListener(v -> finish());

        cpuCores = Math.max(1, Runtime.getRuntime().availableProcessors());
        threadLimit = cpuCores;
        binding.sliderThreads.setValueTo(threadLimit);
        providers = AiProviderRegistry.getAll();
        providerIds = new ArrayList<>(providers.keySet());

        List<String> names = new ArrayList<>();
        for (String id : providerIds) {
            names.add(providers.get(id).getProviderName());
        }

        binding.dropdownProvider.setSimpleItems(names.toArray(new String[0]));
        binding.dropdownProvider.setOnItemClickListener((p, v, position, id) -> applyProviderCapabilities(providerIds.get(position), true));
        binding.editApiKey.setOnFocusChangeListener((view, hasFocus) -> {
            if (!hasFocus) maybeAutoFetchModels();
        });
        binding.editCustomEndpoint.setOnFocusChangeListener((view, hasFocus) -> {
            if (!hasFocus) maybeAutoFetchModels();
        });

        binding.sliderTemperature.addOnChangeListener((s, value, fromUser) ->
                binding.textTemperatureValue.setText(String.format(Locale.getDefault(), "%.1f", value)));
        binding.sliderThreads.addOnChangeListener((s, value, fromUser) ->
                binding.textThreadsValue.setText(String.valueOf((int) value)));

        int initial = 0;
        if (edit) {
            binding.editDisplayName.setText(existingConfig.displayName);
            binding.editModelName.setText(existingConfig.modelName);
            binding.editApiKey.setText(existingConfig.apiKey);
            binding.editCustomEndpoint.setText(existingConfig.customEndpoint);
            binding.editMaxTokens.setText(String.valueOf(existingConfig.maxTokens));
            binding.editSystemPrompt.setText(existingConfig.systemPrompt);
            binding.checkChat.setChecked(existingConfig.enableChat);
            binding.checkBlocks.setChecked(existingConfig.enableBlocks);
            binding.checkLogic.setChecked(existingConfig.enableLogic);
            binding.checkLayouts.setChecked(existingConfig.enableLayouts);
            binding.checkCustomBlocks.setChecked(existingConfig.enableCustomBlocks);
            binding.checkErrorFix.setChecked(existingConfig.enableErrorFix);
            int found = providerIds.indexOf(existingConfig.providerId);
            if (found >= 0) {
                initial = found;
            }
        } else {
            binding.editMaxTokens.setText("4096");
            String requestedProvider = getIntent().getStringExtra(EXTRA_PROVIDER_ID);
            int requestedIndex = providerIds.indexOf(requestedProvider);
            if (requestedIndex >= 0) initial = requestedIndex;
        }

        if (!providerIds.isEmpty()) {
            binding.dropdownProvider.setText(names.get(initial), false);
            applyProviderCapabilities(providerIds.get(initial), false);
        }
        String requestedModel = getIntent().getStringExtra(EXTRA_MODEL_NAME);
        if (!TextUtils.isEmpty(requestedModel)) binding.editModelName.setText(requestedModel);

        binding.sliderTemperature.setValue(clamp((float) (edit ? existingConfig.temperature : 0.7), 0f, 2f));
        binding.textTemperatureValue.setText(String.format(Locale.getDefault(), "%.1f", binding.sliderTemperature.getValue()));

        int initialThreads = edit && existingConfig.threads > 0 ? existingConfig.threads : Math.min(4, cpuCores);
        binding.sliderThreads.setValue(clamp(initialThreads, 1, threadLimit));
        binding.textThreadsValue.setText(String.valueOf((int) binding.sliderThreads.getValue()));

        binding.buttonChooseGguf.setOnClickListener(v -> chooseGgufModel());
        binding.buttonFetchModels.setOnClickListener(v -> fetchModels());
        binding.buttonSave.setOnClickListener(v -> save());
        binding.buttonTestConnection.setOnClickListener(v -> testConnection());
        binding.buttonAdvancedOptions.setOnClickListener(v -> {
            boolean expand = binding.layoutAdvancedOptions.getVisibility() != View.VISIBLE;
            binding.layoutAdvancedOptions.setVisibility(expand ? View.VISIBLE : View.GONE);
            binding.buttonAdvancedOptions.setText(expand ? "Hide advanced options" : "Advanced options (optional)");
        });

        if (!providerIds.isEmpty() && initial >= 0 && initial < providerIds.size()) {
            AiProvider initialProvider = providers.get(providerIds.get(initial));
            if (initialProvider != null) {
                binding.providerModeGroup.check(initialProvider.isLocal()
                        ? R.id.buttonModeLocal : R.id.buttonModeCloud);
            }
        } else {
            binding.providerModeGroup.clearChecked();
            binding.buttonModeLocal.setEnabled(false);
            binding.buttonModeCloud.setEnabled(false);
        }
        binding.buttonModeLocal.setOnClickListener(v -> selectProviderType(true));
        binding.buttonModeCloud.setOnClickListener(v -> selectProviderType(false));
    }

    private void applyProviderCapabilities(String providerId, boolean userSelected) {
        AiProvider provider = providers.get(providerId);
        if (provider == null) return;

        boolean endpoint = provider.requiresCustomEndpoint();
        boolean nativeModel = provider.requiresLocalModelSelection();
        binding.layoutCustomEndpoint.setVisibility(endpoint ? View.VISIBLE : View.GONE);
        binding.textEndpointHint.setVisibility(provider.isLocal() ? View.VISIBLE : View.GONE);
        if (nativeModel) {
            binding.textEndpointHint.setText("Runs directly on this device. Import a GGUF model in Local Models, then select it here. No external server or API key is required.");
        } else if (provider.isLocal()) {
            binding.textEndpointHint.setText("Self-hosted API provider. Connect to an Ollama or OpenAI-compatible endpoint.");
        }
        binding.layoutApiKey.setVisibility(provider.requiresApiKey() ? View.VISIBLE : View.GONE);
        binding.buttonChooseGguf.setVisibility(nativeModel ? View.VISIBLE : View.GONE);
        binding.buttonFetchModels.setVisibility(nativeModel ? View.GONE : View.VISIBLE);
        binding.editModelName.setEnabled(!nativeModel);
        binding.layoutModelName.setHint(nativeModel ? "GGUF model file" : "Model");
        binding.sliderTemperature.setEnabled(provider.supportsTemperature());
        binding.layoutThreads.setVisibility(provider.supportsThreads() ? View.VISIBLE : View.GONE);
        threadLimit = nativeModel ? Math.min(4, cpuCores) : cpuCores;
        binding.sliderThreads.setValueTo(threadLimit);
        if (binding.sliderThreads.getValue() > threadLimit) binding.sliderThreads.setValue(threadLimit);

        if (endpoint && TextUtils.isEmpty(String.valueOf(binding.editCustomEndpoint.getText()))) {
            String def = provider.getDefaultEndpoint();
            if (!TextUtils.isEmpty(def)) {
                binding.editCustomEndpoint.setText(def);
                binding.editCustomEndpoint.setSelection(def.length());
            }
        }

        if (provider.isLocal() && userSelected && TextUtils.isEmpty(String.valueOf(binding.editDisplayName.getText()))) {
            binding.editDisplayName.setText(provider.requiresLocalModelSelection() ? "On-device AI" : "Local AI");
        }
        updateProviderModeSelection(provider.isLocal());
        if (userSelected) maybeAutoFetchModels();
    }

    private void updateProviderModeSelection(boolean local) {
        int selectedBackground = com.google.android.material.color.MaterialColors.getColor(binding.getRoot(), R.attr.colorPrimaryContainer);
        int selectedText = com.google.android.material.color.MaterialColors.getColor(binding.getRoot(), R.attr.colorOnPrimaryContainer);
        int idleBackground = com.google.android.material.color.MaterialColors.getColor(binding.getRoot(), R.attr.colorSurfaceContainerHigh);
        int idleText = com.google.android.material.color.MaterialColors.getColor(binding.getRoot(), R.attr.colorOnSurfaceVariant);
        binding.providerModeGroup.setSingleSelection(true);
        binding.providerModeGroup.setSelectionRequired(true);
        binding.providerModeGroup.check(local ? R.id.buttonModeLocal : R.id.buttonModeCloud);
        binding.buttonModeLocal.setBackgroundTintList(android.content.res.ColorStateList.valueOf(local ? selectedBackground : idleBackground));
        binding.buttonModeCloud.setBackgroundTintList(android.content.res.ColorStateList.valueOf(!local ? selectedBackground : idleBackground));
        binding.buttonModeLocal.setTextColor(local ? selectedText : idleText);
        binding.buttonModeCloud.setTextColor(!local ? selectedText : idleText);
    }

    private void selectProviderType(boolean local) {
        int selected = -1;
        for (int i = 0; i < providerIds.size(); i++) {
            AiProvider provider = providers.get(providerIds.get(i));
            if (provider == null || provider.isLocal() != local) continue;
            if (selected < 0 || (local && provider.requiresLocalModelSelection())) selected = i;
            if (local && provider.requiresLocalModelSelection()) break;
        }
        if (selected >= 0) {
            AiProvider provider = providers.get(providerIds.get(selected));
            binding.dropdownProvider.setText(provider.getProviderName(), false);
            applyProviderCapabilities(providerIds.get(selected), true);
            return;
        }
        AiProvider current = selectedProvider(String.valueOf(binding.dropdownProvider.getText()).trim());
        if (current != null) updateProviderModeSelection(current.isLocal());
        Toast.makeText(this, local ? "Local provider is unavailable" : "Cloud providers are unavailable", Toast.LENGTH_SHORT).show();
    }

    private void maybeAutoFetchModels() {
        if (binding == null || modelFetchInProgress) return;
        if (!TextUtils.isEmpty(String.valueOf(binding.editModelName.getText()).trim())) return;
        String providerName = String.valueOf(binding.dropdownProvider.getText()).trim();
        AiProvider selected = selectedProvider(providerName);
        if (selected == null || selected.requiresLocalModelSelection()) return;
        if (selected.requiresApiKey() && TextUtils.isEmpty(String.valueOf(binding.editApiKey.getText()).trim())) return;
        if (selected.requiresCustomEndpoint() && TextUtils.isEmpty(String.valueOf(binding.editCustomEndpoint.getText()).trim())) {
            if (!selected.isLocal()) return;
        }
        fetchModels();
    }

    private AiProvider selectedProvider(String providerName) {
        for (String id : providerIds) {
            AiProvider candidate = providers.get(id);
            if (candidate != null && candidate.getProviderName().equals(providerName)) return candidate;
        }
        return null;
    }

    private void fetchModels() {
        if (binding == null || modelFetchInProgress) return;
        String providerName = String.valueOf(binding.dropdownProvider.getText()).trim();
        AiProvider selected = selectedProvider(providerName);
        if (selected == null || selected.requiresLocalModelSelection()) return;

        String endpoint = String.valueOf(binding.editCustomEndpoint.getText()).trim();
        String key = String.valueOf(binding.editApiKey.getText()).trim();
        if (selected.requiresApiKey() && key.isEmpty()) {
            binding.layoutApiKey.setError("Enter the API key before discovering models");
            return;
        }
        if (selected.requiresCustomEndpoint() && endpoint.isEmpty() && !selected.isLocal()) {
            binding.layoutCustomEndpoint.setError("Enter the endpoint before discovering models");
            return;
        }

        modelFetchInProgress = true;
        int generation = ++modelFetchGeneration;
        binding.buttonFetchModels.setEnabled(false);
        binding.buttonFetchModels.setText("Fetching models…");

        if (selected instanceof LocalProvider) {
            LocalProvider.discoverModels(endpoint, key,
                    new LocalProvider.ModelDiscoveryCallback() {
                        @Override public void onSuccess(List<String> models) {
                            completeModelFetch(generation, models, null);
                        }
                        @Override public void onFailure(String message) {
                            completeModelFetch(generation, List.of(), message);
                        }
                    });
            return;
        }

        AiConfiguration configuration = createDiscoveryConfiguration(selected.getProviderId(), key, endpoint);
        if (configuration == null) {
            completeModelFetch(generation, List.of(), "Model discovery is not supported for this provider.");
            return;
        }
        modelDiscoveryExecutor.execute(() -> {
            List<String> models = List.of();
            String failure = null;
            try {
                AiClient client = AiClientFactory.create(configuration);
                models = client.fetchModels();
                if (models.isEmpty()) failure = "The provider did not return any available models.";
            } catch (AiException | RuntimeException error) {
                failure = error.getMessage() == null ? "Could not fetch models from this provider." : error.getMessage();
            }
            List<String> result = models;
            String message = failure;
            mainHandler.post(() -> completeModelFetch(generation, result, message));
        });
    }

    private AiConfiguration createDiscoveryConfiguration(String providerId, String key, String endpoint) {
        AiProviderType type;
        String baseUrl;
        switch (providerId) {
            case "openai" -> { type = AiProviderType.OPENAI; baseUrl = type.getDefaultBaseUrl(); }
            case "gemini" -> { type = AiProviderType.GEMINI; baseUrl = type.getDefaultBaseUrl(); }
            case "claude" -> { type = AiProviderType.CLAUDE; baseUrl = type.getDefaultBaseUrl(); }
            case "nvidia" -> { type = AiProviderType.NVIDIA; baseUrl = type.getDefaultBaseUrl(); }
            case "grok" -> { type = AiProviderType.CUSTOM; baseUrl = "https://api.x.ai/v1"; }
            case "deepseek" -> { type = AiProviderType.CUSTOM; baseUrl = "https://api.deepseek.com"; }
            case "custom" -> { type = AiProviderType.CUSTOM; baseUrl = normalizeModelBaseUrl(endpoint); }
            default -> { return null; }
        }
        AiConfiguration configuration = new AiConfiguration(type);
        configuration.setBaseUrl(baseUrl);
        configuration.setApiKey(key);
        return configuration;
    }

    private String normalizeModelBaseUrl(String endpoint) {
        String value = endpoint == null ? "" : endpoint.trim();
        while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        String[] suffixes = {"/v1/chat/completions", "/chat/completions", "/v1/completions", "/completions", "/models"};
        for (String suffix : suffixes) {
            if (value.endsWith(suffix)) return value.substring(0, value.length() - suffix.length());
        }
        return value;
    }

    private void completeModelFetch(int generation, List<String> models, String failure) {
        if (generation != modelFetchGeneration || binding == null || isFinishing() || isDestroyed()) return;
        modelFetchInProgress = false;
        binding.buttonFetchModels.setEnabled(true);
        binding.buttonFetchModels.setText("Fetch models");
        if (failure != null || models == null || models.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Could not fetch models")
                    .setMessage(failure == null ? "No models were returned by this endpoint." : failure)
                    .setPositiveButton("OK", null).show();
            return;
        }
        String[] choices = models.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Choose a model")
                .setItems(choices, (dialog, which) -> {
                    if (which >= 0 && which < choices.length && binding != null) {
                        binding.editModelName.setText(choices[which]);
                        binding.layoutModelName.setError(null);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void chooseGgufModel() {
        List<File> installed = LocalModelManager.installed(this);
        List<String> names = new ArrayList<>();
        for (File file : installed) if (LocalModelManager.isValidGguf(file)) names.add(file.getName());
        if (names.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("No GGUF models")
                    .setMessage("Import a GGUF model from AI Settings → Local Models first.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        String[] items = names.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Choose on-device model")
                .setItems(items, (dialog, which) -> {
                    if (which >= 0 && which < items.length) {
                        binding.editModelName.setText(items[which]);
                        binding.layoutModelName.setError(null);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private boolean validateFields(boolean allowBlankName) {
        binding.layoutProvider.setError(null);
        binding.layoutDisplayName.setError(null);
        binding.layoutModelName.setError(null);
        binding.layoutApiKey.setError(null);
        binding.layoutCustomEndpoint.setError(null);
        binding.layoutMaxTokens.setError(null);

        String providerName = String.valueOf(binding.dropdownProvider.getText()).trim();
        int index = -1;
        for (int i = 0; i < providerIds.size(); i++) {
            AiProvider p = providers.get(providerIds.get(i));
            if (p != null && p.getProviderName().equals(providerName)) {
                index = i;
                break;
            }
        }

        if (index < 0) {
            binding.layoutProvider.setError("Choose a provider");
            return false;
        }

        String name = String.valueOf(binding.editDisplayName.getText()).trim();
        String model = String.valueOf(binding.editModelName.getText()).trim();
        String key = String.valueOf(binding.editApiKey.getText()).trim();
        String endpoint = String.valueOf(binding.editCustomEndpoint.getText()).trim();
        boolean ok = true;

        if (TextUtils.isEmpty(name) && !allowBlankName) {
            binding.layoutDisplayName.setError("Required");
            ok = false;
        }

        if (TextUtils.isEmpty(model)) {
            binding.layoutModelName.setError("Required");
            ok = false;
        }

        AiProvider p = providers.get(providerIds.get(index));
        if (p != null && p.requiresLocalModelSelection()) {
            if (!NativeLlamaEngine.isNativeAvailable()) {
                binding.layoutModelName.setError("Native GGUF engine is unavailable for this device build");
                ok = false;
            } else if (LocalModelManager.findInstalled(this, model) == null) {
                binding.layoutModelName.setError("Choose an imported GGUF model");
                ok = false;
            }
        }
        if (p != null && p.requiresApiKey() && TextUtils.isEmpty(key)) {
            binding.layoutApiKey.setError("Required");
            ok = false;
        }

        if (p != null && p.requiresCustomEndpoint() && TextUtils.isEmpty(endpoint)) {
            binding.layoutCustomEndpoint.setError("Required");
            ok = false;
        }

        try {
            int mt = Integer.parseInt(String.valueOf(binding.editMaxTokens.getText()).trim());
            if (mt < 128 || mt > 32768) {
                binding.layoutMaxTokens.setError("Use 128–32768");
                ok = false;
            }
        } catch (Exception e) {
            binding.layoutMaxTokens.setError("Enter a valid number");
            ok = false;
        }

        return ok;
    }

    private void save() {
        if (!validateFields(false)) return;

        String providerName = String.valueOf(binding.dropdownProvider.getText()).trim();
        String providerId = null;
        for (String id : providerIds) {
            AiProvider p = providers.get(id);
            if (p != null && p.getProviderName().equals(providerName)) {
                providerId = id;
                break;
            }
        }

        int maxTokens = Integer.parseInt(String.valueOf(binding.editMaxTokens.getText()).trim());
        String endpoint = String.valueOf(binding.editCustomEndpoint.getText()).trim();

        if (existingConfig == null) {
            existingConfig = new AiModelConfig(
                    providerId,
                    String.valueOf(binding.editDisplayName.getText()).trim(),
                    String.valueOf(binding.editApiKey.getText()).trim(),
                    String.valueOf(binding.editModelName.getText()).trim(),
                    endpoint
            );
        } else {
            existingConfig.providerId = providerId;
            existingConfig.displayName = String.valueOf(binding.editDisplayName.getText()).trim();
            existingConfig.modelName = String.valueOf(binding.editModelName.getText()).trim();
            existingConfig.apiKey = String.valueOf(binding.editApiKey.getText()).trim();
            existingConfig.customEndpoint = endpoint;
        }

        AiProvider p = providers.get(providerId);
        existingConfig.temperature = binding.sliderTemperature.getValue();
        existingConfig.threads = p != null && p.supportsThreads() ? (int) binding.sliderThreads.getValue() : 0;
        existingConfig.maxTokens = maxTokens;
        existingConfig.topP = 0.9;
        existingConfig.systemPrompt = String.valueOf(binding.editSystemPrompt.getText()).trim();
        existingConfig.enableChat = binding.checkChat.isChecked();
        existingConfig.enableBlocks = binding.checkBlocks.isChecked();
        existingConfig.enableLogic = binding.checkLogic.isChecked();
        existingConfig.enableLayouts = binding.checkLayouts.isChecked();
        existingConfig.enableCustomBlocks = binding.checkCustomBlocks.isChecked();
        existingConfig.enableErrorFix = binding.checkErrorFix.isChecked();

        if (AiManager.getConfigs(this).stream().anyMatch(c -> c.id.equals(existingConfig.id))) {
            AiManager.updateConfig(this, existingConfig);
        } else {
            AiManager.addConfig(this, existingConfig);
        }

        setResult(RESULT_OK, new Intent());
        finish();
    }

    private void testConnection() {
        if (testInProgress || !validateFields(true)) return;

        String providerName = String.valueOf(binding.dropdownProvider.getText()).trim();
        String id = null;
        for (String p : providerIds) {
            AiProvider x = providers.get(p);
            if (x != null && x.getProviderName().equals(providerName)) {
                id = p;
                break;
            }
        }

        if (id == null) return;

        AiModelConfig config = new AiModelConfig(
                id,
                "Connection test",
                String.valueOf(binding.editApiKey.getText()).trim(),
                String.valueOf(binding.editModelName.getText()).trim(),
                String.valueOf(binding.editCustomEndpoint.getText()).trim()
        );
        config.temperature = binding.sliderTemperature.getValue();
        config.threads = providers.get(id) != null && providers.get(id).supportsThreads()
                ? (int) binding.sliderThreads.getValue() : 0;
        config.maxTokens = 128;
        config.topP = 0.9;
        activeTestConfig = config;
        testInProgress = true;

        binding.buttonTestConnection.setEnabled(false);
        binding.buttonSave.setEnabled(false);
        binding.buttonTestConnection.setText("Testing…");

        AiManager.testConfig(this, config, new AiResponseCallback() {
            @Override public void onSuccess(String message) {
                finishConnectionTest(true, message);
            }

            @Override public void onFailure(String message) {
                finishConnectionTest(false, message);
            }

            @Override public void onCancelled(String requestId) {
                finishConnectionTest(false, "Model test was cancelled.");
            }
        });
    }

    private void finishConnectionTest(boolean success, String message) {
        runOnUiThread(() -> {
            if (!testInProgress) return;
            testInProgress = false;
            activeTestConfig = null;
            if (binding == null || isFinishing() || isDestroyed()) return;
            binding.buttonTestConnection.setEnabled(true);
            binding.buttonSave.setEnabled(true);
            binding.buttonTestConnection.setText("Test connection");
            if (success) {
                Toast.makeText(AiModelEditActivity.this, "Connection successful", Toast.LENGTH_SHORT).show();
            } else {
                new MaterialAlertDialogBuilder(AiModelEditActivity.this)
                        .setTitle("Connection failed")
                        .setMessage(message == null ? "The test could not be completed." : message)
                        .setPositiveButton("OK", null)
                        .show();
            }
        });
    }

    @Override
    public void onDestroy() {
        AiModelConfig runningTest = activeTestConfig;
        activeTestConfig = null;
        testInProgress = false;
        if (runningTest != null) AiManager.cancelActive(this, runningTest);
        modelFetchGeneration++;
        modelFetchInProgress = false;
        modelDiscoveryExecutor.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        binding = null;
        super.onDestroy();
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
