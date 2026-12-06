package com.htc.sensecalendar;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.widget.RemoteViews;
import java.util.Calendar;
import java.util.Locale;

public class CalendarWidgetProvider extends AppWidgetProvider {
 private static final String PREV="com.htc.sensecalendar.PREV", NEXT="com.htc.sensecalendar.NEXT", TODAY="com.htc.sensecalendar.TODAY";
 private static final String[] MONTHS={"янв.","фев.","мар.","апр.","мая","июн.","июл.","авг.","сен.","окт.","ноя.","дек."};
 private static final String[] SHORT={"ЯНВ.","ФЕВ.","МАР.","АПР.","МАЙ.","ИЮН.","ИЮЛ.","АВГ.","СЕН.","ОКТ.","НОЯ.","ДЕК."};
 private static final String[] WEEK={"ВС","ПН","ВТ","СР","ЧТ","ПТ","СБ"};
 private static Calendar shown=Calendar.getInstance();
 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)update(c,m,id);}
 @Override public void onReceive(Context c,Intent i){super.onReceive(c,i);String a=i.getAction();if(PREV.equals(a))shown.add(Calendar.MONTH,-1);else if(NEXT.equals(a))shown.add(Calendar.MONTH,1);else if(TODAY.equals(a))shown=Calendar.getInstance();else return;AppWidgetManager m=AppWidgetManager.getInstance(c);for(int id:m.getAppWidgetIds(new ComponentName(c,CalendarWidgetProvider.class)))update(c,m,id);}
 private static PendingIntent pi(Context c,String a,int n){return PendingIntent.getBroadcast(c,n,new Intent(c,CalendarWidgetProvider.class).setAction(a),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 private void update(Context c,AppWidgetManager m,int id){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_calendar);Calendar now=Calendar.getInstance(), month=(Calendar)shown.clone();month.set(Calendar.DAY_OF_MONTH,1);v.setImageViewBitmap(R.id.calendar_image,draw(now,month));v.setOnClickPendingIntent(R.id.prev_hit,pi(c,PREV,id*3+1));v.setOnClickPendingIntent(R.id.next_hit,pi(c,NEXT,id*3+2));v.setOnClickPendingIntent(R.id.today_hit,pi(c,TODAY,id*3+3));v.setOnClickPendingIntent(R.id.grid_hit,calendarIntent(c,month,id));m.updateAppWidget(id,v);}
 private static PendingIntent calendarIntent(Context c,Calendar month,int id){
  Calendar target=(Calendar)month.clone();target.set(Calendar.DAY_OF_MONTH,1);target.set(Calendar.HOUR_OF_DAY,0);target.set(Calendar.MINUTE,0);target.set(Calendar.SECOND,0);target.set(Calendar.MILLISECOND,0);
  Intent open=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("content://com.android.calendar/time/"+target.getTimeInMillis()));open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  return PendingIntent.getActivity(c,10000+id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private Bitmap draw(Calendar now,Calendar month){
  final int W=900,H=1180;Bitmap b=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(3);
  float hh=168,gt=246,rh=(H-gt-18)/6f,cw=W/7f;
  p.setColor(0xCC111820);c.drawRoundRect(new RectF(3,3,W-3,H-3),20,20,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0xFF68717B);c.drawRoundRect(new RectF(3,3,W-3,H-3),20,20,p);p.setStyle(Paint.Style.FILL);
  p.setShader(new LinearGradient(0,0,0,hh,new int[]{0xFF777777,0xFF25272A,0xFF101216},null,Shader.TileMode.CLAMP));c.drawRoundRect(new RectF(4,4,W-4,hh),18,18,p);p.setShader(null);
  p.setColor(0xFF74777B);p.setStrokeWidth(2);c.drawLine(4,hh,W-4,hh,p);
  p.setColor(Color.WHITE);p.setTypeface(Typeface.create("sans-serif-light",0));p.setTextSize(57);c.drawText(MONTHS[month.get(Calendar.MONTH)]+" "+month.get(Calendar.YEAR)+" г.",275,111,p);
  p.setColor(0xFFBFC2C5);p.setStrokeWidth(7);p.setStyle(Paint.Style.STROKE);Path ar=new Path();ar.moveTo(806,64);ar.lineTo(838,87);ar.lineTo(806,110);c.drawPath(ar,p);p.setStyle(Paint.Style.FILL);
  p.setColor(0xEE080B0F);c.drawRect(4,hh,W-4,gt,p);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(33);p.setTypeface(Typeface.create("sans-serif",0));p.setColor(0xFFE4E6E8);for(int i=0;i<7;i++)c.drawText(WEEK[i],cw*(i+.5f),214,p);
  p.setColor(0xFF444C56);p.setStrokeWidth(2);c.drawLine(4,gt,W-4,gt,p);
  int off=month.get(Calendar.DAY_OF_WEEK)-Calendar.SUNDAY,days=month.getActualMaximum(Calendar.DAY_OF_MONTH);Calendar prev=(Calendar)month.clone();prev.add(Calendar.MONTH,-1);int pd=prev.getActualMaximum(Calendar.DAY_OF_MONTH);
  for(int row=0;row<6;row++)for(int col=0;col<7;col++){
   float l=col*cw+3,t=gt+row*rh,rr=(col+1)*cw-2,bb=t+rh;p.setColor(0x52202B39);c.drawRect(l,t,rr,bb,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0xAA4A535E);c.drawRect(l,t,rr,bb,p);p.setStyle(Paint.Style.FILL);
   int raw=row*7+col-off+1;boolean in=raw>=1&&raw<=days;int val=raw<1?pd+raw:(raw>days?raw-days:raw);boolean today=in&&month.get(Calendar.YEAR)==now.get(Calendar.YEAR)&&month.get(Calendar.MONTH)==now.get(Calendar.MONTH)&&raw==now.get(Calendar.DAY_OF_MONTH);
   if(today){RectF r=new RectF(l+13,t+9,rr-13,bb-9);p.setShader(new LinearGradient(0,r.top,0,r.bottom,new int[]{0xFF777777,0xFF171717,0xFF050505},null,Shader.TileMode.CLAMP));c.drawRoundRect(r,17,17,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setColor(0xFFB9B9B9);c.drawRoundRect(r,17,17,p);p.setStyle(Paint.Style.FILL);p.setColor(0xFF080808);c.drawRoundRect(new RectF(r.left+7,r.top+7,r.right-7,r.bottom-7),12,12,p);}
   p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-light",0));p.setTextSize(40);p.setColor(today?Color.WHITE:(in?0xFFF2F3F5:0xFF9299A2));c.drawText(Integer.toString(val),(l+rr)/2,(t+bb)/2+14,p);
  }
  c.save();c.rotate(-12,118,102);p.setColor(0x88000000);c.drawRoundRect(new RectF(27,16,222,197),8,8,p);p.setShader(new LinearGradient(0,25,0,190,new int[]{Color.WHITE,0xFFE5E5E5,0xFFBFC1C3},null,Shader.TileMode.CLAMP));c.drawRoundRect(new RectF(20,8,215,188),7,7,p);p.setShader(null);
  p.setColor(0xFFBE1821);Path red=new Path();red.moveTo(20,15);red.lineTo(215,8);red.lineTo(215,62);red.lineTo(20,69);red.close();c.drawPath(red,p);p.setColor(Color.WHITE);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(24);p.setTextAlign(Paint.Align.CENTER);c.drawText(SHORT[now.get(Calendar.MONTH)],116,49,p);p.setColor(0xFF080808);p.setTextSize(82);c.drawText(Integer.toString(now.get(Calendar.DAY_OF_MONTH)),118,151,p);p.setColor(0xFF252525);p.setStrokeWidth(6);c.drawLine(58,7,58,-10,p);c.drawLine(174,4,174,-13,p);p.setColor(0xFFB6B6B6);p.setStrokeWidth(3);c.drawCircle(58,-10,8,p);c.drawCircle(174,-13,8,p);c.restore();return b;
 }
}