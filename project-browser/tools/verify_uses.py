#!/usr/bin/env python3
"""Check a mod's uses.tsv (every Bitwig class and member its helper uses) against a jar.

    python3 verify_uses.py <uses.tsv> <bitwig.jar>

Rows: C <class>, or M/F <class as used> <name> <descriptor> <declaring class>. Prints USES_OK or
each row the jar can't satisfy. Used to prove a remapped jar carries the names a mod was written in.
"""
import struct
import sys
import zipfile


def members(data: bytes):
    """(fields, methods) declared by a class file, as sets of name+descriptor."""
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
        elif tag in (7, 8, 16, 19, 20): i += 3
        elif tag in (9, 10, 11, 12, 17, 18): i += 5
        elif tag == 15: i += 4
        else: raise ValueError(tag)
        k += 1
    u2 = lambda at: struct.unpack(">H", data[at:at + 2])[0]
    ifc = u2(i + 6); pos = i + 8 + 2 * ifc
    out = []
    for _ in range(2):
        cnt = u2(pos); pos += 2
        names = set()
        for _ in range(cnt):
            names.add(pool[u2(pos + 2)] + pool[u2(pos + 4)])
            pos += 6
            ac = u2(pos); pos += 2
            for _ in range(ac):
                pos += 6 + struct.unpack(">I", data[pos + 2:pos + 6])[0]
        out.append(names)
    return out[0], out[1]


def main(argv):
    uses, jar = argv[1], argv[2]
    bad = []
    cache = {}
    with zipfile.ZipFile(jar) as z:
        present = set(z.namelist())

        def decl(cls):
            if cls not in cache:
                cache[cls] = members(z.read(cls + ".class")) if cls + ".class" in present else None
            return cache[cls]

        total = 0
        for line in open(uses, encoding="utf-8"):
            p = line.rstrip("\n").split("\t")
            if not p or not p[0] or p[0].startswith("#"):
                continue
            total += 1
            if p[0] == "C":
                if p[1] + ".class" not in present:
                    bad.append(line.strip())
            elif p[0] in ("M", "F"):
                _, used, name, desc, declaring = p[:5]
                d = decl(declaring)
                if d is None or used + ".class" not in present:
                    bad.append(line.strip() + "   (class missing)")
                    continue
                fields, methods = d
                if name + desc not in (fields if p[0] == "F" else methods):
                    bad.append(line.strip() + "   (member missing)")
    if bad:
        print(f"USES_FAIL {len(bad)} of {total} rows:")
        for b in bad:
            print("  " + b)
        return 1
    print(f"USES_OK {total} rows satisfied by {jar}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
