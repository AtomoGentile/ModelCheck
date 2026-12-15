package com.modelcheck.app

import com.modelcheck.app.data.AiAnalystEngine
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.PresetProfile
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.model.SortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringEngineTest {

    @Test
    fun defaultPresetsHaveZeroOverlappingBenchmarks() {
        for (preset in PresetProfile.entries) {
            val overlaps = ScoringEngine.detectOverlaps(preset.selectedBenchmarkIds, ModelDataset.benchmarks)
            assertTrue(
                "Preset ${preset.name} should have zero overlapping benchmarks, found: $overlaps",
                overlaps.isEmpty()
            )
        }
    }

    @Test
    fun overlappingCompositeAndSubBenchmarkAreDetectedAndDampened() {
        val ids = setOf("aa_intel", "aa_coding")
        val overlaps = ScoringEngine.detectOverlaps(ids, ModelDataset.benchmarks)
        assertEquals(1, overlaps.size)
        assertEquals("aa_intel", overlaps.first().primaryBenchmark.id)
        assertEquals("aa_coding", overlaps.first().overlappingBenchmark.id)

        val active = ModelDataset.benchmarks.filter { it.id in ids }
        val dampened = ScoringEngine.computeEffectiveWeights(
            active,
            ScoringConfig(selectedBenchmarkIds = ids, antiDoubleCountingEnabled = true)
        )
        assertEquals(1.0, dampened.getValue("aa_intel"), 0.001)
        assertEquals(0.5, dampened.getValue("aa_coding"), 0.001)

        val undampened = ScoringEngine.computeEffectiveWeights(
            active,
            ScoringConfig(selectedBenchmarkIds = ids, antiDoubleCountingEnabled = false)
        )
        assertEquals(1.0, undampened.getValue("aa_coding"), 0.001)
    }

    @Test
    fun verifiedIndividualBenchmarkLeadersMatchOfficialBoards() {
        // Vals Index v2.3 leader: GPT-6.3 Astra (71.74%)
        val valsRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(selectedBenchmarkIds = setOf("vals_index"), qualityWeight = 1f, valueWeight = 0f, speedWeight = 0f)
        )
        assertEquals("gpt-6-3-astra", valsRanked.first().model.id)

        // AA Intelligence Index v5 leader: Claude Fable 5.2 (64.8)
        val aaRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(selectedBenchmarkIds = setOf("aa_intel"), qualityWeight = 1f, valueWeight = 0f, speedWeight = 0f)
        )
        assertEquals("claude-fable-5-2", aaRanked.first().model.id)

        // LiveBench 2.0 leader: Gemini 4 Neon (87.4)
        val liveBenchRanked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(selectedBenchmarkIds = setOf("livebench"), qualityWeight = 1f, valueWeight = 0f, speedWeight = 0f)
        )
        assertEquals("gemini-4-neon", liveBenchRanked.first().model.id)
    }

    @Test
    fun balancedRankingPlacesVerifiedTopFrontierAtTop() {
        val ranked = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig()
        )
        assertEquals(ModelDataset.models.size, ranked.size)
        assertEquals(1, ranked.first().rank)
        assertTrue(ranked.first().compositeScore > ranked.last().compositeScore)
        val top3Ids = ranked.take(3).map { it.model.id }.toSet()
        assertTrue("gpt-6-3-astra" in top3Ids)
        assertTrue("gemini-4-neon" in top3Ids)
        assertTrue("claude-fable-5-2" in top3Ids)
    }

    @Test
    fun missingBenchmarkNeverAwardsUnfairDuelWin() {
        val config = ScoringConfig(selectedBenchmarkIds = setOf("aa_intel", "vals_index"))
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, config)
        val astra = ModelDataset.models.first { it.id == "gpt-6-3-astra" }
        val luna = ModelDataset.models.first { it.id == "gpt-6-luna" } // vals_index is null (N/D)

        val duel = ScoringEngine.compareModels(astra, luna, ranked, ModelDataset.benchmarks, config)
        val valsDuel = duel.benchmarkDuels.first { it.id == "vals_index" }
        assertEquals("N/D", valsDuel.formattedB)
        assertEquals(0, valsDuel.winnerSide) // tie/uncontested when one side has N/D
    }

    @Test
    fun paretoFrontierIdentifiesNonDominatedModels() {
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, ScoringConfig())
        val paretoModels = ranked.filter { it.isParetoOptimal }.map { it.model.id }.toSet()
        assertTrue("gpt-6-3-astra" in paretoModels || "claude-fable-5-2" in paretoModels)
        assertTrue("muse-ember-1-1" in paretoModels)
        assertTrue(paretoModels.size >= 3)
    }

    @Test
    fun openWeightsFilterExcludesProprietaryModels() {
        val config = ScoringConfig(openWeightsOnly = true)
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, config)
        assertTrue(ranked.isNotEmpty())
        assertTrue(ranked.all { it.model.openWeights })
        assertFalse(ranked.any { it.model.id == "claude-fable-5-2" })
    }

    @Test
    fun oneVsOneDuelComputesRoundsAndNarrativeCleanly() {
        val config = ScoringConfig(
            selectedBenchmarkIds = PresetProfile.BALANCED.selectedBenchmarkIds
        )
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, config)
        val modelA = ModelDataset.models.first { it.id == "gpt-6-3-astra" }
        val modelB = ModelDataset.models.first { it.id == "claude-fable-5-2" }

        val duel = ScoringEngine.compareModels(modelA, modelB, ranked, ModelDataset.benchmarks, config)
        assertEquals(5, duel.benchmarkDuels.size)
        assertEquals(4, duel.operationalDuels.size)
        assertEquals(9, duel.roundsWonA + duel.roundsWonB + duel.ties)

        val narrative = AiAnalystEngine().generateLocalComparisonNarrative(duel, config)
        assertTrue(narrative.contains("GPT-6.3 Astra"))
        assertTrue(narrative.contains("Claude Fable 5.2"))
    }

    @Test
    fun sortBySpeedOrdersDescendingByTokensPerSec() {
        val ranked = ScoringEngine.rankModels(
            ModelDataset.models,
            ModelDataset.benchmarks,
            ScoringConfig(sortOption = SortOption.SPEED)
        )
        for (i in 0 until ranked.lastIndex) {
            assertTrue(ranked[i].model.outputTokensPerSec >= ranked[i + 1].model.outputTokensPerSec)
        }
    }
}
