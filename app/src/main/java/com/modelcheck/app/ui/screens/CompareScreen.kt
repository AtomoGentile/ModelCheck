package com.modelcheck.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.modelcheck.app.ui.components.CreatorAvatar
import com.modelcheck.app.ui.components.DuelRadarChart
import com.modelcheck.app.ui.components.EditorialVerdictCard
import com.modelcheck.app.ui.components.MiniBadge
import com.modelcheck.app.ui.components.TugOfWarMetricRow
import com.modelcheck.app.viewmodel.ModelCheckUiState
import java.util.Locale

@Composable
fun CompareScreen(
    state: ModelCheckUiState,
    onSelectModelA: (String) -> Unit,
    onSelectModelB: (String) -> Unit,
    onSwap: () -> Unit,
    onSetMatchup: (String, String) -> Unit,
    onOpenBenchmarkSheet: () -> Unit,
    onRefreshDuelNarrative: () -> Unit,
    onInspectModel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val comparison = state.comparison ?: return
    val modelA = comparison.rankedA.model
    val modelB = comparison.rankedB.model

    var swapRotationTarget by remember { mutableFloatStateOf(0f) }
    val swapRotation by animateFloatAsState(
        targetValue = swapRotationTarget,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "swap_rot"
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
                        text = "Confronto 1v1",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "Testa a testa su ${state.scoringConfig.selectedBenchmarkIds.size} benchmark + costi e velocità",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenBenchmarkSheet) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Benchmark")
                }
            }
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

        // Scoreboard Verdict Banner
        item(key = "scoreboard") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f", comparison.rankedA.compositeScore),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${comparison.roundsWonA} round vinti",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val badgeText = when (comparison.overallWinnerSide) {
                                -1 -> "Vince A"
                                1 -> "Vince B"
                                else -> "Pareggio"
                            }
                            MiniBadge(
                                text = badgeText,
                                bg = MaterialTheme.colorScheme.primaryContainer,
                                fg = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${comparison.roundsWonA} — ${comparison.roundsWonB}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f", comparison.rankedB.compositeScore),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = "${comparison.roundsWonB} round vinti",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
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
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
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

        // Editorial AI Verdict for 1v1
        item(key = "duel_editorial") {
            EditorialVerdictCard(
                title = "Verdetto 1v1",
                commentary = state.duelCommentary,
                configuredProvider = state.settings.aiProviderType,
                onRequestAiDeepDive = onRefreshDuelNarrative
            )
        }

        // 6-Axis Radar Chart
        item(key = "radar_card") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Profilo Multidimensionale",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Confronto visivo tra intelligenza, lavoro reale, coding, velocità e convenienza",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DuelRadarChart(
                        rankedA = comparison.rankedA,
                        rankedB = comparison.rankedB
                    )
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
                            text = "Benchmark Selezionati",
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
