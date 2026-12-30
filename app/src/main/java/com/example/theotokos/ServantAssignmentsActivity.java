package com.example.theotokos;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin-only class assignment and class-scoped access editor.
 * Mirrors the portal's class_servants, class_servant_permissions,
 * class_servant_subject_permissions and class_managers records.
 */
public class ServantAssignmentsActivity extends AppCompatActivity {
    private static final int NAVY = Color.rgb(24, 50, 77);
    private static final int PAGE = Color.rgb(247, 244, 236);
    private static final int INK = Color.rgb(38, 52, 66);
    private static final int MUTED = Color.rgb(113, 128, 150);

    private SupabaseAuthClient api;
    private Spinner servantSpinner;
    private LinearLayout classesContainer;
    private Button saveButton;
    private ProgressBar progressBar;
    private TextView statusText, servantSummary, classSummary;
    private final List<JSONObject> servants = new ArrayList<>();
    private final List<JSONObject> classes = new ArrayList<>();
    private final Map<String, List<JSONObject>> classSubjects = new HashMap<>();
    private final Map<String, Boolean> assignments = new HashMap<>();
    private final Map<String, JSONObject> classPermissions = new HashMap<>();
    private final Map<String, Boolean> subjectPermissions = new HashMap<>();
    private final Map<String, Boolean> managers = new HashMap<>();
    private final List<CheckBox> activeChecks = new ArrayList<>();
    private boolean loading;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        User user = DataCache.getInstance(this).getUser();
        if (user == null || !(user.isAdmin() || "admin".equalsIgnoreCase(user.getAccountRole()))) {
            Toast.makeText(this, "هذه الصفحة للمسؤول العام فقط", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        api = new SupabaseAuthClient(this);
        setTitle("إسناد الفصول وصلاحيات الخدام");
        buildLayout();
        loadData();
    }

    private void buildLayout() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(PAGE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(28));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout hero = card(NAVY, 20);
        hero.addView(text("إدارة فريق الخدمة", 12, Color.rgb(232, 217, 184), false));
        TextView title = text("إسناد الفصول وصلاحيات الخدام", 22, Color.WHITE, true);
        title.setPadding(0, dp(5), 0, dp(5));
        hero.addView(title);
        hero.addView(text("اختر الخادم، ثم حدّد الفصول المسندة إليه وصلاحياته داخل كل فصل.", 13,
                Color.rgb(232, 217, 184), false));
        root.addView(hero, params(-1, -2, 0, 0, 0, 14));

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        servantSummary = text("الخدام\n—", 14, INK, true);
        classSummary = text("الفصول\n—", 14, INK, true);
        stats.addView(statCard(servantSummary), new LinearLayout.LayoutParams(0, dp(76), 1));
        stats.addView(statCard(classSummary), new LinearLayout.LayoutParams(0, dp(76), 1));
        root.addView(stats, params(-1, -2, 0, 0, 0, 14));

        LinearLayout choose = card(Color.WHITE, 16);
        sectionTitle(choose, "١. قائمة الخدام", "كل حسابات الخدام النشطة المسجلة في البوابة.");
        servantSpinner = new Spinner(this);
        choose.addView(servantSpinner, params(-1, dp(52), 0, 8, 0, 0));
        root.addView(choose, params(-1, -2, 0, 0, 0, 12));

        LinearLayout list = card(Color.WHITE, 16);
        sectionTitle(list, "٢. الفصول والصلاحيات", "الإسناد وصلاحيات عرض الطلاب وتعديلهم والحضور والدرجات ومدير الفصل.");
        classesContainer = new LinearLayout(this);
        classesContainer.setOrientation(LinearLayout.VERTICAL);
        list.addView(classesContainer);
        root.addView(list, params(-1, -2, 0, 0, 0, 12));

        LinearLayout footer = card(Color.WHITE, 16);
        statusText = text("جاري تحميل البيانات...", 13, MUTED, false);
        footer.addView(statusText);
        progressBar = new ProgressBar(this);
        progressBar.setVisibility(View.GONE);
        footer.addView(progressBar, params(-2, dp(4), 0, 10, 0, 0));
        saveButton = new Button(this);
        saveButton.setText("حفظ إسناد وصلاحيات الخادم");
        saveButton.setTextColor(Color.WHITE);
        saveButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(NAVY));
        saveButton.setTypeface(null, Typeface.BOLD);
        footer.addView(saveButton, params(-1, dp(52), 0, 14, 0, 0));
        saveButton.setOnClickListener(v -> saveAssignments());
        root.addView(footer, params(-1, -2, 0, 0, 0, 0));

