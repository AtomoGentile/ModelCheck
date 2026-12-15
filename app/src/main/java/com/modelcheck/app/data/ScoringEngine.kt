package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ComparisonResult
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.MetricDuel
import com.modelcheck.app.model.OverlapWarning
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.RankingViewMode
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.model.SortOption
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure, deterministic scoring engine built to eliminate two classic leaderboard distortions:
 *
 * 1. **Pure Performance vs. Cost/Speed Separation**:
 *    `performanceScore` is 100% pure benchmark capability (zero price/speed contamination).
 *    `valueScore` (Qualità / Prezzo) and `speedScore` (Velocità) are computed and ranked separately.
 *
 * 2. **Common-Anchor Linear Calibration**:
 *    Instead of computing raw Z-scores on different subsets of models per benchmark (which unfairly
 *    penalizes mid-tier models tested on hard/elite boards like Vals Index compared to weaker models
 *    that were never tested there), every benchmark is linearly aligned to the universal reference
 *    anchor (`aa_intel` normalized onto 0..100) using ONLY the overlapping models present on both!
 *    Result: a model that skips a benchmark gets neither an unfair bonus nor an unfair penalty,
 *    and every benchmark lives on the exact same capability scale.
 */
object ScoringEngine {

    private data class LinearCalibration(
        val slope: Double,
        val intercept: Double
    )

    fun detectOverlaps(
        selectedBenchmarkIds: Set<String>,
        benchmarks: List<BenchmarkSource>
    ): List<OverlapWarning> {
        val byId = benchmarks.associateBy { it.id }
        val seenPairs = mutableSetOf<Pair<String, String>>()
        val warnings = mutableListOf<OverlapWarning>()

        for (id in selectedBenchmarkIds) {
            val source = byId[id] ?: continue
            for (otherId in source.overlapsWithIds) {
                if (otherId !in selectedBenchmarkIds) continue
                val other = byId[otherId] ?: continue
                val key = if (id < otherId) id to otherId else otherId to id
                if (key in seenPairs) continue
                seenPairs += key

                val primary = if (source.isComposite && !other.isComposite) source else other
                val secondary = if (primary.id == source.id) other else source
                val note = primary.overlapNoteIt
                    ?: secondary.overlapNoteIt
                    ?: "${primary.shortName} e ${secondary.shortName} condividono sotto-test comuni."
                warnings += OverlapWarning(
                    primaryBenchmark = primary,
                    overlappingBenchmark = secondary,
                    explanationIt = note
                )
            }
        }
        return warnings
    }

    /**
     * Direct scale mapping (0..100) for single-benchmark visual progress bars.
     */
    fun normalizeBenchmarkScore(raw: Double, source: BenchmarkSource): Double {
        val span = max(0.0001, source.maxScale - source.minScale)
        return (((raw - source.minScale) / span) * 100.0).coerceIn(0.0, 100.0)
    }

    /**
     * Aligns every benchmark linearly onto a common 0..100 capability scale anchored by the
     * universal `aa_intel` coverage across the dataset (using shared-model mean & SD matching).
     *
     * Because calibration uses ONLY the models shared between benchmark B and the anchor,
     * a benchmark that only tests top models (like Vals Index or Terminal-Bench) maps its
     * mean/spread accurately into the top band (e.g. 70..95) instead of squashing good models
     * down to 40!
     */
    private fun calibrateBenchmarksToCommonAnchor(
        models: List<AiModel>,
        benchmarks: List<BenchmarkSource>
    ): Map<String, LinearCalibration> {
        val anchorSource = benchmarks.firstOrNull { it.id == "aa_intel" }
        // Reference anchor scale: maps aa_intel 40..66 -> ~42..96 smoothly
        fun anchorScaled(m: AiModel): Double? {
            val v = m.scores["aa_intel"] ?: return null
            val minA = anchorSource?.minScale ?: 30.0
            val maxA = anchorSource?.maxScale ?: 68.0
            return (((v - minA) / max(1.0, maxA - minA)) * 100.0).coerceIn(5.0, 100.0)
        }

        return benchmarks.associate { source ->
            if (source.id == "aa_intel") {
                val span = max(1.0, source.maxScale - source.minScale)
                val slope = 100.0 / span
                val intercept = -source.minScale * slope
                source.id to LinearCalibration(slope, intercept)
            } else {
                val paired = models.mapNotNull { m ->
                    val bVal = m.scores[source.id]
                    val aVal = anchorScaled(m)
                    if (bVal != null && aVal != null) bVal to aVal else null
                }
                if (paired.size >= 3) {
                    val meanB = paired.map { it.first }.average()
                    val meanA = paired.map { it.second }.average()
                    val sdB = sqrt(paired.sumOf { (it.first - meanB) * (it.first - meanB) } / paired.size)
                    val sdA = sqrt(paired.sumOf { (it.second - meanA) * (it.second - meanA) } / paired.size)
                    if (sdB > 0.05 && sdA > 0.05) {
                        val slope = sdA / sdB
                        val intercept = meanA - slope * meanB
                        source.id to LinearCalibration(slope, intercept)
                    } else {
                        val span = max(1.0, source.maxScale - source.minScale)
                        val slope = 100.0 / span
                        source.id to LinearCalibration(slope, -source.minScale * slope)
                    }
                } else {
                    val span = max(1.0, source.maxScale - source.minScale)
                    val slope = 100.0 / span
                    source.id to LinearCalibration(slope, -source.minScale * slope)
                }
            }
        }
    }

