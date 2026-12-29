package com.example.ui.safar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ExternalMockAnalysis
import com.example.ai.SscNativeTutorAiService
import com.example.data.ssc.SscQuestionBank
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

private const val TAG = "ExternalMockAnalyzer"

private sealed interface AnalyzerUiState {
    data object Idle : AnalyzerUiState
    data object Loading : AnalyzerUiState
    data class Success(val result: ExternalMockAnalysis) : AnalyzerUiState
    data class Error(val message: String) : AnalyzerUiState
}

/**
 * Zero-permission Testbook / external mock test analyzer:
 *   - Pick up to 4 result / wrong-question screenshots using Android Photo Picker
 *   - And/or paste score summary / wrong questions text
 *   - Gemini AI spots weak topics, gives a concrete study plan, and deep-links straight into Mera Safar chapters
 */
@Composable
fun SafarExternalMockAnalyzerCard(
    bank: SscQuestionBank,
    lang: String,
    onOpenChapter: (subjectIndex: Int, chapterIndex: Int) -> Unit,
) {
    val context = LocalContext.current
    val zoom = LocalSafarZoom.current
    val scope = rememberCoroutineScope()
    val aiService = remember(context) { SscNativeTutorAiService(context.applicationContext) }

    var selectedBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var pastedText by remember { mutableStateOf("") }
    var uiState by remember { mutableStateOf<AnalyzerUiState>(AnalyzerUiState.Idle) }

    val subjectCatalog = remember(bank) {
        bank.subjects.filter { !it.isPyqVault }.map { s ->
            Triple(s.index, safarCleanName(s.name), s.nameEn)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4),
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                uris.take(4).mapNotNull { uri -> decodeScaledBitmap(context, uri, maxSide = 1280) }
            }
            if (loaded.isNotEmpty()) {
                selectedBitmaps = (selectedBitmaps + loaded).take(4)
                if (uiState is AnalyzerUiState.Error) uiState = AnalyzerUiState.Idle
            }
        }
    }

    fun runAnalysis() {
        if (selectedBitmaps.isEmpty() && pastedText.isBlank()) {
            uiState = AnalyzerUiState.Error("Upload a mock screenshot or paste your score / wrong questions first.")
            return
        }
        scope.launch {
            uiState = AnalyzerUiState.Loading
            try {
                val res = aiService.analyzeExternalMock(
                    images = selectedBitmaps,
                    pastedText = pastedText.trim(),
                    subjectCatalog = subjectCatalog,
                    lang = lang,
                )
                uiState = AnalyzerUiState.Success(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "External mock analysis failed", e)
                uiState = AnalyzerUiState.Error(e.localizedMessage ?: "Analysis failed. Please check internet and retry.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SafarColors.Card,
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SafarColors.Accent,
                    )
                    Column {
                        Text(
                            text = "Analyze Testbook Mock",
                            color = SafarColors.Ink,
                            fontSize = (18.5f * zoom).sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "No login needed — upload screenshots or paste wrong Qs",
                            color = SafarColors.Muted,
                            fontSize = 12.5.sp,
                        )
                    }
                }

                // Zero-permission Photo Picker button
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SafarColors.SelBg,
                    border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .testTag("ext_mock_upload_btn"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Upload Screenshots",
                            tint = SafarColors.Accent,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = if (selectedBitmaps.isEmpty()) {
                                "Upload Screenshots (up to 4)"
                            } else {
                                "Add More Screenshots (${selectedBitmaps.size}/4)"
                            },
                            color = SafarColors.Accent,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Selected screenshot thumbnails with remove button
                if (selectedBitmaps.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        selectedBitmaps.forEachIndexed { idx, bmp ->
                            Box(modifier = Modifier.size(84.dp)) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Mock screenshot ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = SafarColors.Card,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            selectedBitmaps = selectedBitmaps.toMutableList().also { it.removeAt(idx) }
                                        }
                                        .testTag("ext_mock_remove_img_$idx"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove screenshot",
                                        tint = SafarColors.Ink,
                                        modifier = Modifier.padding(4.dp).size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Optional paste box
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = { pastedText = it },
                    placeholder = {
                        Text(
                            "Or paste mock score summary / wrong questions here…",
                            color = SafarColors.Muted,
                            fontSize = 13.5.sp,
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SafarColors.Accent,
                        unfocusedBorderColor = SafarColors.Border,
                        focusedTextColor = SafarColors.Ink,
                        unfocusedTextColor = SafarColors.Ink,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ext_mock_paste_input"),
                )

                val loading = uiState is AnalyzerUiState.Loading
                SafarWhitePillButton(
                    text = if (loading) "Analyzing with Gemini AI…" else "Analyze with AI",
                    onClick = { if (!loading) runAnalysis() },
                    tag = "ext_mock_analyze_btn",
                )

                if (loading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            color = SafarColors.Accent,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Reading weak sections & building study plan…",
                            color = SafarColors.Muted,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }

        when (val st = uiState) {
            is AnalyzerUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.2.dp, SafarColors.BadOutline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = st.message,
                        color = SafarColors.BadOutline,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            is AnalyzerUiState.Success -> {
                val res = st.result
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ext_mock_result_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = res.headline,
                                color = SafarColors.Ink,
                                fontSize = (17.5f * zoom).sp,
                                fontWeight = FontWeight.Black,
                            )
                            if (res.detectedScore.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SafarColors.SelBg,
                                ) {
                                    Text(
                                        text = res.detectedScore,
                                        color = SafarColors.Accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }

                        if (res.weakTopics.isNotEmpty()) {
                            Text(
                                text = "Weak Topics to Revise",
                                color = SafarColors.Muted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            res.weakTopics.forEachIndexed { idx, w ->
                                val matchedSubj = bank.subjects.getOrNull(w.subjectIndex)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SafarColors.Bg,
                                    border = BorderStroke(1.dp, SafarColors.Border),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = w.topic,
                                                color = SafarColors.Ink,
                                                fontSize = (15.5f * zoom).sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (w.priority.equals("High", true)) SafarColors.BadDark else SafarColors.SelBg,
                                            ) {
                                                Text(
                                                    text = w.priority,
                                                    color = if (w.priority.equals("High", true)) SafarColors.BadOutline else SafarColors.Accent,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                        if (w.reason.isNotBlank()) {
                                            Text(
                                                text = w.reason,
                                                color = SafarColors.Muted,
                                                fontSize = 13.sp,
                                                lineHeight = 19.sp,
                                            )
                                        }
                                        if (matchedSubj != null && matchedSubj.chapters.isNotEmpty()) {
                                            val safeCi = w.chapterIndex.coerceIn(0, matchedSubj.chapters.lastIndex)
                                            SafarToolPill(
                                                label = "Study ${safarCleanName(matchedSubj.name)} →",
                                                highlight = true,
                                                onClick = { onOpenChapter(matchedSubj.index, safeCi) },
                                                tag = "ext_mock_open_subj_$idx",
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (res.studyPlan.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "What to Study Next",
                                color = SafarColors.Muted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                res.studyPlan.forEachIndexed { i, step ->
                                    Text(
                                        text = "${i + 1}. $step",
                                        color = SafarColors.Ink,
                                        fontSize = (14.5f * zoom).sp,
                                        lineHeight = (21f * zoom).sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> Unit
        }
    }
}

private fun decodeScaledBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return null
        var sample = 1
        while (max(origW, origH) / sample > maxSide * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null
        val scale = maxSide.toFloat() / max(raw.width, raw.height).toFloat()
        if (scale >= 1f) raw
        else Bitmap.createScaledBitmap(
            raw,
            (raw.width * scale).toInt().coerceAtLeast(1),
            (raw.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }.getOrNull()
}
