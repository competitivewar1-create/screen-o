#!/usr/bin/env python3
"""
Read-only, zero-deletion RRB NTPC Question Bank Auditor for ssc_master_workspace.html.
Computes exact DJB2 QIDs matching SscQuestionBankRepository.kt, audits every single question
across Phases 1–6, NEVER modifies the source HTML, and NEVER fakes external fact-check verification.
"""
import hashlib
import json
import os
import re
from collections import Counter, defaultdict
from datetime import datetime, timezone

HTML_PATH = "app/src/main/assets/ssc_master_workspace.html"
OUT_DIR = "audit"
AUDIT_DATE = "2026-12-27"

os.makedirs(OUT_DIR, exist_ok=True)


def compute_qid(prompt: str, correct_opt: str) -> str:
    """Exact match to Kotlin SscQuestionBankRepository.computeQid (signed 32-bit DJB2 -> uint base36)."""
    s = f"{prompt}|{correct_opt}"
    h = 5381
    for ch in s:
        h = (((h << 5) + h) + ord(ch)) & 0xFFFFFFFF
    # Convert unsigned 32-bit integer to base36 (matches Kotlin toUInt().toString(36))
    if h == 0:
        return "q0"
    digits = "0123456789abcdefghijklmnopqrstuvwxyz"
    out = []
    n = h
    while n > 0:
        out.append(digits[n % 36])
        n //= 36
    return "q" + "".join(reversed(out))


def extract_json_after(line: str, prefix: str, end_char: str) -> str:
    start = len(prefix)
    markers = [f"{end_char};const IMG=", f"{end_char};const $=", f"{end_char};const "]
    for m in markers:
        idx = line.find(m, start)
        if idx > start:
            return line[start:idx + 1]
    idx = line.rfind(f"{end_char};")
    return line[start:idx + 1] if idx > start else line[start:].strip().rstrip(";")


def norm_text(s: str) -> str:
    s = (s or "").lower()
    s = re.sub(r"[^\w\u0900-\u097f]+", " ", s)
    return re.sub(r"\s+", " ", s).strip()


def norm_opt(s: str) -> str:
    """Preserves mathematical signs (-, +, ., %, /, =) so '-8' != '8' and '1.5' != '15'."""
    s = (s or "").lower().strip()
    return re.sub(r"\s+", " ", s)


STOP_WORDS = {
    "है", "हैं", "था", "थी", "थे", "का", "की", "के", "को", "में", "से", "पर", "और", "या", "एक",
    "यह", "वह", "इस", "उस", "क्या", "कौन", "कब", "कहाँ", "किस", "क्यों", "कितने", "निम्न",
    "निम्नलिखित", "दिया", "गया", "जाता", "जाती", "होता", "होती", "होते", "करता", "करती", "कहलाता",
    "the", "of", "in", "to", "is", "are", "was", "were", "a", "an", "and", "or", "for", "on", "by",
    "which", "what", "who", "when", "where", "how", "following", "not", "from", "with", "as",
}


def token_set(s: str) -> frozenset:
    toks = [t for t in norm_text(s).split() if len(t) >= 2 and t not in STOP_WORDS]
    return frozenset(toks)


