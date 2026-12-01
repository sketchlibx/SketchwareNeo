package mod.jbk.export;

import android.app.Activity;
import android.content.DialogInterface;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.LinkedList;

import a.a.a.wq;
import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.databinding.DialogKeystoreCredentialsBinding;
import pro.sketchware.utility.SketchwareUtil;

public class GetKeyStoreCredentialsDialog {

    private final MaterialAlertDialogBuilder dialog;
    private final DialogKeystoreCredentialsBinding binding;
    private CredentialsReceiver receiver;
    private CancelListener cancelListener;
    private SigningMode mode;
    private String fixedKeystorePath;
    private String fixedAlias;
    private AlertDialog shownDialog;

    public GetKeyStoreCredentialsDialog(Activity activity, int iconResourceId, String title, String noticeText) {
        dialog = new MaterialAlertDialogBuilder(activity);
        dialog.setIcon(iconResourceId);
        dialog.setTitle(title);
        dialog.setMessage(noticeText);
        dialog.setNegativeButton(Helper.getResString(R.string.common_word_cancel), (dialog1, which) -> notifyCanceled());
        dialog.setOnCancelListener(ignored -> notifyCanceled());
        dialog.setPositiveButton(Helper.getResString(R.string.common_word_next), null);

        binding = DialogKeystoreCredentialsBinding.inflate(LayoutInflater.from(activity));
        dialog.setView(binding.getRoot());
        setupSpinner(activity);
        mode = SigningMode.OWN_KEY_STORE;
        binding.actSigningMode.setText(SigningMode.OWN_KEY_STORE.label, false);
        binding.etSigningAlgorithm.setText("SHA256withRSA");
        updateInputFieldsState();
    }

    /** Creates a signing prompt for one preselected custom key store. */
    public GetKeyStoreCredentialsDialog(Activity activity, int iconResourceId, String title,
                                        String noticeText, String keystorePath, String alias) {
        this(activity, iconResourceId, title, noticeText);
        fixedKeystorePath = keystorePath;
        fixedAlias = alias;
        binding.tilSigningMode.setVisibility(View.GONE);
        binding.etAlias.setText(alias == null ? "" : alias);
        binding.etSigningAlgorithm.setText("SHA256withRSA");
    }

