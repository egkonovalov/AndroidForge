#!/usr/bin/env python3
"""Minimal pending-calendar refresh patch; does not touch flip timing/catch-up logic."""
from pathlib import Path
import sys

root = Path(sys.argv[1])
ticker = root / "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipClockTicker.smali"
task = root / "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipClockTicker$2.smali"
receiver = root / "smali/com/htc/widget/weatherclock/util/WidgetReceiver.smali"
observer = root / "smali_classes2/com/htc/widget/weatherclock/openmeteo/CalendarEvents$1.smali"

s = ticker.read_text()
t = task.read_text()
r = receiver.read_text()
o = observer.read_text()

def once(src, old, new, label):
    n = src.count(old)
    if n != 1:
        raise SystemExit(f"{label}: expected exactly one match, found {n}")
    return src.replace(old, new, 1)

# One pending flag and one reusable callback. No changes to pushCalendar/pushTime/FlipAnim.
anchor = ".field private static sSettle:Ljava/lang/Runnable;\n"
s = once(s, anchor, anchor +
    ".field private static volatile sCalendarPending:Z\n" +
    ".field private static sCalendarRefresh:Ljava/lang/Runnable;\n",
    "calendar state fields")

start = s.index(".method private static refreshCalendarSoon(Landroid/content/Context;)V")
end = s.index("\n.end method", start) + len("\n.end method")
method = """.method private static declared-synchronized refreshCalendarSoon(Landroid/content/Context;)V
    .locals 2

    if-eqz p0, :done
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
    if-nez v0, :callback_ready
    new-instance v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$2;
    invoke-direct {v0, p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$2;-><init>(Landroid/content/Context;)V
    sput-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarRefresh:Ljava/lang/Runnable;

    :callback_ready
    sget-object v1, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sHandler:Landroid/os/Handler;
    invoke-virtual {v1, v0}, Landroid/os/Handler;->removeCallbacks(Ljava/lang/Runnable;)V
    invoke-virtual {v1, v0}, Landroid/os/Handler;->post(Ljava/lang/Runnable;)Z

    :done
    return-void
.end method"""
s = s[:start] + method + s[end:]

# Public entry points: a date event records pending; later broadcasts resume it.
insert_at = s.index("\n.method private static restoreShown(")
api = """
.method public static requestCalendarRefresh(Landroid/content/Context;)V
    .locals 0
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->refreshCalendarSoon(Landroid/content/Context;)V
    return-void
.end method

.method public static resumeCalendarRefresh(Landroid/content/Context;)V
    .locals 1
    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarPending:Z
    if-eqz v0, :done
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->refreshCalendarSoon(Landroid/content/Context;)V
    :done
    return-void
.end method
"""
helper = """
.method static runPendingCalendarRefresh(Landroid/content/Context;)V
    .locals 4
    if-eqz p0, :done
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->isInteractive(Landroid/content/Context;)Z
    move-result v0
    if-eqz v0, :done
    invoke-static {}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnim;->isPlaying()Z
    move-result v0
    if-nez v0, :retry
    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCatchingUp:Z
    if-nez v0, :retry
    sget-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sNeedsCatchup:Z
    if-nez v0, :retry
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->pushCalendar(Landroid/content/Context;)V
    const/4 v0, 0x0
    sput-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarPending:Z
    return-void
    :retry
    sget-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sHandler:Landroid/os/Handler;
    sget-object v1, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->sCalendarRefresh:Ljava/lang/Runnable;
    if-eqz v0, :done
    if-eqz v1, :done
    const-wide/16 v2, 0x1f4
    invoke-virtual {v0, v1, v2, v3}, Landroid/os/Handler;->postDelayed(Ljava/lang/Runnable;J)Z
    :done
    return-void
.end method
"""
s = s[:insert_at] + api + helper + s[insert_at:]

# Receiver: remember DATE_CHANGED, then resume pending refresh after the normal scheduling path.
old = """.method public onReceive(Landroid/content/Context;Landroid/content/Intent;)V
    .locals 0

    .prologue
    .line 16
    invoke-direct {p0, p1, p2}, Lcom/htc/widget/weatherclock/util/WidgetReceiver;->updateRemoteViews(Landroid/content/Context;Landroid/content/Intent;)V

    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->schedule(Landroid/content/Context;)V

    .line 17
    return-void
.end method"""
new = """.method public onReceive(Landroid/content/Context;Landroid/content/Intent;)V
    .locals 2

    if-eqz p2, :normal_update
    invoke-virtual {p2}, Landroid/content/Intent;->getAction()Ljava/lang/String;
    move-result-object v0
    const-string v1, "android.intent.action.DATE_CHANGED"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :normal_update
    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->requestCalendarRefresh(Landroid/content/Context;)V

    :normal_update
    invoke-direct {p0, p1, p2}, Lcom/htc/widget/weatherclock/util/WidgetReceiver;->updateRemoteViews(Landroid/content/Context;Landroid/content/Intent;)V
    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->schedule(Landroid/content/Context;)V
    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->resumeCalendarRefresh(Landroid/content/Context;)V
    return-void
.end method"""
r = once(r, old, new, "WidgetReceiver.onReceive")

# Single callback retries only while the screen is interactive and flip/catch-up is busy.
run_start = t.index(".method public run()V")
run_end = t.index("\n.end method", run_start) + len("\n.end method")
run = """.method public run()V
    .locals 1
    iget-object v0, p0, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker$2;->val$app:Landroid/content/Context;
    invoke-static {v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->runPendingCalendarRefresh(Landroid/content/Context;)V
    return-void
.end method"""
t = t[:run_start] + run + t[run_end:]

# ContentObserver is an independent refresh path; queue the request instead of
# calling pushCalendar directly, which drops it while a flip is active.
old_observer = """    iget-object p1, p0, Lcom/htc/widget/weatherclock/openmeteo/CalendarEvents$1;->val$app:Landroid/content/Context;

    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->pushCalendar(Landroid/content/Context;)V"""
new_observer = """    iget-object p1, p0, Lcom/htc/widget/weatherclock/openmeteo/CalendarEvents$1;->val$app:Landroid/content/Context;

    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipClockTicker;->requestCalendarRefresh(Landroid/content/Context;)V"""
o = once(o, old_observer, new_observer, "CalendarEvents$1.onChange")

ticker.write_text(s)
task.write_text(t)
receiver.write_text(r)
observer.write_text(o)
print("Applied pending calendar refresh patch with private-state access kept in parent class.")

