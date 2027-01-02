package com.example.data.ssc

import android.content.Context
import com.example.cloud.CloudSyncSummary
import com.example.cloud.CloudSyncUiState
import com.example.cloud.HtmlCloudSyncManager
import com.example.data.LocalStudySuiteRepository
import com.example.data.local.HtmlDocumentDao
import com.example.data.local.HtmlDocumentEntity
import com.example.data.local.PanDrawDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Single source of truth for SSC + Computer progress inside the Android app.
 * Reads and writes the EXACT p1_* and r_* keys inside HtmlDocumentEntity.savedLocalStorageJson
 * for asset://ssc_master_workspace.html so Native Compose, HTML Viewer, and the GitHub Pages
 * website share 100% live bidirectional sync via HtmlCloudSyncManager.
 */
class SscSyncedProgressStore(context: Context) {

    private val appContext = context.applicationContext
    private val db = PanDrawDatabase.getInstance(appContext)
    private val htmlDao: HtmlDocumentDao = db.htmlDocumentDao()
    private val syncManager = HtmlCloudSyncManager.getInstance(appContext)
    private val writeMutex = Mutex()

    val syncState: StateFlow<CloudSyncUiState> = syncManager.syncState
    val lastCloudSyncAt: StateFlow<Long> = syncManager.lastCloudSyncAt

    @Volatile
    private var cachedJson: String? = null

    @Volatile
    private var cachedSnapshot: SscProgressSnapshot? = null

    private suspend fun ensureEntity(): HtmlDocumentEntity {
        val existing = htmlDao.getBySourceUri(SscQuestionBankRepository.BUNDLED_SOURCE_URI)
        if (existing != null) return existing
        val synced = runCatching {
            LocalStudySuiteRepository(
                context = appContext,
                notebookDao = db.notebookDao(),
                pdfDao = db.pdfDocumentDao(),
                studyDao = db.studySessionDao(),
                drawingDao = db.savedDrawingDao(),
                htmlDao = db.htmlDocumentDao(),
            ).syncBundledHtmlWorkspace()
        }.getOrNull()
        if (synced != null) return synced
        val now = System.currentTimeMillis()
        val id = htmlDao.upsert(
            HtmlDocumentEntity(
                title = "SSC मास्टर (GK + Computer)",
                filePath = "",
                sourceUri = SscQuestionBankRepository.BUNDLED_SOURCE_URI,
                savedLocalStorageJson = "{}",
                createdAt = now,
                updatedAt = now,
            )
        )
        return htmlDao.getById(id) ?: HtmlDocumentEntity(
            id = id,
            title = "SSC मास्टर (GK + Computer)",
            filePath = "",
            sourceUri = SscQuestionBankRepository.BUNDLED_SOURCE_URI,
            savedLocalStorageJson = "{}",
            createdAt = now,
            updatedAt = now,
        )
    }

    suspend fun loadSnapshot(): SscProgressSnapshot = withContext(Dispatchers.IO) {
        val entity = ensureEntity()
        val raw = entity.savedLocalStorageJson
        val prevJson = cachedJson
        val prevSnap = cachedSnapshot
        if (prevJson != null && prevSnap != null && raw == prevJson) {
            return@withContext prevSnap
        }
        decodeSnapshot(raw).also {
            cachedJson = raw
            cachedSnapshot = it
        }
    }

    fun startRealtimeSync() {
        syncManager.startRealtimeSync(htmlDao)
    }

    fun flushCloudSync() {
        syncManager.flushPendingUploadsNow(htmlDao)
    }

    fun observeProgressSnapshots(): Flow<SscProgressSnapshot> = flow {
        ensureEntity()
        emitAll(
            htmlDao.observeBySourceUri(SscQuestionBankRepository.BUNDLED_SOURCE_URI)
                .filterNotNull()
                .distinctUntilChangedBy { it.savedLocalStorageJson }
                .map { entity ->
                    val raw = entity.savedLocalStorageJson
                    val prevJson = cachedJson
                    val prevSnap = cachedSnapshot
                    if (prevJson != null && prevSnap != null && raw == prevJson) {
                        prevSnap
                    } else {
                        decodeSnapshot(raw).also {
                            cachedJson = raw
                            cachedSnapshot = it
                        }
                    }
                }
        )
    }

    suspend fun syncNow(preferCloudOnly: Boolean = false): Result<CloudSyncSummary> = withContext(Dispatchers.IO) {
        ensureEntity()
        syncManager.syncAllNow(htmlDao, preferCloudOnly)
    }

    private suspend fun mutateRawStorage(mutator: (JSONObject) -> Unit): SscProgressSnapshot =
        writeMutex.withLock {
            withContext(Dispatchers.IO) {
                val entity = ensureEntity()
                val root = runCatching { JSONObject(entity.savedLocalStorageJson.ifBlank { "{}" }) }
                    .getOrDefault(JSONObject())
                mutator(root)
                val nextJson = root.toString()
                val now = System.currentTimeMillis()
                val nextInteractions = entity.interactionCount + 1
                htmlDao.updateProgress(
                    id = entity.id,
                    scrollY = entity.lastScrollY,
                    scrollPercent = entity.scrollPercent,
                    localStorageJson = nextJson,
                    domStateJson = entity.savedDomStateJson,
                    bookmarksJson = entity.bookmarksJson,
                    notesText = entity.notesText,
                    readerTheme = entity.readerTheme,
                    zoomPercent = entity.zoomPercent,
                    interactionCount = nextInteractions,
                    updatedAt = now,
                )
                val updated = entity.copy(
                    savedLocalStorageJson = nextJson,
                    interactionCount = nextInteractions,
                    updatedAt = now,
                )
                syncManager.scheduleUpload(updated)
                decodeSnapshotFromRoot(root).also {
                    cachedJson = nextJson
                    cachedSnapshot = it
                }
            }
        }

    data class AttemptEntry(
        val qid: String,
        val ok: Boolean,
        val chapter: String = "",
        val chosenOption: Int = -1,
        val timeTakenMs: Long = 0L,
        val mode: String = "practice",
    )

    private fun applyAttemptToRoot(
        root: JSONObject,
        att: JSONObject,
        mem: JSONObject,
        entry: AttemptEntry,
        now: Long,
    ): Boolean {
        var newlyMastered = false
        val aItem = att.optJSONObject(entry.qid) ?: JSONObject()
        val prevA = maxOf(aItem.optInt("a", 0), aItem.optInt("c", 0) + aItem.optInt("w", 0))
        val prevC = aItem.optInt("c", 0)
        val prevW = aItem.optInt("w", 0)
        aItem.put("a", prevA + 1)
        if (entry.ok) {
            aItem.put("c", prevC + 1)
            aItem.put("l", 1)
            aItem.put("lastOk", 1)
            autoClearFixInRoot(root, entry.qid, now)
        } else {
            aItem.put("w", prevW + 1)
            aItem.put("l", 0)
            aItem.put("lastOk", 0)
        }
        aItem.put("t", now)
        aItem.put("ts", now)
        if (entry.chapter.isNotBlank()) aItem.put("ch", entry.chapter)
        if (entry.chosenOption >= 0) aItem.put("opt", entry.chosenOption)
        if (entry.timeTakenMs > 0L) aItem.put("ms", entry.timeTakenMs)
        if (entry.mode.isNotBlank()) aItem.put("md", entry.mode)
        att.put(entry.qid, aItem)

        val mItem = mem.optJSONObject(entry.qid)
        val prevBox = if (mItem != null) {
            if (mItem.has("b")) mItem.optInt("b", 0) else mItem.optInt("box", 0)
        } else 0
        val prevMemWrong = if (mItem != null) {
            if (mItem.has("w")) mItem.optInt("w", 0) else mItem.optInt("wrong", 0)
        } else 0
        if (entry.ok) {
            val nextBox = if (mItem != null) (prevBox + 1).coerceAtMost(5) else 1
            val days = longArrayOf(1L, 2L, 4L, 7L, 15L, 30L).getOrElse(nextBox) { 1L }
            val nextDue = now + days * 86_400_000L
            val next = mItem ?: JSONObject()
            next.put("b", nextBox)
            next.put("box", nextBox)
            next.put("w", prevMemWrong)
            next.put("wrong", prevMemWrong)
            next.put("c", next.optInt("c", 0) + 1)
            next.put("t", now)
            next.put("due", nextDue)
            mem.put(entry.qid, next)
            if (prevBox < 3 && nextBox >= 3) newlyMastered = true
        } else {
            val next = mItem ?: JSONObject()
            val nextW = prevMemWrong + 1
            next.put("b", 0)
            next.put("box", 0)
            next.put("w", nextW)
            next.put("wrong", nextW)
            next.put("c", next.optInt("c", 0))
            next.put("t", now)
            next.put("due", now + 4L * 3_600_000L)
            mem.put(entry.qid, next)
        }
        return newlyMastered
    }

