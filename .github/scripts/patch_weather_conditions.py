from pathlib import Path

targets = [
    Path("decoded/res/layout/specific_weather_2x1_upper.xml"),
    Path("decoded/res/layout/specific_weather_clock_4x2_info.xml"),
]
for path in targets:
    text = path.read_text(encoding="utf-8")
    lines = text.splitlines(keepends=True)
    changed = 0
    for i, line in enumerate(lines):
        if 'android:id="@id/condition_text"' in line:
            if 'android:textColor=' not in line:
                line = line.replace("<TextView ", '<TextView android:textColor="#ffffffff" ', 1)
                lines[i] = line
            changed += 1
    if changed != 1:
        raise SystemExit(f"Expected one condition_text view in {path}, got {changed}")
    path.write_text("".join(lines), encoding="utf-8")
    print("Patched", path)
