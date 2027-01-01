package com.example.ui.safar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ssc.SscChapter
import com.example.data.ssc.SscQuestion
import com.example.data.ssc.SscSubject
import kotlin.math.roundToInt

/**
 * Deterministic grouping definition mapping chapter indices into collapsible study units.
 */
private data class SafarGroupDef(
    val id: String,
    val titleHi: String,
    val titleEn: String,
    val chapterIndices: List<Int>,
)

data class SafarResolvedGroup<T>(
    val id: String,
    val titleHi: String,
    val titleEn: String,
    val items: List<T>,
    val questions: List<SscQuestion>,
    val solvedCount: Int,
) {
    val progressPct: Int
        get() = if (questions.isNotEmpty()) ((solvedCount * 100f) / questions.size).roundToInt() else 0

    fun displayTitle(lang: String): String =
        if (lang == "en" && titleEn.isNotBlank()) titleEn else titleHi

    fun displaySubtitle(lang: String): String? =
        if (lang == "bi" && titleEn.isNotBlank() && !titleEn.equals(titleHi, ignoreCase = true)) {
            titleEn
        } else null
}

private val COMPUTER_PRACTICE_TOKENS = listOf(
    "अभ्यास", "अतिरिक्त", "प्रैक्टिस", "mcq", "practice", "extra", "सेट a", "सेट b", "विविध",
)

private val CORE_POLITY_GROUPS = listOf(
    SafarGroupDef("pol_1", "संविधान निर्माण व प्रस्तावना", "Making & Preamble", listOf(0, 1, 2, 17, 3)),
    SafarGroupDef("pol_2", "मूल अधिकार, DPSP व कर्तव्य", "Rights, DPSP & Duties", listOf(4, 5)),
    SafarGroupDef("pol_3", "संघ सरकार व न्यायपालिका", "Union Govt & Judiciary", listOf(6, 7, 8, 12)),
    SafarGroupDef("pol_4", "राज्य व स्थानीय स्वशासन", "State & Local Govt", listOf(9, 13)),
    SafarGroupDef("pol_5", "संघवाद, आपातकाल व संशोधन", "Federalism, Emergency & Amendments", listOf(10, 11)),
    SafarGroupDef("pol_6", "निकाय व प्रमुख कानून", "Bodies & Key Laws", listOf(14, 15, 16)),
)

private val CORE_SCIENCE_GROUPS = listOf(
    SafarGroupDef("sci_bio", "जीव विज्ञान", "Biology", (0..10).toList()),
    SafarGroupDef("sci_phy", "भौतिक विज्ञान", "Physics", (11..19).toList()),
    SafarGroupDef("sci_che", "रसायन विज्ञान", "Chemistry", (20..26).toList()),
)

private val CORE_GEO_GROUPS = listOf(
    SafarGroupDef("geo_world", "विश्व व भौतिक भूगोल", "World & Physical Geography", listOf(0, 1, 2, 3, 4, 5, 16)),
    SafarGroupDef("geo_india", "भारत का भौतिक भूगोल", "Indian Physical Geography", listOf(6, 7, 8, 9, 10, 11, 21)),
    SafarGroupDef("geo_human", "जलवायु, संसाधन व मानव भूगोल", "Climate, Resources & Human", listOf(12, 13, 14, 15, 17, 18, 19, 20)),
)

private val CORE_HISTORY_GROUPS = listOf(
    SafarGroupDef("his_anc", "प्राचीन इतिहास", "Ancient History", (0..9).toList()),
    SafarGroupDef("his_med", "मध्यकालीन इतिहास", "Medieval History", (10..15).toList()),
    SafarGroupDef("his_mod", "आधुनिक इतिहास", "Modern History", (16..24).toList()),
)

private val CORE_STATIC_GROUPS = listOf(
    SafarGroupDef("st_art", "कला व संस्कृति", "Art & Culture", listOf(0, 1, 2, 3)),
    SafarGroupDef("st_awd", "खेल, पुरस्कार व पुस्तकें", "Sports, Awards & Books", listOf(6, 7, 10)),
    SafarGroupDef("st_org", "संगठन, दिवस व जनगणना", "Orgs, Days & Census", listOf(4, 5, 8, 9)),
)

private val CORE_ENV_GROUPS = listOf(
    SafarGroupDef("env_eco", "पारिस्थितिकी व चक्र", "Ecology & Cycles", listOf(0, 1, 2, 3)),
    SafarGroupDef("env_con", "सम्मेलन व संरक्षण", "Conventions & Parks", listOf(4, 5)),
)

