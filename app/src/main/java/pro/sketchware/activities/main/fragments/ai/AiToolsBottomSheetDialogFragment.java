package pro.sketchware.activities.main.fragments.ai;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.besome.sketch.design.DesignActivity;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import a.a.a.lC;
import a.a.a.yB;
import mod.hey.studios.util.Helper;
import neo.sketchware.ai.AiAgentSettingsActivity;
import neo.sketchware.ai.AiManager;
import neo.sketchware.ai.AiModelConfig;
import neo.sketchware.ai.AiProvider;
import neo.sketchware.ai.AiProviderRegistry;
import pro.sketchware.R;
import neo.sketchware.ai.generator.GeneratedFile;
import pro.sketchware.databinding.FragmentAiBinding;
import pro.sketchware.databinding.ItemAiProjectChoiceBinding;
import pro.sketchware.utility.SketchwareUtil;

public class AiToolsBottomSheetDialogFragment extends BottomSheetDialogFragment implements AiChatAdapter.Listener {

    private static final int MENU_GROUP_MODELS = 1;
    private static final int MENU_ID_CONFIGURATION = 1001;

    private FragmentAiBinding binding;
    private AiChatViewModel viewModel;
    private AiChatAdapter adapter;
    private AiModelConfig activeConfig;

    public static AiToolsBottomSheetDialogFragment newInstance() {
        return new AiToolsBottomSheetDialogFragment();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAiBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(AiChatViewModel.class);
        adapter = new AiChatAdapter(this);
        binding.messages.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.messages.setAdapter(adapter);
        binding.messages.setNestedScrollingEnabled(true);

        bindModel();
        binding.model.setOnClickListener(v -> showModelMenu());
        binding.newChat.setVisibility(View.VISIBLE);
        binding.newChat.setOnClickListener(v -> viewModel.newChat());
        binding.overflow.setOnClickListener(v -> showMoreMenu());
        binding.setup.setOnClickListener(v -> openConfiguration());
        binding.send.setOnClickListener(v -> send());
        binding.attachProject.setOnClickListener(v -> chooseProject());
        binding.attachedProject.setOnCloseIconClickListener(v -> viewModel.attach(null));
        binding.prompt.setOnFocusChangeListener((focusedView, hasFocus) -> {
            if (hasFocus) expandSheetForIme();
        });
        binding.prompt.setOnClickListener(v -> expandSheetForIme());
        binding.prompt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updateComposer(); }
            @Override public void afterTextChanged(Editable editable) { }
        });
        binding.scrollToBottom.setOnClickListener(v -> {
            int lastPosition = adapter.getItemCount() - 1;
            if (lastPosition >= 0) binding.messages.smoothScrollToPosition(lastPosition);
        });
        binding.messages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                LinearLayoutManager manager = (LinearLayoutManager) recyclerView.getLayoutManager();
                if (manager == null || adapter.getItemCount() == 0) {
                    binding.scrollToBottom.setVisibility(View.GONE);
                    return;
                }
                int last = manager.findLastCompletelyVisibleItemPosition();
                binding.scrollToBottom.setVisibility(last < adapter.getItemCount() - 2 ? View.VISIBLE : View.GONE);
            }
        });
        addSuggestions();

        viewModel.getItems().observe(getViewLifecycleOwner(), this::showItems);
        viewModel.isBusy().observe(getViewLifecycleOwner(), busy -> updateComposer());
        viewModel.getAttachedProject().observe(getViewLifecycleOwner(), this::showAttachedProject);
        viewModel.getChangedProject().observe(getViewLifecycleOwner(), scId -> {
            if (scId != null && getActivity() instanceof DesignActivity activity) {
                activity.refreshProjectAfterAiChange();
            }
        });

        attachCurrentProjectIfNeeded();
        if (requireDialog().getWindow() != null) {
            requireDialog().getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) bindModel();
    }

    @Override
    public void onStart() {
        super.onStart();
        if (!(getDialog() instanceof BottomSheetDialog dialog)) return;
        dialog.setCanceledOnTouchOutside(false);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        int sheetId = getResources().getIdentifier("design_bottom_sheet", "id", requireContext().getPackageName());
        View sheet = sheetId == 0 ? null : dialog.findViewById(sheetId);
        if (sheet == null) return;
        BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(sheet);
        behavior.setFitToContents(true);
        behavior.setSkipCollapsed(false);
        behavior.setHideable(true);
        behavior.setDraggable(true);
        behavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        sheet.setFocusableInTouchMode(true);
    }


    private void expandSheetForIme() {
        if (!(getDialog() instanceof BottomSheetDialog dialog)) return;
        int sheetId = getResources().getIdentifier("design_bottom_sheet", "id", requireContext().getPackageName());
        View sheet = sheetId == 0 ? null : dialog.findViewById(sheetId);
        if (sheet == null) return;
        BottomSheetBehavior.from(sheet).setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.post(() -> {
            if (binding != null && binding.messages != null && adapter != null) {
                int lastPosition = adapter.getItemCount() - 1;
                if (lastPosition >= 0) binding.messages.scrollToPosition(lastPosition);
            }
        });
    }


    @Override
    public void onDestroyView() {
        hideKeyboard();
        binding = null;
        adapter = null;
        super.onDestroyView();
    }

    private void attachCurrentProjectIfNeeded() {
        if (viewModel.getAttachedProject().getValue() != null) return;
        String projectId = DesignActivity.sc_id;
        if (projectId == null || projectId.trim().isEmpty()) return;
        String name = "Current project";
        for (HashMap<String, Object> project : lC.a()) {
            if (projectId.equals(yB.c(project, "sc_id"))) {
                name = yB.c(project, "my_app_name");
                if (name.isEmpty()) name = "Current project";
                break;
            }
        }
        viewModel.attach(new AiChatViewModel.AttachedProject(projectId, name));
    }

    private void bindModel() {
        activeConfig = AiManager.getActiveConfig(requireContext());
        binding.model.setText(activeConfig == null ? "Choose AI model" : describeModel(activeConfig));
        boolean canChat = activeConfig != null && activeConfig.enableChat;
        binding.setup.setVisibility(canChat ? View.GONE : View.VISIBLE);
        binding.setup.setText(activeConfig == null ? R.string.ai_open_configuration : R.string.ai_chat_enable_agent);
        updateComposer();
    }

    private void showModelMenu() {
        List<AiModelConfig> configs = AiManager.getConfigs(requireContext());
        PopupMenu popup = new PopupMenu(requireContext(), binding.model);
        for (int i = 0; i < configs.size(); i++) {
            AiModelConfig config = configs.get(i);
            MenuItem item = popup.getMenu().add(MENU_GROUP_MODELS, i, i, describeModel(config));
            item.setCheckable(true);
            item.setChecked(activeConfig != null && config.id.equals(activeConfig.id));
            item.setEnabled(config.enableChat);
        }
        popup.getMenu().setGroupCheckable(MENU_GROUP_MODELS, true, true);
        popup.getMenu().add(Menu.NONE, MENU_ID_CONFIGURATION, configs.size(), R.string.ai_manage_models);
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == MENU_ID_CONFIGURATION) {
                openConfiguration();
            } else if (item.getItemId() >= 0 && item.getItemId() < configs.size()) {
                AiManager.setActiveConfigId(requireContext(), configs.get(item.getItemId()).id);
                bindModel();
            }
            return true;
        });
        popup.show();
    }

    private void showMoreMenu() {
        PopupMenu popup = new PopupMenu(requireContext(), binding.overflow);
        popup.getMenu().add("AI Configuration").setOnMenuItemClickListener(item -> {
            openConfiguration();
            return true;
        });
        popup.show();
    }

    private static String describeModel(AiModelConfig config) {
        AiProvider provider = AiProviderRegistry.get(config.providerId);
        String providerName = provider == null ? config.providerId : provider.getProviderName();
        String modelName = config.modelName == null ? "Model" : config.modelName;
        String displayName = config.displayName == null || config.displayName.trim().isEmpty()
                ? providerName : config.displayName;
        return displayName + " · " + modelName;
    }

    private void addSuggestions() {
        for (String suggestion : getResources().getStringArray(R.array.ai_ideas)) {
            Chip chip = new Chip(requireContext());
            chip.setText(suggestion);
            chip.setCheckable(false);
            chip.setOnClickListener(v -> {
                binding.prompt.setText(suggestion);
                binding.prompt.setSelection(suggestion.length());
                binding.prompt.requestFocus();
            });
            binding.suggestions.addView(chip);
        }
    }

    private void updateComposer() {
        if (binding == null) return;
        boolean busy = Boolean.TRUE.equals(viewModel.isBusy().getValue());
        boolean hasText = !Helper.getText(binding.prompt).trim().isEmpty();
        boolean canChat = activeConfig != null && activeConfig.enableChat;
        binding.send.setEnabled(!busy && hasText && canChat);
        binding.model.setEnabled(!busy);
        binding.attachProject.setEnabled(!busy);
        binding.attachedProject.setCloseIconVisible(!busy);
        boolean showSuggestions = !busy && viewModel.getAttachedProject().getValue() == null;
        binding.suggestionsScroll.setVisibility(showSuggestions ? View.VISIBLE : View.GONE);
    }

    private void showAttachedProject(AiChatViewModel.AttachedProject project) {
        if (binding == null) return;
        binding.attachedProject.setVisibility(project == null ? View.GONE : View.VISIBLE);
        binding.attachedProject.setText(project == null ? null : project.name());
        binding.prompt.setHint(project == null ? R.string.ai_chat_hint : R.string.ai_chat_hint_edit);
        updateComposer();
    }

    private void chooseProject() {
        List<HashMap<String, Object>> projects = lC.a();
        if (projects.isEmpty()) {
            SketchwareUtil.toast(getString(R.string.ai_chat_no_projects));
            return;
        }
        ArrayAdapter<HashMap<String, Object>> projectAdapter = new ArrayAdapter<>(requireContext(), 0, projects) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                ItemAiProjectChoiceBinding row = convertView == null
                        ? ItemAiProjectChoiceBinding.inflate(getLayoutInflater(), parent, false)
                        : ItemAiProjectChoiceBinding.bind(convertView);
                HashMap<String, Object> project = projects.get(position);
                row.name.setText(yB.c(project, "my_app_name"));
                row.details.setText(getString(R.string.ai_chat_project_details,
                        yB.c(project, "sc_id"), yB.c(project, "my_sc_pkg_name")));
                return row.getRoot();
            }
        };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.ai_chat_choose_project)
                .setAdapter(projectAdapter, (dialog, which) -> {
                    HashMap<String, Object> project = projects.get(which);
                    viewModel.attach(new AiChatViewModel.AttachedProject(
                            yB.c(project, "sc_id"), yB.c(project, "my_app_name")));
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void send() {
        if (binding == null || Boolean.TRUE.equals(viewModel.isBusy().getValue())) return;
        String prompt = Helper.getText(binding.prompt).trim();
        if (prompt.isEmpty()) return;
        if (activeConfig == null || !activeConfig.enableChat) {
            openConfiguration();
            return;
        }
        binding.prompt.setText("");
        hideKeyboard();
        viewModel.send(prompt, activeConfig);
    }

    private void showItems(List<ChatItem> items) {
        int previousCount = adapter.getItemCount();
        adapter.submitList(items, () -> {
            if (binding != null && !items.isEmpty() && items.size() != previousCount) {
                binding.messages.smoothScrollToPosition(items.size() - 1);
            }
        });
        binding.welcome.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openConfiguration() {
        startActivity(new Intent(requireContext(), AiAgentSettingsActivity.class));
    }

    private void hideKeyboard() {
        if (binding == null) return;
        InputMethodManager manager = (InputMethodManager) requireContext()
                .getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) manager.hideSoftInputFromWindow(binding.prompt.getWindowToken(), 0);
        binding.prompt.clearFocus();
    }

    @Override
    public void onOpenProject(@NonNull String scId) {
        if (getActivity() instanceof DesignActivity activity) {
            activity.refreshProjectAfterAiChange();
        }
        dismissAllowingStateLoss();
    }

    @Override
    public void onEditProject(@NonNull String scId) {
        onOpenProject(scId);
    }

    @Override
    public void onRetry(@NonNull String prompt) {
        if (binding == null || Boolean.TRUE.equals(viewModel.isBusy().getValue())) return;
        binding.prompt.setText(prompt);
        binding.prompt.setSelection(binding.prompt.length());
        send();
    }

    @Override
    public void onUndo(@NonNull String scId, @NonNull String projectName) {
        viewModel.undo(scId, projectName);
    }

    @Override
    public void onCopy(@NonNull GeneratedFile file) {
        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText(file.getName(), file.getContent()));
        SketchwareUtil.toast(getString(R.string.ai_chat_copied, file.getName()));
    }
}
