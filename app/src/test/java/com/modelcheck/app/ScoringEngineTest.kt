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
        val top3 = ranked.take(3).map { it.model.id }.toSet()
        assertEquals(
            "Top 3 must be Claude Fable 5.2, GPT-6.3 Astra, and Gemini 4 Neon, got ${ranked.take(5).map { it.model.id to "%.1f".format(it.performanceScore) }}",
            setOf("claude-fable-5-2", "gpt-6-3-astra", "gemini-4-neon"),
            top3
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
            "gemini-3-6-flash",
            "gemini-3-5-flash",
            "gemini-3-5-flash-lite",
            "gemini-3-1-pro",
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
        assertTrue("gemini-3-6-flash" in flashIds)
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

    @Test
    fun valueRankingRewardsGenuineLowCostHighCapabilityChampions() {
        val valueRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(rankingViewMode = RankingViewMode.VALUE)
        )
        val top3 = valueRanked.take(3)
        assertTrue(
            "Top 3 Value models should all be <= $3.00/1M (efficiency champions), got: ${top3.map { "${it.model.name} ($${it.model.blendedPricePer1M})" }}",
            top3.all { it.model.blendedPricePer1M <= 3.00 }
        )
        assertTrue("Top 2 Value models should be <= $1.00/1M, got: ${valueRanked.take(2).map { it.model.name }}", valueRanked.take(2).all { it.model.blendedPricePer1M <= 1.00 })
        val astraValue = valueRanked.first { it.model.id == "gpt-6-3-astra" }.valueScore
        val dsFlashValue = valueRanked.first { it.model.id == "deepseek-v4-1-flash" }.valueScore
        assertTrue("DeepSeek V4.1 Flash ($dsFlashValue) must clearly beat $16/1M Astra ($astraValue) in Value", dsFlashValue > astraValue + 10.0)
    }

    @Test
    fun oneVsOneSeparatesPerformanceWinnerFromValueWinner() {
        val config = ScoringConfig(
            activeDomain = DomainSection.OVERALL,
            selectedBenchmarkIds = DomainSection.OVERALL.benchmarkIds
        )
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, config)
        val fable = ModelDataset.models.first { it.id == "claude-fable-5-2" }
        val helium = ModelDataset.models.first { it.id == "gemini-helium" }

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
}
