package com.modelcheck.app

import com.modelcheck.app.data.AiAnalystEngine
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.RankingViewMode
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.model.SortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringEngineTest {

    @Test
    fun allSixDomainSectionsHaveStrictlyZeroOverlappingBenchmarks() {
        for (domain in DomainSection.entries) {
            val overlaps = ScoringEngine.detectOverlaps(domain.benchmarkIds, ModelDataset.benchmarks)
            assertTrue(
                "Domain ${domain.name} must have zero overlapping benchmarks, found: $overlaps",
                overlaps.isEmpty()
            )
        }
    }

    @Test
    fun everyActiveBenchmarkUsesTransparentEqualWeightOnePointZero() {
        val ids = setOf("swe_pro", "terminal_bench", "livebench_coding", "aa_coding")
        val active = ModelDataset.benchmarks.filter { it.id in ids }
        val weights = ScoringEngine.computeEffectiveWeights(
            active,
            ScoringConfig(selectedBenchmarkIds = ids, antiDoubleCountingEnabled = true)
        )
        for ((id, w) in weights) {
            assertEquals("Benchmark $id must have transparent weight 1.0 (no 0.5x multipliers)", 1.0, w, 0.0001)
        }
    }

    @Test
    fun purePerformanceRankingMatchesVerifiedDec2026TopThree() {
        val ranked = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(
                activeDomain = DomainSection.OVERALL,
                rankingViewMode = RankingViewMode.PERFORMANCE,
                selectedBenchmarkIds = DomainSection.OVERALL.benchmarkIds
            )
        )
        val top4 = ranked.take(4).map { it.model.id }.toSet()
        assertEquals("Claude Opus 5.6 must lead Overall on Dec 23 2026 verified dataset", "claude-opus-5-6", ranked.first().model.id)
        assertTrue(
            "Top 4 must include Claude Opus 5.6, Claude Fable 5.2, and GPT-6.3 Astra, got ${ranked.take(5).map { it.model.id to "%.1f".format(it.performanceScore) }}",
            setOf("claude-opus-5-6", "claude-fable-5-2", "gpt-6-3-astra").all { it in top4 }
        )

        // All top frontier models must beat Flash-Lite & Gemma 4 31B cleanly
        val neonRank = ranked.first { it.model.id == "gemini-4-neon" }.rank
        val flash38Rank = ranked.first { it.model.id == "gemini-3-8-flash" }.rank
        val flashLiteRank = ranked.first { it.model.id == "gemini-3-5-flash-lite" }.rank
        assertTrue("Gemini 4 Neon (#$neonRank) must beat Gemini 3.8 Flash (#$flash38Rank)", neonRank < flash38Rank)
        assertTrue("Gemini 3.8 Flash (#$flash38Rank) must beat Gemini 3.5 Flash-Lite (#$flashLiteRank)", flash38Rank < flashLiteRank)
    }

    @Test
    fun allGoogleFlashAndNewModelsAreIncludedInOverallAndFlashFilter() {
        val overall = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(activeDomain = DomainSection.OVERALL)
        )
        val overallIds = overall.map { it.model.id }.toSet()
        val requiredGoogleModels = listOf(
            "gemini-4-neon",
            "gemini-4-carbon",
            "gemini-helium",
            "gemini-4-hydrogen",
            "gemini-4-argon",
            "gemini-3-8-flash",
            "gemini-3-5-flash-lite",
            "gemma-4-31b"
        )
        for (id in requiredGoogleModels) {
            assertTrue("Missing Google model $id in overall leaderboard!", id in overallIds)
        }

        val flashFiltered = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(flashOnly = true)
        )
        val flashIds = flashFiltered.map { it.model.id }.toSet()
        assertTrue("gemini-helium" in flashIds)
        assertTrue("gemini-3-8-flash" in flashIds)
        assertTrue("gemini-3-5-flash-lite" in flashIds)
        assertTrue("mistral-5-flash" in flashIds)
        assertTrue("deepseek-v4-1-flash" in flashIds)
        assertFalse("claude-fable-5-2" in flashIds)
    }

    @Test
    fun reasoningEffortExpansionProducesDistinctRankedConfigurations() {
        val expanded = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(expandReasoningLevels = true)
        )
        assertTrue(
            "Expanded mode must produce more entries (${expanded.size}) than base models (${ModelDataset.models.size})",
            expanded.size > ModelDataset.models.size + 25
        )
        val uniqueKeys = expanded.map { it.entryKey }.toSet()
        assertEquals("Every expanded row must have a unique entryKey", expanded.size, uniqueKeys.size)

        val heliumLow = expanded.first { it.model.id == "gemini-helium" && it.effortProfile?.level == "low" }
        val heliumXhigh = expanded.first { it.model.id == "gemini-helium" && it.effortProfile?.level == "xhigh" }
        assertTrue(
            "Gemini Helium xhigh (${heliumXhigh.performanceScore}) must clearly beat low (${heliumLow.performanceScore})",
            heliumXhigh.performanceScore > heliumLow.performanceScore + 10.0
        )

        val neon = ModelDataset.models.first { it.id == "gemini-4-neon" }
        val hydrogen = ModelDataset.models.first { it.id == "gemini-4-hydrogen" }
        val neonLowAA = neon.reasoningLevels.first { it.level == "low" }.aaIndexV51!!
        val hydrogenHighAA = hydrogen.reasoningLevels.first { it.level == "high" }.aaIndexV51!!
        assertTrue("Verified insight: Gemini 4 Neon low ($neonLowAA) < Hydrogen high ($hydrogenHighAA) on AA v5.1", neonLowAA < hydrogenHighAA)
    }

    @Test
    fun lmArenaScaleDoesNotSaturateTopModelsAtOneHundred() {
        val carbon = ScoringEngine.naturalScale("lmarena", 1527.0)
        val fable = ScoringEngine.naturalScale("lmarena", 1502.0)
        val gemma = ScoringEngine.naturalScale("lmarena", 1452.0)
        assertTrue("Carbon ($carbon) must be < 95 and clearly separated from Fable ($fable)", carbon in 70.0..95.0 && carbon > fable + 8.0)
        assertTrue("Fable ($fable) must clearly beat Gemma ($gemma)", fable > gemma + 15.0)
    }

    private fun loadMergedLiveModels(): List<com.modelcheck.app.model.AiModel> {
        val feedFile = listOf(
            java.io.File("data/live-feed.json"),
            java.io.File("../data/live-feed.json")
        ).firstOrNull { it.exists() } ?: return ModelDataset.models
        val parsed = com.modelcheck.app.data.LiveDataFetcher.parseLiveFeedPayload(feedFile.readText())
        val merged = com.modelcheck.app.data.LiveDataFetcher.mergeLiveFeedModels(ModelDataset.models, parsed.models)
        return com.modelcheck.app.data.LiveDataFetcher.pruneSupersededModels(merged.models)
    }

    @Test
    fun valueRankingRewardsGenuineLowCostHighCapabilityChampions() {
        val liveModels = loadMergedLiveModels()
        val valueRanked = ScoringEngine.rankModels(
            liveModels,
            ModelDataset.benchmarks,
            ScoringConfig(rankingViewMode = RankingViewMode.VALUE)
        )
        val top3 = valueRanked.take(3)
        assertTrue(
            "Top 3 Value models should all be <= $4.50/1M (efficiency champions, never $16/1M flagships), got: ${top3.map { "${it.model.name} ($${it.model.blendedPricePer1M})" }}",
            top3.all { it.model.blendedPricePer1M <= 4.50 }
        )
        assertTrue(
            "#1 Value model should be <= $1.00/1M, got: ${valueRanked.first().model.name} ($${valueRanked.first().model.blendedPricePer1M})",
            valueRanked.first().model.blendedPricePer1M <= 1.00
        )
        val astraValue = valueRanked.first { it.model.id == "gpt-6-3-astra" }.valueScore
        val dsFlashValue = valueRanked.first { it.model.id == "deepseek-v4-1-flash" }.valueScore
        assertTrue("DeepSeek V4.1 Flash ($dsFlashValue) must clearly beat $16/1M Astra ($astraValue) in Value", dsFlashValue > astraValue + 10.0)
    }

    @Test
    fun oneVsOneSeparatesPerformanceWinnerFromValueWinner() {
        val liveModels = loadMergedLiveModels()
        val config = ScoringConfig(
            activeDomain = DomainSection.OVERALL,
            selectedBenchmarkIds = DomainSection.OVERALL.benchmarkIds
        )
        val ranked = ScoringEngine.rankModels(liveModels, ModelDataset.benchmarks, config)
        val fable = liveModels.first { it.id == "claude-fable-5-2" }
        val helium = liveModels.first { it.id == "gemini-helium" }

        val duel = ScoringEngine.compareModels(fable, helium, ranked, ModelDataset.benchmarks, config)
        assertEquals(-1, duel.performanceWinnerSide)
        assertEquals(1, duel.valueWinnerSide)

        val narrative = AiAnalystEngine().generateLocalComparisonNarrative(duel, config)
        assertTrue(narrative.contains("Prestazioni"))
        assertTrue(narrative.contains("Qualità/Prezzo"))
    }

    @Test
    fun missingBenchmarkNeverAwardsUnfairDuelWin() {
        val config = ScoringConfig(selectedBenchmarkIds = setOf("aa_intel", "vals_index"))
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, config)
        val astra = ModelDataset.models.first { it.id == "gpt-6-3-astra" }
        val luna = ModelDataset.models.first { it.id == "gpt-6-luna" }

        val duel = ScoringEngine.compareModels(astra, luna, ranked, ModelDataset.benchmarks, config)
        val valsDuel = duel.benchmarkDuels.first { it.id == "vals_index" }
        assertEquals("N/D", valsDuel.formattedB)
        assertEquals(0, valsDuel.winnerSide)
    }

    @Test
    fun openWeightsFilterAndSpeedSortWorkProperly() {
        val openRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(openWeightsOnly = true)
        )
        assertTrue(openRanked.isNotEmpty())
        assertTrue(openRanked.all { it.model.openWeights })
        assertFalse(openRanked.any { it.model.id == "claude-fable-5-2" })

        val speedRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(rankingViewMode = RankingViewMode.SPEED, sortOption = SortOption.SPEED)
        )
        for (i in 0 until speedRanked.lastIndex) {
            assertTrue(speedRanked[i].model.outputTokensPerSec >= speedRanked[i + 1].model.outputTokensPerSec)
        }
    }

    @Test
    fun effortLevelsUseSingleConsistentSourcePerModelAndHaveZeroInversions() {
        val expanded = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(
                activeDomain = DomainSection.OVERALL,
                expandReasoningLevels = true
            )
        )

        val expandedByModel = expanded.filter { it.isExpandedEffort }.groupBy { it.model.id }
        assertTrue("Expected at least 11 multi-effort models expanded, got ${expandedByModel.size}", expandedByModel.size >= 11)

        for ((modelId, entries) in expandedByModel) {
            val sources = entries.map { it.effortSourceLabel }.toSet()
            assertEquals(
                "Model $modelId must use ONE single effort source across all levels, got: $sources",
                1,
                sources.size
            )
            assertTrue("Model $modelId must declare a non-blank effortSourceLabel", !sources.first().isNullOrBlank())
            assertTrue("All levels of $modelId must have a numeric effortSourceScore", entries.all { it.effortSourceScore != null })

            // Higher raw score on the consistent effort source must never produce a lower leaderboard score
            for (a in entries) {
                for (b in entries) {
                    val rawA = a.effortSourceScore!!
                    val rawB = b.effortSourceScore!!
                    if (rawA > rawB + 0.05) {
                        assertTrue(
                            "Effort inversion on $modelId: ${a.effortProfile?.level} ($rawA -> ${a.performanceScore}) " +
                                "must beat ${b.effortProfile?.level} ($rawB -> ${b.performanceScore})",
                            a.performanceScore > b.performanceScore
                        )
                    }
                }
            }
        }

        // Verify previously inverted flagship models now follow verified monotonic effort curves
        fun scoreOf(modelId: String, level: String): Double =
            expanded.first { it.model.id == modelId && it.effortProfile?.level == level }.performanceScore

        assertTrue(scoreOf("claude-fable-5-2", "max") > scoreOf("claude-fable-5-2", "xhigh"))
        assertTrue(scoreOf("claude-fable-5-2", "xhigh") > scoreOf("claude-fable-5-2", "high"))
        assertTrue(scoreOf("claude-fable-5-2", "high") > scoreOf("claude-fable-5-2", "medium"))
        assertTrue(scoreOf("claude-fable-5-2", "medium") > scoreOf("claude-fable-5-2", "low"))

        assertTrue(scoreOf("gpt-6-3-astra", "max") > scoreOf("gpt-6-3-astra", "xhigh"))
        assertTrue(scoreOf("gpt-6-3-astra", "xhigh") > scoreOf("gpt-6-3-astra", "high"))
        assertTrue(scoreOf("gpt-6-3-astra", "high") > scoreOf("gpt-6-3-astra", "medium"))
        assertTrue(scoreOf("gpt-6-3-astra", "medium") > scoreOf("gpt-6-3-astra", "low"))

        assertTrue(scoreOf("gemini-4-carbon", "high") > scoreOf("gemini-4-carbon", "medium"))
        assertTrue(scoreOf("gemini-4-carbon", "medium") > scoreOf("gemini-4-carbon", "low"))

        assertTrue(scoreOf("gemini-4-neon", "xhigh") > scoreOf("gemini-4-neon", "high"))
        assertTrue(scoreOf("gemini-4-neon", "high") > scoreOf("gemini-4-neon", "medium"))
        assertTrue(scoreOf("gemini-4-neon", "medium") > scoreOf("gemini-4-neon", "low"))

        assertTrue(scoreOf("gemini-4-hydrogen", "xhigh") > scoreOf("gemini-4-hydrogen", "high"))
        assertTrue(scoreOf("gemini-4-hydrogen", "high") > scoreOf("gemini-4-hydrogen", "medium"))
        assertTrue(scoreOf("gemini-4-hydrogen", "medium") > scoreOf("gemini-4-hydrogen", "low"))

        assertTrue(scoreOf("claude-opus-5-6", "max") > scoreOf("claude-opus-5-6", "xhigh"))
        assertTrue(scoreOf("claude-opus-5-6", "xhigh") > scoreOf("claude-opus-5-6", "high"))
        assertTrue(scoreOf("claude-opus-5-6", "high") > scoreOf("claude-opus-5-6", "medium"))
        assertTrue(scoreOf("claude-opus-5-6", "medium") > scoreOf("claude-opus-5-6", "low"))

        assertTrue(scoreOf("claude-sonnet-5-6", "max") > scoreOf("claude-sonnet-5-6", "xhigh"))
        assertTrue(scoreOf("claude-sonnet-5-6", "xhigh") > scoreOf("claude-sonnet-5-6", "high"))
        assertTrue(scoreOf("claude-sonnet-5-6", "high") > scoreOf("claude-sonnet-5-6", "medium"))
        assertTrue(scoreOf("claude-sonnet-5-6", "medium") > scoreOf("claude-sonnet-5-6", "low"))
    }

    @Test
    fun peakExpandedEffortMatchesCollapsedScoreAndValueAndDuelUsesPeakEffort() {
        val collapsedConfig = ScoringConfig(
            activeDomain = DomainSection.OVERALL,
            expandReasoningLevels = false
        )
        val expandedConfig = collapsedConfig.copy(expandReasoningLevels = true)

        val collapsed = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, collapsedConfig)
            .associateBy { it.model.id }
        val expanded = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, expandedConfig)
        val expandedByModel = expanded.filter { it.isExpandedEffort }.groupBy { it.model.id }

        for ((modelId, entries) in expandedByModel) {
            val base = collapsed.getValue(modelId)
            val peakExpanded = entries.maxBy { it.performanceScore }
            assertEquals(
                "Peak expanded performance for $modelId must match collapsed score",
                base.performanceScore,
                peakExpanded.performanceScore,
                0.05
            )
            assertEquals(
                "Peak expanded valueScore for $modelId must match collapsed valueScore",
                base.valueScore,
                peakExpanded.valueScore,
                0.05
            )
        }

        val fable = ModelDataset.models.first { it.id == "claude-fable-5-2" }
        val astra = ModelDataset.models.first { it.id == "gpt-6-3-astra" }
        val duelExpanded = ScoringEngine.compareModels(fable, astra, expanded, ModelDataset.benchmarks, expandedConfig)
        assertEquals("max", duelExpanded.rankedA.effortProfile?.level)
        assertEquals("max", duelExpanded.rankedB.effortProfile?.level)
        assertEquals(collapsed.getValue("claude-fable-5-2").performanceScore, duelExpanded.rankedA.performanceScore, 0.05)
        assertEquals(collapsed.getValue("gpt-6-3-astra").performanceScore, duelExpanded.rankedB.performanceScore, 0.05)
    }

    @Test
    fun scienceReasoningAndChatDomainsArePopulatedAndFairlyRanked() {
        val science = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(
                activeDomain = DomainSection.SCIENCE,
                selectedBenchmarkIds = DomainSection.SCIENCE.benchmarkIds
            )
        )
        val coveredScience = science.filter { it.coveredBenchmarks > 0 }
        assertTrue("Science domain must have >= 15 covered models, got ${coveredScience.size}", coveredScience.size >= 15)
        assertEquals("GPT-6.3 Astra (82.9% Terminal-Bench Science) must lead Science", "gpt-6-3-astra", science.first().model.id)
        assertEquals("Unpopulated vals_science must not inflate totalSelectedBenchmarks", 1, science.first().totalSelectedBenchmarks)

        val reasoning = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(
                activeDomain = DomainSection.REASONING,
                selectedBenchmarkIds = DomainSection.REASONING.benchmarkIds
            )
        )
        val coveredReasoning = reasoning.filter { it.coveredBenchmarks > 0 }
        assertTrue("Reasoning domain must have >= 15 covered models, got ${coveredReasoning.size}", coveredReasoning.size >= 15)
        assertEquals("Claude Opus 5.6 (2/2: 92.1 LB Reasoning + 75.9% HLE-Diamond) must lead Reasoning", "claude-opus-5-6", reasoning.first().model.id)

        val chat = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(
                activeDomain = DomainSection.CHAT,
                selectedBenchmarkIds = DomainSection.CHAT.benchmarkIds
            )
        )
        assertEquals("Gemini 4 Carbon (1527 Elo) must lead Chat ahead of Fable (1502 Elo)", "gemini-4-carbon", chat.first().model.id)
        assertEquals("Unpopulated livebench_language must not inflate Chat totalSelectedBenchmarks", 1, chat.first().totalSelectedBenchmarks)
    }

    @Test
    fun lowCoverageModelsAreConservativelyShrunkAndCannotLeapfrogFullFlagships() {
        val template = ModelDataset.models.first { it.id == "gemini-4-carbon" }
        val oneBenchCherryPicked = template.copy(
            id = "synthetic-one-bench",
            name = "Synthetic 1-Bench",
            scores = mapOf("lmarena" to 1525.0, "benchleader" to 78.0),
            reasoningLevels = emptyList()
        )
        val zeroBenchOnlyBl = template.copy(
            id = "synthetic-zero-bench",
            name = "Synthetic 0-Bench",
            scores = mapOf("benchleader" to 78.0),
            reasoningLevels = emptyList()
        )

        val ranked = ScoringEngine.rankModels(
            models = ModelDataset.models + listOf(oneBenchCherryPicked, zeroBenchOnlyBl),
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(activeDomain = DomainSection.OVERALL)
        )

        val carbon = ranked.first { it.model.id == "gemini-4-carbon" }
        val helium = ranked.first { it.model.id == "gemini-helium" }
        val haiku = ranked.first { it.model.id == "claude-haiku-5-5" }
        val oneBench = ranked.first { it.model.id == "synthetic-one-bench" }
        val zeroBench = ranked.first { it.model.id == "synthetic-zero-bench" }

        assertTrue(
            "4/4 Gemini 4 Carbon (${carbon.performanceScore}) must clearly beat 1/4 Synthetic (${oneBench.performanceScore})",
            carbon.performanceScore > oneBench.performanceScore + 15.0
        )
        assertTrue(
            "4/4 Gemini Helium (${helium.performanceScore}) must clearly beat 1/4 Synthetic (${oneBench.performanceScore})",
            helium.performanceScore > oneBench.performanceScore + 10.0
        )
        assertTrue(
            "4/4 Claude Haiku 5.5 (${haiku.performanceScore}) must beat 1/4 Synthetic (${oneBench.performanceScore})",
            haiku.performanceScore > oneBench.performanceScore
        )
        assertTrue(
            "1/4 Synthetic (${oneBench.performanceScore}) must beat 0/4 BenchLeader-only (${zeroBench.performanceScore})",
            oneBench.performanceScore > zeroBench.performanceScore
        )
    }
}

