package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.runtime.LaunchedEffect
import com.example.cloud.CloudSyncDiagnostics
import com.example.cloud.CloudSyncUiState
import com.example.cloud.HtmlCloudSyncManager
import com.example.cloud.HtmlCloudSyncRepository
import com.example.cloud.HtmlProgressCloudRecord
import com.example.cloud.findActivity
import com.example.cloud.onGoogleSignInClicked
import com.example.cloud.signOutGoogle
import com.example.data.local.PanDrawDatabase
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

sealed class CloudRecordsUiState {
    data object Loading : CloudRecordsUiState()
    data class Success(val records: List<HtmlProgressCloudRecord>) : CloudRecordsUiState()
    data class Error(val message: String) : CloudRecordsUiState()
}

class CloudSyncViewModel(
    repository: HtmlCloudSyncRepository,
) : ViewModel() {
    val recordsState: StateFlow<CloudRecordsUiState> = channelFlow {
        var receivedFirst = false
        val timeoutJob = launch {
            delay(12_000L)
            if (!receivedFirst) {
                send(
                    CloudRecordsUiState.Error(
                        "Cloud records timed out. Check your internet connection and tap Sync Now."
                    )
                )
            }
        }
        repository.observeSyncedProgress().collect { records ->
            receivedFirst = true
            timeoutJob.cancel()
            send(CloudRecordsUiState.Success(records))
        }
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(CloudRecordsUiState.Error(root.localizedMessage ?: "Unable to read cloud progress."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CloudRecordsUiState.Loading
        )

    companion object {
        fun factory(repository: HtmlCloudSyncRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CloudSyncViewModel(repository) as T
                }
            }
    }
}

@Composable
fun CloudSyncSettingsSection() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        CredentialManager.create(context.findActivity() ?: context)
    }
    val syncManager = remember(appContext) { HtmlCloudSyncManager.getInstance(appContext) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (currentUser != null) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    contentDescription = if (currentUser != null) {
                        stringResource(R.string.cloud_sync_connected_desc)
                    } else {
                        stringResource(R.string.cloud_sync_disconnected_desc)
                    },
                    tint = if (currentUser != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = stringResource(R.string.cloud_sync_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            val signedInUid = currentUser?.uid
            if (signedInUid == null) {
                Text(
                    text = stringResource(R.string.cloud_sync_signed_out_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (authError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = stringResource(R.string.cloud_sync_error_desc),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = authError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        isSigningIn = true
                        authError = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onAuthSuccess = {
                                isSigningIn = false
                                authError = null
                                scope.launch {
                                    val dao = PanDrawDatabase.getInstance(appContext).htmlDocumentDao()
                                    syncManager.syncAllNow(dao, preferCloudOnly = false)
                                }
                            },
                            onAuthError = { msg ->
                                isSigningIn = false
                                authError = msg
                            },
                            onAuthCancelled = {
                                isSigningIn = false
                            }
                        )
                    },
                    enabled = !isSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("cloud_google_sign_in_button")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.cloud_sync_signing_in))
                    } else {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.cloud_sync_google_sign_in))
                    }
                }
            } else {
                key(signedInUid) {
                    val repo = remember(signedInUid) { HtmlCloudSyncRepository(appContext) }
                    val cloudVm: CloudSyncViewModel = viewModel(
                        key = "cloud_sync_$signedInUid",
                        factory = CloudSyncViewModel.factory(repo)
                    )
                    val recordsState by cloudVm.recordsState.collectAsStateWithLifecycle()
                    val syncState by syncManager.syncState.collectAsStateWithLifecycle()
                    val lastSyncAt by syncManager.lastCloudSyncAt.collectAsStateWithLifecycle()
                    val diagnostics by syncManager.diagnostics.collectAsStateWithLifecycle()
                    val isSyncing = syncState is CloudSyncUiState.Syncing

                    LaunchedEffect(signedInUid, lastSyncAt) {
                        val dao = PanDrawDatabase.getInstance(appContext).htmlDocumentDao()
                        syncManager.refreshLocalDiagnostics(dao)
                    }

                    val user = currentUser
                    val displayName = user?.displayName?.takeIf { it.isNotBlank() }
                        ?: user?.email?.substringBefore('@')
                        ?: stringResource(R.string.cloud_sync_default_user)
                    val email = user?.email.orEmpty()

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Text(
                                    text = displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (email.isNotBlank()) {
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    signOutGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeSignOut = {
                                            syncManager.cancelPendingJobs()
                                            syncManager.clearOwnerUid()
                                        },
                                        onSignOutComplete = { authError = null }
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("cloud_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = stringResource(R.string.cloud_sync_sign_out),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.cloud_sync_sign_out))
                            }
                        }
                    }

                    val statusContainerColor = when (syncState) {
                        is CloudSyncUiState.Error -> MaterialTheme.colorScheme.errorContainer
                        is CloudSyncUiState.Success -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    }
                    val statusContentColor = when (syncState) {
                        is CloudSyncUiState.Error -> MaterialTheme.colorScheme.onErrorContainer
                        is CloudSyncUiState.Success -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val statusText = when (val st = syncState) {
                        CloudSyncUiState.Idle -> {
                            if (lastSyncAt > 0L) {
                                stringResource(R.string.cloud_sync_last_synced, formatCloudTimestamp(lastSyncAt))
                            } else {
                                stringResource(R.string.cloud_sync_auto_enabled)
                            }
                        }
                        CloudSyncUiState.Syncing -> stringResource(R.string.cloud_sync_in_progress)
                        is CloudSyncUiState.Success -> "${st.message} • ${formatCloudTimestamp(st.syncedAtMillis)}"
                        is CloudSyncUiState.Error -> st.message
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusContainerColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = statusContentColor
                                )
                            } else {
                                Icon(
                                    imageVector = if (syncState is CloudSyncUiState.Error) {
                                        Icons.Default.ErrorOutline
                                    } else {
                                        Icons.Default.CloudSync
                                    },
                                    contentDescription = null,
                                    tint = statusContentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusContentColor
                            )
                        }
                    }

                    CloudSyncDiagnosticsCard(
                        diagnostics = diagnostics,
                        fallbackAccountLabel = email.ifBlank { displayName },
                        fallbackShortUid = signedInUid.takeLast(6),
                        lastSyncAtMillis = lastSyncAt,
                        onCopy = { report ->
                            val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Sync Diagnostics", report))
                            Toast.makeText(appContext, "Diagnostics copied!", Toast.LENGTH_SHORT).show()
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val dao = PanDrawDatabase.getInstance(appContext).htmlDocumentDao()
                                    syncManager.syncAllNow(dao, preferCloudOnly = false)
                                }
                            },
                            enabled = !isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cloud_sync_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.cloud_sync_now),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val dao = PanDrawDatabase.getInstance(appContext).htmlDocumentDao()
                                    syncManager.syncAllNow(dao, preferCloudOnly = true)
                                }
                            },
                            enabled = !isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cloud_restore_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.cloud_sync_restore),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                    when (val recState = recordsState) {
                        CloudRecordsUiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = stringResource(R.string.cloud_sync_loading_records),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is CloudRecordsUiState.Error -> {
                            Text(
                                text = recState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        is CloudRecordsUiState.Success -> {
                            Text(
                                text = stringResource(R.string.cloud_sync_saved_workspaces, recState.records.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (recState.records.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.cloud_sync_empty_records),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    recState.records.take(6).forEach { record ->
                                        CloudRecordRow(record = record)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudRecordRow(record: HtmlProgressCloudRecord) {
    val updatedMillis = record.updatedAt?.toDate()?.time ?: record.clientUpdatedAt
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = record.title.ifBlank { record.docKey },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("${record.scrollPercent.toInt()}% read")
                        if (record.interactionCount > 0L) {
                            append(" • ${record.interactionCount} saves")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (updatedMillis > 0L) {
                Text(
                    text = formatCloudTimestamp(updatedMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CloudSyncDiagnosticsCard(
    diagnostics: CloudSyncDiagnostics,
    fallbackAccountLabel: String,
    fallbackShortUid: String,
    lastSyncAtMillis: Long,
    onCopy: (String) -> Unit,
) {
    val accountLabel = diagnostics.accountLabel.ifBlank { fallbackAccountLabel }
    val shortUid = diagnostics.shortUid.ifBlank { fallbackShortUid }
    val countsMatch = diagnostics.healthStatus == "synced" &&
        diagnostics.localAttemptedCount == diagnostics.cloudAttemptedCount
    val badgeText = when {
        diagnostics.healthStatus == "error" || diagnostics.decodeStatus == "error" -> "Error"
        diagnostics.healthStatus == "mismatch" -> "Mismatch"
        diagnostics.healthStatus == "syncing" -> "Syncing"
        countsMatch -> "Healthy"
        diagnostics.healthStatus == "synced" -> "Check Counts"
        else -> "Ready"
    }
    val badgeBg = when {
        diagnostics.healthStatus == "error" || diagnostics.decodeStatus == "error" || diagnostics.healthStatus == "mismatch" ->
            MaterialTheme.colorScheme.errorContainer
        countsMatch -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when {
        diagnostics.healthStatus == "error" || diagnostics.decodeStatus == "error" || diagnostics.healthStatus == "mismatch" ->
            MaterialTheme.colorScheme.onErrorContainer
        countsMatch -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val shownUid = diagnostics.uidMask.ifBlank { "…$shortUid" }
    val report = buildString {
        appendLine("Platform: Android")
        appendLine("Account: $accountLabel · UID: $shownUid")
        if (diagnostics.dbTail.isNotBlank()) appendLine("DB: ${diagnostics.dbTail}")
        appendLine("Local p1_att: ${diagnostics.localAttemptedCount}")
        appendLine("Cloud p1_att: ${diagnostics.cloudAttemptedCount}")
        if (diagnostics.cloudUpdatedAtMillis > 0L) {
            appendLine("Cloud Updated: ${formatCloudTimestamp(diagnostics.cloudUpdatedAtMillis)}")
        }
        if (diagnostics.clientUpdatedAtMs > 0L) appendLine("clientUpdatedAt: ${diagnostics.clientUpdatedAtMs}")
        if (diagnostics.serverUpdatedAtMs > 0L) appendLine("serverUpdatedAt: ${diagnostics.serverUpdatedAtMs}")
        if (diagnostics.source.isNotBlank()) appendLine("Source: ${diagnostics.source}")
        appendLine("Pending: ${if (diagnostics.hasPendingWrites) "yes" else "no"}")
        if (diagnostics.writeVerify.isNotBlank()) appendLine("Verify: ${diagnostics.writeVerify}")
        appendLine("p1_att raw keys: ${diagnostics.rawAttKeys}")
        if (diagnostics.attHash.isNotBlank()) appendLine("p1_att hash: ${diagnostics.attHash}")
        appendLine("Enc chars: ${diagnostics.encChars}")
        appendLine("Payload chars: ${diagnostics.payloadChars}")
        appendLine("All Docs: ${diagnostics.allDocCount}")
        if (diagnostics.allDocIds.isNotBlank()) appendLine("All Doc IDs: ${diagnostics.allDocIds}")
        appendLine("Matched Docs: ${diagnostics.matchedDocCount}")
        if (diagnostics.docId.isNotBlank()) appendLine("Doc ID: ${diagnostics.docId}")
        appendLine("Doc Key: ${diagnostics.docKey}")
        appendLine("Decode: ${diagnostics.decodeStatus}")
        appendLine("Health: ${diagnostics.healthStatus}")
        if (lastSyncAtMillis > 0L) appendLine("Last Sync: ${formatCloudTimestamp(lastSyncAtMillis)}")
        if (diagnostics.lastError.isNotBlank()) appendLine("Error: ${diagnostics.lastError}")
    }.trim()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cloud_diagnostics_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cloud Sync Diagnostics",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "Account: $accountLabel · UID: $shownUid",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (diagnostics.dbTail.isNotBlank()) {
                Text(
                    text = "DB: ${diagnostics.dbTail}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Local Solved (p1_att): ${diagnostics.localAttemptedCount}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = buildString {
                    append("Cloud Solved (p1_att): ${diagnostics.cloudAttemptedCount}")
                    if (diagnostics.cloudUpdatedAtMillis > 0L) {
                        append(" · ${formatCloudTimestamp(diagnostics.cloudUpdatedAtMillis)}")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = buildString {
                    if (diagnostics.source.isNotBlank()) append("Source: ${diagnostics.source} · ")
                    append("Pending: ${if (diagnostics.hasPendingWrites) "yes" else "no"}")
                    if (diagnostics.writeVerify.isNotBlank()) append(" · Verify: ${diagnostics.writeVerify}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "cTs: ${diagnostics.clientUpdatedAtMs} · sTs: ${diagnostics.serverUpdatedAtMs}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Raw: ${diagnostics.rawAttKeys} · Hash: ${diagnostics.attHash.ifBlank { "—" }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Enc: ${diagnostics.encChars} · Payload: ${diagnostics.payloadChars} chars · Docs: ${diagnostics.matchedDocCount}/${diagnostics.allDocCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (diagnostics.allDocIds.isNotBlank()) {
                Text(
                    text = "All: ${diagnostics.allDocIds}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Doc: ${diagnostics.docId.ifBlank { diagnostics.docKey }} · Decode: ${diagnostics.decodeStatus}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (diagnostics.lastError.isNotBlank()) {
                Text(
                    text = diagnostics.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            TextButton(
                onClick = { onCopy(report) },
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp)
                    .testTag("cloud_copy_diagnostics_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy diagnostics",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Copy Diagnostics")
            }
        }
    }
}

private fun formatCloudTimestamp(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(epochMillis))
}
