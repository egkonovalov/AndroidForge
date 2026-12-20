#!/usr/bin/env python3
"""Apply a narrowly scoped, idempotent WeatherClock calendar-refresh queue patch."""
from pathlib import Path
import sys

root = Path(sys.argv[1])
base = root / "smali_classes2/com/htc/widget/weatherclock/openmeteo"
ticker = base / "FlipClockTicker.smali"
task = base / "FlipClockTicker$2.smali"
manifest = root / "AndroidManifest.xml"

s = ticker.read_text()
t = task.read_text()
m = manifest.read_text()

def replace_once(src: str, old: str, new: str, label: str) -> str:
    n = src.count(old)
    if n != 1:
        raise SystemExit(f"{label}: expected one match, found {n}")
    return src.replace(old, new, 1)

# Keep a single reusable Runnable so repeated broadcasts cannot create a queue storm.
field_anchor = ".field private static sSettle:Ljava/lang/Runnable;\n"
if "sCalendarPending:Z" not in s:
    s = replace_once(
        s, field_anchor,
        field_anchor + ".field static volatile sCalendarPending:Z\n\n.field private static sCalendarRefresh:Ljava/lang/Runnable;\n",
        "calendar state fields",
    )

start = s.index(".method private static refreshCalendarSoon(Landroid/content/Context;)V")
end = s.index("\n.end method", start) + len("\n.end method")
new_method = """.method private static declared-synchronized refreshCalendarSoon(Landroid/content/Context;)V
    .locals 2

    if-eqz p0, :return

    const/4 v0, 0x1
    sput-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarPending:Z

    invoke-virtual {p0}, Landroid/content/Context;->getApplicationContext()Landroid/content/Context;
    move-result-object v0
    if-eqz v0, :context_ready
    move-object p0, v0

    :context_ready
    sget-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sHandler:Landroid/os/Handler;
    if-nez v0, :handler_ready
    new-instance v0, Landroid/os/Handler;
    invoke-static {}, Landroid/os/Looper;->getMainLooper()Landroid/os/Looper;
    move-result-object v1
    invoke-direct {v0, v1}, Landroid/os/Handler;-><init>(Landroid/os/Looper;)V
    sput-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sHandler:Landroid/os/Handler;

    :handler_ready
    sget-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarRefresh:Ljava/lang/Runnable;
    if-nez v0, :task_ready
    new-instance v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$2;
    invoke-direct {v0, p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$2;-><init>(Landroid/content/Context;)V
    sput-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarRefresh:Ljava/lang/Runnable;

    :task_ready
    sget-object v1, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sHandler:Landroid/os/Handler;
    invoke-virtual {v1, v0}, Landroid/os/Handler;->removeCallbacks(Ljava/lang/Runnable;)V
    invoke-virtual {v1, v0}, Landroid/os/Handler;->post(Ljava/lang/Runnable;)Z
    :return
    return-void
.end method"""
s = s[:start] + new_method + s[end:]

# Preserve the existing flip guards. If a flip/catch-up is active, queue only
# the calendar update and retry after the animation has settled.
old_guard = """    if-eqz p0, :cond_5

    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnim;->isPlaying()Z

    move-result v0

    if-eqz v0, :cond_0

    goto :goto_3

    .line 845"""
new_guard = """    if-eqz p0, :cond_5

    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnim;->isPlaying()Z
    move-result v0
    if-nez v0, :cond_calendar_queue

    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCatchingUp:Z
    if-nez v0, :cond_calendar_queue

    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sNeedsCatchup:Z
    if-nez v0, :cond_calendar_queue

    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->isInteractive(Landroid/content/Context;)Z
    move-result v0
    if-eqz v0, :cond_calendar_queue

    sget-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sHandler:Landroid/os/Handler;
    if-eqz v0, :cond_calendar_direct
    sget-object v1, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarRefresh:Ljava/lang/Runnable;
    if-eqz v1, :cond_calendar_direct
    invoke-virtual {v0, v1}, Landroid/os/Handler;->removeCallbacks(Ljava/lang/Runnable;)V

    :cond_calendar_direct
    const/4 v0, 0x0
    sput-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarPending:Z
    goto :cond_0

    :cond_calendar_queue
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->refreshCalendarSoon(Landroid/content/Context;)V
    goto :goto_3

    .line 845"""
s = replace_once(s, old_guard, new_guard, "pushCalendar animation-safe queue")

new_run = """.method public run()V
    .locals 3

    iget-object v2, p0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$2;->val$app:Landroid/content/Context;
    invoke-static {v2}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->isInteractive(Landroid/content/Context;)Z
    move-result v0
    if-eqz v0, :done

    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnim;->isPlaying()Z
    move-result v0
    if-nez v0, :retry

    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCatchingUp:Z
    if-nez v0, :retry

    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sNeedsCatchup:Z
    if-nez v0, :retry

    const/4 v0, 0x0
    sput-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarPending:Z
    invoke-static {v2}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->pushCalendar(Landroid/content/Context;)V
    return-void

    :retry
    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->-$Nest$sfgetsHandler()Landroid/os/Handler;
    move-result-object v0
    if-eqz v0, :done
    const-wide/16 v1, 0x12c
    invoke-virtual {v0, p0, v1, v2}, Landroid/os/Handler;->postDelayed(Ljava/lang/Runnable;J)Z

    :done
    return-void
.end method"""
old_run_start = t.index(".method public run()V")
old_run_end = t.index("\n.end method", old_run_start) + len("\n.end method")
t = t[:old_run_start] + new_run + t[old_run_end:]