def classify_domain(subj_idx: int, subj_name: str, chap_name: str, prompt: str, is_comp: bool) -> tuple[str, str]:
    """Maps question to real RRB NTPC CBT-1/CBT-2 General Awareness sub-domain (never deletes)."""
    if is_comp:
        return "General Awareness", "Computer Awareness"
    txt = f"{subj_name} {chap_name} {prompt}".lower()
    if any(k in txt for k in ["कंप्यूटर", "computer", "ms word", "ms excel", "powerpoint", "cyber", "इंटरनेट", "email", "networking"]):
        return "General Awareness", "Computer Awareness"
    if any(k in txt for k in ["करेंट", "current affairs", "2026 ca", "मासिक करेंट"]):
        return "General Awareness", "Current Affairs"
    if subj_idx == 0 or "राजव्यवस्था" in subj_name or "polity" in subj_name.lower():
        return "General Awareness", "Indian Polity"
    if subj_idx == 1 or "विज्ञान" in subj_name or "science" in subj_name.lower():
        return "General Awareness", "General Science"
    if subj_idx == 2 or "भूगोल" in subj_name or "geography" in subj_name.lower():
        return "General Awareness", "Geography"
    if subj_idx == 3 or "इतिहास" in subj_name or "history" in subj_name.lower():
        return "General Awareness", "History"
    if subj_idx == 5 or "पर्यावरण" in subj_name or "environment" in subj_name.lower():
        return "General Awareness", "Environment"
    if subj_idx == 6 or "अर्थव्यवस्था" in subj_name or "economy" in subj_name.lower():
        return "General Awareness", "Economics"
    # Fine-grained Static GK & mixed PYQ sub-domain detection
    if any(k in txt for k in ["नृत्य", "शास्त्रीय", "त्योहार", "उत्सव", "मेला", "संगीत", "वाद्य", "कला", "संस्कृति", "मंदिर", "चित्रकला", "dance", "festival", "music", "art", "culture", "temple"]):
        return "General Awareness", "Art and Culture"
    if any(k in txt for k in ["खेल", "ओलंपिक", "क्रिकेट", "हॉकी", "बैडमिंटन", "फुटबॉल", "टूर्नामेंट", "कप", "खिलाड़ी", "olympic", "cricket", "hockey", "sport", "cup", "trophy"]):
        return "General Awareness", "Sports"
    if any(k in txt for k in ["दिवस", "important day", "मनाया जाता", "theme"]):
        return "General Awareness", "Important Days"
    if any(k in txt for k in ["पुरस्कार", "सम्मान", "भारत रत्न", "पद्म", "नोबेल", "अवार्ड", "award", "nobel", "padma", "prize"]):
        return "General Awareness", "Awards and Honours"
    if any(k in txt for k in ["संविधान", "अनुच्छेद", "संसद", "राष्ट्रपति", "राज्यपाल", "न्यायालय", "article", "constitution", "parliament", "amendment"]):
        return "General Awareness", "Indian Polity"
    if any(k in txt for k in ["नदी", "पर्वत", "दर्रा", "झील", "बांध", "महाद्वीप", "मरुस्थल", "जलसंधि", "river", "mountain", "lake", "dam", "strait"]):
        return "General Awareness", "Geography"
    if any(k in txt for k in ["मुगल", "मौर्य", "गुप्त", "गांधी", "आंदोलन", "संधि", "युद्ध", "वंश", "battle", "dynasty", "treaty"]):
        return "General Awareness", "History"
    if any(k in txt for k in ["विटामिन", "कोशिका", "रक्त", "रोग", "तत्व", "अम्ल", "दर्पण", "लेंस", "ध्वनि", "विद्युत", "vitamin", "cell", "acid", "enzyme", "physics", "chemistry"]):
        return "General Awareness", "General Science"
    if any(k in txt for k in ["जीडीपी", "gdp", "rbi", "बैंक", "बजट", "मुद्रास्फीति", "inflation", "tax", "पंचवर्षीय", "economy"]):
        return "General Awareness", "Economics"
    if any(k in txt for k in ["जैव विविधता", "राष्ट्रीय उद्यान", "रामसर", "ओजोन", "प्रदूषण", "biodiversity", "national park", "ramsar", "climate"]):
        return "General Awareness", "Environment"
    if subj_idx in (7, 19):
        return "General Awareness", "Static GK"
    return "General Awareness", "Static GK"


