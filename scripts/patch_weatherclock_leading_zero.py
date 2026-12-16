#!/usr/bin/env python3
"""Add a global show-leading-zero switch to the HTC WeatherClock baseline.

Renderer patching remains disabled until diagnostics cover every clock mode.
"""
from pathlib import Path
import sys

ROOT = Path(sys.argv[1])


def edit(rel, old, new, label):
    path = ROOT / rel
    source = path.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected exactly one anchor in {rel}, found {count}")
    path.write_text(source.replace(old, new, 1), encoding="utf-8")


flip = "smali_classes3/com/htc/widget/weatherclock/openmeteo/FlipStyle.smali"
helper = r'''
.method public static showLeadingZero(Landroid/content/Context;)Z
    .locals 3

    if-eqz p0, :default_true
    const-string v0, "flip_clock_setup"
    const/4 v1, 0x0
    invoke-virtual {p0, v0, v1}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
    move-result-object v0
    const-string v1, "show_leading_zero"
    const/4 v2, 0x1
    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z
    move-result v0
    return v0

    :default_true
    const/4 v0, 0x1
    return v0
.end method

.method public static applyLeadingZero(Landroid/widget/RemoteViews;Landroid/content/Context;I)V
    .locals 5

    if-eqz p0, :done
    if-eqz p1, :done
    if-ltz p2, :done
    const/16 v0, 0xa
    if-ge p2, v0, :done
    invoke-static {p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z
    move-result v0
    if-nez v0, :done

    invoke-virtual {p1}, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
    move-result-object v1
    invoke-virtual {p1}, Landroid/content/Context;->getPackageName()Ljava/lang/String;
    move-result-object v2
    const-string v3, "id"
    const/16 v4, 0x8

    const-string v0, "digital_hour_tens"
    invoke-virtual {v1, v0, v3, v2}, Landroid/content/res/Resources;->getIdentifier(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)I
    move-result v0
    if-eqz v0, :hide_b
    invoke-virtual {p0, v0, v4}, Landroid/widget/RemoteViews;->setViewVisibility(II)V

    :hide_b
    const-string v0, "digital_hour_tens_b"
    invoke-virtual {v1, v0, v3, v2}, Landroid/content/res/Resources;->getIdentifier(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)I
    move-result v0
    if-eqz v0, :hide_flip
    invoke-virtual {p0, v0, v4}, Landroid/widget/RemoteViews;->setViewVisibility(II)V

    :hide_flip
    const-string v0, "digital_hour_tens_flip"
    invoke-virtual {v1, v0, v3, v2}, Landroid/content/res/Resources;->getIdentifier(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)I
    move-result v0
    if-eqz v0, :done
    invoke-virtual {p0, v0, v4}, Landroid/widget/RemoteViews;->setViewVisibility(II)V
    :done
    return-void
.end method

.method public static setLeadingZero(Landroid/content/Context;Z)V
    .locals 2

    if-eqz p0, :done
    const-string v0, "flip_clock_setup"
    const/4 v1, 0x0
    invoke-virtual {p0, v0, v1}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
    move-result-object v0
    invoke-interface {v0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;
    move-result-object v0
    const-string v1, "show_leading_zero"
    invoke-interface {v0, v1, p1}, Landroid/content/SharedPreferences$Editor;->putBoolean(Ljava/lang/String;Z)Landroid/content/SharedPreferences$Editor;
    move-result-object v0
    invoke-interface {v0}, Landroid/content/SharedPreferences$Editor;->apply()V
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshDigitalWidgets(Landroid/content/Context;)V
    :done
    return-void
.end method

.method private static refreshDigitalWidgets(Landroid/content/Context;)V
    .locals 1

    const-class v0, Lcom/htc/widget/weatherclock/ClockDigital;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshProvider(Landroid/content/Context;Ljava/lang/Class;)V
    const-class v0, Lcom/htc/widget/weatherclock/WeatherClock3x2;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshProvider(Landroid/content/Context;Ljava/lang/Class;)V
    const-class v0, Lcom/htc/widget/weatherclock/WeatherClock4x2;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshProvider(Landroid/content/Context;Ljava/lang/Class;)V
    const-class v0, Lcom/htc/widget/weatherclock/WeatherTransClock4x1;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshProvider(Landroid/content/Context;Ljava/lang/Class;)V
    return-void
.end method

.method private static refreshProvider(Landroid/content/Context;Ljava/lang/Class;)V
    .locals 4

    invoke-static {p0}, Landroid/appwidget/AppWidgetManager;->getInstance(Landroid/content/Context;)Landroid/appwidget/AppWidgetManager;
    move-result-object v0
    new-instance v1, Landroid/content/ComponentName;
    invoke-direct {v1, p0, p1}, Landroid/content/ComponentName;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
    invoke-virtual {v0, v1}, Landroid/appwidget/AppWidgetManager;->getAppWidgetIds(Landroid/content/ComponentName;)[I
    move-result-object v1
    array-length v2, v1
    if-lez v2, :done
    new-instance v2, Landroid/content/Intent;
    invoke-direct {v2, p0, p1}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
    const-string v3, "android.appwidget.action.APPWIDGET_UPDATE"
    invoke-virtual {v2, v3}, Landroid/content/Intent;->setAction(Ljava/lang/String;)Landroid/content/Intent;
    const-string v3, "appWidgetIds"
    invoke-virtual {v2, v3, v1}, Landroid/content/Intent;->putExtra(Ljava/lang/String;[I)Landroid/content/Intent;
    invoke-virtual {p0, v2}, Landroid/content/Context;->sendBroadcast(Landroid/content/Intent;)V
    :done
    return-void
.end method
'''
anchor = ".method public static toggle(Landroid/content/Context;)Ljava/lang/String;"
path = ROOT / flip
source = path.read_text(encoding="utf-8")
if source.count(anchor) != 1:
    raise SystemExit("FlipStyle insertion anchor not unique")
