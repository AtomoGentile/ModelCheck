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
        assertTrue("New auto-discovered checkpoint 1219 must enter leaderboard", newCkpt.id in ids)

        val entry1219 = ranked.first { it.model.id == newCkpt.id }
        assertEquals(0.0, entry1219.performanceScore, 0.001)
        assertEquals(0, entry1219.coveredBenchmarks)
    }

    @Test
    fun filtersOutTeeVariantsRoutersAndNonLlmAudioImageModels() {
        // TEE variants and colon modifiers must be rejected
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("deepseek/deepseek-v4.1-flash-1214:tee", "DeepSeek: DeepSeek V4.1 Flash 1214 (TEE)"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("qwen/qwen4-35b-a3b:tee", "Qwen: Qwen4 35B A3B (TEE)"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("amazon/ergo-1.0:tee", "Amazon Ergo (TEE)"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("amazon/ergo-1.0-tee", "Amazon Ergo (TEE)"))

        // Router aliases (~...) must be rejected
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("~deepseek/deepseek-flash-latest", "DeepSeek Flash Latest", tokenizer = "Router"))

        // Non-LLM music/audio & image generation models must be rejected by both modality and name
        assertFalse(
            LiveDataFetcher.shouldAutoAddOpenRouterModel(
                remoteId = "google/lyria-4",
                displayName = "Google: Lyria 4",
                modality = "text+image->text+audio",
                outputModalities = listOf("text", "audio")
            )
        )
        assertFalse(
            LiveDataFetcher.shouldAutoAddOpenRouterModel(
                remoteId = "google/gemini-nano-banana-3",
                displayName = "Google: Nano Banana 3",
                modality = "text+image->text+image",
                outputModalities = listOf("image", "text")
            )
        )
        // Even if modality metadata is missing, explicit non-LLM media names must be filtered
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("google/lyria-4", "Google: Lyria 4"))
        assertFalse(LiveDataFetcher.shouldAutoAddOpenRouterModel("google/nano-banana-3", "Google: Nano Banana 3"))

        // Real multimodal-input text-output LLMs must STILL be accepted
        assertTrue(
            LiveDataFetcher.shouldAutoAddOpenRouterModel(
                remoteId = "anthropic/claude-opus-5.7",
                displayName = "Anthropic: Claude Opus 5.7",
                modality = "text+image->text",
                outputModalities = listOf("text")
            )
        )
    }

    @Test
    fun canonicalNameMatchingDeduplicatesPrefixedOpenRouterAndVendorNames() {
        assertEquals("Muse Ember 1.1", LiveDataFetcher.cleanOpenRouterDisplayName("Meta: Muse Ember 1.1", "meta/muse-ember-1.1"))
        assertEquals(
            LiveDataFetcher.canonicalMatchKey("Muse Ember 1.1"),
            LiveDataFetcher.canonicalMatchKey("Meta: Muse Ember 1.1")
        )
        assertEquals(
            LiveDataFetcher.canonicalMatchKey("Amazon Ergo"),
            LiveDataFetcher.canonicalMatchKey("Ergo 1.0")
        )
    }

    @Test
    fun mergeBenchLeaderPayloadUpdatesExistingAndConsolidatesNewModelsKeylessly() {
        val rowsJson = """
            [
              {
                "rank": 1,
                "model": "Claude Opus 5.6",
                "effort": "xhigh",
                "configuration_id": "claude-opus-5-6@xhigh",
                "provider": "Anthropic",
                "open_weights": false,
                "index": 88.2,
                "price_input_usd_per_mtok": 4.0,
                "price_output_usd_per_mtok": 20.0,
                "output_tokens_per_second": 131.0
              },
              {
                "rank": 28,
                "model": "Kimi K3.2 Flash",
                "effort": "max",
                "configuration_id": "kimi-k3-2-flash@max",
                "provider": "Moonshot AI",
                "open_weights": false,
                "index": 66.9,
                "price_input_usd_per_mtok": 0.3,
                "price_output_usd_per_mtok": 1.2,
                "output_tokens_per_second": 180.0
              },
              {
                "rank": 40,
                "model": "Kimi K3.2 Flash",
                "effort": "low",
                "configuration_id": "kimi-k3-2-flash@low",
                "provider": "Moonshot AI",
                "open_weights": false,
                "index": 60.1,
                "price_input_usd_per_mtok": 0.3,
                "price_output_usd_per_mtok": 1.2,
                "output_tokens_per_second": 180.0
              }
            ]
        """.trimIndent()

        val rows = Json.parseToJsonElement(rowsJson).jsonArray
        val res = LiveDataFetcher.mergeBenchLeaderPayload(ModelDataset.models, rows, asOf = "2026-12-23")

        assertEquals(1, res.matchedCount)
        assertEquals(1, res.addedCount)

        val opus56 = res.models.first { it.id == "claude-opus-5-6" }
        assertEquals(88.2, opus56.scores["benchleader"]!!, 0.001)

        val kimi32 = res.models.first { it.id == "bl-kimi-k3-2-flash" }
        assertEquals("Moonshot AI", kimi32.creator)
        assertEquals(66.9, kimi32.scores["benchleader"]!!, 0.001)
        assertEquals(listOf("low", "max"), kimi32.reasoningLevels.map { it.level })
        assertEquals(180.0, kimi32.outputTokensPerSec, 0.001)
    }

    @Test
    fun artificialAnalysisV2PerformanceV3AndTerminalBench41ParseCleanly() {
        val payloadJson = """
            [
              {
                "slug": "claude-opus-5-6-max",
                "name": "Claude Opus 5.6 (Max)",
                "evaluations": {
                  "artificial_analysis_intelligence_index": 65.1,
                  "terminalbench_v4_1": 0.742,
                  "terminalbench_science": 0.781
                },
                "artificial_analysis_intelligence_index_cost": {
                  "cost_per_task": { "total_cost": 14.5 }
                },
                "performance": {
                  "median_output_tokens_per_second": null,
                  "median_time_to_first_token_seconds": null
                },
                "performance_v3": {
                  "mean_output_tokens_per_second": 135.4,
                  "mean_time_to_first_token_seconds": 1.15
                }
              }
            ]
        """.trimIndent()

        val res = LiveDataFetcher.mergeArtificialAnalysisPayload(
            ModelDataset.models,
            Json.parseToJsonElement(payloadJson).jsonArray
        )
        val opus = res.models.first { it.id == "claude-opus-5-6" }
        assertEquals(65.1, opus.scores["aa_intel"]!!, 0.001)
        assertEquals(74.2, opus.scores["terminal_bench"]!!, 0.01)
        assertEquals(78.1, opus.scores["terminal_bench_science"]!!, 0.01)
        assertEquals(135.4, opus.outputTokensPerSec, 0.01)
        assertEquals(1.15, opus.ttftSeconds, 0.01)
        assertEquals(14.5, opus.reasoningLevels.first { it.level == "max" }.costPerTaskUsd!!, 0.01)
    }

    @Test
    fun repoLiveFeedJsonParsesAndMergesCleanlyWithDataset() {
        val candidates = listOf(
            java.io.File("data/live-feed.json"),
            java.io.File("../data/live-feed.json")
        )
        val feedFile = candidates.firstOrNull { it.exists() }
        assertTrue("Expected generated data/live-feed.json to exist", feedFile != null)

        val parsed = LiveDataFetcher.parseLiveFeedPayload(feedFile!!.readText())
        assertTrue("Live feed must contain >= 25 active models, got ${parsed.models.size}", parsed.models.size >= 25)
        assertTrue("Live feed must include as_of date", !parsed.asOf.isNullOrBlank())

        val merged = LiveDataFetcher.mergeLiveFeedModels(ModelDataset.models, parsed.models)
        val pruned = LiveDataFetcher.pruneSupersededModels(merged.models)
        val byName = pruned.associateBy { it.name.lowercase() }

        // Previously missing/N/D screenshot models must now have real benchmark scores
        for (expected in listOf("claude opus 5.6", "claude sonnet 5.6", "step 5", "ergo 1.0", "mistral 5 nano", "muse glimmer 1.5", "qwen4 35b a3b")) {
            val m = byName[expected]
            assertTrue("Expected $expected to be present after live feed merge", m != null)
            assertTrue("Expected $expected to have >= 3 verified scores, got ${m!!.scores}", m.scores.size >= 3)
        }

        // Legacy / superseded models must NOT clutter the leaderboard
        for (obsolete in listOf("gpt-5 pro", "gpt-5.4 pro", "claude opus 4.6", "claude opus 5", "claude fable 5", "gemini 3.1 pro", "gemini 3.6 flash", "mistral large 4")) {
            assertFalse("Obsolete model $obsolete must be pruned", obsolete in byName)
        }

        // Muse Ember 1.1 and Qwen4 Max must never be duplicated
        assertEquals("Muse Ember 1.1 must appear exactly once", 1, pruned.count { it.name.equals("Muse Ember 1.1", ignoreCase = true) })
        assertEquals("Qwen4 Max must appear exactly once", 1, pruned.count { it.name.equals("Qwen4 Max", ignoreCase = true) })

        // Multi-effort live models must carry uniform AA v5.1 per-effort scores with max at peak (no BL inversion)
        val opusFeed = parsed.models.first { it.id == "claude-opus-5-6" }
        val opusAaByLvl = opusFeed.reasoningLevels.associate { it.level to it.aaIndexV51 }
        assertTrue("Opus 5.6 max AA v5.1 must beat xhigh and low", opusAaByLvl["max"]!! > opusAaByLvl["xhigh"]!! && opusAaByLvl["xhigh"]!! > opusAaByLvl["low"]!!)
        assertTrue("Opus 5.6 max must be marked isBest", opusFeed.reasoningLevels.first { it.level == "max" }.isBest)

        val sonnetFeed = parsed.models.first { it.id == "claude-sonnet-5-6" }
        val sonnetAaByLvl = sonnetFeed.reasoningLevels.associate { it.level to it.aaIndexV51 }
        assertTrue("Sonnet 5.6 max AA v5.1 must beat xhigh and low", sonnetAaByLvl["max"]!! > sonnetAaByLvl["xhigh"]!! && sonnetAaByLvl["xhigh"]!! > sonnetAaByLvl["low"]!!)
        assertTrue("Sonnet 5.6 max must be marked isBest", sonnetFeed.reasoningLevels.first { it.level == "max" }.isBest)

        // Non-public / restricted models must never appear in the automated live feed
        for (nonPublic in listOf("gpt-ada", "muse wonder full")) {
            assertFalse("Non-public model $nonPublic must be excluded", nonPublic in byName)
        }
        assertTrue(
            "No mythos/cyber restricted models should appear in live feed",
            parsed.models.none {
                val lower = it.name.lowercase()
                "mythos" in lower || "cyber" in lower || it.id == "gpt-ada" || it.id == "muse-wonder-full"
            }
        )
        assertTrue("Public Muse Wonder should be present after live feed merge", "muse wonder" in byName)
    }

    @Test
    fun filtersOutRestrictedAndNonPublicModelsAutomatically() {
        assertTrue(
            LiveDataFetcher.isRestrictedAccessDescription(
                "Claude Mythos 5.2 is offered by Anthropic to organizations verified through its verification programs."
            )
        )
        assertTrue(
            LiveDataFetcher.isRestrictedAccessDescription(
                "GPT-6.2 Cyber is a reasoning model from OpenAI for authorized security research. Access is limited."
            )
        )
        assertFalse(
            LiveDataFetcher.isRestrictedAccessDescription(
                "Claude Opus 5.6 is Anthropic's flagship model for demanding reasoning, coding, and long-horizon agentic work."
            )
        )

        assertFalse(
            LiveDataFetcher.shouldAutoAddOpenRouterModel(
                remoteId = "openai/gpt-6.2-cyber",
                displayName = "OpenAI: GPT-6.2 Cyber",
                description = "Reasoning model for authorized security research. Access is limited to approved organizations."
            )
        )
        assertFalse(
            LiveDataFetcher.shouldAutoAddOpenRouterModel(
                remoteId = "anthropic/claude-mythos-5.2",
                displayName = "Anthropic: Claude Mythos 5.2",
                description = "Offered to organizations verified through its Cyber Verification Program."
            )
        )
        assertTrue(
            LiveDataFetcher.shouldAutoAddOpenRouterModel(
                remoteId = "anthropic/claude-opus-5.7",
                displayName = "Anthropic: Claude Opus 5.7",
                description = "General-purpose flagship model available through the API."
            )
        )

        val rowsJson = """
            [
              {
                "rank": 13,
                "model": "GPT-Ada",
                "effort": "max",
                "configuration_id": "gpt-ada@max",
                "provider": "OpenAI",
                "open_weights": false,
                "index": 75.0,
                "price_input_usd_per_mtok": null,
                "price_output_usd_per_mtok": null
              },
              {
                "rank": 50,
                "model": "Public Preview Open",
                "effort": "default",
                "configuration_id": "public-preview-open",
                "provider": "DeepSeek",
                "open_weights": true,
                "index": 64.0,
                "price_input_usd_per_mtok": null,
                "price_output_usd_per_mtok": null
              }
            ]
        """.trimIndent()
        val res = LiveDataFetcher.mergeBenchLeaderPayload(
            ModelDataset.models,
            Json.parseToJsonElement(rowsJson).jsonArray,
            asOf = "2026-12-26"
        )
        val names = res.models.map { it.name }.toSet()
        assertFalse("Proprietary unpriced GPT-Ada must not be auto-added", "GPT-Ada" in names)
        assertTrue("Open-weights model must still be auto-added", "Public Preview Open" in names)
    }

    @Test
    fun openWeightsSizeBucketsAreParsedAutomaticallyFromLiveFeed() {
        val feedFile = listOf(
            java.io.File("data/live-feed.json"),
            java.io.File("../data/live-feed.json")
        ).firstOrNull { it.exists() }
        assertTrue("Expected data/live-feed.json to exist", feedFile != null)

        val parsed = LiveDataFetcher.parseLiveFeedPayload(feedFile!!.readText())
        val openModels = parsed.models.filter { it.openWeights }
        assertTrue("Expected >= 25 open-weights models, got ${openModels.size}", openModels.size >= 25)

        val withSize = openModels.filter { it.inferredTotalParamsB != null }
        assertTrue("Expected >= 20 open-weights models with automatic param size, got ${withSize.size}", withSize.size >= 20)

        val qwen = openModels.first { it.id == "qwen4-35b-a3b" }
        assertEquals(com.modelcheck.app.model.OpenWeightSizeBucket.COMPACT, qwen.sizeBucket)
        assertEquals("35B · A3B", qwen.sizeBadge)

        val gemma = openModels.first { it.id == "gemma-4-31b" }
        assertEquals(com.modelcheck.app.model.OpenWeightSizeBucket.COMPACT, gemma.sizeBucket)
        assertEquals("31B", gemma.sizeBadge)
    }

    @Test
    fun pruneSupersededModelsDropsLegacyGenerationsAutomatically() {
        val sample = ModelDataset.models.first()
        val withLegacy = ModelDataset.models + listOf(
            sample.copy(id = "gpt-5-pro", name = "GPT-5 Pro"),
            sample.copy(id = "claude-opus-4-6", name = "Claude Opus 4.6"),
            sample.copy(id = "claude-opus-5-5", name = "Claude Opus 5.5"),
            sample.copy(id = "gemini-3-6-flash", name = "Gemini 3.6 Flash"),
            sample.copy(id = "muse-spark-1-3", name = "Muse Spark 1.3"),
            sample.copy(id = "qwen3-8-max", name = "Qwen3.8 Max"),
            sample.copy(id = "mistral-large-4", name = "Mistral Large 4")
        )
        val cleaned = LiveDataFetcher.pruneSupersededModels(withLegacy)
        val names = cleaned.map { it.name }.toSet()

        assertTrue("Claude Opus 5.6" in names)
        assertTrue("GPT-6.3 Astra" in names)
        assertTrue("Gemini 3.8 Flash" in names)
        assertTrue("Qwen4 Max" in names)
        assertTrue("Mistral 5 Flash" in names)

        assertFalse("GPT-5 Pro" in names)
        assertFalse("Claude Opus 4.6" in names)
        assertFalse("Claude Opus 5.5" in names)
        assertFalse("Gemini 3.6 Flash" in names)
        assertFalse("Muse Spark 1.3" in names)
        assertFalse("Qwen3.8 Max" in names)
        assertFalse("Mistral Large 4" in names)
    }

    @Test
    fun inferOpenWeightsUsesExplicitFlagsHuggingFaceAndFamilyHeuristics() {
        // Explicit flags
        assertTrue(LiveDataFetcher.inferOpenWeights(explicitFlag = true))
        assertFalse(LiveDataFetcher.inferOpenWeights(explicitFlag = false, displayName = "Custom Proprietary"))

        // Hugging Face repo ID implies open weights even if explicit flag is missing or false
        assertTrue(
            LiveDataFetcher.inferOpenWeights(
                explicitFlag = null,
                huggingFaceId = "google/gemma-4-26b-a4b",
                displayName = "Gemma 4 26B A4B"
            )
        )
        assertTrue(
            LiveDataFetcher.inferOpenWeights(
                explicitFlag = false,
                huggingFaceId = "Qwen/Qwen3.8-27B",
                displayName = "Qwen3.8 27B"
            )
        )

        // Family and lab heuristics when explicit flag is null
        assertTrue(LiveDataFetcher.inferOpenWeights(displayName = "Gemma 4 31B", openRouterId = "google/gemma-4-31b"))
        assertTrue(LiveDataFetcher.inferOpenWeights(displayName = "Qwen4 35B A3B", openRouterId = "qwen/qwen4-35b-a3b"))
        assertTrue(LiveDataFetcher.inferOpenWeights(displayName = "DeepSeek V4.1 Flash", openRouterId = "deepseek/deepseek-v4.1-flash"))
        assertTrue(LiveDataFetcher.inferOpenWeights(displayName = "GLM-5.4", openRouterId = "z-ai/glm-5.4"))
        assertTrue(LiveDataFetcher.inferOpenWeights(displayName = "GPT-OSS 120B", openRouterId = "openai/gpt-oss-120b"))
        assertTrue(LiveDataFetcher.inferOpenWeights(displayName = "MiniMax M4", openRouterId = "minimax/minimax-m4"))

        // Closed proprietary models stay false (e.g. Gemini must NOT match Gemma)
        assertFalse(LiveDataFetcher.inferOpenWeights(displayName = "Gemini 4 Neon", openRouterId = "google/gemini-4-neon"))
        assertFalse(LiveDataFetcher.inferOpenWeights(displayName = "Claude Opus 5.6", openRouterId = "anthropic/claude-opus-5.6"))
        assertFalse(LiveDataFetcher.inferOpenWeights(displayName = "GPT-6.3 Astra", openRouterId = "openai/gpt-6.3-astra"))
    }
}
