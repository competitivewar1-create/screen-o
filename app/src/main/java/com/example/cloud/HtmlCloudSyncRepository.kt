package com.example.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.HtmlDocumentDao
import com.example.data.local.HtmlDocumentEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Keep
@IgnoreExtraProperties
data class HtmlProgressCloudRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val docKey: String = "",
    val title: String = "",
    val sourceUri: String? = null,
    val lastScrollY: Long = 0L,
    val scrollPercent: Double = 0.0,
    val localStorageJson: String = "{}",
    val domStateJson: String = "{}",
    val bookmarksJson: String = "[]",
    val notesText: String = "",
    val readerTheme: String = "DAY",
    val zoomPercent: Long = 100L,
    val interactionCount: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CloudSyncSummary(
    val uploadedCount: Int,
    val restoredCount: Int,
    val totalCloudDocs: Int,
    val syncedAtMillis: Long,
)

data class CloudSyncDiagnostics(
    val accountLabel: String = "",
    val shortUid: String = "",
    val uidMask: String = "",
    val docKey: String = "asset_ssc_master_workspace_html",
    val docId: String = "",
    val allDocCount: Int = 0,
    val matchedDocCount: Int = 0,
    val allDocIds: String = "",
    val localAttemptedCount: Int = 0,
    val cloudAttemptedCount: Int = 0,
    val rawAttKeys: Int = 0,
    val payloadChars: Int = 0,
    val encChars: Int = 0,
    val attHash: String = "",
    val source: String = "", // SERVER | CACHE | PENDING
    val hasPendingWrites: Boolean = false,
    val writeVerify: String = "", // ok | mismatch | unverified | ""
    val dbTail: String = "",
    val clientUpdatedAtMs: Long = 0L,
    val serverUpdatedAtMs: Long = 0L,
    val cloudUpdatedAtMillis: Long = 0L,
    val decodeStatus: String = "ok", // ok | error
    val healthStatus: String = "idle", // idle | syncing | synced | mismatch | error | signed_out
    val lastError: String = "",
)

private fun maskUid(uid: String): String {
    if (uid.isBlank()) return ""
    return if (uid.length > 10) "${uid.take(4)}…${uid.takeLast(6)}" else "…${uid.takeLast(6)}"
}

sealed class CloudSyncUiState {
    data object Idle : CloudSyncUiState()
    data object Syncing : CloudSyncUiState()
    data class Success(val message: String, val syncedAtMillis: Long) : CloudSyncUiState()
    data class Error(val message: String) : CloudSyncUiState()
}

object HtmlCloudCodec {
    private const val GZ_PREFIX = "gz:"
    const val MAX_LOCAL_STORAGE_CHARS = 700_000
    const val MAX_DOM_STATE_CHARS = 120_000
    const val MAX_BOOKMARKS_CHARS = 120_000
    const val MAX_NOTES_CHARS = 60_000
    const val MAX_TITLE_CHARS = 160
    const val MAX_SOURCE_URI_CHARS = 240
    const val MAX_THEME_CHARS = 40

    fun buildDocKey(sourceUri: String?, title: String): String {
        val rawSeed = sourceUri?.takeIf { it.isNotBlank() } ?: "title:${title.trim().lowercase()}"
        val sanitized = rawSeed
            .replace("://", "_")
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        if (sanitized.isNotBlank() && sanitized.length <= 100 && !rawSeed.startsWith("content:")) {
            return sanitized
        }
        val hash = sha256Short(rawSeed)
        val prefix = sanitized.take(40).trim('_').ifBlank { "html" }
        return "${prefix}_$hash".take(120)
    }

    /**
     * Strict key scoping for bundled quizzes so SSC and Computer progress never mix on shared origins.
     */
    fun allowedPrefixesFor(sourceUri: String?): List<String>? = when (sourceUri?.trim()) {
        "asset://ssc_master_workspace.html" -> listOf("p1_", "r_")
        "asset://computer_master_workspace.html" -> listOf("comp_")
        else -> null
    }

    fun filterLocalStorageJson(rawJson: String, sourceUri: String?): String {
        val prefixes = allowedPrefixesFor(sourceUri) ?: return rawJson.ifBlank { "{}" }
        val obj = runCatching { JSONObject(rawJson.ifBlank { "{}" }) }.getOrNull() ?: return "{}"
        val out = JSONObject()
        val iter = obj.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            if (prefixes.any { k.startsWith(it) }) {
                out.put(k, obj.opt(k))
            }
        }
        return out.toString()
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun gzipEncode(text: String): String? = runCatching {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        GZ_PREFIX + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    fun encodeForCloud(raw: String, maxChars: Int): String {
        val safe = raw.ifBlank { "{}" }
        if (safe.length <= 16_000 && safe.length <= maxChars) {
            return safe
        }
        val compressed = gzipEncode(safe)
        if (compressed != null && compressed.length < safe.length && compressed.length <= maxChars) {
            return compressed
        }
        if (safe.length <= maxChars) {
            return safe
        }
        // Never truncate JSON mid-string (corrupts progress). Prune disposable AI caches first.
        val root = runCatching { JSONObject(safe) }.getOrNull() ?: return "{}"
        val disposableCaches = listOf("p1_ai_exp", "p1_ai_trans", "p1_ai_chap", "p1_ai_chat", "p1_ai_report")
        for (cacheKey in disposableCaches) {
            if (root.has(cacheKey)) {
                root.remove(cacheKey)
                val pruned = root.toString()
                val prunedGz = gzipEncode(pruned)
                if (prunedGz != null && prunedGz.length <= maxChars) return prunedGz
                if (pruned.length <= maxChars) return pruned
            }
        }
        // Last resort: keep core progress keys intact instead of emitting broken JSON.
        val coreKeys = setOf(
            "p1_att", "p1_mem", "r_box", "r_bm", "r_read", "p1_know",
            "p1_daily", "p1_best", "p1_streak_best", "p1_last_read",
            "p1_prefs", "p1_diag_100", "p1_diag_fixes", "p1_saved_ai_bank",
            "p1_ms_stars", "p1_ms_exam", "p1_ms_rev", "p1_ms_log", "p1_ms_zoom",
        )
        val coreOnly = JSONObject()
        val iter = root.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            if (k in coreKeys) coreOnly.put(k, root.opt(k))
        }
        val coreStr = coreOnly.toString()
        val coreGz = gzipEncode(coreStr)
        return when {
            coreGz != null && coreGz.length <= maxChars -> coreGz
            coreStr.length <= maxChars -> coreStr
            else -> throw IllegalStateException("Progress payload exceeds cloud size limit ($maxChars chars)")
        }
    }

