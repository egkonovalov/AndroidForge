from pathlib import Path
import os
root=Path(os.environ.get("DECODE_ROOT", "decoded"))
out=[]
for p in sorted((root/"res/layout").glob("*.xml")):
    if any(k in p.name.lower() for k in ("forecast","5x5","weather_clock")):
        s=p.read_text(errors="replace")
        out.append("\n===== LAYOUT "+str(p)+" =====\n"+s)
for base in (root/"res/drawable",root/"res/drawable-nodpi",root/"res/color"):
    if base.exists():
        for p in sorted(base.glob("*common_panel_dark*")):
            out.append("\n===== FORECAST BACKGROUND RESOURCE "+str(p)+" =====\n"+p.read_text(errors="replace"))
for p in sorted((root/"res/values").glob("*.xml")):
    s=p.read_text(errors="replace")
    if "common_panel_dark" in s:
        out.append("\n===== VALUE RESOURCE "+str(p)+" =====\n"+s)
focus_classes=("ForecastPanel.smali","WidgetForecast.smali","ForecastDays.smali","WidgetLook.smali")
for base in (root/"smali",root/"smali_classes2",root/"smali_classes3"):
    if not base.exists(): continue
    for p in base.rglob("*.smali"):
        if p.name in focus_classes:
            try: s=p.read_text(errors="replace")
            except Exception: continue
            out.append("\n===== FULL SMALI "+str(p)+" =====\n"+s)
Path("forecast-inspection.txt").write_text("\n".join(out))
print("Wrote forecast-inspection.txt",len(out),"sections")
