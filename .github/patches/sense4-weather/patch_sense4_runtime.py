#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(sys.argv[1])
base = "io/github/neptaligonzalez7/weather4"
store = root / f"smali_classes2/{base}/Store.smali"
job = root / f"smali_classes2/{base}/WeatherRefreshJob.smali"

s = store.read_text()
cache_needle = '''    .end local v0, "out":Ljava/io/FileOutputStream;
    goto :goto_1'''
cache_repl = '''    .end local v0, "out":Ljava/io/FileOutputStream;
    iget-object v1, p0, Lio/github/neptaligonzalez7/weather4/Store;->context:Landroid/content/Context;
    invoke-static {v1}, Lio/github/neptaligonzalez7/weather4/Sense4WeatherProvider;->notifyWeatherUpdated(Landroid/content/Context;)V
    goto :goto_1'''
if s.count(cache_needle) != 1:
    raise SystemExit(f"Expected one successful Store.cache insertion point, found {s.count(cache_needle)}")
s = s.replace(cache_needle, cache_repl)

save_needle = '''    invoke-interface {v1}, Landroid/content/SharedPreferences$Editor;->apply()V

    .line 52
    iget-object v1, p0, Lio/github/neptaligonzalez7/weather4/Store;->context:Landroid/content/Context;'''
save_repl = '''    invoke-interface {v1}, Landroid/content/SharedPreferences$Editor;->apply()V

    .line 52
    iget-object v1, p0, Lio/github/neptaligonzalez7/weather4/Store;->context:Landroid/content/Context;
    invoke-static {v1}, Lio/github/neptaligonzalez7/weather4/Sense4WeatherProvider;->notifyWeatherUpdated(Landroid/content/Context;)V
    iget-object v1, p0, Lio/github/neptaligonzalez7/weather4/Store;->context:Landroid/content/Context;'''
if s.count(save_needle) != 1:
    raise SystemExit(f"Expected one Store.saveCities insertion point, found {s.count(save_needle)}")
s = s.replace(save_needle, save_repl)
store.write_text(s)

j = job.read_text()
old = '''    invoke-static {p0}, Lio/github/neptaligonzalez7/weather4/WeatherWidgets;->widgetCities(Landroid/content/Context;)Ljava/util/List;

    move-result-object v2'''
new = '''    new-instance v2, Lio/github/neptaligonzalez7/weather4/Store;

    invoke-direct {v2, p0}, Lio/github/neptaligonzalez7/weather4/Store;-><init>(Landroid/content/Context;)V

    invoke-virtual {v2}, Lio/github/neptaligonzalez7/weather4/Store;->cities()Ljava/util/List;

    move-result-object v2'''
if j.count(old) != 1:
    raise SystemExit(f"Expected one WeatherRefreshJob city-source call, found {j.count(old)}")
j = j.replace(old, new)
job.write_text(j)
print("Sense4 now notifies the HTC test clone after city/cache writes and refreshes all saved cities.")
