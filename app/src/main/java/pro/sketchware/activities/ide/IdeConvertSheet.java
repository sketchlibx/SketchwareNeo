package pro.sketchware.activities.ide;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import mod.sketchlibx.project.editor.BlocksConverter;
import pro.sketchware.R;
import pro.sketchware.databinding.SheetIdeConvertBinding;
import pro.sketchware.utility.ThemeUtils;

public class IdeConvertSheet {

    public interface Listener {
        void onApplied(int eventCount);
    }

    private final Activity activity;
    private final IdeBlockSync sync;
    private final String fileName;
    private final String original;
    private final String edited;
    private final Listener listener;

    private final Map<String, String> code = new LinkedHashMap<>();
    private final Set<String> changed = new LinkedHashSet<>();
    private SheetIdeConvertBinding binding;
    private String selected;

    public IdeConvertSheet(Activity activity, IdeBlockSync sync, String fileName, String original,
                           String edited, Listener listener) {
        this.activity = activity;
        this.sync = sync;
        this.fileName = fileName;
        this.original = original;
        this.edited = edited;
        this.listener = listener;
    }

    public void show() {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        binding = SheetIdeConvertBinding.inflate(activity.getLayoutInflater());
        dialog.setContentView(binding.getRoot());
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);

        Map<String, IdeBlockSync.Body> before = sync.events(original);
        for (Map.Entry<String, IdeBlockSync.Body> event : sync.events(edited).entrySet()) {
            code.put(event.getKey(), event.getValue().code.trim());
            IdeBlockSync.Body old = before.get(event.getKey());
            if (old == null || !sync.sameCode(old.code, event.getValue().code)) changed.add(event.getKey());
        }

        binding.title.setText(fileName);
        String summary = changed.isEmpty()
                ? "No event has changed. Choose one to convert it again."
                : changed.size() + " changed event(s) will be converted.";
        if (sync.changedOutsideEvents(original, edited)) {
            summary += " Changes outside onCreate and onClick cannot become blocks.";
        }
        binding.summary.setText(summary);

        for (String key : code.keySet()) {
            addEventChip(key);
        }
        binding.code.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (selected == null) return;
                code.put(selected, s.toString());
                changed.add(selected);
                preview();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        if (!code.isEmpty()) {
            select(changed.isEmpty() ? code.keySet().iterator().next() : changed.iterator().next());
        } else {
            binding.status.setText("No onCreate or onClick code found");
            binding.apply.setEnabled(false);
        }

        binding.cancel.setOnClickListener(v -> dialog.dismiss());
        binding.apply.setOnClickListener(v -> {
            if (apply()) dialog.dismiss();
        });
        dialog.show();
    }

    private void addEventChip(String key) {
        Chip chip = new Chip(activity);
        chip.setId(View.generateViewId());
        chip.setCheckable(true);
        chip.setCheckedIconVisible(true);
        chip.setCheckedIconResource(R.drawable.ic_mtrl_check);
        chip.setCheckedIconTint(ColorStateList.valueOf(ThemeUtils.getColor(activity, R.attr.colorPrimary)));
        chip.setText(changed.contains(key) ? sync.title(key) + " •" : sync.title(key));
        chip.setTag(key);
        chip.setOnClickListener(v -> select(key));
        binding.events.addView(chip);
    }

    private void select(String key) {
        selected = null;
        for (int i = 0; i < binding.events.getChildCount(); i++) {
            Chip chip = (Chip) binding.events.getChildAt(i);
            chip.setChecked(key.equals(chip.getTag()));
        }
        binding.code.setText(code.get(key));
        selected = key;
        preview();
    }

    private void preview() {
        binding.blocks.removeAllViews();
        String body = code.get(selected);
        if (body == null || body.isBlank()) {
            binding.status.setText("Empty: the blocks of this event will be removed");
            binding.apply.setEnabled(true);
            return;
        }
        BlocksConverter.ConversionResult result = sync.convert(body);
        if (result.error != null) {
            binding.status.setText(result.error);
            binding.apply.setEnabled(false);
            return;
        }
        binding.status.setText(result.recognizedCount + " native, " + result.fallbackCount
                + " kept as source. Converting replaces this event's blocks.");
        binding.apply.setEnabled(true);
        for (var block : result.blocks) {
            Chip chip = new Chip(activity, null, R.attr.chipStyle);
            chip.setText(block.opCode);
            chip.setClickable(false);
            binding.blocks.addView(chip);
        }
    }

    private boolean apply() {
        Set<String> targets = new LinkedHashSet<>(changed);
        if (targets.isEmpty()) targets.add(selected);
        Map<String, BlocksConverter.ConversionResult> results = new LinkedHashMap<>();
        for (String key : targets) {
            String body = code.get(key);
            if (body == null || body.isBlank()) {
                results.put(key, null);
                continue;
            }
            BlocksConverter.ConversionResult result = sync.convert(body);
            if (result.error != null) {
                binding.status.setText(sync.title(key) + ": " + result.error);
                return false;
            }
            results.put(key, result);
        }
        results.forEach((key, result) -> sync.apply(key,
                result == null ? new ArrayList<>() : result.blocks));
        listener.onApplied(results.size());
        return true;
    }
}
