package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val lastSyncSummary: String? = null,
    val totalBackedUpItems: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudBackupRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val drawingsCount: Long = 0L,
    val notebooksCount: Long = 0L,
    val foldersCount: Long = 0L,
    val sessionsCount: Long = 0L,
    val schemaVersion: Long = 4L,
    val snapshotData: Map<String, Any?> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudAiStudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = AiStudyMode.MATH_SOLVER.name,
    val prompt: String = "",
    val headline: String = "",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedMode(): AiStudyMode =
        AiStudyMode.entries.firstOrNull { it.name == mode } ?: AiStudyMode.MATH_SOLVER
}