def classify_qtype_and_level(prompt: str, raw_lvl: str, options: list[str], explanation: str) -> tuple[str, str, str]:
    pl = prompt.lower()
    if any(k in pl for k in ["अभिकथन", "assertion", "कथन (a)", "कारण (r)"]):
        qtype = "Assertion and Reason"
        depth_bump = 2
    elif any(k in pl for k in ["सुमेलित", "match the", "सूची-i", "सूची i", "list-i", "जोड़ा"]):
        qtype = "Match the following"
        depth_bump = 2
    elif any(k in pl for k in ["कालानुक्रम", "कालक्रम", "chronological", "सही क्रम", "क्रम में व्यवस्थित"]):
        qtype = "Chronological order"
        depth_bump = 2
    elif any(k in pl for k in ["कथनों पर विचार", "कौन सा/से कथन", "कथन 1", "statement 1", "केवल 1", "1 और 2"]):
        qtype = "Statement-based"
        depth_bump = 2
    elif any(k in pl for k in ["सत्य नहीं", "गलत कथन", "असत्य", "incorrect statement", "not correct", "कौन-सा सही नहीं"]):
        qtype = "Correct/Incorrect statements"
        depth_bump = 1
    elif re.search(r"\d+\s*(cm|km|kg|m/s|%|hz|ohm|watt|volt|j|°c)", pl) and any(k in pl for k in ["गणना", "ज्ञात", "मान क्या", "कितना", "calculate", "value"]):
        qtype = "Numerical/Analytical"
        depth_bump = 1
    else:
        qtype = "Direct Factual"
        depth_bump = 0

    base = {"easy": 0, "mod": 1, "hard": 2}.get(raw_lvl, 1)
    if len(prompt) > 150 or len(explanation) > 450:
        depth_bump = max(depth_bump, 1)
    score = base + depth_bump
    if score <= 0:
        diff, cbt = "Easy", "Both"
    elif score == 1:
        diff, cbt = "Moderate", "Both"
    elif score == 2:
        diff, cbt = "Hard", "CBT-2"
    else:
        diff, cbt = "Advanced", "CBT-2"
    # Direct factual moderate/easy fit CBT-1 & CBT-2; hard conceptual fit CBT-2 primarily
    if qtype == "Direct Factual" and diff == "Hard":
        cbt = "Both"
    return qtype, diff, cbt


OUTDATED_PATTERNS = [
    r"\bवर्तमान\b", r"हाल ही में", r"\bवर्तमान में\b", r"\bनवनियुक्त\b", r"\bअद्यतन\b",
    r"\bcurrent(ly)?\b", r"\blatest\b", r"\bpresently\b", r"\bincumbent\b", r"\brecently appointed\b",
    r"मुख्य न्यायाधीश\s*कौन\s*हैं", r"राष्ट्रपति\s*कौन\s*हैं", r"प्रधानमंत्री\s*कौन\s*हैं",
    r"गवर्नर\s*कौन\s*हैं", r"अध्यक्ष\s*कौन\s*हैं", r"\bceo\b.*(कौन\s*हैं|\bis\b)",
    r"सूचकांक.*20(19|20|21|22|23|24)", r"रैंक.*20(19|20|21|22|23|24)",
    r"बजट\s*20(19|20|21|22|23|24)", r"budget\s*20(19|20|21|22|23|24)",
    r"आर्थिक सर्वेक्षण\s*20(19|20|21|22|23|24)",
]
OUTDATED_RE = re.compile("|".join(OUTDATED_PATTERNS), re.IGNORECASE)

AMBIGUOUS_PHRASES = [
    "उपर्युक्त सभी", "इनमें से सभी", "उपर्युक्त में से कोई नहीं", "इनमें से कोई नहीं",
    "all of the above", "none of the above", "both a and b", "a और b दोनों",
]

BROKEN_RE = re.compile(r"(\ufffd|\bundefined\b|\bNaN\b|\[\s*object\s+Object\s*\])")
YEAR_RE = re.compile(r"\b(201[5-9]|202[0-6])\b")


def load_html_data():
    sha = hashlib.sha256()
    subj_line = None
    en_line = None
    with open(HTML_PATH, "rb") as f:
        for raw in f:
            sha.update(raw)
            if subj_line is None and raw.startswith(b"const SUBJ="):
                subj_line = raw.decode("utf-8")
            elif en_line is None and raw.startswith(b"const EN="):
                en_line = raw.decode("utf-8")
    if not subj_line:
        raise RuntimeError("const SUBJ= not found in HTML")
    subj = json.loads(extract_json_after(subj_line, "const SUBJ=", "]"))
    en = json.loads(extract_json_after(en_line, "const EN=", "}")) if en_line else {}
    return sha.hexdigest(), os.path.getsize(HTML_PATH), subj, en