    private void setupSpinner(Activity activity) {
        String[] dropdownItems = getDropdownItems();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, dropdownItems);
        binding.actSigningMode.setAdapter(adapter);
        binding.actSigningMode.setOnItemClickListener((parent, view, position, id) -> {
            mode = SigningMode.values()[position];
            updateInputFieldsState();
        });
    }

    private String[] getDropdownItems() {
        LinkedList<String> labels = new LinkedList<>();
        for (SigningMode signingMode : SigningMode.values()) labels.add(signingMode.label);
        return labels.toArray(new String[0]);
    }

    private void updateInputFieldsState() {
        boolean signingWithKeyStore = fixedKeystorePath != null || mode == SigningMode.OWN_KEY_STORE;
        boolean showAlgorithm = signingWithKeyStore || mode == SigningMode.TESTKEY;
        binding.tilAlias.setVisibility(signingWithKeyStore ? View.VISIBLE : View.GONE);
        binding.tilKeystorePassword.setVisibility(signingWithKeyStore ? View.VISIBLE : View.GONE);
        binding.tilPassword.setVisibility(signingWithKeyStore ? View.VISIBLE : View.GONE);
        binding.tilSigningAlgorithm.setVisibility(showAlgorithm ? View.VISIBLE : View.GONE);
        binding.tilAlias.setEnabled(signingWithKeyStore);
        binding.tilKeystorePassword.setEnabled(signingWithKeyStore);
        binding.tilPassword.setEnabled(signingWithKeyStore);
        binding.tilSigningAlgorithm.setEnabled(showAlgorithm);
    }

    private void onNextButtonClick(DialogInterface dialogInterface) {
        if (fixedKeystorePath != null || mode == SigningMode.OWN_KEY_STORE) {
            String keyStorePath = fixedKeystorePath == null ? wq.j() : fixedKeystorePath;
            if (!new File(keyStorePath).isFile()) {
                SketchwareUtil.toastError("Keystore not found");
                return;
            }
            if (validateInputs()) {
                dialogInterface.dismiss();
                receiver.gotCredentials(new Credentials(
                        keyStorePath,
                        Helper.getText(binding.etSigningAlgorithm),
                        Helper.getText(binding.etKeystorePassword),
                        Helper.getText(binding.etAlias),
                        Helper.getText(binding.etPassword)
                ));
            }
        } else if (mode == SigningMode.TESTKEY) {
            dialogInterface.dismiss();
            receiver.gotCredentials(new Credentials(Helper.getText(binding.etSigningAlgorithm)));
        } else if (mode == SigningMode.DONT_SIGN) {
            dialogInterface.dismiss();
            receiver.gotCredentials(null);
        }
    }

    private boolean validateInputs() {
        boolean valid = true;
        if (TextUtils.isEmpty(binding.etAlias.getText())) {
            binding.tilAlias.setError("Alias can't be empty");
            valid = false;
        } else binding.tilAlias.setError(null);

        if (TextUtils.isEmpty(binding.etKeystorePassword.getText())) {
            binding.tilKeystorePassword.setError("Keystore password can't be empty");
            valid = false;
        } else binding.tilKeystorePassword.setError(null);

        if (TextUtils.isEmpty(binding.etPassword.getText())) {
            binding.tilPassword.setError("Alias password can't be empty");
            valid = false;
        } else binding.tilPassword.setError(null);

        if (TextUtils.isEmpty(binding.etSigningAlgorithm.getText())) {
            binding.tilSigningAlgorithm.setError("Algorithm can't be empty");
            valid = false;
        } else binding.tilSigningAlgorithm.setError(null);
        return valid;
    }

    public void show() {
        if (fixedAlias == null || fixedAlias.isEmpty()) binding.etAlias.requestFocus();
        shownDialog = dialog.create();
        shownDialog.setOnShowListener(ignored -> shownDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> onNextButtonClick(shownDialog)));
        shownDialog.show();
    }

    public void setListener(CredentialsReceiver receiver) {
        this.receiver = receiver;
    }

    public void setCancelListener(CancelListener listener) {
        cancelListener = listener;
    }

    private void notifyCanceled() {
        if (cancelListener != null) cancelListener.onCanceled();
    }

    private enum SigningMode {
        OWN_KEY_STORE("Sign using keystore"),
        TESTKEY("Sign using a test key"),
        DONT_SIGN("Don't sign");

        private final String label;
        SigningMode(String label) { this.label = label; }
    }

    public interface CredentialsReceiver {
        void gotCredentials(Credentials credentials);
    }

    public interface CancelListener {
        void onCanceled();
    }

    public static class Credentials {
        private final boolean signWithTestkey;
        private final String keyStorePath;
        private final String keyStorePassword;
        private final String keyAlias;
        private final String keyPassword;
        private final String signingAlgorithm;

        public Credentials(String signingAlgorithm) {
            signWithTestkey = true;
            keyStorePath = null;
            keyStorePassword = null;
            keyAlias = null;
            keyPassword = null;
            this.signingAlgorithm = signingAlgorithm;
        }

        public Credentials(String signingAlgorithm, String keyPassword, String keyAlias, String keyStorePassword) {
            this(wq.j(), signingAlgorithm, keyStorePassword, keyAlias, keyPassword);
        }

        public Credentials(String keyStorePath, String signingAlgorithm, String keyStorePassword,
                           String keyAlias, String keyPassword) {
            signWithTestkey = false;
            this.keyStorePath = keyStorePath;
            this.keyStorePassword = keyStorePassword;
            this.keyAlias = keyAlias;
            this.keyPassword = keyPassword;
            this.signingAlgorithm = signingAlgorithm;
        }

        public boolean isForSigningWithTestkey() { return signWithTestkey; }
        public String getKeyStorePath() { return keyStorePath; }
        public String getKeyStorePassword() { return keyStorePassword; }
        public String getKeyAlias() { return keyAlias; }
        public String getKeyPassword() { return keyPassword; }
        public String getSigningAlgorithm() { return signingAlgorithm; }
    }
}
