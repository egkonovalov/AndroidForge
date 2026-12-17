#!/usr/bin/env python3
"""Wire the persisted leading-zero preference into source-level hour selection."""
from pathlib import Path
import sys

ROOT = Path(sys.argv[1])

FLIP = "Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;"
HELPER = FLIP + "->showLeadingZero(Landroid/content/Context;)Z"
FIELD = FLIP + "->sShowLeadingZero:Z"


def read(rel):
    p = ROOT / rel
    if not p.is_file():
        raise SystemExit(f"Missing decoded source: {rel}")
    return p.read_text(encoding="utf-8")


def write(rel, text):
    (ROOT / rel).write_text(text, encoding="utf-8")


def method_edit(rel, signature, edit):
    src = read(rel)
    start = src.find(signature)
    if start < 0:
        raise SystemExit(f"Method not found: {rel} :: {signature}")
    end = src.find(".end method", start)
    if end < 0:
        raise SystemExit(f"Unterminated method: {rel} :: {signature}")
    body = src[start:end]
    changed = edit(body)
    if changed == body:
        raise SystemExit(f"No change made: {rel} :: {signature}")
    write(rel, src[:start] + changed + src[end:])


def insert_after_branch(rel, signature, branch, snippet, label):
    def edit(body):
        if body.count(branch) != 1:
            raise SystemExit(f"{label}: expected one branch {branch!r}, found {body.count(branch)}")
        return body.replace(branch, branch + "\n" + snippet, 1)
    method_edit(rel, signature, edit)


# Shared preference helper. Reads always refresh the in-process cache so animation
# classes without a Context parameter use the current setting, not a stale default.
flip_rel = "smali_classes3/com/htc/widget/weatherclock/openmeteo/FlipStyle.smali"
flip_src = read(flip_rel)
if "sShowLeadingZero:Z" not in flip_src:
    marker = "# direct methods"
    if flip_src.count(marker) != 1:
        raise SystemExit("FlipStyle direct-method insertion point is not unique")
    flip_src = flip_src.replace(
        marker,
        ".field public static sShowLeadingZero:Z\n\n" + marker,
        1,
    )

helper = r'''
.method public static showLeadingZero(Landroid/content/Context;)Z
    .locals 3

    if-eqz p0, :leading_zero_default
    const-string v0, "flip_clock_setup"
    const/4 v1, 0x0
    invoke-virtual {p0, v0, v1}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
    move-result-object v0
    const-string v1, "show_leading_zero"
    const/4 v2, 0x1
    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z
    move-result v0
    sput-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->sShowLeadingZero:Z
    return v0

    :leading_zero_default
    const/4 v0, 0x1
    sput-boolean v0, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->sShowLeadingZero:Z
    return v0
.end method

.method public static setLeadingZero(Landroid/content/Context;Z)V
    .locals 3

    if-eqz p0, :leading_zero_set_done
    sput-boolean p1, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->sShowLeadingZero:Z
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
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshLeadingZeroWidgets(Landroid/content/Context;)V
    :leading_zero_set_done
    return-void
.end method

.method private static refreshLeadingZeroWidgets(Landroid/content/Context;)V
    .locals 2

    const-class v0, Lcom/htc/widget/weatherclock/ClockDigital;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshLeadingZeroProvider(Landroid/content/Context;Ljava/lang/Class;)V
    const-class v0, Lcom/htc/widget/weatherclock/WeatherClock3x2;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshLeadingZeroProvider(Landroid/content/Context;Ljava/lang/Class;)V
    const-class v0, Lcom/htc/widget/weatherclock/WeatherClock4x2;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshLeadingZeroProvider(Landroid/content/Context;Ljava/lang/Class;)V
    const-class v0, Lcom/htc/widget/weatherclock/WeatherTransClock4x1;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshLeadingZeroProvider(Landroid/content/Context;Ljava/lang/Class;)V
    return-void
.end method

.method private static refreshLeadingZeroProvider(Landroid/content/Context;Ljava/lang/Class;)V
    .locals 4

    invoke-static {p0}, Landroid/appwidget/AppWidgetManager;->getInstance(Landroid/content/Context;)Landroid/appwidget/AppWidgetManager;
    move-result-object v0
    new-instance v1, Landroid/content/ComponentName;
    invoke-direct {v1, p0, p1}, Landroid/content/ComponentName;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
    invoke-virtual {v0, v1}, Landroid/appwidget/AppWidgetManager;->getAppWidgetIds(Landroid/content/ComponentName;)[I
    move-result-object v1
    array-length v2, v1
    if-lez v2, :leading_zero_refresh_done
    new-instance v2, Landroid/content/Intent;
    invoke-direct {v2, p0, p1}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
    const-string v3, "android.appwidget.action.APPWIDGET_UPDATE"
    invoke-virtual {v2, v3}, Landroid/content/Intent;->setAction(Ljava/lang/String;)Landroid/content/Intent;
    const-string v3, "appWidgetIds"
    invoke-virtual {v2, v3, v1}, Landroid/content/Intent;->putExtra(Ljava/lang/String;[I)Landroid/content/Intent;
    invoke-virtual {p0, v2}, Landroid/content/Context;->sendBroadcast(Landroid/content/Intent;)V
    :leading_zero_refresh_done
    return-void
.end method
'''
if "->showLeadingZero(Landroid/content/Context;)Z" not in flip_src:
    first_method = flip_src.find(".method ")
    if first_method < 0:
        raise SystemExit("FlipStyle has no method insertion point")
    flip_src = flip_src[:first_method] + helper + "\n" + flip_src[first_method:]
