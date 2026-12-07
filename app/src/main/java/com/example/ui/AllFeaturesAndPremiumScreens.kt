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

private data class FeatureCatalogItem(
    val title: String,
    val detail: String,
    val category: String,
    val isPro: Boolean,
)

private val screenInkFeatureCatalog = listOf(
    FeatureCatalogItem("Draw Over Any App", "Floating window with drag, dock, collapse, lock & screenshot hide mode", "Overlay", false),
    FeatureCatalogItem("Hand Pass-Through", "Tap Hand button to interact with apps behind your drawings", "Overlay", false),
    FeatureCatalogItem("My Pens Presets", "Save custom ink colors, widths, patterns & nibs for one-tap access", "Pens", false),
    FeatureCatalogItem("Fountain, Calligraphy & Pencil", "Pressure/speed expressive ink nibs with textured strokes", "Pens", true),
    FeatureCatalogItem("Laser Pointer + Rainbow Trail", "Point during presentations with fading single-color or rainbow trail", "Tools", false),
    FeatureCatalogItem("Smart Shapes & 15° Snap", "Lines, arrows, rects & ovals; hold stroke end to straighten", "Tools", false),
    FeatureCatalogItem("Interactive Ruler", "Move & rotate a straightedge to draw crisp technical lines", "Paper", true),
    FeatureCatalogItem("8 Paper Templates", "Blank, Lined, Grid free + Dot Grid, Isometric, Cornell, Music & Blueprint Pro", "Paper", true),
    FeatureCatalogItem("Pixel, Stroke & Clear Eraser", "Split ink mid-stroke with Pixel eraser or remove whole items", "Tools", false),
    FeatureCatalogItem("Lasso Move, Duplicate & Delete", "Circle any group of strokes or text to transform together", "Tools", false),
    FeatureCatalogItem("Palm Rejection & Stylus Support", "Pen-only mode, button eraser, 2-finger undo & 3-finger redo Pro", "Touch & Stylus", true),
    FeatureCatalogItem("Overlay Countdown & Stopwatch", "Floating timer with audio alarm directly above apps", "Extras", true),
    FeatureCatalogItem("Notebooks, Folders & PDF Export", "Multi-page study notebooks in folders; export any notebook to PDF", "Notebook", false),
    FeatureCatalogItem("12 Studio Mascots", "5 free cute mascots + 7 animated Pro companions", "Personalize", true),
    FeatureCatalogItem("Draw with a Friend", "Drawings-only collaborative whiteboard with room codes", "Collab", true),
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
                        placeholder = { Text("Search tools, paper templates, stylus...") },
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

    val perks = listOf(
        "Fountain, Calligraphy & Pencil expressive nibs",
        "30 Undo steps (up from 15) + 3-Finger Tap Redo",
        "Interactive Ruler + Dot, Isometric, Cornell, Music & Blueprint papers",
        "Overlay Stopwatch & Countdown Timer with Alarm",
        "Finger scroll while stylus draws + Stylus Shortcut Ring",
        "7 Extra Studio Mascots & Host Friend Drawing Rooms",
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        text = billingState.activeProductId ?: "Unlock every pen nib, ruler, mascot & host mode",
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