    suspend fun recordAttempt(
        qid: String,
        ok: Boolean,
        bumpDaily: Boolean = true,
        chapter: String = "",
        chosenOption: Int = -1,
        timeTakenMs: Long = 0L,
        mode: String = "practice",
    ): Pair<SscProgressSnapshot, Boolean> {
        var newlyMastered = false
        val snap = mutateRawStorage { root ->
            val att = getInnerObj(root, KEY_ATT)
            val mem = getInnerObj(root, KEY_MEM)
            val now = System.currentTimeMillis()
            newlyMastered = applyAttemptToRoot(
                root = root,
                att = att,
                mem = mem,
                entry = AttemptEntry(qid, ok, chapter, chosenOption, timeTakenMs, mode),
                now = now,
            )
            root.put(KEY_ATT, att.toString())
            root.put(KEY_MEM, mem.toString())
            if (bumpDaily) {
                bumpDailyCount(root)
            }
        }
        return snap to newlyMastered
    }

    suspend fun recordAttemptBatch(
        entries: List<AttemptEntry>,
        bumpDaily: Boolean = true,
    ): SscProgressSnapshot {
        if (entries.isEmpty()) return loadSnapshot()
        return mutateRawStorage { root ->
            val att = getInnerObj(root, KEY_ATT)
            val mem = getInnerObj(root, KEY_MEM)
            val now = System.currentTimeMillis()
            entries.forEach { entry ->
                applyAttemptToRoot(root, att, mem, entry, now)
            }
            root.put(KEY_ATT, att.toString())
            root.put(KEY_MEM, mem.toString())
            if (bumpDaily) {
                bumpDailyCount(root, delta = entries.size)
            }
        }
    }

    private fun bumpDailyCount(root: JSONObject, delta: Int = 1) {
        val daily = getInnerObj(root, KEY_DAILY)
        val todayKey = todayDateKey()
        val unpaddedToday = todayUnpaddedKey()
        val existing = maxOf(
            daily.optInt(todayKey, 0),
            daily.optInt(unpaddedToday, 0),
            if (daily.optString("d") == todayKey || daily.optString("d") == unpaddedToday) daily.optInt("c", 0) else 0,
        )
        val next = existing + delta
        daily.put(todayKey, next)
        // Keep legacy web {d, c} fields updated too so web daily goal stays in sync
        daily.put("d", unpaddedToday)
        daily.put("c", next)
        root.put(KEY_DAILY, daily.toString())
    }

    suspend fun toggleBookmark(qid: String): SscProgressSnapshot = mutateRawStorage { root ->
        val bm = getInnerObj(root, KEY_BM)
        if (bm.has(qid)) bm.remove(qid) else bm.put(qid, System.currentTimeMillis())
        root.put(KEY_BM, bm.toString())
    }

    suspend fun markRead(qid: String, isRead: Boolean = true): SscProgressSnapshot = mutateRawStorage { root ->
        val rd = getInnerObj(root, KEY_READ)
        if (isRead) rd.put(qid, System.currentTimeMillis()) else rd.remove(qid)
        root.put(KEY_READ, rd.toString())
    }

    suspend fun toggleKnown(qid: String): SscProgressSnapshot = mutateRawStorage { root ->
        val know = getInnerObj(root, KEY_KNOW)
        val mem = getInnerObj(root, KEY_MEM)
        val rbox = getInnerObj(root, KEY_RBOX)
        val now = System.currentTimeMillis()
        if (know.has(qid)) {
            know.remove(qid)
        } else {
            know.put(qid, now)
            val due = now + 30L * 86_400_000L
            mem.put(qid, JSONObject().put("b", 3).put("box", 3).put("w", 0).put("wrong", 0).put("c", 3).put("t", now).put("due", due))
            rbox.put(qid, JSONObject().put("b", 4).put("t", now).put("n", due).put("d", due))
            autoClearFixInRoot(root, qid, now)
        }
        root.put(KEY_KNOW, know.toString())
        root.put(KEY_MEM, mem.toString())
        root.put(KEY_RBOX, rbox.toString())
    }

    suspend fun markHard(qid: String): SscProgressSnapshot = mutateRawStorage { root ->
        val know = getInnerObj(root, KEY_KNOW)
        val mem = getInnerObj(root, KEY_MEM)
        val rbox = getInnerObj(root, KEY_RBOX)
        val now = System.currentTimeMillis()
        know.remove(qid)
        val prev = mem.optJSONObject(qid) ?: JSONObject()
        val nextW = (if (prev.has("w")) prev.optInt("w", 0) else prev.optInt("wrong", 0)) + 1
        val due = now + 60_000L
        mem.put(qid, prev.put("b", 0).put("box", 0).put("w", nextW).put("wrong", nextW).put("t", now).put("due", due))
        rbox.put(qid, JSONObject().put("b", 0).put("t", now).put("n", due).put("d", due))
        root.put(KEY_KNOW, know.toString())
        root.put(KEY_MEM, mem.toString())
        root.put(KEY_RBOX, rbox.toString())
    }

    /**
     * Grade a spaced-repetition recall flashcard:
     * 0 = Again (box 0, due in 10 min)
     * 1 = Hard  (box 1, due in 1 day)
     * 2 = Good  (box +1 up to 4, due in 2/5/10/21 days)
     * 3 = Easy  (box 4, due in 30 days + marked known)
     * Writes both "d" (HTML) and "n" (native) due timestamps so both stay identical.
     */
    suspend fun gradeRecall(qid: String, grade: Int): SscProgressSnapshot = mutateRawStorage { root ->
        val rbox = getInnerObj(root, KEY_RBOX)
        val mem = getInnerObj(root, KEY_MEM)
        val know = getInnerObj(root, KEY_KNOW)
        val now = System.currentTimeMillis()
        val prevBox = rbox.optJSONObject(qid)?.optInt("b", 0) ?: 0
        val (nextBox, intervalMs) = when (grade) {
            0 -> 0 to 10L * 60_000L
            1 -> 1 to 86_400_000L
            2 -> {
                val nb = (prevBox + 1).coerceIn(1, 4)
                val days = when (nb) { 1 -> 2L; 2 -> 5L; 3 -> 10L; else -> 21L }
                nb to days * 86_400_000L
            }
            else -> 4 to 30L * 86_400_000L
        }
        val due = now + intervalMs
        rbox.put(qid, JSONObject().put("b", nextBox).put("t", now).put("n", due).put("d", due))
        val prevM = mem.optJSONObject(qid) ?: JSONObject()
        val prevW = if (prevM.has("w")) prevM.optInt("w", 0) else prevM.optInt("wrong", 0)
        if (grade == 0) {
            val nextW = prevW + 1
            prevM.put("b", 0).put("box", 0).put("w", nextW).put("wrong", nextW)
            know.remove(qid)
        } else {
            val mb = if (grade >= 3) 3 else nextBox.coerceAtMost(3)
            prevM.put("b", mb).put("box", mb).put("w", prevW).put("wrong", prevW).put("c", prevM.optInt("c", 0) + 1)
            if (grade >= 3) know.put(qid, now)
            autoClearFixInRoot(root, qid, now)
        }
        prevM.put("t", now).put("due", due)
        mem.put(qid, prevM)
        bumpDailyCount(root)
        root.put(KEY_RBOX, rbox.toString())
        root.put(KEY_MEM, mem.toString())
        root.put(KEY_KNOW, know.toString())
    }

    suspend fun batchMarkRead(qids: Collection<String>, isRead: Boolean = true): SscProgressSnapshot =
        mutateRawStorage { root ->
            val rd = getInnerObj(root, KEY_READ)
            val now = System.currentTimeMillis()
            qids.forEach { qid -> if (isRead) rd.put(qid, now) else rd.remove(qid) }
            root.put(KEY_READ, rd.toString())
        }

    suspend fun updateBestStreak(streak: Int): SscProgressSnapshot = mutateRawStorage { root ->
        val curNew = root.optString(KEY_BEST_STREAK, "0").toIntOrNull() ?: root.optInt(KEY_BEST_STREAK, 0)
        // Read legacy numeric p1_best safely without EVER overwriting web's object-shaped p1_best score map!
        val legacyRaw = root.opt(KEY_BEST)
        val curLegacy = when (legacyRaw) {
            is Number -> legacyRaw.toInt()
            is String -> legacyRaw.trim().takeIf { !it.startsWith("{") }?.toIntOrNull() ?: 0
            else -> 0
        }
        val best = maxOf(curNew, curLegacy, streak)
        root.put(KEY_BEST_STREAK, best.toString())
    }

