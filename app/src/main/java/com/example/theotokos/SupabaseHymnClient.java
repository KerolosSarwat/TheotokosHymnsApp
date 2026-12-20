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

/** Public, read-only access to the published hymn curriculum in Supabase. */
public final class SupabaseHymnClient {
    private static final String BASE = "https://otcxwupgzimgpslodznm.supabase.co";
    private static final String KEY = "sb_publishable_z1rZdBzwOjQ_v3wpskXscw_V2cXstCH";

    public JSONArray loadYears() throws Exception {
        return get("/rest/v1/lesson_curriculum_years?select=id,code,name,display_order"
                + "&is_active=eq.true&order=display_order.asc");
    }

    /** Use the same active class reference table as Agpeya and Taks. */
    public JSONArray loadClasses(String yearId) throws Exception {
        return get("/rest/v1/classes?select=id,name,class_code"
                + "&is_active=eq.true&order=name.asc");
    }

    public JSONArray loadLessons(String classId, String yearId, String termCode) throws Exception {
        String path = "/rest/v1/lesson_curricula?select=id,display_order"
                + ",lesson_curriculum_lessons(display_order,lesson:lessons!inner(id,title,lesson_order,source_data,"
                + "hymn_lesson_content(coptic_text,arabic_text,arabized_coptic_text),"
                + "hymn_audio_files(title,storage_path,display_order,is_active)))"
                + "&subject_id=eq.e8aba3d9-630d-4974-90a8-679cfcfa8237"
                + "&class_id=eq." + enc(classId)
                + "&curriculum_year_id=eq." + enc(yearId)
                + "&term_code=eq." + enc(termCode)
                + "&is_published=eq.true&lesson_curriculum_lessons.lesson.is_published=eq.true"
                + "&lesson_curriculum_lessons.lesson.subject_id=eq.e8aba3d9-630d-4974-90a8-679cfcfa8237"
                + "&order=display_order.asc&lesson_curriculum_lessons.order=display_order.asc"
                + "&lesson_curriculum_lessons.lesson.hymn_audio_files.order=display_order.asc";
        JSONArray curricula = get(path);
        JSONArray result = new JSONArray();
        for (int c = 0; c < curricula.length(); c++) {
            JSONObject curriculum = curricula.optJSONObject(c);
            JSONArray links = curriculum == null ? null : curriculum.optJSONArray("lesson_curriculum_lessons");
            if (links == null) continue;
            for (int i = 0; i < links.length(); i++) {
                JSONObject link = links.optJSONObject(i);
                JSONObject lesson = link == null ? null : link.optJSONObject("lesson");
                if (lesson == null) continue;
                JSONObject item = new JSONObject();
                item.put("id", lesson.optString("id", ""));
                item.put("title", lesson.optString("title", ""));
                item.put("display_order", link.optInt("display_order", lesson.optInt("lesson_order", 0)));
                JSONArray contents = lesson.optJSONArray("hymn_lesson_content");
                JSONObject body = contents != null && contents.length() > 0 ? contents.optJSONObject(0) : null;
                JSONObject sourceData = lesson.optJSONObject("source_data");
                JSONObject sourceLesson = sourceData == null ? null : sourceData.optJSONObject("data");
                String coptic = body == null ? "" : body.optString("coptic_text", "");
                String arabic = body == null ? "" : body.optString("arabic_text", "");
                String arabized = body == null ? "" : body.optString("arabized_coptic_text", "");
                if (sourceLesson != null) {
                    if (coptic.trim().isEmpty()) coptic = sourceLesson.optString("copticContent", "");
                    if (arabic.trim().isEmpty()) arabic = sourceLesson.optString("arabicContent", "");
                    if (arabized.trim().isEmpty()) arabized = sourceLesson.optString("copticArabicContent", "");
                }
                item.put("coptic_text", coptic);
                item.put("arabic_text", arabic);
                item.put("arabized_coptic_text", arabized);
                JSONArray audios = lesson.optJSONArray("hymn_audio_files");
                String audioPath = "";
                if (audios != null) {
                    for (int j = 0; j < audios.length(); j++) {
                        JSONObject audio = audios.optJSONObject(j);
                        if (audio != null && audio.optBoolean("is_active", true)) {
                            audioPath = audio.optString("storage_path", "");
                            if (!audioPath.isEmpty()) break;
                        }
                    }
                }
                item.put("audio_url", publicAudioUrl(audioPath));
                result.put(item);
            }
        }
        return result;
    }

    private String publicAudioUrl(String path) throws Exception {
        if (path == null || path.trim().isEmpty()) return "";
        String[] parts = path.split("/");
        StringBuilder encoded = new StringBuilder();
        for (String part : parts) {
            if (encoded.length() > 0) encoded.append('/');
            encoded.append(enc(part));
        }
        return BASE + "/storage/v1/object/public/hymn-audio/" + encoded;
    }

    private JSONArray get(String path) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(BASE + path).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(25000);
            connection.setRequestProperty("apikey", KEY);
            // Publishable keys are sent in apikey only; they are not JWT bearer tokens.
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
                throw new Exception("تعذر تحميل منهج الألحان من Supabase (HTTP "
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