write(flip_rel, flip_src)

# Settings row uses the app's existing Switch factory and BoolChoice interface.
settings_rel = "smali_classes3/com/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity.smali"
def add_settings_row(body):
    if "Использовать начальный ноль" in body or "ExternalSyntheticLambda31" in body:
        raise SystemExit("Leading-zero settings row already exists")
    header = '    const-string v2, "\\u0414\\u0438\\u0437\\u0430\\u0439\\u043d \\u0447\\u0430\\u0441\\u043e\\u0432"'
    header_pos = body.find(header)
    if header_pos < 0 or body.find(header, header_pos + 1) >= 0:
        raise SystemExit("Could not uniquely locate the Design of clocks section")
    selector = "    invoke-direct {p0, v4, v5, v7}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->radios([Ljava/lang/String;ILcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$IntChoice;)Landroid/widget/RadioGroup;"
    selector_pos = body.find(selector, header_pos)
    if selector_pos < 0 or body.find(selector, selector_pos + 1) >= 0:
        raise SystemExit("Clock-design selector invocation is not unique")
    anchor = "    invoke-virtual {v2, v4}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V"
    position = body.find(anchor, selector_pos)
    if position < 0:
        raise SystemExit("Could not locate clock-design selector insertion point")
    position += len(anchor)
    # Keep build() register state untouched: delegate row construction to a
    # dedicated method instead of borrowing live registers in the long method.
    return body[:position] + "\n    invoke-direct {p0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->appendLeadingZeroPreferenceRow()V\n" + body[position:]

method_edit(settings_rel, ".method private build()V", add_settings_row)

# Dedicated method keeps the large build() method's live register values intact.
settings_src = read(settings_rel)
if ".method private appendLeadingZeroPreferenceRow()V" in settings_src:
    raise SystemExit("appendLeadingZeroPreferenceRow already exists")
helper_method = r'''
.method private appendLeadingZeroPreferenceRow()V
    .locals 3

    const-string v0, "\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u0442\u044c \u043d\u0430\u0447\u0430\u043b\u044c\u043d\u044b\u0439 \u043d\u043e\u043b\u044c"
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->showLeadingZero(Landroid/content/Context;)Z
    move-result v1
    new-instance v2, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31;
    invoke-direct {v2, p0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31;-><init>(Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;)V
    invoke-direct {p0, v0, v1, v2}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->toggle(Ljava/lang/String;ZLcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$BoolChoice;)Landroid/widget/Switch;
    move-result-object v0
    iget-object v1, p0, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->mList:Landroid/widget/LinearLayout;
    invoke-virtual {v1, v0}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V
    return-void
.end method
'''
settings_src = settings_src.rstrip() + "\n\n" + helper_method
write(settings_rel, settings_src)

lambda_rel = "smali_classes3/com/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31.smali"
lambda_path = ROOT / lambda_rel
if lambda_path.exists():
    raise SystemExit("Lambda31 class already exists")
