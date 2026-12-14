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
import com.modelcheck.app.model.PresetProfile
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.model.SortOption
import com.modelcheck.app.model.ThemeMode
import com.modelcheck.app.model.UserSettings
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
    val selectedModelAId: String = "claude-fable-5-2",
    val selectedModelBId: String = "gpt-6-3-astra",
    val comparison: ComparisonResult? = null,
    val detailModelId: String? = null,
    val showBenchmarkSheet: Boolean = false,
    val showParetoChart: Boolean = true,
    val leaderboardCommentary: AiCommentaryState = AiCommentaryState(),
    val duelCommentary: AiCommentaryState = AiCommentaryState(),
    val syncState: DataSyncState = DataSyncState(),
    val settings: UserSettings = UserSettings(),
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
    private val _modelAId = MutableStateFlow("claude-fable-5-2")
    private val _modelBId = MutableStateFlow("gpt-6-3-astra")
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

    private val _uiState = MutableStateFlow(ModelCheckUiState())
    val uiState: StateFlow<ModelCheckUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val savedBenchmarks = settingsStore.selectedBenchmarks.first()
            _scoringConfig.update { it.copy(selectedBenchmarkIds = savedBenchmarks) }
        }

        viewModelScope.launch {
            combine(
                combine(_models, _scoringConfig, _modelAId, _modelBId) { m, cfg, aId, bId ->
                    Quad(m, cfg, aId, bId)
                },
                combine(_detailModelId, _showBenchmarkSheet, _showParetoChart, _syncState) { det, sheet, pareto, sync ->
                    Quad(det, sheet, pareto, sync)
                },
                combine(_leaderboardAiOverride, _duelAiOverride, _settings) { lbAi, duelAi, set ->
                    Triple(lbAi, duelAi, set)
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

    fun selectAllBenchmarks() {
        val allIds = ModelDataset.benchmarks.map { it.id }.toSet()
        _leaderboardAiOverride.value = null
        _duelAiOverride.value = null
        _scoringConfig.update {
            it.copy(selectedBenchmarkIds = allIds, activePreset = null)
        }
        viewModelScope.launch { settingsStore.saveSelectedBenchmarks(allIds) }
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
            _snackbarMessage.value = "Sync completata: ${outcome.statusNote}"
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