        scroll.addView(root);
        setContentView(scroll);
    }

    private void loadData() {
        setBusy(true);
        new Thread(() -> {
            try {
                JSONArray servantRows = api.loadAdminServants();
                JSONArray classRows = api.loadAdminClasses();
                JSONArray assignmentRows = api.loadAdminClassServantAssignments();
                JSONArray permissionRows = api.loadAdminClassServantPermissions();
                JSONArray subjectRows = api.loadAdminClassSubjects();
                JSONArray subjectPermissionRows = api.loadAdminClassSubjectPermissions();
                JSONArray managerRows = api.loadAdminClassManagers();

                List<JSONObject> loadedServants = new ArrayList<>();
                List<JSONObject> loadedClasses = new ArrayList<>();
                Map<String, List<JSONObject>> loadedClassSubjects = new HashMap<>();
                Map<String, Boolean> loadedAssignments = new HashMap<>();
                Map<String, JSONObject> loadedPermissions = new HashMap<>();
                Map<String, Boolean> loadedSubjectPermissions = new HashMap<>();
                Map<String, Boolean> loadedManagers = new HashMap<>();

                for (int i = 0; i < servantRows.length(); i++) loadedServants.add(servantRows.getJSONObject(i));
                for (int i = 0; i < classRows.length(); i++) loadedClasses.add(classRows.getJSONObject(i));
                for (int i = 0; i < assignmentRows.length(); i++) {
                    JSONObject row = assignmentRows.getJSONObject(i);
                    loadedAssignments.put(key(row.optString("class_id"), row.optString("servant_id")),
                            row.optBoolean("is_active"));
                }
                for (int i = 0; i < permissionRows.length(); i++) {
                    JSONObject row = permissionRows.getJSONObject(i);
                    loadedPermissions.put(key(row.optString("class_id"), row.optString("servant_id")), row);
                }
                for (int i = 0; i < subjectRows.length(); i++) {
                    JSONObject row = subjectRows.getJSONObject(i);
                    String classId = row.optString("class_id");
                    if (!loadedClassSubjects.containsKey(classId)) loadedClassSubjects.put(classId, new ArrayList<>());
                    JSONObject subject = row.optJSONObject("subject");
                    if (subject != null) loadedClassSubjects.get(classId).add(subject);
                }
                for (int i = 0; i < subjectPermissionRows.length(); i++) {
                    JSONObject row = subjectPermissionRows.getJSONObject(i);
                    loadedSubjectPermissions.put(subjectKey(row.optString("class_id"),
                            row.optString("servant_id"), row.optString("subject_id")),
                            row.optBoolean("can_enter_grades"));
                }
                for (int i = 0; i < managerRows.length(); i++) {
                    JSONObject row = managerRows.getJSONObject(i);
                    loadedManagers.put(key(row.optString("class_id"), row.optString("servant_id")),
                            row.optBoolean("is_active"));
                }

                runOnUiThread(() -> {
                    servants.clear(); servants.addAll(loadedServants);
                    classes.clear(); classes.addAll(loadedClasses);
                    classSubjects.clear(); classSubjects.putAll(loadedClassSubjects);
                    assignments.clear(); assignments.putAll(loadedAssignments);
                    classPermissions.clear(); classPermissions.putAll(loadedPermissions);
                    subjectPermissions.clear(); subjectPermissions.putAll(loadedSubjectPermissions);
                    managers.clear(); managers.putAll(loadedManagers);
                    bindServants();
                    servantSummary.setText("الخدام\n" + servants.size());
                    classSummary.setText("الفصول\n" + classes.size());
                    setBusy(false);
                    if (servants.isEmpty()) statusText.setText("لا يوجد خدام نشطون.");
                    else if (classes.isEmpty()) statusText.setText("لا توجد فصول في السنة الدراسية الحالية.");
                    else statusText.setText("تم تحميل بيانات البوابة. اختر خادمًا لتعديل إسناده وصلاحياته.");
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    setBusy(false);
                    statusText.setText("تعذر تحميل بيانات البوابة: " + error.getMessage());
                    Toast.makeText(this, "فشل تحميل بيانات إسناد الفصول", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void bindServants() {
        List<String> names = new ArrayList<>();
        for (JSONObject servant : servants) names.add(servant.optString("full_name", "خادم بدون اسم")
                + (servant.optBoolean("is_active", true) ? "" : " — غير نشط"));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        servantSpinner.setAdapter(adapter);
        servantSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { renderClasses(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    private void renderClasses() {
        if (classesContainer == null) return;
        classesContainer.removeAllViews();
        activeChecks.clear();
        int selected = servantSpinner.getSelectedItemPosition();
        if (selected < 0 || selected >= servants.size()) return;
        String servantId = servants.get(selected).optString("id");
        boolean servantActive = servants.get(selected).optBoolean("is_active", true);

        for (JSONObject classRow : classes) {
            String classId = classRow.optString("id");
            if (classId.isEmpty()) continue;
            String key = key(classId, servantId);
            JSONObject saved = classPermissions.get(key);
            boolean assignedValue = assignments.getOrDefault(key, false);
            boolean viewValue = saved != null && saved.optBoolean("can_view_students");
            boolean editValue = saved != null && saved.optBoolean("can_edit_students");
            boolean attendanceValue = saved != null && saved.optBoolean("can_take_attendance");
            boolean managerValue = managers.getOrDefault(key, false);
            JSONObject pending = pendingState.get(key);
            if (pending != null) {
                assignedValue = pending.optBoolean("assigned", assignedValue);
                viewValue = pending.optBoolean("view", viewValue);
                editValue = pending.optBoolean("edit", editValue);
                attendanceValue = pending.optBoolean("attendance", attendanceValue);
                managerValue = pending.optBoolean("manager", managerValue);
            }

            LinearLayout card = card(Color.rgb(250, 249, 250), 12);
            TextView heading = text(classRow.optString("name", "فصل"), 17, INK, true);
            card.addView(heading);
            CheckBox assigned = check("إسناد هذا الفصل للخادم", assignedValue);
            CheckBox canView = check("عرض طلاب الفصل", viewValue);
            CheckBox canEdit = check("تعديل بيانات الطلاب", editValue);
            CheckBox canAttend = check("تسجيل الحضور", attendanceValue);
            CheckBox manager = check("مدير الفصل", managerValue);
            card.addView(assigned);
            card.addView(canView);
            card.addView(canEdit);
            card.addView(canAttend);
            card.addView(manager);
            activeChecks.add(assigned); activeChecks.add(canView); activeChecks.add(canEdit);
            activeChecks.add(canAttend); activeChecks.add(manager);

            LinearLayout subjectBox = new LinearLayout(this);
            subjectBox.setOrientation(LinearLayout.VERTICAL);
            List<JSONObject> subjects = classSubjects.get(classId);
            if (subjects != null && !subjects.isEmpty()) {
                TextView subjectTitle = text("صلاحية إدخال الدرجات حسب المادة", 13, NAVY, true);
                subjectTitle.setPadding(dp(8), dp(8), dp(8), 0);
                subjectBox.addView(subjectTitle);
                for (JSONObject subject : subjects) {
                    String subjectId = subject.optString("id");
                    String label = subject.optString("name_ar", subject.optString("name", subject.optString("code")));
                    String gradeKey = subjectKey(classId, servantId, subjectId);
                    boolean gradeValue = subjectPermissions.getOrDefault(gradeKey, false);
                    if (pending != null) gradeValue = pending.optBoolean("grade:" + subjectId, gradeValue);
                    CheckBox grade = check("إدخال درجات: " + label, gradeValue);
                    grade.setTag(subjectId);
                    subjectBox.addView(grade);
                    activeChecks.add(grade);
                }
            }
            card.addView(subjectBox);
            Runnable updateEnabled = () -> {
                boolean enabled = assigned.isChecked();
                canView.setEnabled(enabled); canEdit.setEnabled(enabled);
                canAttend.setEnabled(enabled); manager.setEnabled(enabled);
                for (int i = 0; i < subjectBox.getChildCount(); i++) {
                    View child = subjectBox.getChildAt(i);
                    if (child instanceof CheckBox) child.setEnabled(enabled);
                }
            };
            assigned.setOnCheckedChangeListener((button, checked) -> updateEnabled.run());
            updateEnabled.run();
            if (!servantActive) {
                assigned.setEnabled(false);
                canView.setEnabled(false); canEdit.setEnabled(false);
                canAttend.setEnabled(false); manager.setEnabled(false);
                for (int j = 0; j < subjectBox.getChildCount(); j++) {
                    View child = subjectBox.getChildAt(j);
                    if (child instanceof CheckBox) child.setEnabled(false);
                }
            }
            LinearLayout.LayoutParams p = params(-1, -2, 0, 0, 0, 10);
            classesContainer.addView(card, p);
        }
    }

    private void saveAssignments() {
        if (loading) return;
        int selected = servantSpinner.getSelectedItemPosition();
        if (selected < 0 || selected >= servants.size()) {
            Toast.makeText(this, "اختر خادمًا أولًا", Toast.LENGTH_SHORT).show();
            return;
        }
        captureVisibleState();
        if (!servants.get(selected).optBoolean("is_active", true)) {
            Toast.makeText(this, "لا يمكن إسناد فصول إلى خادم غير نشط.", Toast.LENGTH_LONG).show();
            return;
        }
        String servantId = servants.get(selected).optString("id");
        List<JSONObject> snapshot = new ArrayList<>(classes);
        setBusy(true);
        new Thread(() -> {
            try {
                for (JSONObject classRow : snapshot) {
                    String classId = classRow.optString("id");
                    if (classId.isEmpty()) continue;
                    String k = key(classId, servantId);
                    JSONObject current = pendingState.get(k);
                    if (current == null) current = new JSONObject();
                    boolean assigned = current.optBoolean("assigned", assignments.getOrDefault(k, false));
                    boolean canView = current.optBoolean("view", false);
                    boolean canEdit = current.optBoolean("edit", false);
                    boolean canAttend = current.optBoolean("attendance", false);
                    boolean manager = current.optBoolean("manager", false);
                    api.saveAdminClassServantAccess(classId, servantId, assigned,
                            canView, canEdit, canAttend);
                    api.saveAdminClassManager(classId, servantId, assigned && manager);
                    List<JSONObject> subjects = classSubjects.get(classId);
                    if (subjects != null) for (JSONObject subject : subjects) {
                        String subjectId = subject.optString("id");
                        boolean allowed = assigned && current.optBoolean("grade:" + subjectId, false);
                        api.saveAdminClassSubjectPermission(classId, servantId, subjectId, allowed);
                    }
                }
                runOnUiThread(() -> {
                    setBusy(false);
                    statusText.setText("تم حفظ إسناد الفصول والصلاحيات في قاعدة بيانات البوابة.");
                    Toast.makeText(this, "تم حفظ الصلاحيات بنجاح", Toast.LENGTH_SHORT).show();
                    loadData();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    setBusy(false);
                    statusText.setText("لم يكتمل الحفظ: " + error.getMessage());
                    Toast.makeText(this, "تعذر حفظ بعض الصلاحيات", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private final Map<String, JSONObject> pendingState = new HashMap<>();

    private CheckBox check(String label, boolean checked) {
        CheckBox box = new CheckBox(this);
        box.setText(label);
        box.setTextSize(14);
        box.setTextColor(INK);
        box.setPadding(dp(8), dp(5), dp(8), dp(5));
        box.setButtonTintList(android.content.res.ColorStateList.valueOf(NAVY));
        box.setChecked(checked);
        box.setOnCheckedChangeListener((button, value) -> captureVisibleState());
        return box;
    }

    private void captureVisibleState() {
        int selected = servantSpinner == null ? -1 : servantSpinner.getSelectedItemPosition();
        if (selected < 0 || selected >= servants.size()) return;
        String servantId = servants.get(selected).optString("id");
        int childIndex = 0;
        for (int i = 0; i < classes.size() && i < classesContainer.getChildCount(); i++) {
            JSONObject classRow = classes.get(i);
            LinearLayout card = (LinearLayout) classesContainer.getChildAt(i);
            if (card.getChildCount() < 6) continue;
            CheckBox assigned = (CheckBox) card.getChildAt(1);
            CheckBox view = (CheckBox) card.getChildAt(2);
            CheckBox edit = (CheckBox) card.getChildAt(3);
            CheckBox attendance = (CheckBox) card.getChildAt(4);
            CheckBox manager = (CheckBox) card.getChildAt(5);
            JSONObject state = new JSONObject();
            try {
                state.put("assigned", assigned.isChecked());
                state.put("view", view.isChecked());
                state.put("edit", edit.isChecked());
                state.put("attendance", attendance.isChecked());
                state.put("manager", manager.isChecked());
                LinearLayout subjectBox = (LinearLayout) card.getChildAt(6);
                for (int j = 0; j < subjectBox.getChildCount(); j++) {
                    View child = subjectBox.getChildAt(j);
                    if (child instanceof CheckBox) {
                        CheckBox grade = (CheckBox) child;
                        state.put("grade:" + String.valueOf(grade.getTag()), grade.isChecked());
                    }
                }
                pendingState.put(key(classRow.optString("id"), servantId), state);
            } catch (Exception ignored) { }
            childIndex++;
        }
    }

    private String key(String classId, String servantId) { return classId + "|" + servantId; }
    private String subjectKey(String classId, String servantId, String subjectId) {
        return classId + "|" + servantId + "|" + subjectId;
    }

    private LinearLayout card(int color, int radius) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        box.setBackground(bg);
        box.setElevation(dp(1));
        return box;
    }

    private View statCard(TextView value) {
        LinearLayout box = card(Color.WHITE, 14);
        box.addView(value);
        return box;
    }

    private void sectionTitle(LinearLayout parent, String title, String subtitle) {
        parent.addView(text(title, 17, INK, true));
        TextView sub = text(subtitle, 12, MUTED, false);
        sub.setPadding(0, dp(3), 0, dp(10));
        parent.addView(sub);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private LinearLayout.LayoutParams params(int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return p;
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    private void setBusy(boolean busy) {
        loading = busy;
        if (progressBar != null) progressBar.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (saveButton != null) saveButton.setEnabled(!busy);
        if (servantSpinner != null) servantSpinner.setEnabled(!busy);
        // Keep the current enabled/disabled state of permission controls; only block navigation/save.
    }
}
