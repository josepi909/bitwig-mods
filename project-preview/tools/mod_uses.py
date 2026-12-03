#!/usr/bin/env python3
"""List every Bitwig class and member a helper jar uses, as BML's uses.tsv.

    python3 mod_uses.py <helper.jar> <bitwig.jar> <out uses.tsv>

Rows: C <class> for each Bitwig class the helper refers to; M/F <class as used> <name> <descriptor>
<declaring class> for each member reference, the declaring class found by walking the Bitwig jar's
superclasses and interfaces from the class the code names. Only classes present in <bitwig.jar>
count (the JDK and libs.jar are not obfuscated). Written in the names of the jar given, so pass the
jar the helper was compiled against (the 6.1.4-named one).
"""
import re
import struct
import sys
import zipfile

DESC_CLASS = re.compile(r"L([^;]+);")


def parse(data: bytes):
    """constant pool entries, this class, superclass, interfaces, declared fields/methods (name+desc)."""
    n = struct.unpack(">H", data[8:10])[0]
    pool = [None] * n
    i, k = 10, 1
    while k < n:
        tag = data[i]
        if tag == 1:
            ln = struct.unpack(">H", data[i + 1:i + 3])[0]
            pool[k] = (1, data[i + 3:i + 3 + ln].decode("utf-8", "surrogateescape")); i += 3 + ln
        elif tag in (3, 4): pool[k] = (tag,); i += 5
        elif tag in (5, 6): pool[k] = (tag,); i += 9; k += 1
        elif tag in (7, 8, 16, 19, 20): pool[k] = (tag, struct.unpack(">H", data[i + 1:i + 3])[0]); i += 3
        elif tag in (9, 10, 11, 12, 17, 18): pool[k] = (tag, *struct.unpack(">HH", data[i + 1:i + 5])); i += 5
        elif tag == 15: pool[k] = (tag,); i += 4
        else: raise ValueError(tag)
        k += 1
    u2 = lambda at: struct.unpack(">H", data[at:at + 2])[0]
    this_, sup, cnt = u2(i + 2), u2(i + 4), u2(i + 6)
    ifs = [u2(i + 8 + 2 * j) for j in range(cnt)]
    pos = i + 8 + 2 * cnt
    utf = lambda idx: pool[idx][1]
    cname = lambda idx: utf(pool[idx][1]) if idx else None
    decl = [set(), set()]
    for which in range(2):
        c = u2(pos); pos += 2
        for _ in range(c):
            decl[which].add((utf(u2(pos + 2)), utf(u2(pos + 4))))
            pos += 6
            ac = u2(pos); pos += 2
            for _ in range(ac):
                pos += 6 + struct.unpack(">I", data[pos + 2:pos + 6])[0]
    return pool, cname(this_), cname(sup), [cname(x) for x in ifs], decl[0], decl[1]


class Bitwig:
    def __init__(self, jar):
        self.z = zipfile.ZipFile(jar)
        self.names = {n[:-6] for n in self.z.namelist() if n.endswith(".class")}
        self.cache = {}

    def info(self, cls):
        if cls not in self.cache:
            if cls in self.names:
                _, _, sup, ifs, fields, methods = parse(self.z.read(cls + ".class"))
                self.cache[cls] = (sup, ifs, fields, methods)
            else:
                self.cache[cls] = None
        return self.cache[cls]

    def declaring(self, owner, name, desc, is_field):
        seen, queue = set(), [owner]
        while queue:
            c = queue.pop(0)
            if c in seen or c not in self.names:
                continue
            seen.add(c)
            sup, ifs, fields, methods = self.info(c)
            if (name, desc) in (fields if is_field else methods):
                return c
            queue.extend([p for p in ([sup] if sup else []) + ifs if p])
        return None


def main(argv):
    helper, jar, out = argv[1:4]
    bw = Bitwig(jar)
    classes, members = set(), set()
    with zipfile.ZipFile(helper) as h:
        for entry in h.namelist():
            if not entry.endswith(".class"):
                continue
            pool, me, sup, ifs, fields, methods = parse(h.read(entry))
            utf = lambda idx: pool[idx][1]
            for e in pool:
                if not e:
                    continue
                if e[0] == 7:
                    for c in ([utf(e[1])] if not utf(e[1]).startswith("[") else DESC_CLASS.findall(utf(e[1]))):
                        if c in bw.names:
                            classes.add(c)
                elif e[0] in (9, 10, 11):
                    owner = utf(pool[e[1]][1])
                    nat = pool[e[2]]
                    name, desc = utf(nat[1]), utf(nat[2])
                    if owner.startswith("["):
                        continue
                    d = bw.declaring(owner, name, desc, e[0] == 9)
                    if d:
                        members.add(("F" if e[0] == 9 else "M", owner, name, desc, d))
                        classes.add(owner); classes.add(d)
                        for c in DESC_CLASS.findall(desc):
                            if c in bw.names:
                                classes.add(c)
                elif e[0] in (12, 16):
                    for c in DESC_CLASS.findall(utf(e[1] if e[0] == 16 else e[2])):
                        if c in bw.names:
                            classes.add(c)
            # a helper class extending a Bitwig class overrides its methods under Bitwig's names
            for parent in ([sup] if sup else []) + ifs:
                if parent in bw.names:
                    classes.add(parent)
                    for name, desc in methods:
                        d = bw.declaring(parent, name, desc, False)
                        if d:
                            members.add(("M", parent, name, desc, d))
    rows = [("C", c) for c in sorted(classes)] + sorted(members)
    with open(out, "w", encoding="utf-8") as f:
        for r in rows:
            f.write("\t".join(r) + "\n")
    print(f"USES_WRITTEN classes={len(classes)} members={len(members)} out={out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
