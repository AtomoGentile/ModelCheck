package com.modelcheck.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.OpenWeightSizeBucket
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.ui.components.CreatorAvatar
import com.modelcheck.app.ui.components.DomainSectionBar
import com.modelcheck.app.ui.components.DuelCapabilityRadarChart
import com.modelcheck.app.ui.components.DuelValueSpeedChart
import com.modelcheck.app.ui.components.EditorialVerdictCard
import com.modelcheck.app.ui.components.MiniBadge
import com.modelcheck.app.ui.components.MultiModelRadarChart
import com.modelcheck.app.ui.components.TugOfWarMetricRow
import com.modelcheck.app.viewmodel.ModelCheckUiState
import java.util.Locale

@Composable
fun CompareScreen(
    state: ModelCheckUiState,
    compareMode: Int,
    onChangeCompareMode: (Int) -> Unit,
    onSelectDomain: (DomainSection) -> Unit,
    onSelectModelA: (String) -> Unit,
    onSelectModelB: (String) -> Unit,
    onSwap: () -> Unit,
    onSetMatchup: (String, String) -> Unit,
    onAddMultiModel: (String) -> Unit,
    onRemoveMultiModel: (String) -> Unit,
    onSetMultiModels: (List<String>) -> Unit,
    onOpenBenchmarkSheet: () -> Unit,
    onRefreshDuelNarrative: () -> Unit,
    onInspectModel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val comparison = state.comparison ?: return
    val modelA = comparison.rankedA.model
    val modelB = comparison.rankedB.model
    val activeDomain = state.scoringConfig.activeDomain

    if (compareMode == 1) {
        MultiModelCompareContent(
            state = state,
            onChangeCompareMode = onChangeCompareMode,
            onSelectDomain = onSelectDomain,
            onAddMultiModel = onAddMultiModel,
            onRemoveMultiModel = onRemoveMultiModel,
            onSetMultiModels = onSetMultiModels,
            onOpenBenchmarkSheet = onOpenBenchmarkSheet,
            onInspectModel = onInspectModel,
            modifier = modifier
        )
        return
    }

    var swapRotationTarget by remember { mutableFloatStateOf(0f) }
    val swapRotation by animateFloatAsState(
        targetValue = swapRotationTarget,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "swap_rot"
    )
    // 0 = Pure Capability Radar (6 domains), 1 = Value & Speed Efficiency Chart
    var duelChartTab by remember { mutableIntStateOf(0) }

    val animPerfA by animateFloatAsState(
        targetValue = comparison.rankedA.performanceScore.toFloat(),
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "perfA"
    )
    val animPerfB by animateFloatAsState(
        targetValue = comparison.rankedB.performanceScore.toFloat(),
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "perfB"
    )
    val animValA by animateFloatAsState(
        targetValue = comparison.rankedA.valueScore.toFloat(),
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "valA"
    )
    val animValB by animateFloatAsState(
        targetValue = comparison.rankedB.valueScore.toFloat(),
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "valB"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item(key = "duel_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Confronto",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "Prestazioni pure separate da Qualità/Prezzo · ${activeDomain.titleIt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenBenchmarkSheet) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Filtri")
                }
            }
        }

        // Mode Switcher: 1v1 vs Multi (2-5)
        item(key = "compare_mode_switcher") {
            CompareModeBar(
                compareMode = compareMode,
                onChangeCompareMode = onChangeCompareMode
            )
        }

        // Domain Section Bar directly in 1v1
        item(key = "duel_domains") {
            DomainSectionBar(
                activeDomain = activeDomain,
                onSelectDomain = onSelectDomain
            )
        }

        // Popular matchups strip
        item(key = "popular_matchups") {
            val byId = remember(state.allModels) { state.allModels.associateBy { it.id } }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ModelDataset.popularMatchups) { (idA, idB) ->
                    val a = byId[idA]
                    val b = byId[idB]
                    if (a != null && b != null) {
                        val active = (modelA.id == idA && modelB.id == idB) || (modelA.id == idB && modelB.id == idA)
                        AssistChip(
                            onClick = { onSetMatchup(idA, idB) },
                            label = {
                                Text(
                                    text = "${shortLabel(a.name)} vs ${shortLabel(b.name)}",
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }
            }
        }

        // Dual model selector cards with animated swap button
        item(key = "selectors") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModelPickerCard(
                    selected = modelA,
                    allModels = state.allModels,
                    accentColor = MaterialTheme.colorScheme.primary,
                    sideLabel = "SFIDANTE A",
                    onSelect = onSelectModelA,
                    modifier = Modifier.weight(1f)
                )

                FilledTonalIconButton(
                    onClick = {
                        swapRotationTarget += 180f
                        onSwap()
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Scambia modelli",
                        modifier = Modifier.rotate(swapRotation)
                    )
                }

                ModelPickerCard(
                    selected = modelB,
                    allModels = state.allModels,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    sideLabel = "SFIDANTE B",
                    onSelect = onSelectModelB,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // SPLIT DUAL VERDICT SCOREBOARD: 1) Pure Performance vs 2) Qualità / Prezzo
        item(key = "split_scoreboards") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Card A: Verdetto Prestazioni Pure
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.40f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "PRESTAZIONI PURE (${activeDomain.titleIt.uppercase()})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            MiniBadge(
                                text = when (comparison.performanceWinnerSide) {
                                    -1 -> "Vince A"
                                    1 -> "Vince B"
                                    else -> "Parità"
                                },
                                bg = MaterialTheme.colorScheme.primaryContainer,
                                fg = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = String.format(Locale.US, "%.1f", animPerfA),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${comparison.benchmarkWinsA} benchmark vinti",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = "${comparison.benchmarkWinsA} — ${comparison.benchmarkWinsB}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = String.format(Locale.US, "%.1f", animPerfB),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = "${comparison.benchmarkWinsB} benchmark vinti",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Card B: Verdetto Qualità / Prezzo & Velocità (completely separate!)
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.40f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Savings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "QUALITÀ / PREZZO & VELOCITÀ",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            MiniBadge(
                                text = when (comparison.valueWinnerSide) {
                                    -1 -> "Più conveniente A"
                                    1 -> "Più conveniente B"
                                    else -> "Valore simile"
                                },
                                bg = MaterialTheme.colorScheme.secondaryContainer,
                                fg = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = "${animValA.toInt()}/100",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${ScoringEngine.formatPrice(modelA.blendedPricePer1M)}/1M · ${modelA.outputTokensPerSec.toInt()} tok/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${animValB.toInt()}/100",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = "${ScoringEngine.formatPrice(modelB.blendedPricePer1M)}/1M · ${modelB.outputTokensPerSec.toInt()} tok/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Payments,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = comparison.costRatioText,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = comparison.speedRatioText,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Editorial AI Verdict for 1v1
        item(key = "duel_editorial") {
            EditorialVerdictCard(
                title = "Sintesi 1v1 · Prestazioni vs Valore",
                commentary = state.duelCommentary,
                configuredProvider = state.settings.aiProviderType,
                onRequestAiDeepDive = onRefreshDuelNarrative
            )
        }

        // Dual Visual Charts in 1v1: Chart 1 (6-Domain Pure Capability Radar) + Chart 2 (Value & Speed)
        item(key = "duel_charts_card") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (duelChartTab == 0) {
                            "Grafico 1 · Prestazioni per Dominio"
                        } else {
                            "Grafico 2 · Qualità/Prezzo & Velocità"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (duelChartTab == 0) {
                            "6 domini puri (Generale, Enterprise, Chat, Coding, Scienza, Ragionamento)"
                        } else {
                            "Confronto dedicato di convenienza API, indice valore e throughput"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = duelChartTab == 0,
                            onClick = { duelChartTab = 0 },
                            label = { Text("Radar Prestazioni") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        FilterChip(
                            selected = duelChartTab == 1,
                            onClick = { duelChartTab = 1 },
                            label = { Text("Qualità / Prezzo") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Savings, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    AnimatedContent(
                        targetState = duelChartTab,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                        label = "duel_chart_switch"
                    ) { tab ->
                        if (tab == 0) {
                            DuelCapabilityRadarChart(
                                rankedA = comparison.rankedA,
                                rankedB = comparison.rankedB
                            )
                        } else {
                            DuelValueSpeedChart(
                                rankedA = comparison.rankedA,
                                rankedB = comparison.rankedB
                            )
                        }
                    }
                }
            }
        }

        // Selected Benchmarks Tug-of-War
        item(key = "bench_duels") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Benchmark · ${activeDomain.titleIt}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        MiniBadge(
                            text = "${comparison.benchmarkDuels.size} attivi",
                            bg = MaterialTheme.colorScheme.primaryContainer,
                            fg = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    comparison.benchmarkDuels.forEachIndexed { index, duel ->
                        TugOfWarMetricRow(duel = duel)
                        if (index < comparison.benchmarkDuels.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }

        // Operational Metrics (Cost, Speed, Latency, Context)
        item(key = "op_duels") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Costi, Velocità & Specifiche",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    comparison.operationalDuels.forEachIndexed { index, duel ->
                        TugOfWarMetricRow(duel = duel)
                        if (index < comparison.operationalDuels.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }

        // Providers Side-by-side
        item(key = "providers_compare") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Migliori Fornitori API",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProviderMiniSummary(
                            model = modelA,
                            accent = MaterialTheme.colorScheme.primary,
                            onInspect = { onInspectModel(modelA.id) },
                            modifier = Modifier.weight(1f)
                        )
                        ProviderMiniSummary(
                            model = modelB,
                            accent = MaterialTheme.colorScheme.tertiary,
                            onInspect = { onInspectModel(modelB.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelPickerCard(
    selected: AiModel,
    allModels: List<AiModel>,
    accentColor: Color,
    sideLabel: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sideLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = "Cambia modello",
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CreatorAvatar(
                        creator = selected.creator,
                        accentHex = selected.accentHex,
                        size = 28.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = selected.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selected.creator,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            allModels.forEach { m ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = m.name,
                                fontWeight = if (m.id == selected.id) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                text = "${m.creator} · ${ScoringEngine.formatPrice(m.blendedPricePer1M)}/1M · ${m.outputTokensPerSec.toInt()} tok/s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        onSelect(m.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ProviderMiniSummary(
    model: AiModel,
    accent: Color,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fastest = model.fastestProvider
    val cheapest = model.cheapestProvider
    Surface(
        onClick = onInspect,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = model.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${model.providers.size} fornitori disponibili",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (fastest != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Più veloce: ${fastest.providerName} (${fastest.outputTokensPerSec.toInt()} tok/s)",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }
            if (cheapest != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Più economico: ${cheapest.providerName} (${ScoringEngine.formatPrice(cheapest.blendedPricePer1M)}/1M)",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Vedi scheda completa →",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                textAlign = TextAlign.Start
            )
        }
    }
}

private fun shortLabel(name: String): String {
    return name
        .replace("Claude ", "")
        .replace("Gemini ", "Gem ")
        .replace("DeepSeek ", "DS ")
}

@Composable
private fun CompareModeBar(
    compareMode: Int,
    onChangeCompareMode: (Int) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = compareMode == 0,
            onClick = { onChangeCompareMode(0) },
            leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("1v1", fontWeight = if (compareMode == 0) FontWeight.Bold else FontWeight.Medium) }
        )
        FilterChip(
            selected = compareMode == 1,
            onClick = { onChangeCompareMode(1) },
            leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Multi (2–5)", fontWeight = if (compareMode == 1) FontWeight.Bold else FontWeight.Medium) }
        )
    }
}

@Composable
private fun MultiModelCompareContent(
    state: ModelCheckUiState,
    onChangeCompareMode: (Int) -> Unit,
    onSelectDomain: (DomainSection) -> Unit,
    onAddMultiModel: (String) -> Unit,
    onRemoveMultiModel: (String) -> Unit,
    onSetMultiModels: (List<String>) -> Unit,
    onOpenBenchmarkSheet: () -> Unit,
    onInspectModel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDomain = state.scoringConfig.activeDomain
    val selected = state.multiCompareRanked
    val selectedIds = selected.map { it.model.id }.toSet()
    val availableToAdd = remember(state.allModels, selectedIds) {
        state.allModels.filter { it.id !in selectedIds }.sortedBy { it.name }
    }
    val activeBenchmarks = remember(state.benchmarks, state.scoringConfig.selectedBenchmarkIds, state.allModels) {
        state.benchmarks.filter { src ->
            src.id in state.scoringConfig.selectedBenchmarkIds &&
                state.allModels.any { it.scores[src.id] != null }
        }
    }
    var showAddMenu by remember { mutableStateOf(false) }

    val topFrontierIds = remember(state.rankedModels) {
        state.rankedModels.sortedByDescending { it.performanceScore }.take(4).map { it.model.id }
    }
    val topFlashIds = remember(state.allModels, state.openWeightsAllRanked) {
        state.allModels.filter { it.isFlashTier }.take(4).map { it.id }
    }
    val openCompactIds = remember(state.openWeightsAllRanked) {
        state.openWeightsAllRanked.filter { it.model.sizeBucket == OpenWeightSizeBucket.COMPACT }.take(5).map { it.model.id }
    }
    val openFrontierIds = remember(state.openWeightsAllRanked) {
        state.openWeightsAllRanked.filter { it.model.sizeBucket == OpenWeightSizeBucket.FRONTIER }.take(5).map { it.model.id }
    }

    val palette = listOf(
        Color(0xFF2563EB),
        Color(0xFFD97706),
        Color(0xFF10B981),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899)
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "multi_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Confronto",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "Confronta ${selected.size} modelli su ${activeDomain.titleIt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenBenchmarkSheet) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Filtri")
                }
            }
        }

        item(key = "multi_mode_bar") {
            CompareModeBar(compareMode = 1, onChangeCompareMode = onChangeCompareMode)
        }

        item(key = "multi_domains") {
            DomainSectionBar(activeDomain = activeDomain, onSelectDomain = onSelectDomain)
        }

        // Quick preset groups
        item(key = "multi_presets") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (topFrontierIds.size >= 2) {
                    item {
                        AssistChip(
                            onClick = { onSetMultiModels(topFrontierIds) },
                            label = { Text("Top 4 Frontier") }
                        )
                    }
                }
                if (topFlashIds.size >= 2) {
                    item {
                        AssistChip(
                            onClick = { onSetMultiModels(topFlashIds) },
                            label = { Text("Top 4 Flash") }
                        )
                    }
                }
                if (openCompactIds.size >= 2) {
                    item {
                        AssistChip(
                            onClick = { onSetMultiModels(openCompactIds) },
                            label = { Text("Open ≤ 40B") }
                        )
                    }
                }
                if (openFrontierIds.size >= 2) {
                    item {
                        AssistChip(
                            onClick = { onSetMultiModels(openFrontierIds) },
                            label = { Text("Open > 500B") }
                        )
                    }
                }
            }
        }

        // Selected model chips + add dropdown
        item(key = "multi_selector") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "MODELLI SELEZIONATI (${selected.size}/5)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        items(selected.indices.toList()) { idx ->
                            val rm = selected[idx]
                            val dotColor = palette[idx % palette.size]
                            InputChip(
                                selected = true,
                                onClick = { onInspectModel(rm.model.id) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                },
                                trailingIcon = if (selected.size > 2) {
                                    {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Rimuovi",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { onRemoveMultiModel(rm.model.id) }
                                        )
                                    }
                                } else null,
                                label = { Text(shortLabel(rm.model.name), maxLines = 1) }
                            )
                        }
                        if (selected.size < 5 && availableToAdd.isNotEmpty()) {
                            item {
                                Box {
                                    AssistChip(
                                        onClick = { showAddMenu = true },
                                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Aggiungi") }
                                    )
                                    DropdownMenu(
                                        expanded = showAddMenu,
                                        onDismissRequest = { showAddMenu = false }
                                    ) {
                                        availableToAdd.forEach { m ->
                                            DropdownMenuItem(
                                                text = {
                                                    val sizeTxt = m.sizeBadge?.let { " · $it" }.orEmpty()
                                                    Text("${m.name} (${m.creator}$sizeTxt)")
                                                },
                                                onClick = {
                                                    onAddMultiModel(m.id)
                                                    showAddMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Overlaid Multi-Model Capability Radar
        item(key = "multi_radar") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Radar Prestazioni Pure",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "6 domini indipendenti sovrapposti (zero prezzo o velocità)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MultiModelRadarChart(models = selected)
                }
            }
        }

        // Side-by-side Comparison Matrix
        item(key = "multi_matrix") {
            val scrollState = rememberScrollState()
            val labelColWidth = 112.dp
            val modelColWidth = 96.dp

            val bestPerf = selected.maxOfOrNull { it.performanceScore } ?: 0.0
            val bestVal = selected.maxOfOrNull { it.valueScore } ?: 0.0
            val bestPrice = selected.minOfOrNull { it.effectiveBlendedPricePer1M } ?: 0.0
            val bestSpeed = selected.maxOfOrNull { it.model.outputTokensPerSec } ?: 0.0
            val bestCtx = selected.maxOfOrNull { it.model.contextWindowTokens } ?: 0

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(vertical = 14.dp)) {
                    Text(
                        text = "Matrice di confronto",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Text(
                        text = "Scorri orizzontalmente · il migliore di ogni riga è evidenziato",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState)
                            .padding(horizontal = 12.dp)
                    ) {
                        // Header row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "METRICA",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(labelColWidth)
                            )
                            selected.forEachIndexed { idx, rm ->
                                Column(
                                    modifier = Modifier
                                        .width(modelColWidth)
                                        .clickable { onInspectModel(rm.model.id) },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(palette[idx % palette.size])
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = shortLabel(rm.model.name),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    rm.model.sizeBadge?.let {
                                        Text(
                                            text = it,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        @Composable
                        fun MatrixRow(
                            label: String,
                            cells: List<Pair<String, Boolean>>
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(labelColWidth)
                                )
                                cells.forEach { (text, isBest) ->
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (isBest) FontWeight.ExtraBold else FontWeight.Normal
                                        ),
                                        color = if (isBest) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(modelColWidth)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }

                        MatrixRow(
                            label = "Prestazioni",
                            cells = selected.map { rm ->
                                String.format(Locale.US, "%.1f", rm.performanceScore) to (rm.performanceScore >= bestPerf - 0.05)
                            }
                        )
                        MatrixRow(
                            label = "Qualità/Prezzo",
                            cells = selected.map { rm ->
                                String.format(Locale.US, "%.1f", rm.valueScore) to (rm.valueScore >= bestVal - 0.05)
                            }
                        )
                        MatrixRow(
                            label = "Prezzo / 1M",
                            cells = selected.map { rm ->
                                ScoringEngine.formatPrice(rm.effectiveBlendedPricePer1M) to (rm.effectiveBlendedPricePer1M <= bestPrice + 0.01)
                            }
                        )
                        MatrixRow(
                            label = "Velocità",
                            cells = selected.map { rm ->
                                "${rm.model.outputTokensPerSec.toInt()} t/s" to (rm.model.outputTokensPerSec >= bestSpeed - 1.0 && bestSpeed > 0.0)
                            }
                        )
                        MatrixRow(
                            label = "Contesto",
                            cells = selected.map { rm ->
                                ScoringEngine.formatContext(rm.model.contextWindowTokens) to (rm.model.contextWindowTokens == bestCtx && bestCtx > 0)
                            }
                        )
                        MatrixRow(
                            label = "Copertura",
                            cells = selected.map { rm ->
                                "${rm.coveredBenchmarks}/${rm.totalSelectedBenchmarks}" to false
                            }
                        )
                        MatrixRow(
                            label = "Effort",
                            cells = selected.map { rm ->
                                val best = rm.effortProfile?.level ?: "default"
                                val count = rm.model.reasoningLevels.size
                                val label = if (count >= 2) "$best ($count liv.)" else best
                                label to false
                            }
                        )

                        activeBenchmarks.forEach { src ->
                            val vals = selected.map { it.model.scores[src.id] }
                            val best = vals.filterNotNull().maxOrNull()
                            MatrixRow(
                                label = src.shortName,
                                cells = vals.map { v ->
                                    ScoringEngine.formatBenchmarkVal(v, src.unit) to (v != null && best != null && v >= best - 0.05)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
