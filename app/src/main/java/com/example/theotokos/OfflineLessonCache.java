package com.example.theotokos;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent local cache for lesson documents. Records are retained across app
 * restarts and are never cleared when a network request fails.
 */
public final class OfflineLessonCache extends SQLiteOpenHelper {
    private static final String DB_NAME = "offline_lessons.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "lesson_documents";
    private static final Gson GSON = new Gson();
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

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (collection_name TEXT NOT NULL, document_id TEXT NOT NULL, payload TEXT NOT NULL, updated_at INTEGER NOT NULL, PRIMARY KEY(collection_name, document_id))");
        db.execSQL("CREATE INDEX idx_lesson_collection ON " + TABLE + "(collection_name)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Keep existing cached lesson data when the schema is upgraded.
    }

    public synchronized void saveDocument(String collection, String documentId, Object data) {
        if (collection == null || documentId == null || data == null) return;
        ContentValues values = new ContentValues();
        values.put("collection_name", collection);
        values.put("document_id", documentId);
        values.put("payload", GSON.toJson(data));
        values.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized <T> List<T> getLessons(String collection, int ageLevel, int yearNumber, Class<T> modelClass) {
        List<T> result = new ArrayList<>();
        Cursor cursor = getReadableDatabase().query(TABLE, new String[]{"payload"}, "collection_name = ?",
                new String[]{collection}, null, null, "document_id ASC");
        try {
            while (cursor.moveToNext()) {
                try {
                    JsonObject object = JsonParser.parseString(cursor.getString(0)).getAsJsonObject();
                    if (!matches(object, ageLevel, yearNumber)) continue;
                    T lesson = GSON.fromJson(object, modelClass);
                    if (lesson != null) result.add(lesson);
                } catch (Exception ignored) {
                    // Ignore one malformed cache record without blocking other lessons.
                }
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    private boolean matches(JsonObject object, int ageLevel, int yearNumber) {
        JsonElement levelsElement = object.get("ageLevel");
        if (levelsElement == null || !levelsElement.isJsonArray()) return false;
        JsonArray levels = levelsElement.getAsJsonArray();
        boolean hasLevel = false;
        for (JsonElement level : levels) {
            if (level.isJsonPrimitive() && level.getAsInt() == ageLevel) {
                hasLevel = true;
                break;
            }
        }
        if (!hasLevel) return false;
        JsonElement year = object.get("yearNumber");
        return year != null && year.isJsonPrimitive() && year.getAsInt() == yearNumber;
    }
}
