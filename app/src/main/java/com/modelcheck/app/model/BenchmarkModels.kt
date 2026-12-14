package com.modelcheck.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class BenchmarkCategory(val labelIt: String) {
    COMPOSITE("Indici Compositi"),
    ENTERPRISE("Lavoro Reale (Vals)"),
    CODING("Coding & Agenti"),
    PREFERENCE("Preferenza Umana"),
    REASONING("Scienza & Ragionamento")
}

@Serializable
data class BenchmarkSource(
    val id: String,
    val name: String,
    val shortName: String,
    val evaluator: String,
    val category: BenchmarkCategory,
    val descriptionIt: String,
    val unit: String,
    val minScale: Double,
    val maxScale: Double,
    val defaultWeight: Float = 1.0f,
    val sourceUrl: String,
    val lastUpdated: String
)

@Serializable
data class ProviderEndpoint(
    val providerName: String,
    val inputPricePer1M: Double,
    val outputPricePer1M: Double,
    val outputTokensPerSec: Double,
    val ttftSeconds: Double,
    val isOfficial: Boolean = false,
    val badge: String? = null
) {
    // Artificial Analysis standard blended price: 3 parts input + 1 part output
    val blendedPricePer1M: Double
        get() = (3.0 * inputPricePer1M + outputPricePer1M) / 4.0
}

@Serializable
data class AiModel(
    val id: String,
    val name: String,
    val creator: String,
    val family: String,
    val releaseDate: String,
    val openWeights: Boolean,
    val reasoningCapable: Boolean,
    val multimodal: Boolean,
    val contextWindowTokens: Int,
    val maxOutputTokens: Int,
    val inputPricePer1M: Double,
    val outputPricePer1M: Double,
    val outputTokensPerSec: Double,
    val ttftSeconds: Double,
    val scores: Map<String, Double>,
    val providers: List<ProviderEndpoint>,
    val bestForTag: String,
    val taglineIt: String,
    val strengthsIt: List<String>,
    val caveatsIt: List<String>,
    val openRouterId: String? = null,
    val aaSlug: String? = null,
    val accentHex: Long = 0xFF4F46E5
) {
    val blendedPricePer1M: Double
        get() = (3.0 * inputPricePer1M + outputPricePer1M) / 4.0

    val fastestProvider: ProviderEndpoint?
        get() = providers.maxByOrNull { it.outputTokensPerSec }

    val cheapestProvider: ProviderEndpoint?
        get() = providers.minByOrNull { it.blendedPricePer1M }
}

enum class PresetProfile(
    val id: String,
    val titleIt: String,
    val subtitleIt: String,
    val selectedBenchmarkIds: Set<String>,
    val qualityWeight: Float,
    val valueWeight: Float,
    val speedWeight: Float,
    val openWeightsOnly: Boolean = false
) {
    BALANCED(
        id = "balanced",
        titleIt = "Bilanciato",
        subtitleIt = "Tutti i valutatori principali in equilibrio",
        selectedBenchmarkIds = setOf(
            "aa_intel", "vals_index", "lmarena", "swe_pro",
            "aa_coding", "livebench", "vals_enterprise", "frontier_science"
        ),
        qualityWeight = 0.75f,
        valueWeight = 0.15f,
        speedWeight = 0.10f
    ),
    PURE_INTELLIGENCE(
        id = "pure_iq",
        titleIt = "Pura Intelligenza",
        subtitleIt = "Zero compromessi su qualità e ragionamento",
        selectedBenchmarkIds = setOf(
            "aa_intel", "vals_index", "lmarena", "swe_pro", "livebench", "frontier_science"
        ),
        qualityWeight = 1.0f,
        valueWeight = 0.0f,
        speedWeight = 0.0f
    ),
    CODING_AGENTS(
        id = "coding",
        titleIt = "Coding & Agenti",
        subtitleIt = "SWE-bench Pro, AA Coding e LiveBench 2.0",
        selectedBenchmarkIds = setOf("swe_pro", "aa_coding", "livebench", "aa_intel"),
        qualityWeight = 0.80f,
        valueWeight = 0.10f,
        speedWeight = 0.10f
    ),
    VALS_ENTERPRISE(
        id = "vals",
        titleIt = "Enterprise (Vals)",
        subtitleIt = "Finanza, legale, fiscale e conoscenza applicata",
        selectedBenchmarkIds = setOf("vals_index", "vals_enterprise", "aa_intel", "lmarena"),
        qualityWeight = 0.85f,
        valueWeight = 0.10f,
        speedWeight = 0.05f
    ),
    BEST_VALUE(
        id = "value",
        titleIt = "Qualità / Prezzo",
        subtitleIt = "Massima resa per dollaro speso",
        selectedBenchmarkIds = setOf("aa_intel", "vals_index", "swe_pro", "livebench"),
        qualityWeight = 0.45f,
        valueWeight = 0.45f,
        speedWeight = 0.10f
    ),
    TURBO_SPEED(
        id = "speed",
        titleIt = "Velocità Turbo",
        subtitleIt = "Token/sec e latenza TTFT per UX istantanee",
        selectedBenchmarkIds = setOf("aa_intel", "lmarena", "livebench"),
        qualityWeight = 0.40f,
        valueWeight = 0.15f,
        speedWeight = 0.45f
    ),
    OPEN_WEIGHTS(
        id = "open",
        titleIt = "Open Weights",
        subtitleIt = "Solo modelli a pesi aperti e self-hostabili",
        selectedBenchmarkIds = setOf(
            "aa_intel", "vals_index", "swe_pro", "aa_coding", "livebench", "frontier_science"
        ),
        qualityWeight = 0.70f,
        valueWeight = 0.20f,
        speedWeight = 0.10f,
        openWeightsOnly = true
    )
}
