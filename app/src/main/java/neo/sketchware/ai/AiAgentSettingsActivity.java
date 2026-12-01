package neo.sketchware.ai;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

import pro.sketchware.R;
import pro.sketchware.databinding.ActivityAiSettingsBinding;

public class AiAgentSettingsActivity extends BaseAppCompatActivity implements AiModelAdapter.Listener {

    private ActivityAiSettingsBinding binding;
    private AiModelAdapter adapter;
    private ActivityResultLauncher<Intent> editorLauncher;
    private int filter;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAiSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        editorLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> refreshAgents());

        binding.topAppBar.setNavigationOnClickListener(view -> finish());
        binding.recyclerViewAiModels.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AiModelAdapter(this);
        binding.recyclerViewAiModels.setAdapter(adapter);

        binding.agentFilters.setSingleSelection(true);
        binding.agentFilters.setSelectionRequired(true);
        binding.agentFilters.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.tabLocal) filter = 1;
            else if (checkedId == R.id.tabCloud) filter = 2;
            else filter = 0;
            if (group.getCheckedButtonId() != checkedId) group.check(checkedId);
            updateFilterStyles();
            refreshAgents();
        });
        filter = 0;
        binding.agentFilters.check(R.id.tabAll);
        updateFilterStyles();

        binding.layoutManageLocalModels.setOnClickListener(view ->
                startActivity(new Intent(this, LocalModelsActivity.class)));
        binding.buttonAddAgent.setOnClickListener(view ->
                editorLauncher.launch(new Intent(this, AiModelEditActivity.class)));
        refreshAgents();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAgents();
    }

    private void updateFilterStyles() {
        int selectedBackground = MaterialColors.getColor(binding.agentFilters, R.attr.colorPrimaryContainer);
        int selectedText = MaterialColors.getColor(binding.agentFilters, R.attr.colorOnPrimaryContainer);
        int idleBackground = MaterialColors.getColor(binding.agentFilters, R.attr.colorSurfaceContainerHigh);
        int idleText = MaterialColors.getColor(binding.agentFilters, R.attr.colorOnSurfaceVariant);
        MaterialButton[] buttons = {binding.tabAll, binding.tabLocal, binding.tabCloud};
        for (MaterialButton button : buttons) {
            boolean selected = button.isChecked();
            button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(selected ? selectedBackground : idleBackground));
            button.setTextColor(selected ? selectedText : idleText);
            button.setStrokeColor(android.content.res.ColorStateList.valueOf(selected ? selectedBackground :
                    MaterialColors.getColor(binding.agentFilters, R.attr.colorOutlineVariant)));
        }
    }

    private void refreshAgents() {
        if (binding == null || adapter == null) return;

        List<AiModelConfig> all = AiManager.getConfigs(this);
        List<AiModelConfig> visible = new ArrayList<>();
        for (AiModelConfig config : all) {
            AiProvider provider = AiProviderRegistry.get(config.providerId);
            boolean local = provider != null && provider.isLocal();
            if (filter == 0 || (filter == 1 && local) || (filter == 2 && !local)) {
                visible.add(config);
            }
        }

        adapter.submitList(visible, AiManager.getActiveConfigId(this));
        binding.emptyStateLayout.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        binding.layoutManageLocalModels.setVisibility(filter == 1 ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onEditClicked(AiModelConfig config) {
        Intent intent = new Intent(this, AiModelEditActivity.class);
        intent.putExtra(AiModelEditActivity.EXTRA_CONFIG, config);
        editorLauncher.launch(intent);
    }

    @Override
    public void onDeleteClicked(AiModelConfig config) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete AI configuration?")
                .setMessage("Remove “" + config.displayName + "” from this device?")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    AiManager.removeConfig(this, config.id);
                    refreshAgents();
                })
                .show();
    }

    @Override
    public void onDuplicateClicked(AiModelConfig config) {
        AiModelConfig duplicate = new AiModelConfig(
                config.providerId,
                (config.displayName == null ? "AI" : config.displayName) + " copy",
                config.apiKey,
                config.modelName,
                config.customEndpoint);
        duplicate.temperature = config.temperature;
        duplicate.threads = config.threads;
        duplicate.maxTokens = config.maxTokens;
        duplicate.topP = config.topP;
        duplicate.enableChat = config.enableChat;
        duplicate.enableBlocks = config.enableBlocks;
        duplicate.enableLogic = config.enableLogic;
        duplicate.enableLayouts = config.enableLayouts;
        duplicate.enableCustomBlocks = config.enableCustomBlocks;
        duplicate.enableErrorFix = config.enableErrorFix;
        duplicate.systemPrompt = config.systemPrompt;
        AiManager.addConfig(this, duplicate);
        refreshAgents();
    }

    @Override
    public void onItemClicked(AiModelConfig config) {
        AiManager.setActiveConfigId(this, config.id);
        refreshAgents();
    }
}
