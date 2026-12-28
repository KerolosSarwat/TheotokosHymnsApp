package com.example.theotokos;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Public, read-only access to published Bohairic Coptic curricula. */
public final class SupabaseCopticClient {
    private static final String BASE = "https://otcxwupgzimgpslodznm.supabase.co";
    private static final String KEY = "sb_publishable_z1rZdBzwOjQ_v3wpskXscw_V2cXstCH";
    private static final String SUBJECT_ID = "b71b65a5-e628-4d4d-887b-951e959369a2";

    public JSONArray loadYears() throws Exception {
        return get("/rest/v1/lesson_curriculum_years?select=id,code,name,display_order"
                + "&is_active=eq.true&order=display_order.asc");
    }

    /** Returns only active classes with a published Coptic curriculum for this year. */
    public JSONArray loadClasses(String yearId) throws Exception {
        String path = "/rest/v1/lesson_curricula?select=class:classes!inner(id,name,class_code)"
                + "&subject_id=eq." + enc(SUBJECT_ID)
                + "&curriculum_year_id=eq." + enc(yearId)
                + "&is_published=eq.true"
                + "&class.is_active=eq.true"
                + "&order=class.name.asc";
        JSONArray curricula = get(path);
        java.util.LinkedHashMap<String, JSONObject> unique = new java.util.LinkedHashMap<>();
        for (int i = 0; i < curricula.length(); i++) {
            JSONObject curriculum = curricula.optJSONObject(i);
            JSONObject classroom = curriculum == null ? null : curriculum.optJSONObject("class");
            if (classroom == null) continue;
            String id = classroom.optString("id", "");
            if (!id.isEmpty()) unique.put(id, classroom);
        }
        JSONArray classes = new JSONArray();
        for (JSONObject classroom : unique.values()) classes.put(classroom);
        return classes;
    }

    /** Returns the lessons linked to one class, curriculum year and term. */
    public JSONArray loadLessons(String classId, String yearId, String termCode) throws Exception {
        String path = "/rest/v1/lesson_curricula?select=id,display_order"
                + ",lesson_curriculum_lessons(display_order,lesson:lessons!inner("
                + "id,title,description,lesson_order,subject_id,stage_id,"
                + "coptic_lesson_items(id,item_type,coptic_text,arabic_text,transliteration,"
                + "pronunciation,description,display_order,"
                + "vocabulary:coptic_vocabulary(id,coptic_text,arabic_meaning,transliteration,"
                + "pronunciation,category,entry_type,"
                + "vocabulary_media:coptic_media!coptic_media_vocabulary_id_fkey("
                + "media_type,storage_path,alt_text,display_order)),"
                + "item_media:coptic_media!coptic_media_lesson_item_id_fkey("
                + "media_type,storage_path,alt_text,display_order))))"
                + "&subject_id=eq." + enc(SUBJECT_ID)
                + "&class_id=eq." + enc(classId)
                + "&curriculum_year_id=eq." + enc(yearId)
                + "&term_code=eq." + enc(termCode)
                + "&is_published=eq.true"
                + "&lesson_curriculum_lessons.lesson.is_published=eq.true"
                + "&lesson_curriculum_lessons.lesson.subject_id=eq." + enc(SUBJECT_ID)
                + "&order=display_order.asc"
                + "&lesson_curriculum_lessons.order=display_order.asc"
                + "&lesson_curriculum_lessons.lesson.coptic_lesson_items.order=display_order.asc";

        JSONArray curricula = get(path);
        JSONArray lessons = new JSONArray();
        int term = "first".equals(termCode) ? 1 : "second".equals(termCode) ? 2 : 3;
        for (int i = 0; i < curricula.length(); i++) {
            JSONObject curriculum = curricula.optJSONObject(i);
            JSONArray links = curriculum == null ? null
                    : curriculum.optJSONArray("lesson_curriculum_lessons");
            if (links == null) continue;
            for (int j = 0; j < links.length(); j++) {
                JSONObject link = links.optJSONObject(j);
                JSONObject lesson = link == null ? null : link.optJSONObject("lesson");
                if (lesson == null) continue;
                JSONObject item = new JSONObject(lesson.toString());
                item.put("term", term);
                item.put("display_order",
                        link.optInt("display_order", lesson.optInt("lesson_order", 0)));
                lessons.put(item);
            }
        }
        return lessons;
    }

    public String publicMediaUrl(String storagePath) throws Exception {
        if (storagePath == null || storagePath.trim().isEmpty()) return "";
        if (storagePath.startsWith("https://") || storagePath.startsWith("http://")) {
            return storagePath;
        }
        String[] parts = storagePath.split("/");
        StringBuilder encoded = new StringBuilder();
        for (String part : parts) {
            if (encoded.length() > 0) encoded.append('/');
            encoded.append(enc(part));
        }
        return BASE + "/storage/v1/object/public/coptic-media/" + encoded;
    }

    private JSONArray get(String path) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(BASE + path).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(25000);
            connection.setRequestProperty("apikey", KEY);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            StringBuilder body = new StringBuilder();
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) body.append(line);
                }
            }
            if (status < 200 || status >= 300) {
                throw new Exception("تعذر تحميل منهج اللغة القبطية من قاعدة البيانات (HTTP "
                        + status + "): " + body);
            }
            return new JSONArray(body.toString());
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String enc(String value) throws Exception {
        return URLEncoder.encode(value == null ? "" : value, "UTF-8").replace("+", "%20");
    }
}
