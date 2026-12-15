package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ComparisonResult
import com.modelcheck.app.model.MetricDuel
import com.modelcheck.app.model.OverlapWarning
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.model.SortOption
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure, deterministic multi-benchmark scoring engine featuring:
 * 1. Statistical Z-score standardization per benchmark (every evaluator has equal real variance,
 *    preventing wide-scale benchmarks from silently overpowering tight-scale ones).
 * 2. Anti-double-counting overlap detection & automatic dampening when composite indexes and their
 *    component sub-benchmarks are selected simultaneously.
 * 3. Coverage-aware Bayesian shrinkage for missing ("N/D") benchmarks so models evaluated on fewer
 *    benchmarks cannot artificially jump ahead of fully-tested models.
 */
object ScoringEngine {

    private data class BenchmarkStats(
        val mean: Double,
        val stdDev: Double
    )

    /**
     * Detects pairs of currently selected benchmarks that share underlying sub-tests.
     */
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
     * Fallback min-max normalization used only when rendering a single-benchmark progress bar
     * without peer statistics.
     */
    fun normalizeBenchmarkScore(raw: Double, source: BenchmarkSource): Double {
        val span = max(0.0001, source.maxScale - source.minScale)
        val normalized = ((raw - source.minScale) / span) * 100.0
        return normalized.coerceIn(0.0, 100.0)
    }

    /**
     * Computes empirical mean & standard deviation across all models that have a published score
     * on each benchmark so every benchmark contributes equal statistical spread.
     */
    private fun computeBenchmarkStats(
        models: List<AiModel>,
        benchmarks: List<BenchmarkSource>
    ): Map<String, BenchmarkStats> {
        return benchmarks.associate { source ->
            val values = models.mapNotNull { it.scores[source.id] }
            if (values.size >= 2) {
                val mean = values.average()
                val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
                val sd = sqrt(variance).coerceAtLeast(0.5)
                source.id to BenchmarkStats(mean = mean, stdDev = sd)
            } else {
                val mid = (source.minScale + source.maxScale) / 2.0
                val sd = ((source.maxScale - source.minScale) / 4.0).coerceAtLeast(1.0)
                source.id to BenchmarkStats(mean = mid, stdDev = sd)
            }
        }
    }

    /**
     * Maps a raw score to 0..100 via standardized Z-score (mean = 65, SD = 16).
     * Guarantees a +1 SD lead on AA Intelligence Index counts identically to a +1 SD lead on
     * Vals Index, LMArena Elo, LiveBench 2.0, or SWE-bench Pro.
     */
    private fun standardizeScore(
        raw: Double,
        source: BenchmarkSource,
        stats: BenchmarkStats?
    ): Double {
        if (stats == null) return normalizeBenchmarkScore(raw, source)
        val z = (raw - stats.mean) / stats.stdDev
        return (65.0 + z * 16.0).coerceIn(5.0, 100.0)
    }

    /**
     * Log-scaled cost efficiency: compares benchmark quality against blended price per 1M tokens.
     */
    fun computeValueScore(benchmarkScore: Double, blendedPrice: Double): Double {
        val safePrice = max(0.05, blendedPrice)
        val logPrice = ln(safePrice / 0.08 + 1.0)
        val raw = (benchmarkScore * 1.15) - (logPrice * 11.5) + 18.0
        return raw.coerceIn(0.0, 100.0)
    }

    /**
     * Speed score combining output throughput (tok/s, 75%) and low Time-To-First-Token (25%).
     */
    fun computeSpeedScore(tokensPerSec: Double, ttftSeconds: Double): Double {
        val tpsNorm = (ln(max(10.0, tokensPerSec) / 30.0) / ln(450.0 / 30.0) * 100.0).coerceIn(0.0, 100.0)
        val ttftNorm = ((2.0 - ttftSeconds.coerceIn(0.15, 2.0)) / (2.0 - 0.15) * 100.0).coerceIn(0.0, 100.0)
        return (tpsNorm * 0.75 + ttftNorm * 0.25).coerceIn(0.0, 100.0)
    }

    /**
     * Computes effective weight per benchmark, dampening overlapping sub-benchmarks by 0.5x
     * whenever antiDoubleCountingEnabled is active so no underlying test gets counted twice.
     */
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
            .ifEmpty { benchmarks.filter { it.id in com.modelcheck.app.model.PresetProfile.BALANCED.selectedBenchmarkIds } }

        // Always compute peer stats across the FULL dataset so filtering by creator/price
        // doesn't distort relative standardized scores.
        val peerStats = computeBenchmarkStats(models, activeBenchmarks)
        val effectiveWeights = computeEffectiveWeights(activeBenchmarks, config)
        val totalPossibleWeight = effectiveWeights.values.sum().coerceAtLeast(0.001)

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

        // Step 2: Score every model with coverage-aware shrinkage
        val totalAxisWeight = max(0.001f, config.qualityWeight + config.valueWeight + config.speedWeight)
        val qW = config.qualityWeight / totalAxisWeight
        val vW = config.valueWeight / totalAxisWeight
        val sW = config.speedWeight / totalAxisWeight

