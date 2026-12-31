package com.example.data.ssc

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/**
 * Fast flat binary cache for SscQuestionBank so cold app launches load all 20 subjects /
 * 11,181 questions in ~150ms instead of scanning & JSON-parsing the 7.5 MB HTML asset every time.
 * Automatically invalidated whenever the app APK is updated (lastUpdateTime / versionCode).
 */
internal object SscBankBinaryCache {

    private const val CACHE_FILE_NAME = "safar_bank_v21.bin"
    private const val TMP_FILE_NAME = "safar_bank_v21.bin.tmp"
    private const val MAGIC = 0x53414652 // "SAFR"
    private const val FORMAT_VERSION = 21

    fun computeFingerprint(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            val vc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            "${vc}_${info.lastUpdateTime}_${SscQuestionBankRepository.ASSET_FILE_NAME}_v$FORMAT_VERSION"
        }.getOrDefault("v$FORMAT_VERSION")
    }

    fun tryRead(context: Context, expectedFingerprint: String): SscQuestionBank? {
        val file = File(context.filesDir, CACHE_FILE_NAME)
        if (!file.exists() || file.length() < 128L) return null
        return runCatching {
            DataInputStream(BufferedInputStream(file.inputStream(), 64 * 1024)).use { din ->
                if (din.readInt() != MAGIC) return null
                if (din.readInt() != FORMAT_VERSION) return null
                val fp = readSafeString(din)
                if (fp != expectedFingerprint) return null

                // Read shared string table
                val poolSize = din.readInt()
                val pool = Array(poolSize) { readSafeString(din) }

                val qCount = din.readInt()
                val allQuestions = ArrayList<SscQuestion>(qCount)
                val byId = HashMap<String, SscQuestion>(qCount + 512)
                for (i in 0 until qCount) {
                    val id = readSafeString(din)
                    val si = din.readShort().toInt()
                    val gi = din.readShort().toInt()
                    val subIdx = din.readShort().toInt()
                    val sec = pool[din.readInt()]
                    val ref = pool[din.readInt()]
                    val prompt = readSafeString(din)
                    val optCount = din.readByte().toInt()
                    val opts = ArrayList<String>(optCount)
                    for (oi in 0 until optCount) opts.add(readSafeString(din))
                    val exp = readSafeString(din)
                    val det = readSafeString(din)
                    val ext = readSafeString(din)
                    val topicTag = pool[din.readInt()]
                    val pageLabel = pool[din.readInt()]
                    val flags = din.readByte().toInt()
                    val isPyq = (flags and 1) != 0
                    val isComp = (flags and 2) != 0
                    val level = pool[din.readInt()]
                    val currentLink = readSafeString(din)
                    val topicName = pool[din.readInt()]
                    val subTopicName = pool[din.readInt()]
                    val q = SscQuestion(
                        id = id,
                        subjectIndex = si,
                        chapterIndex = gi,
                        subIndex = subIdx,
                        sectionLabel = sec,
                        refLabel = ref,
                        prompt = prompt,
                        options = opts,
                        explanation = exp,
                        detail = det,
                        extra = ext,
                        topicTag = topicTag,
                        pageLabel = pageLabel,
                        isPyq = isPyq,
                        isComp = isComp,
                        level = level,
                        currentLink = currentLink,
                        topicName = topicName,
                        subTopicName = subTopicName,
                    )
                    allQuestions.add(q)
                    if (!byId.containsKey(id)) byId[id] = q
                }

                // Read subjects & rebuild bySubject / byChapter indexes from question indices
                val subjCount = din.readInt()
                val subjects = ArrayList<SscSubject>(subjCount)
                val bySubject = ArrayList<MutableList<SscQuestion>>(subjCount)
                val byChapter = ArrayList<MutableList<MutableList<SscQuestion>>>(subjCount)

                for (s in 0 until subjCount) {
                    val idx = din.readShort().toInt()
                    val name = readSafeString(din)
                    val nameEn = readSafeString(din)
                    val title = readSafeString(din)
                    val sFlags = din.readByte().toInt()
                    val isPyq = (sFlags and 1) != 0
                    val isComp = (sFlags and 2) != 0
                    val isCombo = (sFlags and 4) != 0
                    val isPyqVault = (sFlags and 8) != 0
                    val sqCount = din.readInt()
                    val chapCount = din.readInt()

                    val chapters = ArrayList<SscChapter>(chapCount)
                    val chapLists = ArrayList<MutableList<SscQuestion>>(chapCount)
                    for (c in 0 until chapCount) {
                        val cIdx = din.readShort().toInt()
                        val cSubjIdx = din.readShort().toInt()
                        val cName = readSafeString(din)
                        val cEn = readSafeString(din)
                        val cRef = readSafeString(din)
                        val cTag = readSafeString(din)
                        val cQCount = din.readInt()
                        val cComp = din.readBoolean()
                        val topicCount = din.readInt()
                        val topics = ArrayList<SscTopicGroup>(topicCount)
                        for (t in 0 until topicCount) {
                            val tIdx = din.readInt()
                            val tName = readSafeString(din)
                            val subNameCnt = din.readInt()
                            val subNames = ArrayList<String>(subNameCnt)
                            for (sn in 0 until subNameCnt) subNames.add(readSafeString(din))
                            val qidCnt = din.readInt()
                            val qids = ArrayList<String>(qidCnt)
                            for (qi in 0 until qidCnt) qids.add(readSafeString(din))
                            val tQCount = din.readInt()
                            topics.add(SscTopicGroup(tIdx, tName, subNames, qids, tQCount))
                        }
                        chapters.add(SscChapter(cIdx, cSubjIdx, cName, cEn, cRef, cTag, cQCount, cComp, topics))
                        chapLists.add(ArrayList(cQCount))
                    }
                    subjects.add(SscSubject(idx, name, nameEn, title, isPyq, isComp, chapters, sqCount, isCombo, isPyqVault))
                    bySubject.add(ArrayList(sqCount))
                    byChapter.add(chapLists)
                }

                // Populate fast subject/chapter lists
                for (q in allQuestions) {
                    if (q.subjectIndex in bySubject.indices) {
                        bySubject[q.subjectIndex].add(q)
                        val chapList = byChapter[q.subjectIndex]
                        if (q.chapterIndex in chapList.indices) {
                            chapList[q.chapterIndex].add(q)
                        }
                    }
                }

                // Read English translation map
                val enCount = din.readInt()
                val enMap = HashMap<String, SscEnglishEntry>(enCount + 64)
                for (i in 0 until enCount) {
                    val key = readSafeString(din)
                    val p = readSafeString(din)
                    val oCnt = din.readByte().toInt()
                    val oList = List(oCnt) { readSafeString(din) }
                    val a = readSafeString(din)
                    val e = readSafeString(din)
                    val d = readSafeString(din)
                    val x = readSafeString(din)
                    val t = readSafeString(din)
                    enMap[key] = SscEnglishEntry(p, oList, a, e, d, x, t)
                }

                SscQuestionBank(
                    subjects = subjects,
                    allQuestions = allQuestions,
                    byId = byId,
                    bySubject = bySubject,
                    byChapter = byChapter,
                    englishMap = enMap,
                )
            }
        }.onFailure {
            runCatching { file.delete() }
        }.getOrNull()
    }

    fun write(context: Context, fingerprint: String, bank: SscQuestionBank) {
        val tmp = File(context.filesDir, TMP_FILE_NAME)
        val dest = File(context.filesDir, CACHE_FILE_NAME)
        runCatching {
            val poolMap = LinkedHashMap<String, Int>(1024)
            fun intern(s: String): Int = poolMap.getOrPut(s) { poolMap.size }

            // Pre-intern all pooled fields
            for (q in bank.allQuestions) {
                intern(q.sectionLabel)
                intern(q.refLabel)
                intern(q.topicTag)
                intern(q.pageLabel)
                intern(q.level)
                intern(q.topicName)
                intern(q.subTopicName)
            }

            DataOutputStream(BufferedOutputStream(tmp.outputStream(), 64 * 1024)).use { dout ->
                dout.writeInt(MAGIC)
                dout.writeInt(FORMAT_VERSION)
                writeSafeString(dout, fingerprint)

                dout.writeInt(poolMap.size)
                for (s in poolMap.keys) writeSafeString(dout, s)

                dout.writeInt(bank.allQuestions.size)
                for (q in bank.allQuestions) {
                    writeSafeString(dout, q.id)
                    dout.writeShort(q.subjectIndex)
                    dout.writeShort(q.chapterIndex)
                    dout.writeShort(q.subIndex)
                    dout.writeInt(poolMap[q.sectionLabel] ?: 0)
                    dout.writeInt(poolMap[q.refLabel] ?: 0)
                    writeSafeString(dout, q.prompt)
                    dout.writeByte(q.options.size.coerceAtMost(16))
                    for (oi in 0 until q.options.size.coerceAtMost(16)) {
                        writeSafeString(dout, q.options[oi])
                    }
                    writeSafeString(dout, q.explanation)
                    writeSafeString(dout, q.detail)
                    writeSafeString(dout, q.extra)
                    dout.writeInt(poolMap[q.topicTag] ?: 0)
                    dout.writeInt(poolMap[q.pageLabel] ?: 0)
                    var flags = 0
                    if (q.isPyq) flags = flags or 1
                    if (q.isComp) flags = flags or 2
                    dout.writeByte(flags)
                    dout.writeInt(poolMap[q.level] ?: 0)
                    writeSafeString(dout, q.currentLink)
                    dout.writeInt(poolMap[q.topicName] ?: 0)
                    dout.writeInt(poolMap[q.subTopicName] ?: 0)
                }

                dout.writeInt(bank.subjects.size)
                for (s in bank.subjects) {
                    dout.writeShort(s.index)
                    writeSafeString(dout, s.name)
                    writeSafeString(dout, s.nameEn)
                    writeSafeString(dout, s.title)
                    var sFlags = 0
                    if (s.isPyq) sFlags = sFlags or 1
                    if (s.isComp) sFlags = sFlags or 2
                    if (s.isCombo) sFlags = sFlags or 4
                    if (s.isPyqVault) sFlags = sFlags or 8
                    dout.writeByte(sFlags)
                    dout.writeInt(s.questionCount)
                    dout.writeInt(s.chapters.size)
                    for (c in s.chapters) {
                        dout.writeShort(c.index)
                        dout.writeShort(c.subjectIndex)
                        writeSafeString(dout, c.name)
                        writeSafeString(dout, c.nameEn)
                        writeSafeString(dout, c.ref)
                        writeSafeString(dout, c.tag)
                        dout.writeInt(c.questionCount)
                        dout.writeBoolean(c.isComp)
                        dout.writeInt(c.topics.size)
                        for (t in c.topics) {
                            dout.writeInt(t.index)
                            writeSafeString(dout, t.name)
                            dout.writeInt(t.subTopicNames.size)
                            for (sn in t.subTopicNames) writeSafeString(dout, sn)
                            dout.writeInt(t.questionIds.size)
                            for (qid in t.questionIds) writeSafeString(dout, qid)
                            dout.writeInt(t.questionCount)
                        }
                    }
                }

                dout.writeInt(bank.englishMap.size)
                for ((k, v) in bank.englishMap) {
                    writeSafeString(dout, k)
                    writeSafeString(dout, v.prompt)
                    dout.writeByte(v.options.size.coerceAtMost(16))
                    for (oi in 0 until v.options.size.coerceAtMost(16)) {
                        writeSafeString(dout, v.options[oi])
                    }
                    writeSafeString(dout, v.answer)
                    writeSafeString(dout, v.explanation)
                    writeSafeString(dout, v.detail)
                    writeSafeString(dout, v.extra)
                    writeSafeString(dout, v.topicTag)
                }
            }
            if (dest.exists()) dest.delete()
            tmp.renameTo(dest)
        }.onFailure {
            runCatching { tmp.delete() }
        }
    }

    private fun writeSafeString(dout: DataOutputStream, s: String) {
        if (s.isEmpty()) {
            dout.writeInt(0)
            return
        }
        val bytes = s.toByteArray(Charsets.UTF_8)
        dout.writeInt(bytes.size)
        dout.write(bytes)
    }

    private fun readSafeString(din: DataInputStream): String {
        val len = din.readInt()
        if (len <= 0) return ""
        val buf = ByteArray(len)
        din.readFully(buf)
        return String(buf, Charsets.UTF_8)
    }
}
