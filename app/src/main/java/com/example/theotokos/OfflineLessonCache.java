package com.example.theotokos;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;

public final class OfflineLessonCache extends SQLiteOpenHelper {
    private static final String DB_NAME = "offline_lessons.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "offline_json_cache";
    private static volatile OfflineLessonCache instance;

    public static OfflineLessonCache getInstance(Context context) {
        if (instance == null) {
            synchronized (OfflineLessonCache.class) {
                if (instance == null) instance = new OfflineLessonCache(context.getApplicationContext());
            }
        }
        return instance;
    }

    private OfflineLessonCache(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (cache_key TEXT PRIMARY KEY NOT NULL, payload TEXT NOT NULL, updated_at INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Preserve cached data across schema upgrades.
    }

    public synchronized void save(String key, JSONArray rows) {
        if (key == null || rows == null) return;
        ContentValues values = new ContentValues();
        values.put("cache_key", key);
        values.put("payload", rows.toString());
        values.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized JSONArray get(String key) {
        if (key == null) return null;
        try (Cursor cursor = getReadableDatabase().query(TABLE, new String[]{"payload"},
                "cache_key = ?", new String[]{key}, null, null, null)) {
            if (cursor.moveToFirst()) return new JSONArray(cursor.getString(0));
        } catch (Exception ignored) {
            // Treat a missing or malformed cache entry as unavailable.
        }
        return null;
    }
}
