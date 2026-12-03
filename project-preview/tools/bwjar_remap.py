#!/usr/bin/env python3
"""Rewrite a Bitwig jar's class files to another build's names, using a BML map pack remap.

    python3 bwjar_remap.py <in.jar> <out.jar> <remap.tsv.gz> [<prefix for classes without a row>]

The remap has the rows BML's map packs use: C (class), M (method), F (field) from the names in
<in.jar> to the names wanted, and H rows giving <in.jar>'s own direct superclasses and interfaces
(so a member reached through a subclass is looked up on the class that declares it). Every class,
member declaration, reference, descriptor and signature is renamed; code bytes and attribute
layouts are left as they are (only constant-pool indices change, and new entries are appended).
Classes with no C row get the prefix (default "x617/") so they can't collide with a mapped name.

Why: BML mods are written in the names of one reference build (6.1.4 on Windows), and this Mac
has only Bitwig 6.1.7 for macOS. Inverting the pack's windows-6.1.4 -> macos-6.1.7 remap and
applying it to the installed jar gives a jar with the reference names, good enough to compile
against (after the mod kit's compile-jar) and for the kit's finish step.
"""
from __future__ import annotations

import gzip
import io
import re
import struct
import sys
import time
import zipfile
from collections import deque

DESC_CLASS = re.compile(r"L([^;]+);")


def load_map(path):
    classes, methods, fields, parents = {}, {}, {}, {}
    with gzip.open(path, "rt", encoding="utf-8") as f:
        for line in f:
            if not line.strip() or line.startswith("#"):
                continue
            p = line.rstrip("\n").split("\t")
            if p[0] == "C":
                classes[p[1]] = p[2]
            elif p[0] == "M":
                methods[(p[1], p[2], p[3])] = p[5]
            elif p[0] == "F":
                fields[(p[1], p[2], p[3])] = p[5]
            elif p[0] == "H":
                parents.setdefault(p[1], []).append(p[2])
    return classes, methods, fields, parents


