package neo.sketchware.ai;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.sketchlibx.filepicker.FilePickerCallback;
import dev.sketchlibx.filepicker.FilePickerDialogFragment;
import dev.sketchlibx.filepicker.FilePickerOptions;
import neo.sketchware.ai.local.LocalModelManager;
import neo.sketchware.ai.local.NativeLlamaEngine;
import pro.sketchware.R;
import pro.sketchware.databinding.ActivityLocalModelsBinding;

public class LocalModelsActivity extends BaseAppCompatActivity {
    private ActivityLocalModelsBinding binding;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private File pendingExportModel;
    private ActivityResultLauncher<Intent> exportLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        exportLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                Uri destination = result.getResultCode() == RESULT_OK && result.getData() != null ? result.getData().getData() : null;
                File source = pendingExportModel;
                pendingExportModel = null;
                if (destination == null || source == null || !source.isFile()) return;
                io.execute(() -> {
                    String error = null;
                    try (FileInputStream input = new FileInputStream(source);
                         OutputStream output = getContentResolver().openOutputStream(destination, "wt")) {
                        if (output == null) throw new IllegalStateException("The selected destination could not be opened.");
                        byte[] buffer = new byte[64 * 1024];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                        output.flush();
                    } catch (Exception e) {
                        error = e.getMessage() == null ? "Could not export the model." : e.getMessage();
                    }
                    String message = error;
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (message == null) Toast.makeText(this, "Model exported.", Toast.LENGTH_LONG).show();
                        else new MaterialAlertDialogBuilder(this).setTitle("Export failed").setMessage(message).setPositiveButton("OK", null).show();
                    });
                });
            });
        binding = ActivityLocalModelsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.topAppBar.setNavigationOnClickListener(v -> finish());
        binding.buttonImportGguf.setOnClickListener(v -> openModelPicker());
        renderLocalList();
    }

    private void openModelPicker() {
        FilePickerOptions options = new FilePickerOptions();
        options.setExtensions(new String[]{"gguf"});
        options.setTitle("Select a GGUF model");
        FilePickerCallback callback = new FilePickerCallback() {
            @Override
            public void onFileSelected(File file) {
                importModel(file);
            }
        };
        new FilePickerDialogFragment(options, callback).show(getSupportFragmentManager(), "gguf_model_picker");
    }

    private void importModel(File source) {
        if (source == null || !source.isFile()) return;
        binding.buttonImportGguf.setEnabled(false);
        binding.progressImportGguf.setVisibility(View.VISIBLE);
        binding.progressImportGguf.setIndeterminate(true);
        binding.textImportStatus.setVisibility(View.VISIBLE);
        binding.textImportStatus.setText("Copying and validating GGUF model…");
        io.execute(() -> {
            String error = null;
            try {
                LocalModelManager.importModel(getApplicationContext(), source, source.getName());
            } catch (Exception e) {
                error = e.getMessage() == null ? "Could not import this GGUF file." : e.getMessage();
            }
            String message = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || binding == null) return;
                binding.buttonImportGguf.setEnabled(true);
                binding.progressImportGguf.setVisibility(View.GONE);
                binding.textImportStatus.setVisibility(View.GONE);
                if (message == null) {
                    renderLocalList();
                    String statusMessage = NativeLlamaEngine.isNativeAvailable()
                            ? "The GGUF model is stored privately on this device. To run it, open AI Agents → Add Agent → Local AI → On-device GGUF, then select this model. Inference runs on this device; no external server is required. Available RAM is checked when loading, so a large model may still need a smaller quantization or fewer background apps."
                            : "The GGUF model was imported, but the native engine is unavailable for this APK/device ABI: " + NativeLlamaEngine.getNativeLoadError();
                    new MaterialAlertDialogBuilder(this)
                            .setTitle("GGUF imported")
                            .setMessage(statusMessage)
                            .setPositiveButton("OK", null)
                            .show();
                } else {
                    new MaterialAlertDialogBuilder(this).setTitle("Import failed").setMessage(message).setPositiveButton("OK", null).show();
                }
            });
        });
    }

    private void renderLocalList() {
        if (binding == null) return;
        LinearLayout list = binding.localModelList;
        list.removeAllViews();
        List<File> files = LocalModelManager.installed(this);
        binding.textInstalled.setText(files.isEmpty() ? "Installed models · none" : "Installed models · " + files.size());
        for (File file : files) {
            View card = getLayoutInflater().inflate(R.layout.item_ai_model, list, false);
            TextView name = card.findViewById(R.id.textModelName);
            TextView desc = card.findViewById(R.id.textModelProvider);
            TextView status = card.findViewById(R.id.textStatus);
            card.findViewById(R.id.textActiveBadge).setVisibility(View.GONE);
            card.findViewById(R.id.iconStatus).setVisibility(View.GONE);
            AiProviderVisuals.bind(card.findViewById(R.id.imageProviderIcon), "local");
            name.setText(file.getName());
            boolean valid = LocalModelManager.isValidGguf(file);
            desc.setText(valid ? "GGUF header verified · stored privately on device" : "Invalid or incomplete GGUF · delete and re-import");
            String runtimeStatus = !valid ? "not usable"
                    : NativeLlamaEngine.isNativeAvailable() ? "engine available · RAM checked at load"
                    : "native engine unavailable for this build";
            status.setText((file.length() / 1024 / 1024) + " MB · " + runtimeStatus);
            card.findViewById(R.id.buttonMore).setOnClickListener(v -> {
                PopupMenu popup = new PopupMenu(this, v);
                if (valid) popup.getMenu().add("Export GGUF").setOnMenuItemClickListener(item -> {
                    exportLocalModel(file);
                    return true;
                });
                popup.getMenu().add("Delete").setOnMenuItemClickListener(item -> {
                    new MaterialAlertDialogBuilder(this).setTitle("Delete model?").setMessage(file.getName())
                            .setPositiveButton("Delete", (dialog, which) -> {
                                if (LocalModelManager.delete(this, file.getName())) renderLocalList();
                                else Toast.makeText(this, "Could not delete the model.", Toast.LENGTH_SHORT).show();
                            }).setNegativeButton("Cancel", null).show();
                    return true;
                });
                popup.show();
            });
            list.addView(card);
        }
    }

    private void exportLocalModel(File file) {
        if (file == null || !file.isFile() || !LocalModelManager.isValidGguf(file)) return;
        pendingExportModel = file;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, file.getName());
        exportLauncher.launch(intent);
    }

    @Override
    public void onDestroy() {
        if (binding != null) binding = null;
        io.shutdownNow();
        super.onDestroy();
    }
}
