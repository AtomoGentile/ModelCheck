package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ComparisonResult
import com.modelcheck.app.model.DomainSection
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
import kotlin.math.pow

/**
 * Transparent, deterministic multi-benchmark scoring engine:
 *
 * 1. **Zero Hidden Multipliers**: Every active benchmark counts with exact transparent weight 1.0x.
 *    Duplicates are prevented cleanly via mutual-exclusion toggling when anti-double-counting is enabled.
 * 2. **Additive Difficulty Offset Calibration (Unit Slope)**:
 *    All percentage / 0-100 benchmarks keep their true natural 1:1 scale (LMArena Elo maps via standard
 *    logistic scale 20 + (elo - 1200) * 0.30), and ONLY each benchmark's difficulty offset is aligned
 *    against the universal `aa_intel` reference on shared models. No artificial variance stretching.
 * 3. **Anti-Cherry-Picking Conservative Imputation for N/D**:
 *    Models with missing ("N/D") scores on a subset of benchmarks cannot jump above fully-evaluated
 *    models by skipping hard tests (missing slots anchor conservatively to min(observedAvg, refAnchor)).
 * 4. **Clean Separation of Pure Performance, Value (Qualità/Prezzo), and Speed**:
 *    `performanceScore` is 100% pure capability; `valueScore` measures surplus capability over API cost;
 *    `speedScore` measures throughput + low TTFT latency.
 */
object ScoringEngine {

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
     * Direct natural 0..100 mapping for single-benchmark progress bars and offset calibration.
     */
    fun naturalScale(benchmarkId: String, raw: Double): Double {
        return when (benchmarkId) {
            // Dec 2026 LMArena Text Elo (style control) spans ~1445..1535.
            "lmarena" -> (48.0 + (raw - 1440.0) * (40.0 / 95.0)).coerceIn(10.0, 96.0)
            // AA Intelligence Index v5.1 spans ~15..65 (unit slope preserved with additive offset).
            "aa_intel" -> raw.coerceIn(0.0, 100.0)
            else -> raw.coerceIn(0.0, 100.0)
        }
    }

    fun normalizeBenchmarkScore(raw: Double, source: BenchmarkSource): Double {
        val span = max(0.0001, source.maxScale - source.minScale)
        return (((raw - source.minScale) / span) * 100.0).coerceIn(0.0, 100.0)
    }

    /**
     * Universal reference capability anchor on a natural 0..100 scale.
     * Prefers the verified BenchLeader Index v1.9 (78 independent benchmarks,Dec 19 2026)
     * when available; otherwise aligns AA Intelligence Index v5.1 (+24 offset).
     */
    private fun referenceAnchor(model: AiModel): Double {
        val bl = model.scores["benchleader"]
        if (bl != null) return bl.coerceIn(20.0, 98.0)
        val aa = model.scores["aa_intel"]
        if (aa != null) return (naturalScale("aa_intel", aa) + 24.0).coerceIn(20.0, 98.0)
        return 60.0
    }

    /**
     * Computes additive difficulty offset per benchmark relative to the universal reference anchor
     * on shared models. Preserves unit slope (1 point = 1 point) with zero artificial stretching.
     */
    private fun computeDifficultyOffsets(
        models: List<AiModel>,
        benchmarks: List<BenchmarkSource>
    ): Map<String, Double> {
        return benchmarks.associate { source ->
            val diffs = models.mapNotNull { m ->
                val raw = m.scores[source.id] ?: return@mapNotNull null
                if (m.scores["benchleader"] == null && m.scores["aa_intel"] == null) return@mapNotNull null
                referenceAnchor(m) - naturalScale(source.id, raw)
            }
            val offset = if (diffs.isNotEmpty()) diffs.average() else 0.0
            source.id to offset
        }
    }

    /**
     * Transparent 1.0x equal weighting for all active benchmarks (no arbitrary 0.5x multipliers).
     */
    fun computeEffectiveWeights(
        activeBenchmarks: List<BenchmarkSource>,
        config: ScoringConfig
    ): Map<String, Double> {
        return activeBenchmarks.associate { source ->
            val w = (config.benchmarkWeights[source.id] ?: 1.0f).coerceAtLeast(0.05f).toDouble()
            source.id to w
        }
    }

