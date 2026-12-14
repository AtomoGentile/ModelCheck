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
    fun balancedRankingPlacesTopFrontierAtNumberOne() {
        val ranked = ScoringEngine.rankModels(
            models = ModelDataset.models,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig()
        )
        assertEquals(ModelDataset.models.size, ranked.size)
        assertEquals(1, ranked.first().rank)
        assertTrue(ranked.first().compositeScore > ranked.last().compositeScore)
        // Top 3 in balanced profile must include Claude Fable 5.2, GPT-6.3 Astra, or Gemini 4 Neon/Carbon
        val top3Ids = ranked.take(3).map { it.model.id }.toSet()
        assertTrue("gpt-6-3-astra" in top3Ids || "claude-fable-5-2" in top3Ids)
    }

    @Test
    fun selectingOnlyValsBenchmarkMakesGpt63AstraNumberOne() {
        val config = ScoringConfig(
            selectedBenchmarkIds = setOf("vals_index"),
            qualityWeight = 1.0f,
            valueWeight = 0.0f,
            speedWeight = 0.0f
        )
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, config)
        assertEquals("gpt-6-3-astra", ranked.first().model.id)
    }

    @Test
    fun selectingOnlyAaAndLmarenaMakesClaudeFableNumberOne() {
        val config = ScoringConfig(
            selectedBenchmarkIds = setOf("aa_intel", "lmarena"),
            qualityWeight = 1.0f,
            valueWeight = 0.0f,
            speedWeight = 0.0f
        )
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, config)
        assertEquals("claude-fable-5-2", ranked.first().model.id)
    }

    @Test
    fun paretoFrontierIdentifiesNonDominatedModels() {
        val ranked = ScoringEngine.rankModels(ModelDataset.models, ModelDataset.benchmarks, ScoringConfig())
        val paretoModels = ranked.filter { it.isParetoOptimal }.map { it.model.id }.toSet()
        assertTrue("claude-fable-5-2" in paretoModels)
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
        val modelA = ModelDataset.models.first { it.id == "claude-fable-5-2" }
        val modelB = ModelDataset.models.first { it.id == "gpt-6-3-astra" }

        val duel = ScoringEngine.compareModels(modelA, modelB, ranked, ModelDataset.benchmarks, config)
        assertEquals(8, duel.benchmarkDuels.size)
        assertEquals(4, duel.operationalDuels.size)
        assertEquals(12, duel.roundsWonA + duel.roundsWonB + duel.ties)
        assertTrue(duel.costRatioText.contains("GPT-6.3 Astra"))

        val narrative = AiAnalystEngine().generateLocalComparisonNarrative(duel, config)
        assertTrue(narrative.contains("Claude Fable 5.2"))
        assertTrue(narrative.contains("GPT-6.3 Astra"))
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
