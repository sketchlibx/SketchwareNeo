package kellinwood.security.zipsigner.optional;


import org.spongycastle.jce.provider.BouncyCastleProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.security.Key;
import java.security.KeyStore;
import java.security.Provider;
import java.security.Security;
import java.security.cert.Certificate;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;

import kellinwood.logging.Logger;



/**
 */
public class KeyStoreFileManager {

    static Provider provider = new BouncyCastleProvider();

    public static Provider getProvider() { return provider; }

    public static void setProvider(Provider provider) {
        if (KeyStoreFileManager.provider != null) Security.removeProvider( KeyStoreFileManager.provider.getName());
        KeyStoreFileManager.provider = provider;
        Security.addProvider( provider);
    }

    static Logger logger = Logger.getLogger( KeyStoreFileManager.class);

    static {
        // Add the spongycastle version of the BC provider so that the implementation classes returned
        // from the keystore are all from the spongycastle libs.
        Security.addProvider(getProvider());
    }


    public static KeyStore loadKeyStore( String keystorePath, String encodedPassword)
        throws Exception{
        char[] password = null;
        try {
            if (encodedPassword != null) {
                password = PasswordObfuscator.getInstance().decodeKeystorePassword( keystorePath, encodedPassword);
            }
            return loadKeyStore(keystorePath, password);
        } finally {
            if (password != null) PasswordObfuscator.flush(password);
        }
    }

    public static KeyStore createKeyStore( String keystorePath, char[] password)
        throws Exception
    {
        KeyStore ks = null;
        if (keystorePath.toLowerCase().endsWith(".bks")) {
            ks = KeyStore.getInstance("bks", new BouncyCastleProvider());
        }
        else ks = new JksKeyStore();
        ks.load(null, password);

        return ks;
    }

    public static KeyStore loadKeyStore(String keystorePath, char[] password) throws Exception {
        File file = new File(keystorePath);
        if (!file.isFile() || file.length() == 0L) {
            throw new IOException("The keystore file is missing or empty.");
        }

        String name = file.getName().toLowerCase(Locale.ROOT);
        boolean bksExtension = name.endsWith(".bks");
        boolean jksSignature = hasJksSignature(file);
        if (jksSignature) return loadJks(file, password);

        String[] formats = bksExtension
                ? new String[]{"BKS", "PKCS12", "JKS"}
                : new String[]{"PKCS12", "JKS", "BKS"};
        List<Exception> failures = new ArrayList<>();
        for (String format : formats) {
            try {
                return loadWithType(file, password, format);
            } catch (Exception error) {
                failures.add(error);
            }
        }
        Exception best = chooseKeystoreFailure(failures);
        String message = best == null ? "unsupported or invalid keystore" : best.getMessage();
        if (message == null || message.trim().isEmpty() || isWrongFormatError(best)) {
            message = "The file is not a supported JKS, BKS or PKCS#12 keystore, or its password is incorrect.";
        } else if (!message.toLowerCase(Locale.ROOT).contains("password")) {
            message = "Could not read the signing keystore: " + message;
        }
        RuntimeException exception = new RuntimeException("Failed to load keystore: " + message, best);
        for (Exception failure : failures) {
            if (failure != best) exception.addSuppressed(failure);
        }
        throw exception;
    }

    private static KeyStore loadJks(File file, char[] password) throws Exception {
        Exception platformError = null;
        try {
            KeyStore store = KeyStore.getInstance("JKS");
            try (FileInputStream input = new FileInputStream(file)) {
                store.load(input, password);
            }
            return store;
        } catch (Exception error) {
            platformError = error;
        }
        try {
            KeyStore store = new JksKeyStore();
            try (FileInputStream input = new FileInputStream(file)) {
                store.load(input, password);
            }
            return store;
        } catch (Exception customError) {
            if (platformError != null) customError.addSuppressed(platformError);
            throw customError;
        }
    }

