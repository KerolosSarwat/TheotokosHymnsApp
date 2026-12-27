package com.example.theotokos;

import android.content.Context;
import android.icu.util.CopticCalendar;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class DailyReadingsClient {
    private static final String API_BASE = "https://api.katameros.app/readings/gregorian/";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final String[] COPTIC_MONTHS = {
            "توت", "بابه", "هاتور", "كيهك", "طوبة", "أمشير",
            "برمهات", "برمودة", "بشنس", "بؤونة", "أبيب", "مسرى", "النسيء"
    };

    private DailyReadingsClient() { }

    public interface Callback {
        void onSuccess(JSONObject readings, String gregorianDate);
        void onError(String message);
    }

    public static String getTodayGregorianDate() {
        SimpleDateFormat formatter = new SimpleDateFormat("dd-MM-yyyy", Locale.US);
        formatter.setTimeZone(TimeZone.getTimeZone("Africa/Cairo"));
        return formatter.format(new Date());
    }

    public static String getTodayGregorianDisplay() {
        SimpleDateFormat formatter = new SimpleDateFormat("EEEE، d MMMM yyyy", new Locale("ar", "EG"));
        formatter.setTimeZone(TimeZone.getTimeZone("Africa/Cairo"));
        return formatter.format(new Date());
    }

    public static void fetchToday(Context context, Callback callback) {
        final String date = getTodayGregorianDate();
        final File cacheFile = new File(context.getFilesDir(), "katameros_readings_" + date + ".json");
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(API_BASE + date + "?languageId=3&bibleId=11");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(20000);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("User-Agent", "TheotokosHymnsApp/2.0");

                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                String response = readFully(stream);
                if (status < 200 || status >= 300) {
                    throw new IOException("HTTP " + status);
                }

                JSONObject json = new JSONObject(response);
                writeCache(cacheFile, response);
                MAIN_HANDLER.post(() -> callback.onSuccess(json, date));
            } catch (Exception error) {
                JSONObject cached = readCache(cacheFile);
                if (cached != null) {
                    MAIN_HANDLER.post(() -> callback.onSuccess(cached, date));
                } else {
                    MAIN_HANDLER.post(() -> callback.onError("تعذر تحميل قراءات اليوم. تحقق من اتصال الإنترنت وحاول مرة أخرى."));
                }
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private static void writeCache(File file, String response) {
        try (FileOutputStream output = new FileOutputStream(file, false)) {
            output.write(response.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The live reading is still available even when the cache cannot be saved.
        }
    }

    private static JSONObject readCache(File file) {
        if (!file.isFile()) return null;
        try (FileInputStream input = new FileInputStream(file)) {
            return new JSONObject(readFully(input));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String readFully(InputStream stream) throws IOException {
        if (stream == null) throw new IOException("Empty response");
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) result.append(line);
        }
        return result.toString();
    }

    public static String getCopticDateText(JSONObject readings) {
        String apiDate = readings == null ? null : readings.optString("copticDate", "");
        if (apiDate != null && !apiDate.trim().isEmpty() && !"null".equals(apiDate)) {
            String[] parts = apiDate.split("/");
            if (parts.length == 3) {
                try {
                    int day = Integer.parseInt(parts[0].trim());
                    int month = Integer.parseInt(parts[1].trim());
                    int year = Integer.parseInt(parts[2].trim());
                    if (month >= 1 && month <= COPTIC_MONTHS.length) {
                        return formatArabicNumber(day) + " " + COPTIC_MONTHS[month - 1]
                                + " " + formatArabicNumber(year);
                    }
                } catch (NumberFormatException ignored) {
                    // Use the Android Coptic calendar as a fallback.
                }
            }
        }

        CopticCalendar calendar = new CopticCalendar(TimeZone.getTimeZone("Africa/Cairo"), Locale.getDefault());
        calendar.setTimeInMillis(System.currentTimeMillis());
        int day = calendar.get(CopticCalendar.DAY_OF_MONTH);
        int month = calendar.get(CopticCalendar.MONTH) + 1;
        int year = calendar.get(CopticCalendar.YEAR);
        if (month < 1 || month > COPTIC_MONTHS.length) return "التاريخ القبطي غير متاح";
        return formatArabicNumber(day) + " " + COPTIC_MONTHS[month - 1]
                + " " + formatArabicNumber(year);
    }

    private static String formatArabicNumber(int number) {
        NumberFormat format = NumberFormat.getIntegerInstance(new Locale("ar"));
        return format.format(number);
    }
}
