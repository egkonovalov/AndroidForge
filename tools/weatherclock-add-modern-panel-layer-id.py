#!/usr/bin/env python3
"""Give the un-IDed dark background layer in the modern 4x2 layout a stable existing ID."""
import os
import struct
import zipfile

APK = "HTC-WeatherClock-classic-panel-opacity-ru-unsigned.apk"
ENTRY = "res/layout/specific_weather_clock_4x2.xml"
NEW_ID = 0x7f1100f9  # existing com.htc.widget.weatherclock.sub.R$id.action_divider
ANDROID_NS = 0x01010000
ANDROID_ID_ATTR = 0x010100d0
ANDROID_BACKGROUND_ATTR = 0x010100d4

def patch(data):
    b = bytearray(data)
    if struct.unpack_from("<H", b, 0)[0] != 0x0003:
        raise SystemExit("Not a binary Android XML document")

    off = 8
    target = None
    while off < len(b):
        typ, hs, size = struct.unpack_from("<HHI", b, off)
        if size < 8 or off + size > len(b):
            raise SystemExit("Malformed XML chunk")
        if typ == 0x0102:  # RES_XML_START_ELEMENT_TYPE
            name = struct.unpack_from("<I", b, off + 20)[0]
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", b, off + 24)
            if name == 56:  # ImageView in this compiled layout's string pool
                attrs = off + 16 + attr_start
                has_background = False
                has_id = False
                already_used = False
                for i in range(attr_count):
                    a = attrs + i * attr_size
                    ns, aname, raw = struct.unpack_from("<III", b, a)
                    value_size, res0, value_type, value_data = struct.unpack_from("<HBBI", b, a + 12)
                    if aname == 13:  # android:background in this layout's string pool
                        has_background = True
                    if aname == 6:   # android:id
                        has_id = True
                        if value_type == 0x01 and value_data == NEW_ID:
                            already_used = True
                if has_background and not has_id:
                    if already_used:
                        return bytes(b)
                    target = (off, attr_start, attr_size, attr_count)
                    break
        off += size

    if target is None:
        raise SystemExit("Could not identify the un-IDed common_panel_dark ImageView in modern layout")

    off, attr_start, attr_size, attr_count = target
    attrs = off + 16 + attr_start
    attr = struct.pack("<IIIHBBI", ANDROID_NS, ANDROID_ID_ATTR, 0xffffffff, 8, 0, 1, NEW_ID)
    insert_at = attrs + attr_count * attr_size
    b[insert_at:insert_at] = attr
    struct.pack_into("<H", b, off + 28, attr_count + 1)
    struct.pack_into("<I", b, off + 4, struct.unpack_from("<I", b, off + 4)[0] + len(attr))
    struct.pack_into("<I", b, 4, len(b))
    return bytes(b)

tmp = APK + ".modern.tmp"
with zipfile.ZipFile(APK, "r") as zin, zipfile.ZipFile(tmp, "w") as zout:
    found = False
    for item in zin.infolist():
        payload = zin.read(item.filename)
        if item.filename == ENTRY:
            payload = patch(payload)
            found = True
        zout.writestr(item, payload)
if not found:
    raise SystemExit("Modern layout entry missing from APK")
os.replace(tmp, APK)

with zipfile.ZipFile(APK) as z:
    data = z.read(ENTRY)
    if struct.pack("<I", NEW_ID) not in data:
        raise SystemExit("Modern background ID insertion was not verified")
print("Assigned action_divider to the modern dark background layer.")
