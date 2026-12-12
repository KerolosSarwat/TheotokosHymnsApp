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
 private static final int MAROON=Color.rgb(111,3,3),PAGE=Color.rgb(247,247,249),INK=Color.rgb(42,43,48),MUTED=Color.rgb(116,119,128);
 private SupabaseAuthClient api;
 private final List<JSONObject> classes=new ArrayList<>(),servants=new ArrayList<>(),subjects=new ArrayList<>(),permissions=new ArrayList<>(),subjectPermissions=new ArrayList<>(),managers=new ArrayList<>(),assignedServants=new ArrayList<>();
 private Spinner classSpinner,servantSpinner,managerSpinner;
 private CheckBox viewStudents,attendance;
 private LinearLayout subjectChecks;
 private final List<CheckBox> subjectBoxes=new ArrayList<>();
 private TextView status; private Button save; private ProgressBar progress; private boolean binding=false;
 @Override protected void onCreate(Bundle state){super.onCreate(state);User u=DataCache.getInstance(this).getUser();if(u==null||!u.isAdmin()){Toast.makeText(this,"هذه الصفحة للمسؤول العام فقط",Toast.LENGTH_LONG).show();finish();return;}api=new SupabaseAuthClient(this);setTitle("إسناد مهام الخدام");buildUi();load();}
 private void buildUi(){
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(PAGE);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(16),dp(16),dp(28));root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  LinearLayout hero=card(MAROON,20);hero.addView(label("إدارة مسؤوليات الخدمة",12,Color.rgb(255,220,220),false));TextView title=label("إسناد مهام الخدام",23,Color.WHITE,true);title.setPadding(0,dp(5),0,dp(5));hero.addView(title);hero.addView(label("اختر الفصل أولًا؛ ستظهر لك حسابات الخدام المسندين لهذا الفصل فقط.",13,Color.rgb(255,235,235),false));root.addView(hero,params(-1,-2,0,0,0,14));
  LinearLayout choose=card(Color.WHITE,16);section(choose,"١. اختيار الفصل والخادم","تُدار صلاحيات كل خادم بصورة مستقلة داخل كل فصل.");addLabel(choose,"الفصل");classSpinner=spinner(choose);addLabel(choose,"خدام الفصل");servantSpinner=spinner(choose);root.addView(choose,params(-1,-2,0,0,0,12));
  LinearLayout perms=card(Color.WHITE,16);section(perms,"٢. صلاحيات الفصل","حدد صلاحيات الخادم في هذا الفصل فقط.");viewStudents=choice("يمكنه رؤية طلاب الفصل");attendance=choice("يمكنه تسجيل الحضور في الفصل");perms.addView(viewStudents);perms.addView(attendance);root.addView(perms,params(-1,-2,0,0,0,12));
  LinearLayout subs=card(Color.WHITE,16);section(subs,"٣. المواد والدرجات","اختر المواد التي يسمح للخادم بإدخال درجاتها في هذا الفصل.");subjectChecks=new LinearLayout(this);subjectChecks.setOrientation(LinearLayout.VERTICAL);subs.addView(subjectChecks);root.addView(subs,params(-1,-2,0,0,0,12));
  LinearLayout mgr=card(Color.WHITE,16);section(mgr,"٤. أمين الفصل","اختر أمينًا من خدام الفصل المحدد.");managerSpinner=spinner(mgr);root.addView(mgr,params(-1,-2,0,0,0,12));
  LinearLayout foot=card(Color.WHITE,16);status=label("جاري تحميل البيانات...",13,MUTED,false);foot.addView(status);progress=new ProgressBar(this);progress.setVisibility(View.GONE);foot.addView(progress,params(-2,dp(4),0,10,0,0));save=new Button(this);save.setText("حفظ صلاحيات الفصل");save.setTextColor(Color.WHITE);save.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MAROON));save.setTypeface(null,Typeface.BOLD);foot.addView(save,params(-1,dp(52),0,12,0,0));save.setOnClickListener(v->saveAll());root.addView(foot,params(-1,-2,0,0,0,0));scroll.addView(root);setContentView(scroll);
 }
 private LinearLayout card(int color,int radius){LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);b.setPadding(dp(16),dp(15),dp(16),dp(15));b.setBackground(round(color,radius));b.setElevation(dp(2));return b;}
 private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));return t;}
 private void section(LinearLayout p,String h,String sub){p.addView(label(h,17,INK,true));TextView t=label(sub,12,MUTED,false);t.setPadding(0,dp(3),0,dp(12));p.addView(t);}
 private void addLabel(LinearLayout p,String s){TextView t=label(s,13,INK,true);t.setPadding(0,dp(7),0,dp(4));p.addView(t);}
 private Spinner spinner(LinearLayout p){Spinner s=new Spinner(this);p.addView(s,params(-1,dp(50),0,0,0,5));return s;}
 private CheckBox choice(String s){CheckBox c=new CheckBox(this);c.setText(s);c.setTextSize(14);c.setTextColor(INK);c.setPadding(dp(8),dp(8),dp(8),dp(8));c.setButtonTintList(android.content.res.ColorStateList.valueOf(MAROON));c.setBackground(round(Color.rgb(250,249,250),10));return c;}
 private LinearLayout.LayoutParams params(int w,int h,int l,int t,int r,int b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);p.setMargins(dp(l),dp(t),dp(r),dp(b));return p;}
 private int dp(int v){return(int)(v*getResources().getDisplayMetrics().density+0.5f);}
 private void load(){setBusy(true);new Thread(()->{try{JSONArray c=api.loadAdminClasses(),s=api.loadManagementServants(),sub=api.loadManagementSubjects(),p=api.loadClassServantPermissions(),sp=api.loadClassSubjectPermissions(),m=api.loadClassManagers();runOnUiThread(()->{copy(c,classes);copy(s,servants);copy(sub,subjects);copy(p,permissions);copy(sp,subjectPermissions);copy(m,managers);binding=true;List<String> names=new ArrayList<>();for(JSONObject x:classes)names.add(x.optString("name","فصل"));setAdapter(classSpinner,names,"لا توجد فصول");classSpinner.setOnItemSelectedListener(listener(this::renderClass));servantSpinner.setOnItemSelectedListener(listener(this::renderSelected));binding=false;renderClass();setBusy(false);status.setText("تم تحميل "+classes.size()+" فصل و"+servants.size()+" خادم.");});}catch(Exception e){runOnUiThread(()->{setBusy(false);status.setText("تعذر تحميل البيانات: "+e.getMessage());});}}).start();}
 private void copy(JSONArray a,List<JSONObject> out){out.clear();for(int i=0;i<a.length();i++)if(a.optJSONObject(i)!=null)out.add(a.optJSONObject(i));}
 private android.widget.AdapterView.OnItemSelectedListener listener(Runnable r){return new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){if(!binding)r.run();}public void onNothingSelected(android.widget.AdapterView<?> p){}};}
 private void setAdapter(Spinner s,List<String> names,String empty){if(names.isEmpty())names.add(empty);ArrayAdapter<String>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
 private JSONObject selected(List<JSONObject> a,Spinner s){int i=s.getSelectedItemPosition();return i>=0&&i<a.size()?a.get(i):null;}
 private JSONObject selectedClass(){return selected(classes,classSpinner);}
 private void renderClass(){JSONObject c=selectedClass();assignedServants.clear();if(c!=null){JSONArray ids=c.optJSONArray("servant_ids");if(ids!=null)for(int i=0;i<ids.length();i++){String id=ids.optString(i);for(JSONObject s:servants)if(id.equals(s.optString("id")))assignedServants.add(s);}}
  binding=true;List<String> names=new ArrayList<>();for(JSONObject s:assignedServants)names.add(s.optString("full_name","خادم"));setAdapter(servantSpinner,new ArrayList<>(names),"لا يوجد خدام مسندون لهذا الفصل");setAdapter(managerSpinner,new ArrayList<>(names),"لا يوجد خدام للفصل");binding=false;
  if(c==null||assignedServants.isEmpty()){viewStudents.setChecked(false);attendance.setChecked(false);subjectChecks.removeAllViews();subjectBoxes.clear();status.setText("لا يوجد خدام مسندون إلى الفصل المختار. أضف الخدام أولًا من شاشة توزيع الخدام على الفصول.");return;}renderSelected();
 }
 private void renderSelected(){JSONObject c=selectedClass(),s=selected(assignedServants,servantSpinner);if(c==null||s==null)return;String cid=c.optString("id"),sid=s.optString("id");JSONObject p=find(permissions,"class_id",cid,"servant_id",sid);viewStudents.setChecked(p!=null&&p.optBoolean("can_view_students"));attendance.setChecked(p!=null&&p.optBoolean("can_take_attendance"));subjectChecks.removeAllViews();subjectBoxes.clear();for(JSONObject sub:subjects){CheckBox b=choice(sub.optString("name_ar",sub.optString("name")));JSONObject sp=find(subjectPermissions,"class_id",cid,"servant_id",sid,"subject_id",sub.optString("id"));b.setChecked(sp!=null&&sp.optBoolean("can_enter_grades"));subjectChecks.addView(b,params(-1,-2,0,2,0,2));subjectBoxes.add(b);}JSONObject m=find(managers,"class_id",cid);if(m!=null){for(int i=0;i<assignedServants.size();i++)if(assignedServants.get(i).optString("id").equals(m.optString("servant_id"))){managerSpinner.setSelection(i);break;}}else managerSpinner.setSelection(0);}
 private JSONObject find(List<JSONObject> rows,String... pairs){for(JSONObject row:rows){boolean ok=true;for(int i=0;i<pairs.length;i+=2)if(!pairs[i+1].equals(row.optString(pairs[i]))){ok=false;break;}if(ok)return row;}return null;}
 private void saveAll(){JSONObject c=selectedClass(),s=selected(assignedServants,servantSpinner),m=selected(assignedServants,managerSpinner);if(c==null||s==null||m==null){status.setText("اختر فصلًا وخادمًا مسندًا إليه وأمين الفصل.");return;}String cid=c.optString("id"),sid=s.optString("id");JSONArray rows=new JSONArray();for(int i=0;i<subjects.size();i++){JSONObject r=new JSONObject();try{r.put("subject_id",subjects.get(i).optString("id"));r.put("can_enter_grades",subjectBoxes.get(i).isChecked());}catch(Exception ignored){}rows.put(r);}boolean canView=viewStudents.isChecked(),canAttend=attendance.isChecked();String managerId=m.optString("id");setBusy(true);new Thread(()->{try{api.saveClassServantPermission(cid,sid,canView,canAttend);api.saveClassSubjectPermissions(cid,sid,rows);api.saveClassManager(cid,managerId);runOnUiThread(()->{setBusy(false);status.setText("تم حفظ صلاحيات الخادم وأمين الفصل.");load();});}catch(Exception e){runOnUiThread(()->{setBusy(false);status.setText("فشل الحفظ: "+e.getMessage());});}}).start();}
 private void setBusy(boolean b){if(save!=null)save.setEnabled(!b);if(classSpinner!=null)classSpinner.setEnabled(!b);if(servantSpinner!=null)servantSpinner.setEnabled(!b);if(managerSpinner!=null)managerSpinner.setEnabled(!b);if(viewStudents!=null)viewStudents.setEnabled(!b);if(attendance!=null)attendance.setEnabled(!b);for(CheckBox c:subjectBoxes)c.setEnabled(!b);if(progress!=null)progress.setVisibility(b?View.VISIBLE:View.GONE);}
}