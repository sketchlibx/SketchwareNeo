package mod.jbk.export;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import kellinwood.security.zipsigner.optional.KeyStoreFileManager;

/** Stores project signing secrets encrypted with an Android Keystore AES key. */
public final class ProjectSigningCredentialsStore {
    public static final String GLOBAL_PROJECT_ID = "__keystore_library__";
    private static final String KEY_ALIAS = "sketchware_neo_project_signing_credentials";
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int IV_LENGTH_BYTES = 12;

    private ProjectSigningCredentialsStore() { }

    public static void save(Context context, String projectId, String keystoreId, String alias,
                            String keystorePassword, String aliasPassword, String algorithm) throws Exception {
        if (isEmpty(projectId) || isEmpty(keystoreId) || isEmpty(alias)
                || isEmpty(keystorePassword) || isEmpty(aliasPassword)) {
            throw new IllegalArgumentException("Complete the keystore and alias credentials before saving.");
        }
        validateCredentials(context, keystoreId, alias, keystorePassword, aliasPassword);
        saveEncrypted(context, projectId, keystoreId, alias, keystorePassword, aliasPassword, algorithm);
    }

    public static void saveForLibrary(Context context, String keystoreId, String alias,
                                      String keystorePassword, String aliasPassword, String algorithm) throws Exception {
        KeystoreRepository.Entry entry = new KeystoreRepository(context).findById(keystoreId);
        if (entry == null) throw new IllegalArgumentException("The selected key store is no longer available.");
        saveForLibrary(context, entry, alias, keystorePassword, aliasPassword, algorithm);
    }

    public static void saveForLibrary(Context context, KeystoreRepository.Entry entry, String alias,
                                      String keystorePassword, String aliasPassword, String algorithm) throws Exception {
        if (entry == null || isEmpty(alias) || isEmpty(keystorePassword) || isEmpty(aliasPassword)) {
            throw new IllegalArgumentException("Complete the keystore and alias credentials before saving.");
        }
        validateCredentials(entry, alias, keystorePassword, aliasPassword);
        String detectedAlgorithm = detectSigningAlgorithm(entry, alias, keystorePassword, aliasPassword, algorithm);
        saveEncrypted(context, GLOBAL_PROJECT_ID, entry.getId(), alias,
                keystorePassword, aliasPassword, detectedAlgorithm);
    }