lambda_path.write_text(r'''.class public final synthetic Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity$$ExternalSyntheticLambda31;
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
    invoke-virtual {v0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->getApplicationContext()Landroid/content/Context;
    move-result-object v0
    invoke-static {v0, p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->setLeadingZero(Landroid/content/Context;Z)V
    return-void
.end method
''', encoding="utf-8")

# Classic, compact, and transparent renderers: ON routes to the two-slot branch;
# OFF keeps the original center-only branch. The checks occur before digits are applied.
views = [
    ("smali/com/htc/widget/weatherclock/view/ClockDigitalView.smali",
     ".method private setHourValue(IIIZ)V",
     "    if-ge p3, v3, :cond_1",
     "    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/ClockDigitalView;->getContext()Landroid/content/Context;\n    move-result-object v3\n    invoke-static {v3}, "+FLIP+"->showLeadingZero(Landroid/content/Context;)Z\n    move-result v3\n    if-nez v3, :cond_1",
     "ClockDigitalView"),
    ("smali/com/htc/widget/weatherclock/view/WeatherClock3x2View.smali",
     ".method private setHourValue(III)V",
     "    if-ge p3, v2, :cond_1",
     "    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherClock3x2View;->getContext()Landroid/content/Context;\n    move-result-object v2\n    invoke-static {v2}, "+FLIP+"->showLeadingZero(Landroid/content/Context;)Z\n    move-result v2\n    if-nez v2, :cond_1",
     "WeatherClock3x2View"),
    ("smali/com/htc/widget/weatherclock/view/WeatherTransClock4x1ViewSingle.smali",
     ".method private setHourValue(III)V",
     "    if-ge p3, v2, :cond_2",
     "    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherTransClock4x1ViewSingle;->getContext()Landroid/content/Context;\n    move-result-object v2\n    invoke-static {v2}, "+FLIP+"->showLeadingZero(Landroid/content/Context;)Z\n    move-result v2\n    if-nez v2, :cond_2",
     "TransparentSingle"),
    ("smali/com/htc/widget/weatherclock/view/WeatherTransClock4x1ViewDual.smali",
     ".method private setHourValue(III)V",
     "    if-ge p3, v0, :cond_0",
     "    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherTransClock4x1ViewDual;->getContext()Landroid/content/Context;\n    move-result-object v0\n    invoke-static {v0}, "+FLIP+"->showLeadingZero(Landroid/content/Context;)Z\n    move-result v0\n    if-nez v0, :cond_0",
     "TransparentDual"),
    ("smali/com/htc/widget/weatherclock/view/WeatherClock4x2ViewDual.smali",
     ".method private setHourValue(IIII)V",
     "    if-ge p4, v3, :cond_0",
     "    invoke-static {v1}, "+FLIP+"->showLeadingZero(Landroid/content/Context;)Z\n    move-result v3\n    if-nez v3, :cond_0",
     "ClassicDual"),
    ("smali/com/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle.smali",
     ".method private setHourValue(I)V",
     "    if-ge p1, v3, :cond_0",
     "    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->getContext()Landroid/content/Context;\n    move-result-object v3\n    invoke-static {v3}, "+FLIP+"->showLeadingZero(Landroid/content/Context;)Z\n    move-result v3\n    if-nez v3, :cond_0",
     "ClassicSingle"),
]
for rel, sig, branch, snippet, label in views:
    insert_after_branch(rel, sig, branch, snippet, label)

