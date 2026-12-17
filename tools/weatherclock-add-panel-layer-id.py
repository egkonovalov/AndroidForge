#!/usr/bin/env python3
"""Add a stable ID to the panel overlay ImageView in the actual classic 4x2-for-5x5 layout."""
import struct, zipfile, os, tempfile, shutil
APK = "HTC-WeatherClock-classic-panel-opacity-ru-unsigned.apk"
ENTRY = "res/layout/specific_weather_clock_4x2_for_5x5.xml"
MODERN_ENTRY = "res/layout/specific_weather_clock_4x2.xml"
NEW_ID = 0x7f1100f9  # existing R$id.action_divider, unused in this layout
ANDROID_NS = 49
ANDROID_ID_ATTR = 6  # resource-map index for android:id
def patch(data):
    b=bytearray(data)
    if struct.unpack_from("<H",b,0)[0] != 0x0003:
        raise SystemExit("Not a binary Android XML document")
    off=8; target=None
    while off < len(b):
        typ, hs, size = struct.unpack_from("<HHI",b,off)
        if typ == 0x0102:
            name=struct.unpack_from("<I",b,off+20)[0]
            ast,asz,ac=struct.unpack_from("<HHH",b,off+24)
            # This is the un-IDed second ImageView: android:background is its first attribute.
            if name == 56 and ac == 8:
                attrs=off+16+ast
                first=struct.unpack_from("<III",b,attrs)
                if first[1] == 13 and struct.unpack_from("<I",b,attrs+(4*asz)+16)[0] == 0x7f020680:
                    target=(off,hs,size,ast,asz,ac)
                    break
        off += size
    if target is None:
        raise SystemExit("Could not identify classic panel overlay ImageView")
    off,hs,size,ast,asz,ac=target
    # Attribute layout: namespace, name, rawValue, typedValue(size,res0,type,data)
    attr=struct.pack("<IIIHBBI",ANDROID_NS,ANDROID_ID_ATTR,0xffffffff,8,0,1,NEW_ID)
    insert_at=off+16+ast+ac*asz
    b[insert_at:insert_at]=attr
    struct.pack_into("<H",b,off+24+4,ac+1) # attributeCount
    struct.pack_into("<I",b,off+4,size+20)
    struct.pack_into("<I",b,4,len(b))

    # Add a second ID to the decorative image behind the five-day forecast.
    # It is the ImageView aligned to the top and bottom of action_mode_close_button.
    off=8
    forecast_target=None
    while off < len(b):
        typ, hs, size = struct.unpack_from("<HHI",b,off)
        if typ == 0x0102:
            name=struct.unpack_from("<I",b,off+20)[0]
            ast,asz,ac=struct.unpack_from("<HHH",b,off+24)
            if name == 56:
                attrs=off+16+ast
                matches=0
                already=False
                for i in range(ac):
                    a=attrs+i*asz
                    ans,aname,raw=struct.unpack_from("<III",b,a)
                    vsize,res0,vtype,vdata=struct.unpack_from("<HBBI",b,a+12)
                    if aname == ANDROID_ID_ATTR and vtype == 0x01 and vdata == 0x7f1100fb:
                        already=True
                    if vtype == 0x01 and vdata == 0x7f11007c:
                        matches += 1
                if matches >= 2 and not already:
                    forecast_target=(off,ast,asz,ac)
                    break
                if matches >= 2 and already:
                    forecast_target="already"
                    break
        off += size
    if forecast_target != "already":
        if forecast_target is None:
            raise SystemExit("Could not identify five-day forecast background ImageView")
        off,ast,asz,ac=forecast_target
        attr=struct.pack("<IIIHBBI",ANDROID_NS,ANDROID_ID_ATTR,0xffffffff,8,0,1,0x7f1100fb)
        insert_at=off+16+ast+ac*asz
        b[insert_at:insert_at]=attr
        struct.pack_into("<H",b,off+24+4,ac+1)
        node_size=struct.unpack_from("<I",b,off+4)[0]
        struct.pack_into("<I",b,off+4,node_size+20)
        struct.pack_into("<I",b,4,len(b))
    return bytes(b)
