package com.example.ui.ssc.naya

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PdfDocumentSummary
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NayaPdfLibraryScreen(
    documents: List<PdfDocumentSummary>,
    isImporting: Boolean,
    onImportPdf: () -> Unit,
    onOpenPdf: (Long) -> Unit,
    onDeletePdf: (Long) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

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
                                    .testTag("naya_pdf_back_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस")
                            }
                        },
                        title = {
                            Text(
                                text = "PDF पढ़ें",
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
                ) {
                    item {
                        Text(
                            text = "${documents.size} सहेजी गई फ़ाइलें",
                            color = NayaTokens.InkFaint,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.5.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        NayaPrimaryButton(
                            text = if (isImporting) "PDF जुड़ रहा है..." else "नई PDF जोड़ें",
                            enabled = !isImporting,
                            onClick = onImportPdf,
                            tag = "naya_pdf_import_btn",
                        )
                        if (isImporting) {
                            Spacer(Modifier.height(12.dp))
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = NayaTokens.Saffron,
                            )
                        }
                        Spacer(Modifier.height(28.dp))
                        if (documents.isNotEmpty()) {
                            NayaSectionLabel("आपकी PDF")
                            Spacer(Modifier.height(6.dp))
                            NayaRule()
                        }
                    }

                    if (documents.isEmpty()) {
                        item {
                            NayaEmptyState(
                                title = "अभी कोई PDF नहीं है",
                                subtitle = "ऊपर 'नई PDF जोड़ें' दबाकर अपने नोट्स या किताबें खोलें।",
                            )
                        }
                    } else {
                        itemsIndexed(documents, key = { i, d -> "naya_pdf_${i}_${d.id}" }) { idx, doc ->
                            val curPage = (doc.lastOpenedPage + 1).coerceAtLeast(1)
                            val totalPages = doc.pageCount.coerceAtLeast(1)
                            val frac = curPage.toFloat() / totalPages.toFloat()
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable { onOpenPdf(doc.id) }
                                        .padding(vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = (idx + 1).toString().padStart(2, '0'),
                                        color = NayaTokens.InkFaint,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.5.sp,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = doc.title,
                                            color = NayaTokens.Ink,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "पृष्ठ $curPage / $totalPages",
                                            color = NayaTokens.InkMuted,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        NayaProgressHairline(fraction = frac, height = 2.dp)
                                    }
                                    IconButton(
                                        onClick = { onDeletePdf(doc.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "हटाएँ",
                                            tint = NayaTokens.InkFaint,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                NayaRule()
                            }
                        }
                    }
                }
            }
        }
    }
}