    private static Exception chooseKeystoreFailure(List<Exception> failures) {
        if (failures == null || failures.isEmpty()) return null;
        for (int i = failures.size() - 1; i >= 0; i--) {
            Exception error = failures.get(i);
            String message = error.getMessage();
            if (message == null) continue;
            String lower = message.toLowerCase(Locale.ROOT);
            if (lower.contains("password") || lower.contains("tampered")
                    || lower.contains("integrity") || lower.contains("mac invalid")) return error;
        }
        for (int i = failures.size() - 1; i >= 0; i--) {
            Exception error = failures.get(i);
            if (!isWrongFormatError(error)) return error;
        }
        return failures.get(0);
    }

    private static boolean hasJksSignature(File file) throws IOException {
        try (FileInputStream input = new FileInputStream(file)) {
            int first = input.read();
            int second = input.read();
            int third = input.read();
            int fourth = input.read();
            return first == 0xFE && second == 0xED && third == 0xFE && fourth == 0xED;
        }
    }

    private static boolean isWrongFormatError(Exception error) {
        if (error == null || error.getMessage() == null) return true;
        String lower = error.getMessage().toLowerCase(Locale.ROOT);
        return lower.contains("not a javakeystore") || lower.contains("not a java keystore")
                || lower.contains("wrong version") || lower.contains("der input")
                || lower.contains("stream does not represent") || lower.contains("unrecognized keystore format");
    }

    private static KeyStore loadWithType(File file, char[] password, String type) throws Exception {
        if ("JKS".equals(type)) return loadJks(file, password);
        if ("BKS".equals(type)) {
            KeyStore store = KeyStore.getInstance("BKS", getProvider());
            try (FileInputStream input = new FileInputStream(file)) {
                store.load(input, password);
            }
            return store;
        }
        Exception platformError;
        try {
            KeyStore store = KeyStore.getInstance("PKCS12");
            try (FileInputStream input = new FileInputStream(file)) {
                store.load(input, password);
            }
            return store;
        } catch (Exception error) {
            platformError = error;
        }
        try {
            KeyStore store = KeyStore.getInstance("PKCS12", getProvider());
            try (FileInputStream input = new FileInputStream(file)) {
                store.load(input, password);
            }
            return store;
        } catch (Exception providerError) {
            providerError.addSuppressed(platformError);
            throw providerError;
        }
    }

    public static void writeKeyStore( KeyStore ks, String keystorePath, String encodedPassword)
        throws Exception
    {
        char[] password = null;
        try {
            password = PasswordObfuscator.getInstance().decodeKeystorePassword( keystorePath, encodedPassword);
            writeKeyStore( ks, keystorePath, password);
        } finally {
            if (password != null) PasswordObfuscator.flush(password);
        }
    }

    public static void writeKeyStore( KeyStore ks, String keystorePath, char[] password)
        throws Exception
    {

        File keystoreFile = new File( keystorePath);
        try {
            if (keystoreFile.exists()) {
                // I've had some trouble saving new verisons of the keystore file in which the file becomes empty/corrupt.
                // Saving the new version to a new file and creating a backup of the old version.
                File tmpFile = File.createTempFile( keystoreFile.getName(), null, keystoreFile.getParentFile());
                FileOutputStream fos = new FileOutputStream( tmpFile);
                ks.store(fos, password);
                fos.flush();
                fos.close();
                /* create a backup of the previous version
                int i = 1;
                File backup = new File( keystorePath + "." + i + ".bak");
                while (backup.exists()) {
                    i += 1;
                    backup = new File( keystorePath + "." + i + ".bak");
                }
                renameTo(keystoreFile, backup);
                */
                renameTo(tmpFile, keystoreFile);
            } else {
                FileOutputStream fos = new FileOutputStream( keystorePath);
                ks.store(fos, password);
                fos.close();
            }
        } catch (Exception x) {
            try {
                File logfile = File.createTempFile("zipsigner-error", ".log", keystoreFile.getParentFile());
                PrintWriter pw = new PrintWriter(new FileWriter( logfile));
                x.printStackTrace( pw);
                pw.flush();
                pw.close();
            } catch (Exception y) {}
            throw x;
        }
    }


