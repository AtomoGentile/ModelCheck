package com.modelcheck.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.RankingViewMode
import com.modelcheck.app.model.SortOption
import com.modelcheck.app.ui.components.DomainSectionBar
import com.modelcheck.app.ui.components.EditorialVerdictCard
import com.modelcheck.app.ui.components.ParetoFrontierChart
import com.modelcheck.app.ui.components.PerformanceLeaderboardChart
import com.modelcheck.app.ui.components.RankedModelCard
import com.modelcheck.app.viewmodel.ModelCheckUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(
    state: ModelCheckUiState,
    onSelectDomain: (DomainSection) -> Unit,
    onSelectViewMode: (RankingViewMode) -> Unit,
    onToggleFlashOnly: () -> Unit,
    onToggleOpenWeights: () -> Unit,
    onToggleCreator: (String) -> Unit,
    onToggleExpandReasoning: () -> Unit,
    onOpenBenchmarkSheet: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleCharts: () -> Unit,
    onSyncLive: () -> Unit,
    onRefreshAiNarrative: () -> Unit,
    onModelClick: (String) -> Unit,
    onCompareModel: (String) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    val config = state.scoringConfig
    val viewMode = config.rankingViewMode
    val activeDomain = config.activeDomain

    var activeChartTab by remember { mutableIntStateOf(0) }
    LaunchedEffect(viewMode) {
        activeChartTab = if (viewMode == RankingViewMode.VALUE) 1 else 0
    }

    val googleOnly = config.selectedCreators.size == 1 && "Google" in config.selectedCreators

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Clean, minimal Header
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ModelCheck",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "${state.syncState.lastSyncLabel} · ${state.rankedModels.size} ${if (config.expandReasoningLevels) "configurazioni" else "modelli"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    IconButton(onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded && config.searchQuery.isNotEmpty()) onSearchChange("")
                    }) {
                        Icon(
                            imageVector = if (searchExpanded || config.searchQuery.isNotEmpty()) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Cerca modelli",
                            tint = if (config.searchQuery.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenBenchmarkSheet,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${config.selectedBenchmarkIds.size}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    IconButton(
                        onClick = onSyncLive,
                        enabled = !state.syncState.isSyncing
                    ) {
                        if (state.syncState.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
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

        // Expandable Search Bar (hidden until tapped for a cleaner view)
        item(key = "search_bar") {
            AnimatedVisibility(
                visible = searchExpanded || config.searchQuery.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                OutlinedTextField(
                    value = config.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Cerca modello, lab o provider...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (config.searchQuery.isNotEmpty()) {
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
            }
        }

        // 2. Domain Sections
        item(key = "domain_sections") {
            DomainSectionBar(
                activeDomain = activeDomain,
                onSelectDomain = onSelectDomain
            )
        }

        // 3. Mode Switch: Prestazioni | Qualità / Prezzo | Velocità
        item(key = "mode_switcher") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                RankingViewMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = viewMode == mode,
                        onClick = { onSelectViewMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = RankingViewMode.entries.size
                        ),
                        label = {
                            Text(
                                text = mode.titleIt,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (viewMode == mode) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    )
                }
            }
        }

        // 4. Compact Action & Quick Filter Row (Reasoning Levels + Flash + Google + Open + Charts + Sort)
        item(key = "quick_filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "chip_efforts") {
                    FilterChip(
                        selected = config.expandReasoningLevels,
                        onClick = onToggleExpandReasoning,
                        enabled = activeDomain == DomainSection.OVERALL,
                        label = { Text(if (config.expandReasoningLevels) "Tutti i livelli" else "Livelli") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                item(key = "chip_flash") {
                    FilterChip(
                        selected = config.flashOnly,
                        onClick = onToggleFlashOnly,
                        label = { Text("Flash & Lite") }
                    )
                }
                item(key = "chip_google") {
                    FilterChip(
                        selected = googleOnly,
                        onClick = { onToggleCreator("Google") },
                        label = { Text("Google") }
                    )
                }
                item(key = "chip_open") {
                    FilterChip(
                        selected = config.openWeightsOnly,
                        onClick = onToggleOpenWeights,
                        label = { Text("Open") }
                    )
                }
                item(key = "chip_charts") {
                    FilterChip(
                        selected = state.showCharts,
                        onClick = onToggleCharts,
                        label = { Text("Grafici") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                item(key = "chip_sort") {
                    Box {
                        AssistChip(
                            onClick = { sortMenuOpen = true },
                            label = { Text(config.effectiveSortOption.labelIt) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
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

        // Optional Collapsible Charts & Editorial Summary (collapsed by default so leaderboard is immediately visible!)
        if (state.showCharts && state.rankedModels.size >= 3) {
            item(key = "dual_charts_card") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = activeChartTab == 0,
                                onClick = { activeChartTab = 0 },
                                label = { Text("Top 7") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                            FilterChip(
                                selected = activeChartTab == 1,
                                onClick = { activeChartTab = 1 },
                                label = { Text("Pareto $/Prest.") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Savings, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        AnimatedContent(
                            targetState = activeChartTab,
                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                            label = "chart_tab_switch"
                        ) { tab ->
                            if (tab == 0) {
                                PerformanceLeaderboardChart(
                                    rankedModels = state.rankedModels,
                                    onModelSelected = onModelClick
                                )
                            } else {
                                ParetoFrontierChart(
                                    rankedModels = state.rankedModels,
                                    onModelSelected = onModelClick
                                )
                            }
                        }
                    }
                }
            }

            item(key = "editorial") {
                EditorialVerdictCard(
                    title = "Sintesi · ${activeDomain.titleIt}",
                    commentary = state.leaderboardCommentary,
                    configuredProvider = state.settings.aiProviderType,
                    onRequestAiDeepDive = onRefreshAiNarrative
                )
            }
        }

        // Subtle Column Legend Row
        if (state.rankedModels.isNotEmpty()) {
            item(key = "list_legend") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (config.expandReasoningLevels) {
                            "MODELLO · LIVELLO RAGIONAMENTO"
                        } else {
                            "MODELLO · TOCCA PER LIVELLI & BENCHMARK"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = when (viewMode) {
                            RankingViewMode.PERFORMANCE -> "PUNTEGGIO"
                            RankingViewMode.VALUE -> "VALORE"
                            RankingViewMode.SPEED -> "TOK/S"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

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
                        Text(text = "Nessun modello trovato", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Prova ad azzerare i filtri o cambiare sezione.",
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

        // 5. Leaderboard immediately visible above the fold!
        items(
            items = state.rankedModels,
            key = { it.entryKey }
        ) { ranked ->
            RankedModelCard(
                item = ranked,
                viewMode = viewMode,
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
