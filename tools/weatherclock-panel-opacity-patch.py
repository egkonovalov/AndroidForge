#!/usr/bin/env python3
from pathlib import Path

ROOT = Path("decoded")
def edit(path, old, new, count=1):
    p = ROOT / path
    s = p.read_text()
    if old not in s:
        raise SystemExit(f"PATCH FAILED: anchor missing in {path}: {old[:100]!r}")
    s = s.replace(old, new, count)
    p.write_text(s)

flip = "smali_classes3/com/htc/widget/weatherclock/openmeteo/FlipStyle.smali"
p = ROOT / flip
s = p.read_text()
if "classicPanelOpacity" not in s:
    methods = """
.method public static classicPanelOpacity(Landroid/content/Context;)I
    .locals 3
    if-eqz p0, :default
    const-string v0, "flip_clock_setup"
    const/4 v1, 0x0
    invoke-virtual {p0, v0, v1}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
    move-result-object v0
    const-string v1, "classic_panel_opacity"
    const/16 v2, 0x64
    invoke-interface {v0, v1, v2}, Landroid/content/SharedPreferences;->getInt(Ljava/lang/String;I)I
    move-result v0
    return v0
    :default
    const/16 v0, 0x64
    return v0
.end method

.method public static applyClassicPanelOpacity(Landroid/content/Context;Landroid/widget/RemoteViews;)V
    .locals 4
    if-eqz p0, :done
    if-eqz p1, :done
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->classicPanelOpacity(Landroid/content/Context;)I
    move-result v0
    int-to-float v0, v0
    const/high16 v1, 0x42c80000
    div-float/2addr v0, v1
    const-string v1, "setAlpha"
    sget v2, Lcom/htc/widget/weatherclock/sub/R$id;->action_divider:I
    invoke-virtual {p1, v2, v1, v0}, Landroid/widget/RemoteViews;->setFloat(ILjava/lang/String;F)V
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->classic(Landroid/content/Context;)Z
    move-result v2
    if-eqz v2, :modern_panel
    sget v2, Lcom/htc/widget/weatherclock/sub/R$id;->notification_main_column:I
    goto :apply_second_panel
    :modern_panel
    sget v2, Lcom/htc/widget/weatherclock/sub/R$id;->background_panel:I
    :apply_second_panel
    invoke-virtual {p1, v2, v1, v0}, Landroid/widget/RemoteViews;->setFloat(ILjava/lang/String;F)V
    sget v2, Lcom/htc/widget/weatherclock/sub/R$id;->right_side:I
    invoke-virtual {p1, v2, v1, v0}, Landroid/widget/RemoteViews;->setFloat(ILjava/lang/String;F)V
    :done
    return-void
.end method

.method public static refreshClassicPanelWidget(Landroid/content/Context;)V
    .locals 7
    if-eqz p0, :done
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->classicPanelOpacity(Landroid/content/Context;)I
    move-result v0
    int-to-float v0, v0
    const/high16 v1, 0x42c80000
    div-float/2addr v0, v1
    invoke-static {p0}, Landroid/appwidget/AppWidgetManager;->getInstance(Landroid/content/Context;)Landroid/appwidget/AppWidgetManager;
    move-result-object v1
    new-instance v2, Landroid/content/ComponentName;
    const-class v3, Lcom/htc/widget/weatherclock/WeatherClock4x2;
    invoke-direct {v2, p0, v3}, Landroid/content/ComponentName;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
    invoke-virtual {v1, v2}, Landroid/appwidget/AppWidgetManager;->getAppWidgetIds(Landroid/content/ComponentName;)[I
    move-result-object v3
    array-length v4, v3
    if-lez v4, :done
    invoke-virtual {p0}, Landroid/content/Context;->getPackageName()Ljava/lang/String;
    move-result-object v4
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->layout4x2(Landroid/content/Context;)I
    move-result v5
    new-instance v6, Landroid/widget/RemoteViews;
    invoke-direct {v6, v4, v5}, Landroid/widget/RemoteViews;-><init>(Ljava/lang/String;I)V
    const-string v4, "setAlpha"
    sget v5, Lcom/htc/widget/weatherclock/sub/R$id;->action_divider:I
    invoke-virtual {v6, v5, v4, v0}, Landroid/widget/RemoteViews;->setFloat(ILjava/lang/String;F)V
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->classic(Landroid/content/Context;)Z
    move-result v5
    if-eqz v5, :modern_refresh_panel
    sget v5, Lcom/htc/widget/weatherclock/sub/R$id;->notification_main_column:I
    goto :apply_refresh_panel
    :modern_refresh_panel
    sget v5, Lcom/htc/widget/weatherclock/sub/R$id;->background_panel:I
    :apply_refresh_panel
    invoke-virtual {v6, v5, v4, v0}, Landroid/widget/RemoteViews;->setFloat(ILjava/lang/String;F)V
    sget v5, Lcom/htc/widget/weatherclock/sub/R$id;->right_side:I
    invoke-virtual {v6, v5, v4, v0}, Landroid/widget/RemoteViews;->setFloat(ILjava/lang/String;F)V
    invoke-virtual {v1, v3, v6}, Landroid/appwidget/AppWidgetManager;->partiallyUpdateAppWidget([ILandroid/widget/RemoteViews;)V
    :done
    return-void
.end method

.method public static setClassicPanelOpacity(Landroid/content/Context;I)V
    .locals 3
    if-eqz p0, :done
    if-ltz p1, :min
    const/16 v0, 0x64
    if-gt p1, v0, :max
    goto :save
    :min
    const/4 p1, 0x0
    goto :save
    :max
    const/16 p1, 0x64
    :save
    const-string v0, "flip_clock_setup"
    const/4 v1, 0x0
    invoke-virtual {p0, v0, v1}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
    move-result-object v0
    invoke-interface {v0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;
    move-result-object v0
    const-string v1, "classic_panel_opacity"
    invoke-interface {v0, v1, p1}, Landroid/content/SharedPreferences$Editor;->putInt(Ljava/lang/String;I)Landroid/content/SharedPreferences$Editor;
    move-result-object v0
    invoke-interface {v0}, Landroid/content/SharedPreferences$Editor;->apply()V
    :done
    return-void
.end method

"""
    s = s + "\n" + methods
    p.write_text(s)

