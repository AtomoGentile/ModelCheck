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
    val customFeedLoaded: Boolean,
    val statusNote: String,
    val newlyDiscoveredModels: List<DiscoveredRemoteModel> = emptyList()
)

/**
 * Fetches live pricing, context limits, speed, and benchmark updates from:
 * 1. OpenRouter public API (no key required)
 * 2. Artificial Analysis Free Data API (optional user x-api-key)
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
        var currentModels = baseModels
        var orCount = 0
        var aaCount = 0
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
                            currentModels = parsed
                            customLoaded = true
                            notes += "Feed JSON (${parsed.size} modelli)"
                        }
                    }
                }
            }.onFailure {
                notes += "Feed JSON non raggiungibile"
            }
        }

        // 2. OpenRouter public pricing & context overlay (no API key needed)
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
                    currentModels = currentModels.map { model ->
                        val matchEntry = model.openRouterId?.lowercase(Locale.US)?.let { id -> orById[id]?.let { id to it } }
                            ?: orByNormName[normalizeKey(model.name)]?.let { obj ->
                                (obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: "") to obj
                            }
                            ?: orById.entries.firstOrNull { (k, _) ->
                                k.contains(normalizeKey(model.name).replace(" ", "-"))
                            }?.let { it.key to it.value }

                        if (matchEntry != null) {
                            matchedOrIds += matchEntry.first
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
                            model
                        }
                    }

                    // Discover newly published models (created within the last 14 days and not in local dataset)
                    val fourteenDaysAgoSec = (System.currentTimeMillis() / 1000L) - (14L * 86400L)
                    for (el in data) {
                        val obj = el.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: continue
                        if (id in matchedOrIds) continue
                        val createdSec = obj["created"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: continue
                        if (createdSec < fourteenDaysAgoSec) continue
                        val providerSlug = id.substringBefore("/", "")
                        if (providerSlug.isBlank()) continue
                        val displayName = obj["name"]?.jsonPrimitive?.contentOrNull ?: id
                        val pricing = obj["pricing"]?.jsonObject
                        val pIn = pricing?.get("prompt")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.times(1_000_000.0)
                        val pOut = pricing?.get("completion")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.times(1_000_000.0)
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
                    }

                    notes += "OpenRouter Live ($orCount aggiornati)"
                } else {
                    notes += "OpenRouter HTTP ${resp.code}"
                }
            }
        }.onFailure {
            notes += "OpenRouter offline"
        }

        // 3. Optional Artificial Analysis Data API overlay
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

                        currentModels = currentModels.map { model ->
                            val match = model.aaSlug?.lowercase(Locale.US)?.let { aaBySlug[it] }
                                ?: aaByName[normalizeKey(model.name)]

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
                                    outputPricePer1M = pOut?.takeIf { it >= 0.0 } ?: model.outputPricePer1M
                                )
                            } else {
                                model
                            }
                        }
                        notes += "AA API ($aaCount aggiornati)"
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
            customFeedLoaded = customLoaded,
            statusNote = if (notes.isEmpty()) "Snapshot locale" else notes.joinToString(" · "),
            newlyDiscoveredModels = newlyDiscovered.take(25)
        )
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

    private fun normalizeKey(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }
}