    static void copyFile(File srcFile, File destFile, boolean preserveFileDate) throws IOException {
        if (destFile.exists() && destFile.isDirectory()) {
            throw new IOException("Destination '" + destFile + "' exists but is a directory");
        }

        FileInputStream input = new FileInputStream(srcFile);
        try {
            FileOutputStream output = new FileOutputStream(destFile);
            try {
                byte[] buffer = new byte[4096];
                long count = 0;
                int n = 0;
                while (-1 != (n = input.read(buffer))) {
                    output.write(buffer, 0, n);
                    count += n;
                }
            } finally {
                try { output.close();  } catch (IOException x) {} // Ignore
            }
        } finally {
            try { input.close(); } catch (IOException x) {}
        }

        if (srcFile.length() != destFile.length()) {
            throw new IOException("Failed to copy full contents from '" +
                srcFile + "' to '" + destFile + "'");
        }
        if (preserveFileDate) {
            destFile.setLastModified(srcFile.lastModified());
        }
    }


    public static void renameTo(File fromFile, File toFile)
        throws IOException
    {
        copyFile(fromFile, toFile, true);
        if (!fromFile.delete()) throw new IOException("Failed to delete " + fromFile);
    }

    public static void deleteKey(String storePath, String storePass, String keyName)
        throws Exception
    {
        KeyStore ks = loadKeyStore( storePath, storePass);
        ks.deleteEntry( keyName);
        writeKeyStore(ks, storePath, storePass);
    }

    public static String renameKey( String keystorePath, String storePass, String oldKeyName, String newKeyName, String keyPass)
        throws Exception
    {
        char[] keyPw = null;

        try {
            KeyStore ks = loadKeyStore(keystorePath, storePass);
            if (ks instanceof JksKeyStore) newKeyName = newKeyName.toLowerCase();

            if (ks.containsAlias(newKeyName)) throw new KeyNameConflictException();

            keyPw = PasswordObfuscator.getInstance().decodeAliasPassword( keystorePath, oldKeyName, keyPass);
            Key key = ks.getKey(oldKeyName, keyPw);
            Certificate cert = ks.getCertificate( oldKeyName);

            ks.setKeyEntry(newKeyName, key, keyPw, new Certificate[] { cert});
            ks.deleteEntry( oldKeyName);

            writeKeyStore(ks, keystorePath, storePass);
            return newKeyName;
        }
        finally {
            PasswordObfuscator.flush(keyPw);
        }
    }

    public static KeyStore.Entry getKeyEntry( String keystorePath, String storePass, String keyName, String keyPass)
        throws Exception
    {
        char[] keyPw = null;
        KeyStore.PasswordProtection passwordProtection = null;

        try {
            KeyStore ks = loadKeyStore(keystorePath, storePass);
            keyPw = PasswordObfuscator.getInstance().decodeAliasPassword( keystorePath, keyName, keyPass);
            passwordProtection = new KeyStore.PasswordProtection(keyPw);
            return ks.getEntry( keyName, passwordProtection);
        }
        finally {
            if (keyPw != null) PasswordObfuscator.flush(keyPw);
            if (passwordProtection != null) passwordProtection.destroy();
        }
    }

    public static boolean containsKey( String keystorePath, String storePass, String keyName)
        throws Exception
    {
        KeyStore ks = loadKeyStore(keystorePath, storePass);
        return ks.containsAlias( keyName);
    }


    /**
     *
     * @param keystorePath
     * @param encodedPassword
     * @throws Exception if the password is invalid
     */
    public static void validateKeystorePassword( String keystorePath, String encodedPassword)
        throws Exception
    {
        char[] password = null;
        try {
            KeyStore ks = KeyStoreFileManager.loadKeyStore( keystorePath, encodedPassword);
        } finally {
            if (password != null) PasswordObfuscator.flush(password);
        }

    }

    /**
     *
     * @param keystorePath
     * @param keyName
     * @param encodedPassword
     * @throws java.security.UnrecoverableKeyException if the password is invalid
     */
    public static void validateKeyPassword( String keystorePath, String keyName, String encodedPassword)
        throws Exception
    {
        char[] password = null;
        try {
            KeyStore ks = KeyStoreFileManager.loadKeyStore( keystorePath, (char[])null);
            password = PasswordObfuscator.getInstance().decodeAliasPassword(keystorePath,keyName, encodedPassword);
            ks.getKey(keyName, password);
        } finally {
            if (password != null) PasswordObfuscator.flush(password);
        }

    }
}