settings = "smali_classes3/com/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity.smali"
anchor = """    invoke-direct {p0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->appendLeadingZeroPreferenceRow()V"""
edit(settings, anchor, """    invoke-direct {p0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->appendClassicPanelOpacityRow()V

""" + anchor)
p = ROOT / settings
s = p.read_text()
if ".method private appendClassicPanelOpacityRow()V" not in s:
    method = """
.method private appendClassicPanelOpacityRow()V
    .locals 5
    const-string v0, "\\u0420\\u0435\\u0433\\u0443\\u043b\\u0438\\u0440\\u043e\\u0432\\u043a\\u0430 \\u0441\\u0442\\u0435\\u043f\\u0435\\u043d\\u0438 \\u043d\\u0435\\u043f\\u0440\\u043e\\u0437\\u0440\\u0430\\u0447\\u043d\\u043e\\u0441\\u0442\\u0438 \\u043f\\u043e\\u0434\\u043b\\u043e\\u0436\\u043a\\u0438"
    invoke-direct {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->label(Ljava/lang/String;)Landroid/widget/TextView;
    move-result-object v0
    iget-object v1, p0, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->mList:Landroid/widget/LinearLayout;
    invoke-virtual {v1, v0}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V
    const-string v0, "100%"
    invoke-direct {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->label(Ljava/lang/String;)Landroid/widget/TextView;
    move-result-object v0
    invoke-static {p0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->classicPanelOpacity(Landroid/content/Context;)I
    move-result v1
    new-instance v2, Ljava/lang/StringBuilder;
    invoke-direct {v2}, Ljava/lang/StringBuilder;-><init>()V
    invoke-virtual {v2, v1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    move-result-object v2
    const-string v3, "%"
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    move-result-object v2
    invoke-virtual {v2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v0, v2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V
    iget-object v2, p0, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->mList:Landroid/widget/LinearLayout;
    invoke-virtual {v2, v0}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V
    new-instance v2, Landroid/widget/SeekBar;
    invoke-direct {v2, p0}, Landroid/widget/SeekBar;-><init>(Landroid/content/Context;)V
    const/16 v3, 0x64
    invoke-virtual {v2, v3}, Landroid/widget/SeekBar;->setMax(I)V
    invoke-virtual {v2, v1}, Landroid/widget/SeekBar;->setProgress(I)V
    new-instance v3, Lcom/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener;
    invoke-direct {v3, p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener;-><init>(Landroid/content/Context;Landroid/widget/TextView;)V
    invoke-virtual {v2, v3}, Landroid/widget/SeekBar;->setOnSeekBarChangeListener(Landroid/widget/SeekBar$OnSeekBarChangeListener;)V
    iget-object v3, p0, Lcom/htc/widget/weatherclock/openmeteo/WeatherSettingsActivity;->mList:Landroid/widget/LinearLayout;
    invoke-virtual {v3, v2}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V
    return-void
.end method

"""
    s = s.replace(".method protected onCreate(Landroid/os/Bundle;)V", method + ".method protected onCreate(Landroid/os/Bundle;)V")
    p.write_text(s)

