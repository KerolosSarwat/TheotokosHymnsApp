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
    private static final int MAROON=Color.rgb(111,3,3), PAGE=Color.rgb(247,247,249);
    private static final int INK=Color.rgb(42,43,48), MUTED=Color.rgb(116,119,128);
    private SupabaseAuthClient api;
    private final List<JSONObject> stages=new ArrayList<>(), servants=new ArrayList<>(), subjects=new ArrayList<>();
    private final List<JSONObject> managers=new ArrayList<>(), stagePermissions=new ArrayList<>(), subjectPermissions=new ArrayList<>();
    private Spinner stageSpinner,servantSpinner,managerSpinner;
    private CheckBox viewStudents,attendance;
    private LinearLayout subjectChecks;
    private final List<CheckBox> subjectBoxes=new ArrayList<>();
    private EditText newStageName;
    private TextView status;
    private Button save;
    private ProgressBar progress;
    private boolean busy;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        User user=DataCache.getInstance(this).getUser();
        if(user==null||!user.isAdmin()) {
            Toast.makeText(this,"هذه الصفحة للمسؤول العام فقط",Toast.LENGTH_LONG).show();
            finish(); return;
        }
        api=new SupabaseAuthClient(this);
        setTitle("إسناد مهام الخدام");
        buildUi();
        load();
    }

    private void buildUi() {
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(PAGE);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16),dp(16),dp(16),dp(28));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout hero=card(MAROON,20);
        hero.addView(label("إدارة الصلاحيات والمسؤوليات",12,Color.rgb(255,220,220),false));
        TextView title=label("إسناد مهام الخدام",23,Color.WHITE,true);
        title.setPadding(0,dp(5),0,dp(5)); hero.addView(title);
        hero.addView(label("حدد مسؤوليات كل خادم داخل المرحلة، وصلاحيات متابعة الطلاب والحضور والدرجات.",13,Color.rgb(255,235,235),false));
        root.addView(hero,params(-1,-2,0,0,0,14));

        LinearLayout addStageCard=card(Color.WHITE,16);
        section(addStageCard,"إضافة مرحلة دراسية","أضف مرحلة جديدة عند الحاجة.");
        newStageName=new EditText(this);
        newStageName.setSingleLine(true);
        newStageName.setHint("اسم المرحلة الجديدة");
        newStageName.setTextSize(14);
        newStageName.setPadding(dp(12),dp(9),dp(12),dp(9));
        newStageName.setBackground(round(Color.rgb(249,248,249),10));
        addStageCard.addView(newStageName,params(-1,dp(50),0,0,0,8));
        Button add=new Button(this); add.setText("إضافة المرحلة");
        add.setTextColor(Color.WHITE); add.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MAROON));
        addStageCard.addView(add,params(-1,dp(48),0,0,0,0));
        add.setOnClickListener(v->createStage());
        root.addView(addStageCard,params(-1,-2,0,0,0,12));

        LinearLayout selectCard=card(Color.WHITE,16);
        section(selectCard,"١. تحديد المرحلة والخادم","اختر المرحلة والخادم الذي تريد ضبط مسؤولياته.");
        addLabel(selectCard,"المرحلة"); stageSpinner=spinner(selectCard);
        addLabel(selectCard,"الخادم"); servantSpinner=spinner(selectCard);
        root.addView(selectCard,params(-1,-2,0,0,0,12));

        LinearLayout permissionCard=card(Color.WHITE,16);
        section(permissionCard,"٢. صلاحيات الخادم","حدد ما يمكن للخادم تنفيذه داخل المرحلة المختارة.");
        viewStudents=choice("يمكنه رؤية طلاب المرحلة");
        attendance=choice("يمكنه تسجيل الحضور");
        permissionCard.addView(viewStudents);
        permissionCard.addView(attendance);
        root.addView(permissionCard,params(-1,-2,0,0,0,12));

        LinearLayout subjectsCard=card(Color.WHITE,16);
        section(subjectsCard,"٣. صلاحيات المواد والدرجات","اختر المواد التي يسمح للخادم بإدخال درجاتها.");
        subjectChecks=new LinearLayout(this);
        subjectChecks.setOrientation(LinearLayout.VERTICAL);
        subjectsCard.addView(subjectChecks);
        root.addView(subjectsCard,params(-1,-2,0,0,0,12));

        LinearLayout managerCard=card(Color.WHITE,16);
        section(managerCard,"٤. أمين المرحلة","حدد الخادم المسؤول عن متابعة المرحلة.");
        managerSpinner=spinner(managerCard);
        root.addView(managerCard,params(-1,-2,0,0,0,12));

        LinearLayout footer=card(Color.WHITE,16);
        status=label("جاري تحميل البيانات...",13,MUTED,false);
        footer.addView(status);
        progress=new ProgressBar(this); progress.setVisibility(View.GONE);
        footer.addView(progress,params(-2,dp(4),0,10,0,0));
        save=new Button(this); save.setText("حفظ المهام والصلاحيات");
        save.setTextColor(Color.WHITE); save.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MAROON));
        save.setTypeface(null,Typeface.BOLD);
        footer.addView(save,params(-1,dp(52),0,12,0,0));
        save.setOnClickListener(v->saveAll());
        root.addView(footer,params(-1,-2,0,0,0,0));

        scroll.addView(root); setContentView(scroll);
    }

    private LinearLayout card(int color,int radius) {
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16),dp(15),dp(16),dp(15));
        box.setBackground(round(color,radius)); box.setElevation(dp(2)); return box;
    }
    private GradientDrawable round(int color,int radius) {
        GradientDrawable bg=new GradientDrawable(); bg.setColor(color); bg.setCornerRadius(dp(radius)); return bg;
    }
    private TextView label(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL)); return t;
    }
    private void section(LinearLayout parent,String title,String subtitle) {
        parent.addView(label(title,17,INK,true));
        TextView sub=label(subtitle,12,MUTED,false); sub.setPadding(0,dp(3),0,dp(12)); parent.addView(sub);
    }
    private void addLabel(LinearLayout parent,String value) {
        TextView t=label(value,13,INK,true); t.setPadding(0,dp(7),0,dp(4)); parent.addView(t);
    }
    private Spinner spinner(LinearLayout parent) {
        Spinner s=new Spinner(this);
        parent.addView(s,params(-1,dp(50),0,0,0,5)); return s;
    }
    private CheckBox choice(String value) {
        CheckBox cb=new CheckBox(this); cb.setText(value); cb.setTextSize(14); cb.setTextColor(INK);
        cb.setPadding(dp(8),dp(8),dp(8),dp(8));
        cb.setButtonTintList(android.content.res.ColorStateList.valueOf(MAROON));
        cb.setBackground(round(Color.rgb(250,249,250),10)); return cb;
    }
    private LinearLayout.LayoutParams params(int w,int h,int l,int t,int r,int b) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);
        p.setMargins(dp(l),dp(t),dp(r),dp(b)); return p;
    }
    private int dp(int v) {return (int)(v*getResources().getDisplayMetrics().density+0.5f);}

    private void load() {
        setBusy(true);
        new Thread(()->{
            try {
                JSONArray a=api.loadManagementStages(),b=api.loadManagementServants();
                JSONArray c=api.loadManagementSubjects(),d=api.loadManagementStageManagers();
                JSONArray e=api.loadManagementStagePermissions(),f=api.loadManagementSubjectPermissions();
                runOnUiThread(()->{
                    copy(a,stages); copy(b,servants); copy(c,subjects);
                    copy(d,managers); copy(e,stagePermissions); copy(f,subjectPermissions);
                    bindSpinners(); renderSelected(); setBusy(false);
                    status.setText("تم تحميل "+stages.size()+" مرحلة و"+servants.size()+" خادم و"+subjects.size()+" مادة.");
                });
            } catch(Exception ex) {
                runOnUiThread(()->{setBusy(false);status.setText("تعذر تحميل البيانات: "+ex.getMessage());});
            }
        }).start();
    }
    private void copy(JSONArray source,List<JSONObject> target) {
        target.clear(); for(int i=0;i<source.length();i++) target.add(source.optJSONObject(i));
    }
    private void bindSpinners() {
        bind(stageSpinner,stages,"name","لا توجد مراحل");
        bind(servantSpinner,servants,"full_name","لا يوجد خدام");
        bind(managerSpinner,servants,"full_name","لا يوجد خدام");
        stageSpinner.setOnItemSelectedListener(listener(this::renderSelected));
        servantSpinner.setOnItemSelectedListener(listener(this::renderSelected));
        managerSpinner.setOnItemSelectedListener(listener(this::renderManager));
    }
    private android.widget.AdapterView.OnItemSelectedListener listener(Runnable action) {
        return new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){action.run();}
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        };
    }
    private void bind(Spinner spinner,List<JSONObject> rows,String key,String empty) {
        List<String> names=new ArrayList<>();
        for(JSONObject row:rows) names.add(row.optString(key,empty));
        if(names.isEmpty()) names.add(empty);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }
    private JSONObject selected(List<JSONObject> rows,Spinner spinner) {
        int i=spinner.getSelectedItemPosition(); return i>=0&&i<rows.size()?rows.get(i):null;
    }
    private void renderSelected() {
        JSONObject stage=selected(stages,stageSpinner),servant=selected(servants,servantSpinner);
        if(stage==null||servant==null)return;
        String sid=stage.optString("id"),vid=servant.optString("id");
        JSONObject permission=find(stagePermissions,"servant_id",vid,"stage_id",sid);
        viewStudents.setChecked(permission!=null&&permission.optBoolean("can_view_students"));
        attendance.setChecked(permission!=null&&permission.optBoolean("can_take_attendance"));
        subjectChecks.removeAllViews(); subjectBoxes.clear();
        for(JSONObject subject:subjects) {
            CheckBox box=choice(subject.optString("name_ar",subject.optString("name")));
            JSONObject p=find(subjectPermissions,"servant_id",vid,"stage_id",sid,"subject_id",subject.optString("id"));
            box.setChecked(p!=null&&p.optBoolean("can_enter_grades")&&p.optBoolean("is_active",true));
            subjectChecks.addView(box,params(-1,-2,0,2,0,2)); subjectBoxes.add(box);
        }
        renderManager();
    }
    private void renderManager() {
        JSONObject stage=selected(stages,stageSpinner); if(stage==null)return;
        String sid=stage.optString("id");
        for(int i=0;i<servants.size();i++) {
            JSONObject m=find(managers,"stage_id",sid);
            if(m!=null&&servants.get(i).optString("id").equals(m.optString("servant_id"))) {
                if(managerSpinner.getSelectedItemPosition()!=i) managerSpinner.setSelection(i);
                return;
            }
        }
    }
    private JSONObject find(List<JSONObject> rows,String... pairs) {
        for(JSONObject row:rows) {
            boolean ok=true;
            for(int i=0;i<pairs.length;i+=2) if(!pairs[i+1].equals(row.optString(pairs[i]))) {ok=false;break;}
            if(ok)return row;
        }
        return null;
    }
    private void createStage() {
        String name=newStageName.getText().toString().trim();
        if(name.isEmpty()){newStageName.setError("اكتب اسم المرحلة");return;}
        setBusy(true);
        new Thread(()->{
            try {
                api.createManagementStage(name);
                runOnUiThread(()->{newStageName.setText("");status.setText("تمت إضافة المرحلة.");load();});
            } catch(Exception ex) {
                runOnUiThread(()->{setBusy(false);status.setText("تعذر إضافة المرحلة: "+ex.getMessage());});
            }
        }).start();
    }
    private void saveAll() {
        JSONObject stage=selected(stages,stageSpinner),servant=selected(servants,servantSpinner);
        JSONObject manager=selected(servants,managerSpinner);
        if(stage==null||servant==null||manager==null){status.setText("اختر مرحلة وخادمًا وأمينًا للمرحلة.");return;}
        String sid=stage.optString("id"),vid=servant.optString("id"),mid=manager.optString("id");
        JSONArray subjectRows=new JSONArray();
        for(int i=0;i<subjects.size();i++) {
            JSONObject row=new JSONObject();
            try {row.put("subject_id",subjects.get(i).optString("id"));row.put("can_enter_grades",subjectBoxes.get(i).isChecked());}
            catch(Exception ignored){}
            subjectRows.put(row);
        }
        setBusy(true);
        new Thread(()->{
            try {
                api.saveManagementStagePermission(vid,sid,viewStudents.isChecked(),attendance.isChecked());
                api.saveManagementSubjectPermissions(vid,sid,subjectRows);
                api.saveManagementStageManager(sid,mid);
                runOnUiThread(()->{setBusy(false);status.setText("تم حفظ المهام والصلاحيات وأمين المرحلة.");load();});
            } catch(Exception ex) {
                runOnUiThread(()->{setBusy(false);status.setText("فشل الحفظ: "+ex.getMessage());});
            }
        }).start();
    }
    private void setBusy(boolean value) {
        busy=value;
        if(save!=null)save.setEnabled(!value);
        if(stageSpinner!=null)stageSpinner.setEnabled(!value);
        if(servantSpinner!=null)servantSpinner.setEnabled(!value);
        if(managerSpinner!=null)managerSpinner.setEnabled(!value);
        if(newStageName!=null)newStageName.setEnabled(!value);
        if(viewStudents!=null)viewStudents.setEnabled(!value);
        if(attendance!=null)attendance.setEnabled(!value);
        for(CheckBox box:subjectBoxes)box.setEnabled(!value);
    }
}