    private fun calibratedScore(
        raw: Double,
        source: BenchmarkSource,
        calibration: LinearCalibration?
    ): Double {
        if (calibration == null) return normalizeBenchmarkScore(raw, source)
        return (raw * calibration.slope + calibration.intercept).coerceIn(5.0, 100.0)
    }

    /**
     * Separate Cost-Efficiency (Qualità / Prezzo) score:
     * Rewards models that achieve high capability in the active domain at low blended $/1M.
     */
    fun computeValueScore(performanceScore: Double, blendedPrice: Double): Double {
        if (performanceScore <= 0.0) return 0.0
        val safePrice = max(0.05, blendedPrice)
        val logPrice = ln(safePrice / 0.08 + 1.0)
        // High quality + low log price = top value; weak models still stay below strong cheap models
        val raw = (performanceScore * 1.10) - (logPrice * 11.2) + 22.0
        return raw.coerceIn(5.0, 100.0)
    }

    /**
     * Separate Speed score combining output throughput (75%) and low TTFT latency (25%).
     */
    fun computeSpeedScore(tokensPerSec: Double, ttftSeconds: Double): Double {
        val tpsNorm = (ln(max(10.0, tokensPerSec) / 30.0) / ln(450.0 / 30.0) * 100.0).coerceIn(0.0, 100.0)
        val ttftNorm = ((2.0 - ttftSeconds.coerceIn(0.15, 2.0)) / (2.0 - 0.15) * 100.0).coerceIn(0.0, 100.0)
        return (tpsNorm * 0.75 + ttftNorm * 0.25).coerceIn(0.0, 100.0)
    }

    fun computeEffectiveWeights(
        activeBenchmarks: List<BenchmarkSource>,
        config: ScoringConfig
    ): Map<String, Double> {
        val activeIds = activeBenchmarks.map { it.id }.toSet()
        val overlaps = if (config.antiDoubleCountingEnabled) {
            detectOverlaps(activeIds, activeBenchmarks)
        } else {
            emptyList()
        }
        val dampenedIds = overlaps.map { it.overlappingBenchmark.id }.toSet()

        return activeBenchmarks.associate { source ->
            val baseWeight = (config.benchmarkWeights[source.id] ?: source.defaultWeight)
                .coerceAtLeast(0.05f)
                .toDouble()
            val multiplier = if (source.id in dampenedIds) 0.5 else 1.0
            source.id to (baseWeight * multiplier)
        }
    }