widgetview = "smali/com/htc/widget/weatherclock/util/WidgetView.smali"
edit(widgetview,
"""    invoke-virtual {v0, p2}, Lcom/htc/widget/weatherclock/util/WeatherClock;->getAllViews(Lcom/htc/widget/weatherclock/util/WidgetData;)Landroid/widget/RemoteViews;

    move-result-object v0

    iput-object v0, p0, Lcom/htc/widget/weatherclock/util/WidgetView;->mRemoteViews:Landroid/widget/RemoteViews;""",
"""    invoke-virtual {v0, p2}, Lcom/htc/widget/weatherclock/util/WeatherClock;->getAllViews(Lcom/htc/widget/weatherclock/util/WidgetData;)Landroid/widget/RemoteViews;

    move-result-object v0

    iget v1, p0, Lcom/htc/widget/weatherclock/util/WidgetView;->mWidgetType:I
    const/4 v2, 0x6
    if-ne v1, v2, :skip_classic_opacity
    invoke-static {p1, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyClassicPanelOpacity(Landroid/content/Context;Landroid/widget/RemoteViews;)V
    :skip_classic_opacity
    iput-object v0, p0, Lcom/htc/widget/weatherclock/util/WidgetView;->mRemoteViews:Landroid/widget/RemoteViews;""")

listener = ROOT / "smali_classes3/com/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener.smali"
listener.parent.mkdir(parents=True, exist_ok=True)
listener.write_text(""".class public final Lcom/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener;
.super Ljava/lang/Object;
.implements Landroid/widget/SeekBar$OnSeekBarChangeListener;

.field private final context:Landroid/content/Context;
.field private final valueView:Landroid/widget/TextView;

.method public constructor <init>(Landroid/content/Context;Landroid/widget/TextView;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lcom/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener;->context:Landroid/content/Context;
    iput-object p2, p0, Lcom/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener;->valueView:Landroid/widget/TextView;
    return-void
.end method

.method public onProgressChanged(Landroid/widget/SeekBar;IZ)V
    .locals 3
    iget-object v0, p0, Lcom/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener;->context:Landroid/content/Context;
    invoke-static {v0, p2}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->setClassicPanelOpacity(Landroid/content/Context;I)V
    new-instance v0, Ljava/lang/StringBuilder;
    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V
    invoke-virtual {v0, p2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    move-result-object v0
    const-string v1, "%"
    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    move-result-object v0
    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v0
    iget-object v1, p0, Lcom/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener;->valueView:Landroid/widget/TextView;
    invoke-virtual {v1, v0}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V
    return-void
.end method

.method public onStartTrackingTouch(Landroid/widget/SeekBar;)V
    .locals 0
    return-void
.end method

.method public onStopTrackingTouch(Landroid/widget/SeekBar;)V
    .locals 1
    iget-object v0, p0, Lcom/htc/widget/weatherclock/openmeteo/ClassicPanelOpacityListener;->context:Landroid/content/Context;
    invoke-static {v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshClassicPanelWidget(Landroid/content/Context;)V
    return-void
.end method
""")

print("Applied classic panel opacity patch.")

# Preserve the selected opacity on every partial widget refresh.  These paths
# bypass WidgetView and otherwise replace the alpha action with default state.
def inject(path, anchor, replacement):
    p = ROOT / path
    s = p.read_text()
    if replacement.strip() in s:
        return
    if anchor not in s:
        raise SystemExit(f"PATCH FAILED: refresh anchor missing in {path}: {anchor!r}")
    p.write_text(s.replace(anchor, replacement, 1))

ticker = "smali_classes2/com/htc/widget/weatherclock/openmeteo/FlipClockTicker.smali"
inject(ticker,
"""    invoke-static {v0, v4, v3}, Lcom/htc/widget/weatherclock/openmeteo/WidgetLog;->partial(Landroid/appwidget/AppWidgetManager;ILandroid/widget/RemoteViews;)V""",
"""    invoke-static {p0, v3}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyClassicPanelOpacity(Landroid/content/Context;Landroid/widget/RemoteViews;)V
    invoke-static {v0, v4, v3}, Lcom/htc/widget/weatherclock/openmeteo/WidgetLog;->partial(Landroid/appwidget/AppWidgetManager;ILandroid/widget/RemoteViews;)V""")
inject(ticker,
"""    invoke-static {v0, v6, v5}, Lcom/htc/widget/weatherclock/openmeteo/WidgetLog;->partial(Landroid/appwidget/AppWidgetManager;ILandroid/widget/RemoteViews;)V""",
"""    invoke-static {p0, v5}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyClassicPanelOpacity(Landroid/content/Context;Landroid/widget/RemoteViews;)V
    invoke-static {v0, v6, v5}, Lcom/htc/widget/weatherclock/openmeteo/WidgetLog;->partial(Landroid/appwidget/AppWidgetManager;ILandroid/widget/RemoteViews;)V""")
