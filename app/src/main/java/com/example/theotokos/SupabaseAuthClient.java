package com.example.theotokos;

import android.content.Context;

import org.json.JSONArray;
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

    /**
     * Shared by every client instance: each Activity creates its own SupabaseAuthClient, but all of
     * them share one stored session, so refresh-token rotation must be serialized process-wide.
     */
    private static final Object REFRESH_LOCK = new Object();

    private final SupabaseSessionStore sessionStore;

    public SupabaseAuthClient(Context context) {
        sessionStore = new SupabaseSessionStore(context);
    }

    /** Sends a public student application to the server-side Supabase Edge Function. */
    public void submitStudentApplication(JSONObject payload) throws Exception {
        postJson(SUPABASE_URL + "/functions/v1/submit-student-application", payload);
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

        String accountRole = profile.optString("role", "student").trim();
        // The login Edge Function resolves the trusted role from profiles. Keep that role as
        // a fallback if the staff-access RPC is temporarily stale; database RLS still
        // authorizes every protected request independently.
        boolean isAdminAccount = "admin".equalsIgnoreCase(accountRole)
                || staffAccess.optBoolean("is_general_admin", false);
        boolean isServantAccount = "teacher".equalsIgnoreCase(accountRole)
                || staffAccess.optBoolean("is_servant", false);

        return new LoginProfile(
                profile.optString("full_name", ""),
                accountRole,
                isAdminAccount,
                isServantAccount,
                isAdminAccount || staffAccess.optBoolean("can_manage_attendance", false),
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
        // Keep the trusted role returned by login-with-code as a fallback for restored
        // sessions. This is UI classification only; RLS/RPC checks remain authoritative.
        boolean isAdminAccount = "admin".equalsIgnoreCase(user.getAccountRole())
                || access.optBoolean("is_general_admin", false);
        boolean isTeacherAccount = "teacher".equalsIgnoreCase(user.getAccountRole());
        user.setAdmin(isAdminAccount);
        user.setServant(access.optBoolean("is_servant", false) || isTeacherAccount);
        user.setCanManageAttendance(isAdminAccount
                || access.optBoolean("can_manage_attendance", false));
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
        accessToken = requireAccessToken();
        String userId = authUser.optString("id", "");
        if (userId.isEmpty()) {
            throw new Exception("Could not identify the signed-in Supabase user.");
        }

        String endpoint = SUPABASE_URL
                + "/rest/v1/students?select=id,student_code,full_name,phone,date_of_birth,address,church_id,church:churches(name),gender,stage_id,stage:stages(name),avatar_path,status"
                + "&profile_id=eq." + userId + "&limit=1";
        org.json.JSONArray rows = getArray(endpoint, accessToken);
        if (rows.length() == 0) {
            throw new Exception("No student profile is linked to this account.");
        }

        JSONObject row = rows.getJSONObject(0);
        User user = new User();
        user.setStudentId(row.optString("id", ""));
        user.setCode(row.optString("student_code", ""));
        user.setFullName(row.optString("full_name", ""));
        user.setPhoneNumber(row.optString("phone", ""));
        String birthdate = row.optString("date_of_birth", "");
        user.setBirthdate("null".equals(birthdate) ? "" : birthdate);
        user.setAddress(row.optString("address", ""));
        JSONObject church = row.optJSONObject("church");
        JSONObject stage = row.optJSONObject("stage");
        user.setChurch(church == null ? "" : church.optString("name", ""));
        user.setChurchId(row.optString("church_id", ""));
        user.setGender(row.optString("gender", ""));
        user.setLevel(stage == null ? "" : stage.optString("name", ""));
        user.setStageId(row.optString("stage_id", ""));
        String avatarPath = row.optString("avatar_path", "");
        user.setAvatarPath("null".equals(avatarPath) ? "" : avatarPath);
        user.setActive(true);
        return user;
    }


    /**
     * Loads the signed-in user's profile from the correct domain table.
     * Staff accounts are resolved from servants first; student accounts use students.
     * RLS remains authoritative for both lookups.
     */
    public User fetchCurrentAccountProfile(User cachedUser) throws Exception {
        if (cachedUser == null) throw new Exception("بيانات المستخدم غير متاحة.");
        String accessToken = requireAccessToken();
        JSONObject authUser = getJson(SUPABASE_URL + "/auth/v1/user", accessToken);
        accessToken = requireAccessToken();
        String userId = authUser.optString("id", "");
        if (userId.isEmpty()) throw new Exception("تعذر تحديد الحساب الحالي.");

        boolean adminAccount = cachedUser.isAdmin()
                || "admin".equalsIgnoreCase(cachedUser.getAccountRole());
        boolean servantAccount = cachedUser.isServant()
                || "teacher".equalsIgnoreCase(cachedUser.getAccountRole());

        if (servantAccount || adminAccount) {
            String endpoint = SUPABASE_URL
                    + "/rest/v1/servants?select=id,student_code,full_name,phone,date_of_birth,address,church_id,church:churches(name),gender,education_stage_id,education_stage:stages(name),avatar_path,is_active"
                    + "&profile_id=eq." + userId + "&limit=1";
            JSONArray rows = getArray(endpoint, accessToken);
            if (rows.length() > 0) {
                JSONObject row = rows.getJSONObject(0);
                User staff = new User();
                staff.setStudentId(row.optString("id", ""));
                staff.setCode(row.optString("student_code", ""));
                staff.setFullName(row.optString("full_name", cachedUser.getFullName()));
                staff.setPhoneNumber(row.optString("phone", ""));
                String birthdate = row.optString("date_of_birth", "");
                staff.setBirthdate("null".equals(birthdate) ? "" : birthdate);
                staff.setAddress(row.optString("address", ""));
                JSONObject church = row.optJSONObject("church");
                JSONObject stage = row.optJSONObject("education_stage");
                staff.setChurch(church == null ? "" : church.optString("name", ""));
                staff.setChurchId(row.optString("church_id", ""));
                staff.setGender(row.optString("gender", ""));
                staff.setLevel(stage == null ? "" : stage.optString("name", ""));
                staff.setStageId(row.optString("education_stage_id", ""));
                staff.setAvatarPath(row.optString("avatar_path", ""));
                staff.setActive(row.optBoolean("is_active", false));
                copyAccountAccess(cachedUser, staff);
                return staff;
            }
            if (!adminAccount) {
                throw new Exception("حساب الخادم غير مرتبط بسجل خدام. يرجى مراجعة مسؤول النظام.");
            }
            // Admins may not have a row in servants. In that case use the
            // authenticated Supabase user metadata instead of returning a name-only profile.
            JSONObject metadata = authUser.optJSONObject("user_metadata");
            if (metadata == null) metadata = new JSONObject();
            User admin = new User();
            admin.setFullName(firstNonBlank(
                    metadata.optString("full_name", ""),
                    metadata.optString("name", ""),
                    authUser.optString("email", ""),
                    cachedUser.getFullName()));
            admin.setPhoneNumber(firstNonBlank(
                    metadata.optString("phone", ""),
                    authUser.optString("phone", ""),
                    cachedUser.getPhoneNumber()));
            admin.setBirthdate(firstNonBlank(metadata.optString("date_of_birth", ""),
                    metadata.optString("birthdate", ""), cachedUser.getBirthdate()));
            admin.setAddress(firstNonBlank(metadata.optString("address", ""), cachedUser.getAddress()));
            admin.setChurch(firstNonBlank(metadata.optString("church_name", ""),
                    metadata.optString("church", ""), cachedUser.getChurch()));
            admin.setGender(firstNonBlank(metadata.optString("gender", ""), cachedUser.getGender()));
            admin.setLevel(firstNonBlank(metadata.optString("education_stage", ""),
                    metadata.optString("level", ""), "مسؤول النظام"));
            admin.setCode("");
            admin.setActive(true);
            copyAccountAccess(cachedUser, admin);
            return admin;
        }

        User student = fetchCurrentStudentProfile();
        copyAccountAccess(cachedUser, student);
        return student;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty() && !"null".equalsIgnoreCase(value.trim())) {
                return value.trim();
            }
        }
        return "";
    }

    private void copyAccountAccess(User source, User target) {
        target.setAdmin(source.isAdmin());
        target.setServant(source.isServant());
        target.setAccountRole(source.getAccountRole());
        target.setCanManageAttendance(source.canManageAttendance());
        target.setAssignedStages(source.getAssignedStages());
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
        accessToken = requireAccessToken();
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
                || objectPath.startsWith("/") || objectPath.contains("\\")) {
            throw new Exception("Invalid avatar path.");
        }
        String accessToken = sessionStore.getAccessToken();
        if (accessToken == null || accessToken.isEmpty()) {
            throw new Exception("Supabase session is missing.");
        }
        JSONObject authUser = getJson(SUPABASE_URL + "/auth/v1/user", accessToken);
        accessToken = requireAccessToken();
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





    /** Loads classes using the same class-level assignment and visibility rules as the school portal. */
    public org.json.JSONArray loadVisibleClasses(User account) throws Exception {
        if (account == null) throw new Exception("بيانات الحساب غير متاحة.");
        if (account.isAdmin() || "admin".equalsIgnoreCase(account.getAccountRole())) {
            // admin_list_classes is the portal's admin-only, current-academic-year class query.
            JSONArray adminRows = loadAdminClasses();
            for (int i = 0; i < adminRows.length(); i++) {
                JSONObject row = adminRows.optJSONObject(i);
                if (row != null) row.put("can_view_students", true);
            }
            return adminRows;
        }

        String token = requireAccessToken();
        JSONObject authUser = getJson(SUPABASE_URL + "/auth/v1/user", token);
        token = requireAccessToken();
        String profileId = authUser.optString("id", "");
        if (profileId.isEmpty()) throw new Exception("تعذر تحديد حساب الخادم.");

        JSONArray servantRows = getArray(SUPABASE_URL
                + "/rest/v1/servants?select=id&profile_id=eq." + profileId
                + "&is_active=eq.true&limit=1", token);
        if (servantRows.length() == 0) throw new Exception("حساب الخادم غير مرتبط بسجل خدام نشط.");
        String servantId = servantRows.getJSONObject(0).optString("id", "");
        if (servantId.isEmpty()) throw new Exception("تعذر تحديد سجل الخادم.");

        JSONArray assignments = getArray(SUPABASE_URL
                + "/rest/v1/class_servants?select=class_id&servant_id=eq." + servantId
                + "&is_active=eq.true&limit=500", token);
        JSONArray permissions = getArray(SUPABASE_URL
                + "/rest/v1/class_servant_permissions?select=class_id,can_view_students,can_take_attendance"
                + "&servant_id=eq." + servantId + "&limit=500", token);
        JSONArray gradePermissions = getArray(SUPABASE_URL
                + "/rest/v1/class_servant_subject_permissions?select=class_id,can_enter_grades"
                + "&servant_id=eq." + servantId + "&can_enter_grades=eq.true&limit=1000", token);
        JSONArray managers = getArray(SUPABASE_URL
                + "/rest/v1/class_managers?select=class_id&servant_id=eq." + servantId
                + "&is_active=eq.true&limit=500", token);

        java.util.HashSet<String> assigned = new java.util.HashSet<>();
        for (int i = 0; i < assignments.length(); i++) {
            String id = assignments.getJSONObject(i).optString("class_id", "");
            if (!id.isEmpty()) assigned.add(id);
        }
        java.util.HashSet<String> visible = new java.util.HashSet<>();
        java.util.HashSet<String> rosterVisible = new java.util.HashSet<>();
        for (int i = 0; i < permissions.length(); i++) {
            JSONObject permission = permissions.getJSONObject(i);
            String id = permission.optString("class_id", "");
            if (!id.isEmpty() && assigned.contains(id)
                    && (permission.optBoolean("can_view_students")
                    || permission.optBoolean("can_take_attendance"))) {
                visible.add(id);
            }
            if (!id.isEmpty() && assigned.contains(id) && permission.optBoolean("can_view_students")) {
                rosterVisible.add(id);
            }
        }
        for (int i = 0; i < gradePermissions.length(); i++) {
            String id = gradePermissions.getJSONObject(i).optString("class_id", "");
            if (!id.isEmpty() && assigned.contains(id)) visible.add(id);
        }
        for (int i = 0; i < managers.length(); i++) {
            String id = managers.getJSONObject(i).optString("class_id", "");
            if (!id.isEmpty() && assigned.contains(id)) {
                visible.add(id);
                rosterVisible.add(id);
            }
        }
        if (visible.isEmpty()) return new JSONArray();

        StringBuilder ids = new StringBuilder("in.(");
        for (String id : visible) {
            if (ids.length() > 4) ids.append(",");
            ids.append(id);
        }
        ids.append(")");
        JSONArray classRows = getArray(SUPABASE_URL
                + "/rest/v1/classes?select=id,name&is_active=eq.true&id=" + ids
                + "&order=name.asc&limit=500", requireAccessToken());
        for (int i = 0; i < classRows.length(); i++) {
            JSONObject row = classRows.getJSONObject(i);
            row.put("can_view_students", rosterVisible.contains(row.optString("id", "")));
        }
        return classRows;
    }

    /** Admin assignment data; all writes remain subject to Supabase RLS and database constraints. */
    public JSONArray loadAdminClassServantAssignments() throws Exception {
        return getArray(SUPABASE_URL
                + "/rest/v1/class_servants?select=id,class_id,servant_id,is_active&limit=2000",
                requireAccessToken());
    }

    public JSONArray loadAdminClassServantPermissions() throws Exception {
        return getArray(SUPABASE_URL
                + "/rest/v1/class_servant_permissions?select=class_id,servant_id,can_view_students,can_edit_students,can_take_attendance&limit=2000",
                requireAccessToken());
    }

    public JSONArray loadAdminClassSubjects() throws Exception {
        return getArray(SUPABASE_URL
                + "/rest/v1/class_subjects?select=class_id,subject_id,subject:subjects(id,code,name,name_ar)&limit=2000",
                requireAccessToken());
    }

    public JSONArray loadAdminClassSubjectPermissions() throws Exception {
        return getArray(SUPABASE_URL
                + "/rest/v1/class_servant_subject_permissions?select=class_id,servant_id,subject_id,can_enter_grades&limit=4000",
                requireAccessToken());
    }

    public JSONArray loadAdminClassManagers() throws Exception {
        return getArray(SUPABASE_URL
                + "/rest/v1/class_managers?select=class_id,servant_id,is_active&limit=2000",
                requireAccessToken());
    }

    public void saveAdminClassSubjectPermission(String classId, String servantId,
                                                String subjectId, boolean canEnterGrades) throws Exception {
        JSONObject row = new JSONObject();
        row.put("class_id", classId);
        row.put("servant_id", servantId);
        row.put("subject_id", subjectId);
        row.put("can_enter_grades", canEnterGrades);
        JSONArray payload = new JSONArray();
        payload.put(row);
        postRestArray("/rest/v1/class_servant_subject_permissions?on_conflict=class_id,servant_id,subject_id",
                payload, "resolution=merge-duplicates,return=minimal");
    }

    public void saveAdminClassManager(String classId, String servantId, boolean isManager) throws Exception {
        if (isManager) {
            JSONObject row = new JSONObject();
            row.put("class_id", classId);
            row.put("servant_id", servantId);
            row.put("is_active", true);
            JSONArray payload = new JSONArray();
            payload.put(row);
            postRestArray("/rest/v1/class_managers?on_conflict=class_id",
                    payload, "resolution=merge-duplicates,return=minimal");
        } else {
            patchRest("/rest/v1/class_managers?class_id=eq." + classId
                    + "&servant_id=eq." + servantId, new JSONObject().put("is_active", false));
        }
    }

    public void saveAdminClassServantAccess(String classId, String servantId, boolean assigned,
                                            boolean canViewStudents, boolean canEditStudents,
                                            boolean canTakeAttendance) throws Exception {
        String token = requireAccessToken();
        JSONObject authUser = getJson(SUPABASE_URL + "/auth/v1/user", token);
        String assignedBy = authUser.optString("id", "");
        if (assigned) {
            JSONObject row = new JSONObject();
            row.put("class_id", classId);
            row.put("servant_id", servantId);
            row.put("is_active", true);
            if (!assignedBy.isEmpty()) row.put("assigned_by", assignedBy);
            JSONArray payload = new JSONArray();
            payload.put(row);
            postRestArray("/rest/v1/class_servants?on_conflict=class_id,servant_id",
                    payload, "resolution=merge-duplicates,return=minimal");

            JSONObject permission = new JSONObject();
            permission.put("class_id", classId);
            permission.put("servant_id", servantId);
            permission.put("can_view_students", canViewStudents);
            permission.put("can_edit_students", canEditStudents && canViewStudents);
            permission.put("can_take_attendance", canTakeAttendance);
            JSONArray permissions = new JSONArray();
            permissions.put(permission);
            postRestArray("/rest/v1/class_servant_permissions?on_conflict=class_id,servant_id",
                    permissions, "resolution=merge-duplicates,return=minimal");
        } else {
            patchRest("/rest/v1/class_servants?class_id=eq." + classId
                    + "&servant_id=eq." + servantId, new JSONObject().put("is_active", false));
            patchRest("/rest/v1/class_servant_permissions?class_id=eq." + classId
                    + "&servant_id=eq." + servantId,
                    new JSONObject().put("can_view_students", false)
                            .put("can_edit_students", false).put("can_take_attendance", false));
            patchRest("/rest/v1/class_servant_subject_permissions?class_id=eq." + classId
                    + "&servant_id=eq." + servantId,
                    new JSONObject().put("can_enter_grades", false));
            patchRest("/rest/v1/class_managers?class_id=eq." + classId
                    + "&servant_id=eq." + servantId, new JSONObject().put("is_active", false));
        }
    }

    public org.json.JSONArray loadVisibleClasses() throws Exception {
        return getArray(SUPABASE_URL
                + "/rest/v1/classes?select=id,name,class_stages!inner(stage_ref:stages!inner(name),is_active)&class_stages.is_active=eq.true&is_active=eq.true&order=name.asc&limit=500",
                requireAccessToken());
    }

    /** Loads the roster from the stages mapped to a class; individual enrollments are not used. */
    public org.json.JSONArray loadStudentsForClass(String classId) throws Exception {
        if (classId == null || classId.trim().isEmpty()) {
            throw new Exception("معرّف الفصل غير صالح.");
        }
        String token = requireAccessToken();
        org.json.JSONArray mappings = getArray(SUPABASE_URL
                + "/rest/v1/class_stages?select=stage_id&class_id=eq." + classId
                + "&is_active=eq.true&stage_id=not.is.null&limit=500", token);
        java.util.LinkedHashSet<String> stageIds = new java.util.LinkedHashSet<>();
        for (int i = 0; i < mappings.length(); i++) {
            String stageId = mappings.getJSONObject(i).optString("stage_id", "");
            if (!stageId.isEmpty() && !"null".equals(stageId)) stageIds.add(stageId);
        }
        org.json.JSONArray students = new org.json.JSONArray();
        if (stageIds.isEmpty()) return students;
        StringBuilder inFilter = new StringBuilder("in.(");
        for (String stageId : stageIds) {
            if (inFilter.length() > 4) inFilter.append(",");
            inFilter.append(stageId);
        }
        inFilter.append(")");
        return getArray(SUPABASE_URL
                + "/rest/v1/students?select=id,student_code,full_name,phone,date_of_birth,address,church_id,church:churches(name),gender,stage_id,stage:stages(name),avatar_path,status"
                + "&stage_id=" + inFilter + "&order=full_name.asc&limit=1000", token);
    }

    /** Loads all students (active and inactive) by normalized stage reference; RLS remains authoritative. */
    public org.json.JSONArray loadStudentsForStages(List<String> stageNames) throws Exception {
        org.json.JSONArray combined = new org.json.JSONArray();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        String token = requireAccessToken();
        if (stageNames == null || stageNames.isEmpty()) return combined;
        for (String stageName : stageNames) {
            if (stageName == null || stageName.trim().isEmpty()) continue;
            String filter = java.net.URLEncoder.encode(stageName.trim(), "UTF-8").replace("+", "%20");
            String endpoint = SUPABASE_URL
                    + "/rest/v1/students?select=id,student_code,full_name,phone,date_of_birth,address,church_id,church:churches(name),gender,stage_id,stage:stages!inner(name),avatar_path,status"
                    + "&stage.name=eq." + filter + "&order=full_name.asc&limit=1000";
            org.json.JSONArray rows = getArray(endpoint, token);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String studentId = row.optString("id", "");
                if (!studentId.isEmpty() && seen.add(studentId)) combined.put(row);
            }
        }
        return combined;
    }

    public JSONObject loadStudentByCode(String studentCode) throws Exception {
        String token=requireAccessToken();
        String code=java.net.URLEncoder.encode(studentCode,"UTF-8").replace("+","%20");
        org.json.JSONArray rows=getArray(SUPABASE_URL
                + "/rest/v1/students?select=id,student_code,full_name,phone,date_of_birth,address,church_id,church:churches(name),gender,stage_id,stage:stages(name),avatar_path,status"
                + "&student_code=eq."+code+"&limit=1",token);
        if(rows.length()==0) throw new Exception("لم يتم العثور على الطالب أو لا تملك صلاحية عرضه.");
        return rows.getJSONObject(0);
    }


    /** Loads active terms for the current academic year using the signed-in user's RLS scope. */
    public org.json.JSONArray loadCurrentAcademicTerms() throws Exception {
        String token = requireAccessToken();
        JSONArray years = getArray(SUPABASE_URL
                + "/rest/v1/academic_years?select=id&is_current=eq.true&limit=1", token);
        if (years.length() == 0) {
            throw new Exception("لا توجد سنة دراسية حالية مُفعّلة.");
        }

        JSONObject currentYear = years.optJSONObject(0);
        String academicYearId = currentYear == null ? "" : currentYear.optString("id", "");
        if (academicYearId.isEmpty()) {
            throw new Exception("تعذر تحديد السنة الدراسية الحالية.");
        }

        return getArray(SUPABASE_URL
                + "/rest/v1/academic_terms?select=term_code,starts_on,ends_on"
                + "&academic_year_id=eq." + academicYearId
                + "&is_active=eq.true&order=term_code.asc", requireAccessToken());
    }

    public org.json.JSONArray loadStudentTermDegrees(String studentId) throws Exception {
        String token=requireAccessToken();
        return getArray(SUPABASE_URL
                + "/rest/v1/student_term_degrees?select=term,score,subject:subjects(code),academic_year:academic_years!inner(is_current)"
                + "&academic_year.is_current=eq.true&student_id=eq."+studentId
                + "&limit=100",token);
    }

    public org.json.JSONArray loadStudentAttendance(String studentId) throws Exception {
        String token=requireAccessToken();
        return getArray(SUPABASE_URL
                + "/rest/v1/attendance?select=status,scanned_at,week_start,session_id"
                + "&student_id=eq."+studentId+"&order=scanned_at.desc&limit=1000",token);
    }

    public org.json.JSONArray loadAdminClasses() throws Exception {
        return postAuthenticatedArray(SUPABASE_URL + "/rest/v1/rpc/admin_list_classes", new JSONObject(), requireAccessToken());
    }

    public void saveAdminClass(JSONObject payload) throws Exception {
        postAuthenticatedJson(SUPABASE_URL + "/rest/v1/rpc/admin_save_class", payload, requireAccessToken());
    }

    private org.json.JSONArray postAuthenticatedArray(String endpoint, JSONObject body, String accessToken) throws Exception {
        return executeWithTokenRefresh(accessToken, token -> {
            HttpURLConnection connection=null;
            try {
                connection=(HttpURLConnection)new URL(endpoint).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("apikey",SUPABASE_PUBLISHABLE_KEY);
                connection.setRequestProperty("Authorization","Bearer "+token);
                connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
                byte[] payload=body.toString().getBytes(StandardCharsets.UTF_8);
                try(OutputStream output=connection.getOutputStream()){output.write(payload);}
                int status=connection.getResponseCode();
                String response=readFully(status>=200&&status<300?connection.getInputStream():connection.getErrorStream());
                if(status<200||status>=300) throw new Exception("Supabase request failed (HTTP "+status+"): "+response);
                return response.isEmpty()?new org.json.JSONArray():new org.json.JSONArray(response);
            } finally { if(connection!=null) connection.disconnect(); }
        });
    }

    /** Admin-only data used by the servant/stage assignment screen. RLS enforces admin access. */
    public org.json.JSONArray loadAdminServants() throws Exception {
        String token = requireAccessToken();
        return getArray(SUPABASE_URL + "/rest/v1/servants?select=id,profile_id,full_name,phone,is_active&order=full_name.asc&limit=1000", token);
    }

    public org.json.JSONArray loadAdminStages() throws Exception {
        String token = requireAccessToken();
        return getArray(SUPABASE_URL
                + "/rest/v1/stages?select=id,name,code,display_order&is_active=eq.true&order=display_order.asc,name.asc&limit=500", token);
    }

    /** Public, read-only reference lists used before a Supabase login exists. */
    public org.json.JSONArray loadReferenceStages() throws Exception {
        return getPublicArray(SUPABASE_URL
                + "/rest/v1/stages?select=id,name&is_active=eq.true&order=display_order.asc,name.asc&limit=500");
    }

    public org.json.JSONArray loadReferenceChurches() throws Exception {
        return getPublicArray(SUPABASE_URL
                + "/rest/v1/churches?select=id,name&is_active=eq.true&order=name.asc&limit=500");
    }

    private org.json.JSONArray getPublicArray(String endpoint) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String body = readFully(stream);
            if (status < 200 || status >= 300) {
                throw new Exception("تعذر تحميل القوائم المرجعية (HTTP " + status + "): " + body);
            }
            return new org.json.JSONArray(body);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public org.json.JSONArray loadAdminAssignments() throws Exception {
        String token = requireAccessToken();
        return getArray(SUPABASE_URL
                + "/rest/v1/servant_stage_assignments?select=id,servant_id,stage_id,stage_ref:stages(name),is_active&stage_id=not.is.null&limit=2000", token);
    }

    /** Saves the full stage selection in one PostgREST upsert request. */
    public void saveAdminAssignments(org.json.JSONArray assignments) throws Exception {
        String token = requireAccessToken();
        executeWithTokenRefresh(token, validToken -> {
            saveAdminAssignmentsOnce(assignments, validToken);
            return null;
        });
    }

    private void saveAdminAssignmentsOnce(org.json.JSONArray assignments, String token) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(SUPABASE_URL
                    + "/rest/v1/servant_stage_assignments?on_conflict=servant_id,stage_id").openConnection();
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
    public void saveAdminAssignment(String servantId, String stageId, boolean active) throws Exception {
        String token = requireAccessToken();
        executeWithTokenRefresh(token, validToken -> {
            saveAdminAssignmentOnce(servantId, stageId, active, validToken);
            return null;
        });
    }

    private void saveAdminAssignmentOnce(String servantId, String stageId, boolean active,
                                         String token) throws Exception {
        JSONObject body = new JSONObject();
        body.put("servant_id", servantId);
        body.put("stage_id", stageId);
        body.put("is_active", active);
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(SUPABASE_URL
                    + "/rest/v1/servant_stage_assignments?on_conflict=servant_id,stage_id").openConnection();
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
        return getArray(SUPABASE_URL + "/rest/v1/servants?select=id,profile_id,full_name,phone,education_stage_id&order=full_name.asc", requireAccessToken());
    }

    public JSONArray loadManagementSubjects() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/subjects?select=id,code,name,name_ar,is_active&order=display_order.asc", requireAccessToken());
    }

    public JSONArray loadClassServantPermissions() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/class_servant_permissions?select=id,class_id,servant_id,can_view_students,can_take_attendance", requireAccessToken());
    }

    public JSONArray loadClassSubjectPermissions() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/class_servant_subject_permissions?select=id,class_id,servant_id,subject_id,can_enter_grades", requireAccessToken());
    }

    public JSONArray loadClassManagers() throws Exception {
        return getArray(SUPABASE_URL + "/rest/v1/class_managers?select=id,class_id,servant_id&is_active=eq.true", requireAccessToken());
    }

    public void saveClassServantPermission(String classId, String servantId,
                                           boolean canView, boolean canAttend) throws Exception {
        JSONObject row = new JSONObject();
        row.put("class_id", classId);
        row.put("servant_id", servantId);
        row.put("can_view_students", canView);
        row.put("can_take_attendance", canAttend);
        JSONArray payload = new JSONArray();
        payload.put(row);
        postRestArray("/rest/v1/class_servant_permissions?on_conflict=class_id,servant_id",
                payload, "resolution=merge-duplicates,return=minimal");
    }

    public void saveClassSubjectPermissions(String classId, String servantId,
                                            JSONArray permissions) throws Exception {
        JSONArray payload = new JSONArray();
        for (int i = 0; i < permissions.length(); i++) {
            JSONObject item = permissions.getJSONObject(i);
            JSONObject row = new JSONObject();
            row.put("class_id", classId);
            row.put("servant_id", servantId);
            row.put("subject_id", item.getString("subject_id"));
            row.put("can_enter_grades", item.optBoolean("can_enter_grades", false));
            payload.put(row);
        }
        if (payload.length() > 0) {
            postRestArray("/rest/v1/class_servant_subject_permissions?on_conflict=class_id,servant_id,subject_id",
                    payload, "resolution=merge-duplicates,return=minimal");
        }
    }

    public void saveClassManager(String classId, String servantId) throws Exception {
        JSONObject row = new JSONObject();
        row.put("class_id", classId);
        row.put("servant_id", servantId);
        row.put("is_active", true);
        JSONArray payload = new JSONArray();
        payload.put(row);
        postRestArray("/rest/v1/class_managers?on_conflict=class_id",
                payload, "resolution=merge-duplicates,return=minimal");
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
    public JSONObject recordStageAttendance(String studentCode) throws Exception {
        String accessToken = sessionStore.getAccessToken();
        if (accessToken == null || accessToken.isEmpty()) {
            throw new Exception("انتهت جلسة الدخول. سجّل دخول المشرف مرة أخرى.");
        }
        JSONObject request = new JSONObject();
        request.put("p_student_code", studentCode);
        return postAuthenticatedJson(
                SUPABASE_URL + "/rest/v1/rpc/record_stage_attendance",
                request,
                accessToken
        );
    }

    private JSONObject postAuthenticatedJson(String endpoint, JSONObject body, String accessToken) throws Exception {
        return executeWithTokenRefresh(accessToken,
                token -> postAuthenticatedJsonOnce(endpoint, body, token));
    }

    private JSONObject postAuthenticatedJsonOnce(String endpoint, JSONObject body, String accessToken) throws Exception {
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
                throw new Exception("Supabase request failed (HTTP " + status + "): " + responseBody);
            }
            return responseBody.isEmpty() || "null".equals(responseBody.trim())
                    ? new JSONObject() : new JSONObject(responseBody);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private JSONObject getJson(String endpoint, String accessToken) throws Exception {
        return executeWithTokenRefresh(accessToken, token -> getJsonOnce(endpoint, token));
    }

    private JSONObject getJsonOnce(String endpoint, String accessToken) throws Exception {
        HttpURLConnection connection = openGet(endpoint, accessToken);
        try {
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String body = readFully(stream);
            if (status < 200 || status >= 300) {
                throw new Exception("Supabase request failed (HTTP " + status + "): " + body);
            }
            return new JSONObject(body);
        } finally {
            connection.disconnect();
        }
    }

    private org.json.JSONArray getArray(String endpoint, String accessToken) throws Exception {
        return executeWithTokenRefresh(accessToken, token -> getArrayOnce(endpoint, token));
    }

    private org.json.JSONArray getArrayOnce(String endpoint, String accessToken) throws Exception {
        HttpURLConnection connection = openGet(endpoint, accessToken);
        try {
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String body = readFully(stream);
            if (status < 200 || status >= 300) {
                throw new Exception("Supabase request failed (HTTP " + status + "): " + body);
            }
            return new org.json.JSONArray(body);
        } finally {
            connection.disconnect();
        }
    }

    private interface AuthenticatedRequest<T> {
        T execute(String accessToken) throws Exception;
    }

    /**
     * Retries one authenticated request after refreshing an expired access token.
     * A failed request is retried only for an explicit JWT-expired response.
     */
    private <T> T executeWithTokenRefresh(String failedToken,
                                          AuthenticatedRequest<T> request) throws Exception {
        try {
            return request.execute(failedToken);
        } catch (Exception firstError) {
            if (!isExpiredJwtError(firstError)) throw firstError;

            String validToken;
            synchronized (REFRESH_LOCK) {
                String currentToken = sessionStore.getAccessToken();
                if (currentToken != null && !currentToken.isEmpty()
                        && !currentToken.equals(failedToken)) {
                    // Another request already refreshed and rotated the session.
                    validToken = currentToken;
                } else {
                    if (!refreshStoredSession()) {
                        throw new Exception("انتهت جلسة الدخول. سجّل الدخول مرة أخرى.", firstError);
                    }
                    validToken = requireAccessToken();
                }
            }
            return request.execute(validToken);
        }
    }

    private boolean isExpiredJwtError(Exception error) {
        String message = error.getMessage();
        if (message == null) return false;
        String normalized = message.toLowerCase(java.util.Locale.ROOT);
        return normalized.contains("token is expired")
                || normalized.contains("jwt expired")
                || normalized.contains("token has expired");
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
