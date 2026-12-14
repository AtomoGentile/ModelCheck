package com.modelcheck.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.PresetProfile
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.SortOption
import com.modelcheck.app.ui.components.AnimatedScoreGauge
import com.modelcheck.app.ui.components.EditorialVerdictCard
import com.modelcheck.app.ui.components.MiniBadge
import com.modelcheck.app.ui.components.ParetoFrontierChart
import com.modelcheck.app.ui.components.RankedModelCard
import com.modelcheck.app.viewmodel.ModelCheckUiState

@Composable
fun LeaderboardScreen(
    state: ModelCheckUiState,
    onApplyPreset: (PresetProfile) -> Unit,
    onOpenBenchmarkSheet: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onTogglePareto: () -> Unit,
    onSyncLive: () -> Unit,
    onRefreshAiNarrative: () -> Unit,
    onModelClick: (String) -> Unit,
    onCompareModel: (String) -> Unit,
    onCompareTopTwo: (String, String) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuOpen by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row: App title + Benchmark Selector pill + Notifications + Live Sync
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ModelCheck",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = state.syncState.lastSyncLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenBenchmarkSheet,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${state.scoringConfig.selectedBenchmarkIds.size}/${state.benchmarks.size}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    val notifOn = state.settings.notifications.enabled
                    IconButton(onClick = onOpenNotifications) {
                        Icon(
                            imageVector = if (notifOn) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                            contentDescription = "Notifiche personalizzate",
                            tint = if (notifOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onSyncLive,
                        enabled = !state.syncState.isSyncing
                    ) {
                        if (state.syncState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Aggiorna dati live"
                            )
                        }
                    }
                }
            }
        }

        // Preset Profile Pills
        item(key = "presets") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PresetProfile.entries, key = { it.id }) { preset ->
                    val isSelected = state.scoringConfig.activePreset == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = { onApplyPreset(preset) },
                        label = { Text(preset.titleIt) }
                    )
                }
            }
        }

        // Hero #1 Champion Verdict Card
        val top1 = state.rankedModels.firstOrNull()
        val top2 = state.rankedModels.getOrNull(1)
        if (top1 != null) {
            item(key = "hero_winner") {
                HeroWinnerCard(
                    winner = top1,
                    runnerUp = top2,
                    activeBenchCount = state.scoringConfig.selectedBenchmarkIds.size,
                    onInspect = { onModelClick(top1.model.id) },
                    onCompareTopTwo = {
                        if (top2 != null) onCompareTopTwo(top1.model.id, top2.model.id)
                    }
                )
            }
        }

        // Accompanying Editorial Text Card
        item(key = "editorial") {
            EditorialVerdictCard(
                title = "Analisi & Verdetto Classifica",
                commentary = state.leaderboardCommentary,
                configuredProvider = state.settings.aiProviderType,
                onRequestAiDeepDive = onRefreshAiNarrative
            )
        }

        // Collapsible Pareto Frontier Card (Quality vs Cost & Speed)
        if (state.rankedModels.size >= 3) {
            item(key = "pareto_card") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Insights,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Mappa Intelligenza vs Costo",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Dimensione bolla = velocità · Tocca un punto",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = onTogglePareto) {
                                Icon(
                                    imageVector = if (state.showParetoChart) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Espandi o riduci grafico"
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = state.showParetoChart,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                ParetoFrontierChart(
                                    rankedModels = state.rankedModels,
                                    onModelSelected = onModelClick
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search + Sort bar
        item(key = "search_sort") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.scoringConfig.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Cerca modello, lab o fornitore (es. Groq, Bedrock)...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.scoringConfig.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancella")
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.rankedModels.size} modelli classificati",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Box {
                        AssistChip(
                            onClick = { sortMenuOpen = true },
                            label = { Text(state.scoringConfig.sortOption.labelIt) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Sort,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.labelIt) },
                                    onClick = {
                                        onSortChange(option)
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Empty state if filters hide all models
        if (state.rankedModels.isEmpty()) {
            item(key = "empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Nessun modello trovato",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "I filtri attuali su prezzo, velocità o creatori non corrispondono ad alcun modello.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(onClick = onClearFilters) {
                            Text("Ripristina filtri")
                        }
                    }
                }
            }
        }

        // Smoothly animated Ranked Model Rows
        items(
            items = state.rankedModels,
            key = { it.model.id }
        ) { ranked ->
            RankedModelCard(
                item = ranked,
                onClick = { onModelClick(ranked.model.id) },
                onCompareClick = { onCompareModel(ranked.model.id) },
                modifier = Modifier.animateItem(
                    placementSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            )
        }
    }
}

@Composable
private fun HeroWinnerCard(
    winner: RankedModel,
    runnerUp: RankedModel?,
    activeBenchCount: Int,
    onInspect: () -> Unit,
    onCompareTopTwo: () -> Unit
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
    )

    Surface(
        onClick = onInspect,
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(18.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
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
                            text = "MIGLIOR MODELLO ATTUALE",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    MiniBadge(
                        text = "$activeBenchCount valutatori",
                        bg = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                        fg = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = winner.model.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${winner.model.creator} · ${winner.model.releaseDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = winner.model.taglineIt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniBadge(
                                text = "${ScoringEngine.formatPrice(winner.model.blendedPricePer1M)}/1M",
                                bg = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                fg = MaterialTheme.colorScheme.onSurface
                            )
                            MiniBadge(
                                text = "${winner.model.outputTokensPerSec.toInt()} tok/s",
                                bg = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                fg = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    AnimatedScoreGauge(
                        score = winner.compositeScore,
                        size = 94.dp,
                        strokeWidth = 9.dp,
                        label = "MODELCHECK"
                    )
                }

                if (runnerUp != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = onCompareTopTwo,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CompareArrows,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sfida 1v1: ${winner.model.name} vs ${runnerUp.model.name}")
                    }
                }
            }
        }
    }
}
