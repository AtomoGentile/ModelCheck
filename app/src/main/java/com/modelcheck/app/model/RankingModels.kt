package com.modelcheck.app.model

enum class SortOption(val labelIt: String) {
    PERFORMANCE("Prestazioni Pure"),
    VALUE("Qualità / Prezzo"),
    SPEED("Velocità (tok/s)"),
    CHEAPEST("Costo più basso"),
    CONTEXT("Finestra contesto")
}

data class OverlapWarning(
    val primaryBenchmark: BenchmarkSource,
    val overlappingBenchmark: BenchmarkSource,
    val explanationIt: String
)

data class ScoringConfig(
    val activeDomain: DomainSection = DomainSection.OVERALL,
    val rankingViewMode: RankingViewMode = RankingViewMode.PERFORMANCE,
    val selectedBenchmarkIds: Set<String> = DomainSection.OVERALL.benchmarkIds,
    val benchmarkWeights: Map<String, Float> = emptyMap(),
    val antiDoubleCountingEnabled: Boolean = true,
    val openWeightsOnly: Boolean = false,
    val flashOnly: Boolean = false,
    val expandReasoningLevels: Boolean = false,
    val selectedCreators: Set<String> = emptySet(),
    val maxBlendedPrice: Double? = null,
    val minTokensPerSec: Double? = null,
    val searchQuery: String = "",
    val sortOption: SortOption? = null // null = automatically follow rankingViewMode
) {
    val effectiveSortOption: SortOption
        get() = sortOption ?: when (rankingViewMode) {
            RankingViewMode.PERFORMANCE -> SortOption.PERFORMANCE
            RankingViewMode.VALUE -> SortOption.VALUE
            RankingViewMode.SPEED -> SortOption.SPEED
        }
}

data class RankedModel(
    val rank: Int,
    val performanceRank: Int,        // Pure benchmark rank (1..N) independent of price/speed
    val valueRank: Int,              // Value/efficiency rank (1..N)
    val model: AiModel,
    val performanceScore: Double,    // 0..100 PURE calibrated benchmark capability score
    val valueScore: Double,          // 0..100 cost-efficiency score (performance vs log price)
    val speedScore: Double,          // 0..100 throughput + low TTFT score
    val isParetoOptimal: Boolean,    // On Performance vs Cost Pareto frontier
    val normalizedScores: Map<String, Double>,
    val coveredBenchmarks: Int,
    val totalSelectedBenchmarks: Int,
    val effortProfile: ReasoningEffortProfile? = null,
    val isExpandedEffort: Boolean = false,
    val effortSourceLabel: String? = null, // e.g. "AA v5.1" or "BenchLeader" (consistent across all efforts of a model)
    val effortSourceScore: Double? = null, // Raw score on effortSourceLabel for this exact effort level
    val effectiveBlendedPricePer1M: Double = model.blendedPricePer1M
) {
    val entryKey: String
        get() = if (effortProfile != null) "${model.id}_${effortProfile.level}" else model.id

    // Primary displayed score matches the active RankingViewMode
    fun scoreFor(mode: RankingViewMode): Double = when (mode) {
        RankingViewMode.PERFORMANCE -> performanceScore
        RankingViewMode.VALUE -> valueScore
        RankingViewMode.SPEED -> speedScore
    }
}

data class MetricDuel(
    val id: String,
    val label: String,
    val evaluator: String,
    val valueA: Double?,
    val valueB: Double?,
    val formattedA: String,
    val formattedB: String,
    val normalizedA: Double,
    val normalizedB: Double,
    val higherIsBetter: Boolean = true,
    val winnerSide: Int // -1 = A wins, 1 = B wins, 0 = tie / N/D
)

