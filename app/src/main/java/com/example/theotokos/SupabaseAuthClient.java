package com.example.theotokos;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Minimal Java REST client for the code-login Edge Function and Supabase Auth.
 * The publishable key is intended for mobile clients; never put a service-role key here.
 */
public final class SupabaseAuthClient {
    private static final String SUPABASE_URL = "https://otcxwupgzimgpslodznm.supabase.co";
    private static final String SUPABASE_PUBLISHABLE_KEY =
            "sb_publishable_z1rZdBzwOjQ_v3wpskXscw_V2cXstCH";

    private final SupabaseSessionStore sessionStore;

    public SupabaseAuthClient(Context context) {
        sessionStore = new SupabaseSessionStore(context);
    }

    public LoginProfile loginWithCode(String code) throws Exception {
        JSONObject request = new JSONObject();
        request.put("code", code);

        JSONObject link = postJson(
                SUPABASE_URL + "/functions/v1/login-with-code",
                request
        );

        String tokenHash = link.optString("token_hash", "");
        String verificationType = link.optString("verification_type", "magiclink");
        if (tokenHash.isEmpty()) {
            throw new Exception("The login service did not return a valid sign-in token.");
        }

        JSONObject verifyRequest = new JSONObject();
        verifyRequest.put("token_hash", tokenHash);
        verifyRequest.put("type", verificationType);

        JSONObject session = postJson(
                SUPABASE_URL + "/auth/v1/verify",
                verifyRequest
        );
        saveSessionFromResponse(session);

        JSONObject profile = link.optJSONObject("profile");
        if (profile == null) {
            sessionStore.clear();
            throw new Exception("The login service returned an incomplete profile.");
        }

        return new LoginProfile(
                profile.optString("full_name", ""),
                profile.optString("role", "student")
        );
    }

    /**
     * Loads the authenticated student's own profile using the current Supabase session.
     * Row-level security on the students table limits this request to auth.uid().
     */
    public User fetchCurrentStudentProfile() throws Exception {
        String accessToken = sessionStore.getAccessToken();
        if (accessToken == null || accessToken.isEmpty()) {
            throw new Exception("Supabase session is missing. Please sign in again.");
        }

        JSONObject authUser = getJson(SUPABASE_URL + "/auth/v1/user", accessToken);
        String userId = authUser.optString("id", "");
        if (userId.isEmpty()) {
            throw new Exception("Could not identify the signed-in Supabase user.");
        }

        String endpoint = SUPABASE_URL
                + "/rest/v1/students?select=student_code,full_name,phone,birthdate_raw,date_of_birth,address,church,gender,level"
                + "&profile_id=eq." + userId + "&limit=1";
        org.json.JSONArray rows = getArray(endpoint, accessToken);
        if (rows.length() == 0) {
            throw new Exception("No student profile is linked to this account.");
        }

        JSONObject row = rows.getJSONObject(0);
        User user = new User();
        user.setCode(row.optString("student_code", ""));
        user.setFullName(row.optString("full_name", ""));
        user.setPhoneNumber(row.optString("phone", ""));
        String birthdate = row.optString("birthdate_raw", "");
        if (birthdate.isEmpty() || "null".equals(birthdate)) {
            birthdate = row.optString("date_of_birth", "");
        }
        user.setBirthdate("null".equals(birthdate) ? "" : birthdate);
        user.setAddress(row.optString("address", ""));
        user.setChurch(row.optString("church", ""));
        user.setGender(row.optString("gender", ""));
        user.setLevel(row.optString("level", ""));
        user.setActive(true);
        return user;
    }

    private JSONObject getJson(String endpoint, String accessToken) throws Exception {
        HttpURLConnection connection = openGet(endpoint, accessToken);
        try {
            String body = readFully(connection.getInputStream());
            return new JSONObject(body);
        } finally {
            connection.disconnect();
        }
    }

    private org.json.JSONArray getArray(String endpoint, String accessToken) throws Exception {
        HttpURLConnection connection = openGet(endpoint, accessToken);
        try {
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String body = readFully(stream);
            if (status < 200 || status >= 300) {
                JSONObject error = body.isEmpty() ? new JSONObject() : new JSONObject(body);
                throw new Exception(error.optString("message",
                        error.optString("details", "Could not load student profile.")));
            }
            return new org.json.JSONArray(body);
        } finally {
            connection.disconnect();
        }
    }

    private HttpURLConnection openGet(String endpoint, String accessToken) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
        connection.setRequestProperty("Authorization", "Bearer " + accessToken);
        connection.setRequestProperty("Accept", "application/json");
        return connection;
    }

    public boolean refreshStoredSession() throws Exception {
        String refreshToken = sessionStore.getRefreshToken();
        if (refreshToken == null || refreshToken.isEmpty()) return false;

        JSONObject request = new JSONObject();
        request.put("refresh_token", refreshToken);

        JSONObject session = postJson(
                SUPABASE_URL + "/auth/v1/token?grant_type=refresh_token",
                request
        );
        saveSessionFromResponse(session);
        return true;
    }

    public boolean hasStoredSession() {
        return sessionStore.hasSession();
    }

    public void clearSession() {
        sessionStore.clear();
    }

    private void saveSessionFromResponse(JSONObject response) throws Exception {
        String accessToken = response.optString("access_token", "");
        String refreshToken = response.optString("refresh_token", "");
        if (accessToken.isEmpty() || refreshToken.isEmpty()) {
            throw new Exception("Supabase did not return a complete login session.");
        }
        sessionStore.save(accessToken, refreshToken);
    }

    private JSONObject postJson(String endpoint, JSONObject body) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String responseBody = readFully(stream);

            JSONObject response = responseBody.isEmpty()
                    ? new JSONObject() : new JSONObject(responseBody);

            if (status < 200 || status >= 300) {
                String message = response.optString("message",
                        response.optString("error_description",
                                response.optString("error", "Sign-in failed. Please try again.")));
                throw new Exception(message);
            }
            return response;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String readFully(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) result.append(line);
        }
        return result.toString();
    }

    public static final class LoginProfile {
        public final String fullName;
        public final String role;

        LoginProfile(String fullName, String role) {
            this.fullName = fullName;
            this.role = role;
        }
    }
}
