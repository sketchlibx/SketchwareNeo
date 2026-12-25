package pro.sketchware.activities.ide;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.function.Consumer;

import pro.sketchware.databinding.DialogIdeInfoBinding;
import pro.sketchware.databinding.DialogIdeInputBinding;
import pro.sketchware.utility.SketchwareUtil;

public class IdeDialogs {

    private IdeDialogs() {
    }

    public static void input(Activity activity, String title, String hint, String current,
                             Consumer<String> onValue) {
        DialogIdeInputBinding binding = DialogIdeInputBinding.inflate(activity.getLayoutInflater());
        binding.layout.setHint(hint);
        binding.input.setText(current);
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setView(binding.getRoot())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("OK", null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = String.valueOf(binding.input.getText()).trim();
            if (value.isEmpty() || value.equals(".") || value.equals("..")
                    || value.contains("/") || value.contains("\\")) {
                binding.layout.setError("Invalid name");
                return;
            }
            dialog.dismiss();
            onValue.accept(value);
        });
        binding.input.requestFocus();
    }

    public static void confirm(Activity activity, String title, String message, String action,
                               Runnable onConfirm) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(action, (dialog, which) -> onConfirm.run())
                .show();
    }

    public static void unsaved(Activity activity, String title, String message, Runnable onClose,
                               Runnable onSave) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setMessage(message)
                .setNeutralButton("Cancel", null)
                .setNegativeButton("Close", (dialog, which) -> onClose.run())
                .setPositiveButton("Save", (dialog, which) -> onSave.run())
                .show();
    }

    public static void fileInfo(Activity activity, String name, String location, String origin,
                                String path) {
        DialogIdeInfoBinding binding = DialogIdeInfoBinding.inflate(activity.getLayoutInflater());
        binding.location.setText(location);
        binding.origin.setText(origin);
        binding.path.setText(path);
        new MaterialAlertDialogBuilder(activity)
                .setTitle(name)
                .setView(binding.getRoot())
                .setNegativeButton("Close", null)
                .setPositiveButton("Copy Path", (dialog, which) -> {
                    ClipboardManager clipboard =
                            (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    clipboard.setPrimaryClip(ClipData.newPlainText("path", path));
                    SketchwareUtil.toast("Path copied");
                })
                .show();
    }
}