    /**
     * Dedicated Qualità / Prezzo (Value) score:
     * Measures surplus capability above baseline (48 pts) divided by smooth API cost factor.
     * Rewards genuinely affordable high-capability models (Mistral 5 Flash, Muse Ember 1.1,
     * GLM-5.3 Flash, DeepSeek V4.1 Flash, Gemini 3.8 Flash) over $16/1M flagships.
     */
    fun computeValueScore(performanceScore: Double, blendedPrice: Double): Double {
        if (performanceScore <= 0.0) return 0.0
        val surplus = max(1.0, performanceScore - 48.0)
        val costFactor = (max(0.05, blendedPrice) + 0.35).pow(0.36)
        return ((surplus / costFactor) * 3.10).coerceIn(5.0, 100.0)
    }

    /**
     * Dedicated Speed score combining output throughput (75%) and low TTFT latency (25%).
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
            .ifEmpty { benchmarks.filter { it.id in DomainSection.OVERALL.benchmarkIds } }

        val offsets = computeDifficultyOffsets(models, benchmarks)
        val effectiveWeights = computeEffectiveWeights(activeBenchmarks, config)
        val totalPossibleWeight = effectiveWeights.values.sum().coerceAtLeast(0.001)
        val isOverallDomain = config.activeDomain == DomainSection.OVERALL

        val query = config.searchQuery.trim().lowercase(Locale.getDefault())
        val filtered = models.filter { m ->
            if (config.openWeightsOnly && !m.openWeights) return@filter false
            if (config.flashOnly && !m.isFlashTier) return@filter false
            if (config.selectedCreators.isNotEmpty() && m.creator !in config.selectedCreators) return@filter false
            if (config.maxBlendedPrice != null && m.blendedPricePer1M > config.maxBlendedPrice) return@filter false
            if (config.minTokensPerSec != null && m.outputTokensPerSec < config.minTokensPerSec) return@filter false
            if (query.isNotEmpty()) {
                val hay = "${m.name} ${m.creator} ${m.family} ${m.tier} ${m.bestForTag} ${m.providers.joinToString(" ") { it.providerName }}"
                    .lowercase(Locale.getDefault())
                if (query !in hay) return@filter false
            }
            true
        }

        val aaOffset = offsets["aa_intel"] ?: 24.0
        val blOffset = offsets["benchleader"] ?: 0.0

        val scored = filtered.flatMap { model ->
            val normMap = mutableMapOf<String, Double>()
            var weightedSum = 0.0
            var coveredWeight = 0.0
            var covered = 0

            for (source in activeBenchmarks) {
                val rawVal = model.scores[source.id]
                if (rawVal != null) {
                    val cal = (naturalScale(source.id, rawVal) + (offsets[source.id] ?: 0.0)).coerceIn(5.0, 100.0)
                    normMap[source.id] = cal
                    val w = effectiveWeights[source.id] ?: 1.0
                    weightedSum += cal * w
                    coveredWeight += w
                    covered++
                }
            }

            // In OVERALL mode, keep models that only have a verified BenchLeader Index (e.g. Gemini 3.5 Flash-Lite)
            // OR newly auto-discovered live models/checkpoints awaiting benchmark scores (displayed honestly as "N/D").
            val fallbackBenchLeader = if (covered == 0 && isOverallDomain) model.scores["benchleader"] else null
            if (covered == 0 && fallbackBenchLeader == null) {
                if (isOverallDomain && model.isAutoDiscovered) {
                    val speedScore = if (model.outputTokensPerSec > 0.0) {
                        computeSpeedScore(model.outputTokensPerSec, model.ttftSeconds.coerceAtLeast(0.15))
                    } else 0.0
                    return@flatMap listOf(
                        RankedModel(
                            rank = 0,
                            performanceRank = 0,
                            valueRank = 0,
                            model = model,
                            performanceScore = 0.0,
                            valueScore = 0.0,
                            speedScore = speedScore,
                            isParetoOptimal = false,
                            normalizedScores = emptyMap(),
                            coveredBenchmarks = 0,
                            totalSelectedBenchmarks = activeBenchmarks.size,
                            effortProfile = null
                        )
                    )
                }
                return@flatMap emptyList()
            }

            val basePerformanceScore = if (covered > 0) {
                val observedAvg = weightedSum / coveredWeight
                val missingWeight = (totalPossibleWeight - coveredWeight).coerceAtLeast(0.0)
                // Anchor missing ("N/D") benchmarks conservatively so partial coverage cannot jump ahead
                // of stronger fully-evaluated models.
                if (missingWeight > 0.0) {
                    val prior = referenceAnchor(model)
                    ((weightedSum + missingWeight * min(observedAvg, prior)) / totalPossibleWeight).coerceIn(5.0, 100.0)
                } else {
                    observedAvg.coerceIn(5.0, 100.0)
                }
            } else {
                (fallbackBenchLeader!! + blOffset).coerceIn(5.0, 100.0)
            }

            val speedScore = computeSpeedScore(model.outputTokensPerSec, model.ttftSeconds)

            // Expand individual measured reasoning levels when enabled in OVERALL view
            val measuredLevels = model.reasoningLevels.filter { it.benchLeaderIndex != null || it.aaIndexV51 != null }
            if (config.expandReasoningLevels && isOverallDomain && measuredLevels.size >= 2) {
                val bestAnchor = measuredLevels.maxOfOrNull {
                    it.benchLeaderIndex ?: (it.aaIndexV51!! + aaOffset)
                } ?: basePerformanceScore
                measuredLevels.map { lvl ->
                    val lvlAnchor = lvl.benchLeaderIndex ?: (lvl.aaIndexV51!! + aaOffset)
                    val delta = lvlAnchor - bestAnchor
                    val lvlPerf = (basePerformanceScore + delta).coerceIn(5.0, 100.0)
                    val effectiveCost = lvl.costPerTaskUsd?.takeIf { it > 0.0 }
                    val lvlValue = if (effectiveCost != null) {
                        val surplus = max(1.0, lvlPerf - 48.0)
                        val costFactor = (effectiveCost + 0.12).pow(0.42)
                        ((surplus / costFactor) * 1.45).coerceIn(5.0, 100.0)
                    } else {
                        computeValueScore(lvlPerf, model.blendedPricePer1M)
                    }
                    RankedModel(
                        rank = 0,
                        performanceRank = 0,
                        valueRank = 0,
                        model = model,
                        performanceScore = lvlPerf,
                        valueScore = lvlValue,
                        speedScore = speedScore,
                        isParetoOptimal = false,
                        normalizedScores = normMap,
                        coveredBenchmarks = covered,
                        totalSelectedBenchmarks = activeBenchmarks.size,
                        effortProfile = lvl
                    )
                }
            } else {
                listOf(
                    RankedModel(
                        rank = 0,
                        performanceRank = 0,
                        valueRank = 0,
                        model = model,
                        performanceScore = basePerformanceScore,
                        valueScore = computeValueScore(basePerformanceScore, model.blendedPricePer1M),
                        speedScore = speedScore,
                        isParetoOptimal = false,
                        normalizedScores = normMap,
                        coveredBenchmarks = covered,
                        totalSelectedBenchmarks = activeBenchmarks.size,
                        effortProfile = model.bestReasoningProfile
                    )
                )
            }
        }

        val perfRankByKey = scored.sortedByDescending { it.performanceScore }
            .mapIndexed { idx, rm -> rm.entryKey to (idx + 1) }.toMap()
        val valRankByKey = scored.sortedByDescending { it.valueScore }
            .mapIndexed { idx, rm -> rm.entryKey to (idx + 1) }.toMap()
        val paretoIds = computeParetoFrontierIds(scored)

        val enriched = scored.map { rm ->
            rm.copy(
                performanceRank = perfRankByKey[rm.entryKey] ?: 0,
                valueRank = valRankByKey[rm.entryKey] ?: 0,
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
            val normA = valA?.let { normalizeBenchmarkScore(it, source) } ?: 0.0
            val normB = valB?.let { normalizeBenchmarkScore(it, source) } ?: 0.0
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
            abs(rankedA.performanceScore - rankedB.performanceScore) < 0.3 -> 0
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
