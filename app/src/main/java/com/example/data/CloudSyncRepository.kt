package com.example.data

import android.content.Context
import com.example.R
import com.example.data.local.PanDrawDatabase
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")
        check(uid == expectedUserId) { "Signed-in account changed; please retry." }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<CloudUserProfile?> {
        val docRef = db.collection("users").document(userId)
        val path = docRef.path
        return docRef.snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                throw error
            }
    }

    fun observeCloudBackups(userId: String): Flow<List<CloudBackupRecord>> {
        val path = "users/$userId/cloud_backups"
        return db.collection("users")
            .document(userId)
            .collection("cloud_backups")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudBackupRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeAiStudyNotes(userId: String): Flow<List<CloudAiStudyNote>> {
        val path = "users/$userId/ai_study_notes"
        return db.collection("users")
            .document(userId)
            .collection("ai_study_notes")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudAiStudyNote::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String?,
        lastSyncSummary: String? = null,
        totalBackedUpItems: Long = 0L,
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId)
        return try {
            val uid = requireSignedInUid(userId)
            val safeName = displayName.trim().ifBlank { "ScreenInk User" }.take(80)
            val safeEmail = email?.trim()?.takeIf { it.isNotBlank() }?.take(160)
            val safeSummary = lastSyncSummary?.trim()?.takeIf { it.isNotBlank() }?.take(240)
            val safeTotal = totalBackedUpItems.coerceIn(0L, 100_000L)

            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = buildMap<String, Any> {
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    if (safeSummary != null) put("lastSyncSummary", safeSummary)
                    if (lastSyncSummary != null) put("totalBackedUpItems", safeTotal)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    if (safeSummary != null) put("lastSyncSummary", safeSummary)
                    put("totalBackedUpItems", safeTotal)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun uploadWorkspaceBackup(
        userId: String,
        title: String,
        displayName: String,
        email: String?,
        localDb: PanDrawDatabase,
    ): Result<String> {
        val collectionRef = db.collection("users").document(userId).collection("cloud_backups")
        var targetPath = "users/$userId/cloud_backups"
        return try {
            val uid = requireSignedInUid(userId)
            val safeTitle = title.trim().ifBlank { "ScreenInk Workspace Sync" }.take(120)

            val (counts, snapshotMap) = withContext(Dispatchers.IO) {
                val folders = localDb.notebookDao().observeFoldersWithCount().first().take(500)
                val notebooks = localDb.notebookDao().observeNotebooksWithCount().first().take(500)
                val drawings = localDb.savedDrawingDao().observeAll().first().take(500)
                val sessions = localDb.studySessionDao().observeAll().first().take(1000)
                val versions = localDb.documentVersionDao().getAllRecent().take(500)

                val foldersList = folders.map { f ->
                    mapOf(
                        "id" to f.id,
                        "name" to f.name,
                        "colorArgb" to f.colorArgb.toLong(),
                        "updatedAt" to f.updatedAt
                    )
                }
                val notebooksList = notebooks.map { nb ->
                    val pages = localDb.notebookDao().getPagesForNotebook(nb.id).map { p ->
                        mapOf(
                            "pageIndex" to p.pageIndex.toLong(),
                            "canvasStyleName" to p.canvasStyleName,
                            "payloadJson" to p.payloadJson,
                            "updatedAt" to p.updatedAt
                        )
                    }
                    buildMap<String, Any> {
                        put("id", nb.id)
                        if (nb.folderId != null) put("folderId", nb.folderId)
                        put("title", nb.title)
                        put("subject", nb.subject)
                        put("coverColorArgb", nb.coverColorArgb.toLong())
                        put("createdAt", nb.createdAt)
                        put("updatedAt", nb.updatedAt)
                        put("pages", pages)
                    }
                }
                val drawingsList = drawings.map { d ->
                    mapOf(
                        "title" to d.title,
                        "createdAt" to d.createdAt,
                        "updatedAt" to d.updatedAt,
                        "canvasStyleName" to d.canvasStyleName,
                        "elementCount" to d.elementCount.toLong(),
                        "payloadJson" to d.payloadJson
                    )
                }
                val sessionsList = sessions.map { s ->
                    mapOf(
                        "label" to s.label,
                        "durationMinutes" to s.durationMinutes.toLong(),
                        "completedAt" to s.completedAt,
                        "dayKey" to s.dayKey
                    )
                }
                val versionsList = versions.map { v ->
                    mapOf(
                        "docType" to v.docType,
                        "docId" to v.docId,
                        "title" to v.title,
                        "summary" to v.summary,
                        "payloadJson" to v.payloadJson,
                        "extractedText" to v.extractedText,
                        "createdAt" to v.createdAt
                    )
                }

                val countsTuple = listOf(drawings.size, notebooks.size, folders.size, sessions.size)
                val dataMap = mapOf(
                    "folders" to foldersList,
                    "notebooks" to notebooksList,
                    "drawings" to drawingsList,
                    "studySessions" to sessionsList,
                    "documentVersions" to versionsList
                )
                countsTuple to dataMap
            }

            val drawingsCount = counts[0].toLong()
            val notebooksCount = counts[1].toLong()
            val foldersCount = counts[2].toLong()
            val sessionsCount = counts[3].toLong()
            val summary = "$drawingsCount boards • $notebooksCount notebooks • $foldersCount folders • $sessionsCount sessions".take(240)

            val docRef = collectionRef.document()
            targetPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "summary" to summary,
                "drawingsCount" to drawingsCount,
                "notebooksCount" to notebooksCount,
                "foldersCount" to foldersCount,
                "sessionsCount" to sessionsCount,
                "schemaVersion" to 4L,
                "snapshotData" to snapshotMap,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            val totalItems = drawingsCount + notebooksCount + foldersCount + sessionsCount
            ensureUserProfile(
                userId = uid,
                displayName = displayName,
                email = email,
                lastSyncSummary = "Synced $summary",
                totalBackedUpItems = totalItems
            )
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun restoreCloudBackup(
        backup: CloudBackupRecord,
        localDb: PanDrawDatabase,
    ): Result<BackupImportOutcome> {
        return try {
            val rawJson = JSONObject(backup.snapshotData).toString()
            val outcome = BackupManager.importBackupJson(localDb, rawJson)
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(userId: String, backupId: String): Result<Unit> {
        val docRef = db.collection("users").document(userId).collection("cloud_backups").document(backupId)
        return try {
            requireSignedInUid(userId)
            require(backupId.isNotBlank()) { "Backup ID cannot be blank" }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveAiStudyNote(
        userId: String,
        mode: AiStudyMode,
        prompt: String,
        headline: String,
        body: String,
    ): Result<Unit> {
        val collectionRef = db.collection("users").document(userId).collection("ai_study_notes")
        var targetPath = "users/$userId/ai_study_notes"
        return try {
            val uid = requireSignedInUid(userId)
            val safePrompt = prompt.trim().ifBlank { mode.label }.take(2000)
            val safeHeadline = headline.trim().ifBlank { mode.label }.take(160)
            val safeBody = body.trim().take(16000)
            require(safeBody.isNotEmpty()) { "Study note body cannot be empty" }

            val docRef = collectionRef.document()
            targetPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "mode" to mode.name,
                "prompt" to safePrompt,
                "headline" to safeHeadline,
                "body" to safeBody,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAiStudyNote(userId: String, noteId: String): Result<Unit> {
        val docRef = db.collection("users").document(userId).collection("ai_study_notes").document(noteId)
        return try {
            requireSignedInUid(userId)
            require(noteId.isNotBlank()) { "Note ID cannot be blank" }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
}