    suspend fun saveLastRead(si: Int, gi: Int): SscProgressSnapshot = mutateRawStorage { root ->
        root.put(
            KEY_LAST_READ,
            JSONObject().put("si", si).put("gi", gi).put("t", System.currentTimeMillis()).toString()
        )
    }

    suspend fun undoKnown(qid: String): SscProgressSnapshot = mutateRawStorage { root ->
        val know = getInnerObj(root, KEY_KNOW)
        know.remove(qid)
        root.put(KEY_KNOW, know.toString())
    }

    suspend fun setPreferredLanguage(lang: String): SscProgressSnapshot = mutateRawStorage { root ->
        val safeLang = lang.takeIf { it in setOf("hi", "en", "bi") } ?: "hi"
        val prefs = getInnerObj(root, KEY_PREFS)
        prefs.put("optStyle", safeLang)
        prefs.put("lang", safeLang)
        root.put(KEY_PREFS, prefs.toString())
    }

    suspend fun setDailyTarget(target: Int): SscProgressSnapshot = mutateRawStorage { root ->
        val safeTarget = target.coerceIn(10, 250)
        val prefs = getInnerObj(root, KEY_PREFS)
        prefs.put("dailyTarget", safeTarget)
        root.put(KEY_PREFS, prefs.toString())
    }

    suspend fun setWrongReason(qid: String, reason: String): SscProgressSnapshot = mutateRawStorage { root ->
        val obj = getInnerObj(root, KEY_WRONG_REASONS)
        val normalized = reason.trim().lowercase(Locale.US)
        if (normalized.isBlank() || obj.optString(qid) == normalized) {
            obj.remove(qid)
        } else {
            obj.put(qid, normalized)
        }
        root.put(KEY_WRONG_REASONS, obj.toString())
    }

    suspend fun loadSafarStars(): Map<String, Int> = withContext(Dispatchers.IO) {
        val entity = ensureEntity()
        val root = runCatching { JSONObject(entity.savedLocalStorageJson.ifBlank { "{}" }) }
            .getOrDefault(JSONObject())
        val obj = getInnerObjOrNull(root, KEY_MS_STARS) ?: return@withContext emptyMap()
        buildMap {
            obj.keys().forEach { k -> put(k, obj.optInt(k, 0).coerceIn(0, 3)) }
        }
    }

    suspend fun saveSafarStar(levelId: String, stars: Int): SscProgressSnapshot = mutateRawStorage { root ->
        val obj = getInnerObj(root, KEY_MS_STARS)
        val prev = obj.optInt(levelId, 0)
        val clamped = stars.coerceIn(0, 3)
        if (clamped > prev) {
            obj.put(levelId, clamped)
            root.put(KEY_MS_STARS, obj.toString())
        }
    }

    suspend fun loadSafarExamDate(): String = withContext(Dispatchers.IO) {
        val entity = ensureEntity()
        val root = runCatching { JSONObject(entity.savedLocalStorageJson.ifBlank { "{}" }) }
            .getOrDefault(JSONObject())
        root.optString(KEY_MS_EXAM, "").trim().trim('"')
    }

    suspend fun saveSafarExamDate(isoDate: String): SscProgressSnapshot = mutateRawStorage { root ->
        val clean = isoDate.trim()
        if (clean.isBlank()) root.remove(KEY_MS_EXAM) else root.put(KEY_MS_EXAM, clean)
    }

    suspend fun loadRawStorageJson(): String = withContext(Dispatchers.IO) {
        val entity = ensureEntity()
        com.example.cloud.HtmlCloudCodec.filterLocalStorageJson(
            entity.savedLocalStorageJson.ifBlank { "{}" },
            SscQuestionBankRepository.BUNDLED_SOURCE_URI,
        )
    }

    suspend fun mergeRawStorageJson(incomingJson: String): SscProgressSnapshot =
        writeMutex.withLock {
            withContext(Dispatchers.IO) {
                val entity = ensureEntity()
                val scopedIncoming = com.example.cloud.HtmlCloudCodec.filterLocalStorageJson(
                    incomingJson.ifBlank { "{}" },
                    SscQuestionBankRepository.BUNDLED_SOURCE_URI,
                )
                val mergedJson = com.example.cloud.HtmlCloudCodec.mergeLocalStorageJson(
                    localJson = entity.savedLocalStorageJson.ifBlank { "{}" },
                    cloudJson = scopedIncoming,
                    preferCloudScalars = true,
                )
                if (mergedJson != entity.savedLocalStorageJson) {
                    val now = System.currentTimeMillis()
                    val nextInteractions = entity.interactionCount + 1
                    htmlDao.updateProgress(
                        id = entity.id,
                        scrollY = entity.lastScrollY,
                        scrollPercent = entity.scrollPercent,
                        localStorageJson = mergedJson,
                        domStateJson = entity.savedDomStateJson,
                        bookmarksJson = entity.bookmarksJson,
                        notesText = entity.notesText,
                        readerTheme = entity.readerTheme,
                        zoomPercent = entity.zoomPercent,
                        interactionCount = nextInteractions,
                        updatedAt = now,
                    )
                    val updated = entity.copy(
                        savedLocalStorageJson = mergedJson,
                        interactionCount = nextInteractions,
                        updatedAt = now,
                    )
                    syncManager.scheduleUpload(updated)
                }
                decodeSnapshot(mergedJson).also {
                    cachedJson = mergedJson
                    cachedSnapshot = it
                }
            }
        }

    suspend fun exportProgressJson(): String = withContext(Dispatchers.IO) {
        val entity = ensureEntity()
        val raw = entity.savedLocalStorageJson.ifBlank { "{}" }
        val filtered = com.example.cloud.HtmlCloudCodec.filterLocalStorageJson(
            raw,
            SscQuestionBankRepository.BUNDLED_SOURCE_URI,
        )
        val storageObj = runCatching { JSONObject(filtered) }.getOrDefault(JSONObject())
        JSONObject().apply {
            put("app", "swadhyay_gk_pdf")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("sourceUri", SscQuestionBankRepository.BUNDLED_SOURCE_URI)
            put("storage", storageObj)
        }.toString(2)
    }

