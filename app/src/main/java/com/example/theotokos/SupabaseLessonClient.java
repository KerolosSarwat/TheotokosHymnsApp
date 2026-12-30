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

/** Public read-only client for the published ritual and Agpeya curricula. */
public final class SupabaseLessonClient {
    private static final String BASE = "https://otcxwupgzimgpslodznm.supabase.co";
    private static final String KEY = "sb_publishable_z1rZdBzwOjQ_v3wpskXscw_V2cXstCH";
    private static final String TAKS_SUBJECT = "05020fde-2445-4dc5-aa5c-8a9d975a8fe9";
    private static final String AGBEYA_SUBJECT = "35f8bb74-0b86-4194-88e8-f60384215d66";

    public JSONArray loadYears() throws Exception {
        return get("/rest/v1/lesson_curriculum_years?select=id,code,name,display_order"
                + "&is_active=eq.true&order=display_order.asc");
    }

    public JSONArray loadClasses() throws Exception {
        return get("/rest/v1/classes?select=id,name,class_code"
                + "&is_active=eq.true&order=name.asc");
    }

    public JSONArray loadLessons(String subjectCode, String classId, String yearId,
                                 String termCode) throws Exception {
        String subjectId = "TAKS".equals(subjectCode) ? TAKS_SUBJECT : AGBEYA_SUBJECT;
        String contentRelation = "TAKS".equals(subjectCode)
                ? "ritual_lesson_content(topic,content,explanation)"
                : "agpeya_lesson_content(passage_type,passage_reference,passage_text,explanation)";
        String path = "/rest/v1/lesson_curricula?select=id,display_order"
                + ",lesson_curriculum_lessons(display_order,lesson:lessons!inner(id,title,description,lesson_order,"
                + "subject_id,stage_id,source_data," + contentRelation + "))"
                + "&subject_id=eq." + enc(subjectId)
                + "&class_id=eq." + enc(classId)
                + "&curriculum_year_id=eq." + enc(yearId)
                + "&term_code=eq." + enc(termCode)
                + "&is_published=eq.true&lesson_curriculum_lessons.lesson.is_published=eq.true"
                + "&lesson_curriculum_lessons.lesson.subject_id=eq." + enc(subjectId)
                + "&order=display_order.asc&lesson_curriculum_lessons.order=display_order.asc";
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
                item.put("description", lesson.optString("description", ""));
                item.put("display_order", link.optInt("display_order", lesson.optInt("lesson_order", 0)));
                if ("TAKS".equals(subjectCode)) {
                    JSONObject body = firstObject(lesson.optJSONArray("ritual_lesson_content"));
                    JSONObject sourceData = lesson.optJSONObject("source_data");
                    JSONObject sourceLesson = sourceData == null ? null : sourceData.optJSONObject("data");
                    String ritualText = body == null ? "" : body.optString("content", "");
                    String ritualExplanation = body == null ? "" : body.optString("explanation", "");
                    String topic = body == null ? "" : body.optString("topic", "");
                    if (sourceLesson != null) {
                        if (ritualText.trim().isEmpty()) ritualText = sourceLesson.optString("content", "");
                        if (ritualExplanation.trim().isEmpty()) ritualExplanation = sourceLesson.optString("description", "");
                        if (topic.trim().isEmpty()) topic = sourceLesson.optString("topic", "");
                    }
                    item.put("content", appendSection(ritualText, ritualExplanation));
                    item.put("homework", topic);
                } else {
                    JSONObject body = firstObject(lesson.optJSONArray("agpeya_lesson_content"));
                    JSONObject sourceData = lesson.optJSONObject("source_data");
                    JSONObject sourceLesson = sourceData == null ? null : sourceData.optJSONObject("data");
                    String passage = body == null ? "" : body.optString("passage_text", "");
                    String explanation = body == null ? "" : body.optString("explanation", "");
                    String reference = body == null ? "" : body.optString("passage_reference", "");
                    // Fall back to the imported source document when the related content row
                    // is not returned by the embedded Supabase relation.
                    if (passage.trim().isEmpty() && sourceLesson != null) {
                        passage = sourceLesson.optString("content", "");
                    }
                    if (explanation.trim().isEmpty() && sourceLesson != null) {
                        explanation = sourceLesson.optString("description", "");
                    }
                    if (reference.trim().isEmpty() && body != null) {
                        reference = body.optString("passage_type", "");
                    }
                    item.put("content", appendSection(passage, explanation));
                    item.put("description", reference);
                }
                result.put(item);
            }
        }
        return result;
    }

    private String appendSection(String text, String extra) {
        String normalizedText = normalizeLineBreaks(text);
        String normalizedExtra = normalizeLineBreaks(extra);
        if (normalizedText.trim().isEmpty()) return normalizedExtra;
        if (normalizedExtra.trim().isEmpty()) return normalizedText;
        return normalizedText + "\n\n" + normalizedExtra;
    }

    private String normalizeLineBreaks(String value) {
        if (value == null) return "";
        return value.replace("\\r\\n", "\n")
                .replace("\\n", "\n")
                .replace("\\r", "\n");
    }

    private JSONObject firstObject(JSONArray array) {
        return array == null || array.length() == 0 ? null : array.optJSONObject(0);
    }

    private JSONArray get(String path) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(BASE + path).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(25000);
            // Publishable keys identify the app through apikey; they are not JWTs.
            // Do not send the publishable key as a Bearer token.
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
                throw new Exception("تعذر تحميل المنهج من Supabase (HTTP " + status + "): " + body);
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
