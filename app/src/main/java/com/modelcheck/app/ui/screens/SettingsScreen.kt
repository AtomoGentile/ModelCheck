package com.modelcheck.app.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.model.AiProviderType
import com.modelcheck.app.model.ThemeMode
import com.modelcheck.app.viewmodel.ModelCheckUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: ModelCheckUiState,
    onSyncLive: () -> Unit,
    onUpdateDataKeys: (String, String) -> Unit,
    onSelectAiProvider: (AiProviderType) -> Unit,
    onSaveAiCredentials: (String, String, String) -> Unit,
    onTestAiConnection: () -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateDynamicColor: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = state.settings
    var aaKey by remember { mutableStateOf(settings.artificialAnalysisApiKey) }
    var customFeedUrl by remember { mutableStateOf(settings.customFeedUrl) }
    var aiApiKey by remember { mutableStateOf(settings.aiApiKey) }
    var aiBaseUrl by remember { mutableStateOf(settings.aiBaseUrl) }
    var aiModelName by remember { mutableStateOf(settings.aiModelName) }

    LaunchedEffect(settings) {
        aaKey = settings.artificialAnalysisApiKey
        customFeedUrl = settings.customFeedUrl
        aiApiKey = settings.aiApiKey
        aiBaseUrl = settings.aiBaseUrl
        aiModelName = settings.aiModelName
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            Column {
                Text(
                    text = "Sorgenti & AI",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
                Text(
                    text = "Sincronizza prezzi e benchmark live, configura l'analista AI e personalizza Material You.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. Live Data Sync Hub
        item(key = "data_sync") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Dati Benchmark & Prezzi Live", style = MaterialTheme.typography.titleMedium)
                    }

                    Text(
                        text = "Stato: ${state.syncState.lastSyncLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "OpenRouter si aggiorna gratuitamente senza chiave API. Aggiungendo una chiave gratuita di Artificial Analysis aggiorni anche AA Index, velocità e TTFT in tempo reale.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    OutlinedTextField(
                        value = aaKey,
                        onValueChange = { aaKey = it },
                        label = { Text("Artificial Analysis API Key (opzionale)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = customFeedUrl,
                        onValueChange = { customFeedUrl = it },
                        label = { Text("URL Feed JSON ModelCheck personalizzato (opzionale)") },
                        placeholder = { Text("https://.../modelcheck-dataset.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onUpdateDataKeys(aaKey, customFeedUrl) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Salva chiavi")
                        }
                        Button(
                            onClick = {
                                onUpdateDataKeys(aaKey, customFeedUrl)
                                onSyncLive()
                            },
                            enabled = !state.syncState.isSyncing,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (state.syncState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(if (state.syncState.isSyncing) "Sync..." else "Sincronizza Ora")
                        }
                    }
                }
            }
        }

        // 2. Hybrid AI Analyst Config
        item(key = "ai_analyst") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analista Testuale AI", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Scegli come generare i commenti editoriali e i verdetti 1v1: motore locale istantaneo oppure API esterna / AI locale su Ollama o LM Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AiProviderType.entries.forEach { provider ->
                        val selected = settings.aiProviderType == provider
                        Surface(
                            onClick = { onSelectAiProvider(provider) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = provider.labelIt,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = provider.descriptionIt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selezionato",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }

                    if (settings.aiProviderType != AiProviderType.LOCAL_ENGINE) {
                        Spacer(modifier = Modifier.height(2.dp))
                        if (settings.aiProviderType == AiProviderType.LOCAL_OLLAMA) {
                            OutlinedTextField(
                                value = aiBaseUrl,
                                onValueChange = { aiBaseUrl = it },
                                label = { Text("Endpoint OpenAI-compatibile (es. Ollama / LM Studio)") },
                                placeholder = { Text("http://192.168.1.100:11434/v1") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                        OutlinedTextField(
                            value = aiApiKey,
                            onValueChange = { aiApiKey = it },
                            label = {
                                Text(
                                    if (settings.aiProviderType == AiProviderType.LOCAL_OLLAMA) {
                                        "Bearer Token (opzionale per server locale)"
                                    } else {
                                        "API Key (${settings.aiProviderType.labelIt})"
                                    }
                                )
                            },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = aiModelName,
                            onValueChange = { aiModelName = it },
                            label = { Text("Nome Modello") },
                            placeholder = { Text(settings.aiProviderType.defaultModel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onSaveAiCredentials(aiApiKey, aiBaseUrl, aiModelName) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Salva")
                            }
                            Button(
                                onClick = {
                                    onSaveAiCredentials(aiApiKey, aiBaseUrl, aiModelName)
                                    onTestAiConnection()
                                },
                                enabled = !state.isTestingConnection,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (state.isTestingConnection) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text("Testa AI")
                            }
                        }

                        if (state.connectionTestMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.connectionTestMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Appearance (Material You)
        item(key = "appearance") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tema Material You", style = MaterialTheme.typography.titleMedium)
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateTheme(mode) },
                                label = { Text(mode.labelIt) }
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Colori Dinamici (Material You)", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Adatta la palette ai colori dello sfondo di Android",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.dynamicColor,
                                onCheckedChange = onUpdateDynamicColor
                            )
                        }
                    }
                }
            }
        }

        // 4. Evaluator Attributions & Methodology
        item(key = "attributions") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Valutatori & Fonti (${ModelDataset.SNAPSHOT_DATE})", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "ModelCheck normalizza su scala 0–100 i punteggi di valutatori indipendenti e calcola il prezzo blended standard (3 parti input + 1 parte output).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    val sources = listOf(
                        "Artificial Analysis" to "artificialanalysis.ai — Intelligence Index v5.0.2, Coding Agent Index, velocità & TTFT",
                        "Vals AI" to "vals.ai — Vals Index v2.2, Finanza, Legale & Science Index",
                        "Arena Intelligence (LMArena)" to "arena.ai — Chatbot/Text Arena preferenze umane Elo",
                        "SWE-bench & Epoch AI" to "swebench.com — SWE-bench Pro ingegneria software reale",
                        "LiveBench 2.0" to "livebench.ai — Valutazione long-horizon anti-contaminazione",
                        "OpenRouter" to "openrouter.ai — Prezzi live API e finestre di contesto"
                    )
                    sources.forEach { (title, desc) ->
                        Column(modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(text = title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