    suspend fun importProgressJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "Backup file khaali hai." }
            val parsed = JSONObject(trimmed)
            val incomingObj = if (parsed.has("storage") && parsed.optJSONObject("storage") != null) {
                parsed.getJSONObject("storage")
            } else {
                parsed
            }
            val scopedIncoming = com.example.cloud.HtmlCloudCodec.filterLocalStorageJson(
                incomingObj.toString(),
                SscQuestionBankRepository.BUNDLED_SOURCE_URI,
            )
            val checkObj = JSONObject(scopedIncoming)
            require(checkObj.length() > 0) { "Backup mein koi valid GK progress (p1_*/r_*) nahi mila." }

            writeMutex.withLock {
                val entity = ensureEntity()
                val mergedJson = com.example.cloud.HtmlCloudCodec.mergeLocalStorageJson(
                    localJson = entity.savedLocalStorageJson.ifBlank { "{}" },
                    cloudJson = scopedIncoming,
                    preferCloudScalars = false,
                )
                val now = System.currentTimeMillis()
                val nextInteractions = entity.interactionCount + 1
                htmlDao.updateProgress(
                    id = entity.id,
                    scrollY = entity.lastScrollY,
                    scrollPercent = entity.scrollPercent,
                    localStorageJson = mergedJson,
                    domStateJson = entity.savedDomStateJson,
                    bookmarksJson = entity.bookmarksJson,
                    notesText = entity.notesText,
                    readerTheme = entity.readerTheme,
                    zoomPercent = entity.zoomPercent,
                    interactionCount = nextInteractions,
                    updatedAt = now,
                )
                val updated = entity.copy(
                    savedLocalStorageJson = mergedJson,
                    interactionCount = nextInteractions,
                    updatedAt = now,
                )
                syncManager.scheduleUpload(updated)
                val snap = decodeSnapshot(mergedJson)
                cachedJson = mergedJson
                cachedSnapshot = snap
                "Backup merge ho gaya: ${snap.attempts.size} hal kiye gaye, ${snap.bookmarks.size} bookmark, ${snap.reads.size} padhe gaye."
            }
        }
    }

    suspend fun saveDiag100Report(report: Diag100Report): SscProgressSnapshot = mutateRawStorage { root ->
        val arr = getInnerArr(root, KEY_DIAG100)
        val out = JSONArray()
        out.put(encodeDiagReport(report))
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (item.optString("id") != report.id && out.length() < 10) {
                out.put(item)
            }
        }
        root.put(KEY_DIAG100, out.toString())

        // Also build and save the dedicated Latest Test Fix Pack
        val fixPack = buildFixPackFromReport(report)
        root.put(KEY_FIXES, encodeFixPack(fixPack).toString())
    }

    suspend fun updateDiag100AiRx(testId: String, rx: Diag100Rx): SscProgressSnapshot = mutateRawStorage { root ->
        val arr = getInnerArr(root, KEY_DIAG100)
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (item.optString("id") == testId) {
                item.put("aiRx", encodeDiagRx(rx))
                break
            }
        }
        root.put(KEY_DIAG100, arr.toString())

        val rawFix = getInnerObjOrNull(root, KEY_FIXES)
        if (rawFix != null && rawFix.optString("testId") == testId) {
            val prevDone = mutableSetOf<String>()
            val prevTasks = rawFix.optJSONArray("tasks")
            if (prevTasks != null) {
                for (i in 0 until prevTasks.length()) {
                    val t = prevTasks.optJSONObject(i) ?: continue
                    if (t.optBoolean("done", false)) prevDone.add(t.optString("topic"))
                }
            }
            val nextTasks = JSONArray()
            rx.mustStudyNow.forEachIndexed { idx, p ->
                nextTasks.put(
                    JSONObject().apply {
                        put("tid", "tk_$idx")
                        put("topic", p.topic)
                        put("subject", p.subject)
                        put("subjectIndex", p.subjectIndex)
                        put("priority", p.priority)
                        put("why", p.why)
                        put("how", p.howToStudy)
                        put("done", p.topic in prevDone)
                    }
                )
            }
            rawFix.put("tasks", nextTasks)
            rawFix.put("updatedAt", System.currentTimeMillis())
            root.put(KEY_FIXES, rawFix.toString())
        }
    }

    suspend fun rebuildFixesFromReport(report: Diag100Report): SscProgressSnapshot = mutateRawStorage { root ->
        root.put(KEY_FIXES, encodeFixPack(buildFixPackFromReport(report)).toString())
    }

    suspend fun toggleFixItem(qid: String): SscProgressSnapshot = mutateRawStorage { root ->
        val pack = getInnerObjOrNull(root, KEY_FIXES) ?: return@mutateRawStorage
        val items = pack.optJSONArray("items") ?: return@mutateRawStorage
        val now = System.currentTimeMillis()
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            if (it.optString("id") == qid) {
                val next = !it.optBoolean("fixed", false)
                it.put("fixed", next)
                it.put("fixedAt", if (next) now else 0L)
                pack.put("updatedAt", now)
                break
            }
        }
        root.put(KEY_FIXES, pack.toString())
    }

    suspend fun toggleFixTask(tid: String): SscProgressSnapshot = mutateRawStorage { root ->
        val pack = getInnerObjOrNull(root, KEY_FIXES) ?: return@mutateRawStorage
        val tasks = pack.optJSONArray("tasks") ?: return@mutateRawStorage
        for (i in 0 until tasks.length()) {
            val t = tasks.optJSONObject(i) ?: continue
            if (t.optString("tid") == tid) {
                t.put("done", !t.optBoolean("done", false))
                pack.put("updatedAt", System.currentTimeMillis())
                break
            }
        }
        root.put(KEY_FIXES, pack.toString())
    }

    suspend fun saveAiExplainCard(qid: String, card: AiExplainCard): SscProgressSnapshot = mutateRawStorage { root ->
        val cache = getInnerObj(root, KEY_AI_EXP)
        val slot = cache.optJSONObject(qid) ?: JSONObject()
        val depthKey = if (card.depth == "deep") "deep" else "simple"
        slot.put(
            depthKey,
            JSONObject().apply {
                put("depth", depthKey)
                put("ts", card.timestamp.takeIf { it > 0 } ?: System.currentTimeMillis())
                put("data", encodeAiExplain(card))
            }
        )
        cache.put(qid, slot)
        root.put(KEY_AI_EXP, cache.toString())
    }

    suspend fun saveAiCustomTest(test: AiCustomTest): SscProgressSnapshot = mutateRawStorage { root ->
        val arr = getInnerArr(root, KEY_AI_TESTS)
        val out = JSONArray()
        out.put(encodeAiCustomTest(test))
        for (i in 0 until arr.length()) {
            if (out.length() >= 15) break
            val item = arr.optJSONObject(i) ?: continue
            if (item.optString("id") != test.id) out.put(item)
        }
        root.put(KEY_AI_TESTS, out.toString())
    }

    suspend fun saveAiChat(messages: List<AiChatMessage>): SscProgressSnapshot = mutateRawStorage { root ->
        val out = JSONArray()
        messages.takeLast(24).forEach { m ->
            out.put(
                JSONObject().apply {
                    put("role", m.role)
                    put("text", m.text)
                    put("followUps", JSONArray(m.followUps))
                    put("ts", m.ts)
                }
            )
        }
        root.put(KEY_AI_CHAT, out.toString())
    }

    suspend fun saveAiPlan(plan: AiTutorPlan): SscProgressSnapshot = mutateRawStorage { root ->
        val blocks = JSONArray()
        plan.blocks.forEach { b ->
            blocks.put(
                JSONObject().apply {
                    put("label", b.label)
                    put("minutes", b.minutes)
                    put("mode", b.mode)
                    put("subjectIndex", b.subjectIndex)
                    put("chapterHint", b.chapterHint)
                    put("goal", b.goal)
                }
            )
        }
        val obj = JSONObject().apply {
            put("greeting", plan.greeting)
            put("focusReason", plan.focusReason)
            put("totalMinutes", plan.totalMinutes)
            put("blocks", blocks)
            put("ts", plan.ts)
        }
        root.put(KEY_AI_PLAN, obj.toString())
    }

    suspend fun saveAiChapterPack(pack: AiChapterPack): SscProgressSnapshot = mutateRawStorage { root ->
        val all = getInnerObj(root, KEY_AI_CHAP)
        val mcqs = JSONArray()
        pack.mcqs.forEach { m ->
            mcqs.put(
                JSONObject().apply {
                    put("p", m.prompt)
                    put("o", JSONArray(m.options))
                    put("e", m.explanation)
                }
            )
        }
        all.put(
            pack.key,
            JSONObject().apply {
                put("facts", JSONArray(pack.facts))
                put("mcqs", mcqs)
                put("ts", pack.ts)
            }
        )
        root.put(KEY_AI_CHAP, all.toString())
    }

    suspend fun saveAiCoachReport(rawJson: String): SscProgressSnapshot = mutateRawStorage { root ->
        root.put(KEY_AI_REPORT, rawJson)
    }

    suspend fun saveAiTranslation(qid: String, entry: SscEnglishEntry): SscProgressSnapshot =
        mutateRawStorage { root ->
            val map = getInnerObj(root, KEY_AI_TRANS)
            map.put(
                qid,
                JSONObject().apply {
                    put("p", entry.prompt)
                    put("o", JSONArray(entry.options))
                    put("a", entry.answer)
                    put("e", entry.explanation)
                    put("d", entry.detail)
                    put("x", entry.extra)
                    put("t", entry.topicTag)
                }
            )
            root.put(KEY_AI_TRANS, map.toString())
        }

    suspend fun saveAiQuestionToBank(item: SavedAiQuestion): SscProgressSnapshot =
        mutateRawStorage { root ->
            val arr = getInnerArr(root, KEY_SAVED_AI_BANK)
            val exists = (0 until arr.length()).any { idx ->
                val o = arr.optJSONObject(idx) ?: return@any false
                o.optString("id") == item.id || (o.optString("srcId") == item.srcId && o.optString("p") == item.prompt)
            }
            if (!exists) {
                val out = JSONArray()
                out.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("srcId", item.srcId)
                        put("si", item.si)
                        put("gi", item.gi)
                        put("isComp", item.isComp)
                        put("p", item.prompt)
                        put("o", JSONArray(item.options))
                        put("e", item.explanation)
                        put("diff", item.diff)
                        put("lvl", item.level)
                        put("ts", item.ts)
                    }
                )
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let(out::put)
                }
                root.put(KEY_SAVED_AI_BANK, out.toString())
            }
        }

    suspend fun removeAiQuestionFromBank(id: String): SscProgressSnapshot =
        mutateRawStorage { root ->
            val arr = getInnerArr(root, KEY_SAVED_AI_BANK)
            val out = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("id") != id) out.put(o)
            }
            root.put(KEY_SAVED_AI_BANK, out.toString())
        }

    fun buildFixPackFromReport(report: Diag100Report): FixPack {
        val items = report.review
            .filter { it.status == "bad" || it.status == "skip" }
            .map { r ->
                FixItem(
                    id = r.id,
                    si = r.si,
                    gi = r.gi,
                    isComp = r.isComp,
                    origStatus = r.status,
                    selOrigIdx = r.selOrigIdx,
                    fixed = false,
                    fixedAt = 0L,
                )
            }
        val tasks = report.aiRx?.mustStudyNow.orEmpty().mapIndexed { idx, x ->
            FixTask(
                tid = "tk_$idx",
                topic = x.topic,
                subject = x.subject,
                subjectIndex = x.subjectIndex,
                priority = x.priority.ifBlank { "High" },
                why = x.why,
                how = x.howToStudy,
                done = false,
            )
        }
        return FixPack(
            testId = report.id,
            testTs = report.ts,
            score = report.score,
            count = report.count,
            scope = report.scope,
            gk = report.gk,
            comp = report.comp,
            items = items,
            tasks = tasks,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun autoClearFixInRoot(root: JSONObject, qid: String, now: Long) {
        val pack = getInnerObjOrNull(root, KEY_FIXES) ?: return
        val items = pack.optJSONArray("items") ?: return
        var changed = false
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            if (it.optString("id") == qid && !it.optBoolean("fixed", false)) {
                it.put("fixed", true)
                it.put("fixedAt", now)
                changed = true
            }
        }
        if (changed) {
            pack.put("updatedAt", now)
            root.put(KEY_FIXES, pack.toString())
        }
    }

    private fun decodeSnapshot(json: String): SscProgressSnapshot {
        val root = runCatching { JSONObject(json.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        return decodeSnapshotFromRoot(root)
    }

    private fun decodeSnapshotFromRoot(root: JSONObject): SscProgressSnapshot {
        val attempts = HashMap<String, AttemptStat>()
        getInnerObjOrNull(root, KEY_ATT)?.let { obj ->
            obj.keys().forEach { k ->
                obj.optJSONObject(k)?.let { v ->
                    val cVal = v.optInt("c", 0)
                    val wVal = v.optInt("w", 0)
                    val aVal = maxOf(v.optInt("a", 0), cVal + wVal)
                    val lastOkVal = when {
                        v.has("l") -> v.optInt("l", 0)
                        v.has("lastOk") -> v.optInt("lastOk", 0)
                        else -> if (cVal > 0 && wVal == 0) 1 else 0
                    }
                    val tsVal = maxOf(v.optLong("t", 0L), v.optLong("ts", 0L))
                    attempts[k] = AttemptStat(
                        attempts = aVal,
                        correct = cVal,
                        wrong = wVal,
                        lastOk = lastOkVal,
                        timestamp = tsVal,
                        chapter = v.optString("ch", ""),
                        chosenOption = if (v.has("opt")) v.optInt("opt", -1) else -1,
                        timeTakenMs = v.optLong("ms", 0L),
                        mode = v.optString("md", ""),
                    )
                }
            }
        }

        val memory = HashMap<String, MemoryStat>()
        val memDueMap = HashMap<String, Pair<Int, Long>>()
        getInnerObjOrNull(root, KEY_MEM)?.let { obj ->
            obj.keys().forEach { k ->
                obj.optJSONObject(k)?.let { v ->
                    val bVal = if (v.has("b")) v.optInt("b", 0) else v.optInt("box", 0)
                    val wVal = if (v.has("w")) v.optInt("w", 0) else v.optInt("wrong", 0)
                    val tsVal = maxOf(v.optLong("t", 0L), v.optLong("ts", 0L))
                    val dueVal = v.optLong("due", 0L)
                    memory[k] = MemoryStat(
                        box = bVal,
                        wrong = wVal,
                        correct = v.optInt("c", 0),
                        timestamp = tsVal,
                    )
                    if (dueVal > 0L) memDueMap[k] = bVal to dueVal
                }
            }
        }
        // Merge r_box SRS intervals explicitly (read both HTML "d" and native "n" due-date fields + web p1_mem.due)
        val srsBoxes = HashMap<String, SrsBoxStat>()
        getInnerObjOrNull(root, KEY_RBOX)?.let { obj ->
            obj.keys().forEach { k ->
                val v = obj.optJSONObject(k) ?: return@forEach
                val b = v.optInt("b", 0)
                val ts = v.optLong("t", 0L)
                val nVal = v.optLong("n", 0L)
                val dVal = v.optLong("d", 0L)
                val nextDue = when {
                    nVal > 0L && dVal > 0L -> maxOf(nVal, dVal)
                    nVal > 0L -> nVal
                    else -> dVal
                }
                srsBoxes[k] = SrsBoxStat(box = b, lastTs = ts, nextDueTs = nextDue)
                val existing = memory[k]
                if (existing == null || b > existing.box) {
                    memory[k] = MemoryStat(
                        box = b,
                        wrong = existing?.wrong ?: 0,
                        correct = existing?.correct ?: 0,
                        timestamp = ts.takeIf { it > 0L } ?: (existing?.timestamp ?: 0L),
                    )
                }
            }
        }
        memDueMap.forEach { (k, pair) ->
            if (k !in srsBoxes) {
                srsBoxes[k] = SrsBoxStat(
                    box = pair.first,
                    lastTs = memory[k]?.timestamp ?: 0L,
                    nextDueTs = pair.second,
                )
            }
        }

        val bookmarks = parseFlagSet(root, KEY_BM)
        val reads = parseFlagSet(root, KEY_READ)
        val known = parseFlagSet(root, KEY_KNOW)
        val legacyBestRaw = root.opt(KEY_BEST)
        val legacyBest = when (legacyBestRaw) {
            is Number -> legacyBestRaw.toInt()
            is String -> legacyBestRaw.trim().takeIf { !it.startsWith("{") }?.toIntOrNull() ?: 0
            else -> 0
        }
        val newBest = root.optString(KEY_BEST_STREAK, "").toIntOrNull() ?: root.optInt(KEY_BEST_STREAK, 0)
        val bestStreak = maxOf(newBest, legacyBest)
        val lastRead = getInnerObjOrNull(root, KEY_LAST_READ)?.let {
            LastReadPointer(
                subjectIndex = it.optInt("si", 0),
                chapterIndex = it.optInt("gi", 0),
                timestamp = it.optLong("t", 0L),
            )
        }

        val dailyCounts = HashMap<String, Int>()
        getInnerObjOrNull(root, KEY_DAILY)?.let { obj ->
            obj.keys().forEach { k ->
                if (DATE_REGEX.matches(k)) {
                    val norm = normalizeDateKey(k)
                    dailyCounts[norm] = maxOf(dailyCounts[norm] ?: 0, obj.optInt(k, 0))
                }
            }
            val legacyDay = obj.optString("d", "")
            val legacyCount = obj.optInt("c", 0)
            if (legacyDay.isNotBlank() && DATE_REGEX.matches(legacyDay) && legacyCount > 0) {
                val norm = normalizeDateKey(legacyDay)
                dailyCounts[norm] = maxOf(dailyCounts[norm] ?: 0, legacyCount)
            }
        }

        val diagReports = ArrayList<Diag100Report>()
        getInnerArrOrNull(root, KEY_DIAG100)?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { diagReports.add(decodeDiagReport(it)) }
            }
        }

        val fixPack = getInnerObjOrNull(root, KEY_FIXES)?.let(::decodeFixPack)

        val aiExplainCache = HashMap<String, Map<String, AiExplainCard>>()
        getInnerObjOrNull(root, KEY_AI_EXP)?.let { obj ->
            obj.keys().forEach { qid ->
                val slot = obj.optJSONObject(qid) ?: return@forEach
                val inner = HashMap<String, AiExplainCard>()
                listOf("simple", "deep").forEach { dKey ->
                    val entry = slot.optJSONObject(dKey) ?: return@forEach
                    val dataObj = entry.optJSONObject("data") ?: return@forEach
                    inner[dKey] = decodeAiExplain(dataObj, dKey, entry.optLong("ts", 0L))
                }
                if (inner.isNotEmpty()) aiExplainCache[qid] = inner
            }
        }

        val aiCustomTests = ArrayList<AiCustomTest>()
        getInnerArrOrNull(root, KEY_AI_TESTS)?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { aiCustomTests.add(decodeAiCustomTest(it)) }
            }
        }

        val aiChat = ArrayList<AiChatMessage>()
        getInnerArrOrNull(root, KEY_AI_CHAT)?.let { arr ->
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val fusArr = m.optJSONArray("followUps")
                val fus = if (fusArr != null) {
                    (0 until fusArr.length()).mapNotNull { fusArr.optString(it).takeIf(String::isNotBlank) }
                } else emptyList()
                aiChat.add(
                    AiChatMessage(
                        role = m.optString("role", "assistant"),
                        text = m.optString("text", ""),
                        followUps = fus,
                        ts = m.optLong("ts", 0L),
                    )
                )
            }
        }

        val aiPlan = getInnerObjOrNull(root, KEY_AI_PLAN)?.let { obj ->
            val bArr = obj.optJSONArray("blocks") ?: JSONArray()
            val blocks = (0 until bArr.length()).mapNotNull { idx ->
                val b = bArr.optJSONObject(idx) ?: return@mapNotNull null
                AiPlanBlock(
                    label = b.optString("label", "Study Block"),
                    minutes = b.optInt("minutes", 15),
                    mode = b.optString("mode", "weak_quiz"),
                    subjectIndex = b.optInt("subjectIndex", 0),
                    chapterHint = b.optString("chapterHint", ""),
                    goal = b.optString("goal", ""),
                )
            }
            AiTutorPlan(
                greeting = obj.optString("greeting", ""),
                focusReason = obj.optString("focusReason", ""),
                totalMinutes = obj.optInt("totalMinutes", 45),
                blocks = blocks,
                ts = obj.optLong("ts", 0L),
            )
        }

        val aiChapterPacks = HashMap<String, AiChapterPack>()
        getInnerObjOrNull(root, KEY_AI_CHAP)?.let { obj ->
            obj.keys().forEach { key ->
                val v = obj.optJSONObject(key) ?: return@forEach
                val factsArr = v.optJSONArray("facts") ?: JSONArray()
                val facts = (0 until factsArr.length()).mapNotNull { factsArr.optString(it).takeIf(String::isNotBlank) }
                val mcqsArr = v.optJSONArray("mcqs") ?: JSONArray()
                val mcqs = (0 until mcqsArr.length()).mapNotNull { idx ->
                    val m = mcqsArr.optJSONObject(idx) ?: return@mapNotNull null
                    val oArr = m.optJSONArray("o") ?: return@mapNotNull null
                    val opts = (0 until oArr.length()).map { oArr.optString(it, "") }
                    if (opts.size < 2) return@mapNotNull null
                    AiGeneratedMcq(
                        prompt = m.optString("p", ""),
                        options = opts,
                        explanation = m.optString("e", ""),
                    )
                }
                aiChapterPacks[key] = AiChapterPack(key, facts, mcqs, v.optLong("ts", 0L))
            }
        }

        val aiCoachReportJson = root.optString(KEY_AI_REPORT, "")

        val aiTranslations = HashMap<String, SscEnglishEntry>()
        getInnerObjOrNull(root, KEY_AI_TRANS)?.let { obj ->
            obj.keys().forEach { qid ->
                val item = obj.optJSONObject(qid) ?: return@forEach
                val optsArr = item.optJSONArray("o")
                val opts = if (optsArr != null) {
                    List(optsArr.length()) { idx -> optsArr.optString(idx, "") }
                } else emptyList()
                val p = item.optString("p", "")
                if (p.isNotBlank()) {
                    aiTranslations[qid] = SscEnglishEntry(
                        prompt = p,
                        options = opts,
                        answer = item.optString("a", opts.firstOrNull().orEmpty()),
                        explanation = item.optString("e", ""),
                        detail = item.optString("d", ""),
                        extra = item.optString("x", ""),
                        topicTag = item.optString("t", ""),
                    )
                }
            }
        }

        val savedAiBank = ArrayList<SavedAiQuestion>()
        getInnerArr(root, KEY_SAVED_AI_BANK).let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val p = o.optString("p", "").trim()
                val oArr = o.optJSONArray("o") ?: continue
                val opts = List(oArr.length()) { idx -> oArr.optString(idx, "") }
                if (p.isEmpty() || opts.size < 2) continue
                val rawLvl = o.optString("lvl", "").ifBlank {
                    when (o.optString("diff", "Hard").lowercase()) {
                        "easy" -> "easy"
                        "medium", "mod" -> "mod"
                        else -> "hard"
                    }
                }
                savedAiBank.add(
                    SavedAiQuestion(
                        id = o.optString("id", "ai_$i"),
                        srcId = o.optString("srcId", ""),
                        si = o.optInt("si", 19),
                        gi = o.optInt("gi", 0),
                        isComp = o.optBoolean("isComp", false),
                        prompt = p,
                        options = opts,
                        explanation = o.optString("e", ""),
                        diff = o.optString("diff", "Hard"),
                        level = rawLvl,
                        ts = o.optLong("ts", 0L),
                    )
                )
            }
        }

        val prefsObj = getInnerObjOrNull(root, KEY_PREFS)
        val preferredLang = prefsObj
            ?.let { p -> p.optString("optStyle", "").ifBlank { p.optString("lang", "") } }
            ?.takeIf { it in setOf("hi", "en", "bi") }
            .orEmpty()
        val dailyTarget = (prefsObj?.optInt("dailyTarget", 50) ?: 50).let {
            if (it <= 0) 50 else it.coerceIn(10, 250)
        }

        val wrongReasons = HashMap<String, String>()
        getInnerObjOrNull(root, KEY_WRONG_REASONS)?.let { obj ->
            obj.keys().forEach { k ->
                val v = obj.optString(k, "").trim()
                if (v.isNotBlank()) wrongReasons[k] = v
            }
        }

        val safarStars = HashMap<String, Int>()
        getInnerObjOrNull(root, KEY_MS_STARS)?.let { obj ->
            obj.keys().forEach { k ->
                val s = obj.optInt(k, 0).coerceIn(0, 3)
                if (s > 0) safarStars[k] = s
            }
        }

        val safarExamDate = root.optString(KEY_MS_EXAM, "").trim().trim('"')

        return SscProgressSnapshot(
            attempts = attempts,
            memory = memory,
            srsBoxes = srsBoxes,
            bookmarks = bookmarks,
            reads = reads,
            known = known,
            dailyCounts = dailyCounts,
            bestStreak = bestStreak,
            lastRead = lastRead,
            diagReports = diagReports,
            fixPack = fixPack,
            aiExplainCache = aiExplainCache,
            aiCustomTests = aiCustomTests,
            aiChat = aiChat,
            aiPlan = aiPlan,
            aiChapterPacks = aiChapterPacks,
            aiCoachReportJson = aiCoachReportJson,
            aiTranslations = aiTranslations,
            savedAiBank = savedAiBank,
            preferredLang = preferredLang,
            wrongReasons = wrongReasons,
            safarStars = safarStars,
            safarExamDate = safarExamDate,
            dailyTarget = dailyTarget,
        )
    }

    private fun parseFlagSet(root: JSONObject, key: String): Set<String> {
        val obj = getInnerObjOrNull(root, key) ?: return emptySet()
        val set = HashSet<String>(obj.length() + 8)
        obj.keys().forEach { k ->
            val raw = obj.opt(k)
            val truthy = when (raw) {
                null, JSONObject.NULL -> false
                is Boolean -> raw
                is Number -> raw.toLong() != 0L
                is String -> raw.isNotBlank() && raw != "0" && !raw.equals("false", ignoreCase = true)
                else -> true
            }
            if (truthy) set.add(k)
        }
        return set
    }

    private fun getInnerObj(root: JSONObject, key: String): JSONObject =
        getInnerObjOrNull(root, key) ?: JSONObject()

    private fun getInnerObjOrNull(root: JSONObject, key: String): JSONObject? {
        val raw = root.opt(key) ?: return null
        return when (raw) {
            is JSONObject -> raw
            is String -> if (raw.isBlank()) null else runCatching { JSONObject(raw) }.getOrNull()
            else -> null
        }
    }

    private fun getInnerArr(root: JSONObject, key: String): JSONArray =
        getInnerArrOrNull(root, key) ?: JSONArray()

    private fun getInnerArrOrNull(root: JSONObject, key: String): JSONArray? {
        val raw = root.opt(key) ?: return null
        return when (raw) {
            is JSONArray -> raw
            is String -> if (raw.isBlank()) null else runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        }
    }

    private fun encodeSplit(s: Diag100SectionSplit): JSONObject = JSONObject().apply {
        put("total", s.total)
        put("correct", s.correct)
        put("wrong", s.wrong)
        put("skipped", s.skipped)
        put("rawMarks", s.rawMarks)
        put("negMarks", s.negMarks)
        put("score", s.score)
        put("maxMarks", s.maxMarks)
        put("accuracy", s.accuracy)
    }

    private fun decodeSplit(obj: JSONObject?): Diag100SectionSplit {
        if (obj == null) return Diag100SectionSplit()
        return Diag100SectionSplit(
            total = obj.optInt("total", 0),
            correct = obj.optInt("correct", 0),
            wrong = obj.optInt("wrong", 0),
            skipped = obj.optInt("skipped", 0),
            rawMarks = obj.optDouble("rawMarks", 0.0),
            negMarks = obj.optDouble("negMarks", 0.0),
            score = obj.optDouble("score", 0.0),
            maxMarks = obj.optDouble("maxMarks", 0.0),
            accuracy = obj.optInt("accuracy", 0),
        )
    }

    private fun encodeDiagRx(rx: Diag100Rx): JSONObject = JSONObject().apply {
        put("headline", rx.headline)
        put("marksToTarget", rx.marksToTarget)
        put("verdict", rx.verdict)
        put("mustStudyNow", JSONArray().apply {
            rx.mustStudyNow.forEach { p ->
                put(JSONObject().apply {
                    put("topic", p.topic)
                    put("subject", p.subject)
                    put("subjectIndex", p.subjectIndex)
                    put("priority", p.priority)
                    put("why", p.why)
                    put("howToStudy", p.howToStudy)
                })
            }
        })
        put("easyBoosters", JSONArray(rx.easyBoosters))
        put("computerAdvice", rx.computerAdvice)
        put("weekPlan", JSONArray().apply {
            rx.weekPlan.forEach { d ->
                put(JSONObject().apply {
                    put("day", d.day)
                    put("focus", d.focus)
                })
            }
        })
    }

    private fun decodeDiagRx(obj: JSONObject): Diag100Rx {
        val msArr = obj.optJSONArray("mustStudyNow") ?: JSONArray()
        val ms = (0 until msArr.length()).mapNotNull { idx ->
            val x = msArr.optJSONObject(idx) ?: return@mapNotNull null
            Diag100PriorityItem(
                topic = x.optString("topic", ""),
                subject = x.optString("subject", ""),
                subjectIndex = x.optInt("subjectIndex", 0),
                priority = x.optString("priority", "High"),
                why = x.optString("why", ""),
                howToStudy = x.optString("howToStudy", ""),
            ).takeIf { it.topic.isNotBlank() }
        }
        val ebArr = obj.optJSONArray("easyBoosters") ?: JSONArray()
        val eb = (0 until ebArr.length()).mapNotNull { ebArr.optString(it).takeIf(String::isNotBlank) }
        val wpArr = obj.optJSONArray("weekPlan") ?: JSONArray()
        val wp = (0 until wpArr.length()).mapNotNull { idx ->
            val d = wpArr.optJSONObject(idx) ?: return@mapNotNull null
            Diag100WeekDay(d.optString("day", "Day ${idx + 1}"), d.optString("focus", ""))
        }
        return Diag100Rx(
            headline = obj.optString("headline", ""),
            marksToTarget = obj.optString("marksToTarget", ""),
            verdict = obj.optString("verdict", ""),
            mustStudyNow = ms,
            easyBoosters = eb,
            computerAdvice = obj.optString("computerAdvice", ""),
            weekPlan = wp,
        )
    }

    private fun encodeDiagReport(r: Diag100Report): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("ts", r.ts)
        put("count", r.count)
        put("scope", r.scope)
        put("perQ", r.perQ)
        put("negPen", r.negPen)
        put("hasNeg", r.hasNeg)
        put("timeSec", r.timeSec)
        put("correct", r.correct)
        put("wrong", r.wrong)
        put("skipped", r.skipped)
        put("rawMarks", r.rawMarks)
        put("negMarks", r.negMarks)
        put("score", r.score)
        put("accuracy", r.accuracy)
        put("gk", encodeSplit(r.gk))
        put("comp", encodeSplit(r.comp))
        put("subjects", JSONArray().apply {
            r.subjects.forEach { s ->
                put(JSONObject().apply {
                    put("si", s.si)
                    put("name", s.name)
                    put("isComp", s.isComp)
                    put("total", s.total)
                    put("correct", s.correct)
                    put("wrong", s.wrong)
                    put("skipped", s.skipped)
                    put("score", s.score)
                    put("maxMarks", s.maxMarks)
                    put("accuracy", s.accuracy)
                })
            }
        })
        put("weakChaps", JSONArray().apply {
            r.weakChaps.forEach { w ->
                put(JSONObject().apply {
                    put("si", w.si)
                    put("gi", w.gi)
                    put("subject", w.subject)
                    put("chapter", w.chapter)
                    put("isComp", w.isComp)
                    put("wrong", w.wrong)
                    put("skipped", w.skipped)
                    put("total", w.total)
                })
            }
        })
        put("review", JSONArray().apply {
            r.review.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("si", v.si)
                    put("gi", v.gi)
                    put("isComp", v.isComp)
                    put("status", v.status)
                    put("selOrigIdx", v.selOrigIdx)
                    if (v.timeMs > 0L) put("timeMs", v.timeMs)
                })
            }
        })
        if (r.aiRx != null) put("aiRx", encodeDiagRx(r.aiRx))
        put("examStyle", r.examStyle)
    }

    private fun decodeDiagReport(obj: JSONObject): Diag100Report {
        val subjArr = obj.optJSONArray("subjects") ?: JSONArray()
        val subjects = (0 until subjArr.length()).mapNotNull { idx ->
            val s = subjArr.optJSONObject(idx) ?: return@mapNotNull null
            Diag100SubjectStat(
                si = s.optInt("si", 0),
                name = s.optString("name", ""),
                isComp = s.optBoolean("isComp", false),
                total = s.optInt("total", 0),
                correct = s.optInt("correct", 0),
                wrong = s.optInt("wrong", 0),
                skipped = s.optInt("skipped", 0),
                score = s.optDouble("score", 0.0),
                maxMarks = s.optDouble("maxMarks", 0.0),
                accuracy = s.optInt("accuracy", 0),
            )
        }
        val wcArr = obj.optJSONArray("weakChaps") ?: JSONArray()
        val weakChaps = (0 until wcArr.length()).mapNotNull { idx ->
            val w = wcArr.optJSONObject(idx) ?: return@mapNotNull null
            Diag100WeakChapter(
                si = w.optInt("si", 0),
                gi = w.optInt("gi", 0),
                subject = w.optString("subject", ""),
                chapter = w.optString("chapter", ""),
                isComp = w.optBoolean("isComp", false),
                wrong = w.optInt("wrong", 0),
                skipped = w.optInt("skipped", 0),
                total = w.optInt("total", 0),
            )
        }
        val revArr = obj.optJSONArray("review") ?: JSONArray()
        val review = (0 until revArr.length()).mapNotNull { idx ->
            val v = revArr.optJSONObject(idx) ?: return@mapNotNull null
            Diag100ReviewItem(
                id = v.optString("id", ""),
                si = v.optInt("si", 0),
                gi = v.optInt("gi", 0),
                isComp = v.optBoolean("isComp", false),
                status = v.optString("status", "skip"),
                selOrigIdx = v.optInt("selOrigIdx", -1),
                timeMs = v.optLong("timeMs", 0L),
            ).takeIf { it.id.isNotBlank() }
        }
        return Diag100Report(
            id = obj.optString("id", "d_${obj.optLong("ts", 0L)}"),
            ts = obj.optLong("ts", 0L),
            count = obj.optInt("count", 50),
            scope = obj.optString("scope", "mix"),
            perQ = obj.optDouble("perQ", 2.0),
            negPen = obj.optDouble("negPen", 0.5),
            hasNeg = obj.optBoolean("hasNeg", true),
            timeSec = obj.optInt("timeSec", 0),
            correct = obj.optInt("correct", 0),
            wrong = obj.optInt("wrong", 0),
            skipped = obj.optInt("skipped", 0),
            rawMarks = obj.optDouble("rawMarks", 0.0),
            negMarks = obj.optDouble("negMarks", 0.0),
            score = obj.optDouble("score", 0.0),
            accuracy = obj.optInt("accuracy", 0),
            gk = decodeSplit(obj.optJSONObject("gk")),
            comp = decodeSplit(obj.optJSONObject("comp")),
            subjects = subjects,
            weakChaps = weakChaps,
            review = review,
            aiRx = obj.optJSONObject("aiRx")?.let(::decodeDiagRx),
            examStyle = obj.optString("examStyle", "ntpc_2026"),
        )
    }

    private fun encodeFixPack(p: FixPack): JSONObject = JSONObject().apply {
        put("testId", p.testId)
        put("testTs", p.testTs)
        put("score", p.score)
        put("count", p.count)
        put("scope", p.scope)
        put("gk", encodeSplit(p.gk))
        put("comp", encodeSplit(p.comp))
        put("items", JSONArray().apply {
            p.items.forEach { it ->
                put(JSONObject().apply {
                    put("id", it.id)
                    put("si", it.si)
                    put("gi", it.gi)
                    put("isComp", it.isComp)
                    put("origStatus", it.origStatus)
                    put("selOrigIdx", it.selOrigIdx)
                    put("fixed", it.fixed)
                    put("fixedAt", it.fixedAt)
                })
            }
        })
        put("tasks", JSONArray().apply {
            p.tasks.forEach { t ->
                put(JSONObject().apply {
                    put("tid", t.tid)
                    put("topic", t.topic)
                    put("subject", t.subject)
                    put("subjectIndex", t.subjectIndex)
                    put("priority", t.priority)
                    put("why", t.why)
                    put("how", t.how)
                    put("done", t.done)
                })
            }
        })
        put("updatedAt", p.updatedAt)
    }

    private fun decodeFixPack(obj: JSONObject): FixPack {
        val itemsArr = obj.optJSONArray("items") ?: JSONArray()
        val items = (0 until itemsArr.length()).mapNotNull { idx ->
            val it = itemsArr.optJSONObject(idx) ?: return@mapNotNull null
            FixItem(
                id = it.optString("id", ""),
                si = it.optInt("si", 0),
                gi = it.optInt("gi", 0),
                isComp = it.optBoolean("isComp", false),
                origStatus = it.optString("origStatus", "skip"),
                selOrigIdx = it.optInt("selOrigIdx", -1),
                fixed = it.optBoolean("fixed", false),
                fixedAt = it.optLong("fixedAt", 0L),
            ).takeIf { x -> x.id.isNotBlank() }
        }
        val tasksArr = obj.optJSONArray("tasks") ?: JSONArray()
        val tasks = (0 until tasksArr.length()).mapNotNull { idx ->
            val t = tasksArr.optJSONObject(idx) ?: return@mapNotNull null
            FixTask(
                tid = t.optString("tid", "tk_$idx"),
                topic = t.optString("topic", ""),
                subject = t.optString("subject", ""),
                subjectIndex = t.optInt("subjectIndex", 0),
                priority = t.optString("priority", "High"),
                why = t.optString("why", ""),
                how = t.optString("how", ""),
                done = t.optBoolean("done", false),
            ).takeIf { x -> x.topic.isNotBlank() }
        }
        return FixPack(
            testId = obj.optString("testId", ""),
            testTs = obj.optLong("testTs", 0L),
            score = obj.optDouble("score", 0.0),
            count = obj.optInt("count", 50),
            scope = obj.optString("scope", "mix"),
            gk = decodeSplit(obj.optJSONObject("gk")),
            comp = decodeSplit(obj.optJSONObject("comp")),
            items = items,
            tasks = tasks,
            updatedAt = obj.optLong("updatedAt", 0L),
        )
    }

    private fun encodeAiExplain(c: AiExplainCard): JSONObject = JSONObject().apply {
        put("conceptTitle", c.conceptTitle)
        put("topicTag", c.topicTag)
        put("difficulty", c.difficulty)
        put("oneLiner", c.oneLiner)
        put("correctReason", c.correctReason)
        put("optionsBreakdown", JSONArray().apply {
            c.optionsBreakdown.forEach { o ->
                put(JSONObject().apply {
                    put("option", o.option)
                    put("status", if (o.isCorrect) "correct" else "wrong")
                    put("why", o.why)
                })
            }
        })
        put("memoryTrick", c.memoryTrick)
        put("examTrap", c.examTrap)
        put("bonusFacts", JSONArray(c.bonusFacts))
    }

    private fun decodeAiExplain(obj: JSONObject, depth: String, ts: Long): AiExplainCard {
        val optsArr = obj.optJSONArray("optionsBreakdown") ?: JSONArray()
        val opts = (0 until optsArr.length()).mapNotNull { idx ->
            val o = optsArr.optJSONObject(idx) ?: return@mapNotNull null
            val optText = o.optString("option").ifBlank { o.optString("opt") }.ifBlank { o.optString("label") }
            val isOk = o.optString("status").contains("correct", ignoreCase = true)
            AiOptionBreakdown(optText, isOk, o.optString("why", ""))
                .takeIf { it.option.isNotBlank() }
        }
        val factsArr = obj.optJSONArray("bonusFacts") ?: JSONArray()
        val facts = (0 until factsArr.length()).mapNotNull { factsArr.optString(it).takeIf(String::isNotBlank) }
        return AiExplainCard(
            conceptTitle = obj.optString("conceptTitle", ""),
            topicTag = obj.optString("topicTag", ""),
            difficulty = obj.optString("difficulty", "Medium"),
            oneLiner = obj.optString("oneLiner", ""),
            correctReason = obj.optString("correctReason", ""),
            optionsBreakdown = opts,
            memoryTrick = obj.optString("memoryTrick", ""),
            examTrap = obj.optString("examTrap", ""),
            bonusFacts = facts,
            depth = depth,
            timestamp = ts,
        )
    }

    private fun encodeAiCustomTest(t: AiCustomTest): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("difficulty", t.difficulty)
        put("topic", t.topic)
        put("summary", t.summary)
        put("si", t.si)
        put("source", t.source)
        put("ts", t.ts)
        put("mcqs", JSONArray().apply {
            t.mcqs.forEach { m ->
                put(JSONObject().apply {
                    if (m.bankId != null) put("bankId", m.bankId)
                    put("p", m.prompt)
                    put("o", JSONArray(m.options))
                    put("e", m.explanation)
                    put("diff", m.diff)
                })
            }
        })
    }

    private fun decodeAiCustomTest(obj: JSONObject): AiCustomTest {
        val mArr = obj.optJSONArray("mcqs") ?: JSONArray()
        val mcqs = (0 until mArr.length()).mapNotNull { idx ->
            val m = mArr.optJSONObject(idx) ?: return@mapNotNull null
            val oArr = m.optJSONArray("o") ?: return@mapNotNull null
            val opts = (0 until oArr.length()).map { oArr.optString(it, "") }
            if (opts.size < 2) return@mapNotNull null
            AiGeneratedMcq(
                bankId = m.optString("bankId").takeIf(String::isNotBlank),
                prompt = m.optString("p", ""),
                options = opts,
                explanation = m.optString("e", ""),
                diff = m.optString("diff", "Medium"),
            )
        }
        return AiCustomTest(
            id = obj.optString("id", "t_${obj.optLong("ts", 0L)}"),
            title = obj.optString("title", "AI Custom Test"),
            difficulty = obj.optString("difficulty", "Mixed"),
            topic = obj.optString("topic", ""),
            summary = obj.optString("summary", ""),
            si = obj.optInt("si", -1),
            source = obj.optString("source", "ai"),
            ts = obj.optLong("ts", 0L),
            mcqs = mcqs,
        )
    }

    companion object {
        const val KEY_ATT = "p1_att"
        const val KEY_MEM = "p1_mem"
        const val KEY_RBOX = "r_box"
        const val KEY_BM = "r_bm"
        const val KEY_READ = "r_read"
        const val KEY_KNOW = "p1_know"
        const val KEY_DAILY = "p1_daily"
        const val KEY_DIAG100 = "p1_diag_100"
        const val KEY_FIXES = "p1_diag_fixes"
        const val KEY_AI_EXP = "p1_ai_exp"
        const val KEY_AI_TESTS = "p1_ai_tests"
        const val KEY_AI_CHAT = "p1_ai_chat"
        const val KEY_AI_PLAN = "p1_ai_plan"
        const val KEY_AI_CHAP = "p1_ai_chap"
        const val KEY_AI_REPORT = "p1_ai_report"
        const val KEY_AI_TRANS = "p1_ai_trans"
        const val KEY_SAVED_AI_BANK = "p1_saved_ai_bank"
        const val KEY_BEST = "p1_best"
        const val KEY_BEST_STREAK = "p1_streak_best"
        const val KEY_LAST_READ = "p1_last_read"
        const val KEY_PREFS = "p1_prefs"
        const val KEY_MS_STARS = "p1_ms_stars"
        const val KEY_MS_EXAM = "p1_ms_exam"
        const val KEY_WRONG_REASONS = "p1_wrong_reasons"
        private val DATE_REGEX = Regex("^\\d{4}-\\d{1,2}-\\d{1,2}$")

        fun todayDateKey(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Date())
        }

        fun todayUnpaddedKey(): String {
            val cal = java.util.Calendar.getInstance()
            return "${cal.get(java.util.Calendar.YEAR)}-${cal.get(java.util.Calendar.MONTH) + 1}-${cal.get(java.util.Calendar.DAY_OF_MONTH)}"
        }

        fun normalizeDateKey(raw: String): String {
            val parts = raw.split("-")
            if (parts.size != 3) return raw
            val y = parts[0]
            val m = parts[1].toIntOrNull() ?: return raw
            val d = parts[2].toIntOrNull() ?: return raw
            return String.format(Locale.US, "%s-%02d-%02d", y, m, d)
        }
    }
}
