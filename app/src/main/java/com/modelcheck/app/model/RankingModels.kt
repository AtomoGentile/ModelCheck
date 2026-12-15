package com.modelcheck.app.model

enum class SortOption(val labelIt: String) {
    COMPOSITE("Punteggio ModelCheck"),
    INTELLIGENCE("Solo Benchmark"),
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
    val selectedBenchmarkIds: Set<String> = PresetProfile.BALANCED.selectedBenchmarkIds,
    val benchmarkWeights: Map<String, Float> = emptyMap(),
    val qualityWeight: Float = PresetProfile.BALANCED.qualityWeight,
    val valueWeight: Float = PresetProfile.BALANCED.valueWeight,
    val speedWeight: Float = PresetProfile.BALANCED.speedWeight,
    val antiDoubleCountingEnabled: Boolean = true,
    val activePreset: PresetProfile? = PresetProfile.BALANCED,
    val openWeightsOnly: Boolean = false,
    val selectedCreators: Set<String> = emptySet(),
    val maxBlendedPrice: Double? = null,
    val minTokensPerSec: Double? = null,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.COMPOSITE
)

data class RankedModel(
    val rank: Int,
    val model: AiModel,
    val compositeScore: Double,      // 0..100 overall ModelCheck verdict
    val benchmarkScore: Double,      // 0..100 pure selected benchmark normalized score
    val valueScore: Double,          // 0..100 cost-efficiency normalized score
    val speedScore: Double,          // 0..100 throughput + low TTFT score
    val isParetoOptimal: Boolean,    // On Intelligence vs Cost Pareto frontier
    val normalizedScores: Map<String, Double>,
    val coveredBenchmarks: Int,
    val totalSelectedBenchmarks: Int
)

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
    val winnerSide: Int // -1 = A wins, 1 = B wins, 0 = tie
)

data class ComparisonResult(
    val rankedA: RankedModel,
    val rankedB: RankedModel,
    val benchmarkDuels: List<MetricDuel>,
    val operationalDuels: List<MetricDuel>,
    val roundsWonA: Int,
    val roundsWonB: Int,
    val ties: Int,
    val costRatioText: String,
    val speedRatioText: String,
    val overallWinnerSide: Int // -1 = A, 1 = B, 0 = tie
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
    val notifications: NotificationSettings = NotificationSettings()
)

data class DataSyncState(
    val isSyncing: Boolean = false,
    val lastSyncLabel: String = "Snapshot curato · Dic 2026",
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