path.write_text(source.replace(anchor, helper + "\n" + anchor, 1), encoding="utf-8")

checks = [
    ("smali/com/htc/widget/weatherclock/view/ClockDigitalView.smali",
     "    if-ge p3, v3, :cond_1",
     "    if-ge p3, v3, :cond_1\n    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/ClockDigitalView;->getContext()Landroid/content/Context;\n    move-result-object v3\n    invoke-static {v3}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z\n    move-result v3\n    if-nez v3, :cond_1",
     "ClockDigitalView"),
    ("smali/com/htc/widget/weatherclock/view/WeatherClock3x2View.smali",
     "    if-ge p3, v2, :cond_1",
     "    if-ge p3, v2, :cond_1\n    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherClock3x2View;->getContext()Landroid/content/Context;\n    move-result-object v2\n    invoke-static {v2}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z\n    move-result v2\n    if-nez v2, :cond_1",
     "WeatherClock3x2View"),
    ("smali/com/htc/widget/weatherclock/view/WeatherTransClock4x1ViewSingle.smali",
     "    if-ge p3, v2, :cond_2",
     "    if-ge p3, v2, :cond_2\n    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherTransClock4x1ViewSingle;->getContext()Landroid/content/Context;\n    move-result-object v2\n    invoke-static {v2}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z\n    move-result v2\n    if-nez v2, :cond_2",
     "WeatherTransClock4x1ViewSingle"),
    ("smali/com/htc/widget/weatherclock/view/WeatherTransClock4x1ViewDual.smali",
     "    if-ge p3, v0, :cond_0",
     "    if-ge p3, v0, :cond_0\n    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherTransClock4x1ViewDual;->getContext()Landroid/content/Context;\n    move-result-object v0\n    invoke-static {v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z\n    move-result v0\n    if-nez v0, :cond_0",
     "WeatherTransClock4x1ViewDual"),
    ("smali/com/htc/widget/weatherclock/view/WeatherClock4x2ViewDual.smali",
     "    if-ge p4, v3, :cond_0",
     "    if-ge p4, v3, :cond_0\n    invoke-static {v1}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z\n    move-result v3\n    if-nez v3, :cond_0",
     "WeatherClock4x2ViewDual"),
]
for rel, old, new, label in checks:
    edit(rel, old, new, label)

