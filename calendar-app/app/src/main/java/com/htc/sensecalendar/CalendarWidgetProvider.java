package com.htc.sensecalendar;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.widget.RemoteViews;
import java.util.Calendar;
import java.util.Locale;

public class CalendarWidgetProvider extends AppWidgetProvider {
    private static final String PREV = "com.htc.sensecalendar.PREV";
    private static final String NEXT = "com.htc.sensecalendar.NEXT";
    private static final String TODAY = "com.htc.sensecalendar.TODAY";
    private static final String[] MONTHS = {"ЯНВАРЬ","ФЕВРАЛЬ","МАРТ","АПРЕЛЬ","МАЙ","ИЮНЬ","ИЮЛЬ","АВГУСТ","СЕНТЯБРЬ","ОКТЯБРЬ","НОЯБРЬ","ДЕКАБРЬ"};
    private static final String[] SHORT = {"ЯНВ","ФЕВ","МАР","АПР","МАЙ","ИЮН","ИЮЛ","АВГ","СЕН","ОКТ","НОЯ","ДЕК"};
    private static final String[] WEEK = {"ПН","ВТ","СР","ЧТ","ПТ","СБ","ВС"};
    private static Calendar shown = Calendar.getInstance();

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) update(context, manager, id);
    }

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (PREV.equals(action)) shown.add(Calendar.MONTH, -1);
        else if (NEXT.equals(action)) shown.add(Calendar.MONTH, 1);
        else if (TODAY.equals(action)) shown = Calendar.getInstance();
        else return;
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : manager.getAppWidgetIds(new ComponentName(context, CalendarWidgetProvider.class))) update(context, manager, id);
    }

    private static PendingIntent pending(Context c, String action, int request) {
        Intent i = new Intent(c, CalendarWidgetProvider.class).setAction(action);
        return PendingIntent.getBroadcast(c, request, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void update(Context c, AppWidgetManager manager, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_calendar);
        Calendar now = Calendar.getInstance();
        Calendar month = (Calendar) shown.clone();
        month.set(Calendar.DAY_OF_MONTH, 1);
        v.setTextViewText(R.id.tear_day, String.format(Locale.getDefault(), "%02d", now.get(Calendar.DAY_OF_MONTH)));
        v.setTextViewText(R.id.tear_month, SHORT[now.get(Calendar.MONTH)]);
        v.setTextViewText(R.id.month_title, MONTHS[month.get(Calendar.MONTH)] + " " + month.get(Calendar.YEAR));
        v.setOnClickPendingIntent(R.id.prev, pending(c, PREV, id * 3 + 1));
        v.setOnClickPendingIntent(R.id.next, pending(c, NEXT, id * 3 + 2));
        v.setOnClickPendingIntent(R.id.tear_day, pending(c, TODAY, id * 3 + 3));

        int offset = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int days = month.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int col = 0; col < 7; col++) {
            int cell = c.getResources().getIdentifier("cell_0_" + col, "id", c.getPackageName());
            v.setTextViewText(cell, WEEK[col]);
            v.setTextColor(cell, 0xFFBBBBBB);
            v.setTextViewTextSize(cell, android.util.TypedValue.COMPLEX_UNIT_SP, 11f);
        }
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 7; col++) {
                int day = row * 7 + col - offset + 1;
                int cell = c.getResources().getIdentifier("cell_" + (row + 1) + "_" + col, "id", c.getPackageName());
                if (cell == 0) continue;
                v.setTextViewText(cell, day > 0 && day <= days ? Integer.toString(day) : "");
                boolean today = day > 0 && day <= days && month.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                        && month.get(Calendar.MONTH) == now.get(Calendar.MONTH) && day == now.get(Calendar.DAY_OF_MONTH);
                v.setTextColor(cell, today ? Color.WHITE : (col >= 5 ? 0xFFE0A0A0 : 0xFFF2F2F2));
                v.setInt(cell, "setBackgroundResource", today ? R.drawable.day_today : R.drawable.day_normal);
                v.setTextViewTextSize(cell, android.util.TypedValue.COMPLEX_UNIT_SP, 14f);
            }
        }
        manager.updateAppWidget(id, v);
    }
}