package com.example.ui.safar

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GitHubUpdateChecker
import com.example.data.ScreenInkSettingsStore
import com.example.data.UpdateCheckResult
import com.example.data.WorkspaceStorageStats
import com.example.data.ssc.SscSyncedProgressStore
import com.example.model.GitHubReleaseInfo
import com.example.model.PdfDocumentSummary
import com.example.model.PersonalizationSettings
import com.example.ui.components.CloudSyncSettingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SafarPdfLibraryScreen(
    documents: List<PdfDocumentSummary>,
    isImporting: Boolean,
    onImportPdf: () -> Unit,
    onOpenPdf: (Long) -> Unit,
    onDeletePdf: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var pendingDelete by remember { mutableStateOf<PdfDocumentSummary?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.HomeGradient)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(title = "PDF Reader", onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SafarWhitePillButton(
                    text = if (isImporting) "PDF लोड हो रही है…" else "+ PDF जोड़ें (Import)",
                    enabled = !isImporting,
                    onClick = onImportPdf,
                    tag = "safar_pdf_import_btn",
                )
            }

            if (isImporting) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = SafarColors.Gold)
                    }
                }
            }

            if (documents.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = SafarColors.Card,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("📄", fontSize = 42.sp)
                            Text(
                                text = "अभी कोई PDF नहीं है",
                                color = SafarColors.Ink,
                                fontSize = (20f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = "नोट्स या किताब की PDF जोड़ें — हाईलाइट, बुकमार्क और पेन नोट्स अपने-आप सेव होंगे।",
                                color = SafarColors.Muted,
                                fontSize = (14f * zoom).sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(documents, key = { _, doc -> "pdf_${doc.id}" }) { idx, doc ->
                    val cardBg = SafarColors.WorldColors[idx % SafarColors.WorldColors.size]
                    val pageTotal = doc.pageCount.coerceAtLeast(1)
                    val curPage = (doc.lastOpenedPage + 1).coerceIn(1, pageTotal)
                    val frac = (curPage.toFloat() / pageTotal.toFloat()).coerceIn(0f, 1f)
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = cardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .clickable { onOpenPdf(doc.id) }
                            .testTag("safar_pdf_item_${doc.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc.title,
                                        color = SafarColors.Ink,
                                        fontSize = (18f * zoom).sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "पेज $curPage / $pageTotal",
                                        color = SafarColors.Ink.copy(alpha = 0.88f),
                                        fontSize = (13.5f * zoom).sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDelete = doc },
                                    modifier = Modifier.testTag("safar_pdf_del_${doc.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete PDF",
                                        tint = SafarColors.Ink,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SafarColors.Ink.copy(alpha = 0.25f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(SafarColors.Ink),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = SafarColors.Card,
            titleContentColor = SafarColors.Ink,
            textContentColor = SafarColors.Muted,
            title = { Text("PDF हटाएँ?", fontWeight = FontWeight.Black) },
            text = { Text("\"${doc.title}\" को सूची से हटाना चाहते हैं?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePdf(doc.id)
                        pendingDelete = null
                    }
                ) {
                    Text("हटाएँ", color = SafarColors.BadOutline, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("रद्द करें", color = SafarColors.Ink)
                }
            },
        )
    }
}

@Composable
fun SafarSettingsScreen(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
    storageStats: WorkspaceStorageStats,
    onUpdateAvailable: (GitHubReleaseInfo) -> Unit,
    onBack: () -> Unit,
    onProgressRestored: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zoom = LocalSafarZoom.current
    val progressStore = remember(context) { SscSyncedProgressStore(context.applicationContext) }
    var backupMsg by remember { mutableStateOf<String?>(null) }
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = progressStore.exportProgressJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("File khol nahi paye")
                }
            }.onSuccess {
                backupMsg = "बैकअप फ़ाइल सेव हो गई ✓"
            }.onFailure { err ->
                backupMsg = "बैकअप विफल: ${err.localizedMessage ?: "Error"}"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
            }
            val res = progressStore.importProgressJson(raw)
            res.onSuccess { msg ->
                backupMsg = msg
                onProgressRestored()
            }.onFailure { err ->
                backupMsg = err.localizedMessage ?: "Backup restore failed"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg)
            .statusBarsPadding(),
    ) {
        SafarStickyHeader(title = "Settings & Backup", onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Cloud Sync (Google / Firebase)",
                            color = SafarColors.Gold,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        CloudSyncSettingsSection()
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Local JSON Backup",
                            color = SafarColors.Mint,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "अपनी सभी पढ़ाई (सितारे, सही/गलत, बुकमार्क, तारीख) फ़ाइल में सेव या वापस लाएँ।",
                            color = SafarColors.Muted,
                            fontSize = (13.5f * zoom).sp,
                        )
                        SafarWhitePillButton(
                            text = "Export Backup (.json)",
                            onClick = { exportLauncher.launch("mera_safar_backup.json") },
                            tag = "safar_export_backup",
                        )
                        SafarColorPillButton(
                            text = "Import & Merge Backup",
                            bgColor = SafarColors.Cyan,
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            tag = "safar_import_backup",
                        )
                        if (!backupMsg.isNullOrBlank()) {
                            Text(backupMsg!!, color = SafarColors.Gold, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                val uiPrefs = remember(context) {
                    context.applicationContext.getSharedPreferences("safar_ui_prefs", android.content.Context.MODE_PRIVATE)
                }
                val defaultPagesUrl = remember(settings.githubRepoSlug) {
                    val slug = GitHubUpdateChecker.resolveRepoSlug(settings.githubRepoSlug)
                    val parts = slug.split("/")
                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                        "https://${parts[0].lowercase()}.github.io/${parts[1]}/"
                    } else ""
                }
                var webUrlDraft by remember {
                    mutableStateOf(uiPrefs.getString("web_app_url", "").orEmpty().ifBlank { defaultPagesUrl })
                }
                var webUrlMsg by remember { mutableStateOf<String?>(null) }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "🌐 Web App Link (External Browser)",
                            color = SafarColors.Gold,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "ये लिंक सिर्फ़ बाहर Chrome या आपके डिफ़ॉल्ट ब्राउज़र में खुलेगा।",
                            color = SafarColors.Muted,
                            fontSize = (13.5f * zoom).sp,
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = webUrlDraft,
                            onValueChange = { webUrlDraft = it },
                            placeholder = { Text("https://username.github.io/repo/", color = SafarColors.Muted) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SafarColors.Pill,
                                unfocusedContainerColor = SafarColors.Pill,
                                focusedBorderColor = SafarColors.Gold,
                                unfocusedBorderColor = SafarColors.Border,
                                focusedTextColor = SafarColors.Ink,
                                unfocusedTextColor = SafarColors.Ink,
                                cursorColor = SafarColors.Gold,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SafarWhitePillButton(
                            text = "Save Link",
                            onClick = {
                                val cleaned = webUrlDraft.trim()
                                if (cleaned.isEmpty()) {
                                    uiPrefs.edit().remove("web_app_url").apply()
                                    webUrlMsg = "लिंक हटा दिया गया।"
                                } else if (cleaned.startsWith("https://") || cleaned.startsWith("http://")) {
                                    uiPrefs.edit().putString("web_app_url", cleaned).apply()
                                    webUrlMsg = "लिंक सेव हो गया ✓"
                                } else {
                                    webUrlMsg = "कृपया https:// से शुरू होने वाला सही लिंक डालें।"
                                }
                            },
                            tag = "safar_settings_save_weburl",
                        )
                        var showInAppBrowser by remember { mutableStateOf(false) }
                        SafarWhitePillButton(
                            text = "Open In-App Web Viewer 🌐",
                            onClick = {
                                val target = webUrlDraft.trim()
                                if (target.startsWith("http://") || target.startsWith("https://")) {
                                    uiPrefs.edit().putString("web_app_url", target).apply()
                                    showInAppBrowser = true
                                } else {
                                    webUrlMsg = "कृपया https:// से शुरू होने वाला सही लिंक डालें।"
                                }
                            },
                            tag = "safar_settings_inapp_web_btn",
                        )
                        SafarColorPillButton(
                            text = "Open in Chrome / Browser ↗",
                            bgColor = SafarColors.Cyan,
                            enabled = webUrlDraft.trim().startsWith("http://") || webUrlDraft.trim().startsWith("https://"),
                            onClick = {
                                val target = webUrlDraft.trim()
                                uiPrefs.edit().putString("web_app_url", target).apply()
                                runCatching {
                                    val intent = android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(target),
                                    ).apply {
                                        addCategory(android.content.Intent.CATEGORY_BROWSABLE)
                                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                }.onFailure {
                                    webUrlMsg = "कोई ब्राउज़र ऐप नहीं मिला।"
                                }
                            },
                            tag = "safar_settings_open_weburl",
                        )
                        if (!webUrlMsg.isNullOrBlank()) {
                            Text(webUrlMsg!!, color = SafarColors.Mint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        if (showInAppBrowser) {
                            SafarInAppBrowserDialog(
                                url = webUrlDraft.trim(),
                                onDismiss = { showInAppBrowser = false },
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "App Updates",
                            color = SafarColors.Ink,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        SafarColorPillButton(
                            text = if (checkingUpdate) "जाँच रहा है…" else "Check GitHub Update",
                            bgColor = SafarColors.Purple,
                            enabled = !checkingUpdate,
                            onClick = {
                                val slug = GitHubUpdateChecker.resolveRepoSlug(settings.githubRepoSlug)
                                if (slug.isBlank()) {
                                    updateMsg = "Repo set नहीं है।"
                                    return@SafarColorPillButton
                                }
                                checkingUpdate = true
                                scope.launch {
                                    val res = GitHubUpdateChecker.checkForUpdate(slug)
                                    settingsStore.setLastUpdateCheckAt(System.currentTimeMillis())
                                    checkingUpdate = false
                                    when (res) {
                                        is UpdateCheckResult.UpdateAvailable -> {
                                            updateMsg = "नया वर्ज़न ${res.release.tagName} उपलब्ध!"
                                            onUpdateAvailable(res.release)
                                        }
                                        is UpdateCheckResult.UpToDate -> updateMsg = "आपका ऐप लेटेस्ट वर्ज़न पर है ✓"
                                        is UpdateCheckResult.RepoNotConfigured -> updateMsg = "Repo set नहीं है।"
                                        is UpdateCheckResult.Error -> updateMsg = res.message
                                    }
                                }
                            },
                            tag = "safar_check_update",
                        )
                        if (!updateMsg.isNullOrBlank()) {
                            Text(updateMsg!!, color = SafarColors.Muted, fontSize = 13.sp)
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Storage Info", color = SafarColors.Ink, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        val totalMb = "%.1f MB".format(storageStats.totalBytes / (1024f * 1024f))
                        val pdfMb = "%.1f MB".format(storageStats.pdfsBytes / (1024f * 1024f))
                        Text(
                            text = "PDFs: $pdfMb • Total data: $totalMb",
                            color = SafarColors.Muted,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = "मेरा सफ़र · GK + PDF Edition",
                            color = SafarColors.Gold,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SafarInAppBrowserDialog(
    url: String,
    onDismiss: () -> Unit,
) {
    var currentUrl by remember { mutableStateOf(url) }
    var pageTitle by remember { mutableStateOf("Loading...") }
    var webViewInstance by remember { mutableStateOf<android.webkit.WebView?>(null) }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            color = SafarColors.Card,
            border = BorderStroke(1.dp, SafarColors.Border),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SafarColors.Pill)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = SafarColors.Card,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clickable {
                                if (webViewInstance?.canGoBack() == true) {
                                    webViewInstance?.goBack()
                                } else {
                                    onDismiss()
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text("←", color = SafarColors.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pageTitle,
                            color = SafarColors.Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = currentUrl,
                            color = SafarColors.Muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = SafarColors.Card,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clickable { webViewInstance?.reload() },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text("↺", color = SafarColors.Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = SafarColors.Card,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clickable(onClick = onDismiss),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = SafarColors.Ink,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(androidx.compose.ui.graphics.Color.White),
                ) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { ctx ->
                            android.webkit.WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                webViewClient = object : android.webkit.WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: android.webkit.WebView?,
                                        request: android.webkit.WebResourceRequest?,
                                    ): Boolean {
                                        request?.url?.toString()?.let { currentUrl = it }
                                        return false
                                    }
                                }
                                webChromeClient = object : android.webkit.WebChromeClient() {
                                    override fun onReceivedTitle(view: android.webkit.WebView?, title: String?) {
                                        title?.takeIf { it.isNotBlank() }?.let { pageTitle = it }
                                    }
                                }
                                loadUrl(url)
                                webViewInstance = this
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

