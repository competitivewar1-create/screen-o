package com.example.data.ssc

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/**
 * Loads the merged 20-subject, 11,181-question SSC + CA + Computer Awareness bank
 * directly from assets/ssc_master_workspace.html plus optional Subject-wise RRB PYQ Vault
 * from assets/rrb_pyq_bank.json.gz so base qids and progress stay 100% preserved.
 */
object SscQuestionBankRepository {

    const val ASSET_FILE_NAME = "ssc_master_workspace.html"
    const val PYQ_ASSET_FILE_NAME = "rrb_pyq_bank.json.gz"
    const val BUNDLED_SOURCE_URI = "asset://ssc_master_workspace.html"

    private val loadMutex = Mutex()

    @Volatile
    private var cachedBank: SscQuestionBank? = null

    fun computeQid(prompt: String, correctOpt: String): String {
        val s = "$prompt|$correctOpt"
        var h = 5381
        for (i in s.indices) {
            h = (h shl 5) + h + s[i].code
        }
        return "q" + h.toUInt().toString(36)
    }

    fun getCached(): SscQuestionBank? = cachedBank

    suspend fun loadBank(context: Context): Result<SscQuestionBank> {
        cachedBank?.let { return Result.success(it) }
        return loadMutex.withLock {
            cachedBank?.let { return@withLock Result.success(it) }
            withContext(Dispatchers.IO) {
                runCatching {
                    val appCtx = context.applicationContext
                    val fp = SscBankBinaryCache.computeFingerprint(appCtx)

                    // Fast path: load pre-parsed flat binary cache (~150ms instead of 5-8s)
                    SscBankBinaryCache.tryRead(appCtx, fp)?.let { fastBank ->
                        cachedBank = fastBank
                        return@runCatching fastBank
                    }

                    var subjJson: String? = null
                    var enJson: String? = null

                    appCtx.assets.open(ASSET_FILE_NAME).use { input ->
                        BufferedReader(InputStreamReader(input, Charsets.UTF_8), 128 * 1024).use { reader ->
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (subjJson == null && line.startsWith("const SUBJ=")) {
                                    subjJson = extractBracketJson(line, "const SUBJ=".length)
                                } else if (enJson == null && line.startsWith("const EN=")) {
                                    enJson = extractObjectJson(line, "const EN=".length)
                                }
                                if (subjJson != null && enJson != null) break
                            }
                        }
                    }

                    val pyqJson = runCatching {
                        appCtx.assets.open(PYQ_ASSET_FILE_NAME).use { raw ->
                            GZIPInputStream(raw).bufferedReader(Charsets.UTF_8).use { it.readText() }
                        }
                    }.getOrNull()

                    val rawSubj = subjJson ?: error("SUBJ data block not found in $ASSET_FILE_NAME")
                    val bank = parseBank(rawSubj, enJson ?: "{}", pyqJson)
                    cachedBank = bank

                    // Persist binary cache in background so first launch returns immediately
                    Thread {
                        SscBankBinaryCache.write(appCtx, fp, bank)
                    }.apply { isDaemon = true; name = "safar-bank-cache-writer" }.start()

                    bank
                }
            }
        }
    }

    private fun extractBracketJson(line: String, startIdx: Int): String {
        val markerIdx = line.indexOf("];const IMG=", startIdx).takeIf { it > startIdx }
            ?: line.indexOf("];const ", startIdx).takeIf { it > startIdx }
            ?: line.lastIndexOf("];").takeIf { it > startIdx }
            ?: -1
        return if (markerIdx > startIdx) line.substring(startIdx, markerIdx + 1) else line.substring(startIdx).trimEnd(';', ' ')
    }

    private fun extractObjectJson(line: String, startIdx: Int): String {
        val markerIdx = line.indexOf("};const $=", startIdx).takeIf { it > startIdx }
            ?: line.indexOf("};const ", startIdx).takeIf { it > startIdx }
            ?: line.lastIndexOf("};").takeIf { it > startIdx }
            ?: -1
        return if (markerIdx > startIdx) line.substring(startIdx, markerIdx + 1) else "{}"
    }

    private fun parseBank(subjJson: String, enJson: String, pyqJson: String? = null): SscQuestionBank {
        val baseArr = JSONArray(subjJson)
        val subjectEntries = ArrayList<JSONObject>(baseArr.length() + 20)
        for (i in 0 until baseArr.length()) {
            baseArr.optJSONObject(i)?.let { subjectEntries.add(it) }
        }
        if (!pyqJson.isNullOrBlank()) {
            runCatching {
                val pyqArr = JSONArray(pyqJson)
                for (i in 0 until pyqArr.length()) {
                    pyqArr.optJSONObject(i)?.let { subjectEntries.add(it) }
                }
            }
        }

        val subjects = ArrayList<SscSubject>(subjectEntries.size)
        val allQuestions = ArrayList<SscQuestion>(18_000)
        val byId = HashMap<String, SscQuestion>(18_500)
        val bySubject = ArrayList<MutableList<SscQuestion>>(subjectEntries.size)
        val byChapter = ArrayList<MutableList<MutableList<SscQuestion>>>(subjectEntries.size)

        for (si in subjectEntries.indices) {
            val sObj = subjectEntries[si]
            val sName = sObj.optString("n", "Subject $si")
            val sEn = sObj.optString("en", "")
            val sTitle = sObj.optString("title", sName)
            val isComp = sObj.optBoolean("isComp", false)
            val isCombo = sObj.optBoolean("combo", false)
            val isPyqVault = sObj.optBoolean("isPyqVault", false)
            val isPyq = sObj.optBoolean("isPyq", si >= 7) || isComp || isCombo || isPyqVault

            val sList = ArrayList<SscQuestion>()
            val gArr = sObj.optJSONArray("G") ?: JSONArray()
            val chapters = ArrayList<SscChapter>(gArr.length())
            val chapLists = ArrayList<MutableList<SscQuestion>>(gArr.length())

            for (gi in 0 until gArr.length()) {
                val gObj = gArr.optJSONObject(gi) ?: continue
                val gName = gObj.optString("n", "Chapter ${gi + 1}")
                val gEn = gObj.optString("en", "")
                val gRef = ""
                val gTag = gObj.optString("tag", gName)
                val gList = ArrayList<SscQuestion>()
                val topicGroups = ArrayList<SscTopicGroup>()
                val kArr = gObj.optJSONArray("k") ?: JSONArray()

                fun addQuestion(
                    qObj: JSONObject,
                    subName: String,
                    kName: String,
                    subIdx: Int,
                    topicBucket: MutableList<String>,
                ) {
                    val optsArr = qObj.optJSONArray("o") ?: return
                    val opts = ArrayList<String>(optsArr.length())
                    for (oi in 0 until optsArr.length()) {
                        opts.add(optsArr.optString(oi, ""))
                    }
                    if (opts.size < 2) return
                    val prompt = qObj.optString("p", "").trim()
                    if (prompt.isEmpty()) return
                    val qid = computeQid(prompt, opts[0])
                    val sec = buildString {
                        append(gTag.ifBlank { gName })
                        if (kName.isNotBlank()) {
                            append(" › ").append(kName)
                        }
                        if (subName.isNotBlank() && subName != kName) {
                            append(" › ").append(subName)
                        }
                    }
                    val rawLvl = qObj.optString("lvl", "mod")
                    val safeLvl = if (rawLvl == "easy" || rawLvl == "hard") rawLvl else "mod"
                    val q = SscQuestion(
                        id = qid,
                        subjectIndex = si,
                        chapterIndex = gi,
                        subIndex = subIdx,
                        sectionLabel = sec,
                        refLabel = "",
                        prompt = prompt,
                        options = opts,
                        explanation = qObj.optString("e", ""),
                        detail = qObj.optString("d", ""),
                        extra = qObj.optString("x", ""),
                        topicTag = qObj.optString("t", ""),
                        pageLabel = "",
                        isPyq = isPyq,
                        isComp = isComp,
                        level = safeLvl,
                        currentLink = qObj.optString("cu", ""),
                        topicName = kName.trim(),
                        subTopicName = subName.trim(),
                    )
                    allQuestions.add(q)
                    sList.add(q)
                    gList.add(q)
                    topicBucket.add(qid)
                    if (!byId.containsKey(qid)) {
                        byId[qid] = q
                    }
                }

                for (ki in 0 until kArr.length()) {
                    val kObj = kArr.optJSONObject(ki) ?: continue
                    val kName = kObj.optString("n", "").trim().ifBlank { "Topic ${ki + 1}" }
                    val topicQIds = ArrayList<String>()
                    val subTopicNames = LinkedHashSet<String>()
                    val subArr = kObj.optJSONArray("s")
                    if (subArr != null && subArr.length() > 0) {
                        for (xsi in 0 until subArr.length()) {
                            val xObj = subArr.optJSONObject(xsi) ?: continue
                            val subName = xObj.optString("n", kName).trim()
                            val qArr = xObj.optJSONArray("q") ?: continue
                            if (subName.isNotBlank() && subName != kName && qArr.length() > 0) {
                                subTopicNames.add(subName)
                            }
                            for (qi in 0 until qArr.length()) {
                                val qObj = qArr.optJSONObject(qi) ?: continue
                                addQuestion(qObj, subName, kName, xsi, topicQIds)
                            }
                        }
                    } else {
                        val qArr = kObj.optJSONArray("q") ?: continue
                        for (qi in 0 until qArr.length()) {
                            val qObj = qArr.optJSONObject(qi) ?: continue
                            addQuestion(qObj, kName, kName, -1, topicQIds)
                        }
                    }
                    if (topicQIds.isNotEmpty()) {
                        topicGroups.add(
                            SscTopicGroup(
                                index = topicGroups.size,
                                name = kName,
                                subTopicNames = subTopicNames.toList(),
                                questionIds = topicQIds,
                                questionCount = topicQIds.size,
                            )
                        )
                    }
                }

                chapters.add(
                    SscChapter(
                        index = gi,
                        subjectIndex = si,
                        name = gName,
                        nameEn = gEn,
                        ref = gRef,
                        tag = gTag,
                        questionCount = gList.size,
                        isComp = isComp,
                        topics = topicGroups,
                    )
                )
                chapLists.add(gList)
            }

            subjects.add(
                SscSubject(
                    index = si,
                    name = sName,
                    nameEn = sEn,
                    title = sTitle,
                    isPyq = isPyq,
                    isComp = isComp,
                    chapters = chapters,
                    questionCount = sList.size,
                    isCombo = isCombo,
                    isPyqVault = isPyqVault,
                )
            )
            bySubject.add(sList)
            byChapter.add(chapLists)
        }

        val englishMap = parseEnglishMap(enJson)
        return SscQuestionBank(
            subjects = subjects,
            allQuestions = allQuestions,
            byId = byId,
            bySubject = bySubject,
            byChapter = byChapter,
            englishMap = englishMap,
        )
    }

    private fun parseEnglishMap(enJson: String): Map<String, SscEnglishEntry> {
        if (enJson.length < 4) return emptyMap()
        return runCatching {
            val obj = JSONObject(enJson)
            val map = HashMap<String, SscEnglishEntry>(obj.length() + 64)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val item = obj.optJSONObject(id) ?: continue
                val optsArr = item.optJSONArray("o")
                val opts = if (optsArr != null) {
                    List(optsArr.length()) { idx -> optsArr.optString(idx, "") }
                } else {
                    emptyList()
                }
                map[id] = SscEnglishEntry(
                    prompt = item.optString("p", ""),
                    options = opts,
                    answer = item.optString("a", ""),
                    explanation = item.optString("e", ""),
                    detail = item.optString("d", ""),
                    extra = item.optString("x", ""),
                    topicTag = item.optString("t", ""),
                )
            }
            map
        }.getOrDefault(emptyMap())
    }
}
