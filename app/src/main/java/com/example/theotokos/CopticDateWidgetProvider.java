package com.example.theotokos;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
public class CopticDateWidgetProvider extends AppWidgetProvider{
 public void onUpdate(Context c,AppWidgetManager m,int[] ids){CopticReadingsClient.refresh(c);for(int id:ids){SharedPreferences p=c.getSharedPreferences("katameros_daily_readings",0);update(c,m,id,p.getString("home_date","التاريخ القبطي"),p.getString("home_head","قراءات اليوم"));}}
 public void onReceive(Context c,Intent i){super.onReceive(c,i);if(Intent.ACTION_DATE_CHANGED.equals(i.getAction())||Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction()))CopticReadingsClient.refresh(c);}
 static void update(Context c,AppWidgetManager m,int id,String date,String head){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_coptic_date);v.setTextViewText(R.id.widget_date,date);v.setTextViewText(R.id.widget_head,head);Intent in=new Intent(c,DailyReadingsActivity.class);PendingIntent pi=PendingIntent.getActivity(c,0,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);v.setOnClickPendingIntent(R.id.widget_root,pi);m.updateAppWidget(id,v);}
}