private val CORE_ECO_GROUPS = listOf(
    SafarGroupDef("eco_bas", "मूल सिद्धांत व समष्टि अर्थशास्त्र", "Basics & Macroeconomics", listOf(0, 1, 2, 4)),
    SafarGroupDef("eco_fis", "बजट, बैंकिंग व मौद्रिक नीति", "Fiscal, Banking & Monetary", listOf(3, 5, 6, 7)),
    SafarGroupDef("eco_pln", "योजनाएँ, गरीबी व संस्थान", "Planning, Poverty & Reports", listOf(8, 9, 10)),
)

private fun resolveGroupDefs(subj: SscSubject): List<SafarGroupDef>? {
    val name = (subj.name + " " + subj.nameEn).lowercase()
    val count = subj.chapters.size

    if (subj.isPyqVault) {
        return when {
            name.contains("इतिहास") || name.contains("history") -> listOf(
                SafarGroupDef("pyq_his_anc", "प्राचीन इतिहास", "Ancient History", listOf(0)),
                SafarGroupDef("pyq_his_med", "मध्यकालीन इतिहास", "Medieval History", listOf(2)),
                SafarGroupDef("pyq_his_mod", "आधुनिक इतिहास", "Modern History", listOf(1)),
                SafarGroupDef("pyq_his_wld", "विश्व इतिहास", "World History", listOf(3)),
            )
            name.contains("राजव्यवस्था") || name.contains("polity") -> listOf(
                SafarGroupDef("pyq_pol_1", "संविधान निर्माण व अधिकार", "Constitution & Rights", listOf(0, 3)),
                SafarGroupDef("pyq_pol_2", "संघ, राज्य व न्यायपालिका", "Union, State & Judiciary", listOf(1, 2)),
                SafarGroupDef("pyq_pol_3", "निकाय, संशोधन व अनुसूची", "Bodies, Amendments & Schedules", listOf(4)),
            )
            name.contains("भूगोल") || name.contains("geography") -> listOf(
                SafarGroupDef("pyq_geo_in", "भारत का भौतिक भूगोल", "Indian Physical Geography", listOf(0, 3)),
                SafarGroupDef("pyq_geo_wd", "विश्व भूगोल, जलवायु व संसाधन", "World, Climate & Resources", listOf(2, 4)),
                SafarGroupDef("pyq_geo_en", "पर्यावरण व संरक्षण", "Environment & Conservation", listOf(1)),
            )
            name.contains("अर्थव्यवस्था") || name.contains("econom") -> listOf(
                SafarGroupDef("pyq_eco_1", "बैंकिंग, GDP व मुद्रास्फीति", "Banking, GDP & Inflation", listOf(0, 1)),
                SafarGroupDef("pyq_eco_2", "योजनाएँ, बजट व कर प्रणाली", "Plans, Budget & Taxation", listOf(2, 3)),
            )
            name.contains("योजना") || name.contains("scheme") -> listOf(
                SafarGroupDef("pyq_sch_1", "केंद्रीय योजनाएँ व पहल", "Central Schemes & Initiatives", listOf(0, 1)),
                SafarGroupDef("pyq_sch_2", "राज्य सरकार की योजनाएँ", "State Government Schemes", listOf(2)),
            )
            name.contains("भौतिक") || name.contains("physics") -> listOf(
                SafarGroupDef("pyq_phy_1", "यांत्रिकी, ध्वनि व ऊष्मा", "Mechanics, Sound & Heat", listOf(0, 3, 4)),
                SafarGroupDef("pyq_phy_2", "विद्युत, प्रकाशिकी व आधुनिक भौतिकी", "Electricity, Optics & Modern", listOf(1, 2, 5)),
            )
            name.contains("रसायन") || name.contains("chemistry") -> listOf(
                SafarGroupDef("pyq_che_1", "अकार्बनिक व भौतिक रसायन", "Inorganic & Physical", listOf(0, 1)),
                SafarGroupDef("pyq_che_2", "कार्बनिक व दैनिक रसायन", "Organic & Everyday Chemistry", listOf(2, 3, 4)),
            )
            name.contains("जीव") || name.contains("biology") -> listOf(
                SafarGroupDef("pyq_bio_1", "मानव शरीर, कोशिका व स्वास्थ्य", "Human Body, Cell & Health", listOf(0, 2, 5)),
                SafarGroupDef("pyq_bio_2", "वनस्पति, आनुवंशिकी व पारिस्थितिकी", "Botany, Genetics & Ecology", listOf(1, 3, 4)),
            )
            name.contains("कला") || name.contains("संस्कृति") || name.contains("culture") -> listOf(
                SafarGroupDef("pyq_art_1", "त्योहार, स्थापत्य व चित्रकला", "Festivals, Architecture & Art", listOf(0)),
                SafarGroupDef("pyq_art_2", "नृत्य, संगीत व घराने", "Dance, Music & Gharanas", listOf(1, 2)),
            )
            name.contains("पुस्तक") || name.contains("book") -> listOf(
                SafarGroupDef("pyq_bk_1", "पुस्तकें व आत्मकथाएँ", "Books & Autobiographies", listOf(0)),
                SafarGroupDef("pyq_bk_2", "व्यक्तित्व व नियुक्तियाँ", "Personalities & Appointments", listOf(1, 2)),
            )
            name.contains("पुरस्कार") || name.contains("award") -> listOf(
                SafarGroupDef("pyq_aw_1", "राष्ट्रीय व अंतर्राष्ट्रीय सम्मान", "National & Intl Honours", listOf(0, 1)),
                SafarGroupDef("pyq_aw_2", "साहित्य, कला व सिनेमा", "Literature, Art & Cinema", listOf(2)),
            )
            name.contains("खेल") || name.contains("sport") -> listOf(
                SafarGroupDef("pyq_sp_1", "ओलंपिक व प्रमुख खेल आयोजन", "Olympics & Major Events", listOf(0, 1)),
                SafarGroupDef("pyq_sp_2", "क्रिकेट, फुटबॉल व अन्य खेल", "Cricket, Football & Racket", listOf(2, 3)),
            )
            name.contains("रक्षा") || name.contains("टेक") || name.contains("defence") -> listOf(
                SafarGroupDef("pyq_tech_1", "AI, क्वांटम व बायोटेक", "Emerging Tech & Biotech", listOf(0)),
                SafarGroupDef("pyq_tech_2", "रक्षा व अंतरिक्ष (ISRO)", "Defence & Space (ISRO)", listOf(1, 2)),
            )
            name.contains("स्टैटिक") || name.contains("दिवस") || name.contains("static") -> listOf(
                SafarGroupDef("pyq_st_1", "प्रतीक, संगठन व विविध GK", "Symbols, Orgs & Misc GK", listOf(0, 2)),
                SafarGroupDef("pyq_st_2", "राष्ट्रीय व अंतर्राष्ट्रीय दिवस", "Important Days", listOf(1)),
            )
            name.contains("करेंट") || name.contains("रिपोर्ट") || name.contains("current") -> listOf(
                SafarGroupDef("pyq_ca_1", "राष्ट्रीय व आर्थिक करेंट", "National & Economic Affairs", listOf(0, 3)),
                SafarGroupDef("pyq_ca_2", "अंतर्राष्ट्रीय मामले व रिपोर्ट्स", "International & Reports", listOf(1, 2)),
            )
            else -> null
        }
    }

    return when {
        subj.isComp -> null // Handled dynamically by concept vs practice tokens
        name.contains("इतिहास") && count >= 20 -> CORE_HISTORY_GROUPS
        name.contains("राजव्यवस्था") && count == 18 -> CORE_POLITY_GROUPS
        name.contains("विज्ञान") && count >= 20 -> CORE_SCIENCE_GROUPS
        name.contains("भूगोल") && count >= 20 -> CORE_GEO_GROUPS
        name.contains("स्टैटिक") && count >= 8 -> CORE_STATIC_GROUPS
        name.contains("पर्यावरण") && count >= 5 -> CORE_ENV_GROUPS
        name.contains("अर्थव्यवस्था") && count >= 8 -> CORE_ECO_GROUPS
        name.contains("ntpc 2025") && count >= 3 -> listOf(
            SafarGroupDef("ntpc25_gl", "Graduate Level (CBT-1 जून 2025)", "Graduate Level Sets", listOf(0, 1, 2)),
            SafarGroupDef("ntpc25_ug", "UG व संयुक्त सेट", "UG & Combined Sets", listOf(3)),
        )
        name.contains("मासिक करेंट") && count >= 3 -> listOf(
            SafarGroupDef("ca26_q1", "Q1 2026 (जनवरी–मार्च)", "Jan–Mar 2026", listOf(0, 1, 2)),
            SafarGroupDef("ca26_q2", "Q2 2026 (अप्रैल+)", "Apr 2026 Onwards", listOf(3)),
        )
        name.contains("rrb ntpc 2026 ca") && count >= 6 -> listOf(
            SafarGroupDef("rrb_ca_1", "Top 1000 CA · Sets 1–5", "Core Current Affairs Sets", (0..4).toList()),
            SafarGroupDef("rrb_ca_2", "Sets 6–9 व प्रमुख तालिकाएँ", "Sets 6–9 & Key Tables", (5 until count).toList()),
        )
        name.contains("combo") -> listOf(
            SafarGroupDef("combo_ladder", "कठिनाई क्रम (Easy → Hard)", "Difficulty Ladder", (0 until count).toList()),
        )
        else -> null
    }
}