    fun decodeFromCloudStrict(encoded: String): Result<String> {
        if (encoded.isBlank()) return Result.success("{}")
        if (!encoded.startsWith(GZ_PREFIX)) return Result.success(encoded)
        return runCatching {
            val bytes = Base64.decode(encoded.removePrefix(GZ_PREFIX), Base64.NO_WRAP)
            GZIPInputStream(ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.onFailure { err ->
            Log.e("HtmlCloudCodec", "Strict gzip decompress failed; aborting overwrite", err)
        }
    }

    fun decodeFromCloud(encoded: String): String {
        return decodeFromCloudStrict(encoded).getOrElse { "{}" }
    }

    /**
     * Counts unique question IDs in p1_att where max(attempts, correct + wrong) > 0,
     * matching Web's isAttemptedWeb(qId) formula exactly.
     */
    fun countAttemptedEntries(rawLocalStorageJson: String): Int {
        val root = runCatching { JSONObject(rawLocalStorageJson.ifBlank { "{}" }) }.getOrNull() ?: return 0
        val attObj = asJsonObjectOrNull(root.opt("p1_att")) ?: return 0
        var count = 0
        val iter = attObj.keys()
        while (iter.hasNext()) {
            val qid = iter.next()
            val entry = attObj.opt(qid)
            val attempted = when (entry) {
                is JSONObject -> {
                    val a = entry.optInt("a", 0)
                    val c = entry.optInt("c", 0)
                    val w = entry.optInt("w", 0)
                    maxOf(a, c + w) > 0
                }
                is Number -> entry.toInt() > 0
                is Boolean -> entry
                else -> false
            }
            if (attempted) count++
        }
        return count
    }

    fun countRawAttKeys(rawLocalStorageJson: String): Int {
        val root = runCatching { JSONObject(rawLocalStorageJson.ifBlank { "{}" }) }.getOrNull() ?: return 0
        val attObj = asJsonObjectOrNull(root.opt("p1_att")) ?: return 0
        return attObj.length()
    }

    fun computeAttKeysHash(rawLocalStorageJson: String): String {
        val root = runCatching { JSONObject(rawLocalStorageJson.ifBlank { "{}" }) }.getOrNull() ?: return ""
        val attObj = asJsonObjectOrNull(root.opt("p1_att")) ?: return ""
        val joined = attObj.keys().asSequence().toList().sorted().joinToString(",")
        var h = 0x811c9dc5u
        for (i in 0 until joined.length) {
            h = h xor joined[i].code.toUInt()
            h *= 0x01000193u
        }
        return "%08x".format(h.toInt())
    }

    /**
     * Non-destructive, timestamp- and count-aware merge for localStorage JSON across devices:
     * preserves quiz attempts, memory boxes, spaced recall schedules, daily streaks,
     * reads, bookmarks, known items, and web section best scores from BOTH phone and web.
     */
    fun mergeLocalStorageJson(
        localJson: String,
        cloudJson: String,
        preferCloudScalars: Boolean,
    ): String {
        val localObj = runCatching { JSONObject(localJson.ifBlank { "{}" }) }.getOrNull() ?: JSONObject()
        val cloudObj = runCatching { JSONObject(cloudJson.ifBlank { "{}" }) }.getOrNull() ?: JSONObject()
        val base = if (preferCloudScalars) JSONObject(localObj.toString()) else JSONObject(cloudObj.toString())
        val winner = if (preferCloudScalars) cloudObj else localObj

        val keys = winner.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val winVal = winner.opt(key)
            val baseVal = base.opt(key)
            when {
                key == "p1_daily" && isJsonObjectLike(winVal) && isJsonObjectLike(baseVal) -> {
                    val merged = mergeDailyMaps(asJsonObject(baseVal), asJsonObject(winVal))
                    base.put(key, merged.toString())
                }
                key == "p1_best" -> {
                    // Preserve web's object-shaped section score map even if an older app wrote a numeric streak string
                    val bObj = asJsonObjectOrNull(baseVal)
                    val wObj = asJsonObjectOrNull(winVal)
                    when {
                        bObj != null && wObj != null -> base.put(key, mergeBestScoreMaps(bObj, wObj).toString())
                        bObj != null -> base.put(key, bObj.toString())
                        wObj != null -> base.put(key, wObj.toString())
                        winVal != null -> base.put(key, winVal)
                    }
                }
                key == "p1_streak_best" -> {
                    val bNum = baseVal?.toString()?.toIntOrNull() ?: 0
                    val wNum = winVal?.toString()?.toIntOrNull() ?: 0
                    base.put(key, maxOf(bNum, wNum).toString())
                }
                key in setOf("p1_att", "p1_mem", "r_box") && isJsonObjectLike(winVal) && isJsonObjectLike(baseVal) -> {
                    val merged = mergeTimestampedMaps(key, asJsonObject(baseVal), asJsonObject(winVal))
                    base.put(key, merged.toString())
                }
                key == "p1_ms_stars" && isJsonObjectLike(winVal) && isJsonObjectLike(baseVal) -> {
                    val merged = mergeMaxIntMaps(asJsonObject(baseVal), asJsonObject(winVal))
                    base.put(key, merged.toString())
                }
                key in setOf("r_bm", "r_read", "p1_know") && isJsonObjectLike(winVal) && isJsonObjectLike(baseVal) -> {
                    val merged = mergeFlagMaps(asJsonObject(baseVal), asJsonObject(winVal))
                    base.put(key, merged.toString())
                }
                isJsonObjectString(winVal) && isJsonObjectString(baseVal) -> {
                    val mergedInner = mergeNestedStringMaps(baseVal as String, winVal as String)
                    if (key == "p1_prefs") {
                        base.put(key, alignPrefsObjectString(mergedInner))
                    } else {
                        base.put(key, mergedInner)
                    }
                }
                winVal is JSONObject && baseVal is JSONObject -> {
                    base.put(key, mergeJsonObjects(baseVal, winVal))
                }
                winVal != null && !isEmptyPayload(winVal) -> {
                    base.put(key, if (key == "p1_prefs" && isJsonObjectString(winVal)) alignPrefsObjectString(winVal as String) else winVal)
                }
                baseVal == null && winVal != null -> {
                    base.put(key, winVal)
                }
            }
        }
        return base.toString()
    }

    private fun isEmptyPayload(value: Any?): Boolean {
        val s = (value as? String)?.trim() ?: return false
        return s.isEmpty() || s == "{}" || s == "[]" || s == "null"
    }

    private fun isJsonObjectLike(value: Any?): Boolean =
        value is JSONObject || isJsonObjectString(value)

    private fun asJsonObject(value: Any?): JSONObject =
        asJsonObjectOrNull(value) ?: JSONObject()

    private fun asJsonObjectOrNull(value: Any?): JSONObject? = when (value) {
        is JSONObject -> value
        is String -> {
            val trimmed = value.trim()
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                runCatching { JSONObject(trimmed) }.getOrNull()
            } else null
        }
        else -> null
    }

    private fun mergeTimestampedMaps(key: String, a: JSONObject, b: JSONObject): JSONObject {
        val out = JSONObject(a.toString())
        val iter = b.keys()
        while (iter.hasNext()) {
            val qid = iter.next()
            val bv = b.optJSONObject(qid)
            if (bv == null) {
                if (key == "p1_att" && !out.has(qid)) {
                    val rawB = b.opt(qid)
                    if (rawB is Number || rawB is Boolean) {
                        out.put(qid, rawB)
                    }
                }
                continue
            }
            val av = out.optJSONObject(qid)
            if (av == null) {
                out.put(qid, bv)
                continue
            }
            val at = maxOf(av.optLong("t", 0L), av.optLong("ts", 0L))
            val bt = maxOf(bv.optLong("t", 0L), bv.optLong("ts", 0L))
            when (key) {
                "p1_att" -> {
                    val ac = av.optInt("c", 0)
                    val aw = av.optInt("w", 0)
                    val bc = bv.optInt("c", 0)
                    val bw = bv.optInt("w", 0)
                    val aa = maxOf(av.optInt("a", 0), ac + aw)
                    val ba = maxOf(bv.optInt("a", 0), bc + bw)
                    val pick = when {
                        bt > at -> JSONObject(bv.toString())
                        at > bt -> JSONObject(av.toString())
                        ba >= aa -> JSONObject(bv.toString())
                        else -> JSONObject(av.toString())
                    }
                    val mergedC = maxOf(ac, bc)
                    val mergedW = maxOf(aw, bw)
                    val mergedA = maxOf(aa, ba, mergedC + mergedW)
                    val mergedT = maxOf(at, bt)
                    val lastOk = when {
                        pick.has("l") -> pick.optInt("l", 0)
                        pick.has("lastOk") -> pick.optInt("lastOk", 0)
                        else -> if (mergedC > 0 && mergedW == 0) 1 else 0
                    }
                    // Never let attempt totals shrink during merge, and emit both Android (l/t) and Web (lastOk/ts) keys
                    pick.put("a", mergedA)
                    pick.put("c", mergedC)
                    pick.put("w", mergedW)
                    pick.put("l", lastOk)
                    pick.put("lastOk", lastOk)
                    pick.put("t", mergedT)
                    pick.put("ts", mergedT)
                    // Fill missing rich metadata from the other side if absent on winner
                    val other = if (bt >= at && (bt > at || ba >= aa)) av else bv
                    if (pick.optString("ch", "").isBlank() && other.optString("ch", "").isNotBlank()) {
                        pick.put("ch", other.optString("ch"))
                    }
                    if (!pick.has("opt") && other.has("opt")) {
                        pick.put("opt", other.optInt("opt", -1))
                    }
                    if (pick.optLong("ms", 0L) <= 0L && other.optLong("ms", 0L) > 0L) {
                        pick.put("ms", other.optLong("ms"))
                    }
                    if (pick.optString("md", "").isBlank() && other.optString("md", "").isNotBlank()) {
                        pick.put("md", other.optString("md"))
                    }
                    out.put(qid, pick)
                }
                "p1_mem" -> {
                    val aBox = if (av.has("b")) av.optInt("b", 0) else av.optInt("box", 0)
                    val bBox = if (bv.has("b")) bv.optInt("b", 0) else bv.optInt("box", 0)
                    val aWrong = if (av.has("w")) av.optInt("w", 0) else av.optInt("wrong", 0)
                    val bWrong = if (bv.has("w")) bv.optInt("w", 0) else bv.optInt("wrong", 0)
                    val pick = when {
                        bt > at -> JSONObject(bv.toString())
                        at > bt -> JSONObject(av.toString())
                        bBox >= aBox -> JSONObject(bv.toString())
                        else -> JSONObject(av.toString())
                    }
                    val chosenBox = if (bt > at || (bt == at && bBox >= aBox)) bBox else aBox
                    val mergedC = maxOf(av.optInt("c", 0), bv.optInt("c", 0))
                    val mergedW = maxOf(aWrong, bWrong)
                    val mergedT = maxOf(at, bt)
                    val mergedDue = maxOf(av.optLong("due", 0L), bv.optLong("due", 0L))
                    pick.put("b", chosenBox)
                    pick.put("box", chosenBox)
                    pick.put("c", mergedC)
                    pick.put("w", mergedW)
                    pick.put("wrong", mergedW)
                    if (mergedT > 0L) pick.put("t", mergedT)
                    if (mergedDue > 0L) pick.put("due", mergedDue)
                    out.put(qid, pick)
                }
                else -> {
                    // r_box: support both web "d" and native "n" due-date fields identically
                    val aDue = maxOf(av.optLong("n", 0L), av.optLong("d", 0L))
                    val bDue = maxOf(bv.optLong("n", 0L), bv.optLong("d", 0L))
                    val chosen = when {
                        bt > at -> JSONObject(bv.toString())
                        at > bt -> JSONObject(av.toString())
                        bDue >= aDue -> JSONObject(bv.toString())
                        else -> JSONObject(av.toString())
                    }
                    val chosenDue = maxOf(chosen.optLong("n", 0L), chosen.optLong("d", 0L))
                    if (chosenDue > 0L) {
                        chosen.put("d", chosenDue)
                        chosen.put("n", chosenDue)
                    }
                    if (chosen.optLong("t", 0L) <= 0L && maxOf(at, bt) > 0L) {
                        chosen.put("t", maxOf(at, bt))
                    }
                    out.put(qid, chosen)
                }
            }
        }
        return out
    }

