package com.modelcheck.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.modelcheck.app.BuildConfig
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.model.AiProviderType
import com.modelcheck.app.model.NotificationSettings
import com.modelcheck.app.model.ThemeMode
import com.modelcheck.app.notifications.AlertDetector
import com.modelcheck.app.notifications.ModelCheckNotifier
import com.modelcheck.app.ui.components.MiniBadge
import com.modelcheck.app.viewmodel.ModelCheckUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: ModelCheckUiState,
    onSyncLive: () -> Unit,
    onUpdateDataKeys: (String, String) -> Unit,
    onSelectAiProvider: (AiProviderType) -> Unit,
    onSaveAiCredentials: (String, String, String) -> Unit,
    onTestAiConnection: () -> Unit,
    onUpdateNotificationSettings: ((NotificationSettings) -> NotificationSettings) -> Unit,
    onToggleWatchedProvider: (String) -> Unit,
    onSelectAllProviders: () -> Unit,
    onClearAllProviders: () -> Unit,
    onSendTestNotification: () -> Unit,
    onClearAlertHistory: () -> Unit,
    onUpdateAutoUpdatePrefs: (Boolean, Boolean) -> Unit,
    onCheckAppUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateDynamicColor: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = state.settings
    val notif = settings.notifications
    val upd = state.updateState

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

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateNotificationSettings { it.copy(enabled = true) }
        }
    }

    fun requestEnableNotifications(enable: Boolean) {
        if (!enable) {
            onUpdateNotificationSettings { it.copy(enabled = false) }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ModelCheckNotifier.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onUpdateNotificationSettings { it.copy(enabled = true) }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            Column {
                Text(
                    text = "Sorgenti, Avvisi & AI",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
                )
                Text(
                    text = "Aggiornamenti da GitHub Releases, notifiche personalizzate per provider, sync live e AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // App Updates from GitHub Releases
        item(key = "app_updates") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Aggiornamenti App (GitHub)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Versione v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · Firma persistente",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AlertToggleRow(
                        title = "Controllo automatico all'avvio",
                        subtitle = "Verifica nuove release su AtomoGentile/ModelCheck",
                        checked = settings.autoCheckUpdates,
                        onCheckedChange = { onUpdateAutoUpdatePrefs(it, settings.includeBetaUpdates) }
                    )
                    AlertToggleRow(
                        title = "Includi versioni Beta (pre-release)",
                        subtitle = "Ricevi in anteprima tutte le release beta firmate",
                        checked = settings.includeBetaUpdates,
                        onCheckedChange = { onUpdateAutoUpdatePrefs(settings.autoCheckUpdates, it) }
                    )

                    if (upd.isDownloading) {
                        LinearProgressIndicator(
                            progress = { upd.downloadProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            strokeCap = StrokeCap.Round
                        )
                    }

                    val statusText = when {
                        upd.availableRelease != null -> "Disponibile ${upd.availableRelease.tagName} (${if (upd.availableRelease.isPrerelease) "Beta" else "Stabile"})"
                        upd.isUpToDate -> "Sei già sull'ultima versione disponibile."
                        upd.errorMessage != null -> "Errore: ${upd.errorMessage}"
                        else -> null
                    }
                    if (statusText != null) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (upd.availableRelease != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onCheckAppUpdates,
                            enabled = !upd.isChecking && !upd.isDownloading,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (upd.isChecking) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(if (upd.isChecking) "Controllo..." else "Controlla ora")
                        }
                        if (upd.availableRelease != null) {
                            Button(
                                onClick = onOpenUpdateDialog,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Aggiorna ${upd.availableRelease.tagName}")
                            }
                        }
                    }
                }
            }
        }

        // 0. Personalized Provider Notifications
        item(key = "provider_notifications") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (notif.enabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = if (notif.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Notifiche Personalizzate",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (notif.enabled) {
                                        "Attive su ${notif.watchedProviders.size} provider · ogni ${notif.checkIntervalHours}h"
                                    } else {
                                        "Ricevi avvisi mirati solo dai provider che segui"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = notif.enabled,
                            onCheckedChange = ::requestEnableNotifications
                        )
                    }

                    AnimatedVisibility(visible = notif.enabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider()

                            // Provider picker header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Laboratori AI seguiti",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row {
                                    TextButton(onClick = onSelectAllProviders) { Text("Tutti") }
                                    TextButton(onClick = onClearAllProviders) { Text("Nessuno") }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AlertDetector.labProviders.forEach { provider ->
                                    val selected = provider in notif.watchedProviders
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onToggleWatchedProvider(provider) },
                                        label = { Text(provider) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null
                                    )
                                }
                            }

                            Text(
                                text = "Fornitori API & Cloud seguiti",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AlertDetector.hostingProviders.forEach { provider ->
                                    val selected = provider in notif.watchedProviders
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onToggleWatchedProvider(provider) },
                                        label = { Text(provider) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null
                                    )
                                }
                            }

                            HorizontalDivider()
                            Text(
                                text = "Cosa vuoi che ti notifichi",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            AlertToggleRow(
                                title = "Nuovi modelli rilasciati",
                                subtitle = "Avvisa quando un provider seguito pubblica un nuovo modello",
                                checked = notif.notifyNewModels,
                                onCheckedChange = { c -> onUpdateNotificationSettings { it.copy(notifyNewModels = c) } }
                            )
                            AlertToggleRow(
                                title = "Tagli di prezzo API",
                                subtitle = "Avvisa se il costo scende di almeno il ${notif.priceDropThresholdPercent}%",
                                checked = notif.notifyPriceDrops,
                                onCheckedChange = { c -> onUpdateNotificationSettings { it.copy(notifyPriceDrops = c) } }
                            )
                            if (notif.notifyPriceDrops) {
                                Column {
                                    Text(
                                        text = "Soglia minima taglio prezzo: -${notif.priceDropThresholdPercent}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Slider(
                                        value = notif.priceDropThresholdPercent.toFloat(),
                                        onValueChange = { v ->
                                            val snapped = ((v / 5f).toInt() * 5).coerceIn(5, 40)
                                            onUpdateNotificationSettings { it.copy(priceDropThresholdPercent = snapped) }
                                        },
                                        valueRange = 5f..40f,
                                        steps = 6
                                    )
                                }
                            }
                            AlertToggleRow(
                                title = "Nuovo #1 o cambio podio",
                                subtitle = "Avvisa se un modello seguito sale al #1 o sul podio nei tuoi benchmark",
                                checked = notif.notifyRankChanges,
                                onCheckedChange = { c -> onUpdateNotificationSettings { it.copy(notifyRankChanges = c) } }
                            )
                            AlertToggleRow(
                                title = "Boost di velocità (≥ +15% tok/s)",
                                subtitle = "Avvisa quando un provider migliora sensibilmente il throughput",
                                checked = notif.notifySpeedBoosts,
                                onCheckedChange = { c -> onUpdateNotificationSettings { it.copy(notifySpeedBoosts = c) } }
                            )

                            // Background check cadence
                            Text(
                                text = "Frequenza controllo in background (WorkManager)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(6, 12, 24, 72).forEach { hours ->
                                    FilterChip(
                                        selected = notif.checkIntervalHours == hours,
                                        onClick = {
                                            onUpdateNotificationSettings { it.copy(checkIntervalHours = hours) }
                                        },
                                        label = { Text(if (hours < 24) "Ogni ${hours}h" else "Ogni ${hours / 24}g") }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onSendTestNotification,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Invia notifica di prova")
                                }
                            }
                        }
                    }

                    // Recent Alert History
                    if (state.alertHistory.isNotEmpty()) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cronologia avvisi (${state.alertHistory.size})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            TextButton(onClick = onClearAlertHistory) {
                                Text("Svuota")
                            }
                        }
                        val timeFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.ITALY) }
                        state.alertHistory.take(5).forEach { alert ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MiniBadge(
                                            text = "${alert.providerName} · ${alert.type.labelIt}",
                                            bg = MaterialTheme.colorScheme.primaryContainer,
                                            fg = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = timeFmt.format(Date(alert.timestampMillis)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = alert.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = alert.message,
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
                        text = "Sync 100% automatico senza API key: scarica il Feed Live ModelCheck (aggiornato ogni 6h su GitHub con AA v5.1, Vals, LMArena, LiveBench 2.0, Terminal-Bench e HLE), i dati orari BenchLeader Open Data (CC BY 4.0) e i prezzi live OpenRouter.",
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
                        label = { Text("Override URL Feed JSON (lascia vuoto per feed automatico)") },
                        placeholder = { Text("Default: GitHub AtomoGentile/ModelCheck live-feed.json") },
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
                        text = "ModelCheck usa standardizzazione statistica Z-score per dare pari peso reale a ogni valutatore indipendente, evita doppie conte tra indici compositi e sotto-benchmark, e mostra N/D (senza stime arbitrarie) quando un test non è pubblicato.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    val sources = listOf(
                        "Artificial Analysis" to "artificialanalysis.ai — Intelligence Index v5.1 (18 Dic 2026), velocità & TTFT",
                        "BenchLeader" to "benchleader.com — Index v1.9 per livello di ragionamento (78 benchmark, 60 editori)",
                        "Vals AI" to "vals.ai — Vals Index v2.3 (Finanza/Legal/Coding/Tax) & Vals Science Index",
                        "Arena Intelligence (LMArena)" to "arena.ai — Text Arena preferenze umane cieche Elo",
                        "LiveBench 2.0" to "livebench.ai — Valutazione long-horizon anti-contaminazione",
                        "Scale / SWE-bench Pro" to "swebench.com — Ingegneria software multi-file anti-saturazione",
                        "Terminal-Bench 4.1" to "tbench.ai — Benchmark agentico su terminale reale",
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

@Composable
private fun AlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
