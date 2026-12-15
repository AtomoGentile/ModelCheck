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
    fun allDomainSectionsHaveZeroOverlappingBenchmarks() {
        for (domain in DomainSection.entries) {
            if (domain == DomainSection.REASONING) continue // Reasoning intentionally pairs HLE with AA dampened by 0.5x
            val overlaps = ScoringEngine.detectOverlaps(domain.benchmarkIds, ModelDataset.benchmarks)
            assertTrue(
                "Domain ${domain.name} should have zero overlapping benchmarks, found: $overlaps",
                overlaps.isEmpty()
            )
        }
    }

    @Test
    fun purePerformanceRankingIsNeverDistortedByPriceOrSpeed() {
        val ranked = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(
                activeDomain = DomainSection.OVERALL,
                rankingViewMode = RankingViewMode.PERFORMANCE,
                selectedBenchmarkIds = DomainSection.OVERALL.benchmarkIds
            )
        )
        // Top 3 in PURE performance must strictly be the true frontier trio (GPT-6.3 Astra, Claude Fable 5.2, Gemini 4 Neon)
        val top3 = ranked.take(3).map { it.model.id }
        assertTrue("Top 2 must be Astra & Fable, got: $top3", setOf("gpt-6-3-astra", "claude-fable-5-2") == top3.take(2).toSet())
        assertEquals("gemini-4-neon", top3[2])

        // Claude Opus 5.5 must rank above cheaper weaker models (like DeepSeek V4.1 Flash, GPT-6 Luna, Muse Ember) in PURE performance
        val opusRank = ranked.first { it.model.id == "claude-opus-5-5" }.rank
        val dsFlashRank = ranked.first { it.model.id == "deepseek-v4-1-flash" }.rank
        val lunaRank = ranked.first { it.model.id == "gpt-6-luna" }.rank
        assertTrue("Opus 5.5 (#$opusRank) must beat DS Flash (#$dsFlashRank)", opusRank < dsFlashRank)
        assertTrue("Opus 5.5 (#$opusRank) must beat GPT-6 Luna (#$lunaRank)", opusRank < lunaRank)
    }

    @Test
    fun valueRankingIsClearlyDistinctFromPurePerformanceRanking() {
        val perfRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(rankingViewMode = RankingViewMode.PERFORMANCE)
        )
        val valueRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(rankingViewMode = RankingViewMode.VALUE)
        )
        // In Qualità/Prezzo, high-value models (DeepSeek / Kimi / Gemini 4 Neon / GPT-6.2 Sol) rise ahead of $8/$40 flagships
        val topValuePrice = valueRanked.first().model.blendedPricePer1M
        val topPerfPrice = perfRanked.first().model.blendedPricePer1M
        assertTrue(
            "Value #1 (${valueRanked.first().model.name}, $$topValuePrice) should be cheaper than Performance #1 (${perfRanked.first().model.name}, $$topPerfPrice)",
            topValuePrice < topPerfPrice
        )
    }

    @Test
    fun domainSectionsProduceDomainAppropriateLeaders() {
        // Coding section -> GPT-6.3 Astra leads SWE Pro (96.2%), TermBench (67.3%), LB Coding (91.5%)
        val codingRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(activeDomain = DomainSection.CODING, selectedBenchmarkIds = DomainSection.CODING.benchmarkIds)
        )
        assertEquals("gpt-6-3-astra", codingRanked.first().model.id)

        // Science section -> GPT-6.3 Astra leads Vals Science (68.4%) & TB Science (78.9%), and hides un-evaluated models
        val scienceRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(activeDomain = DomainSection.SCIENCE, selectedBenchmarkIds = DomainSection.SCIENCE.benchmarkIds)
        )
        assertEquals("gpt-6-3-astra", scienceRanked.first().model.id)
        assertTrue("Science section should only list evaluated models", scienceRanked.size < ModelDataset.models.size)

        // Chat & Scrittura section -> Claude Fable 5.2 leads LMArena (1422) & LB Language (86.4)
        val chatRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(activeDomain = DomainSection.CHAT, selectedBenchmarkIds = DomainSection.CHAT.benchmarkIds)
        )
        assertEquals("claude-fable-5-2", chatRanked.first().model.id)
    }

    @Test
    fun overlappingCompositeAndSubBenchmarkAreDetectedAndDampened() {
        val ids = setOf("aa_intel", "aa_coding")
        val overlaps = ScoringEngine.detectOverlaps(ids, ModelDataset.benchmarks)
        assertEquals(1, overlaps.size)
        val active = ModelDataset.benchmarks.filter { it.id in ids }
        val dampened = ScoringEngine.computeEffectiveWeights(
            active,
            ScoringConfig(selectedBenchmarkIds = ids, antiDoubleCountingEnabled = true)
        )
        assertEquals(1.0, dampened.getValue("aa_intel"), 0.001)
        assertEquals(0.5, dampened.getValue("aa_coding"), 0.001)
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
        // Fable 5.2 edges out or matches on pure performance, while Gemini 4 Neon clearly wins Value ($3/$15 vs $8/$40)!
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
