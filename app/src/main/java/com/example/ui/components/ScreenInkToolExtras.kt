package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DrawingTool
import com.example.model.InputDrawMode
import com.example.ui.theme.GoldPremium

@Composable
fun StickersPopoverContent(
    activeSticker: String,
    onSelectSticker: (String) -> Unit,
) {
    val stickers = listOf("⭐", "💡", "✅", "❌", "❤️", "🎯", "📌", "🔥", "👏", "💯", "📐", "🔖")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text = stringResource(R.string.tool_sticker), style = MaterialTheme.typography.titleMedium)
        stickers.chunked(4).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { glyph ->
                    val selected = glyph == activeSticker
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSticker(glyph) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = glyph, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LassoSelectionActionBar(
    count: Int,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StudioPillSurface(modifier = modifier.testTag("lasso_action_bar")) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "$count selected",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = onDuplicate, modifier = Modifier.testTag("lasso_duplicate_button")) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Duplicate")
            }
            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("lasso_delete_button")
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete")
            }
            TextButton(onClick = onDone) { Text("Done") }
        }
    }
}

@Composable
fun PenShortcutRingOverlay(
    onSelectTool: (DrawingTool) -> Unit,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stylus Shortcut Ring", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onSelectTool(DrawingTool.PEN); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Text("Pen")
                    }
                    OutlinedButton(onClick = { onSelectTool(DrawingTool.HIGHLIGHTER); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Text("Highlighter")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onSelectTool(DrawingTool.ERASER); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Text("Eraser")
                    }
                    OutlinedButton(onClick = { onSelectTool(DrawingTool.LASER); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Text("Laser")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onSelectTool(DrawingTool.LASSO); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Text("Lasso")
                    }
                    Button(onClick = { onUndo(); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Text("Undo")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.clear_dialog_cancel)) }
        }
    )
}

@Composable
fun FirstStartInputDialog(
    onSelectMode: (InputDrawMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.first_start_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectMode(InputDrawMode.FINGER_AND_PEN) }
                        .testTag("first_start_finger_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(stringResource(R.string.first_start_finger), fontWeight = FontWeight.Bold)
                            Text("Smooth strokes with finger, stylus & palm rejection", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectMode(InputDrawMode.PEN_ONLY) }
                        .testTag("first_start_pen_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(stringResource(R.string.first_start_pen_only), fontWeight = FontWeight.Bold)
                            Text("Ignore palm & fingers while stylus draws", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.clear_dialog_cancel)) }
        }
    )
}

@Composable
fun RateAppDialog(
    initialRating: Int,
    onSubmitRating: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var stars by remember(initialRating) { mutableIntStateOf(if (initialRating > 0) initialRating else 5) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rate_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("How is ScreenInk helping your notes & presentations?")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { value ->
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "$value stars",
                            tint = if (value <= stars) GoldPremium else MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { stars = value }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSubmitRating(stars) }) { Text("Submit") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.clear_dialog_cancel)) }
        }
    )
}

fun shareScreenInkApp(context: Context) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "Try ScreenInk — draw over any app with floating pens, highlighter, paper templates, ruler, and study notebooks!"
        )
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share ScreenInk"))
}
