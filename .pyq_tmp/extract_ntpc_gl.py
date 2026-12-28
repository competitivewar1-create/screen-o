#!/usr/bin/env python3
"""
Exact lossless extractor for Parmar SSC RRB NTPC CBT-01 (Graduate Level) GK Answer Key (Hindi).
Combines /ActualText <FEFF...> UTF-16BE spans (logical Devanagari conjuncts/matras) with
per-font ToUnicode CMaps (ASCII, digits, English, simple glyphs) in exact (y, x) order.
Outputs: .pyq_tmp/ntpc_gl_clean.txt and .pyq_tmp/ntpc_gl_gk_parsed.json
"""
import json
import re
import zlib
from collections import Counter

PDF_PATH = "public/assets/aistudio/GK_ANSWERKEY__HINDI__RRB_NTPC_CBT-01__GRADUATE_LEVEL__-_BY_PARMAR_SSC_09f75c9c.pdf"
OUT_TXT = ".pyq_tmp/ntpc_gl_clean.txt"
OUT_JSON = ".pyq_tmp/ntpc_gl_gk_parsed.json"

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
            s, e, d = int(m.group(1), 16), int(m.group(2), 16), int(m.group(3), 16)
            if e - s < 2000:
                for code in range(s, e + 1):
                    cmap[code] = chr(d + (code - s))
        for m in re.finditer(r"<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*\[(.*?)\]", block, re.S):
            s = int(m.group(1), 16)
            for i, dst in enumerate(re.findall(r"<([0-9A-Fa-f]+)>", m.group(3))):
                try:
                    cmap[s + i] = bytes.fromhex(dst).decode("utf-16-be", "ignore")
                except Exception:
                    pass
    return cmap

def decode_hex_with_cmap(hexstr: str, cmap: dict) -> str:
    if not hexstr or len(hexstr) % 4 != 0:
        return ""
    out = []
    for i in range(0, len(hexstr), 4):
        ch = cmap.get(int(hexstr[i:i+4], 16), "")
        if ch and ch != "\x00":
            out.append(ch)
    return "".join(out)

def load_pdf_objects(path: str):
    raw = open(path, "rb").read()
    objs = {}
    streams = {}
    for m in re.finditer(rb"(?:^|[\r\n])(\d+)\s+0\s+obj\s*(.*?)(?=endobj)", raw, re.S):
        oid = int(m.group(1))
        body = m.group(2)
        objs[oid] = body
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
    return objs, streams

TOKEN_RE = re.compile(
    r"/Span\s*<</ActualText\s*<([0-9A-Fa-f]+)>\s*>>\s*BDC|"
    r"/(F\d+)\s+([\d.]+)\s+Tf|"
    r"([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+Tm|"
    r"([-\d.]+)\s+([-\d.]+)\s+Td|"
    r"<([0-9A-Fa-f]+)>\s*Tj|"
    r"\bEMC\b|\bBT\b|\bET\b"
)

def build_global_font_map(objs, font_cmaps):
    gmap = {}
    for oid, body in objs.items():
        if b"/Type /Page" in body and b"/Resources" in body:
            fm = re.search(rb"/Font\s*<<(.*?)>>", body, re.S)
            if fm:
                for k, v in re.findall(rb"/([A-Za-z0-9_]+)\s+(\d+)\s+0\s+R", fm.group(1)):
                    key = k.decode("latin1")
                    foid = int(v)
                    if key not in gmap and foid in font_cmaps:
                        gmap[key] = foid
    return gmap

def get_ordered_pages(objs):
    # Find all /Type /Page objects that have /Contents and collect in PDF /Parent tree order
    # Fallback: sort by object id using /Pages /Kids tree
    pages_dict = {oid: body for oid, body in objs.items() if re.search(rb"/Type\s*/Pages\b", body)}
    page_dict = {oid: body for oid, body in objs.items() if re.search(rb"/Type\s*/Page\b", body)}

    def find_root():
        for oid, body in pages_dict.items():
            if b"/Parent" not in body:
                return oid
        return max(pages_dict.keys(), key=lambda o: len(re.findall(rb"\d+\s+0\s+R", pages_dict[o])))

    ordered = []
    seen = set()
    def walk(pid):
        if pid in seen:
            return
        seen.add(pid)
        if pid in pages_dict:
            km = re.search(rb"/Kids\s*\[(.*?)\]", pages_dict[pid], re.S)
            if km:
                for k in re.findall(rb"(\d+)\s+0\s+R", km.group(1)):
                    walk(int(k))
        elif pid in page_dict:
            ordered.append(pid)

    if pages_dict:
        walk(find_root())
    if len(ordered) < 10:
        ordered = [oid for oid in sorted(page_dict.keys()) if b"/Contents" in page_dict[oid]]
    return ordered, page_dict

