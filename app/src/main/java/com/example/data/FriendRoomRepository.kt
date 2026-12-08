package com.example.data

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.CanvasLayer
import com.example.model.CanvasStyle
import com.example.model.DrawingElement
import com.example.model.PenStyle
import com.example.platform.CollaborationRole
import com.example.platform.LocalOnlyCloudSyncProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

data class FriendRoomState(
    val roomCode: String = "",
    val isHost: Boolean = false,
    val isJoined: Boolean = false,
    val role: CollaborationRole = CollaborationRole.HOST,
    val peerName: String = "Friend",
    val sharedElements: List<DrawingElement> = emptyList(),
    val statusNotice: String? = null,
    val requiresFirebaseForCrossDevice: Boolean = true,
)

interface FriendRoomRepository {
    val state: StateFlow<FriendRoomState>
    fun hostRoom(isPremium: Boolean): Result<String>
    fun joinRoom(code: String): Result<Unit>
    fun addLocalElement(element: DrawingElement)
    fun replaceAllElements(elements: List<DrawingElement>)
    fun setRole(role: CollaborationRole)
    fun importRoomSnapshotJson(json: String): Boolean
    fun mergeRoomSnapshotJson(json: String): Int
    fun exportRoomSnapshotJson(): String
    fun simulateFriendStroke()
    fun clearRoom()
    fun leaveRoom()
}

/**
 * Drawing-only shared room engine (never shares the underlying screen).
 * Uses a local room engine because Firebase setup was declined; cross-device
 * real-time Firestore sync can be wired behind this interface if Firebase is enabled later.
 */
class LocalFriendRoomRepository : FriendRoomRepository {

    private val _state = MutableStateFlow(FriendRoomState())
    override val state: StateFlow<FriendRoomState> = _state.asStateFlow()

    private var remoteStrokeSeed = 10_000L

    override fun hostRoom(isPremium: Boolean): Result<String> {
        if (!isPremium) {
            return Result.failure(IllegalStateException("ScreenInk Pro is required to host a room."))
        }
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        _state.value = FriendRoomState(
            roomCode = code,
            isHost = true,
            isJoined = true,
            role = CollaborationRole.HOST,
            peerName = "Room Host",
            sharedElements = emptyList(),
            statusNotice = "Room $code ready. Drawings-only mode active (enable Firebase for cross-device cloud sync)."
        )
        return Result.success(code)
    }

    override fun joinRoom(code: String): Result<Unit> {
        val clean = code.trim().uppercase().filter { it.isLetterOrDigit() }
        if (clean.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid 4–6 character room code."))
        }
        _state.update {
            it.copy(
                roomCode = clean,
                isHost = false,
                isJoined = true,
                role = CollaborationRole.EDITOR,
                peerName = "Guest",
                statusNotice = "Joined room $clean (local preview — enable Firebase for real-time cross-device strokes)."
            )
        }
        return Result.success(Unit)
    }

    override fun addLocalElement(element: DrawingElement) {
        _state.update { cur ->
            cur.copy(sharedElements = cur.sharedElements + element)
        }
    }

    override fun replaceAllElements(elements: List<DrawingElement>) {
        _state.update { cur ->
            cur.copy(sharedElements = elements)
        }
    }

    override fun exportRoomSnapshotJson(): String {
        val cur = _state.value
        return DrawingSerializer.encode(
            canvasStyle = CanvasStyle.PAPER,
            layers = listOf(CanvasLayer(1L, "Shared")),
            activeLayerId = 1L,
            elements = cur.sharedElements,
            photoPath = null,
            photoOpacity = 1f
        )
    }

    override fun setRole(role: CollaborationRole) {
        _state.update { it.copy(role = role) }
    }

    override fun importRoomSnapshotJson(json: String): Boolean {
        val decoded = runCatching { DrawingSerializer.decode(json) }.getOrNull() ?: return false
        _state.update { cur ->
            cur.copy(
                sharedElements = decoded.elements,
                statusNotice = "Synced ${decoded.elements.size} shared strokes into room ${cur.roomCode}."
            )
        }
        return true
    }

    override fun mergeRoomSnapshotJson(json: String): Int {
        val decoded = runCatching { DrawingSerializer.decode(json) }.getOrNull() ?: return -1
        var mergedCount = 0
        _state.update { cur ->
            val merged = LocalOnlyCloudSyncProvider.mergeConflictFree(cur.sharedElements, decoded.elements)
            mergedCount = merged.size
            cur.copy(
                sharedElements = merged,
                statusNotice = "CRDT merged session (${merged.size} total elements in ${cur.roomCode})."
            )
        }
        return mergedCount
    }

    override fun simulateFriendStroke() {
        val id = remoteStrokeSeed++
        val offset = ((id - 10_000L) % 5) * 48f - 96f
        val friendStroke = DrawingElement.InkStroke(
            id = id,
            layerId = 1L,
            points = listOf(
                Offset(-140f, offset - 20f),
                Offset(-60f, offset + 28f),
                Offset(20f, offset - 18f),
                Offset(110f, offset + 12f),
            ),
            colorArgb = Color(0xFFFF5A36).toArgb(),
            strokeWidth = 7f,
            penStyle = PenStyle.NORMAL
        )
        _state.update { cur ->
            cur.copy(
                sharedElements = cur.sharedElements + friendStroke,
                statusNotice = "Received friend stroke #${id - 9_999L} (drawings only)"
            )
        }
    }

    override fun clearRoom() {
        _state.update { it.copy(sharedElements = emptyList()) }
    }

    override fun leaveRoom() {
        _state.value = FriendRoomState()
    }
}
