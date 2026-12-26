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

    private const val CONSERVATIVE_PRIOR_BASELINE = 40.0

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

    data class CalibrationLine(
        val meanX: Double,
        val meanY: Double,
        val slope: Double
    ) {
        fun apply(x: Double): Double = (meanY + (x - meanX) * slope).coerceIn(5.0, 100.0)
    }

    data class EffortMeasurement(
        val profile: com.modelcheck.app.model.ReasoningEffortProfile,
        val rawScore: Double
    )

    data class ConsistentEffortSeries(
        val sourceId: String,      // "aa_intel" or "benchleader"
        val sourceLabel: String,   // "AA v5.1" or "BenchLeader"
        val entries: List<EffortMeasurement>
    )

    /**
     * Selects ONE single consistent benchmark source across all reasoning effort levels of a model
     * so levels of the same model NEVER mix incompatible leaderboards (e.g. AA v5.1 on low/medium
     * and BenchLeader on high).
     *
     * Prefers Artificial Analysis Intelligence Index v5.1 whenever >= 2 effort levels are measured
     * on AA v5.1, because AA evaluates every effort on the exact same 9-benchmark suite (zero
     * partial-coverage inversions). Falls back to BenchLeader only when AA v5.1 multi-effort data
     * is unavailable (e.g. Gemma 4 31B).
     */
    fun selectConsistentEffortSeries(model: AiModel): ConsistentEffortSeries? {
        val aaEntries = model.reasoningLevels.mapNotNull { lvl ->
            lvl.aaIndexV51?.let { EffortMeasurement(lvl, it) }
        }
        if (aaEntries.size >= 2) {
            return ConsistentEffortSeries(
                sourceId = "aa_intel",
                sourceLabel = "AA v5.1",
                entries = aaEntries
            )
        }
        val blEntries = model.reasoningLevels.mapNotNull { lvl ->
            lvl.benchLeaderIndex?.let { EffortMeasurement(lvl, it) }
        }
        if (blEntries.size >= 2) {
            return ConsistentEffortSeries(
                sourceId = "benchleader",
                sourceLabel = "BenchLeader",
                entries = blEntries
            )
        }
        return null
    }

    private fun fitCalibrationLine(
        pairs: List<Pair<Double, Double>>,
        minSlope: Double = 0.45,
        maxSlope: Double = 1.25
    ): CalibrationLine {
        if (pairs.isEmpty()) return CalibrationLine(0.0, 0.0, 1.0)
        val mx = pairs.map { it.first }.average()
        val my = pairs.map { it.second }.average()
        if (pairs.size < 4) {
            return CalibrationLine(mx, my, 1.0)
        }
        val varX = pairs.sumOf { (x, _) -> (x - mx) * (x - mx) }
        val cov = pairs.sumOf { (x, y) -> (x - mx) * (y - my) }
        val rawSlope = if (varX > 1e-6) cov / varX else 1.0
        return CalibrationLine(mx, my, rawSlope.coerceIn(minSlope, maxSlope))
    }

    private fun fitAaToBenchLeaderLine(models: List<AiModel>): CalibrationLine {
        val pairs = models.mapNotNull { m ->
            val aa = m.scores["aa_intel"] ?: return@mapNotNull null
            val bl = m.scores["benchleader"] ?: return@mapNotNull null
            naturalScale("aa_intel", aa) to bl
        }
        return if (pairs.size >= 4) {
            fitCalibrationLine(pairs, minSlope = 0.55, maxSlope = 1.20)
        } else {
            CalibrationLine(meanX = 45.0, meanY = 71.0, slope = 0.70)
        }
    }

    /**
     * Universal reference capability anchor on a natural 0..100 scale.
     * Prefers the verified BenchLeader Index v1.9 (78 independent benchmarks) when available;
     * otherwise maps AA Intelligence Index v5.1 via the empirical AA->BenchLeader calibration line.
     */
    private fun referenceAnchor(model: AiModel, aaToBl: CalibrationLine): Double? {
        val bl = model.scores["benchleader"]
        if (bl != null) return bl.coerceIn(20.0, 98.0)
        val aa = model.scores["aa_intel"]
        if (aa != null) return aaToBl.apply(naturalScale("aa_intel", aa)).coerceIn(20.0, 98.0)
        return null
    }

    /**
     * Fits a bounded linear calibration per benchmark against the universal reference anchor
     * on shared models so different benchmark scales and noise levels align cleanly.
     */
    private fun computeCalibrationLines(
        models: List<AiModel>,
        benchmarks: List<BenchmarkSource>,
        aaToBl: CalibrationLine
    ): Map<String, CalibrationLine> {
        return benchmarks.associate { source ->
            val pairs = models.mapNotNull { m ->
                val raw = m.scores[source.id] ?: return@mapNotNull null
                val anchor = referenceAnchor(m, aaToBl) ?: return@mapNotNull null
                naturalScale(source.id, raw) to anchor
            }
            source.id to fitCalibrationLine(pairs)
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

        // Only count benchmarks that actually have measurements in the dataset so unpopulated
        // benchmarks (e.g. Vals Science / LiveBench Language) never inject phantom missing slots.
        val evaluatedActiveBenchmarks = activeBenchmarks.filter { src ->
            models.any { it.scores[src.id] != null }
        }.ifEmpty { activeBenchmarks }

        val aaToBl = fitAaToBenchLeaderLine(models)
        val calibrations = computeCalibrationLines(models, benchmarks, aaToBl)
        val effectiveWeights = computeEffectiveWeights(evaluatedActiveBenchmarks, config)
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

        val aaLine = calibrations["aa_intel"] ?: aaToBl
        val blLine = calibrations["benchleader"] ?: CalibrationLine(0.0, 0.0, 1.0)

        val scored = filtered.flatMap { model ->
            val normMap = mutableMapOf<String, Double>()
            var weightedSum = 0.0
            var coveredWeight = 0.0
            var covered = 0

            for (source in evaluatedActiveBenchmarks) {
                val rawVal = model.scores[source.id]
                if (rawVal != null) {
                    val calLine = calibrations[source.id] ?: CalibrationLine(0.0, 0.0, 1.0)
                    val cal = calLine.apply(naturalScale(source.id, rawVal))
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
                            totalSelectedBenchmarks = evaluatedActiveBenchmarks.size,
                            effortProfile = null
                        )
                    )
                }
                return@flatMap emptyList()
            }

            val basePerformanceScore = if (covered > 0) {
                val observedAvg = weightedSum / coveredWeight
                val missingWeight = (totalPossibleWeight - coveredWeight).coerceAtLeast(0.0)
                if (missingWeight > 0.0) {
                    val coverageRatio = (coveredWeight / totalPossibleWeight).coerceIn(0.0, 1.0)
                    val anchor = referenceAnchor(model, aaToBl)
                    // Never allow an unobserved anchor to lift a model above its observed domain performance
                    val boundedRef = if (anchor != null) min(observedAvg, anchor) else min(observedAvg, 60.0)
                    // Empirical-Bayes confidence shrinkage: missing benchmarks pull progressively toward
                    // the conservative baseline so 1/4 or 2/4 models cannot leapfrog 3/4 or 4/4 flagships.
                    val trustFactor = coverageRatio.pow(1.15).coerceIn(0.0, 1.0)
                    val priorFloor = min(CONSERVATIVE_PRIOR_BASELINE, boundedRef)
                    val imputedSlot = boundedRef * trustFactor + priorFloor * (1.0 - trustFactor)
                    ((weightedSum + missingWeight * imputedSlot) / totalPossibleWeight).coerceIn(5.0, 100.0)
                } else {
                    observedAvg.coerceIn(5.0, 100.0)
                }
            } else {
                // 0 direct domain benchmarks (BenchLeader-only fallback): apply strong conservative shrinkage
                val blCal = blLine.apply(fallbackBenchLeader!!)
                val priorFloor = min(CONSERVATIVE_PRIOR_BASELINE, blCal)
                (blCal * 0.40 + priorFloor * 0.60).coerceIn(5.0, 100.0)
            }

            val speedScore = computeSpeedScore(model.outputTokensPerSec, model.ttftSeconds)

            // Expand individual reasoning levels using ONE strictly consistent source per model
            val consistentSeries = if (config.expandReasoningLevels && isOverallDomain) {
                selectConsistentEffortSeries(model)
            } else null

            if (consistentSeries != null) {
                val peakEntry = consistentSeries.entries.maxBy { it.rawScore }
                val seriesSlope = if (consistentSeries.sourceId == "aa_intel") aaLine.slope else 1.0
                val peakCost = peakEntry.profile.costPerTaskUsd?.takeIf { it > 0.0 }

                consistentSeries.entries.map { entry ->
                    val lvl = entry.profile
                    val delta = (entry.rawScore - peakEntry.rawScore) * seriesSlope
                    val lvlPerf = (basePerformanceScore + delta).coerceIn(5.0, 100.0)

                    // Scale blended API price proportionally to measured task cost so Value scores
                    // remain on ONE unified, directly comparable scale with unexpanded models.
                    val lvlCost = lvl.costPerTaskUsd?.takeIf { it > 0.0 }
                    val effectivePrice = if (lvlCost != null && peakCost != null && model.blendedPricePer1M > 0.0) {
                        (model.blendedPricePer1M * (lvlCost / peakCost)).coerceAtLeast(0.05)
                    } else {
                        model.blendedPricePer1M
                    }
                    val lvlValue = computeValueScore(lvlPerf, effectivePrice)

                    val isPeak = lvl.level == peakEntry.profile.level
                    val lvlNormMap = if (consistentSeries.sourceId == "aa_intel") {
                        normMap.toMutableMap().apply {
                            put("aa_intel", aaLine.apply(naturalScale("aa_intel", entry.rawScore)))
                        }
                    } else normMap

                    RankedModel(
                        rank = 0,
                        performanceRank = 0,
                        valueRank = 0,
                        model = model,
                        performanceScore = lvlPerf,
                        valueScore = lvlValue,
                        speedScore = speedScore,
                        isParetoOptimal = false,
                        normalizedScores = lvlNormMap,
                        coveredBenchmarks = if (isPeak) covered else 1,
                        totalSelectedBenchmarks = if (isPeak) evaluatedActiveBenchmarks.size else 1,
                        effortProfile = lvl,
                        isExpandedEffort = true,
                        effortSourceLabel = consistentSeries.sourceLabel,
                        effortSourceScore = entry.rawScore,
                        effectiveBlendedPricePer1M = effectivePrice
                    )
                }
            } else {
                val bestProfile = model.bestReasoningProfile
                val bestSource = when {
                    bestProfile?.aaIndexV51 != null -> "AA v5.1" to bestProfile.aaIndexV51
                    bestProfile?.benchLeaderIndex != null -> "BenchLeader" to bestProfile.benchLeaderIndex
                    else -> null
                }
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
                        totalSelectedBenchmarks = evaluatedActiveBenchmarks.size,
                        effortProfile = bestProfile,
                        isExpandedEffort = false,
                        effortSourceLabel = bestSource?.first,
                        effortSourceScore = bestSource?.second,
                        effectiveBlendedPricePer1M = model.blendedPricePer1M
                    )
                )
            }
        }

        val perfRankByKey = scored.sortedByDescending { it.performanceScore }
            .mapIndexed { idx, rm -> rm.entryKey to (idx + 1) }.toMap()
        val valRankByKey = scored.sortedByDescending { it.valueScore }
            .mapIndexed { idx, rm -> rm.entryKey to (idx + 1) }.toMap()
        val paretoKeys = computeParetoFrontierKeys(scored)

        val enriched = scored.map { rm ->
            rm.copy(
                performanceRank = perfRankByKey[rm.entryKey] ?: 0,
                valueRank = valRankByKey[rm.entryKey] ?: 0,
                isParetoOptimal = rm.entryKey in paretoKeys
            )
        }

        val sorted = when (config.effectiveSortOption) {
            SortOption.PERFORMANCE -> enriched.sortedByDescending { it.performanceScore }
            SortOption.VALUE -> enriched.sortedByDescending { it.valueScore }
            SortOption.SPEED -> enriched.sortedByDescending { it.model.outputTokensPerSec }
            SortOption.CHEAPEST -> enriched.sortedBy { it.effectiveBlendedPricePer1M }
            SortOption.CONTEXT -> enriched.sortedByDescending { it.model.contextWindowTokens }
        }

        return sorted.mapIndexed { index, item -> item.copy(rank = index + 1) }
    }

    fun computeParetoFrontierKeys(items: List<RankedModel>): Set<String> {
        val pareto = mutableSetOf<String>()
        for (candidate in items) {
            if (candidate.performanceScore <= 0.0) continue
            val dominated = items.any { other ->
                other.entryKey != candidate.entryKey &&
                    other.performanceScore >= candidate.performanceScore &&
                    other.effectiveBlendedPricePer1M <= candidate.effectiveBlendedPricePer1M &&
                    (other.performanceScore > candidate.performanceScore ||
                        other.effectiveBlendedPricePer1M < candidate.effectiveBlendedPricePer1M)
            }
            if (!dominated) pareto += candidate.entryKey
        }
        return pareto
    }

    fun computeParetoFrontierIds(items: List<RankedModel>): Set<String> {
        val keys = computeParetoFrontierKeys(items)
        return items.filter { it.entryKey in keys }.map { it.model.id }.toSet()
    }

    fun compareModels(
        modelA: AiModel,
        modelB: AiModel,
        allRanked: List<RankedModel>,
        benchmarks: List<BenchmarkSource>,
        config: ScoringConfig
    ): ComparisonResult {
        // When expandReasoningLevels is enabled, multiple effort rows share the same model.id;
        // always pick the model's peak-performing configuration rather than the last (lowest) row.
        val rankedById = allRanked
            .groupBy { it.model.id }
            .mapValues { (_, rows) -> rows.maxBy { it.performanceScore } }
        val fallbackRanked = if (modelA.id !in rankedById || modelB.id !in rankedById) {
            rankModels(
                models = ModelDataset.models,
                benchmarks = benchmarks,
                config = config.copy(
                    openWeightsOnly = false,
                    flashOnly = false,
                    expandReasoningLevels = false,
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
