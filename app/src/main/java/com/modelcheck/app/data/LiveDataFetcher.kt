package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.ProviderEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DiscoveredRemoteModel(
    val remoteId: String,
    val displayName: String,
    val providerSlug: String,
    val sourceName: String,
    val blendedPricePer1M: Double?
)

data class LiveSyncOutcome(
    val updatedModels: List<AiModel>,
    val openRouterMatches: Int,
    val aaMatches: Int,
    val autoAddedCount: Int,
    val customFeedLoaded: Boolean,
    val statusNote: String,
    val newlyDiscoveredModels: List<DiscoveredRemoteModel> = emptyList()
)

/**
 * Fetches live pricing, context limits, speed, benchmarks, AND automatically adds
 * newly published models and dated checkpoints (e.g. DeepSeek 1214 / 1017, Mistral 1029)
 * directly into the leaderboard from:
 * 1. OpenRouter public API (no key required)
 * 2. Artificial Analysis Free Data API (optional user x-api-key — includes live benchmark scores!)
 * 3. Optional custom ModelCheck JSON feed URL
 */
class LiveDataFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun syncAll(
        baseModels: List<AiModel>,
        artificialAnalysisApiKey: String = "",
        customFeedUrl: String = ""
    ): LiveSyncOutcome = withContext(Dispatchers.IO) {
        var currentModels = baseModels.toMutableList()
        var orCount = 0
        var aaCount = 0
        var autoAdded = 0
        var customLoaded = false
        val notes = mutableListOf<String>()
        val newlyDiscovered = mutableListOf<DiscoveredRemoteModel>()

        // 1. Optional Custom JSON Feed
        if (customFeedUrl.isNotBlank()) {
            runCatching {
                val req = Request.Builder().url(customFeedUrl.trim()).get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val parsed = json.decodeFromString<List<AiModel>>(body)
                        if (parsed.isNotEmpty()) {
                            currentModels = parsed.toMutableList()
                            customLoaded = true
                            notes += "Feed JSON (${parsed.size} modelli)"
                        }
                    }
                }
            }.onFailure {
                notes += "Feed JSON non raggiungibile"
            }
        }

        // 2. OpenRouter public pricing, context & automatic discovery (models + dated checkpoints)
        runCatching {
            val req = Request.Builder()
                .url("https://openrouter.ai/api/v1/models")
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(body).jsonObject
                    val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
                    val orById = mutableMapOf<String, JsonObject>()
                    val orByNormName = mutableMapOf<String, JsonObject>()
                    for (el in data) {
                        val obj = el.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: continue
                        orById[id] = obj
                        val name = obj["name"]?.jsonPrimitive?.contentOrNull?.let(::normalizeKey)
                        if (name != null) orByNormName[name] = obj
                    }

                    val matchedOrIds = mutableSetOf<String>()
                    val existingIds = mutableSetOf<String>()

                    currentModels = currentModels.map { model ->
                        // Match strictly by exact OpenRouter ID or exact normalized full name so dated
                        // checkpoints (e.g. 1214 vs 1017) never collide or overwrite each other.
                        val matchEntry = model.openRouterId?.lowercase(Locale.US)?.let { id -> orById[id]?.let { id to it } }
                            ?: orByNormName[normalizeKey(model.name)]?.let { obj ->
                                (obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: "") to obj
                            }

                        if (matchEntry != null) {
                            matchedOrIds += matchEntry.first
                            existingIds += model.id
                            val match = matchEntry.second
                            val pricing = match["pricing"]?.jsonObject
                            val promptPerToken = pricing?.get("prompt")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
                            val completionPerToken = pricing?.get("completion")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
                            val ctx = match["context_length"]?.jsonPrimitive?.intOrNull

                            val newIn = promptPerToken?.takeIf { it >= 0.0 }?.times(1_000_000.0)
                            val newOut = completionPerToken?.takeIf { it >= 0.0 }?.times(1_000_000.0)

                            if (newIn != null && newOut != null && (newIn > 0.0 || newOut > 0.0)) {
                                orCount++
                                val updatedProviders = updateOrAddProvider(
                                    providers = model.providers,
                                    providerName = "OpenRouter",
                                    inputPrice = newIn,
                                    outputPrice = newOut,
                                    defaultSpeed = model.outputTokensPerSec,
                                    defaultTtft = model.ttftSeconds
                                )
                                model.copy(
                                    inputPricePer1M = newIn,
                                    outputPricePer1M = newOut,
                                    contextWindowTokens = ctx?.takeIf { it > 0 } ?: model.contextWindowTokens,
                                    providers = updatedProviders
                                )
                            } else if (ctx != null && ctx > 0) {
                                orCount++
                                model.copy(contextWindowTokens = ctx)
                            } else {
                                model
                            }
                        } else {
                            existingIds += model.id
                            model
                        }
                    }.toMutableList()

                    val knownOrIds = currentModels.mapNotNull { it.openRouterId?.lowercase(Locale.US) }.toSet()
                    val knownNormNames = currentModels.map { normalizeKey(it.name) }.toSet()
                    val thirtyDaysAgoSec = (System.currentTimeMillis() / 1000L) - (30L * 86400L)

                    val autoDiscoveredFromOr = mutableListOf<AiModel>()
                    for (el in data) {
                        val obj = el.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: continue
                        if (id in matchedOrIds || id in knownOrIds) continue
                        val createdSec = obj["created"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: continue
                        if (createdSec < thirtyDaysAgoSec) continue
                        val displayName = obj["name"]?.jsonPrimitive?.contentOrNull ?: id
                        if (normalizeKey(displayName) in knownNormNames) continue

                        val isCkpt = isCheckpointIdentifier(id) || isCheckpointIdentifier(displayName)
                        if (!shouldAutoAddOpenRouterModel(id, displayName, isCkpt)) continue

                        val providerSlug = id.substringBefore("/", "")
                        val pricing = obj["pricing"]?.jsonObject
                        val pIn = pricing?.get("prompt")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.times(1_000_000.0)
                        val pOut = pricing?.get("completion")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.times(1_000_000.0)
                        val ctx = obj["context_length"]?.jsonPrimitive?.intOrNull ?: 128_000
                        val maxOut = obj["top_provider"]?.jsonObject?.get("max_completion_tokens")?.jsonPrimitive?.intOrNull ?: 32_000
                        val modality = obj["architecture"]?.jsonObject?.get("modality")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val blended = if (pIn != null && pOut != null && (pIn > 0.0 || pOut > 0.0)) {
                            (3.0 * pIn + pOut) / 4.0
                        } else null

                        newlyDiscovered += DiscoveredRemoteModel(
                            remoteId = id,
                            displayName = displayName,
                            providerSlug = providerSlug,
                            sourceName = "OpenRouter",
                            blendedPricePer1M = blended
                        )

                        val built = buildDiscoveredOpenRouterModel(
                            remoteId = id,
                            rawDisplayName = displayName,
                            createdEpochSec = createdSec,
                            inputPricePer1M = pIn?.coerceAtLeast(0.0) ?: 0.0,
                            outputPricePer1M = pOut?.coerceAtLeast(0.0) ?: 0.0,
                            contextWindowTokens = ctx.coerceAtLeast(8_192),
                            maxOutputTokens = maxOut.coerceAtLeast(4_096),
                            modality = modality
                        )
                        if (built.id !in existingIds) {
                            existingIds += built.id
                            autoDiscoveredFromOr += built
                        }
                    }

                    // Cap auto-added unscored models per sync to keep the list snappy and relevant
                    val selectedNewOr = autoDiscoveredFromOr
                        .sortedByDescending { it.isCheckpoint }
                        .take(30)
                    currentModels.addAll(selectedNewOr)
                    autoAdded += selectedNewOr.size

                    notes += if (selectedNewOr.isNotEmpty()) {
                        "OpenRouter ($orCount agg., +${selectedNewOr.size} nuovi)"
                    } else {
                        "OpenRouter ($orCount agg.)"
                    }
                } else {
                    notes += "OpenRouter HTTP ${resp.code}"
                }
            }
        }.onFailure {
            notes += "OpenRouter offline"
        }

        // 3. Optional Artificial Analysis Data API overlay + auto-add evaluated models & checkpoints
        if (artificialAnalysisApiKey.isNotBlank()) {
            runCatching {
                val req = Request.Builder()
                    .url("https://artificialanalysis.ai/api/v2/data/llms/models")
                    .header("x-api-key", artificialAnalysisApiKey.trim())
                    .header("Accept", "application/json")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val root = json.parseToJsonElement(body).jsonObject
                        val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
                        val aaBySlug = mutableMapOf<String, JsonObject>()
                        val aaByName = mutableMapOf<String, JsonObject>()

                        for (el in data) {
                            val obj = el.jsonObject
                            obj["slug"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US)?.let { aaBySlug[it] = obj }
                            obj["name"]?.jsonPrimitive?.contentOrNull?.let { aaByName[normalizeKey(it)] = obj }
                        }

                        val matchedAaSlugs = mutableSetOf<String>()
                        currentModels = currentModels.map { model ->
                            val match = model.aaSlug?.lowercase(Locale.US)?.let { slug -> aaBySlug[slug]?.also { matchedAaSlugs += slug } }
                                ?: aaByName[normalizeKey(model.name)]?.also { obj ->
                                    obj["slug"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US)?.let { matchedAaSlugs += it }
                                }

                            if (match != null) {
                                aaCount++
                                val evals = match["evaluations"]?.jsonObject
                                val aaIntel = evals?.get("artificial_analysis_intelligence_index")?.jsonPrimitive?.doubleOrNull
                                val aaCoding = evals?.get("artificial_analysis_coding_index")?.jsonPrimitive?.doubleOrNull
                                val tps = match["median_output_tokens_per_second"]?.jsonPrimitive?.doubleOrNull
                                val ttft = match["median_time_to_first_token_seconds"]?.jsonPrimitive?.doubleOrNull
                                val pricing = match["pricing"]?.jsonObject
                                val pIn = pricing?.get("price_1m_input_tokens")?.jsonPrimitive?.doubleOrNull
                                val pOut = pricing?.get("price_1m_output_tokens")?.jsonPrimitive?.doubleOrNull

                                val newScores = model.scores.toMutableMap()
                                if (aaIntel != null && aaIntel > 0.0) newScores["aa_intel"] = aaIntel
                                if (aaCoding != null && aaCoding > 0.0) newScores["aa_coding"] = aaCoding

                                model.copy(
                                    scores = newScores,
                                    outputTokensPerSec = tps?.takeIf { it > 0.0 } ?: model.outputTokensPerSec,
                                    ttftSeconds = ttft?.takeIf { it > 0.0 } ?: model.ttftSeconds,
                                    inputPricePer1M = pIn?.takeIf { it >= 0.0 } ?: model.inputPricePer1M,
                                    outputPricePer1M = pOut?.takeIf { it >= 0.0 } ?: model.outputPricePer1M,
                                    statusNoteIt = if (model.isAutoDiscovered && aaIntel != null) {
                                        "Auto-aggiunto · Benchmark live da Artificial Analysis"
                                    } else model.statusNoteIt
                                )
                            } else {
                                model
                            }
                        }.toMutableList()

                        // Automatically insert newly evaluated AA models & checkpoints not yet in dataset
                        val existingIds = currentModels.map { it.id }.toMutableSet()
                        val aaAdded = mutableListOf<AiModel>()
                        for (el in data) {
                            val obj = el.jsonObject
                            val slug = obj["slug"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: continue
                            if (slug in matchedAaSlugs) continue
                            val built = buildDiscoveredAaModel(obj) ?: continue
                            if (built.id in existingIds) continue
                            existingIds += built.id
                            aaAdded += built
                        }
                        currentModels.addAll(aaAdded)
                        autoAdded += aaAdded.size

                        notes += if (aaAdded.isNotEmpty()) {
                            "AA API ($aaCount agg., +${aaAdded.size} nuovi)"
                        } else {
                            "AA API ($aaCount agg.)"
                        }
                    } else {
                        notes += "AA API HTTP ${resp.code}"
                    }
                }
            }.onFailure {
                notes += "AA API non raggiungibile"
            }
        }

        LiveSyncOutcome(
            updatedModels = currentModels,
            openRouterMatches = orCount,
            aaMatches = aaCount,
            autoAddedCount = autoAdded,
            customFeedLoaded = customLoaded,
            statusNote = if (notes.isEmpty()) "Snapshot locale" else notes.joinToString(" · "),
            newlyDiscoveredModels = newlyDiscovered.take(25)
        )
    }

    companion object {
        private val CHECKPOINT_DATE_REGEX = Regex("(?:-|\\s)(?:20\\d{2}[-_]?\\d{2}[-_]?\\d{2}|\\d{4})(?:$|[^0-9a-zA-Z])")
        private val TRACKED_LAB_SLUGS = setOf(
            "openai", "anthropic", "google", "deepseek", "x-ai", "meta", "meta-llama",
            "mistralai", "moonshotai", "qwen", "z-ai", "minimax", "nvidia", "amazon",
            "tencent", "stepfun"
        )
        private val IGNORED_SUBSTRINGS = listOf(
            ":free", ":batch", ":nitro", ":floor", ":extended",
            "tts", "whisper", "embed", "rerank", "guard", "moderation",
            "realtime", "audio-only", "image-gen", "text-to-image", "text-to-video",
            "s2s", "transcribe"
        )

        fun isCheckpointIdentifier(raw: String): Boolean {
            val lower = raw.lowercase(Locale.US)
            return CHECKPOINT_DATE_REGEX.containsMatchIn(lower) ||
                lower.contains("preview") ||
                lower.contains("-exp") ||
                lower.contains("checkpoint")
        }

        fun shouldAutoAddOpenRouterModel(
            remoteId: String,
            displayName: String,
            isCheckpoint: Boolean = isCheckpointIdentifier(remoteId) || isCheckpointIdentifier(displayName)
        ): Boolean {
            val lowerId = remoteId.lowercase(Locale.US)
            val lowerName = displayName.lowercase(Locale.US)
            if (IGNORED_SUBSTRINGS.any { it in lowerId || it in lowerName }) return false
            val labSlug = lowerId.substringBefore("/", "")
            return labSlug in TRACKED_LAB_SLUGS || isCheckpoint
        }

        fun canonicalLabName(slugOrName: String): String {
            return when (slugOrName.lowercase(Locale.US).trim()) {
                "openai" -> "OpenAI"
                "anthropic" -> "Anthropic"
                "google" -> "Google"
                "deepseek" -> "DeepSeek"
                "x-ai", "xai", "spacexai" -> "xAI"
                "meta", "meta-llama" -> "Meta"
                "mistralai", "mistral" -> "Mistral AI"
                "moonshotai", "moonshot" -> "Moonshot AI"
                "qwen", "alibaba" -> "Alibaba"
                "z-ai", "zhipu", "zhipu ai" -> "Z.AI"
                "minimax" -> "MiniMax"
                "nvidia" -> "NVIDIA"
                "amazon" -> "Amazon"
                "tencent" -> "Tencent"
                else -> slugOrName.replaceFirstChar { it.titlecase(Locale.US) }
            }
        }

        private fun accentForLab(creator: String): Long = when (creator.lowercase(Locale.US)) {
            "google" -> 0xFF2563EB
            "openai" -> 0xFF10B981
            "anthropic" -> 0xFFD97706
            "deepseek" -> 0xFF6366F1
            "mistral ai" -> 0xFFF97316
            "moonshot ai" -> 0xFF8B5CF6
            "alibaba" -> 0xFF7C3AED
            "meta" -> 0xFF06B6D4
            "xai" -> 0xFF64748B
            "z.ai" -> 0xFF14B8A6
            "minimax" -> 0xFFEC4899
            else -> 0xFF4F46E5
        }

        fun buildDiscoveredOpenRouterModel(
            remoteId: String,
            rawDisplayName: String,
            createdEpochSec: Long,
            inputPricePer1M: Double,
            outputPricePer1M: Double,
            contextWindowTokens: Int,
            maxOutputTokens: Int,
            modality: String
        ): AiModel {
            val labSlug = remoteId.substringBefore("/", "other")
            val creator = canonicalLabName(labSlug)
            val cleanName = rawDisplayName.substringAfter(": ").trim().ifBlank { remoteId.substringAfter("/") }
            val isCkpt = isCheckpointIdentifier(remoteId) || isCheckpointIdentifier(cleanName)
            val isFlash = cleanName.contains("flash", ignoreCase = true) ||
                cleanName.contains("lite", ignoreCase = true) ||
                cleanName.contains("mini", ignoreCase = true) ||
                cleanName.contains("nano", ignoreCase = true) ||
                cleanName.contains("haiku", ignoreCase = true)
            val safeId = "or-" + remoteId.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')
            val releaseLabel = SimpleDateFormat("dd MMM yyyy", Locale.ITALY).format(Date(createdEpochSec * 1000L))
            val multimodal = modality.contains("image", ignoreCase = true) ||
                modality.contains("video", ignoreCase = true) ||
                modality.contains("multimodal", ignoreCase = true)
            val openWeights = labSlug in setOf("deepseek", "meta-llama", "qwen", "z-ai", "mistralai", "moonshotai")

            return AiModel(
                id = safeId,
                name = cleanName,
                creator = creator,
                family = creator,
                releaseDate = releaseLabel,
                openWeights = openWeights,
                reasoningCapable = cleanName.contains("think", ignoreCase = true) ||
                    cleanName.contains("reason", ignoreCase = true) ||
                    cleanName.contains("flash", ignoreCase = true),
                multimodal = multimodal,
                contextWindowTokens = contextWindowTokens,
                maxOutputTokens = maxOutputTokens,
                inputPricePer1M = inputPricePer1M,
                outputPricePer1M = outputPricePer1M,
                outputTokensPerSec = 0.0,
                ttftSeconds = 0.0,
                scores = emptyMap(),
                providers = listOf(
                    ProviderEndpoint(
                        providerName = "OpenRouter",
                        inputPricePer1M = inputPricePer1M,
                        outputPricePer1M = outputPricePer1M,
                        outputTokensPerSec = 0.0,
                        ttftSeconds = 0.0,
                        badge = if (isCkpt) "Checkpoint Live" else "Nuovo Live"
                    )
                ),
                bestForTag = if (isCkpt) "Nuovo Checkpoint Live" else "Nuovo Modello Live",
                taglineIt = "Rilevato automaticamente su OpenRouter il $releaseLabel. In attesa di punteggi benchmark ufficiali.",
                strengthsIt = listOf("Aggiunto automaticamente alla classifica appena pubblicato su OpenRouter"),
                caveatsIt = listOf("Punteggi benchmark non ancora disponibili (N/D); configura la chiave AA API per sincronizzarli automaticamente"),
                openRouterId = remoteId.lowercase(Locale.US),
                accentHex = accentForLab(creator),
                tier = if (isFlash) "Flash" else if (openWeights) "Open" else "Frontier",
                statusNoteIt = if (isCkpt) "Checkpoint rilevato live · In attesa benchmark" else "Nuovo modello rilevato live · In attesa benchmark",
                isAutoDiscovered = true,
                isCheckpoint = isCkpt
            )
        }

        private fun buildDiscoveredAaModel(obj: JsonObject): AiModel? {
            val slug = obj["slug"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: return null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return null
            val evals = obj["evaluations"]?.jsonObject
            val aaIntel = evals?.get("artificial_analysis_intelligence_index")?.jsonPrimitive?.doubleOrNull
                ?.takeIf { it > 0.0 } ?: return null
            val aaCoding = evals["artificial_analysis_coding_index"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
            val creatorRaw = obj["model_creator"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull ?: "AI Lab"
            val creator = canonicalLabName(creatorRaw)
            val tps = obj["median_output_tokens_per_second"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 } ?: 0.0
            val ttft = obj["median_time_to_first_token_seconds"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 } ?: 0.0
            val pricing = obj["pricing"]?.jsonObject
            val pIn = pricing?.get("price_1m_input_tokens")?.jsonPrimitive?.doubleOrNull?.coerceAtLeast(0.0) ?: 0.0
            val pOut = pricing?.get("price_1m_output_tokens")?.jsonPrimitive?.doubleOrNull?.coerceAtLeast(0.0) ?: 0.0
            val isCkpt = isCheckpointIdentifier(slug) || isCheckpointIdentifier(name)

            val scores = buildMap {
                put("aa_intel", aaIntel)
                if (aaCoding != null) put("aa_coding", aaCoding)
            }

            return AiModel(
                id = "aa-$slug",
                name = name,
                creator = creator,
                family = creator,
                releaseDate = "Live AA",
                openWeights = false,
                reasoningCapable = true,
                multimodal = false,
                contextWindowTokens = 200_000,
                maxOutputTokens = 32_000,
                inputPricePer1M = pIn,
                outputPricePer1M = pOut,
                outputTokensPerSec = tps,
                ttftSeconds = ttft,
                scores = scores,
                providers = listOf(
                    ProviderEndpoint(
                        providerName = creator,
                        inputPricePer1M = pIn,
                        outputPricePer1M = pOut,
                        outputTokensPerSec = tps,
                        ttftSeconds = ttft,
                        isOfficial = true,
                        badge = if (isCkpt) "Checkpoint AA" else "Live AA"
                    )
                ),
                bestForTag = if (isCkpt) "Checkpoint Live (AA)" else "Nuovo Modello (AA)",
                taglineIt = "Aggiunto automaticamente da Artificial Analysis API con punteggio live.",
                strengthsIt = listOf("AA Intelligence Index live: $aaIntel"),
                caveatsIt = listOf("Altri benchmark esterni non ancora sincronizzati (N/D)"),
                aaSlug = slug,
                accentHex = accentForLab(creator),
                tier = if (name.contains("flash", ignoreCase = true) || name.contains("lite", ignoreCase = true)) "Flash" else "Frontier",
                statusNoteIt = "Auto-aggiunto · Benchmark live da Artificial Analysis",
                isAutoDiscovered = true,
                isCheckpoint = isCkpt
            )
        }

        private fun normalizeKey(raw: String): String {
            return raw.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
        }
    }

    private fun updateOrAddProvider(
        providers: List<ProviderEndpoint>,
        providerName: String,
        inputPrice: Double,
        outputPrice: Double,
        defaultSpeed: Double,
        defaultTtft: Double
    ): List<ProviderEndpoint> {
        val existingIdx = providers.indexOfFirst { it.providerName.equals(providerName, ignoreCase = true) }
        return if (existingIdx >= 0) {
            providers.toMutableList().apply {
                val old = this[existingIdx]
                this[existingIdx] = old.copy(
                    inputPricePer1M = inputPrice,
                    outputPricePer1M = outputPrice,
                    badge = "Live"
                )
            }
        } else {
            providers + ProviderEndpoint(
                providerName = providerName,
                inputPricePer1M = inputPrice,
                outputPricePer1M = outputPrice,
                outputTokensPerSec = defaultSpeed,
                ttftSeconds = defaultTtft,
                badge = "Live"
            )
        }
    }
}
