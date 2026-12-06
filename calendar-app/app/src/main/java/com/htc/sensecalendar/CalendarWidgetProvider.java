package com.htc.sensecalendar;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import java.util.Calendar;

public class CalendarWidgetProvider extends AppWidgetProvider {
 private static final String PREV="com.htc.sensecalendar.PREV", NEXT="com.htc.sensecalendar.NEXT";
 private static final String[] MONTHS={"янв.","февр.","мар.","апр.","мая","июня","июля","авг.","сент.","окт.","нояб.","дек."};
 private static final String[] SHORT={"ЯНВ.","ФЕВР.","МАР.","АПР.","МАЙ","ИЮН.","ИЮЛ.","АВГ.","СЕН.","ОКТ.","НОЯБ.","ДЕК."};
 private static final String[] WEEK={"ВС","ПН","ВТ","СР","ЧТ","ПТ","СБ"};
 private static final int[] CELLS={
  R.id.d00,R.id.d01,R.id.d02,R.id.d03,R.id.d04,R.id.d05,R.id.d06,
  R.id.d10,R.id.d11,R.id.d12,R.id.d13,R.id.d14,R.id.d15,R.id.d16,
  R.id.d20,R.id.d21,R.id.d22,R.id.d23,R.id.d24,R.id.d25,R.id.d26,
  R.id.d30,R.id.d31,R.id.d32,R.id.d33,R.id.d34,R.id.d35,R.id.d36,
  R.id.d40,R.id.d41,R.id.d42,R.id.d43,R.id.d44,R.id.d45,R.id.d46,
  R.id.d50,R.id.d51,R.id.d52,R.id.d53,R.id.d54,R.id.d55,R.id.d56
 };
 private static Calendar shown=Calendar.getInstance();

 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)update(c,m,id);}
 @Override public void onReceive(Context c,Intent i){
  super.onReceive(c,i);
  String a=i.getAction();
  if(PREV.equals(a))shown.add(Calendar.MONTH,-1);
  else if(NEXT.equals(a))shown.add(Calendar.MONTH,1);
  else return;
  AppWidgetManager m=AppWidgetManager.getInstance(c);
  for(int id:m.getAppWidgetIds(new ComponentName(c,CalendarWidgetProvider.class)))update(c,m,id);
 }
 private PendingIntent broadcast(Context c,String action,int request){
  return PendingIntent.getBroadcast(c,request,new Intent(c,CalendarWidgetProvider.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private PendingIntent openCalendar(Context c,Calendar day,int request){
  Calendar t=(Calendar)day.clone();
  t.set(Calendar.HOUR_OF_DAY,0);t.set(Calendar.MINUTE,0);t.set(Calendar.SECOND,0);t.set(Calendar.MILLISECOND,0);
  Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+t.getTimeInMillis()));
  i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  return PendingIntent.getActivity(c,request,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private void update(Context c,AppWidgetManager manager,int id){
  RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_calendar);
  Calendar now=Calendar.getInstance(), first=(Calendar)shown.clone();
  first.set(Calendar.DAY_OF_MONTH,1);
  v.setTextViewText(R.id.month_title,MONTHS[first.get(Calendar.MONTH)]+" "+first.get(Calendar.YEAR)+" г.");
  v.setTextViewText(R.id.tearoff_month,SHORT[now.get(Calendar.MONTH)]);
  v.setTextViewText(R.id.tearoff_day,Integer.toString(now.get(Calendar.DAY_OF_MONTH)));
  v.setOnClickPendingIntent(R.id.prev_button,broadcast(c,PREV,id*2+1));
  v.setOnClickPendingIntent(R.id.next_button,broadcast(c,NEXT,id*2+2));

  int offset=first.get(Calendar.DAY_OF_WEEK)-Calendar.SUNDAY;
  int days=first.getActualMaximum(Calendar.DAY_OF_MONTH);
  Calendar previous=(Calendar)first.clone();previous.add(Calendar.MONTH,-1);
  int previousDays=previous.getActualMaximum(Calendar.DAY_OF_MONTH);
  for(int index=0;index<42;index++){
   int raw=index-offset+1;
   boolean inMonth=raw>=1&&raw<=days;
   int day=raw<1?previousDays+raw:(raw>days?raw-days:raw);
   Calendar date=(Calendar)first.clone();
   if(raw<1)date.add(Calendar.MONTH,-1);else if(raw>days)date.add(Calendar.MONTH,1);
   date.set(Calendar.DAY_OF_MONTH,day);
   boolean today=inMonth&&date.get(Calendar.YEAR)==now.get(Calendar.YEAR)
    &&date.get(Calendar.MONTH)==now.get(Calendar.MONTH)&&day==now.get(Calendar.DAY_OF_MONTH);
   int cell=CELLS[index];
   v.setTextViewText(cell,Integer.toString(day));
   v.setTextColor(cell,today?0xFFFFFFFF:(inMonth?0xFFF4F5F7:0xFF9AA0A8));
   // Keep RemoteViews actions limited to documented TextView operations.
   // setBackgroundResource is not a reliable RemoteViews action on Android launchers.
   v.setOnClickPendingIntent(cell,openCalendar(c,date,id*100+index+1));
  }
  manager.updateAppWidget(id,v);
 }
}
