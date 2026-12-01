package com.besome.sketch.editor.property;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.airbnb.lottie.LottieAnimationView;
import com.airbnb.lottie.LottieCompositionFactory;
import com.airbnb.lottie.LottieDrawable;
import com.besome.sketch.editor.manage.lottie.LottieFiles;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import android.widget.LinearLayout;
import java.util.List;
import java.util.Locale;

import a.a.a.Kw;
import a.a.a.mB;
import a.a.a.wB;
import dev.sketchlibx.filepicker.FilePickerCallback;
import dev.sketchlibx.filepicker.FilePickerDialogFragment;
import dev.sketchlibx.filepicker.FilePickerOptions;
import pro.sketchware.R;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.databinding.SearchWithRecyclerViewBinding;
import pro.sketchware.databinding.ItemLottieChoiceBinding;

/** A searchable, animated picker for project and collection Lottie files. */
public class PropertyLottieFileItem extends RelativeLayout implements View.OnClickListener {
    private final String scId;
    private String key = "property_lottie_file";
    private String value = "";
    private TextView name;
    private TextView summary;
    private ImageView icon;
    private View item;
    private View menuItem;
    private Kw valueChangeListener;

    public PropertyLottieFileItem(Context context, boolean compact, String scId) {
        super(context);
        this.scId = scId;
        wB.a(context, this, R.layout.property_selector_item);
        name = findViewById(R.id.tv_name);
        summary = findViewById(R.id.tv_value);
        icon = findViewById(R.id.img_left_icon);
        item = findViewById(R.id.property_item);
        menuItem = findViewById(R.id.property_menu_item);
        name.setText(R.string.property_lottie_file);
        icon.setImageResource(R.drawable.ic_mtrl_animation);
        icon.setVisibility(VISIBLE);
        icon.setAlpha(1f);
        icon.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(this, R.attr.colorPrimary)));
        ImageView gridIcon = findViewById(R.id.img_icon);
        if (gridIcon != null) {
            gridIcon.setImageResource(R.drawable.ic_mtrl_animation);
            gridIcon.setVisibility(VISIBLE);
            gridIcon.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(this, R.attr.colorPrimary)));
        }
        TextView gridTitle = findViewById(R.id.tv_title);
        if (gridTitle != null) gridTitle.setText(R.string.property_lottie_file);
        setOrientationItem(compact ? 1 : 0);
    }

    public String getKey() { return key; }
    public String getValue() { return value; }

    public void setValue(String value) {
        this.value = value == null ? "" : value.trim();
        String display = this.value.isEmpty() ? getContext().getString(R.string.lottie_select_file) : this.value;
        summary.setText(display);
    }

    public void setOnPropertyValueChangeListener(Kw listener) {
        valueChangeListener = listener;
    }

    public void setOrientationItem(int orientation) {
        if (orientation == 0) {
            item.setVisibility(GONE);
            menuItem.setVisibility(VISIBLE);
            item.setOnClickListener(null);
            menuItem.setOnClickListener(this);
        } else {
            item.setVisibility(VISIBLE);
            menuItem.setVisibility(GONE);
            item.setOnClickListener(this);
            menuItem.setOnClickListener(null);
        }
    }

    @Override
    public void onClick(View view) {
        if (mB.a()) return;
        if (!(getContext() instanceof AppCompatActivity activity)) {
            SketchwareUtil.toastError(getContext().getString(R.string.lottie_no_files_for_property));
            return;
        }
        showLottiePicker(activity);
    }

    private void showLottiePicker(AppCompatActivity activity) {
        ArrayList<File> choices = new ArrayList<>();
        choices.addAll(LottieFiles.list(LottieFiles.projectDirectory(scId)));
        choices.addAll(LottieFiles.list(LottieFiles.collectionDirectory()));

        SearchWithRecyclerViewBinding dialogBinding = SearchWithRecyclerViewBinding.inflate(activity.getLayoutInflater());
        dialogBinding.recyclerView.setLayoutManager(new LinearLayoutManager(activity));
        LinearLayout dialogContent = new LinearLayout(activity);
        dialogContent.setOrientation(LinearLayout.VERTICAL);
        dialogContent.addView(dialogBinding.getRoot(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        MaterialButton browseButton = new MaterialButton(activity);
        browseButton.setText(R.string.lottie_choose_file);
        LinearLayout.LayoutParams browseParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        browseParams.setMargins(20, 8, 20, 12);
        dialogContent.addView(browseButton, browseParams);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.lottie_select_animation_title)
                .setIcon(R.drawable.ic_mtrl_animation)
                .setView(dialogContent)
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_select, null)
                .create();
        LottieChoiceAdapter adapter = new LottieChoiceAdapter(activity, choices, dialog, value);
        dialogBinding.recyclerView.setAdapter(adapter);
        dialogBinding.searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        browseButton.setOnClickListener(v -> {
            dialog.dismiss();
            openDevicePicker(activity);
        });
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(adapter.getSelectedFile() != null);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            File selected = adapter.getSelectedFile();
            if (selected != null) selectAnimation(activity, selected, dialog);
        });
    }

    private void selectAnimation(AppCompatActivity activity, File selected, AlertDialog dialog) {
        validateAndApplyAnimation(activity, selected, dialog);
    }

    private void validateAndApplyAnimation(AppCompatActivity activity, File selected, AlertDialog dialog) {
        if (!LottieFiles.isSupported(selected)) {
            SketchwareUtil.toastError(activity.getString(R.string.lottie_only_json));
            return;
        }
        new Thread(() -> {
            if (!LottieFiles.isValidAnimation(selected)) {
                activity.runOnUiThread(() -> SketchwareUtil.toastError(
                        "This file is not a valid Lottie animation JSON."));
                return;
            }
            try {
                File projectDirectory = LottieFiles.projectDirectory(scId);
                if (projectDirectory == null) throw new IllegalStateException("No active project");
                File target;
                if (selected.getParentFile() != null
                        && selected.getParentFile().getCanonicalFile().equals(projectDirectory.getCanonicalFile())) {
                    target = selected;
                } else {
                    target = LottieFiles.copyToProject(selected, scId);
                }
                File resolvedTarget = target;
                activity.runOnUiThread(() -> {
                    setValue("lottie/" + resolvedTarget.getName());
                    if (valueChangeListener != null) valueChangeListener.a(key, value);
                    if (dialog != null) dialog.dismiss();
                });
            } catch (Exception error) {
                activity.runOnUiThread(() -> SketchwareUtil.toastError(
                        activity.getString(R.string.lottie_import_failed, error.getMessage())));
            }
        }, "lottie-resource-validation").start();
    }

    private void openDevicePicker(AppCompatActivity activity) {
        FilePickerOptions options = new FilePickerOptions();
        options.setExtensions(new String[]{"json"});
        options.setTitle(getContext().getString(R.string.property_lottie_file));
        FilePickerCallback callback = new FilePickerCallback() {
            @Override public void onFileSelected(File file) { importSelectedAnimation(activity, file); }
        };
        new FilePickerDialogFragment(options, callback)
                .show(activity.getSupportFragmentManager(), "lottie_property_file_picker");
    }

    private void importSelectedAnimation(AppCompatActivity activity, File selected) {
        validateAndApplyAnimation(activity, selected, null);
    }

    private String stripJsonExtension(String fileName) {
        return fileName != null && fileName.toLowerCase(Locale.ROOT).endsWith(".json")
                ? fileName.substring(0, fileName.length() - 5) : fileName;
    }

    private final class LottieChoiceAdapter extends RecyclerView.Adapter<LottieChoiceAdapter.ChoiceHolder> {
        private final AppCompatActivity activity;
        private final ArrayList<File> allFiles;
        private final ArrayList<File> visibleFiles;
        private final AlertDialog dialog;

        private File selectedFile;

        LottieChoiceAdapter(AppCompatActivity activity, ArrayList<File> files, AlertDialog dialog, String currentValue) {
            this.activity = activity;
            this.dialog = dialog;
            allFiles = new ArrayList<>(files);
            visibleFiles = new ArrayList<>(files);
            String currentName = currentValue == null ? "" : currentValue.replaceFirst("^lottie/", "");
            for (File file : allFiles) {
                if (file.getName().equals(currentName) && isProjectFile(file)) {
                    selectedFile = file;
                    break;
                }
            }
        }

        File getSelectedFile() {
            return selectedFile;
        }

        void filter(String query) {
            visibleFiles.clear();
            String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
            for (File file : allFiles) {
                if (needle.isEmpty() || file.getName().toLowerCase(Locale.ROOT).contains(needle)) {
                    visibleFiles.add(file);
                }
            }
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ChoiceHolder onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            return new ChoiceHolder(ItemLottieChoiceBinding.inflate(activity.getLayoutInflater(), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ChoiceHolder holder, int position) {
            File file = visibleFiles.get(position);
            holder.boundPath = file.getAbsolutePath();
            holder.binding.animationName.setText(isProjectFile(file)
                    ? LottieFiles.getDisplayName(scId, file) : stripJsonExtension(file.getName()));
            holder.binding.animationSource.setText(isProjectFile(file)
                    ? R.string.lottie_this_project_source : R.string.lottie_my_collection_source);
            LottieAnimationView preview = holder.binding.animationPreview;
            preview.cancelAnimation();
            preview.setComposition(null);
            preview.setRepeatCount(LottieDrawable.INFINITE);
            try {
                LottieCompositionFactory.fromJsonInputStream(new FileInputStream(file), file.getAbsolutePath())
                        .addListener(composition -> {
                            if (holder.boundPath.equals(file.getAbsolutePath())) {
                                preview.setComposition(composition);
                                preview.playAnimation();
                            }
                        })
                        .addFailureListener(error -> preview.setProgress(0f));
            } catch (Exception ignored) {
                preview.setProgress(0f);
            }
            boolean selected = selectedFile != null && selectedFile.getAbsolutePath().equals(file.getAbsolutePath());
            if (holder.itemView instanceof MaterialCardView card) {
                card.setStrokeWidth(selected ? Math.round(2 * activity.getResources().getDisplayMetrics().density) : 0);
                card.setStrokeColor(MaterialColors.getColor(card, R.attr.colorPrimary));
            }
            holder.itemView.setOnClickListener(v -> {
                selectedFile = file;
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                notifyDataSetChanged();
            });
        }

        @Override
        public int getItemCount() { return visibleFiles.size(); }

        private boolean isProjectFile(File file) {
            try {
                File directory = LottieFiles.projectDirectory(scId);
                return directory != null && file.getParentFile() != null
                        && file.getParentFile().getCanonicalFile().equals(directory.getCanonicalFile());
            } catch (Exception ignored) {
                return false;
            }
        }

        final class ChoiceHolder extends RecyclerView.ViewHolder {
            final ItemLottieChoiceBinding binding;
            String boundPath = "";
            ChoiceHolder(ItemLottieChoiceBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