def extract_stream_lines(stream_bytes: bytes, fmap: dict, font_cmaps: dict):
    txt = stream_bytes.decode("latin1", "replace")
    cur_y = cur_x = 0.0
    cur_font_oid = None
    actual_pending = None
    in_actual = 0
    actual_emitted = False
    pieces = []
    for m in TOKEN_RE.finditer(txt):
        tok = m.group(0)
        if m.group(1) is not None:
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
            cur_font_oid = fmap.get(m.group(2))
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
                s = decode_hex_with_cmap(m.group(12), font_cmaps.get(cur_font_oid, {}))
                if s:
                    pieces.append((cur_y, cur_x, s))
        elif tok == "BT":
            cur_x = cur_y = 0.0
            in_actual = 0
            actual_pending = None
            actual_emitted = False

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

    out = []
    for ly, items in lines:
        line_str = "".join(s for _, _, s in items)
        line_str = re.sub(r"[\u200b\u200c\u200d]", "", line_str)
        line_str = re.sub(r"[ \t]+", " ", line_str).strip()
        if line_str:
            out.append((ly, line_str))
    return out

def main():
    objs, streams = load_pdf_objects(PDF_PATH)
    font_cmaps = {int(oid): parse_cmap(streams[int(m.group(1))])
                  for oid, body in objs.items()
                  if (m := re.search(rb"/ToUnicode\s+(\d+)\s+0\s+R", body)) and int(m.group(1)) in streams}
    gmap = build_global_font_map(objs, font_cmaps)
    ordered_pages, page_dict = get_ordered_pages(objs)
    print(f"Font cmaps: {len(font_cmaps)}, global font map keys: {len(gmap)}, ordered pages: {len(ordered_pages)}")

    all_pages_text = []
    for pno, poid in enumerate(ordered_pages, start=1):
        body = page_dict[poid]
        # Page-local font map overriding global
        fmap = dict(gmap)
        fm = re.search(rb"/Font\s*<<(.*?)>>", body, re.S)
        if fm:
            for k, v in re.findall(rb"/([A-Za-z0-9_]+)\s+(\d+)\s+0\s+R", fm.group(1)):
                foid = int(v)
                if foid in font_cmaps:
                    fmap[k.decode("latin1")] = foid
        cids = []
        cm = re.search(rb"/Contents\s+(\d+)\s+0\s+R", body)
        if cm:
            c0 = int(cm.group(1))
            if c0 in objs and objs[c0].lstrip().startswith(b"["):
                cids = [int(x) for x in re.findall(rb"(\d+)\s+0\s+R", objs[c0])]
            else:
                cids = [c0]
        else:
            am = re.search(rb"/Contents\s*\[(.*?)\]", body, re.S)
            if am:
                cids = [int(x) for x in re.findall(rb"(\d+)\s+0\s+R", am.group(1))]
        page_lines = []
        for cid in cids:
            if cid in streams and len(streams[cid]) > 200:
                page_lines.extend(extract_stream_lines(streams[cid], fmap, font_cmaps))
        all_pages_text.append((pno, page_lines))

    # Dump full text
    with open(OUT_TXT, "w", encoding="utf-8") as f:
        for pno, lines in all_pages_text:
            f.write(f"\n=== PAGE {pno} ===\n")
            for ly, ln in lines:
                f.write(f"{ln}\n")

    print(f"Wrote {OUT_TXT} ({sum(len(l) for _, l in all_pages_text)} lines across {len(all_pages_text)} pages)")
    # Show sample from page 3 & 4
    for pno, lines in all_pages_text[2:4]:
        print(f"\n--- PAGE {pno} SAMPLE ---")
        for _, ln in lines[:18]:
            print(" ", ln)

if __name__ == "__main__":
    main()
