package com.example.theotokos;

import android.os.Bundle;
import android.text.Html;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

/** Today's Katameros readings, one section at a time. */
public class DailyReadingsActivity extends BaseActivity {
 LinearLayout body;
 @Override protected int getNavigationMenuItemId(){return R.id.nav_home;}

 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  setContentView(R.layout.activity_daily_readings);
  if(getSupportActionBar()!=null)getSupportActionBar().hide();
  body=findViewById(R.id.readingBody);
  JSONObject cached=CopticReadingsClient.cached(this);
  if(cached!=null)show(cached);
  load();
 }

 void load(){new Thread(()->{try{java.net.HttpURLConnection h=(java.net.HttpURLConnection)new java.net.URL("https://api.katameros.app/readings/gregorian/"+CopticReadingsClient.date()+"?languageId=3&bibleId=11&refOnly=false").openConnection();h.setConnectTimeout(12000);h.setReadTimeout(18000);try{if(h.getResponseCode()!=200)throw new Exception("HTTP "+h.getResponseCode());java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();try(java.io.InputStream in=h.getInputStream()){byte[] a=new byte[4096];int n;while((n=in.read(a))>0)o.write(a,0,n);}JSONObject j=new JSONObject(o.toString("UTF-8"));getSharedPreferences("katameros_daily_readings",0).edit().putString("json_"+CopticReadingsClient.date(),j.toString()).apply();runOnUiThread(()->show(j));}finally{h.disconnect();}}catch(Exception e){runOnUiThread(()->{if(body.getChildCount()==0){((TextView)findViewById(R.id.readingDayTitle)).setText(getString(R.string.readings_unavailable));}});}}).start();}
 void show(JSONObject j){
  text(R.id.readingDate,j.optString("copticDate",""));
  text(R.id.readingDayTitle,j.optString("title","قراءات اليوم"));
  text(R.id.readingPeriod,j.optString("periodInfo",""));
  ChipGroup chips=findViewById(R.id.readingChips);
  chips.removeAllViews();
  body.removeAllViews();
  JSONArray sections=j.optJSONArray("sections");
  if(sections==null)return;
  Chip selected=null;
  JSONObject selectedReading=null;
  for(int i=0;i<sections.length();i++){
   JSONObject sec=sections.optJSONObject(i);if(sec==null)continue;
   JSONArray subs=sec.optJSONArray("subSections");if(subs==null)continue;
   for(int x=0;x<subs.length();x++){
    JSONObject sub=subs.optJSONObject(x);if(sub==null)continue;
    String section=clean(sec.optString("title","")),name=clean(sub.optString("title",""));
    Chip chip=(Chip)getLayoutInflater().inflate(R.layout.view_reading_chip,chips,false);
    chip.setId(View.generateViewId());
    chip.setText(name.isEmpty()?section:name+(section.isEmpty()?"":" • "+section));
    chip.setOnClickListener(v->showReading(sub));
    chips.addView(chip);
    // Open on the liturgy Gospel (the last Gospel of the day) when there is one.
    if(selected==null||name.contains("إنجيل")){selected=chip;selectedReading=sub;}
   }
  }
  if(selected!=null){selected.setChecked(true);showReading(selectedReading);}
 }

 void showReading(JSONObject sub){
  body.removeAllViews();
  add(sub.optString("title",""),13,true,R.color.coptic_gold_dark);
  JSONArray rs=sub.optJSONArray("readings");if(rs==null)return;
  for(int z=0;z<rs.length();z++){
   JSONObject r=rs.optJSONObject(z);if(r==null)continue;
   add(r.optString("title",""),18,true,R.color.coptic_ink);
   addHtml(r.optString("introduction",""));
   String html=r.optString("html","");
   if(!clean(html).isEmpty())add(Html.fromHtml(html,Html.FROM_HTML_MODE_COMPACT).toString(),16,false,R.color.coptic_ink);
   JSONArray ps=r.optJSONArray("passages");
   if(ps!=null)for(int p=0;p<ps.length();p++){
    JSONObject passage=ps.optJSONObject(p);if(passage==null)continue;
    String ref=passage.optString("ref","");
    if(ref.isEmpty())ref=passage.optString("bookTranslation","")+" "+passage.optInt("chapter",0);
    add(ref,14,true,R.color.coptic_navy);
    JSONArray vs=passage.optJSONArray("verses");
    if(vs!=null)for(int v=0;v<vs.length();v++){
     JSONObject verse=vs.optJSONObject(v);
     if(verse!=null)add((verse.optInt("number")>0?verse.optInt("number")+" ":"")+verse.optString("text",""),16,false,R.color.coptic_ink);
    }
   }
   addHtml(r.optString("conclusion",""));
  }
 }

 private static String clean(String t){return t==null||t.equals("null")?"":t.trim();}
 private void text(int id,String value){TextView v=findViewById(id);v.setText(clean(value));v.setVisibility(clean(value).isEmpty()?View.GONE:View.VISIBLE);}
 private int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+0.5f);}
 void addHtml(String t){if(!clean(t).isEmpty())add(Html.fromHtml(t,Html.FROM_HTML_MODE_COMPACT).toString(),14,false,R.color.coptic_text_secondary);}
 void add(String t,int size,boolean bold,int color){
  if(clean(t).isEmpty())return;
  TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(getColor(color));
  if(bold)v.setTypeface(null,1);
  v.setTextDirection(View.TEXT_DIRECTION_ANY_RTL);v.setGravity(Gravity.START);v.setLineSpacing(dp(3),1);v.setPadding(0,dp(5),0,dp(5));
  body.addView(v,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT));
 }
}