        val rawRanked = filtered.map { model ->
            val normMap = mutableMapOf<String, Double>()
            var weightedSum = 0.0
            var coveredWeight = 0.0
            var covered = 0

            for (source in activeBenchmarks) {
                val rawVal = model.scores[source.id]
                if (rawVal != null) {
                    val std = standardizeScore(rawVal, source, peerStats[source.id])
                    normMap[source.id] = std
                    val w = effectiveWeights[source.id] ?: 1.0
                    weightedSum += std * w
                    coveredWeight += w
                    covered++
                }
            }

            // Coverage-aware shrinkage: if a model lacks scores on some selected benchmarks,
            // missing weight shrinks gently toward neutral baseline (52.0) rather than letting
            // a 1-benchmark partial model outrank fully-tested models.
            val benchmarkScore = if (coveredWeight > 0.0) {
                val missingWeight = (totalPossibleWeight - coveredWeight).coerceAtLeast(0.0)
                val observedAvg = weightedSum / coveredWeight
                val shrinkagePrior = min(observedAvg, 52.0)
                ((weightedSum + (missingWeight * 0.35) * shrinkagePrior) /
                    (coveredWeight + missingWeight * 0.35)).coerceIn(0.0, 100.0)
            } else {
                0.0
            }

            val valueScore = computeValueScore(benchmarkScore, model.blendedPricePer1M)
            val speedScore = computeSpeedScore(model.outputTokensPerSec, model.ttftSeconds)
            val composite = (benchmarkScore * qW + valueScore * vW + speedScore * sW).coerceIn(0.0, 100.0)

            RankedModel(
                rank = 0,
                model = model,
                compositeScore = composite,
                benchmarkScore = benchmarkScore,
                valueScore = valueScore,
                speedScore = speedScore,
                isParetoOptimal = false,
                normalizedScores = normMap,
                coveredBenchmarks = covered,
                totalSelectedBenchmarks = activeBenchmarks.size
            )
        }

        // Step 3: Detect Pareto frontier (Intelligence vs Blended Price) among models with >= 1 score
        val paretoIds = computeParetoFrontierIds(rawRanked.filter { it.coveredBenchmarks > 0 })

        // Step 4: Sort according to SortOption
        val sorted = when (config.sortOption) {
            SortOption.COMPOSITE -> rawRanked.sortedByDescending { it.compositeScore }
            SortOption.INTELLIGENCE -> rawRanked.sortedByDescending { it.benchmarkScore }
            SortOption.VALUE -> rawRanked.sortedByDescending { it.valueScore }
            SortOption.SPEED -> rawRanked.sortedByDescending { it.model.outputTokensPerSec }
            SortOption.CHEAPEST -> rawRanked.sortedBy { it.model.blendedPricePer1M }
            SortOption.CONTEXT -> rawRanked.sortedByDescending { it.model.contextWindowTokens }
        }

        return sorted.mapIndexed { index, item ->
            item.copy(
                rank = index + 1,
                isParetoOptimal = item.model.id in paretoIds
            )
        }
    }

    /**
     * A model is Pareto-optimal if no other model is simultaneously smarter (benchmarkScore)
     * AND cheaper (blendedPricePer1M).
     */
    fun computeParetoFrontierIds(items: List<RankedModel>): Set<String> {
        val pareto = mutableSetOf<String>()
        for (candidate in items) {
            val dominated = items.any { other ->
                other.model.id != candidate.model.id &&
                    other.benchmarkScore >= candidate.benchmarkScore &&
                    other.model.blendedPricePer1M <= candidate.model.blendedPricePer1M &&
                    (other.benchmarkScore > candidate.benchmarkScore ||
                        other.model.blendedPricePer1M < candidate.model.blendedPricePer1M)
            }
            if (!dominated) {
                pareto += candidate.model.id
            }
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
        val fullRankedIfMissing = if (modelA.id !in rankedById || modelB.id !in rankedById) {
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
        } else {
            emptyMap()
        }

        val rankedA = rankedById[modelA.id] ?: fullRankedIfMissing[modelA.id] ?: rankModels(
            listOf(modelA, modelB), benchmarks, config
        ).first { it.model.id == modelA.id }
        val rankedB = rankedById[modelB.id] ?: fullRankedIfMissing[modelB.id] ?: rankModels(
            listOf(modelA, modelB), benchmarks, config
        ).first { it.model.id == modelB.id }

        val activeBenchmarks = benchmarks.filter { it.id in config.selectedBenchmarkIds }
            .ifEmpty { benchmarks }

        val benchmarkDuels = activeBenchmarks.map { source ->
            val valA = modelA.scores[source.id]
            val valB = modelB.scores[source.id]
            val normA = rankedA.normalizedScores[source.id] ?: valA?.let { normalizeBenchmarkScore(it, source) } ?: 0.0
            val normB = rankedB.normalizedScores[source.id] ?: valB?.let { normalizeBenchmarkScore(it, source) } ?: 0.0
            // Only award a head-to-head round when BOTH models have a published score!
            // Missing data ("N/D") never awards an unfair default win.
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

        // Operational duels: Blended Price, Speed, TTFT, Context Window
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

        val allDuels = benchmarkDuels + operationalDuels
        val roundsA = allDuels.count { it.winnerSide == -1 }
        val roundsB = allDuels.count { it.winnerSide == 1 }
        val ties = allDuels.count { it.winnerSide == 0 }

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
        } else {
            "N/D"
        }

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

        val overallWinner = when {
            abs(rankedA.compositeScore - rankedB.compositeScore) < 0.3 -> 0
            rankedA.compositeScore > rankedB.compositeScore -> -1
            else -> 1
        }

        return ComparisonResult(
            rankedA = rankedA,
            rankedB = rankedB,
            benchmarkDuels = benchmarkDuels,
            operationalDuels = operationalDuels,
            roundsWonA = roundsA,
            roundsWonB = roundsB,
            ties = ties,
            costRatioText = priceRatio,
            speedRatioText = speedRatio,
            overallWinnerSide = overallWinner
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
