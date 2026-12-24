#!/usr/bin/env python3
"""Fails the build when the shrunk release APK lost a constructor that Android or a library calls by name.

R8's full mode can drop constructors that the app's own code never calls. That once silently broke the
widget's refresh button, so the classes below are checked in the real release APK.
"""
import struct, sys, zipfile

MUST_CONSTRUCT = [
    "Lcom/justnews/app/widget/RefreshFromWidget;",
    "Lcom/justnews/app/widget/HeadlinesWidgetReceiver;",
    "Lcom/justnews/app/data/RefreshWorker;",
    "Lcom/justnews/app/update/UpdateResultReceiver;",
    "Lcom/justnews/app/MainActivity;",
    "Lcom/justnews/app/JustNewsApp;",
]

def uleb(b, o):
    r = s = 0
    while True:
        x = b[o]; o += 1; r |= (x & 0x7F) << s; s += 7
        if x < 0x80: return r, o

def constructors(dex, wanted):
    (ss, so, ts, to, _ps, _po, _fs, _fo, ms, mo, _cs, _co) = struct.unpack_from("<12I", dex, 0x38)
    def string(i):
        off = struct.unpack_from("<I", dex, so + 4 * i)[0]
        n, o = uleb(dex, off)
        return dex[o:o + n * 3].split(b"\0")[0].decode("utf-8", "replace")
    types = {string(struct.unpack_from("<I", dex, to + 4 * i)[0]): i for i in range(ts)}
    found = set()
    idx = {types[w]: w for w in wanted if w in types}
    for i in range(ms):
        c, _p, n = struct.unpack_from("<HHI", dex, mo + 8 * i)
        if c in idx and string(n) == "<init>": found.add(idx[c])
    return found

apk = zipfile.ZipFile(sys.argv[1])
ok = set()
for name in apk.namelist():
    if name.startswith("classes") and name.endswith(".dex"):
        ok |= constructors(apk.read(name), MUST_CONSTRUCT)
missing = [c for c in MUST_CONSTRUCT if c not in ok]
if missing:
    print("Missing constructors in the release APK:", *missing, sep="\n  ")
    sys.exit(1)
print(f"All {len(MUST_CONSTRUCT)} classes created by name keep their constructors.")
