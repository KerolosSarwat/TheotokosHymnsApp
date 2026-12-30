package com.example.theotokos;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.util.Log;
import org.json.*;
import java.net.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
public final class CopticReadingsClient {
 private static final String PREF="katameros_daily_readings", TAG="CopticReadings";
 private static final ExecutorService IO=Executors.newSingleThreadExecutor();
 private CopticReadingsClient(){}
 static String date(){return new SimpleDateFormat("dd-MM-yyyy",Locale.US).format(new Date());}
 static JSONObject cached(Context c){try{return new JSONObject(c.getSharedPreferences(PREF,0).getString("json_"+date(),"{}"));}catch(Exception e){return null;}}
 public static void refresh(Context c){
  Context app=c.getApplicationContext(); JSONObject old=cached(app); if(old!=null)render(app,old);
  IO.execute(()->{try{
   URL u=new URL("https://api.katameros.app/readings/gregorian/"+date()+"?languageId=3&bibleId=11&refOnly=false");
   HttpURLConnection h=(HttpURLConnection)u.openConnection(); h.setConnectTimeout(12000);h.setReadTimeout(18000);h.setRequestProperty("Accept","application/json");
   JSONObject j; try{if(h.getResponseCode()!=200)throw new IOException("HTTP "+h.getResponseCode()); ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=h.getInputStream()){byte[] a=new byte[4096];int n;while((n=in.read(a))>0)b.write(a,0,n);}j=new JSONObject(b.toString("UTF-8"));}finally{h.disconnect();}
   app.getSharedPreferences(PREF,0).edit().putString("json_"+date(),j.toString()).apply();render(app,j);
  }catch(Exception e){Log.w(TAG,"Katameros refresh failed",e); if(old==null)render(app,null);}});
 }
 public static void schedule(Context c){
  androidx.work.PeriodicWorkRequest w=new androidx.work.PeriodicWorkRequest.Builder(CopticReadingsWorker.class,24,TimeUnit.HOURS).build();
  androidx.work.WorkManager.getInstance(c).enqueueUniquePeriodicWork("katameros-readings",androidx.work.ExistingPeriodicWorkPolicy.KEEP,w);
 }
 static void render(Context c,JSONObject j){
  String date=j==null?"":j.optString("copticDate",""), head=j==null?"تعذر تحميل القراءات":head(j);
  c.getSharedPreferences(PREF,0).edit().putString("home_date",date).putString("home_head",head).apply();
  new android.os.Handler(c.getMainLooper()).post(()->{if(c instanceof MainActivity)((MainActivity)c).renderDailyReadings(date,head);});
  AppWidgetManager m=AppWidgetManager.getInstance(c);int[] ids=m.getAppWidgetIds(new ComponentName(c,CopticDateWidgetProvider.class));
  for(int id:ids)CopticDateWidgetProvider.update(c,m,id,date,head);
 }
 static String head(JSONObject j){
  StringBuilder b=new StringBuilder(); JSONArray ss=j.optJSONArray("sections");if(ss==null)return j.optString("title","قراءات اليوم");
  for(int i=0;i<ss.length();i++){JSONArray subs=ss.optJSONObject(i).optJSONArray("subSections");if(subs==null)continue;
   for(int x=0;x<subs.length();x++){JSONArray rs=subs.optJSONObject(x).optJSONArray("readings");if(rs==null)continue;
    for(int z=0;z<rs.length();z++){String t=rs.optJSONObject(z).optString("title","");if(!t.isEmpty()&&!t.equals("null")){if(b.length()>0)b.append(" • ");b.append(t);if(b.length()>160)return b.substring(0,157)+"…";}}}}
  return b.length()==0?j.optString("title","قراءات اليوم"):b.toString();
 }
}
