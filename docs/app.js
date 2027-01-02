/* Mera Safar Web — Exact functional & visual mirror of Android SafarHostScreen */
(function () {
  "use strict";

  const THEMES = [
    { key: "dark", icon: "🌑", label: "Dark", bg: "#0e1118" },
    { key: "amoled", icon: "🖤", label: "AMOLED", bg: "#000000" },
    { key: "light", icon: "☀️", label: "Light", bg: "#f6f7fb" },
    { key: "sepia", icon: "📜", label: "Sepia", bg: "#f5efe1" },
    { key: "plum", icon: "🍇", label: "Royal Plum", bg: "#1c0b3a" },
    { key: "emerald", icon: "🌲", label: "Emerald", bg: "#061612" },
    { key: "ocean", icon: "🌊", label: "Ocean Blue", bg: "#071222" },
    { key: "sunset", icon: "🌅", label: "Sunset", bg: "#190e12" },
    { key: "sakura", icon: "🌸", label: "Sakura", bg: "#180c17" },
    { key: "nord", icon: "🧊", label: "Nord", bg: "#131820" },
    { key: "mint_light", icon: "🍃", label: "Mint Light", bg: "#effaf5" },
    { key: "lavender_light", icon: "🪻", label: "Lavender", bg: "#f5f3ff" },
  ];

  const ACCENTS = [
    { key: "default", label: "Default", color: "#4338ca" },
    { key: "violet", label: "Violet", color: "#7c6bff" },
    { key: "emerald", label: "Emerald", color: "#10b981" },
    { key: "ocean", label: "Ocean", color: "#3b82f6" },
    { key: "amber", label: "Amber", color: "#f59e0b" },
    { key: "rose", label: "Rose", color: "#ec4899" },
  ];

  const WRONG_REASONS = [
    { key: "concept", label: "Concept Gap" },
    { key: "silly", label: "Silly Error" },
    { key: "guess", label: "Guess" },
    { key: "time", label: "Time" },
  ];

  const POLITY_PARTS = [
    ["प्रस्तावना व परिचय", [0, 1, 2, 17]],
    ["भाग 1–2: संघ व नागरिकता", [3]],
    ["भाग 3: मौलिक अधिकार", [4]],
    ["भाग 4–4A: निदेशक तत्व व कर्तव्य", [5]],
    ["भाग 5: संघ", [6, 7, 8, 12]],
    ["भाग 6: राज्य", [9]],
    ["भाग 9–9A: स्थानीय सरकार", [13]],
    ["भाग 11: केंद्र-राज्य संबंध", [10]],
    ["भाग 18 व 20: आपातकाल, संशोधन", [11]],
    ["निकाय व कानून", [14, 15, 16]],
  ];

  const SCIENCE_SPLITS = [
    ["जीव विज्ञान", ["जीव", "biology", "बायो", "पादप", "जंतु", "कोशिका", "रोग", "विटामिन"]],
    ["भौतिकी", ["भौतिक", "physics", "बल", "ऊर्जा", "प्रकाश", "ध्वनि", "विद्युत", "चुंबक", "मात्रक"]],
    ["रसायन विज्ञान", ["रसायन", "chemistry", "अम्ल", "धातु", "परमाणु", "तत्व", "आवर्त", "अभिक्रिया"]],
  ];

  const KEYS = {
    att: "p1_att",
    mem: "p1_mem",
    srs: "r_box",
    bm: "r_bm",
    read: "r_read",
    know: "p1_know",
    daily: "p1_daily",
    lastRead: "p1_last_read",
    stars: "p1_ms_stars",
    exam: "p1_ms_exam",
    wrongReasons: "p1_wrong_reasons",
    aiExp: "p1_ai_exp",
    diag: "p1_diag_100",
    prefs: "p1_prefs",
    theme: "ms_theme",
    accent: "ms_accent",
    zoom: "p1_ms_zoom",
    unfinished: "ms_unfinished_quiz",
  };

  // --- Safe helpers ---
  function esc(str) {
    return String(str == null ? "" : str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function cleanName(raw) {
    return String(raw || "")
      .replace(/^[\p{So}\p{Cs}\uFE0F\u200D\s]+/gu, "")
      .trim() || String(raw || "").trim();
  }

  // Exact match of SscQuestionBankRepository.computeQid
  function computeQid(prompt, correctOpt) {
    const s = String(prompt || "") + "|" + String(correctOpt || "");
    let h = 5381;
    for (let i = 0; i < s.length; i++) {
      h = (((h << 5) + h) + s.charCodeAt(i)) | 0;
    }
    return "q" + (h >>> 0).toString(36);
  }

  function todayKey(offsetDays) {
    const d = new Date();
    if (offsetDays) d.setDate(d.getDate() + offsetDays);
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, "0");
    const day = String(d.getDate()).padStart(2, "0");
    return y + "-" + m + "-" + day;
  }

  function formatEta(totalSec) {
    const s = Math.max(0, Math.round(totalSec));
    if (s < 60) return s + "s";
    if (s < 3600) {
      const m = Math.floor(s / 60);
      const rem = s % 60;
      return rem ? m + "m " + rem + "s" : m + "m";
    }
    const h = Math.floor(s / 3600);
    const m = String(Math.floor((s % 3600) / 60)).padStart(2, "0");
    return h + "h " + m + "m";
  }

  function readJson(key, fallback) {
    try {
      const raw = localStorage.getItem(key);
      if (!raw) return fallback;
      const parsed = JSON.parse(raw);
      return parsed == null ? fallback : parsed;
    } catch (_) {
      return fallback;
    }
  }

  function writeJson(key, val) {
    try {
      localStorage.setItem(key, JSON.stringify(val));
      if (typeof window.__atelierCloudNotify === "function") {
        window.__atelierCloudNotify(key);
      }
    } catch (_) {}
  }

  function toast(msg) {
    const el = document.getElementById("toast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("show");
    clearTimeout(toast._t);
    toast._t = setTimeout(() => el.classList.remove("show"), 2000);
  }
  window.toast = toast;

  function shuffle(arr) {
    const a = arr.slice();
    for (let i = a.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      const tmp = a[i];
      a[i] = a[j];
      a[j] = tmp;
    }
    return a;
  }

  function extractYear(q, subjName) {
    const sources = [q.cu, q.detail, q.topicTag, q.sectionLabel, subjName];
    for (let i = 0; i < sources.length; i++) {
      const m = String(sources[i] || "").match(/\b(202[0-6]|201[5-9])\b/);
      if (m) return m[1];
    }
    return "";
  }

  // --- Data Normalization ---
  const EN_DICT = window.EN_DICT || {};
  const bank = {
    subjects: [],
    byId: Object.create(null),
    bySubject: [],
    byChapter: [],
    worlds: [],
    pyqLoaded: false,
    pyqLoading: false,
    pyqProgress: "",
    pyqError: null,
    pyqSubjectIndices: [],
  };

  function parseSubjects(rawList, isPyqDefault) {
    if (!Array.isArray(rawList)) return;
    rawList.forEach((rawSubj) => {
      if (!rawSubj || !rawSubj.n) return;
      const si = bank.subjects.length;
      const isPyqVault = !!(rawSubj.isPyqVault || isPyqDefault);
      const subj = {
        index: si,
        name: String(rawSubj.n || ""),
        nameEn: String(rawSubj.en || ""),
        title: String(rawSubj.title || rawSubj.n || ""),
        isPyq: !!rawSubj.isPyq || isPyqVault,
        isPyqVault,
        isComp: !!rawSubj.isComp || /कंप्यूटर|computer|ms word|ms excel|powerpoint|साइबर|इंटरनेट|ई-मेल/i.test(rawSubj.n || ""),
        exams: Array.isArray(rawSubj.exams) ? rawSubj.exams : [],
        chapters: [],
        questionCount: 0,
      };
      const subjQs = [];
      const chapQsList = [];

      const groups = Array.isArray(rawSubj.G) ? rawSubj.G : [];
      groups.forEach((g) => {
        const ci = subj.chapters.length;
        const chapter = {
          index: ci,
          subjectIndex: si,
          name: String(g.n || "अध्याय " + (ci + 1)),
          nameEn: String(g.en || ""),
          tag: String(g.tag || ""),
          topics: [],
          questionCount: 0,
        };
        const chapQs = [];
        const ks = Array.isArray(g.k) ? g.k : [];

        const pushQ = (rq, topicName, secLabel, qIds) => {
          if (!rq || !rq.p || !Array.isArray(rq.o) || rq.o.length < 2) return;
          const opts = rq.o.map((x) => String(x));
          const ansText = opts[0];
          const id = computeQid(rq.p, ansText);
          const qObj = {
            id,
            prompt: String(rq.p),
            options: opts,
            correctOpt: ansText,
            explanation: String(rq.e || ""),
            detail: String(rq.d || ""),
            extra: String(rq.x || ""),
            topicTag: String(rq.t || ""),
            lvl: String(rq.lvl || ""),
            cu: String(rq.cu || ""),
            isPyq: !!(rq.pyq || isPyqVault || subj.isPyq),
            subjectIndex: si,
            chapterIndex: ci,
            subjectName: subj.name,
            chapterName: chapter.name,
            topicName: topicName || "",
            sectionLabel: secLabel || "",
          };
          qObj.year = extractYear(qObj, subj.name);
          if (!bank.byId[id]) bank.byId[id] = qObj;
          subjQs.push(qObj);
          chapQs.push(qObj);
          qIds.push(id);
        };

        ks.forEach((k) => {
          const tName = String(k.n || "पूरा अध्याय");
          const qIds = [];
          if (Array.isArray(k.q)) {
            k.q.forEach((rq) => pushQ(rq, tName, "", qIds));
          }
          if (Array.isArray(k.s)) {
            k.s.forEach((sub) => {
              const sLabel = String(sub.n || "");
              if (Array.isArray(sub.q)) {
                sub.q.forEach((rq) => pushQ(rq, tName, sLabel, qIds));
              }
            });
          }
          if (qIds.length) {
            chapter.topics.push({ name: tName, questionIds: qIds });
          }
        });

        chapter.questionCount = chapQs.length;
        subj.chapters.push(chapter);
        chapQsList.push(chapQs);
        subj.questionCount += chapQs.length;
      });

      bank.subjects.push(subj);
      bank.bySubject.push(subjQs);
      bank.byChapter.push(chapQsList);
      if (isPyqVault) bank.pyqSubjectIndices.push(si);
    });
  }

  function buildLevelsFromChapters(subj, chapterSubset, dividerMap) {
    const out = [];
    let levelNo = 1;
    chapterSubset.forEach((chIdx) => {
      const ch = subj.chapters[chIdx];
      if (!ch) return;
      const qs = (bank.byChapter[subj.index] && bank.byChapter[subj.index][chIdx]) || [];
      if (!qs.length) return;
      const chTitle = cleanName(ch.name);
      const div = (dividerMap && dividerMap[chIdx]) || (subj.isPyqVault ? chTitle : "");
      if (ch.topics.length) {
        let part = 1;
        ch.topics.forEach((topic) => {
          const partQs = topic.questionIds.map((id) => bank.byId[id]).filter(Boolean);
          if (!partQs.length) return;
          const cleanT = cleanName(topic.name);
          const levelTitle = subj.isPyqVault && cleanT
            ? cleanT
            : (ch.topics.length === 1 || !cleanT || cleanT === "पूरा अध्याय" || cleanT.toLowerCase() === chTitle.toLowerCase())
              ? chTitle
              : chTitle + " · " + cleanT;
          out.push({
            id: subj.name + "|" + ch.name + "|" + part,
            levelNumber: levelNo++,
            partNumber: part++,
            chapterIndex: chIdx,
            chapterTitle: levelTitle,
            divider: div,
            questions: partQs,
          });
        });
      } else {
        out.push({
          id: subj.name + "|" + ch.name + "|1",
          levelNumber: levelNo++,
          partNumber: 1,
          chapterIndex: chIdx,
          chapterTitle: chTitle,
          divider: div,
          questions: qs,
        });
      }
    });
    return out;
  }

  function rebuildWorlds() {
    const worlds = [];
    bank.subjects.forEach((subj) => {
      const rawName = subj.name.trim();
      const isPolity = !subj.isPyqVault && rawName.includes("राजव्यवस्था");
      const isScience = !subj.isPyqVault && rawName.includes("विज्ञान") && !/जीव|भौतिक|रसायन/.test(rawName);
      if (isScience && subj.chapters.length >= 6) {
        const buckets = SCIENCE_SPLITS.map(([title]) => ({ title, idxs: [] }));
        subj.chapters.forEach((ch) => {
          const qs = (bank.byChapter[subj.index] && bank.byChapter[subj.index][ch.index]) || [];
          if (!qs.length) return;
          const key = (ch.name + " " + ch.tag).toLowerCase();
          const idx = SCIENCE_SPLITS.findIndex(([, words]) => words.some((w) => key.includes(w)));
          buckets[idx >= 0 ? idx : 0].idxs.push(ch.index);
        });
        buckets.forEach((b) => {
          if (!b.idxs.length) return;
          const levels = buildLevelsFromChapters(subj, b.idxs, {});
          if (levels.length) {
            worlds.push({
              id: subj.index + ":" + b.title,
              title: b.title,
              subjectIndex: subj.index,
              levels,
              totalQuestions: levels.reduce((s, l) => s + l.questions.length, 0),
              isPyqVault: subj.isPyqVault,
            });
          }
        });
      } else {
        const divMap = {};
        const order = isPolity && subj.chapters.length === 18
          ? POLITY_PARTS.flatMap(([lbl, idxs]) => {
              idxs.forEach((i) => { divMap[i] = lbl; });
              return idxs;
            })
          : subj.chapters.map((_, i) => i);
        const levels = buildLevelsFromChapters(subj, order, divMap);
        if (levels.length) {
          worlds.push({
            id: String(subj.index),
            title: cleanName(rawName),
            subjectIndex: subj.index,
            levels,
            totalQuestions: levels.reduce((s, l) => s + l.questions.length, 0),
            isPyqVault: subj.isPyqVault,
          });
        }
      }
    });
    bank.worlds = worlds;
  }

  function readExamDateStr() {
    try {
      return String(localStorage.getItem(KEYS.exam) || "").replace(/^"|"$/g, "").trim();
    } catch (_) { return ""; }
  }

  function normalizePrefs(raw) {
    const p = Object.assign({ lang: "bi", dailyTarget: 50, quizCount: 25, autoAdvance: false }, raw || {});
    const cand = p.lang || p.optStyle || "bi";
    p.lang = (cand === "hi" || cand === "en" || cand === "bi") ? cand : "bi";
    p.optStyle = p.lang;
    return p;
  }

  function dailyCountForKey(isoKey) {
    if (!store.daily || !isoKey) return 0;
    const parts = isoKey.split("-");
    const unpadded = parts.length === 3 ? (parts[0] + "-" + Number(parts[1]) + "-" + Number(parts[2])) : isoKey;
    const v1 = Number(store.daily[isoKey] || 0);
    const v2 = Number(store.daily[unpadded] || 0);
    const vLegacy = (store.daily.d === isoKey || store.daily.d === unpadded) ? Number(store.daily.c || 0) : 0;
    return Math.max(v1, v2, vLegacy);
  }

  // --- Progress Store ---
  const store = {
    att: readJson(KEYS.att, {}),
    mem: readJson(KEYS.mem, {}),
    srs: readJson(KEYS.srs, {}),
    bm: readJson(KEYS.bm, {}),
    read: readJson(KEYS.read, {}),
    know: readJson(KEYS.know, {}),
    daily: readJson(KEYS.daily, {}),
    lastRead: readJson(KEYS.lastRead, null),
    stars: readJson(KEYS.stars, {}),
    exam: readExamDateStr(),
    wrongReasons: readJson(KEYS.wrongReasons, {}),
    aiExp: readJson(KEYS.aiExp, {}),
    diag: readJson(KEYS.diag, []),
    prefs: normalizePrefs(readJson(KEYS.prefs, {})),
    theme: localStorage.getItem(KEYS.theme) || "light",
    accent: localStorage.getItem(KEYS.accent) || "default",
    zoom: Math.min(1.55, Math.max(0.85, parseFloat(localStorage.getItem(KEYS.zoom) || "1.0") || 1.0)),
    unfinished: readJson(KEYS.unfinished, null),
  };
  if (!Array.isArray(store.diag)) store.diag = [];

  function savePref() {
    store.prefs.optStyle = store.prefs.lang;
    writeJson(KEYS.prefs, store.prefs);
  }

  function applyTheme() {
    document.documentElement.setAttribute("data-theme", store.theme);
    if (store.accent && store.accent !== "default") {
      document.documentElement.setAttribute("data-accent", store.accent);
    } else {
      document.documentElement.removeAttribute("data-accent");
    }
    document.documentElement.style.setProperty("--zoom", String(store.zoom));
    const tObj = THEMES.find((t) => t.key === store.theme);
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta && tObj) meta.setAttribute("content", tObj.bg);
  }

  const STATUS_FILTERS = [
    ["all", "All"],
    ["fresh", "Fresh"],
    ["wrong", "Wrong"],
    ["new", "New"],
    ["saved", "Saved"],
    ["known", "Mastered"],
  ];

  const NEW_CORE_RE = /\b(2025|2026|2027)\b/;
  const NEW_PYQ_RE = /\b(2026|2027)\b/;

  function statusFilterLabel(k) {
    const f = STATUS_FILTERS.find(([key]) => key === k);
    return f ? f[1] : "All";
  }

  function renderStatusFilterChipsHtml(activeKey, onClickFnName) {
    return '<div class="chips">' +
      STATUS_FILTERS.map(([k, lbl]) =>
        '<button class="chip ' + (activeKey === k ? "active" : "") + '" onclick="' + onClickFnName + '(\'' + k + '\')">' + lbl + '</button>'
      ).join("") +
    '</div>';
  }

  function qStatus(qid) {
    const m = store.mem[qid];
    const a = store.att[qid];
    const box = m ? (m.box != null ? m.box : (m.b || 0)) : 0;
    const wrong = m ? (m.wrong != null ? m.wrong : (m.w || 0)) : 0;
    const lastOk = a ? (a.lastOk != null ? a.lastOk : a.l) : null;
    if ((m && wrong > 0 && box < 3) || (a && a.w > 0 && lastOk === 0 && !(m && box >= 3))) {
      return "wrong";
    }
    if (store.know[qid] || (a && a.c > 0 && lastOk === 1)) return "known";
    if (a || m) return "seen";
    return "fresh";
  }

  function isQuestionNewWeb(q, subj, chName) {
    if (!q) return false;
    const sName = (subj && subj.name) || q.subjectName || "";
    const cName = chName || q.chapterName || "";
    const isVault = !!(subj ? subj.isPyqVault : false);
    const yr = String(q.year || "");
    if (isVault) {
      if (yr === "2026" || yr === "2027") return true;
      return NEW_PYQ_RE.test(q.cu || "") || NEW_PYQ_RE.test(q.detail || "") || NEW_PYQ_RE.test(cName);
    }
    if (yr === "2025" || yr === "2026" || yr === "2027") return true;
    return NEW_CORE_RE.test(q.cu || "") ||
      NEW_CORE_RE.test(q.detail || "") ||
      NEW_CORE_RE.test(q.topicTag || "") ||
      NEW_CORE_RE.test(sName) ||
      NEW_CORE_RE.test(cName);
  }

  function isAttemptedWeb(qid) {
    const a = store.att[qid];
    return !!(a && Math.max(a.a || 0, (a.c || 0) + (a.w || 0)) > 0);
  }

  function qMatchesStatusWeb(q, status, subj, chName) {
    if (!status || status === "all") return true;
    if (status === "fresh") return !isAttemptedWeb(q.id);
    if (status === "wrong") return qStatus(q.id) === "wrong";
    if (status === "new") return isQuestionNewWeb(q, subj, chName);
    if (status === "saved") return !!store.bm[q.id];
    if (status === "known") return qStatus(q.id) === "known";
    return true;
  }

  function derivedStars(level) {
    const saved = store.stars[level.id] || 0;
    if (saved >= 3 || !level.questions.length) return saved;
    let touched = 0;
    let ok = 0;
    level.questions.forEach((q) => {
      const att = store.att[q.id];
      const mem = store.mem[q.id];
      if (store.know[q.id]) { touched++; ok++; }
      else if (att && Math.max(att.a || 0, (att.c || 0) + (att.w || 0)) > 0) {
        touched++;
        const lastOk = att.lastOk != null ? att.lastOk : att.l;
        if (lastOk === 1 || (att.c > 0 && att.c >= att.w)) ok++;
      } else if (mem) {
        touched++;
        const box = mem.box != null ? mem.box : (mem.b || 0);
        if (box >= 1) ok++;
      }
    });
    if (touched / level.questions.length < 0.5) return saved;
    const pct = (ok * 100) / level.questions.length;
    const drv = pct >= 90 ? 3 : pct >= 70 ? 2 : pct >= 50 ? 1 : 0;
    return Math.max(saved, drv);
  }

  function recordAnswer(q, isCorrect, timeMs) {
    const now = Date.now();
    const prev = store.att[q.id] || {};
    const nextC = (prev.c || 0) + (isCorrect ? 1 : 0);
    const nextW = (prev.w || 0) + (isCorrect ? 0 : 1);
    const nextA = Math.max((prev.a || 0) + 1, nextC + nextW);
    const lastVal = isCorrect ? 1 : 0;
    prev.a = nextA;
    prev.c = nextC;
    prev.w = nextW;
    prev.lastOk = lastVal;
    prev.l = lastVal;
    prev.ts = now;
    prev.t = now;
    if (timeMs && timeMs > 0) prev.ms = Math.min(300000, Math.round(timeMs));
    if (!prev.ch && q && q.subjectIndex != null && q.chapterIndex != null) {
      prev.ch = q.subjectIndex + ":" + q.chapterIndex;
    }
    store.att[q.id] = prev;
    writeJson(KEYS.att, store.att);

    const mem = store.mem[q.id] || {};
    const curBox = mem.box != null ? mem.box : (mem.b || 0);
    const curWrong = mem.wrong != null ? mem.wrong : (mem.w || 0);
    if (isCorrect) {
      const nb = Math.min(5, curBox + 1);
      mem.box = nb;
      mem.b = nb;
      mem.c = (mem.c || 0) + 1;
      mem.wrong = curWrong;
      mem.w = curWrong;
      if (nb >= 3) {
        store.know[q.id] = now;
        writeJson(KEYS.know, store.know);
      }
      const days = [1, 2, 4, 7, 15, 30][nb] || 1;
      const due = now + days * 86400000;
      mem.due = due;
      mem.t = now;
      store.srs[q.id] = { b: Math.min(4, nb), t: now, n: due, d: due };
      writeJson(KEYS.srs, store.srs);
    } else {
      const nw = curWrong + 1;
      const due = now + 4 * 3600000;
      mem.box = 0;
      mem.b = 0;
      mem.wrong = nw;
      mem.w = nw;
      mem.due = due;
      mem.t = now;
      delete store.know[q.id];
      writeJson(KEYS.know, store.know);
      store.srs[q.id] = { b: 0, t: now, n: due, d: due };
      writeJson(KEYS.srs, store.srs);
    }
    store.mem[q.id] = mem;
    writeJson(KEYS.mem, store.mem);

    const tk = todayKey(0);
    const nextDaily = dailyCountForKey(tk) + 1;
    store.daily[tk] = nextDaily;
    store.daily.d = tk;
    store.daily.c = nextDaily;
    writeJson(KEYS.daily, store.daily);
    updateStreakPill();
  }

  function toggleBookmark(qid) {
    if (store.bm[qid]) delete store.bm[qid];
    else store.bm[qid] = Date.now();
    writeJson(KEYS.bm, store.bm);
    toast(store.bm[qid] ? "Saved ★" : "Removed from Saved");
  }

  function setWrongReason(qid, reason) {
    if (!reason) delete store.wrongReasons[qid];
    else store.wrongReasons[qid] = reason;
    writeJson(KEYS.wrongReasons, store.wrongReasons);
  }

  function computeStats() {
    const todayDone = dailyCountForKey(todayKey(0));
    let streak = 0;
    for (let i = 0; i < 365; i++) {
      const cnt = dailyCountForKey(todayKey(-i));
      if (cnt > 0) streak++;
      else if (i > 0) break;
    }
    let totalAtt = 0;
    let totalOk = 0;
    Object.keys(store.att).forEach((id) => {
      const a = store.att[id];
      if (!a) return;
      totalAtt += Math.max(a.a || 0, (a.c || 0) + (a.w || 0));
      totalOk += a.c || 0;
    });
    const accuracy = totalAtt > 0 ? Math.round((totalOk * 100) / totalAtt) : 0;

    const now = Date.now();
    const mistakes = [];
    const saved = [];
    const due = [];
    const allIds = Object.keys(bank.byId);
    allIds.forEach((id) => {
      const q = bank.byId[id];
      const m = store.mem[id];
      const box = m ? (m.box != null ? m.box : (m.b || 0)) : 0;
      const wrong = m ? (m.wrong != null ? m.wrong : (m.w || 0)) : 0;
      if (m && wrong > 0 && box < 3 && !store.know[id]) mistakes.push(q);
      if (store.bm[id]) saved.push(q);
      if (m && m.due && m.due <= now && !store.know[id]) due.push(q);
    });
    return { todayDone, streak, accuracy, totalAtt, totalOk, mistakes, saved, due };
  }

  function updateStreakPill() {
    const st = computeStats();
    const pill = document.getElementById("streakPill");
    if (!pill) return;
    if (st.streak > 0) {
      pill.textContent = "🔥 " + st.streak + "d";
      pill.classList.remove("hidden");
    } else {
      pill.classList.add("hidden");
    }
  }

  // --- Bilingual Helpers ---
  function getEn(q) {
    return EN_DICT[q.id] || null;
  }

  function renderPromptHtml(q) {
    const lang = store.prefs.lang || "bi";
    const en = getEn(q);
    if (lang === "en" && en && en.p) return esc(en.p);
    let out = esc(q.prompt);
    if (lang === "bi" && en && en.p) {
      out += '<div class="q-en">' + esc(en.p) + "</div>";
    }
    return out;
  }

  function renderExpHtml(q) {
    const lang = store.prefs.lang || "bi";
    const en = getEn(q);
    const hiExp = [q.explanation, q.detail, q.extra].filter(Boolean).join("\n");
    if (lang === "en" && en && en.e) return esc(en.e);
    let out = esc(hiExp || "Explanation not available for this question.");
    if (lang === "bi" && en && en.e) {
      out += "\n\n" + esc(en.e);
    }
    return out;
  }

  // --- App State & Router ---
  const state = {
    tab: "home",
    route: "home",
    stack: [],
    selectedWorldId: null,
    mapStatus: "all",
    mapMode: "levels",
    mapQuery: "",
    readerSubjectIdx: -1,
    readerChapterIdx: -1,
    readerLevelTitle: "",
    readerLevelQuestions: null,
    readerStatus: "all",
    readerShown: {},
    pyqExam: "ALL",
    pyqYear: "ALL",
    pyqStatus: "all",
    pyqSubjectIdx: null,
    pyqChapterIdx: null,
    pyqReader: null,
    expandedMapGroups: null,
    expandedPyqGroups: null,
    revTab: "mistakes",
    revReason: "all",
    revSearch: "",
    revLimit: 25,
    testTab: "subject",
    jaanchCount: 25,
    jaanchNeg: true,
    jaanchStatus: "all",
    mockConfig: { count: 50, neg: 1 / 3, minutes: 45, subjects: [] },
    quiz: null,
    quizResult: null,
    quizShowReview: false,
    flash: null,
    mock: null,
    mockTimerId: null,
    mockReport: null,
    mockReportShowReview: false,
    mockReportFilter: "all",
    ttsActiveId: null,
    autoRead: false,
    searchQuery: "",
    autoAdvTimer: null,
  };

  function hasDevanagari(txt) {
    return /[\u0900-\u097F]/.test(String(txt || ""));
  }

  function stopSpeechWeb(skipRender) {
    try {
      if (typeof window !== "undefined" && window.speechSynthesis) {
        window.speechSynthesis.cancel();
      }
    } catch (_) {}
    if (state.ttsActiveId) {
      state.ttsActiveId = null;
      if (!skipRender) render();
    }
  }

  function speakTextWeb(id, txt) {
    const clean = String(txt || "").replace(/\s+/g, " ").trim();
    if (!clean) return;
    if (typeof window === "undefined" || !window.speechSynthesis || typeof window.SpeechSynthesisUtterance !== "function") {
      toast("Speech not supported in this browser");
      return;
    }
    if (state.ttsActiveId === id && window.speechSynthesis.speaking) {
      stopSpeechWeb(false);
      return;
    }
    try {
      window.speechSynthesis.cancel();
      const u = new window.SpeechSynthesisUtterance(clean);
      u.lang = hasDevanagari(clean) ? "hi-IN" : "en-IN";
      u.rate = 0.96;
      u.onend = () => {
        if (state.ttsActiveId === id) { state.ttsActiveId = null; render(); }
      };
      u.onerror = () => {
        if (state.ttsActiveId === id) { state.ttsActiveId = null; render(); }
      };
      state.ttsActiveId = id;
      window.speechSynthesis.speak(u);
      render();
    } catch (_) {
      state.ttsActiveId = null;
    }
  }

  function speechBtnHtml(id, text, smallLabel) {
    const active = state.ttsActiveId === id;
    const encoded = esc(String(text || "").slice(0, 600));
    return '<button class="chip ' + (active ? "active" : "") + '" onclick="event.stopPropagation();MS.speakText(\'' + esc(id) + '\', this.dataset.say)" data-say="' + encoded + '" aria-label="Read aloud">' +
      (active ? "⏹ Stop" : (smallLabel || "🔊 Listen")) + '</button>';
  }

  function getSyncedAiExplainWeb(qid) {
    const slot = store.aiExp && store.aiExp[qid];
    if (!slot || typeof slot !== "object") return null;
    const pick = slot.simple || slot.deep;
    if (pick && pick.data && typeof pick.data === "object") return pick.data;
    if (slot.memoryTrick || slot.examTrap || slot.oneLiner) return slot;
    return null;
  }

  function renderMnemonicBannerHtml(qid) {
    const d = getSyncedAiExplainWeb(qid);
    if (!d) return "";
    const trick = String(d.memoryTrick || "").trim();
    const trap = String(d.examTrap || "").trim();
    if (!trick && !trap) return "";
    return '<div class="exp-box" style="margin-top:8px;border-left-color:var(--gold)">' +
      (trick ? '<div><strong>✨ Memory Trick:</strong> ' + esc(trick) + '</div>' : '') +
      (trap ? '<div style="margin-top:4px"><strong>⚠ Exam Trap:</strong> ' + esc(trap) + '</div>' : '') +
    '</div>';
  }

  const PYQ_STOPWORDS = new Set([
    "and","the","for","with","from","into","age","era","part","unit","chapter",
    "india","indian","world","ancient","medieval","modern","basic","basics","types",
    "history","polity","geography","economy","science","static","general","notes",
    "civilisation","civilization","empire","dynasty","system","movement","act","acts",
    "और","एवं","तथा","का","की","के","में","से","पर","व","एक",
    "युग","काल","परिचय","प्रमुख","इतिहास","भारत","भारतीय","विश्व",
    "प्राचीन","मध्यकालीन","आधुनिक","सभ्यता","धर्म","अध्याय","भाग","मूल","बातें",
  ]);

  function findRelatedPyqsForChapterWeb(subj, ch, chapterQs) {
    const direct = (chapterQs || []).filter((q) => q.isPyq);
    if (direct.length >= 5) return direct;
    const subjName = ((subj && subj.name) || "").toLowerCase();
    const subjEn = ((subj && subj.nameEn) || "").toLowerCase();
    const chName = ((ch && ch.name) || "").toLowerCase();
    const chEn = ((ch && ch.nameEn) || "").toLowerCase();
    const isComp = !!(subj && subj.isComp);
    const pyqSubjs = bank.subjects.filter((ps) => isComp ? (ps.isPyqVault || ps.isComp) : (ps.isPyqVault && !ps.isComp));
    const matchIdxs = pyqSubjs.filter((ps) => {
      const p = (ps.name + " " + ps.nameEn).toLowerCase();
      if (isComp) return ps.isComp || p.includes("computer") || p.includes("कंप्यूटर");
      if (subjName.includes("राजव्यवस्था") || subjEn.includes("polity")) return p.includes("राजव्यवस्था") || p.includes("polity");
      if (subjName.includes("इतिहास") || subjEn.includes("history")) return p.includes("इतिहास") || p.includes("history");
      if (subjName.includes("भूगोल") || subjEn.includes("geography")) return p.includes("भूगोल") || p.includes("geography");
      if (subjName.includes("अर्थ") || subjEn.includes("econom")) return p.includes("अर्थ") || p.includes("econom");
      if (subjName.includes("पर्यावरण") || subjEn.includes("environ")) return p.includes("पर्यावरण") || p.includes("ecology");
      if (subjName.includes("करेंट") || subjEn.includes("current")) return p.includes("करेंट") || p.includes("current");
      if (subjName.includes("स्टैटिक") || subjEn.includes("static")) return p.includes("स्टैटिक") || p.includes("static");
      if (subjName.includes("जीव") || chName.includes("जीव") || chEn.includes("bio")) return p.includes("जीव") || p.includes("biology");
      if (subjName.includes("भौतिक") || chName.includes("भौतिक") || chEn.includes("phys")) return p.includes("भौतिक") || p.includes("physics");
      if (subjName.includes("रसायन") || chName.includes("रसायन") || chEn.includes("chem")) return p.includes("रसायन") || p.includes("chemistry");
      if (subjName.includes("विज्ञान") || subjEn.includes("science")) return p.includes("जीव") || p.includes("भौतिक") || p.includes("रसायन") || p.includes("biology") || p.includes("physics") || p.includes("chemistry");
      return false;
    }).map((ps) => ps.index);

    const pool = matchIdxs.flatMap((si) => bank.bySubject[si] || []);
    const rawKws = Array.from(new Set(
      (chName + " " + chEn).split(/[\s,&/·\-():]+/).map((s) => s.trim()).filter((s) => s.length >= 3 && !PYQ_STOPWORDS.has(s))
    ));
    const asciiRes = rawKws.filter((w) => /^[a-z0-9]+$/.test(w)).map((w) => new RegExp("\\b" + w.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + "\\b"));
    const uniKws = rawKws.filter((w) => !/^[a-z0-9]+$/.test(w));
    const spec = (asciiRes.length || uniKws.length)
      ? pool.filter((q) => {
          const hay = (q.prompt + " " + q.sectionLabel).toLowerCase();
          return uniKws.some((w) => hay.includes(w)) || asciiRes.some((re) => re.test(hay));
        })
      : [];
    return dedupQs(direct.concat(spec));
  }

  function clearTimers() {
    if (state.autoAdvTimer) { clearTimeout(state.autoAdvTimer); state.autoAdvTimer = null; }
  }

  function stopMockTimer() {
    if (state.mockTimerId) { clearInterval(state.mockTimerId); state.mockTimerId = null; }
  }

  function syncNavUi() {
    const isTop = state.route === "home" || state.route === "learn" || state.route === "pyq" || state.route === "revision" || state.route === "test";
    const backBtn = document.getElementById("backBtn");
    if (backBtn) backBtn.classList.toggle("hidden", isTop);

    const titleMap = {
      home: "Mera Safar",
      learn: "Learn",
      map: "Chapter Map",
      reader: "Chapter Reader",
      pyq: "PYQ",
      revision: "Revision",
      flashcards: "Flashcards",
      test: "Test",
      quiz: state.quiz ? state.quiz.title : "Quiz",
      quiz_end: "Quiz Summary",
      mock_exam: "Timed Mock",
      mock_report: "Mock Report",
      analytics: "Analytics",
      study_plan: "Study Plan",
      search: "Search",
      settings: "Backup & Sync",
    };
    const topTitle = document.getElementById("topTitle");
    if (topTitle) topTitle.textContent = titleMap[state.route] || "Mera Safar";

    const topSub = document.getElementById("topSub");
    if (topSub) topSub.classList.toggle("hidden", !isTop);

    const langBtn = document.getElementById("langPillBtn");
    if (langBtn) {
      const lang = store.prefs.lang || "bi";
      langBtn.textContent = lang === "en" ? "EN" : lang === "bi" ? "HI+EN" : "HI";
      langBtn.classList.toggle("active", lang === "bi");
    }

    const themeBtn = document.getElementById("themePillBtn");
    if (themeBtn) {
      const tObj = THEMES.find((t) => t.key === store.theme);
      themeBtn.textContent = (tObj ? tObj.icon : "☀️") + " Theme";
      themeBtn.classList.toggle("active", store.theme !== "light");
    }

    document.querySelectorAll("[data-tab]").forEach((el) => {
      el.classList.toggle("active", el.getAttribute("data-tab") === state.tab && isTop);
    });
    document.querySelectorAll("[data-route]").forEach((el) => {
      el.classList.toggle("active", el.getAttribute("data-route") === state.route);
    });

    const isFocus = state.route === "quiz" || state.route === "mock_exam";
    if (document.body) document.body.classList.toggle("focus-mode", isFocus);
  }

  function isFullscreen() {
    return !!(document.fullscreenElement || document.webkitFullscreenElement);
  }

  function canFullscreen() {
    const el = document.documentElement;
    return !!(el && (el.requestFullscreen || el.webkitRequestFullscreen));
  }

  function toggleFullscreen() {
    try {
      if (isFullscreen()) {
        const ex = document.exitFullscreen || document.webkitExitFullscreen;
        if (ex) Promise.resolve(ex.call(document)).catch(() => {});
      } else {
        const el = document.documentElement;
        const req = el && (el.requestFullscreen || el.webkitRequestFullscreen);
        if (req) Promise.resolve(req.call(el)).catch(() => toast("Fullscreen not allowed in this window"));
        else toast("Fullscreen not supported in this browser");
      }
    } catch (_) {
      toast("Fullscreen not available");
    }
  }

  function exitFullscreenIfActive() {
    try {
      if (isFullscreen()) {
        const ex = document.exitFullscreen || document.webkitExitFullscreen;
        if (ex) Promise.resolve(ex.call(document)).catch(() => {});
      }
    } catch (_) {}
  }

  function fsIconSvg(active) {
    return active
      ? '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 16h3v3h2v-5H5v2zm3-8H5v2h5V5H8v3zm6 11h2v-3h3v-2h-5v5zm2-11V5h-2v5h5V8h-3z"/></svg>'
      : '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 14H5v5h5v-2H7v-3zm-2-4h2V7h3V5H5v5zm12 7h-3v2h5v-5h-2v3zM14 5v2h3v3h2V5h-5z"/></svg>';
  }

  function pushHistState() {
    try {
      if (window.history && window.history.pushState) {
        window.history.pushState({ route: state.route, tab: state.tab }, "");
      }
    } catch (_) {}
  }

  function goTab(tab) {
    clearTimers();
    if (state.route === "mock_exam") stopMockTimer();
    exitFullscreenIfActive();
    state.tab = tab;
    state.route = tab;
    state.stack = [];
    if (tab === "pyq") ensurePyqLoaded();
    pushHistState();
    render();
    window.scrollTo(0, 0);
  }

  function goRoute(route) {
    clearTimers();
    if (state.route !== route) {
      state.stack.push({ route: state.route, tab: state.tab });
      state.route = route;
      pushHistState();
    }
    if (route === "pyq") ensurePyqLoaded();
    render();
    window.scrollTo(0, 0);
  }

  function goBack(fromPopState) {
    clearTimers();
    if (state.route === "mock_exam" && !fromPopState) {
      confirmExitMock();
      return;
    }
    if (state.route === "mock_exam") stopMockTimer();
    if (state.route === "quiz" || state.route === "mock_exam") exitFullscreenIfActive();
    if (state.route === "pyq" && state.pyqReader) {
      state.pyqReader = null;
      render();
      return;
    }
    if (state.route === "pyq" && state.pyqChapterIdx !== null) {
      state.pyqChapterIdx = null;
      render();
      return;
    }
    if (state.route === "pyq" && state.pyqSubjectIdx !== null) {
      state.pyqSubjectIdx = null;
      render();
      return;
    }
    if (state.stack.length) {
      const prev = state.stack.pop();
      state.route = prev.route;
      state.tab = prev.tab;
    } else if (state.route !== "home") {
      state.tab = "home";
      state.route = "home";
    }
    render();
    window.scrollTo(0, 0);
  }

  function confirmExitMock() {
    const mk = state.mock;
    if (!mk) { goBack(true); return; }
    const ans = mk.items.filter((i) => i.chosenIdx != null).length;
    openDialog(
      '<strong>Leave active mock?</strong>' +
      '<div class="muted" style="margin:8px 0 16px">Answered: ' + ans + ' / ' + mk.items.length + '. Submit now to save your report, or leave without saving.</div>' +
      '<div class="row" style="margin-bottom:8px"><button class="btn primary grow" onclick="MS.closeDialog();MS.submitMock()">Submit &amp; Save</button></div>' +
      '<div class="row"><button class="btn grow" onclick="MS.closeDialog()">Keep Going</button>' +
      '<button class="btn danger grow" onclick="MS.closeDialog();MS.leaveMock()">Leave</button></div>'
    );
  }

  // --- Lazy PYQ Loader (Script chunks work on both file:// and https://; fetch JSON fallback) ---
  function loadScriptOnce(src) {
    return new Promise((resolve, reject) => {
      const old = document.querySelector('script[data-pyq-src="' + src + '"]');
      if (old) old.remove();
      const s = document.createElement("script");
      s.src = src;
      s.async = true;
      s.setAttribute("data-pyq-src", src);
      const timer = setTimeout(() => {
        s.onload = null;
        s.onerror = null;
        reject(new Error("Timed out loading " + src));
      }, 30000);
      s.onload = () => { clearTimeout(timer); resolve(); };
      s.onerror = () => { clearTimeout(timer); reject(new Error("Failed to load " + src)); };
      document.body.appendChild(s);
    });
  }

  function finishPyqLoad(data) {
    parseSubjects(data, true);
    rebuildWorlds();
    bank.pyqLoaded = true;
    bank.pyqLoading = false;
    bank.pyqProgress = "";
    bank.pyqError = null;
    if (state.route === "pyq" || state.route === "search" || state.route === "home") render();
  }

  function ensurePyqLoaded() {
    if (bank.pyqLoaded || bank.pyqLoading) return;
    if (Array.isArray(window.PYQ_PART_1) && Array.isArray(window.PYQ_PART_2)) {
      const combined = [].concat(window.PYQ_PART_1, window.PYQ_PART_2);
      if (combined.length) {
        finishPyqLoad(combined);
        return;
      }
    }
    bank.pyqLoading = true;
    bank.pyqError = null;
    bank.pyqProgress = "Loading part 1/2…";
    if (state.route === "pyq") render();

    const p1 = Array.isArray(window.PYQ_PART_1) ? Promise.resolve() : loadScriptOnce("pyq_part1.js");
    p1.then(() => {
      bank.pyqProgress = "Loading part 2/2…";
      if (state.route === "pyq") render();
      return Array.isArray(window.PYQ_PART_2) ? Promise.resolve() : loadScriptOnce("pyq_part2.js");
    })
      .then(() => {
        const combined = [].concat(window.PYQ_PART_1 || [], window.PYQ_PART_2 || []);
        if (!combined.length) throw new Error("Empty PYQ chunk data");
        finishPyqLoad(combined);
      })
      .catch(() => {
        bank.pyqProgress = "Switching to JSON bank…";
        if (state.route === "pyq") render();
        fetch("./rrb_pyq_bank.json")
          .then((res) => {
            if (!res.ok) throw new Error("HTTP " + res.status);
            return res.json();
          })
          .then((data) => {
            if (!Array.isArray(data) || !data.length) throw new Error("Empty PYQ JSON");
            finishPyqLoad(data);
          })
          .catch((err) => {
            bank.pyqLoading = false;
            bank.pyqProgress = "";
            const msg = err && err.message ? err.message : "Failed to load PYQ bank";
            bank.pyqError = location.protocol === "file:"
              ? "PYQ chunk files missing next to index.html (pyq_part1.js / pyq_part2.js). Detail: " + msg
              : msg;
            if (state.route === "pyq") render();
          });
      });
  }

  // --- Quiz Engine ---
  function startQuiz(title, questions, opts) {
    stopSpeechWeb(true);
    const o = opts || {};
    const seen = new Set();
    let pool = [];
    questions.forEach((q) => {
      if (q && !seen.has(q.id)) { seen.add(q.id); pool.push(q); }
    });
    if (!pool.length) { toast("No questions match this filter"); return; }
    if (o.shuffle !== false) pool = shuffle(pool);
    const limit = o.limit != null ? o.limit : (store.prefs.quizCount || 0);
    if (limit > 0 && pool.length > limit) pool = pool.slice(0, limit);

    const items = pool.map((q) => {
      const shuffledOpts = shuffle(q.options);
      return {
        q,
        options: shuffledOpts,
        correctIdx: shuffledOpts.indexOf(q.correctOpt),
        chosenIdx: null,
        answered: false,
      };
    });
    state.quiz = {
      title,
      levelId: o.levelId || null,
      worldId: o.worldId || null,
      items,
      index: 0,
      startedAt: Date.now(),
      qStartedAt: Date.now(),
      replaySource: pool,
    };
    state.quizResult = null;
    state.quizShowReview = false;
    store.unfinished = {
      title,
      levelId: o.levelId || null,
      ids: pool.map((q) => q.id),
      index: 0,
    };
    writeJson(KEYS.unfinished, store.unfinished);
    goRoute("quiz");
    if (state.autoRead && items[0]) speakTextWeb("quiz_q_" + items[0].q.id, items[0].q.prompt);
  }

  function resumeUnfinishedQuiz() {
    const u = store.unfinished;
    if (!u || !Array.isArray(u.ids) || !u.ids.length) { goTab("learn"); return; }
    const qs = u.ids.map((id) => bank.byId[id]).filter(Boolean);
    if (!qs.length) {
      store.unfinished = null;
      writeJson(KEYS.unfinished, null);
      goTab("learn");
      return;
    }
    startQuiz(u.title || "Resume Quiz", qs, { levelId: u.levelId, shuffle: false, limit: 0 });
  }

  function selectQuizOption(optIdx) {
    const qz = state.quiz;
    if (!qz) return;
    const item = qz.items[qz.index];
    if (!item || item.answered) return;
    item.chosenIdx = optIdx;
    item.answered = true;
    const isOk = optIdx === item.correctIdx;
    const dwellMs = qz.qStartedAt ? Math.max(0, Date.now() - qz.qStartedAt) : 0;
    recordAnswer(item.q, isOk, dwellMs);
    if (store.unfinished) {
      store.unfinished.index = Math.min(qz.items.length - 1, qz.index + 1);
      writeJson(KEYS.unfinished, store.unfinished);
    }
    render();
    if (state.autoRead) {
      const expTxt = [item.q.correctOpt, item.q.explanation, item.q.detail].filter(Boolean).join(". ");
      speakTextWeb("quiz_exp_" + item.q.id, expTxt);
    }
    if (isOk && store.prefs.autoAdvance) {
      clearTimers();
      state.autoAdvTimer = setTimeout(() => {
        if (state.route === "quiz" && state.quiz === qz) nextQuizItem();
      }, 900);
    }
  }

  function finishQuiz() {
    clearTimers();
    stopSpeechWeb(true);
    const qz = state.quiz;
    if (!qz) return;
    const total = qz.items.length;
    const correct = qz.items.filter((it) => it.answered && it.chosenIdx === it.correctIdx).length;
    const wrongItems = qz.items.filter((it) => it.answered && it.chosenIdx !== it.correctIdx);
    const pct = total ? Math.round((correct * 100) / total) : 0;
    const stars = pct >= 90 ? 3 : pct >= 70 ? 2 : pct >= 50 ? 1 : 0;
    if (qz.levelId && stars > (store.stars[qz.levelId] || 0)) {
      store.stars[qz.levelId] = stars;
      writeJson(KEYS.stars, store.stars);
    }
    store.unfinished = null;
    writeJson(KEYS.unfinished, null);
    state.quizResult = {
      title: qz.title,
      total,
      correct,
      wrongCount: wrongItems.length,
      skipped: qz.items.filter((it) => !it.answered).length,
      pct,
      stars,
      elapsedSec: Math.max(1, Math.round((Date.now() - qz.startedAt) / 1000)),
      wrongQuestions: wrongItems.map((it) => it.q),
      items: qz.items,
      replaySource: qz.replaySource,
      levelId: qz.levelId,
      worldId: qz.worldId || null,
    };
    state.route = "quiz_end";
    render();
    window.scrollTo(0, 0);
    if (typeof window.__atelierCloudFlush === "function") window.__atelierCloudFlush();
  }

  function nextQuizItem() {
    clearTimers();
    stopSpeechWeb(true);
    const qz = state.quiz;
    if (!qz) return;
    if (qz.index + 1 >= qz.items.length) finishQuiz();
    else {
      qz.index++;
      qz.qStartedAt = Date.now();
      render();
      window.scrollTo(0, 0);
      if (state.autoRead && qz.items[qz.index]) {
        speakTextWeb("quiz_q_" + qz.items[qz.index].q.id, qz.items[qz.index].q.prompt);
      }
    }
  }

  function prevQuizItem() {
    clearTimers();
    stopSpeechWeb(true);
    const qz = state.quiz;
    if (!qz || qz.index <= 0) return;
    qz.index--;
    qz.qStartedAt = Date.now();
    render();
    window.scrollTo(0, 0);
  }

  // --- Mock Exam Engine ---
  function startMockExam(title, pool, cfg) {
    stopSpeechWeb(true);
    const uniq = [];
    const seen = new Set();
    pool.forEach((q) => { if (q && !seen.has(q.id)) { seen.add(q.id); uniq.push(q); } });
    if (!uniq.length) { toast("Not enough questions for mock"); return; }
    const count = Math.min(cfg.count || uniq.length, uniq.length);
    const chosen = shuffle(uniq).slice(0, count);
    const items = chosen.map((q) => {
      const opts = shuffle(q.options);
      return {
        q,
        options: opts,
        correctIdx: opts.indexOf(q.correctOpt),
        chosenIdx: null,
        marked: false,
        visited: false,
        timeMs: 0,
      };
    });
    items[0].visited = true;
    const totalSec = Math.max(60, Math.round((cfg.minutes || 45) * 60));
    state.mock = {
      title,
      neg: cfg.neg != null ? cfg.neg : (1 / 3),
      totalSec,
      remainSec: totalSec,
      items,
      index: 0,
      palFilter: "all",
      palSubj: -1,
      startedAt: Date.now(),
      qStartedAt: Date.now(),
    };
    stopMockTimer();
    state.mockTimerId = setInterval(() => {
      if (!state.mock || state.route !== "mock_exam") return;
      state.mock.remainSec--;
      const timerEl = document.getElementById("mockTimer");
      if (timerEl) {
        const m = Math.floor(Math.max(0, state.mock.remainSec) / 60);
        const s = String(Math.max(0, state.mock.remainSec) % 60).padStart(2, "0");
        timerEl.textContent = "⏱ " + m + ":" + s;
        timerEl.classList.toggle("urgent", state.mock.remainSec <= 300);
      }
      if (state.mock.remainSec <= 0) submitMockExam();
    }, 1000);
    goRoute("mock_exam");
  }

  function accumulateMockDwell() {
    const mk = state.mock;
    if (!mk || !mk.items[mk.index]) return;
    const now = Date.now();
    const delta = Math.max(0, Math.min(300000, now - (mk.qStartedAt || now)));
    mk.items[mk.index].timeMs = (mk.items[mk.index].timeMs || 0) + delta;
    mk.qStartedAt = now;
  }

  function computeCutoffPredictionWeb(netScore, total) {
    const maxMarks = Math.max(1, total);
    const pctOfMax = Math.max(0, Math.min(100, (netScore * 100) / maxMarks));
    const cats = [
      { key: "UR", pct: 72 },
      { key: "OBC", pct: 68 },
      { key: "EWS", pct: 66 },
      { key: "SC", pct: 60 },
      { key: "ST", pct: 55 },
    ].map((c) => {
      const target = Number(((maxMarks * c.pct) / 100).toFixed(1));
      const diff = Number((netScore - target).toFixed(1));
      return { key: c.key, target, diff, cleared: diff >= 0 };
    });
    const ur = cats[0];
    const sc = cats[3];
    const verdict = ur.cleared
      ? "Clears UR Qualifying Cutoff"
      : (sc.cleared ? "In OBC / EWS / SC Qualifying Band" : "Below Qualifying Cutoff — Fix Weak Chapters");
    const percentile = pctOfMax >= 85
      ? Number((96 + ((pctOfMax - 85) / 15) * 3.5).toFixed(1))
      : pctOfMax >= 72
        ? Number((85 + ((pctOfMax - 72) / 13) * 11).toFixed(1))
        : pctOfMax >= 55
          ? Number((60 + ((pctOfMax - 55) / 17) * 25).toFixed(1))
          : Number(Math.max(5, pctOfMax * 1.05).toFixed(1));
    return { verdict, percentile, cats };
  }

  function submitMockExam() {
    stopMockTimer();
    const mk = state.mock;
    if (!mk) return;
    accumulateMockDwell();
    let correct = 0;
    let wrong = 0;
    let skipped = 0;
    let fastOk = 0;
    let steadyOk = 0;
    let hastyBad = 0;
    let timeSink = 0;
    const bySubj = {};
    const wrongQs = [];

    mk.items.forEach((it) => {
      const sName = cleanName(it.q.subjectName);
      if (!bySubj[sName]) bySubj[sName] = { total: 0, ok: 0, wrong: 0, subjIdx: it.q.subjectIndex };
      bySubj[sName].total++;
      const tMs = it.timeMs || 0;
      if (tMs > 35000) timeSink++;
      if (it.chosenIdx == null) {
        skipped++;
      } else if (it.chosenIdx === it.correctIdx) {
        correct++;
        bySubj[sName].ok++;
        if (tMs > 0 && tMs <= 8000) fastOk++; else steadyOk++;
        recordAnswer(it.q, true, tMs);
      } else {
        wrong++;
        bySubj[sName].wrong++;
        if (tMs > 0 && tMs <= 8000) hastyBad++;
        wrongQs.push(it.q);
        recordAnswer(it.q, false, tMs);
      }
    });

    const elapsedSec = Math.max(1, mk.totalSec - mk.remainSec);
    const netScore = Number((correct - wrong * mk.neg).toFixed(2));
    const attempted = correct + wrong;
    const acc = attempted ? Math.round((correct * 100) / attempted) : 0;
    const cutoff = computeCutoffPredictionWeb(netScore, mk.items.length);
    const report = {
      id: "rep_" + Date.now(),
      ts: Date.now(),
      title: mk.title,
      total: mk.items.length,
      correct,
      wrong,
      skipped,
      neg: mk.neg,
      netScore,
      accuracy: acc,
      elapsedSec,
      avgPaceSec: attempted ? Math.round(elapsedSec / attempted) : 0,
      cutoff,
      speedMatrix: { fastOk, steadyOk, hastyBad, timeSink },
      bySubj,
      wrongIds: wrongQs.map((q) => q.id),
      items: mk.items.map((it) => ({
        qid: it.q.id,
        options: it.options,
        correctIdx: it.correctIdx,
        chosenIdx: it.chosenIdx,
        timeMs: it.timeMs || 0,
      })),
    };
    store.diag.unshift(report);
    if (store.diag.length > 30) store.diag = store.diag.slice(0, 30);
    writeJson(KEYS.diag, store.diag);
    state.mockReport = report;
    state.mockReportShowReview = false;
    state.mockReportFilter = "all";
    state.mock = null;
    state.route = "mock_report";
    render();
    window.scrollTo(0, 0);
    if (typeof window.__atelierCloudFlush === "function") window.__atelierCloudFlush();
  }

  // --- Screens ---
  function renderHome() {
    const st = computeStats();
    const target = store.prefs.dailyTarget || 50;
    const pct = Math.min(100, Math.round((st.todayDone * 100) / Math.max(1, target)));
    const pyqCount = bank.subjects.filter((s) => s.isPyqVault || s.isPyq).reduce((a, b) => a + b.questionCount, 0);
    const coreCount = bank.subjects.filter((s) => !s.isPyqVault).length;
    const revTotal = st.mistakes.length + st.due.length + st.saved.length;

    let contTitle = "Start Learning";
    let contSub = "Open your first subject to begin today's goal";
    let contAction = "MS.goTab('learn')";
    if (store.unfinished && Array.isArray(store.unfinished.ids) && store.unfinished.ids.length) {
      contTitle = store.unfinished.title || "Resume unfinished quiz";
      contSub = "Unfinished Quiz · Q " + ((store.unfinished.index || 0) + 1) + "/" + store.unfinished.ids.length;
      contAction = "MS.resumeQuiz()";
    } else if (store.lastRead && bank.subjects[store.lastRead.si]) {
      const sj = bank.subjects[store.lastRead.si];
      const ch = sj.chapters[store.lastRead.ci];
      if (ch) {
        contTitle = cleanName(ch.name);
        contSub = cleanName(sj.name) + (ch.nameEn ? " · " + ch.nameEn : "");
        contAction = "MS.openReader(" + sj.index + "," + ch.index + ")";
      }
    }

    return (
      '<section class="card clickable" onclick="MS.goRoute(\'analytics\')">' +
        '<div class="row between">' +
          '<div class="col">' +
            '<span class="kicker">Today\'s Goal</span>' +
            '<span class="big-num">' + st.todayDone + ' / ' + target + ' Qs</span>' +
          '</div>' +
          '<span class="badge">' + (st.streak > 0 ? st.streak + 'd streak' : pct + '%') + '</span>' +
        '</div>' +
        '<div class="pbar" style="margin:12px 0 10px"><i style="width:' + pct + '%"></i></div>' +
        '<div class="row between">' +
          '<span class="muted bold">' + (st.todayDone >= target ? "Goal reached!" : Math.max(0, target - st.todayDone) + " Qs left") + '</span>' +
          '<span class="small bold" style="color:var(--accent)">Accuracy: ' + st.accuracy + '% · Analytics ›</span>' +
        '</div>' +
      '</section>' +

      '<section class="card continue clickable" onclick="' + contAction + '">' +
        '<div class="row nowrap" style="gap:14px">' +
          '<div class="play-circle"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 5v14l11-7z"/></svg></div>' +
          '<div class="col grow">' +
            '<span class="kicker accent">Continue</span>' +
            '<strong style="font-size:1.08rem">' + esc(contTitle) + '</strong>' +
            '<span class="muted">' + esc(contSub) + '</span>' +
          '</div>' +
          '<span style="color:var(--accent);font-size:1.3rem;font-weight:900">›</span>' +
        '</div>' +
      '</section>' +

      '<div class="grid-2">' +
        '<button class="home-tile" onclick="MS.goTab(\'learn\')">' +
          '<div class="tile-ico"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M21 5c-1.1-.35-2.3-.5-3.5-.5-1.95 0-4.05.4-5.5 1.5-1.45-1.1-3.55-1.5-5.5-1.5S2.45 4.9 1 6v14.65c0 .25.25.5.5.5.1 0 .15-.05.25-.05C3.1 20.45 5.05 20 6.5 20c1.95 0 4.05.4 5.5 1.5 1.35-.85 3.8-1.5 5.5-1.5 1.65 0 3.35.3 4.75 1.05.1.05.15.05.25.05.25 0 .5-.25.5-.5V6c-.6-.45-1.25-.75-2-1zm0 13.5c-1.1-.35-2.3-.5-3.5-.5-1.7 0-4.15.65-5.5 1.5V8c1.35-.85 3.8-1.5 5.5-1.5 1.2 0 2.4.15 3.5.5v11.5z"/></svg></div>' +
          '<div><div class="tile-title">Learn</div><div class="tile-sub">Chapter-wise</div><div class="tile-meta">' + coreCount + ' Subjects · Read &amp; Practice</div></div>' +
        '</button>' +
        '<button class="home-tile" onclick="MS.goTab(\'pyq\')">' +
          '<div class="tile-ico"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 4v1.38c-.83-.33-1.72-.5-2.61-.5-1.79 0-3.58.68-4.95 2.05l3.33 3.33h1.11v1.11c.86.86 1.98 1.31 3.11 1.36V15H6v3c0 1.1.9 2 2 2h10c1.66 0 3-1.34 3-3V4H9zm-1.11 6.41V8.26H5.61L4.57 7.22a5.07 5.07 0 0 1 1.82-.34c1.34 0 2.59.52 3.54 1.46l1.41 1.41-.2.2a2.7 2.7 0 0 1-1.92.8c-.47 0-.93-.12-1.33-.34zM19 17c0 .55-.45 1-1 1s-1-.45-1-1v-2h-6v-2.59c.57-.23 1.1-.57 1.56-1.03l.2-.2L15.59 14H17v-1.41l-6-5.97V6h8v11z"/></svg></div>' +
          '<div><div class="tile-title">PYQ</div><div class="tile-sub">Previous Year</div><div class="tile-meta">' + (bank.pyqLoaded ? pyqCount + ' Qs Ready' : 'Exam → Year → Subject') + '</div></div>' +
        '</button>' +
        '<button class="home-tile" onclick="MS.goTab(\'revision\')">' +
          '<div class="tile-ico"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M19 18l2 1V3c0-1.1-.9-2-2-2H8.99C7.89 1 7 1.9 7 3h10c1.1 0 2 .9 2 2v13zM15 5H5c-1.1 0-2 .9-2 2v16l7-3 7 3V7c0-1.1-.9-2-2-2z"/></svg></div>' +
          '<div><div class="tile-title">Revision</div><div class="tile-sub">Smart Review</div><div class="tile-meta">' + (revTotal > 0 ? st.mistakes.length + ' wrong · ' + st.due.length + ' due' : 'Mistakes · Saved · Due') + '</div></div>' +
        '</button>' +
        '<button class="home-tile" onclick="MS.goTab(\'test\')">' +
          '<div class="tile-ico"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zM10 17H5v-2h5v2zm0-4H5v-2h5v2zm0-4H5V7h5v2zm4.82 6L12 12.16l1.41-1.41 1.41 1.42L17.99 9l1.42 1.42L14.82 15z"/></svg></div>' +
          '<div><div class="tile-title">Test</div><div class="tile-sub">Subject &amp; Mock</div><div class="tile-meta">Timed Mock (-1/3)</div></div>' +
        '</button>' +
      '</div>' +

      '<div class="grid-2">' +
        '<button class="util-chip" onclick="MS.goRoute(\'analytics\')">' +
          '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 3H4c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zM10 17H5v-2h5v2zm0-4H5v-2h5v2zm0-4H5V7h5v2zm4.82 6L12 12.16l1.41-1.41 1.41 1.42L17.99 9l1.42 1.42L14.82 15z"/></svg>' +
          '<span>Analytics</span>' +
        '</button>' +
        '<button class="util-chip" onclick="MS.goRoute(\'settings\')">' +
          '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M19 12v7H5v-7H3v7c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2v-7h-2zm-6 .67 2.59-2.58L17 11.5l-5 5-5-5 1.41-1.41L11 12.67V3h2v9.67z"/></svg>' +
          '<span>Sync</span>' +
        '</button>' +
      '</div>'
    );
  }

  function renderLearn() {
    const coreWorlds = bank.worlds.filter((w) => !w.isPyqVault);
    const activeStatus = state.mapStatus || "all";
    let html = '<div class="col" style="margin-bottom:10px">' +
      '<strong style="font-size:1.3rem">Learn</strong>' +
      '<span class="muted">Filter &amp; select a subject to carry your filter into levels</span>' +
      '</div>' +
      renderStatusFilterChipsHtml(activeStatus, "MS.setMapStatus") +
      renderQuizCountBar();

    let visibleCount = 0;
    coreWorlds.forEach((w) => {
      const subj = bank.subjects[w.subjectIndex];
      const matchedLevels = w.levels.map((l) => {
        const matched = activeStatus === "all"
          ? l.questions
          : l.questions.filter((q) => qMatchesStatusWeb(q, activeStatus, subj, l.chapterTitle));
        return matched.length ? { lvl: l, matched } : null;
      }).filter(Boolean);
      if (!matchedLevels.length) return;
      visibleCount++;

      const matchedQs = dedupQs(matchedLevels.flatMap((x) => x.matched));
      const allWorldQs = dedupQs(w.levels.flatMap((l) => l.questions));
      const allSolvedCnt = allWorldQs.filter((q) => isAttemptedWeb(q.id)).length;
      const allSolvedPct = allWorldQs.length ? Math.round((allSolvedCnt * 100) / allWorldQs.length) : 0;
      const totalStars = matchedLevels.length * 3;
      const gotStars = matchedLevels.reduce((sum, x) => sum + derivedStars(x.lvl), 0);
      const pct = activeStatus === "all"
        ? (totalStars ? Math.round((gotStars * 100) / totalStars) : 0)
        : allSolvedPct;
      const metaText = activeStatus === "all"
        ? (w.levels.length + ' levels · ' + w.totalQuestions + ' Qs')
        : (matchedLevels.length + ' of ' + w.levels.length + ' levels · ' + matchedQs.length + ' ' + statusFilterLabel(activeStatus) + ' · ' + allSolvedCnt + '/' + allWorldQs.length + ' solved');

      html += '<section class="card tight clickable" onclick="MS.openWorld(\'' + esc(w.id) + '\')">' +
        '<div class="row between nowrap">' +
          '<div class="col grow">' +
            '<strong style="font-size:1.05rem">' + esc(w.title) + '</strong>' +
            '<span class="muted">' + esc(metaText) + '</span>' +
          '</div>' +
          '<span class="stars">' + (activeStatus === "all" ? ('★ ' + gotStars + '/' + totalStars) : (matchedQs.length + ' Q (' + allSolvedPct + '%)')) + '</span>' +
        '</div>' +
        '<div class="pbar sm" style="margin-top:10px"><i style="width:' + pct + '%"></i></div>' +
      '</section>';
    });

    if (!visibleCount) {
      html += '<div class="card" style="text-align:center;padding:28px">' +
        '<strong>No subjects match "' + esc(statusFilterLabel(activeStatus)) + '" filter</strong>' +
        '<div class="muted" style="margin:6px 0 14px">Try another status or reset back to All.</div>' +
        '<button class="btn primary sm" onclick="MS.setMapStatus(\'all\')">Reset to All</button>' +
      '</div>';
    }
    return html;
  }

  // --- Shared Subject Grouping Resolver (mirrors Android SafarSubjectGroups.kt) ---
  const COMP_PRAC_TOKENS = ["अभ्यास", "अतिरिक्त", "प्रैक्टिस", "mcq", "practice", "extra", "सेट a", "सेट b", "विविध"];
  const RANGE = (a, b) => Array.from({ length: b - a + 1 }, (_, i) => a + i);

  function getGroupDefs(subj) {
    if (!subj) return null;
    const name = ((subj.name || "") + " " + (subj.nameEn || "")).toLowerCase();
    const count = (subj.chapters || []).length;
    if (subj.isPyqVault) {
      if (name.includes("इतिहास") || name.includes("history")) return [
        ["pyq_his_anc", "प्राचीन इतिहास", "Ancient History", [0]],
        ["pyq_his_med", "मध्यकालीन इतिहास", "Medieval History", [2]],
        ["pyq_his_mod", "आधुनिक इतिहास", "Modern History", [1]],
        ["pyq_his_wld", "विश्व इतिहास", "World History", [3]],
      ];
      if (name.includes("राजव्यवस्था") || name.includes("polity")) return [
        ["pyq_pol_1", "संविधान निर्माण व अधिकार", "Constitution & Rights", [0, 3]],
        ["pyq_pol_2", "संघ, राज्य व न्यायपालिका", "Union, State & Judiciary", [1, 2]],
        ["pyq_pol_3", "निकाय, संशोधन व अनुसूची", "Bodies, Amendments & Schedules", [4]],
      ];
      if (name.includes("भूगोल") || name.includes("geography")) return [
        ["pyq_geo_in", "भारत का भौतिक भूगोल", "Indian Physical Geography", [0, 3]],
        ["pyq_geo_wd", "विश्व भूगोल, जलवायु व संसाधन", "World, Climate & Resources", [2, 4]],
        ["pyq_geo_en", "पर्यावरण व संरक्षण", "Environment & Conservation", [1]],
      ];
      if (name.includes("अर्थव्यवस्था") || name.includes("econom")) return [
        ["pyq_eco_1", "बैंकिंग, GDP व मुद्रास्फीति", "Banking, GDP & Inflation", [0, 1]],
        ["pyq_eco_2", "योजनाएँ, बजट व कर प्रणाली", "Plans, Budget & Taxation", [2, 3]],
      ];
      if (name.includes("योजना") || name.includes("scheme")) return [
        ["pyq_sch_1", "केंद्रीय योजनाएँ व पहल", "Central Schemes & Initiatives", [0, 1]],
        ["pyq_sch_2", "राज्य सरकार की योजनाएँ", "State Government Schemes", [2]],
      ];
      if (name.includes("भौतिक") || name.includes("physics")) return [
        ["pyq_phy_1", "यांत्रिकी, ध्वनि व ऊष्मा", "Mechanics, Sound & Heat", [0, 3, 4]],
        ["pyq_phy_2", "विद्युत, प्रकाशिकी व आधुनिक भौतिकी", "Electricity, Optics & Modern", [1, 2, 5]],
      ];
      if (name.includes("रसायन") || name.includes("chemistry")) return [
        ["pyq_che_1", "अकार्बनिक व भौतिक रसायन", "Inorganic & Physical", [0, 1]],
        ["pyq_che_2", "कार्बनिक व दैनिक रसायन", "Organic & Everyday Chemistry", [2, 3, 4]],
      ];
      if (name.includes("जीव") || name.includes("biology")) return [
        ["pyq_bio_1", "मानव शरीर, कोशिका व स्वास्थ्य", "Human Body, Cell & Health", [0, 2, 5]],
        ["pyq_bio_2", "वनस्पति, आनुवंशिकी व पारिस्थितिकी", "Botany, Genetics & Ecology", [1, 3, 4]],
      ];
      if (name.includes("कला") || name.includes("संस्कृति") || name.includes("culture")) return [
        ["pyq_art_1", "त्योहार, स्थापत्य व चित्रकला", "Festivals, Architecture & Art", [0]],
        ["pyq_art_2", "नृत्य, संगीत व घराने", "Dance, Music & Gharanas", [1, 2]],
      ];
      if (name.includes("पुस्तक") || name.includes("book")) return [
        ["pyq_bk_1", "पुस्तकें व आत्मकथाएँ", "Books & Autobiographies", [0]],
        ["pyq_bk_2", "व्यक्तित्व व नियुक्तियाँ", "Personalities & Appointments", [1, 2]],
      ];
      if (name.includes("पुरस्कार") || name.includes("award")) return [
        ["pyq_aw_1", "राष्ट्रीय व अंतर्राष्ट्रीय सम्मान", "National & Intl Honours", [0, 1]],
        ["pyq_aw_2", "साहित्य, कला व सिनेमा", "Literature, Art & Cinema", [2]],
      ];
      if (name.includes("खेल") || name.includes("sport")) return [
        ["pyq_sp_1", "ओलंपिक व प्रमुख खेल आयोजन", "Olympics & Major Events", [0, 1]],
        ["pyq_sp_2", "क्रिकेट, फुटबॉल व अन्य खेल", "Cricket, Football & Racket", [2, 3]],
      ];
      if (name.includes("रक्षा") || name.includes("टेक") || name.includes("defence")) return [
        ["pyq_tech_1", "AI, क्वांटम व बायोटेक", "Emerging Tech & Biotech", [0]],
        ["pyq_tech_2", "रक्षा व अंतरिक्ष (ISRO)", "Defence & Space (ISRO)", [1, 2]],
      ];
      if (name.includes("स्टैटिक") || name.includes("दिवस") || name.includes("static")) return [
        ["pyq_st_1", "प्रतीक, संगठन व विविध GK", "Symbols, Orgs & Misc GK", [0, 2]],
        ["pyq_st_2", "राष्ट्रीय व अंतर्राष्ट्रीय दिवस", "Important Days", [1]],
      ];
      if (name.includes("करेंट") || name.includes("रिपोर्ट") || name.includes("current")) return [
        ["pyq_ca_1", "राष्ट्रीय व आर्थिक करेंट", "National & Economic Affairs", [0, 3]],
        ["pyq_ca_2", "अंतर्राष्ट्रीय मामले व रिपोर्ट्स", "International & Reports", [1, 2]],
      ];
      return null;
    }
    if (subj.isComp) return null;
    if (name.includes("इतिहास") && count >= 20) return [
      ["his_anc", "प्राचीन इतिहास", "Ancient History", RANGE(0, 9)],
      ["his_med", "मध्यकालीन इतिहास", "Medieval History", RANGE(10, 15)],
      ["his_mod", "आधुनिक इतिहास", "Modern History", RANGE(16, 24)],
    ];
    if (name.includes("राजव्यवस्था") && count === 18) return [
      ["pol_1", "संविधान निर्माण व प्रस्तावना", "Making & Preamble", [0, 1, 2, 17, 3]],
      ["pol_2", "मूल अधिकार, DPSP व कर्तव्य", "Rights, DPSP & Duties", [4, 5]],
      ["pol_3", "संघ सरकार व न्यायपालिका", "Union Govt & Judiciary", [6, 7, 8, 12]],
      ["pol_4", "राज्य व स्थानीय स्वशासन", "State & Local Govt", [9, 13]],
      ["pol_5", "संघवाद, आपातकाल व संशोधन", "Federalism, Emergency & Amendments", [10, 11]],
      ["pol_6", "निकाय व प्रमुख कानून", "Bodies & Key Laws", [14, 15, 16]],
    ];
    if (name.includes("विज्ञान") && count >= 20) return [
      ["sci_bio", "जीव विज्ञान", "Biology", RANGE(0, 10)],
      ["sci_phy", "भौतिक विज्ञान", "Physics", RANGE(11, 19)],
      ["sci_che", "रसायन विज्ञान", "Chemistry", RANGE(20, 26)],
    ];
    if (name.includes("भूगोल") && count >= 20) return [
      ["geo_world", "विश्व व भौतिक भूगोल", "World & Physical Geography", [0, 1, 2, 3, 4, 5, 16]],
      ["geo_india", "भारत का भौतिक भूगोल", "Indian Physical Geography", [6, 7, 8, 9, 10, 11, 21]],
      ["geo_human", "जलवायु, संसाधन व मानव भूगोल", "Climate, Resources & Human", [12, 13, 14, 15, 17, 18, 19, 20]],
    ];
    if (name.includes("स्टैटिक") && count >= 8) return [
      ["st_art", "कला व संस्कृति", "Art & Culture", [0, 1, 2, 3]],
      ["st_awd", "खेल, पुरस्कार व पुस्तकें", "Sports, Awards & Books", [6, 7, 10]],
      ["st_org", "संगठन, दिवस व जनगणना", "Orgs, Days & Census", [4, 5, 8, 9]],
    ];
    if (name.includes("पर्यावरण") && count >= 5) return [
      ["env_eco", "पारिस्थितिकी व चक्र", "Ecology & Cycles", [0, 1, 2, 3]],
      ["env_con", "सम्मेलन व संरक्षण", "Conventions & Parks", [4, 5]],
    ];
    if (name.includes("अर्थव्यवस्था") && count >= 8) return [
      ["eco_bas", "मूल सिद्धांत व समष्टि अर्थशास्त्र", "Basics & Macroeconomics", [0, 1, 2, 4]],
      ["eco_fis", "बजट, बैंकिंग व मौद्रिक नीति", "Fiscal, Banking & Monetary", [3, 5, 6, 7]],
      ["eco_pln", "योजनाएँ, गरीबी व संस्थान", "Planning, Poverty & Reports", [8, 9, 10]],
    ];
    if (name.includes("ntpc 2025") && count >= 3) return [
      ["ntpc25_gl", "Graduate Level (CBT-1 जून 2025)", "Graduate Level Sets", [0, 1, 2]],
      ["ntpc25_ug", "UG व संयुक्त सेट", "UG & Combined Sets", [3]],
    ];
    if (name.includes("मासिक करेंट") && count >= 3) return [
      ["ca26_q1", "Q1 2026 (जनवरी–मार्च)", "Jan–Mar 2026", [0, 1, 2]],
      ["ca26_q2", "Q2 2026 (अप्रैल+)", "Apr 2026 Onwards", [3]],
    ];
    if (name.includes("rrb ntpc 2026 ca") && count >= 6) return [
      ["rrb_ca_1", "Top 1000 CA · Sets 1–5", "Core Current Affairs Sets", [0, 1, 2, 3, 4]],
      ["rrb_ca_2", "Sets 6–9 व प्रमुख तालिकाएँ", "Sets 6–9 & Key Tables", RANGE(5, count - 1)],
    ];
    if (name.includes("combo")) return [
      ["combo_ladder", "कठिनाई क्रम (Easy → Hard)", "Difficulty Ladder", RANGE(0, count - 1)],
    ];
    return null;
  }

  function dedupQs(list) {
    const seen = new Set();
    const out = [];
    for (const q of list) {
      if (!seen.has(q.id)) { seen.add(q.id); out.push(q); }
    }
    return out;
  }

  function resolveSubjectGroupsWeb(subj, items, chIdxOf, qsOf, nameOf) {
    if (!items.length) return [];
    const makeGroup = (id, titleHi, titleEn, matched) => {
      const qs = dedupQs(matched.flatMap(qsOf));
      const solved = qs.filter((q) => isAttemptedWeb(q.id)).length;
      const pct = qs.length ? Math.round((solved * 100) / qs.length) : 0;
      return { id, titleHi, titleEn, items: matched, questions: qs, solved, pct };
    };

    if (subj && subj.isComp && !subj.isPyqVault) {
      const core = [], prac = [];
      items.forEach((it) => {
        const ch = (subj.chapters || [])[chIdxOf(it)];
        const key = ((ch ? ch.name + " " + (ch.nameEn || "") : "") + " " + (nameOf ? nameOf(it) : "")).toLowerCase();
        if (COMP_PRAC_TOKENS.some((t) => key.includes(t))) prac.push(it);
        else core.push(it);
      });
      const out = [];
      if (core.length) out.push(makeGroup("comp_" + subj.index + "_core", "मुख्य अवधारणाएँ", "Core Concepts", core));
      if (prac.length) out.push(makeGroup("comp_" + subj.index + "_prac", "अभ्यास व अतिरिक्त", "Practice & Extras", prac));
      return out;
    }

    const defs = getGroupDefs(subj);
    if (!defs || !defs.length) {
      return [makeGroup("all_" + (subj ? subj.index : 0), cleanName(subj ? subj.name : ""), subj ? subj.nameEn || "" : "", items)];
    }

    const assigned = new Set();
    const byIdx = {};
    items.forEach((it) => {
      const ci = chIdxOf(it);
      if (!byIdx[ci]) byIdx[ci] = [];
      byIdx[ci].push(it);
    });
    const out = [];
    defs.forEach(([id, hi, en, idxs]) => {
      const matched = [];
      idxs.forEach((ci) => {
        if (byIdx[ci]) { matched.push(...byIdx[ci]); assigned.add(ci); }
      });
      if (matched.length) out.push(makeGroup(subj.index + "_" + id, hi, en, matched));
    });
    const leftovers = items.filter((it) => !assigned.has(chIdxOf(it)));
    if (leftovers.length) out.push(makeGroup(subj.index + "_other", "अन्य अध्याय", "Other Chapters", leftovers));
    return out;
  }

  function resolveCompPyqGroupsWeb(questions) {
    const enMap = {
      "कंप्यूटर परिचय, CPU व हार्डवेयर": "Intro, CPU & Hardware",
      "मेमोरी, डेटा इकाई व संख्या प्रणाली": "Memory, Data Units & Number System",
      "OS, Windows व शॉर्टकट कुंजी": "OS, Windows & Shortcuts",
      "MS Office (Word, Excel, PowerPoint)": "MS Office Suite",
      "इंटरनेट, नेटवर्किंग व साइबर सुरक्षा": "Internet, Networking & Cyber Security",
    };
    const buckets = new Map();
    questions.forEach((q) => {
      const raw = String(q.topicName || q.sectionLabel || "विविध प्रश्न").trim() || "विविध प्रश्न";
      const base = raw.split(" · भाग ")[0].trim() || raw;
      if (!buckets.has(base)) buckets.set(base, []);
      buckets.get(base).push(q);
    });
    let idx = 0;
    const out = [];
    for (const [label, qs] of buckets.entries()) {
      const dedup = dedupQs(qs);
      const setsMap = new Map();
      dedup.forEach((q) => {
        const sn = String(q.topicName || q.sectionLabel || label).trim() || label;
        if (!setsMap.has(sn)) setsMap.set(sn, []);
        setsMap.get(sn).push(q);
      });
      const sets = Array.from(setsMap.entries()).map(([k, v]) => ({ name: k, questions: v }));
      const solved = dedup.filter((q) => isAttemptedWeb(q.id)).length;
      const pct = dedup.length ? Math.round((solved * 100) / dedup.length) : 0;
      out.push({ id: "comp_pyq_" + (idx++), titleHi: label, titleEn: enMap[label] || "", items: sets, questions: dedup, solved, pct });
    }
    return out;
  }

  function getActiveExpandedSet(savedSet, groups) {
    const valid = new Set(groups.map((g) => g.id));
    const firstId = groups.length ? groups[0].id : null;
    if (!Array.isArray(savedSet)) return firstId ? new Set([firstId]) : new Set();
    const kept = savedSet.filter((id) => valid.has(id));
    if (!kept.length && firstId) return new Set([firstId]);
    return new Set(kept);
  }

  function groupDisplayTitle(grp, lang) {
    return (lang === "en" && grp.titleEn) ? grp.titleEn : grp.titleHi;
  }

  function groupDisplaySub(grp, lang) {
    return (lang === "bi" && grp.titleEn && grp.titleEn.toLowerCase() !== grp.titleHi.toLowerCase()) ? grp.titleEn : "";
  }

  function renderGroupCardHtml(opts) {
    const chevSvg = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="6 9 12 15 18 9"/></svg>';
    const playSvg = '<svg width="13" height="13" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M8 5v14l11-7z"/></svg>';
    return '<section class="grp-card ' + (opts.open ? "open" : "") + '" data-grp="' + esc(opts.id) + '">' +
      '<div class="grp-head" role="button" tabindex="0" aria-expanded="' + (opts.open ? "true" : "false") + '" ' +
        'onclick="' + opts.toggleJs + '" onkeydown="if(event.key===\'Enter\'||event.key===\' \'){event.preventDefault();' + opts.toggleJs + ';}">' +
        '<div class="grp-top">' +
          '<div class="grp-meta">' +
            '<span class="grp-title">' + esc(opts.orderNo + ". " + opts.title) + '</span>' +
            '<span class="grp-sub">' + esc((opts.subtitle ? opts.subtitle + " · " : "") + opts.countLabel) + '</span>' +
          '</div>' +
          '<div class="grp-actions">' +
            '<button type="button" class="grp-prac-btn" onclick="event.stopPropagation();' + opts.practiceJs + '">' + playSvg + 'Practice</button>' +
            '<span class="grp-chev" aria-hidden="true">' + chevSvg + '</span>' +
          '</div>' +
        '</div>' +
        '<div class="grp-prog-row">' +
          '<div class="pbar sm grow"><i style="width:' + opts.pct + '%"></i></div>' +
          '<span class="grp-pct ' + (opts.solved > 0 ? "has-prog" : "") + '">' + opts.solved + '/' + opts.total + ' (' + opts.pct + '%)</span>' +
        '</div>' +
      '</div>' +
      '<div class="grp-body">' + opts.bodyHtml + '</div>' +
    '</section>';
  }

  function renderMap() {
    const w = bank.worlds.find((x) => x.id === state.selectedWorldId);
    if (!w) { goTab("learn"); return ""; }
    const subj = bank.subjects[w.subjectIndex];
    const lang = store.prefs.lang || "bi";
    const activeStatus = state.mapStatus || "all";
    const mode = state.mapMode || "levels";
    const qFilter = (state.mapQuery || "").trim().toLowerCase();

    const filteredLevels = w.levels.map((lvl) => {
      if (qFilter && !lvl.chapterTitle.toLowerCase().includes(qFilter) && !(lvl.divider || "").toLowerCase().includes(qFilter)) {
        return null;
      }
      const matched = activeStatus === "all"
        ? lvl.questions
        : lvl.questions.filter((q) => qMatchesStatusWeb(q, activeStatus, subj, lvl.chapterTitle));
      return matched.length ? { lvl, matched } : null;
    }).filter(Boolean);
    const totalMatchedCount = dedupQs(filteredLevels.flatMap((x) => x.matched)).length;
    const allWorldQs = dedupQs(w.levels.flatMap((l) => l.questions));
    const allWorldSolved = allWorldQs.filter((q) => isAttemptedWeb(q.id)).length;
    const allWorldPct = allWorldQs.length ? Math.round((allWorldSolved * 100) / allWorldQs.length) : 0;

    let html = '<div class="card tight">' +
      '<div class="row between"><div><strong style="font-size:1.2rem">' + esc(w.title) + '</strong>' +
      '<div class="muted">' + (activeStatus === "all"
        ? (w.levels.length + ' levels · ' + allWorldSolved + '/' + w.totalQuestions + ' solved (' + allWorldPct + '%)')
        : (filteredLevels.length + ' levels · ' + totalMatchedCount + ' ' + statusFilterLabel(activeStatus) + ' · ' + allWorldSolved + '/' + allWorldQs.length + ' solved (' + allWorldPct + '%)')) +
      '</div></div>' +
      '<button class="btn primary sm" onclick="MS.practiceWorld(\'' + esc(w.id) + '\')">Practice Mix' + (activeStatus === "all" ? "" : " (" + totalMatchedCount + ")") + '</button></div>' +
      '</div>' +
      '<div class="seg" style="margin-bottom:10px">' +
        '<button class="' + (mode === "levels" ? "active" : "") + '" onclick="MS.setMapMode(\'levels\')">Levels</button>' +
        '<button class="' + (mode === "chapters" ? "active" : "") + '" onclick="MS.setMapMode(\'chapters\')">Chapters</button>' +
      '</div>' +
      '<div class="row" style="margin-bottom:10px">' +
        '<input id="mapSearchInput" class="input grow" placeholder="Filter chapters or levels…" value="' + esc(state.mapQuery || "") + '" oninput="MS.setMapQuery(this.value)">' +
        (qFilter ? '<button class="btn sm" onclick="MS.setMapQuery(\'\')">Clear</button>' : '') +
      '</div>' +
      renderStatusFilterChipsHtml(activeStatus, "MS.setMapStatus") +
      renderQuizCountBar();

    if (mode === "chapters") {
      const chIdxs = Array.from(new Set(w.levels.map((l) => l.chapterIndex)));
      const matchedChs = chIdxs.map((ci) => {
        const ch = subj && subj.chapters[ci];
        if (!ch) return null;
        const cTitle = (lang === "en" && ch.nameEn) ? ch.nameEn : cleanName(ch.name);
        if (qFilter && !cTitle.toLowerCase().includes(qFilter) && !(ch.name || "").toLowerCase().includes(qFilter)) {
          return null;
        }
        const allChQs = (bank.byChapter[subj.index] && bank.byChapter[subj.index][ci]) || [];
        const fQs = activeStatus === "all" ? allChQs : allChQs.filter((q) => qMatchesStatusWeb(q, activeStatus, subj, ch.name));
        if (!fQs.length) return null;
        return { ch, allChQs, fQs };
      }).filter(Boolean);

      if (!matchedChs.length) {
        return html + '<div class="card" style="text-align:center;padding:28px">' +
          '<strong>No chapters match "' + esc(statusFilterLabel(activeStatus)) + '" filter</strong>' +
          '<div class="muted" style="margin:6px 0 14px">Try another filter or clear search.</div>' +
          '<button class="btn primary sm" onclick="MS.setMapStatus(\'all\');MS.setMapQuery(\'\')">Reset Filters</button>' +
        '</div>';
      }

      const chGroups = resolveSubjectGroupsWeb(subj, matchedChs, (e) => e.ch.index, (e) => e.fQs, (e) => e.ch.name);
      const fullChGroups = Object.create(null);
      resolveSubjectGroupsWeb(subj, chIdxs.map((ci) => {
        const ch = subj && subj.chapters[ci];
        const allChQs = (bank.byChapter[subj.index] && bank.byChapter[subj.index][ci]) || [];
        return ch && allChQs.length ? { ch, allChQs } : null;
      }).filter(Boolean), (e) => e.ch.index, (e) => e.allChQs, (e) => e.ch.name).forEach((g) => { fullChGroups[g.id] = g; });
      const openChSet = getActiveExpandedSet(state.expandedMapGroups, chGroups);

      let ord = 1;
      chGroups.forEach((grp, gIdx) => {
        const fullGrp = fullChGroups[grp.id] || grp;
        const bodyHtml = grp.items.map(({ ch, allChQs, fQs }) => {
          const chName = (lang === "en" && ch.nameEn) ? ch.nameEn : cleanName(ch.name);
          const solved = allChQs.filter((q) => isAttemptedWeb(q.id)).length;
          const pct = allChQs.length ? Math.round((solved * 100) / allChQs.length) : 0;
          const relPyqs = findRelatedPyqsForChapterWeb(subj, ch, allChQs).filter((q) =>
            activeStatus === "all" || qMatchesStatusWeb(q, activeStatus, subj, ch.name)
          );
          return '<section class="card tight">' +
            '<div class="row between nowrap"><div class="col grow">' +
              '<strong>' + (ord++) + '. ' + esc(chName) + '</strong>' +
              '<span class="muted">' + (activeStatus === "all" ? (solved + "/" + allChQs.length + " solved") : (fQs.length + " " + statusFilterLabel(activeStatus) + " · " + solved + "/" + allChQs.length + " solved")) + '</span>' +
            '</div><span class="small bold" style="color:var(--accent)">' + pct + '%</span></div>' +
            '<div class="pbar sm" style="margin:8px 0 10px"><i style="width:' + pct + '%"></i></div>' +
            '<div class="row">' +
              '<button class="btn sm grow" onclick="MS.openReader(' + subj.index + ',' + ch.index + ',true)">Read (' + fQs.length + ')</button>' +
              '<button class="btn primary sm grow" onclick="MS.practiceChapter(' + subj.index + ',' + ch.index + ')">Quiz (' + fQs.length + ')</button>' +
              (relPyqs.length ? '<button class="btn sm" onclick="MS.openChapPyqs(' + subj.index + ',' + ch.index + ')">PYQ (' + relPyqs.length + ')</button>' : '') +
            '</div>' +
          '</section>';
        }).join("");
        html += renderGroupCardHtml({
          id: grp.id,
          orderNo: gIdx + 1,
          title: groupDisplayTitle(grp, lang),
          subtitle: groupDisplaySub(grp, lang),
          countLabel: (grp.items.length === 1 ? "1 chapter" : grp.items.length + " chapters") + " · " + grp.questions.length + (activeStatus === "all" ? " Q" : " " + statusFilterLabel(activeStatus)),
          solved: fullGrp.solved,
          total: fullGrp.questions.length,
          pct: fullGrp.pct,
          open: openChSet.has(grp.id),
          toggleJs: "MS.toggleMapGroup('" + esc(grp.id) + "')",
          practiceJs: "MS.practiceMapGroup('" + esc(w.id) + "','" + esc(grp.id) + "')",
          bodyHtml,
        });
      });
      return html;
    }

    if (!filteredLevels.length) {
      return html + '<div class="card" style="text-align:center;padding:28px">' +
        '<strong>No levels match "' + esc(statusFilterLabel(activeStatus)) + '" filter</strong>' +
        '<div class="muted" style="margin:6px 0 14px">Only levels with matching questions are shown.</div>' +
        '<button class="btn primary sm" onclick="MS.setMapStatus(\'all\');MS.setMapQuery(\'\')">Reset Filters</button>' +
      '</div>';
    }

    const fullGroupsById = Object.create(null);
    resolveSubjectGroupsWeb(
      subj,
      w.levels.map((lvl) => ({ lvl, matched: lvl.questions })),
      (entry) => entry.lvl.chapterIndex,
      (entry) => entry.matched,
      (entry) => entry.lvl.chapterTitle,
    ).forEach((g) => { fullGroupsById[g.id] = g; });

    const groups = resolveSubjectGroupsWeb(
      subj,
      filteredLevels,
      (entry) => entry.lvl.chapterIndex,
      (entry) => entry.matched,
      (entry) => entry.lvl.chapterTitle,
    );
    const openSet = getActiveExpandedSet(state.expandedMapGroups, groups);

    groups.forEach((grp, gIdx) => {
      const title = groupDisplayTitle(grp, lang);
      const sub = groupDisplaySub(grp, lang);
      const lvlLbl = grp.items.length === 1 ? "1 level" : grp.items.length + " levels";
      const fullGrp = fullGroupsById[grp.id] || grp;
      const bodyHtml = grp.items.map(({ lvl, matched }) => {
        const st = derivedStars(lvl);
        const starStr = "★".repeat(st) + "☆".repeat(3 - st);
        const lvlSolved = lvl.questions.filter((q) => isAttemptedWeb(q.id)).length;
        const lvlSub = activeStatus === "all"
          ? (lvlSolved + "/" + lvl.questions.length + " solved")
          : (matched.length + " " + statusFilterLabel(activeStatus) + " · " + lvlSolved + "/" + lvl.questions.length + " solved");
        return '<section class="card tight">' +
          '<div class="row between nowrap">' +
            '<div class="col grow">' +
              '<span class="small bold" style="color:var(--accent)">Level ' + lvl.levelNumber + '</span>' +
              '<strong>' + esc(lvl.chapterTitle) + '</strong>' +
              '<span class="muted">' + esc(lvlSub) + '</span>' +
            '</div>' +
            '<span class="stars">' + starStr + '</span>' +
          '</div>' +
          '<div class="row" style="margin-top:10px">' +
            '<button class="btn sm grow" onclick="MS.openLevelReader(\'' + esc(w.id) + '\',' + lvl.levelNumber + ')">Read (' + matched.length + ')</button>' +
            '<button class="btn primary sm grow" onclick="MS.startLevel(\'' + esc(w.id) + '\',' + lvl.levelNumber + ')">Quiz (' + matched.length + ')</button>' +
          '</div>' +
        '</section>';
      }).join("");
      html += renderGroupCardHtml({
        id: grp.id,
        orderNo: gIdx + 1,
        title,
        subtitle: sub,
        countLabel: lvlLbl + " · " + grp.questions.length + (activeStatus === "all" ? " Q" : " " + statusFilterLabel(activeStatus)),
        solved: fullGrp.solved,
        total: fullGrp.questions.length,
        pct: fullGrp.pct,
        open: openSet.has(grp.id),
        toggleJs: "MS.toggleMapGroup('" + esc(grp.id) + "')",
        practiceJs: "MS.practiceMapGroup('" + esc(w.id) + "','" + esc(grp.id) + "')",
        bodyHtml,
      });
    });
    return html;
  }

  function renderQuizCountBar() {
    const cur = store.prefs.quizCount || 0;
    const opts = [[10, "10 Q"], [25, "25 Q"], [50, "50 Q"], [0, "All"]];
    return '<div class="row" style="margin-bottom:10px"><span class="small bold muted">Quiz length:</span>' +
      opts.map(([v, lbl]) => '<button class="chip ' + (cur === v ? "active" : "") + '" onclick="MS.setQuizCount(' + v + ')">' + lbl + '</button>').join("") +
      '</div>';
  }

  function getReaderPoolInfo() {
    const sj = bank.subjects[state.readerSubjectIdx];
    const ch = sj && sj.chapters[state.readerChapterIdx];
    const rawQs = Array.isArray(state.readerLevelQuestions) && state.readerLevelQuestions.length
      ? state.readerLevelQuestions
      : ((sj && bank.byChapter[sj.index] && ch && bank.byChapter[sj.index][ch.index]) || []);
    const activeStatus = state.readerStatus || "all";
    const chTitle = state.readerLevelTitle || (ch ? cleanName(ch.name) : "");
    const filteredQs = activeStatus === "all"
      ? rawQs
      : rawQs.filter((q) => qMatchesStatusWeb(q, activeStatus, sj, chTitle));
    return { sj, ch, rawQs, filteredQs, activeStatus, chTitle };
  }

  function renderReader() {
    const { sj, ch, rawQs, filteredQs, activeStatus, chTitle } = getReaderPoolInfo();
    if (!sj || (!ch && !rawQs.length)) { goTab("learn"); return ""; }
    const readKey = sj.index + ":" + (ch ? ch.index : 0);
    const isRead = !!store.read[readKey];

    let html = '<div class="card">' +
      '<strong style="font-size:1.18rem">' + esc(chTitle || cleanName(sj.name)) + '</strong>' +
      '<div class="muted">' + esc(cleanName(sj.name)) + ' · ' +
        (activeStatus === "all" ? (filteredQs.length + ' Questions') : (filteredQs.length + ' ' + statusFilterLabel(activeStatus) + ' of ' + rawQs.length + ' Qs')) +
      '</div>' +
      '<div class="row" style="margin-top:12px">' +
        (filteredQs.length
          ? '<button class="btn primary sm grow" onclick="MS.practiceReaderFiltered()">▶ Start Quiz (' + filteredQs.length + ')</button>'
          : '<button class="btn sm grow" onclick="MS.setReaderStatus(\'all\')">Show All Qs</button>') +
        '<button class="btn sm ' + (isRead ? "ok" : "") + '" onclick="MS.toggleRead(\'' + readKey + '\')">' + (isRead ? "✓ Read" : "Mark Read") + '</button>' +
      '</div></div>' +
      renderStatusFilterChipsHtml(activeStatus, "MS.setReaderStatus");

    if (!filteredQs.length) {
      return html + '<div class="card" style="text-align:center;padding:28px">' +
        '<strong>No matching questions in "' + esc(statusFilterLabel(activeStatus)) + '" filter</strong>' +
        '<div class="muted" style="margin:6px 0 14px">Only questions matching the active filter are shown here.</div>' +
        '<button class="btn primary sm" onclick="MS.setReaderStatus(\'all\')">Reset to All</button>' +
      '</div>';
    }

    filteredQs.slice(0, 80).forEach((q, i) => {
      const shown = !!state.readerShown[q.id];
      const bm = !!store.bm[q.id];
      const sayText = q.prompt + ". " + q.correctOpt + (q.explanation ? ". " + q.explanation : "");
      html += '<section class="card tight">' +
        '<div class="row between"><span class="small bold muted">Q' + (i + 1) + (q.lvl ? " · " + esc(q.lvl.toUpperCase()) : "") + '</span>' +
        '<div class="row" style="gap:6px">' + speechBtnHtml("rd_" + q.id, sayText, "🔊") +
        '<button class="chip" onclick="MS.toggleBm(\'' + q.id + '\')">' + (bm ? "★ Saved" : "☆ Save") + '</button></div></div>' +
        '<div class="q-prompt" style="margin:6px 0">' + renderPromptHtml(q) + '</div>' +
        '<div class="exp-box ok blur-ans ' + (shown ? "shown" : "") + '" onclick="MS.revealReader(\'' + q.id + '\')">' +
          '<strong>✓ ' + esc(q.correctOpt) + '</strong>' +
          (q.explanation ? '<div style="margin-top:6px">' + renderExpHtml(q) + '</div>' : '') +
        '</div>' +
        (shown ? renderMnemonicBannerHtml(q.id) : '') +
      '</section>';
    });
    if (filteredQs.length > 80) {
      html += '<div class="muted" style="text-align:center;padding:12px">Showing first 80 of ' + filteredQs.length + ' Qs. Tap Start Quiz to practice all.</div>';
    }
    return html;
  }

  function pyqMatches(q, subj, exam, year, status) {
    if (exam !== "ALL" && !String(q.topicTag || "").toLowerCase().includes(exam.toLowerCase())) return false;
    if (year !== "ALL" && q.year !== year) return false;
    if (status !== "all" && !qMatchesStatusWeb(q, status, subj)) return false;
    return true;
  }

  function buildPyqData() {
    const pyqSubjs = bank.subjects.filter((s) => s.isPyqVault);
    const exam = state.pyqExam;
    const yearsSet = new Set();
    pyqSubjs.forEach((s) => {
      (bank.bySubject[s.index] || []).forEach((q) => {
        if (exam !== "ALL" && !String(q.topicTag || "").toLowerCase().includes(exam.toLowerCase())) return;
        if (q.year) yearsSet.add(q.year);
      });
    });
    const availableYears = Array.from(yearsSet).sort().reverse();
    const effectiveYear = (state.pyqYear !== "ALL" && !availableYears.includes(state.pyqYear)) ? "ALL" : state.pyqYear;
    const status = state.pyqStatus || "all";

    const cards = [];
    pyqSubjs.forEach((subj) => {
      const sQs = bank.bySubject[subj.index] || [];
      const filtered = sQs.filter((q) => pyqMatches(q, subj, exam, effectiveYear, status));
      if (!filtered.length) return;
      const byCh = {};
      filtered.forEach((q) => {
        if (!byCh[q.chapterIndex]) byCh[q.chapterIndex] = [];
        byCh[q.chapterIndex].push(q);
      });
      const chapters = [];
      subj.chapters.forEach((ch) => {
        const chQs = byCh[ch.index] || [];
        if (!chQs.length) return;
        chapters.push({
          chapter: ch,
          questions: chQs,
          solved: chQs.filter((q) => store.att[q.id]).length,
        });
      });
      cards.push({
        subject: subj,
        questions: filtered,
        solved: filtered.filter((q) => store.att[q.id]).length,
        chapters,
      });
    });
    return {
      availableYears,
      effectiveYear,
      cards,
      totalQs: cards.reduce((a, c) => a + c.questions.length, 0),
      totalSolved: cards.reduce((a, c) => a + c.solved, 0),
    };
  }

  function renderPyqFilterBars(availableYears, effectiveYear) {
    const exams = [
      ["ALL", "All"],
      ["NTPC CBT-1 GL", "NTPC CBT-1 GL"],
      ["NTPC CBT-1 UG", "NTPC CBT-1 UG"],
      ["Group-D GK", "Group-D GK"],
      ["Group-D Science", "Group-D Science"],
    ];
    const statuses = STATUS_FILTERS;
    return '<div class="kicker" style="margin:6px 0 4px">1. Choose Exam</div>' +
      '<div class="chips">' + exams.map(([k, l]) => '<button class="chip ' + (state.pyqExam === k ? "active" : "") + '" onclick="MS.setPyqExam(\'' + esc(k) + '\')">' + esc(l) + '</button>').join("") + '</div>' +
      (availableYears.length > 1 ? (
        '<div class="kicker" style="margin:6px 0 4px">2. Choose Year</div>' +
        '<div class="chips"><button class="chip ' + (effectiveYear === "ALL" ? "active" : "") + '" onclick="MS.setPyqYear(\'ALL\')">All Years</button>' +
        availableYears.map((y) => '<button class="chip ' + (effectiveYear === y ? "active" : "") + '" onclick="MS.setPyqYear(\'' + esc(y) + '\')">' + esc(y) + '</button>').join("") + '</div>'
      ) : '') +
      '<div class="kicker" style="margin:6px 0 4px">3. Status Filter</div>' +
      '<div class="chips">' + statuses.map(([k, l]) => '<button class="chip ' + (state.pyqStatus === k ? "active" : "") + '" onclick="MS.setPyqStatus(\'' + k + '\')">' + l + '</button>').join("") + '</div>' +
      renderQuizCountBar();
  }

  function renderPyq() {
    if (!bank.pyqLoaded && !bank.pyqLoading && !bank.pyqError) {
      ensurePyqLoaded();
    }
    if (!bank.pyqLoaded && bank.pyqLoading) {
      return '<div class="card" style="text-align:center;padding:40px 20px"><strong>Loading RRB PYQ Bank…</strong><div class="muted" style="margin-top:8px">' + esc(bank.pyqProgress || "Fetching 8,604 previous year questions") + '</div></div>';
    }
    if (!bank.pyqLoaded && bank.pyqError) {
      return '<div class="card" style="text-align:center;padding:32px 20px"><strong>Could not load PYQ bank</strong><div class="muted" style="margin:8px 0 14px">' + esc(bank.pyqError) + '</div><button class="btn primary" onclick="MS.retryPyq()">Retry ↺</button></div>';
    }

    // 1) Inline Reader View (Subject or Chapter filtered PYQs)
    if (state.pyqReader) {
      const rd = state.pyqReader;
      const slice = rd.questions.slice(0, rd.limit);
      let html = '<div class="card tight"><div class="row between nowrap">' +
        '<div class="col grow"><strong>' + esc(rd.title) + '</strong><span class="muted">' + rd.questions.length + ' PYQs</span></div>' +
        '<button class="btn primary sm" onclick="MS.practicePyqReader()">Practice</button></div></div>';
      slice.forEach((q, i) => {
        const bm = !!store.bm[q.id];
        const shown = !!rd.shown[q.id];
        const meta = [q.year, q.topicTag].filter(Boolean).join(" · ");
        html += '<section class="card tight">' +
          '<div class="row between"><span class="small bold" style="color:var(--accent)">Q' + (i + 1) + (meta ? " · " + esc(meta) : "") + '</span>' +
          '<button class="chip" onclick="MS.toggleBm(\'' + q.id + '\')">' + (bm ? "★ Saved" : "☆ Save") + '</button></div>' +
          '<div class="q-prompt" style="margin:6px 0">' + renderPromptHtml(q) + '</div>' +
          '<div class="exp-box ok blur-ans ' + (shown ? "shown" : "") + '" onclick="MS.revealPyqAns(\'' + q.id + '\')">' +
            '<strong>✓ ' + esc(q.correctOpt) + '</strong>' +
            (q.explanation ? '<div style="margin-top:6px">' + renderExpHtml(q) + '</div>' : '') +
          '</div>' +
        '</section>';
      });
      if (rd.questions.length > rd.limit) {
        html += '<button class="btn full" onclick="MS.morePyqRead()">Show more (+' + Math.min(20, rd.questions.length - rd.limit) + ' of ' + (rd.questions.length - rd.limit) + ' left)</button>';
      }
      return html;
    }

    const data = buildPyqData();
    const lang = store.prefs.lang || "bi";

    // 2) Subject → Chapters View (matches SafarPyqHubScreen.kt)
    if (state.pyqSubjectIdx !== null) {
      const card = data.cards.find((c) => c.subject.index === state.pyqSubjectIdx);
      const rawSubj = bank.subjects[state.pyqSubjectIdx];
      if (!rawSubj) { state.pyqSubjectIdx = null; return renderPyq(); }
      const sTitle = (lang === "en" && rawSubj.nameEn) ? rawSubj.nameEn : cleanName(rawSubj.name);
      const sPct = (card && card.questions.length) ? Math.round((card.solved * 100) / card.questions.length) : 0;

      let html = '<div class="col" style="margin-bottom:8px"><strong style="font-size:1.25rem">' + esc(sTitle) + '</strong>' +
        (lang === "bi" && rawSubj.nameEn ? '<span class="muted">' + esc(rawSubj.nameEn) + '</span>' : '') + '</div>' +
        renderPyqFilterBars(data.availableYears, data.effectiveYear);

      if (!card) {
        return html + '<div class="card" style="text-align:center;padding:28px"><strong>No PYQs match this filter</strong><div class="muted" style="margin-top:6px">Try All Exams, All Years, or All status.</div></div>';
      }

      const isCompMega = rawSubj.isComp && card.chapters.length === 1;
      html += '<section class="card tight">' +
        '<div class="row between"><strong class="small">' + card.chapters.length + ' chapters · ' + card.questions.length + ' Q</strong>' +
        '<span class="small bold" style="color:var(--accent)">' + card.solved + ' solved (' + sPct + '%)</span></div>' +
        '<div class="pbar sm" style="margin:10px 0 12px"><i style="width:' + sPct + '%"></i></div>' +
        '<div class="row">' +
          '<button class="btn sm grow" onclick="MS.readPyqSubj(' + rawSubj.index + ')">Read All</button>' +
          '<button class="btn primary sm grow" onclick="MS.practicePyqSubj(' + rawSubj.index + ')">Practice Mixed</button>' +
        '</div></section>' +
        '<div class="divider-lbl">' + (isCompMega ? "Topic Groups" : "Chapters & Groups") + '</div>';

      if (isCompMega) {
        const compGroups = resolveCompPyqGroupsWeb(card.questions);
        const openSet = getActiveExpandedSet(state.expandedPyqGroups, compGroups);
        compGroups.forEach((grp, gIdx) => {
          const title = groupDisplayTitle(grp, lang);
          const sub = groupDisplaySub(grp, lang);
          const setLbl = grp.items.length === 1 ? "1 set" : grp.items.length + " sets";
          const bodyHtml = grp.items.map((st, sIdx) => {
            const sSolved = st.questions.filter((q) => !!store.att[q.id]).length;
            const sP = st.questions.length ? Math.round((sSolved * 100) / st.questions.length) : 0;
            return '<section class="card tight">' +
              '<div class="row between nowrap"><div class="col grow"><strong>' + esc(st.name) + '</strong></div>' +
              '<span class="small bold" style="color:var(--accent)">' + st.questions.length + ' Q</span></div>' +
              '<div class="row nowrap" style="margin:8px 0 10px"><div class="pbar sm grow"><i style="width:' + sP + '%"></i></div><span class="small muted">' + sSolved + ' solved</span></div>' +
              '<div class="row">' +
                '<button class="btn sm grow" onclick="MS.readPyqCompSet(' + rawSubj.index + ',' + gIdx + ',' + sIdx + ')">Read</button>' +
                '<button class="btn primary sm grow" onclick="MS.practicePyqCompSet(' + rawSubj.index + ',' + gIdx + ',' + sIdx + ')">Practice</button>' +
              '</div></section>';
          }).join("");
          html += renderGroupCardHtml({
            id: grp.id,
            orderNo: gIdx + 1,
            title,
            subtitle: sub,
            countLabel: setLbl + " · " + grp.questions.length + " Q",
            solved: grp.solved,
            total: grp.questions.length,
            pct: grp.pct,
            open: openSet.has(grp.id),
            toggleJs: "MS.togglePyqGroup('" + esc(grp.id) + "')",
            practiceJs: "MS.practicePyqGroup(" + rawSubj.index + ",'" + esc(grp.id) + "')",
            bodyHtml,
          });
        });
        return html;
      }

      const pyqGroups = resolveSubjectGroupsWeb(
        rawSubj,
        card.chapters,
        (chData) => chData.chapter.index,
        (chData) => chData.questions,
        (chData) => chData.chapter.name,
      );
      const openSet = getActiveExpandedSet(state.expandedPyqGroups, pyqGroups);
      let chOrd = 1;
      pyqGroups.forEach((grp, gIdx) => {
        const title = groupDisplayTitle(grp, lang);
        const sub = groupDisplaySub(grp, lang);
        const chLbl = grp.items.length === 1 ? "1 chapter" : grp.items.length + " chapters";
        const bodyHtml = grp.items.map((chData) => {
          const ch = chData.chapter;
          const chName = (lang === "en" && ch.nameEn) ? ch.nameEn : cleanName(ch.name);
          const chSub = (lang === "bi" && ch.nameEn && ch.nameEn.toLowerCase() !== ch.name.toLowerCase()) ? ch.nameEn : "";
          const chPct = chData.questions.length ? Math.round((chData.solved * 100) / chData.questions.length) : 0;
          return '<section class="card tight">' +
            '<div class="row between nowrap"><div class="col grow">' +
              '<strong>' + (chOrd++) + '. ' + esc(chName) + '</strong>' +
              (chSub ? '<span class="muted small">' + esc(chSub) + '</span>' : '') +
            '</div><span class="small bold" style="color:var(--accent)">' + chData.questions.length + ' Q</span></div>' +
            '<div class="row nowrap" style="margin:8px 0 10px"><div class="pbar sm grow"><i style="width:' + chPct + '%"></i></div><span class="small muted">' + chData.solved + ' solved</span></div>' +
            '<div class="row">' +
              '<button class="btn sm grow" onclick="MS.readPyqChap(' + rawSubj.index + ',' + ch.index + ')">Read</button>' +
              '<button class="btn primary sm grow" onclick="MS.practicePyqChap(' + rawSubj.index + ',' + ch.index + ')">Practice</button>' +
            '</div></section>';
        }).join("");
        html += renderGroupCardHtml({
          id: grp.id,
          orderNo: gIdx + 1,
          title,
          subtitle: sub,
          countLabel: chLbl + " · " + grp.questions.length + " Q",
          solved: grp.solved,
          total: grp.questions.length,
          pct: grp.pct,
          open: openSet.has(grp.id),
          toggleJs: "MS.togglePyqGroup('" + esc(grp.id) + "')",
          practiceJs: "MS.practicePyqGroup(" + rawSubj.index + ",'" + esc(grp.id) + "')",
          bodyHtml,
        });
      });
      return html;
    }

    // 3) Subject List View (Exact Android SafarPyqHubScreen.kt)
    let html = '<div class="col" style="margin-bottom:8px">' +
      '<strong style="font-size:1.3rem">Previous Year Questions (PYQ)</strong>' +
      '<span class="muted">Exam → Year → Subject → Chapter. Read bilingual explanations or practice.</span>' +
      '</div>' +
      renderPyqFilterBars(data.availableYears, data.effectiveYear);

    if (data.totalQs > 0) {
      const pct = Math.round((data.totalSolved * 100) / data.totalQs);
      html += '<section class="card tight">' +
        '<div class="row between"><strong class="small">' + data.totalQs + ' Qs · ' + data.cards.length + ' subjects</strong>' +
        '<span class="small bold" style="color:var(--accent)">' + data.totalSolved + ' solved (' + pct + '%)</span></div>' +
        '<div class="pbar sm" style="margin-top:8px"><i style="width:' + pct + '%"></i></div>' +
      '</section>';
    }

    html += '<div class="divider-lbl">4. Choose Subject (' + data.cards.length + ')</div>';
    if (!data.cards.length) {
      return html + '<div class="card" style="text-align:center;padding:28px 16px"><strong>No PYQs found for this filter</strong><div class="muted" style="margin-top:6px">Try All or another year.</div></div>';
    }

    data.cards.forEach((c) => {
      const s = c.subject;
      const disp = (lang === "en" && s.nameEn) ? s.nameEn : cleanName(s.name);
      const sub = (lang === "bi" && s.nameEn && s.nameEn.toLowerCase() !== s.name.toLowerCase()) ? s.nameEn : "";
      const isCompMega = s.isComp && c.chapters.length === 1;
      const chLbl = isCompMega ? "5 topic groups" : (c.chapters.length === 1 ? "1 chapter" : c.chapters.length + " chapters");
      const pct = c.questions.length ? Math.round((c.solved * 100) / c.questions.length) : 0;
      const multi = c.chapters.length > 1 || isCompMega;
      const openBtnLbl = isCompMega ? "Groups (5)" : ("Chapters (" + c.chapters.length + ")");
      html += '<section class="card tight ' + (multi ? "clickable" : "") + '" ' + (multi ? 'onclick="MS.openPyqSubj(' + s.index + ')"' : '') + '>' +
        '<div class="row between nowrap"><div class="col grow">' +
          '<strong style="font-size:1.05rem">' + esc(disp) + '</strong>' +
          '<span class="muted">' + esc((sub ? sub + " · " : "") + chLbl) + '</span>' +
        '</div><span class="small bold" style="color:var(--accent)">' + c.questions.length + ' Q</span></div>' +
        '<div class="row nowrap" style="margin:8px 0 10px"><div class="pbar sm grow"><i style="width:' + pct + '%"></i></div><span class="small muted">' + c.solved + ' solved</span></div>' +
        '<div class="row">' +
          (multi ? '<button class="btn primary sm grow" onclick="event.stopPropagation();MS.openPyqSubj(' + s.index + ')">' + openBtnLbl + '</button>' : '') +
          '<button class="btn sm grow" onclick="event.stopPropagation();MS.readPyqSubj(' + s.index + ')">Read</button>' +
          '<button class="btn ' + (multi ? "" : "primary ") + 'sm grow" onclick="event.stopPropagation();MS.practicePyqSubj(' + s.index + ')">Practice</button>' +
        '</div>' +
      '</section>';
    });
    return html;
  }

  function renderRevision() {
    const st = computeStats();
    let list = state.revTab === "mistakes" ? st.mistakes : state.revTab === "saved" ? st.saved : st.due;
    if (state.revTab === "mistakes" && state.revReason !== "all") {
      list = list.filter((q) => store.wrongReasons[q.id] === state.revReason);
    }
    const rSearch = (state.revSearch || "").trim().toLowerCase();
    if (rSearch) {
      list = list.filter((q) => {
        const en = getEn(q);
        return (q.prompt + " " + q.correctOpt + " " + q.subjectName + " " + (en ? en.p + " " + en.a : "")).toLowerCase().includes(rSearch);
      });
    }

    const reasonCounts = WRONG_REASONS.map((r) => ({
      key: r.key, label: r.label,
      cnt: st.mistakes.filter((q) => store.wrongReasons[q.id] === r.key).length,
    }));
    const weakestReason = reasonCounts.slice().sort((a, b) => b.cnt - a.cnt)[0];

    let html = '<div class="seg">' +
      '<button class="' + (state.revTab === "mistakes" ? "active" : "") + '" onclick="MS.setRevTab(\'mistakes\')">Mistakes (' + st.mistakes.length + ')</button>' +
      '<button class="' + (state.revTab === "saved" ? "active" : "") + '" onclick="MS.setRevTab(\'saved\')">Saved (' + st.saved.length + ')</button>' +
      '<button class="' + (state.revTab === "due" ? "active" : "") + '" onclick="MS.setRevTab(\'due\')">Due (' + st.due.length + ')</button>' +
      '</div>' +
      '<div class="row" style="margin-bottom:10px">' +
        '<input id="revSearchInput" class="input grow" placeholder="Search revision queue…" value="' + esc(state.revSearch || "") + '" oninput="MS.setRevSearch(this.value)">' +
        (rSearch ? '<button class="btn sm" onclick="MS.setRevSearch(\'\')">Clear</button>' : '') +
      '</div>';

    if (state.revTab === "mistakes") {
      html += '<div class="chips">' +
        '<button class="chip ' + (state.revReason === "all" ? "active" : "") + '" onclick="MS.setRevReason(\'all\')">All</button>' +
        reasonCounts.map((r) => '<button class="chip ' + (state.revReason === r.key ? "active" : "") + '" onclick="MS.setRevReason(\'' + r.key + '\')">' + r.label + (r.cnt > 0 ? " (" + r.cnt + ")" : "") + '</button>').join("") +
        '</div>';
      if (weakestReason && weakestReason.cnt > 0) {
        html += '<div class="row" style="margin-bottom:10px">' +
          '<button class="btn sm full" style="border-color:var(--bad-line);color:var(--bad-line)" onclick="MS.practiceWeakestReason(\'' + weakestReason.key + '\')">Fix Top Blocker: ' + weakestReason.label + ' (' + weakestReason.cnt + ') →</button>' +
        '</div>';
      }
    }

    html += '<div class="row" style="margin-bottom:12px">' +
      '<button class="btn primary grow" ' + (list.length ? "" : "disabled") + ' onclick="MS.practiceRevision()">▶ Practice (' + list.length + ')</button>' +
      '<button class="btn" ' + (list.length ? "" : "disabled") + ' onclick="MS.openFlashcards()">🃏 Flashcards</button>' +
      '</div>';

    if (!list.length) {
      return html + '<div class="card" style="text-align:center;padding:32px"><strong>Nothing here yet</strong><div class="muted" style="margin-top:6px">Practice questions or save bookmarks to fill your revision queue.</div></div>';
    }

    list.slice(0, state.revLimit).forEach((q) => {
      const rKey = store.wrongReasons[q.id];
      const rObj = WRONG_REASONS.find((r) => r.key === rKey);
      const sayText = q.prompt + ". " + q.correctOpt;
      html += '<section class="card tight">' +
        '<div class="row between"><span class="small muted bold">' + esc(cleanName(q.subjectName)) + (rObj ? " · " + rObj.label : "") + '</span>' +
        '<div class="row" style="gap:6px">' + speechBtnHtml("rev_" + q.id, sayText, "🔊") +
        '<button class="chip" onclick="MS.toggleBm(\'' + q.id + '\')">' + (store.bm[q.id] ? "★" : "☆") + '</button></div></div>' +
        '<div class="q-prompt" style="font-size:1rem;margin:6px 0">' + renderPromptHtml(q) + '</div>' +
        '<div class="muted bold" style="color:var(--ok-line)">✓ ' + esc(q.correctOpt) + '</div>' +
        renderMnemonicBannerHtml(q.id) +
        (state.revTab === "mistakes" ? '<div class="chips wrap" style="margin:8px 0 0">' +
          WRONG_REASONS.map((r) => '<button class="chip bad ' + (rKey === r.key ? "active" : "") + '" onclick="MS.tagWrong(\'' + q.id + '\',\'' + r.key + '\')">' + r.label + '</button>').join("") +
        '</div>' : '') +
      '</section>';
    });
    if (list.length > state.revLimit) {
      html += '<button class="btn full" onclick="MS.moreRev()">Show more (' + (list.length - state.revLimit) + ' left)</button>';
    }
    return html;
  }

  function renderFlashcards() {
    const fc = state.flash;
    if (!fc || !fc.items.length) { goTab("revision"); return ""; }
    const q = fc.items[fc.index];
    const sayText = fc.flipped ? (q.correctOpt + ". " + (q.explanation || "")) : q.prompt;
    return '<div class="row between" style="margin-bottom:10px"><span class="muted bold">Card ' + (fc.index + 1) + ' / ' + fc.items.length + '</span>' +
      '<div class="row" style="gap:6px">' + speechBtnHtml("fc_" + q.id, sayText, "🔊") +
      '<button class="chip" onclick="MS.toggleBm(\'' + q.id + '\')">' + (store.bm[q.id] ? "★ Saved" : "☆ Save") + '</button></div></div>' +
      '<section class="card flashcard" onclick="MS.flipFlash()">' +
        (fc.flipped
          ? '<div class="kicker accent">Answer</div><strong style="font-size:1.25rem;margin:10px 0">' + esc(q.correctOpt) + '</strong><div class="exp-box ok" style="text-align:left;width:100%">' + renderExpHtml(q) + '</div>' + renderMnemonicBannerHtml(q.id)
          : '<div class="kicker">Tap to reveal answer</div><div class="q-prompt" style="margin-top:12px">' + renderPromptHtml(q) + '</div>') +
      '</section>' +
      (fc.flipped
        ? '<div class="row"><button class="btn danger grow" onclick="MS.gradeFlash(false)">↻ Again</button>' +
          '<button class="btn ok grow" onclick="MS.gradeFlash(true)">✓ Know It</button></div>'
        : '<div class="row"><button class="btn grow" ' + (fc.index === 0 ? "disabled" : "") + ' onclick="MS.stepFlash(-1)">‹ Prev</button>' +
          '<button class="btn primary grow" onclick="MS.flipFlash()">Reveal Answer</button></div>');
  }

  function renderTest() {
    let html = '<div class="seg">' +
      '<button class="' + (state.testTab === "subject" ? "active" : "") + '" onclick="MS.setTestTab(\'subject\')">Subject</button>' +
      '<button class="' + (state.testTab === "mock" ? "active" : "") + '" onclick="MS.setTestTab(\'mock\')">Mock Test</button>' +
      '<button class="' + (state.testTab === "reports" ? "active" : "") + '" onclick="MS.setTestTab(\'reports\')">Reports (' + store.diag.length + ')</button>' +
      '</div>';

    if (state.testTab === "subject") {
      const core = bank.subjects.filter((s) => !s.isPyqVault && s.questionCount >= 10);
      html += '<div class="card tight">' +
        '<div class="row"><span class="small bold muted">Questions:</span>' +
        [15, 25, 50].map((n) => '<button class="chip ' + (state.jaanchCount === n ? "active" : "") + '" onclick="MS.setJaanchCount(' + n + ')">' + n + '</button>').join("") +
        '<button class="chip ' + (state.jaanchNeg ? "active" : "") + '" onclick="MS.toggleJaanchNeg()">-1/3 Neg ' + (state.jaanchNeg ? "ON" : "OFF") + '</button></div>' +
        '<div class="chips" style="margin-top:6px">' +
        [["all", "All"], ["fresh", "Fresh"], ["wrong", "Weak"]].map(([k, l]) => '<button class="chip ' + (state.jaanchStatus === k ? "active" : "") + '" onclick="MS.setJaanchStatus(\'' + k + '\')">' + l + '</button>').join("") +
        '</div></div>';

      core.forEach((s) => {
        const pool = (bank.bySubject[s.index] || []).filter((q) => state.jaanchStatus === "all" || qStatus(q.id) === state.jaanchStatus);
        if (!pool.length) return;
        html += '<section class="card tight"><div class="row between nowrap"><div class="col grow"><strong>' + esc(cleanName(s.name)) + '</strong><span class="muted">' + pool.length + ' available</span></div>' +
          '<button class="btn primary sm" onclick="MS.startSubjectMock(' + s.index + ')">Start Test</button></div></section>';
      });
      return html;
    }

    if (state.testTab === "mock") {
      const mc = state.mockConfig;
      const core = bank.subjects.filter((s) => !s.isPyqVault && s.questionCount >= 10);
      return html + '<div class="card">' +
        '<strong style="font-size:1.15rem">Timed Full Mock Exam</strong>' +
        '<div class="muted" style="margin:4px 0 14px">Negative marking, countdown timer, palette filter strip, and pace analytics.</div>' +
        '<div class="kicker">Question Count</div><div class="row" style="margin:6px 0 12px">' +
        [25, 50, 100].map((n) => '<button class="chip ' + (mc.count === n ? "active" : "") + '" onclick="MS.setMockCfg(\'count\',' + n + ')">' + n + ' Qs</button>').join("") +
        '</div>' +
        '<div class="kicker">Negative Marking</div><div class="row" style="margin:6px 0 12px">' +
        [[1 / 3, "-1/3 (RRB)"], [0.25, "-1/4 (SSC)"], [0, "No Neg"]].map(([v, l]) => '<button class="chip ' + (Math.abs(mc.neg - v) < 0.01 ? "active" : "") + '" onclick="MS.setMockCfg(\'neg\',' + v + ')">' + l + '</button>').join("") +
        '</div>' +
        '<div class="kicker">Timer (minutes)</div><div class="row" style="margin:6px 0 12px">' +
        [20, 45, 60, 90].map((m) => '<button class="chip ' + (mc.minutes === m ? "active" : "") + '" onclick="MS.setMockCfg(\'minutes\',' + m + ')">' + m + ' min</button>').join("") +
        '</div>' +
        '<div class="kicker">Subjects (empty = All mixed)</div><div class="chips wrap" style="margin:6px 0 16px">' +
        core.map((s) => '<button class="chip ' + (mc.subjects.includes(s.index) ? "active" : "") + '" onclick="MS.toggleMockSubj(' + s.index + ')">' + esc(cleanName(s.name)) + '</button>').join("") +
        '</div>' +
        '<button class="btn primary full" onclick="MS.launchFullMock()">Start Timed Mock ▶</button>' +
      '</div>';
    }

    if (!store.diag.length) {
      return html + '<div class="card" style="text-align:center;padding:32px"><strong>No mock reports yet</strong><div class="muted" style="margin-top:6px">Take a Subject or Timed Mock test to see your pace &amp; net score.</div></div>';
    }
    store.diag.forEach((r, idx) => {
      const dt = new Date(r.ts).toLocaleDateString();
      html += '<section class="card tight clickable" onclick="MS.openReport(' + idx + ')">' +
        '<div class="row between"><div class="col"><strong>' + esc(r.title) + '</strong><span class="muted">' + dt + ' · ' + r.correct + '✓ ' + r.wrong + '✕ ' + r.skipped + ' skip</span></div>' +
        '<span class="badge">' + r.netScore + ' / ' + r.total + '</span></div>' +
      '</section>';
    });
    return html;
  }

  function renderQuiz() {
    const qz = state.quiz;
    if (!qz) { goTab("home"); return ""; }
    const item = qz.items[qz.index];
    if (!item) { finishQuiz(); return ""; }
    const pct = Math.round(((qz.index + (item.answered ? 1 : 0)) * 100) / Math.max(1, qz.items.length));
    const elapsed = Math.max(1, Math.round((Date.now() - qz.startedAt) / 1000));
    const avgPerQ = elapsed / Math.max(1, qz.index + (item.answered ? 1 : 0));
    const eta = formatEta(avgPerQ * Math.max(0, qz.items.length - qz.index - (item.answered ? 1 : 0)));
    const isWrong = item.answered && item.chosenIdx !== item.correctIdx;
    const tObj = THEMES.find((t) => t.key === store.theme);
    const bm = !!store.bm[item.q.id];
    const lang = store.prefs.lang || "bi";
    const langLbl = lang === "en" ? "EN" : lang === "bi" ? "HI+EN" : "HI";
    const fsActive = isFullscreen();
    const shortOpts = item.options.length === 4 && item.options.every((o) => String(o || "").length <= 54);

    let html = '<div class="fs-bar">' +
      '<div class="fs-row">' +
        '<button class="fs-btn" onclick="MS.goBack()" aria-label="Exit quiz">‹</button>' +
        '<div class="fs-meta">' +
          '<div class="fs-title">' + esc(qz.title || "Quiz") + '</div>' +
          '<div class="fs-sub">Q ' + (qz.index + 1) + ' / ' + qz.items.length + ' · ETA ' + eta + '</div>' +
        '</div>' +
        '<div class="fs-actions">' +
          '<button class="fs-btn ' + (state.autoRead ? "active" : "") + '" onclick="MS.toggleAutoRead()" title="Auto-Read Audio">🔊</button>' +
          '<button class="fs-btn ' + (lang === "bi" ? "active" : "") + '" onclick="MS.cycleLang()" title="Language (L)">' + langLbl + '</button>' +
          '<button class="fs-btn ' + (store.prefs.autoAdvance ? "active" : "") + '" onclick="MS.toggleAutoAdv()" title="Auto-advance"><span class="fs-lbl">Auto</span></button>' +
          '<button class="fs-btn" onclick="MS.openQuickControls()" title="Theme & Text size" aria-label="Theme & display">' + (tObj ? tObj.icon : "☀") + '</button>' +
          '<button class="fs-btn ' + (bm ? "active" : "") + '" onclick="MS.toggleBm(\'' + item.q.id + '\')" title="Bookmark (S)" aria-label="Bookmark">' + (bm ? "★" : "☆") + '</button>' +
          (canFullscreen() ? '<button class="fs-btn ' + (fsActive ? "active" : "") + '" onclick="MS.toggleFullscreen()" title="Fullscreen (F)" aria-label="Toggle fullscreen">' + fsIconSvg(fsActive) + '</button>' : '') +
        '</div>' +
      '</div>' +
      '<div class="pbar sm" style="margin-top:8px"><i style="width:' + pct + '%"></i></div>' +
    '</div>' +
    '<div class="quiz-wrap">' +
      '<section class="card">' +
        '<div class="row between"><span class="badge">' + esc(cleanName(item.q.subjectName)) + '</span>' +
        '<div class="row" style="gap:6px">' + speechBtnHtml("qz_p_" + item.q.id, item.q.prompt, "🔊 Read") +
        (item.q.lvl ? '<span class="small muted bold">' + esc(item.q.lvl.toUpperCase()) + '</span>' : '') + '</div></div>' +
        '<div class="q-prompt">' + renderPromptHtml(item.q) + '</div>' +
        '<div class="opt-grid ' + (shortOpts ? "two-col" : "") + '">' +
        item.options.map((opt, oi) => {
          let cls = "opt";
          if (item.answered) {
            if (oi === item.correctIdx) cls += " correct";
            else if (oi === item.chosenIdx) cls += " wrong";
          }
          return '<button class="' + cls + '" ' + (item.answered ? "disabled" : "") + ' onclick="MS.answerQuiz(' + oi + ')">' +
            '<span class="letter">' + String.fromCharCode(65 + oi) + '</span><span>' + esc(opt) + '</span></button>';
        }).join("") +
        '</div>' +
        (isWrong ? '<div style="margin-top:12px"><div class="small bold muted" style="margin-bottom:6px">Why did you miss it?</div><div class="chips wrap">' +
          WRONG_REASONS.map((r) => '<button class="chip bad ' + (store.wrongReasons[item.q.id] === r.key ? "active" : "") + '" onclick="MS.tagWrong(\'' + item.q.id + '\',\'' + r.key + '\')">' + r.label + '</button>').join("") +
          '</div></div>' : '') +
        (item.answered ? '<div class="exp-box ' + (isWrong ? "bad" : "ok") + '"><div class="row between" style="margin-bottom:6px"><strong>Explanation</strong>' +
          speechBtnHtml("qz_e_" + item.q.id, item.q.correctOpt + ". " + (item.q.explanation || item.q.detail || ""), "🔊 Explain") +
          '</div>' + renderExpHtml(item.q) + '</div>' + renderMnemonicBannerHtml(item.q.id) : '') +
      '</section>' +
      '<div class="action-bar">' +
        '<button class="btn grow" ' + (qz.index === 0 ? "disabled" : "") + ' onclick="MS.prevQuiz()">‹ Prev</button>' +
        '<button class="btn primary grow" onclick="MS.nextQuiz()">' +
          (qz.index + 1 >= qz.items.length ? (item.answered ? "Finish ✓" : "Skip & Finish") : (item.answered ? "Next ›" : "Skip ›")) +
        '</button>' +
      '</div>' +
      '<div class="kbd-hints">' +
        '<span><kbd>1</kbd>–<kbd>4</kbd> Option</span>' +
        '<span><kbd>←</kbd> <kbd>→</kbd> Prev / Next</span>' +
        '<span><kbd>S</kbd> Save</span>' +
        '<span><kbd>L</kbd> Lang</span>' +
        (canFullscreen() ? '<span><kbd>F</kbd> Fullscreen</span>' : '') +
      '</div>' +
    '</div>';
    return html;
  }

  function computeWeakChaptersWeb(wrongQuestions) {
    const counts = new Map();
    (wrongQuestions || []).forEach((q) => {
      if (!q) return;
      const key = q.subjectIndex + ":" + q.chapterIndex;
      if (!counts.has(key)) {
        const sj = bank.subjects[q.subjectIndex];
        const ch = sj && sj.chapters[q.chapterIndex];
        counts.set(key, {
          subjectIndex: q.subjectIndex,
          chapterIndex: q.chapterIndex,
          subjectName: sj ? cleanName(sj.name) : cleanName(q.subjectName || ""),
          chapterName: ch ? cleanName(ch.name) : cleanName(q.chapterName || ""),
          chapterNameEn: (ch && ch.nameEn) || "",
          wrongCount: 0,
        });
      }
      counts.get(key).wrongCount++;
    });
    return Array.from(counts.values())
      .sort((a, b) => b.wrongCount - a.wrongCount)
      .slice(0, 3);
  }

  function buildOrderedChaptersWithGroupWeb(subj) {
    const nonEmpty = (subj.chapters || []).map((ch) => {
      const qs = (bank.byChapter[subj.index] && bank.byChapter[subj.index][ch.index]) || [];
      return qs.length ? { ch, qs } : null;
    }).filter(Boolean);
    if (!nonEmpty.length) return [];
    const groups = resolveSubjectGroupsWeb(subj, nonEmpty, (e) => e.ch.index, (e) => e.qs, (e) => e.ch.name);
    const out = [];
    groups.forEach((grp) => {
      grp.items.forEach(({ ch, qs }) => {
        out.push({ ch, groupLabel: grp.titleHi, qs });
      });
    });
    return out;
  }

  function resolveNextSuggestionWeb(res) {
    if (!res) return null;
    const lang = store.prefs.lang || "bi";
    // 1) Explicit level-based progression
    if (res.levelId) {
      const world = res.worldId
        ? bank.worlds.find((w) => w.id === res.worldId)
        : bank.worlds.find((w) => w.levels.some((l) => l.id === res.levelId));
      if (world) {
        const idx = world.levels.findIndex((l) => l.id === res.levelId);
        if (idx >= 0) {
          const nextLvl = world.levels[idx + 1];
          if (nextLvl && nextLvl.questions.length) {
            return {
              eyebrow: "Next Level",
              title: nextLvl.chapterTitle,
              subtitle: world.title + (nextLvl.divider ? " · " + nextLvl.divider : "") + " · Level " + nextLvl.levelNumber + " · " + nextLvl.questions.length + " Q",
              subjectIndex: world.subjectIndex,
              chapterIndex: nextLvl.chapterIndex,
              worldId: world.id,
              levelId: nextLvl.id,
              levelNumber: nextLvl.levelNumber,
              questions: nextLvl.questions,
            };
          }
          const sameWorlds = bank.worlds.filter((w) => w.isPyqVault === world.isPyqVault && w.levels.length);
          const wPos = sameWorlds.findIndex((w) => w.id === world.id);
          const nw = sameWorlds[wPos + 1];
          const firstLvl = nw && nw.levels[0];
          if (nw && firstLvl && firstLvl.questions.length) {
            return {
              eyebrow: "Next Subject",
              title: firstLvl.chapterTitle,
              subtitle: nw.title + " · Level " + firstLvl.levelNumber + " · " + firstLvl.questions.length + " Q",
              subjectIndex: nw.subjectIndex,
              chapterIndex: firstLvl.chapterIndex,
              worldId: nw.id,
              levelId: firstLvl.id,
              levelNumber: firstLvl.levelNumber,
              questions: firstLvl.questions,
            };
          }
        }
      }
    }

    // 2) Dominant chapter progression following grouped study order
    const qsList = (res.items || []).map((it) => it.q).filter(Boolean);
    if (!qsList.length) return null;
    const counts = new Map();
    qsList.forEach((q) => {
      const k = q.subjectIndex + ":" + q.chapterIndex;
      if (!counts.has(k)) counts.set(k, { si: q.subjectIndex, ci: q.chapterIndex, n: 0 });
      counts.get(k).n++;
    });
    const dom = Array.from(counts.values()).sort((a, b) => b.n - a.n)[0];
    const subj = dom && bank.subjects[dom.si];
    if (!subj) return null;

    const ordered = buildOrderedChaptersWithGroupWeb(subj);
    const pos = ordered.findIndex((x) => x.ch.index === dom.ci);
    if (pos >= 0 && pos + 1 < ordered.length) {
      const nxt = ordered[pos + 1];
      const chTitle = (lang === "en" && nxt.ch.nameEn) ? nxt.ch.nameEn : cleanName(nxt.ch.name);
      const sLbl = (lang === "en" && subj.nameEn) ? subj.nameEn : cleanName(subj.name);
      return {
        eyebrow: "Next Chapter",
        title: chTitle,
        subtitle: sLbl + (nxt.groupLabel && nxt.groupLabel.toLowerCase() !== sLbl.toLowerCase() ? " · " + nxt.groupLabel : "") + " · " + nxt.qs.length + " Q",
        subjectIndex: subj.index,
        chapterIndex: nxt.ch.index,
        worldId: null,
        levelId: null,
        questions: nxt.qs,
      };
    }

    // 3) End of subject -> next subject's first chapter
    const sameSubjs = bank.subjects.filter((s) => s.isPyqVault === subj.isPyqVault && s.questionCount > 0);
    const sPos = sameSubjs.findIndex((s) => s.index === subj.index);
    const nextSubj = sPos >= 0 ? sameSubjs[sPos + 1] : null;
    if (nextSubj) {
      const firstEntry = buildOrderedChaptersWithGroupWeb(nextSubj)[0];
      if (firstEntry) {
        const chTitle = (lang === "en" && firstEntry.ch.nameEn) ? firstEntry.ch.nameEn : cleanName(firstEntry.ch.name);
        const sLbl = (lang === "en" && nextSubj.nameEn) ? nextSubj.nameEn : cleanName(nextSubj.name);
        return {
          eyebrow: "Next Subject",
          title: chTitle,
          subtitle: sLbl + (firstEntry.groupLabel && firstEntry.groupLabel.toLowerCase() !== sLbl.toLowerCase() ? " · " + firstEntry.groupLabel : "") + " · " + firstEntry.qs.length + " Q",
          subjectIndex: nextSubj.index,
          chapterIndex: firstEntry.ch.index,
          worldId: null,
          levelId: null,
          questions: firstEntry.qs,
        };
      }
    }
    return null;
  }

  function resolveTopicCompletionPushWeb(res) {
    if (!res) return null;
    const lang = store.prefs.lang || "bi";
    const qsList = (res.items || []).map((it) => it.q).filter(Boolean);
    if (!qsList.length) return null;

    const counts = new Map();
    qsList.forEach((q) => {
      const k = q.subjectIndex + ":" + q.chapterIndex;
      if (!counts.has(k)) counts.set(k, { si: q.subjectIndex, ci: q.chapterIndex, n: 0 });
      counts.get(k).n++;
    });
    const dom = Array.from(counts.values()).sort((a, b) => b.n - a.n)[0];
    const subj = dom && bank.subjects[dom.si];
    if (!subj) return null;
    const ch = (subj.chapters || [])[dom.ci];
    if (!ch) return null;

    const allChQs = dedupQs((bank.byChapter[subj.index] && bank.byChapter[subj.index][ch.index]) || []);
    if (!allChQs.length) return null;
    const remChQs = allChQs.filter((q) => !store.att[q.id]);
    const chSolved = allChQs.length - remChQs.length;
    const chPct = Math.max(0, Math.min(100, Math.round((chSolved * 100) / allChQs.length)));

    const nonEmpty = (subj.chapters || []).map((itemCh) => {
      const qs = dedupQs((bank.byChapter[subj.index] && bank.byChapter[subj.index][itemCh.index]) || []);
      return qs.length ? { ch: itemCh, qs } : null;
    }).filter(Boolean);
    const groups = resolveSubjectGroupsWeb(subj, nonEmpty, (e) => e.ch.index, (e) => e.qs, (e) => e.ch.name);
    const parentGroup = groups.find((grp) => grp.items.some((it) => it.ch.index === ch.index)) || null;
    const groupAllQs = dedupQs(parentGroup ? parentGroup.questions : allChQs);
    const remGrpQs = groupAllQs.filter((q) => !store.att[q.id]);
    const grpSolved = groupAllQs.length - remGrpQs.length;
    const grpPct = groupAllQs.length ? Math.max(0, Math.min(100, Math.round((grpSolved * 100) / groupAllQs.length))) : chPct;
    const grpTotalChapters = parentGroup ? parentGroup.items.length : 1;
    const grpRemainingChapters = parentGroup
      ? parentGroup.items.filter((it) => it.qs.some((q) => !store.att[q.id])).length
      : (remChQs.length ? 1 : 0);

    if (!remChQs.length && !remGrpQs.length) return null;

    const chTitle = (lang === "en" && ch.nameEn) ? ch.nameEn : cleanName(ch.name);
    const subjTitle = (lang === "en" && subj.nameEn) ? subj.nameEn : cleanName(subj.name);
    const grpTitle = parentGroup
      ? ((lang === "en" && parentGroup.titleEn) ? parentGroup.titleEn : parentGroup.titleHi) || subjTitle
      : subjTitle;

    return {
      subjectIndex: subj.index,
      chapterIndex: ch.index,
      chapterTitle: chTitle,
      subjectTitle: subjTitle,
      chapterSolved: chSolved,
      chapterTotal: allChQs.length,
      chapterPct: chPct,
      remainingChapterQuestions: remChQs,
      groupTitle: grpTitle,
      groupSolved: grpSolved,
      groupTotal: groupAllQs.length,
      groupPct: grpPct,
      groupTotalChapters: grpTotalChapters,
      groupRemainingChapters: grpRemainingChapters,
      remainingGroupQuestions: remGrpQs,
    };
  }

  function renderQuizEnd() {
    const res = state.quizResult;
    if (!res) { goTab("home"); return ""; }
    const starStr = "★".repeat(res.stars) + "☆".repeat(3 - res.stars);
    const isLowScore = res.pct < 60 && res.wrongCount > 0;
    const push = resolveTopicCompletionPushWeb(res);
    const nextSug = resolveNextSuggestionWeb(res);
    const weakRefs = computeWeakChaptersWeb(res.wrongQuestions);
    const topWeak = weakRefs[0] || null;
    const lang = store.prefs.lang || "bi";
    const prefCount = store.prefs.quizCount || 0;

    let html = '<section class="card" style="text-align:center">' +
      '<div class="muted small bold" style="margin-bottom:4px">' + esc(res.title || "Practice Complete") + '</div>' +
      '<div class="stars" style="font-size:2rem">' + starStr + '</div>' +
      '<div class="big-num" style="margin:6px 0">' + res.correct + ' / ' + res.total + ' (' + res.pct + '%)</div>' +
      '<div class="muted">' + res.wrongCount + ' wrong · ' + res.skipped + ' skipped · ' + formatEta(res.elapsedSec) + '</div>' +
    '</section>';

    if (isLowScore) {
      html += '<section class="end-low-banner">' +
        '<div class="small bold" style="color:var(--ink)">Review weak spots first, or move ahead to the next chapter when ready.</div>' +
        '<button class="btn danger full" onclick="MS.practiceQuizMistakes()">Retry Wrong (' + res.wrongCount + ')</button>' +
      '</section>';
    }

    if (push) {
      const chLeft = push.remainingChapterQuestions.length;
      const grpLeft = push.remainingGroupQuestions.length;
      const showGrp = push.groupTotalChapters > 1 || push.groupTotal > push.chapterTotal;
      const chNudge = !chLeft
        ? (lang === "en"
          ? "Chapter 100% done! " + push.groupRemainingChapters + " chapter(s) left in " + push.groupTitle + "."
          : "यह चैप्टर 100% पूरा हो गया! " + push.groupTitle + " में अभी " + push.groupRemainingChapters + " चैप्टर बचे हैं।")
        : (lang === "en"
          ? (push.chapterPct >= 65
            ? "Almost done! Only " + chLeft + " Q" + (chLeft === 1 ? "" : "s") + " left in this chapter."
            : chLeft + " Q" + (chLeft === 1 ? "" : "s") + " left — keep going to finish this chapter!")
          : (push.chapterPct >= 65
            ? "बस थोड़ा और करो! सिर्फ " + chLeft + " सवाल बाकी — यह चैप्टर खत्म हो जाएगा!"
            : chLeft + " सवाल बचे हैं — थोड़ा और करो, यह चैप्टर खत्म हो जाएगा!"));
      const chBatch = (prefCount > 0 && chLeft > prefCount) ? prefCount : chLeft;
      const chBtnLbl = (prefCount > 0 && chLeft > prefCount)
        ? "Start Remaining (" + chBatch + " of " + chLeft + " left) →"
        : "Start Remaining (" + chLeft + ") →";
      const grpBatch = (prefCount > 0 && grpLeft > prefCount) ? prefCount : grpLeft;
      const grpBtnLbl = (prefCount > 0 && grpLeft > prefCount)
        ? "Finish Group (" + grpBatch + " of " + grpLeft + " Q) →"
        : "Finish Group (" + grpLeft + " Q) →";

      html += '<section class="end-push-card">' +
        '<span class="end-eyebrow">' + (chLeft > 0 ? "Momentum · Keep Going" : "Group Momentum · Almost Done") + '</span>' +
        '<div class="end-push-head">' +
          '<strong style="font-size:1rem;color:var(--ink)">' + esc(push.chapterTitle) + '</strong>' +
          '<span class="small bold" style="color:' + (chLeft ? 'var(--accent)' : 'var(--ok-line)') + '">' + push.chapterSolved + '/' + push.chapterTotal + ' (' + push.chapterPct + '%)</span>' +
        '</div>' +
        '<div class="end-push-bar"><div class="end-push-fill' + (chLeft ? '' : ' done') + '" style="width:' + push.chapterPct + '%"></div></div>' +
        '<div class="small bold" style="color:var(--ink)">' + esc(chNudge) + '</div>' +
        (chLeft > 0 ? '<button class="btn primary full" onclick="MS.startRemainingChapter()">' + esc(chBtnLbl) + '</button>' : '') +
        (showGrp ? (
          '<div class="end-push-grp">' +
            '<div class="end-push-head">' +
              '<span class="small bold" style="color:var(--ink)">' + esc(push.groupTitle) + ' · ' + push.groupRemainingChapters + '/' + push.groupTotalChapters + ' ch left</span>' +
              '<span class="small bold muted">' + push.groupSolved + '/' + push.groupTotal + ' · ' + push.groupPct + '%</span>' +
            '</div>' +
            '<div class="end-push-bar sm"><div class="end-push-fill" style="width:' + push.groupPct + '%"></div></div>' +
            (grpLeft > 0 ? '<button class="btn sm full" onclick="MS.startRemainingGroup()">' + esc(grpBtnLbl) + '</button>' : '') +
          '</div>'
        ) : '') +
      '</section>';
    }

    if (nextSug) {
      html += '<section class="end-next-card">' +
        '<span class="end-eyebrow">Up Next · ' + esc(nextSug.eyebrow) + '</span>' +
        '<strong style="font-size:1.1rem;color:var(--ink)">' + esc(nextSug.title) + '</strong>' +
        '<span class="muted small">' + esc(nextSug.subtitle) + '</span>' +
        '<div class="row" style="margin-top:4px">' +
          '<button class="btn sm grow" onclick="MS.readNextSuggestion()">Read</button>' +
          '<button class="btn primary sm grow" style="flex:1.5" onclick="MS.startNextSuggestion()">Start Next →</button>' +
        '</div>' +
      '</section>';
    }

    if (weakRefs.length) {
      html += '<section class="end-weak-card">' +
        '<span class="small bold muted">Weak Chapters</span>' +
        weakRefs.map((w) => {
          const chLbl = (lang === "en" && w.chapterNameEn) ? w.chapterNameEn : w.chapterName;
          return '<div class="end-weak-row">' +
            '<div class="col grow">' +
              '<strong style="font-size:0.95rem">' + esc(chLbl) + '</strong>' +
              '<span class="muted small">' + esc(w.subjectName) + '</span>' +
            '</div>' +
            '<span class="end-weak-cnt">' + w.wrongCount + ' wrong</span>' +
          '</div>';
        }).join("") +
        (topWeak ? '<div class="row" style="margin-top:4px">' +
          '<button class="btn sm grow" onclick="MS.readWeakChapter(' + topWeak.subjectIndex + ',' + topWeak.chapterIndex + ')">Read This Chapter →</button>' +
          '<button class="btn sm grow" onclick="MS.practiceWeakChapter(' + topWeak.subjectIndex + ',' + topWeak.chapterIndex + ')">Practice Weakest →</button>' +
        '</div>' : '') +
      '</section>';
    }

    html += '<section class="card tight">' +
      '<button class="btn full" onclick="MS.toggleQuizReview()">' +
        (state.quizShowReview ? "Hide Answer Review ▲" : "Review Answers (" + res.items.length + ") ▼") +
      '</button>' +
      '<div class="row" style="margin-top:10px">' +
        (!isLowScore && res.wrongCount > 0 ? '<button class="btn danger grow" onclick="MS.practiceQuizMistakes()">Retry Wrong (' + res.wrongCount + ')</button>' : '') +
        '<button class="btn grow" onclick="MS.replayQuiz()">Play Again ↺</button>' +
      '</div>' +
      '<button class="btn full" style="margin-top:10px" onclick="MS.goTab(\'home\')">Go Home</button>' +
    '</section>';

    if (state.quizShowReview) {
      res.items.forEach((it, idx) => {
        const ok = it.answered && it.chosenIdx === it.correctIdx;
        const rKey = store.wrongReasons[it.q.id];
        const rObj = WRONG_REASONS.find((r) => r.key === rKey);
        html += '<section class="card tight">' +
          '<div class="row between"><span class="badge ' + (ok ? "ok" : "bad") + '">Q' + (idx + 1) + (ok ? " ✓" : it.answered ? " ✕" : " Skip") + '</span>' +
          (rObj ? '<span class="small bold muted">' + rObj.label + '</span>' : '') + '</div>' +
          '<div class="q-prompt" style="font-size:0.98rem;margin:6px 0">' + esc(it.q.prompt) + '</div>' +
          '<div class="small bold" style="color:var(--ok-line)">Correct: ' + esc(it.q.correctOpt) + '</div>' +
          (it.answered && !ok ? '<div class="small bold" style="color:var(--bad-line)">Your answer: ' + esc(it.options[it.chosenIdx]) + '</div>' : '') +
        '</section>';
      });
    }
    return html;
  }

  function renderMockExam() {
    const mk = state.mock;
    if (!mk) { goTab("test"); return ""; }
    const item = mk.items[mk.index];
    const m = Math.floor(Math.max(0, mk.remainSec) / 60);
    const s = String(Math.max(0, mk.remainSec) % 60).padStart(2, "0");
    const pf = mk.palFilter || "all";
    const ps = mk.palSubj != null ? mk.palSubj : -1;
    const lang = store.prefs.lang || "bi";
    const langLbl = lang === "en" ? "EN" : lang === "bi" ? "HI+EN" : "HI";
    const fsActive = isFullscreen();
    const shortOpts = item.options.length === 4 && item.options.every((o) => String(o || "").length <= 54);

    let ansOnlyCnt = 0, ansMarkCnt = 0, markOnlyCnt = 0, leftCnt = 0, unseenCnt = 0;
    const distinctSubjs = [];
    const seenSubjs = new Set();
    mk.items.forEach((it) => {
      const a = it.chosenIdx != null;
      const mkd = !!it.marked;
      const vis = !!it.visited;
      if (a && mkd) ansMarkCnt++;
      else if (a) ansOnlyCnt++;
      else if (mkd) markOnlyCnt++;
      else if (vis) leftCnt++;
      else unseenCnt++;
      const si = it.q.subjectIndex;
      if (!seenSubjs.has(si)) {
        seenSubjs.add(si);
        distinctSubjs.push([si, cleanName(it.q.subjectName)]);
      }
    });
    const totalAns = ansOnlyCnt + ansMarkCnt;

    const filteredPal = mk.items.map((it, idx) => ({ it, idx })).filter(({ it }) => {
      const subjOk = ps < 0 || it.q.subjectIndex === ps;
      const a = it.chosenIdx != null;
      const mkd = !!it.marked;
      const vis = !!it.visited;
      let stOk = true;
      if (pf === "ans") stOk = a && !mkd;
      else if (pf === "ans_mark") stOk = a && mkd;
      else if (pf === "mark") stOk = !a && mkd;
      else if (pf === "left") stOk = vis && !a && !mkd;
      else if (pf === "unseen") stOk = !vis && !a && !mkd;
      return subjOk && stOk;
    });

    return '<div class="fs-bar">' +
      '<div class="fs-row">' +
        '<button class="fs-btn" onclick="MS.confirmExitMock()" aria-label="Exit mock">‹</button>' +
        '<div class="fs-meta">' +
          '<div class="fs-title">' + esc(mk.title || "Timed Mock") + '</div>' +
          '<div class="fs-sub">Q ' + (mk.index + 1) + ' / ' + mk.items.length + ' · ' + totalAns + ' answered</div>' +
        '</div>' +
        '<div class="fs-actions">' +
          '<span class="badge ' + (mk.remainSec <= 300 ? "urgent" : "") + '" id="mockTimer">⏱ ' + m + ':' + s + '</span>' +
          '<button class="fs-btn ' + (lang === "bi" ? "active" : "") + '" onclick="MS.cycleLang()" title="Language (L)">' + langLbl + '</button>' +
          (canFullscreen() ? '<button class="fs-btn ' + (fsActive ? "active" : "") + '" onclick="MS.toggleFullscreen()" title="Fullscreen (F)" aria-label="Toggle fullscreen">' + fsIconSvg(fsActive) + '</button>' : '') +
          '<button class="btn danger sm" style="min-height:48px" onclick="MS.confirmSubmitMock()">Submit</button>' +
        '</div>' +
      '</div>' +
    '</div>' +
    '<div class="mock-layout">' +
      '<div class="mock-main">' +
        '<section class="card">' +
          '<div class="row between"><span class="badge">' + esc(cleanName(item.q.subjectName)) + '</span>' +
          '<button class="chip ' + (item.marked ? "active" : "") + '" onclick="MS.toggleMockMark()">' + (item.marked ? "Marked" : "Mark Review") + '</button></div>' +
          '<div class="q-prompt">' + renderPromptHtml(item.q) + '</div>' +
          '<div class="opt-grid ' + (shortOpts ? "two-col" : "") + '">' +
          item.options.map((opt, oi) => '<button class="opt ' + (item.chosenIdx === oi ? "selected" : "") + '" onclick="MS.pickMockOpt(' + oi + ')">' +
            '<span class="letter">' + String.fromCharCode(65 + oi) + '</span><span>' + esc(opt) + '</span></button>').join("") +
          '</div>' +
          '<div class="row" style="margin-top:12px"><button class="btn sm" onclick="MS.clearMockOpt()" ' + (item.chosenIdx == null ? "disabled" : "") + '>Clear Response</button></div>' +
        '</section>' +
        '<div class="action-bar">' +
          '<button class="btn grow" ' + (mk.index === 0 ? "disabled" : "") + ' onclick="MS.jumpMock(' + (mk.index - 1) + ')">‹ Prev</button>' +
          '<button class="btn grow" onclick="MS.markAndNextMock()">Mark+Next</button>' +
          '<button class="btn primary grow" onclick="' + (mk.index + 1 >= mk.items.length ? "MS.confirmSubmitMock()" : "MS.jumpMock(" + (mk.index + 1) + ")") + '">' +
            (mk.index + 1 >= mk.items.length ? "Submit ✓" : "Save & Next ›") +
          '</button>' +
        '</div>' +
        '<div class="kbd-hints">' +
          '<span><kbd>1</kbd>–<kbd>4</kbd> Pick</span>' +
          '<span><kbd>←</kbd> <kbd>→</kbd> Prev / Next</span>' +
          '<span><kbd>M</kbd> Mark</span>' +
          '<span><kbd>L</kbd> Lang</span>' +
          (canFullscreen() ? '<span><kbd>F</kbd> Fullscreen</span>' : '') +
        '</div>' +
      '</div>' +
      '<aside class="mock-side card tight" aria-label="Question palette">' +
        '<div class="row between" style="margin-bottom:8px"><strong class="small">Question Palette</strong><span class="small muted">' + totalAns + '/' + mk.items.length + '</span></div>' +
        '<div class="chips wrap" style="margin-bottom:6px">' +
          [
            ["all", "All (" + mk.items.length + ")"],
            ["ans", "Ans (" + ansOnlyCnt + ")"],
            ["ans_mark", "A+M (" + ansMarkCnt + ")"],
            ["mark", "Mark (" + markOnlyCnt + ")"],
            ["left", "Left (" + leftCnt + ")"],
            ["unseen", "New (" + unseenCnt + ")"],
          ].map(([k, l]) => '<button class="chip ' + (pf === k ? "active" : "") + '" onclick="MS.setPalFilter(\'' + k + '\')">' + l + '</button>').join("") +
        '</div>' +
        (distinctSubjs.length > 1 ? '<div class="chips" style="margin-bottom:6px">' +
          '<button class="chip ' + (ps < 0 ? "active" : "") + '" onclick="MS.setMockPalSubj(-1)">All Subj</button>' +
          distinctSubjs.map(([si, lbl]) => '<button class="chip ' + (ps === si ? "active" : "") + '" onclick="MS.setMockPalSubj(' + si + ')">' + esc(lbl.slice(0, 14)) + '</button>').join("") +
          '</div>' : '') +
        '<div class="row small bold" style="gap:10px;margin-bottom:6px">' +
          '<span style="color:var(--ok-line)">● Ans</span>' +
          '<span style="color:#8b5cf6">● A+M</span>' +
          '<span style="color:var(--gold)">● Mark</span>' +
          '<span style="color:var(--bad-line)">● Left</span>' +
          '<span class="muted">○ New</span>' +
        '</div>' +
        '<div class="pal-grid">' +
          filteredPal.map(({ it, idx }) => {
            let cls = "pal-btn";
            if (idx === mk.index) cls += " cur";
            if (it.marked && it.chosenIdx != null) cls += " mark-ans";
            else if (it.marked) cls += " mark";
            else if (it.chosenIdx != null) cls += " ans";
            else if (it.visited) cls += " miss";
            return '<button class="' + cls + '" onclick="MS.jumpMock(' + idx + ')">' + (idx + 1) + '</button>';
          }).join("") +
        '</div>' +
      '</aside>' +
    '</div>';
  }

  function renderMockReport() {
    const r = state.mockReport;
    if (!r) { goTab("test"); return ""; }
    const wrongCount = (r.wrongIds || []).length;
    const cutoff = r.cutoff || computeCutoffPredictionWeb(r.netScore || 0, r.total || 1);
    const sm = r.speedMatrix || { fastOk: 0, steadyOk: 0, hastyBad: 0, timeSink: 0 };
    const rf = state.mockReportFilter || "all";

    let html = '<section class="card">' +
      '<div class="kicker">Mock Report</div>' +
      '<div class="big-num">' + r.netScore + ' / ' + r.total + '</div>' +
      '<div class="grid-3" style="margin-top:14px">' +
        '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Accuracy</div><strong>' + r.accuracy + '%</strong></div>' +
        '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Avg Pace</div><strong>' + r.avgPaceSec + 's/Q</strong></div>' +
        '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Time</div><strong>' + formatEta(r.elapsedSec) + '</strong></div>' +
      '</div>' +
      '<div class="row" style="margin-top:14px">' +
        '<span class="badge ok">✓ ' + r.correct + '</span><span class="badge bad">✕ ' + r.wrong + '</span><span class="badge">Skip ' + r.skipped + '</span>' +
      '</div>' +
      '<div class="row" style="margin-top:14px">' +
        (wrongCount > 0 ? '<button class="btn danger grow" onclick="MS.practiceReportMistakes()">Practice Mistakes (' + wrongCount + ')</button>' : '') +
        '<button class="btn primary grow" onclick="MS.goTab(\'test\')">New Mock</button>' +
      '</div></section>' +

      '<section class="card">' +
        '<div class="row between" style="margin-bottom:8px"><strong>Cutoff &amp; Percentile Predictor</strong><span class="badge gold">Est. ' + cutoff.percentile + ' %ile</span></div>' +
        '<div class="small bold" style="margin-bottom:10px;color:' + (cutoff.cats[0].cleared ? "var(--ok-line)" : "var(--gold)") + '">' + esc(cutoff.verdict) + '</div>' +
        '<div class="chips wrap" style="margin:0">' +
          cutoff.cats.map((c) => '<span class="badge ' + (c.cleared ? "ok" : "bad") + '">' + c.key + ' ' + c.target + ' (' + (c.diff >= 0 ? "+" : "") + c.diff + ')</span>').join("") +
        '</div>' +
      '</section>' +

      '<section class="card">' +
        '<strong style="display:block;margin-bottom:10px">Speed Matrix</strong>' +
        '<div class="grid-2" style="margin:0">' +
          '<div class="card tight" style="margin:0;border-color:var(--ok-line)"><div class="small bold" style="color:var(--ok-line)">Fast ✓ (≤8s)</div><strong>' + sm.fastOk + ' Qs</strong></div>' +
          '<div class="card tight" style="margin:0"><div class="small bold" style="color:var(--accent)">Steady ✓</div><strong>' + sm.steadyOk + ' Qs</strong></div>' +
          '<div class="card tight" style="margin:0;border-color:var(--bad-line)"><div class="small bold" style="color:var(--bad-line)">Hasty ✕ (≤8s)</div><strong>' + sm.hastyBad + ' Qs</strong></div>' +
          '<div class="card tight" style="margin:0;border-color:var(--gold)"><div class="small bold" style="color:var(--gold)">Time Sink (&gt;35s)</div><strong>' + sm.timeSink + ' Qs</strong></div>' +
        '</div>' +
      '</section>' +

      '<section class="card"><strong style="display:block;margin-bottom:10px">Subject Breakdown</strong>' +
      Object.keys(r.bySubj).map((sName) => {
        const b = r.bySubj[sName];
        const pct = b.total ? Math.round((b.ok * 100) / b.total) : 0;
        return '<div style="margin-bottom:10px"><div class="row between"><span class="bold small">' + esc(sName) + '</span><span class="small muted">' + b.ok + '/' + b.total + ' (' + pct + '%)</span></div>' +
          '<div class="pbar sm" style="margin-top:4px"><i style="width:' + pct + '%"></i></div></div>';
      }).join("") +
      '<div class="row" style="margin-top:10px">' +
        '<button class="btn grow" onclick="MS.toggleReportReview()">' + (state.mockReportShowReview ? "Hide Answer Review ▲" : "Review Answers ▼") + '</button>' +
        '<button class="btn grow" onclick="MS.goRoute(\'study_plan\')">Study Plan ›</button>' +
      '</div></section>';

    if (state.mockReportShowReview && Array.isArray(r.items)) {
      const revList = r.items.map((it, idx) => ({ it, idx })).filter(({ it }) => {
        if (rf === "wrong") return it.chosenIdx != null && it.chosenIdx !== it.correctIdx;
        if (rf === "skip") return it.chosenIdx == null;
        if (rf === "ok") return it.chosenIdx === it.correctIdx;
        return true;
      });
      html += '<div class="chips">' +
        [["all", "All (" + r.items.length + ")"], ["wrong", "Wrong (" + r.wrong + ")"], ["skip", "Skip (" + r.skipped + ")"], ["ok", "Correct (" + r.correct + ")"]]
          .map(([k, l]) => '<button class="chip ' + (rf === k ? "active" : "") + '" onclick="MS.setReportFilter(\'' + k + '\')">' + l + '</button>').join("") +
      '</div>';
      revList.forEach(({ it, idx }) => {
        const q = bank.byId[it.qid];
        if (!q) return;
        const ok = it.chosenIdx === it.correctIdx;
        const tLbl = it.timeMs > 0 ? " · " + Math.round(it.timeMs / 1000) + "s" : "";
        html += '<section class="card tight">' +
          '<span class="badge ' + (ok ? "ok" : it.chosenIdx == null ? "" : "bad") + '">Q' + (idx + 1) + (ok ? " ✓" : it.chosenIdx == null ? " Skip" : " ✕") + tLbl + '</span>' +
          '<div class="q-prompt" style="font-size:0.96rem;margin:6px 0">' + esc(q.prompt) + '</div>' +
          '<div class="small bold" style="color:var(--ok-line)">Correct: ' + esc(q.correctOpt) + '</div>' +
          (it.chosenIdx != null && !ok && Array.isArray(it.options) && it.options[it.chosenIdx]
            ? '<div class="small bold" style="color:var(--bad-line)">Your answer: ' + esc(it.options[it.chosenIdx]) + '</div>' : '') +
        '</section>';
      });
    }
    return html;
  }

  function renderAnalytics() {
    const st = computeStats();
    const days = [];
    let maxVal = 1;
    for (let i = 6; i >= 0; i--) {
      const k = todayKey(-i);
      const v = dailyCountForKey(k);
      if (v > maxVal) maxVal = v;
      days.push({ lbl: k.slice(5), val: v });
    }
    const core = bank.subjects.filter((s) => !s.isPyqVault);
    const weakChaps = [];
    core.forEach((s) => {
      s.chapters.forEach((ch) => {
        const qs = (bank.byChapter[s.index] && bank.byChapter[s.index][ch.index]) || [];
        const wc = qs.filter((q) => qStatus(q.id) === "wrong").length;
        if (wc > 0) weakChaps.push({ si: s.index, ci: ch.index, sName: cleanName(s.name), cName: cleanName(ch.name), wc });
      });
    });
    weakChaps.sort((a, b) => b.wc - a.wc);

    let timedCnt = 0, timedSumMs = 0, fastCnt = 0, slowCnt = 0;
    Object.keys(store.att).forEach((id) => {
      const a = store.att[id];
      const ms = a && Number(a.ms || 0);
      if (ms > 0) {
        timedCnt++;
        timedSumMs += ms;
        if (ms <= 8000) fastCnt++;
        if (ms > 35000) slowCnt++;
      }
    });
    const avgSec = timedCnt > 0 ? Math.round(timedSumMs / timedCnt / 1000) : 0;

    const rCounts = WRONG_REASONS.map((r) => ({
      key: r.key, label: r.label,
      cnt: Object.keys(store.wrongReasons).filter((qid) => store.wrongReasons[qid] === r.key).length,
    }));
    const hasReasons = rCounts.some((x) => x.cnt > 0);

    return '<div class="grid-3">' +
      '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Solved</div><div class="big-num" style="font-size:1.35rem">' + Object.keys(store.att).length + '</div></div>' +
      '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Accuracy</div><div class="big-num" style="font-size:1.35rem">' + st.accuracy + '%</div></div>' +
      '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Mistakes</div><div class="big-num" style="font-size:1.35rem">' + st.mistakes.length + '</div></div>' +
      '</div>' +
      '<section class="card"><strong>Speed &amp; Pace Diagnostics</strong>' +
        '<div class="grid-3" style="margin:10px 0 0">' +
          '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Avg Pace</div><strong>' + (avgSec > 0 ? avgSec + "s/Q" : "—") + '</strong></div>' +
          '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Fast (≤8s)</div><strong>' + fastCnt + '</strong></div>' +
          '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Slow (&gt;35s)</div><strong>' + slowCnt + '</strong></div>' +
        '</div>' +
      '</section>' +
      (hasReasons ? '<section class="card"><strong>Mistake Pattern Breakdown</strong>' +
        '<div class="grid-2" style="margin:10px 0 0">' +
          rCounts.map((r) => '<div class="card tight" style="margin:0"><div class="row between"><span class="small bold">' + r.label + '</span><strong>' + r.cnt + '</strong></div>' +
            (r.cnt > 0 ? '<button class="btn sm full" style="margin-top:6px" onclick="MS.practiceWeakestReason(\'' + r.key + '\')">Practice →</button>' : '') +
          '</div>').join("") +
        '</div></section>' : '') +
      '<section class="card"><strong>Last 7 Days Activity</strong><div class="bar-chart">' +
        days.map((d) => '<div class="bar-col"><span class="bar-val">' + d.val + '</span><div class="bar-fill" style="height:' + Math.max(4, Math.round((d.val * 70) / maxVal)) + 'px"></div><span class="bar-lbl">' + d.lbl + '</span></div>').join("") +
      '</div></section>' +
      (weakChaps.length ? '<section class="card"><strong style="display:block;margin-bottom:8px">Weak Chapters (Focus First)</strong>' +
        weakChaps.slice(0, 8).map((w) => '<div class="row between nowrap" style="padding:8px 0;border-bottom:1px solid var(--border)">' +
          '<div class="col grow"><strong class="small">' + esc(w.cName) + '</strong><span class="small muted">' + esc(w.sName) + ' · ' + w.wc + ' wrong</span></div>' +
          '<button class="btn primary sm" onclick="MS.practiceChapter(' + w.si + ',' + w.ci + ')">Fix</button></div>').join("") +
        '</section>' : '') +
      '<section class="card"><strong style="display:block;margin-bottom:10px">Subject Progress</strong>' +
        core.map((s) => {
          const qs = bank.bySubject[s.index] || [];
          const done = qs.filter((q) => store.att[q.id]).length;
          const pct = qs.length ? Math.round((done * 100) / qs.length) : 0;
          return '<div style="margin-bottom:10px"><div class="row between"><span class="bold small">' + esc(cleanName(s.name)) + '</span><span class="small muted">' + done + '/' + qs.length + '</span></div>' +
            '<div class="pbar sm" style="margin-top:4px"><i class="ok" style="width:' + pct + '%"></i></div></div>';
        }).join("") +
      '</section>' +
      '<button class="btn full" onclick="MS.goRoute(\'study_plan\')">Study Plan &amp; Exam Countdown ›</button>';
  }

  function renderStudyPlan() {
    const val = store.exam || "";
    const st = computeStats();
    const curTarget = store.prefs.dailyTarget || 50;
    let daysLeft = null;
    if (/^\d{4}-\d{2}-\d{2}$/.test(val)) {
      const target = new Date(val + "T00:00:00");
      if (!isNaN(target.getTime())) {
        daysLeft = Math.ceil((target.getTime() - new Date(todayKey(0) + "T00:00:00").getTime()) / 86400000);
      }
    }
    const coreRemaining = bank.subjects.filter((s) => !s.isPyqVault).reduce((acc, s) => {
      return acc + (bank.bySubject[s.index] || []).filter((q) => !store.att[q.id]).length;
    }, 0);
    const recDaily = daysLeft && daysLeft > 0 ? Math.max(20, Math.ceil(coreRemaining / daysLeft)) : curTarget;
    const atRisk = st.streak > 0 && st.todayDone < curTarget;

    return (atRisk ? '<section class="end-low-banner" style="text-align:left">' +
      '<strong>Streak at Risk (' + st.streak + 'd streak)</strong>' +
      '<div class="small muted">Complete ' + Math.max(0, curTarget - st.todayDone) + ' more Qs today to protect your ' + st.streak + '-day streak.</div>' +
      '</section>' : '') +
      '<section class="card">' +
      '<strong style="font-size:1.18rem">Exam Countdown &amp; Study Plan</strong>' +
      '<div class="muted" style="margin:6px 0 12px">Synced with Android via Firebase Cloud Sync.</div>' +
      '<div class="row between" style="margin-bottom:10px"><span class="small bold">Daily Goal (' + st.todayDone + ' / ' + curTarget + ' Qs)</span>' +
        '<div class="row">' + [25, 50, 100].map((v) => '<button class="chip ' + (curTarget === v ? "active" : "") + '" onclick="MS.setDailyTarget(' + v + ')">' + v + '</button>').join("") + '</div></div>' +
      '<div class="row"><input id="examDateInput" class="input grow" placeholder="2027-03-15" value="' + esc(val) + '">' +
      '<button class="btn primary" onclick="MS.saveExamDate()">Save</button></div>' +
      (daysLeft !== null ? '<div class="grid-3" style="margin-top:14px">' +
        '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Days Left</div><div class="big-num" style="font-size:1.35rem">' + Math.max(0, daysLeft) + '</div></div>' +
        '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Pending Qs</div><div class="big-num" style="font-size:1.35rem">' + coreRemaining + '</div></div>' +
        '<div class="card tight" style="margin:0;text-align:center"><div class="small muted">Daily Pace</div><div class="big-num" style="font-size:1.35rem">' + recDaily + '</div></div>' +
      '</div>' +
      '<button class="btn ok full" style="margin-top:12px" onclick="MS.applyRecommendedDaily(' + recDaily + ')">Set Daily Goal to ' + recDaily + ' Qs</button>' : '') +
      '</section>' +
      '<section class="card"><strong style="display:block;margin-bottom:8px">Recommended Daily Split</strong>' +
      '<div class="card tight"><strong class="small">1. Concept &amp; Chapter Learning (45%)</strong><div class="muted">Read &amp; solve new chapters in Learn tab.</div></div>' +
      '<div class="card tight"><strong class="small">2. PYQ Drill (30%)</strong><div class="muted">Practice shift-wise questions in PYQ Vault.</div></div>' +
      '<div class="card tight" style="margin:0"><strong class="small">3. Mistakes &amp; Due Review (25%)</strong><div class="muted">Clear wrong &amp; due items in Revision tab.</div></div>' +
      '</section>';
  }

  function renderSearch() {
    const qStr = state.searchQuery.trim().toLowerCase();
    let results = [];
    if (qStr.length >= 2) {
      const ids = Object.keys(bank.byId);
      for (let i = 0; i < ids.length && results.length < 60; i++) {
        const q = bank.byId[ids[i]];
        const en = getEn(q);
        const hay = (q.prompt + " " + q.correctOpt + " " + (en ? en.p + " " + en.a : "") + " " + q.chapterName).toLowerCase();
        if (hay.includes(qStr)) results.push(q);
      }
    }
    let html = '<div class="row" style="margin-bottom:12px">' +
      '<input id="searchBox" class="input grow" placeholder="Search questions in Hindi or English…" value="' + esc(state.searchQuery) + '" onkeydown="if(event.key===\'Enter\')MS.runSearch()">' +
      '<button class="btn primary" onclick="MS.runSearch()">Search</button></div>';
    if (qStr.length >= 2) {
      html += '<div class="row between" style="margin-bottom:10px"><span class="muted bold">' + results.length + (results.length >= 60 ? "+" : "") + ' matches</span>' +
        (results.length ? '<button class="btn sm primary" onclick="MS.practiceSearch()">Practice Results</button>' : '') + '</div>';
      results.forEach((q) => {
        html += '<section class="card tight"><div class="row between"><span class="small muted bold">' + esc(cleanName(q.subjectName)) + '</span>' +
          '<button class="chip" onclick="MS.toggleBm(\'' + q.id + '\')">' + (store.bm[q.id] ? "★" : "☆") + '</button></div>' +
          '<div class="q-prompt" style="font-size:0.98rem;margin:6px 0">' + renderPromptHtml(q) + '</div>' +
          '<div class="small bold" style="color:var(--ok-line)">✓ ' + esc(q.correctOpt) + '</div></section>';
      });
    } else {
      html += '<div class="card" style="text-align:center;padding:28px"><div class="muted">Type at least 2 characters to search across ' + Object.keys(bank.byId).length + ' loaded questions.</div></div>';
    }
    return html;
  }

  function renderThemePickerHtml() {
    return '<div class="kicker" style="margin-bottom:8px">Theme (' + THEMES.length + ')</div>' +
      '<div class="theme-grid">' +
      THEMES.map((t) => '<button class="theme-swatch ' + (store.theme === t.key ? "active" : "") + '" onclick="MS.setTheme(\'' + t.key + '\')">' +
        '<span class="swatch-dot" style="background:' + t.bg + '"></span><span>' + t.icon + ' ' + esc(t.label) + '</span></button>').join("") +
      '</div>' +
      '<div class="kicker" style="margin:14px 0 8px">Accent Color (' + ACCENTS.length + ')</div>' +
      '<div class="accent-row">' +
      ACCENTS.map((a) => '<button class="accent-btn ' + (store.accent === a.key ? "active" : "") + '" onclick="MS.setAccent(\'' + a.key + '\')">' +
        '<span class="swatch-dot" style="background:' + a.color + '"></span><span>' + a.label + '</span></button>').join("") +
      '</div>';
  }

  function renderSettings() {
    const lang = store.prefs.lang || "bi";
    return '<section class="card">' +
      '<strong style="display:block;margin-bottom:10px">Appearance &amp; Themes</strong>' +
      renderThemePickerHtml() +
      '<div class="kicker" style="margin:14px 0 8px">Text Size (' + Math.round(store.zoom * 100) + '%)</div>' +
      '<div class="row"><button class="btn sm grow" onclick="MS.adjustZoom(-0.1)">A−</button>' +
      '<button class="btn sm grow" onclick="MS.adjustZoom(0.1)">A+</button></div>' +
      '<div class="kicker" style="margin:14px 0 8px">Language</div>' +
      '<div class="seg" style="margin:0">' +
        [["hi", "HI"], ["en", "EN"], ["bi", "HI + EN"]].map(([c, l]) => '<button class="' + (lang === c ? "active" : "") + '" onclick="MS.setLang(\'' + c + '\')">' + l + '</button>').join("") +
      '</div></section>' +

      '<section class="card">' +
        '<strong style="display:block;margin-bottom:10px">Study Preferences</strong>' +
        '<div class="row between" style="margin-bottom:10px"><span class="bold small">Daily Goal (Qs)</span>' +
          '<div class="row">' + [25, 50, 100].map((v) => '<button class="chip ' + (store.prefs.dailyTarget === v ? "active" : "") + '" onclick="MS.setDailyTarget(' + v + ')">' + v + '</button>').join("") + '</div></div>' +
        '<div class="row between"><span class="bold small">Auto-Advance on Correct</span>' +
          '<button class="chip ' + (store.prefs.autoAdvance ? "active" : "") + '" onclick="MS.toggleAutoAdv()">' + (store.prefs.autoAdvance ? "ON" : "OFF") + '</button></div>' +
      '</section>' +

      '<section class="card">' +
        '<strong style="display:block;margin-bottom:8px">Cloud Sync &amp; Backup</strong>' +
        '<div class="muted" style="margin-bottom:12px">Sign in with Google on HTTPS to sync progress with the Android app, or export/import JSON backups.</div>' +
        '<button class="btn primary full" style="margin-bottom:10px" onclick="MS.openCloudSync()">Google / Firebase Cloud Sync</button>' +
        '<div class="row">' +
          '<button class="btn grow" onclick="MS.exportBackup()">Export JSON</button>' +
          '<label class="btn grow" style="cursor:pointer">Import JSON<input type="file" accept="application/json,.json" style="display:none" onchange="MS.importBackup(this)"></label>' +
        '</div>' +
        '<button class="btn danger full" style="margin-top:10px" onclick="MS.confirmReset()">Reset Local Progress</button>' +
      '</section>';
  }

  function render() {
    applyTheme();
    syncNavUi();
    const root = document.getElementById("app");
    if (!root) return;
    let html = "";
    switch (state.route) {
      case "home": html = renderHome(); break;
      case "learn": html = renderLearn(); break;
      case "map": html = renderMap(); break;
      case "reader": html = renderReader(); break;
      case "pyq": html = renderPyq(); break;
      case "revision": html = renderRevision(); break;
      case "flashcards": html = renderFlashcards(); break;
      case "test": html = renderTest(); break;
      case "quiz": html = renderQuiz(); break;
      case "quiz_end": html = renderQuizEnd(); break;
      case "mock_exam": html = renderMockExam(); break;
      case "mock_report": html = renderMockReport(); break;
      case "analytics": html = renderAnalytics(); break;
      case "study_plan": html = renderStudyPlan(); break;
      case "search": html = renderSearch(); break;
      case "settings": html = renderSettings(); break;
      default: html = renderHome();
    }
    root.innerHTML = html;
  }

  // --- Modals ---
  function openQuickControls() {
    const body = document.getElementById("quickModalBody");
    const lang = store.prefs.lang || "bi";
    body.innerHTML =
      '<div class="row between" style="margin-bottom:12px"><strong>Quick Controls</strong><button class="icon-btn" onclick="MS.closeQuickControls()">✕</button></div>' +
      renderThemePickerHtml() +
      '<div class="kicker" style="margin:14px 0 8px">Text Size (' + Math.round(store.zoom * 100) + '%)</div>' +
      '<div class="row"><button class="btn sm grow" onclick="MS.adjustZoom(-0.1)">A−</button>' +
      '<button class="btn sm grow" onclick="MS.adjustZoom(0.1)">A+</button></div>' +
      '<div class="kicker" style="margin:14px 0 8px">Language</div>' +
      '<div class="seg" style="margin-bottom:12px">' +
        [["hi", "HI"], ["en", "EN"], ["bi", "HI+EN"]].map(([c, l]) => '<button class="' + (lang === c ? "active" : "") + '" onclick="MS.setLang(\'' + c + '\')">' + l + '</button>').join("") +
      '</div>' +
      '<button class="btn primary full" onclick="MS.closeQuickControls();MS.goRoute(\'settings\')">Backup &amp; Sync</button>';
    document.getElementById("quickModal").classList.add("open");
  }

  function closeQuickControls() {
    document.getElementById("quickModal").classList.remove("open");
  }

  function openDialog(html) {
    document.getElementById("dialogModalBody").innerHTML = html;
    document.getElementById("dialogModal").classList.add("open");
  }

  function closeDialog() {
    document.getElementById("dialogModal").classList.remove("open");
  }

  // --- Public API ---
  window.MS = {
    goTab,
    goRoute,
    goBack,
    openQuickControls,
    closeQuickControls,
    closeDialog,
    resumeQuiz: resumeUnfinishedQuiz,
    openWorld(id) { state.selectedWorldId = id; state.expandedMapGroups = null; goRoute("map"); },
    toggleMapGroup(gid) {
      const w = bank.worlds.find((x) => x.id === state.selectedWorldId);
      if (!w) return;
      const subj = bank.subjects[w.subjectIndex];
      const activeStatus = state.mapStatus || "all";
      const filteredLevels = w.levels.map((lvl) => {
        const matched = activeStatus === "all" ? lvl.questions : lvl.questions.filter((q) => qMatchesStatusWeb(q, activeStatus, subj, lvl.chapterTitle));
        return matched.length ? { lvl, matched } : null;
      }).filter(Boolean);
      const groups = resolveSubjectGroupsWeb(subj, filteredLevels, (e) => e.lvl.chapterIndex, (e) => e.matched, (e) => e.lvl.chapterTitle);
      const cur = getActiveExpandedSet(state.expandedMapGroups, groups);
      if (cur.has(gid)) cur.delete(gid); else cur.add(gid);
      state.expandedMapGroups = Array.from(cur);
      render();
    },
    practiceMapGroup(wid, gid) {
      const w = bank.worlds.find((x) => x.id === wid);
      if (!w) return;
      const subj = bank.subjects[w.subjectIndex];
      const activeStatus = state.mapStatus || "all";
      const filteredLevels = w.levels.map((lvl) => {
        const matched = activeStatus === "all" ? lvl.questions : lvl.questions.filter((q) => qMatchesStatusWeb(q, activeStatus, subj, lvl.chapterTitle));
        return matched.length ? { lvl, matched } : null;
      }).filter(Boolean);
      const groups = resolveSubjectGroupsWeb(subj, filteredLevels, (e) => e.lvl.chapterIndex, (e) => e.matched, (e) => e.lvl.chapterTitle);
      const grp = groups.find((g) => g.id === gid);
      if (grp && grp.questions.length) {
        const sLbl = activeStatus === "all" ? "" : " · " + statusFilterLabel(activeStatus);
        const title = w.title + " · " + groupDisplayTitle(grp, store.prefs.lang || "bi") + sLbl;
        startQuiz(title, grp.questions, {});
      } else {
        toast("No matching questions in this filter");
      }
    },
    setMapStatus(s) { state.mapStatus = s; render(); },
    setMapMode(m) { state.mapMode = m; state.expandedMapGroups = null; render(); },
    setMapQuery(q) {
      const el = document.getElementById("mapSearchInput");
      const pos = el && typeof el.selectionStart === "number" ? el.selectionStart : (q || "").length;
      state.mapQuery = q || "";
      render();
      const nextEl = document.getElementById("mapSearchInput");
      if (nextEl) {
        nextEl.focus();
        try { nextEl.setSelectionRange(pos, pos); } catch (_) {}
      }
    },
    setReaderStatus(s) { state.readerStatus = s; state.mapStatus = s; render(); },
    setQuizCount(n) { store.prefs.quizCount = n; savePref(); render(); },
    openChapPyqs(si, ci) {
      const sj = bank.subjects[si];
      const ch = sj && sj.chapters[ci];
      if (!sj || !ch) return;
      const allChQs = (bank.byChapter[si] && bank.byChapter[si][ci]) || [];
      const activeStatus = state.mapStatus || "all";
      const pyqs = findRelatedPyqsForChapterWeb(sj, ch, allChQs).filter((q) =>
        activeStatus === "all" || qMatchesStatusWeb(q, activeStatus, sj, ch.name)
      );
      if (!pyqs.length) { toast("No matching PYQs in this filter"); return; }
      startQuiz("PYQ · " + cleanName(ch.name) + (activeStatus === "all" ? "" : " · " + statusFilterLabel(activeStatus)), pyqs, {});
    },
    openReader(si, ci, keepFilter) {
      state.readerSubjectIdx = si;
      state.readerChapterIdx = ci;
      state.readerLevelTitle = "";
      state.readerLevelQuestions = null;
      state.readerStatus = keepFilter ? (state.mapStatus || "all") : "all";
      state.readerShown = {};
      store.lastRead = { si, ci };
      writeJson(KEYS.lastRead, store.lastRead);
      goRoute("reader");
    },
    openLevelReader(wId, lvlNo) {
      const w = bank.worlds.find((x) => x.id === wId);
      const lvl = w && w.levels.find((l) => l.levelNumber === lvlNo);
      if (!w || !lvl) return;
      state.readerSubjectIdx = w.subjectIndex;
      state.readerChapterIdx = lvl.chapterIndex;
      state.readerLevelTitle = lvl.chapterTitle;
      state.readerLevelQuestions = lvl.questions;
      state.readerStatus = state.mapStatus || "all";
      state.readerShown = {};
      store.lastRead = { si: w.subjectIndex, ci: lvl.chapterIndex };
      writeJson(KEYS.lastRead, store.lastRead);
      goRoute("reader");
    },
    practiceReaderFiltered() {
      const { sj, filteredQs, activeStatus, chTitle } = getReaderPoolInfo();
      if (!filteredQs.length) { toast("No matching questions in this filter"); return; }
      const title = (chTitle || (sj ? cleanName(sj.name) : "Practice")) + (activeStatus === "all" ? "" : " · " + statusFilterLabel(activeStatus));
      startQuiz(title, filteredQs, { limit: store.prefs.quizCount || 0 });
    },
    revealReader(qid) { state.readerShown[qid] = !state.readerShown[qid]; render(); },
    toggleRead(k) {
      if (store.read[k]) delete store.read[k]; else store.read[k] = 1;
      writeJson(KEYS.read, store.read);
      render();
    },
    practiceWorld(id) {
      const w = bank.worlds.find((x) => x.id === id);
      if (!w) return;
      const subj = bank.subjects[w.subjectIndex];
      const activeStatus = state.mapStatus || "all";
      const pool = dedupQs(w.levels.flatMap((l) => l.questions)).filter((q) => qMatchesStatusWeb(q, activeStatus, subj, q.chapterName));
      if (!pool.length) { toast("No matching questions in this filter"); return; }
      const title = w.title + (activeStatus === "all" ? "" : " · " + statusFilterLabel(activeStatus));
      startQuiz(title, pool, {});
    },
    startLevel(wId, lvlNo) {
      const w = bank.worlds.find((x) => x.id === wId);
      const lvl = w && w.levels.find((l) => l.levelNumber === lvlNo);
      if (!lvl) return;
      const subj = bank.subjects[w.subjectIndex];
      const activeStatus = state.mapStatus || "all";
      const pool = activeStatus === "all"
        ? lvl.questions
        : lvl.questions.filter((q) => qMatchesStatusWeb(q, activeStatus, subj, lvl.chapterTitle));
      if (!pool.length) { toast("No matching questions for this filter"); return; }
      const title = lvl.chapterTitle + (activeStatus === "all" ? "" : " · " + statusFilterLabel(activeStatus));
      startQuiz(title, pool, { levelId: lvl.id, worldId: w.id, limit: 0 });
    },
    practiceSubject(si) {
      const sj = bank.subjects[si];
      if (!sj) return;
      startQuiz(cleanName(sj.name), bank.bySubject[si] || [], {});
    },
    practiceChapter(si, ci) {
      const sj = bank.subjects[si];
      const ch = sj && sj.chapters[ci];
      if (!ch) return;
      const allQs = (bank.byChapter[si] && bank.byChapter[si][ci]) || [];
      const activeStatus = state.mapStatus || "all";
      const filtered = activeStatus === "all" ? allQs : allQs.filter((q) => qMatchesStatusWeb(q, activeStatus, sj, ch.name));
      startQuiz(cleanName(ch.name) + (activeStatus === "all" ? "" : " · " + statusFilterLabel(activeStatus)), filtered.length ? filtered : allQs, { limit: store.prefs.quizCount || 0 });
    },
    setPyqExam(e) { state.pyqExam = e; render(); },
    setPyqYear(y) { state.pyqYear = y; render(); },
    setPyqStatus(s) { state.pyqStatus = s; render(); },
    openPyqSubj(si) { state.pyqSubjectIdx = si; state.pyqReader = null; state.expandedPyqGroups = null; render(); window.scrollTo(0, 0); },
    togglePyqGroup(gid) {
      const data = buildPyqData();
      const card = data.cards.find((c) => c.subject.index === state.pyqSubjectIdx);
      if (!card) return;
      const groups = (card.subject.isComp && card.chapters.length === 1)
        ? resolveCompPyqGroupsWeb(card.questions)
        : resolveSubjectGroupsWeb(card.subject, card.chapters, (ch) => ch.chapter.index, (ch) => ch.questions, (ch) => ch.chapter.name);
      const cur = getActiveExpandedSet(state.expandedPyqGroups, groups);
      if (cur.has(gid)) cur.delete(gid); else cur.add(gid);
      state.expandedPyqGroups = Array.from(cur);
      render();
    },
    practicePyqGroup(si, gid) {
      const data = buildPyqData();
      const card = data.cards.find((c) => c.subject.index === si);
      if (!card) return;
      const groups = (card.subject.isComp && card.chapters.length === 1)
        ? resolveCompPyqGroupsWeb(card.questions)
        : resolveSubjectGroupsWeb(card.subject, card.chapters, (ch) => ch.chapter.index, (ch) => ch.questions, (ch) => ch.chapter.name);
      const grp = groups.find((g) => g.id === gid);
      if (!grp || !grp.questions.length) return;
      const lbl = groupDisplayTitle(grp, store.prefs.lang || "bi") + (state.pyqExam !== "ALL" ? " · " + state.pyqExam : "") + (data.effectiveYear !== "ALL" ? " · " + data.effectiveYear : "");
      startQuiz(lbl, grp.questions, {});
    },
    readPyqCompSet(si, gIdx, sIdx) {
      const data = buildPyqData();
      const card = data.cards.find((c) => c.subject.index === si);
      if (!card) return;
      const groups = resolveCompPyqGroupsWeb(card.questions);
      const st = groups[gIdx] && groups[gIdx].items[sIdx];
      if (!st || !st.questions.length) return;
      const lbl = st.name + (state.pyqExam !== "ALL" ? " · " + state.pyqExam : "") + (data.effectiveYear !== "ALL" ? " · " + data.effectiveYear : "");
      state.pyqReader = { title: lbl, questions: st.questions, shown: {}, limit: 20 };
      render();
      window.scrollTo(0, 0);
    },
    practicePyqCompSet(si, gIdx, sIdx) {
      const data = buildPyqData();
      const card = data.cards.find((c) => c.subject.index === si);
      if (!card) return;
      const groups = resolveCompPyqGroupsWeb(card.questions);
      const st = groups[gIdx] && groups[gIdx].items[sIdx];
      if (!st || !st.questions.length) return;
      const lbl = st.name + (state.pyqExam !== "ALL" ? " · " + state.pyqExam : "") + (data.effectiveYear !== "ALL" ? " · " + data.effectiveYear : "");
      startQuiz(lbl, st.questions, {});
    },
    readPyqSubj(si) {
      const data = buildPyqData();
      const card = data.cards.find((c) => c.subject.index === si);
      if (!card || !card.questions.length) return;
      const lbl = cleanName(card.subject.name) + (state.pyqExam !== "ALL" ? " · " + state.pyqExam : "") + (data.effectiveYear !== "ALL" ? " · " + data.effectiveYear : "");
      state.pyqReader = { title: lbl, questions: card.questions, shown: {}, limit: 20 };
      render();
      window.scrollTo(0, 0);
    },
    readPyqChap(si, ci) {
      const data = buildPyqData();
      const card = data.cards.find((c) => c.subject.index === si);
      const chData = card && card.chapters.find((x) => x.chapter.index === ci);
      if (!chData || !chData.questions.length) return;
      const lbl = cleanName(chData.chapter.name) + (state.pyqExam !== "ALL" ? " · " + state.pyqExam : "") + (data.effectiveYear !== "ALL" ? " · " + data.effectiveYear : "");
      state.pyqReader = { title: lbl, questions: chData.questions, shown: {}, limit: 20 };
      render();
      window.scrollTo(0, 0);
    },
    practicePyqSubj(si) {
      const data = buildPyqData();
      const card = data.cards.find((c) => c.subject.index === si);
      if (!card || !card.questions.length) return;
      const lbl = cleanName(card.subject.name) + (state.pyqExam !== "ALL" ? " · " + state.pyqExam : "") + (data.effectiveYear !== "ALL" ? " · " + data.effectiveYear : "");
      startQuiz(lbl, card.questions, {});
    },
    practicePyqChap(si, ci) {
      const data = buildPyqData();
      const card = data.cards.find((c) => c.subject.index === si);
      const chData = card && card.chapters.find((x) => x.chapter.index === ci);
      if (!chData || !chData.questions.length) return;
      const lbl = cleanName(chData.chapter.name) + (state.pyqExam !== "ALL" ? " · " + state.pyqExam : "") + (data.effectiveYear !== "ALL" ? " · " + data.effectiveYear : "");
      startQuiz(lbl, chData.questions, {});
    },
    practicePyqReader() {
      if (state.pyqReader && state.pyqReader.questions.length) {
        startQuiz(state.pyqReader.title, state.pyqReader.questions, {});
      }
    },
    revealPyqAns(qid) {
      if (state.pyqReader) {
        state.pyqReader.shown[qid] = !state.pyqReader.shown[qid];
        render();
      }
    },
    morePyqRead() {
      if (state.pyqReader) {
        state.pyqReader.limit += 20;
        render();
      }
    },
    retryPyq() { bank.pyqError = null; ensurePyqLoaded(); render(); },
    setRevTab(t) { state.revTab = t; state.revLimit = 25; render(); },
    setRevReason(r) { state.revReason = r; render(); },
    setRevSearch(s) {
      const el = document.getElementById("revSearchInput");
      const pos = el && typeof el.selectionStart === "number" ? el.selectionStart : (s || "").length;
      state.revSearch = s || "";
      render();
      const nextEl = document.getElementById("revSearchInput");
      if (nextEl) {
        nextEl.focus();
        try { nextEl.setSelectionRange(pos, pos); } catch (_) {}
      }
    },
    practiceWeakestReason(reasonKey) {
      const qs = Object.keys(store.wrongReasons)
        .filter((qid) => store.wrongReasons[qid] === reasonKey)
        .map((qid) => bank.byId[qid])
        .filter(Boolean);
      const rObj = WRONG_REASONS.find((r) => r.key === reasonKey);
      startQuiz("Fix · " + (rObj ? rObj.label : reasonKey), qs, {});
    },
    moreRev() { state.revLimit += 25; render(); },
    practiceRevision() {
      const st = computeStats();
      let list = state.revTab === "mistakes" ? st.mistakes : state.revTab === "saved" ? st.saved : st.due;
      if (state.revTab === "mistakes" && state.revReason !== "all") {
        list = list.filter((q) => store.wrongReasons[q.id] === state.revReason);
      }
      startQuiz("Revision · " + state.revTab, list, {});
    },
    openFlashcards() {
      const st = computeStats();
      let list = state.revTab === "mistakes" ? st.mistakes : state.revTab === "saved" ? st.saved : st.due;
      if (!list.length) return;
      state.flash = { items: shuffle(list).slice(0, 50), index: 0, flipped: false };
      goRoute("flashcards");
    },
    flipFlash() { if (state.flash) { state.flash.flipped = !state.flash.flipped; render(); } },
    gradeFlash(known) {
      const fc = state.flash;
      if (!fc) return;
      const q = fc.items[fc.index];
      if (q) recordAnswer(q, !!known, 0);
      this.stepFlash(1);
      if (typeof window.__atelierCloudFlush === "function") window.__atelierCloudFlush();
    },
    stepFlash(d) {
      stopSpeechWeb(true);
      if (!state.flash) return;
      const ni = state.flash.index + d;
      if (ni < 0) return;
      if (ni >= state.flash.items.length) { goBack(); return; }
      state.flash.index = ni;
      state.flash.flipped = false;
      render();
    },
    setTestTab(t) { state.testTab = t; render(); },
    setJaanchCount(n) { state.jaanchCount = n; render(); },
    toggleJaanchNeg() { state.jaanchNeg = !state.jaanchNeg; render(); },
    setJaanchStatus(s) { state.jaanchStatus = s; render(); },
    startSubjectMock(si) {
      const sj = bank.subjects[si];
      if (!sj) return;
      const pool = (bank.bySubject[si] || []).filter((q) => state.jaanchStatus === "all" || qStatus(q.id) === state.jaanchStatus);
      startMockExam(cleanName(sj.name) + " Test", pool, {
        count: state.jaanchCount,
        neg: state.jaanchNeg ? (1 / 3) : 0,
        minutes: Math.max(10, Math.round(state.jaanchCount * 0.75)),
      });
    },
    setMockCfg(k, v) { state.mockConfig[k] = v; render(); },
    toggleMockSubj(si) {
      const arr = state.mockConfig.subjects;
      const i = arr.indexOf(si);
      if (i >= 0) arr.splice(i, 1); else arr.push(si);
      render();
    },
    launchFullMock() {
      const mc = state.mockConfig;
      const idxs = mc.subjects.length
        ? mc.subjects
        : bank.subjects.filter((s) => !s.isPyqVault).map((s) => s.index);
      const pool = idxs.flatMap((i) => bank.bySubject[i] || []);
      startMockExam("Full Timed Mock", pool, mc);
    },
    pickMockOpt(oi) {
      const mk = state.mock;
      if (!mk) return;
      mk.items[mk.index].chosenIdx = oi;
      render();
    },
    clearMockOpt() {
      const mk = state.mock;
      if (!mk) return;
      mk.items[mk.index].chosenIdx = null;
      render();
    },
    toggleMockMark() {
      const mk = state.mock;
      if (!mk) return;
      mk.items[mk.index].marked = !mk.items[mk.index].marked;
      render();
    },
    markAndNextMock() {
      const mk = state.mock;
      if (!mk) return;
      accumulateMockDwell();
      mk.items[mk.index].marked = true;
      const nxt = mk.index + 1 < mk.items.length ? mk.index + 1 : 0;
      mk.index = nxt;
      mk.items[nxt].visited = true;
      render();
      window.scrollTo(0, 0);
    },
    setMockPalSubj(si) {
      if (state.mock) { state.mock.palSubj = si; render(); }
    },
    jumpMock(idx) {
      const mk = state.mock;
      if (!mk || idx < 0 || idx >= mk.items.length) return;
      accumulateMockDwell();
      mk.index = idx;
      mk.items[idx].visited = true;
      render();
      window.scrollTo(0, 0);
    },
    setPalFilter(f) { if (state.mock) { state.mock.palFilter = f; render(); } },
    confirmSubmitMock() {
      const mk = state.mock;
      if (!mk) return;
      const ans = mk.items.filter((i) => i.chosenIdx != null).length;
      openDialog(
        '<strong>Submit Mock Exam?</strong><div class="muted" style="margin:8px 0 16px">Answered: ' + ans + ' / ' + mk.items.length + '</div>' +
        '<div class="row"><button class="btn grow" onclick="MS.closeDialog()">Cancel</button>' +
        '<button class="btn primary grow" onclick="MS.closeDialog();MS.submitMock()">Submit ✓</button></div>'
      );
    },
    submitMock: submitMockExam,
    openReport(idx) {
      state.mockReport = store.diag[idx] || null;
      state.mockReportShowReview = false;
      state.mockReportFilter = "all";
      goRoute("mock_report");
    },
    toggleReportReview() { state.mockReportShowReview = !state.mockReportShowReview; render(); },
    setReportFilter(f) { state.mockReportFilter = f || "all"; render(); },
    speakText: speakTextWeb,
    stopSpeech() { stopSpeechWeb(false); },
    toggleAutoRead() {
      state.autoRead = !state.autoRead;
      if (!state.autoRead) stopSpeechWeb(true);
      toast(state.autoRead ? "Auto-Read Audio ON" : "Auto-Read Audio OFF");
      render();
    },
    practiceReportMistakes() {
      const r = state.mockReport;
      if (!r || !r.wrongIds) return;
      const qs = r.wrongIds.map((id) => bank.byId[id]).filter(Boolean);
      startQuiz("Mock Mistakes", qs, { limit: 0 });
    },
    answerQuiz: selectQuizOption,
    nextQuiz: nextQuizItem,
    prevQuiz: prevQuizItem,
    tagWrong(qid, reason) {
      setWrongReason(qid, store.wrongReasons[qid] === reason ? "" : reason);
      render();
    },
    toggleQuizReview() { state.quizShowReview = !state.quizShowReview; render(); },
    practiceQuizMistakes() {
      if (state.quizResult && state.quizResult.wrongQuestions.length) {
        startQuiz("Mistakes · " + state.quizResult.title, state.quizResult.wrongQuestions, { limit: 0 });
      }
    },
    replayQuiz() {
      if (state.quizResult && state.quizResult.replaySource.length) {
        startQuiz(state.quizResult.title, state.quizResult.replaySource, { levelId: state.quizResult.levelId, worldId: state.quizResult.worldId, limit: 0 });
      }
    },
    startRemainingChapter() {
      const push = resolveTopicCompletionPushWeb(state.quizResult);
      if (!push || !push.remainingChapterQuestions.length) return;
      startQuiz(push.chapterTitle, push.remainingChapterQuestions, {
        limit: store.prefs.quizCount || 0,
      });
    },
    startRemainingGroup() {
      const push = resolveTopicCompletionPushWeb(state.quizResult);
      if (!push || !push.remainingGroupQuestions.length) return;
      startQuiz(push.groupTitle, push.remainingGroupQuestions, {
        limit: store.prefs.quizCount || 0,
      });
    },
    startNextSuggestion() {
      const sug = resolveNextSuggestionWeb(state.quizResult);
      if (!sug || !sug.questions.length) return;
      startQuiz(sug.title, sug.questions, {
        levelId: sug.levelId || null,
        worldId: sug.worldId || null,
        limit: sug.levelId ? 0 : (store.prefs.quizCount || 0),
      });
    },
    readNextSuggestion() {
      const sug = resolveNextSuggestionWeb(state.quizResult);
      if (!sug) return;
      const sj = bank.subjects[sug.subjectIndex];
      if (sj && sj.isPyqVault) {
        state.pyqReader = { title: sug.title, questions: sug.questions, shown: {}, limit: 20 };
        state.pyqSubjectIdx = sj.index;
        goTab("pyq");
      } else {
        state.readerSubjectIdx = sug.subjectIndex;
        state.readerChapterIdx = sug.chapterIndex;
        state.readerShown = {};
        goRoute("reader");
      }
    },
    readWeakChapter(si, ci) {
      const sj = bank.subjects[si];
      const qs = (bank.byChapter[si] && bank.byChapter[si][ci]) || [];
      const ch = sj && sj.chapters[ci];
      if (sj && sj.isPyqVault) {
        state.pyqReader = { title: ch ? cleanName(ch.name) : cleanName(sj.name), questions: qs, shown: {}, limit: 20 };
        state.pyqSubjectIdx = sj.index;
        goTab("pyq");
      } else {
        state.readerSubjectIdx = si;
        state.readerChapterIdx = ci;
        state.readerShown = {};
        goRoute("reader");
      }
    },
    practiceWeakChapter(si, ci) {
      const sj = bank.subjects[si];
      const ch = sj && sj.chapters[ci];
      const qs = (bank.byChapter[si] && bank.byChapter[si][ci]) || [];
      if (!qs.length) return;
      startQuiz(ch ? cleanName(ch.name) : (sj ? cleanName(sj.name) : "Weak Topic"), qs, {});
    },
    toggleBm(qid) { toggleBookmark(qid); render(); },
    setTheme(k) {
      store.theme = k;
      localStorage.setItem(KEYS.theme, k);
      render();
      if (document.getElementById("quickModal").classList.contains("open")) openQuickControls();
    },
    cycleTheme() {
      const order = ["light", "dark", "amoled", "ocean", "sepia"];
      const next = order[(order.indexOf(store.theme) + 1) % order.length];
      this.setTheme(next);
    },
    setAccent(k) {
      store.accent = k;
      localStorage.setItem(KEYS.accent, k);
      render();
      if (document.getElementById("quickModal").classList.contains("open")) openQuickControls();
    },
    adjustZoom(d) {
      store.zoom = Math.min(1.55, Math.max(0.85, Number((store.zoom + d).toFixed(2))));
      localStorage.setItem(KEYS.zoom, String(store.zoom));
      render();
      if (document.getElementById("quickModal").classList.contains("open")) openQuickControls();
    },
    setLang(l) {
      store.prefs.lang = l;
      store.prefs.optStyle = l;
      savePref();
      render();
      if (document.getElementById("quickModal").classList.contains("open")) openQuickControls();
    },
    cycleLang() {
      const order = ["bi", "hi", "en"];
      this.setLang(order[(order.indexOf(store.prefs.lang) + 1) % order.length]);
    },
    toggleAutoAdv() {
      store.prefs.autoAdvance = !store.prefs.autoAdvance;
      savePref();
      render();
    },
    setDailyTarget(v) {
      store.prefs.dailyTarget = Math.max(10, Math.min(250, Math.round(Number(v) || 50)));
      savePref();
      render();
    },
    applyRecommendedDaily(v) {
      const clamped = Math.max(10, Math.min(250, Math.round(Number(v) || 50)));
      store.prefs.dailyTarget = clamped;
      savePref();
      toast("Daily goal set to " + clamped + " Qs");
      render();
    },
    saveExamDate() {
      const inp = document.getElementById("examDateInput");
      const v = inp ? inp.value.trim() : "";
      if (v && !/^\d{4}-\d{2}-\d{2}$/.test(v)) { toast("Use YYYY-MM-DD format"); return; }
      if (v) {
        const dt = new Date(v + "T00:00:00");
        const parts = v.split("-").map(Number);
        if (isNaN(dt.getTime()) || dt.getFullYear() !== parts[0] || (dt.getMonth() + 1) !== parts[1] || dt.getDate() !== parts[2]) {
          toast("Enter a valid calendar date");
          return;
        }
      }
      store.exam = v;
      if (v) localStorage.setItem(KEYS.exam, v); else localStorage.removeItem(KEYS.exam);
      if (typeof window.__atelierCloudNotify === "function") {
        window.__atelierCloudNotify(KEYS.exam);
      }
      toast(v ? "Exam date saved ✓" : "Exam date cleared");
      render();
    },
    runSearch() {
      const el = document.getElementById("searchBox");
      if (el) state.searchQuery = el.value;
      render();
    },
    practiceSearch() {
      const qStr = state.searchQuery.trim().toLowerCase();
      if (qStr.length < 2) return;
      const matches = Object.keys(bank.byId).map((id) => bank.byId[id]).filter((q) => {
        const en = getEn(q);
        return (q.prompt + " " + q.correctOpt + " " + (en ? en.p + " " + en.a : "")).toLowerCase().includes(qStr);
      });
      startQuiz("Search: " + state.searchQuery.trim(), matches.slice(0, 60), {});
    },
    openCloudSync() {
      if (typeof window.openCloudModal === "function") {
        window.openCloudModal();
        return;
      }
      const m = document.getElementById("cloudModal");
      const b = document.getElementById("cloudModalBody");
      if (m && b) {
        b.innerHTML = '<div class="cloud-box err">Cloud Sync script load nahi hua. Page reload karein ya HTTPS link par kholein.</div>';
        m.classList.add("open");
      } else {
        toast("Cloud Sync loads over HTTPS");
      }
    },
    exportBackup() {
      const payload = {};
      Object.values(KEYS).forEach((k) => {
        const v = localStorage.getItem(k);
        if (v != null) payload[k] = v;
      });
      const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = "mera_safar_backup.json";
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
      toast("Backup exported ✓");
    },
    importBackup(input) {
      const file = input && input.files && input.files[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = () => {
        try {
          const obj = JSON.parse(String(reader.result || "{}"));
          Object.keys(obj).forEach((k) => {
            if (typeof obj[k] === "string") localStorage.setItem(k, obj[k]);
            else localStorage.setItem(k, JSON.stringify(obj[k]));
          });
          toast("Backup restored ✓ Reloading…");
          setTimeout(() => location.reload(), 600);
        } catch (_) {
          toast("Invalid backup JSON");
        }
      };
      reader.readAsText(file);
    },
    confirmReset() {
      openDialog(
        '<strong>Reset Local Progress?</strong><div class="muted" style="margin:8px 0 16px">This clears solved counts, stars, bookmarks, and mock reports on this browser.</div>' +
        '<div class="row"><button class="btn grow" onclick="MS.closeDialog()">Cancel</button>' +
        '<button class="btn danger grow" onclick="MS.doReset()">Reset</button></div>'
      );
    },
    doReset() {
      Object.values(KEYS).forEach((k) => localStorage.removeItem(k));
      location.reload();
    },
    toggleFullscreen,
    confirmExitMock,
    leaveMock() {
      stopMockTimer();
      exitFullscreenIfActive();
      state.mock = null;
      goTab("test");
    },
  };

  // Sync UI when browser fullscreen exits via Esc
  ["fullscreenchange", "webkitfullscreenchange"].forEach((ev) => {
    document.addEventListener(ev, () => {
      if (state.route === "quiz" || state.route === "mock_exam") render();
    });
  });

  // Sync browser Back/Forward with app router
  if (window.addEventListener) {
    window.addEventListener("popstate", () => {
      if (state.route === "quiz" || state.route === "mock_exam") {
        goBack(true);
      } else if (state.stack.length || state.route !== "home") {
        goBack(true);
      }
    });
  }

  // Keyboard shortcuts during Quiz & Mock Exam (ignored while typing)
  document.addEventListener("keydown", (e) => {
    const tag = (e.target && e.target.tagName) ? e.target.tagName.toLowerCase() : "";
    if (tag === "input" || tag === "textarea" || tag === "select") return;
    const k = e.key ? e.key.toLowerCase() : "";
    if (e.key === "Escape") {
      closeQuickControls();
      closeDialog();
      return;
    }
    if (state.route === "quiz" && state.quiz) {
      if (k >= "1" && k <= "4") selectQuizOption(Number(k) - 1);
      else if (k === "a" || k === "b" || k === "c" || k === "d") selectQuizOption(k.charCodeAt(0) - 97);
      else if (k === "s") {
        const cur = state.quiz.items[state.quiz.index];
        if (cur) { toggleBookmark(cur.q.id); render(); }
      } else if (e.key === "ArrowRight" || e.key === "Enter") nextQuizItem();
      else if (e.key === "ArrowLeft") prevQuizItem();
      else if (k === "l") window.MS.cycleLang();
      else if (k === "f") toggleFullscreen();
    } else if (state.route === "mock_exam" && state.mock) {
      if (k >= "1" && k <= "4") window.MS.pickMockOpt(Number(k) - 1);
      else if (k === "a" || k === "b" || k === "c" || k === "d") window.MS.pickMockOpt(k.charCodeAt(0) - 97);
      else if (e.key === "ArrowRight") window.MS.jumpMock(Math.min(state.mock.items.length - 1, state.mock.index + 1));
      else if (e.key === "ArrowLeft") window.MS.jumpMock(Math.max(0, state.mock.index - 1));
      else if (k === "m") window.MS.toggleMockMark();
      else if (k === "l") window.MS.cycleLang();
      else if (k === "f") toggleFullscreen();
    }
  });

  // --- Live Cloud Hydrate (no reload needed) ---
  window.__atelierCloudHydrate = function () {
    store.att = readJson(KEYS.att, {});
    store.mem = readJson(KEYS.mem, {});
    store.srs = readJson(KEYS.srs, {});
    store.bm = readJson(KEYS.bm, {});
    store.read = readJson(KEYS.read, {});
    store.know = readJson(KEYS.know, {});
    store.daily = readJson(KEYS.daily, {});
    store.lastRead = readJson(KEYS.lastRead, null);
    store.stars = readJson(KEYS.stars, {});
    store.exam = readExamDateStr();
    store.wrongReasons = readJson(KEYS.wrongReasons, {});
    store.aiExp = readJson(KEYS.aiExp, {});
    store.diag = readJson(KEYS.diag, []);
    if (!Array.isArray(store.diag)) store.diag = [];
    store.prefs = normalizePrefs(readJson(KEYS.prefs, {}));
    updateStreakPill();
    if (state.route !== "quiz" && state.route !== "mock_exam" && bank.subjects.length) {
      render();
    }
  };

  // --- Boot ---
  function boot() {
    const rawSubj = [].concat(window.SUBJ_PART_1 || [], window.SUBJ_PART_2 || []);
    parseSubjects(rawSubj, false);
    rebuildWorlds();
    applyTheme();
    render();
    const splash = document.getElementById("splash");
    if (splash) splash.style.display = "none";
    // Preload all 16 RRB PYQ Vault subjects immediately in the background
    if (Array.isArray(window.PYQ_PART_1) && Array.isArray(window.PYQ_PART_2)) {
      ensurePyqLoaded();
    } else {
      setTimeout(() => ensurePyqLoaded(), 60);
    }
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", boot);
  } else {
    boot();
  }
})();