/**
 * Splits Computer PYQ mega-chapter into thematic groups by base section label.
 */
fun resolveComputerPyqSectionGroups(
    questions: List<SscQuestion>,
    isSolved: (SscQuestion) -> Boolean,
): List<SafarResolvedGroup<Pair<String, List<SscQuestion>>>> {
    val buckets = LinkedHashMap<String, MutableList<SscQuestion>>()
    questions.forEach { q ->
        val raw = q.topicName.trim()
            .ifBlank { q.sectionLabel.substringAfterLast("›").trim() }
            .ifBlank { "विविध प्रश्न" }
        val base = raw.split(" · भाग ").first().trim().ifBlank { raw }
        buckets.getOrPut(base) { mutableListOf() }.add(q)
    }
    val enMap = mapOf(
        "कंप्यूटर परिचय, CPU व हार्डवेयर" to "Intro, CPU & Hardware",
        "मेमोरी, डेटा इकाई व संख्या प्रणाली" to "Memory, Data Units & Number System",
        "OS, Windows व शॉर्टकट कुंजी" to "OS, Windows & Shortcuts",
        "MS Office (Word, Excel, PowerPoint)" to "MS Office Suite",
        "इंटरनेट, नेटवर्किंग व साइबर सुरक्षा" to "Internet, Networking & Cyber Security",
    )
    return buckets.entries.mapIndexed { idx, (label, qs) ->
        val dedup = qs.distinctBy { it.id }
        val subSets = dedup.groupBy { q ->
            q.topicName.trim().ifBlank { q.sectionLabel.substringAfterLast("›").trim() }.ifBlank { label }
        }
            .entries
            .map { (k, v) -> k to v.distinctBy { q -> q.id } }
        SafarResolvedGroup(
            id = "comp_pyq_$idx",
            titleHi = label,
            titleEn = enMap[label].orEmpty(),
            items = subSets,
            questions = dedup,
            solvedCount = dedup.count(isSolved),
        )
    }
}

