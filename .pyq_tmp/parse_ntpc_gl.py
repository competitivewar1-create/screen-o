#!/usr/bin/env python3
"""Parse all 18 subjects from .pyq_tmp/ntpc_gl_clean.txt (plus recover History Q1-Q8 if on Page 3)."""
import json
import re

IN_TXT = ".pyq_tmp/ntpc_gl_clean.txt"
OUT_JSON = ".pyq_tmp/ntpc_gl_gk_parsed.json"

SUBJECT_NAMES = [
    "History", "Geography", "Polity", "Economics", "Physics", "Chemistry",
    "Biology", "Computer", "Art & Culture", "Books & Author", "Govt. Schemes",
    "Award & Honour", "Sports", "Music & Dance", "Science & Technology",
    "Famous Personalities", "Static GK", "Current Affairs",
]

# Also check if History Q1-Q8 are near end of file (due to oid ordering)
def parse_options(opt_blob: str):
    # Support A)...B)...C)...D)... even directly after %, +, ), ", ', /, Hindi chars, or digits
    matches = list(re.finditer(r"(?:^|(?<![A-Za-z]))([A-D])\)\s*", opt_blob))
    # Fallback if preceded by English word glued directly (e.g. "CtrlB)")
    seq = []
    want = ["A", "B", "C", "D"]
    idx = 0
    for m in matches:
        if m.group(1) == want[idx]:
            seq.append(m)
            idx += 1
            if idx == 4:
                break
    if len(seq) != 4:
        matches2 = list(re.finditer(r"([A-D])\)\s*", opt_blob))
        seq = []
        idx = 0
        for m in matches2:
            if m.group(1) == want[idx]:
                seq.append(m)
                idx += 1
                if idx == 4:
                    break
    if len(seq) != 4:
        return None
    opts = []
    for i in range(4):
        start = seq[i].end()
        end = seq[i+1].start() if i < 3 else len(opt_blob)
        val = re.sub(r"\s+", " ", opt_blob[start:end]).strip()
        if not val:
            return None
        opts.append(val)
    return opts

def main():
    lines = open(IN_TXT, "r", encoding="utf-8").read().splitlines()

    # Locate the 17 Q1) boundaries for subjects 1..17
    q1_idxs = [i for i, l in enumerate(lines) if re.match(r"^Q1\)", l.strip())]
    print("Found Q1) markers:", len(q1_idxs))
    # Boundaries: [0..q1_idxs[0]], [q1_idxs[0]..q1_idxs[1]], ...
    if len(q1_idxs) != 17:
        for i in q1_idxs:
            print(" ", i+1, lines[i][:70])
        return

    bounds = [(0, q1_idxs[0])]
    for k in range(16):
        bounds.append((q1_idxs[k], q1_idxs[k+1]))
    bounds.append((q1_idxs[16], len(lines)))

    # First check if History Q1-Q8 are hiding after Current Affairs or inside Page > 290
    tail_q1 = [i for i in range(q1_idxs[16]+1, len(lines)) if re.match(r"^Q[1-8]\)", lines[i].strip())]
    if tail_q1:
        print("Tail Q1-Q8 lines after CA start:", len(tail_q1), "first:", tail_q1[0]+1, lines[tail_q1[0]][:60])

    all_questions = []
    for s_idx, (lo, hi) in enumerate(bounds):
        subj = SUBJECT_NAMES[s_idx]
        slines = lines[lo:hi]
        q_map = {}
        ans_map = {}
        cur_qnum = None
        cur_buf = []
        pending_sup = ""

        def flush_q():
            nonlocal cur_qnum, cur_buf
            if cur_qnum is None:
                return
            cleaned = []
            date_meta = ""
            for l in cur_buf:
                if re.search(r"Right:\s*[\d.]+%|Wrong:\s*[\d.]+%", l):
                    dm = re.search(r"(\d{2}/\d{2}/\d{4})", l)
                    if dm:
                        date_meta = dm.group(1)
                    continue
                if re.match(r"^\d{2}/\d{2}/\d{4}", l):
                    date_meta = l[:10]
                    continue
                cleaned.append(l)
            full = re.sub(r"\s+", " ", " ".join(cleaned)).strip()
            # Find A) separating stem from options
            m_a = re.search(r"(?:^|(?<=[\s\?\u0964\.\:]))A\)\s*", full)
            if not m_a:
                m_a = re.search(r"A\)", full)
            if m_a:
                stem = full[:m_a.start()].strip()
                opt_blob = full[m_a.start():].strip()
                opts = parse_options(opt_blob)
                if stem and opts:
                    # Don't overwrite if already parsed
                    if cur_qnum not in q_map:
                        q_map[cur_qnum] = (stem, opts, date_meta)
            cur_qnum = None
            cur_buf = []

        for l in slines:
            s = l.strip()
            if not s or s.startswith("=== PAGE "):
                continue
            if re.match(r"^Answer Key", s, re.I):
                flush_q()
                continue
            # Answer key row: e.g. "Q1: 3Q2: 2Q3: 2Q4: 4Q5: 3"
            ak = re.findall(r"Q(\d+)\s*:\s*([1-4])", s)
            if ak and (len(ak) >= 2 or re.match(r"^Q\d+\s*:\s*[1-4]$", s)):
                flush_q()
                for qn_s, av in ak:
                    ans_map[int(qn_s)] = int(av) - 1
                continue
            if re.match(r"^(वीं|वां|वें|st|nd|rd|th)$", s):
                pending_sup = s
                continue
            mq = re.match(r"^Q(\d+)\)\s*(.*)$", s)
            if mq:
                flush_q()
                cur_qnum = int(mq.group(1))
                rest = mq.group(2).strip()
                if pending_sup:
                    rest = re.sub(r"(\d+)(?!.*\d)", r"\1" + pending_sup, rest, count=1) if re.search(r"\d+", rest) else rest
                    pending_sup = ""
                cur_buf = [rest] if rest else []
                continue
            if cur_qnum is not None:
                cur_buf.append(s)
                if re.search(r"Right:\s*[\d.]+%", s):
                    flush_q()
        flush_q()

        matched = 0
        for qn in sorted(q_map.keys()):
            if qn not in ans_map:
                continue
            stem, opts, dt = q_map[qn]
            ai = ans_map[qn]
            correct_opt = opts[ai]
            reordered = [correct_opt] + [o for i, o in enumerate(opts) if i != ai]
            all_questions.append({
                "exam": "NTPC CBT-1 GL 2025",
                "subject": subj,
                "num": qn,
                "date": dt,
                "prompt": stem,
                "options": reordered,
            })
            matched += 1
        print(f"  {subj:22s} | matched={matched:4d} | q={len(q_map):4d} | ak={len(ans_map):4d} | missing_q={max(0,len(ans_map)-len(q_map))} | missing_ak={len(q_map)-matched}")

    print(f"TOTAL NTPC GL GK EXTRACTED: {len(all_questions)}")
    with open(OUT_JSON, "w", encoding="utf-8") as f:
        json.dump(all_questions, f, ensure_ascii=False, indent=1)

if __name__ == "__main__":
    main()
