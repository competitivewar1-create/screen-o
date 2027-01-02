(function(){
  var IS_ANDROID = (typeof window.AtelierBridge !== 'undefined');
  var btn = document.getElementById('cloudBtn');
  if (IS_ANDROID) {
    if (btn) btn.style.display = 'none';
    return;
  }
  if (btn) btn.style.display = '';

  var CFG = {
    apiKey: "AIzaSyDZXAy8LyaFR4EmXLez93uKNpT1cUp56o8",
    authDomain: "gen-lang-client-0099387797.firebaseapp.com",
    projectId: "gen-lang-client-0099387797",
    storageBucket: "gen-lang-client-0099387797.firebasestorage.app",
    messagingSenderId: "760664480742",
    databaseId: "ai-studio-android-pandraw-7adb4d92-71e4-4fa9-8fba-ff029c984a73",
    docKey: "asset_ssc_master_workspace_html",
    sourceUri: "asset://ssc_master_workspace.html",
    title: "SSC + RRB NTPC 2026 Master Studio",
    allowedPrefixes: ["p1_", "r_"],
    recaptchaSiteKey: "6LeD-ksuAAAAANqojay2WA-NiF__zWz-_nci3cNx"
  };

  var ALL_QUIZ_PREFIXES = ["p1_", "r_", "comp_"];
  var GZ_PREFIX = "gz:";
  var MAX_LS_CHARS = 700000;
  var META_INTERACT = "atelier_cloud_interactions_" + CFG.docKey;
  var META_UPDATED = "atelier_cloud_updated_at_" + CFG.docKey;
  var META_OWNER_UID = "atelier_cloud_owner_uid";
  var IS_HTTP = (location.protocol === "http:" || location.protocol === "https:");

  var sdk = null;
  var auth = null;
  var db = null;
  var currentUser = null;
  var syncStatus = "idle"; // idle | syncing | ok | err
  var syncMsg = "Auto-sync ready";
  var lastSyncAt = 0;
  var authErr = "";
  var suppressNotify = false;
  var uploadTimer = null;
  var initPromise = null;
  var reloadScheduled = false;
  var unsubscribeSnapshot = null;
  var pendingUploadAfterSync = false;
  var pendingRemoteSnap = null;
  var diagState = {
    docKey: CFG.docKey,
    docId: "",
    uidMask: "",
    allDocCount: 0,
    matchedDocCount: 0,
    allDocIds: "",
    localAttemptedCount: 0,
    cloudAttemptedCount: 0,
    rawAttKeys: 0,
    payloadChars: 0,
    encChars: 0,
    attHash: "",
    source: "", // SERVER | CACHE | PENDING
    hasPendingWrites: false,
    writeVerify: "", // ok | mismatch | unverified | ""
    dbTail: CFG.projectId + "/" + String(CFG.databaseId || "").slice(-12),
    clientUpdatedAtMs: 0,
    serverUpdatedAtMs: 0,
    cloudUpdatedAt: 0,
    decodeStatus: "ok", // ok | error | unsupported
    healthStatus: "signed_out", // signed_out | idle | syncing | synced | mismatch | error
    lastError: ""
  };

  function maskUid(uid) {
    if (!uid) return "—";
    var s = String(uid);
    return s.length > 10 ? (s.slice(0, 4) + "…" + s.slice(-6)) : ("…" + s.slice(-6));
  }

  function getRealDbTail() {
    try {
      if (db && db._databaseId) {
        var pid = String(db._databaseId.projectId || CFG.projectId || "");
        var dbName = String(db._databaseId.database || CFG.databaseId || "");
        var tail = dbName === "(default)" ? "(default)" : dbName.slice(-12);
        if (pid || tail) return pid + "/" + tail;
      }
      if (db && db.app && db.app.options && db.app.options.projectId) {
        return String(db.app.options.projectId) + "/" + String(CFG.databaseId || "").slice(-12);
      }
    } catch (e) {}
    return CFG.projectId + "/" + String(CFG.databaseId || "").slice(-12);
  }

  function formatDocSummary(id, data, meta) {
    var encLen = (data && typeof data.localStorageJson === "string") ? data.localStorageJson.length : 0;
    var sTs = (data && data.updatedAt && typeof data.updatedAt.toMillis === "function") ? data.updatedAt.toMillis() : 0;
    var flags = [];
    if (meta && meta.hasPendingWrites) flags.push("P");
    if (meta && meta.fromCache) flags.push("C");
    return id + "(" + encLen + "c" + (sTs ? ("," + Math.floor(sTs / 1000)) : "") + (flags.length ? ("," + flags.join("")) : "") + ")";
  }

  async function readCollectionFromServer(colRef) {
    if (typeof sdk.fsMod.getDocsFromServer === "function") {
      return await withTimeout(sdk.fsMod.getDocsFromServer(colRef), 18000, "Cloud server read");
    }
    return await withTimeout(sdk.fsMod.getDocs(colRef), 18000, "Cloud read");
  }

  async function readDocFromServer(docRef) {
    if (typeof sdk.fsMod.getDocFromServer === "function") {
      return await withTimeout(sdk.fsMod.getDocFromServer(docRef), 18000, "Cloud server verify");
    }
    return await withTimeout(sdk.fsMod.getDoc(docRef), 18000, "Cloud verify");
  }

  function restDocName(uid, docKey) {
    return "projects/" + CFG.projectId + "/databases/" + CFG.databaseId + "/documents/users/" + uid + "/html_progress/" + docKey;
  }

  function parseRestTimestampMs(v) {
    if (!v) return 0;
    var t = Date.parse(String(v));
    return isFinite(t) ? Math.floor(t) : 0;
  }

  function parseRestDoc(json) {
    var f = (json && json.fields) || {};
    var str = function(k, def) { return (f[k] && typeof f[k].stringValue === "string") ? f[k].stringValue : def; };
    var intVal = function(k) { return (f[k] && f[k].integerValue !== undefined) ? Math.floor(Number(f[k].integerValue) || 0) : 0; };
    var dblVal = function(k) { return (f[k] && f[k].doubleValue !== undefined) ? (Number(f[k].doubleValue) || 0) : ((f[k] && f[k].integerValue !== undefined) ? (Number(f[k].integerValue) || 0) : 0); };
    var sTs = (f.updatedAt && f.updatedAt.timestampValue) ? parseRestTimestampMs(f.updatedAt.timestampValue) : parseRestTimestampMs(json && json.updateTime);
    return {
      id: (json && json.name) ? String(json.name).split("/").pop() : CFG.docKey,
      userId: str("userId", ""),
      docKey: str("docKey", CFG.docKey),
      title: str("title", CFG.title),
      sourceUri: str("sourceUri", CFG.sourceUri),
      lastScrollY: intVal("lastScrollY"),
      scrollPercent: dblVal("scrollPercent"),
      localStorageJson: str("localStorageJson", "{}"),
      domStateJson: str("domStateJson", "{}"),
      bookmarksJson: str("bookmarksJson", "[]"),
      notesText: str("notesText", ""),
      readerTheme: str("readerTheme", "DAY"),
      zoomPercent: intVal("zoomPercent") || 100,
      interactionCount: intVal("interactionCount"),
      clientUpdatedAt: intVal("clientUpdatedAt"),
      serverUpdatedAtMs: sTs
    };
  }

  async function readDocViaRest(uid, docKey) {
    var idToken = await withTimeout(currentUser.getIdToken(), 10000, "Auth token");
    var url = "https://firestore.googleapis.com/v1/" + restDocName(uid, docKey);
    var ctrl = (typeof AbortController === "function") ? new AbortController() : null;
    var timer = ctrl ? setTimeout(function() { try { ctrl.abort(); } catch (e) {} }, 20000) : null;
    try {
      var res = await withTimeout(fetch(url, {
        method: "GET",
        headers: { "Authorization": "Bearer " + idToken },
        cache: "no-store",
        signal: ctrl ? ctrl.signal : undefined
      }), 20000, "Firestore REST read");
      if (res.status === 404) return { exists: false, data: null };
      var body = await res.json().catch(function() { return {}; });
      if (!res.ok) {
        var msg = (body && body.error && body.error.message) ? body.error.message : ("HTTP " + res.status);
        throw new Error("REST read failed (" + res.status + "): " + msg);
      }
      return { exists: true, data: parseRestDoc(body) };
    } finally {
      if (timer) clearTimeout(timer);
    }
  }

  async function commitViaRest(uid, docKey, payload, isCreate) {
    var idToken = await withTimeout(currentUser.getIdToken(), 10000, "Auth token");
    var url = "https://firestore.googleapis.com/v1/projects/" + CFG.projectId + "/databases/" + encodeURIComponent(CFG.databaseId) + "/documents:commit";
    var fields = {
      title: { stringValue: String(payload.title || CFG.title).slice(0, 160) },
      sourceUri: { stringValue: String(payload.sourceUri || CFG.sourceUri).slice(0, 240) },
      lastScrollY: { integerValue: String(Math.max(0, Math.min(5000000, Math.floor(Number(payload.lastScrollY || 0))))) },
      scrollPercent: { doubleValue: Math.max(0, Math.min(100, Number(payload.scrollPercent || 0))) },
      localStorageJson: { stringValue: String(payload.localStorageJson || "{}") },
      domStateJson: { stringValue: String(payload.domStateJson || "{}").slice(0, 120000) },
      bookmarksJson: { stringValue: String(payload.bookmarksJson || "[]").slice(0, 120000) },
      notesText: { stringValue: String(payload.notesText || "").slice(0, 60000) },
      readerTheme: { stringValue: String(payload.readerTheme || "DAY").slice(0, 40) },
      zoomPercent: { integerValue: String(Math.max(60, Math.min(220, Math.floor(Number(payload.zoomPercent || 100))))) },
      interactionCount: { integerValue: String(Math.max(0, Math.min(100000000, Math.floor(Number(payload.interactionCount || 0))))) },
      clientUpdatedAt: { integerValue: String(Math.max(0, Math.floor(Number(payload.clientUpdatedAt || Date.now())))) }
    };
    var updateTransforms = [{ fieldPath: "updatedAt", setToServerValue: "REQUEST_TIME" }];
    var write = {
      update: {
        name: restDocName(uid, docKey),
        fields: fields
      },
      updateTransforms: updateTransforms
    };
    if (isCreate) {
      fields.userId = { stringValue: uid };
      fields.docKey = { stringValue: docKey };
      updateTransforms.push({ fieldPath: "createdAt", setToServerValue: "REQUEST_TIME" });
      write.currentDocument = { exists: false };
    } else {
      write.updateMask = {
        fieldPaths: [
          "title", "sourceUri", "lastScrollY", "scrollPercent",
          "localStorageJson", "domStateJson", "bookmarksJson", "notesText",
          "readerTheme", "zoomPercent", "interactionCount", "clientUpdatedAt"
        ]
      };
    }
    var ctrl = (typeof AbortController === "function") ? new AbortController() : null;
    var timer = ctrl ? setTimeout(function() { try { ctrl.abort(); } catch (e) {} }, 25000) : null;
    try {
      var res = await withTimeout(fetch(url, {
        method: "POST",
        headers: {
          "Authorization": "Bearer " + idToken,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({ writes: [write] }),
        signal: ctrl ? ctrl.signal : undefined
      }), 25000, "Firestore REST upload");
      var body = await res.json().catch(function() { return {}; });
      if (!res.ok) {
        var msg = (body && body.error && body.error.message) ? body.error.message : ("HTTP " + res.status);
        throw new Error("REST upload failed (" + res.status + "): " + msg);
      }
      var wr = (body && Array.isArray(body.writeResults) && body.writeResults[0]) || {};
      return {
        commitTimeMs: parseRestTimestampMs(wr.updateTime || (body && body.commitTime))
      };
    } finally {
      if (timer) clearTimeout(timer);
    }
  }

  function countAttemptedEntries(rawJson) {
    try {
      var obj = typeof rawJson === "string" ? (JSON.parse(rawJson || "{}") || {}) : (rawJson || {});
      var att = obj.p1_att;
      if (typeof att === "string") att = JSON.parse(att || "{}") || {};
      if (!att || typeof att !== "object") return 0;
      var cnt = 0;
      Object.keys(att).forEach(function(qid) {
        var e = att[qid];
        if (!e) return;
        if (typeof e === "object") {
          var a = Number(e.a || 0) || 0;
          var c = Number(e.c || 0) || 0;
          var w = Number(e.w || 0) || 0;
          if (Math.max(a, c + w) > 0) cnt++;
        } else if (typeof e === "number" && e > 0) {
          cnt++;
        } else if (e === true) {
          cnt++;
        }
      });
      return cnt;
    } catch (e) {
      return 0;
    }
  }

  function countRawAttKeys(rawJson) {
    try {
      var obj = typeof rawJson === "string" ? (JSON.parse(rawJson || "{}") || {}) : (rawJson || {});
      var att = obj.p1_att;
      if (typeof att === "string") att = JSON.parse(att || "{}") || {};
      if (!att || typeof att !== "object") return 0;
      return Object.keys(att).length;
    } catch (e) {
      return 0;
    }
  }

  function computeAttKeysHash(rawJson) {
    try {
      var obj = typeof rawJson === "string" ? (JSON.parse(rawJson || "{}") || {}) : (rawJson || {});
      var att = obj.p1_att;
      if (typeof att === "string") att = JSON.parse(att || "{}") || {};
      if (!att || typeof att !== "object") return "";
      var joined = Object.keys(att).sort().join(",");
      var h = 0x811c9dc5;
      for (var i = 0; i < joined.length; i++) {
        h ^= joined.charCodeAt(i);
        h = Math.imul(h, 0x01000193) >>> 0;
      }
      return ("00000000" + (h >>> 0).toString(16)).slice(-8);
    } catch (e) {
      return "";
    }
  }

  function refreshLocalDiagCount() {
    try {
      var localRaw = captureLocalStorageMap();
      diagState.localAttemptedCount = countAttemptedEntries(localRaw);
      if (!diagState.rawAttKeys) diagState.rawAttKeys = countRawAttKeys(localRaw);
      if (!diagState.attHash) diagState.attHash = computeAttKeysHash(localRaw);
    } catch (e) {}
  }

  function withTimeout(promise, ms, label) {
    return new Promise(function(resolve, reject) {
      var settled = false;
      var t = setTimeout(function() {
        if (settled) return;
        settled = true;
        reject(new Error((label || "Firebase request") + " timed out (" + Math.round(ms / 1000) + "s). Check internet/ad-blocker and tap Retry."));
      }, ms);
      Promise.resolve(promise).then(function(val) {
        if (settled) return;
        settled = true;
        clearTimeout(t);
        resolve(val);
      }, function(err) {
        if (settled) return;
        settled = true;
        clearTimeout(t);
        reject(err);
      });
    });
  }

  function computeTopSubText(state, label) {
    if (state === "syncing") return "⏳ Syncing with Cloud…";
    if (state === "ok") {
      return (label && label.indexOf("Live") === 0) ? "☁️ Live Synced with App" : "☁️ Cloud Synced";
    }
    if (state === "err") return "⚠️ Sync Error · Tap Backup";
    if (currentUser) return "☁️ Cloud Connected · Ready";
    return IS_HTTP ? "Local Only · Tap Backup to Sync" : "Offline Ready · Local Only";
  }

  function updateSettingsInlineStatus() {
    var box = document.getElementById("webCloudStatusLine");
    if (!box) return;
    box.className = "cloud-status-inline";
    if (currentUser) {
      var who = currentUser.email || currentUser.displayName || "Google Account";
      if (syncStatus === "err") {
        box.classList.add("err");
        box.textContent = "⚠️ " + who + ": " + syncMsg;
      } else {
        box.classList.add("ok");
        box.textContent = "☁️ Signed in as " + who + " • " + syncMsg + (lastSyncAt ? (" (" + fmtTime(lastSyncAt) + ")") : "");
      }
    } else if (authErr) {
      box.classList.add("err");
      box.textContent = "⚠️ " + authErr;
    } else {
      box.classList.add("warn");
      box.textContent = IS_HTTP
        ? "⚠️ Not signed in — progress sirf is browser mein save ho raha hai. Android ke saath sync karne ke liye Google Sign-In karein."
        : "Offline file mode — Cloud Sync ke liye HTTPS website par kholein.";
    }
  }

  function setBtnVisual(state, label) {
    if (btn) {
      btn.classList.remove("cloud-on", "cloud-syncing", "cloud-err");
      if (state === "syncing") {
        btn.classList.add("cloud-syncing");
        btn.textContent = "⏳ Sync...";
      } else if (state === "ok") {
        btn.classList.add("cloud-on");
        btn.textContent = "☁️ Synced";
      } else if (state === "err") {
        btn.classList.add("cloud-err");
        btn.textContent = "☁️ Retry";
      } else if (currentUser) {
        btn.classList.add("cloud-on");
        btn.textContent = "☁️ Cloud";
      } else {
        btn.textContent = "☁️ Sync";
      }
      if (label) btn.title = label;
    }
    var backupBtn = document.getElementById("backupPillBtn") || document.querySelector(".backup-pill");
    if (backupBtn) {
      backupBtn.classList.remove("cloud-on", "cloud-syncing", "cloud-err");
      var lblEl = backupBtn.querySelector(".backup-lbl");
      if (state === "syncing") {
        backupBtn.classList.add("cloud-syncing");
        if (lblEl) lblEl.textContent = "Syncing";
      } else if (state === "err") {
        backupBtn.classList.add("cloud-err");
        if (lblEl) lblEl.textContent = "Retry";
      } else if (state === "ok" || currentUser) {
        backupBtn.classList.add("cloud-on");
        if (lblEl) lblEl.textContent = "Synced";
      } else {
        if (lblEl) lblEl.textContent = "Backup";
      }
      if (label) backupBtn.title = label;
    }
    var topSub = document.getElementById("topSub");
    if (topSub) {
      topSub.textContent = computeTopSubText(state, label);
      topSub.style.color =
        state === "syncing" ? "var(--accent)" :
        state === "err" ? "var(--bad-line)" :
        (state === "ok" || currentUser) ? "var(--ok-line)" :
        IS_HTTP ? "var(--gold)" : "var(--muted)";
    }
    updateSettingsInlineStatus();
  }

  function setStage(msg) {
    syncMsg = msg;
    updateSettingsInlineStatus();
    renderModal();
  }

  function fmtTime(ms) {
    if (!ms) return "";
    try { return new Date(ms).toLocaleString(); } catch (e) { return ""; }
  }

  function isAnyQuizKey(k) {
    if (!k) return false;
    for (var i = 0; i < ALL_QUIZ_PREFIXES.length; i++) {
      if (k.indexOf(ALL_QUIZ_PREFIXES[i]) === 0) return true;
    }
    return false;
  }

  // Strict per-workspace isolation: SSC only syncs p1_/r_, Computer only syncs comp_.
  function isOwnQuizKey(k) {
    if (!k) return false;
    for (var i = 0; i < CFG.allowedPrefixes.length; i++) {
      if (k.indexOf(CFG.allowedPrefixes[i]) === 0) return true;
    }
    return false;
  }

  function getOwnerUid() {
    try { return localStorage.getItem(META_OWNER_UID) || ""; } catch (e) { return ""; }
  }

  function setOwnerUid(uid) {
    try {
      if (uid) localStorage.setItem(META_OWNER_UID, uid);
      else localStorage.removeItem(META_OWNER_UID);
    } catch (e) {}
  }

  function clearAllLocalQuizData(clearOwner) {
    suppressNotify = true;
    try {
      var toRemove = [];
      for (var i = 0; i < localStorage.length; i++) {
        var k = localStorage.key(i);
        if (!k) continue;
        if (isAnyQuizKey(k) || k.indexOf("atelier_cloud_interactions") === 0 || k.indexOf("atelier_cloud_updated_at") === 0) {
          toRemove.push(k);
        }
      }
      toRemove.forEach(function(k) {
        try { localStorage.removeItem(k); } catch (e) {}
      });
      if (clearOwner) setOwnerUid("");
    } finally {
      suppressNotify = false;
    }
  }

  function getInteractions() {
    try {
      var n = parseInt(localStorage.getItem(META_INTERACT) || "0", 10);
      return (isFinite(n) && n >= 0) ? Math.min(n, 100000000) : 0;
    } catch (e) { return 0; }
  }

  function bumpInteractions() {
    try {
      var next = getInteractions() + 1;
      localStorage.setItem(META_INTERACT, String(next));
      localStorage.setItem(META_UPDATED, String(Date.now()));
    } catch (e) {}
  }

  function getLocalUpdatedAt() {
    try {
      var n = parseInt(localStorage.getItem(META_UPDATED) || "0", 10);
      return (isFinite(n) && n >= 0) ? n : 0;
    } catch (e) { return 0; }
  }

  function captureLocalStorageMap() {
    var obj = {};
    try {
      for (var i = 0; i < localStorage.length; i++) {
        var k = localStorage.key(i);
        if (isOwnQuizKey(k)) {
          obj[k] = localStorage.getItem(k);
        }
      }
    } catch (e) {}
    return JSON.stringify(obj);
  }

  function isJsonObjStr(v) {
    if (typeof v !== "string") return false;
    var t = v.trim();
    return t.length >= 2 && t[0] === "{" && t[t.length - 1] === "}";
  }

  function safeParseObj(str) {
    try {
      var o = (typeof str === "string") ? JSON.parse(str) : str;
      return (o && typeof o === "object" && !Array.isArray(o)) ? o : null;
    } catch (e) { return null; }
  }

  function toInt(v, def) {
    var n = Number(v);
    return isFinite(n) ? Math.trunc(n) : (def || 0);
  }

  function toLong(v, def) {
    var n = Number(v);
    return isFinite(n) ? Math.floor(n) : (def || 0);
  }

  function mergeObjects(base, winner) {
    var out = Object.assign({}, base);
    Object.keys(winner).forEach(function(k) {
      var wv = winner[k];
      var bv = out[k];
      if (wv && typeof wv === "object" && !Array.isArray(wv) && bv && typeof bv === "object" && !Array.isArray(bv)) {
        out[k] = mergeObjects(bv, wv);
      } else {
        out[k] = wv;
      }
    });
    return out;
  }

  function normalizeDailyDateKey(key) {
    if (!key || typeof key !== "string") return "";
    var m = /^(\d{4})-(\d{1,2})-(\d{1,2})$/.exec(key.trim());
    if (!m) return "";
    var mm = m[2].length === 1 ? ("0" + m[2]) : m[2];
    var dd = m[3].length === 1 ? ("0" + m[3]) : m[3];
    return m[1] + "-" + mm + "-" + dd;
  }

  function mergeAttemptMaps(baseStr, winStr) {
    var b = safeParseObj(baseStr);
    var w = safeParseObj(winStr);
    if (!b || !w) return winStr || baseStr || "{}";
    var out = {};
    var keys = Object.keys(b).concat(Object.keys(w));
    var seen = {};
    keys.forEach(function(qid) {
      if (seen[qid]) return;
      seen[qid] = true;
      var bv = b[qid];
      var wv = w[qid];
      if (!bv || typeof bv !== "object") { out[qid] = wv; return; }
      if (!wv || typeof wv !== "object") { out[qid] = bv; return; }
      var bt = Math.max(toLong(bv.t), toLong(bv.ts));
      var wt = Math.max(toLong(wv.t), toLong(wv.ts));
      var newer = (wt > bt) ? wv : bv;
      var mc = Math.max(toInt(bv.c), toInt(wv.c));
      var mw = Math.max(toInt(bv.w), toInt(wv.w));
      var ma = Math.max(toInt(bv.a), toInt(wv.a), mc + mw);
      var mt = Math.max(bt, wt);
      var ml = 0;
      if (Object.prototype.hasOwnProperty.call(newer, "l")) ml = toInt(newer.l);
      else if (Object.prototype.hasOwnProperty.call(newer, "lastOk")) ml = toInt(newer.lastOk);
      else ml = (mc >= mw && mc > 0) ? 1 : 0;
      var m = Object.assign({}, bv, wv, newer, {
        a: ma,
        c: mc,
        w: mw,
        l: ml,
        lastOk: ml,
        t: mt,
        ts: mt
      });
      var ch = (newer.ch && String(newer.ch)) || (wv.ch && String(wv.ch)) || (bv.ch && String(bv.ch)) || "";
      if (ch) m.ch = ch;
      out[qid] = m;
    });
    return JSON.stringify(out);
  }

  function mergeMemoryMaps(baseStr, winStr) {
    var b = safeParseObj(baseStr);
    var w = safeParseObj(winStr);
    if (!b || !w) return winStr || baseStr || "{}";
    var out = {};
    var seen = {};
    Object.keys(b).concat(Object.keys(w)).forEach(function(qid) {
      if (seen[qid]) return;
      seen[qid] = true;
      var bv = b[qid];
      var wv = w[qid];
      if (!bv || typeof bv !== "object") { out[qid] = wv; return; }
      if (!wv || typeof wv !== "object") { out[qid] = bv; return; }
      var bt = Math.max(toLong(bv.t), toLong(bv.ts));
      var wt = Math.max(toLong(wv.t), toLong(wv.ts));
      var newer = (wt > bt) ? wv : bv;
      var nb = Object.prototype.hasOwnProperty.call(newer, "b") ? toInt(newer.b) : toInt(newer.box);
      var bw = Object.prototype.hasOwnProperty.call(bv, "w") ? toInt(bv.w) : toInt(bv.wrong);
      var ww = Object.prototype.hasOwnProperty.call(wv, "w") ? toInt(wv.w) : toInt(wv.wrong);
      var nw = Math.max(bw, ww);
      var nc = Math.max(toInt(bv.c), toInt(wv.c));
      var nt = Math.max(bt, wt);
      var ndue = Math.max(toLong(bv.due), toLong(wv.due));
      var m = Object.assign({}, bv, wv, newer, {
        b: nb,
        box: nb,
        w: nw,
        wrong: nw,
        c: nc,
        t: nt
      });
      if (ndue > 0) m.due = ndue;
      out[qid] = m;
    });
    return JSON.stringify(out);
  }

  function mergeRecallBoxMaps(baseStr, winStr) {
    var b = safeParseObj(baseStr);
    var w = safeParseObj(winStr);
    if (!b || !w) return winStr || baseStr || "{}";
    var out = {};
    var seen = {};
    Object.keys(b).concat(Object.keys(w)).forEach(function(qid) {
      if (seen[qid]) return;
      seen[qid] = true;
      var bv = b[qid];
      var wv = w[qid];
      if (!bv || typeof bv !== "object") { out[qid] = wv; return; }
      if (!wv || typeof wv !== "object") { out[qid] = bv; return; }
      var bt = toLong(bv.t);
      var wt = toLong(wv.t);
      var newer = (wt > bt) ? wv : bv;
      var due = Math.max(toLong(bv.n), toLong(bv.d), toLong(wv.n), toLong(wv.d));
      var nb = toInt(newer.b);
      var nt = Math.max(bt, wt);
      var m = Object.assign({}, bv, wv, newer, { b: nb, t: nt });
      if (due > 0) { m.n = due; m.d = due; }
      out[qid] = m;
    });
    return JSON.stringify(out);
  }

  function mergeDailyMaps(baseStr, winStr) {
    var b = safeParseObj(baseStr) || {};
    var w = safeParseObj(winStr) || {};
    var dates = {};
    function ingest(obj) {
      Object.keys(obj).forEach(function(k) {
        if (k === "d" || k === "c") return;
        var norm = normalizeDailyDateKey(k);
        if (!norm) return;
        var v = toInt(obj[k]);
        if (v > (dates[norm] || 0)) dates[norm] = v;
      });
      if (typeof obj.d === "string") {
        var normD = normalizeDailyDateKey(obj.d);
        if (normD) {
          var vc = toInt(obj.c);
          if (vc > (dates[normD] || 0)) dates[normD] = vc;
        }
      }
    }
    ingest(b);
    ingest(w);
    var out = {};
    var sortedKeys = Object.keys(dates).sort();
    sortedKeys.forEach(function(k) {
      out[k] = dates[k];
    });
    if (sortedKeys.length) {
      var latestKey = sortedKeys[sortedKeys.length - 1];
      out.d = latestKey;
      out.c = dates[latestKey];
    }
    return JSON.stringify(out);
  }

  function mergeMaxCountMaps(baseStr, winStr) {
    var b = safeParseObj(baseStr);
    var w = safeParseObj(winStr);
    if (!b || !w) return winStr || baseStr || "{}";
    var out = {};
    Object.keys(b).concat(Object.keys(w)).forEach(function(k) {
      var v = Math.max(toInt(b[k]), toInt(w[k]));
      if (v > 0) out[k] = v;
    });
    return JSON.stringify(out);
  }

  function mergeUnionFlagMaps(baseStr, winStr) {
    var b = safeParseObj(baseStr);
    var w = safeParseObj(winStr);
    if (!b || !w) return winStr || baseStr || "{}";
    var out = {};
    Object.keys(b).concat(Object.keys(w)).forEach(function(k) {
      var bv = b[k];
      var wv = w[k];
      if (!bv && !wv) return;
      if (typeof bv === "number" || typeof wv === "number") {
        out[k] = Math.max(toLong(bv, 0), toLong(wv, 0), 1);
      } else {
        out[k] = wv || bv;
      }
    });
    return JSON.stringify(out);
  }

  function mergeBestScoreMaps(baseStr, winStr, preferWin) {
    var b = safeParseObj(baseStr);
    var w = safeParseObj(winStr);
    if (!b || !w) return winStr || baseStr || "{}";
    var out = mergeObjects(preferWin ? b : w, preferWin ? w : b);
    Object.keys(b).forEach(function(k) {
      if (typeof b[k] === "number" && typeof w[k] === "number") {
        out[k] = Math.max(b[k], w[k]);
      }
    });
    return JSON.stringify(out);
  }

  function mergePrefsMaps(baseStr, winStr, preferWin) {
    var b = safeParseObj(baseStr);
    var w = safeParseObj(winStr);
    if (!b || !w) return winStr || baseStr || "{}";
    var first = preferWin ? b : w;
    var second = preferWin ? w : b;
    var out = mergeObjects(first, second);
    var lang = second.lang || second.optStyle || first.lang || first.optStyle || "";
    if (lang === "hi" || lang === "en" || lang === "bi") {
      out.lang = lang;
      out.optStyle = lang;
    }
    return JSON.stringify(out);
  }

  function mergeNestedStrMaps(baseStr, winStr) {
    try {
      var b = safeParseObj(baseStr);
      var w = safeParseObj(winStr);
      if (b && w) return JSON.stringify(mergeObjects(b, w));
    } catch (e) {}
    return winStr;
  }

  function mergeLocalStorageJson(localJson, cloudJson, preferCloudScalars) {
    var lObj = safeParseObj(localJson || "{}") || {};
    var cObj = safeParseObj(cloudJson || "{}") || {};
    var cleanLocal = {}, cleanCloud = {};
    Object.keys(lObj).forEach(function(k) { if (isOwnQuizKey(k)) cleanLocal[k] = lObj[k]; });
    Object.keys(cObj).forEach(function(k) { if (isOwnQuizKey(k)) cleanCloud[k] = cObj[k]; });
    var out = {};
    var allKeys = {};
    Object.keys(cleanLocal).forEach(function(k) { allKeys[k] = true; });
    Object.keys(cleanCloud).forEach(function(k) { allKeys[k] = true; });
    Object.keys(allKeys).forEach(function(k) {
      var lv = cleanLocal[k];
      var cv = cleanCloud[k];
      if (lv === undefined) { out[k] = cv; return; }
      if (cv === undefined) { out[k] = lv; return; }
      var baseStr = (typeof lv === "string") ? lv : JSON.stringify(lv);
      var cloudStr = (typeof cv === "string") ? cv : JSON.stringify(cv);
      if (k === "p1_att") {
        out[k] = mergeAttemptMaps(baseStr, cloudStr);
      } else if (k === "p1_mem") {
        out[k] = mergeMemoryMaps(baseStr, cloudStr);
      } else if (k === "r_box") {
        out[k] = mergeRecallBoxMaps(baseStr, cloudStr);
      } else if (k === "p1_daily") {
        out[k] = mergeDailyMaps(baseStr, cloudStr);
      } else if (k === "p1_ms_stars") {
        out[k] = mergeMaxCountMaps(baseStr, cloudStr);
      } else if (k === "r_bm" || k === "r_read" || k === "p1_know") {
        out[k] = mergeUnionFlagMaps(baseStr, cloudStr);
      } else if (k === "p1_best") {
        out[k] = mergeBestScoreMaps(baseStr, cloudStr, !!preferCloudScalars);
      } else if (k === "p1_prefs") {
        out[k] = mergePrefsMaps(baseStr, cloudStr, !!preferCloudScalars);
      } else if (k === "p1_streak_best") {
        out[k] = String(Math.max(toInt(baseStr), toInt(cloudStr)));
      } else if (isJsonObjStr(baseStr) && isJsonObjStr(cloudStr)) {
        out[k] = preferCloudScalars
          ? mergeNestedStrMaps(baseStr, cloudStr)
          : mergeNestedStrMaps(cloudStr, baseStr);
      } else {
        out[k] = preferCloudScalars ? cloudStr : baseStr;
      }
    });
    return JSON.stringify(out);
  }

  function parseNestedIfJson(val) {
    if (typeof val === "string") {
      var t = val.trim();
      if ((t[0] === "{" && t[t.length - 1] === "}") || (t[0] === "[" && t[t.length - 1] === "]")) {
        try {
          return parseNestedIfJson(JSON.parse(t));
        } catch (e) {
          return val;
        }
      }
      return val;
    }
    if (Array.isArray(val)) {
      return val.map(parseNestedIfJson);
    }
    if (val && typeof val === "object") {
      var out = {};
      Object.keys(val).forEach(function(k) {
        out[k] = parseNestedIfJson(val[k]);
      });
      return out;
    }
    return val;
  }

  function jsonValuesEqual(a, b) {
    if (a === b) return true;
    if (a == null || b == null) return a == null && b == null;
    if (typeof a === "number" && typeof b === "number") {
      return a === b;
    }
    if (Array.isArray(a) || Array.isArray(b)) {
      if (!Array.isArray(a) || !Array.isArray(b) || a.length !== b.length) return false;
      for (var i = 0; i < a.length; i++) {
        if (!jsonValuesEqual(a[i], b[i])) return false;
      }
      return true;
    }
    if (typeof a === "object" && typeof b === "object") {
      var keysA = Object.keys(a);
      var keysB = Object.keys(b);
      if (keysA.length !== keysB.length) return false;
      for (var j = 0; j < keysA.length; j++) {
        var k = keysA[j];
        if (!Object.prototype.hasOwnProperty.call(b, k)) return false;
        if (!jsonValuesEqual(a[k], b[k])) return false;
      }
      return true;
    }
    return String(a) === String(b);
  }

  function areScopedJsonSemanticallyEqual(jsonA, jsonB) {
    var objA = safeParseObj(jsonA || "{}");
    var objB = safeParseObj(jsonB || "{}");
    if (!objA || !objB) return String(jsonA || "") === String(jsonB || "");
    var cleanA = {};
    var cleanB = {};
    Object.keys(objA).forEach(function(k) { if (isOwnQuizKey(k)) cleanA[k] = parseNestedIfJson(objA[k]); });
    Object.keys(objB).forEach(function(k) { if (isOwnQuizKey(k)) cleanB[k] = parseNestedIfJson(objB[k]); });
    return jsonValuesEqual(cleanA, cleanB);
  }

  function applyLocalStorageJson(mergedJson) {
    var obj = {};
    try { obj = JSON.parse(mergedJson || "{}") || {}; } catch (e) { return false; }
    var changed = false;
    suppressNotify = true;
    try {
      Object.keys(obj).forEach(function(k) {
        if (!isOwnQuizKey(k)) return;
        var nextVal = (typeof obj[k] === "string") ? obj[k] : JSON.stringify(obj[k]);
        var curVal = localStorage.getItem(k);
        if (curVal !== nextVal) {
          try {
            localStorage.setItem(k, nextVal);
            changed = true;
          } catch (e) {}
        }
      });
    } finally {
      suppressNotify = false;
    }
    return changed;
  }

  function uint8ToBase64(bytes) {
    var chunks = [];
    var step = 0x8000;
    for (var i = 0; i < bytes.length; i += step) {
      chunks.push(String.fromCharCode.apply(null, bytes.subarray(i, i + step)));
    }
    return btoa(chunks.join(""));
  }

  function base64ToUint8(b64) {
    var bin = atob(b64);
    var bytes = new Uint8Array(bin.length);
    for (var i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    return bytes;
  }

  async function encodeForCloud(raw, maxChars) {
    var safe = (raw && raw.length) ? raw : "{}";
    if (safe.length <= 16000 && safe.length <= maxChars) return safe;
    async function tryGz(str) {
      if (typeof CompressionStream === "function" && typeof Blob === "function") {
        try {
          var rawBytes = new TextEncoder().encode(str);
          var gzStream = new Blob([rawBytes]).stream().pipeThrough(new CompressionStream("gzip"));
          var buf = await withTimeout(new Response(gzStream).arrayBuffer(), 8000, "Compress");
          var gz = GZ_PREFIX + uint8ToBase64(new Uint8Array(buf));
          if (gz.length < str.length && gz.length <= maxChars) return gz;
        } catch (e) {}
      }
      return null;
    }
    var gz1 = await tryGz(safe);
    if (gz1) return gz1;
    if (safe.length <= maxChars) return safe;
    // Never slice/truncate JSON mid-string. Prune disposable AI caches first.
    var root = safeParseObj(safe);
    if (root) {
      var caches = ["p1_ai_exp", "p1_ai_trans", "p1_ai_chap", "p1_ai_chat", "p1_ai_report"];
      for (var i = 0; i < caches.length; i++) {
        if (Object.prototype.hasOwnProperty.call(root, caches[i])) {
          delete root[caches[i]];
          var pruned = JSON.stringify(root);
          var gzP = await tryGz(pruned);
          if (gzP) return gzP;
          if (pruned.length <= maxChars) return pruned;
        }
      }
    }
    throw new Error("Progress payload exceeds cloud limit (" + maxChars + " chars). Upload aborted to prevent corrupting cloud.");
  }

  async function decodeFromCloud(encoded) {
    if (!encoded || typeof encoded !== "string") return "{}";
    if (encoded.indexOf(GZ_PREFIX) !== 0) return encoded;
    if (typeof DecompressionStream !== "function" || typeof Blob !== "function") {
      diagState.decodeStatus = "unsupported";
      throw new Error("Browser does not support gzip decompression (DecompressionStream). Sync halted to protect cloud progress.");
    }
    try {
      var bytes = base64ToUint8(encoded.slice(GZ_PREFIX.length));
      var plainStream = new Blob([bytes]).stream().pipeThrough(new DecompressionStream("gzip"));
      var txt = await withTimeout(new Response(plainStream).text(), 8000, "Decompress");
      if (!txt || !txt.trim()) {
        throw new Error("Decompressed cloud payload was empty.");
      }
      diagState.decodeStatus = "ok";
      return txt;
    } catch (e) {
      diagState.decodeStatus = "error";
      throw new Error("Cloud decompress failed (" + ((e && e.message) || "corrupt gzip") + "). Sync halted to protect cloud progress.");
    }
  }

  function currentThemeName() {
    var t = (document.documentElement.getAttribute("data-theme") || "dark").toLowerCase();
    if (t === "dark") return "NIGHT";
    if (t === "light") return "DAY";
    return t.toUpperCase().slice(0, 40) || "DAY";
  }

  function currentZoomInt() {
    var z = (typeof zm === "number" && isFinite(zm)) ? Math.round(zm) : 100;
    return Math.max(60, Math.min(220, z));
  }

  function currentScrollMetrics() {
    var sy = Math.round(window.scrollY || document.documentElement.scrollTop || 0);
    sy = Math.max(0, Math.min(5000000, sy));
    var maxS = Math.max(1, (document.documentElement.scrollHeight || 1) - window.innerHeight);
    var pct = Math.max(0, Math.min(100, Math.round((sy / maxS) * 1000) / 10));
    return { y: sy, pct: pct };
  }

  function friendlyAuthErr(e) {
    var code = (e && e.code) ? String(e.code) : "";
    if (code === "auth/unauthorized-domain") {
      return "Yeh website domain abhi Firebase Authorized Domains mein added nahi hai. Firebase Console -> Authentication -> Settings -> Authorized domains mein is domain ko add karein.";
    }
    if (code === "auth/popup-blocked") {
      return "Browser ne Google Sign-In popup block kar diya. Popup allow karke dubara try karein.";
    }
    if (code === "auth/popup-closed-by-user" || code === "auth/cancelled-popup-request") {
      return "";
    }
    if (code === "auth/operation-not-supported-in-this-environment") {
      return "Google Sign-In ke liye is HTML file ko http://localhost ya kisi hosted website par kholein.";
    }
    return (e && e.message) ? String(e.message) : "Sign-in fail ho gaya.";
  }

  async function ensureSdk() {
    if (!IS_HTTP) {
      throw new Error("Google Sign-In browser mein file:// par nahi chalta. Is HTML ko hosted website (GitHub Pages / Netlify) ya localhost par kholein.");
    }
    if (initPromise) return initPromise;
    initPromise = (async function() {
      var appMod = await withTimeout(import("https://www.gstatic.com/firebasejs/13.5.1/firebase-app.js"), 15000, "Firebase App SDK");
      var authMod = await withTimeout(import("https://www.gstatic.com/firebasejs/13.5.1/firebase-auth.js"), 15000, "Firebase Auth SDK");
      var fsMod = await withTimeout(import("https://www.gstatic.com/firebasejs/13.5.1/firebase-firestore.js"), 15000, "Firestore SDK");
      sdk = { appMod: appMod, authMod: authMod, fsMod: fsMod };
      var app = appMod.getApps().length ? appMod.getApps()[0] : appMod.initializeApp({
        apiKey: CFG.apiKey,
        authDomain: CFG.authDomain,
        projectId: CFG.projectId,
        storageBucket: CFG.storageBucket,
        messagingSenderId: CFG.messagingSenderId
      });
      auth = authMod.getAuth(app);
      try {
        db = fsMod.initializeFirestore(app, { experimentalAutoDetectLongPolling: true }, CFG.databaseId);
      } catch (e) {
        db = fsMod.getFirestore(app, CFG.databaseId);
      }
      authMod.onAuthStateChanged(auth, function(u) {
        detachSnapshotListener();
        currentUser = u || null;
        if (currentUser) {
          authErr = "";
          var prevOwner = getOwnerUid();
          var switchedAccount = (prevOwner && prevOwner !== currentUser.uid);
          if (switchedAccount) {
            // Protect multi-user privacy: wipe previous user's local quiz cache before loading new user.
            clearTimeout(uploadTimer);
            clearAllLocalQuizData(false);
            setOwnerUid(currentUser.uid);
            setBtnVisual("syncing", "Loading your account progress...");
            if (typeof toast === "function") toast("🔒 Switched account — loading your own progress");
            syncNow(true, true, true).then(function() {
              if (currentUser) attachSnapshotListener(currentUser.uid);
            });
          } else {
            setOwnerUid(currentUser.uid);
            setBtnVisual("ok", "Signed in: " + (currentUser.email || currentUser.displayName || "Google"));
            syncNow(false, true, false).then(function() {
              if (currentUser) attachSnapshotListener(currentUser.uid);
            });
          }
        } else {
          clearTimeout(uploadTimer);
          syncStatus = "idle";
          syncMsg = "Auto-sync ready";
          setBtnVisual("idle", "Google Sign-In & Firebase Cloud Sync");
        }
        renderModal();
      });
      return sdk;
    })();
    try {
      return await initPromise;
    } catch (e) {
      initPromise = null;
      throw e;
    }
  }

  var META_PROFILE_TS = "atelier_cloud_profile_ts_" + CFG.docKey;
  var PROFILE_UPDATE_INTERVAL_MS = 10 * 60 * 1000;
  var AUTO_UPLOAD_DEBOUNCE_MS = 15000;
  var quotaBlockedUntil = 0;

  function isQuotaErrorText(txt) {
    var s = String(txt || "").toLowerCase();
    return s.indexOf("(429)") >= 0 ||
      s.indexOf("quota limit exceeded") >= 0 ||
      s.indexOf("quota exceeded") >= 0 ||
      s.indexOf("resource-exhausted") >= 0 ||
      s.indexOf("resource_exhausted") >= 0;
  }

  function friendlyQuotaMessage() {
    return "Cloud free daily write limit poori ho gayi (429). Quota roz ~1:30 PM IST par reset hota hai. Aapke saare solved is device par SAFE hain — abhi ke liye neeche Export/Import JSON use kar sakte hain.";
  }

  async function updateUserProfile(uid, summaryText) {
    try {
      var lastProfTs = 0;
      try { lastProfTs = Math.floor(Number(localStorage.getItem(META_PROFILE_TS) || 0)); } catch (e) {}
      if (lastProfTs > 0 && (Date.now() - lastProfTs) < PROFILE_UPDATE_INTERVAL_MS) {
        return;
      }
      var ref = sdk.fsMod.doc(db, "users", uid);
      var snap = await withTimeout(sdk.fsMod.getDoc(ref), 10000, "Profile read");
      var rawName = (currentUser && (currentUser.displayName || (currentUser.email || "").split("@")[0])) || "Student";
      var displayName = String(rawName).trim().slice(0, 80) || "Student";
      var email = (currentUser && currentUser.email) ? String(currentUser.email).trim().slice(0, 160) : "";
      var summary = String(summaryText || "Synced from Web").slice(0, 240);
      if (snap.exists()) {
        var upd = {
          displayName: displayName,
          lastSyncSummary: summary,
          totalBackedUpItems: Math.max(1, Math.floor(Number(snap.data().totalBackedUpItems || 1))),
          updatedAt: sdk.fsMod.serverTimestamp()
        };
        if (email) upd.email = email;
        await withTimeout(sdk.fsMod.updateDoc(ref, upd), 10000, "Profile update");
      } else {
        var create = {
          userId: uid,
          displayName: displayName,
          lastSyncSummary: summary,
          totalBackedUpItems: 1,
          createdAt: sdk.fsMod.serverTimestamp(),
          updatedAt: sdk.fsMod.serverTimestamp()
        };
        if (email) create.email = email;
        await withTimeout(sdk.fsMod.setDoc(ref, create), 10000, "Profile create");
      }
      try { localStorage.setItem(META_PROFILE_TS, String(Date.now())); } catch (e) {}
    } catch (e) {}
  }

  function detachSnapshotListener() {
    if (unsubscribeSnapshot) {
      try { unsubscribeSnapshot(); } catch (e) {}
      unsubscribeSnapshot = null;
    }
  }

  function hydrateWebUi() {
    if (typeof window.__atelierCloudHydrate === "function") {
      try { window.__atelierCloudHydrate(); } catch (e) {}
    }
  }

  async function applyRemoteSnapshot(uid, snap) {
    if (!currentUser || currentUser.uid !== uid) return;
    if (snap && snap.metadata && snap.metadata.hasPendingWrites) return;
    if (snap && snap.metadata && snap.metadata.fromCache) {
      if (diagState.healthStatus !== "synced") diagState.source = "CACHE";
      return;
    }
    if (!snap || !snap.exists()) return;
    var owner = getOwnerUid();
    if (owner && owner !== uid) {
      diagState.healthStatus = "mismatch";
      diagState.lastError = "Account mismatch — open Backup to Restore Cloud or sign back in.";
      syncStatus = "err";
      syncMsg = diagState.lastError;
      setBtnVisual("err", syncMsg);
      renderModal();
      return;
    }
    if (syncStatus === "syncing") {
      pendingRemoteSnap = snap;
      return;
    }
    syncStatus = "syncing";
    diagState.healthStatus = "syncing";
    try {
      var existing = snap.data() || {};
      var cloudRaw = await decodeFromCloud(existing.localStorageJson || "{}");
      var localRaw = captureLocalStorageMap();
      var localUpdated = getLocalUpdatedAt();
      var cloudUpdated = Math.floor(Number(existing.clientUpdatedAt || 0));
      var cloudNewer = cloudUpdated > localUpdated;
      var mergedRaw = mergeLocalStorageJson(localRaw, cloudRaw, cloudNewer);
      var localDiffers = !areScopedJsonSemanticallyEqual(mergedRaw, localRaw);
      var cloudDiffers = !areScopedJsonSemanticallyEqual(mergedRaw, cloudRaw);
      var mergedChanged = applyLocalStorageJson(mergedRaw);
      if (localDiffers || mergedChanged) {
        try { localStorage.setItem(META_UPDATED, String(Math.max(localUpdated, cloudUpdated))); } catch (e) {}
        hydrateWebUi();
      }
      if (cloudDiffers) {
        pendingUploadAfterSync = true;
      }
      lastSyncAt = Date.now();
      var finalCloudPayload = cloudDiffers ? mergedRaw : cloudRaw;
      var serverTs = (existing.updatedAt && typeof existing.updatedAt.toMillis === "function") ? existing.updatedAt.toMillis() : 0;
      diagState.docId = snap.id || CFG.docKey;
      diagState.uidMask = maskUid(uid);
      diagState.dbTail = getRealDbTail();
      diagState.allDocCount = Math.max(1, diagState.allDocCount);
      diagState.localAttemptedCount = countAttemptedEntries(mergedRaw);
      diagState.cloudAttemptedCount = cloudDiffers ? diagState.localAttemptedCount : countAttemptedEntries(cloudRaw);
      diagState.rawAttKeys = countRawAttKeys(finalCloudPayload);
      diagState.payloadChars = finalCloudPayload.length;
      diagState.encChars = (typeof existing.localStorageJson === "string") ? existing.localStorageJson.length : 0;
      diagState.attHash = computeAttKeysHash(finalCloudPayload);
      diagState.clientUpdatedAtMs = cloudUpdated;
      diagState.serverUpdatedAtMs = serverTs;
      diagState.hasPendingWrites = !!(snap && snap.metadata && snap.metadata.hasPendingWrites);
      diagState.source = diagState.hasPendingWrites ? "PENDING" : ((snap && snap.metadata && snap.metadata.fromCache) ? "CACHE" : "SERVER");
      diagState.cloudUpdatedAt = serverTs || cloudUpdated;
      diagState.matchedDocCount = Math.max(1, diagState.matchedDocCount);
      diagState.decodeStatus = "ok";
      diagState.healthStatus = (diagState.source === "SERVER") ? "synced" : "idle";
      diagState.lastError = "";
      syncStatus = "ok";
      syncMsg = (localDiffers || mergedChanged) ? "Live synced with Firebase" : "Up to date with Firebase";
      setBtnVisual("ok", syncMsg);
    } catch (e) {
      syncStatus = "err";
      diagState.healthStatus = "error";
      diagState.lastError = (e && e.message) ? String(e.message) : "Live sync failed.";
      syncMsg = diagState.lastError;
      setBtnVisual("err", syncMsg);
    } finally {
      renderModal();
      if (pendingUploadAfterSync) {
        pendingUploadAfterSync = false;
        if (syncStatus !== "err" && quotaBlockedUntil <= Date.now()) {
          syncNow(false, false, false);
        }
      }
    }
  }

  function attachSnapshotListener(uid) {
    detachSnapshotListener();
    if (!uid || !sdk || !db || typeof sdk.fsMod.onSnapshot !== "function") return;
    var ref = sdk.fsMod.doc(db, "users", uid, "html_progress", CFG.docKey);
    unsubscribeSnapshot = sdk.fsMod.onSnapshot(ref, function(snap) {
      if (!currentUser || currentUser.uid !== uid) return;
      if (snap && snap.metadata && snap.metadata.hasPendingWrites) return;
      if (snap && snap.metadata && snap.metadata.fromCache) {
        if (diagState.healthStatus !== "synced") diagState.source = "CACHE";
        return;
      }
      applyRemoteSnapshot(uid, snap);
    }, function(err) {
      console.warn("[AtelierCloud] Realtime snapshot error:", err && err.message);
      syncStatus = "err";
      syncMsg = (err && err.message) ? String(err.message) : "Realtime sync disconnected.";
      setBtnVisual("err", syncMsg);
    });
  }

  async function syncNow(preferCloudOnly, allowReload, forceReloadAfterSwitch) {
    if (!currentUser || !sdk || !db) return;
    var uidCheck = currentUser.uid;
    var ownerCheck = getOwnerUid();
    if (ownerCheck && ownerCheck !== uidCheck && !preferCloudOnly) {
      diagState.healthStatus = "mismatch";
      diagState.lastError = "Account mismatch — tap Restore Cloud to load this account or sign back in.";
      syncStatus = "err";
      syncMsg = diagState.lastError;
      setBtnVisual("err", syncMsg);
      renderModal();
      return;
    }
    if (syncStatus === "syncing") {
      pendingUploadAfterSync = true;
      return;
    }
    syncStatus = "syncing";
    diagState.healthStatus = "syncing";
    diagState.lastError = "";
    setBtnVisual("syncing", "Syncing...");
    setStage("Reading cloud progress...");
    try {
      var uid = currentUser.uid;
      var ref = sdk.fsMod.doc(db, "users", uid, "html_progress", CFG.docKey);
      var colRef = sdk.fsMod.collection(db, "users", uid, "html_progress");
      var matchingDocs = [];
      var exactDocData = null;
      var exactDocExists = false;

      var snapSource = "SERVER";
      var hasPending = false;
      var allDocCount = 0;
      var allDocSummaries = [];
      diagState.uidMask = maskUid(uid);
      diagState.dbTail = getRealDbTail();
      diagState.writeVerify = "";
      if (typeof sdk.fsMod.getDocsFromServer === "function" || typeof sdk.fsMod.getDocs === "function") {
        var colSnap = await readCollectionFromServer(colRef);
        if (colSnap && colSnap.metadata && colSnap.metadata.hasPendingWrites) {
          hasPending = true;
          snapSource = "PENDING";
        } else if (colSnap && colSnap.metadata && colSnap.metadata.fromCache) {
          snapSource = "CACHE";
        }
        colSnap.forEach(function(dSnap) {
          allDocCount++;
          var d = dSnap.data() || {};
          if (dSnap.metadata && dSnap.metadata.hasPendingWrites) {
            hasPending = true;
            snapSource = "PENDING";
          } else if (dSnap.metadata && dSnap.metadata.fromCache && snapSource === "SERVER") {
            snapSource = "CACHE";
          }
          allDocSummaries.push(formatDocSummary(dSnap.id, d, dSnap.metadata));
          var rk = String(d.docKey || dSnap.id || "");
          var src = String(d.sourceUri || "").trim();
          if (rk === CFG.docKey || dSnap.id === CFG.docKey || src === CFG.sourceUri) {
            matchingDocs.push({ id: dSnap.id, data: d, meta: dSnap.metadata });
            if (dSnap.id === CFG.docKey) {
              exactDocExists = true;
              exactDocData = d;
            }
          }
        });
      } else {
        var snap = await readDocFromServer(ref);
        if (snap && snap.metadata && snap.metadata.hasPendingWrites) {
          hasPending = true;
          snapSource = "PENDING";
        } else if (snap && snap.metadata && snap.metadata.fromCache) {
          snapSource = "CACHE";
        }
        if (snap.exists()) {
          allDocCount = 1;
          exactDocExists = true;
          exactDocData = snap.data() || {};
          allDocSummaries.push(formatDocSummary(snap.id, exactDocData, snap.metadata));
          matchingDocs.push({ id: snap.id, data: exactDocData, meta: snap.metadata });
        }
      }

      var localRaw = captureLocalStorageMap();
      var localUpdated = getLocalUpdatedAt();
      var nowMs = Math.floor(Date.now());
      var scr = currentScrollMetrics();
      var interactions = Math.max(0, Math.min(100000000, Math.floor(Number(getInteractions() || 0))));
      var mergedChanged = false;
      diagState.allDocCount = allDocCount;
      diagState.matchedDocCount = matchingDocs.length;
      diagState.allDocIds = allDocSummaries.join(", ");
      diagState.hasPendingWrites = hasPending;

      if (hasPending) {
        // SDK write queue has an uncommitted local mutation overlaying getDocsFromServer.
        // Fetch the true server document via REST so we merge safely without losing anything.
        try {
          var restCur = await readDocViaRest(uid, CFG.docKey);
          if (restCur && restCur.exists && restCur.data) {
            exactDocExists = true;
            exactDocData = restCur.data;
            matchingDocs.push({ id: CFG.docKey, data: restCur.data, meta: { hasPendingWrites: false, fromCache: false }, fromRest: true });
          } else if (restCur && !restCur.exists) {
            exactDocExists = false;
            exactDocData = null;
          }
        } catch (re) {}
      }

      if (matchingDocs.length > 0) {
        setStage("Merging quiz progress...");
        matchingDocs.sort(function(a, b) {
          return Math.floor(Number(a.data.clientUpdatedAt || 0)) - Math.floor(Number(b.data.clientUpdatedAt || 0));
        });
        var mergedCloudRaw = "{}";
        var maxCloudUpdated = 0;
        var maxInteractions = interactions;
        var latestDoc = exactDocData || matchingDocs[matchingDocs.length - 1].data || {};
        for (var i = 0; i < matchingDocs.length; i++) {
          var rec = matchingDocs[i].data || {};
          var decRaw = await decodeFromCloud(rec.localStorageJson || "{}");
          mergedCloudRaw = mergeLocalStorageJson(mergedCloudRaw, decRaw, true);
          var cu = Math.floor(Number(rec.clientUpdatedAt || 0));
          if (cu > maxCloudUpdated) maxCloudUpdated = cu;
          var ic = Math.max(0, Math.min(100000000, Math.floor(Number(rec.interactionCount || 0))));
          if (ic > maxInteractions) maxInteractions = ic;
        }
        var cloudNewer = !!preferCloudOnly || maxCloudUpdated > localUpdated;
        var mergedRaw = mergeLocalStorageJson(localRaw, mergedCloudRaw, cloudNewer);
        var localDiffers = !areScopedJsonSemanticallyEqual(mergedRaw, localRaw);
        var cloudDiffers = !areScopedJsonSemanticallyEqual(mergedRaw, mergedCloudRaw) || !exactDocExists;
        mergedChanged = applyLocalStorageJson(mergedRaw);
        if (localDiffers || mergedChanged) {
          try { localStorage.setItem(META_UPDATED, String(Math.max(localUpdated, maxCloudUpdated))); } catch (e) {}
          hydrateWebUi();
        }
        var didUpload = (!preferCloudOnly && (cloudDiffers || hasPending));
        var uploadedEncLen = 0;
        var safeDom = ((typeof latestDoc.domStateJson === "string") ? latestDoc.domStateJson : "{}").slice(0, 120000);
        var safeBookmarks = ((typeof latestDoc.bookmarksJson === "string") ? latestDoc.bookmarksJson : "[]").slice(0, 120000);
        var safeNotes = ((typeof latestDoc.notesText === "string") ? latestDoc.notesText : "").slice(0, 60000);
        var usedRestWrite = false;
        var writePayloadObj = null;
        if (didUpload) {
          setStage("Uploading merged progress...");
          var enc = await encodeForCloud(mergedRaw, MAX_LS_CHARS);
          uploadedEncLen = enc.length;
          var targetClientTs = Math.max(nowMs, maxCloudUpdated);
          writePayloadObj = {
            title: CFG.title,
            sourceUri: CFG.sourceUri,
            lastScrollY: scr.y,
            scrollPercent: scr.pct,
            localStorageJson: enc,
            domStateJson: safeDom,
            bookmarksJson: safeBookmarks,
            notesText: safeNotes,
            readerTheme: currentThemeName(),
            zoomPercent: currentZoomInt(),
            interactionCount: maxInteractions,
            clientUpdatedAt: targetClientTs
          };
          if (hasPending) {
            // Bypass wedged SDK write stream with a direct HTTPS Firestore REST commit.
            setStage("Flushing pending write via HTTPS...");
            usedRestWrite = true;
            await commitViaRest(uid, CFG.docKey, writePayloadObj, !exactDocExists);
          } else {
            try {
              if (exactDocExists) {
                await withTimeout(sdk.fsMod.updateDoc(ref, {
                  title: writePayloadObj.title,
                  sourceUri: writePayloadObj.sourceUri,
                  lastScrollY: writePayloadObj.lastScrollY,
                  scrollPercent: writePayloadObj.scrollPercent,
                  localStorageJson: writePayloadObj.localStorageJson,
                  domStateJson: writePayloadObj.domStateJson,
                  bookmarksJson: writePayloadObj.bookmarksJson,
                  notesText: writePayloadObj.notesText,
                  readerTheme: writePayloadObj.readerTheme,
                  zoomPercent: writePayloadObj.zoomPercent,
                  interactionCount: writePayloadObj.interactionCount,
                  clientUpdatedAt: writePayloadObj.clientUpdatedAt,
                  updatedAt: sdk.fsMod.serverTimestamp()
                }), 12000, "Cloud upload");
              } else {
                await withTimeout(sdk.fsMod.setDoc(ref, {
                  userId: uid,
                  docKey: CFG.docKey,
                  title: writePayloadObj.title,
                  sourceUri: writePayloadObj.sourceUri,
                  lastScrollY: writePayloadObj.lastScrollY,
                  scrollPercent: writePayloadObj.scrollPercent,
                  localStorageJson: writePayloadObj.localStorageJson,
                  domStateJson: writePayloadObj.domStateJson,
                  bookmarksJson: writePayloadObj.bookmarksJson,
                  notesText: writePayloadObj.notesText,
                  readerTheme: writePayloadObj.readerTheme,
                  zoomPercent: writePayloadObj.zoomPercent,
                  interactionCount: writePayloadObj.interactionCount,
                  clientUpdatedAt: writePayloadObj.clientUpdatedAt,
                  createdAt: sdk.fsMod.serverTimestamp(),
                  updatedAt: sdk.fsMod.serverTimestamp()
                }), 12000, "Cloud upload");
              }
            } catch (sdkWriteErr) {
              setStage("Retrying upload via HTTPS...");
              usedRestWrite = true;
              await commitViaRest(uid, CFG.docKey, writePayloadObj, !exactDocExists);
            }
          }
          await updateUserProfile(uid, "Web synced " + CFG.docKey);
        }
        setOwnerUid(uid);
        lastSyncAt = Date.now();
        var chosenDoc = matchingDocs.find(function(m) { return m.id === CFG.docKey && m.fromRest; }) ||
          matchingDocs.find(function(m) { return m.id === CFG.docKey; }) ||
          matchingDocs[matchingDocs.length - 1];
        var chosenData = (chosenDoc && chosenDoc.data) || {};
        var verifyErr = "";
        var finalCloudPayload = didUpload ? mergedRaw : mergedCloudRaw;
        var verifiedEncLen = (typeof chosenData.localStorageJson === "string") ? chosenData.localStorageJson.length : 0;
        var verifiedClientTs = maxCloudUpdated;
        var verifiedServerTs = chosenData.serverUpdatedAtMs || ((chosenData.updatedAt && typeof chosenData.updatedAt.toMillis === "function") ? chosenData.updatedAt.toMillis() : 0);
        var verifiedPending = hasPending;
        var verifiedSource = snapSource;
        var verifiedWriteState = "";
        if (didUpload) {
          setStage("Verifying server save...");
          var verifiedViaRest = false;
          if (!usedRestWrite) {
            try {
              var vSnap = await readDocFromServer(ref);
              var vMeta = vSnap && vSnap.metadata;
              verifiedPending = !!(vMeta && vMeta.hasPendingWrites);
              verifiedSource = verifiedPending ? "PENDING" : ((vMeta && vMeta.fromCache) ? "CACHE" : "SERVER");
              if (vSnap && vSnap.exists()) {
                var vData = vSnap.data() || {};
                verifiedEncLen = (typeof vData.localStorageJson === "string") ? vData.localStorageJson.length : 0;
                verifiedClientTs = Math.floor(Number(vData.clientUpdatedAt || 0));
                verifiedServerTs = (vData.updatedAt && typeof vData.updatedAt.toMillis === "function") ? vData.updatedAt.toMillis() : 0;
                var vDec = await decodeFromCloud(vData.localStorageJson || "{}");
                finalCloudPayload = vDec;
                if (verifiedEncLen === uploadedEncLen && !verifiedPending && verifiedSource === "SERVER") {
                  verifiedWriteState = "ok";
                }
              }
            } catch (ve) {}
          }
          if (verifiedWriteState !== "ok" && writePayloadObj) {
            // If SDK write stayed PENDING or failed verify, commit & verify directly over HTTPS REST.
            try {
              if (!usedRestWrite) {
                setStage("Confirming save via HTTPS...");
                await commitViaRest(uid, CFG.docKey, writePayloadObj, !exactDocExists);
                usedRestWrite = true;
              }
              var rCheck = await readDocViaRest(uid, CFG.docKey);
              if (rCheck && rCheck.exists && rCheck.data) {
                verifiedViaRest = true;
                verifiedPending = false;
                verifiedSource = "SERVER";
                verifiedEncLen = String(rCheck.data.localStorageJson || "").length;
                verifiedClientTs = Math.floor(Number(rCheck.data.clientUpdatedAt || 0));
                verifiedServerTs = Math.floor(Number(rCheck.data.serverUpdatedAtMs || 0));
                finalCloudPayload = await decodeFromCloud(rCheck.data.localStorageJson || "{}");
                if (verifiedEncLen === uploadedEncLen) {
                  verifiedWriteState = "ok_rest";
                  verifyErr = "";
                } else {
                  verifiedWriteState = "mismatch";
                  verifyErr = "Server read-back mismatch: uploaded " + uploadedEncLen + " chars, server returned " + verifiedEncLen + " chars.";
                }
              } else {
                verifiedWriteState = "mismatch";
                verifyErr = "Server read-back missing doc after HTTPS commit.";
              }
            } catch (re2) {
              verifiedWriteState = "unverified";
              verifyErr = (re2 && re2.message) ? String(re2.message) : "HTTPS verify failed.";
            }
          }
          if (verifiedViaRest && verifiedServerTs > 0) {
            // Replace summary entry for this doc so "All:" reflects live server commit immediately.
            diagState.allDocIds = allDocSummaries.map(function(s) {
              return s.indexOf(CFG.docKey + "(") === 0
                ? (CFG.docKey + "(" + verifiedEncLen + "c," + Math.floor(verifiedServerTs / 1000) + ",REST)")
                : s;
            }).join(", ");
          }
        } else if (hasPending) {
          // Read-only (Restore Cloud) while SDK had pending overlay: report true REST server doc.
          try {
            var rOnly = await readDocViaRest(uid, CFG.docKey);
            if (rOnly && rOnly.exists && rOnly.data) {
              verifiedPending = false;
              verifiedSource = "SERVER";
              verifiedEncLen = String(rOnly.data.localStorageJson || "").length;
              verifiedClientTs = Math.floor(Number(rOnly.data.clientUpdatedAt || 0));
              verifiedServerTs = Math.floor(Number(rOnly.data.serverUpdatedAtMs || 0));
              finalCloudPayload = await decodeFromCloud(rOnly.data.localStorageJson || "{}");
              verifiedWriteState = "rest_read";
              diagState.allDocIds = allDocSummaries.map(function(s) {
                return s.indexOf(CFG.docKey + "(") === 0
                  ? (CFG.docKey + "(" + verifiedEncLen + "c," + Math.floor(verifiedServerTs / 1000) + ",REST)")
                  : s;
              }).join(", ");
            }
          } catch (roErr) {}
        }
        diagState.docId = (chosenDoc && chosenDoc.id) || CFG.docKey;
        diagState.localAttemptedCount = countAttemptedEntries(mergedRaw);
        diagState.cloudAttemptedCount = countAttemptedEntries(finalCloudPayload);
        diagState.rawAttKeys = countRawAttKeys(finalCloudPayload);
        diagState.payloadChars = finalCloudPayload.length;
        diagState.encChars = verifiedEncLen;
        diagState.attHash = computeAttKeysHash(finalCloudPayload);
        diagState.clientUpdatedAtMs = verifiedClientTs;
        diagState.serverUpdatedAtMs = verifiedServerTs;
        diagState.hasPendingWrites = verifiedPending;
        diagState.writeVerify = verifiedWriteState;
        diagState.source = verifiedSource;
        diagState.cloudUpdatedAt = verifiedServerTs || verifiedClientTs;
        diagState.decodeStatus = "ok";
        if (verifyErr) {
          if (isQuotaErrorText(verifyErr)) {
            quotaBlockedUntil = Date.now() + 10 * 60 * 1000;
            clearTimeout(uploadTimer);
            uploadTimer = null;
            pendingUploadAfterSync = false;
            verifyErr = friendlyQuotaMessage();
          }
          diagState.healthStatus = "error";
          diagState.lastError = verifyErr;
          syncStatus = "err";
          syncMsg = verifyErr;
          setBtnVisual("err", syncMsg);
        } else if (verifiedPending || verifiedSource !== "SERVER") {
          diagState.healthStatus = "mismatch";
          diagState.lastError = "Read came from " + verifiedSource + " (pending=" + verifiedPending + ") — server not confirmed.";
          syncStatus = "err";
          syncMsg = diagState.lastError;
          setBtnVisual("err", syncMsg);
        } else {
          diagState.healthStatus = "synced";
          diagState.lastError = "";
          syncStatus = "ok";
          syncMsg = usedRestWrite ? "Synced & verified via HTTPS!" : (mergedChanged ? "Cloud progress merged!" : "Up to date with Firebase");
          setBtnVisual("ok", syncMsg);
        }
        if (mergedChanged && allowReload && !forceReloadAfterSwitch) {
          if (typeof toast === "function") toast("☁️ Cloud stats updated live!");
        } else if (forceReloadAfterSwitch && allowReload && !reloadScheduled) {
          reloadScheduled = true;
          if (typeof toast === "function") toast("☁️ Synced! Refreshing...");
          setTimeout(function() { location.reload(); }, 650);
        }
      } else if (!preferCloudOnly) {
        setStage("Uploading progress to Firebase...");
        var encCreate = await encodeForCloud(localRaw, MAX_LS_CHARS);
        await withTimeout(sdk.fsMod.setDoc(ref, {
          userId: uid,
          docKey: CFG.docKey,
          title: CFG.title,
          sourceUri: CFG.sourceUri,
          lastScrollY: scr.y,
          scrollPercent: scr.pct,
          localStorageJson: encCreate,
          domStateJson: "{}",
          bookmarksJson: "[]",
          notesText: "",
          readerTheme: currentThemeName(),
          zoomPercent: currentZoomInt(),
          interactionCount: interactions,
          clientUpdatedAt: nowMs,
          createdAt: sdk.fsMod.serverTimestamp(),
          updatedAt: sdk.fsMod.serverTimestamp()
        }), 18000, "Cloud upload");
        await updateUserProfile(uid, "Uploaded from Web: " + CFG.docKey);
        setOwnerUid(uid);
        lastSyncAt = Date.now();
        var createVerifyErr = "";
        var createPayload = localRaw;
        var createEncLen = encCreate.length;
        var createClientTs = nowMs;
        var createServerTs = 0;
        var createPending = false;
        var createSource = snapSource;
        var createVerifyState = "";
        try {
          var cvSnap = await readDocFromServer(ref);
          var cvMeta = cvSnap && cvSnap.metadata;
          createPending = !!(cvMeta && cvMeta.hasPendingWrites);
          createSource = createPending ? "PENDING" : ((cvMeta && cvMeta.fromCache) ? "CACHE" : "SERVER");
          if (cvSnap && cvSnap.exists()) {
            var cvData = cvSnap.data() || {};
            createEncLen = (typeof cvData.localStorageJson === "string") ? cvData.localStorageJson.length : 0;
            createClientTs = Math.floor(Number(cvData.clientUpdatedAt || 0));
            createServerTs = (cvData.updatedAt && typeof cvData.updatedAt.toMillis === "function") ? cvData.updatedAt.toMillis() : 0;
            createPayload = await decodeFromCloud(cvData.localStorageJson || "{}");
            createVerifyState = (createEncLen === encCreate.length && !createPending && createSource === "SERVER") ? "ok" : "mismatch";
            if (createVerifyState === "mismatch") {
              createVerifyErr = "Server read-back mismatch after create: uploaded " + encCreate.length + " chars, server returned " + createEncLen + " chars.";
            }
          } else {
            createVerifyState = "mismatch";
            createVerifyErr = "Server read-back missing doc after create.";
          }
        } catch (cve) {
          createVerifyState = "unverified";
          createVerifyErr = "Server verify failed: " + ((cve && cve.message) ? String(cve.message) : "unknown error");
        }
        diagState.docId = CFG.docKey;
        diagState.allDocCount = Math.max(1, allDocCount);
        diagState.matchedDocCount = 1;
        diagState.localAttemptedCount = countAttemptedEntries(localRaw);
        diagState.cloudAttemptedCount = countAttemptedEntries(createPayload);
        diagState.rawAttKeys = countRawAttKeys(createPayload);
        diagState.payloadChars = createPayload.length;
        diagState.encChars = createEncLen;
        diagState.attHash = computeAttKeysHash(createPayload);
        diagState.clientUpdatedAtMs = createClientTs;
        diagState.serverUpdatedAtMs = createServerTs;
        diagState.hasPendingWrites = createPending;
        diagState.writeVerify = createVerifyState;
        diagState.source = createSource;
        diagState.cloudUpdatedAt = createServerTs || createClientTs;
        diagState.decodeStatus = "ok";
        if (createVerifyErr) {
          diagState.healthStatus = "error";
          diagState.lastError = createVerifyErr;
          syncStatus = "err";
          syncMsg = createVerifyErr;
          setBtnVisual("err", syncMsg);
        } else {
          diagState.healthStatus = "synced";
          diagState.lastError = "";
          syncStatus = "ok";
          syncMsg = "Uploaded progress to Firebase!";
          setBtnVisual("ok", syncMsg);
        }
      } else {
        setOwnerUid(uid);
        lastSyncAt = Date.now();
        diagState.docId = "";
        diagState.matchedDocCount = 0;
        diagState.localAttemptedCount = countAttemptedEntries(localRaw);
        diagState.cloudAttemptedCount = 0;
        diagState.rawAttKeys = countRawAttKeys(localRaw);
        diagState.payloadChars = 0;
        diagState.encChars = 0;
        diagState.clientUpdatedAtMs = 0;
        diagState.serverUpdatedAtMs = 0;
        diagState.hasPendingWrites = hasPending;
        diagState.source = snapSource;
        diagState.cloudUpdatedAt = 0;
        diagState.decodeStatus = "ok";
        diagState.healthStatus = (snapSource === "SERVER") ? "synced" : "idle";
        diagState.lastError = "";
        syncStatus = "ok";
        syncMsg = "Fresh account — no cloud backup yet for this quiz.";
        setBtnVisual("ok", syncMsg);
        if (forceReloadAfterSwitch && allowReload && !reloadScheduled) {
          reloadScheduled = true;
          setTimeout(function() { location.reload(); }, 650);
        }
      }
    } catch (e) {
      syncStatus = "err";
      var code = (e && e.code) ? ("[" + e.code + "] ") : "";
      var errTxt = code + ((e && e.message) ? String(e.message) : "Cloud sync failed.");
      if (isQuotaErrorText(errTxt)) {
        quotaBlockedUntil = Date.now() + 10 * 60 * 1000;
        clearTimeout(uploadTimer);
        uploadTimer = null;
        pendingUploadAfterSync = false;
        errTxt = friendlyQuotaMessage();
      }
      diagState.healthStatus = "error";
      diagState.lastError = errTxt;
      syncMsg = errTxt;
      setBtnVisual("err", syncMsg);
    } finally {
      renderModal();
      if (pendingUploadAfterSync) {
        pendingUploadAfterSync = false;
        pendingRemoteSnap = null;
        if (syncStatus !== "err" && quotaBlockedUntil <= Date.now()) {
          setTimeout(function() { syncNow(false, false, false); }, 3000);
        }
      } else if (pendingRemoteSnap) {
        var deferredSnap = pendingRemoteSnap;
        pendingRemoteSnap = null;
        if (currentUser && quotaBlockedUntil <= Date.now()) applyRemoteSnapshot(currentUser.uid, deferredSnap);
      }
    }
  }

  async function doGoogleSignIn() {
    authErr = "";
    renderModal();
    try {
      var s = await ensureSdk();
      var provider = new s.authMod.GoogleAuthProvider();
      provider.setCustomParameters({ prompt: "select_account" });
      await s.authMod.signInWithPopup(auth, provider);
    } catch (e) {
      var msg = friendlyAuthErr(e);
      if (msg) authErr = msg;
      renderModal();
    }
  }

  async function doSignOut(clearLocal) {
    clearTimeout(uploadTimer);
    detachSnapshotListener();
    pendingUploadAfterSync = false;
    pendingRemoteSnap = null;
    if (clearLocal) {
      clearAllLocalQuizData(true);
    }
    if (auth && sdk) {
      try { await sdk.authMod.signOut(auth); } catch (e) {}
    }
    currentUser = null;
    syncStatus = "idle";
    syncMsg = clearLocal ? "Signed out & local data cleared" : "Signed out";
    setBtnVisual("idle", "Google Sign-In & Firebase Cloud Sync");
    if (clearLocal && !reloadScheduled) {
      reloadScheduled = true;
      setTimeout(function() { location.reload(); }, 400);
    }
    renderModal();
  }

  function el(tag, cls, txt) {
    var node = document.createElement(tag);
    if (cls) node.className = cls;
    if (txt !== undefined && txt !== null) node.textContent = String(txt);
    return node;
  }

  function renderModal() {
    var body = document.getElementById("cloudModalBody");
    if (!body) return;
    body.textContent = "";

    if (!IS_HTTP) {
      body.appendChild(el("div", "cloud-box err",
        "Google Sign-In browser mein file:// par kaam nahi karta. Is HTML file ko hosted website (GitHub Pages / Netlify) ya localhost par kholein."));
      return;
    }

    if (!currentUser) {
      body.appendChild(el("p", "cloud-desc",
        "Google se sign in karke apne quiz attempts, bookmarks aur settings ko Android app ke saath safely sync karein. SSC aur Computer alag-alag save hote hain, aur har user ka account private rehta hai."));
      if (authErr) {
        body.appendChild(el("div", "cloud-box err", authErr));
      }
      var signBtn = el("button", "cloud-btn-main", "🔐 Sign in with Google");
      signBtn.onclick = doGoogleSignIn;
      body.appendChild(signBtn);
      return;
    }

    var uName = currentUser.displayName || (currentUser.email || "Student").split("@")[0];
    var userCard = el("div", "cloud-user");
    userCard.appendChild(el("div", "cloud-av", uName.slice(0, 1).toUpperCase()));
    var uInfo = el("div", "cloud-uinfo");
    uInfo.appendChild(el("div", "cloud-uname", uName));
    if (currentUser.email) uInfo.appendChild(el("div", "cloud-uemail", currentUser.email));
    userCard.appendChild(uInfo);
    body.appendChild(userCard);

    refreshLocalDiagCount();
    var boxCls = "cloud-box" + (syncStatus === "ok" ? " ok" : (syncStatus === "err" ? " err" : ""));
    var stLine = syncMsg + (lastSyncAt ? (" • " + fmtTime(lastSyncAt)) : "");
    body.appendChild(el("div", boxCls, stLine));

    var diagBox = el("div", "cloud-diag-card");
    var diagHead = el("div", "cloud-diag-head");
    diagHead.appendChild(el("span", "cloud-diag-title", "Cloud Sync Diagnostics"));
    var badgeTxt = diagState.healthStatus === "synced"
      ? (diagState.localAttemptedCount === diagState.cloudAttemptedCount ? "● Healthy" : "● Check Counts")
      : (diagState.healthStatus === "mismatch" ? "▲ Mismatch" : (diagState.healthStatus === "error" ? "● Error" : "○ " + diagState.healthStatus));
    var badgeCls = "cloud-diag-badge " + ((diagState.healthStatus === "synced" && diagState.localAttemptedCount === diagState.cloudAttemptedCount)
      ? "ok" : ((diagState.healthStatus === "error" || diagState.healthStatus === "mismatch") ? "err" : "warn"));
    diagHead.appendChild(el("span", badgeCls, badgeTxt));
    diagBox.appendChild(diagHead);
    var shownUid = diagState.uidMask || maskUid(currentUser.uid);
    var acctTxt = "Account: " + (currentUser.email || currentUser.displayName || "Google") + " · UID: " + shownUid;
    diagBox.appendChild(el("div", "cloud-diag-row", acctTxt));
    diagBox.appendChild(el("div", "cloud-diag-row", "DB: " + (diagState.dbTail || getRealDbTail())));
    diagBox.appendChild(el("div", "cloud-diag-row", "Local Solved (p1_att): " + diagState.localAttemptedCount));
    diagBox.appendChild(el("div", "cloud-diag-row", "Cloud Solved (p1_att): " + diagState.cloudAttemptedCount + (diagState.cloudUpdatedAt ? (" · " + fmtTime(diagState.cloudUpdatedAt)) : "")));
    diagBox.appendChild(el("div", "cloud-diag-row", (diagState.source ? ("Source: " + diagState.source + " · ") : "") + "Pending: " + (diagState.hasPendingWrites ? "yes" : "no") + (diagState.writeVerify ? (" · Verify: " + diagState.writeVerify) : "")));
    diagBox.appendChild(el("div", "cloud-diag-row", "cTs: " + (diagState.clientUpdatedAtMs || 0) + " · sTs: " + (diagState.serverUpdatedAtMs || 0)));
    diagBox.appendChild(el("div", "cloud-diag-row", "Raw: " + diagState.rawAttKeys + " · Hash: " + (diagState.attHash || "—")));
    diagBox.appendChild(el("div", "cloud-diag-row", "Enc: " + diagState.encChars + " · Payload: " + diagState.payloadChars + " chars · Docs: " + diagState.matchedDocCount + "/" + diagState.allDocCount));
    if (diagState.allDocIds) {
      diagBox.appendChild(el("div", "cloud-diag-row", "All: " + diagState.allDocIds));
    }
    diagBox.appendChild(el("div", "cloud-diag-row", "Doc: " + (diagState.docId || diagState.docKey) + " · Decode: " + diagState.decodeStatus));
    if (diagState.lastError) {
      diagBox.appendChild(el("div", "cloud-diag-row err", diagState.lastError));
    }
    var diagCopyBtn = el("button", "cloud-link", "📋 Copy Diagnostics");
    diagCopyBtn.type = "button";
    diagCopyBtn.style.marginTop = "6px";
    diagCopyBtn.onclick = function() {
      var report = [
        "Platform: Web",
        acctTxt,
        "DB: " + (diagState.dbTail || getRealDbTail()),
        "Local p1_att: " + diagState.localAttemptedCount,
        "Cloud p1_att: " + diagState.cloudAttemptedCount,
        diagState.cloudUpdatedAt ? ("Cloud Updated: " + fmtTime(diagState.cloudUpdatedAt)) : "",
        diagState.clientUpdatedAtMs ? ("clientUpdatedAt: " + diagState.clientUpdatedAtMs) : "",
        diagState.serverUpdatedAtMs ? ("serverUpdatedAt: " + diagState.serverUpdatedAtMs) : "",
        diagState.source ? ("Source: " + diagState.source) : "",
        "Pending: " + (diagState.hasPendingWrites ? "yes" : "no"),
        diagState.writeVerify ? ("Verify: " + diagState.writeVerify) : "",
        "p1_att raw keys: " + diagState.rawAttKeys,
        diagState.attHash ? ("p1_att hash: " + diagState.attHash) : "",
        "Enc chars: " + diagState.encChars,
        "Payload chars: " + diagState.payloadChars,
        "All Docs: " + diagState.allDocCount,
        diagState.allDocIds ? ("All Doc IDs: " + diagState.allDocIds) : "",
        "Matched Docs: " + diagState.matchedDocCount,
        diagState.docId ? ("Doc ID: " + diagState.docId) : "",
        "Doc Key: " + diagState.docKey,
        "Decode: " + diagState.decodeStatus,
        "Health: " + diagState.healthStatus,
        "Last Sync: " + (lastSyncAt ? fmtTime(lastSyncAt) : "never"),
        diagState.lastError ? ("Error: " + diagState.lastError) : ""
      ].filter(Boolean).join("\n");
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(report).then(function() {
          if (typeof toast === "function") toast("📋 Diagnostics copied!");
        }).catch(function() {
          if (typeof toast === "function") toast("Copy failed");
        });
      } else {
        if (typeof toast === "function") toast("Clipboard unavailable");
      }
    };
    diagBox.appendChild(diagCopyBtn);
    body.appendChild(diagBox);

    var acts = el("div", "cloud-acts");
    var syncBtn = el("button", "cloud-btn-sec", "🔄 Force Merge & Sync");
    syncBtn.disabled = (syncStatus === "syncing");
    syncBtn.onclick = function() { syncNow(false, true, false); };
    var resBtn = el("button", "cloud-btn-sec", "⬇️ Restore Cloud");
    resBtn.disabled = (syncStatus === "syncing");
    resBtn.onclick = function() { syncNow(true, true, false); };
    acts.appendChild(syncBtn);
    acts.appendChild(resBtn);
    body.appendChild(acts);

    var foot = el("div", "cloud-foot");
    var clearOutBtn = el("button", "cloud-link", "🧹 Clear & Sign Out");
    clearOutBtn.title = "Shared PC/browser ke liye: local quiz data saaf karke sign out karein";
    clearOutBtn.onclick = function() { doSignOut(true); };
    var outBtn = el("button", "cloud-link", "Sign Out");
    outBtn.onclick = function() { doSignOut(false); };
    foot.appendChild(clearOutBtn);
    foot.appendChild(outBtn);
    body.appendChild(foot);

    var aiDet = document.createElement("details");
    aiDet.className = "cloud-ai-details";
    var aiSum = document.createElement("summary");
    var hasAppId = !!getSavedWebAppId();
    aiSum.textContent = hasAppId ? "✨ Gemini Web AI: Configured ▾" : "✨ Gemini Web AI Setup (Optional) ▾";
    aiDet.appendChild(aiSum);
    var aiHint = document.createElement("div");
    aiHint.style.opacity = "0.82";
    aiHint.style.marginTop = "5px";
    aiHint.textContent = "Website par Gemini AI bina API key ke Firebase AI Logic se chalta hai. Agar Firebase Web App ID maange to yahan paste karein.";
    aiDet.appendChild(aiHint);
    var aiInp = document.createElement("input");
    aiInp.type = "text";
    aiInp.placeholder = "1:760664480742:web:xxxxxxxxxxxx";
    aiInp.value = getSavedWebAppId();
    aiDet.appendChild(aiInp);
    var aiSaveBtn = document.createElement("button");
    aiSaveBtn.className = "cloud-ai-save";
    aiSaveBtn.type = "button";
    aiSaveBtn.textContent = "Save Web App ID";
    aiSaveBtn.onclick = function() {
      saveWebAppId(aiInp.value);
      aiSum.textContent = getSavedWebAppId() ? "✨ Gemini Web AI: Configured ▾" : "✨ Gemini Web AI Setup (Optional) ▾";
      if (typeof toast === "function") toast(getSavedWebAppId() ? "✅ Gemini Web App ID saved" : "Cleared Web App ID");
    };
    aiDet.appendChild(aiSaveBtn);
    body.appendChild(aiDet);
  }

  var AI_APP_ID_KEY = "atelier_web_ai_appid";
  var AI_RECAP_KEY = "atelier_web_ai_recaptcha";
  var aiMod = null;
  var appCheckMod = null;
  var aiInstance = null;
  var aiInitPromise = null;
  var AI_MODELS = ["gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-2.5-flash"];

  function getSavedWebAppId() {
    try { return (localStorage.getItem(AI_APP_ID_KEY) || "").trim(); } catch (e) { return ""; }
  }
  function getSavedRecaptchaKey() {
    try { return (localStorage.getItem(AI_RECAP_KEY) || "").trim(); } catch (e) { return ""; }
  }
  function saveRecaptchaKey(val) {
    try {
      var clean = String(val || "").trim();
      if (clean) localStorage.setItem(AI_RECAP_KEY, clean);
      else localStorage.removeItem(AI_RECAP_KEY);
    } catch (e) {}
    resetAiClient();
  }
  function saveWebAppId(val) {
    try {
      var clean = String(val || "").trim();
      if (clean) localStorage.setItem(AI_APP_ID_KEY, clean);
      else localStorage.removeItem(AI_APP_ID_KEY);
    } catch (e) {}
    resetAiClient();
  }
  function resetAiClient() {
    aiInstance = null;
    aiInitPromise = null;
  }

  function extractJsonText(raw) {
    var s = String(raw == null ? "" : raw).trim();
    var m = s.match(/```(?:json)?\s*([\s\S]*?)```/i);
    if (m && m[1]) s = m[1].trim();
    var i = s.indexOf("{"), j = s.lastIndexOf("}");
    if (i >= 0 && j > i) return s.slice(i, j + 1);
    return s;
  }

  function friendlyAiErr(e) {
    var msg = (e && e.message) ? String(e.message) : String(e || "Gemini AI error");
    if (/no-app-id|app.?id/i.test(msg)) {
      return "Firebase Web App ID missing. Project Settings → Add Web App karke appId neeche paste karein.";
    }
    if (/app.?check|recaptcha|attest|403|forbidden/i.test(msg)) {
      var tail = msg.length > 420 ? ("..." + msg.slice(-400)) : msg;
      return "App Check / Domain blocked (" + location.hostname + "). Firebase Console → App Check me apna Web App register karke domain allow karein. Detail: " + tail;
    }
    if (/quota|429|resource.?exhausted/i.test(msg)) {
      return "Gemini rate limit / quota reached. Thodi der baad dubara try karein.";
    }
    if (/offline|network|failed to fetch|timeout/i.test(msg)) {
      return "Network slow ya offline hai. Internet check karke retry karein.";
    }
    return msg.slice(0, 260);
  }

  async function ensureAiReady() {
    if (!IS_HTTP) {
      throw new Error("Website AI ke liye is file ko https/http (GitHub Pages / localhost) par kholein.");
    }
    if (aiInstance) return aiInstance;
    if (aiInitPromise) return aiInitPromise;
    aiInitPromise = (async function() {
      await ensureSdk();
      if (!aiMod) {
        aiMod = await withTimeout(import("https://www.gstatic.com/firebasejs/13.5.1/firebase-ai.js"), 15000, "Firebase AI SDK");
      }
      var webAppId = getSavedWebAppId();
      var aiApp = null;
      if (webAppId) {
        var existing = sdk.appMod.getApps().find(function(a) { return a.name === "atelier_ai"; });
        if (existing && existing.options && existing.options.appId === webAppId) {
          aiApp = existing;
        } else {
          var appName = existing ? ("atelier_ai_" + Date.now()) : "atelier_ai";
          aiApp = sdk.appMod.initializeApp({
            apiKey: CFG.apiKey,
            authDomain: CFG.authDomain,
            projectId: CFG.projectId,
            storageBucket: CFG.storageBucket,
            messagingSenderId: CFG.messagingSenderId,
            appId: webAppId
          }, appName);
        }
      } else {
        aiApp = sdk.appMod.getApps()[0];
      }
      var savedRecap = getSavedRecaptchaKey();
      if (savedRecap === "6LcsEUQuAAAAAI2M06mN8wQY_SDTNWjyxefx0PmR") { try { localStorage.removeItem(AI_RECAP_KEY); } catch(_){} savedRecap = ""; }
      var activeRecapKey = savedRecap || CFG.recaptchaSiteKey;
      if (activeRecapKey && activeRecapKey.toLowerCase() !== "none") {
        try {
          if (!appCheckMod) {
            appCheckMod = await withTimeout(import("https://www.gstatic.com/firebasejs/13.5.1/firebase-app-check.js"), 10000, "App Check SDK");
          }
          appCheckMod.initializeAppCheck(aiApp, {
            provider: new appCheckMod.ReCaptchaEnterpriseProvider(activeRecapKey),
            isTokenAutoRefreshEnabled: true
          });
        } catch (acErr) {
          // Keep going gracefully if App Check is already initialized or domain isn't allowlisted yet.
          console.warn("[AtelierWebAi] AppCheck init skipped:", acErr && acErr.message);
        }
      }
      aiInstance = aiMod.getAI(aiApp, { backend: new aiMod.GoogleAIBackend() });
      return aiInstance;
    })();
    try {
      return await aiInitPromise;
    } catch (e) {
      aiInitPromise = null;
      throw e;
    }
  }

  async function callGeminiWithFallback(promptText, systemText, genConfig) {
    var ai = await ensureAiReady();
    var lastErr = null;
    for (var i = 0; i < AI_MODELS.length; i++) {
      var modelName = AI_MODELS[i];
      var timeoutMs = i === 0 ? 22000 : 28000;
      try {
        var opts = {
          model: modelName,
          generationConfig: genConfig || { maxOutputTokens: 2048 }
        };
        if (systemText) opts.systemInstruction = systemText;
        var model = aiMod.getGenerativeModel(ai, opts);
        var res = await withTimeout(model.generateContent(promptText), timeoutMs, "Gemini (" + modelName + ")");
        var out = res && res.response ? res.response.text() : "";
        if (out && String(out).trim()) return String(out);
        throw new Error("Empty response from " + modelName);
      } catch (err) {
        lastErr = err;
        var m = String((err && err.message) || err || "");
        // Immediately surface hard config/auth/app-check errors without wasting retries.
        if (/no-app-id|app.?check|recaptcha|403|forbidden|api.?key|permission/i.test(m)) {
          throw err;
        }
        console.warn("[AtelierWebAi] Fallback from " + modelName + ":", m);
      }
    }
    throw lastErr || new Error("Gemini AI response failed.");
  }

  var STUDY_SYS = "You are an expert Indian competitive exam coach for modern RRB NTPC (2025-2026 CBT-1 & CBT-2) and SSC (CGL/CHSL/MTS/GD) GK, Current Affairs 2026 & Computer Awareness. Focus on Statement I/II, Assertion-Reason, exception traps, -1/3 negative marking control, bilingual Hindi+English clarity, and exact facts/dates/articles/shortcuts.";

  window.AtelierWebAi = {
    resetClient: resetAiClient,
    saveWebAppId: saveWebAppId,
    requestCoachAnalysis: function(payloadJson) {
      (async function() {
        try {
          var parsedIn = {};
          try { parsedIn = JSON.parse(payloadJson || "{}"); } catch (_) {}
          var subjList = Array.isArray(parsedIn.subjects)
            ? parsedIn.subjects.map(function(s) { return s.si + "=" + s.name; }).join(", ")
            : "";
          var prompt = [
            "Analyze this student's quiz & reading telemetry JSON and give smart Weak vs Easy topic advice.",
            "Return ONLY valid JSON (no markdown fences) with these exact keys:",
            "{",
            '  "readinessLabel": "Short Hindi/Hinglish badge e.g. मजबूत, मध्यम, सुधार जरूरी",',
            '  "coachSummary": "2-3 sentence Hindi/Hinglish analysis of attempts, accuracy, easy vs weak pattern",',
            '  "weakFocus": "Specific weak subjects/chapters and why to prioritize them now",',
            '  "easyWins": "Easy or high-accuracy subjects/chapters to revise fast for confidence & bonus marks",',
            '  "recommendedAction": "Clear 1-line next action label",',
            '  "suggestedSubjectIndex": integer (' + (subjList || "valid subject index") + "),",
            '  "suggestedMode": "weak_quiz" | "read_facts" | "recall" | "easy_boost",',
            '  "actionSteps": ["3 to 4 crisp actionable steps in Hindi/Hinglish"]',
            "}",
            "Telemetry JSON:",
            String(payloadJson || "{}")
          ].join("\n");
          var raw = await callGeminiWithFallback(prompt, STUDY_SYS, {
            responseMimeType: "application/json",
            maxOutputTokens: 3072
          });
          var jsonStr = extractJsonText(raw);
          JSON.parse(jsonStr); // validate
          if (typeof window.__onGeminiCoachResult === "function") window.__onGeminiCoachResult(jsonStr);
        } catch (e) {
          if (typeof window.__onGeminiAiError === "function") window.__onGeminiAiError(friendlyAiErr(e));
        }
      })();
    },
    requestChapterLineFacts: function(payloadJson) {
      (async function() {
        try {
          var inp = {};
          try { inp = JSON.parse(payloadJson || "{}"); } catch (_) {}
          var prompt = [
            "Create high-yield exam Line-by-Line Facts and NEW MCQs for this chapter.",
            "Subject: " + (inp.subjectName || ""),
            "Chapter: " + (inp.chapterName || ""),
            inp.existingFacts && inp.existingFacts.length ? ("Avoid duplicating: " + inp.existingFacts.join(" | ")) : "",
            inp.weakSamples && inp.weakSamples.length ? ("Student struggled with: " + inp.weakSamples.join(" | ")) : "",
            "Return ONLY valid JSON matching:",
            "{",
            '  "lineFacts": ["8 to 12 crisp textbook one-liner facts in simple Hindi"],',
            '  "mcqs": [{"prompt":"question in Hindi","options":["correct answer at index 0","wrong 1","wrong 2","wrong 3"],"explanation":"1-2 line Hindi explanation"}]',
            "}",
            "Include 4 to 5 brand-new MCQs with exactly 4 options where index 0 MUST be the correct answer."
          ].filter(Boolean).join("\n");
          var raw = await callGeminiWithFallback(prompt, STUDY_SYS, {
            responseMimeType: "application/json",
            maxOutputTokens: 4096
          });
          var obj = JSON.parse(extractJsonText(raw));
          var facts = Array.isArray(obj.lineFacts) ? obj.lineFacts.map(function(x) { return String(x || "").trim(); }).filter(Boolean) : [];
          var rawMcqs = Array.isArray(obj.mcqs) ? obj.mcqs : [];
          var normMcqs = rawMcqs.map(function(m) {
            var p = String((m && (m.prompt || m.p)) || "").trim();
            var o = (m && (Array.isArray(m.options) ? m.options : (Array.isArray(m.o) ? m.o : []))) || [];
            o = o.map(function(v) { return String(v || "").trim(); }).filter(Boolean).slice(0, 4);
            while (o.length < 4) o.push("None of these");
            var e = String((m && (m.explanation || m.e)) || "").trim();
            return p ? { p: p, o: o, e: e } : null;
          }).filter(Boolean);
          var normalized = JSON.stringify({
            subjectName: inp.subjectName || "",
            chapterName: inp.chapterName || "",
            lineFacts: facts,
            mcqs: normMcqs
          });
          if (typeof window.__onGeminiChapterResult === "function") window.__onGeminiChapterResult(normalized);
        } catch (e) {
          if (typeof window.__onGeminiAiError === "function") window.__onGeminiAiError(friendlyAiErr(e));
        }
      })();
    },
    requestQuestionHelp: function(reqJson) {
      (async function() {
        try {
          var req = {};
          try { req = JSON.parse(reqJson || "{}"); } catch (_) {}
          var prompt = String(req.prompt || reqJson || "");
          if (req.context) prompt = "Topic: " + req.context + "\n\n" + prompt;
          var raw = await callGeminiWithFallback(prompt, STUDY_SYS, {
            responseMimeType: "application/json",
            maxOutputTokens: 2048
          });
          if (typeof window.__onGeminiHelpResult === "function") window.__onGeminiHelpResult(raw);
        } catch (e) {
          if (typeof window.__onGeminiAiError === "function") window.__onGeminiAiError(friendlyAiErr(e));
        }
      })();
    },
    requestCustomTest: function(payloadJson) {
      (async function() {
        try {
          var inp = {};
          try { inp = JSON.parse(payloadJson || "{}"); } catch (_) {}
          var diff = String(inp.difficulty || "mixed");
          var cnt = Math.max(3, Math.min(25, Number(inp.count || 10)));
          var diffGuide = diff === "ntpc_2026"
            ? "Modern RRB NTPC 2025-2026 CBT-1/CBT-2 BILINGUAL (Hindi + English) level: Statement I & II, Assertion-Reason, exception traps, close distractors."
            : (diff === "easy"
            ? "Easy foundational high-scoring exam questions."
            : (diff === "hard"
              ? "Hard tricky exam questions (elimination, comparisons, exact years/articles/shortcuts)."
              : (diff === "medium"
                ? "Standard SSC CGL/CHSL Medium difficulty."
                : "Mix Easy (30%), Medium (45%), Hard (25%).")));
          var prompt = [
            "Build a custom " + (inp.exam || "SSC") + " mock test.",
            "Subject: " + (inp.subjectName || "General"),
            "Topic: " + (inp.topic || "Mixed"),
            "Difficulty: " + diff + " — " + diffGuide,
            "Exact question count: " + cnt,
            "Return ONLY valid JSON (no markdown fences):",
            "{",
            '  "title": "Short catchy title",',
            '  "difficulty": "' + diff + '",',
            '  "topic": "' + (inp.topic || "Mixed") + '",',
            '  "summary": "1-line focus summary",',
            '  "mcqs": [{"p":"Question in Hindi (with English terms where helpful)","o":["CORRECT answer at index 0","Wrong 1","Wrong 2","Wrong 3"],"e":"Crisp 1-2 line explanation","diff":"Easy|Medium|Hard"}]',
            "}",
            "CRITICAL: index 0 of 'o' MUST ALWAYS be the exact correct answer."
          ].join("\n");
          var raw = await callGeminiWithFallback(prompt, STUDY_SYS, {
            responseMimeType: "application/json",
            maxOutputTokens: 6144
          });
          if (typeof window.__onGeminiTestResult === "function") window.__onGeminiTestResult(raw);
        } catch (e) {
          if (typeof window.__onGeminiAiError === "function") window.__onGeminiAiError(friendlyAiErr(e));
        }
      })();
    },
    requestTutorPlan: function(payloadJson) {
      (async function() {
        try {
          var inp = {};
          try { inp = JSON.parse(payloadJson || "{}"); } catch (_) {}
          var tel = inp.telemetry || {};
          var subjList = Array.isArray(tel.subjects)
            ? tel.subjects.map(function(s) { return s.si + "=" + s.name; }).join(", ")
            : "";
          var prompt = [
            "Create a practical TODAY study plan (~35-60 mins) for this " + (tel.exam || "SSC") + " student using their real telemetry.",
            "Return ONLY valid JSON:",
            "{",
            '  "greeting": "Short motivating 1-line Hinglish greeting",',
            '  "focusReason": "Why these weak & easy topics were chosen",',
            '  "totalMinutes": 45,',
            '  "blocks": [{"label":"Block title","minutes":15,"mode":"weak_quiz"|"easy_boost"|"read_facts"|"ai_test","subjectIndex":0,"chapterHint":"short topic","goal":"1 crisp line"}]',
            "}",
            "Use 3 to 4 blocks. Valid subjectIndex: " + (subjList || "0"),
            "Telemetry: " + JSON.stringify(tel)
          ].join("\n");
          var raw = await callGeminiWithFallback(prompt, STUDY_SYS, {
            responseMimeType: "application/json",
            maxOutputTokens: 2048
          });
          if (typeof window.__onGeminiPlanResult === "function") window.__onGeminiPlanResult(raw);
        } catch (e) {
          if (typeof window.__onGeminiAiError === "function") window.__onGeminiAiError(friendlyAiErr(e));
        }
      })();
    },
    requestTutorChat: function(payloadJson) {
      (async function() {
        try {
          var inp = {};
          try { inp = JSON.parse(payloadJson || "{}"); } catch (_) {}
          var tel = inp.telemetry || {};
          var hist = Array.isArray(inp.history) ? inp.history : [];
          var convo = hist.map(function(m) {
            return (m.role === "user" ? "Student: " : "Tutor: ") + String(m.text || "");
          }).join("\n");
          var prompt = [
            "You are a friendly, sharp personal " + (inp.exam || "SSC") + " GK Tutor.",
            "Personalize every answer using the student's real telemetry (weak topics, easy topics, accuracy). Give mnemonics, exam traps, study tips, or mini quizzes clearly.",
            "Telemetry: " + JSON.stringify(tel),
            "Conversation:",
            convo,
            "Return ONLY valid JSON:",
            '{"reply":"Clear formatted Hindi/Hinglish answer (use **bold** and bullet lines cleanly)","followUps":["3 short follow-up prompt chips"]}'
          ].join("\n");
          var raw = await callGeminiWithFallback(prompt, STUDY_SYS, {
            responseMimeType: "application/json",
            maxOutputTokens: 2048
          });
          if (typeof window.__onGeminiChatResult === "function") window.__onGeminiChatResult(raw);
        } catch (e) {
          if (typeof window.__onGeminiAiError === "function") window.__onGeminiAiError(friendlyAiErr(e));
        }
      })();
    },
    requestDiag100Prescription: function(payloadJson) {
      (async function() {
        try {
          var inp = {};
          try { inp = JSON.parse(payloadJson || "{}"); } catch (_) {}
          var prompt = String(inp.androidPrompt || "");
          if (!prompt) {
            prompt = "Analyze this SSC GK + Computer 100-marks test result and return JSON with headline, marksToTarget, verdict, mustStudyNow, easyBoosters, computerAdvice, weekPlan:\n" + JSON.stringify(inp.payload || inp);
          }
          var raw = await callGeminiWithFallback(prompt, STUDY_SYS, {
            responseMimeType: "application/json",
            maxOutputTokens: 3072
          });
          if (typeof window.__onGeminiDiag100Result === "function") window.__onGeminiDiag100Result(raw);
        } catch (e) {
          if (typeof window.__onGeminiAiError === "function") window.__onGeminiAiError(friendlyAiErr(e));
        }
      })();
    }
  };

  window.openCloudModal = function() {
    var m = document.getElementById("cloudModal");
    if (!m) return;
    m.classList.add("open");
    renderModal();
    if (IS_HTTP && !initPromise) {
      ensureSdk().catch(function(e) {
        authErr = friendlyAuthErr(e);
        renderModal();
      });
    }
  };
  window.closeCloudModal = function() {
    var m = document.getElementById("cloudModal");
    if (m) m.classList.remove("open");
  };
  window.__atelierCloudNotify = function(key) {
    if (suppressNotify || !isOwnQuizKey(key)) return;
    bumpInteractions();
    if (!currentUser || !IS_HTTP) return;
    if (getOwnerUid() && getOwnerUid() !== currentUser.uid) return;
    if (quotaBlockedUntil > Date.now()) return;
    clearTimeout(uploadTimer);
    uploadTimer = setTimeout(function() { syncNow(false, false, false); }, AUTO_UPLOAD_DEBOUNCE_MS);
  };

  window.__atelierCloudFlush = function() {
    if (!currentUser || !IS_HTTP) return;
    if (getOwnerUid() && getOwnerUid() !== currentUser.uid) return;
    if (quotaBlockedUntil > Date.now()) return;
    clearTimeout(uploadTimer);
    uploadTimer = null;
    syncNow(false, false, false);
  };

  window.__atelierGetCloudSummary = function() {
    refreshLocalDiagCount();
    return {
      signedIn: !!currentUser,
      email: (currentUser && (currentUser.email || currentUser.displayName)) || "",
      shortUid: (currentUser && currentUser.uid) ? currentUser.uid.slice(-6) : "",
      status: syncStatus,
      msg: syncMsg,
      authErr: authErr,
      lastSyncAt: lastSyncAt,
      isHttp: IS_HTTP,
      diagnostics: Object.assign({}, diagState)
    };
  };

  window.__atelierForceCloudSync = function() {
    return syncNow(false, true, false);
  };

  window.__atelierRefreshCloudUi = function() {
    setBtnVisual(syncStatus, syncMsg);
  };

  window.__atelierCloudInternal = {
    mergeLocalStorageJson: mergeLocalStorageJson,
    applyLocalStorageJson: applyLocalStorageJson,
    captureLocalStorageMap: captureLocalStorageMap
  };

  if (typeof document !== "undefined" && document.addEventListener) {
    document.addEventListener("visibilitychange", function() {
      if (document.visibilityState === "hidden" && uploadTimer) {
        window.__atelierCloudFlush();
      }
    });
  }
  if (typeof window !== "undefined" && window.addEventListener) {
    window.addEventListener("pagehide", function() {
      if (uploadTimer) window.__atelierCloudFlush();
    });
  }

  document.addEventListener("keydown", function(e) {
    if (e.key === "Escape") window.closeCloudModal();
  });

  if (IS_HTTP) {
    ensureSdk().catch(function() {});
  }
})();