    fun rankModels(
        models: List<AiModel>,
        benchmarks: List<BenchmarkSource>,
        config: ScoringConfig
    ): List<RankedModel> {
        val activeBenchmarks = benchmarks.filter { it.id in config.selectedBenchmarkIds }
            .ifEmpty { benchmarks.filter { it.id in DomainSection.OVERALL.benchmarkIds } }

        val calibrations = calibrateBenchmarksToCommonAnchor(models, benchmarks)
        val effectiveWeights = computeEffectiveWeights(activeBenchmarks, config)

        // Step 1: Filter models
        val query = config.searchQuery.trim().lowercase(Locale.getDefault())
        val filtered = models.filter { m ->
            if (config.openWeightsOnly && !m.openWeights) return@filter false
            if (config.selectedCreators.isNotEmpty() && m.creator !in config.selectedCreators) return@filter false
            if (config.maxBlendedPrice != null && m.blendedPricePer1M > config.maxBlendedPrice) return@filter false
            if (config.minTokensPerSec != null && m.outputTokensPerSec < config.minTokensPerSec) return@filter false
            if (query.isNotEmpty()) {
                val hay = "${m.name} ${m.creator} ${m.family} ${m.bestForTag} ${m.providers.joinToString(" ") { it.providerName }}"
                    .lowercase(Locale.getDefault())
                if (query !in hay) return@filter false
            }
            true
        }

        // Step 2: Score every model purely on calibrated benchmarks, plus separate Value & Speed
        val scored = filtered.mapNotNull { model ->
            val normMap = mutableMapOf<String, Double>()
            var weightedSum = 0.0
            var coveredWeight = 0.0
            var covered = 0

            for (source in activeBenchmarks) {
                val rawVal = model.scores[source.id]
                if (rawVal != null) {
                    val cal = calibratedScore(rawVal, source, calibrations[source.id])
                    normMap[source.id] = cal
                    val w = effectiveWeights[source.id] ?: 1.0
                    weightedSum += cal * w
                    coveredWeight += w
                    covered++
                }
            }

            // In specialized domain sections (e.g. Science), hide models with 0 evaluated benchmarks
            // so the section leaderboard only ranks models actually tested in that domain!
            if (covered == 0) return@mapNotNull null

            val performanceScore = (weightedSum / coveredWeight).coerceIn(0.0, 100.0)
            val valueScore = computeValueScore(performanceScore, model.blendedPricePer1M)
            val speedScore = computeSpeedScore(model.outputTokensPerSec, model.ttftSeconds)

            RankedModel(
                rank = 0,
                performanceRank = 0,
                valueRank = 0,
                model = model,
                performanceScore = performanceScore,
                valueScore = valueScore,
                speedScore = speedScore,
                isParetoOptimal = false,
                normalizedScores = normMap,
                coveredBenchmarks = covered,
                totalSelectedBenchmarks = activeBenchmarks.size
            )
        }

        // Compute pure performance ranks & pure value ranks separately
        val perfRankById = scored.sortedByDescending { it.performanceScore }
            .mapIndexed { idx, rm -> rm.model.id to (idx + 1) }.toMap()
        val valRankById = scored.sortedByDescending { it.valueScore }
            .mapIndexed { idx, rm -> rm.model.id to (idx + 1) }.toMap()
        val paretoIds = computeParetoFrontierIds(scored)

        val enriched = scored.map { rm ->
            rm.copy(
                performanceRank = perfRankById[rm.model.id] ?: 0,
                valueRank = valRankById[rm.model.id] ?: 0,
                isParetoOptimal = rm.model.id in paretoIds
            )
        }

        val sorted = when (config.effectiveSortOption) {
            SortOption.PERFORMANCE -> enriched.sortedByDescending { it.performanceScore }
            SortOption.VALUE -> enriched.sortedByDescending { it.valueScore }
            SortOption.SPEED -> enriched.sortedByDescending { it.model.outputTokensPerSec }
            SortOption.CHEAPEST -> enriched.sortedBy { it.model.blendedPricePer1M }
            SortOption.CONTEXT -> enriched.sortedByDescending { it.model.contextWindowTokens }
        }

        return sorted.mapIndexed { index, item -> item.copy(rank = index + 1) }
    }

    fun computeParetoFrontierIds(items: List<RankedModel>): Set<String> {
        val pareto = mutableSetOf<String>()
        for (candidate in items) {
            val dominated = items.any { other ->
                other.model.id != candidate.model.id &&
                    other.performanceScore >= candidate.performanceScore &&
                    other.model.blendedPricePer1M <= candidate.model.blendedPricePer1M &&
                    (other.performanceScore > candidate.performanceScore ||
                        other.model.blendedPricePer1M < candidate.model.blendedPricePer1M)
            }
            if (!dominated) pareto += candidate.model.id
        }
        return pareto
    }

