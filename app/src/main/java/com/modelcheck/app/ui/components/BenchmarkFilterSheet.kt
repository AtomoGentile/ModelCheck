package com.modelcheck.app.ui.components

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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.OverlapWarning
import com.modelcheck.app.model.PresetProfile
import com.modelcheck.app.model.ScoringConfig
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BenchmarkFilterSheet(
    benchmarks: List<BenchmarkSource>,
    creators: List<String>,
    config: ScoringConfig,
    activeOverlaps: List<OverlapWarning>,
    onDismiss: () -> Unit,
    onApplyPreset: (PresetProfile) -> Unit,
    onToggleBenchmark: (String) -> Unit,
    onSelectIndependentBenchmarks: () -> Unit,
    onToggleAntiDoubleCounting: () -> Unit,
    onUpdateWeights: (Float, Float, Float) -> Unit,
    onToggleOpenWeights: () -> Unit,
    onToggleCreator: (String) -> Unit,
    onUpdateMaxPrice: (Double?) -> Unit,
    onUpdateMinSpeed: (Double?) -> Unit,
    onResetFilters: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val overlappingIds = activeOverlaps.flatMap {
        listOf(it.primaryBenchmark.id, it.overlappingBenchmark.id)
    }.toSet()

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
                .padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Valutatori & Pesi",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${config.selectedBenchmarkIds.size} attivi · Normalizzazione Z-score",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onSelectIndependentBenchmarks) {
                    Text("Solo indipendenti")
                }
            }

            // Explicit Overlap Warning Banner if user selected overlapping composite + sub-benchmark
            if (activeOverlaps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sovrapposizione benchmark rilevata (${activeOverlaps.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        activeOverlaps.forEach { w ->
                            Text(
                                text = "• ${w.primaryBenchmark.shortName} + ${w.overlappingBenchmark.shortName}: ${w.explanationIt}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Text(
                            text = if (config.antiDoubleCountingEnabled) {
                                "Protezione attiva: il sotto-benchmark sovrapposto pesa automaticamente 0.5x per non falsare la classifica."
                            } else {
                                "Protezione disattivata: i test in comune vengono contati due volte."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Preset Profiles
            Text(
                text = "Profili Rapidi (zero sovrapposizioni)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PresetProfile.entries.forEach { preset ->
                    val selected = config.activePreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyPreset(preset) },
                        label = { Text(preset.titleIt) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null) }
                        } else null
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(14.dp))

            // Anti-Double-Counting Protection Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Protezione anti-doppia conta",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Attenua automaticamente i sotto-benchmark se il loro indice composito è già attivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = config.antiDoubleCountingEnabled,
                    onCheckedChange = { onToggleAntiDoubleCounting() }
                )
            }

            // Individual Benchmark toggles
            Text(
                text = "Valutatori Disponibili",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

            benchmarks.forEach { source ->
                val checked = source.id in config.selectedBenchmarkIds
                val isOverlapping = checked && source.id in overlappingIds
                Surface(
                    onClick = { onToggleBenchmark(source.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        isOverlapping -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                        checked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleBenchmark(source.id) }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = source.name,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                MiniBadge(
                                    text = source.evaluator,
                                    bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    fg = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isOverlapping) {
                                    MiniBadge(
                                        text = if (config.antiDoubleCountingEnabled) "0.5x" else "Duplicato",
                                        bg = MaterialTheme.colorScheme.tertiaryContainer,
                                        fg = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = source.descriptionIt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(16.dp))

            // Macro Weight Sliders
            val sumW = (config.qualityWeight + config.valueWeight + config.speedWeight).coerceAtLeast(0.01f)
            Text(
                text = "Bilanciamento Verdetto Finale",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))

            WeightSliderRow(
                label = "Intelligenza Benchmark",
                pct = ((config.qualityWeight / sumW) * 100).toInt(),
                value = config.qualityWeight,
                onChange = { onUpdateWeights(it, config.valueWeight, config.speedWeight) }
            )
            WeightSliderRow(
                label = "Qualità / Prezzo ($/1M)",
                pct = ((config.valueWeight / sumW) * 100).toInt(),
                value = config.valueWeight,
                onChange = { onUpdateWeights(config.qualityWeight, it, config.speedWeight) }
            )
            WeightSliderRow(
                label = "Velocità & Reattività (tok/s)",
                pct = ((config.speedWeight / sumW) * 100).toInt(),
                value = config.speedWeight,
                onChange = { onUpdateWeights(config.qualityWeight, config.valueWeight, it) }
            )

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(16.dp))

            // Operational Filters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filtri Costo, Velocità & Fornitori",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onResetFilters) {
                    Text("Azzera filtri")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Solo Open Weights", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Modelli scaricabili o hostabili su più provider",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.openWeightsOnly,
                    onCheckedChange = { onToggleOpenWeights() }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tetto prezzo blended / 1M: ${config.maxBlendedPrice?.let { String.format(Locale.US, "≤ $%.2f", it) } ?: "Nessun limite"}",
                style = MaterialTheme.typography.bodyMedium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                listOf(null to "Tutti", 0.50 to "≤ $0.50", 2.00 to "≤ $2.00", 5.00 to "≤ $5.00", 10.00 to "≤ $10").forEach { (limit, lbl) ->
                    FilterChip(
                        selected = config.maxBlendedPrice == limit,
                        onClick = { onUpdateMaxPrice(limit) },
                        label = { Text(lbl) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Velocità minima: ${config.minTokensPerSec?.let { "≥ ${it.toInt()} tok/s" } ?: "Qualsiasi"}",
                style = MaterialTheme.typography.bodyMedium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                listOf(null to "Tutte", 100.0 to "100+", 150.0 to "150+", 250.0 to "250+").forEach { (minS, lbl) ->
                    FilterChip(
                        selected = config.minTokensPerSec == minS,
                        onClick = { onUpdateMinSpeed(minS) },
                        label = { Text(lbl) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(text = "Laboratori / Creatori", style = MaterialTheme.typography.bodyMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                creators.forEach { creator ->
                    val active = creator in config.selectedCreators
                    FilterChip(
                        selected = active,
                        onClick = { onToggleCreator(creator) },
                        label = { Text(creator) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Applica alla Classifica", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WeightSliderRow(
    label: String,
    pct: Int,
    value: Float,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1f
        )
    }
}
