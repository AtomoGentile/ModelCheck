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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.RankingViewMode
import com.modelcheck.app.model.SortOption
import com.modelcheck.app.ui.components.AnimatedScoreGauge
import com.modelcheck.app.ui.components.DomainSectionBar
import com.modelcheck.app.ui.components.EditorialVerdictCard
import com.modelcheck.app.ui.components.MiniBadge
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
    onOpenBenchmarkSheet: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleCharts: () -> Unit,
    onSyncLive: () -> Unit,
    onRefreshAiNarrative: () -> Unit,
    onModelClick: (String) -> Unit,
    onCompareModel: (String) -> Unit,
    onCompareTopTwo: (String, String) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    val viewMode = state.scoringConfig.rankingViewMode
    val activeDomain = state.scoringConfig.activeDomain

    // 0 = Pure Performance Chart, 1 = Qualità / Prezzo Pareto Chart
    var activeChartTab by remember { mutableIntStateOf(0) }
    LaunchedEffect(viewMode) {
        activeChartTab = if (viewMode == RankingViewMode.VALUE) 1 else 0
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row: Brand + Benchmark Count + Notifications + Sync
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
                            text = "${state.scoringConfig.selectedBenchmarkIds.size}",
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

        // Domain Sections mirroring official benchmark sites (Generale, Coding, Ragionamento, Scienza, Enterprise, Chat)
        item(key = "domain_sections") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DomainSectionBar(
                    activeDomain = activeDomain,
                    onSelectDomain = onSelectDomain
                )
                Text(
                    text = activeDomain.siteMappingIt,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }

        // Expressive M3 Segmented Mode Switch: Prestazioni Pure | Qualità / Prezzo | Velocità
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

        // Hero Champion Card with smooth animated transitions between modes/domains
        val top1 = state.rankedModels.firstOrNull()
        val top2 = state.rankedModels.getOrNull(1)
        if (top1 != null) {
            item(key = "hero_winner") {
                AnimatedContent(
                    targetState = Triple(top1, viewMode, activeDomain),
                    transitionSpec = {
                        (fadeIn(tween(260)) + slideInVertically { it / 12 }) togetherWith
                            (fadeOut(tween(180)) + slideOutVertically { -it / 12 })
                    },
                    label = "hero_transition"
                ) { (winner, mode, domain) ->
                    HeroWinnerCard(
                        winner = winner,
                        runnerUp = top2,
                        viewMode = mode,
                        domain = domain,
                        onInspect = { onModelClick(winner.model.id) },
                        onCompareTopTwo = {
                            if (top2 != null) onCompareTopTwo(winner.model.id, top2.model.id)
                        }
                    )
                }
            }
        }

        // Editorial AI Verdict Card
        item(key = "editorial") {
            EditorialVerdictCard(
                title = "Analisi · ${activeDomain.titleIt} (${viewMode.titleIt})",
                commentary = state.leaderboardCommentary,
                configuredProvider = state.settings.aiProviderType,
                onRequestAiDeepDive = onRefreshAiNarrative
            )
        }

        // Dual Charts Card: Chart 1 (Prestazioni Pure Top 7) + Chart 2 (Qualità vs Prezzo Pareto)
        if (state.rankedModels.size >= 3) {
            item(key = "dual_charts_card") {
                Card(
                    shape = RoundedCornerShape(24.dp),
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
                                    imageVector = if (activeChartTab == 0) Icons.Rounded.BarChart else Icons.Rounded.Insights,
                                    contentDescription = null,
                                    tint = if (activeChartTab == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (activeChartTab == 0) {
                                            "Grafico Prestazioni (${activeDomain.titleIt})"
                                        } else {
                                            "Grafico Qualità vs Prezzo (Pareto)"
                                        },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (activeChartTab == 0) {
                                            "Classifica pura senza interferenza di costo · Tocca una barra"
                                        } else {
                                            "Prestazioni vs costo log $/1M · Dimensione bolla = velocità"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = onToggleCharts) {
                                Icon(
                                    imageVector = if (state.showCharts) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Espandi o riduci grafici"
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = state.showCharts,
                            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = activeChartTab == 0,
                                        onClick = { activeChartTab = 0 },
                                        label = { Text("Prestazioni (Top 7)") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    )
                                    FilterChip(
                                        selected = activeChartTab == 1,
                                        onClick = { activeChartTab = 1 },
                                        label = { Text("Qualità / Prezzo") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Savings, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                AnimatedContent(
                                    targetState = activeChartTab,
                                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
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
                        text = "${state.rankedModels.size} modelli valutati in ${activeDomain.titleIt}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Box {
                        AssistChip(
                            onClick = { sortMenuOpen = true },
                            label = { Text(state.scoringConfig.effectiveSortOption.labelIt) },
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
                            text = "Prova ad azzerare i filtri o cambiare sezione di dominio.",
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

        items(
            items = state.rankedModels,
            key = { it.model.id }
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

@Composable
private fun HeroWinnerCard(
    winner: RankedModel,
    runnerUp: RankedModel?,
    viewMode: RankingViewMode,
    domain: DomainSection,
    onInspect: () -> Unit,
    onCompareTopTwo: () -> Unit
) {
    val gradient = when (viewMode) {
        RankingViewMode.PERFORMANCE -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f)
            )
        )
        RankingViewMode.VALUE -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            )
        )
        RankingViewMode.SPEED -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f),
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            )
        )
    }

    val heroIcon = when (viewMode) {
        RankingViewMode.PERFORMANCE -> Icons.Rounded.EmojiEvents
        RankingViewMode.VALUE -> Icons.Rounded.Savings
        RankingViewMode.SPEED -> Icons.Rounded.Bolt
    }
    val heroTint = when (viewMode) {
        RankingViewMode.PERFORMANCE -> MaterialTheme.colorScheme.primary
        RankingViewMode.VALUE -> MaterialTheme.colorScheme.secondary
        RankingViewMode.SPEED -> MaterialTheme.colorScheme.tertiary
    }
    val gaugeLabel = when (viewMode) {
        RankingViewMode.PERFORMANCE -> "PRESTAZIONI"
        RankingViewMode.VALUE -> "VALORE $"
        RankingViewMode.SPEED -> "VELOCITÀ"
    }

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
                            imageVector = heroIcon,
                            contentDescription = null,
                            tint = heroTint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "#1 ${viewMode.badgeIt} · ${domain.titleIt.uppercase()}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = heroTint
                        )
                    }
                    MiniBadge(
                        text = "${winner.coveredBenchmarks}/${winner.totalSelectedBenchmarks} bench",
                        bg = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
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
                        score = winner.scoreFor(viewMode),
                        size = 94.dp,
                        strokeWidth = 9.dp,
                        label = gaugeLabel,
                        accentColor = heroTint,
                        secondaryColor = MaterialTheme.colorScheme.secondary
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
                            imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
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
