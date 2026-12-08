package com.example.theotokos;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

public class AdminManagementActivity extends AppCompatActivity {
    private SupabaseAuthClient api;
    private final List<JSONObject> stages = new ArrayList<>();
    private final List<JSONObject> servants = new ArrayList<>();
    private final List<JSONObject> subjects = new ArrayList<>();
    private final List<JSONObject> managers = new ArrayList<>();
    private final List<JSONObject> stagePermissions = new ArrayList<>();
    private final List<JSONObject> subjectPermissions = new ArrayList<>();
    private Spinner stageSpinner, servantSpinner, managerSpinner;
    private CheckBox viewStudents, attendance;
    private LinearLayout subjectChecks;
    private final List<CheckBox> subjectBoxes = new ArrayList<>();
    private EditText newStageName;
    private TextView status;
    private Button save;
    private boolean busy;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        User user = DataCache.getInstance(this).getUser();
        if (user == null || !user.isAdmin()) {
            Toast.makeText(this, "هذه الصفحة للمسؤول العام فقط", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        api = new SupabaseAuthClient(this);
        setTitle("إدارة المراحل والخدام والصلاحيات");
        buildUi();
        load();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(28));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scroll.addView(root);

        heading(root, "إضافة مرحلة دراسية");
        newStageName = new EditText(this);
        newStageName.setSingleLine(true);
        newStageName.setHint("اسم المرحلة الجديدة");
        root.addView(newStageName, match());
        Button add = new Button(this);
        add.setText("إضافة المرحلة");
        root.addView(add, match());
        add.setOnClickListener(v -> createStage());

        heading(root, "اختيار المرحلة");
        stageSpinner = spinner(root);
        heading(root, "اختيار الخادم");
        servantSpinner = spinner(root);
        heading(root, "أمين المرحلة");
        managerSpinner = spinner(root);

        heading(root, "صلاحيات الخادم في المرحلة");
        viewStudents = new CheckBox(this);
        viewStudents.setText("يمكنه رؤية طلاب المرحلة");
        root.addView(viewStudents);
        attendance = new CheckBox(this);
        attendance.setText("يمكنه تسجيل الحضور");
        root.addView(attendance);

        heading(root, "صلاحيات تسجيل درجات المواد");
        subjectChecks = new LinearLayout(this);
        subjectChecks.setOrientation(LinearLayout.VERTICAL);
        root.addView(subjectChecks);

        save = new Button(this);
        save.setText("حفظ الصلاحيات وأمين المرحلة");
        root.addView(save, match());
        save.setOnClickListener(v -> saveAll());

        status = new TextView(this);
        status.setTextSize(14);
        status.setPadding(0, dp(14), 0, dp(8));
        root.addView(status);
        setContentView(scroll);
    }

