package com.modelcheck.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.OpenWeightSizeBucket
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.RankingViewMode
import com.modelcheck.app.ui.components.CreatorAvatar
import com.modelcheck.app.ui.components.DomainSectionBar
import com.modelcheck.app.ui.components.MiniBadge
import com.modelcheck.app.viewmodel.ModelCheckUiState
import java.util.Locale

@Composable
fun OpenWeightsScreen(
    state: ModelCheckUiState,
    onSelectDomain: (DomainSection) -> Unit,
    onSelectViewMode: (RankingViewMode) -> Unit,
    onSelectBucket: (OpenWeightSizeBucket) -> Unit,
    onModelClick: (String) -> Unit,
    onCompareGroup: (List<String>) -> Unit,
    onOpenAddModel: () -> Unit,
    onDeleteCustomModel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDomain = state.scoringConfig.activeDomain
    val activeMode = state.scoringConfig.rankingViewMode
    val selectedBucket = state.openWeightBucket
    val allOpenRanked = state.openWeightsAllRanked

    val bucketCounts = remember(allOpenRanked) {
        val counts = mutableMapOf<OpenWeightSizeBucket, Int>()
        counts[OpenWeightSizeBucket.ALL] = allOpenRanked.size
        for (rm in allOpenRanked) {
            val b = rm.model.sizeBucket
            counts[b] = (counts[b] ?: 0) + 1
        }
        counts
    }

    val visibleModels = remember(allOpenRanked, selectedBucket, activeMode) {
        val filtered = if (selectedBucket == OpenWeightSizeBucket.ALL) {
            allOpenRanked
        } else {
            allOpenRanked.filter { it.model.sizeBucket == selectedBucket }
        }
        val sorted = when (activeMode) {
            RankingViewMode.PERFORMANCE -> filtered.sortedByDescending { it.performanceScore }
            RankingViewMode.VALUE -> filtered.sortedByDescending { it.valueScore }
            RankingViewMode.SPEED -> filtered.sortedByDescending { it.model.outputTokensPerSec }
        }
        sorted.mapIndexed { idx, rm -> rm.copy(rank = idx + 1) }
    }

    val maxScore = remember(visibleModels, activeMode) {
        visibleModels.maxOfOrNull { it.scoreFor(activeMode) }?.coerceAtLeast(1.0) ?: 100.0
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ow_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Open Weights",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "${allOpenRanked.size} modelli a pesi aperti per taglia",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(onClick = onOpenAddModel) {
                        Icon(Icons.Rounded.Add, contentDescription = "Aggiungi modello")
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Memory,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${allOpenRanked.size} open",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Domain bar
        item(key = "ow_domains") {
            DomainSectionBar(
                activeDomain = activeDomain,
                onSelectDomain = onSelectDomain
            )
        }

        // Ranking View Mode (Prestazioni / Qualità-Prezzo / Velocità)
        item(key = "ow_view_modes") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RankingViewMode.entries) { mode ->
                    val selected = mode == activeMode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectViewMode(mode) },
                        label = {
                            Text(
                                text = mode.titleIt,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }
        }

        // Size bucket chips
        item(key = "ow_buckets") {
            val bucketsToShow = buildList {
                addAll(OpenWeightSizeBucket.selectableBuckets)
                if ((bucketCounts[OpenWeightSizeBucket.UNKNOWN] ?: 0) > 0) {
                    add(OpenWeightSizeBucket.UNKNOWN)
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(bucketsToShow) { bucket ->
                    val count = bucketCounts[bucket] ?: 0
                    val selected = bucket == selectedBucket
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBucket(bucket) },
                        label = {
                            Text(
                                text = "${bucket.shortLabelIt} ($count)",
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    )
                }
            }
        }

        // Selected bucket summary + one-tap multi-compare action
        item(key = "ow_summary") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedBucket.labelIt,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = selectedBucket.descriptionIt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (visibleModels.size >= 2) {
                        Spacer(modifier = Modifier.width(10.dp))
                        FilledTonalButton(
                            onClick = {
                                onCompareGroup(visibleModels.take(5).map { it.model.id })
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Confronta",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        if (visibleModels.isEmpty()) {
            item(key = "ow_empty") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Nessun modello in questa fascia",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Quando verrà pubblicato un modello open-weight di questa taglia, apparirà automaticamente qui.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            itemsIndexed(
                items = visibleModels,
                key = { _, rm -> "ow_${rm.entryKey}" }
            ) { _, rm ->
                OpenWeightRankCard(
                    ranked = rm,
                    activeMode = activeMode,
                    maxScore = maxScore,
                    onClick = { onModelClick(rm.entryKey) },
                    onDeleteCustom = if (rm.model.id.startsWith("custom-")) {
                        { onDeleteCustomModel(rm.model.id) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun OpenWeightRankCard(
    ranked: RankedModel,
    activeMode: RankingViewMode,
    maxScore: Double,
    onClick: () -> Unit,
    onDeleteCustom: (() -> Unit)? = null
) {
    val model = ranked.model
    val score = ranked.scoreFor(activeMode)
    val scoreLabel = when (activeMode) {
        RankingViewMode.PERFORMANCE -> String.format(Locale.US, "%.1f", ranked.performanceScore)
        RankingViewMode.VALUE -> String.format(Locale.US, "%.1f", ranked.valueScore)
        RankingViewMode.SPEED -> "${model.outputTokensPerSec.toInt()} t/s"
    }
    val progress = (score / maxScore).toFloat().coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${ranked.rank}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (ranked.rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(34.dp)
                )
                CreatorAvatar(creator = model.creator, accentHex = model.accentHex, size = 38.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = model.creator,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        model.sizeBadge?.let { badge ->
                            MiniBadge(
                                text = badge,
                                bg = MaterialTheme.colorScheme.tertiaryContainer,
                                fg = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        ranked.effortProfile?.let { eff ->
                            MiniBadge(
                                text = eff.level,
                                bg = com.modelcheck.app.ui.components.effortBadgeBg(eff.level),
                                fg = com.modelcheck.app.ui.components.effortBadgeFg(eff.level)
                            )
                        }
                    }
                }
                if (onDeleteCustom != null) {
                    IconButton(onClick = onDeleteCustom, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Rimuovi modello personalizzato",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = scoreLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${ranked.coveredBenchmarks}/${ranked.totalSelectedBenchmarks} test",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "API: ${ScoringEngine.formatPrice(model.blendedPricePer1M)}/1M · Ctx ${ScoringEngine.formatContext(model.contextWindowTokens)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${model.outputTokensPerSec.toInt()} tok/s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