/**
 * Resolves any subject's filtered chapter items into ordered, non-empty groups.
 * Zero chapters are ever dropped or duplicated; unrecognized chapters go to an Other group.
 */
fun <T> resolveSubjectGroups(
    subj: SscSubject,
    items: List<T>,
    chapterOf: (T) -> SscChapter,
    questionsOf: (T) -> List<SscQuestion>,
    isSolved: (SscQuestion) -> Boolean,
): List<SafarResolvedGroup<T>> {
    if (items.isEmpty()) return emptyList()

    if (subj.isComp && !subj.isPyqVault) {
        val core = mutableListOf<T>()
        val practice = mutableListOf<T>()
        items.forEach { item ->
            val ch = chapterOf(item)
            val key = (ch.name + " " + ch.nameEn).lowercase()
            if (COMPUTER_PRACTICE_TOKENS.any { key.contains(it) }) practice.add(item)
            else core.add(item)
        }
        val out = mutableListOf<SafarResolvedGroup<T>>()
        if (core.isNotEmpty()) {
            val qs = core.flatMap(questionsOf).distinctBy { it.id }
            out.add(SafarResolvedGroup("comp_${subj.index}_core", "मुख्य अवधारणाएँ", "Core Concepts", core, qs, qs.count(isSolved)))
        }
        if (practice.isNotEmpty()) {
            val qs = practice.flatMap(questionsOf).distinctBy { it.id }
            out.add(SafarResolvedGroup("comp_${subj.index}_prac", "अभ्यास व अतिरिक्त", "Practice & Extras", practice, qs, qs.count(isSolved)))
        }
        return out
    }

    val defs = resolveGroupDefs(subj)
    if (defs.isNullOrEmpty()) {
        val qs = items.flatMap(questionsOf).distinctBy { it.id }
        return listOf(
            SafarResolvedGroup(
                id = "all_${subj.index}",
                titleHi = safarCleanName(subj.name),
                titleEn = subj.nameEn,
                items = items,
                questions = qs,
                solvedCount = qs.count(isSolved),
            )
        )
    }

    val assigned = HashSet<Int>()
    val byIndex = items.groupBy { chapterOf(it).index }
    val result = mutableListOf<SafarResolvedGroup<T>>()

    defs.forEach { def ->
        val matched = mutableListOf<T>()
        def.chapterIndices.forEach { idx ->
            byIndex[idx]?.let { list ->
                matched.addAll(list)
                assigned.add(idx)
            }
        }
        if (matched.isNotEmpty()) {
            val qs = matched.flatMap(questionsOf).distinctBy { it.id }
            result.add(
                SafarResolvedGroup(
                    id = "${subj.index}_${def.id}",
                    titleHi = def.titleHi,
                    titleEn = def.titleEn,
                    items = matched,
                    questions = qs,
                    solvedCount = qs.count(isSolved),
                )
            )
        }
    }

    val leftovers = items.filter { chapterOf(it).index !in assigned }
    if (leftovers.isNotEmpty()) {
        val qs = leftovers.flatMap(questionsOf).distinctBy { it.id }
        result.add(
            SafarResolvedGroup(
                id = "${subj.index}_other",
                titleHi = "अन्य अध्याय",
                titleEn = "Other Chapters",
                items = leftovers,
                questions = qs,
                solvedCount = qs.count(isSolved),
            )
        )
    }

    return result
}