    private fun mergeFlagMaps(a: JSONObject, b: JSONObject): JSONObject {
        val out = JSONObject(a.toString())
        val iter = b.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            val bv = b.optLong(k, if (b.optBoolean(k, false)) 1L else 0L)
            val av = out.optLong(k, if (out.optBoolean(k, false)) 1L else 0L)
            if (bv != 0L || av != 0L) {
                out.put(k, maxOf(av, bv).takeIf { it > 0L } ?: 1L)
            }
        }
        return out
    }

    private fun mergeMaxIntMaps(a: JSONObject, b: JSONObject): JSONObject {
        val out = JSONObject(a.toString())
        val iter = b.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            val bv = b.optInt(k, 0)
            val av = out.optInt(k, 0)
            out.put(k, maxOf(av, bv))
        }
        return out
    }

    private fun mergeDailyMaps(a: JSONObject, b: JSONObject): JSONObject {
        val dateRegex = Regex("^\\d{4}-\\d{1,2}-\\d{1,2}$")
        val merged = JSONObject()
        fun ingest(obj: JSONObject) {
            obj.keys().forEach { k ->
                if (dateRegex.matches(k)) {
                    val norm = normalizeDateKey(k)
                    merged.put(norm, maxOf(merged.optInt(norm, 0), obj.optInt(k, 0)))
                }
            }
            val d = obj.optString("d", "")
            val c = obj.optInt("c", 0)
            if (d.isNotBlank() && dateRegex.matches(d) && c > 0) {
                val norm = normalizeDateKey(d)
                merged.put(norm, maxOf(merged.optInt(norm, 0), c))
            }
        }
        ingest(a)
        ingest(b)
        // Mirror latest day into legacy web {d, c} fields using normalized YYYY-MM-DD so Android & Web match
        val latestKey = merged.keys().asSequence().filter { dateRegex.matches(it) }.maxOrNull()
        if (latestKey != null) {
            merged.put("d", latestKey)
            merged.put("c", merged.optInt(latestKey, 0))
        }
        return merged
    }

    private fun mergeBestScoreMaps(a: JSONObject, b: JSONObject): JSONObject {
        val out = JSONObject(a.toString())
        val iter = b.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            val bv = b.optJSONObject(k) ?: continue
            val av = out.optJSONObject(k)
            if (av == null) {
                out.put(k, bv)
            } else {
                val aPct = if (av.optInt("n", 0) > 0) av.optDouble("s", 0.0) / av.optDouble("n", 1.0) else 0.0
                val bPct = if (bv.optInt("n", 0) > 0) bv.optDouble("s", 0.0) / bv.optDouble("n", 1.0) else 0.0
                if (bPct >= aPct) out.put(k, bv)
            }
        }
        return out
    }

    private fun normalizeDateKey(raw: String): String {
        val parts = raw.split("-")
        if (parts.size != 3) return raw
        val m = parts[1].toIntOrNull() ?: return raw
        val d = parts[2].toIntOrNull() ?: return raw
        return "%s-%02d-%02d".format(parts[0], m, d)
    }

    private fun isJsonObjectString(value: Any?): Boolean {
        val s = value as? String ?: return false
        val trimmed = s.trim()
        return trimmed.startsWith("{") && trimmed.endsWith("}")
    }

    private fun alignPrefsObjectString(raw: String): String {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return raw
        val lang = obj.optString("lang", "").ifBlank { obj.optString("optStyle", "") }
        if (lang in setOf("hi", "en", "bi")) {
            obj.put("lang", lang)
            obj.put("optStyle", lang)
        }
        return obj.toString()
    }

    private fun mergeNestedStringMaps(baseStr: String, winStr: String): String {
        val baseObj = runCatching { JSONObject(baseStr) }.getOrNull() ?: return winStr
        val winObj = runCatching { JSONObject(winStr) }.getOrNull() ?: return baseStr
        return mergeJsonObjects(baseObj, winObj).toString()
    }

    private fun mergeJsonObjects(base: JSONObject, winner: JSONObject): JSONObject {
        val out = JSONObject(base.toString())
        val iter = winner.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            val wv = winner.opt(k)
            val bv = out.opt(k)
            out.put(
                k,
                when {
                    wv is JSONObject && bv is JSONObject -> mergeJsonObjects(bv, wv)
                    else -> wv
                }
            )
        }
        return out
    }

    /**
     * Compares two localStorage JSON payloads semantically (ignoring JSON key order and
     * recursive stringified-JSON key order) so Android JSONObject and Web JSON.stringify
     * never ping-pong uploads when both sides hold identical progress.
     */
    fun areScopedJsonSemanticallyEqual(
        jsonA: String,
        jsonB: String,
        sourceUri: String?,
    ): Boolean {
        val scopedA = filterLocalStorageJson(jsonA, sourceUri)
        val scopedB = filterLocalStorageJson(jsonB, sourceUri)
        val objA = runCatching { JSONObject(scopedA) }.getOrNull() ?: return scopedA == scopedB
        val objB = runCatching { JSONObject(scopedB) }.getOrNull() ?: return scopedA == scopedB
        return jsonValuesEqual(parseNestedIfJson(objA), parseNestedIfJson(objB))
    }

    private fun parseNestedIfJson(value: Any?): Any? {
        return when (value) {
            is JSONObject -> {
                val out = JSONObject()
                val iter = value.keys()
                while (iter.hasNext()) {
                    val k = iter.next()
                    out.put(k, parseNestedIfJson(value.opt(k)))
                }
                out
            }
            is org.json.JSONArray -> {
                val out = org.json.JSONArray()
                for (i in 0 until value.length()) {
                    out.put(parseNestedIfJson(value.opt(i)))
                }
                out
            }
            is String -> {
                val t = value.trim()
                when {
                    t.startsWith("{") && t.endsWith("}") ->
                        runCatching { parseNestedIfJson(JSONObject(t)) }.getOrDefault(value)
                    t.startsWith("[") && t.endsWith("]") ->
                        runCatching { parseNestedIfJson(org.json.JSONArray(t)) }.getOrDefault(value)
                    else -> value
                }
            }
            else -> value
        }
    }

    private fun jsonValuesEqual(a: Any?, b: Any?): Boolean {
        if (a === b) return true
        if (a == null || a == JSONObject.NULL) return b == null || b == JSONObject.NULL
        if (b == null || b == JSONObject.NULL) return false
        return when {
            a is JSONObject && b is JSONObject -> {
                if (a.length() != b.length()) return false
                val iter = a.keys()
                while (iter.hasNext()) {
                    val k = iter.next()
                    if (!b.has(k)) return false
                    if (!jsonValuesEqual(a.opt(k), b.opt(k))) return false
                }
                true
            }
            a is org.json.JSONArray && b is org.json.JSONArray -> {
                if (a.length() != b.length()) return false
                for (i in 0 until a.length()) {
                    if (!jsonValuesEqual(a.opt(i), b.opt(i))) return false
                }
                true
            }
            a is Number && b is Number -> {
                val ad = a.toDouble()
                val bd = b.toDouble()
                ad == bd
            }
            else -> a.toString() == b.toString()
        }
    }
}

