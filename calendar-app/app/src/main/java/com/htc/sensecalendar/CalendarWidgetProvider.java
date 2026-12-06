package com.htc.sensecalendar;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Calendar;
import java.util.Locale;

public class CalendarWidgetProvider extends AppWidgetProvider {
    private static final String PREV = "com.htc.sensecalendar.PREV";
    private static final String NEXT = "com.htc.sensecalendar.NEXT";
    private static final String TODAY = "com.htc.sensecalendar.TODAY";
    private static final String[] MONTHS = {"янв.","фев.","мар.","апр.","мая","июн.","июл.","авг.","сен.","окт.","ноя.","дек."};
    private static final String[] SHORT = {"ЯНВ","ФЕВ","МАР","АПР","МАЙ","ИЮН","ИЮЛ","АВГ","СЕН","ОКТ","НОЯ","ДЕК"};
    private static final String[] WEEK = {"ВС","ПН","ВТ","СР","ЧТ","ПТ","СБ"};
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
        v.setTextViewText(R.id.tear_day, String.format(Locale.getDefault(), "%d", now.get(Calendar.DAY_OF_MONTH)));
        v.setTextViewText(R.id.tear_month, SHORT[now.get(Calendar.MONTH)]);
        v.setTextViewText(R.id.month_title, MONTHS[month.get(Calendar.MONTH)] + " " + month.get(Calendar.YEAR) + " г.");
        v.setOnClickPendingIntent(R.id.next, pending(c, NEXT, id * 3 + 2));
        v.setOnClickPendingIntent(R.id.tear_day, pending(c, TODAY, id * 3 + 3));

        int offset = month.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        int days = month.getActualMaximum(Calendar.DAY_OF_MONTH);
        Calendar previous = (Calendar) month.clone();
        previous.add(Calendar.MONTH, -1);
        int previousDays = previous.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int col = 0; col < 7; col++) {
            int cell = c.getResources().getIdentifier("cell_0_" + col, "id", c.getPackageName());
            v.setTextViewText(cell, WEEK[col]);
            v.setTextColor(cell, 0xFFBFC2C7);
            v.setTextViewTextSize(cell, android.util.TypedValue.COMPLEX_UNIT_SP, 12f);
        }
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 7; col++) {
                int index = row * 7 + col;
                int day = index - offset + 1;
                boolean inMonth = day >= 1 && day <= days;
                int shownDay = day < 1 ? previousDays + day : (day > days ? day - days : day);
                int cell = c.getResources().getIdentifier("cell_" + (row + 1) + "_" + col, "id", c.getPackageName());
                v.setTextViewText(cell, Integer.toString(shownDay));
                boolean today = inMonth && month.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                        && month.get(Calendar.MONTH) == now.get(Calendar.MONTH) && day == now.get(Calendar.DAY_OF_MONTH);
                v.setTextColor(cell, today ? Color.WHITE : (inMonth ? 0xFFF4F5F7 : 0xFF92969D));
                int todayOverlay = c.getResources().getIdentifier("today_" + (row + 1) + "_" + col, "id", c.getPackageName());
                v.setViewVisibility(todayOverlay, today ? View.VISIBLE : View.GONE);
                v.setTextViewTextSize(cell, android.util.TypedValue.COMPLEX_UNIT_SP, 16f);
            }
        }
        manager.updateAppWidget(id, v);
    }
}