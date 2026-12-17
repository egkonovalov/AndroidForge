#!/usr/bin/env python3
"""Add an independently alpha-controlled background behind the five-day forecast row."""
import os
import struct
import zipfile

APK = "HTC-WeatherClock-classic-panel-opacity-ru-unsigned.apk"
ENTRY = "res/layout/specific_weather_clock_4x2.xml"
BG_ID = 0x7f1100fc  # existing R$id.right_side, unused by this layout
BG_DRAWABLE = 0x7f020a10  # @drawable/common_panel_dark
ANDROID_NS = 49

def string_pool(data):
    typ, hs, size = struct.unpack_from("<HHI", data, 8)
    if typ != 0x0001:
        raise SystemExit("Missing Android XML string pool")
    count, style_count, flags, strings_start, styles_start = struct.unpack_from("<IIIII", data, 16)
    out = []
    for i in range(count):
        p = struct.unpack_from("<I", data, 8 + hs + i * 4)[0] + 8 + strings_start
        def length(pos):
            x = data[pos]
            if x < 0x80:
                return x, 1
            return ((x & 0x7f) << 8) | data[pos + 1], 2
        _, n = length(p); p += n
        nbytes, n = length(p); p += n
        out.append(data[p:p+nbytes].decode("utf-8", "replace"))
    return out

def attr_records(b, off):
    attr_start, attr_size, count = struct.unpack_from("<HHH", b, off + 24)
    start = off + 16 + attr_start
    return start, attr_size, count

def make_attr(ns, name, value_type, value):
    return struct.pack("<IIIHBBI", ns, name, 0xffffffff, 8, 0, value_type, value)

def start_image(strings):
    image = strings.index("ImageView")
    id_name = strings.index("id")
    bg_name = strings.index("background")
    width_name = strings.index("layout_width")
    height_name = strings.index("layout_height")
    attrs = b"".join([
        make_attr(ANDROID_NS, id_name, 0x01, BG_ID),
        make_attr(ANDROID_NS, bg_name, 0x01, BG_DRAWABLE),
        make_attr(ANDROID_NS, width_name, 0x10, 0xffffffff),
        make_attr(ANDROID_NS, height_name, 0x10, 0xffffffff),
    ])
    size = 8 + 8 + 20 + len(attrs)
    head = struct.pack("<HHI", 0x0102, 16, size)
    node = struct.pack("<II", 0xffffffff, 0xffffffff)
    ext = struct.pack("<IIHHHHHH", 0xffffffff, image, 20, 20, 4, 1, 0, 0)
    return head + node + ext + attrs

def end_image(strings):
    image = strings.index("ImageView")
    return struct.pack("<HHIII", 0x0103, 16, 24, 0xffffffff, 0xffffffff) + struct.pack("<II", 0xffffffff, image)

def patch(data):
    b = bytearray(data)
    if struct.unpack_from("<H", b, 0)[0] != 0x0003:
        raise SystemExit("Forecast layout is not binary Android XML")
    strings = string_pool(b)
    names = {n: strings.index(n) for n in ("FrameLayout", "background", "layout_gravity", "id")}
    stack = []
    row_off = parent_off = None
    off = 8
    while off < len(b):
        typ, hs, size = struct.unpack_from("<HHI", b, off)
        if size < 8 or off + size > len(b):
            raise SystemExit("Malformed binary XML chunk")
        if typ == 0x0102:
            name_idx = struct.unpack_from("<I", b, off + 20)[0]
            astart, asize, acount = attr_records(b, off)
            is_forecast_row = False
            for ai in range(acount):
                a = astart + ai * asize
                ns, aname, raw = struct.unpack_from("<III", b, a)
                vtype = b[a + 15]
                vdata = struct.unpack_from("<I", b, a + 16)[0]
                if ns == ANDROID_NS and aname == names["id"] and vtype == 0x01 and vdata == 0x7f110227:
                    is_forecast_row = True
                    break
            if is_forecast_row:
                if not stack or stack[-1][0] != names["FrameLayout"]:
                    raise SystemExit("forecast_row is not directly inside expected FrameLayout")
                row_off = off
                parent_off = stack[-1][1]
                break
            stack.append((name_idx, off))
        elif typ == 0x0103:
            if stack:
                stack.pop()
        off += size
    if row_off is None:
        raise SystemExit("Could not locate forecast_row in modern 4x2 layout")

    # Remove the opaque background from the content row; its text/icons stay untouched.
    start, attr_size, count = attr_records(b, row_off)
    remove_at = None
    for i in range(count):
        a = start + i * attr_size
        ns, name = struct.unpack_from("<II", b, a)
        if ns == ANDROID_NS and name == names["background"]:
            remove_at = a
            break
    if remove_at is None:
        raise SystemExit("forecast_row background attribute missing")
    del b[remove_at:remove_at + attr_size]
    struct.pack_into("<H", b, row_off + 28, count - 1)
    struct.pack_into("<I", b, row_off + 4, struct.unpack_from("<I", b, row_off + 4)[0] - attr_size)

    # Put a background-only ImageView in the same wrap-content frame as the row.
    image_chunks = start_image(strings) + end_image(strings)
    b[row_off:row_off] = image_chunks

    # Make that frame wrap to the row height and center it vertically in its parent.
    start, attr_size, count = attr_records(b, parent_off)
    has_gravity = False
    for i in range(count):
        a = start + i * attr_size
        ns, name = struct.unpack_from("<II", b, a)
        if ns == ANDROID_NS and name == names["layout_gravity"]:
            has_gravity = True
        if ns == ANDROID_NS and name == strings.index("layout_height"):
            # wrap_content is TYPE_INT_DEC -2
            struct.pack_into("<I", b, a + 16, 0xfffffffe)
            b[a + 15] = 0x10
    if not has_gravity:
        b[start + count * attr_size:start + count * attr_size] = make_attr(
            ANDROID_NS, names["layout_gravity"], 0x10, 0x10)
        struct.pack_into("<H", b, parent_off + 28, count + 1)
        struct.pack_into("<I", b, parent_off + 4,
                         struct.unpack_from("<I", b, parent_off + 4)[0] + attr_size)

    struct.pack_into("<I", b, 4, len(b))
    return bytes(b)

tmp = APK + ".forecast.tmp"
with zipfile.ZipFile(APK, "r") as zin, zipfile.ZipFile(tmp, "w") as zout:
    found = False
    for item in zin.infolist():
        payload = zin.read(item.filename)
        if item.filename == ENTRY:
            payload = patch(payload)
            found = True
        zout.writestr(item, payload)
if not found:
    raise SystemExit("Modern 4x2 layout missing from APK")
os.replace(tmp, APK)
with zipfile.ZipFile(APK) as z:
    out = z.read(ENTRY)
    if struct.pack("<I", BG_ID) not in out:
        raise SystemExit("Forecast background ID was not written")
print("Added independent five-day forecast background opacity layer.")