    private void heading(LinearLayout parent, String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(17);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, dp(18), 0, dp(7));
        parent.addView(t);
    }
    private Spinner spinner(LinearLayout parent) {
        Spinner s = new Spinner(this);
        parent.addView(s, match());
        return s;
    }
    private LinearLayout.LayoutParams match() {
        return new LinearLayout.LayoutParams(-1, dp(50));
    }
    private int dp(int value) {
        return (int)(value * getResources().getDisplayMetrics().density + .5f);
    }

    private void load() {
        setBusy(true);
        new Thread(() -> {
            try {
                JSONArray a=api.loadManagementStages(), b=api.loadManagementServants();
                JSONArray c=api.loadManagementSubjects(), d=api.loadManagementStageManagers();
                JSONArray e=api.loadManagementStagePermissions(), f=api.loadManagementSubjectPermissions();
                runOnUiThread(() -> {
                    copy(a,stages); copy(b,servants); copy(c,subjects);
                    copy(d,managers); copy(e,stagePermissions); copy(f,subjectPermissions);
                    bindSpinners();
                    renderSelected();
                    setBusy(false);
                    status.setText("تم تحميل المراحل والخدام والمواد والصلاحيات.");
                });
            } catch(Exception ex) {
                runOnUiThread(() -> { setBusy(false); status.setText("تعذر تحميل البيانات: "+ex.getMessage()); });
            }
        }).start();
    }
    private void copy(JSONArray source,List<JSONObject> target) {
        target.clear();
        for(int i=0;i<source.length();i++) target.add(source.optJSONObject(i));
    }
    private void bindSpinners() {
        bind(stageSpinner, stages, "name", "لا توجد مراحل");
        bind(servantSpinner, servants, "full_name", "لا يوجد خدام");
        bind(managerSpinner, servants, "full_name", "لا يوجد خدام");
        stageSpinner.setOnItemSelectedListener(listener(this::renderSelected));
        servantSpinner.setOnItemSelectedListener(listener(this::renderSelected));
        managerSpinner.setOnItemSelectedListener(listener(this::renderManager));
    }
    private android.widget.AdapterView.OnItemSelectedListener listener(Runnable action) {
        return new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v,int pos,long id){action.run();}
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        };
    }
    private void bind(Spinner s,List<JSONObject> rows,String key,String empty) {
        List<String> names=new ArrayList<>();
        for(JSONObject row:rows) names.add(row.optString(key,empty));
        if(names.isEmpty()) names.add(empty);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(adapter);
    }
    private JSONObject selected(List<JSONObject> rows,Spinner spinner) {
        int i=spinner.getSelectedItemPosition();
        return i>=0 && i<rows.size()?rows.get(i):null;
    }
    private void renderSelected() {
        JSONObject stage=selected(stages,stageSpinner), servant=selected(servants,servantSpinner);
        if(stage==null || servant==null) return;
        String sid=stage.optString("id"), vid=servant.optString("id");
        JSONObject permission=find(stagePermissions,"servant_id",vid,"stage_id",sid);
        viewStudents.setChecked(permission!=null && permission.optBoolean("can_view_students"));
        attendance.setChecked(permission!=null && permission.optBoolean("can_take_attendance"));
        subjectChecks.removeAllViews(); subjectBoxes.clear();
        for(JSONObject subject:subjects) {
            CheckBox box=new CheckBox(this);
            String name=subject.optString("name_ar",subject.optString("name"));
            box.setText(name);
            JSONObject p=find(subjectPermissions,"servant_id",vid,"stage_id",sid,"subject_id",subject.optString("id"));
            box.setChecked(p!=null && p.optBoolean("can_enter_grades") && p.optBoolean("is_active",true));
            subjectChecks.addView(box); subjectBoxes.add(box);
        }
        renderManager();
    }
    private void renderManager() {
        JSONObject stage=selected(stages,stageSpinner);
        if(stage==null) return;
        String sid=stage.optString("id");
        for(int i=0;i<servants.size();i++) {
            JSONObject m=find(managers,"stage_id",sid);
            if(m!=null && servants.get(i).optString("id").equals(m.optString("servant_id"))) {
                if(managerSpinner.getSelectedItemPosition()!=i) managerSpinner.setSelection(i);
                return;
            }
        }
    }
    private JSONObject find(List<JSONObject> rows,String... pairs) {
        for(JSONObject row:rows) {
            boolean ok=true;
            for(int i=0;i<pairs.length;i+=2) if(!pairs[i+1].equals(row.optString(pairs[i]))) {ok=false;break;}
            if(ok) return row;
        }
        return null;
    }
    private void createStage() {
        String name=newStageName.getText().toString().trim();
        if(name.isEmpty()) {newStageName.setError("اكتب اسم المرحلة");return;}
        setBusy(true);
        new Thread(() -> {
            try { api.createManagementStage(name); runOnUiThread(() -> {newStageName.setText(""); status.setText("تمت إضافة المرحلة."); load();});}
            catch(Exception ex){runOnUiThread(()->{setBusy(false);status.setText("تعذر إضافة المرحلة: "+ex.getMessage());});}
        }).start();
    }
    private void saveAll() {
        JSONObject stage=selected(stages,stageSpinner), servant=selected(servants,servantSpinner);
        JSONObject manager=selected(servants,managerSpinner);
        if(stage==null || servant==null || manager==null) {status.setText("اختر مرحلة وخادمًا وأمينًا للمرحلة.");return;}
        String sid=stage.optString("id"), vid=servant.optString("id"), mid=manager.optString("id");
        JSONArray subjectRows=new JSONArray();
        for(int i=0;i<subjects.size();i++) {
            JSONObject row=new JSONObject();
            try {row.put("subject_id",subjects.get(i).optString("id"));row.put("can_enter_grades",subjectBoxes.get(i).isChecked());}
            catch(Exception ignored){}
            subjectRows.put(row);
        }
        setBusy(true);
        new Thread(() -> {
            try {
                api.saveManagementStagePermission(vid,sid,viewStudents.isChecked(),attendance.isChecked());
                api.saveManagementSubjectPermissions(vid,sid,subjectRows);
                api.saveManagementStageManager(sid,mid);
                runOnUiThread(() -> {setBusy(false);status.setText("تم حفظ الصلاحيات وتعيين أمين المرحلة.");load();});
            } catch(Exception ex) {
                runOnUiThread(() -> {setBusy(false);status.setText("فشل الحفظ: "+ex.getMessage());});
            }
        }).start();
    }
    private void setBusy(boolean value) {
        busy=value;
        if(save!=null) save.setEnabled(!value);
        if(stageSpinner!=null) stageSpinner.setEnabled(!value);
        if(servantSpinner!=null) servantSpinner.setEnabled(!value);
        if(managerSpinner!=null) managerSpinner.setEnabled(!value);
    }
}
