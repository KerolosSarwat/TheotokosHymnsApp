package com.example.theotokos;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import android.text.Html;
import androidx.appcompat.app.AppCompatActivity;
import org.json.*;
public class DailyReadingsActivity extends BaseActivity{
 @Override protected int getNavigationMenuItemId(){return R.id.nav_home;}
 LinearLayout body;
 protected void onCreate(Bundle b){super.onCreate(b);if(getSupportActionBar()!=null){getSupportActionBar().setTitle(R.string.daily_readings_title);getSupportActionBar().setDisplayHomeAsUpEnabled(true);}
 ScrollView s=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);body.setPadding(dp(18),dp(18),dp(18),dp(28));body.setBackgroundColor(getColor(R.color.coptic_ivory));s.addView(body);setContentView(s);
 JSONObject j=CopticReadingsClient.cached(this);if(j!=null)show(j);else add("جاري تحميل القراءات…",16,true,R.color.coptic_navy);load();}
 public boolean onSupportNavigateUp(){finish();return true;}
 void load(){new Thread(()->{try{java.net.HttpURLConnection h=(java.net.HttpURLConnection)new java.net.URL("https://api.katameros.app/readings/gregorian/"+CopticReadingsClient.date()+"?languageId=3&bibleId=11&refOnly=false").openConnection();h.setConnectTimeout(12000);h.setReadTimeout(18000);try{if(h.getResponseCode()!=200)throw new Exception("HTTP "+h.getResponseCode());java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();try(java.io.InputStream in=h.getInputStream()){byte[] a=new byte[4096];int n;while((n=in.read(a))>0)o.write(a,0,n);}JSONObject j=new JSONObject(o.toString("UTF-8"));getSharedPreferences("katameros_daily_readings",0).edit().putString("json_"+CopticReadingsClient.date(),j.toString()).apply();runOnUiThread(()->show(j));}finally{h.disconnect();}}catch(Exception e){runOnUiThread(()->{if(body.getChildCount()==0)add(getString(R.string.readings_unavailable),15,false,R.color.text_secondary);});}}).start();}
 void show(JSONObject j){body.removeAllViews();add(j.optString("copticDate",""),20,true,R.color.coptic_gold);add(j.optString("title","قراءات اليوم"),19,true,R.color.coptic_navy);add(j.optString("periodInfo",""),14,false,R.color.text_secondary);
 JSONArray sections=j.optJSONArray("sections");if(sections==null)return;
 for(int i=0;i<sections.length();i++){JSONObject sec=sections.optJSONObject(i);if(sec==null)continue;add(sec.optString("title",""),18,true,R.color.coptic_navy);JSONArray subs=sec.optJSONArray("subSections");if(subs==null)continue;
 for(int x=0;x<subs.length();x++){JSONObject sub=subs.optJSONObject(x);if(sub==null)continue;add(sub.optString("title",""),16,true,R.color.coptic_gold);JSONArray rs=sub.optJSONArray("readings");if(rs==null)continue;
 for(int z=0;z<rs.length();z++){JSONObject r=rs.optJSONObject(z);if(r==null)continue;add(r.optString("title",""),15,true,R.color.coptic_ink);addHtml(r.optString("introduction",""));String html=r.optString("html","");if(!html.isEmpty()&&!html.equals("null"))add(Html.fromHtml(html,Html.FROM_HTML_MODE_COMPACT).toString(),14,false,R.color.coptic_ink);
 JSONArray ps=r.optJSONArray("passages");if(ps!=null)for(int p=0;p<ps.length();p++){JSONObject passage=ps.optJSONObject(p);if(passage==null)continue;String ref=passage.optString("ref","");if(ref.isEmpty())ref=passage.optString("bookTranslation","")+" "+passage.optInt("chapter",0);add(ref,14,true,R.color.coptic_navy);
 JSONArray vs=passage.optJSONArray("verses");if(vs!=null)for(int v=0;v<vs.length();v++){JSONObject verse=vs.optJSONObject(v);if(verse!=null)add((verse.optInt("number")>0?verse.optInt("number")+" ":"")+verse.optString("text",""),15,false,R.color.coptic_ink);}}
 addHtml(r.optString("conclusion",""));}}}}
 void addHtml(String t){if(t!=null&&!t.isEmpty()&&!t.equals("null"))add(Html.fromHtml(t,Html.FROM_HTML_MODE_COMPACT).toString(),14,false,R.color.text_secondary);}
 void add(String t,int size,boolean bold,int color){if(t==null||t.trim().isEmpty()||t.equals("null"))return;TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(getColor(color));if(bold)v.setTypeface(null,1);v.setTextDirection(2);v.setGravity(Gravity.START);v.setLineSpacing(dp(3),1);v.setPadding(0,dp(5),0,dp(5));body.addView(v,new LinearLayout.LayoutParams(-1,-2));}
 int dp(int x){return (int)(x*getResources().getDisplayMetrics().density);}
}
