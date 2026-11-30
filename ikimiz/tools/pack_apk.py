#!/usr/bin/env python3
"""
İkimiz APK'sını Android SDK / aapt2 olmadan paketler.

İkili AndroidManifest.xml, widget layout'u ve appwidget-provider XML'lerini (AXML) ve
resources.arsc'yi elle yazar; classes.dex, web arayüzü ve resimlerle birlikte zip'ler.
Kaynak kimlikleri src/com/ikimiz/app/Res.java ile aynı olmalı.

usage: pack_apk.py <classes.dex> <web_dir> <img_dir> <out.apk>
"""
import os
import struct
import sys
import zipfile  # noqa: F401  (yalnızca belgeleme amaçlı; zip'i elle yazıyoruz)
import zlib

PACKAGE = "com.ikimiz.app"
LABEL = "İkimiz"
VERSION_CODE = 1
VERSION_NAME = "1.0"
MIN_SDK = 26
TARGET_SDK = 34

THEME_MATERIAL_NOACTIONBAR = 0x0103022E
ANDROID_NS = "http://schemas.android.com/apk/res/android"

ATTR = {
    "theme": 0x01010000, "label": 0x01010001, "icon": 0x01010002, "name": 0x01010003,
    "exported": 0x01010010, "launchMode": 0x0101001D, "screenOrientation": 0x0101001E,
    "configChanges": 0x0101001F, "resource": 0x01010025, "id": 0x010100D0,
    "layout_width": 0x010100F4, "layout_height": 0x010100F5, "scaleType": 0x0101011D,
    "minWidth": 0x0101013F, "minHeight": 0x01010140, "minSdkVersion": 0x0101020C,
    "versionCode": 0x0101021B, "versionName": 0x0101021C, "windowSoftInputMode": 0x0101022B,
    "updatePeriodMillis": 0x01010250, "initialLayout": 0x01010251, "targetSdkVersion": 0x01010270,
    "hardwareAccelerated": 0x010102D3, "previewImage": 0x010102DA, "resizeMode": 0x01010363,
    "minResizeWidth": 0x01010395, "minResizeHeight": 0x01010396, "widgetCategory": 0x010103C4,
    "targetCellWidth": 0x01010634, "targetCellHeight": 0x01010635,
}

T_REF, T_STRING, T_DIM, T_DEC, T_HEX, T_BOOL = 0x01, 0x03, 0x05, 0x10, 0x11, 0x12
TRUE = 0xFFFFFFFF


def dp(v):
    return (v << 8) | 1   # COMPLEX_UNIT_DIP, radix 23p0


# Kaynaklar: (tür, [(anahtar, dosya yolu ya da None)], yoğunluk)
WIDGETS = [  # anahtar, sınıf, etiket, minW, minH, hücre G, hücre Y
    ("w_all", "WidgetAll", "İkimiz · Hepsi bir arada", 250, 110, 4, 2),
    ("w_days", "WidgetDays", "İkimiz · Gün sayacı", 110, 110, 2, 2),
    ("w_question", "WidgetQuestion", "İkimiz · Günün sorusu", 250, 110, 4, 2),
    ("w_distance", "WidgetDistance", "İkimiz · Aramızdaki mesafe", 110, 110, 2, 2),
]
DRAWABLES = ["icon", "prev_all", "prev_days", "prev_question", "prev_distance"]
TYPES = [
    ("drawable", [(k, "res/drawable/%s.png" % k) for k in DRAWABLES], 0xFFFF),   # nodpi
    ("layout", [("widget", "res/layout/widget.xml")], 0),
    ("xml", [(w[0], "res/xml/%s.xml" % w[0]) for w in WIDGETS], 0),
    ("id", [("img", None)], 0),
]


def res_id(type_name, key):
    for ti, (t, entries, _) in enumerate(TYPES):
        if t == type_name:
            for ei, (k, _) in enumerate(entries):
                if k == key:
                    return 0x7F000000 | ((ti + 1) << 16) | ei
    raise KeyError(type_name + "/" + key)