flip_single = r'''.method private setHourValue(I)V
    .locals 5

    const/4 v4, 0x0
    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->getContext()Landroid/content/Context;
    move-result-object v1
    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->getAppWidgetId()I
    move-result v2
    iget-object v0, p0, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->mRemoteViews:Landroid/widget/RemoteViews;

    sget v3, Lcom/htc/widget/weatherclock/sub/R$id;->digital_hour_center:I
    invoke-static {v0, v1, v2, v3, v4}, Lcom/htc/widget/weatherclock/openmeteo/FlipDigits;->apply(Landroid/widget/RemoteViews;Landroid/content/Context;III)V

    invoke-static {v1}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z
    move-result v3
    if-nez v3, :show_tens
    const/16 v3, 0xa
    if-ge p1, v3, :show_tens

    sget v3, Lcom/htc/widget/weatherclock/sub/R$id;->digital_hour_tens:I
    const/4 v4, 0x0
    invoke-static {v0, v1, v2, v3, v4}, Lcom/htc/widget/weatherclock/openmeteo/FlipDigits;->apply(Landroid/widget/RemoteViews;Landroid/content/Context;III)V
    goto :set_units

    :show_tens
    div-int/lit8 v4, p1, 0xa
    invoke-direct {p0, v4}, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->getNumberResource(I)I
    move-result v4
    sget v3, Lcom/htc/widget/weatherclock/sub/R$id;->digital_hour_tens:I
    invoke-static {v0, v1, v2, v3, v4}, Lcom/htc/widget/weatherclock/openmeteo/FlipDigits;->apply(Landroid/widget/RemoteViews;Landroid/content/Context;III)V

    :set_units
    rem-int/lit8 v4, p1, 0xa
    invoke-direct {p0, v4}, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->getNumberResource(I)I
    move-result v4
    sget v3, Lcom/htc/widget/weatherclock/sub/R$id;->digital_hour_units:I
    invoke-static {v0, v1, v2, v3, v4}, Lcom/htc/widget/weatherclock/openmeteo/FlipDigits;->apply(Landroid/widget/RemoteViews;Landroid/content/Context;III)V
    return-void
.end method'''
rel = "smali/com/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle.smali"
path = ROOT / rel
source = path.read_text(encoding="utf-8")
start = source.index(".method private setHourValue(I)V")
end = source.index(".end method", start) + len(".end method")
path.write_text(source[:start] + flip_single + source[end:], encoding="utf-8")

activity = "smali_classes3/com/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity.smali"
old = r'''    invoke-virtual {v2, v4}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 147'''
new = r'''    invoke-virtual {v2, v4}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    const-string v4, "\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u0442\u044c \u043d\u0430\u0447\u0430\u043b\u044c\u043d\u044b\u0439 \u043d\u043e\u043b\u044c"
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z
    move-result v5
    new-instance v7, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31;
    invoke-direct {v7, p0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31;-><init>(Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;)V
    invoke-direct {p0, v4, v5, v7}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->toggle(Ljava/lang/String;ZLcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$BoolChoice;)Landroid/widget/Switch;
    move-result-object v4
    invoke-virtual {v2, v4}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 147'''
edit(activity, old, new, "WeatherSettingsActivity UI")

lambda_method = r'''
.method synthetic lambda$build$31$com-htc-widget-weatherclock-openmeteo-WeatherSettingsActivity(Z)V
    .locals 0

    invoke-static {p0, p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->setLeadingZero(Landroid/content/Context;Z)V
    return-void
.end method
'''
path = ROOT / activity
source = path.read_text(encoding="utf-8")
anchor = ".method protected onCreate(Landroid/os/Bundle;)V"
if source.count(anchor) != 1:
    raise SystemExit("WeatherSettingsActivity lambda insertion anchor not unique")
path.write_text(source.replace(anchor, lambda_method + "\n" + anchor, 1), encoding="utf-8")

lambda_class = r'''.class public final synthetic Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31;
.super Ljava/lang/Object;
.source "D8$$SyntheticClass"

# interfaces
.implements Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$BoolChoice;

# instance fields
.field public final synthetic f$0:Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;

# direct methods
.method public synthetic constructor <init>(Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;)V
    .locals 0

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31;->f$0:Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;
    return-void
.end method

# virtual methods
.method public final on(Z)V
    .locals 1

    iget-object v0, p0, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31;->f$0:Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;
    invoke-virtual {v0, p1}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->lambda$build$31$com-htc-widget-weatherclock-openmeteo-WeatherSettingsActivity(Z)V
    return-void
.end method
'''
new_class = ROOT / "smali_classes3/com/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31.smali"
if new_class.exists():
    raise SystemExit("Synthetic lambda class already exists")
new_class.write_text(lambda_class, encoding="utf-8")




# Keep the original Context before apply() reuses p1 for the package name.
# During flip animation this method can restore the tens view to VISIBLE;
# re-apply the preference only for the actual digital_hour_tens view and digit 0.
flip_digits = ROOT / "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipDigits.smali"
source = flip_digits.read_text(encoding="utf-8")
method_start = source.index(".method public static apply(Landroid/widget/RemoteViews;Landroid/content/Context;III)V")
method_end = source.index(".end method", method_start) + len(".end method")
method = source[method_start:method_end]

method = method.replace("    .locals 8", "    .locals 9", 1)

context_anchor = """    move-result p4

    .line 17"""
if method.count(context_anchor) != 1:
    raise SystemExit("FlipDigits Context capture anchor not unique")
