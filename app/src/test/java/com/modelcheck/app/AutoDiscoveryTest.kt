package com.modelcheck.app

import com.modelcheck.app.data.LiveDataFetcher
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.ScoringConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoDiscoveryTest {

    @Test
    fun detectsDatedCheckpointsAndFiltersNonLlmNoise() {
        assertTrue(LiveDataFetcher.isCheckpointIdentifier("deepseek/deepseek-v4.1-flash-1214"))
        assertTrue(LiveDataFetcher.isCheckpointIdentifier("deepseek/deepseek-v4.1-flash-1017"))
        assertTrue(LiveDataFetcher.isCheckpointIdentifier("mistralai/mistral-large-4-1029"))
        assertTrue(LiveDataFetcher.isCheckpointIdentifier("openai/gpt-6-3-2026-12-11"))
        assertTrue(LiveDataFetcher.isCheckpointIdentifier("google/gemini-4-flash-preview"))
        assertFalse(LiveDataFetcher.isCheckpointIdentifier("anthropic/claude-fable-5.2"))

        assertTrue(LiveDataFetcher.shouldAutoAddOpenRouterModel("deepseek/deepseek-v4.1-flash-1219", "DeepSeek: DeepSeek V4.1 Flash 1219"))
        assertTrue(LiveDataFetcher.shouldAutoAddOpenRouterModel("google/gemini-4-titanium", "Google: Gemini 4 Titanium"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("google/gemini-3.8-flash:batch", "Gemini 3.8 Flash Batch"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("openai/whisper-large-v4", "Whisper Large v4"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("google/gemini-3.8-flash-tts", "Gemini 3.8 Flash TTS"))
    }

    @Test
    fun autoDiscoveredCheckpointEntersLeaderboardWithoutOverwritingExistingCheckpoints() {
        val nowSec = System.currentTimeMillis() / 1000L
        val newCkpt = LiveDataFetcher.buildDiscoveredOpenRouterModel(
            remoteId = "deepseek/deepseek-v4.1-flash-1219",
            rawDisplayName = "DeepSeek: DeepSeek V4.1 Flash 1219",
            createdEpochSec = nowSec,
            inputPricePer1M = 0.44,
            outputPricePer1M = 1.32,
            contextWindowTokens = 160_000,
            maxOutputTokens = 32_000,
            modality = "text->text"
        )
        assertTrue(newCkpt.isAutoDiscovered)
        assertTrue(newCkpt.isCheckpoint)
        assertEquals("DeepSeek", newCkpt.creator)
        assertEquals("DeepSeek V4.1 Flash 1219", newCkpt.name)

        val combined = ModelDataset.models + newCkpt
        val ranked = ScoringEngine.rankModels(
            models = combined,
            benchmarks = ModelDataset.benchmarks,
            config = ScoringConfig(activeDomain = DomainSection.OVERALL)
        )

        val ids = ranked.map { it.model.id }.toSet()
        assertTrue("Existing checkpoint 1214 must remain", "deepseek-v4-1-flash" in ids)
        assertTrue("Existing checkpoint 1017 must remain", "deepseek-v4-1-flash-1017" in ids)
        assertTrue("New auto-discovered checkpoint 1219 must enter leaderboard", newCkpt.id in ids)

        val entry1219 = ranked.first { it.model.id == newCkpt.id }
        assertEquals(0.0, entry1219.performanceScore, 0.001)
        assertEquals(0, entry1219.coveredBenchmarks)
    }
}