# V1/V2 have no Context parameter in setHour(); cache the preference at the
# Context-bearing idle entry and make the decision inside setHour before frame setup.
for version, line in [("V1", "    .line 157"), ("V2", "    .line 148")]:
    rel = f"smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipAnim{version}.smali"
    push_sig = ".method private static pushIdle(Landroid/content/Context;)V"
    push = read(rel)
    start = push.find(push_sig); end = push.find(".end method", start)
    if start < 0 or end < 0:
        raise SystemExit(f"FlipAnim{version}: pushIdle missing")
    body = push[start:end]
    anchor = f"    sget v3, Lcom/htc/widget/weatherclock/openmeteo/FlipAnim{version};->sNewH:I"
    if body.count(anchor) != 1:
        raise SystemExit(f"FlipAnim{version}: idle hour anchor missing")
    body = body.replace(anchor,
        f"    invoke-static {{p0}}, {FLIP}->showLeadingZero(Landroid/content/Context;)Z\n"
        + anchor, 1)
    push = push[:start] + body + push[end:]
    write(rel, push)

    set_sig = ".method private static setHour(Landroid/widget/RemoteViews;Landroid/content/res/Resources;Ljava/lang/String;I)V"
    branch = "    if-ge v9, v15, :cond_3"
    snippet = f"    sget-boolean v13, {FIELD}\n    if-nez v13, :leading_zero_keep_center"
    # OFF falls through into the original center-only branch; ON jumps to tens branch.
    snippet = f"    sget-boolean v13, {FIELD}\n    if-nez v13, :cond_3"
    insert_after_branch(rel, set_sig, branch, snippet, f"FlipAnim{version}")

# V3's hour(I)[I has no Context argument; its Context-bearing prepare/restore
# entry points refresh the shared cached value before hour arrays are generated.
v3 = "smali_classes3/com/htc/widget/weatherclock/openmeteo/FlipAnimV3.smali"
for sig in [
    ".method private static prepare(Landroid/content/Context;)V",
    ".method private static restore(Landroid/content/Context;)V",
]:
    def prime(body):
        first_nl = body.find("\n")
        insertion = f"\n    invoke-static {{p0}}, {HELPER}\n"
        if HELPER in body:
            raise SystemExit(f"V3 cache already primed in {sig}")
        return body[:first_nl] + insertion + body[first_nl:]
    method_edit(v3, sig, prime)

insert_after_branch(
    v3,
    ".method private static hour(I)[I",
    "    if-ge p0, v5, :cond_1",
    f"    sget-boolean v6, {FIELD}\n    if-nez v6, :cond_1",
    "FlipAnimV3 hour array",
)

# The ticker's independent RemoteViews builder reads the preference directly.
def ticker_edit(body):
    if ".locals 19" not in body:
        raise SystemExit("FlipClockTicker locals changed; refusing unsafe register edit")
    branch = "    if-ge v11, v14, :cond_5"
    if body.count(branch) != 1:
        raise SystemExit("FlipClockTicker hour branch is not unique")
    body = body.replace(".locals 19", ".locals 20", 1)
    snippet = f"    move-object/from16 v15, p0\n    invoke-static {{v15}}, {HELPER}\n    move-result v15\n    if-nez v15, :cond_5"
    return body.replace(branch, branch + "\n" + snippet, 1)

method_edit(
    "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipClockTicker.smali",
    ".method private static buildTimeViews(Landroid/content/Context;I)Landroid/widget/RemoteViews;",
    ticker_edit,
)

# Restore the Russian label that differs in the no-zero source APK.
weather_rel = "smali_classes3/com/htc/widget/weatherclock/openmeteo/BreezyWeather.smali"
weather = read(weather_rel)
if weather.count('const-string v1, "Feels like "') == 1:
    weather = weather.replace(
        'const-string v1, "Feels like "',
        r'const-string v1, "\u041e\u0449\u0443\u0449\u0430\u0435\u0442\u0441\u044f \u043a\u0430\u043a "',
        1,
    )
elif 'const-string v1, "\u041e\u0449\u0443\u0449\u0430\u0435\u0442\u0441\u044f \u043a\u0430\u043a "' not in weather:
    raise SystemExit("Unexpected BreezyWeather label; refusing unrelated modification")
write(weather_rel, weather)

# Final structural checks: all renderer paths must consult the same persisted key.
for rel, *_ in views:
    if HELPER not in read(rel):
        raise SystemExit(f"Preference read missing from {rel}")
for rel in [
    "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipAnimV1.smali",
    "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipAnimV2.smali",
    "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipClockTicker.smali",
    v3,
]:
    if HELPER not in read(rel) and FIELD not in read(rel):
        raise SystemExit(f"Preference integration missing from {rel}")
if "show_leading_zero" not in read(flip_rel):
    raise SystemExit("Preference key missing")
if "ExternalSyntheticLambda31" not in read(settings_rel):
    raise SystemExit("Settings UI row missing")

print("Leading-zero setting wired into settings, classic/compact/transparent views, V1/V2/V3, and FlipClockTicker.")