class Names:
    def __init__(self, classes, methods, fields, parents, jar_classes, prefix):
        self.classes, self.methods, self.fields, self.parents = classes, methods, fields, parents
        self.jar_classes, self.prefix = jar_classes, prefix
        self._member_cache = {}

    def cls(self, name: str) -> str:
        if name.startswith("["):
            return self.desc(name)
        m = self.classes.get(name)
        if m is not None:
            return m
        if name in self.jar_classes:
            return self.prefix + name
        return name

    def desc(self, d: str) -> str:
        return DESC_CLASS.sub(lambda m: "L" + self.cls(m.group(1)) + ";", d)

    def member(self, table, owner: str, name: str, desc: str) -> str:
        key = (id(table), owner, name, desc)
        hit = self._member_cache.get(key)
        if hit is not None:
            return hit
        result = name
        seen, queue = set(), deque([owner])
        while queue:
            o = queue.popleft()
            if o in seen:
                continue
            seen.add(o)
            r = table.get((o, name, desc))
            if r is not None:
                result = r
                break
            queue.extend(self.parents.get(o, ()))
        self._member_cache[key] = result
        return result

    def method(self, owner, name, desc):
        return self.member(self.methods, owner, name, desc)

    def field(self, owner, name, desc):
        return self.member(self.fields, owner, name, desc)

    def inner_simple(self, inner_full: str, outer_full: str | None) -> str | None:
        mapped = self.cls(inner_full)
        if outer_full:
            mo = self.cls(outer_full)
            if mapped.startswith(mo + "$"):
                return mapped[len(mo) + 1:]
        if "$" in mapped:
            return mapped.rsplit("$", 1)[1]
        return None

    # --- generic signatures ------------------------------------------------------------------
    def signature(self, s: str) -> str:
        out, i = [], 0
        n = len(s)

        def class_type():
            nonlocal i
            # at 'L'
            i += 1
            start = i
            while i < n and s[i] not in "<;.":
                i += 1
            outer = s[start:i]
            out.append("L" + self.cls(outer))
            full = outer
            if i < n and s[i] == "<":
                type_args()
            while i < n and s[i] == ".":
                i += 1
                start = i
                while i < n and s[i] not in "<;.":
                    i += 1
                simple = s[start:i]
                full = full + "$" + simple
                mapped_simple = self.inner_simple(full, None)
                out.append("." + (mapped_simple or simple))
                if i < n and s[i] == "<":
                    type_args()
            # ';'
            out.append(";")
            i += 1

        def type_args():
            nonlocal i
            out.append("<")
            i += 1
            while i < n and s[i] != ">":
                if s[i] == "*":
                    out.append("*")
                    i += 1
                else:
                    if s[i] in "+-":
                        out.append(s[i])
                        i += 1
                    ref_type()
            out.append(">")
            i += 1

        def ref_type():
            nonlocal i
            c = s[i]
            if c == "L":
                class_type()
            elif c == "T":
                j = s.index(";", i)
                out.append(s[i:j + 1])
                i = j + 1
            elif c == "[":
                out.append("[")
                i += 1
                java_type()
            else:
                raise ValueError(f"bad signature {s!r} at {i}")

        def java_type():
            nonlocal i
            if s[i] in "BCDFIJSZV":
                out.append(s[i])
                i += 1
            else:
                ref_type()

        def type_params():
            nonlocal i
            out.append("<")
            i += 1
            while i < n and s[i] != ">":
                j = s.index(":", i)
                out.append(s[i:j + 1])
                i = j + 1
                if s[i] == ":":        # interface bound without class bound
                    pass
                else:
                    ref_type()
                while i < n and s[i] == ":":
                    out.append(":")
                    i += 1
                    ref_type()
            out.append(">")
            i += 1

        try:
            if s.startswith("<"):
                type_params()
            if i < n and s[i] == "(":
                out.append("(")
                i += 1
                while s[i] != ")":
                    java_type()
                out.append(")")
                i += 1
                java_type()
                while i < n and s[i] == "^":
                    out.append("^")
                    i += 1
                    ref_type()
            else:
                while i < n:
                    java_type()
            return "".join(out)
        except Exception as e:  # keep the signature rather than break the class
            return s


