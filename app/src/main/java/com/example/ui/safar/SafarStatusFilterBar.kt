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
    UNATTEMPTED("unattempted", "Unattempted"),
    WRONG("wrong", "Wrong"),
    SAVED("saved", "Saved"),
    MASTERED("mastered", "Mastered"),
}

fun matchesStatusFilter(
    q: SscQuestion,
    filter: SafarQuestionStatusFilter,
    progress: SscProgressSnapshot,
): Boolean {
    return when (filter) {
        SafarQuestionStatusFilter.ALL -> true
        SafarQuestionStatusFilter.UNATTEMPTED -> q.id !in progress.attempts
        SafarQuestionStatusFilter.WRONG -> {
            val st = progress.attempts[q.id]
            st != null && st.wrong > 0 && st.lastOk == 0
        }
        SafarQuestionStatusFilter.SAVED -> q.id in progress.bookmarks
        SafarQuestionStatusFilter.MASTERED -> {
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
