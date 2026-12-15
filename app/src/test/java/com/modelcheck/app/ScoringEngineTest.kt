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
    fun purePerformanceRankingIsStrictlyOrderedWithoutPriceDistortion() {
        val ranked = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(
                activeDomain = DomainSection.OVERALL,
                rankingViewMode = RankingViewMode.PERFORMANCE,
                selectedBenchmarkIds = DomainSection.OVERALL.benchmarkIds
            )
        )
        val top3 = ranked.take(3).map { it.model.id }
        assertEquals(listOf("gpt-6-3-astra", "claude-fable-5-2", "gemini-4-neon"), top3)

        val opusRank = ranked.first { it.model.id == "claude-opus-5-5" }.rank
        val dsProRank = ranked.first { it.model.id == "deepseek-v4-pro" }.rank
        val lunaRank = ranked.first { it.model.id == "gpt-6-luna" }.rank
        assertTrue("Opus 5.5 (#$opusRank) must beat DeepSeek V4 Pro (#$dsProRank) in pure performance", opusRank < dsProRank)
        assertTrue("Opus 5.5 (#$opusRank) must beat GPT-6 Luna (#$lunaRank)", opusRank < lunaRank)
    }

    @Test
    fun codingSectionPreventsIncompleteModelFromJumpingOverFable52() {
        val codingRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(activeDomain = DomainSection.CODING, selectedBenchmarkIds = DomainSection.CODING.benchmarkIds)
        )
        val top2 = codingRanked.take(2).map { it.model.id }
        assertEquals("Top 2 in Coding must be GPT-6.3 Astra and Claude Fable 5.2, got $top2", listOf("gpt-6-3-astra", "claude-fable-5-2"), top2)
    }

    @Test
    fun valueRankingRewardsGenuineLowCostHighCapabilityChampions() {
        val valueRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(rankingViewMode = RankingViewMode.VALUE)
        )
        // Top 3 in Qualità/Prezzo must be genuinely affordable models (<= $1.50/1M), never $16/1M flagships
        val top3 = valueRanked.take(3)
        assertTrue(
            "Top 3 Value models should all be <= $1.50/1M, got: ${top3.map { "${it.model.name} ($${it.model.blendedPricePer1M})" }}",
            top3.all { it.model.blendedPricePer1M <= 1.50 }
        )
        val astraValue = valueRanked.first { it.model.id == "gpt-6-3-astra" }.valueScore
        val dsProValue = valueRanked.first { it.model.id == "deepseek-v4-pro" }.valueScore
        assertTrue("DeepSeek V4 Pro ($dsProValue) must clearly beat $16/1M Astra ($astraValue) in Value", dsProValue > astraValue + 15.0)
    }

    @Test
    fun domainSectionsProduceDomainAppropriateLeaders() {
        val reasoningRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(activeDomain = DomainSection.REASONING, selectedBenchmarkIds = DomainSection.REASONING.benchmarkIds)
        )
        assertEquals("gpt-6-3-astra", reasoningRanked.first().model.id)
        assertTrue("Reasoning should only include models evaluated on reasoning benchmarks", reasoningRanked.size < ModelDataset.models.size)

        val scienceRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(activeDomain = DomainSection.SCIENCE, selectedBenchmarkIds = DomainSection.SCIENCE.benchmarkIds)
        )
        assertEquals("gpt-6-3-astra", scienceRanked.first().model.id)

        val chatRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(activeDomain = DomainSection.CHAT, selectedBenchmarkIds = DomainSection.CHAT.benchmarkIds)
        )
        assertEquals("claude-fable-5-2", chatRanked.first().model.id)
    }

    @Test
    fun oneVsOneSeparatesPerformanceWinnerFromValueWinner() {
        val config = ScoringConfig(
            activeDomain = DomainSection.OVERALL,
            selectedBenchmarkIds = DomainSection.OVERALL.benchmarkIds
        )
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, config)
        val fable = ModelDataset.models.first { it.id == "claude-fable-5-2" }
        val neon = ModelDataset.models.first { it.id == "gemini-4-neon" }

        val duel = ScoringEngine.compareModels(fable, neon, ranked, ModelDataset.benchmarks, config)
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
