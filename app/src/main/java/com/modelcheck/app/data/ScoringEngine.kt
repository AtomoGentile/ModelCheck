package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ComparisonResult
import com.modelcheck.app.model.MetricDuel
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.model.SortOption
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Pure, deterministic multi-benchmark normalization, Pareto frontier detection,
 * and 1v1 duel engine.
 */
object ScoringEngine {

    fun normalizeBenchmarkScore(raw: Double, source: BenchmarkSource): Double {
        val span = max(0.0001, source.maxScale - source.minScale)
        val normalized = ((raw - source.minScale) / span) * 100.0
        return normalized.coerceIn(0.0, 100.0)
    }

    /**
     * Log-scaled cost efficiency: compares benchmark quality against blended price per 1M tokens.
     * Rewards models that deliver high intelligence at low $/1M.
     */
    fun computeValueScore(benchmarkScore: Double, blendedPrice: Double): Double {
        val safePrice = max(0.05, blendedPrice)
        // Log cost penalty: $0.10 -> ~0, $1.00 -> ~2.3, $10.00 -> ~4.6, $25.00 -> ~5.5
        val logPrice = ln(safePrice / 0.08 + 1.0)
        // Quality matters heavily so weak cheap models don't trivially beat strong affordable models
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

    fun rankModels(
        models: List<AiModel>,
        benchmarks: List<BenchmarkSource>,
        config: ScoringConfig
    ): List<RankedModel> {
        val activeBenchmarks = benchmarks.filter { it.id in config.selectedBenchmarkIds }
            .ifEmpty { benchmarks }

        val benchmarkById = activeBenchmarks.associateBy { it.id }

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

        // Step 2: Score every model
        val totalAxisWeight = max(0.001f, config.qualityWeight + config.valueWeight + config.speedWeight)
        val qW = config.qualityWeight / totalAxisWeight
        val vW = config.valueWeight / totalAxisWeight
        val sW = config.speedWeight / totalAxisWeight

        val rawRanked = filtered.map { model ->
            val normMap = mutableMapOf<String, Double>()
            var weightedSum = 0.0
            var weightTotal = 0.0
            var covered = 0

            for ((id, source) in benchmarkById) {
                val rawVal = model.scores[id]
                if (rawVal != null) {
                    val norm = normalizeBenchmarkScore(rawVal, source)
                    normMap[id] = norm
                    val w = (config.benchmarkWeights[id] ?: source.defaultWeight).coerceAtLeast(0.05f).toDouble()
                    weightedSum += norm * w
                    weightTotal += w
                    covered++
                }
            }

            val benchmarkScore = if (weightTotal > 0.0) weightedSum / weightTotal else 0.0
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

        // Step 3: Detect Pareto frontier (Intelligence vs Blended Price)
        val paretoIds = computeParetoFrontierIds(rawRanked)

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
                models = listOf(modelA, modelB),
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

        val rankedA = rankedById[modelA.id] ?: fullRankedIfMissing.getValue(modelA.id)
        val rankedB = rankedById[modelB.id] ?: fullRankedIfMissing.getValue(modelB.id)

        val activeBenchmarks = benchmarks.filter { it.id in config.selectedBenchmarkIds }
            .ifEmpty { benchmarks }

        val benchmarkDuels = activeBenchmarks.map { source ->
            val valA = modelA.scores[source.id]
            val valB = modelB.scores[source.id]
            val normA = valA?.let { normalizeBenchmarkScore(it, source) } ?: 0.0
            val normB = valB?.let { normalizeBenchmarkScore(it, source) } ?: 0.0
            val winner = when {
                valA == null && valB == null -> 0
                valA == null -> 1
                valB == null -> -1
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
                "Costo equivalente"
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
        if (value == null) return "—"
        return when (unit) {
            "Elo" -> "${value.toInt()}"
            "%" -> String.format(Locale.US, "%.1f%%", value)
            else -> String.format(Locale.US, "%.1f", value)
        }
    }

    fun formatPrice(pricePer1M: Double): String {
        return if (pricePer1M < 1.0) {
            String.format(Locale.US, "$%.2f", pricePer1M)
        } else {
            String.format(Locale.US, "$%.2f", pricePer1M)
        }
    }

    fun formatContext(tokens: Int): String {
        return when {
            tokens >= 1_000_000 -> "${tokens / 1_000_000}M"
            else -> "${tokens / 1_000}K"
        }
    }
}