# ---------------------------------------------------------------- string pool
def string_pool(strings, utf8=False):
    data = b""
    offsets = []
    for s in strings:
        offsets.append(len(data))
        if utf8:
            b = s.encode("utf-8")

            def ln(n):
                return bytes([n]) if n < 0x80 else bytes([(n >> 8) | 0x80, n & 0xFF])
            data += ln(len(s)) + ln(len(b)) + b + b"\x00"
        else:
            u = s.encode("utf-16-le")
            data += struct.pack("<H", len(u) // 2) + u + b"\x00\x00"
    while len(data) % 4:
        data += b"\x00"
    header_size = 28
    strings_start = header_size + 4 * len(strings)
    size = strings_start + len(data)
    flags = 0x100 if utf8 else 0
    hdr = struct.pack("<HHIIIIII", 0x0001, header_size, size, len(strings), 0, flags, strings_start, 0)
    return hdr + b"".join(struct.pack("<I", o) for o in offsets) + data


# ---------------------------------------------------------------- AXML
class Axml:
    def __init__(self):
        self.strings = []
        self.events = []

    def _idx(self, s):
        if s in self.strings:
            return self.strings.index(s)
        self.strings.append(s)
        return len(self.strings) - 1

    def start(self, tag, attrs):
        self.events.append(("start", tag, attrs))

    def end(self, tag):
        self.events.append(("end", tag))

    def el(self, tag, attrs):
        self.start(tag, attrs)
        self.end(tag)

    def build(self):
        names = []
        for ev in self.events:
            if ev[0] == "start":
                for (ns, name, _t, _v) in ev[2]:
                    if ns and name not in names:
                        names.append(name)
        names.sort(key=lambda n: ATTR[n])
        self.strings = list(names)
        resmap = [ATTR[n] for n in names]
        ns_prefix, ns_uri = self._idx("android"), self._idx(ANDROID_NS)

        body = struct.pack("<HHIIiII", 0x0100, 16, 24, 1, -1, ns_prefix, ns_uri)
        for ev in self.events:
            if ev[0] == "start":
                _, tag, attrs = ev
                attrs = sorted(attrs, key=lambda a: (0, ATTR[a[1]]) if a[0] else (1, a[1]))
                ab = b""
                id_index = 0
                for i, (ns, name, typ, val) in enumerate(attrs):
                    ns_i = ns_uri if ns else 0xFFFFFFFF
                    name_i = self._idx(name)
                    if ns and name == "id":
                        id_index = i + 1
                    if typ == T_STRING:
                        si = self._idx(val)
                        raw, data = si, si
                    else:
                        raw, data = 0xFFFFFFFF, val & 0xFFFFFFFF
                    ab += struct.pack("<IIIHBBI", ns_i, name_i, raw, 8, 0, typ, data)
                tag_i = self._idx(tag)
                ext = struct.pack("<IIHHHHHH", 0xFFFFFFFF, tag_i, 20, 20, len(attrs), id_index, 0, 0)
                chunk = ext + ab
                body += struct.pack("<HHIIi", 0x0102, 16, 16 + len(chunk), 1, -1) + chunk
            else:
                chunk = struct.pack("<II", 0xFFFFFFFF, self._idx(ev[1]))
                body += struct.pack("<HHIIi", 0x0103, 16, 24, 1, -1) + chunk
        body += struct.pack("<HHIIiII", 0x0101, 16, 24, 1, -1, ns_prefix, ns_uri)

        sp = string_pool(self.strings)
        rm = struct.pack("<HHI", 0x0180, 8, 8 + 4 * len(resmap)) + b"".join(struct.pack("<I", r) for r in resmap)
        payload = sp + rm + body
        return struct.pack("<HHI", 0x0003, 8, 8 + len(payload)) + payload


A = True


def manifest():
    x = Axml()
    x.start("manifest", [
        (A, "versionCode", T_DEC, VERSION_CODE),
        (A, "versionName", T_STRING, VERSION_NAME),
        (None, "package", T_STRING, PACKAGE),
    ])
    x.el("uses-sdk", [(A, "minSdkVersion", T_DEC, MIN_SDK), (A, "targetSdkVersion", T_DEC, TARGET_SDK)])
    for perm in ["INTERNET", "ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION", "RECEIVE_BOOT_COMPLETED"]:
        x.el("uses-permission", [(A, "name", T_STRING, "android.permission." + perm)])
    x.start("application", [
        (A, "theme", T_REF, THEME_MATERIAL_NOACTIONBAR),
        (A, "label", T_STRING, LABEL),
        (A, "icon", T_REF, res_id("drawable", "icon")),
        (A, "hardwareAccelerated", T_BOOL, TRUE),
    ])
    x.start("activity", [
        (A, "name", T_STRING, PACKAGE + ".MainActivity"),
        (A, "exported", T_BOOL, TRUE),
        (A, "launchMode", T_DEC, 1),                 # singleTop
        (A, "screenOrientation", T_DEC, 1),          # portrait
        (A, "configChanges", T_HEX, 0x0FA0),         # keyboardHidden|orientation|screenLayout|uiMode|screenSize|smallestScreenSize
        (A, "windowSoftInputMode", T_HEX, 0x10),     # adjustResize
    ])
    x.start("intent-filter", [])
    x.el("action", [(A, "name", T_STRING, "android.intent.action.MAIN")])
    x.el("category", [(A, "name", T_STRING, "android.intent.category.LAUNCHER")])
    x.end("intent-filter")
    x.end("activity")

    for key, cls, label, *_ in WIDGETS:
        x.start("receiver", [
            (A, "name", T_STRING, PACKAGE + "." + cls),
            (A, "label", T_STRING, label),
            (A, "exported", T_BOOL, 0),
        ])
        x.start("intent-filter", [])
        x.el("action", [(A, "name", T_STRING, "android.appwidget.action.APPWIDGET_UPDATE")])
        x.end("intent-filter")
        x.el("meta-data", [(A, "name", T_STRING, "android.appwidget.provider"), (A, "resource", T_REF, res_id("xml", key))])
        x.end("receiver")

    x.start("receiver", [(A, "name", T_STRING, PACKAGE + ".SyncReceiver"), (A, "exported", T_BOOL, 0)])
    x.start("intent-filter", [])
    x.el("action", [(A, "name", T_STRING, "android.intent.action.BOOT_COMPLETED")])
    x.el("action", [(A, "name", T_STRING, "android.intent.action.MY_PACKAGE_REPLACED")])
    x.end("intent-filter")
    x.end("receiver")

    x.end("application")
    x.end("manifest")
    return x.build()


def widget_layout():
    x = Axml()
    x.start("FrameLayout", [(A, "layout_width", T_DEC, -1), (A, "layout_height", T_DEC, -1)])
    x.el("ImageView", [
        (A, "id", T_REF, res_id("id", "img")),
        (A, "layout_width", T_DEC, -1),
        (A, "layout_height", T_DEC, -1),
        (A, "scaleType", T_DEC, 3),   # fitCenter
    ])
    x.end("FrameLayout")
    return x.build()


def widget_info(key, min_w, min_h, cw, ch):
    x = Axml()
    x.el("appwidget-provider", [
        (A, "minWidth", T_DIM, dp(min_w)),
        (A, "minHeight", T_DIM, dp(min_h)),
        (A, "minResizeWidth", T_DIM, dp(110)),
        (A, "minResizeHeight", T_DIM, dp(50 if key == "w_question" else 110)),
        (A, "updatePeriodMillis", T_DEC, 1800000),
        (A, "initialLayout", T_REF, res_id("layout", "widget")),
        (A, "previewImage", T_REF, res_id("drawable", "prev_" + key[2:])),
        (A, "resizeMode", T_HEX, 3),      # horizontal|vertical
        (A, "widgetCategory", T_HEX, 1),  # home_screen
        (A, "targetCellWidth", T_DEC, cw),
        (A, "targetCellHeight", T_DEC, ch),
    ])
    return x.build()


# ---------------------------------------------------------------- resources.arsc
def resources():
    paths = [p for _, entries, _ in TYPES for _, p in entries if p]
    keys = []
    for _, entries, _ in TYPES:
        for k, _ in entries:
            if k not in keys:
                keys.append(k)
    global_pool = string_pool(paths, utf8=True)
    type_pool = string_pool([t for t, _, _ in TYPES], utf8=True)
    key_pool = string_pool(keys, utf8=True)

    chunks = b""
    for ti, (tname, entries, density) in enumerate(TYPES):
        tid = ti + 1
        n = len(entries)
        chunks += struct.pack("<HHIBBHI", 0x0202, 16, 16 + 4 * n, tid, 0, 0, n) + b"\x00\x00\x00\x00" * n

        config = bytearray(64)
        struct.pack_into("<I", config, 0, 64)
        struct.pack_into("<H", config, 14, density)
        header_size = 20 + 64
        entries_start = header_size + 4 * n
        offsets, data = b"", b""
        for k, path in entries:
            offsets += struct.pack("<I", len(data))
            if path:
                val = struct.pack("<HBBI", 8, 0, T_STRING, paths.index(path))
            else:
                val = struct.pack("<HBBI", 8, 0, T_BOOL, 0)
            data += struct.pack("<HHI", 8, 0, keys.index(k)) + val
        chunks += struct.pack("<HHIBBHII", 0x0201, header_size, entries_start + len(data), tid, 0, 0, n, entries_start)
        chunks += bytes(config) + offsets + data

    pkg_header = 288
    name = PACKAGE.encode("utf-16-le").ljust(256, b"\x00")
    type_off = pkg_header
    key_off = type_off + len(type_pool)
    pkg_body = type_pool + key_pool + chunks
    pkg = struct.pack("<HHII", 0x0200, pkg_header, pkg_header + len(pkg_body), 0x7F) + name
    pkg += struct.pack("<IIIII", type_off, len(TYPES), key_off, len(keys), 0) + pkg_body
    assert len(pkg) == pkg_header + len(pkg_body)

    body = global_pool + pkg
    return struct.pack("<HHII", 0x0002, 12, 12 + len(body), 1) + body


# ---------------------------------------------------------------- zip (aligned)
def write_apk(out, entries):
    with open(out, "wb") as f:
        central = b""
        for name, data, compress in entries:
            nb = name.encode("utf-8")
            crc = zlib.crc32(data) & 0xFFFFFFFF
            if compress:
                co = zlib.compressobj(9, zlib.DEFLATED, -15)
                payload = co.compress(data) + co.flush()
                method = 8
            else:
                payload, method = data, 0
            offset = f.tell()
            extra = b""
            if method == 0:
                pad = (4 - (offset + 30 + len(nb)) % 4) % 4
                extra = b"\x00" * pad
            dostime, dosdate = 0, (2026 - 1980) << 9 | 1 << 5 | 1
            flags = 0x800
            f.write(struct.pack("<IHHHHHIIIHH", 0x04034B50, 20, flags, method, dostime, dosdate, crc,
                                len(payload), len(data), len(nb), len(extra)) + nb + extra + payload)
            central += struct.pack("<IHHHHHHIIIHHHHHII", 0x02014B50, 20, 20, flags, method, dostime, dosdate, crc,
                                   len(payload), len(data), len(nb), 0, 0, 0, 0, 0, offset) + nb
        cd_off = f.tell()
        f.write(central)
        f.write(struct.pack("<IHHHHIIH", 0x06054B50, 0, 0, len(entries), len(entries), len(central), cd_off, 0))


def main():
    dex, web_dir, img_dir, out = sys.argv[1:5]
    entries = [
        ("AndroidManifest.xml", manifest(), True),
        ("classes.dex", open(dex, "rb").read(), True),
        ("resources.arsc", resources(), False),   # targetSdk >= 30: sıkıştırmasız ve hizalı olmalı
        ("res/layout/widget.xml", widget_layout(), True),
    ]
    for key, _cls, _label, w, h, cw, ch in WIDGETS:
        entries.append(("res/xml/%s.xml" % key, widget_info(key, w, h, cw, ch), True))
    for k in DRAWABLES:
        entries.append(("res/drawable/%s.png" % k, open(os.path.join(img_dir, k + ".png"), "rb").read(), False))
    for root, _, files in os.walk(web_dir):
        for fn in sorted(files):
            p = os.path.join(root, fn)
            rel = os.path.relpath(p, web_dir).replace(os.sep, "/")
            entries.append(("assets/app/" + rel, open(p, "rb").read(), True))
    write_apk(out, entries)
    print("wrote", out)


if __name__ == "__main__":
    main()
