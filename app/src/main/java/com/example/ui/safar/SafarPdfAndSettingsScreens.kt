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
import android.Manifest
import android.os.Build
import com.example.data.GitHubUpdateChecker
import com.example.data.ScreenInkSettingsStore
import com.example.data.UpdateCheckResult
import com.example.data.WorkspaceStorageStats
import com.example.data.cgl.CglReminderScheduler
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
                val reminderPrefs = remember(context) {
                    context.applicationContext.getSharedPreferences("safar_ui_prefs", android.content.Context.MODE_PRIVATE)
                }
                var reminderEnabled by remember { mutableStateOf(reminderPrefs.getBoolean("reminder_enabled", false)) }
                var reminderHour by remember { mutableStateOf(reminderPrefs.getInt("reminder_hour", 9)) }
                var reminderMsg by remember { mutableStateOf<String?>(null) }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    if (granted) {
                        reminderEnabled = true
                        reminderPrefs.edit()
                            .putBoolean("reminder_enabled", true)
                            .putInt("reminder_hour", reminderHour)
                            .apply()
                        CglReminderScheduler.scheduleDailyReminder(context, true, reminderHour, 0)
                        reminderMsg = "Daily study reminder scheduled ✓"
                    } else {
                        reminderEnabled = false
                        reminderPrefs.edit().putBoolean("reminder_enabled", false).apply()
                        CglReminderScheduler.scheduleDailyReminder(context, false, reminderHour, 0)
                        reminderMsg = "Notification permission denied. Enable it in system settings to receive reminders."
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safar_settings_reminder_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "🔔 Daily Study Reminder",
                                    color = SafarColors.Ink,
                                    fontSize = (16f * zoom).sp,
                                    fontWeight = FontWeight.Black,
                                )
                                Text(
                                    text = "Get a daily nudge to hit your target & keep your streak alive.",
                                    color = SafarColors.Muted,
                                    fontSize = (12.5f * zoom).sp,
                                )
                            }
                            SafarToolPill(
                                label = if (reminderEnabled) "ON ✓" else "OFF",
                                highlight = reminderEnabled,
                                onClick = {
                                    val wantOn = !reminderEnabled
                                    if (wantOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !CglReminderScheduler.hasNotificationPermission(context)
                                    ) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        reminderEnabled = wantOn
                                        reminderPrefs.edit()
                                            .putBoolean("reminder_enabled", wantOn)
                                            .putInt("reminder_hour", reminderHour)
                                            .apply()
                                        CglReminderScheduler.scheduleDailyReminder(context, wantOn, reminderHour, 0)
                                        reminderMsg = if (wantOn) "Daily reminder active ✓" else "Daily reminder turned off"
                                    }
                                },
                                tag = "safar_settings_reminder_toggle",
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(7 to "7 AM", 9 to "9 AM", 18 to "6 PM", 21 to "9 PM").forEach { (h, lbl) ->
                                SafarToolPill(
                                    label = lbl,
                                    highlight = reminderHour == h,
                                    onClick = {
                                        reminderHour = h
                                        reminderPrefs.edit().putInt("reminder_hour", h).apply()
                                        if (reminderEnabled) {
                                            CglReminderScheduler.scheduleDailyReminder(context, true, h, 0)
                                            reminderMsg = "Reminder updated to $lbl ✓"
                                        }
                                    },
                                    tag = "safar_settings_reminder_hr_$h",
                                )
                            }
                        }
                        if (!reminderMsg.isNullOrBlank()) {
                            Text(
                                text = reminderMsg!!,
                                color = if (reminderEnabled) SafarColors.Mint else SafarColors.Muted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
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
                var webUrlIsError by remember { mutableStateOf(false) }
                var showInAppBrowser by remember { mutableStateOf(false) }
                var activeBrowserUrl by remember { mutableStateOf("") }
                val normalizedDraft = remember(webUrlDraft) { normalizeWebAppUrl(webUrlDraft) }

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
                            text = "🌐 Web App Link",
                            color = SafarColors.Gold,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "अपना GitHub Pages या वेब लिंक डालें — ऐप के अंदर या Chrome/डिफ़ॉल्ट ब्राउज़र में खोलें।",
                            color = SafarColors.Muted,
                            fontSize = (13.5f * zoom).sp,
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = webUrlDraft,
                            onValueChange = {
                                webUrlDraft = it
                                webUrlMsg = null
                            },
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("safar_settings_weburl_input"),
                        )
                        if (webUrlDraft.isBlank()) {
                            Text(
                                text = "उदाहरण: username.github.io/repo/ (https:// अपने-आप जुड़ जाएगा)",
                                color = SafarColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        SafarWhitePillButton(
                            text = "Save Link",
                            onClick = {
                                if (webUrlDraft.trim().isEmpty()) {
                                    uiPrefs.edit().remove("web_app_url").apply()
                                    webUrlIsError = false
                                    webUrlMsg = "लिंक हटा दिया गया।"
                                } else if (normalizedDraft != null) {
                                    webUrlDraft = normalizedDraft
                                    uiPrefs.edit().putString("web_app_url", normalizedDraft).apply()
                                    webUrlIsError = false
                                    webUrlMsg = "लिंक सेव हो गया ✓"
                                } else {
                                    webUrlIsError = true
                                    webUrlMsg = "सही वेब लिंक डालें (जैसे https://username.github.io/repo/)।"
                                }
                            },
                            tag = "safar_settings_save_weburl",
                        )
                        SafarWhitePillButton(
                            text = "Open In-App Web Viewer 🌐",
                            enabled = normalizedDraft != null,
                            onClick = {
                                val target = normalizedDraft
                                if (target != null) {
                                    webUrlDraft = target
                                    uiPrefs.edit().putString("web_app_url", target).apply()
                                    webUrlMsg = null
                                    activeBrowserUrl = target
                                    showInAppBrowser = true
                                } else {
                                    webUrlIsError = true
                                    webUrlMsg = "कृपया सही वेब लिंक डालें (जैसे https://username.github.io/repo/)।"
                                }
                            },
                            tag = "safar_settings_inapp_web_btn",
                        )
                        SafarColorPillButton(
                            text = "Open in Chrome / Browser ↗",
                            bgColor = SafarColors.Cyan,
                            enabled = normalizedDraft != null,
                            onClick = {
                                val target = normalizedDraft
                                if (target == null) {
                                    webUrlIsError = true
                                    webUrlMsg = "कृपया सही वेब लिंक डालें।"
                                    return@SafarColorPillButton
                                }
                                webUrlDraft = target
                                uiPrefs.edit().putString("web_app_url", target).apply()
                                val err = openExternalBrowserUrl(context, target)
                                if (err == null) {
                                    webUrlIsError = false
                                    webUrlMsg = "ब्राउज़र में खोला जा रहा है…"
                                } else {
                                    webUrlIsError = true
                                    webUrlMsg = err
                                }
                            },
                            tag = "safar_settings_open_weburl",
                        )
                        if (!webUrlMsg.isNullOrBlank()) {
                            Text(
                                text = webUrlMsg!!,
                                color = if (webUrlIsError) SafarColors.BadOutline else SafarColors.Mint,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (showInAppBrowser && activeBrowserUrl.isNotBlank()) {
                            SafarInAppBrowserDialog(
                                url = activeBrowserUrl,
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

internal fun normalizeWebAppUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
    val hasScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(trimmed)
    val candidate = when {
        hasScheme -> {
            val scheme = trimmed.substringBefore(':').lowercase()
            if (scheme != "http" && scheme != "https") return null
            trimmed
        }
        else -> "https://$trimmed"
    }
    val uri = runCatching { android.net.Uri.parse(candidate) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host?.trim().orEmpty()
    if (host.isEmpty()) return null
    val validHost = host.equals("localhost", ignoreCase = true) || host.contains('.')
    return if (validHost) uri.toString() else null
}

internal fun openExternalBrowserUrl(context: android.content.Context, rawUrl: String): String? {
    val normalized = normalizeWebAppUrl(rawUrl)
        ?: return "सही वेब लिंक डालें (जैसे https://username.github.io/repo/)।"
    val uri = android.net.Uri.parse(normalized)
    val browsableIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
        addCategory(android.content.Intent.CATEGORY_BROWSABLE)
        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(browsableIntent)
        return null
    } catch (_: android.content.ActivityNotFoundException) {
        val fallbackIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(fallbackIntent)
            null
        } catch (_: android.content.ActivityNotFoundException) {
            "इस डिवाइस पर कोई ब्राउज़र ऐप नहीं मिला। इन-ऐप व्यूअर का उपयोग करें।"
        } catch (e: Exception) {
            "लिंक खोलने में त्रुटि: ${e.localizedMessage ?: "Unknown error"}"
        }
    } catch (e: Exception) {
        return "लिंक खोलने में त्रुटि: ${e.localizedMessage ?: "Unknown error"}"
    }
}

@Composable
fun SafarInAppBrowserDialog(
    url: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var currentUrl by remember(url) { mutableStateOf(url) }
    var pageTitle by remember(url) { mutableStateOf("Loading…") }
    var isLoading by remember(url) { mutableStateOf(true) }
    var loadProgress by remember(url) { mutableStateOf(0) }
    var loadError by remember(url) { mutableStateOf<String?>(null) }
    var webViewInitFailed by remember(url) { mutableStateOf(false) }
    var webViewInstance by remember(url) { mutableStateOf<android.webkit.WebView?>(null) }

    androidx.compose.runtime.DisposableEffect(webViewInstance) {
        val view = webViewInstance
        onDispose {
            runCatching {
                view?.stopLoading()
                view?.webViewClient = android.webkit.WebViewClient()
                view?.webChromeClient = null
                view?.destroy()
            }
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            shape = RoundedCornerShape(20.dp),
            color = SafarColors.Card,
            border = BorderStroke(1.dp, SafarColors.Border),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SafarColors.Pill)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            if (webViewInstance?.canGoBack() == true) {
                                loadError = null
                                webViewInstance?.goBack()
                            } else {
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("safar_webviewer_back"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .background(SafarColors.Card, androidx.compose.foundation.shape.CircleShape),
                        ) {
                            Text("←", color = SafarColors.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    ) {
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
                    IconButton(
                        onClick = {
                            loadError = null
                            isLoading = true
                            val wv = webViewInstance
                            if (wv != null) {
                                if (wv.url.isNullOrBlank()) wv.loadUrl(currentUrl) else wv.reload()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("safar_webviewer_reload"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .background(SafarColors.Card, androidx.compose.foundation.shape.CircleShape),
                        ) {
                            Text("↺", color = SafarColors.Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(
                        onClick = {
                            val err = openExternalBrowserUrl(context, currentUrl)
                            if (err != null) loadError = err
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("safar_webviewer_external"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .background(SafarColors.Card, androidx.compose.foundation.shape.CircleShape),
                        ) {
                            Text("↗", color = SafarColors.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("safar_webviewer_close"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .background(SafarColors.Card, androidx.compose.foundation.shape.CircleShape),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close web viewer",
                                tint = SafarColors.Ink,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (isLoading && loadError == null) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { (loadProgress / 100f).coerceIn(0.08f, 1f) },
                        color = SafarColors.Gold,
                        trackColor = SafarColors.Pill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(SafarColors.Bg),
                ) {
                    if (!webViewInitFailed) {
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { ctx ->
                                runCatching {
                                    android.webkit.WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.loadWithOverviewMode = true
                                        settings.useWideViewPort = true
                                        settings.builtInZoomControls = true
                                        settings.displayZoomControls = false
                                        settings.javaScriptCanOpenWindowsAutomatically = false
                                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        webViewClient = object : android.webkit.WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: android.webkit.WebView?,
                                                request: android.webkit.WebResourceRequest?,
                                            ): Boolean {
                                                val reqUri = request?.url ?: return false
                                                val scheme = reqUri.scheme?.lowercase().orEmpty()
                                                if (scheme == "http" || scheme == "https") {
                                                    currentUrl = reqUri.toString()
                                                    loadError = null
                                                    return false
                                                }
                                                runCatching {
                                                    ctx.startActivity(
                                                        android.content.Intent(android.content.Intent.ACTION_VIEW, reqUri).apply {
                                                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                    )
                                                }
                                                return true
                                            }

                                            override fun onPageStarted(
                                                view: android.webkit.WebView?,
                                                startedUrl: String?,
                                                favicon: android.graphics.Bitmap?,
                                            ) {
                                                startedUrl?.let { currentUrl = it }
                                                isLoading = true
                                                loadError = null
                                            }

                                            override fun onPageFinished(
                                                view: android.webkit.WebView?,
                                                finishedUrl: String?,
                                            ) {
                                                finishedUrl?.let { currentUrl = it }
                                                isLoading = false
                                                loadProgress = 100
                                                view?.title?.takeIf { it.isNotBlank() }?.let { pageTitle = it }
                                            }

                                            override fun onReceivedError(
                                                view: android.webkit.WebView?,
                                                request: android.webkit.WebResourceRequest?,
                                                error: android.webkit.WebResourceError?,
                                            ) {
                                                if (request?.isForMainFrame == true) {
                                                    isLoading = false
                                                    val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                                        ?: "पेज लोड नहीं हो सका"
                                                    loadError = "लिंक नहीं खुला: $desc"
                                                }
                                            }

                                            @Deprecated("Fallback for API < 23")
                                            override fun onReceivedError(
                                                view: android.webkit.WebView?,
                                                errorCode: Int,
                                                description: String?,
                                                failingUrl: String?,
                                            ) {
                                                isLoading = false
                                                loadError = "लिंक नहीं खुला: ${description ?: "Error $errorCode"}"
                                            }

                                            override fun onReceivedHttpError(
                                                view: android.webkit.WebView?,
                                                request: android.webkit.WebResourceRequest?,
                                                errorResponse: android.webkit.WebResourceResponse?,
                                            ) {
                                                if (request?.isForMainFrame == true) {
                                                    val code = errorResponse?.statusCode ?: return
                                                    if (code >= 400) {
                                                        isLoading = false
                                                        loadError = "सर्वर त्रुटि (HTTP $code)। लिंक जांचें या दोबारा कोशिश करें।"
                                                    }
                                                }
                                            }

                                            override fun onReceivedSslError(
                                                view: android.webkit.WebView?,
                                                handler: android.webkit.SslErrorHandler?,
                                                error: android.net.http.SslError?,
                                            ) {
                                                handler?.cancel()
                                                isLoading = false
                                                loadError = "सुरक्षित कनेक्शन (SSL) सत्यापित नहीं हो सका।"
                                            }
                                        }
                                        webChromeClient = object : android.webkit.WebChromeClient() {
                                            override fun onReceivedTitle(view: android.webkit.WebView?, title: String?) {
                                                title?.takeIf { it.isNotBlank() }?.let { pageTitle = it }
                                            }

                                            override fun onProgressChanged(view: android.webkit.WebView?, newProgress: Int) {
                                                loadProgress = newProgress
                                                if (newProgress >= 100) isLoading = false
                                            }
                                        }
                                        loadUrl(url)
                                        webViewInstance = this
                                    }
                                }.getOrElse { err ->
                                    webViewInitFailed = true
                                    isLoading = false
                                    loadError = "इन-ऐप वेब व्यूअर उपलब्ध नहीं है: ${err.localizedMessage ?: "WebView unavailable"}"
                                    android.view.View(ctx)
                                }
                            },
                            update = { view ->
                                if (view is android.webkit.WebView && view.tag != url) {
                                    view.tag = url
                                    if (view.url.isNullOrBlank()) {
                                        view.loadUrl(url)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    if (loadError != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(SafarColors.Bg)
                                .padding(24.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SafarColors.Card,
                                border = BorderStroke(1.dp, SafarColors.BadOutline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = loadError!!,
                                        color = SafarColors.Ink,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = currentUrl,
                                        color = SafarColors.Muted,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (!webViewInitFailed) {
                                        SafarWhitePillButton(
                                            text = "Retry ↺",
                                            onClick = {
                                                loadError = null
                                                isLoading = true
                                                webViewInstance?.loadUrl(currentUrl)
                                            },
                                            tag = "safar_webviewer_retry",
                                        )
                                    }
                                    SafarColorPillButton(
                                        text = "Open in Browser ↗",
                                        bgColor = SafarColors.Cyan,
                                        onClick = {
                                            val err = openExternalBrowserUrl(context, currentUrl)
                                            if (err != null) loadError = err
                                        },
                                        tag = "safar_webviewer_error_external",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


