package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BillingPlanId
import com.example.data.BillingRepository
import com.example.data.BillingUiState
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.GoldPremiumBg

import androidx.compose.material.icons.filled.ConfirmationNumber

private data class FeatureCatalogItem(
    val title: String,
    val detail: String,
    val category: String,
    val isPro: Boolean,
)

private val screenInkFeatureCatalog = listOf(
    FeatureCatalogItem("Transparent & Smart Floating Bar", "Adjustable glass opacity (32%–98%), smart auto-fade, drag, dock & 2-tool shrink Pro", "Overlay", false),
    FeatureCatalogItem("Auto-Correct Pen (Any Language)", "Write naturally in English, Hindi, Spanish, French, Arabic, CJK & more -> auto-corrected text", "AI Ink", false),
    FeatureCatalogItem("Up to 29 Toolbar Tools", "7 tools Free, unlock all 29 one-tap tools on your floating bar with Pro", "Overlay", true),
    FeatureCatalogItem("Clear Ink on Use Screen", "Automatically wipe screen annotations when switching to Hand pass-through", "Overlay", true),
    FeatureCatalogItem("Hand Pass-Through", "Tap Hand button to interact with apps behind your drawings", "Overlay", false),
    FeatureCatalogItem("My Pens Presets (Up to 30)", "Save 5 presets Free or 30 custom ink presets with nibs, widths & patterns Pro", "Pens", true),
    FeatureCatalogItem("Fountain, Calligraphy & Pencil", "Pressure/speed expressive ink nibs with textured strokes", "Pens", true),
    FeatureCatalogItem("Save Palettes & Ready Refresh", "2 ready-palette shuffles & 3 saved palettes Free; Unlimited refreshes & 25 palettes Pro", "Colors", true),
    FeatureCatalogItem("Custom Stickers (Up to 100)", "8 stickers Free; add your own emojis/symbols up to 100 with Pro", "Stickers", true),
    FeatureCatalogItem("Laser Pointer + Rainbow Trail", "Point during presentations with fading single-color or rainbow trail", "Tools", false),
    FeatureCatalogItem("Smart Shapes & 15° Snap", "Lines, arrows, rects & ovals; hold stroke end to straighten", "Tools", false),
    FeatureCatalogItem("Interactive Ruler", "Move & rotate a straightedge to draw crisp technical lines", "Paper", true),
    FeatureCatalogItem("8+ Paper Templates", "Blank, Lined, Grid free + Dot Grid, Isometric, Cornell, Music, Blueprint & Dark Pro", "Paper", true),
    FeatureCatalogItem("Pixel, Stroke & Clear Eraser", "Split ink mid-stroke with Pixel eraser or remove whole items", "Tools", false),
    FeatureCatalogItem("Lasso Move, Duplicate & Auto-Text", "Circle strokes to move, duplicate, delete, or convert handwriting to clean text", "Tools", false),
    FeatureCatalogItem("Palm Rejection, 2-Finger Undo & 3-Finger Redo", "Pen-only mode, button eraser, 15/30 undo steps & multi-finger gestures", "Touch & Stylus", true),
    FeatureCatalogItem("Screen Stopwatch & Countdown", "Floating stopwatch and countdown timer with audio alarm directly above apps", "Extras", true),
    FeatureCatalogItem("Notebooks, Folders & Merge PDF", "Multi-page notebooks in folders; merge entire folders into 1 PDF with Pro", "Notebook", true),
    FeatureCatalogItem("Custom Theme Creator", "Every app theme plus design your own custom primary/background/surface theme", "Personalize", true),
    FeatureCatalogItem("12 Studio Mascots", "5 free cute mascots + 7 animated Pro companions", "Personalize", true),
    FeatureCatalogItem("Draw with a Friend", "Create a room Pro & invite friends for free; drawings-only collaborative whiteboard", "Collab", true),
    FeatureCatalogItem("Quick Settings Tile & Widget", "Launch overlay straight from Android Quick Settings or Home Screen", "System", false),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllFeaturesScreen(
    isPremium: Boolean,
    onOpenPremium: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) screenInkFeatureCatalog
        else screenInkFeatureCatalog.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.detail.contains(query, ignoreCase = true) ||
                it.category.contains(query, ignoreCase = true)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_features_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("features_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search tools, paper templates, auto-correct...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("all_features_search_input")
                    )
                }
                items(filtered) { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { if (item.isPro && !isPremium) onOpenPremium() }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (item.isPro) GoldPremiumBg else MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = if (item.isPro) "PRO" else "FREE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.isPro) GoldPremium else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumScreen(
    billingState: BillingUiState,
    billingRepo: BillingRepository,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var promoCode by remember { mutableStateOf("") }

    val perks = listOf(
        "Pen shortcut ring & Finger scroll while stylus draws",
        "Two fingers to undo, three fingers to redo + 30 undo steps",
        "Create a friend room; invite a friend for free",
        "Up to 30 saved pens + Fountain, Calligraphy & Pencil nibs",
        "Every theme + create your own custom theme",
        "Unlimited ready-palette refreshes & save up to 25 palettes",
        "Interactive Ruler + 5+ extra paper templates",
        "Merge pages and entire folders into one PDF",
        "Up to 29 tools on toolbar + Shrink toolbar to 2 tools",
        "Clear when switching to Use Screen (Hand pass-through)",
        "Your own custom stickers (up to 100)",
        "Screen stopwatch and countdown timer with alarm",
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_premium_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("premium_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, if (billingState.isPremium) MaterialTheme.colorScheme.primary else GoldPremium),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = GoldPremium, modifier = Modifier.size(32.dp))
                                Column {
                                    Text(
                                        text = if (billingState.isPremium) "ScreenInk Pro Active" else "Upgrade to ScreenInk Pro",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = billingState.activeProductId ?: "Unlock all 17 Pro tools, nibs, themes & limits",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            perks.forEach { perk ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text(perk, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                // Activation / Promo Code Card (supports FREE10)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.ConfirmationNumber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Activation / Promo Code",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = promoCode,
                                    onValueChange = { promoCode = it },
                                    placeholder = { Text("Enter promo code (try free10)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("promo_code_input")
                                )
                                Button(
                                    onClick = { billingRepo.redeemPromoCode(promoCode) },
                                    enabled = promoCode.isNotBlank(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("activate_promo_button")
                                ) {
                                    Text("Activate", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                items(BillingPlanId.entries) { plan ->
                    val selected = billingState.selectedPlan == plan
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { billingRepo.selectPlan(plan) }
                            .testTag("billing_plan_${plan.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = plan.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = plan.productId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(plan.priceLabel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(plan.periodLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                billingState.statusMessage?.let { status ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(status, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                        }
                    }
                }

                item {
                    Button(
                        onClick = { billingRepo.launchPurchaseFlow(billingState.selectedPlan) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("premium_unlock_button")
                    ) {
                        Text(
                            text = if (billingState.isPremium) "Switch Active Plan" else "Unlock ScreenInk Pro",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = billingRepo::restorePurchases,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Restore Purchases")
                    }
                    if (billingState.isPremium) {
                        TextButton(
                            onClick = billingRepo::revokeDemoPremium,
                            modifier = Modifier.fillMaxWidth().testTag("premium_revoke_demo_button")
                        ) {
                            Text("Switch Back to Free Tier (15 Undo Steps Demo)")
                        }
                    }
                }
            }
        }
    }
}
