from pathlib import Path
import os
root=Path(os.environ.get("DECODE_ROOT", "decoded"))
out=[]
for p in sorted((root/"res/layout").glob("*.xml")):
    if any(k in p.name.lower() for k in ("forecast","5x5","weather_clock")):
        s=p.read_text(errors="replace")
        out.append("\n===== LAYOUT "+str(p)+" =====\n"+s)
terms=("forecast","5day","five_day","weatherforecast","weather_forecast")
focus_classes=("ForecastPanel.smali","WidgetForecast.smali","ForecastDays.smali","WidgetLook.smali")
for base in (root/"smali",root/"smali_classes2",root/"smali_classes3"):
    if not base.exists(): continue
    for p in base.rglob("*.smali"):
        try: s=p.read_text(errors="replace")
        except: continue
        if any(t in s.lower() for t in terms):
            hits=[line for line in s.splitlines() if any(t in line.lower() for t in terms)]
            if hits: out.append("\n===== SMALI "+str(p)+" =====\n"+"\n".join(hits[:100]))
Path("forecast-inspection.txt").write_text("\n".join(out))
print("Wrote forecast-inspection.txt",len(out),"sections")
