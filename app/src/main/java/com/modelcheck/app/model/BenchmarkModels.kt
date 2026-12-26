package com.modelcheck.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class BenchmarkCategory(val labelIt: String) {
    COMPOSITE("Generale"),
    CODING("Coding"),
    REASONING("Ragionamento"),
    SCIENCE("Scienza"),
    ENTERPRISE("Enterprise"),
    CHAT("Chat & Arena")
}

/**
 * First-class domain sections mirroring the official sections on Artificial Analysis,
 * Vals AI, LMArena, LiveBench 2.0, and SWE-bench.
 */
enum class DomainSection(
    val id: String,
    val titleIt: String,
    val subtitleIt: String,
    val benchmarkIds: Set<String>,
    val siteMappingIt: String
) {
    OVERALL(
        id = "overall",
        titleIt = "Generale",
        subtitleIt = "4 valutatori indipendenti attivi senza sovrapposizioni",
        benchmarkIds = setOf("aa_intel", "vals_index", "lmarena", "livebench"),
        siteMappingIt = "AA Index v5.1 · Vals v2.3 · LMArena · LiveBench 2.0"
    ),
    CODING(
        id = "coding",
        titleIt = "Coding",
        subtitleIt = "Ingegneria software, agenti CLI e generazione codice",
        benchmarkIds = setOf("swe_pro", "terminal_bench", "livebench_coding"),
        siteMappingIt = "SWE-bench Pro · Terminal-Bench 4.1 · LiveBench Coding"
    ),
    REASONING(
        id = "reasoning",
        titleIt = "Ragionamento",
        subtitleIt = "Logica multi-step, matematica avanzata e problem solving",
        benchmarkIds = setOf("livebench_reasoning", "hle_diamond"),
        siteMappingIt = "LiveBench 2.0 Reasoning · HLE-Diamond"
    ),
    SCIENCE(
        id = "science",
        titleIt = "Scienza",
        subtitleIt = "Ricerca scientifica, analisi dataset e STEM avanzato",
        benchmarkIds = setOf("vals_science", "terminal_bench_science"),
        siteMappingIt = "Vals Science Index · Terminal-Bench Science"
    ),
    ENTERPRISE(
        id = "enterprise",
        titleIt = "Enterprise",
        subtitleIt = "Finanza, legale, fiscale e lavori professionali reali",
        benchmarkIds = setOf("vals_index", "livebench"),
        siteMappingIt = "Vals Index v2.3 (Finanza/Legal/Tax) · LiveBench 2.0"
    ),
    CHAT(
        id = "chat",
        titleIt = "Chat & Scrittura",
        subtitleIt = "Preferenze umane cieche 1v1 e qualità linguistica",
        benchmarkIds = setOf("lmarena", "livebench_language"),
        siteMappingIt = "LMArena Text Elo · LiveBench Language"
    )
}

/**
 * Clearly separates pure capability ranking from cost-efficiency (Value) and Speed rankings.
 */
enum class RankingViewMode(
    val id: String,
    val titleIt: String,
    val badgeIt: String,
    val descriptionIt: String
) {
    PERFORMANCE(
        id = "performance",
        titleIt = "Prestazioni",
        badgeIt = "QUALITÀ PURA",
        descriptionIt = "100% punteggi benchmark calibrati, zero interferenza di prezzo o velocità."
    ),
    VALUE(
        id = "value",
        titleIt = "Qualità / Prezzo",
        badgeIt = "MIGLIOR VALORE",
        descriptionIt = "Rapporto tra prestazioni nel dominio scelto e costo API blended ($/1M)."
    ),
    SPEED(
        id = "speed",
        titleIt = "Velocità",
        badgeIt = "REATTIVITÀ",
        descriptionIt = "Throughput di generazione (tok/s) e latenza al primo token (TTFT)."
    )
}

