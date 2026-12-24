package com.example.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.model.HtmlBookmarkItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

data class HtmlImportResult(
    val title: String,
    val localPath: String,
    val sourceUri: String,
)

enum class HtmlStarterTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    STUDY_TRACKER("study_tracker", "Study Tracker & Checklist", "Interactive progress bars & localStorage checklist"),
    FLASHCARDS("flashcards", "Interactive Flashcards", "Flip cards, track mastery & auto-save score"),
    CANVAS_SCRATCHPAD("scratchpad", "HTML5 Tool Template", "Clean responsive HTML + CSS + JS starter"),
}

object HtmlUtils {

    val BUNDLED_ASSET_MAP: Map<String, String> = mapOf(
        "asset://ssc_master_workspace.html" to "ssc_master_workspace.html",
        "asset://computer_master_workspace.html" to "computer_master_workspace.html",
    )

    private val bundledAssetShaCache = ConcurrentHashMap<String, String>()

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val chars = CharArray(digest.size * 2)
        val hex = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    suspend fun isTrustedBundledAssetContent(
        context: Context?,
        sourceUri: String?,
        htmlContent: String,
    ): Boolean = withContext(Dispatchers.IO) {
        if (context == null || htmlContent.isBlank()) return@withContext false
        val assetName = BUNDLED_ASSET_MAP[sourceUri?.trim()] ?: return@withContext false
        val expectedHash = bundledAssetShaCache[assetName] ?: runCatching {
            context.assets.open(assetName).use { input ->
                sha256Hex(input.readBytes())
            }
        }.getOrNull()?.also { bundledAssetShaCache[assetName] = it } ?: return@withContext false
        val actualHash = sha256Hex(htmlContent.toByteArray(Charsets.UTF_8))
        actualHash == expectedHash
    }

    fun sanitizeHtmlFileName(title: String): String {
        val cleaned = title
            .removeSuffix(".html")
            .removeSuffix(".HTML")
            .removeSuffix(".htm")
            .removeSuffix(".HTM")
            .trim()
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_")
            .trim('_', '.')
            .take(64)
            .ifBlank { "atelier_page" }
        return "$cleaned.html"
    }