/**
 * Reusable expandable accordion card for Learn chapters and PYQ hubs.
 * Displays group title, chapter/question counts, progress bar, optional Multi-Select toggle,
 * direct Practice button, and animated chevron.
 */
@Composable
fun SafarExpandableGroupCard(
    groupId: String,
    orderNo: Int,
    title: String,
    subtitle: String?,
    countLabel: String,
    solvedCount: Int,
    totalQuestions: Int,
    progressPct: Int,
    expanded: Boolean,
    zoom: Float,
    onToggleExpand: () -> Unit,
    onPracticeGroup: () -> Unit,
    multiSelectActive: Boolean = false,
    allGroupSelected: Boolean = false,
    onToggleSelectGroup: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "grp_chevron_$groupId",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SafarColors.Card,
        border = BorderStroke(if (expanded) 1.5.dp else 1.dp, if (expanded) SafarColors.Accent else SafarColors.Border),
        tonalElevation = if (expanded) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("group_card_$groupId"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row (tap anywhere except buttons to toggle accordion)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("group_header_$groupId"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (multiSelectActive && onToggleSelectGroup != null) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onToggleSelectGroup)
                                .testTag("group_select_$groupId"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (allGroupSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = if (allGroupSelected) "Deselect group $title" else "Select group $title",
                                tint = if (allGroupSelected) SafarColors.Accent else SafarColors.Muted,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "$orderNo. $title",
                            color = SafarColors.Ink,
                            fontSize = (16f * zoom).sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (!subtitle.isNullOrBlank()) "$subtitle · $countLabel" else countLabel,
                            color = SafarColors.Muted,
                            fontSize = (12.5f * zoom).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafarColors.Accent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onPracticeGroup)
                            .testTag("group_practice_$groupId"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = SafarColors.AccentInk,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Practice",
                                color = SafarColors.AccentInk,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.size(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                            tint = if (expanded) SafarColors.Accent else SafarColors.Muted,
                            modifier = Modifier
                                .size(24.dp)
                                .rotate(chevronAngle),
                        )
                    }
                }

                // Group progress bar + solved count
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SafarColors.SegTrack),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((progressPct / 100f).coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(SafarColors.Accent),
                        )
                    }
                    Text(
                        text = "$solvedCount/$totalQuestions ($progressPct%)",
                        color = if (solvedCount > 0) SafarColors.Accent else SafarColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Expandable body with subtle nested accent rail
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium)) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SafarColors.Bg.copy(alpha = 0.5f))
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content,
                )
            }
        }
    }
}
