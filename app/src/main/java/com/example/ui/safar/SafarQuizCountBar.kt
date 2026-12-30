package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Reusable quiz length selector allowing presets (10/25/50/100/All) plus any custom number.
 * Uses `0` to represent "All" available questions.
 */
@Composable
fun SafarQuizCountBar(
    selectedCount: Int,
    onSelectCount: (Int) -> Unit,
    presets: List<Int> = listOf(10, 25, 50, 100),
    allowAll: Boolean = true,
    label: String = "Quiz Questions",
    tagPrefix: String = "quiz_cnt",
) {
    val zoom = LocalSafarZoom.current
    val isCustomActive = selectedCount > 0 && selectedCount !in presets
    var showCustomInput by remember { mutableStateOf(false) }
    var customText by remember(selectedCount) {
        mutableStateOf(if (selectedCount > 0) selectedCount.toString() else "")
    }

    fun applyCustom() {
        val parsed = customText.trim().toIntOrNull()
        if (parsed != null && parsed >= 1) {
            onSelectCount(parsed.coerceAtMost(2000))
            showCustomInput = false
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = SafarColors.Ink,
                    fontSize = (13.5f * zoom).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = if (selectedCount <= 0) "All Qs" else "$selectedCount Qs",
                    color = SafarColors.Accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                presets.forEach { n ->
                    SafarToolPill(
                        label = "$n",
                        highlight = selectedCount == n,
                        tag = "${tagPrefix}_$n",
                        onClick = {
                            onSelectCount(n)
                            showCustomInput = false
                        },
                    )
                }
                if (allowAll) {
                    SafarToolPill(
                        label = "All",
                        highlight = selectedCount <= 0,
                        tag = "${tagPrefix}_all",
                        onClick = {
                            onSelectCount(0)
                            showCustomInput = false
                        },
                    )
                }
                SafarToolPill(
                    label = if (isCustomActive) "Custom ($selectedCount)" else "Custom",
                    highlight = showCustomInput || isCustomActive,
                    tag = "${tagPrefix}_custom",
                    onClick = { showCustomInput = !showCustomInput },
                )
            }
            if (showCustomInput) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { raw ->
                            customText = raw.filter { it.isDigit() }.take(4)
                        },
                        placeholder = { Text("Enter e.g. 40, 75, 150", color = SafarColors.Muted, fontSize = 13.5.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { applyCustom() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SafarColors.Accent,
                            unfocusedBorderColor = SafarColors.Border,
                            focusedTextColor = SafarColors.Ink,
                            unfocusedTextColor = SafarColors.Ink,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_custom_input"),
                    )
                    SafarToolPill(
                        label = "Apply",
                        highlight = true,
                        tag = "${tagPrefix}_custom_apply",
                        onClick = { applyCustom() },
                        modifier = Modifier.width(84.dp),
                    )
                }
            }
        }
    }
}

fun formatQuizCountLabel(totalAvailable: Int, selectedCount: Int): Int {
    if (totalAvailable <= 0) return 0
    return if (selectedCount <= 0) totalAvailable else selectedCount.coerceAtMost(totalAvailable)
}
