#!/usr/bin/env python3
"""Add a stable ID to the panel overlay ImageView in the actual classic 4x2-for-5x5 layout."""
import struct, zipfile, os, tempfile, shutil
APK = "HTC-WeatherClock-classic-panel-opacity-ru-unsigned.apk"
ENTRY = "res/layout/specific_weather_clock_4x2_for_5x5.xml"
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
    return bytes(b)
tmp=APK+".tmp"
with zipfile.ZipFile(APK,"r") as zin, zipfile.ZipFile(tmp,"w") as zout:
    found=False
    for item in zin.infolist():
        payload=zin.read(item.filename)
        if item.filename==ENTRY:
            payload=patch(payload); found=True
        zout.writestr(item,payload)
if not found: raise SystemExit("Layout entry missing from APK")
os.replace(tmp,APK)
with zipfile.ZipFile(APK) as z:
    data=z.read(ENTRY)
    # Verify the newly assigned ID is present as a typed reference.
    if struct.pack("<I",NEW_ID) not in data: raise SystemExit("Inserted view ID not found")
print("Added action_divider ID to classic panel overlay layer.")
