#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(sys.argv[1])
base = root / "smali_classes2/com/htc/widget/weatherclock/openmeteo"
ticker = base / "FlipClockTicker.smali"
s = ticker.read_text()

def once(src, old, new, label):
    n = src.count(old)
    if n != 1:
        raise SystemExit(f"{label}: expected exactly one match, found {n}")
    return src.replace(old, new, 1)

# Keep the existing flip scheduler intact; only arm an independent midnight alarm
# after the existing active-widget check succeeds.
schedule_anchor = """    .line 76
    :cond_1
    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCatchingUp:Z"""
schedule_patch = """    .line 76
    :cond_1
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->scheduleMidnight(Landroid/content/Context;)V

    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCatchingUp:Z"""
s = once(s, schedule_anchor, schedule_patch, "schedule midnight hook")

# Intercept only our explicit alarm action, before the normal flip/tick path.
receive_anchor = """    invoke-static {p1, p2}, Lcom/htc/widget/weatherclock/openmeteo/ClockLog;->tick(Landroid/content/Context;Ljava/lang/String;)V"""
receive_patch = """    const-string v0, "com.htc.widget.weatherclock.action.CALENDAR_MIDNIGHT"
    invoke-virtual {v0, p2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :cond_not_calendar_midnight

    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->scheduleMidnight(Landroid/content/Context;)V
    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->queueMidnightRefresh(Landroid/content/Context;)V
    return-void

    :cond_not_calendar_midnight
    invoke-static {p1, p2}, Lcom/htc/widget/weatherclock/openmeteo/ClockLog;->tick(Landroid/content/Context;Ljava/lang/String;)V"""
s = once(s, receive_anchor, receive_patch, "midnight action dispatch")

# Cache the next local midnight so repeated ordinary scheduler calls do not
# repeatedly reset an exact alarm. Recompute automatically after date/time/zone changes.
field_anchor = ".field private static sSettle:Ljava/lang/Runnable;\n"
s = once(s, field_anchor, field_anchor + ".field private static sMidnightScheduledFor:J\n", "midnight cache field")

methods = r"""
.method public static scheduleMidnight(Landroid/content/Context;)V
    .locals 10

    if-eqz p0, :done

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

    invoke-virtual {v0}, Ljava/util/Calendar;->getTimeInMillis()J
    move-result-wide v7

    sget-wide v1, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sMidnightScheduledFor:J
    cmp-long v9, v7, v1
    if-nez v9, :schedule_alarm
    goto :done

    :schedule_alarm
    const-string v1, "alarm"
    invoke-virtual {p0, v1}, Landroid/content/Context;->getSystemService(Ljava/lang/String;)Ljava/lang/Object;
    move-result-object v3
    check-cast v3, Landroid/app/AlarmManager;
    if-eqz v3, :done

    new-instance v4, Landroid/content/Intent;
    const-class v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;
    invoke-direct {v4, p0, v0}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
    const-string v0, "com.htc.widget.weatherclock.action.CALENDAR_MIDNIGHT"
    invoke-virtual {v4, v0}, Landroid/content/Intent;->setAction(Ljava/lang/String;)Landroid/content/Intent;
    move-result-object v4

    const v1, 0x43414c4d
    const v2, 0xc000000
    invoke-static {p0, v1, v4, v2}, Landroid/app/PendingIntent;->getBroadcast(Landroid/content/Context;ILandroid/content/Intent;I)Landroid/app/PendingIntent;
    move-result-object v6

    const/4 v1, 0x0
    :try_start_alarm
    invoke-virtual {v3, v1, v7, v8, v6}, Landroid/app/AlarmManager;->setExactAndAllowWhileIdle(IJLandroid/app/PendingIntent;)V
    :try_end_alarm
    .catch Ljava/lang/Throwable; {:try_start_alarm .. :try_end_alarm} :fallback_alarm

    goto :store_alarm

    :fallback_alarm
    move-exception v9
    invoke-virtual {v3, v1, v7, v8, v6}, Landroid/app/AlarmManager;->setAndAllowWhileIdle(IJLandroid/app/PendingIntent;)V

    :store_alarm
    sput-wide v7, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sMidnightScheduledFor:J

    :done
    return-void
.end method

.method public static queueMidnightRefresh(Landroid/content/Context;)V
    .locals 3

    if-eqz p0, :done

    invoke-virtual {p0}, Landroid/content/Context;->getApplicationContext()Landroid/content/Context;
    move-result-object v0
    if-eqz v0, :context_ready
    move-object p0, v0

    :context_ready
    sget-object v1, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sHandler:Landroid/os/Handler;
    if-nez v1, :handler_ready

    new-instance v1, Landroid/os/Handler;
    invoke-static {}, Landroid/os/Looper;->getMainLooper()Landroid/os/Looper;
    move-result-object v0
    invoke-direct {v1, v0}, Landroid/os/Handler;-><init>(Landroid/os/Looper;)V
    sput-object v1, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sHandler:Landroid/os/Handler;

    :handler_ready
    new-instance v2, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$7;
    invoke-direct {v2, p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$7;-><init>(Landroid/content/Context;)V
    invoke-virtual {v1, v2}, Landroid/os/Handler;->post(Ljava/lang/Runnable;)Z

    :done
    return-void
.end method
"""
# Insert before schedule() so the public methods are in the direct-method section.
insert_anchor = ".method public static schedule(Landroid/content/Context;)V"
s = once(s, insert_anchor, methods + "\n" + insert_anchor, "midnight methods insertion")
ticker.write_text(s)

task = r""".class Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$7;
.super Ljava/lang/Object;
.source "FlipClockTicker.java"

# interfaces
.implements Ljava/lang/Runnable;

# instance fields
.field final synthetic val$app:Landroid/content/Context;

# direct methods
.method constructor <init>(Landroid/content/Context;)V
    .locals 0
    iput-object p1, p0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$7;->val$app:Landroid/content/Context;
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

# virtual methods
.method public run()V
    .locals 4

    iget-object v0, p0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$7;->val$app:Landroid/content/Context;

    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnim;->isPlaying()Z
    move-result v1
    if-eqz v1, :refresh

    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->-$$Nest$sfgetsHandler()Landroid/os/Handler;
    move-result-object v1
    if-eqz v1, :done

    const-wide/16 v2, 0x1f4
    invoke-virtual {v1, p0, v2, v3}, Landroid/os/Handler;->postDelayed(Ljava/lang/Runnable;J)Z
    goto :done

    :refresh
    invoke-static {v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->pushCalendar(Landroid/content/Context;)V

    :done
    return-void
.end method
"""
(base / "FlipClockTicker$7.smali").write_text(task)
print("Independent local-midnight alarm and animation-safe calendar queue applied.")
