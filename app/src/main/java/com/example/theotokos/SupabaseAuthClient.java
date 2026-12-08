package com.example.theotokos;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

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

        JSONObject staffAccess = postAuthenticatedJson(
                SUPABASE_URL + "/rest/v1/rpc/get_my_staff_access",
                new JSONObject(),
                sessionStore.getAccessToken()
        );
        org.json.JSONArray stagesJson = staffAccess.optJSONArray("stages");
        List<String> assignedStages = new ArrayList<>();
        if (stagesJson != null) {
            for (int i = 0; i < stagesJson.length(); i++) {
                String stage = stagesJson.optString(i, "");
                if (!stage.isEmpty()) assignedStages.add(stage);
            }
        }

        return new LoginProfile(
                profile.optString("full_name", ""),
                profile.optString("role", "student"),
                staffAccess.optBoolean("is_general_admin", false),
                staffAccess.optBoolean("is_servant", false),
                staffAccess.optBoolean("can_manage_attendance", false),
                assignedStages
        );
    }

    /** Refreshes staff permissions after restoring a saved login session. */
    public void refreshStaffAccess(User user) throws Exception {
        if (user == null) throw new Exception("بيانات المستخدم غير متاحة.");
        JSONObject access = postAuthenticatedJson(
                SUPABASE_URL + "/rest/v1/rpc/get_my_staff_access",
                new JSONObject(),
                requireAccessToken()
        );
        List<String> stages = new ArrayList<>();
        org.json.JSONArray rows = access.optJSONArray("stages");
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                String stage = rows.optString(i, "").trim();
                if (!stage.isEmpty()) stages.add(stage);
            }
        }
        user.setAdmin(access.optBoolean("is_general_admin", false));
        user.setServant(access.optBoolean("is_servant", false));
        user.setCanManageAttendance(access.optBoolean("can_manage_attendance", false));
        user.setAssignedStages(stages);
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
                + "/rest/v1/students?select=student_code,full_name,phone,birthdate_raw,date_of_birth,address,church,gender,level,avatar_path"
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
        String avatarPath = row.optString("avatar_path", "");
        user.setAvatarPath("null".equals(avatarPath) ? "" : avatarPath);
        user.setActive(true);
        return user;
    }


    /**
     * Uploads the current student's private avatar and stores only its object path in students.
     * The bucket policies restrict the object path to the authenticated user's UUID folder.
     */
    public String uploadCurrentStudentAvatar(byte[] imageBytes) throws Exception {
        if (imageBytes == null || imageBytes.length == 0 || imageBytes.length > 5 * 1024 * 1024) {
            throw new Exception("الصورة غير صالحة أو أكبر من 5 ميجابايت.");
        }
        String accessToken = sessionStore.getAccessToken();
        if (accessToken == null || accessToken.isEmpty()) {
            throw new Exception("Supabase session is missing. Please sign in again.");
        }

        JSONObject authUser = getJson(SUPABASE_URL + "/auth/v1/user", accessToken);
        String userId = authUser.optString("id", "");
        if (userId.isEmpty()) throw new Exception("Could not identify the signed-in user.");

        String objectPath = userId + "/profile.jpg";
        HttpURLConnection upload = null;
        try {
            upload = (HttpURLConnection) new URL(
                    SUPABASE_URL + "/storage/v1/object/student-avatars/" + objectPath
            ).openConnection();
            upload.setRequestMethod("POST");
            upload.setConnectTimeout(20000);
            upload.setReadTimeout(30000);
            upload.setDoOutput(true);
            upload.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
            upload.setRequestProperty("Authorization", "Bearer " + accessToken);
            upload.setRequestProperty("Content-Type", "image/jpeg");
            upload.setRequestProperty("x-upsert", "true");
            upload.setFixedLengthStreamingMode(imageBytes.length);
            try (OutputStream output = upload.getOutputStream()) {
                output.write(imageBytes);
            }
            int status = upload.getResponseCode();
            InputStream responseStream = status >= 200 && status < 300
                    ? upload.getInputStream() : upload.getErrorStream();
            String responseBody = readFully(responseStream);
            if (status < 200 || status >= 300) {
                throw new Exception("فشل رفع الصورة: " + responseBody);
            }
        } finally {
            if (upload != null) upload.disconnect();
        }

        JSONObject update = new JSONObject();
        update.put("p_avatar_path", objectPath);
        postAuthenticatedJson(
                SUPABASE_URL + "/rest/v1/rpc/set_my_student_avatar_path",
                update,
                accessToken
        );
        return objectPath;
    }

    /** Downloads the signed-in student's avatar from the private Storage bucket. */
    public byte[] downloadCurrentStudentAvatar(String objectPath) throws Exception {
        if (objectPath == null || objectPath.isEmpty() || objectPath.contains("..")
                || objectPath.startsWith("/") || objectPath.contains("\\\\")) {
            throw new Exception("Invalid avatar path.");
        }
        String accessToken = sessionStore.getAccessToken();
        if (accessToken == null || accessToken.isEmpty()) {
            throw new Exception("Supabase session is missing.");
        }
        JSONObject authUser = getJson(SUPABASE_URL + "/auth/v1/user", accessToken);
        String userId = authUser.optString("id", "");
        if (userId.isEmpty() || !objectPath.equals(userId + "/profile.jpg")) {
            throw new Exception("Avatar path does not belong to the signed-in user.");
        }
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(
                    SUPABASE_URL + "/storage/v1/object/student-avatars/" + objectPath
            ).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Authorization", "Bearer " + accessToken);
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (status < 200 || status >= 300) {
                throw new Exception("تعذر تحميل الصورة الشخصية (HTTP " + status + ").");
            }
            try (InputStream input = stream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                return output.toByteArray();
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }



    /** Admin-only data used by the servant/stage assignment screen. RLS enforces admin access. */
    public org.json.JSONArray loadAdminServants() throws Exception {
        String token = requireAccessToken();
        return getArray(SUPABASE_URL + "/rest/v1/servants?select=id,full_name,is_active&order=full_name.asc", token);
    }

    public org.json.JSONArray loadAdminStages() throws Exception {
        String token = requireAccessToken();
        return getArray(SUPABASE_URL
                + "/rest/v1/students?select=level&level=not.is.null"
                + "&or=(is_legacy_admin.is.null,is_legacy_admin.eq.false)&order=level.asc&limit=1000", token);
    }

    public org.json.JSONArray loadAdminAssignments() throws Exception {
        String token = requireAccessToken();
        return getArray(SUPABASE_URL
                + "/rest/v1/servant_stage_assignments?select=id,servant_id,stage,is_active&limit=2000", token);
    }

    /** Saves the full stage selection in one PostgREST upsert request. */
    public void saveAdminAssignments(org.json.JSONArray assignments) throws Exception {
        String token = requireAccessToken();
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(SUPABASE_URL
                    + "/rest/v1/servant_stage_assignments?on_conflict=servant_id,stage").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");
            byte[] payload = assignments.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) { output.write(payload); }
            int status = connection.getResponseCode();
            String response = readFully(status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream());
            if (status < 200 || status >= 300) {
                throw new Exception("تعذر حفظ توزيع المراحل: " + response);
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** Upserts an active or inactive assignment; inactive rows are retained for auditability. */
    public void saveAdminAssignment(String servantId, String stage, boolean active) throws Exception {
        String token = requireAccessToken();
        JSONObject body = new JSONObject();
        body.put("servant_id", servantId);
        body.put("stage", stage);
        body.put("is_active", active);
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(SUPABASE_URL
                    + "/rest/v1/servant_stage_assignments?on_conflict=servant_id,stage").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) { output.write(payload); }
            int status = connection.getResponseCode();
            String response = readFully(status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream());
            if (status < 200 || status >= 300) {
                throw new Exception("تعذر حفظ توزيع المرحلة: " + response);
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }


    // Admin management APIs. All requests use the signed-in user's JWT; RLS remains authoritative.
    public JSONArray loadManagementStages() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/stages?select=id,code,name,display_order,is_active&order=display_order.asc,name.asc", requireAccessToken());
    }

    public JSONArray loadManagementServants() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/servants?select=id,profile_id,full_name,phone,is_active,education_stage_id&order=full_name.asc", requireAccessToken());
    }

    public JSONArray loadManagementSubjects() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/subjects?select=id,code,name,name_ar,is_active&order=display_order.asc", requireAccessToken());
    }

    public JSONArray loadManagementStageManagers() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/stage_managers?select=id,stage_id,servant_id,is_active&is_active=eq.true", requireAccessToken());
    }

    public JSONArray loadManagementStagePermissions() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/servant_stage_permissions?select=id,servant_id,stage_id,can_view_students,can_take_attendance,is_active", requireAccessToken());
    }

    public JSONArray loadManagementSubjectPermissions() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/servant_subject_permissions?select=id,servant_id,stage_id,subject_id,can_enter_grades,is_active", requireAccessToken());
    }

    public void createManagementStage(String name) throws Exception {
        JSONObject row = new JSONObject();
        row.put("name", name.trim());
        row.put("code", "STAGE_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(java.util.Locale.ROOT));
        row.put("display_order", 100);
        row.put("is_active", true);
        JSONArray payload = new JSONArray();
        payload.put(row);
        postRestArray("/rest/v1/stages", payload, "return=minimal");
    }

    public void setManagementStageActive(String stageId, boolean active) throws Exception {
        patchRest("/rest/v1/stages?id=eq." + stageId, new JSONObject().put("is_active", active));
    }

    public void saveManagementStageManager(String stageId, String servantId) throws Exception {
        String token = requireAccessToken();
        JSONArray current = getArray(SUPABASE_URL + "/rest/v1/stage_managers?select=id,servant_id&stage_id=eq."
                + stageId + "&is_active=eq.true", token);
        boolean selectedExists = false;
        for (int i = 0; i < current.length(); i++) {
            JSONObject row = current.getJSONObject(i);
            String id = row.optString("id");
            if (servantId.equals(row.optString("servant_id"))) selectedExists = true;
            else patchRest("/rest/v1/stage_managers?id=eq." + id, new JSONObject().put("is_active", false));
        }
        if (selectedExists) return;
        JSONObject row = new JSONObject();
        row.put("stage_id", stageId);
        row.put("servant_id", servantId);
        row.put("is_active", true);
        JSONArray payload = new JSONArray();
        payload.put(row);
        postRestArray("/rest/v1/stage_managers", payload, "return=minimal");
    }

    public void saveManagementStagePermission(String servantId, String stageId,
                                              boolean canView, boolean canAttend) throws Exception {
        JSONObject row = new JSONObject();
        row.put("servant_id", servantId);
        row.put("stage_id", stageId);
        row.put("can_view_students", canView);
        row.put("can_take_attendance", canAttend);
        row.put("is_active", canView || canAttend);
        JSONArray payload = new JSONArray();
        payload.put(row);
        postRestArray("/rest/v1/servant_stage_permissions?on_conflict=servant_id,stage_id",
                payload, "resolution=merge-duplicates,return=minimal");
    }

    public void saveManagementSubjectPermissions(String servantId, String stageId,
                                                  JSONArray permissions) throws Exception {
        JSONArray payload = new JSONArray();
        for (int i = 0; i < permissions.length(); i++) {
            JSONObject item = permissions.getJSONObject(i);
            JSONObject row = new JSONObject();
            row.put("servant_id", servantId);
            row.put("stage_id", stageId);
            row.put("subject_id", item.getString("subject_id"));
            boolean allowed = item.optBoolean("can_enter_grades", false);
            row.put("can_enter_grades", allowed);
            row.put("is_active", allowed);
            payload.put(row);
        }
        if (payload.length() > 0) {
            postRestArray("/rest/v1/servant_subject_permissions?on_conflict=servant_id,stage_id,subject_id",
                    payload, "resolution=merge-duplicates,return=minimal");
        }
    }

    private void postRestArray(String path, JSONArray body, String prefer) throws Exception {
        restWrite("POST", path, body.toString(), prefer);
    }

    private void patchRest(String path, JSONObject body) throws Exception {
        restWrite("PATCH", path, body.toString(), "return=minimal");
    }

    private void restWrite(String method, String path, String body, String prefer) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(SUPABASE_URL + path).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Authorization", "Bearer " + requireAccessToken());
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            if (prefer != null && !prefer.isEmpty()) connection.setRequestProperty("Prefer", prefer);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) { output.write(bytes); }
            int status = connection.getResponseCode();
            String response = readFully(status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream());
            if (status < 200 || status >= 300) {
                JSONObject error = response.isEmpty() ? new JSONObject() : new JSONObject(response);
                throw new Exception(error.optString("message",
                        error.optString("details", "HTTP " + status + ": " + response)));
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String requireAccessToken() throws Exception {
        String token = sessionStore.getAccessToken();
        if (token == null || token.isEmpty()) {
            throw new Exception("انتهت جلسة الدخول. سجّل الدخول مرة أخرى.");
        }
        return token;
    }

    /** Records attendance through the server-side, staff-authorized weekly attendance RPC. */
    public JSONObject recordPrimary56Attendance(String studentCode) throws Exception {
        String accessToken = sessionStore.getAccessToken();
        if (accessToken == null || accessToken.isEmpty()) {
            throw new Exception("انتهت جلسة الدخول. سجّل دخول المشرف مرة أخرى.");
        }
        JSONObject request = new JSONObject();
        request.put("p_student_code", studentCode);
        return postAuthenticatedJson(
                SUPABASE_URL + "/rest/v1/rpc/record_primary_5_6_attendance",
                request,
                accessToken
        );
    }

    private JSONObject postAuthenticatedJson(String endpoint, JSONObject body, String accessToken) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Authorization", "Bearer " + accessToken);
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
            if (status < 200 || status >= 300) {
                throw new Exception("تعذر حفظ بيانات الصورة: " + responseBody);
            }
            return responseBody.isEmpty() || "null".equals(responseBody.trim())
                    ? new JSONObject() : new JSONObject(responseBody);
        } finally {
            if (connection != null) connection.disconnect();
        }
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
        public final boolean isGeneralAdmin;
        public final boolean isServant;
        public final boolean canManageAttendance;
        public final List<String> assignedStages;

        LoginProfile(String fullName, String role, boolean isGeneralAdmin,
                     boolean isServant, boolean canManageAttendance, List<String> assignedStages) {
            this.fullName = fullName;
            this.role = role;
            this.isGeneralAdmin = isGeneralAdmin;
            this.isServant = isServant;
            this.canManageAttendance = canManageAttendance;
            this.assignedStages = assignedStages;
        }
    }
}
