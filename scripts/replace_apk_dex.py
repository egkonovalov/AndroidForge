#!/usr/bin/env python3
"""Replace only one rebuilt DEX in the untouched baseline APK and remove stale signatures."""
from pathlib import Path
import sys
import zipfile

baseline, rebuilt, output, dex_name = map(Path, sys.argv[1:5])
dex_name = str(dex_name)

with zipfile.ZipFile(baseline, "r") as src, zipfile.ZipFile(rebuilt, "r") as built:
    if dex_name not in src.namelist() or dex_name not in built.namelist():
        raise SystemExit(f"Missing {dex_name} in baseline or rebuilt APK")
    new_dex = built.read(dex_name)
    if not new_dex.startswith(b"dex\n"):
        raise SystemExit("Rebuilt DEX has invalid magic")
    with zipfile.ZipFile(output, "w") as dst:
        dst.comment = src.comment
        for info in src.infolist():
            name = info.filename
            upper = name.upper()
            if name == dex_name:
                dst.writestr(info, new_dex)
                continue
            if upper.startswith("META-INF/") and upper.endswith((".RSA", ".DSA", ".EC", ".SF", "MANIFEST.MF")):
                continue
            dst.writestr(info, src.read(name))

with zipfile.ZipFile(output, "r") as check:
    bad = check.testzip()
    if bad:
        raise SystemExit(f"Corrupt ZIP entry: {bad}")
    if dex_name not in check.namelist():
        raise SystemExit(f"{dex_name} missing from output")
print(f"Created {output} with only {dex_name} replaced; ZIP test passed.")