    fun compareModels(
        modelA: AiModel,
        modelB: AiModel,
        allRanked: List<RankedModel>,
        benchmarks: List<BenchmarkSource>,
        config: ScoringConfig
    ): ComparisonResult {
        val rankedById = allRanked.associateBy { it.model.id }
        val fallbackRanked = if (modelA.id !in rankedById || modelB.id !in rankedById) {
            rankModels(
                models = ModelDataset.models,
                benchmarks = benchmarks,
                config = config.copy(
                    openWeightsOnly = false,
                    selectedCreators = emptySet(),
                    maxBlendedPrice = null,
                    minTokensPerSec = null,
                    searchQuery = ""
                )
            ).associateBy { it.model.id }
        } else emptyMap()

        fun ensureRanked(model: AiModel): RankedModel {
            return rankedById[model.id] ?: fallbackRanked[model.id] ?: RankedModel(
                rank = 0,
                performanceRank = 0,
                valueRank = 0,
                model = model,
                performanceScore = 0.0,
                valueScore = 0.0,
                speedScore = computeSpeedScore(model.outputTokensPerSec, model.ttftSeconds),
                isParetoOptimal = false,
                normalizedScores = emptyMap(),
                coveredBenchmarks = 0,
                totalSelectedBenchmarks = config.selectedBenchmarkIds.size
            )
        }

        val rankedA = ensureRanked(modelA)
        val rankedB = ensureRanked(modelB)

        val activeBenchmarks = benchmarks.filter { it.id in config.selectedBenchmarkIds }
            .ifEmpty { benchmarks.filter { it.id in DomainSection.OVERALL.benchmarkIds } }

        val benchmarkDuels = activeBenchmarks.map { source ->
            val valA = modelA.scores[source.id]
            val valB = modelB.scores[source.id]
            val normA = rankedA.normalizedScores[source.id] ?: valA?.let { normalizeBenchmarkScore(it, source) } ?: 0.0
            val normB = rankedB.normalizedScores[source.id] ?: valB?.let { normalizeBenchmarkScore(it, source) } ?: 0.0
            val winner = when {
                valA == null || valB == null -> 0
                abs(valA - valB) < 0.05 -> 0
                valA > valB -> -1
                else -> 1
            }
            MetricDuel(
                id = source.id,
                label = source.shortName,
                evaluator = source.evaluator,
                valueA = valA,
                valueB = valB,
                formattedA = formatBenchmarkVal(valA, source.unit),
                formattedB = formatBenchmarkVal(valB, source.unit),
                normalizedA = normA,
                normalizedB = normB,
                higherIsBetter = true,
                winnerSide = winner
            )
        }

        val maxPrice = max(modelA.blendedPricePer1M, modelB.blendedPricePer1M).coerceAtLeast(0.01)
        val maxTps = max(modelA.outputTokensPerSec, modelB.outputTokensPerSec).coerceAtLeast(1.0)
        val maxTtft = max(modelA.ttftSeconds, modelB.ttftSeconds).coerceAtLeast(0.1)
        val maxCtx = max(modelA.contextWindowTokens, modelB.contextWindowTokens).toDouble().coerceAtLeast(1.0)

        val operationalDuels = listOf(
            MetricDuel(
                id = "op_price",
                label = "Prezzo Blended / 1M",
                evaluator = "Costo (3:1 in/out)",
                valueA = modelA.blendedPricePer1M,
                valueB = modelB.blendedPricePer1M,
                formattedA = formatPrice(modelA.blendedPricePer1M),
                formattedB = formatPrice(modelB.blendedPricePer1M),
                normalizedA = ((1.0 - (modelA.blendedPricePer1M / (maxPrice * 1.15))) * 100.0).coerceIn(8.0, 100.0),
                normalizedB = ((1.0 - (modelB.blendedPricePer1M / (maxPrice * 1.15))) * 100.0).coerceIn(8.0, 100.0),
                higherIsBetter = false,
                winnerSide = compareLowerBetter(modelA.blendedPricePer1M, modelB.blendedPricePer1M, 0.01)
            ),
            MetricDuel(
                id = "op_speed",
                label = "Velocità Output",
                evaluator = "Throughput medio",
                valueA = modelA.outputTokensPerSec,
                valueB = modelB.outputTokensPerSec,
                formattedA = "${modelA.outputTokensPerSec.toInt()} tok/s",
                formattedB = "${modelB.outputTokensPerSec.toInt()} tok/s",
                normalizedA = (modelA.outputTokensPerSec / maxTps * 100.0).coerceIn(0.0, 100.0),
                normalizedB = (modelB.outputTokensPerSec / maxTps * 100.0).coerceIn(0.0, 100.0),
                higherIsBetter = true,
                winnerSide = compareHigherBetter(modelA.outputTokensPerSec, modelB.outputTokensPerSec, 3.0)
            ),
            MetricDuel(
                id = "op_ttft",
                label = "Latenza (TTFT)",
                evaluator = "Tempo al 1° token",
                valueA = modelA.ttftSeconds,
                valueB = modelB.ttftSeconds,
                formattedA = String.format(Locale.US, "%.2fs", modelA.ttftSeconds),
                formattedB = String.format(Locale.US, "%.2fs", modelB.ttftSeconds),
                normalizedA = ((1.0 - (modelA.ttftSeconds / (maxTtft * 1.2))) * 100.0).coerceIn(10.0, 100.0),
                normalizedB = ((1.0 - (modelB.ttftSeconds / (maxTtft * 1.2))) * 100.0).coerceIn(10.0, 100.0),
                higherIsBetter = false,
                winnerSide = compareLowerBetter(modelA.ttftSeconds, modelB.ttftSeconds, 0.04)
            ),
            MetricDuel(
                id = "op_context",
                label = "Finestra Contesto",
                evaluator = "Token supportati",
                valueA = modelA.contextWindowTokens.toDouble(),
                valueB = modelB.contextWindowTokens.toDouble(),
                formattedA = formatContext(modelA.contextWindowTokens),
                formattedB = formatContext(modelB.contextWindowTokens),
                normalizedA = (modelA.contextWindowTokens / maxCtx * 100.0).coerceIn(0.0, 100.0),
                normalizedB = (modelB.contextWindowTokens / maxCtx * 100.0).coerceIn(0.0, 100.0),
                higherIsBetter = true,
                winnerSide = compareHigherBetter(
                    modelA.contextWindowTokens.toDouble(),
                    modelB.contextWindowTokens.toDouble(),
                    1000.0
                )
            )
        )

        val benchWinsA = benchmarkDuels.count { it.winnerSide == -1 }
        val benchWinsB = benchmarkDuels.count { it.winnerSide == 1 }
        val benchTies = benchmarkDuels.count { it.winnerSide == 0 }
        val opWinsA = operationalDuels.count { it.winnerSide == -1 }
        val opWinsB = operationalDuels.count { it.winnerSide == 1 }

        val priceRatio = if (modelA.blendedPricePer1M > 0.0 && modelB.blendedPricePer1M > 0.0) {
            val minP = min(modelA.blendedPricePer1M, modelB.blendedPricePer1M)
            val maxP = max(modelA.blendedPricePer1M, modelB.blendedPricePer1M)
            val ratio = maxP / minP
            if (ratio < 1.08) {
                "Listino token equivalente"
            } else if (modelA.blendedPricePer1M < modelB.blendedPricePer1M) {
                "${modelA.name} costa ${String.format(Locale.US, "%.1fx", ratio)} in meno"
            } else {
                "${modelB.name} costa ${String.format(Locale.US, "%.1fx", ratio)} in meno"
            }
        } else "N/D"

        val speedRatio = run {
            val minS = min(modelA.outputTokensPerSec, modelB.outputTokensPerSec).coerceAtLeast(1.0)
            val maxS = max(modelA.outputTokensPerSec, modelB.outputTokensPerSec)
            val ratio = maxS / minS
            if (ratio < 1.08) {
                "Velocità simile"
            } else if (modelA.outputTokensPerSec > modelB.outputTokensPerSec) {
                "${modelA.name} è ${String.format(Locale.US, "%.1fx", ratio)} più veloce"
            } else {
                "${modelB.name} è ${String.format(Locale.US, "%.1fx", ratio)} più veloce"
            }
        }

        val perfWinner = when {
            abs(rankedA.performanceScore - rankedB.performanceScore) < 0.35 -> 0
            rankedA.performanceScore > rankedB.performanceScore -> -1
            else -> 1
        }
        val valueWinner = when {
            abs(rankedA.valueScore - rankedB.valueScore) < 0.5 -> 0
            rankedA.valueScore > rankedB.valueScore -> -1
            else -> 1
        }

        return ComparisonResult(
            rankedA = rankedA,
            rankedB = rankedB,
            benchmarkDuels = benchmarkDuels,
            operationalDuels = operationalDuels,
            benchmarkWinsA = benchWinsA,
            benchmarkWinsB = benchWinsB,
            benchmarkTies = benchTies,
            operationalWinsA = opWinsA,
            operationalWinsB = opWinsB,
            costRatioText = priceRatio,
            speedRatioText = speedRatio,
            performanceWinnerSide = perfWinner,
            valueWinnerSide = valueWinner
        )
    }

    private fun compareHigherBetter(a: Double, b: Double, eps: Double): Int = when {
        abs(a - b) <= eps -> 0
        a > b -> -1
        else -> 1
    }

    private fun compareLowerBetter(a: Double, b: Double, eps: Double): Int = when {
        abs(a - b) <= eps -> 0
        a < b -> -1
        else -> 1
    }

    fun formatBenchmarkVal(value: Double?, unit: String): String {
        if (value == null) return "N/D"
        return when (unit) {
            "Elo" -> "${value.toInt()}"
            "%" -> String.format(Locale.US, "%.1f%%", value)
            else -> String.format(Locale.US, "%.1f", value)
        }
    }

    fun formatPrice(pricePer1M: Double): String {
        return String.format(Locale.US, "$%.2f", pricePer1M)
    }

    fun formatContext(tokens: Int): String {
        return when {
            tokens >= 1_000_000 -> "${tokens / 1_000_000}M"
            else -> "${tokens / 1_000}K"
        }
    }
}
