package com.example.theotokos;

import android.app.TimePickerDialog;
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

public class ClassManagementActivity extends AppCompatActivity {
    private static final int MAROON=Color.rgb(24, 50, 77), PAGE=Color.rgb(247, 244, 236);
    private static final int INK=Color.rgb(38, 52, 66), MUTED=Color.rgb(113, 128, 150);
    private SupabaseAuthClient api;
    private Spinner classSpinner, daySpinner;
    private EditText nameInput;
    private LinearLayout stagesBox, servantsBox;
    private TextView startTime, endTime, status, stagesCount, servantsCount;
    private Button save;
    private ProgressBar progress;
    private final List<JSONObject> classes=new ArrayList<>(), servants=new ArrayList<>();
    private final List<JSONObject> stages=new ArrayList<>();
    private final List<CheckBox> stageChecks=new ArrayList<>(), servantChecks=new ArrayList<>();
    private String start="18:30:00", end="20:00:00";
    private boolean busy=false;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        User user=DataCache.getInstance(this).getUser();
        if(user==null || !user.isAdmin()) {
            Toast.makeText(this,"هذه الصفحة للأدمن فقط",Toast.LENGTH_LONG).show();
            finish(); return;
        }
        api=new SupabaseAuthClient(this);
        if (getSupportActionBar() != null) getSupportActionBar().hide();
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

        LinearLayout hero=card(MAROON,24);
        hero.addView(label("إدارة الفصول الدراسية",12,Color.rgb(232, 217, 184),false));
        TextView title=label("توزيع الخدام على الفصول",25,Color.WHITE,true);
        title.setPadding(0,dp(5),0,dp(5)); hero.addView(title);
        hero.addView(label("اختر الفصل، ثم حدّد المراحل والخدام المسؤولين عنه ومواعيد الاجتماع.",13,Color.rgb(232, 217, 184),false));
        root.addView(hero,params(-1,-2,0,0,0,18));

        LinearLayout summary=new LinearLayout(this);
        summary.setOrientation(LinearLayout.HORIZONTAL);
        summary.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        stagesCount=label("المراحل\n—",14,INK,true);
        servantsCount=label("الخدام المختارون\n—",14,INK,true);
        summary.addView(stat(stagesCount),new LinearLayout.LayoutParams(0,dp(76),1));
        summary.addView(stat(servantsCount),new LinearLayout.LayoutParams(0,dp(76),1));
        root.addView(summary,params(-1,-2,0,0,0,12));

        LinearLayout selectCard=card(Color.WHITE,20);
        section(selectCard,"١. اختيار الفصل","اختر فصلًا موجودًا لتعديل توزيعه، أو اختر إنشاء فصل جديد.");
        classSpinner=new Spinner(this);
        selectCard.addView(classSpinner,params(-1,dp(52),0,4,0,0));
        root.addView(selectCard,params(-1,-2,0,0,0,12));

        LinearLayout nameCard=card(Color.WHITE,16);
        section(nameCard,"٢. بيانات الفصل","اكتب اسمًا واضحًا للفصل.");
        nameInput=new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setTextSize(15);
        nameInput.setTextColor(INK);
        nameInput.setHint("مثال: فصل أولى وثانية ابتدائي");
        nameInput.setPadding(dp(12),dp(10),dp(12),dp(10));
        nameInput.setBackground(round(Color.rgb(249,248,249),10));
        nameCard.addView(nameInput,params(-1,dp(52),0,0,0,0));
        root.addView(nameCard,params(-1,-2,0,0,0,12));

        LinearLayout stagesCard=card(Color.WHITE,16);
        section(stagesCard,"٣. المراحل التابعة للفصل","حدد مرحلة واحدة أو أكثر حسب تقسيم الفصول المعتمد.");
        stagesBox=new LinearLayout(this); stagesBox.setOrientation(LinearLayout.VERTICAL);
        stagesCard.addView(stagesBox);
        root.addView(stagesCard,params(-1,-2,0,0,0,12));

