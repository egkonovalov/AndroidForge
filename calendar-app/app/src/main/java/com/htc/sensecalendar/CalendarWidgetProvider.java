package com.htc.sensecalendar;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Calendar;

public class CalendarWidgetProvider extends AppWidgetProvider {
    private static final String PREV = "com.htc.sensecalendar.PREV";
    private static final String NEXT = "com.htc.sensecalendar.NEXT";
    private static final String[] MONTHS = {"янв.","февр.","мар.","апр.","мая","июня","июля","авг.","сент.","окт.","нояб.","дек."};
    private static final String[] SHORT = {"ЯНВ.","ФЕВР.","МАР.","АПР.","МАЙ","ИЮН.","ИЮЛ.","АВГ.","СЕН.","ОКТ.","НОЯБ.","ДЕК."};
    private static final int[] CELLS = {
        R.id.d00,R.id.d01,R.id.d02,R.id.d03,R.id.d04,R.id.d05,R.id.d06,
        R.id.d10,R.id.d11,R.id.d12,R.id.d13,R.id.d14,R.id.d15,R.id.d16,
        R.id.d20,R.id.d21,R.id.d22,R.id.d23,R.id.d24,R.id.d25,R.id.d26,
        R.id.d30,R.id.d31,R.id.d32,R.id.d33,R.id.d34,R.id.d35,R.id.d36,
        R.id.d40,R.id.d41,R.id.d42,R.id.d43,R.id.d44,R.id.d45,R.id.d46,
        R.id.d50,R.id.d51,R.id.d52,R.id.d53,R.id.d54,R.id.d55,R.id.d56
    };
    private static final int[] HIGHLIGHTS = {
        R.id.h00,R.id.h01,R.id.h02,R.id.h03,R.id.h04,R.id.h05,R.id.h06,
        R.id.h10,R.id.h11,R.id.h12,R.id.h13,R.id.h14,R.id.h15,R.id.h16,
        R.id.h20,R.id.h21,R.id.h22,R.id.h23,R.id.h24,R.id.h25,R.id.h26,
        R.id.h30,R.id.h31,R.id.h32,R.id.h33,R.id.h34,R.id.h35,R.id.h36,
        R.id.h40,R.id.h41,R.id.h42,R.id.h43,R.id.h44,R.id.h45,R.id.h46,
        R.id.h50,R.id.h51,R.id.h52,R.id.h53,R.id.h54,R.id.h55,R.id.h56
    };
    private static Calendar shown = Calendar.getInstance();

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) update(context, manager, id);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (PREV.equals(action)) shown.add(Calendar.MONTH, -1);
        else if (NEXT.equals(action)) shown.add(Calendar.MONTH, 1);
        else return;
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (int id : manager.getAppWidgetIds(new ComponentName(context, CalendarWidgetProvider.class))) {
            update(context, manager, id);
        }
    }

    private PendingIntent broadcast(Context c, String action, int request) {
        Intent intent = new Intent(c, CalendarWidgetProvider.class).setAction(action);
        return PendingIntent.getBroadcast(c, request, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private PendingIntent openCalendar(Context c, Calendar day, int request) {
        Calendar target = (Calendar) day.clone();
        target.set(Calendar.HOUR_OF_DAY, 0);
        target.set(Calendar.MINUTE, 0);
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);
        Intent intent = new Intent(Intent.ACTION_VIEW,
            Uri.parse("content://com.android.calendar/time/" + target.getTimeInMillis()));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, request, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void update(Context context, AppWidgetManager manager, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_calendar);
        Calendar today = Calendar.getInstance();
        Calendar first = (Calendar) shown.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        first.set(Calendar.HOUR_OF_DAY, 0);
        first.set(Calendar.MINUTE, 0);
        views.setTextViewText(R.id.month_title,
            MONTHS[first.get(Calendar.MONTH)] + " " + first.get(Calendar.YEAR) + " г.");
        views.setTextViewText(R.id.tearoff_month, SHORT[today.get(Calendar.MONTH)]);
        views.setTextViewText(R.id.tearoff_day, Integer.toString(today.get(Calendar.DAY_OF_MONTH)));
        views.setOnClickPendingIntent(R.id.prev_button, broadcast(context, PREV, widgetId * 2 + 1));
        views.setOnClickPendingIntent(R.id.next_button, broadcast(context, NEXT, widgetId * 2 + 2));

        int offset = first.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        int monthDays = first.getActualMaximum(Calendar.DAY_OF_MONTH);
        Calendar previous = (Calendar) first.clone();
        previous.add(Calendar.MONTH, -1);
        int previousDays = previous.getActualMaximum(Calendar.DAY_OF_MONTH);

        for (int index = 0; index < 42; index++) {
            int rawDay = index - offset + 1;
            boolean inMonth = rawDay >= 1 && rawDay <= monthDays;
            int day = rawDay < 1 ? previousDays + rawDay : (rawDay > monthDays ? rawDay - monthDays : rawDay);
            Calendar date = (Calendar) first.clone();
            if (rawDay < 1) date.add(Calendar.MONTH, -1);
            else if (rawDay > monthDays) date.add(Calendar.MONTH, 1);
            date.set(Calendar.DAY_OF_MONTH, day);

            boolean isToday = inMonth
                && date.get(Calendar.YEAR) == today.get(Calendar.YEAR)
                && date.get(Calendar.MONTH) == today.get(Calendar.MONTH)
                && day == today.get(Calendar.DAY_OF_MONTH);

            int cell = CELLS[index];
            views.setTextViewText(cell, Integer.toString(day));
            views.setTextColor(cell, inMonth ? 0xFFF4F5F7 : 0xFF9AA0A8);
            views.setViewVisibility(HIGHLIGHTS[index], isToday ? View.VISIBLE : View.GONE);
            views.setOnClickPendingIntent(cell, openCalendar(context, date, widgetId * 100 + index + 1));
        }
        manager.updateAppWidget(widgetId, views);
    }
}
