#!/usr/bin/env python3
"""Apply a narrowly scoped, idempotent WeatherClock calendar-refresh queue patch."""
from pathlib import Path
import sys

root = Path(sys.argv[1])
base = root / "smali_classes2/com/htc/widget/weatherclock/openmeteo"
ticker = base / "FlipClockTicker.smali"
task = base / "FlipClockTicker$2.smali"

s = ticker.read_text()
t = task.read_text()

def replace_once(src: str, old: str, new: str, label: str) -> str:
    n = src.count(old)
    if n != 1:
        raise SystemExit(f"{label}: expected one match, found {n}")
    return src.replace(old, new, 1)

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

old_schedule = """    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCatchingUp:Z

    if-nez v0, :cond_4

    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sNeedsCatchup:Z

    if-nez v0, :cond_4

    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnim;->isPlaying()Z

    move-result v0

    if-nez v0, :cond_4

    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->isInteractive(Landroid/content/Context;)Z

    move-result v0

    if-eqz v0, :cond_4

    .line 90
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->refreshCalendarSoon(Landroid/content/Context;)V

    .line 92
    :cond_4"""
new_schedule = """    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarPending:Z
    if-eqz v0, :cond_4

    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->isInteractive(Landroid/content/Context;)Z
    move-result v0
    if-eqz v0, :cond_4

    .line 90
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->refreshCalendarSoon(Landroid/content/Context;)V

    .line 92
    :cond_4"""
s = replace_once(s, old_schedule, new_schedule, "schedule calendar gate")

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
s = replace_once(s, old_guard, new_guard, "pushCalendar guard")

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
    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->-$$Nest$sfgetsHandler()Landroid/os/Handler;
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

ticker.write_text(s)
task.write_text(t)
print("WeatherClock calendar queue patch applied.")
