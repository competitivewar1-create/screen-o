#!/usr/bin/env python3
"""
Exact, lossless extractor for Parmar SSC RRB NTPC CBT-01 (Graduate Level) GK Answer Key (Hindi).
Uses each PDF content stream's /ActualText <FEFF...> UTF-16BE spans + per-font ToUnicode CMaps
so Devanagari conjuncts & matras come out 100% logically ordered with zero U+0000 dropouts.
"""
import json
import os
import re
import sys
import zlib
from collections import defaultdict

PDF_PATH = "public/assets/aistudio/GK_ANSWERKEY__HINDI__RRB_NTPC_CBT-01__GRADUATE_LEVEL__-_BY_PARMAR_SSC_09f75c9c.pdf"
OUT_JSON = "/tmp/pyq_extract/ntpc_gl_gk_parsed.json"

TOPIC_ORDER = [
    "History", "Geography", "Polity", "Economics", "Physics", "Chemistry",
    "Biology", "Computer", "Art & Culture", "Books & Author", "Govt. Schemes",
    "Award & Honour", "Sports", "Music & Dance", "Science & Technology",
    "Famous Personalities", "Static GK", "Current Affairs",
]

def parse_cmap(data: bytes) -> dict:
    txt = data.decode("latin1", "replace")
    cmap = {}
    for block in re.findall(r"beginbfchar(.*?)endbfchar", txt, re.S):
        for src, dst in re.findall(r"<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>", block):
            try:
                cmap[int(src, 16)] = bytes.fromhex(dst).decode("utf-16-be", "ignore")
            except Exception:
                pass
    for block in re.findall(r"beginbfrange(.*?)endbfrange", txt, re.S):
        for m in re.finditer(r"<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>", block):
            s = int(m.group(1), 16)
            e = int(m.group(2), 16)
            d = int(m.group(3), 16)
            if e - s < 2000:
                for code in range(s, e + 1):
                    cmap[code] = chr(d + (code - s))
        for m in re.finditer(r"<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*\[(.*?)\]", block, re.S):
            s = int(m.group(1), 16)
            items = re.findall(r"<([0-9A-Fa-f]+)>", m.group(3))
            for i, dst in enumerate(items):
                try:
                    cmap[s + i] = bytes.fromhex(dst).decode("utf-16-be", "ignore")
                except Exception:
                    pass
    return cmap

def decode_hex_with_cmap(hexstr: str, cmap: dict) -> str:
    if not hexstr:
        return ""
    if len(hexstr) % 4 == 0:
        out = []
        for i in range(0, len(hexstr), 4):
            code = int(hexstr[i:i+4], 16)
            ch = cmap.get(code, "")
            if ch and ch != "\x00":
                out.append(ch)
        return "".join(out)
    return ""

def load_pdf_objects(path: str):
    raw = open(path, "rb").read()
    objs = {}
    streams = {}
    for m in re.finditer(rb"(?:^|[\r\n])(\d+)\s+0\s+obj\s*(.*?)(?=endobj)", raw, re.S):
        oid = int(m.group(1))
        body = m.group(2)
        objs[oid] = body
    # Extract all streams cleanly (by oid)
    for oid, body in objs.items():
        sm = re.search(rb"stream\r?\n(.*?)\r?\nendstream", body, re.S)
        if sm:
            hdr = body[:sm.start()]
            sdata = sm.group(1)
            if b"/FlateDecode" in hdr:
                try:
                    streams[oid] = zlib.decompress(sdata)
                except Exception:
                    pass
            else:
                streams[oid] = sdata
    return raw, objs, streams

def build_font_cmaps(objs, streams):
    font_cmaps = {}
    for oid, body in objs.items():
        tm = re.search(rb"/ToUnicode\s+(\d+)\s+0\s+R", body)
        if tm:
            c_oid = int(tm.group(1))
            if c_oid in streams:
                font_cmaps[oid] = parse_cmap(streams[c_oid])
    return font_cmaps

def find_page_font_map(objs):
    # Each page dict has /Resources -> /Font << /F4 12 0 R ... >>
    # Some pages share a Resources dict or define inline
    res_font_maps = {}
    for oid, body in objs.items():
        if b"/Font" in body:
            fm = re.search(rb"/Font\s*<<(.*?)>>", body, re.S)
            if fm:
                fmap = {}
                for k, v in re.findall(rb"/([A-Za-z0-9_]+)\s+(\d+)\s+0\s+R", fm.group(1)):
                    fmap[k.decode("latin1")] = int(v)
                if fmap:
                    res_font_maps[oid] = fmap
    return res_font_maps

TOKEN_RE = re.compile(
    r"/Span\s*<</ActualText\s*<([0-9A-Fa-f]+)>\s*>>\s*BDC|"
    r"/(F\d+)\s+([\d.]+)\s+Tf|"
    r"([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+Tm|"
    r"([-\d.]+)\s+([-\d.]+)\s+Td|"
    r"<([0-9A-Fa-f]+)>\s*Tj|"
    r"\bEMC\b|\bBT\b|\bET\b"
)

