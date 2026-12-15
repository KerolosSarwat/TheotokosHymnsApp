package com.example.theotokos;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

public class AdminManagementActivity extends AppCompatActivity {
    private static final int MAROON = Color.rgb(24, 50, 77);
    private static final int PAGE = Color.rgb(247, 244, 236);
    private static final int INK = Color.rgb(38, 52, 66);
    private static final int MUTED = Color.rgb(113, 128, 150);
    private static final int SOFT = Color.rgb(247, 244, 236);

    private SupabaseAuthClient api;
    private final List<JSONObject> classes = new ArrayList<>(), servants = new ArrayList<>(),
            subjects = new ArrayList<>(), permissions = new ArrayList<>(),
            subjectPermissions = new ArrayList<>(), managers = new ArrayList<>(),
            assignedServants = new ArrayList<>();
    private Spinner classSpinner, servantSpinner, managerSpinner;
    private CheckBox viewStudents, attendance;
    private LinearLayout subjectChecks;
    private final List<CheckBox> subjectBoxes = new ArrayList<>();
    private TextView status, classCount, servantCount;
    private Button save;
    private ProgressBar progress;
    private boolean binding;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (getSupportActionBar() != null) getSupportActionBar().hide();

        User user = DataCache.getInstance(this).getUser();
        if (user == null || !user.isAdmin()) {
            Toast.makeText(this, "هذه الصفحة للمسؤول العام فقط", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        api = new SupabaseAuthClient(this);
        buildUi();
        load();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(PAGE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(14), dp(16), dp(26));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout hero = card(MAROON, 20);
        TextView eyebrow = text("إدارة الفصل وفريق الخدمة", 12, Color.rgb(232, 217, 184), false);
        hero.addView(eyebrow);
        TextView heading = text("مسؤوليات الخدام", 25, Color.WHITE, true);
        heading.setPadding(0, dp(4), 0, dp(5));
        hero.addView(heading);
        hero.addView(text("خصص صلاحيات كل خادم داخل الفصل الذي تم إسناده إليه.", 13,
                Color.rgb(232, 217, 184), false));
        root.addView(hero, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout summary = new LinearLayout(this);
        summary.setOrientation(LinearLayout.HORIZONTAL);
        summary.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        classCount = text("الفصول  —", 13, INK, true);
        servantCount = text("الخدام  —", 13, INK, true);
        summary.addView(summaryTile(classCount), new LinearLayout.LayoutParams(0, dp(48), 1));
        summary.addView(summaryTile(servantCount), new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(summary, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout selection = card(Color.WHITE, 17);
        section(selection, "١. اختر الفصل والخادم",
                "ستظهر هنا حسابات الخدام المسندين إلى الفصل المختار فقط.");
        fieldLabel(selection, "الفصل");
        classSpinner = selector(selection);
        fieldLabel(selection, "خادم الفصل");
        servantSpinner = selector(selection);
        root.addView(selection, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout access = card(Color.WHITE, 17);
        section(access, "٢. صلاحيات الفصل", "فعّل الصلاحيات المطلوبة لهذا الخادم.");
        viewStudents = permissionRow("رؤية طلاب الفصل", "عرض قائمة الطلاب وبياناتهم");
        attendance = permissionRow("تسجيل الحضور", "تسجيل ومتابعة حضور طلاب الفصل");
        access.addView(viewStudents, margins(-1, -2, 0, 3, 0, 3));
        access.addView(attendance, margins(-1, -2, 0, 3, 0, 0));
        root.addView(access, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout grades = card(Color.WHITE, 17);
        section(grades, "٣. المواد والدرجات", "حدد المواد التي يُسمح للخادم بإدخال درجاتها.");
        subjectChecks = new LinearLayout(this);
        subjectChecks.setOrientation(LinearLayout.VERTICAL);
        grades.addView(subjectChecks);
        root.addView(grades, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout manager = card(Color.WHITE, 17);
        section(manager, "٤. أمين الفصل", "اختر أمينًا من بين خدام الفصل المحدد.");
        managerSpinner = selector(manager);
        root.addView(manager, margins(-1, -2, 0, 0, 0, 12));

        LinearLayout footer = card(Color.WHITE, 17);
        status = text("جاري تحميل بيانات الفصول والخدام...", 12, MUTED, false);
        footer.addView(status);
        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        footer.addView(progress, margins(-2, dp(4), 0, 9, 0, 0));
        save = new Button(this);
        save.setText("حفظ الصلاحيات");
        save.setTextColor(Color.WHITE);
        save.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        save.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MAROON));
        footer.addView(save, margins(-1, dp(50), 0, 10, 0, 0));
        save.setOnClickListener(v -> saveAll());
        root.addView(footer);

        scroll.addView(root);
        setContentView(scroll);
    }

    private LinearLayout card(int color, int radius) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(15), dp(14), dp(15), dp(14));
        box.setBackground(shape(color, radius));
        box.setElevation(dp(2));
        return box;
    }

    private View summaryTile(TextView value) {
        LinearLayout tile = new LinearLayout(this);
        tile.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        tile.setPadding(dp(13), 0, dp(13), 0);
        tile.setBackground(shape(Color.WHITE, 13));
        tile.addView(value);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
        p.setMargins(dp(3), 0, dp(3), 0);
        tile.setLayoutParams(p);
        return tile;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private void section(LinearLayout parent, String title, String subtitle) {
        parent.addView(text(title, 17, INK, true));
        TextView hint = text(subtitle, 12, MUTED, false);
        hint.setPadding(0, dp(3), 0, dp(10));
        parent.addView(hint);
    }

    private void fieldLabel(LinearLayout parent, String value) {
        TextView label = text(value, 13, INK, true);
        label.setPadding(0, dp(5), 0, dp(2));
        parent.addView(label);
    }

    private Spinner selector(LinearLayout parent) {
        Spinner spinner = new Spinner(this);
        spinner.setPadding(dp(9), 0, dp(9), 0);
        spinner.setBackground(shape(SOFT, 11));
        parent.addView(spinner, margins(-1, dp(48), 0, 2, 0, 7));
        return spinner;
    }

    private CheckBox permissionRow(String title, String subtitle) {
        CheckBox box = new CheckBox(this);
        box.setText(title + "\n" + subtitle);
        box.setTextSize(14);
        box.setTextColor(INK);
        box.setLineSpacing(dp(2), 1f);
        box.setPadding(dp(10), dp(8), dp(10), dp(8));
        box.setButtonTintList(android.content.res.ColorStateList.valueOf(MAROON));
        box.setBackground(shape(SOFT, 11));
        return box;
    }

    private LinearLayout.LayoutParams margins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void load() {
        setBusy(true);
        new Thread(() -> {
            try {
                JSONArray c = api.loadAdminClasses();
                JSONArray s = api.loadManagementServants();
                JSONArray sub = api.loadManagementSubjects();
                JSONArray p = api.loadClassServantPermissions();
                JSONArray sp = api.loadClassSubjectPermissions();
                JSONArray m = api.loadClassManagers();
                runOnUiThread(() -> {
                    copy(c, classes); copy(s, servants); copy(sub, subjects);
                    copy(p, permissions); copy(sp, subjectPermissions); copy(m, managers);
                    classCount.setText("الفصول  " + classes.size());
                    servantCount.setText("الخدام  " + servants.size());
                    binding = true;
                    List<String> names = new ArrayList<>();
                    for (JSONObject row : classes) names.add(row.optString("name", "فصل"));
                    setAdapter(classSpinner, names, "لا توجد فصول");
                    classSpinner.setOnItemSelectedListener(listener(this::renderClass));
                    servantSpinner.setOnItemSelectedListener(listener(this::renderSelected));
                    binding = false;
                    renderClass();
                    setBusy(false);
                    status.setText("تم تحميل البيانات. اختر الفصل والخادم لتعديل الصلاحيات.");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setBusy(false);
                    status.setText("تعذر تحميل البيانات: " + e.getMessage());
                });
            }
        }).start();
    }

    private void copy(JSONArray source, List<JSONObject> target) {
        target.clear();
        for (int i = 0; i < source.length(); i++) {
            JSONObject row = source.optJSONObject(i);
            if (row != null) target.add(row);
        }
    }

    private android.widget.AdapterView.OnItemSelectedListener listener(Runnable action) {
        return new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (!binding) action.run();
            }
            public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        };
    }

    private void setAdapter(Spinner spinner, List<String> values, String empty) {
        List<String> items = new ArrayList<>(values);
        if (items.isEmpty()) items.add(empty);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private JSONObject selected(List<JSONObject> rows, Spinner spinner) {
        int index = spinner.getSelectedItemPosition();
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    private JSONObject selectedClass() {
        return selected(classes, classSpinner);
    }

    private void renderClass() {
        JSONObject currentClass = selectedClass();
        assignedServants.clear();
        if (currentClass != null) {
            JSONArray ids = currentClass.optJSONArray("servant_ids");
            if (ids != null) {
                for (int i = 0; i < ids.length(); i++) {
                    String id = ids.optString(i);
                    for (JSONObject servant : servants) {
                        if (id.equals(servant.optString("id"))) assignedServants.add(servant);
                    }
                }
            }
        }

        binding = true;
        List<String> names = new ArrayList<>();
        for (JSONObject servant : assignedServants) names.add(servant.optString("full_name", "خادم"));
        setAdapter(servantSpinner, names, "لا يوجد خدام مسندون لهذا الفصل");
        setAdapter(managerSpinner, names, "لا يوجد خدام للفصل");
        binding = false;

        boolean hasServants = currentClass != null && !assignedServants.isEmpty();
        servantSpinner.setEnabled(hasServants);
        managerSpinner.setEnabled(hasServants);
        viewStudents.setEnabled(hasServants);
        attendance.setEnabled(hasServants);
        save.setEnabled(hasServants);
        if (!hasServants) {
            viewStudents.setChecked(false);
            attendance.setChecked(false);
            subjectChecks.removeAllViews();
            subjectBoxes.clear();
            status.setText("لا يوجد خدام مسندون لهذا الفصل. أضف الخدام أولًا من شاشة توزيع الخدام على الفصول.");
            return;
        }
        renderSelected();
    }

    private void renderSelected() {
        JSONObject currentClass = selectedClass();
        JSONObject servant = selected(assignedServants, servantSpinner);
        if (currentClass == null || servant == null) return;

        String classId = currentClass.optString("id");
        String servantId = servant.optString("id");
        JSONObject permission = find(permissions, "class_id", classId, "servant_id", servantId);
        viewStudents.setChecked(permission != null && permission.optBoolean("can_view_students"));
        attendance.setChecked(permission != null && permission.optBoolean("can_take_attendance"));

        subjectChecks.removeAllViews();
        subjectBoxes.clear();
        for (JSONObject subject : subjects) {
            CheckBox box = new CheckBox(this);
            box.setText(subject.optString("name_ar", subject.optString("name")));
            box.setTextSize(14);
            box.setTextColor(INK);
            box.setPadding(dp(10), dp(7), dp(10), dp(7));
            box.setButtonTintList(android.content.res.ColorStateList.valueOf(MAROON));
            box.setBackground(shape(SOFT, 10));
            JSONObject saved = find(subjectPermissions, "class_id", classId,
                    "servant_id", servantId, "subject_id", subject.optString("id"));
            box.setChecked(saved != null && saved.optBoolean("can_enter_grades"));
            subjectChecks.addView(box, margins(-1, -2, 0, 3, 0, 3));
            subjectBoxes.add(box);
        }

        JSONObject manager = find(managers, "class_id", classId);
        if (manager != null) {
            for (int i = 0; i < assignedServants.size(); i++) {
                if (assignedServants.get(i).optString("id").equals(manager.optString("servant_id"))) {
                    managerSpinner.setSelection(i);
                    break;
                }
            }
        } else {
            managerSpinner.setSelection(0);
        }
    }

    private JSONObject find(List<JSONObject> rows, String... pairs) {
        for (JSONObject row : rows) {
            boolean match = true;
            for (int i = 0; i < pairs.length; i += 2) {
                if (!pairs[i + 1].equals(row.optString(pairs[i]))) {
                    match = false;
                    break;
                }
            }
            if (match) return row;
        }
        return null;
    }

    private void saveAll() {
        JSONObject currentClass = selectedClass();
        JSONObject servant = selected(assignedServants, servantSpinner);
        JSONObject manager = selected(assignedServants, managerSpinner);
        if (currentClass == null || servant == null || manager == null) {
            status.setText("اختر فصلًا وخادمًا مسندًا إليه وأمين الفصل.");
            return;
        }

        String classId = currentClass.optString("id");
        String servantId = servant.optString("id");
        JSONArray rows = new JSONArray();
        for (int i = 0; i < subjects.size(); i++) {
            JSONObject row = new JSONObject();
            try {
                row.put("subject_id", subjects.get(i).optString("id"));
                row.put("can_enter_grades", subjectBoxes.get(i).isChecked());
            } catch (Exception ignored) { }
            rows.put(row);
        }

        boolean canView = viewStudents.isChecked();
        boolean canAttend = attendance.isChecked();
        String managerId = manager.optString("id");
        setBusy(true);
        new Thread(() -> {
            try {
                api.saveClassServantPermission(classId, servantId, canView, canAttend);
                api.saveClassSubjectPermissions(classId, servantId, rows);
                api.saveClassManager(classId, managerId);
                runOnUiThread(() -> {
                    setBusy(false);
                    status.setText("تم حفظ صلاحيات الخادم وأمين الفصل بنجاح.");
                    load();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setBusy(false);
                    status.setText("فشل الحفظ: " + e.getMessage());
                });
            }
        }).start();
    }

    private void setBusy(boolean busy) {
        if (save != null) save.setEnabled(!busy && !assignedServants.isEmpty());
        if (classSpinner != null) classSpinner.setEnabled(!busy);
        if (servantSpinner != null) servantSpinner.setEnabled(!busy && !assignedServants.isEmpty());
        if (managerSpinner != null) managerSpinner.setEnabled(!busy && !assignedServants.isEmpty());
        if (viewStudents != null) viewStudents.setEnabled(!busy && !assignedServants.isEmpty());
        if (attendance != null) attendance.setEnabled(!busy && !assignedServants.isEmpty());
        for (CheckBox box : subjectBoxes) box.setEnabled(!busy);
        if (progress != null) progress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }
}
