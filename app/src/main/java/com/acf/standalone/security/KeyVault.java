package com.acf.standalone.security;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.Key;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.spec.GCMParameterSpec;

public final class KeyVault {
    private static final String DEFAULT_ALIAS = "nexora_v8_aes_gcm";
    private final SharedPreferences prefs;
    private final String alias;

    public KeyVault(SharedPreferences prefs) {
        this(prefs, DEFAULT_ALIAS);
    }

    public KeyVault(SharedPreferences prefs, String alias) {
        this.prefs = prefs;
        this.alias = (alias == null || alias.trim().isEmpty()) ? DEFAULT_ALIAS : alias.trim();
    }

    public String getAlias() {
        return alias;
    }

    private synchronized Key getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(alias)) {
            generateFreshKey();
        }
        return ks.getKey(alias, null);
    }

    private synchronized void generateFreshKey() throws Exception {
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        kg.generateKey();
    }

    public synchronized void resetInvalidatedKeystoreAlias() {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(alias)) {
                ks.deleteEntry(alias);
            }
            generateFreshKey();
        } catch (Exception ignored) {}
    }

    public void saveSecret(String uid, String slotName, String plaintext) throws Exception {
        if (uid == null || uid.isEmpty()) throw new IllegalStateException("Active user ID required");
        String aadKey = "vault_" + uid + "_" + slotName;
        byte[] cipherBytes;
        byte[] iv;
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            c.updateAAD(aadKey.getBytes(StandardCharsets.UTF_8));
            cipherBytes = c.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            iv = c.getIV();
        } catch (InvalidKeyException invEx) {
            throw new IllegalStateException("Keystore key invalidated; explicit user recovery required.", invEx);
        }
        byte[] combined = new byte[iv.length + cipherBytes.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(cipherBytes, 0, combined, iv.length, cipherBytes.length);
        if (!prefs.edit().putString(aadKey, Base64.encodeToString(combined, Base64.NO_WRAP)).commit()) {
            throw new IllegalStateException("Failed to commit encrypted secret");
        }
    }

    public String readSecret(String uid, String slotName) throws Exception {
        if (uid == null || uid.isEmpty()) return "";
        String aadKey = "vault_" + uid + "_" + slotName;
        String encoded = prefs.getString(aadKey, "");
        if (encoded.isEmpty()) return "";
        try {
            byte[] combined = Base64.decode(encoded, Base64.NO_WRAP);
            if (combined.length < 13) {
                prefs.edit().remove(aadKey).apply();
                return null;
            }
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, combined, 0, 12));
            c.updateAAD(aadKey.getBytes(StandardCharsets.UTF_8));
            return new String(c.doFinal(combined, 12, combined.length - 12), StandardCharsets.UTF_8);
        } catch (InvalidKeyException invEx) {
            // Do NOT silently wipe the KeyStore alias; fail safely and let user choose explicit recovery
            return null;
        } catch (javax.crypto.AEADBadTagException | java.security.KeyStoreException | IllegalArgumentException badEx) {
            // Corrupted ciphertext or keystore mismatch: purge only this broken entry
            prefs.edit().remove(aadKey).apply();
            return null;
        } catch (java.security.GeneralSecurityException secEx) {
            return null;
        }
    }

    public void removeSecret(String uid, String slotName) {
        if (uid == null || uid.isEmpty()) return;
        prefs.edit().remove("vault_" + uid + "_" + slotName).apply();
    }

    public int removeAllSecretsForUser(String uid) {
        if (uid == null || uid.isEmpty()) return 0;
        String prefix = "vault_" + uid + "_";
        SharedPreferences.Editor ed = prefs.edit();
        int count = 0;
        for (String key : prefs.getAll().keySet()) {
            if (key != null && key.startsWith(prefix)) {
                ed.remove(key);
                count++;
            }
        }
        ed.commit();
        return count;
    }
}
