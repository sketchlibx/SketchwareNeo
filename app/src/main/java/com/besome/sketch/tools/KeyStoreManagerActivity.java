package com.besome.sketch.tools;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import a.a.a.wq;
import dev.sketchlibx.filepicker.FilePickerCallback;
import dev.sketchlibx.filepicker.FilePickerDialogFragment;
import dev.sketchlibx.filepicker.FilePickerOptions;
import mod.jbk.export.KeystoreRepository;
import mod.jbk.export.ProjectSigningCredentialsStore;
import pro.sketchware.R;
import pro.sketchware.databinding.ActivityKeystoreManagerBinding;
import pro.sketchware.databinding.ItemKeystoreBinding;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;

public class KeyStoreManagerActivity extends BaseAppCompatActivity {
    public static final String EXTRA_RETURN_AFTER_IMPORT = "return_after_keystore_import";
    public static final String EXTRA_IMPORTED_ENTRY_ID = "imported_keystore_entry_id";
    private boolean returnAfterImport;
    private boolean returnedImportedEntry;
    private KeystoreRepository repository;
    private KeyStoreAdapter adapter;
    private ActivityKeystoreManagerBinding binding;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ActivityKeystoreManagerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        returnAfterImport = getIntent().getBooleanExtra(EXTRA_RETURN_AFTER_IMPORT, false);
        repository = new KeystoreRepository(this);
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Key Stores");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        binding.keystoreList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new KeyStoreAdapter();
        binding.keystoreList.setAdapter(adapter);
        binding.fabCreateKeystore.setOnClickListener(v -> openCertificateCreator());
    }

    @Override
    public void onResume() {
        super.onResume();
        repository.migrateLegacyKeystore(wq.j());
        refreshEntries();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.keystore_manager_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_import_keystore) {
            openKeystorePicker();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void refreshEntries() {
        List<KeystoreRepository.Entry> entries = repository.getEntries();
        adapter.setEntries(entries);
        binding.emptyState.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openCertificateCreator() {
        String id = repository.createEntryId();
        Intent intent = new Intent(this, NewKeyStoreActivity.class);
        intent.putExtra(KeystoreRepository.EXTRA_ENTRY_ID, id);
        intent.putExtra(KeystoreRepository.EXTRA_TARGET_PATH, repository.getTargetPath(id));
        startActivity(intent);
    }

    private void openKeystorePicker() {
        FilePickerOptions options = new FilePickerOptions();
        options.setExtensions(new String[]{"jks", "keystore", "bks", "p12", "pfx"});
        options.setTitle("Import a keystore");
        FilePickerCallback callback = new FilePickerCallback() {
            @Override
            public void onFileSelected(@NotNull File file) {
                try {
                    KeystoreRepository.Entry imported = repository.importKeystore(file);
                    showImportedCredentialsDialog(imported);
                } catch (IOException e) {
                    SketchwareUtil.toastError(e.getMessage() == null
                            ? "Unable to import this keystore." : e.getMessage());
                }
            }
        };
        new FilePickerDialogFragment(options, callback)
                .show(getSupportFragmentManager(), "keystore_import_picker");
    }

    private void showEntryMenu(View anchor, KeystoreRepository.Entry entry) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenuInflater().inflate(R.menu.keystore_entry_menu, popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_keystore_details) {
                openEntryDetails(entry);
                return true;
            }
            if (item.getItemId() == R.id.action_keystore_delete) {
                confirmDeleteEntry(entry);
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void confirmDeleteEntry(KeystoreRepository.Entry entry) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete key store?")
                .setMessage("Delete \"" + entry.getName() + "\" from Sketchware Neo? Projects using this key store will need another signing key selected before their next release build.")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    try {
                        repository.deleteEntry(entry.getId());
                        refreshEntries();
                        SketchwareUtil.toast("Deleted " + entry.getName());
                    } catch (IOException exception) {
                        SketchwareUtil.toastError(exception.getMessage() == null
                                ? "Could not delete this key store." : exception.getMessage());
                    }
                })
                .show();
    }

    private void openEntryDetails(KeystoreRepository.Entry entry) {
        Intent intent = new Intent(this, KeystoreDetailsActivity.class);
        intent.putExtra(KeystoreDetailsActivity.EXTRA_ENTRY_ID, entry.getId());
        startActivity(intent);
    }

    private void showImportedCredentialsDialog(KeystoreRepository.Entry entry) {
        int side = Math.round(getResources().getDisplayMetrics().density * 20);
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(side, side / 2, side, 0);

        TextInputLayout aliasLayout = createInputLayout("Key alias");
        TextInputEditText aliasInput = createInput();
        aliasLayout.addView(aliasInput);
        fields.addView(aliasLayout);

        TextInputLayout storePasswordLayout = createInputLayout("Key store password");
        TextInputEditText storePasswordInput = createInput();
        storePasswordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        storePasswordLayout.addView(storePasswordInput);
        fields.addView(storePasswordLayout);

        TextInputLayout aliasPasswordLayout = createInputLayout("Alias password");
        TextInputEditText aliasPasswordInput = createInput();
        aliasPasswordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        aliasPasswordLayout.addView(aliasPasswordInput);
        fields.addView(aliasPasswordLayout);

        TextView note = new TextView(this);
        note.setText("Credentials are checked against the imported private key and encrypted with Android Keystore. Passwords are never displayed in key-store details.");
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        note.setTextColor(ThemeUtils.getColor(this, R.attr.colorOnSurfaceVariant));
        note.setPadding(0, side / 2, 0, 0);
        fields.addView(note);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Set signing details")
                .setMessage("Enter the signing alias and passwords for " + entry.getName() + ".")
                .setView(fields)
                .setPositiveButton("Verify and save", null)
                .create();
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        boolean[] committed = {false};
        dialog.setOnDismissListener(ignored -> {
            if (!committed[0]) repository.discardPendingImport(entry);
        });
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String alias = valueOf(aliasInput);
            String storePassword = valueOf(storePasswordInput);
            String aliasPassword = valueOf(aliasPasswordInput);
            if (alias.isEmpty()) {
                aliasLayout.setError("Enter the alias");
                return;
            }
            if (storePassword.isEmpty()) {
                storePasswordLayout.setError("Enter the key store password");
                return;
            }
            if (aliasPassword.isEmpty()) {
                aliasPasswordLayout.setError("Enter the alias password");
                return;
            }
            boolean credentialsSaved = false;
            try {
                ProjectSigningCredentialsStore.saveForLibrary(this, entry, alias, storePassword, aliasPassword, null);
                credentialsSaved = true;
                KeystoreRepository.Entry committedEntry = repository.commitImportedEntry(entry, alias);
                committed[0] = true;
                credentialsSaved = false;
                refreshEntries();
                dialog.dismiss();
                SketchwareUtil.toast("Signing details verified and saved securely");
                returnImportedEntry(committedEntry);
            } catch (Exception error) {
                if (credentialsSaved) {
                    ProjectSigningCredentialsStore.delete(this, ProjectSigningCredentialsStore.GLOBAL_PROJECT_ID, entry.getId());
                }
                String message = error.getMessage() == null ? "Could not verify the key store credentials." : error.getMessage();
                new MaterialAlertDialogBuilder(this).setTitle("Could not verify key store")
                        .setMessage(message).setPositiveButton("OK", null).show();
            } finally {
                storePasswordInput.setText("");
                aliasPasswordInput.setText("");
            }
        }));
        dialog.show();
    }

    private void returnImportedEntry(KeystoreRepository.Entry entry) {
        if (!returnAfterImport || returnedImportedEntry || entry == null || isFinishing()) return;
        returnedImportedEntry = true;
        Intent result = new Intent();
        result.putExtra(EXTRA_IMPORTED_ENTRY_ID, entry.getId());
        setResult(RESULT_OK, result);
        finish();
    }

    private TextInputLayout createInputLayout(String hint) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(hint);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        layout.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return layout;
    }

    private TextInputEditText createInput() {
        TextInputEditText input = new TextInputEditText(this);
        input.setSingleLine(true);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return input;
    }

    private static String valueOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private final class KeyStoreAdapter extends RecyclerView.Adapter<KeyStoreAdapter.EntryHolder> {
        private final ArrayList<KeystoreRepository.Entry> entries = new ArrayList<>();

        void setEntries(List<KeystoreRepository.Entry> newEntries) {
            entries.clear();
            entries.addAll(newEntries);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public EntryHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemKeystoreBinding binding = ItemKeystoreBinding.inflate(getLayoutInflater(), parent, false);
            return new EntryHolder(binding);
        }

        @Override
        public void onBindViewHolder(@NonNull EntryHolder holder, int position) {
            KeystoreRepository.Entry entry = entries.get(position);
            holder.binding.keystoreName.setText(entry.getName());
            holder.binding.keystoreAlias.setText(entry.getAlias().isEmpty()
                    ? "Alias will be requested when signing" : "Alias: " + entry.getAlias());
            holder.binding.keystoreSource.setText(entry.isImported() ? "Imported" : "Sketchware Neo");
            holder.itemView.setOnClickListener(v -> openEntryDetails(entry));
            holder.binding.keystoreMore.setOnClickListener(v -> showEntryMenu(v, entry));
        }

        @Override
        public int getItemCount() {
            return entries.size();
        }

        final class EntryHolder extends RecyclerView.ViewHolder {
            final ItemKeystoreBinding binding;

            EntryHolder(ItemKeystoreBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