        LinearLayout servantsCard=card(Color.WHITE,16);
        section(servantsCard,"٤. الخدام المسؤولون","يمكن إسناد أكثر من خادم للفصل. جميع حسابات الخدام متاحة للاختيار.");
        servantsBox=new LinearLayout(this); servantsBox.setOrientation(LinearLayout.VERTICAL);
        servantsCard.addView(servantsBox);
        root.addView(servantsCard,params(-1,-2,0,0,0,12));

        LinearLayout scheduleCard=card(Color.WHITE,16);
        section(scheduleCard,"٥. موعد الفصل","حدد يوم الاجتماع ووقت بدايته ونهايته.");
        addLabel(scheduleCard,"يوم الاجتماع");
        daySpinner=new Spinner(this);
        String[] days={"الأحد","الإثنين","الثلاثاء","الأربعاء","الخميس","الجمعة","السبت"};
        daySpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,days));
        scheduleCard.addView(daySpinner,params(-1,dp(50),0,0,0,8));
        LinearLayout timeRow=new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        startTime=actionTime("وقت البداية");
        endTime=actionTime("وقت النهاية");
        timeRow.addView(startTime,new LinearLayout.LayoutParams(0,dp(50),1));
        timeRow.addView(endTime,new LinearLayout.LayoutParams(0,dp(50),1));
        scheduleCard.addView(timeRow);
        root.addView(scheduleCard,params(-1,-2,0,0,0,12));

        LinearLayout footer=card(Color.WHITE,16);
        status=label("جاري تحميل بيانات الفصول...",13,MUTED,false);
        footer.addView(status);
        progress=new ProgressBar(this); progress.setVisibility(View.GONE);
        footer.addView(progress,params(-2,dp(4),0,10,0,0));
        save=new Button(this); save.setText("حفظ توزيع الفصل");
        save.setTextColor(Color.WHITE); save.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MAROON));
        save.setTypeface(null,Typeface.BOLD);
        footer.addView(save,params(-1,dp(52),0,12,0,0));
        save.setOnClickListener(v->saveClass());
        root.addView(footer,params(-1,-2,0,0,0,0));

        scroll.addView(root);
        setContentView(scroll);
    }

    private LinearLayout card(int color,int radius) {
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18),dp(18),dp(18),dp(18));
        box.setBackground(round(color,radius)); box.setElevation(dp(1)); return box;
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
        TextView sub=label(subtitle,12,MUTED,false);
        sub.setPadding(0,dp(3),0,dp(12)); parent.addView(sub);
    }
    private void addLabel(LinearLayout parent,String value) {
        TextView t=label(value,13,INK,true); t.setPadding(0,dp(3),0,dp(5)); parent.addView(t);
    }
    private View stat(TextView value) {
        LinearLayout box=card(Color.WHITE,14); box.addView(value);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(76),1);
        p.setMargins(dp(3),0,dp(3),0); box.setLayoutParams(p); return box;
    }
    private TextView actionTime(String hint) {
        TextView t=label(hint,14,MAROON,true); t.setGravity(Gravity.CENTER);
        t.setBackground(round(Color.rgb(250,242,243),14)); t.setElevation(dp(1));
        t.setOnClickListener(v->pickTime(t==startTime)); return t;
    }
    private LinearLayout.LayoutParams params(int w,int h,int l,int t,int r,int b) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);
        p.setMargins(dp(l),dp(t),dp(r),dp(b)); return p;
    }
    private int dp(int v) {return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private String displayTime(String value) {
        if (value == null) return "--:--";
        String normalized = value.trim();
        if (normalized.isEmpty()) return "--:--";
        String[] parts = normalized.split(":");
        if (parts.length < 2) return normalized;
        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return normalized;
            return String.format(Locale.US, "%02d:%02d", hour, minute);
        } catch (NumberFormatException e) {
            return normalized;
        }
    }

    private String safeTime(String value, String fallback) {
        if (value == null) return fallback;
        String normalized = value.trim();
        if (normalized.isEmpty() || "null".equalsIgnoreCase(normalized)) return fallback;
        String[] parts = normalized.split(":");
        if (parts.length < 2) return fallback;
        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return fallback;
            return String.format(Locale.US, "%02d:%02d:00", hour, minute);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void refreshTimes() {
        start = safeTime(start, "18:30:00");
        end = safeTime(end, "20:00:00");
        startTime.setText("البداية: " + displayTime(start));
        endTime.setText("النهاية: " + displayTime(end));
    }

    private void pickTime(boolean isStart) {
        String current = safeTime(isStart ? start : end, isStart ? "18:30:00" : "20:00:00");
        String[] parts = current.split(":");
        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);
        new TimePickerDialog(this, (view, h, m) -> {
            String value = String.format(Locale.US, "%02d:%02d:00", h, m);
            if (isStart) start = value; else end = value;
            refreshTimes();
        }, hour, minute, true).show();
    }

    private void load() {
        setBusy(true);
        new Thread(()->{
            try {
                JSONArray classRows=api.loadAdminClasses(), servantRows=api.loadAdminServants(), stageRows=api.loadAdminStages();
                List<JSONObject> c=new ArrayList<>(),s=new ArrayList<>(),st=new ArrayList<>();
                for(int i=0;i<classRows.length();i++) c.add(classRows.getJSONObject(i));
                for(int i=0;i<servantRows.length();i++) s.add(servantRows.getJSONObject(i));
                for(int i=0;i<stageRows.length();i++) {
                    JSONObject stage=stageRows.optJSONObject(i);
                    if(stage==null) continue;
                    String stageId=stage.optString("id","").trim();
                    String stageName=stage.optString("name","").trim();
                    if(!stageId.isEmpty()&&!stageName.isEmpty()) st.add(stage);
                }
                runOnUiThread(()->{
                    classes.clear(); classes.addAll(c); servants.clear(); servants.addAll(s);
                    stages.clear(); stages.addAll(st);
                    List<String> names=new ArrayList<>(); names.add("＋ إنشاء فصل جديد");
                    for(JSONObject row:classes) names.add(row.optString("name","فصل"));
                    classSpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));
                    classSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
                        public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){bindSelected(pos);}
                        public void onNothingSelected(android.widget.AdapterView<?> p){}
                    });
                    bindSelected(0); setBusy(false);
                    status.setText("تم تحميل "+classes.size()+" فصل و"+servants.size()+" خادم و"+stages.size()+" مرحلة.");
                });
            } catch(Exception e) {
                runOnUiThread(()->{setBusy(false);status.setText("تعذر تحميل البيانات: "+e.getMessage());});
            }
        }).start();
    }

    private void bindSelected(int pos) {
        JSONObject row=(pos>0&&pos<=classes.size())?classes.get(pos-1):null;
        nameInput.setText(row==null?"":row.optString("name",""));
        start=row==null?"18:30:00":safeTime(row.optString("starts_at_local", null),"18:30:00");
        end=row==null?"20:00:00":safeTime(row.optString("ends_at_local", null),"20:00:00");
        refreshTimes();
        daySpinner.setSelection(row==null?6:Math.max(0,Math.min(6,row.optInt("weekday",6))));
        JSONArray assignedStages=row==null?new JSONArray():row.optJSONArray("stage_ids");
        JSONArray assignedServants=row==null?new JSONArray():row.optJSONArray("servant_ids");
        stagesBox.removeAllViews(); stageChecks.clear();
        for(JSONObject stage:stages) {
            String stageId=stage.optString("id","");
            String stageName=stage.optString("name","مرحلة");
            CheckBox cb=choice(stageName,contains(assignedStages,stageId),true);
            stagesBox.addView(cb,params(-1,-2,0,2,0,2)); stageChecks.add(cb);
        }
        servantsBox.removeAllViews(); servantChecks.clear();
        for(JSONObject servant:servants) {
            String name=servant.optString("full_name","خادم");
            CheckBox cb=choice(name,contains(assignedServants,servant.optString("id")),true);
            servantsBox.addView(cb,params(-1,-2,0,2,0,2)); servantChecks.add(cb);
        }
        updateCounts();
    }

    private CheckBox choice(String title,boolean checked,boolean enabled) {
        CheckBox cb=new CheckBox(this); cb.setText(title); cb.setTextSize(14);
        cb.setTextColor(enabled?INK:MUTED); cb.setMinHeight(dp(52)); cb.setPadding(dp(12),dp(8),dp(12),dp(8));
        cb.setButtonTintList(android.content.res.ColorStateList.valueOf(MAROON));
        cb.setChecked(checked); cb.setEnabled(enabled);
        cb.setBackground(round(checked?Color.rgb(252,241,242):Color.rgb(248,248,249),13));
        cb.setOnCheckedChangeListener((button,isChecked)->updateCounts());
        return cb;
    }
    private void updateCounts() {
        int selectedStages=0,selectedServants=0;
        for(CheckBox cb:stageChecks) if(cb.isChecked()) selectedStages++;
        for(CheckBox cb:servantChecks) if(cb.isChecked()) selectedServants++;
        if(stagesCount!=null) stagesCount.setText("المراحل المختارة\n"+selectedStages);
        if(servantsCount!=null) servantsCount.setText("الخدام المختارون\n"+selectedServants);
    }
    private boolean contains(JSONArray a,String value) {
        if(a==null)return false;
        for(int i=0;i<a.length();i++)if(value.equals(a.optString(i)))return true;
        return false;
    }

    private void saveClass() {
        if(busy)return;
        String name=nameInput.getText().toString().trim();
        if(name.isEmpty()){nameInput.setError("اكتب اسم الفصل");return;}
        JSONArray selectedStages=new JSONArray(),selectedServants=new JSONArray();
        for(int i=0;i<stages.size();i++) {
            if(stageChecks.get(i).isChecked()) selectedStages.put(stages.get(i).optString("id"));
        }
        for(int i=0;i<servants.size();i++) if(servantChecks.get(i).isChecked()) selectedServants.put(servants.get(i).optString("id"));
        if(selectedStages.length()==0){status.setText("اختر مرحلة واحدة على الأقل.");return;}
        if(end.compareTo(start)<=0){status.setText("وقت النهاية يجب أن يكون بعد البداية.");return;}
        int pos=classSpinner.getSelectedItemPosition();
        JSONObject existing=(pos>0&&pos<=classes.size())?classes.get(pos-1):null;
        JSONObject payload=new JSONObject();
        try {
            payload.put("p_class_id",existing==null?JSONObject.NULL:existing.optString("id"));
            payload.put("p_name",name); payload.put("p_stage_ids",selectedStages);
            payload.put("p_servant_ids",selectedServants);
            payload.put("p_weekday",daySpinner.getSelectedItemPosition());
            payload.put("p_starts_at",start); payload.put("p_ends_at",end);
        } catch(Exception e){status.setText(e.getMessage());return;}
        setBusy(true);
        new Thread(()->{
            try {
                api.saveAdminClass(payload);
                runOnUiThread(()->{
                    setBusy(false); status.setText("تم حفظ الفصل وتوزيع الخدام والمواعيد بنجاح.");
                    Toast.makeText(this,"تم حفظ التوزيع",Toast.LENGTH_SHORT).show(); load();
                });
            } catch(Exception e) {
                runOnUiThread(()->{setBusy(false);status.setText("فشل الحفظ: "+e.getMessage());});
            }
        }).start();
    }

    private void setBusy(boolean value) {
        busy=value;
        if(progress!=null) progress.setVisibility(value?View.VISIBLE:View.GONE);
        if(save!=null) save.setEnabled(!value);
        if(classSpinner!=null) classSpinner.setEnabled(!value);
        if(nameInput!=null) nameInput.setEnabled(!value);
        if(daySpinner!=null) daySpinner.setEnabled(!value);
        if(startTime!=null) startTime.setEnabled(!value);
        if(endTime!=null) endTime.setEnabled(!value);
        for(CheckBox cb:stageChecks) cb.setEnabled(!value);
        for(CheckBox cb:servantChecks) cb.setEnabled(!value);
    }
}