    suspend fun readHtmlTextFromUri(context: Context, uri: Uri): Pair<String, String>? =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val rawName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) cursor.getString(idx) else null
                        } else null
                    }
                val cleanTitle = rawName
                    ?.removeSuffix(".html")
                    ?.removeSuffix(".HTML")
                    ?.removeSuffix(".htm")
                    ?.removeSuffix(".HTM")
                    ?.trim()
                    ?.ifBlank { null }
                    ?: "Imported HTML"
                val content = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: return@withContext null
                if (content.isBlank()) return@withContext null
                cleanTitle to content
            } catch (_: Exception) {
                null
            }
        }

    suspend fun exportHtmlToUri(context: Context, uri: Uri, htmlContent: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                    writer.write(htmlContent)
                } ?: return@withContext false
                true
            } catch (_: Exception) {
                false
            }
        }

    suspend fun prepareHtmlShareUri(context: Context, title: String, htmlContent: String): Uri? =
        withContext(Dispatchers.IO) {
            try {
                val exportDir = File(context.cacheDir, "html_exports").apply { mkdirs() }
                exportDir.listFiles()?.forEach { old ->
                    if (System.currentTimeMillis() - old.lastModified() > 24 * 60 * 60 * 1000L) {
                        runCatching { old.delete() }
                    }
                }
                val fileName = sanitizeHtmlFileName(title)
                val outFile = File(exportDir, fileName)
                outFile.writeText(htmlContent, Charsets.UTF_8)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            } catch (_: Exception) {
                null
            }
        }

    suspend fun importHtmlToInternalStorage(context: Context, uri: Uri): HtmlImportResult? =
        withContext(Dispatchers.IO) {
            var destFile: File? = null
            try {
                val (cleanTitle, content) = readHtmlTextFromUri(context, uri) ?: return@withContext null
                val htmlDir = File(context.filesDir, "html_apps").apply { mkdirs() }
                destFile = File(htmlDir, "html_${System.currentTimeMillis()}.html")
                destFile.writeText(content, Charsets.UTF_8)

                HtmlImportResult(
                    title = cleanTitle,
                    localPath = destFile.absolutePath,
                    sourceUri = uri.toString()
                )
            } catch (_: Exception) {
                runCatching { destFile?.delete() }
                null
            }
        }

    suspend fun saveNewHtmlToInternalStorage(
        context: Context,
        title: String,
        htmlContent: String,
    ): HtmlImportResult? = withContext(Dispatchers.IO) {
        try {
            val htmlDir = File(context.filesDir, "html_apps").apply { mkdirs() }
            val destFile = File(htmlDir, "html_${System.currentTimeMillis()}.html")
            destFile.writeText(htmlContent, Charsets.UTF_8)
            HtmlImportResult(
                title = title.trim().ifBlank { "Untitled HTML App" },
                localPath = destFile.absolutePath,
                sourceUri = ""
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun readHtmlContent(filePath: String): String = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext ""
        runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
    }

    data class BundledAssetSyncResult(
        val localPath: String,
        val changed: Boolean,
    )

    suspend fun syncBundledAssetHtml(
        context: Context,
        assetName: String,
        destFileName: String,
    ): BundledAssetSyncResult? = withContext(Dispatchers.IO) {
        try {
            val assetBytes = context.assets.open(assetName).use { it.readBytes() }
            if (assetBytes.isEmpty()) return@withContext null
            val crc = java.util.zip.CRC32().apply { update(assetBytes) }.value
            val assetSignature = "${assetBytes.size}_$crc"
            val prefs = context.getSharedPreferences("atelier_bundled_assets", Context.MODE_PRIVATE)
            val sigKey = "asset_sig_$assetName"
            val lastSyncedSig = prefs.getString(sigKey, null)

            val htmlDir = File(context.filesDir, "html_apps").apply { mkdirs() }
            val destFile = File(htmlDir, destFileName)
            val needsWrite = !destFile.exists() ||
                (lastSyncedSig != null && lastSyncedSig != assetSignature) ||
                (lastSyncedSig == null && destFile.length() != assetBytes.size.toLong())

            if (needsWrite) {
                destFile.writeBytes(assetBytes)
            }
            if (lastSyncedSig != assetSignature) {
                prefs.edit().putString(sigKey, assetSignature).apply()
            }
            BundledAssetSyncResult(
                localPath = destFile.absolutePath,
                changed = needsWrite
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun writeHtmlContent(filePath: String, content: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = File(filePath)
            file.parentFile?.mkdirs()
            file.writeText(content, Charsets.UTF_8)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun encodeHtmlBookmarks(bookmarks: List<HtmlBookmarkItem>): String {
        val arr = JSONArray()
        bookmarks.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("label", b.label)
                    put("scrollY", b.scrollY)
                    put("scrollPercent", b.scrollPercent.toDouble())
                    put("createdAt", b.createdAt)
                }
            )
        }
        return arr.toString()
    }

    fun decodeHtmlBookmarks(json: String): List<HtmlBookmarkItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                HtmlBookmarkItem(
                    id = obj.optString("id", "bm_$idx"),
                    label = obj.optString("label", "Bookmark"),
                    scrollY = obj.optInt("scrollY", 0),
                    scrollPercent = obj.optDouble("scrollPercent", 0.0).toFloat(),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun buildTemplateHtml(template: HtmlStarterTemplate, title: String): String {
        val safeTitle = title.ifBlank { template.title }.replace("<", "&lt;").replace(">", "&gt;")
        return when (template) {
            HtmlStarterTemplate.STUDY_TRACKER -> """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>$safeTitle</title>
<style>
  :root { --accent:#1C4ED8; --bg:#F4F1EA; --card:#FFFDF9; --text:#14171F; --muted:#565D6D; }
  body { font-family: system-ui, -apple-system, sans-serif; background: var(--bg); color: var(--text); margin: 0; padding: 20px; line-height: 1.5; }
  .card { background: var(--card); border-radius: 14px; padding: 18px; margin-bottom: 14px; border: 1px solid #DDD8CE; }
  h1 { margin: 0 0 6px; font-size: 1.4rem; }
  .bar { height: 10px; background: #E6E1D6; border-radius: 999px; overflow: hidden; margin: 12px 0; }
  .fill { height: 100%; background: var(--accent); width: 0%; transition: width .25s; }
  .row { display: flex; align-items: center; gap: 10px; padding: 10px 0; border-bottom: 1px solid #EDE9DF; }
  .row:last-child { border-bottom: none; }
  input[type="checkbox"] { width: 20px; height: 20px; accent-color: var(--accent); }
  textarea, input[type="text"] { width: 100%; box-sizing: border-box; padding: 10px; border-radius: 10px; border: 1px solid #D3CDC1; font: inherit; background: #FFFDF9; color: #14171F; }
  button { background: var(--accent); color: #fff; border: none; border-radius: 10px; padding: 10px 14px; font-weight: 600; cursor: pointer; }
</style>
</head>
<body>
  <div class="card">
    <h1>$safeTitle</h1>
    <div id="pct" style="color:var(--muted);font-size:.9rem;">0% completed • Progress auto-saves</div>
    <div class="bar"><div class="fill" id="fill"></div></div>
    <div style="display:flex;gap:8px;">
      <input type="text" id="newTask" placeholder="Add a milestone or topic..." />
      <button onclick="addTask()">Add</button>
    </div>
  </div>
  <div class="card" id="list"></div>
  <div class="card">
    <label style="font-weight:600;display:block;margin-bottom:6px;">Scratchpad Notes</label>
    <textarea id="notes" rows="4" placeholder="Write notes here — saved automatically..."></textarea>
  </div>
<script>
  const KEY = 'atelier_tracker_tasks_v1';
  let tasks = JSON.parse(localStorage.getItem(KEY) || '[{"text":"Review key concepts","done":false},{"text":"Complete practice exercises","done":false},{"text":"Summarize main takeaways","done":false}]');
  function save(){ localStorage.setItem(KEY, JSON.stringify(tasks)); render(); }
  function addTask(){ const i=document.getElementById('newTask'); if(!i.value.trim())return; tasks.push({text:i.value.trim(),done:false}); i.value=''; save(); }
  function toggle(idx){ tasks[idx].done=!tasks[idx].done; save(); }
  function render(){
    const list=document.getElementById('list');
    list.innerHTML = tasks.map((t,i)=>'<label class="row"><input type="checkbox" '+(t.done?'checked':'')+' onchange="toggle('+i+')"/><span style="'+(t.done?'text-decoration:line-through;opacity:.6':'')+'">'+t.text+'</span></label>').join('');
    const done = tasks.filter(t=>t.done).length;
    const p = tasks.length ? Math.round((done/tasks.length)*100) : 0;
    document.getElementById('fill').style.width = p+'%';
    document.getElementById('pct').textContent = p+'% completed ('+done+'/'+tasks.length+') • Progress auto-saves';
  }
  render();
</script>
</body>
</html>
            """.trimIndent()

            HtmlStarterTemplate.FLASHCARDS -> """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>$safeTitle</title>
<style>
  body { font-family: system-ui, sans-serif; background:#F4F1EA; color:#14171F; margin:0; padding:20px; }
  .flash { background:#FFFDF9; border:1px solid #DDD8CE; border-radius:16px; padding:28px 20px; min-height:170px; display:flex; flex-direction:column; justify-content:center; align-items:center; text-align:center; cursor:pointer; }
  .controls { display:flex; gap:10px; margin-top:14px; }
  button { flex:1; padding:12px; border-radius:12px; border:none; font-weight:600; background:#1C4ED8; color:#fff; }
  button.sec { background:#E6E1D6; color:#14171F; }
</style>
</head>
<body>
  <h2 style="margin-top:0;">$safeTitle</h2>
  <p id="status" style="color:#565D6D;"></p>
  <div class="flash" onclick="flip()"><div id="cardText" style="font-size:1.2rem;font-weight:600;"></div><small style="margin-top:10px;color:#1C4ED8;">Tap card to flip</small></div>
  <div class="controls">
    <button class="sec" onclick="next(false)">Review Again</button>
    <button onclick="next(true)">Got It (+1)</button>
  </div>
<script>
  const cards=[{q:'What persists progress inside Atelier HTML Studio?',a:'Scroll position, localStorage, and form inputs auto-save locally.'},{q:'How do reading themes help?',a:'Switch between Day, Sepia, and Night modes anytime.'},{q:'Can you edit HTML directly?',a:'Yes — open Source Editor in the top toolbar.'}];
  let idx = Number(localStorage.getItem('fc_idx') || 0);
  let score = Number(localStorage.getItem('fc_score') || 0);
  let flipped = false;
  function show(){
    const c = cards[idx % cards.length];
    document.getElementById('cardText').textContent = flipped ? c.a : c.q;
    document.getElementById('status').textContent = 'Card ' + ((idx%cards.length)+1) + ' of ' + cards.length + ' • Mastered: ' + score;
  }
  function flip(){ flipped = !flipped; show(); }
  function next(ok){ if(ok) score++; idx = (idx+1)%cards.length; flipped=false; localStorage.setItem('fc_idx', idx); localStorage.setItem('fc_score', score); show(); }
  show();
</script>
</body>
</html>
            """.trimIndent()

            HtmlStarterTemplate.CANVAS_SCRATCHPAD -> """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>$safeTitle</title>
<style>
  body { font-family: system-ui, sans-serif; margin:0; padding:22px; background:#F4F1EA; color:#14171F; }
  .box { background:#FFFDF9; border-radius:16px; padding:18px; border:1px solid #DDD8CE; }
</style>
</head>
<body>
  <div class="box">
    <h1>$safeTitle</h1>
    <p>Edit this HTML document or import any <code>.html</code> file from your device. Interactive state, scroll depth, and <code>localStorage</code> are saved automatically.</p>
  </div>
</body>
</html>
            """.trimIndent()
        }
    }
}