# rebuildWidget() applies calendar/weather overlays after creating RemoteViews.
# Set panel alpha only after those overlays, immediately before full/partial push.
ticker_path = ROOT / ticker
ticker_text = ticker_path.read_text()
early = """    .line 996
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyClassicPanelOpacity(Landroid/content/Context;Landroid/widget/RemoteViews;)V

"""
ticker_text = ticker_text.replace(early, "", 1)
final_anchor = """    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherBar;->apply(Landroid/content/Context;Landroid/widget/RemoteViews;)V

    .line 1000"""
final_replacement = """    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/WeatherBar;->apply(Landroid/content/Context;Landroid/widget/RemoteViews;)V

    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyClassicPanelOpacity(Landroid/content/Context;Landroid/widget/RemoteViews;)V

    .line 1000"""
if final_anchor not in ticker_text: raise Error("WeatherBar final anchor missing")
ticker_path.write_text(ticker_text.replace(final_anchor,final_replacement,1))

iconfx = "smali_classes3/com/htc/widget/weatherclock/openmeteo/IconFx.smali"
p = ROOT / iconfx
s = p.read_text()
push_sig = ".method private static push(Landroid/content/Context;Landroid/widget/RemoteViews;)V"
push_start = s.index(push_sig)
push_end = s.index(".end method", push_start)
push_method = s[push_start:push_end]
if "move-object v4, p0" not in push_method:
    if ".locals 4" not in push_method:
        raise SystemExit("PATCH FAILED: IconFx.push locals anchor missing")
    push_method = push_method.replace(".locals 4", ".locals 5\n    move-object v4, p0", 1)
    s = s[:push_start] + push_method + s[push_end:]
anchor = """    invoke-static {v0, v3, p1}, Lcom/htc/widget/weatherclock/openmeteo/WidgetLog;->partial(Landroid/appwidget/AppWidgetManager;ILandroid/widget/RemoteViews;)V"""
repl = """    invoke-static {v4, p1}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyClassicPanelOpacity(Landroid/content/Context;Landroid/widget/RemoteViews;)V
    invoke-static {v0, v3, p1}, Lcom/htc/widget/weatherclock/openmeteo/WidgetLog;->partial(Landroid/appwidget/AppWidgetManager;ILandroid/widget/RemoteViews;)V"""
if anchor not in s: raise SystemExit("PATCH FAILED: IconFx.push anchor missing")
s = s.replace(anchor, repl, 1)
p.write_text(s)

weatheranim = "smali_classes3/com/htc/widget/weatherclock/openmeteo/WeatherAnim.smali"
inject(weatheranim,
"""    array-length p0, v3""",
"""    invoke-static {p0, v4}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->applyClassicPanelOpacity(Landroid/content/Context;Landroid/widget/RemoteViews;)V
    array-length p0, v3""")

# WeatherChange.settle(Context) has no RemoteViews parameter; do not inject here.

# Note: IconFx.push() reuses p0 as a widget-id array after the AppWidgetManager
# query, so its Context argument is overwritten. Use the original Context saved
# before that query in a dedicated local register instead.


# Mirror forecast_row visibility onto its independent background-only layer.
forecast = ROOT / "smali_classes3/com/htc/widget/weatherclock/openmeteo/WidgetForecast.smali"
fs = forecast.read_text()
visible = """    const/4 p0, 0x0

    invoke-virtual {p1, v0, p0}, Landroid/widget/RemoteViews;->setViewVisibility(II)V

    .line 54
    return-void"""
visible_new = """    const/4 p0, 0x0

    invoke-virtual {p1, v0, p0}, Landroid/widget/RemoteViews;->setViewVisibility(II)V

    sget v2, Lcom/htc/widget/weatherclock/sub/R$id;->right_side:I
    invoke-virtual {p1, v2, p0}, Landroid/widget/RemoteViews;->setViewVisibility(II)V

    .line 54
    return-void"""
hidden = """    const/16 p0, 0x8

    invoke-virtual {p1, v0, p0}, Landroid/widget/RemoteViews;->setViewVisibility(II)V

    .line 47
    return-void"""
hidden_new = """    const/16 p0, 0x8

    invoke-virtual {p1, v0, p0}, Landroid/widget/RemoteViews;->setViewVisibility(II)V

    sget v2, Lcom/htc/widget/weatherclock/sub/R$id;->right_side:I
    invoke-virtual {p1, v2, p0}, Landroid/widget/RemoteViews;->setViewVisibility(II)V

    .line 47
    return-void"""
if visible_new not in fs:
    if visible not in fs: raise SystemExit("PATCH FAILED: WidgetForecast visible anchor missing")
    fs=fs.replace(visible,visible_new,1)
if hidden_new not in fs:
    if hidden not in fs: raise SystemExit("PATCH FAILED: WidgetForecast hidden anchor missing")
    fs=fs.replace(hidden,hidden_new,1)
forecast.write_text(fs)
