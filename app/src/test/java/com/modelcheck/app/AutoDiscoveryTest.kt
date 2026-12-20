package com.modelcheck.app

import com.modelcheck.app.data.LiveDataFetcher
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.DomainSection
import com.modelcheck.app.model.ScoringConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("anthropic/claude-fable-5.2:thinking", "Anthropic: Claude Fable 5.2 (thinking)"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("openai/whisper-large-v4", "Whisper Large v4"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("google/gemini-3.8-flash-tts", "Gemini 3.8 Flash TTS"))
    }

    @Test
    fun extractBaseAndEffortParsesSlugsAndParenthesizedEffortLabels() {
        val fableMax = LiveDataFetcher.extractBaseAndEffort(
            slug = "claude-fable-5-2-max",
            name = "Claude Fable 5.2 (Max, Default Fallback)"
        )
        assertEquals("claude-fable-5-2", fableMax.baseSlug)
        assertEquals("Claude Fable 5.2", fableMax.baseName)
        assertEquals("max", fableMax.effortLevel)

        val terraNone = LiveDataFetcher.extractBaseAndEffort(
            slug = "gpt-6-1-terra-non-reasoning",
            name = "GPT-6.1 Terra (non-reasoning)"
        )
        assertEquals("gpt-6-1-terra", terraNone.baseSlug)
        assertEquals("GPT-6.1 Terra", terraNone.baseName)
        assertEquals("none", terraNone.effortLevel)

        val neonXhigh = LiveDataFetcher.extractBaseAndEffort(
            slug = "gemini-4-neon-xhigh",
            name = "Gemini 4 Neon (xhigh)"
        )
        assertEquals("gemini-4-neon", neonXhigh.baseSlug)
        assertEquals("Gemini 4 Neon", neonXhigh.baseName)
        assertEquals("xhigh", neonXhigh.effortLevel)

        val plain = LiveDataFetcher.extractBaseAndEffort(
            slug = "mistral-5-flash",
            name = "Mistral 5 Flash"
        )
        assertEquals("mistral-5-flash", plain.baseSlug)
        assertNull(plain.effortLevel)
    }

    @Test
    fun mergeArtificialAnalysisPayloadConsolidatesEffortVariantsWithoutDuplication() {
        val payloadJson = """
            [
              {
                "slug": "claude-fable-5-2-low",
                "name": "Claude Fable 5.2 (low)",
                "evaluations": {
                  "artificial_analysis_intelligence_index": 51.4,
                  "artificial_analysis_coding_index": 52.0
                }
              },
              {
                "slug": "claude-fable-5-2-max",
                "name": "Claude Fable 5.2 (max)",
                "evaluations": {
                  "artificial_analysis_intelligence_index": 62.1,
                  "artificial_analysis_coding_index": 59.0,
                  "hle_diamond": 0.82,
                  "terminal_bench_science": 0.80
                }
              },
              {
                "slug": "nova-5-pro-low",
                "name": "Nova 5 Pro (low)",
                "model_creator": { "name": "Amazon" },
                "evaluations": { "artificial_analysis_intelligence_index": 34.0 }
              },
              {
                "slug": "nova-5-pro-high",
                "name": "Nova 5 Pro (high)",
                "model_creator": { "name": "Amazon" },
                "evaluations": { "artificial_analysis_intelligence_index": 43.5 }
              },
              {
                "slug": "nova-5-pro-max",
                "name": "Nova 5 Pro (max)",
                "model_creator": { "name": "Amazon" },
                "evaluations": {
                  "artificial_analysis_intelligence_index": 47.2,
                  "hle_diamond": 66.0
                }
              }
            ]
        """.trimIndent()

        val data = Json.parseToJsonElement(payloadJson).jsonArray
        val result = LiveDataFetcher.mergeArtificialAnalysisPayload(ModelDataset.models, data)

        // Existing Fable must NOT be duplicated; 3 effort variants of Nova 5 Pro must consolidate into 1 new model
        assertEquals(1, result.matchedCount)
        assertEquals(1, result.addedCount)
        assertEquals(ModelDataset.models.size + 1, result.models.size)

        val updatedFable = result.models.first { it.id == "claude-fable-5-2" }
        assertEquals(62.1, updatedFable.scores["aa_intel"]!!, 0.001)
        assertEquals(59.0, updatedFable.scores["aa_coding"]!!, 0.001)
        assertEquals(82.0, updatedFable.scores["hle_diamond"]!!, 0.001)
        assertEquals(80.0, updatedFable.scores["terminal_bench_science"]!!, 0.001)
        assertEquals(51.4, updatedFable.reasoningLevels.first { it.level == "low" }.aaIndexV51!!, 0.001)
        assertEquals(62.1, updatedFable.reasoningLevels.first { it.level == "max" }.aaIndexV51!!, 0.001)

        val nova = result.models.first { it.id == "aa-nova-5-pro" }
        assertEquals("Nova 5 Pro", nova.name)
        assertEquals(47.2, nova.scores["aa_intel"]!!, 0.001)
        assertEquals(66.0, nova.scores["hle_diamond"]!!, 0.001)
        assertEquals(listOf("low", "high", "max"), nova.reasoningLevels.map { it.level })
        assertTrue(nova.reasoningLevels.first { it.level == "max" }.isBest)

        // A partial payload containing ONLY low effort must never downgrade Fable's peak aa_intel
        val partialLowPayload = Json.parseToJsonElement(
            """[{"slug":"claude-fable-5-2-low","name":"Claude Fable 5.2 (low)","evaluations":{"artificial_analysis_intelligence_index":51.2}}]"""
        ).jsonArray
        val partialResult = LiveDataFetcher.mergeArtificialAnalysisPayload(result.models, partialLowPayload)
        val fableAfterPartial = partialResult.models.first { it.id == "claude-fable-5-2" }
        assertEquals(62.1, fableAfterPartial.scores["aa_intel"]!!, 0.001)
        assertEquals(51.2, fableAfterPartial.reasoningLevels.first { it.level == "low" }.aaIndexV51!!, 0.001)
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

