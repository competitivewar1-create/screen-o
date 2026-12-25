package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.GitHubUpdateChecker
import com.example.data.ScreenInkSettingsStore
import com.example.data.UpdateCheckResult
import com.example.data.WorkspaceStorageStats
import com.example.data.local.DocumentVersionEntity
import com.example.data.ssc.SscSyncedProgressStore
import com.example.model.AppThemeMode
import com.example.model.GitHubReleaseInfo
import com.example.model.PersonalizationSettings
import com.example.ui.components.CloudSyncSettingsSection
import com.example.ui.components.ThemeModeSegmentedRow
import com.example.ui.ssc.naya.LocalNayaControls
import com.example.ui.ssc.naya.LocalNayaStyle
import com.example.ui.ssc.naya.NayaDesignStyle
import com.example.ui.ssc.naya.NayaExplainNote
import com.example.ui.ssc.naya.NayaGhostButton
import com.example.ui.ssc.naya.NayaRule
import com.example.ui.ssc.naya.NayaSectionLabel
import com.example.ui.ssc.naya.NayaTheme
import com.example.ui.ssc.naya.NayaTokens
import com.example.ui.theme.JetBrainsMonoFontFamily
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lean, completely redesigned Saffron Editorial Settings screen.
 * Keeps only what the study + PDF app actually needs:
 * Theme, Cloud Sync, Updates, Storage, and App Info.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizeScreen(
    settings: PersonalizationSettings,
    settingsStore: ScreenInkSettingsStore,
    storageStats: WorkspaceStorageStats = WorkspaceStorageStats(),
    onSelectTheme: (AppThemeMode) -> Unit,
    onRestoreVersionSnapshot: (DocumentVersionEntity) -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onUpdateAvailable: (GitHubReleaseInfo) -> Unit = {},
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val progressStore = remember(context) { SscSyncedProgressStore(context.applicationContext) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBackupBusy = true
            backupStatus = null
            val res = runCatching {
                val json = progressStore.exportProgressJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("File khul nahi paayi.")
                }
            }
            backupStatus = res.fold(
                onSuccess = { "Backup safaltapoorvak save ho gaya!" },
                onFailure = { "Backup fail: ${it.localizedMessage ?: "unknown error"}" },
            )
            isBackupBusy = false
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBackupBusy = true
            backupStatus = null
            val readRes = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Backup file padh nahi paaye.")
                }
            }
            backupStatus = readRes.fold(
                onSuccess = { raw ->
                    progressStore.importProgressJson(raw).fold(
                        onSuccess = { msg -> msg },
                        onFailure = { err -> "Restore fail: ${err.localizedMessage ?: "galat JSON"}" },
                    )
                },
                onFailure = { err -> "Restore fail: ${err.localizedMessage ?: "file error"}" },
            )
            isBackupBusy = false
        }
    }

    NayaTheme {
        Scaffold(
            containerColor = NayaTokens.Bg,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column(modifier = Modifier.background(NayaTokens.Bg)) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = NayaTokens.Bg,
                            titleContentColor = NayaTokens.Ink,
                            navigationIconContentColor = NayaTokens.Ink,
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("personalize_back_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस")
                            }
                        },
                        title = {
                            Text(
                                text = "सेटिंग",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        },
                    )
                    NayaRule()
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NayaTokens.Bg)
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    // Design Style — ALL 3 concepts bundled together (Cobalt / Emerald / Obsidian)
                    item {
                        val activeStyle = LocalNayaStyle.current
                        val themeControls = LocalNayaControls.current
                        NayaSectionLabel("डिज़ाइन स्टाइल (3 थीम)")
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            NayaDesignStyle.entries.forEach { st ->
                                val selected = st == activeStyle
                                val previewBg = if (NayaTokens.IsDark) st.darkPreviewBg else st.lightPreviewBg
                                Surface(
                                    shape = RoundedCornerShape(NayaTokens.CardRadius.coerceAtLeast(8.dp)),
                                    color = if (selected) NayaTokens.SaffronTint else NayaTokens.Surface,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) NayaTokens.Saffron else NayaTokens.Hairline,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(NayaTokens.CardRadius.coerceAtLeast(8.dp)))
                                        .clickable { themeControls.onSelectStyle(st) }
                                        .testTag("style_card_${st.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(previewBg),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(st.swatch)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = st.labelHi,
                                                color = NayaTokens.Ink,
                                                fontSize = 16.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = st.descHi,
                                                color = NayaTokens.InkMuted,
                                                fontSize = 12.5.sp,
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = NayaTokens.Saffron,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        NayaRule()
                    }

                    // Theme (Dark / Light / System)
                    item {
                        NayaSectionLabel("मोड (डार्क / लाइट)")
                        Spacer(Modifier.height(10.dp))
                        ThemeModeSegmentedRow(
                            themeMode = settings.themeMode,
                            onSelectThemeMode = onSelectTheme,
                        )
                        Spacer(Modifier.height(20.dp))
                        NayaRule()
                    }

                    // Cloud Sync (preserves existing Google Sign-In + Firebase sync flow)
                    item {
                        NayaSectionLabel("क्लाउड सिंक")
                        Spacer(Modifier.height(10.dp))
                        CloudSyncSettingsSection()
                        Spacer(Modifier.height(20.dp))
                        NayaRule()
                    }

                    // Backup & Restore (JSON export + safe non-destructive merge import)
                    item {
                        NayaSectionLabel("बैकअप और रीस्टोर")
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "apna poora GK progress (hal, bookmark, revision, mock report) JSON file mein save karein ya safe merge karke wapas laayein.",
                            color = NayaTokens.InkMuted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NayaGhostButton(
                                text = "बैकअप सेव करें",
                                enabled = !isBackupBusy,
                                accent = true,
                                onClick = {
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                    exportLauncher.launch("swadhyay_gk_backup_$stamp.json")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_backup_button"),
                            )
                            NayaGhostButton(
                                text = "बैकअप रीस्टोर",
                                enabled = !isBackupBusy,
                                onClick = {
                                    importLauncher.launch(arrayOf("application/json", "text/*"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_backup_button"),
                            )
                        }
                        if (isBackupBusy) {
                            Spacer(Modifier.height(10.dp))
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = NayaTokens.Saffron,
                            )
                        }
                        backupStatus?.let { msg ->
                            Spacer(Modifier.height(10.dp))
                            NayaExplainNote(label = "बैकअप स्थिति", body = msg)
                        }
                        Spacer(Modifier.height(20.dp))
                        NayaRule()
                    }

                    // Updates
                    item {
                        NayaSectionLabel("ऐप अपडेट")
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "अपने आप अपडेट जाँचें",
                                    color = NayaTokens.Ink,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "संस्करण v${BuildConfig.VERSION_NAME}",
                                    color = NayaTokens.InkFaint,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                )
                            }
                            Switch(
                                checked = settings.autoCheckUpdates,
                                onCheckedChange = settingsStore::setAutoCheckUpdates,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NayaTokens.SaffronInk,
                                    checkedTrackColor = NayaTokens.Saffron,
                                ),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        val repoSlug = remember(settings.githubRepoSlug) {
                            GitHubUpdateChecker.resolveRepoSlug(settings.githubRepoSlug)
                        }
                        NayaGhostButton(
                            text = if (isCheckingUpdate) "जाँच रहा है..." else "अपडेट जाँचें",
                            enabled = !isCheckingUpdate && repoSlug.isNotBlank(),
                            accent = true,
                            onClick = {
                                scope.launch {
                                    isCheckingUpdate = true
                                    updateStatus = null
                                    when (val res = GitHubUpdateChecker.checkForUpdate(repoSlug)) {
                                        is UpdateCheckResult.UpdateAvailable -> {
                                            updateStatus = "नया अपडेट उपलब्ध है: ${res.release.tagName}"
                                            onUpdateAvailable(res.release)
                                        }
                                        is UpdateCheckResult.UpToDate -> {
                                            updateStatus = "ऐप पहले से नवीनतम संस्करण पर है।"
                                        }
                                        is UpdateCheckResult.RepoNotConfigured -> {
                                            updateStatus = "अपडेट रिपॉज़िटरी सेट नहीं है।"
                                        }
                                        is UpdateCheckResult.Error -> {
                                            updateStatus = res.message
                                        }
                                    }
                                    isCheckingUpdate = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (isCheckingUpdate) {
                            Spacer(Modifier.height(10.dp))
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = NayaTokens.Saffron,
                            )
                        }
                        updateStatus?.let { msg ->
                            Spacer(Modifier.height(10.dp))
                            NayaExplainNote(label = "स्थिति", body = msg)
                        }
                        Spacer(Modifier.height(20.dp))
                        NayaRule()
                    }

                    // Storage
                    item {
                        NayaSectionLabel("स्टोरेज")
                        Spacer(Modifier.height(12.dp))
                        SettingStatRow("कुल ऐप डेटा", fmtSize(storageStats.totalBytes), highlight = true)
                        Spacer(Modifier.height(8.dp))
                        SettingStatRow("सहेजी गई PDF", fmtSize(storageStats.pdfsBytes))
                        Spacer(Modifier.height(8.dp))
                        SettingStatRow("अध्ययन डेटाबेस", fmtSize(storageStats.databaseBytes))
                        Spacer(Modifier.height(20.dp))
                        NayaRule()
                    }

                    // Info
                    item {
                        NayaSectionLabel("जानकारी")
                        Spacer(Modifier.height(10.dp))
                        SettingStatRow("ऐप", "स्वाध्याय (GK + PDF)")
                        Spacer(Modifier.height(8.dp))
                        SettingStatRow("वर्ज़न", "v${BuildConfig.VERSION_NAME} (b${BuildConfig.CI_BUILD_NUMBER})")
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "सारा अध्ययन डेटा, प्रश्न इतिहास और PDF फ़ाइलें आपके फ़ोन में सुरक्षित रूप से सहेजी जाती हैं।",
                            color = NayaTokens.InkMuted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                        Spacer(Modifier.height(28.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingStatRow(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = NayaTokens.InkMuted,
            fontSize = 15.5.sp,
        )
        Text(
            text = value,
            color = if (highlight) NayaTokens.Saffron else NayaTokens.Ink,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.sp,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

private fun fmtSize(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format("%.2f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}
