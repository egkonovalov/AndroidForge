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
import java.util.Locale;

public class CalendarWidgetProvider extends AppWidgetProvider {
 private static final String PREV="com.htc.sensecalendar.PREV", NEXT="com.htc.sensecalendar.NEXT";
 private static final String[] MONTHS={"янв.","февр.","мар.","апр.","мая","июня","июля","авг.","сент.","окт.","нояб.","дек."};
 private static final String[] SHORT={"ЯНВ.","ФЕВ.","МАР.","АПР.","МАЙ","ИЮН.","ИЮЛ.","АВГ.","СЕН.","ОКТ.","НОЯ.","ДЕК."};
 private static final String[] WEEK={"ВС","ПН","ВТ","СР","ЧТ","ПТ","СБ"};
 private static Calendar shown=Calendar.getInstance();

 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)update(c,m,id);}
 @Override public void onReceive(Context c,Intent i){
  super.onReceive(c,i);String a=i.getAction();
  if(PREV.equals(a))shown.add(Calendar.MONTH,-1);else if(NEXT.equals(a))shown.add(Calendar.MONTH,1);else return;
  AppWidgetManager m=AppWidgetManager.getInstance(c);
  for(int id:m.getAppWidgetIds(new ComponentName(c,CalendarWidgetProvider.class)))update(c,m,id);
 }
 private PendingIntent broadcast(Context c,String action,int request){
  return PendingIntent.getBroadcast(c,request,new Intent(c,CalendarWidgetProvider.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private PendingIntent openCalendar(Context c,Calendar day,int request){
  Calendar t=(Calendar)day.clone();t.set(Calendar.HOUR_OF_DAY,0);t.set(Calendar.MINUTE,0);t.set(Calendar.SECOND,0);t.set(Calendar.MILLISECOND,0);
  Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+t.getTimeInMillis()));
  i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  return PendingIntent.getActivity(c,request,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private void update(Context c,AppWidgetManager manager,int id){
  RemoteViews root=new RemoteViews(c.getPackageName(),R.layout.widget_calendar);
  Calendar now=Calendar.getInstance(), month=(Calendar)shown.clone();month.set(Calendar.DAY_OF_MONTH,1);
  root.setTextViewText(R.id.month_title,MONTHS[month.get(Calendar.MONTH)]+" "+month.get(Calendar.YEAR)+" г.");
  root.setTextViewText(R.id.tearoff_text,SHORT[now.get(Calendar.MONTH)]+"\\n"+now.get(Calendar.DAY_OF_MONTH));
  root.setOnClickPendingIntent(R.id.prev_button,broadcast(c,PREV,id*2+1));
  root.setOnClickPendingIntent(R.id.next_button,broadcast(c,NEXT,id*2+2));
  RemoteViews grid=new RemoteViews(c.getPackageName(),R.layout.calendar_grid);
  for(int d=0;d<7;d++)grid.setTextViewText(new int[]{R.id.w0,R.id.w1,R.id.w2,R.id.w3,R.id.w4,R.id.w5,R.id.w6}[d],WEEK[d]);
  root.removeAllViews(R.id.calendar_rows);
  Calendar first=(Calendar)month.clone();
  int offset=first.get(Calendar.DAY_OF_WEEK)-Calendar.SUNDAY;
  int days=first.getActualMaximum(Calendar.DAY_OF_MONTH);
  Calendar prev=(Calendar)first.clone();prev.add(Calendar.MONTH,-1);int prevDays=prev.getActualMaximum(Calendar.DAY_OF_MONTH);
  for(int row=0;row<6;row++){
   RemoteViews rowView=new RemoteViews(c.getPackageName(),R.layout.calendar_week_row);
   int[] cells={R.id.c0,R.id.c1,R.id.c2,R.id.c3,R.id.c4,R.id.c5,R.id.c6};
   for(int col=0;col<7;col++){
    int raw=row*7+col-offset+1;boolean inside=raw>=1&&raw<=days;
    int value=raw<1?prevDays+raw:(raw>days?raw-days:raw);
    Calendar date=(Calendar)first.clone();
    if(raw<1)date.add(Calendar.MONTH,-1);
    else if(raw>days)date.add(Calendar.MONTH,1);
    date.set(Calendar.DAY_OF_MONTH,value);
    boolean today=inside&&date.get(Calendar.YEAR)==now.get(Calendar.YEAR)&&date.get(Calendar.MONTH)==now.get(Calendar.MONTH)&&value==now.get(Calendar.DAY_OF_MONTH);
    rowView.setTextViewText(cells[col],Integer.toString(value));
    rowView.setTextColor(cells[col],today?0xFFFFFFFF:(inside?0xFFF1F2F4:0xFF89919B));
    rowView.setInt(cells[col],"setBackgroundResource",today?R.drawable.calendar_cell_today:R.drawable.calendar_cell);
    rowView.setOnClickPendingIntent(cells[col],openCalendar(c,date,id*100+row*7+col+1));
   }
   root.addView(R.id.calendar_rows,rowView);
  }
  manager.updateAppWidget(id,root);
 }
}