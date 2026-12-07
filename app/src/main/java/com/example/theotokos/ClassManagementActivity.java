package com.example.theotokos;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

public class ClassManagementActivity extends AppCompatActivity {
    private SupabaseAuthClient api;
    private Spinner classSpinner, daySpinner;
    private EditText nameInput;
    private LinearLayout stagesBox, servantsBox;
    private TextView startTime, endTime, status;
    private Button save;
    private ProgressBar progress;
    private final List<JSONObject> classes=new ArrayList<>(), servants=new ArrayList<>();
    private final List<String> stages=new ArrayList<>();
    private final List<CheckBox> stageChecks=new ArrayList<>(), servantChecks=new ArrayList<>();
    private String start="18:30:00", end="20:00:00";
    private boolean busy=false, binding=false;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        User user=DataCache.getInstance(this).getUser();
        if(user==null || !user.isAdmin()){ Toast.makeText(this,"هذه الصفحة للأدمن فقط",Toast.LENGTH_LONG).show(); finish(); return; }
        api=new SupabaseAuthClient(this);
        setTitle("إدارة الفصول والمواعيد");
        buildUi();
        load();
    }

    private void buildUi(){
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(18),dp(18),dp(18),dp(28)); root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        addLabel(root,"اختيار فصل للتعديل أو إنشاء فصل جديد");
        classSpinner=new Spinner(this); root.addView(classSpinner);
        nameInput=new EditText(this); nameInput.setSingleLine(true); nameInput.setHint("اسم الفصل"); root.addView(nameInput);
        addLabel(root,"المراحل التابعة للفصل"); stagesBox=new LinearLayout(this); stagesBox.setOrientation(1); root.addView(stagesBox);
        addLabel(root,"الخدام المسؤولون عن الفصل"); servantsBox=new LinearLayout(this); servantsBox.setOrientation(1); root.addView(servantsBox);
        addLabel(root,"يوم الحصة"); daySpinner=new Spinner(this);
        String[] days={"الأحد","الإثنين","الثلاثاء","الأربعاء","الخميس","الجمعة","السبت"};
        daySpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,days)); root.addView(daySpinner);
        addLabel(root,"بداية الحصة"); startTime=new TextView(this); startTime.setPadding(dp(12),dp(12),dp(12),dp(12)); startTime.setTextSize(18); startTime.setOnClickListener(v->pickTime(true)); root.addView(startTime);
        addLabel(root,"نهاية الحصة"); endTime=new TextView(this); endTime.setPadding(dp(12),dp(12),dp(12),dp(12)); endTime.setTextSize(18); endTime.setOnClickListener(v->pickTime(false)); root.addView(endTime); refreshTimes();
        status=new TextView(this); root.addView(status);
        progress=new ProgressBar(this); progress.setVisibility(View.GONE); root.addView(progress);
        save=new Button(this); save.setText("حفظ بيانات الفصل"); root.addView(save); save.setOnClickListener(v->saveClass());
        scroll.addView(root); setContentView(scroll);
    }

    private void addLabel(LinearLayout parent,String value){ TextView t=new TextView(this); t.setText(value); t.setTextSize(16); t.setTypeface(null,1); t.setPadding(0,dp(16),0,dp(6)); parent.addView(t); }
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private void refreshTimes(){startTime.setText("الوقت: "+start.substring(0,5));endTime.setText("الوقت: "+end.substring(0,5));}
    private void pickTime(boolean isStart){
        String current=isStart?start:end; String[] p=current.split(":");
        new TimePickerDialog(this,(view,h,m)->{String value=String.format(Locale.US,"%02d:%02d:00",h,m);if(isStart)start=value;else end=value;refreshTimes();},Integer.parseInt(p[0]),Integer.parseInt(p[1]),true).show();
    }

    private void load(){
        setBusy(true);
        new Thread(()->{
            try{
                JSONArray classRows=api.loadAdminClasses(), servantRows=api.loadAdminServants(), stageRows=api.loadAdminStages();
                List<JSONObject> c=new ArrayList<>(),s=new ArrayList<>(); Set<String> st=new TreeSet<>();
                for(int i=0;i<classRows.length();i++)c.add(classRows.getJSONObject(i));
                for(int i=0;i<servantRows.length();i++)s.add(servantRows.getJSONObject(i));
                for(int i=0;i<stageRows.length();i++){String v=stageRows.getJSONObject(i).optString("level","").trim();if(!v.isEmpty()&&!"null".equals(v))st.add(v);}
                runOnUiThread(()->{
                    classes.clear();classes.addAll(c);servants.clear();servants.addAll(s);stages.clear();stages.addAll(st);
                    List<String> labels=new ArrayList<>();labels.add("＋ إنشاء فصل جديد");
                    for(JSONObject row:classes)labels.add(row.optString("name","فصل"));
                    classSpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));
                    classSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
                        public void onItemSelected(AdapterView<?> p,View v,int pos,long id){bindSelected(pos);}
                        public void onNothingSelected(AdapterView<?> p){}
                    });
                    bindSelected(0);setBusy(false);status.setText("تم تحميل الفصول والخدام والمراحل من Supabase.");
                });
            }catch(Exception e){runOnUiThread(()->{setBusy(false);status.setText("تعذر تحميل البيانات: "+e.getMessage());});}
        }).start();
    }

    private void bindSelected(int pos){
        binding=true; JSONObject row=(pos>0&&pos<=classes.size())?classes.get(pos-1):null;
        nameInput.setText(row==null?"":row.optString("name",""));
        start=row==null?"18:30:00":row.optString("starts_at_local","18:30:00");
        end=row==null?"20:00:00":row.optString("ends_at_local","20:00:00");refreshTimes();
        daySpinner.setSelection(row==null?6:Math.max(0,Math.min(6,row.optInt("weekday",6))));
        JSONArray assignedStages=row==null?new JSONArray():row.optJSONArray("stages");
        JSONArray assignedServants=row==null?new JSONArray():row.optJSONArray("servant_ids");
        stagesBox.removeAllViews();stageChecks.clear();
        for(String stage:stages){CheckBox cb=new CheckBox(this);cb.setText(stage);cb.setChecked(contains(assignedStages,stage));stagesBox.addView(cb);stageChecks.add(cb);}
        servantsBox.removeAllViews();servantChecks.clear();
        for(JSONObject servant:servants){String id=servant.optString("id");CheckBox cb=new CheckBox(this);cb.setText(servant.optString("full_name","خادم"));cb.setChecked(contains(assignedServants,id));if(!servant.optBoolean("is_active",false))cb.setEnabled(false);servantsBox.addView(cb);servantChecks.add(cb);}
        binding=false;
    }
    private boolean contains(JSONArray a,String value){if(a==null)return false;for(int i=0;i<a.length();i++)if(value.equals(a.optString(i)))return true;return false;}

    private void saveClass(){
        if(busy)return;
        String name=nameInput.getText().toString().trim();if(name.isEmpty()){nameInput.setError("اكتب اسم الفصل");return;}
        JSONArray selectedStages=new JSONArray(), selectedServants=new JSONArray();
        for(int i=0;i<stages.size();i++)if(stageChecks.get(i).isChecked())selectedStages.put(stages.get(i));
        for(int i=0;i<servants.size();i++)if(servantChecks.get(i).isChecked())selectedServants.put(servants.get(i).optString("id"));
        if(selectedStages.length()==0){status.setText("اختر مرحلة واحدة على الأقل.");return;}
        if(end.compareTo(start)<=0){status.setText("وقت النهاية يجب أن يكون بعد البداية.");return;}
        int pos=classSpinner.getSelectedItemPosition();JSONObject existing=(pos>0&&pos<=classes.size())?classes.get(pos-1):null;
        JSONObject payload=new JSONObject();
        try{
            payload.put("p_class_id",existing==null?JSONObject.NULL:existing.optString("id"));
            payload.put("p_name",name);payload.put("p_stages",selectedStages);payload.put("p_servant_ids",selectedServants);
            payload.put("p_weekday",daySpinner.getSelectedItemPosition());payload.put("p_starts_at",start);payload.put("p_ends_at",end);
        }catch(Exception e){status.setText(e.getMessage());return;}
        setBusy(true);
        new Thread(()->{try{api.saveAdminClass(payload);runOnUiThread(()->{setBusy(false);status.setText("تم حفظ الفصل والخدام والموعد بنجاح.");Toast.makeText(this,"تم الحفظ",Toast.LENGTH_SHORT).show();load();});}
        catch(Exception e){runOnUiThread(()->{setBusy(false);status.setText("فشل الحفظ: "+e.getMessage());});}}).start();
    }
    private void setBusy(boolean v){busy=v;progress.setVisibility(v?View.VISIBLE:View.GONE);save.setEnabled(!v);classSpinner.setEnabled(!v);}
}
