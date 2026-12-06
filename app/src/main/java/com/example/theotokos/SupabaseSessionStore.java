package com.example.theotokos;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Stores Supabase session tokens encrypted with an AES key held by Android Keystore.
 */
public final class SupabaseSessionStore {
    private static final String PREFS = "supabase_secure_session";
    private static final String KEY_ALIAS = "theotokos_supabase_session_key";
    private static final int GCM_TAG_BITS = 128;

    private final SharedPreferences preferences;

    public SupabaseSessionStore(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized void save(String accessToken, String refreshToken) throws Exception {
        if (accessToken == null || accessToken.isEmpty()
                || refreshToken == null || refreshToken.isEmpty()) {
            throw new IllegalArgumentException("Missing session tokens");
        }

        EncryptedValue access = encrypt(accessToken);
        EncryptedValue refresh = encrypt(refreshToken);

        preferences.edit()
                .putString("access_iv", access.iv)
                .putString("access_data", access.data)
                .putString("refresh_iv", refresh.iv)
                .putString("refresh_data", refresh.data)
                .apply();
    }

    public synchronized String getRefreshToken() throws Exception {
        return decrypt("refresh_iv", "refresh_data");
    }

    public synchronized String getAccessToken() throws Exception {
        return decrypt("access_iv", "access_data");
    }

    public synchronized boolean hasSession() {
        return preferences.contains("refresh_data") && preferences.contains("refresh_iv");
    }

    public synchronized void clear() {
        preferences.edit().clear().apply();
    }

    private String decrypt(String ivKey, String dataKey) throws Exception {
        String ivValue = preferences.getString(ivKey, null);
        String dataValue = preferences.getString(dataKey, null);
        if (ivValue == null || dataValue == null) return null;

        byte[] iv = Base64.decode(ivValue, Base64.NO_WRAP);
        byte[] encrypted = Base64.decode(dataValue, Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
        return new String(cipher.doFinal(encrypted), java.nio.charset.StandardCharsets.UTF_8);
    }

    private EncryptedValue encrypt(String value) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] encrypted = cipher.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return new EncryptedValue(
                Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP),
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
        );
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }

    private static final class EncryptedValue {
        final String iv;
        final String data;

        EncryptedValue(String iv, String data) {
            this.iv = iv;
            this.data = data;
        }
    }
}
