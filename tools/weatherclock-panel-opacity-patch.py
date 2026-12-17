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

.method public static refreshClassicPanelWidget(Landroid/content/Context;)V
    .locals 1
    if-eqz p0, :done
    const-class v0, Lcom/htc/widget/weatherclock/WeatherClock4x2;
    invoke-static {p0, v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->refreshProvider(Landroid/content/Context;Ljava/lang/Class;)V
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
    const-string v0, "\\u041f\\u0440\\u043e\\u0437\\u0440\\u0430\\u0447\\u043d\\u043e\\u0441\\u0442\\u044c \\u043f\\u043e\\u0434\\u043b\\u043e\\u0436\\u043a\\u0438"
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

view = "smali/com/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle.smali"
p = ROOT / view
s = p.read_text()
if "applyClassicPanelOpacity" not in s:
    helper = """
.method private applyClassicPanelOpacity(Landroid/widget/RemoteViews;)V
    .locals 5
    invoke-virtual {p0}, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->getContext()Landroid/content/Context;
    move-result-object v0
    invoke-static {v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->classic(Landroid/content/Context;)Z
    move-result v1
    if-eqz v1, :done
    invoke-static {v0}, Lcom/htc/widget/weatherclock/openmeteo/FlipStyle;->classicPanelOpacity(Landroid/content/Context;)I
    move-result v1
    int-to-float v1, v1
    const/high16 v2, 0x42c80000
    div-float/2addr v1, v2
    const-string v3, "setAlpha"
    sget v2, Lcom/htc/widget/weatherclock/sub/R$id;->action_divider:I
    invoke-virtual {p1, v2, v3, v1}, Landroid/widget/RemoteViews;->setFloat(ILjava/lang/String;F)V
    sget v2, Lcom/htc/widget/weatherclock/sub/R$id;->notification_main_column:I
    invoke-virtual {p1, v2, v3, v1}, Landroid/widget/RemoteViews;->setFloat(ILjava/lang/String;F)V
    :done
    return-void
.end method

"""
    s = s.replace(".method public getAllViews(Lcom/htc/widget/weatherclock/util/WidgetData;)Landroid/widget/RemoteViews;", helper + ".method public getAllViews(Lcom/htc/widget/weatherclock/util/WidgetData;)Landroid/widget/RemoteViews;")
    import re
    pattern = r'(    invoke-virtual \{p0\}, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->getRemoteViews\(\)Landroid/widget/RemoteViews;\s+move-result-object v0)'
    replacement = r'\1' + "\n\n    invoke-direct {p0, v0}, Lcom/htc/widget/weatherclock/view/WeatherClock4x2ViewSingle;->applyClassicPanelOpacity(Landroid/widget/RemoteViews;)V"
    s, count = re.subn(pattern, replacement, s)
    if count != 2:
        raise SystemExit(f"Expected two RemoteViews creation blocks, found {count}")
    p.write_text(s)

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
    .locals 0
    return-void
.end method
""")

# Give the five-day forecast's decorative background its own RemoteViews target.
forecast_layout = ROOT / "res/layout/specific_weather_clock_4x2_for_5x5.xml"
forecast_xml = forecast_layout.read_text()
forecast_bg = '<ImageView android:layout_width="fill_parent" android:layout_height="wrap_content" android:layout_marginTop="23.0dip" android:src="@drawable/clock_a_half_minute_day" android:scaleType="fitXY" android:layout_alignTop="@id/action_mode_close_button" android:layout_alignBottom="@id/action_mode_close_button" />'
forecast_bg_id = '<ImageView android:id="@id/notification_main_column" android:layout_width="fill_parent" android:layout_height="wrap_content" android:layout_marginTop="23.0dip" android:src="@drawable/clock_a_half_minute_day" android:scaleType="fitXY" android:layout_alignTop="@id/action_mode_close_button" android:layout_alignBottom="@id/action_mode_close_button" />'
if forecast_bg in forecast_xml:
    forecast_layout.write_text(forecast_xml.replace(forecast_bg, forecast_bg_id, 1))
elif forecast_bg_id not in forecast_xml:
    raise SystemExit("PATCH FAILED: five-day forecast background ImageView anchor missing")

print("Applied classic panel opacity patch.")
