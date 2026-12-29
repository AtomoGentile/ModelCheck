package com.modelcheck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.ui.components.AnimatedScoreGauge
import com.modelcheck.app.ui.components.CreatorAvatar
import com.modelcheck.app.ui.components.MiniBadge
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ModelDetailSheet(
    ranked: RankedModel,
    benchmarks: List<BenchmarkSource>,
    activeBenchmarkIds: Set<String>,
    onDismiss: () -> Unit,
    onLaunchDuel: (String) -> Unit,
    onToggleOpenWeights: (String, Boolean) -> Unit
) {
    val model = ranked.model
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var monthlyInputMillions by remember(model.id) { mutableFloatStateOf(15f) }
    var monthlyOutputMillions by remember(model.id) { mutableFloatStateOf(5f) }

    val estimatedCost = (monthlyInputMillions * model.inputPricePer1M) +
        (monthlyOutputMillions * model.outputPricePer1M)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CreatorAvatar(
                    creator = model.creator,
                    accentHex = model.accentHex,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = model.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        if (ranked.isExpandedEffort && ranked.effortProfile != null) {
                            MiniBadge(
                                text = ranked.effortProfile.level,
                                bg = com.modelcheck.app.ui.components.effortBadgeBg(ranked.effortProfile.level),
                                fg = com.modelcheck.app.ui.components.effortBadgeFg(ranked.effortProfile.level)
                            )
                        }
                    }
                    Text(
                        text = "${model.creator} · ${model.family} · ${model.releaseDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Dual Gauges: Pure Performance vs Qualità / Prezzo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Prestazioni", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("#${ranked.performanceRank}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
                            val coverageText = if (ranked.isExpandedEffort && ranked.effortSourceLabel != null && ranked.effortSourceScore != null) {
                                "${ranked.effortSourceLabel}: ${String.format(Locale.US, "%.1f", ranked.effortSourceScore)}"
                            } else {
                                "${ranked.coveredBenchmarks}/${ranked.totalSelectedBenchmarks} bench"
                            }
                            Text(coverageText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AnimatedScoreGauge(
                            score = ranked.performanceScore,
                            size = 64.dp,
                            strokeWidth = 6.dp,
                            label = "PURA",
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Qualità/Prezzo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text("#${ranked.valueRank}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
                            val costLabel = if (ranked.isExpandedEffort && ranked.effortProfile?.costPerTaskUsd != null && ranked.effortProfile.costPerTaskUsd > 0.0) {
                                "${ScoringEngine.formatPrice(ranked.effortProfile.costPerTaskUsd)}/task"
                            } else {
                                "${ScoringEngine.formatPrice(model.blendedPricePer1M)}/M"
                            }
                            Text(costLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        AnimatedScoreGauge(
                            score = ranked.valueScore,
                            size = 64.dp,
                            strokeWidth = 6.dp,
                            label = "VALORE",
                            accentColor = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MiniBadge(
                    text = model.bestForTag,
                    bg = MaterialTheme.colorScheme.primaryContainer,
                    fg = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (ranked.isParetoOptimal) {
                    MiniBadge(
                        text = "Frontiera di Pareto ★",
                        bg = MaterialTheme.colorScheme.secondaryContainer,
                        fg = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                MiniBadge(
                    text = if (model.openWeights) "Open Weights" else "API Proprietaria",
                    bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                    fg = MaterialTheme.colorScheme.onSurface
                )
                MiniBadge(
                    text = "Contesto ${ScoringEngine.formatContext(model.contextWindowTokens)}",
                    bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                    fg = MaterialTheme.colorScheme.onSurface
                )
                if (model.multimodal) {
                    MiniBadge(
                        text = "Multimodale",
                        bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                        fg = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = model.taglineIt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (model.statusNoteIt != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = model.statusNoteIt,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Manual Open Weights / Closed switch (persisted across syncs & restarts)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Open Weights (pesi aperti)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (model.openWeights) {
                                "Visibile nella scheda Open e nei filtri Open Weights"
                            } else {
                                "Classificato come Proprietario (Closed)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = model.openWeights,
                        onCheckedChange = { checked -> onToggleOpenWeights(model.id, checked) }
                    )
                }
            }

            // Reasoning Effort Levels Comparison Card (strictly single-source consistent scale!)
            if (model.reasoningLevels.isNotEmpty()) {
                val levels = model.reasoningLevels
                val consistentSeries = ScoringEngine.selectConsistentEffortSeries(model)
                val useAaUniform = consistentSeries?.sourceId == "aa_intel" ||
                    (consistentSeries == null && levels.any { it.aaIndexV51 != null })
                val maxLvlScore = levels.mapNotNull {
                    if (useAaUniform) it.aaIndexV51 else it.benchLeaderIndex
                }.maxOrNull()?.coerceAtLeast(1.0) ?: 100.0

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Livelli di Ragionamento (${levels.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = when {
                                    consistentSeries?.sourceId == "aa_intel" ->
                                        "Scala uniforme: AA Intelligence Index v5.1 (stessi 9 test per ogni livello)"
                                    consistentSeries?.sourceId == "benchleader" ->
                                        "Scala uniforme: BenchLeader Index (confronto diretto tra livelli)"
                                    levels.any { it.aaIndexV51 != null || it.benchLeaderIndex != null } ->
                                        "Punteggio verificato solo sul livello principale"
                                    else ->
                                        "Livelli supportati via API (benchmark singoli non ancora pubblicati)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        levels.forEach { lvl ->
                            val primaryMetric = if (useAaUniform) lvl.aaIndexV51 else lvl.benchLeaderIndex
                            val isSelectedLevel = ranked.isExpandedEffort && ranked.effortProfile?.level == lvl.level
                            val metricLabel = when {
                                useAaUniform && lvl.aaIndexV51 != null ->
                                    "AA v5.1 ${String.format(Locale.US, "%.1f", lvl.aaIndexV51)}"
                                useAaUniform ->
                                    "N/D"
                                lvl.benchLeaderIndex != null ->
                                    "BL ${String.format(Locale.US, "%.1f", lvl.benchLeaderIndex)}"
                                else -> "Supportato"
                            }
                            val subParts = buildList {
                                if (lvl.costPerTaskUsd != null) {
                                    val formatted = if (lvl.costPerTaskUsd == 0.0) "$0.00" else ScoringEngine.formatPrice(lvl.costPerTaskUsd)
                                    add("$formatted/task")
                                }
                                if (lvl.tokensPerTaskK != null) add("${lvl.tokensPerTaskK.toInt()}k tok")
                                if (lvl.timePerTaskMinutes != null) add("${String.format(Locale.US, "%.1f", lvl.timePerTaskMinutes)} min")
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        MiniBadge(
                                            text = lvl.level,
                                            bg = com.modelcheck.app.ui.components.effortBadgeBg(lvl.level),
                                            fg = com.modelcheck.app.ui.components.effortBadgeFg(lvl.level)
                                        )
                                        Text(
                                            text = lvl.labelIt,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (lvl.isBest || isSelectedLevel) FontWeight.Bold else FontWeight.Medium
                                            )
                                        )
                                        if (isSelectedLevel) {
                                            Text(
                                                text = "selezionato",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        } else if (lvl.isDefault) {
                                            Text(
                                                text = "default",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = metricLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (lvl.isBest || isSelectedLevel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (primaryMetric != null) {
                                    LinearProgressIndicator(
                                        progress = { (primaryMetric / maxLvlScore).toFloat().coerceIn(0.08f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(99.dp)),
                                        color = if (lvl.isBest || isSelectedLevel) Color(model.accentHex) else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        strokeCap = StrokeCap.Round
                                    )
                                }

                                if (subParts.isNotEmpty()) {
                                    Text(
                                        text = subParts.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Key telemetry strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryTile(
                    title = "Input / Output",
                    value = "${ScoringEngine.formatPrice(model.inputPricePer1M)} / ${ScoringEngine.formatPrice(model.outputPricePer1M)}",
                    subtitle = "per 1M token",
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    title = "Velocità",
                    value = "${model.outputTokensPerSec.toInt()} tok/s",
                    subtitle = "TTFT ${String.format(Locale.US, "%.2fs", model.ttftSeconds)}",
                    modifier = Modifier.weight(1f)
                )
            }

            // Benchmarks breakdown (verified first, unpublished grouped cleanly below)
            val measuredSources = benchmarks.filter { model.scores[it.id] != null }
            val unmeasuredSources = benchmarks.filter { model.scores[it.id] == null }
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Punteggi Verificati (${measuredSources.size}/${benchmarks.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    measuredSources.forEach { source ->
                        val raw = model.scores[source.id]!!
                        val norm = ScoringEngine.normalizeBenchmarkScore(raw, source)
                        val isActive = source.id in activeBenchmarkIds
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = source.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = ScoringEngine.formatBenchmarkVal(raw, source.unit),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (norm / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = if (isActive) Color(model.accentHex) else MaterialTheme.colorScheme.outline,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }

                    if (unmeasuredSources.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        Text(
                            text = "Non pubblicati (N/D): ${unmeasuredSources.joinToString(", ") { it.shortName }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Interactive Cost Calculator
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Simulatore Costo Mensile",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Stima la spesa API reale sul tuo volume",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "$%.2f/mese", estimatedCost),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Token Input: ${monthlyInputMillions.toInt()}M / mese",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = monthlyInputMillions,
                        onValueChange = { monthlyInputMillions = it },
                        valueRange = 1f..100f
                    )
                    Text(
                        text = "Token Output: ${monthlyOutputMillions.toInt()}M / mese",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = monthlyOutputMillions,
                        onValueChange = { monthlyOutputMillions = it },
                        valueRange = 1f..50f
                    )
                }
            }

            // Providers matrix
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Fornitori & Endpoint (${model.providers.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    model.providers.forEachIndexed { idx, ep ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ep.providerName,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (ep.badge != null) {
                                        MiniBadge(
                                            text = ep.badge,
                                            bg = MaterialTheme.colorScheme.primaryContainer,
                                            fg = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Text(
                                    text = "In ${ScoringEngine.formatPrice(ep.inputPricePer1M)} · Out ${ScoringEngine.formatPrice(ep.outputPricePer1M)} / 1M",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${ep.outputTokensPerSec.toInt()} tok/s",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "TTFT ${String.format(Locale.US, "%.2fs", ep.ttftSeconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < model.providers.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }

            // Strengths & Caveats
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Punti di Forza", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                    model.strengthsIt.forEach { s ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = s, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Compromessi", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                    model.caveatsIt.forEach { c ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = c, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Button(
                onClick = { onLaunchDuel(model.id) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Confronta ${model.name} in 1v1", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