@Serializable
data class ReasoningEffortProfile(
    val level: String,                  // "none", "minimal", "low", "medium", "high", "xhigh", "max"
    val labelIt: String,                // Italian display label
    val isDefault: Boolean = false,
    val isBest: Boolean = false,
    val aaIndexV51: Double? = null,     // Artificial Analysis Intelligence Index v5.1 at this level
    val benchLeaderIndex: Double? = null, // BenchLeader Index v1.9 at this level
    val costPerTaskUsd: Double? = null, // Average cost per task ($) at this level
    val tokensPerTaskK: Double? = null, // Average output tokens (thousands) per task
    val timePerTaskMinutes: Double? = null // Average time per task (minutes)
)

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
    val lastUpdated: String,
    val isComposite: Boolean = false,
    val overlapsWithIds: Set<String> = emptySet(),
    val overlapNoteIt: String? = null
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
    val accentHex: Long = 0xFF4F46E5,
    val tier: String = "Frontier",
    val reasoningLevels: List<ReasoningEffortProfile> = emptyList(),
    val statusNoteIt: String? = null,
    val isAutoDiscovered: Boolean = false,
    val isCheckpoint: Boolean = false,
    val totalParamsB: Double? = null,
    val activeParamsB: Double? = null
) {
    val blendedPricePer1M: Double
        get() = (3.0 * inputPricePer1M + outputPricePer1M) / 4.0

    val fastestProvider: ProviderEndpoint?
        get() = providers.maxByOrNull { it.outputTokensPerSec }

    val cheapestProvider: ProviderEndpoint?
        get() = providers.minByOrNull { it.blendedPricePer1M }

    val bestReasoningProfile: ReasoningEffortProfile?
        get() {
            reasoningLevels.firstOrNull { it.isBest }?.let { return it }
            val aaLevels = reasoningLevels.filter { it.aaIndexV51 != null }
            if (aaLevels.isNotEmpty()) {
                return aaLevels.maxByOrNull { it.aaIndexV51!! }
            }
            return reasoningLevels.maxByOrNull { it.benchLeaderIndex ?: Double.NEGATIVE_INFINITY }
        }

    val inferredTotalParamsB: Double?
        get() {
            if (totalParamsB != null && totalParamsB > 0.0) return totalParamsB
            val m = PARAM_IN_NAME_REGEX.find(name) ?: return null
            val num = m.groupValues[1].toDoubleOrNull() ?: return null
            return if (m.groupValues[2].equals("T", ignoreCase = true)) num * 1000.0 else num
        }

    val sizeBucket: OpenWeightSizeBucket
        get() = OpenWeightSizeBucket.fromParamsB(inferredTotalParamsB)

    val sizeBadge: String?
        get() {
            val total = inferredTotalParamsB ?: return null
            val totalTxt = if (total >= 1000.0) {
                val t = total / 1000.0
                if (t % 1.0 < 0.05) "${t.toInt()}T" else String.format(java.util.Locale.US, "%.1fT", t)
            } else if (total % 1.0 < 0.05) {
                "${total.toInt()}B"
            } else {
                String.format(java.util.Locale.US, "%.1fB", total)
            }
            val active = activeParamsB?.takeIf { it > 0.0 }
            return if (active != null) {
                val aTxt = if (active % 1.0 < 0.05) "${active.toInt()}B" else String.format(java.util.Locale.US, "%.1fB", active)
                "$totalTxt · A$aTxt"
            } else {
                totalTxt
            }
        }

    val isFlashTier: Boolean
        get() = tier.equals("Flash", ignoreCase = true) ||
            tier.equals("Flash-Lite", ignoreCase = true) ||
            name.contains("Flash", ignoreCase = true) ||
            name.contains("Lite", ignoreCase = true) ||
            name.contains("Luna", ignoreCase = true) ||
            name.contains("Haiku", ignoreCase = true) ||
            name.contains("Nano", ignoreCase = true) ||
            name.contains("Ember", ignoreCase = true) ||
            name.contains("Helium", ignoreCase = true) ||
            name.contains("Hydrogen", ignoreCase = true)

    companion object {
        private val PARAM_IN_NAME_REGEX = Regex("(?<![A-Za-z0-9])(\\d+(?:\\.\\d+)?)\\s*([TB])(?![A-Za-z0-9])", RegexOption.IGNORE_CASE)
    }
}