def main():
    sha256, file_size, subj_arr, en_map = load_html_data()
    records = []
    backup_subjects = []

    def walk_topic_items(si, s_name, s_en, is_comp, s_is_pyq, gi, g_name, g_tag, k_name, sub_name, sub_idx, q_list):
        for q in q_list:
            if not isinstance(q, dict):
                continue
            prompt = str(q.get("p", "") or "").strip()
            opts = [str(x or "") for x in (q.get("o") or [])]
            correct = opts[0] if opts else ""
            qid = compute_qid(prompt, correct)
            exp = str(q.get("e", "") or "").strip()
            detail = str(q.get("d", "") or "").strip()
            extra = str(q.get("x", "") or "").strip()
            full_exp = " | ".join([x for x in (exp, detail, extra) if x])
            raw_lvl = str(q.get("lvl", "mod") or "mod").lower()
            if raw_lvl not in ("easy", "mod", "hard"):
                raw_lvl = "mod"
            pyq_raw = q.get("pyq", "")
            pyq_str = str(pyq_raw or "").strip()
            has_en = qid in en_map
            has_img = bool(q.get("img"))
            t_name = str(q.get("t", "") or "").strip() or sub_name or k_name or g_name
            cur_link = str(q.get("cu", "") or "").strip()

            ntpc_subj, ntpc_domain = classify_domain(si, s_name, g_name, prompt, is_comp)
            qtype, diff, cbt = classify_qtype_and_level(prompt, raw_lvl, opts, full_exp)

            pyq_years = sorted(set(YEAR_RE.findall(f"{pyq_str} {s_name} {g_name} {k_name}")))
            pyq_status = "PYQ" if (bool(pyq_raw) or s_is_pyq or "pyq" in s_name.lower() or "pyq" in pyq_str.lower()) else "NON_PYQ"
            pyq_year = pyq_years[0] if pyq_years else ""

            issues = []
            hard_defect = False
            outdated_flag = False
            ambiguous_flag = False

            # Structural integrity checks
            if len(prompt) < 12:
                issues.append("SHORT_OR_EMPTY_PROMPT")
                hard_defect = True
            if len(opts) != 4:
                issues.append(f"OPTION_COUNT_{len(opts)}")
                hard_defect = True
            if any(not o.strip() for o in opts):
                issues.append("BLANK_OPTION")
                hard_defect = True
            is_case_sensitive_q = bool(re.search(r"(toggle\s*case|sentence\s*case|title\s*case|capitalize|=lower\(|=upper\(|=proper\(|=char\()", prompt, re.IGNORECASE))
            norm_opts = [
                (re.sub(r"\s+", " ", o.strip()) if is_case_sensitive_q else norm_opt(o))
                for o in opts if o.strip()
            ]
            if len(norm_opts) != len(set(norm_opts)):
                issues.append("DUPLICATE_OPTION")
                hard_defect = True
            if BROKEN_RE.search(f"{prompt} {' '.join(opts)} {full_exp}"):
                issues.append("BROKEN_ENCODING_OR_PLACEHOLDER")
                hard_defect = True
            if not full_exp:
                issues.append("MISSING_EXPLANATION")
                hard_defect = True
            elif len(full_exp) < 25:
                issues.append("STUB_EXPLANATION")
                ambiguous_flag = True

            # Ambiguity & quality checks
            pl = prompt.lower()
            if any(o.strip().lower() in AMBIGUOUS_PHRASES for o in opts):
                issues.append("ALL_OR_NONE_OF_ABOVE_OPTION")
                ambiguous_flag = True
            if prompt.endswith("...") or prompt.endswith("…"):
                issues.append("TRUNCATED_PROMPT")
                ambiguous_flag = True
            if ("निम्नलिखित में से" in pl or "निम्न में से" in pl) and not opts:
                issues.append("MISSING_OPTIONS_FOR_REFERENCE")
                hard_defect = True
            if has_img:
                issues.append("IMAGE_DEPENDENT_QUESTION")
            if not has_en:
                issues.append("MISSING_ENGLISH_PAIR")
            # Suspicious PYQ year check (e.g., future/unattributed)
            if pyq_status == "PYQ" and pyq_str.lower() in ("true", "1", "yes") and not pyq_year:
                issues.append("PYQ_YEAR_MISSING")

            # Explanation vs correct answer sanity heuristic (short numeric/token check)
            ans_clean = norm_text(correct)
            if full_exp and ans_clean and len(ans_clean) <= 32 and len(ans_clean.split()) <= 3:
                if ans_clean not in norm_text(full_exp):
                    # Check if any meaningful token of answer appears in explanation
                    ans_toks = [t for t in ans_clean.split() if len(t) >= 2]
                    if ans_toks and not any(t in norm_text(full_exp) for t in ans_toks):
                        issues.append("ANSWER_NOT_REFERENCED_IN_EXP")
                        ambiguous_flag = True

            # Outdated / time-sensitive detection (exclude computer UI 'current cell/window/tab/slide' wording)
            is_comp_ui_current = is_comp and bool(re.search(r"(वर्तमान\s*(सेल|दस्तावेज़|विंडो|टैब|पेज|पृष्ठ|लाइन|दिनांक|समय|स्लाइड|फ़ोल्डर|कार्य|रीजन|डेटा|स्थान|वर्कबुक|वर्कशीट|पीढ़ी|चयन|शीट)|current\s*slide)", prompt, re.IGNORECASE))
            if not is_comp_ui_current and OUTDATED_RE.search(prompt):
                issues.append("TIME_SENSITIVE_OR_OUTDATED_FACT")
                outdated_flag = True
            elif si == 8 and re.search(r"202[0-4]", prompt):
                issues.append("OLDER_CA_REFERENCE")
                outdated_flag = True

            # Option length skew check (answer > 2.8x average distractor length)
            if len(opts) == 4 and all(o.strip() for o in opts):
                avg_d = sum(len(o.strip()) for o in opts[1:]) / 3.0
                if avg_d >= 4 and len(correct.strip()) > max(45, avg_d * 2.8):
                    issues.append("OPTION_LENGTH_CLUE_SKEW")

            # Note: out-of-syllabus heuristic (no Maths/English in this GK+CA+Comp bank, but double-check!)
            out_of_syllabus = False
            if re.search(r"(antonym|synonym|idiom|one word substitution|active voice|passive voice|direct speech|indirect speech|fill in the blank with correct grammar|choose the correctly spelt)", pl):
                issues.append("POSSIBLE_ENGLISH_OUT_OF_SYLLABUS")
                out_of_syllabus = True

            records.append({
                "index": len(records),
                "qid": qid,
                "subjectIndex": si,
                "subjectRaw": s_name,
                "subjectEn": s_en,
                "chapterIndex": gi,
                "chapter": g_name,
                "topic": t_name,
                "subTopic": sub_name,
                "prompt": prompt,
                "options": opts,
                "correctAnswer": correct,
                "explanation": exp,
                "detail": detail,
                "extra": extra,
                "hasEnglishPair": has_en,
                "hasImage": has_img,
                "currentLink": cur_link,
                "ntpcSubject": ntpc_subj,
                "ntpcDomain": ntpc_domain,
                "questionType": qtype,
                "rawLevel": raw_lvl,
                "difficulty": diff,
                "examLevel": cbt,
                "pyqStatus": pyq_status,
                "pyqYear": pyq_year,
                "pyqRaw": pyq_str,
                "issues": issues,
                "_hard": hard_defect,
                "_outdated": outdated_flag,
                "_ambiguous": ambiguous_flag,
                "_oos": out_of_syllabus,
                "_expLen": len(full_exp),
                "_normPrompt": norm_text(prompt),
                "_normAns": ans_clean,
                "_tokens": token_set(prompt),
            })

    for si, s in enumerate(subj_arr):
        s_name = str(s.get("n", f"Subject {si}"))
        s_en = str(s.get("en", ""))
        is_comp = bool(s.get("isComp", False))
        s_is_pyq = bool(s.get("isPyq", False))
        s_count_before = len(records)
        chap_meta = []
        for gi, g in enumerate(s.get("G", [])):
            g_name = str(g.get("n", f"Chapter {gi+1}"))
            g_tag = str(g.get("tag", g_name))
            g_count_before = len(records)
            for k in g.get("k", []):
                if not isinstance(k, dict):
                    continue
                k_name = str(k.get("n", "") or "")
                if isinstance(k.get("q"), list):
                    walk_topic_items(si, s_name, s_en, is_comp, s_is_pyq, gi, g_name, g_tag, k_name, "", 0, k["q"])
                if isinstance(k.get("s"), list):
                    for s_idx, sub in enumerate(k["s"]):
                        if isinstance(sub, dict) and isinstance(sub.get("q"), list):
                            sub_name = str(sub.get("n", "") or "")
                            walk_topic_items(si, s_name, s_en, is_comp, s_is_pyq, gi, g_name, g_tag, k_name, sub_name, s_idx, sub["q"])
            chap_meta.append({"chapterIndex": gi, "name": g_name, "count": len(records) - g_count_before})
        backup_subjects.append({
            "subjectIndex": si,
            "name": s_name,
            "nameEn": s_en,
            "isComp": is_comp,
            "isPyq": s_is_pyq,
            "questionCount": len(records) - s_count_before,
            "chapters": chap_meta,
        })

    # ─── Phase 6: Exact & Near-Duplicate Detection (Zero Deletion!) ──────────
    def quality_score(r):
        return (
            (100 if not r["_hard"] else 0)
            + (20 if r["hasEnglishPair"] else 0)
            + (15 if len(r["options"]) == 4 else 0)
            + min(r["_expLen"], 600) // 10
            + (10 if r["pyqYear"] else 0)
            - r["index"] * 1e-6
        )

    # 1. Exact duplicate by (normPrompt, normAns) and by normPrompt alone
    by_exact_pair = defaultdict(list)
    by_norm_prompt = defaultdict(list)
    for r in records:
        if r["_normPrompt"]:
            by_exact_pair[(r["_normPrompt"], r["_normAns"])].append(r)
            by_norm_prompt[r["_normPrompt"]].append(r)

    dup_status = {}
    dup_of = {}
    exact_clusters = 0
    for key, group in by_exact_pair.items():
        if len(group) > 1:
            exact_clusters += 1
            best = max(group, key=quality_score)
            dup_status[best["index"]] = "PRIMARY_WITH_DUPLICATES"
            for item in group:
                if item["index"] != best["index"]:
                    dup_status[item["index"]] = "DUPLICATE_EXACT"
                    dup_of[item["index"]] = best["qid"]

    prompt_only_clusters = 0
    generic_prompts = {
        norm_text("निम्न में से कौन-सा जोड़ा सही है"),
        norm_text("निम्नलिखित में से कौन-सा सही है"),
        norm_text("निम्न में से कौन सा सही है"),
        norm_text("सही जोड़ा चुनिए"),
        norm_text("सही उत्तर चुनिए"),
    }
    for key, group in by_norm_prompt.items():
        if len(group) > 1 and key not in generic_prompts and len(key) >= 18:
            best = max(group, key=quality_score)
            best_opts = {norm_opt(o) for o in best["options"] if o.strip()}
            marked_any = False
            for item in group:
                if item["index"] != best["index"] and item["index"] not in dup_status:
                    it_opts = {norm_opt(o) for o in item["options"] if o.strip()}
                    overlap = len(best_opts & it_opts) / max(1, len(best_opts | it_opts))
                    if item["_normAns"] == best["_normAns"] or overlap >= 0.5:
                        dup_status[item["index"]] = "DUPLICATE_EXACT_PROMPT"
                        dup_of[item["index"]] = best["qid"]
                        marked_any = True
            if marked_any:
                dup_status.setdefault(best["index"], "PRIMARY_WITH_DUPLICATES")
                prompt_only_clusters += 1

    # 2. Near-duplicate detection within same subject via inverted token index (Jaccard >= 0.85, len >= 5 tokens)
    near_pairs = 0
    by_subj = defaultdict(list)
    for r in records:
        if r["index"] not in dup_status and len(r["_tokens"]) >= 5:
            by_subj[r["subjectIndex"]].append(r)

    for si, items in by_subj.items():
        inv = defaultdict(list)
        # Skip ultra-common tokens within subject (> 180 hits) for O(n) speed
        tok_freq = Counter()
        for r in items:
            for t in r["_tokens"]:
                tok_freq[t] += 1
        for pos, r in enumerate(items):
            r["_rare"] = sorted([t for t in r["_tokens"] if tok_freq[t] <= 180], key=lambda t: tok_freq[t])[:4]
            for t in r["_rare"]:
                inv[t].append(pos)

        seen_pairs = set()
        for pos, r in enumerate(items):
            if r["index"] in dup_status:
                continue
            cands = set()
            for t in r["_rare"]:
                for cp in inv[t]:
                    if cp > pos:
                        cands.add(cp)
            t1 = r["_tokens"]
            for cp in cands:
                if (pos, cp) in seen_pairs:
                    continue
                seen_pairs.add((pos, cp))
                r2 = items[cp]
                if r2["index"] in dup_status:
                    continue
                t2 = r2["_tokens"]
                # Quick length bound for Jaccard >= 0.85
                if min(len(t1), len(t2)) / max(len(t1), len(t2)) < 0.85:
                    continue
                inter = len(t1 & t2)
                union = len(t1 | t2)
                if union > 0 and (inter / union) >= 0.85:
                    # Also ensure same answer or high similarity
                    if r["_normAns"] == r2["_normAns"]:
                        best, other = (r, r2) if quality_score(r) >= quality_score(r2) else (r2, r)
                        dup_status[best["index"]] = dup_status.get(best["index"], "PRIMARY_WITH_DUPLICATES")
                        dup_status[other["index"]] = "DUPLICATE_NEAR"
                        dup_of[other["index"]] = best["qid"]
                        near_pairs += 1

    # ─── Assign Strictly Honest Verification Statuses ────────────────────────
    qid_counts = Counter(r["qid"] for r in records)
    status_counts = Counter()
    issue_counts = Counter()
    domain_counts = Counter()
    diff_counts = Counter()
    cbt_counts = Counter()
    qtype_counts = Counter()
    pyq_counts = Counter()
    subj_summary = defaultdict(lambda: Counter())

    jsonl_path = os.path.join(OUT_DIR, "ntpc_question_bank_audit.jsonl")
    flagged_sample = []

    with open(jsonl_path, "w", encoding="utf-8") as out:
        for r in records:
            dstat = dup_status.get(r["index"], "UNIQUE")
            dref = dup_of.get(r["index"], "")
            if dstat in ("DUPLICATE_EXACT", "DUPLICATE_EXACT_PROMPT", "DUPLICATE_NEAR"):
                vstat = "DUPLICATE"
                if "DUPLICATE_RECORD" not in r["issues"]:
                    r["issues"].append(dstat)
            elif r["_oos"]:
                vstat = "OUT OF SYLLABUS"
            elif r["_hard"]:
                vstat = "CORRECTION REQUIRED"
            elif r["_outdated"]:
                vstat = "OUTDATED"
            elif r["_ambiguous"]:
                vstat = "AMBIGUOUS"
            else:
                # Honest rule: NO unverified question is ever marked VERIFIED by script alone!
                vstat = "NEEDS MANUAL REVIEW"

            status_counts[vstat] += 1
            domain_counts[r["ntpcDomain"]] += 1
            diff_counts[r["difficulty"]] += 1
            cbt_counts[r["examLevel"]] += 1
            qtype_counts[r["questionType"]] += 1
            pyq_counts[r["pyqStatus"]] += 1
            subj_summary[r["subjectIndex"]][vstat] += 1
            subj_summary[r["subjectIndex"]]["TOTAL"] += 1
            for iss in r["issues"]:
                issue_counts[iss] += 1

            clean_rec = {
                "qid": r["qid"],
                "subjectIndex": r["subjectIndex"],
                "subjectRaw": r["subjectRaw"],
                "chapterIndex": r["chapterIndex"],
                "ntpcSubject": r["ntpcSubject"],
                "ntpcDomain": r["ntpcDomain"],
                "chapter": r["chapter"],
                "topic": r["topic"],
                "subTopic": r["subTopic"],
                "prompt": r["prompt"],
                "options": r["options"],
                "correctAnswer": r["correctAnswer"],
                "explanation": r["explanation"],
                "hasEnglishPair": r["hasEnglishPair"],
                "hasImage": r["hasImage"],
                "questionType": r["questionType"],
                "difficulty": r["difficulty"],
                "examLevel": r["examLevel"],
                "pyqStatus": r["pyqStatus"],
                "pyqYear": r["pyqYear"],
                "verificationStatus": vstat,
                "issues": r["issues"],
                "source": "",
                "sourceUrl": "",
                "lastVerifiedDate": "",
                "duplicateStatus": dstat,
                "duplicateOfQid": dref,
                "programmaticAuditDate": AUDIT_DATE,
            }
            out.write(json.dumps(clean_rec, ensure_ascii=False) + "\n")

            if vstat in ("CORRECTION REQUIRED", "OUTDATED", "AMBIGUOUS") and len(flagged_sample) < 60:
                flagged_sample.append({
                    "qid": r["qid"],
                    "subject": r["subjectRaw"],
                    "chapter": r["chapter"],
                    "status": vstat,
                    "issues": r["issues"],
                    "prompt": r["prompt"][:160],
                    "correctAnswer": r["correctAnswer"][:90],
                })

    # Write backup manifest
    backup_manifest = {
        "sourceFile": HTML_PATH,
        "sha256": sha256,
        "byteSize": file_size,
        "snapshotDateUtc": datetime.now(timezone.utc).isoformat(),
        "totalSubjects": len(subj_arr),
        "totalQuestions": len(records),
        "uniqueQids": len(qid_counts),
        "qidCollisions": sum(1 for c in qid_counts.values() if c > 1),
        "englishPairs": len(en_map),
        "note": "Source HTML was audited strictly read-only. Zero questions were modified or deleted.",
        "subjects": backup_subjects,
    }
    with open(os.path.join(OUT_DIR, "backup_manifest.json"), "w", encoding="utf-8") as f:
        json.dump(backup_manifest, f, ensure_ascii=False, indent=2)

    summary = {
        "auditDate": AUDIT_DATE,
        "sourceFile": HTML_PATH,
        "sourceSha256": sha256,
        "totalOriginalQuestions": len(records),
        "uniqueQids": len(qid_counts),
        "qidCollisions": sum(1 for c in qid_counts.values() if c > 1),
        "programmaticallyAudited": len(records),
        "externallyFactCheckedVerified": 0,  # Updated after Phase 3 web verification batch!
        "verificationStatusCounts": dict(status_counts),
        "issueCounts": dict(issue_counts.most_common()),
        "domainCounts": dict(domain_counts.most_common()),
        "difficultyCounts": dict(diff_counts),
        "examLevelCounts": dict(cbt_counts),
        "questionTypeCounts": dict(qtype_counts.most_common()),
        "pyqCounts": dict(pyq_counts),
        "duplicateStats": {
            "exactClusters": exact_clusters,
            "promptOnlyExtraClusters": prompt_only_clusters,
            "nearDuplicatePairs": near_pairs,
            "totalDuplicateSecondaryRecords": status_counts.get("DUPLICATE", 0),
        },
        "perSubjectSummary": [
            {
                "subjectIndex": m["subjectIndex"],
                "name": m["name"],
                "total": subj_summary[m["subjectIndex"]]["TOTAL"],
                "statuses": {k: v for k, v in subj_summary[m["subjectIndex"]].items() if k != "TOTAL"},
            }
            for m in backup_subjects
        ],
        "flaggedSample": flagged_sample[:40],
    }
    with open(os.path.join(OUT_DIR, "ntpc_audit_summary.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)

    print("TOTAL_QUESTIONS:", len(records))
    print("UNIQUE_QIDS:", len(qid_counts))
    print("QID_COLLISIONS:", summary["qidCollisions"])
    print("STATUS_COUNTS:", json.dumps(dict(status_counts), ensure_ascii=False))
    print("DUP_STATS:", json.dumps(summary["duplicateStats"], ensure_ascii=False))
    print("TOP_ISSUES:", json.dumps(issue_counts.most_common(15), ensure_ascii=False))
    print("DOMAINS:", json.dumps(dict(domain_counts.most_common()), ensure_ascii=False))
    print("DIFFICULTY:", json.dumps(dict(diff_counts), ensure_ascii=False))
    print("EXAM_LEVEL:", json.dumps(dict(cbt_counts), ensure_ascii=False))
    print("QTYPES:", json.dumps(dict(qtype_counts.most_common()), ensure_ascii=False))


if __name__ == "__main__":
    main()