class ClassFile:
    """Constant pool + body, rewritten by appending entries and patching u2 indices in place."""

    def __init__(self, data: bytes):
        if data[:4] != b"\xca\xfe\xba\xbe":
            raise ValueError("not a class file")
        self.head = data[4:8]
        count = struct.unpack(">H", data[8:10])[0]
        self.pool = [None] * count       # entries: (tag, payload bytes) ; tag 1: (1, raw utf8 bytes)
        i = 10
        k = 1
        while k < count:
            tag = data[i]
            if tag == 1:
                ln = struct.unpack(">H", data[i + 1:i + 3])[0]
                self.pool[k] = (1, data[i + 3:i + 3 + ln])
                i += 3 + ln
            elif tag in (3, 4):
                self.pool[k] = (tag, data[i + 1:i + 5]); i += 5
            elif tag in (5, 6):
                self.pool[k] = (tag, data[i + 1:i + 9]); i += 9; k += 1
            elif tag in (7, 8, 16, 19, 20):
                self.pool[k] = (tag, data[i + 1:i + 3]); i += 3
            elif tag in (9, 10, 11, 12, 17, 18):
                self.pool[k] = (tag, data[i + 1:i + 5]); i += 5
            elif tag == 15:
                self.pool[k] = (tag, data[i + 1:i + 4]); i += 4
            else:
                raise ValueError(f"bad constant tag {tag}")
            k += 1
        self.body = bytearray(data[i:])
        self.orig_count = count
        self._utf_cache = {}
        self._nat_cache = {}

    # --- pool access -------------------------------------------------------------------------
    def utf(self, idx: int) -> str:
        e = self.pool[idx]
        assert e[0] == 1, idx
        return e[1].decode("utf-8", "surrogateescape")

    def u2(self, payload: bytes, off=0) -> int:
        return struct.unpack(">H", payload[off:off + 2])[0]

    def class_name(self, idx: int) -> str:
        return self.utf(self.u2(self.pool[idx][1]))

    def add_utf8(self, value: str) -> int:
        idx = self._utf_cache.get(value)
        if idx is None:
            self.pool.append((1, value.encode("utf-8", "surrogateescape")))
            idx = len(self.pool) - 1
            self._utf_cache[value] = idx
        return idx

    def add_nat(self, name: str, desc: str) -> int:
        key = (name, desc)
        idx = self._nat_cache.get(key)
        if idx is None:
            self.pool.append((12, struct.pack(">HH", self.add_utf8(name), self.add_utf8(desc))))
            idx = len(self.pool) - 1
            self._nat_cache[key] = idx
        return idx

    def this_name(self) -> str:
        return self.class_name(self.u2(self.body, 2))

    # --- rewriting ---------------------------------------------------------------------------
    def rewrite(self, names: Names) -> str:
        owner = self.this_name()
        pool = self.pool
        orig = list(pool)           # snapshot of the original entries (indices are stable)
        # 1. constant pool
        for k in range(1, self.orig_count):
            e = orig[k]
            if e is None:
                continue
            tag = e[0]
            if tag == 7:
                old = self.utf(self.u2(e[1]))
                new = names.cls(old)
                if new != old:
                    pool[k] = (7, struct.pack(">H", self.add_utf8(new)))
            elif tag in (9, 10, 11):
                cidx, nidx = struct.unpack(">HH", e[1])
                ref_owner = self.utf(self.u2(orig[cidx][1]))
                nat = orig[nidx]
                name, desc = self.utf(self.u2(nat[1], 0)), self.utf(self.u2(nat[1], 2))
                if ref_owner.startswith("["):
                    new_name = name
                else:
                    new_name = (names.field if tag == 9 else names.method)(ref_owner, name, desc)
                new_desc = names.desc(desc)
                if new_name != name or new_desc != desc:
                    pool[k] = (tag, struct.pack(">HH", cidx, self.add_nat(new_name, new_desc)))
            elif tag in (17, 18):
                bidx, nidx = struct.unpack(">HH", e[1])
                nat = orig[nidx]
                name, desc = self.utf(self.u2(nat[1], 0)), self.utf(self.u2(nat[1], 2))
                new_desc = names.desc(desc)
                if new_desc != desc:
                    pool[k] = (tag, struct.pack(">HH", bidx, self.add_nat(name, new_desc)))
            elif tag == 16:
                desc = self.utf(self.u2(e[1]))
                new_desc = names.desc(desc)
                if new_desc != desc:
                    pool[k] = (16, struct.pack(">H", self.add_utf8(new_desc)))
        # 2. body: declarations and attributes
        b = self.body
        pos = 6
        ifc = self.u2(b, pos); pos += 2 + 2 * ifc
        for table, kind in ((names.fields, "field"), (names.methods, "method")):
            cnt = self.u2(b, pos); pos += 2
            for _ in range(cnt):
                name_idx, desc_idx = self.u2(b, pos + 2), self.u2(b, pos + 4)
                name, desc = self.utf(name_idx), self.utf(desc_idx)
                new_name = names.member(table, owner, name, desc)
                new_desc = names.desc(desc)
                if new_name != name:
                    struct.pack_into(">H", b, pos + 2, self.add_utf8(new_name))
                if new_desc != desc:
                    struct.pack_into(">H", b, pos + 4, self.add_utf8(new_desc))
                pos += 6
                pos = self.attrs(b, pos, names, owner, level=kind)
        pos = self.attrs(b, pos, names, owner, level="class")
        return names.cls(owner)

    def attrs(self, b, pos, names, owner, level):
        cnt = self.u2(b, pos); pos += 2
        for _ in range(cnt):
            aname = self.utf(self.u2(b, pos))
            ln = struct.unpack(">I", b[pos + 2:pos + 6])[0]
            start = pos + 6
            self.attr(b, start, aname, ln, names, owner, level)
            pos = start + ln
        return pos

    def patch_desc(self, b, at, names):
        d = self.utf(self.u2(b, at))
        nd = names.desc(d)
        if nd != d:
            struct.pack_into(">H", b, at, self.add_utf8(nd))

    def patch_sig(self, b, at, names):
        s = self.utf(self.u2(b, at))
        ns = names.signature(s)
        if ns != s:
            struct.pack_into(">H", b, at, self.add_utf8(ns))

    def attr(self, b, p, aname, ln, names, owner, level):
        if aname == "Signature":
            self.patch_sig(b, p, names)
        elif aname == "Code":
            code_len = struct.unpack(">I", b[p + 4:p + 8])[0]
            q = p + 8 + code_len
            ex = self.u2(b, q); q += 2 + 8 * ex
            self.attrs(b, q, names, owner, level="code")
        elif aname == "LocalVariableTable":
            n = self.u2(b, p); q = p + 2
            for _ in range(n):
                self.patch_desc(b, q + 6, names)
                q += 10
        elif aname == "LocalVariableTypeTable":
            n = self.u2(b, p); q = p + 2
            for _ in range(n):
                self.patch_sig(b, q + 6, names)
                q += 10
        elif aname == "InnerClasses":
            n = self.u2(b, p); q = p + 2
            for _ in range(n):
                inner_idx, outer_idx, name_idx = self.u2(b, q), self.u2(b, q + 2), self.u2(b, q + 4)
                if inner_idx and name_idx:
                    inner = self.utf(self.u2(self.pool_orig_class(inner_idx)))
                    outer = self.utf(self.u2(self.pool_orig_class(outer_idx))) if outer_idx else None
                    simple = names.inner_simple(inner, outer)
                    if simple and simple != self.utf(name_idx):
                        struct.pack_into(">H", b, q + 4, self.add_utf8(simple))
                q += 8
        elif aname == "EnclosingMethod":
            cidx, midx = self.u2(b, p), self.u2(b, p + 2)
            if midx:
                enclosing = self.utf(self.u2(self.pool_orig_class(cidx)))
                nat = self.pool[midx]
                name, desc = self.utf(self.u2(nat[1], 0)), self.utf(self.u2(nat[1], 2))
                new_name, new_desc = names.method(enclosing, name, desc), names.desc(desc)
                if new_name != name or new_desc != desc:
                    struct.pack_into(">H", b, p + 2, self.add_nat(new_name, new_desc))
        elif aname in ("RuntimeVisibleAnnotations", "RuntimeInvisibleAnnotations"):
            n = self.u2(b, p); q = p + 2
            for _ in range(n):
                q = self.annotation(b, q, names)
        elif aname in ("RuntimeVisibleParameterAnnotations", "RuntimeInvisibleParameterAnnotations"):
            params = b[p]; q = p + 1
            for _ in range(params):
                n = self.u2(b, q); q += 2
                for _ in range(n):
                    q = self.annotation(b, q, names)
        elif aname in ("RuntimeVisibleTypeAnnotations", "RuntimeInvisibleTypeAnnotations"):
            n = self.u2(b, p); q = p + 2
            for _ in range(n):
                q = self.type_annotation(b, q, names)
        elif aname == "AnnotationDefault":
            self.element_value(b, p, names)
        elif aname == "Record":
            n = self.u2(b, p); q = p + 2
            for _ in range(n):
                name_idx, desc_idx = self.u2(b, q), self.u2(b, q + 2)
                name, desc = self.utf(name_idx), self.utf(desc_idx)
                new_name = names.field(owner, name, desc)
                if new_name != name:
                    struct.pack_into(">H", b, q, self.add_utf8(new_name))
                self.patch_desc(b, q + 2, names)
                q = self.attrs(b, q + 4, names, owner, level="record")

    def pool_orig_class(self, idx):
        """The payload of a Class entry as it was before rewriting (the Utf8 it points at is original)."""
        e = self.pool[idx]
        # a rewritten Class entry points at an appended Utf8; the original name is needed here
        return self._orig_payload.get(idx, e[1]) if hasattr(self, "_orig_payload") else e[1]

    def annotation(self, b, q, names):
        self.patch_desc(b, q, names)
        n = self.u2(b, q + 2); q += 4
        for _ in range(n):
            q = self.element_value(b, q + 2, names)
        return q

    def element_value(self, b, q, names):
        tag = chr(b[q]); q += 1
        if tag in "BCDFIJSZs":
            return q + 2
        if tag == "e":
            self.patch_desc(b, q, names)
            return q + 4
        if tag == "c":
            self.patch_desc(b, q, names)
            return q + 2
        if tag == "@":
            return self.annotation(b, q, names)
        if tag == "[":
            n = self.u2(b, q); q += 2
            for _ in range(n):
                q = self.element_value(b, q, names)
            return q
        raise ValueError(f"bad element_value tag {tag!r}")

    def type_annotation(self, b, q, names):
        t = b[q]; q += 1
        if t in (0x00, 0x01):
            q += 1
        elif t == 0x10:
            q += 2
        elif t in (0x11, 0x12):
            q += 2
        elif t in (0x13, 0x14, 0x15):
            pass
        elif t == 0x16:
            q += 1
        elif t == 0x17:
            q += 2
        elif t in (0x40, 0x41):
            n = self.u2(b, q); q += 2 + 6 * n
        elif t == 0x42:
            q += 2
        elif t in (0x43, 0x44, 0x45, 0x46):
            q += 2
        elif t in (0x47, 0x48, 0x49, 0x4A, 0x4B):
            q += 3
        else:
            raise ValueError(f"bad target_type {t:#x}")
        path_len = b[q]; q += 1 + 2 * path_len
        return self.annotation(b, q, names)

    def save(self) -> bytes:
        if len(self.pool) > 0xFFFF:
            raise ValueError("constant pool overflow")
        out = io.BytesIO()
        out.write(b"\xca\xfe\xba\xbe" + self.head + struct.pack(">H", len(self.pool)))
        for e in self.pool[1:]:
            if e is None:
                continue
            tag, payload = e
            out.write(bytes([tag]))
            if tag == 1:
                out.write(struct.pack(">H", len(payload)))
            out.write(payload)
        out.write(self.body)
        return out.getvalue()


