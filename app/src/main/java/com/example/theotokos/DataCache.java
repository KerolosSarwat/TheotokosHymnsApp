package com.example.theotokos;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.Keep;

import com.google.gson.Gson;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

@Keep
public class DataCache {
    private static final String TAG = "DataCache";
    private static final String PREF_FILE_NAME = "my_prefs";
    private static final String KEY_USER = "user";
    private static final String KEY_CONFIG = "config";
    private static final String KEY_USER_ENCRYPTED = "user_encrypted";
    private static final String KEY_CONFIG_ENCRYPTED = "config_encrypted";
    private static final String KEY_ALIAS = "theotokos_local_cache_key";
    private static final int GCM_TAG_BITS = 128;

    private final SharedPreferences preferences;
    private final Gson gson = new Gson();

    DataCache(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREF_FILE_NAME, Context.MODE_PRIVATE);
    }

    public static DataCache getInstance(Context context) {
        return new DataCache(context);
    }

    /**
     * The login credential is never persisted in the local user snapshot.
     * Cached profile/config JSON is encrypted with an Android Keystore AES-GCM key.
     */
    public synchronized void saveUser(User user) {
        if (user == null) {
            clearUser();
            return;
        }
        try {
            JSONObject snapshot = new JSONObject(gson.toJson(user));
            snapshot.remove("code");
            String encrypted = encrypt(snapshot.toString());
            preferences.edit()
                    .putString(KEY_USER_ENCRYPTED, encrypted)
                    .remove(KEY_USER)
                    .apply();
        } catch (Exception error) {
            Log.e(TAG, "Unable to encrypt cached user; plaintext cache was not written.", error);
            preferences.edit().remove(KEY_USER).remove(KEY_USER_ENCRYPTED).apply();
        }
    }

    public synchronized User getUser() {
        String encrypted = preferences.getString(KEY_USER_ENCRYPTED, null);
        if (encrypted != null) {
            try {
                return gson.fromJson(decrypt(encrypted), User.class);
            } catch (Exception error) {
                Log.e(TAG, "Unable to decrypt cached user.", error);
                preferences.edit().remove(KEY_USER_ENCRYPTED).apply();
                return null;
            }
        }

        // One-time migration from the previous plaintext cache format.
        String legacy = preferences.getString(KEY_USER, null);
        if (legacy == null) return null;
        try {
            User user = gson.fromJson(legacy, User.class);
            saveUser(user);
            return user;
        } catch (Exception error) {
            Log.e(TAG, "Unable to migrate legacy user cache.", error);
            preferences.edit().remove(KEY_USER).apply();
            return null;
        }
    }

    public synchronized void saveConfig(AppConfig config) {
        if (config == null) {
            preferences.edit().remove(KEY_CONFIG_ENCRYPTED).remove(KEY_CONFIG).apply();
            return;
        }
        try {
            preferences.edit()
                    .putString(KEY_CONFIG_ENCRYPTED, encrypt(gson.toJson(config)))
                    .remove(KEY_CONFIG)
                    .apply();
        } catch (Exception error) {
            Log.e(TAG, "Unable to encrypt cached configuration.", error);
            preferences.edit().remove(KEY_CONFIG).remove(KEY_CONFIG_ENCRYPTED).apply();
        }
    }

    public synchronized AppConfig getConfig() {
        String encrypted = preferences.getString(KEY_CONFIG_ENCRYPTED, null);
        if (encrypted != null) {
            try {
                return gson.fromJson(decrypt(encrypted), AppConfig.class);
            } catch (Exception error) {
                Log.e(TAG, "Unable to decrypt cached configuration.", error);
                preferences.edit().remove(KEY_CONFIG_ENCRYPTED).apply();
                return null;
            }
        }

        // One-time migration from the previous plaintext cache format.
        String legacy = preferences.getString(KEY_CONFIG, null);
        if (legacy == null) return null;
        try {
            AppConfig config = gson.fromJson(legacy, AppConfig.class);
            saveConfig(config);
            return config;
        } catch (Exception error) {
            Log.e(TAG, "Unable to migrate legacy configuration cache.", error);
            preferences.edit().remove(KEY_CONFIG).apply();
            return null;
        }
    }

    public synchronized void clearUser() {
        preferences.edit().remove(KEY_USER).remove(KEY_USER_ENCRYPTED).apply();
    }

    public synchronized void clearCache() {
        preferences.edit().clear().apply();
    }

    private String encrypt(String plainText) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":"
                + Base64.encodeToString(encrypted, Base64.NO_WRAP);
    }

    private String decrypt(String storedValue) throws Exception {
        int separator = storedValue.indexOf(':');
        if (separator <= 0 || separator == storedValue.length() - 1) {
            throw new IllegalArgumentException("Invalid encrypted cache value.");
        }
        byte[] iv = Base64.decode(storedValue.substring(0, separator), Base64.NO_WRAP);
        byte[] encrypted = Base64.decode(storedValue.substring(separator + 1), Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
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
}