enum class OpenWeightSizeBucket(
    val labelIt: String,
    val shortLabelIt: String,
    val descriptionIt: String
) {
    ALL("Tutte le taglie", "Tutte", "Tutti i modelli a pesi aperti pubblicati"),
    COMPACT("≤ 40B", "≤ 40B", "Ideali per GPU consumer / workstation singola (30–40B)"),
    MEDIUM("41B – 150B", "41–150B", "Taglia intermedia MoE o densa ad alta efficienza"),
    LARGE("151B – 500B", "151–500B", "Modelli grandi multi-GPU ad alte prestazioni"),
    FRONTIER("> 500B", "> 500B", "Flagship open-weight su cluster o API dedicate"),
    UNKNOWN("Altra taglia", "Altre", "Taglia parametri non ancora dichiarata");

    companion object {
        val selectableBuckets: List<OpenWeightSizeBucket>
            get() = listOf(ALL, COMPACT, MEDIUM, LARGE, FRONTIER)

        fun fromParamsB(paramsB: Double?): OpenWeightSizeBucket = when {
            paramsB == null || paramsB <= 0.0 -> UNKNOWN
            paramsB <= 40.0 -> COMPACT
            paramsB <= 150.0 -> MEDIUM
            paramsB <= 500.0 -> LARGE
            else -> FRONTIER
        }
    }
}

/**
 * Backward-compatible quick preset profiles mapped cleanly onto DomainSections + RankingViewModes.
 */
enum class PresetProfile(
    val id: String,
    val titleIt: String,
    val subtitleIt: String,
    val domain: DomainSection,
    val viewMode: RankingViewMode,
    val selectedBenchmarkIds: Set<String> = domain.benchmarkIds,
    val openWeightsOnly: Boolean = false
) {
    BALANCED(
        id = "balanced",
        titleIt = "Generale",
        subtitleIt = "Prestazioni pure sui 4 valutatori indipendenti",
        domain = DomainSection.OVERALL,
        viewMode = RankingViewMode.PERFORMANCE
    ),
    CODING_AGENTS(
        id = "coding",
        titleIt = "Coding",
        subtitleIt = "SWE-bench Pro, Terminal-Bench 4.1 e LiveBench Coding",
        domain = DomainSection.CODING,
        viewMode = RankingViewMode.PERFORMANCE
    ),
    REASONING(
        id = "reasoning",
        titleIt = "Ragionamento",
        subtitleIt = "LiveBench Reasoning, HLE-Diamond e AA Index",
        domain = DomainSection.REASONING,
        viewMode = RankingViewMode.PERFORMANCE
    ),
    SCIENCE(
        id = "science",
        titleIt = "Scienza",
        subtitleIt = "Vals Science Index e Terminal-Bench Science",
        domain = DomainSection.SCIENCE,
        viewMode = RankingViewMode.PERFORMANCE
    ),
    VALS_ENTERPRISE(
        id = "vals",
        titleIt = "Enterprise",
        subtitleIt = "Vals Index v2.3 (Finanza/Legal/Tax) e LiveBench 2.0",
        domain = DomainSection.ENTERPRISE,
        viewMode = RankingViewMode.PERFORMANCE
    ),
    CHAT(
        id = "chat",
        titleIt = "Chat & Arena",
        subtitleIt = "LMArena Text Elo e LiveBench Language",
        domain = DomainSection.CHAT,
        viewMode = RankingViewMode.PERFORMANCE
    ),
    BEST_VALUE(
        id = "value",
        titleIt = "Qualità / Prezzo",
        subtitleIt = "Miglior rapporto prestazioni su costo API ($/1M)",
        domain = DomainSection.OVERALL,
        viewMode = RankingViewMode.VALUE
    ),
    OPEN_WEIGHTS(
        id = "open",
        titleIt = "Open Weights",
        subtitleIt = "Solo modelli a pesi aperti e self-hostabili",
        domain = DomainSection.OVERALL,
        viewMode = RankingViewMode.PERFORMANCE,
        openWeightsOnly = true
    )
}