    private static void saveEncrypted(Context context, String projectId, String keystoreId, String alias,
                                      String keystorePassword, String aliasPassword, String algorithm) throws Exception {
        JSONObject json = new JSONObject();
        json.put("keystore_id", keystoreId);
        json.put("alias", alias);
        json.put("keystore_password", keystorePassword);
        json.put("alias_password", aliasPassword);
        json.put("algorithm", isEmpty(algorithm) ? "SHA256withRSA" : algorithm);

        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(json.toString().getBytes(StandardCharsets.UTF_8));
        File file = getCredentialFile(context, projectId, keystoreId);
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IllegalStateException("Could not create the private signing credentials folder.");
        }
        File temporary = new File(file.getParentFile(), file.getName() + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary, false)) {
            output.write(iv);
            output.write(encrypted);
            output.getFD().sync();
        }
        if (file.exists() && !file.delete()) {
            temporary.delete();
            throw new IllegalStateException("Could not replace the previous signing credentials.");
        }
        if (!temporary.renameTo(file)) {
            temporary.delete();
            throw new IllegalStateException("Could not save the encrypted signing credentials.");
        }
        file.setReadable(false, false);
        file.setWritable(false, false);
        file.setReadable(true, true);
        file.setWritable(true, true);
    }

    private static String detectSigningAlgorithm(KeystoreRepository.Entry entry, String alias,
                                                 String keystorePassword, String aliasPassword,
                                                 String fallback) throws Exception {
        char[] storeSecret = keystorePassword.toCharArray();
        char[] aliasSecret = aliasPassword.toCharArray();
        try {
            KeyStore keyStore = KeyStoreFileManager.loadKeyStore(entry.getPath(), storeSecret);
            Key key = keyStore.getKey(alias, aliasSecret);
            if (!(key instanceof PrivateKey)) {
                throw new IllegalArgumentException("The alias password did not unlock a private key.");
            }
            String keyAlgorithm = key.getAlgorithm();
            if ("RSA".equalsIgnoreCase(keyAlgorithm)) return "SHA256withRSA";
            if ("EC".equalsIgnoreCase(keyAlgorithm) || "ECDSA".equalsIgnoreCase(keyAlgorithm)) return "SHA256withECDSA";
            if ("DSA".equalsIgnoreCase(keyAlgorithm)) return "SHA256withDSA";
            return isEmpty(fallback) ? "SHA256withRSA" : fallback;
        } finally {
            Arrays.fill(storeSecret, '\0');
            Arrays.fill(aliasSecret, '\0');
        }
    }

    public static Credentials get(Context context, String projectId, String keystoreId) {
        if (isEmpty(projectId) || isEmpty(keystoreId)) return null;
        File file = getCredentialFile(context, projectId, keystoreId);
        if ((!file.isFile() || file.length() <= IV_LENGTH_BYTES) && !GLOBAL_PROJECT_ID.equals(projectId)) {
            file = getCredentialFile(context, GLOBAL_PROJECT_ID, keystoreId);
        }
        if (!file.isFile() || file.length() <= IV_LENGTH_BYTES) return null;
        byte[] contents = new byte[(int) Math.min(file.length(), Integer.MAX_VALUE)];
        try (FileInputStream input = new FileInputStream(file)) {
            int offset = 0;
            while (offset < contents.length) {
                int count = input.read(contents, offset, contents.length - offset);
                if (count < 0) break;
                offset += count;
            }
            if (offset != contents.length) return null;
            byte[] iv = Arrays.copyOfRange(contents, 0, IV_LENGTH_BYTES);
            byte[] encrypted = Arrays.copyOfRange(contents, IV_LENGTH_BYTES, contents.length);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            JSONObject json = new JSONObject(new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8));
            if (!keystoreId.equals(json.optString("keystore_id"))) return null;
            return new Credentials(json.optString("alias"), json.optString("keystore_password"),
                    json.optString("alias_password"), json.optString("algorithm", "SHA256withRSA"));
        } catch (Exception exception) {
            return null;
        } finally {
            Arrays.fill(contents, (byte) 0);
        }
    }

    public static void delete(Context context, String projectId, String keystoreId) {
        File file = getCredentialFile(context, projectId, keystoreId);
        if (file.exists()) file.delete();
    }


    private static void validateCredentials(Context context, String keystoreId, String alias,
                                            String keystorePassword, String aliasPassword) throws Exception {
        KeystoreRepository.Entry entry = new KeystoreRepository(context).findById(keystoreId);
        validateCredentials(entry, alias, keystorePassword, aliasPassword);
    }

    private static void validateCredentials(KeystoreRepository.Entry entry, String alias,
                                            String keystorePassword, String aliasPassword) throws Exception {
        if (entry == null || !entry.getFile().isFile()) {
            throw new IllegalArgumentException("The selected key store is no longer available.");
        }
        char[] storeSecret = keystorePassword.toCharArray();
        char[] aliasSecret = aliasPassword.toCharArray();
        try {
            KeyStore keyStore = KeyStoreFileManager.loadKeyStore(entry.getPath(), storeSecret);
            if (!keyStore.containsAlias(alias)) {
                throw new IllegalArgumentException("The selected alias does not exist in this key store.");
            }
            if (!keyStore.isKeyEntry(alias)) {
                throw new IllegalArgumentException("The selected alias is not a private-key certificate.");
            }
            Key key = keyStore.getKey(alias, aliasSecret);
            if (!(key instanceof PrivateKey)) {
                throw new IllegalArgumentException("The alias password did not unlock a private key.");
            }
        } finally {
            Arrays.fill(storeSecret, '\0');
            Arrays.fill(aliasSecret, '\0');
        }
    }

    private static SecretKey getOrCreateSecretKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }

    private static File getCredentialFile(Context context, String projectId, String keystoreId) {
        return new File(new File(context.getApplicationContext().getNoBackupFilesDir(), "project_signing"),
                sha256(projectId + "\n" + keystoreId) + ".bin");
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte item : digest) result.append(String.format(java.util.Locale.ROOT, "%02x", item & 0xff));
            return result.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private static boolean isEmpty(String value) { return value == null || value.trim().isEmpty(); }

    public static final class Credentials {
        public final String alias;
        public final String keystorePassword;
        public final String aliasPassword;
        public final String algorithm;

        private Credentials(String alias, String keystorePassword, String aliasPassword, String algorithm) {
            this.alias = alias;
            this.keystorePassword = keystorePassword;
            this.aliasPassword = aliasPassword;
            this.algorithm = algorithm;
        }

        public GetKeyStoreCredentialsDialog.Credentials toSigningCredentials(String keystorePath) {
            return new GetKeyStoreCredentialsDialog.Credentials(keystorePath, algorithm,
                    keystorePassword, alias, aliasPassword);
        }
    }
}
