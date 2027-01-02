package com.example.ui.safar

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscProgressSnapshot
import com.example.data.ssc.SscQuestion

enum class SafarQuestionStatusFilter(val key: String, val label: String) {
    ALL("all", "All"),
    UNATTEMPTED("fresh", "Fresh"),
    WRONG("wrong", "Wrong"),
    NEW("new", "New"),
    SAVED("saved", "Saved"),
    MASTERED("mastered", "Mastered"),
}

private val NEW_CORE_REGEX = Regex("\\b(2025|2026|2027)\\b")
private val NEW_PYQ_REGEX = Regex("\\b(2026|2027)\\b")

fun isQuestionNew(
    q: SscQuestion,
    subjectName: String = "",
    chapterName: String = "",
    isPyqVault: Boolean = false,
): Boolean {
    val yr = extractQuestionYear(q, subjectName)
    if (isPyqVault) {
        if (yr == "2026" || yr == "2027") return true
        return NEW_PYQ_REGEX.containsMatchIn(q.currentLink) ||
            NEW_PYQ_REGEX.containsMatchIn(q.detail) ||
            NEW_PYQ_REGEX.containsMatchIn(chapterName)
    }
    if (yr == "2025" || yr == "2026" || yr == "2027") return true
    return NEW_CORE_REGEX.containsMatchIn(q.currentLink) ||
        NEW_CORE_REGEX.containsMatchIn(q.detail) ||
        NEW_CORE_REGEX.containsMatchIn(q.topicTag) ||
        NEW_CORE_REGEX.containsMatchIn(subjectName) ||
        NEW_CORE_REGEX.containsMatchIn(chapterName)
}

fun isQuestionAttempted(
    qid: String,
    progress: SscProgressSnapshot,
): Boolean = (progress.attempts[qid]?.attempts ?: 0) > 0

fun isQuestionWrong(
    qid: String,
    progress: SscProgressSnapshot,
): Boolean {
    val a = progress.attempts[qid]
    val m = progress.memory[qid]
    if (m != null && m.wrong > 0 && m.box < 3 && qid !in progress.known) return true
    return a != null && a.wrong > 0 && a.lastOk == 0 && !(m != null && m.box >= 3)
}

fun matchesStatusFilter(
    q: SscQuestion,
    filter: SafarQuestionStatusFilter,
    progress: SscProgressSnapshot,
    subjectName: String = "",
    chapterName: String = "",
    isPyqVault: Boolean = false,
): Boolean {
    return when (filter) {
        SafarQuestionStatusFilter.ALL -> true
        SafarQuestionStatusFilter.UNATTEMPTED -> !isQuestionAttempted(q.id, progress)
        SafarQuestionStatusFilter.WRONG -> isQuestionWrong(q.id, progress)
        SafarQuestionStatusFilter.NEW -> isQuestionNew(q, subjectName, chapterName, isPyqVault)
        SafarQuestionStatusFilter.SAVED -> q.id in progress.bookmarks
        SafarQuestionStatusFilter.MASTERED -> {
            if (isQuestionWrong(q.id, progress)) return false
            val st = progress.attempts[q.id]
            q.id in progress.known || (st != null && st.correct > 0 && st.lastOk == 1)
        }
    }
}

@Composable
fun SafarStatusFilterBar(
    selected: SafarQuestionStatusFilter,
    onSelect: (SafarQuestionStatusFilter) -> Unit,
    label: String = "Status Filter",
    tagPrefix: String = "status_filter",
) {
    val zoom = LocalSafarZoom.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            color = SafarColors.Ink,
            fontSize = (13.5f * zoom).sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SafarQuestionStatusFilter.entries.forEach { f ->
                SafarToolPill(
                    label = f.label,
                    highlight = selected == f,
                    tag = "${tagPrefix}_${f.key}",
                    onClick = { onSelect(f) },
                )
            }
        }
    }
}
