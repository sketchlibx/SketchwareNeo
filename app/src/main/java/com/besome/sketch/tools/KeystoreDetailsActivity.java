package com.besome.sketch.tools;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.util.Locale;

import mod.jbk.export.KeystoreRepository;
import pro.sketchware.databinding.ActivityKeystoreDetailsBinding;

public final class KeystoreDetailsActivity extends BaseAppCompatActivity {
    public static final String EXTRA_ENTRY_ID = "keystore_entry_id";

    private ActivityKeystoreDetailsBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ActivityKeystoreDetailsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        String id = getIntent().getStringExtra(EXTRA_ENTRY_ID);
        KeystoreRepository.Entry entry = new KeystoreRepository(this).findById(id);
        if (entry == null) {
            Snackbar.make(binding.getRoot(), "This key store is no longer available.", Snackbar.LENGTH_LONG).show();
            finish();
            return;
        }

        File file = entry.getFile();
        binding.name.setText(entry.getName());
        binding.source.setText(entry.isImported() ? "Imported signing key" : "Created in Sketchware Neo");
        binding.alias.setText(entry.getAlias().isEmpty() ? "Not set" : entry.getAlias());
        binding.fileName.setText(file.getName());
        binding.path.setText(file.getAbsolutePath());
        binding.fileSize.setText(String.format(Locale.getDefault(), "%.1f KB · %s",
                file.length() / 1024f, file.exists() ? "Available" : "Missing"));

        binding.copyAlias.setOnClickListener(v -> copy(entry.getAlias(), "Alias"));
        binding.copyFileName.setOnClickListener(v -> copy(file.getName(), "File name"));
        binding.copyPath.setOnClickListener(v -> copy(file.getAbsolutePath(), "Stored location"));
    }

    private void copy(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            Snackbar.make(binding.getRoot(), label + " is not available.", Snackbar.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager != null) manager.setPrimaryClip(ClipData.newPlainText(label, value));
        Snackbar.make(binding.getRoot(), label + " copied.", Snackbar.LENGTH_SHORT).show();
    }
}