def patch_modern(data):
    """Give the modern 4x2 panel's dark overlay the same stable ID."""
    b=bytearray(data)
    if struct.unpack_from("<H",b,0)[0] != 0x0003:
        raise SystemExit("Not a binary Android XML document")
    # Resolve string-pool indexes from this layout; they differ from the classic XML.
    off=8
    strings=None
    while off < len(b):
        typ, hs, size = struct.unpack_from("<HHI",b,off)
        if typ == 0x0001:
            count, styles, flags, strings_start, styles_start = struct.unpack_from("<IIIII",b,off+8)
            strings=[]
            for i in range(count):
                rel=struct.unpack_from("<I",b,off+28+4*i)[0]
                pos=off+strings_start+rel
                if flags & 0x100:
                    first=b[pos]; pos+=1
                    if first & 0x80:
                        first=((first & 0x7f)<<8)|b[pos]; pos+=1
                    second=b[pos]; pos+=1
                    if second & 0x80:
                        second=((second & 0x7f)<<8)|b[pos]; pos+=1
                    strings.append(bytes(b[pos:pos+second]).decode("utf-8"))
                else:
                    length=struct.unpack_from("<H",b,pos)[0]; pos+=2
                    if length & 0x8000:
                        length=((length & 0x7fff)<<16)|struct.unpack_from("<H",b,pos)[0]; pos+=2
                    strings.append(bytes(b[pos:pos+length*2]).decode("utf-16le"))
            break
        off += size
    if strings is None:
        raise SystemExit("Modern layout string pool missing")
    try:
        imageview_name=strings.index("ImageView")
        background_name=strings.index("background")
        id_name=strings.index("id")
        android_namespace=strings.index("http://schemas.android.com/apk/res/android")
    except ValueError as e:
        raise SystemExit(f"Modern layout string missing: {e}")
    off=8
    target=None
    while off < len(b):
        typ, hs, size = struct.unpack_from("<HHI",b,off)
        if typ == 0x0102:
            name=struct.unpack_from("<I",b,off+20)[0]
            ast,asz,ac=struct.unpack_from("<HHH",b,off+24)
            attrs=off+16+ast
            if name == imageview_name:
                already=False
                has_panel_background=False
                for i in range(ac):
                    a=attrs+i*asz
                    ans,aname,raw=struct.unpack_from("<III",b,a)
                    vsize,res0,vtype,vdata=struct.unpack_from("<HBBI",b,a+12)
                    if aname == id_name and vtype == 0x01 and vdata == NEW_ID:
                        already=True
                    if aname == background_name:
                        has_panel_background=True
                if already:
                    return bytes(b)
                if has_panel_background:
                    target=(off,ast,asz,ac)
                    break
        off += size
    if target is None:
        raise SystemExit("Could not identify modern 4x2 dark panel ImageView")
    off,ast,asz,ac=target
    attr=struct.pack("<IIIHBBI",android_namespace,id_name,0xffffffff,8,0,1,NEW_ID)
    insert_at=off+16+ast+ac*asz
    b[insert_at:insert_at]=attr
    struct.pack_into("<H",b,off+24+4,ac+1)
    node_size=struct.unpack_from("<I",b,off+4)[0]
    struct.pack_into("<I",b,off+4,node_size+20)
    struct.pack_into("<I",b,4,len(b))
    return bytes(b)

tmp=APK+".tmp"
with zipfile.ZipFile(APK,"r") as zin, zipfile.ZipFile(tmp,"w") as zout:
    found=False
    for item in zin.infolist():
        payload=zin.read(item.filename)
        if item.filename==ENTRY:
            payload=patch(payload); found=True
        elif item.filename==MODERN_ENTRY:
            payload=patch_modern(payload)
        zout.writestr(item,payload)
if not found: raise SystemExit("Layout entry missing from APK")
os.replace(tmp,APK)
with zipfile.ZipFile(APK) as z:
    data=z.read(ENTRY)
    # Verify the newly assigned ID is present as a typed reference.
    if struct.pack("<I",NEW_ID) not in data: raise SystemExit("Inserted view ID not found")
print("Added panel IDs to classic and modern 4x2 layouts.")