data class ComparisonResult(
    val rankedA: RankedModel,
    val rankedB: RankedModel,
    val benchmarkDuels: List<MetricDuel>,
    val operationalDuels: List<MetricDuel>,
    val benchmarkWinsA: Int,
    val benchmarkWinsB: Int,
    val benchmarkTies: Int,
    val operationalWinsA: Int,
    val operationalWinsB: Int,
    val costRatioText: String,
    val speedRatioText: String,
    val performanceWinnerSide: Int, // -1 = A, 1 = B, 0 = tie (PURE benchmarks)
    val valueWinnerSide: Int        // -1 = A, 1 = B, 0 = tie (Qualità / Prezzo)
)

enum class AiProviderType(
    val labelIt: String,
    val descriptionIt: String,
    val defaultModel: String,
    val defaultBaseUrl: String
) {
    LOCAL_ENGINE(
        labelIt = "Motore Locale Istantaneo",
        descriptionIt = "Analisi deterministica immediata offline senza API key né consumi.",
        defaultModel = "modelcheck-local-v1",
        defaultBaseUrl = ""
    ),
    GEMINI(
        labelIt = "Google Gemini API",
        descriptionIt = "Usa la tua chiave Google AI Studio per commenti e verdetti approfonditi.",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com"
    ),
    OPENAI(
        labelIt = "OpenAI API",
        descriptionIt = "Usa la tua chiave OpenAI (GPT-4o-mini / GPT-5-mini / GPT-6 Luna).",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1"
    ),
    OPENROUTER(
        labelIt = "OpenRouter API",
        descriptionIt = "Una sola chiave per qualsiasi modello su OpenRouter.",
        defaultModel = "google/gemini-2.5-flash",
        defaultBaseUrl = "https://openrouter.ai/api/v1"
    ),
    LOCAL_OLLAMA(
        labelIt = "AI Locale (Ollama / LM Studio)",
        descriptionIt = "Connetti un server compatibile OpenAI sulla tua rete Wi-Fi locale.",
        defaultModel = "qwen2.5:7b",
        defaultBaseUrl = "http://192.168.1.100:11434/v1"
    )
}

enum class ThemeMode(val labelIt: String) {
    SYSTEM("Sistema"),
    LIGHT("Chiaro"),
    DARK("Scuro")
}

@kotlinx.serialization.Serializable
enum class NotificationAlertType(val labelIt: String) {
    NEW_MODEL("Nuovo modello"),
    PRICE_DROP("Taglio prezzo"),
    RANK_CHANGE("Cambio podio"),
    SPEED_BOOST("Boost velocità")
}

@kotlinx.serialization.Serializable
data class NotificationAlert(
    val id: String,
    val providerName: String,
    val modelName: String,
    val title: String,
    val message: String,
    val type: NotificationAlertType,
    val timestampMillis: Long
)

data class NotificationSettings(
    val enabled: Boolean = false,
    val watchedProviders: Set<String> = setOf("Anthropic", "OpenAI", "Google", "DeepSeek", "OpenRouter"),
    val notifyNewModels: Boolean = true,
    val notifyPriceDrops: Boolean = true,
    val priceDropThresholdPercent: Int = 10,
    val notifyRankChanges: Boolean = true,
    val notifySpeedBoosts: Boolean = false,
    val checkIntervalHours: Int = 12
)

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val aiProviderType: AiProviderType = AiProviderType.LOCAL_ENGINE,
    val aiApiKey: String = "",
    val aiBaseUrl: String = AiProviderType.LOCAL_OLLAMA.defaultBaseUrl,
    val aiModelName: String = AiProviderType.GEMINI.defaultModel,
    val artificialAnalysisApiKey: String = "",
    val customFeedUrl: String = "",
    val autoCheckUpdates: Boolean = true,
    val includeBetaUpdates: Boolean = true,
    val notifications: NotificationSettings = NotificationSettings()
)

data class DataSyncState(
    val isSyncing: Boolean = false,
    val lastSyncLabel: String = "Verificato · 23 Dic 2026",
    val syncedOpenRouterCount: Int = 0,
    val syncedAaCount: Int = 0,
    val errorMessage: String? = null
)

data class AiCommentaryState(
    val text: String = "",
    val sourceLabel: String = "Motore Locale",
    val isGenerating: Boolean = false,
    val error: String? = null
)