method = method.replace(context_anchor, """    move-result p4
    move-object v8, p1

    .line 17""", 1)

# Enforce preference after setHalf() writes the animated layers.
final_anchor = """    :goto_5
    return-void"""
final_guard = """    :goto_5
    invoke-virtual {v6, p3}, Landroid/content/res/Resources;->getResourceEntryName(I)Ljava/lang/String;
    move-result-object v3
    const-string v4, "digital_hour_tens"
    invoke-virtual {v4, v3}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v3
    if-eqz v3, :leading_zero_guard_done
    if-nez v7, :leading_zero_guard_done
    invoke-static {v8}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z
    move-result v3
    if-nez v3, :leading_zero_guard_done
    const/16 v3, 0x8
    invoke-virtual {p0, p3, v3}, Landroid/widget/RemoteViews;->setViewVisibility(II)V
    :leading_zero_guard_done
    return-void"""
if method.count(final_anchor) != 1:
    raise SystemExit("FlipDigits final-frame anchor not unique inside apply()")
method = method.replace(final_anchor, final_guard, 1)
source = source[:method_start] + method + source[method_end:]
flip_digits.write_text(source, encoding="utf-8")

# Re-apply the preference only after the animation engine has rendered its final idle frame.
# FlipDigits.apply() alone is insufficient: V1/V2 pushIdle() calls setHour() again after a flip.
def patch_after_once(rel, method_sig, old, new, label):
    path = ROOT / rel
    source = path.read_text(encoding="utf-8")
    start = source.index(method_sig)
    end = source.index(".end method", start)
    method = source[start:end]
    count = method.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected one final-idle anchor, found {count}")
    method = method.replace(old, new, 1)
    path.write_text(source[:start] + method + source[end:], encoding="utf-8")

patch_after_once(
    "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipAnimV1.smali",
    ".method private static pushIdle(Landroid/content/Context;)V",
    """    invoke-static {v0, v1, v2, v3}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnimV1;->setHour(Landroid/widget/RemoteViews;Landroid/content/res/Resources;Ljava/lang/String;I)V

    .line 157""",
    """    invoke-static {v0, v1, v2, v3}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnimV1;->setHour(Landroid/widget/RemoteViews;Landroid/content/res/Resources;Ljava/lang/String;I)V
    invoke-static {v0, p0, v3}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyLeadingZero(Landroid/widget/RemoteViews;Landroid/content/Context;I)V

    .line 157""",
    "FlipAnimV1 pushIdle",
)

patch_after_once(
    "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipAnimV2.smali",
    ".method private static pushIdle(Landroid/content/Context;)V",
    """    invoke-static {v0, v1, v2, v3}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnimV2;->setHour(Landroid/widget/RemoteViews;Landroid/content/res/Resources;Ljava/lang/String;I)V

    .line 148""",
    """    invoke-static {v0, v1, v2, v3}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnimV2;->setHour(Landroid/widget/RemoteViews;Landroid/content/res/Resources;Ljava/lang/String;I)V
    invoke-static {v0, p0, v3}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyLeadingZero(Landroid/widget/RemoteViews;Landroid/content/Context;I)V

    .line 148""",
    "FlipAnimV2 pushIdle",
)

# V3's default HTC animation settles through its own RemoteViews path.
patch_after_once(
    "smali_classes3/com/htc/widget/weatherclock/openmeteo/FlipAnimV3.smali",
    ".method private static settle(Landroid/content/Context;)V",
    """    sget-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipAnimV3;->sIconHandover:Lcom/htc/widget/weatherclock/openmeteo/IconFx$Handover;""",
    """    invoke-static {}, Ljava/util/Calendar;->getInstance()Ljava/util/Calendar;
    move-result-object v5
    invoke-static {p0}, Landroid/text/format/DateFormat;->is24HourFormat(Landroid/content/Context;)Z
    move-result v6
    invoke-static {v5, v6}, Lcom/htc/widget/weatherclock/openmeteo/FlipAnimV3;->displayHour(Ljava/util/Calendar;Z)I
    move-result v5
    invoke-static {v2, p0, v5}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyLeadingZero(Landroid/widget/RemoteViews;Landroid/content/Context;I)V

    sget-object v0, Lcom/htc/widget/weatherclock/openmeteo/FlipAnimV3;->sIconHandover:Lcom/htc/widget/weatherclock/openmeteo/IconFx$Handover;""",
    "FlipAnimV3 settle",
)

print("Patched global leading-zero preference and all digital hour renderers.")