def remap_class(data: bytes, names: Names):
    cf = ClassFile(data)
    # remember original Class payloads for attributes that need the pre-rewrite names
    cf._orig_payload = {k: e[1] for k, e in enumerate(cf.pool) if e is not None and e[0] == 7}
    new_name = cf.rewrite(names)
    return new_name, cf.save()


def main(argv):
    if len(argv) < 4:
        print(__doc__)
        return 2
    in_jar, out_jar, remap = argv[1:4]
    prefix = argv[4] if len(argv) > 4 else "x617/"
    classes, methods, fields, parents = load_map(remap)
    t0 = time.time()
    with zipfile.ZipFile(in_jar) as z:
        entries = [e for e in z.infolist() if not e.is_dir()]
        jar_classes = {e.filename[:-6] for e in entries if e.filename.endswith(".class")}
        names = Names(classes, methods, fields, parents, jar_classes, prefix)
        written, seen = 0, set()
        with zipfile.ZipFile(out_jar, "w", zipfile.ZIP_DEFLATED) as out:
            for e in entries:
                data = z.read(e)
                name = e.filename
                if name.endswith(".class") and not name.startswith("META-INF/"):
                    new_name, data = remap_class(data, names)
                    name = new_name + ".class"
                if name in seen:
                    raise SystemExit(f"collision: {name} (from {e.filename})")
                seen.add(name)
                out.writestr(name, data)
                written += 1
                if written % 5000 == 0:
                    print(f"  {written} entries, {time.time() - t0:.0f} s", flush=True)
    mapped = sum(1 for c in jar_classes if c in classes)
    print(f"REMAP_OK entries={written} classes={len(jar_classes)} mapped={mapped} "
          f"unmapped={len(jar_classes) - mapped} out={out_jar} ({time.time() - t0:.0f} s)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
