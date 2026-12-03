#!/usr/bin/env python3
"""Invert a BML map-pack remap and add the hierarchy of the jar it will be applied to.

    python3 invert_map.py <source__target.tsv.gz> <target bitwig.jar> <out.tsv.gz>

The pack's remap translates a reference build's names (e.g. windows-6.1.4) to the installed build's
(e.g. macos-6.1.7). bwjar_remap.py needs the opposite direction, from the installed jar's names back
to the reference names, plus H rows describing the installed jar's own superclasses and interfaces
(the pack's H rows describe the reference build, not the installed one).
"""
import gzip
import struct
import sys
import zipfile


def header(data: bytes):
    """(this class, superclass, interfaces) of a class file."""
    assert data[:4] == b"\xca\xfe\xba\xbe"
    n = struct.unpack(">H", data[8:10])[0]
    pool = [None] * n
    i, k = 10, 1
    while k < n:
        tag = data[i]
        if tag == 1:
            ln = struct.unpack(">H", data[i + 1:i + 3])[0]
            pool[k] = data[i + 3:i + 3 + ln].decode("utf-8", "surrogateescape"); i += 3 + ln
        elif tag in (3, 4): i += 5
        elif tag in (5, 6): i += 9; k += 1
        elif tag in (7, 8, 16, 19, 20): pool[k] = ("ref", struct.unpack(">H", data[i + 1:i + 3])[0]); i += 3
        elif tag in (9, 10, 11, 12, 17, 18): i += 5
        elif tag == 15: i += 4
        else: raise ValueError(tag)
        k += 1
    i += 2
    this_, sup, cnt = struct.unpack(">HHH", data[i:i + 6])
    ifs = struct.unpack(">%dH" % cnt, data[i + 6:i + 6 + 2 * cnt])
    name = lambda ci: pool[pool[ci][1]] if ci else None
    return name(this_), name(sup), [name(x) for x in ifs]


def main(argv):
    remap, jar, out = argv[1:4]
    rows = []
    with gzip.open(remap, "rt", encoding="utf-8") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if p[0] == "C":
                rows.append(("C", p[2], p[1]))
            elif p[0] in ("M", "F"):
                rows.append((p[0], p[4], p[5], p[6], p[1], p[2], p[3]))
    h = 0
    with zipfile.ZipFile(jar) as z:
        for e in z.infolist():
            if not e.filename.endswith(".class") or e.filename.startswith("META-INF"):
                continue
            me, sup, ifs = header(z.read(e))
            for parent in ([sup] if sup else []) + ifs:
                rows.append(("H", me, parent)); h += 1
    with gzip.open(out, "wt", encoding="utf-8") as f:
        for r in rows:
            f.write("\t".join(r) + "\n")
    print(f"INVERT_OK rows={len(rows)} hierarchy_rows={h} out={out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