def extract_stream_lines(stream_bytes: bytes, fmap: dict, font_cmaps: dict):
    """Returns list of (y, [(x, text), ...]) grouped into horizontal lines."""
    txt = stream_bytes.decode("latin1", "replace")
    # Track stack of ActualText spans
    cur_y = 0.0
    cur_x = 0.0
    cur_font_oid = None
    actual_pending = None
    in_actual = 0
    actual_emitted = False
    pieces = []  # (y, x, text)
    for m in TOKEN_RE.finditer(txt):
        tok = m.group(0)
        if m.group(1) is not None:
            # /Span <</ActualText <FEFF...>>> BDC
            hx = m.group(1)
            try:
                b = bytes.fromhex(hx)
                s = b[2:].decode("utf-16-be", "ignore") if b.startswith(b"\xfe\xff") else b.decode("latin1", "ignore")
            except Exception:
                s = ""
            actual_pending = s
            actual_emitted = False
            in_actual = 1
        elif tok == "EMC":
            if in_actual:
                in_actual = 0
                actual_pending = None
                actual_emitted = False
        elif m.group(2) is not None:
            fname = m.group(2)
            cur_font_oid = fmap.get(fname)
        elif m.group(4) is not None:
            cur_x = float(m.group(8))
            cur_y = float(m.group(9))
        elif m.group(10) is not None:
            cur_x += float(m.group(10))
            cur_y += float(m.group(11))
        elif m.group(12) is not None:
            if in_actual:
                if not actual_emitted and actual_pending:
                    pieces.append((cur_y, cur_x, actual_pending))
                    actual_emitted = True
            else:
                cmap = font_cmaps.get(cur_font_oid, {})
                s = decode_hex_with_cmap(m.group(12), cmap)
                if s:
                    pieces.append((cur_y, cur_x, s))
        elif tok == "BT":
            cur_x = 0.0
            cur_y = 0.0
            in_actual = 0
            actual_pending = None
            actual_emitted = False

    # Group pieces into lines by y proximity (tolerance 4.5 units)
    if not pieces:
        return []
    pieces.sort(key=lambda t: (t[0], t[1]))
    lines = []
    cur_line = [pieces[0]]
    cur_ly = pieces[0][0]
    for p in pieces[1:]:
        if abs(p[0] - cur_ly) <= 4.5:
            cur_line.append(p)
        else:
            lines.append((cur_ly, sorted(cur_line, key=lambda t: t[1])))
            cur_line = [p]
            cur_ly = p[0]
    lines.append((cur_ly, sorted(cur_line, key=lambda t: t[1])))

    # Join pieces within a line, inserting a space when x jumps meaningfully
    out = []
    for ly, items in lines:
        buf = []
        prev_x = None
        for x, s in items:
            # Remove ZWJ/ZWNJ glitches only around stray spaces; keep Devanagari intact
            if prev_x is not None and (x - prev_x) > 120 and s.strip() and (not buf or not buf[-1].endswith(" ")):
                buf.append("   ")
            elif prev_x is not None and (x - prev_x) > 48 and s.strip() and (not buf or not buf[-1].endswith(" ")):
                # Only add space if this looks like a new chunk and not already spaced
                if buf and not buf[-1].endswith((" ", "\t")) and not s.startswith((" ", "\t")):
                    pass
            buf.append(s)
            prev_x = x
        line_str = "".join(buf)
        line_str = re.sub(r"\u200c|\u200d", "", line_str)
        line_str = re.sub(r"[ \t]+", " ", line_str).strip()
        if line_str:
            out.append((ly, line_str))
    return out

def main():
    raw, objs, streams = load_pdf_objects(PDF_PATH)
    font_cmaps = build_font_cmaps(objs, streams)
    res_font_maps = find_page_font_map(objs)
    print(f"Loaded {len(objs)} objs, {len(streams)} streams, {len(font_cmaps)} font cmaps, {len(res_font_maps)} font maps")

    # Find merged global fallback font map (pick the largest font map per F-key or per page)
    # Better: map each content stream oid to its parent page's /Font map!
    content_to_fmap = {}
    for oid, body in objs.items():
        if b"/Contents" in body and b"/Resources" in body:
            cm = re.search(rb"/Contents\s+(\d+)\s+0\s+R", body)
            cids = [int(cm.group(1))] if cm else []
            if not cids:
                am = re.search(rb"/Contents\s*\[(.*?)\]", body, re.S)
                if am:
                    cids = [int(x) for x in re.findall(rb"(\d+)\s+0\s+R", am.group(1))]
            fmap = {}
            rm = re.search(rb"/Resources\s+(\d+)\s+0\s+R", body)
            if rm and int(rm.group(1)) in res_font_maps:
                fmap = res_font_maps[int(rm.group(1))]
            elif oid in res_font_maps:
                fmap = res_font_maps[oid]
            if fmap:
                for cid in cids:
                    content_to_fmap[cid] = fmap
    print(f"Mapped {len(content_to_fmap)} content streams to page font maps")

    # Collect ActualText streams in oid order (or exact /Pages order via stream scan)
    at_oids = [oid for oid in sorted(streams.keys()) if b"ActualText" in streams[oid]]
    print(f"ActualText page streams: {len(at_oids)}")

    # Test first 3 content pages!
    for oid in at_oids[:3]:
        fmap = content_to_fmap.get(oid, {})
        lines = extract_stream_lines(streams[oid], fmap, font_cmaps)
        print(f"\n=== STREAM oid={oid} (fmap_keys={len(fmap)}, lines={len(lines)}) ===")
        for ly, ln in lines[:22]:
            print(f"  y={ly:6.1f} | {ln}")

if __name__ == "__main__":
    main()
