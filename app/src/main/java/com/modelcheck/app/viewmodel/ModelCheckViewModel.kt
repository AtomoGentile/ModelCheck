package com.modelcheck.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.modelcheck.app.data.AiAnalystEngine
import com.modelcheck.app.data.LiveDataFetcher
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.data.SettingsStore
import com.modelcheck.app.model.AiCommentaryState
import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.AiProviderType
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ComparisonResult
import com.modelcheck.app.model.DataSyncState
import com.modelcheck.app.model.NotificationAlert
import com.modelcheck.app.model.NotificationAlertType
import com.modelcheck.app.model.NotificationSettings
import com.modelcheck.app.model.OverlapWarning
import com.modelcheck.app.model.PresetProfile
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.model.SortOption
import com.modelcheck.app.model.ThemeMode
import com.modelcheck.app.model.UserSettings
import com.modelcheck.app.notifications.AlertDetector
import com.modelcheck.app.notifications.ModelCheckNotifier
import com.modelcheck.app.notifications.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ModelCheckUiState(
    val benchmarks: List<BenchmarkSource> = ModelDataset.benchmarks,
    val allModels: List<AiModel> = ModelDataset.models,
    val rankedModels: List<RankedModel> = emptyList(),
    val scoringConfig: ScoringConfig = ScoringConfig(),
    val activeOverlaps: List<OverlapWarning> = emptyList(),
    val selectedModelAId: String = "gpt-6-3-astra",
    val selectedModelBId: String = "claude-fable-5-2",
    val comparison: ComparisonResult? = null,
    val detailModelId: String? = null,
    val showBenchmarkSheet: Boolean = false,
    val showParetoChart: Boolean = true,
    val leaderboardCommentary: AiCommentaryState = AiCommentaryState(),
    val duelCommentary: AiCommentaryState = AiCommentaryState(),
    val syncState: DataSyncState = DataSyncState(),
    val settings: UserSettings = UserSettings(),
    val alertHistory: List<NotificationAlert> = emptyList(),
    val connectionTestMessage: String? = null,
    val isTestingConnection: Boolean = false,
    val snackbarMessage: String? = null
) {
    val detailRankedModel: RankedModel?
        get() = detailModelId?.let { id ->
            rankedModels.firstOrNull { it.model.id == id }
                ?: allModels.firstOrNull { it.id == id }?.let { model ->
                    ScoringEngine.rankModels(
                        listOf(model),
                        benchmarks,
                        scoringConfig.copy(
                            openWeightsOnly = false,
                            selectedCreators = emptySet(),
                            maxBlendedPrice = null,
                            minTokensPerSec = null,
                            searchQuery = ""
                        )
                    ).firstOrNull()
                }
        }

    val availableCreators: List<String>
        get() = allModels.map { it.creator }.distinct().sorted()
}

class ModelCheckViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val liveDataFetcher = LiveDataFetcher()
    private val analystEngine = AiAnalystEngine()

    private val _models = MutableStateFlow(ModelDataset.models)
    private val _scoringConfig = MutableStateFlow(ScoringConfig())
    private val _modelAId = MutableStateFlow("gpt-6-3-astra")
    private val _modelBId = MutableStateFlow("claude-fable-5-2")
    private val _detailModelId = MutableStateFlow<String?>(null)
    private val _showBenchmarkSheet = MutableStateFlow(false)
    private val _showParetoChart = MutableStateFlow(true)
    private val _syncState = MutableStateFlow(DataSyncState())
    private val _leaderboardAiOverride = MutableStateFlow<AiCommentaryState?>(null)
    private val _duelAiOverride = MutableStateFlow<AiCommentaryState?>(null)
    private val _connectionTestMessage = MutableStateFlow<String?>(null)
    private val _isTestingConnection = MutableStateFlow(false)
    private val _snackbarMessage = MutableStateFlow<String?>(null)

    private val _settings = settingsStore.userSettings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserSettings()
    )

    private val _alertHistory = settingsStore.alertHistory.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _uiState = MutableStateFlow(ModelCheckUiState())
    val uiState: StateFlow<ModelCheckUiState> = _uiState.asStateFlow()

    init {
        ModelCheckNotifier.ensureChannels(application)

        viewModelScope.launch {
            val savedBenchmarks = settingsStore.selectedBenchmarks.first()
            _scoringConfig.update { it.copy(selectedBenchmarkIds = savedBenchmarks) }
            val initialSettings = settingsStore.userSettings.first()
            SyncScheduler.applySchedule(application, initialSettings.notifications)
        }

        viewModelScope.launch {
            combine(
                combine(_models, _scoringConfig, _modelAId, _modelBId) { m, cfg, aId, bId ->
                    Quad(m, cfg, aId, bId)
                },
                combine(_detailModelId, _showBenchmarkSheet, _showParetoChart, _syncState) { det, sheet, pareto, sync ->
                    Quad(det, sheet, pareto, sync)
                },
                combine(_leaderboardAiOverride, _duelAiOverride, _settings, _alertHistory) { lbAi, duelAi, set, hist ->
                    Quad(lbAi, duelAi, set, hist)
                },
                combine(_connectionTestMessage, _isTestingConnection, _snackbarMessage) { testMsg, testing, snack ->
                    Triple(testMsg, testing, snack)
                }
            ) { core, uiFlags, aiAndSettings, feedback ->
                val models = core.first
                val config = core.second
                val modelAId = core.third
                val modelBId = core.fourth

                val ranked = ScoringEngine.rankModels(models, ModelDataset.benchmarks, config)
                val overlaps = ScoringEngine.detectOverlaps(config.selectedBenchmarkIds, ModelDataset.benchmarks)
                val modelA = models.firstOrNull { it.id == modelAId } ?: models.first()
                val modelB = models.firstOrNull { it.id == modelBId } ?: models.getOrElse(1) { models.first() }
                val comparison = ScoringEngine.compareModels(
                    modelA = modelA,
                    modelB = modelB,
                    allRanked = ranked,
                    benchmarks = ModelDataset.benchmarks,
                    config = config
                )

                val localLb = AiCommentaryState(
                    text = analystEngine.generateLocalLeaderboardNarrative(ranked, ModelDataset.benchmarks, config),
                    sourceLabel = "Sintesi Locale Istantanea"
                )
                val localDuel = AiCommentaryState(
                    text = analystEngine.generateLocalComparisonNarrative(comparison, config),
                    sourceLabel = "Verdetto Locale Istantaneo"
                )

                ModelCheckUiState(
                    benchmarks = ModelDataset.benchmarks,
                    allModels = models,
                    rankedModels = ranked,
                    scoringConfig = config,
                    activeOverlaps = overlaps,
                    selectedModelAId = modelA.id,
                    selectedModelBId = modelB.id,
                    comparison = comparison,
                    detailModelId = uiFlags.first,
                    showBenchmarkSheet = uiFlags.second,
                    showParetoChart = uiFlags.third,
                    syncState = uiFlags.fourth,
                    leaderboardCommentary = aiAndSettings.first ?: localLb,
                    duelCommentary = aiAndSettings.second ?: localDuel,
                    settings = aiAndSettings.third,
                    alertHistory = aiAndSettings.fourth,
                    connectionTestMessage = feedback.first,
                    isTestingConnection = feedback.second,
                    snackbarMessage = feedback.third
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun applyPreset(preset: PresetProfile) {
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update { current ->
            current.copy(
                selectedBenchmarkIds = preset.selectedBenchmarkIds,
                qualityWeight = preset.qualityWeight,
                valueWeight = preset.valueWeight,
                speedWeight = preset.speedWeight,
                openWeightsOnly = preset.openWeightsOnly,
                activePreset = preset
            )
        }
        viewModelScope.launch { settingsStore.saveSelectedBenchmarks(preset.selectedBenchmarkIds) }
    }

    fun toggleBenchmark(benchmarkId: String) {
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update { current ->
            val nextSet = current.selectedBenchmarkIds.toMutableSet()
            if (benchmarkId in nextSet) {
                if (nextSet.size > 1) {
                    nextSet.remove(benchmarkId)
                } else {
                    _snackbarMessage.value = "Mantieni almeno 1 benchmark attivo."
                    return@update current
                }
            } else {
                nextSet.add(benchmarkId)
            }
            viewModelScope.launch { settingsStore.saveSelectedBenchmarks(nextSet) }
            current.copy(
                selectedBenchmarkIds = nextSet,
                activePreset = null
            )
        }
    }

    fun selectIndependentBenchmarks() {
        val independentIds = PresetProfile.PURE_INTELLIGENCE.selectedBenchmarkIds
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update {
            it.copy(selectedBenchmarkIds = independentIds, activePreset = null)
        }
        viewModelScope.launch { settingsStore.saveSelectedBenchmarks(independentIds) }
    }

    fun toggleAntiDoubleCounting() {
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update {
            it.copy(antiDoubleCountingEnabled = !it.antiDoubleCountingEnabled)
        }
    }

    fun updateAxisWeights(quality: Float, value: Float, speed: Float) {
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update {
            it.copy(
                qualityWeight = quality.coerceIn(0f, 1f),
                valueWeight = value.coerceIn(0f, 1f),
                speedWeight = speed.coerceIn(0f, 1f),
                activePreset = null
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _scoringConfig.update { it.copy(searchQuery = query) }
    }

    fun updateSortOption(option: SortOption) {
        _scoringConfig.update { it.copy(sortOption = option) }
    }

    fun toggleOpenWeightsOnly() {
        _leaderboardAiOverride.value = null
        _scoringConfig.update { it.copy(openWeightsOnly = !it.openWeightsOnly, activePreset = null) }
    }

    fun toggleCreatorFilter(creator: String) {
        _scoringConfig.update { current ->
            val next = current.selectedCreators.toMutableSet()
            if (creator in next) next.remove(creator) else next.add(creator)
            current.copy(selectedCreators = next)
        }
    }

    fun updateMaxPriceFilter(maxPrice: Double?) {
        _scoringConfig.update { it.copy(maxBlendedPrice = maxPrice) }
    }

    fun updateMinSpeedFilter(minSpeed: Double?) {
        _scoringConfig.update { it.copy(minTokensPerSec = minSpeed) }
    }

    fun clearSecondaryFilters() {
        _scoringConfig.update {
            it.copy(
                openWeightsOnly = false,
                selectedCreators = emptySet(),
                maxBlendedPrice = null,
                minTokensPerSec = null,
                searchQuery = ""
            )
        }
    }

    fun toggleParetoChart() {
        _showParetoChart.update { !it }
    }

    fun openBenchmarkSheet(show: Boolean) {
        _showBenchmarkSheet.value = show
    }

    fun openModelDetail(modelId: String?) {
        _detailModelId.value = modelId
    }

    fun selectModelA(modelId: String) {
        _duelAiOverride.value = null
        _modelAId.value = modelId
    }

    fun selectModelB(modelId: String) {
        _duelAiOverride.value = null
        _modelBId.value = modelId
    }

    fun swapComparisonModels() {
        _duelAiOverride.value = null
        val a = _modelAId.value
        val b = _modelBId.value
        _modelAId.value = b
        _modelBId.value = a
    }

    fun launchDuelWithModel(modelId: String) {
        _duelAiOverride.value = null
        if (_modelAId.value != modelId) {
            _modelBId.value = _modelAId.value
            _modelAId.value = modelId
        }
    }

    fun setMatchup(modelAId: String, modelBId: String) {
        _duelAiOverride.value = null
        _modelAId.value = modelAId
        _modelBId.value = modelBId
    }

    fun syncLiveData() {
        if (_syncState.value.isSyncing) return
        val currentSettings = _settings.value
        val previousModels = _models.value
        viewModelScope.launch {
            _syncState.update { it.copy(isSyncing = true, errorMessage = null) }
            val outcome = liveDataFetcher.syncAll(
                baseModels = ModelDataset.models,
                artificialAnalysisApiKey = currentSettings.artificialAnalysisApiKey,
                customFeedUrl = currentSettings.customFeedUrl
            )
            _models.value = outcome.updatedModels
            val timeLabel = SimpleDateFormat("HH:mm", Locale.ITALY).format(Date())
            _syncState.value = DataSyncState(
                isSyncing = false,
                lastSyncLabel = "Aggiornato alle $timeLabel · ${outcome.statusNote}",
                syncedOpenRouterCount = outcome.openRouterMatches,
                syncedAaCount = outcome.aaMatches,
                errorMessage = null
            )
            _leaderboardAiOverride.value = null
            _duelAiOverride.value = null

            // Check for personalized provider notifications
            val notifSettings = currentSettings.notifications
            var firedCount = 0
            if (notifSettings.enabled && notifSettings.watchedProviders.isNotEmpty()) {
                val seenIds = settingsStore.notifiedAlertIds.first()
                val alerts = AlertDetector.detectAlerts(
                    previousModels = previousModels,
                    updatedModels = outcome.updatedModels,
                    discoveredRemoteModels = outcome.newlyDiscoveredModels,
                    alreadyNotifiedIds = seenIds,
                    settings = notifSettings,
                    benchmarks = ModelDataset.benchmarks,
                    scoringConfig = _scoringConfig.value
                )
                if (alerts.isNotEmpty()) {
                    alerts.take(3).forEach { alert ->
                        if (ModelCheckNotifier.showAlert(getApplication(), alert)) {
                            firedCount++
                        }
                    }
                    settingsStore.appendAlertHistory(alerts)
                }
            }

            val alertSuffix = if (firedCount > 0) " · $firedCount avvisi inviati" else ""
            _snackbarMessage.value = "Sync completata: ${outcome.statusNote}$alertSuffix"
        }
    }

    fun refreshLeaderboardAiCommentary() {
        val state = _uiState.value
        val settings = state.settings
        if (settings.aiProviderType == AiProviderType.LOCAL_ENGINE) {
            _leaderboardAiOverride.value = null
            _snackbarMessage.value = "Sintesi locale aggiornata. Configura un'API AI in Sorgenti per analisi LLM."
            return
        }
        viewModelScope.launch {
            _leaderboardAiOverride.value = state.leaderboardCommentary.copy(
                isGenerating = true,
                error = null
            )
            val res = analystEngine.generateExternalLeaderboardNarrative(
                ranked = state.rankedModels,
                benchmarks = state.benchmarks,
                config = state.scoringConfig,
                settings = settings
            )
            res.onSuccess { text ->
                _leaderboardAiOverride.value = AiCommentaryState(
                    text = text,
                    sourceLabel = "${settings.aiProviderType.labelIt} (${settings.aiModelName})",
                    isGenerating = false
                )
            }.onFailure { err ->
                _leaderboardAiOverride.value = AiCommentaryState(
                    text = analystEngine.generateLocalLeaderboardNarrative(
                        state.rankedModels,
                        state.benchmarks,
                        state.scoringConfig
                    ),
                    sourceLabel = "Fallback Locale",
                    isGenerating = false,
                    error = err.message ?: "Errore chiamata AI"
                )
            }
        }
    }

    fun refreshDuelAiCommentary() {
        val state = _uiState.value
        val comparison = state.comparison ?: return
        val settings = state.settings
        if (settings.aiProviderType == AiProviderType.LOCAL_ENGINE) {
            _duelAiOverride.value = null
            _snackbarMessage.value = "Verdetto locale aggiornato. Configura un'API AI in Sorgenti per analisi LLM."
            return
        }
        viewModelScope.launch {
            _duelAiOverride.value = state.duelCommentary.copy(
                isGenerating = true,
                error = null
            )
            val res = analystEngine.generateExternalComparisonNarrative(
                result = comparison,
                settings = settings
            )
            res.onSuccess { text ->
                _duelAiOverride.value = AiCommentaryState(
                    text = text,
                    sourceLabel = "${settings.aiProviderType.labelIt} (${settings.aiModelName})",
                    isGenerating = false
                )
            }.onFailure { err ->
                _duelAiOverride.value = AiCommentaryState(
                    text = analystEngine.generateLocalComparisonNarrative(comparison, state.scoringConfig),
                    sourceLabel = "Fallback Locale",
                    isGenerating = false,
                    error = err.message ?: "Errore chiamata AI"
                )
            }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.updateSettings { it.copy(themeMode = mode) } }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateSettings { it.copy(dynamicColor = enabled) } }
    }

    fun updateAiProvider(provider: AiProviderType) {
        _connectionTestMessage.value = null
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    aiProviderType = provider,
                    aiModelName = provider.defaultModel,
                    aiBaseUrl = if (provider == AiProviderType.LOCAL_OLLAMA && it.aiBaseUrl.isBlank()) {
                        provider.defaultBaseUrl
                    } else {
                        it.aiBaseUrl
                    }
                )
            }
        }
    }

    fun updateAiCredentials(apiKey: String, baseUrl: String, modelName: String) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    aiApiKey = apiKey,
                    aiBaseUrl = baseUrl,
                    aiModelName = modelName
                )
            }
        }
    }

    fun updateDataKeys(aaApiKey: String, customFeedUrl: String) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    artificialAnalysisApiKey = aaApiKey,
                    customFeedUrl = customFeedUrl
                )
            }
        }
    }

    // --- Personalized Provider Notifications ---

    fun updateNotificationSettings(transform: (NotificationSettings) -> NotificationSettings) {
        viewModelScope.launch {
            var updatedNotif: NotificationSettings? = null
            settingsStore.updateSettings { current ->
                val nextNotif = transform(current.notifications)
                updatedNotif = nextNotif
                current.copy(notifications = nextNotif)
            }
            updatedNotif?.let { SyncScheduler.applySchedule(getApplication(), it) }
        }
    }

    fun toggleWatchedProvider(providerName: String) {
        updateNotificationSettings { current ->
            val next = current.watchedProviders.toMutableSet()
            if (providerName in next) next.remove(providerName) else next.add(providerName)
            current.copy(watchedProviders = next)
        }
    }

    fun selectAllWatchedProviders() {
        val all = (AlertDetector.labProviders + AlertDetector.hostingProviders).toSet()
        updateNotificationSettings { it.copy(watchedProviders = all) }
    }

    fun clearWatchedProviders() {
        updateNotificationSettings { it.copy(watchedProviders = emptySet()) }
    }

    fun sendTestNotification() {
        val notif = _settings.value.notifications
        val sampleProvider = notif.watchedProviders.firstOrNull() ?: "Anthropic"
        val matchingModel = _models.value.firstOrNull {
            it.creator.equals(sampleProvider, ignoreCase = true) ||
                it.providers.any { ep -> ep.providerName.equals(sampleProvider, ignoreCase = true) }
        } ?: _models.value.first()

        val testAlert = NotificationAlert(
            id = "test_${System.currentTimeMillis()}",
            providerName = sampleProvider,
            modelName = matchingModel.name,
            title = "Avviso di prova · $sampleProvider",
            message = "Monitoraggio attivo su ${notif.watchedProviders.size} provider. Esempio: ${matchingModel.name} (${ScoringEngine.formatPrice(matchingModel.blendedPricePer1M)}/1M · ${matchingModel.outputTokensPerSec.toInt()} tok/s).",
            type = NotificationAlertType.PRICE_DROP,
            timestampMillis = System.currentTimeMillis()
        )

        val shown = ModelCheckNotifier.showAlert(getApplication(), testAlert)
        viewModelScope.launch {
            settingsStore.appendAlertHistory(listOf(testAlert))
        }
        _snackbarMessage.value = if (shown) {
            "Notifica di prova inviata per $sampleProvider!"
        } else {
            "Consenti il permesso notifiche Android per visualizzare il banner di sistema (salvata in cronologia)."
        }
    }

    fun clearAlertHistory() {
        viewModelScope.launch {
            settingsStore.clearAlertHistory()
            _snackbarMessage.value = "Cronologia notifiche svuotata."
        }
    }

    fun testAiConnection() {
        val current = _settings.value
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestMessage.value = null
            val res = analystEngine.testConnection(current)
            _isTestingConnection.value = false
            _connectionTestMessage.value = res.fold(
                onSuccess = { "OK: $it" },
                onFailure = { "Errore: ${it.message}" }
            )
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
