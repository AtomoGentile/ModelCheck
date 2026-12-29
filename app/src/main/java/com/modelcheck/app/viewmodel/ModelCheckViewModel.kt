package com.modelcheck.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.modelcheck.app.BuildConfig
import com.modelcheck.app.data.AiAnalystEngine
import com.modelcheck.app.data.AppUpdateManager
import com.modelcheck.app.data.AppUpdateState
import com.modelcheck.app.data.InstallLaunchResult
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
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.NotificationAlert
import com.modelcheck.app.model.NotificationAlertType
import com.modelcheck.app.model.NotificationSettings
import com.modelcheck.app.model.OpenWeightSizeBucket
import com.modelcheck.app.model.OverlapWarning
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.RankingViewMode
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
import java.io.File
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
    val multiCompareIds: List<String> = listOf("claude-opus-5-6", "gpt-6-3-astra", "gemini-4-neon"),
    val multiCompareRanked: List<RankedModel> = emptyList(),
    val openWeightBucket: OpenWeightSizeBucket = OpenWeightSizeBucket.ALL,
    val openWeightsAllRanked: List<RankedModel> = emptyList(),
    val detailModelId: String? = null,
    val showBenchmarkSheet: Boolean = false,
    val showCharts: Boolean = false,
    val leaderboardCommentary: AiCommentaryState = AiCommentaryState(),
    val duelCommentary: AiCommentaryState = AiCommentaryState(),
    val syncState: DataSyncState = DataSyncState(),
    val updateState: AppUpdateState = AppUpdateState(currentVersion = BuildConfig.VERSION_NAME),
    val settings: UserSettings = UserSettings(),
    val alertHistory: List<NotificationAlert> = emptyList(),
    val connectionTestMessage: String? = null,
    val isTestingConnection: Boolean = false,
    val snackbarMessage: String? = null
) {
    val detailRankedModel: RankedModel?
        get() = detailModelId?.let { keyOrId ->
            rankedModels.firstOrNull { it.entryKey == keyOrId }
                ?: rankedModels.filter { it.model.id == keyOrId }.maxByOrNull { it.performanceScore }
                ?: allModels.firstOrNull { it.id == keyOrId }?.let { model ->
                    ScoringEngine.rankModels(
                        allModels,
                        benchmarks,
                        scoringConfig.copy(
                            openWeightsOnly = false,
                            flashOnly = false,
                            expandReasoningLevels = false,
                            selectedCreators = emptySet(),
                            maxBlendedPrice = null,
                            minTokensPerSec = null,
                            searchQuery = ""
                        )
                    ).firstOrNull { it.model.id == model.id }
                }
        }

    val availableCreators: List<String>
        get() = allModels.map { it.creator }.distinct().sorted()
}

class ModelCheckViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val liveDataFetcher = LiveDataFetcher()
    private val analystEngine = AiAnalystEngine()
    private val appUpdateManager = AppUpdateManager()

    private val _models = MutableStateFlow(ModelDataset.models)
    private val _scoringConfig = MutableStateFlow(ScoringConfig())
    private val _modelAId = MutableStateFlow("claude-fable-5-2")
    private val _modelBId = MutableStateFlow("gpt-6-3-astra")
    private val _multiCompareIds = MutableStateFlow(listOf("claude-opus-5-6", "gpt-6-3-astra", "gemini-4-neon"))
    private val _openWeightBucket = MutableStateFlow(OpenWeightSizeBucket.ALL)
    private val _detailModelId = MutableStateFlow<String?>(null)
    private val _showBenchmarkSheet = MutableStateFlow(false)
    private val _showCharts = MutableStateFlow(false)
    private val _syncState = MutableStateFlow(DataSyncState())
    private val _updateState = MutableStateFlow(AppUpdateState(currentVersion = BuildConfig.VERSION_NAME))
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
            val matchedDomain = DomainSection.entries.firstOrNull { it.benchmarkIds == savedBenchmarks }
                ?: DomainSection.OVERALL
            _scoringConfig.update {
                it.copy(
                    activeDomain = matchedDomain,
                    selectedBenchmarkIds = savedBenchmarks
                )
            }
            val savedCustomModels = settingsStore.customModels.first()
            val savedOverrides = settingsStore.openWeightsOverrides.first()
            if (savedCustomModels.isNotEmpty() || savedOverrides.isNotEmpty()) {
                _models.update { current ->
                    applyUserModelAdjustments(current, savedCustomModels, savedOverrides)
                }
            }
            val initialSettings = settingsStore.userSettings.first()
            SyncScheduler.applySchedule(application, initialSettings.notifications)
            if (initialSettings.autoCheckUpdates) {
                checkForAppUpdates(manual = false, includeBetaOverride = initialSettings.includeBetaUpdates)
            }
            syncLiveData(silent = true)
        }

        viewModelScope.launch {
            combine(
                combine(_models, _scoringConfig, _modelAId, _modelBId) { m, cfg, aId, bId ->
                    Quad(m, cfg, aId, bId)
                },
                combine(_detailModelId, _showBenchmarkSheet, _showCharts, _syncState) { det, sheet, charts, sync ->
                    Quad(det, sheet, charts, sync)
                },
                combine(_leaderboardAiOverride, _duelAiOverride, _settings, _alertHistory) { lbAi, duelAi, set, hist ->
                    Quad(lbAi, duelAi, set, hist)
                },
                combine(_connectionTestMessage, _isTestingConnection, _snackbarMessage, _updateState) { testMsg, testing, snack, upd ->
                    Quad(testMsg, testing, snack, upd)
                },
                combine(_multiCompareIds, _openWeightBucket) { mcIds, owBucket ->
                    mcIds to owBucket
                }
            ) { core, uiFlags, aiAndSettings, feedback, extra ->
                val models = core.first
                val config = core.second
                val modelAId = core.third
                val modelBId = core.fourth
                val multiCompareIds = extra.first
                val openWeightBucket = extra.second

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

                val unfilteredDomainRanked = ScoringEngine.rankModels(
                    models = models,
                    benchmarks = ModelDataset.benchmarks,
                    config = config.copy(
                        openWeightsOnly = false,
                        flashOnly = false,
                        expandReasoningLevels = false,
                        selectedCreators = emptySet(),
                        maxBlendedPrice = null,
                        minTokensPerSec = null,
                        searchQuery = ""
                    )
                )
                val unfilteredById = unfilteredDomainRanked.associateBy { it.model.id }
                val validMultiIds = multiCompareIds.filter { it in unfilteredById }.ifEmpty {
                    unfilteredDomainRanked.take(3).map { it.model.id }
                }
                val multiCompareRanked = validMultiIds.mapNotNull { unfilteredById[it] }
                val openWeightsAllRanked = ScoringEngine.rankModels(
                    models = models,
                    benchmarks = ModelDataset.benchmarks,
                    config = config.copy(
                        openWeightsOnly = true,
                        flashOnly = false,
                        expandReasoningLevels = false,
                        selectedCreators = emptySet(),
                        maxBlendedPrice = null,
                        minTokensPerSec = null,
                        searchQuery = ""
                    )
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
                    multiCompareIds = validMultiIds,
                    multiCompareRanked = multiCompareRanked,
                    openWeightBucket = openWeightBucket,
                    openWeightsAllRanked = openWeightsAllRanked,
                    detailModelId = uiFlags.first,
                    showBenchmarkSheet = uiFlags.second,
                    showCharts = uiFlags.third,
                    syncState = uiFlags.fourth,
                    updateState = feedback.fourth,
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

    fun selectDomain(domain: DomainSection) {
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update {
            it.copy(
                activeDomain = domain,
                selectedBenchmarkIds = domain.benchmarkIds
            )
        }
        viewModelScope.launch { settingsStore.saveSelectedBenchmarks(domain.benchmarkIds) }
    }

    fun selectRankingViewMode(mode: RankingViewMode) {
        _leaderboardAiOverride.value = null
        _scoringConfig.update {
            it.copy(
                rankingViewMode = mode,
                sortOption = null // automatically align sort with selected view mode
            )
        }
    }

    fun toggleBenchmark(benchmarkId: String) {
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        val byId = ModelDataset.benchmarks.associateBy { it.id }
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
                if (current.antiDoubleCountingEnabled) {
                    val added = byId[benchmarkId]
                    val conflicts = nextSet.filter { otherId ->
                        otherId != benchmarkId && (
                            otherId in (added?.overlapsWithIds ?: emptySet()) ||
                                benchmarkId in (byId[otherId]?.overlapsWithIds ?: emptySet())
                            )
                    }
                    if (conflicts.isNotEmpty()) {
                        nextSet.removeAll(conflicts.toSet())
                        val removedNames = conflicts.mapNotNull { byId[it]?.shortName }.joinToString(", ")
                        _snackbarMessage.value = "Disattivato $removedNames (sovrapposto a ${added?.shortName ?: benchmarkId})"
                    }
                }
            }
            viewModelScope.launch { settingsStore.saveSelectedBenchmarks(nextSet) }
            current.copy(selectedBenchmarkIds = nextSet)
        }
    }

    fun selectIndependentBenchmarks() {
        val independentIds = DomainSection.OVERALL.benchmarkIds
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update {
            it.copy(
                activeDomain = DomainSection.OVERALL,
                selectedBenchmarkIds = independentIds
            )
        }
        viewModelScope.launch { settingsStore.saveSelectedBenchmarks(independentIds) }
    }

    fun toggleAntiDoubleCounting() {
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update { current ->
            val nextEnabled = !current.antiDoubleCountingEnabled
            val nextSet = current.selectedBenchmarkIds.toMutableSet()
            if (nextEnabled) {
                val overlaps = ScoringEngine.detectOverlaps(nextSet, ModelDataset.benchmarks)
                overlaps.forEach { w ->
                    if (nextSet.size > 1) nextSet.remove(w.overlappingBenchmark.id)
                }
                if (nextSet != current.selectedBenchmarkIds) {
                    viewModelScope.launch { settingsStore.saveSelectedBenchmarks(nextSet) }
                }
            }
            current.copy(
                antiDoubleCountingEnabled = nextEnabled,
                selectedBenchmarkIds = nextSet
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _scoringConfig.update { it.copy(searchQuery = query) }
    }

    fun updateSortOption(option: SortOption) {
        val mappedMode = when (option) {
            SortOption.PERFORMANCE -> RankingViewMode.PERFORMANCE
            SortOption.VALUE -> RankingViewMode.VALUE
            SortOption.SPEED -> RankingViewMode.SPEED
            else -> _scoringConfig.value.rankingViewMode
        }
        _scoringConfig.update {
            it.copy(
                rankingViewMode = mappedMode,
                sortOption = option
            )
        }
    }

    fun toggleOpenWeightsOnly() {
        _leaderboardAiOverride.value = null
        _scoringConfig.update { it.copy(openWeightsOnly = !it.openWeightsOnly) }
    }

    fun toggleFlashOnly() {
        _leaderboardAiOverride.value = null
        _scoringConfig.update { it.copy(flashOnly = !it.flashOnly) }
    }

    fun toggleExpandReasoningLevels() {
        _leaderboardAiOverride.value = null
        _scoringConfig.update { it.copy(expandReasoningLevels = !it.expandReasoningLevels) }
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
                flashOnly = false,
                selectedCreators = emptySet(),
                maxBlendedPrice = null,
                minTokensPerSec = null,
                searchQuery = ""
            )
        }
    }

    fun toggleCharts() {
        _showCharts.update { !it }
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

    fun addMultiCompareModel(modelId: String) {
        _multiCompareIds.update { current ->
            if (modelId in current) return@update current
            if (current.size >= 5) {
                _snackbarMessage.value = "Puoi confrontare al massimo 5 modelli alla volta."
                current
            } else {
                current + modelId
            }
        }
    }

    fun removeMultiCompareModel(modelId: String) {
        _multiCompareIds.update { current ->
            if (current.size <= 2) {
                _snackbarMessage.value = "Mantieni almeno 2 modelli nel confronto."
                current
            } else {
                current.filterNot { it == modelId }
            }
        }
    }

    fun setMultiCompareModels(modelIds: List<String>) {
        val unique = modelIds.distinct().take(5)
        if (unique.size >= 2) {
            _multiCompareIds.value = unique
        }
    }

    fun selectOpenWeightBucket(bucket: OpenWeightSizeBucket) {
        _openWeightBucket.value = bucket
    }

    suspend fun lookupRemoteModel(query: String): AiModel? {
        return liveDataFetcher.lookupModelByNameOrId(query)
    }

    fun addCustomModel(model: AiModel) {
        viewModelScope.launch {
            settingsStore.saveCustomModel(model)
            settingsStore.setOpenWeightsOverride(model.id, model.openWeights)
            _models.update { current ->
                current.filterNot { it.id.equals(model.id, ignoreCase = true) } + model
            }
            val typeLabel = if (model.openWeights) "Open Weights" else "Proprietario"
            _snackbarMessage.value = "Aggiunto ${model.name} ($typeLabel · ${model.scores.size} benchmark)."
        }
    }

    fun setModelOpenWeights(modelId: String, openWeights: Boolean) {
        viewModelScope.launch {
            settingsStore.setOpenWeightsOverride(modelId, openWeights)
            var updatedModel: AiModel? = null
            _models.update { current ->
                current.map { m ->
                    if (m.id.equals(modelId, ignoreCase = true)) {
                        val nextTier = when {
                            openWeights && m.tier.equals("Frontier", ignoreCase = true) -> "Open"
                            !openWeights && m.tier.equals("Open", ignoreCase = true) -> "Frontier"
                            else -> m.tier
                        }
                        val next = m.copy(openWeights = openWeights, tier = nextTier)
                        updatedModel = next
                        next
                    } else m
                }
            }
            updatedModel?.let { next ->
                if (next.id.startsWith("custom-", ignoreCase = true)) {
                    settingsStore.saveCustomModel(next)
                }
                val label = if (openWeights) "Open Weights" else "Proprietario (Closed)"
                _snackbarMessage.value = "${next.name} spostato in $label."
            }
        }
    }

    fun deleteCustomModel(modelId: String) {
        viewModelScope.launch {
            settingsStore.deleteCustomModel(modelId)
            settingsStore.removeOpenWeightsOverride(modelId)
            _models.update { current -> current.filterNot { it.id.equals(modelId, ignoreCase = true) } }
            _snackbarMessage.value = "Modello personalizzato rimosso."
        }
    }

    private fun applyUserModelAdjustments(
        baseModels: List<AiModel>,
        customModels: List<AiModel>,
        openWeightsOverrides: Map<String, Boolean>
    ): List<AiModel> {
        val merged = baseModels.toMutableList()
        for (cm in customModels) {
            merged.removeAll { it.id.equals(cm.id, ignoreCase = true) }
            merged.add(cm)
        }
        if (openWeightsOverrides.isEmpty()) return merged
        return merged.map { m ->
            val override = openWeightsOverrides[m.id.lowercase(Locale.US)]
            if (override == null || override == m.openWeights) {
                m
            } else {
                val nextTier = when {
                    override && m.tier.equals("Frontier", ignoreCase = true) -> "Open"
                    !override && m.tier.equals("Open", ignoreCase = true) -> "Frontier"
                    else -> m.tier
                }
                m.copy(openWeights = override, tier = nextTier)
            }
        }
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

    fun syncLiveData(silent: Boolean = false) {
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
            val savedCustomModels = settingsStore.customModels.first()
            val savedOverrides = settingsStore.openWeightsOverrides.first()
            _models.value = applyUserModelAdjustments(
                baseModels = outcome.updatedModels,
                customModels = savedCustomModels,
                openWeightsOverrides = savedOverrides
            )
            val timeLabel = SimpleDateFormat("HH:mm", Locale.ITALY).format(Date())
            _syncState.value = DataSyncState(
                isSyncing = false,
                lastSyncLabel = "Live $timeLabel · ${outcome.statusNote}",
                syncedOpenRouterCount = outcome.openRouterMatches,
                syncedAaCount = outcome.aaMatches,
                errorMessage = null
            )
            _leaderboardAiOverride.value = null
            _duelAiOverride.value = null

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
                        if (ModelCheckNotifier.showAlert(getApplication(), alert)) firedCount++
                    }
                    settingsStore.appendAlertHistory(alerts)
                }
            }

            if (!silent || outcome.autoAddedCount > 0) {
                val alertSuffix = if (firedCount > 0) " · $firedCount avvisi inviati" else ""
                _snackbarMessage.value = if (silent && outcome.autoAddedCount > 0) {
                    "Aggiunti automaticamente ${outcome.autoAddedCount} nuovi modelli/checkpoint$alertSuffix"
                } else {
                    "Sync completata: ${outcome.statusNote}$alertSuffix"
                }
            }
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
            _leaderboardAiOverride.value = state.leaderboardCommentary.copy(isGenerating = true, error = null)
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
            _duelAiOverride.value = state.duelCommentary.copy(isGenerating = true, error = null)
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
                    } else it.aiBaseUrl
                )
            }
        }
    }

    fun updateAiCredentials(apiKey: String, baseUrl: String, modelName: String) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(aiApiKey = apiKey, aiBaseUrl = baseUrl, aiModelName = modelName)
            }
        }
    }

    fun updateDataKeys(aaApiKey: String, customFeedUrl: String) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(artificialAnalysisApiKey = aaApiKey, customFeedUrl = customFeedUrl)
            }
        }
    }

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
        viewModelScope.launch { settingsStore.appendAlertHistory(listOf(testAlert)) }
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

    // --- GitHub Releases In-App Auto-Updater ---

    fun updateAutoUpdatePrefs(autoCheck: Boolean, includeBeta: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings {
                it.copy(
                    autoCheckUpdates = autoCheck,
                    includeBetaUpdates = includeBeta
                )
            }
        }
    }

    fun checkForAppUpdates(manual: Boolean = true, includeBetaOverride: Boolean? = null) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        val includeBeta = includeBetaOverride ?: _settings.value.includeBetaUpdates
        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isChecking = true,
                    isUpToDate = false,
                    errorMessage = null,
                    dismissBanner = if (manual) false else it.dismissBanner
                )
            }
            val result = appUpdateManager.checkForUpdate(
                currentVersionName = BuildConfig.VERSION_NAME,
                includePrereleases = includeBeta
            )
            result.onSuccess { release ->
                _updateState.update {
                    it.copy(
                        isChecking = false,
                        availableRelease = release,
                        isUpToDate = release == null,
                        errorMessage = null,
                        dismissBanner = false
                    )
                }
                if (manual) {
                    _snackbarMessage.value = if (release != null) {
                        "Nuova versione trovata: ${release.tagName}"
                    } else {
                        "ModelCheck è già aggiornata (${BuildConfig.VERSION_NAME})."
                    }
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isChecking = false,
                        errorMessage = if (manual) err.message ?: "Errore controllo aggiornamenti" else null
                    )
                }
                if (manual) {
                    _snackbarMessage.value = "Impossibile controllare GitHub Releases: ${err.message}"
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val release = _updateState.value.availableRelease ?: return
        if (_updateState.value.isDownloading) return
        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                    readyApkPath = null,
                    errorMessage = null
                )
            }
            val res = appUpdateManager.downloadApk(
                context = getApplication(),
                release = release,
                onProgress = { progress, downloaded, total ->
                    _updateState.update {
                        it.copy(
                            downloadProgress = progress,
                            downloadedBytes = downloaded,
                            totalBytes = total
                        )
                    }
                }
            )
            res.onSuccess { apkFile ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 1f,
                        readyApkPath = apkFile.absolutePath
                    )
                }
                triggerApkInstall(apkFile)
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        errorMessage = err.message ?: "Errore durante il download dell'APK"
                    )
                }
            }
        }
    }

    fun installReadyApk() {
        val path = _updateState.value.readyApkPath ?: return
        triggerApkInstall(File(path))
    }

    private fun triggerApkInstall(apkFile: File) {
        when (appUpdateManager.launchApkInstaller(getApplication(), apkFile)) {
            InstallLaunchResult.LAUNCHED -> {
                _snackbarMessage.value = "Avvio installer Android per l'aggiornamento..."
            }
            InstallLaunchResult.NEEDS_INSTALL_PERMISSION -> {
                _snackbarMessage.value = "Consenti 'Installa app sconosciute' per ModelCheck, poi tocca 'Installa APK'."
            }
            InstallLaunchResult.FILE_MISSING -> {
                _updateState.update { it.copy(readyApkPath = null) }
                _snackbarMessage.value = "APK scaduto dalla cache: riprova a scaricare."
            }
        }
    }

    fun dismissUpdateBanner() {
        _updateState.update { it.copy(dismissBanner = true) }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