class HtmlCloudSyncRepository(
    private val db: FirebaseFirestore,
    private val databaseName: String = "",
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        databaseName = context.applicationContext.getString(R.string.firestore_database_id),
    )

    companion object {
        private const val FIRESTORE_OP_TIMEOUT_MS = 12_000L
        private const val SYNC_ALL_TIMEOUT_MS = 25_000L
        private const val PROFILE_UPDATE_INTERVAL_MS = 10 * 60 * 1000L
    }

    @Volatile
    private var lastProfileUpdateMs: Long = 0L

    private fun currentUserOrNull() = runCatching { Firebase.auth.currentUser }.getOrNull()

    private fun requireUserId(): String {
        return currentUserOrNull()?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google before syncing to cloud.")
    }

    fun observeDocumentWithPendingState(
        uid: String,
        docKey: String
    ): Flow<Triple<HtmlProgressCloudRecord?, Boolean, Boolean>> = flow {
        val path = "users/$uid/html_progress/$docKey"
        emitAll(
            db.collection("users").document(uid).collection("html_progress").document(docKey)
                .snapshots()
                .map { snapshot ->
                    val record = if (snapshot.exists()) {
                        snapshot.toObjectsCompatRecord()
                    } else {
                        null
                    }
                    Triple(record, snapshot.metadata.hasPendingWrites(), snapshot.metadata.isFromCache)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && currentUserOrNull()?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    private fun DocumentSnapshot.toObjectsCompatRecord(): HtmlProgressCloudRecord? =
        runCatching {
            toObject(
                HtmlProgressCloudRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
        }.getOrNull()

    fun observeSyncedProgress(): Flow<List<HtmlProgressCloudRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/html_progress"
        emitAll(
            db.collection("users").document(uid).collection("html_progress")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HtmlProgressCloudRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && currentUserOrNull()?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadHtmlProgress(
        entity: HtmlDocumentEntity,
        knownExists: Boolean? = null,
    ): Result<String> {
        val uidOrPlaceholder = currentUserOrNull()?.uid ?: "unauthenticated"
        val docKey = HtmlCloudCodec.buildDocKey(entity.sourceUri, entity.title)
        val docPath = "users/$uidOrPlaceholder/html_progress/$docKey"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users")
                .document(uid)
                .collection("html_progress")
                .document(docKey)

            val safeTitle = entity.title.trim().ifBlank { "HTML Workspace" }
                .take(HtmlCloudCodec.MAX_TITLE_CHARS)
            val safeSource = entity.sourceUri?.trim()
                ?.takeIf { it.isNotBlank() && it.length <= HtmlCloudCodec.MAX_SOURCE_URI_CHARS }
            val safeTheme = entity.readerTheme.trim().ifBlank { "DAY" }
                .take(HtmlCloudCodec.MAX_THEME_CHARS)

            val exists = knownExists ?: withTimeout(FIRESTORE_OP_TIMEOUT_MS) {
                docRef.get(Source.SERVER).await().exists()
            }
            val baseFields = linkedMapOf<String, Any?>(
                "title" to safeTitle,
                "sourceUri" to safeSource,
                "lastScrollY" to entity.lastScrollY.coerceIn(0, 5_000_000).toLong(),
                "scrollPercent" to entity.scrollPercent.coerceIn(0f, 100f).toDouble(),
                "localStorageJson" to HtmlCloudCodec.encodeForCloud(
                    HtmlCloudCodec.filterLocalStorageJson(entity.savedLocalStorageJson, entity.sourceUri),
                    HtmlCloudCodec.MAX_LOCAL_STORAGE_CHARS
                ),
                "domStateJson" to HtmlCloudCodec.encodeForCloud(
                    entity.savedDomStateJson,
                    HtmlCloudCodec.MAX_DOM_STATE_CHARS
                ),
                "bookmarksJson" to entity.bookmarksJson.ifBlank { "[]" }
                    .take(HtmlCloudCodec.MAX_BOOKMARKS_CHARS),
                "notesText" to entity.notesText.take(HtmlCloudCodec.MAX_NOTES_CHARS),
                "readerTheme" to safeTheme,
                "zoomPercent" to entity.zoomPercent.coerceIn(60, 220).toLong(),
                "interactionCount" to entity.interactionCount.coerceIn(0, 100_000_000).toLong(),
                "clientUpdatedAt" to entity.updatedAt.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            withTimeout(FIRESTORE_OP_TIMEOUT_MS) {
                if (exists) {
                    docRef.update(baseFields).await()
                } else {
                    val createFields = LinkedHashMap<String, Any?>(baseFields).apply {
                        put("userId", uid)
                        put("docKey", docKey)
                        put("createdAt", FieldValue.serverTimestamp())
                    }.filterValues { it != null }
                    docRef.set(createFields).await()
                }
            }
            Result.success(docKey)
        } catch (e: TimeoutCancellationException) {
            Log.w("HtmlCloudSync", "Cloud upload timed out for $docPath", e)
            Result.failure(IllegalStateException("Cloud sync timed out. Check internet connection and tap Retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(extractFirestoreRootError(e))
        }
    }

    suspend fun syncAllHtmlProgress(
        htmlDao: HtmlDocumentDao,
        preferCloudOnly: Boolean = false,
        onDiagnostics: ((CloudSyncDiagnostics) -> Unit)? = null,
    ): Result<CloudSyncSummary> = withContext(Dispatchers.IO) {
        val uidOrPlaceholder = currentUserOrNull()?.uid ?: "unauthenticated"
        val path = "users/$uidOrPlaceholder/html_progress"
        try {
            withTimeout(SYNC_ALL_TIMEOUT_MS) {
                val uid = requireUserId()
                val user = currentUserOrNull()
                val acctLabel = user?.email?.takeIf { it.isNotBlank() }
                    ?: user?.displayName?.takeIf { it.isNotBlank() }
                    ?: uid
                val colRef = db.collection("users").document(uid).collection("html_progress")
                val cloudSnap = withTimeout(FIRESTORE_OP_TIMEOUT_MS) {
                    colRef.get(Source.SERVER).await()
                }
                val hasPending = cloudSnap.metadata.hasPendingWrites() ||
                    cloudSnap.documents.any { it.metadata.hasPendingWrites() }
                val snapSource = when {
                    hasPending -> "PENDING"
                    cloudSnap.metadata.isFromCache -> "CACHE"
                    else -> "SERVER"
                }
                val allDocIdsSummary = cloudSnap.documents.joinToString(", ") { d ->
                    val encLen = d.getString("localStorageJson")?.length ?: 0
                    val sSec = d.getTimestamp("updatedAt")?.toDate()?.time?.div(1000L) ?: 0L
                    val flags = buildString {
                        if (d.metadata.hasPendingWrites()) append("P")
                        if (d.metadata.isFromCache) append("C")
                    }
                    buildString {
                        append(d.id).append("(").append(encLen).append("c")
                        if (sSec > 0L) append(",").append(sSec)
                        if (flags.isNotEmpty()) append(",").append(flags)
                        append(")")
                    }
                }
                val cloudRecords = cloudSnap.toObjects(
                    HtmlProgressCloudRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val cloudByKey = cloudRecords.associateBy { it.docKey.ifBlank { it.id } }

                val localEntities = htmlDao.observeAll().first()
                    .sortedByDescending { it.sourceUri?.trim() == "asset://ssc_master_workspace.html" }
                var restored = 0
                var uploaded = 0
                val now = System.currentTimeMillis()
                var sscDiag: CloudSyncDiagnostics? = null

                val uidMasked = maskUid(uid)
                val dbTail = runCatching {
                    db.app.options.projectId.orEmpty() + "/" + databaseName.takeLast(12)
                }.getOrDefault("")
                for (local in localEntities) {
                    val key = HtmlCloudCodec.buildDocKey(local.sourceUri, local.title)
                    val isBundledGk = local.sourceUri?.trim() == "asset://ssc_master_workspace.html"
                    // Also pull any matching legacy doc stored under the bundled sourceUri or older key
                    val matchingClouds = if (isBundledGk) {
                        cloudRecords.filter { rec ->
                            val rk = rec.docKey.ifBlank { rec.id }
                            rk == key ||
                                rec.sourceUri?.trim() == "asset://ssc_master_workspace.html" ||
                                rk == "asset_ssc_master_workspace_html"
                        }
                    } else {
                        listOfNotNull(cloudByKey[key])
                    }
                    val exactCloud = cloudByKey[key]
                    val cloud = exactCloud ?: matchingClouds.maxByOrNull { it.clientUpdatedAt }
                    val scopedLocalLs = HtmlCloudCodec.filterLocalStorageJson(local.savedLocalStorageJson, local.sourceUri)
                    if (cloud != null) {
                        var mergedCloudLs = "{}"
                        for (rec in matchingClouds.sortedBy { it.clientUpdatedAt }) {
                            val decResult = HtmlCloudCodec.decodeFromCloudStrict(rec.localStorageJson)
                            val decRaw = decResult.getOrElse { decodeErr ->
                                if (isBundledGk) {
                                    onDiagnostics?.invoke(
                                        CloudSyncDiagnostics(
                                            accountLabel = acctLabel,
                                            shortUid = uid.takeLast(6),
                                            uidMask = uidMasked,
                                            docKey = key,
                                            docId = cloud.id,
                                            allDocCount = cloudRecords.size,
                                            matchedDocCount = matchingClouds.size,
                                            allDocIds = allDocIdsSummary,
                                            localAttemptedCount = HtmlCloudCodec.countAttemptedEntries(scopedLocalLs),
                                            cloudAttemptedCount = 0,
                                            rawAttKeys = HtmlCloudCodec.countRawAttKeys(scopedLocalLs),
                                            payloadChars = rec.localStorageJson.length,
                                            encChars = rec.localStorageJson.length,
                                            attHash = HtmlCloudCodec.computeAttKeysHash(scopedLocalLs),
                                            source = snapSource,
                                            hasPendingWrites = hasPending,
                                            dbTail = dbTail,
                                            clientUpdatedAtMs = cloud.clientUpdatedAt,
                                            serverUpdatedAtMs = cloud.updatedAt?.toDate()?.time ?: 0L,
                                            cloudUpdatedAtMillis = maxOf(cloud.clientUpdatedAt, cloud.updatedAt?.toDate()?.time ?: 0L),
                                            decodeStatus = "error",
                                            healthStatus = "error",
                                            lastError = "Cloud data decompress failed — sync halted to protect your progress."
                                        )
                                    )
                                }
                                throw IllegalStateException(
                                    "Cloud payload decompress failed (${decodeErr.localizedMessage ?: "corrupt gzip"}). Sync halted to prevent overwriting cloud.",
                                    decodeErr
                                )
                            }
                            val dec = HtmlCloudCodec.filterLocalStorageJson(decRaw, local.sourceUri)
                            mergedCloudLs = HtmlCloudCodec.mergeLocalStorageJson(
                                localJson = mergedCloudLs,
                                cloudJson = dec,
                                preferCloudScalars = true
                            )
                        }
                        val decodedCloudLs = mergedCloudLs
                        val decodedCloudDom = HtmlCloudCodec.decodeFromCloudStrict(cloud.domStateJson).getOrElse { "" }
                        val cloudIsNewer = preferCloudOnly || cloud.clientUpdatedAt > local.updatedAt
                        val mergedLs = HtmlCloudCodec.mergeLocalStorageJson(
                            localJson = scopedLocalLs,
                            cloudJson = decodedCloudLs,
                            preferCloudScalars = cloudIsNewer
                        )

                        val lsDiffersFromLocal = !HtmlCloudCodec.areScopedJsonSemanticallyEqual(
                            mergedLs,
                            scopedLocalLs,
                            local.sourceUri
                        )
                        val metaDiffers = cloudIsNewer && (
                            (decodedCloudDom.isNotBlank() && decodedCloudDom != local.savedDomStateJson) ||
                                (cloud.bookmarksJson.isNotBlank() && cloud.bookmarksJson != local.bookmarksJson) ||
                                cloud.notesText != local.notesText
                            )
                        if (lsDiffersFromLocal || metaDiffers) {
                            htmlDao.updateProgress(
                                id = local.id,
                                scrollY = if (cloudIsNewer) cloud.lastScrollY.toInt().coerceAtLeast(0) else local.lastScrollY,
                                scrollPercent = if (cloudIsNewer) cloud.scrollPercent.toFloat().coerceIn(0f, 100f) else local.scrollPercent,
                                localStorageJson = if (lsDiffersFromLocal) mergedLs else local.savedLocalStorageJson,
                                domStateJson = if (cloudIsNewer && decodedCloudDom.isNotBlank()) decodedCloudDom else local.savedDomStateJson,
                                bookmarksJson = if (cloudIsNewer && cloud.bookmarksJson.isNotBlank()) cloud.bookmarksJson else local.bookmarksJson,
                                notesText = if (cloudIsNewer) cloud.notesText else local.notesText,
                                readerTheme = if (cloudIsNewer && cloud.readerTheme.isNotBlank()) cloud.readerTheme else local.readerTheme,
                                zoomPercent = if (cloudIsNewer) cloud.zoomPercent.toInt().coerceIn(60, 220) else local.zoomPercent,
                                interactionCount = maxOf(local.interactionCount, cloud.interactionCount.toInt()),
                                updatedAt = maxOf(local.updatedAt, cloud.clientUpdatedAt)
                            )
                            restored++
                        }

                        val mergedEntity = htmlDao.getById(local.id) ?: local
                        val cloudNeedsUpload = !preferCloudOnly && !HtmlCloudCodec.areScopedJsonSemanticallyEqual(
                            mergedEntity.savedLocalStorageJson,
                            decodedCloudLs,
                            local.sourceUri
                        )
                        if (cloudNeedsUpload) {
                            uploadHtmlProgress(mergedEntity, knownExists = exactCloud != null).getOrThrow()
                            uploaded++
                        }
                        if (isBundledGk) {
                            val filteredFinalLocal = HtmlCloudCodec.filterLocalStorageJson(
                                mergedEntity.savedLocalStorageJson,
                                local.sourceUri
                            )
                            val finalLocalCount = HtmlCloudCodec.countAttemptedEntries(filteredFinalLocal)
                            var finalCloudPayload = if (cloudNeedsUpload) filteredFinalLocal else decodedCloudLs
                            var finalEncLen = cloud.localStorageJson.length
                            var finalClientTs = cloud.clientUpdatedAt
                            var finalServerTs = cloud.updatedAt?.toDate()?.time ?: 0L
                            var finalPending = hasPending
                            var finalSource = snapSource
                            var finalVerify = ""
                            var verifyErr = ""
                            if (cloudNeedsUpload) {
                                runCatching {
                                    val vSnap = withTimeout(FIRESTORE_OP_TIMEOUT_MS) {
                                        colRef.document(key).get(Source.SERVER).await()
                                    }
                                    finalPending = vSnap.metadata.hasPendingWrites()
                                    finalSource = when {
                                        finalPending -> "PENDING"
                                        vSnap.metadata.isFromCache -> "CACHE"
                                        else -> "SERVER"
                                    }
                                    val vRec = vSnap.toObjectsCompatRecord()
                                    if (vSnap.exists() && vRec != null) {
                                        finalEncLen = vRec.localStorageJson.length
                                        finalClientTs = vRec.clientUpdatedAt
                                        finalServerTs = vRec.updatedAt?.toDate()?.time ?: 0L
                                        val vDec = HtmlCloudCodec.decodeFromCloudStrict(vRec.localStorageJson).getOrThrow()
                                        finalCloudPayload = HtmlCloudCodec.filterLocalStorageJson(vDec, local.sourceUri)
                                        finalVerify = if (!finalPending && finalSource == "SERVER") "ok" else "mismatch"
                                    } else {
                                        finalVerify = "mismatch"
                                        verifyErr = "Server read-back missing doc after upload."
                                    }
                                }.onFailure { ve ->
                                    finalVerify = "unverified"
                                    verifyErr = "Server verify failed: ${ve.localizedMessage ?: "error"}"
                                }
                            }
                            val finalCloudCount = HtmlCloudCodec.countAttemptedEntries(finalCloudPayload)
                            val cloudServerTs = if (finalServerTs > 0L) finalServerTs else finalClientTs
                            sscDiag = CloudSyncDiagnostics(
                                accountLabel = acctLabel,
                                shortUid = uid.takeLast(6),
                                uidMask = uidMasked,
                                docKey = key,
                                docId = cloud.id,
                                allDocCount = cloudRecords.size,
                                matchedDocCount = matchingClouds.size,
                                allDocIds = allDocIdsSummary,
                                localAttemptedCount = finalLocalCount,
                                cloudAttemptedCount = finalCloudCount,
                                rawAttKeys = HtmlCloudCodec.countRawAttKeys(finalCloudPayload),
                                payloadChars = finalCloudPayload.length,
                                encChars = finalEncLen,
                                attHash = HtmlCloudCodec.computeAttKeysHash(finalCloudPayload),
                                source = finalSource,
                                hasPendingWrites = finalPending,
                                writeVerify = finalVerify,
                                dbTail = dbTail,
                                clientUpdatedAtMs = finalClientTs,
                                serverUpdatedAtMs = finalServerTs,
                                cloudUpdatedAtMillis = cloudServerTs,
                                decodeStatus = "ok",
                                healthStatus = when {
                                    verifyErr.isNotBlank() -> "error"
                                    finalPending || finalSource != "SERVER" -> "mismatch"
                                    else -> "synced"
                                },
                                lastError = verifyErr
                            )
                        }
                    } else if (!preferCloudOnly) {
                        uploadHtmlProgress(local, knownExists = false).getOrThrow()
                        uploaded++
                        if (isBundledGk) {
                            val localCnt = HtmlCloudCodec.countAttemptedEntries(scopedLocalLs)
                            var createPayload = scopedLocalLs
                            var createEncLen = scopedLocalLs.length
                            var createClientTs = now
                            var createServerTs = 0L
                            var createPending = false
                            var createSource = snapSource
                            var createVerify = ""
                            var createVerifyErr = ""
                            runCatching {
                                val vSnap = withTimeout(FIRESTORE_OP_TIMEOUT_MS) {
                                    colRef.document(key).get(Source.SERVER).await()
                                }
                                createPending = vSnap.metadata.hasPendingWrites()
                                createSource = when {
                                    createPending -> "PENDING"
                                    vSnap.metadata.isFromCache -> "CACHE"
                                    else -> "SERVER"
                                }
                                val vRec = vSnap.toObjectsCompatRecord()
                                if (vSnap.exists() && vRec != null) {
                                    createEncLen = vRec.localStorageJson.length
                                    createClientTs = vRec.clientUpdatedAt
                                    createServerTs = vRec.updatedAt?.toDate()?.time ?: 0L
                                    val vDec = HtmlCloudCodec.decodeFromCloudStrict(vRec.localStorageJson).getOrThrow()
                                    createPayload = HtmlCloudCodec.filterLocalStorageJson(vDec, local.sourceUri)
                                    createVerify = if (!createPending && createSource == "SERVER") "ok" else "mismatch"
                                } else {
                                    createVerify = "mismatch"
                                    createVerifyErr = "Server read-back missing doc after create."
                                }
                            }.onFailure { ve ->
                                createVerify = "unverified"
                                createVerifyErr = "Server verify failed: ${ve.localizedMessage ?: "error"}"
                            }
                            sscDiag = CloudSyncDiagnostics(
                                accountLabel = acctLabel,
                                shortUid = uid.takeLast(6),
                                uidMask = uidMasked,
                                docKey = key,
                                docId = key,
                                allDocCount = maxOf(1, cloudRecords.size),
                                matchedDocCount = 1,
                                allDocIds = allDocIdsSummary,
                                localAttemptedCount = localCnt,
                                cloudAttemptedCount = HtmlCloudCodec.countAttemptedEntries(createPayload),
                                rawAttKeys = HtmlCloudCodec.countRawAttKeys(createPayload),
                                payloadChars = createPayload.length,
                                encChars = createEncLen,
                                attHash = HtmlCloudCodec.computeAttKeysHash(createPayload),
                                source = createSource,
                                hasPendingWrites = createPending,
                                writeVerify = createVerify,
                                dbTail = dbTail,
                                clientUpdatedAtMs = createClientTs,
                                serverUpdatedAtMs = createServerTs,
                                cloudUpdatedAtMillis = if (createServerTs > 0L) createServerTs else createClientTs,
                                decodeStatus = "ok",
                                healthStatus = if (createVerifyErr.isNotBlank()) "error" else if (createSource == "SERVER" && !createPending) "synced" else "mismatch",
                                lastError = createVerifyErr
                            )
                        }
                    } else if (isBundledGk) {
                        sscDiag = CloudSyncDiagnostics(
                            accountLabel = acctLabel,
                            shortUid = uid.takeLast(6),
                            uidMask = uidMasked,
                            docKey = key,
                            docId = "",
                            allDocCount = cloudRecords.size,
                            matchedDocCount = 0,
                            allDocIds = allDocIdsSummary,
                            localAttemptedCount = HtmlCloudCodec.countAttemptedEntries(scopedLocalLs),
                            cloudAttemptedCount = 0,
                            rawAttKeys = HtmlCloudCodec.countRawAttKeys(scopedLocalLs),
                            payloadChars = 0,
                            encChars = 0,
                            attHash = HtmlCloudCodec.computeAttKeysHash(scopedLocalLs),
                            source = snapSource,
                            hasPendingWrites = hasPending,
                            dbTail = dbTail,
                            clientUpdatedAtMs = 0L,
                            serverUpdatedAtMs = 0L,
                            cloudUpdatedAtMillis = 0L,
                            decodeStatus = "ok",
                            healthStatus = if (snapSource == "SERVER" && !hasPending) "synced" else "idle",
                            lastError = ""
                        )
                    }
                }

                sscDiag?.let { onDiagnostics?.invoke(it) }
                val totalDocs = maxOf(cloudRecords.size, uploaded + restored)
                if (uploaded > 0 && (now - lastProfileUpdateMs) >= PROFILE_UPDATE_INTERVAL_MS) {
                    lastProfileUpdateMs = now
                    updateUserProfileSummary(
                        uid = uid,
                        totalItems = localEntities.size,
                        summary = "Synced ${localEntities.size} HTML workspaces ($uploaded up, $restored merged)"
                    )
                }
                Result.success(
                    CloudSyncSummary(
                        uploadedCount = uploaded,
                        restoredCount = restored,
                        totalCloudDocs = totalDocs,
                        syncedAtMillis = now
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.w("HtmlCloudSync", "Cloud syncAll timed out for $path", e)
            Result.failure(IllegalStateException("Cloud sync timed out. Check internet connection and tap Retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(extractFirestoreRootError(e))
        }
    }

    private suspend fun updateUserProfileSummary(
        uid: String,
        totalItems: Int,
        summary: String,
    ) {
        val docPath = "users/$uid"
        try {
            val user = currentUserOrNull() ?: return
            val docRef = db.collection("users").document(uid)
            val snap = withTimeout(FIRESTORE_OP_TIMEOUT_MS) {
                docRef.get().await()
            }
            val displayName = (user.displayName ?: user.email?.substringBefore('@') ?: "Student")
                .trim()
                .ifBlank { "Student" }
                .take(80)
            val email = user.email?.trim()?.takeIf { it.isNotBlank() }?.take(160)
            val safeSummary = summary.take(240)
            val safeCount = totalItems.coerceIn(0, 100_000).toLong()

            withTimeout(FIRESTORE_OP_TIMEOUT_MS) {
                if (snap.exists()) {
                    val updates = linkedMapOf<String, Any?>(
                        "displayName" to displayName,
                        "email" to email,
                        "lastSyncSummary" to safeSummary,
                        "totalBackedUpItems" to safeCount,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    docRef.update(updates).await()
                } else {
                    val payload = linkedMapOf<String, Any?>(
                        "userId" to uid,
                        "displayName" to displayName,
                        "email" to email,
                        "lastSyncSummary" to safeSummary,
                        "totalBackedUpItems" to safeCount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    docRef.set(payload).await()
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.w("HtmlCloudSync", "Profile summary update timed out for $docPath")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Do not fail HTML progress sync if profile summary update is transiently denied/offline
            handleFirestoreError(e, OperationType.WRITE, docPath)
        }
    }
}

class HtmlCloudSyncManager private constructor(
    private val appContext: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val uploadJobs = mutableMapOf<Long, Job>()
    private val dirtyEntityIds = java.util.Collections.synchronizedSet(mutableSetOf<Long>())
    private val activeTokenGen = AtomicLong(0L)
    @Volatile
    private var activeSyncToken: Long = 0L
    @Volatile
    private var activeSyncTask: Deferred<Result<CloudSyncSummary>>? = null
    @Volatile
    private var realtimeJob: Job? = null
    @Volatile
    private var realtimeUid: String? = null
    @Volatile
    private var attachedHtmlDao: HtmlDocumentDao? = null
    @Volatile
    private var authListenerRegistered: Boolean = false

    private val _syncState = MutableStateFlow<CloudSyncUiState>(CloudSyncUiState.Idle)
    val syncState: StateFlow<CloudSyncUiState> = _syncState.asStateFlow()

    private val _lastCloudSyncAt = MutableStateFlow(0L)
    val lastCloudSyncAt: StateFlow<Long> = _lastCloudSyncAt.asStateFlow()

    private val _signedInUserLabel = MutableStateFlow(
        runCatching {
            Firebase.auth.currentUser?.let { u ->
                u.email?.takeIf { it.isNotBlank() } ?: u.displayName?.takeIf { it.isNotBlank() } ?: u.uid
            }
        }.getOrNull()
    )
    val signedInUserLabel: StateFlow<String?> = _signedInUserLabel.asStateFlow()

    private val _diagnostics = MutableStateFlow(
        runCatching {
            val u = Firebase.auth.currentUser
            CloudSyncDiagnostics(
                accountLabel = u?.email?.takeIf { it.isNotBlank() }
                    ?: u?.displayName?.takeIf { it.isNotBlank() }
                    ?: "",
                shortUid = u?.uid?.takeLast(6).orEmpty(),
                healthStatus = if (u != null) "idle" else "signed_out",
            )
        }.getOrDefault(CloudSyncDiagnostics(healthStatus = "signed_out"))
    )
    val diagnostics: StateFlow<CloudSyncDiagnostics> = _diagnostics.asStateFlow()

    fun refreshLocalDiagnostics(htmlDao: HtmlDocumentDao) {
        scope.launch {
            runCatching {
                val u = Firebase.auth.currentUser
                val ssc = htmlDao.getBySourceUri("asset://ssc_master_workspace.html")
                val scoped = ssc?.let { HtmlCloudCodec.filterLocalStorageJson(it.savedLocalStorageJson, it.sourceUri) } ?: "{}"
                val localCnt = HtmlCloudCodec.countAttemptedEntries(scoped)
                val localRawKeys = HtmlCloudCodec.countRawAttKeys(scoped)
                val localHash = HtmlCloudCodec.computeAttKeysHash(scoped)
                val dbTail = runCatching {
                    com.google.firebase.FirebaseApp.getInstance().options.projectId.orEmpty() + "/" +
                        appContext.getString(R.string.firestore_database_id).takeLast(12)
                }.getOrDefault("")
                val prev = _diagnostics.value
                _diagnostics.value = prev.copy(
                    accountLabel = u?.email?.takeIf { it.isNotBlank() }
                        ?: u?.displayName?.takeIf { it.isNotBlank() }
                        ?: prev.accountLabel,
                    shortUid = u?.uid?.takeLast(6).orEmpty(),
                    uidMask = u?.uid?.let { maskUid(it) }.orEmpty(),
                    localAttemptedCount = localCnt,
                    rawAttKeys = if (prev.rawAttKeys > 0) prev.rawAttKeys else localRawKeys,
                    attHash = prev.attHash.ifBlank { localHash },
                    dbTail = prev.dbTail.ifBlank { dbTail },
                    healthStatus = if (u == null) "signed_out" else prev.healthStatus
                )
            }
        }
    }

    private val metaPrefs by lazy {
        appContext.getSharedPreferences("atelier_cloud_sync_meta", Context.MODE_PRIVATE)
    }

    private val repository by lazy { HtmlCloudSyncRepository(appContext) }

    private fun getOwnerUid(): String = metaPrefs.getString("owner_uid", "") ?: ""

    private fun setOwnerUid(uid: String) {
        metaPrefs.edit().putString("owner_uid", uid).apply()
    }

    fun clearOwnerUid() {
        metaPrefs.edit().remove("owner_uid").apply()
    }

    private fun hasInternetConnection(): Boolean = runCatching {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    fun startRealtimeSync(htmlDao: HtmlDocumentDao) {
        attachedHtmlDao = htmlDao
        if (!authListenerRegistered) {
            synchronized(this) {
                if (!authListenerRegistered) {
                    authListenerRegistered = true
                    runCatching {
                        Firebase.auth.addAuthStateListener { auth ->
                            val user = auth.currentUser
                            val uid = user?.uid.orEmpty()
                            _signedInUserLabel.value = if (uid.isNotBlank()) {
                                user?.email?.takeIf { it.isNotBlank() }
                                    ?: user?.displayName?.takeIf { it.isNotBlank() }
                                    ?: uid
                            } else {
                                null
                            }
                            if (uid.isNotBlank()) {
                                attachedHtmlDao?.let { dao -> attachRealtimeListenerForUid(uid, dao) }
                            } else {
                                detachRealtimeListener()
                                _syncState.value = CloudSyncUiState.Idle
                            }
                        }
                    }
                }
            }
        }
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
        val uid = user?.uid.orEmpty()
        _signedInUserLabel.value = if (uid.isNotBlank()) {
            user?.email?.takeIf { it.isNotBlank() }
                ?: user?.displayName?.takeIf { it.isNotBlank() }
                ?: uid
        } else {
            null
        }
        if (uid.isNotBlank()) {
            attachRealtimeListenerForUid(uid, htmlDao)
        }
    }

    private fun detachRealtimeListener() {
        realtimeUid = null
        realtimeJob?.cancel()
        realtimeJob = null
    }

    private fun attachRealtimeListenerForUid(uid: String, htmlDao: HtmlDocumentDao) {
        if (realtimeUid == uid && realtimeJob?.isActive == true) return
        realtimeJob?.cancel()
        realtimeUid = uid
        val sscSourceUri = "asset://ssc_master_workspace.html"
        val sscDocKey = HtmlCloudCodec.buildDocKey(sscSourceUri, "SSC + RRB NTPC 2026 Master Studio")
        realtimeJob = scope.launch {
            runCatching {
                repository.observeDocumentWithPendingState(uid, sscDocKey)
                    .collect { (cloudRecord, hasPendingWrites, isFromCache) ->
                        if (hasPendingWrites || cloudRecord == null) return@collect
                        if (isFromCache) {
                            if (_diagnostics.value.healthStatus != "synced") {
                                _diagnostics.value = _diagnostics.value.copy(source = "CACHE")
                            }
                            return@collect
                        }
                        val ownerUid = getOwnerUid()
                        if (ownerUid.isNotBlank() && ownerUid != uid) {
                            val mismatchMsg = "Account mismatch — open Backup to Restore Cloud or switch account."
                            _diagnostics.value = _diagnostics.value.copy(
                                shortUid = uid.takeLast(6),
                                healthStatus = "mismatch",
                                lastError = mismatchMsg
                            )
                            if (_syncState.value !is CloudSyncUiState.Syncing) {
                                _syncState.value = CloudSyncUiState.Error(mismatchMsg)
                            }
                            return@collect
                        }

                        // Wait briefly if startup entity initialization is still completing
                        var probeLocal = htmlDao.getBySourceUri(sscSourceUri)
                        var waitSteps = 0
                        while (probeLocal == null && waitSteps < 25) {
                            delay(200L)
                            probeLocal = htmlDao.getBySourceUri(sscSourceUri)
                            waitSteps++
                        }
                        if (probeLocal == null) return@collect

                        syncMutex.withLock {
                            val local = htmlDao.getBySourceUri(sscSourceUri) ?: return@withLock
                            val scopedLocal = HtmlCloudCodec.filterLocalStorageJson(local.savedLocalStorageJson, local.sourceUri)
                            val decodedStrict = HtmlCloudCodec.decodeFromCloudStrict(cloudRecord.localStorageJson)
                            val decodedCloudPlain = decodedStrict.getOrElse { err ->
                                val errMsg = "Cloud data decompress failed (${err.localizedMessage ?: "corrupt gzip"}). Sync halted to protect progress."
                                _diagnostics.value = _diagnostics.value.copy(
                                    accountLabel = _signedInUserLabel.value.orEmpty(),
                                    shortUid = uid.takeLast(6),
                                    docKey = sscDocKey,
                                    localAttemptedCount = HtmlCloudCodec.countAttemptedEntries(scopedLocal),
                                    decodeStatus = "error",
                                    healthStatus = "error",
                                    lastError = errMsg
                                )
                                if (_syncState.value !is CloudSyncUiState.Syncing) {
                                    _syncState.value = CloudSyncUiState.Error(errMsg)
                                }
                                return@withLock
                            }
                            val cloudRaw = HtmlCloudCodec.filterLocalStorageJson(
                                decodedCloudPlain,
                                local.sourceUri
                            )
                            val cloudIsNewer = cloudRecord.clientUpdatedAt > local.updatedAt
                            val mergedLs = HtmlCloudCodec.mergeLocalStorageJson(
                                localJson = scopedLocal,
                                cloudJson = cloudRaw,
                                preferCloudScalars = cloudIsNewer
                            )
                            val localChanged = !HtmlCloudCodec.areScopedJsonSemanticallyEqual(
                                mergedLs,
                                scopedLocal,
                                local.sourceUri
                            )
                            val cloudDiffers = !HtmlCloudCodec.areScopedJsonSemanticallyEqual(
                                mergedLs,
                                cloudRaw,
                                local.sourceUri
                            )
                            if (localChanged) {
                                val decodedDom = HtmlCloudCodec.decodeFromCloudStrict(cloudRecord.domStateJson).getOrElse { "" }
                                val nextUpdatedAt = maxOf(local.updatedAt, cloudRecord.clientUpdatedAt)
                                htmlDao.updateProgress(
                                    id = local.id,
                                    scrollY = if (cloudIsNewer) cloudRecord.lastScrollY.toInt().coerceAtLeast(0) else local.lastScrollY,
                                    scrollPercent = if (cloudIsNewer) cloudRecord.scrollPercent.toFloat().coerceIn(0f, 100f) else local.scrollPercent,
                                    localStorageJson = mergedLs,
                                    domStateJson = if (cloudIsNewer && decodedDom.isNotBlank()) decodedDom else local.savedDomStateJson,
                                    bookmarksJson = if (cloudIsNewer && cloudRecord.bookmarksJson.isNotBlank()) cloudRecord.bookmarksJson else local.bookmarksJson,
                                    notesText = if (cloudIsNewer) cloudRecord.notesText else local.notesText,
                                    readerTheme = if (cloudIsNewer && cloudRecord.readerTheme.isNotBlank()) cloudRecord.readerTheme else local.readerTheme,
                                    zoomPercent = if (cloudIsNewer) cloudRecord.zoomPercent.toInt().coerceIn(60, 220) else local.zoomPercent,
                                    interactionCount = maxOf(local.interactionCount, cloudRecord.interactionCount.toInt()),
                                    updatedAt = nextUpdatedAt
                                )
                            }
                            setOwnerUid(uid)
                            val ts = System.currentTimeMillis()
                            val finalLocalLs = if (localChanged) mergedLs else scopedLocal
                            val localCntAfter = HtmlCloudCodec.countAttemptedEntries(finalLocalLs)
                            val cloudCnt = HtmlCloudCodec.countAttemptedEntries(cloudRaw)
                            val serverTs = cloudRecord.updatedAt?.toDate()?.time ?: 0L
                            val cloudServerTs = maxOf(cloudRecord.clientUpdatedAt, serverTs)
                            var uploadSucceeded = false
                            // Only push back if local genuinely contributed data missing from cloud
                            if (cloudDiffers) {
                                val latestLocal = htmlDao.getById(local.id) ?: local.copy(savedLocalStorageJson = mergedLs)
                                uploadSucceeded = repository.uploadHtmlProgress(latestLocal, knownExists = true).isSuccess
                            }
                            val finalCloudPayload = if (uploadSucceeded) finalLocalLs else cloudRaw
                            val dbTail = runCatching {
                                com.google.firebase.FirebaseApp.getInstance().options.projectId.orEmpty() + "/" +
                                    appContext.getString(R.string.firestore_database_id).takeLast(12)
                            }.getOrDefault("")
                            _lastCloudSyncAt.value = ts
                            _diagnostics.value = _diagnostics.value.copy(
                                accountLabel = _signedInUserLabel.value.orEmpty(),
                                shortUid = uid.takeLast(6),
                                uidMask = maskUid(uid),
                                docKey = sscDocKey,
                                docId = cloudRecord.id.ifBlank { sscDocKey },
                                allDocCount = maxOf(1, _diagnostics.value.allDocCount),
                                matchedDocCount = maxOf(1, _diagnostics.value.matchedDocCount),
                                localAttemptedCount = localCntAfter,
                                cloudAttemptedCount = if (uploadSucceeded) localCntAfter else cloudCnt,
                                rawAttKeys = HtmlCloudCodec.countRawAttKeys(finalCloudPayload),
                                payloadChars = finalCloudPayload.length,
                                encChars = cloudRecord.localStorageJson.length,
                                attHash = HtmlCloudCodec.computeAttKeysHash(finalCloudPayload),
                                source = "SERVER",
                                hasPendingWrites = false,
                                dbTail = dbTail,
                                clientUpdatedAtMs = cloudRecord.clientUpdatedAt,
                                serverUpdatedAtMs = serverTs,
                                cloudUpdatedAtMillis = if (serverTs > 0L) serverTs else cloudRecord.clientUpdatedAt,
                                decodeStatus = "ok",
                                healthStatus = if (cloudDiffers && !uploadSucceeded) "error" else "synced",
                                lastError = if (cloudDiffers && !uploadSucceeded) "Upload failed after merge. Tap Sync Now." else ""
                            )
                            if (_syncState.value !is CloudSyncUiState.Syncing) {
                                _syncState.value = if (cloudDiffers && !uploadSucceeded) {
                                    CloudSyncUiState.Error("Upload failed after merge. Tap Sync Now.")
                                } else {
                                    CloudSyncUiState.Success(
                                        if (localChanged) "Live synced with Web" else "Up to date with Cloud",
                                        ts
                                    )
                                }
                            }
                        }
                    }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.w("HtmlCloudSync", "Realtime snapshot listener ended: ${err.message}")
                _diagnostics.value = _diagnostics.value.copy(
                    healthStatus = "error",
                    lastError = err.localizedMessage ?: "Realtime cloud listener stopped."
                )
                if (_syncState.value !is CloudSyncUiState.Syncing) {
                    _syncState.value = CloudSyncUiState.Error(
                        err.localizedMessage ?: "Realtime cloud listener stopped. Tap Sync Now."
                    )
                }
            }
        }
    }

    fun cancelPendingJobs() {
        uploadJobs.values.forEach { it.cancel() }
        uploadJobs.clear()
        dirtyEntityIds.clear()
        activeSyncTask?.cancel()
        activeSyncTask = null
        activeSyncToken = 0L
        detachRealtimeListener()
        _syncState.value = CloudSyncUiState.Idle
    }

    fun scheduleUpload(entity: HtmlDocumentEntity) {
        val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        if (currentUid.isBlank()) return
        val ownerUid = getOwnerUid()
        if (ownerUid.isNotBlank() && ownerUid != currentUid) {
            Log.w("HtmlCloudSync", "Skipped auto-upload because local data belongs to a different account")
            return
        }
        dirtyEntityIds.add(entity.id)
        uploadJobs[entity.id]?.cancel()
        val token = activeTokenGen.incrementAndGet()
        uploadJobs[entity.id] = scope.launch {
            delay(15_000L)
            executeUpload(entity, currentUid, token)
        }
    }

    fun flushPendingUploadsNow(htmlDao: HtmlDocumentDao? = null) {
        val dao = htmlDao ?: attachedHtmlDao ?: return
        val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        if (currentUid.isBlank() || !hasInternetConnection()) return
        val ids = synchronized(dirtyEntityIds) { dirtyEntityIds.toList() }
        if (ids.isEmpty()) return
        ids.forEach { id ->
            uploadJobs[id]?.cancel()
            val token = activeTokenGen.incrementAndGet()
            uploadJobs[id] = scope.launch {
                val latest = dao.getById(id) ?: return@launch
                executeUpload(latest, currentUid, token)
            }
        }
    }

    private suspend fun executeUpload(fallbackEntity: HtmlDocumentEntity, expectedUid: String, token: Long) {
        val activeUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        if (activeUid != expectedUid || !hasInternetConnection()) return

        syncMutex.withLock {
            val latestEntity = attachedHtmlDao?.getById(fallbackEntity.id) ?: fallbackEntity
            activeSyncToken = token
            _syncState.value = CloudSyncUiState.Syncing
            try {
                repository.uploadHtmlProgress(latestEntity)
                    .onSuccess {
                        dirtyEntityIds.remove(fallbackEntity.id)
                        setOwnerUid(activeUid)
                        val ts = System.currentTimeMillis()
                        _lastCloudSyncAt.value = ts
                        _syncState.value = CloudSyncUiState.Success("Auto-synced \"${latestEntity.title}\"", ts)
                    }
                    .onFailure { err ->
                        _syncState.value = CloudSyncUiState.Error(err.localizedMessage ?: "Cloud auto-sync failed.")
                    }
            } finally {
                withContext(NonCancellable) {
                    if (activeSyncToken == token && _syncState.value is CloudSyncUiState.Syncing) {
                        _syncState.value = CloudSyncUiState.Idle
                    }
                }
            }
        }
    }

    suspend fun syncAllNow(htmlDao: HtmlDocumentDao, preferCloudOnly: Boolean = false): Result<CloudSyncSummary> {
        val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull().orEmpty()
        if (currentUid.isBlank()) {
            return Result.failure(IllegalStateException("Sign in with Google to sync progress."))
        }
        val ownerUid = getOwnerUid()
        if (ownerUid.isNotBlank() && ownerUid != currentUid && !preferCloudOnly) {
            val msg = "This device has saved progress from another Google account. Tap Restore Cloud to load this account, or sign back in to the previous account."
            _syncState.value = CloudSyncUiState.Error(msg)
            return Result.failure(IllegalStateException(msg))
        }
        if (!hasInternetConnection()) {
            val msg = "Offline — progress saved locally. Connect to internet to sync."
            _syncState.value = CloudSyncUiState.Error(msg)
            return Result.failure(IllegalStateException(msg))
        }

        // Reuse an in-flight sync task if already running rather than double-syncing or hanging
        activeSyncTask?.takeIf { it.isActive }?.let { existing ->
            return existing.await()
        }

        val deferred = scope.async {
            try {
                syncMutex.withLock {
                    val token = activeTokenGen.incrementAndGet()
                    activeSyncToken = token
                    _syncState.value = CloudSyncUiState.Syncing
                    try {
                        _diagnostics.value = _diagnostics.value.copy(
                            healthStatus = "syncing",
                            lastError = ""
                        )
                        repository.syncAllHtmlProgress(
                            htmlDao = htmlDao,
                            preferCloudOnly = preferCloudOnly,
                            onDiagnostics = { diag -> _diagnostics.value = diag }
                        )
                            .onSuccess { summary ->
                                setOwnerUid(currentUid)
                                _lastCloudSyncAt.value = summary.syncedAtMillis
                                _syncState.value = CloudSyncUiState.Success(
                                    message = "Synced: ${summary.uploadedCount} uploaded • ${summary.restoredCount} restored/merged",
                                    syncedAtMillis = summary.syncedAtMillis
                                )
                            }
                            .onFailure { err ->
                                val errMsg = err.localizedMessage ?: "Cloud sync failed."
                                _diagnostics.value = _diagnostics.value.copy(
                                    healthStatus = if (_diagnostics.value.decodeStatus == "error") "error" else _diagnostics.value.healthStatus.takeIf { it == "mismatch" } ?: "error",
                                    lastError = errMsg
                                )
                                _syncState.value = CloudSyncUiState.Error(errMsg)
                            }
                    } catch (e: Throwable) {
                        if (e is CancellationException) throw e
                        val msg = e.localizedMessage ?: "Cloud sync failed."
                        _diagnostics.value = _diagnostics.value.copy(
                            healthStatus = "error",
                            lastError = msg
                        )
                        _syncState.value = CloudSyncUiState.Error(msg)
                        Result.failure(e)
                    } finally {
                        withContext(NonCancellable) {
                            if (activeSyncToken == token && _syncState.value is CloudSyncUiState.Syncing) {
                                _syncState.value = CloudSyncUiState.Error("Cloud sync interrupted. Tap Retry.")
                            }
                        }
                    }
                }
            } finally {
                activeSyncTask = null
            }
        }
        activeSyncTask = deferred
        return deferred.await()
    }

    companion object {
        @Volatile
        private var INSTANCE: HtmlCloudSyncManager? = null

        fun getInstance(context: Context): HtmlCloudSyncManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: HtmlCloudSyncManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
