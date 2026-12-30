# -*- coding: utf-8 -*-
import json, re, sys
from pathlib import Path

sys.path.insert(0, "tmp")

ANDROID_PATH = Path("app/src/main/assets/rrb_pyq_bank.json")
WEB_PATH = Path("docs/index.html")
DEV_RE = re.compile(r"[\u0900-\u097F]")

def validate_map(m, expected_len, label):
    keys = set(m.keys())
    expected = set(range(expected_len))
    if keys != expected:
        missing = sorted(expected - keys)
        extra = sorted(keys - expected)
        raise AssertionError(f"{label}: missing={missing[:10]} extra={extra[:10]}")
    for i in range(expected_len):
        t = m[i]
        if not isinstance(t, str):
            raise AssertionError(f"{label}[{i}]: not str")
        if not t.startswith("क्यों सही है:"):
            raise AssertionError(f"{label}[{i}]: bad prefix: {t[:30]}")
        if "संबंधित तथ्य:" not in t:
            raise AssertionError(f"{label}[{i}]: missing संबंधित तथ्य:")
        if "• " not in t:
            raise AssertionError(f"{label}[{i}]: missing bullet")
        if len(t) < 60:
            raise AssertionError(f"{label}[{i}]: too short ({len(t)})")
        if not DEV_RE.search(t):
            raise AssertionError(f"{label}[{i}]: no Devanagari")
        if t.startswith("✓") or "प्रमुख भिन्न विकल्प" in t:
            raise AssertionError(f"{label}[{i}]: forbidden template text")

def find_subj_span(html):
    marker = "const SUBJ="
    start = html.index(marker) + len(marker)
    arr_start = html.index("[", start)
    depth = 0
    in_str = False
    esc = False
    quote = ""
    for idx in range(arr_start, len(html)):
        ch = html[idx]
        if in_str:
            if esc:
                esc = False
            elif ch == "\\":
                esc = True
            elif ch == quote:
                in_str = False
        else:
            if ch in ('"', "'"):
                in_str = True
                quote = ch
            elif ch == "[":
                depth += 1
            elif ch == "]":
                depth -= 1
                if depth == 0:
                    return arr_start, idx + 1
    raise RuntimeError("Could not find end of SUBJ array")

def apply_subject(bank_idx, group_maps):
    bank = json.loads(ANDROID_PATH.read_text(encoding="utf-8"))
    subj = bank[bank_idx]
    groups = subj["G"]
    assert len(groups) == len(group_maps), f"bank[{bank_idx}] groups={len(groups)} maps={len(group_maps)}"
    total = 0
    for gi, (g, m) in enumerate(zip(groups, group_maps)):
        qs = [q for s in g["k"] for q in s["q"]]
        validate_map(m, len(qs), f"bank[{bank_idx}].G[{gi}]")
        for qi, q in enumerate(qs):
            q["e"] = m[qi]
        total += len(qs)

    ANDROID_PATH.write_text(json.dumps(bank, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    html = WEB_PATH.read_text(encoding="utf-8")
    a_start, a_end = find_subj_span(html)
    web_arr = json.loads(html[a_start:a_end])
    w_idx = 20 + bank_idx
    w_subj = web_arr[w_idx]
    assert w_subj["title"] == subj["title"], f"Title mismatch: web={w_subj['title']!r} android={subj['title']!r}"
    assert len(w_subj["G"]) == len(groups), "Web group count mismatch"
    for gi, (wg, ag) in enumerate(zip(w_subj["G"], groups)):
        wqs = [q for s in wg["k"] for q in s["q"]]
        aqs = [q for s in ag["k"] for q in s["q"]]
        assert len(wqs) == len(aqs), f"G[{gi}] len mismatch"
        for qi, (wq, aq) in enumerate(zip(wqs, aqs)):
            assert wq["p"] == aq["p"], f"G[{gi}].q[{qi}] prompt mismatch"
            wq["e"] = aq["e"]
    new_json = json.dumps(web_arr, ensure_ascii=False, separators=(",", ":"))
    WEB_PATH.write_text(html[:a_start] + new_json + html[a_end:], encoding="utf-8")
    print(f"OK bank[{bank_idx}] {subj['title']}: {total}/{total} applied & parity-verified (Android + Web SUBJ[{w_idx}])")

if __name__ == "__main__":
    # Usage: python3 tmp/apply_subj.py <bank_idx> <mod1:VAR1> <mod2:VAR2> ...
    bi = int(sys.argv[1])
    maps = []
    for spec in sys.argv[2:]:
        mod_name, var_name = spec.split(":")
        mod = __import__(mod_name)
        maps.append(getattr(mod, var_name))
    apply_subject(bi, maps)