# Schedule the next local midnight exactly as the original HTC Calendar does:
# Calendar.add(DATE, 1), zero H/M/S/ms, RTC alarm, exact-and-idle with fallback.
midnight_method = """.method private static scheduleMidnight(Landroid/content/Context;)V
    .locals 8

    invoke-static {}, Ljava/util/Calendar;->getInstance()Ljava/util/Calendar;
    move-result-object v0

    const/4 v1, 0x5
    const/4 v2, 0x1
    invoke-virtual {v0, v1, v2}, Ljava/util/Calendar;->add(II)V

    const/16 v1, 0xb
    const/4 v2, 0x0
    invoke-virtual {v0, v1, v2}, Ljava/util/Calendar;->set(II)V
    const/16 v1, 0xc
    invoke-virtual {v0, v1, v2}, Ljava/util/Calendar;->set(II)V
    const/16 v1, 0xd
    invoke-virtual {v0, v1, v2}, Ljava/util/Calendar;->set(II)V
    const/16 v1, 0xe
    invoke-virtual {v0, v1, v2}, Ljava/util/Calendar;->set(II)V

    new-instance v1, Landroid/content/Intent;
    const-class v3, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;
    invoke-direct {v1, p0, v3}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
    const-string v3, "com.htc.widget.weatherclock.action.CALENDAR_MIDNIGHT"
    invoke-virtual {v1, v3}, Landroid/content/Intent;->setAction(Ljava/lang/String;)Landroid/content/Intent;

    const v3, 0x4d49444e
    const/high16 v4, 0xc000000
    invoke-static {p0, v3, v1, v4}, Landroid/app/PendingIntent;->getBroadcast(Landroid/content/Context;ILandroid/content/Intent;I)Landroid/app/PendingIntent;
    move-result-object v3

    const-string v4, "alarm"
    invoke-virtual {p0, v4}, Landroid/content/Context;->getSystemService(Ljava/lang/String;)Ljava/lang/Object;
    move-result-object v4
    check-cast v4, Landroid/app/AlarmManager;
    if-eqz v4, :done

    invoke-virtual {v0}, Ljava/util/Calendar;->getTimeInMillis()J
    move-result-wide v5
    const/4 v2, 0x0

    :try_start_0
    invoke-virtual {v4, v2, v5, v6, v3}, Landroid/app/AlarmManager;->setExactAndAllowWhileIdle(IJLandroid/app/PendingIntent;)V
    :try_end_0
    .catch Ljava/lang/SecurityException; {:try_start_0 .. :try_end_0} :catch_0

    goto :done

    :catch_0
    move-exception v7
    invoke-virtual {v0}, Ljava/util/Calendar;->getTimeInMillis()J
    move-result-wide v5
    invoke-virtual {v4, v2, v5, v6, v3}, Landroid/app/AlarmManager;->setAndAllowWhileIdle(IJLandroid/app/PendingIntent;)V

    :done
    return-void
.end method

"""
schedule_anchor = ".method public static schedule(Landroid/content/Context;)V\n"
if "method private static scheduleMidnight" not in s:
    if s.count(schedule_anchor) != 1:
        raise SystemExit("schedule method anchor missing/ambiguous")
    s = s.replace(schedule_anchor, midnight_method + schedule_anchor, 1)

# Arm only while the widget is active; schedule() is already called on boot,
# time/time-zone changes, widget lifecycle and unlock-related recovery.
active_anchor = """    if-nez v0, :cond_1

    .line 73
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->cancel(Landroid/content/Context;)V"""
if active_anchor not in s:
    # Accept the source formatting used by the checked baseline.
    active_anchor = """    if-nez v0, :cond_1

    .line 73
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->cancel(Landroid/content/Context;)V"""
# Insert after the active-widget guard's :cond_1 label.
s = replace_once(
    s,
    "    :cond_1\n    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCatchingUp:Z",
    "    :cond_1\n    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->scheduleMidnight(Landroid/content/Context;)V\n\n    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCatchingUp:Z",
    "arm midnight from active schedule",
)

# Midnight is a calendar-only event: queue the refresh and reschedule, without
# invoking catch-up or starting a flip animation.
receive_anchor = "    invoke-static {p1, p2}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnimV3;->onAction(Landroid/content/Context;Ljava/lang/String;)V\n"
receive_branch = """    const-string v0, "com.htc.widget.weatherclock.action.CALENDAR_MIDNIGHT"
    invoke-virtual {v0, p2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :calendar_midnight_continue
    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->refreshCalendarSoon(Landroid/content/Context;)V
    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->schedule(Landroid/content/Context;)V
    return-void

    :calendar_midnight_continue
"""
if "calendar_midnight_continue" not in s:
    s = replace_once(s, receive_anchor, receive_anchor + receive_branch, "midnight receiver branch")

# Register the custom alarm action on the existing non-exported receiver.
manifest_anchor = '<action android:name="android.intent.action.TIMEZONE_CHANGED"/>\n                <action android:name="android.intent.action.LOCALE_CHANGED"/>'
manifest_replacement = '<action android:name="android.intent.action.TIMEZONE_CHANGED"/>\n                <action android:name="com.htc.widget.weatherclock.action.CALENDAR_MIDNIGHT"/>\n                <action android:name="android.intent.action.LOCALE_CHANGED"/>'
m = replace_once(m, manifest_anchor, manifest_replacement, "FlipClockTicker manifest filter")

ticker.write_text(s)
task.write_text(t)
manifest.write_text(m)
print("Original-HTC-style midnight alarm and animation-safe calendar queue applied.")
