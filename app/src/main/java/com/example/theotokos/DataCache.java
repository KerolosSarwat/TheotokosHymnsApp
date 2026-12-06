package com.example.theotokos;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Keep;

import com.google.gson.*;

@Keep
public class DataCache {

    private static final String PREF_FILE_NAME = "my_prefs";
    private static final String KEY_USER = "user";
    private static final String KEY_CONFIG = "config";

    private SharedPreferences sharedPreferences;
    private SharedPreferences.Editor editor;

    DataCache(Context context) {
        sharedPreferences = context.getSharedPreferences(PREF_FILE_NAME, Context.MODE_PRIVATE);
        editor = sharedPreferences.edit();
    }

    public static DataCache getInstance(Context context) {
        return new DataCache(context);
    }

    public void saveUser(User user) {
        String json = new Gson().toJson(user);
        editor.putString(KEY_USER, json);
        editor.apply();
    }

    public User getUser() {
        String json = sharedPreferences.getString(KEY_USER, null);
        if (json != null) {
            return new Gson().fromJson(json, User.class);
        }
        return null;
    }

    public void saveConfig(AppConfig config) {
        String json = new Gson().toJson(config);
        editor.putString(KEY_CONFIG, json);
        editor.apply();
    }

    public AppConfig getConfig() {
        String json = sharedPreferences.getString(KEY_CONFIG, null);
        if (json != null) {
            return new Gson().fromJson(json, AppConfig.class);
        }
        return null;
    }

    public void clearUser() {\n        editor.remove(KEY_USER);\n        editor.apply();\n    }\n\n    public void clearCache() {
        editor.clear();
        editor.apply();
    }
}
