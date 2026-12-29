package com.modelcheck.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.ProviderEndpoint
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AddCustomModelDialog(
    onDismiss: () -> Unit,
    onLookup: suspend (String) -> AiModel?,
    onSave: (AiModel) -> Unit
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) } // 0 = Auto lookup, 1 = Manual

    // Auto lookup state
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var lookupError by remember { mutableStateOf<String?>(null) }
    var foundModel by remember { mutableStateOf<AiModel?>(null) }
    var autoOpenWeights by remember { mutableStateOf(false) }

    // Manual form state
    var name by remember { mutableStateOf("") }
    var creator by remember { mutableStateOf("") }
    var openWeights by remember { mutableStateOf(true) }
    var paramsB by remember { mutableStateOf("") }
    var priceIn by remember { mutableStateOf("") }
    var priceOut by remember { mutableStateOf("") }
    var ctxK by remember { mutableStateOf("128") }
    var tps by remember { mutableStateOf("") }

    var scoreAa by remember { mutableStateOf("") }
    var scoreBl by remember { mutableStateOf("") }
    var scoreVals by remember { mutableStateOf("") }
    var scoreLb by remember { mutableStateOf("") }
    var scoreArena by remember { mutableStateOf("") }
    var scoreSwe by remember { mutableStateOf("") }
    var scoreTb by remember { mutableStateOf("") }
    var scoreHle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Aggiungi modello",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Auto") }
                    )
                    FilterChip(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Manuale") }
                    )
                }

                if (mode == 0) {
                    Text(
                        text = "Inserisci nome o ID (es. qwen3-8-27b, gemma-4-26b-a4b, google/gemma-4-26b-a4b). Recupero automatico da BenchLeader e OpenRouter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            lookupError = null
                        },
                        label = { Text("Nome o ID modello") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (query.isBlank() || isSearching) return@Button
                            isSearching = true
                            lookupError = null
                            foundModel = null
                            scope.launch {
                                val res = runCatching { onLookup(query) }.getOrNull()
                                isSearching = false
                                if (res == null) {
                                    lookupError = "Modello non trovato. Prova con lo slug BenchLeader/OpenRouter oppure usa la scheda Manuale."
                                } else {
                                    foundModel = res
                                    autoOpenWeights = res.openWeights
                                }
                            }
                        },
                        enabled = query.isNotBlank() && !isSearching,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ricerca in corso...")
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cerca benchmark & prezzi")
                        }
                    }

                    lookupError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    foundModel?.let { m ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = m.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                val sizeStr = m.sizeBadge?.let { " · $it" }.orEmpty()
                                Text(
                                    text = "${m.creator}$sizeStr · ${if (autoOpenWeights) "Open Weights" else "Proprietario"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Benchmark trovati: ${m.scores.size} · Effort: ${m.reasoningLevels.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "API: ${ScoringEngine.formatPrice(m.blendedPricePer1M)}/1M · Ctx ${ScoringEngine.formatContext(m.contextWindowTokens)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Open Weights (pesi aperti)",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = if (autoOpenWeights == m.openWeights) {
                                                "Rilevato automaticamente: ${if (m.openWeights) "Open" else "Closed"}"
                                            } else {
                                                "Modificato manualmente: ${if (autoOpenWeights) "Open" else "Closed"}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = autoOpenWeights,
                                        onCheckedChange = { autoOpenWeights = it }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome modello *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = creator,
                        onValueChange = { creator = it },
                        label = { Text("Laboratorio / Creatore") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Open Weights (pesi aperti)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = openWeights, onCheckedChange = { openWeights = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericField(paramsB, { paramsB = it }, "Taglia (B)", Modifier.weight(1f))
                        NumericField(ctxK, { ctxK = it }, "Ctx (K)", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericField(priceIn, { priceIn = it }, "$/1M In", Modifier.weight(1f))
                        NumericField(priceOut, { priceOut = it }, "$/1M Out", Modifier.weight(1f))
                        NumericField(tps, { tps = it }, "tok/s", Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "BENCHMARK OPZIONALI",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericField(scoreBl, { scoreBl = it }, "BenchLeader", Modifier.weight(1f))
                        NumericField(scoreAa, { scoreAa = it }, "AA v5.1", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericField(scoreVals, { scoreVals = it }, "Vals %", Modifier.weight(1f))
                        NumericField(scoreLb, { scoreLb = it }, "LiveBench", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericField(scoreArena, { scoreArena = it }, "LMArena Elo", Modifier.weight(1f))
                        NumericField(scoreSwe, { scoreSwe = it }, "SWE Pro %", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericField(scoreTb, { scoreTb = it }, "TermBench %", Modifier.weight(1f))
                        NumericField(scoreHle, { scoreHle = it }, "HLE %", Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            if (mode == 0) {
                Button(
                    onClick = {
                        val m = foundModel ?: return@Button
                        val adjusted = if (m.openWeights == autoOpenWeights) {
                            m
                        } else {
                            m.copy(
                                openWeights = autoOpenWeights,
                                tier = if (autoOpenWeights) "Open" else "Frontier"
                            )
                        }
                        onSave(adjusted)
                        onDismiss()
                    },
                    enabled = foundModel != null
                ) {
                    Text("Aggiungi")
                }
            } else {
                Button(
                    onClick = {
                        val cleanName = name.trim()
                        if (cleanName.isBlank()) return@Button
                        val cleanCreator = creator.trim().ifBlank { "Custom" }
                        val slug = cleanName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')
                        val scores = buildMap<String, Double> {
                            scoreBl.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("benchleader", it) }
                            scoreAa.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("aa_intel", it) }
                            scoreVals.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("vals_index", it) }
                            scoreLb.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("livebench", it) }
                            scoreArena.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("lmarena", it) }
                            scoreSwe.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("swe_pro", it) }
                            scoreTb.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("terminal_bench", it) }
                            scoreHle.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("hle_diamond", it) }
                        }
                        val pIn = priceIn.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val pOut = priceOut.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val speed = tps.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val ctxTokens = (ctxK.toIntOrNull() ?: 128).coerceAtLeast(1) * 1000
                        val model = AiModel(
                            id = "custom-$slug",
                            name = cleanName,
                            creator = cleanCreator,
                            family = cleanCreator,
                            releaseDate = "Manuale",
                            openWeights = openWeights,
                            reasoningCapable = true,
                            multimodal = true,
                            contextWindowTokens = ctxTokens,
                            maxOutputTokens = 32_000,
                            inputPricePer1M = pIn,
                            outputPricePer1M = pOut,
                            outputTokensPerSec = speed,
                            ttftSeconds = 0.0,
                            scores = scores,
                            providers = listOf(
                                ProviderEndpoint(
                                    providerName = "$cleanCreator API",
                                    inputPricePer1M = pIn,
                                    outputPricePer1M = pOut,
                                    outputTokensPerSec = speed,
                                    ttftSeconds = 0.0,
                                    isOfficial = true,
                                    badge = "Manuale"
                                )
                            ),
                            bestForTag = "Inserito manualmente",
                            taglineIt = "Modello aggiunto manualmente dall'utente.",
                            strengthsIt = listOf("Inserimento manuale · ${scores.size} benchmark"),
                            caveatsIt = emptyList(),
                            accentHex = if (openWeights) 0xFF06B6D4 else 0xFF6366F1,
                            tier = if (openWeights) "Open" else "Frontier",
                            statusNoteIt = "Modello utente · manuale",
                            isAutoDiscovered = true,
                            totalParamsB = paramsB.toDoubleOrNull()?.takeIf { it > 0.0 }
                        )
                        onSave(model)
                        onDismiss()
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text("Salva")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

@Composable
private fun NumericField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next -> onValueChange(next.replace(',', '.')) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
