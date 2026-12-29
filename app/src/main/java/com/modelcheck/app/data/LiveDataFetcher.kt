package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.ProviderEndpoint
import com.modelcheck.app.model.ReasoningEffortProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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
    val newlyDiscoveredModels: List<DiscoveredRemoteModel> = emptyList(),
    val benchLeaderMatches: Int = 0,
    val feedAsOf: String? = null
)

/**
 * Fully automatic, keyless live synchronization pipeline for ModelCheck:
 * 1. Auto-updated ModelCheck Live Feed on GitHub (refreshed every 6h via GitHub Actions with
 *    all official benchmarks: AA v5.1, Vals, LMArena, LiveBench 2.0, SWE-bench Pro, Terminal-Bench,
 *    HLE-Diamond, BenchLeader + effort profiles) — or user's custom JSON feed URL.
 * 2. BenchLeader Open Data JSON (https://www.benchleader.com/data/leaderboard.json, CC BY 4.0,
 *    no API key required, updated hourly) for instant hourly rankings, efforts, speeds & prices.
 * 3. OpenRouter public API (no key required) for live pricing, context windows & clean LLM
 *    discovery (filtering out non-LLM image/audio models, TEE/router suffixes & duplicates).
 * 4. Artificial Analysis Data API v2 (/api/v2/language/models/free paginated + performance_v3,
 *    optional user x-api-key).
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
        var blCount = 0
        var autoAdded = 0
        var customLoaded = false
        var feedAsOf: String? = null
        val notes = mutableListOf<String>()
        val newlyDiscovered = mutableListOf<DiscoveredRemoteModel>()

        // 1. Live Feed: User custom JSON URL OR default automated GitHub Actions feed (keyless)
        val hasCustomFeed = customFeedUrl.isNotBlank()
        val feedUrl = if (hasCustomFeed) customFeedUrl.trim() else DEFAULT_LIVE_FEED_URL
        runCatching {
            val req = Request.Builder()
                .url(feedUrl)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val parsed = parseLiveFeedPayload(body, json)
                    if (parsed.models.isNotEmpty()) {
                        feedAsOf = parsed.asOf
                        if (hasCustomFeed) {
                            currentModels = parsed.models.toMutableList()
                            customLoaded = true
                            notes += "Feed JSON (${parsed.models.size} modelli)"
                        } else {
                            val merged = mergeLiveFeedModels(currentModels, parsed.models)
                            currentModels = merged.models.toMutableList()
                            autoAdded += merged.addedCount
                            customLoaded = true
                            val dateSuffix = parsed.asOf?.let { " $it" }.orEmpty()
                            notes += if (merged.addedCount > 0) {
                                "Feed Live$dateSuffix (${merged.matchedCount} agg., +${merged.addedCount})"
                            } else {
                                "Feed Live$dateSuffix (${merged.matchedCount} agg.)"
                            }
                        }
                    }
                } else if (hasCustomFeed) {
                    notes += "Feed JSON HTTP ${resp.code}"
                }
            }
        }.onFailure {
            if (hasCustomFeed) {
                notes += "Feed JSON non raggiungibile"
            }
        }

        // 2. BenchLeader Open Data JSON (CC BY 4.0, free, no API key, refreshed hourly)
        runCatching {
            val req = Request.Builder()
                .url(BENCHLEADER_OPEN_DATA_URL)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(body).jsonObject
                    val asOf = root["as_of"]?.jsonPrimitive?.contentOrNull
                    if (feedAsOf == null && asOf != null) feedAsOf = asOf
                    val rows = root["rows"]?.jsonArray ?: JsonArray(emptyList())
                    if (rows.isNotEmpty()) {
                        val blResult = mergeBenchLeaderPayload(currentModels, rows, asOf)
                        currentModels = blResult.models.toMutableList()
                        blCount = blResult.matchedCount
                        autoAdded += blResult.addedCount
                        notes += if (blResult.addedCount > 0) {
                            "BenchLeader ($blCount agg., +${blResult.addedCount})"
                        } else {
                            "BenchLeader ($blCount agg.)"
                        }
                    }
                }
            }
        }

        // 3. OpenRouter public pricing, context & clean LLM discovery (models + dated checkpoints)
        runCatching {
            val req = Request.Builder()
                .url(OPENROUTER_MODELS_URL)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(body).jsonObject
                    val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
                    val orById = mutableMapOf<String, JsonObject>()
                    val orByCleanNormName = mutableMapOf<String, JsonObject>()
                    val orByCanonicalKey = mutableMapOf<String, JsonObject>()
                    val restrictedOrIds = mutableSetOf<String>()
                    val restrictedNormNames = mutableSetOf<String>()
                    val restrictedCanonKeys = mutableSetOf<String>()

                    for (el in data) {
                        val obj = el.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: continue
                        // Skip router aliases and endpoint modifier variants (:tee, :batch, :free, etc.)
                        if (id.startsWith("~") || ":" in id) continue
                        val description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val isRestricted = isRestrictedAccessDescription(description)
                        if (isRestricted) {
                            restrictedOrIds += id
                        }
                        orById[id] = obj
                        val rawName = obj["name"]?.jsonPrimitive?.contentOrNull ?: continue
                        val cleanName = cleanOpenRouterDisplayName(rawName, id)
                        val cleanNorm = normalizeKey(cleanName)
                        if (cleanNorm.isNotEmpty()) {
                            orByCleanNormName.putIfAbsent(cleanNorm, obj)
                            if (isRestricted) restrictedNormNames += cleanNorm
                        }
                        val canon = canonicalMatchKey(cleanName)
                        if (canon.isNotEmpty()) {
                            orByCanonicalKey.putIfAbsent(canon, obj)
                            if (isRestricted) restrictedCanonKeys += canon
                        }
                    }

                    val matchedOrIds = mutableSetOf<String>()
                    val existingIds = mutableSetOf<String>()

                    currentModels = currentModels.map { model ->
                        val modelCleanNorm = normalizeKey(model.name)
                        val modelCanon = canonicalMatchKey(model.name)
                        val modelSlugTail = model.aaSlug?.lowercase(Locale.US)

                        val matchEntry = model.openRouterId?.lowercase(Locale.US)
                            ?.let { id -> orById[id]?.let { id to it } }
                            ?: orByCleanNormName[modelCleanNorm]?.let { obj ->
                                (obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: "") to obj
                            }
                            ?: orByCanonicalKey[modelCanon]?.let { obj ->
                                val candidateId = obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: ""
                                val candidateName = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                if (hasConflictingCheckpointDate(model.name, candidateName) ||
                                    hasConflictingCheckpointDate(model.openRouterId.orEmpty(), candidateId)
                                ) {
                                    null
                                } else {
                                    candidateId to obj
                                }
                            }
                            ?: modelSlugTail?.let { slug ->
                                orById.entries.firstOrNull { (orId, _) ->
                                    orId.substringAfter("/").replace(".", "-") == slug
                                }?.let { it.key to it.value }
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
                            val resolvedOrId = model.openRouterId ?: matchEntry.first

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
                                    openRouterId = resolvedOrId,
                                    inputPricePer1M = newIn,
                                    outputPricePer1M = newOut,
                                    contextWindowTokens = ctx?.takeIf { it > 0 } ?: model.contextWindowTokens,
                                    providers = updatedProviders
                                )
                            } else if (ctx != null && ctx > 0) {
                                orCount++
                                model.copy(
                                    openRouterId = resolvedOrId,
                                    contextWindowTokens = ctx
                                )
                            } else {
                                model.copy(openRouterId = resolvedOrId)
                            }
                        } else {
                            existingIds += model.id
                            model
                        }
                    }.filter { model ->
                        val orId = model.openRouterId?.lowercase(Locale.US)
                        val normName = normalizeKey(model.name)
                        val canon = canonicalMatchKey(model.name)
                        val isRestrictedMatch = (orId != null && orId in restrictedOrIds) ||
                            normName in restrictedNormNames ||
                            canon in restrictedCanonKeys
                        !isRestrictedMatch
                    }.toMutableList()

                    val knownOrIds = currentModels.mapNotNull { it.openRouterId?.lowercase(Locale.US) }.toSet()
                    val knownNormNames = currentModels.map { normalizeKey(it.name) }.toSet()
                    val knownCanonKeys = currentModels.map { canonicalMatchKey(it.name) }.toSet()
                    val fourteenDaysAgoSec = (System.currentTimeMillis() / 1000L) - (14L * 86400L)

                    val autoDiscoveredFromOr = mutableListOf<AiModel>()
                    for (el in data) {
                        val obj = el.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: continue
                        if (id in matchedOrIds || id in knownOrIds || id in restrictedOrIds) continue
                        val createdSec = obj["created"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: continue
                        if (createdSec < fourteenDaysAgoSec) continue

                        val rawDisplayName = obj["name"]?.jsonPrimitive?.contentOrNull ?: id
                        val cleanName = cleanOpenRouterDisplayName(rawDisplayName, id)
                        val cleanNorm = normalizeKey(cleanName)
                        val cleanCanon = canonicalMatchKey(cleanName)
                        if (cleanNorm in knownNormNames) continue
                        if (cleanCanon in knownCanonKeys && !isCheckpointIdentifier(id) && !isCheckpointIdentifier(cleanName)) continue

                        val description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val arch = obj["architecture"]?.jsonObject
                        val modality = arch?.get("modality")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val tokenizer = arch?.get("tokenizer")?.jsonPrimitive?.contentOrNull.orEmpty()
                        val outputModalities = arch?.get("output_modalities")?.jsonArray
                            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                            .orEmpty()

                        val isCkpt = isCheckpointIdentifier(id) || isCheckpointIdentifier(cleanName)
                        if (!shouldAutoAddOpenRouterModel(
                                remoteId = id,
                                displayName = rawDisplayName,
                                isCheckpoint = isCkpt,
                                modality = modality,
                                outputModalities = outputModalities,
                                tokenizer = tokenizer,
                                description = description
                            )
                        ) continue

                        val providerSlug = id.substringBefore("/", "")
                        val pricing = obj["pricing"]?.jsonObject
                        val pIn = pricing?.get("prompt")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.times(1_000_000.0)
                        val pOut = pricing?.get("completion")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.times(1_000_000.0)
                        val ctx = obj["context_length"]?.jsonPrimitive?.intOrNull ?: 128_000
                        val maxOut = obj["top_provider"]?.jsonObject?.get("max_completion_tokens")?.jsonPrimitive?.intOrNull ?: 32_000
                        val blended = if (pIn != null && pOut != null && (pIn > 0.0 || pOut > 0.0)) {
                            (3.0 * pIn + pOut) / 4.0
                        } else null

                        newlyDiscovered += DiscoveredRemoteModel(
                            remoteId = id,
                            displayName = cleanName,
                            providerSlug = providerSlug,
                            sourceName = "OpenRouter",
                            blendedPricePer1M = blended
                        )

                        val isOpenWeightFlag = obj["is_open_weight"]?.jsonPrimitive?.booleanOrNull
                        val hfId = obj["hugging_face_id"]?.jsonPrimitive?.contentOrNull
                        val built = buildDiscoveredOpenRouterModel(
                            remoteId = id,
                            rawDisplayName = rawDisplayName,
                            createdEpochSec = createdSec,
                            inputPricePer1M = pIn?.coerceAtLeast(0.0) ?: 0.0,
                            outputPricePer1M = pOut?.coerceAtLeast(0.0) ?: 0.0,
                            contextWindowTokens = ctx.coerceAtLeast(8_192),
                            maxOutputTokens = maxOut.coerceAtLeast(4_096),
                            modality = modality,
                            isOpenWeight = isOpenWeightFlag,
                            huggingFaceId = hfId
                        )
                        if (built.id !in existingIds) {
                            existingIds += built.id
                            autoDiscoveredFromOr += built
                        }
                    }

                    // Keep unscored OpenRouter-only stubs tightly bounded (most models are already scored via Stages 1-2)
                    val selectedNewOr = autoDiscoveredFromOr
                        .sortedByDescending { it.isCheckpoint }
                        .take(10)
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

        // 4. Optional Artificial Analysis Data API v2 overlay (Free/Pro/Commercial + pagination + performance_v3)
        if (artificialAnalysisApiKey.isNotBlank()) {
            runCatching {
                val allAaItems = fetchArtificialAnalysisModels(artificialAnalysisApiKey.trim())
                if (allAaItems.isNotEmpty()) {
                    val mergeResult = mergeArtificialAnalysisPayload(currentModels, JsonArray(allAaItems))
                    currentModels = mergeResult.models.toMutableList()
                    aaCount = mergeResult.matchedCount
                    autoAdded += mergeResult.addedCount

                    notes += if (mergeResult.addedCount > 0) {
                        "AA API ($aaCount agg., +${mergeResult.addedCount} nuovi)"
                    } else {
                        "AA API ($aaCount agg.)"
                    }
                }
            }.onFailure { err ->
                notes += err.message?.takeIf { it.startsWith("AA API HTTP") } ?: "AA API non raggiungibile"
            }
        }

        val prunedModels = pruneSupersededModels(currentModels)

        LiveSyncOutcome(
            updatedModels = prunedModels,
            openRouterMatches = orCount,
            aaMatches = aaCount,
            autoAddedCount = autoAdded,
            customFeedLoaded = customLoaded,
            statusNote = if (notes.isEmpty()) "Snapshot locale" else notes.joinToString(" · "),
            newlyDiscoveredModels = newlyDiscovered.take(25),
            benchLeaderMatches = blCount,
            feedAsOf = feedAsOf
        )
    }

    private fun fetchArtificialAnalysisModels(apiKey: String): List<JsonElement> {
        val collected = mutableListOf<JsonElement>()
        var page = 1
        var maxPages = 5
        while (page <= maxPages) {
            val req = Request.Builder()
                .url("$AA_FREE_MODELS_URL?page=$page")
                .header("x-api-key", apiKey)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    if (page == 1 && resp.code == 404) {
                        return fetchLegacyArtificialAnalysisModels(apiKey)
                    }
                    if (page == 1) {
                        throw IllegalStateException("AA API HTTP ${resp.code}")
                    }
                    return collected
                }
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
                collected.addAll(data)

                val pagination = root["pagination"]?.jsonObject
                val hasMore = pagination?.get("has_more")?.jsonPrimitive?.booleanOrNull ?: false
                val totalPages = pagination?.get("total_pages")?.jsonPrimitive?.intOrNull
                if (totalPages != null) {
                    maxPages = minOf(totalPages, 5)
                }
                if (!hasMore || data.isEmpty()) {
                    return collected
                }
            }
            page++
        }
        return collected
    }

    private fun fetchLegacyArtificialAnalysisModels(apiKey: String): List<JsonElement> {
        val req = Request.Builder()
            .url("https://artificialanalysis.ai/api/v2/data/llms/models")
            .header("x-api-key", apiKey)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("AA API HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            val root = json.parseToJsonElement(body).jsonObject
            return root["data"]?.jsonArray?.toList() ?: emptyList()
        }
    }

    /**
     * Automatically looks up a model by name, BenchLeader ID (e.g. `qwen3-8-27b`), or OpenRouter ID
     * (e.g. `google/gemma-4-26b-a4b`) using keyless BenchLeader MCP + OpenRouter public catalog.
     */
    suspend fun lookupModelByNameOrId(query: String): AiModel? = withContext(Dispatchers.IO) {
        val rawQuery = query.trim()
        if (rawQuery.isBlank()) return@withContext null
        val slugCandidate = rawQuery.substringAfter("/").lowercase(Locale.US)
            .replace(".", "-")
            .replace(Regex("[^a-z0-9-]+"), "-")
            .trim('-')

        // 1. Query BenchLeader MCP `get_model` (keyless, returns full benchmarks + efforts + pricing)
        val blProfile = runCatching { fetchBenchLeaderModelProfile(slugCandidate) }.getOrNull()
            ?: runCatching {
                val searchRes = fetchBenchLeaderModelProfile(rawQuery.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-'))
                searchRes
            }.getOrNull()

        // 2. Query OpenRouter public catalog to enrich pricing/context/params or provide fallback if not on BenchLeader
        var orMatch: JsonObject? = null
        runCatching {
            val req = Request.Builder()
                .url(OPENROUTER_MODELS_URL)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
                    val qLower = rawQuery.lowercase(Locale.US)
                    val qNorm = normalizeKey(rawQuery)
                    orMatch = data.map { it.jsonObject }.firstOrNull { obj ->
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US).orEmpty()
                        val nm = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        !id.startsWith("~") && ":" !in id && (
                            id == qLower ||
                                id.substringAfter("/") == qLower ||
                                id.substringAfter("/").replace(".", "-") == slugCandidate ||
                                normalizeKey(cleanOpenRouterDisplayName(nm, id)) == qNorm
                            )
                    }
                }
            }
        }

        if (blProfile == null && orMatch == null) return@withContext null

        val blCfg = blProfile?.get("configuration")?.jsonObject
        val orId = orMatch?.get("id")?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US)
        val displayName = blProfile?.get("model")?.jsonPrimitive?.contentOrNull
            ?: blCfg?.get("model")?.jsonPrimitive?.contentOrNull
            ?: orMatch?.let { cleanOpenRouterDisplayName(it["name"]?.jsonPrimitive?.contentOrNull ?: rawQuery, orId ?: rawQuery) }
            ?: rawQuery
        val creator = canonicalLabName(
            blProfile?.get("developer")?.jsonPrimitive?.contentOrNull
                ?: blCfg?.get("developer")?.jsonPrimitive?.contentOrNull
                ?: orId?.substringBefore("/")
                ?: "Custom"
        )
        val modelId = "custom-${blProfile?.get("model_id")?.jsonPrimitive?.contentOrNull ?: slugCandidate.ifBlank { "model" }}"
        val hfId = orMatch?.get("hugging_face_id")?.jsonPrimitive?.contentOrNull.orEmpty()
        val explicitOpenWeights = blCfg?.get("open_weights")?.jsonPrimitive?.booleanOrNull
            ?: blProfile?.get("open_weights")?.jsonPrimitive?.booleanOrNull
            ?: orMatch?.get("is_open_weight")?.jsonPrimitive?.booleanOrNull
        val openWeights = inferOpenWeights(
            explicitFlag = explicitOpenWeights,
            huggingFaceId = hfId,
            modelId = modelId,
            displayName = displayName,
            openRouterId = orId
        )

        val benchIdMap = mapOf(
            "aa_intelligence_index_v5" to "aa_intel",
            "vals_index" to "vals_index",
            "vals_science_index" to "vals_science",
            "lmarena_text" to "lmarena",
            "livebench2_global" to "livebench",
            "scale_swe_bench_pro_v2_hard" to "swe_pro",
            "aa_terminalbench_41" to "terminal_bench",
            "aa_hle_diamond" to "hle_diamond",
            "aa_terminalbench_science" to "terminal_bench_science",
            "livebench_language" to "livebench_language"
        )
        val scores = mutableMapOf<String, Double>()
        blCfg?.get("index")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }?.let {
            scores["benchleader"] = it
        }
        blProfile?.get("results")?.jsonArray?.forEach { el ->
            val obj = el.jsonObject
            val mcBid = benchIdMap[obj["benchmark_id"]?.jsonPrimitive?.contentOrNull] ?: return@forEach
            val v = obj["value"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 } ?: return@forEach
            val prev = scores[mcBid]
            if (prev == null || v > prev) scores[mcBid] = v
        }

        val priceObj = blCfg?.get("price")?.jsonObject
        val blIn = priceObj?.get("input_usd_per_1m_tokens")?.jsonPrimitive?.doubleOrNull
            ?: priceObj?.get("input_usd_per_mtok")?.jsonPrimitive?.doubleOrNull
        val blOut = priceObj?.get("output_usd_per_1m_tokens")?.jsonPrimitive?.doubleOrNull
            ?: priceObj?.get("output_usd_per_mtok")?.jsonPrimitive?.doubleOrNull
        val orPricing = orMatch?.get("pricing")?.jsonObject
        val orIn = orPricing?.get("prompt")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.times(1_000_000.0)
        val orOut = orPricing?.get("completion")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.times(1_000_000.0)
        val pIn = (blIn ?: orIn ?: 0.0).coerceAtLeast(0.0)
        val pOut = (blOut ?: orOut ?: 0.0).coerceAtLeast(0.0)
        val tps = blCfg?.get("output_tokens_per_second")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 } ?: 0.0
        val ttft = blCfg?.get("time_to_first_token_seconds")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 } ?: 0.0
        val ctx = maxOf(
            blCfg?.get("context_window_tokens")?.jsonPrimitive?.intOrNull ?: 0,
            orMatch?.get("context_length")?.jsonPrimitive?.intOrNull ?: 0
        ).takeIf { it > 0 } ?: 128_000

        val effortsMap = linkedMapOf<String, Double>()
        listOfNotNull(blCfg).plus(blProfile?.get("other_configurations")?.jsonArray?.map { it.jsonObject }.orEmpty())
            .forEach { c ->
                val eff = c["effort"]?.jsonPrimitive?.contentOrNull?.let(::canonicalEffortLevel) ?: return@forEach
                val idx = c["index"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 } ?: return@forEach
                val prev = effortsMap[eff]
                if (prev == null || idx > prev) effortsMap[eff] = idx
            }
        val peakBl = effortsMap.values.maxOrNull()
        val reasoningLevels = effortsMap.entries
            .sortedBy { (lvl, _) -> EFFORT_ORDER.indexOf(lvl).takeIf { it >= 0 } ?: EFFORT_ORDER.size }
            .map { (lvl, idx) ->
                ReasoningEffortProfile(
                    level = lvl,
                    labelIt = effortLabelIt(lvl),
                    isBest = idx == peakBl,
                    benchLeaderIndex = idx
                )
            }

        val totalParamsB = extractParamsB("$hfId $displayName")

        AiModel(
            id = modelId,
            name = displayName,
            creator = creator,
            family = creator,
            releaseDate = blCfg?.get("release_date")?.jsonPrimitive?.contentOrNull ?: "Custom",
            openWeights = openWeights,
            reasoningCapable = reasoningLevels.isNotEmpty(),
            multimodal = true,
            contextWindowTokens = ctx,
            maxOutputTokens = 32_000,
            inputPricePer1M = pIn,
            outputPricePer1M = pOut,
            outputTokensPerSec = tps,
            ttftSeconds = ttft,
            scores = scores,
            providers = listOf(
                ProviderEndpoint(
                    providerName = if (orId != null) "OpenRouter" else "$creator API",
                    inputPricePer1M = pIn,
                    outputPricePer1M = pOut,
                    outputTokensPerSec = tps,
                    ttftSeconds = ttft,
                    isOfficial = orId == null,
                    badge = "Importato"
                )
            ),
            bestForTag = scores["benchleader"]?.let { "BenchLeader ${String.format(Locale.US, "%.1f", it)}" } ?: "Aggiunto manualmente",
            taglineIt = "Aggiunto tramite ricerca automatica (${if (blProfile != null) "BenchLeader" else "OpenRouter"}).",
            strengthsIt = listOfNotNull(
                scores["benchleader"]?.let { "BenchLeader Index: ${String.format(Locale.US, "%.1f", it)}" },
                scores["aa_intel"]?.let { "AA v5.1: ${String.format(Locale.US, "%.1f", it)}" }
            ).ifEmpty { listOf("Importato dall'utente") },
            caveatsIt = if (scores.size < 2) listOf("Copertura benchmark parziale: puoi integrare i punteggi manualmente.") else emptyList(),
            openRouterId = orId,
            aaSlug = blProfile?.get("model_id")?.jsonPrimitive?.contentOrNull ?: slugCandidate,
            accentHex = accentForLab(creator),
            tier = if (openWeights) "Open" else "Frontier",
            reasoningLevels = reasoningLevels,
            statusNoteIt = "Modello utente · ${scores.size} benchmark",
            isAutoDiscovered = true,
            totalParamsB = totalParamsB
        )
    }

    private fun fetchBenchLeaderModelProfile(modelId: String): JsonObject? {
        val bodyStr = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"get_model","arguments":{"model":"$modelId","results_limit":40}}}"""
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val reqBody = bodyStr.toRequestBody(mediaType)
        val req = Request.Builder()
            .url("https://www.benchleader.com/mcp")
            .header("Accept", "application/json, text/event-stream")
            .header("User-Agent", USER_AGENT)
            .post(reqBody)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            val text = raw["result"]?.jsonObject?.get("content")?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull ?: return null
            val profile = json.parseToJsonElement(text).jsonObject
            return if (profile["model"] != null) profile else null
        }
    }

    private fun extractParamsB(source: String): Double? {
        val m = Regex("(?:^|[^A-Za-z0-9])(\\d+(?:\\.\\d+)?)\\s*([TB])(?:[^A-Za-z0-9]|$)", RegexOption.IGNORE_CASE).find(source)
            ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        return if (m.groupValues[2].equals("T", ignoreCase = true)) v * 1000.0 else v
    }

    companion object {
        const val DEFAULT_LIVE_FEED_URL =
            "https://raw.githubusercontent.com/AtomoGentile/ModelCheck/main/data/live-feed.json"
        const val BENCHLEADER_OPEN_DATA_URL =
            "https://www.benchleader.com/data/leaderboard.json"
        const val OPENROUTER_MODELS_URL =
            "https://openrouter.ai/api/v1/models"
        const val AA_FREE_MODELS_URL =
            "https://artificialanalysis.ai/api/v2/language/models/free"
        private const val USER_AGENT = "ModelCheck-Android/1.3"

        private val CHECKPOINT_DATE_REGEX = Regex("(?:-|\\s)(?:20\\d{2}[-_]?\\d{2}[-_]?\\d{2}|\\d{4})(?:$|[^0-9a-zA-Z])")
        private val CHECKPOINT_TOKEN_REGEX = Regex("(?:^|[^0-9])(20\\d{6}|\\d{4})(?:$|[^0-9])")
        private val TRACKED_LAB_SLUGS = setOf(
            "openai", "anthropic", "google", "deepseek", "x-ai", "meta", "meta-llama",
            "mistralai", "moonshotai", "qwen", "z-ai", "minimax", "nvidia", "amazon",
            "tencent", "stepfun"
        )
        private val IGNORED_SUBSTRINGS = listOf(
            ":free", ":batch", ":nitro", ":floor", ":extended", ":thinking", ":tee", ":online", ":exacto",
            "(tee)", "-tee", "(batch)",
            "tts", "whisper", "embed", "rerank", "guard", "moderation",
            "realtime", "audio-only", "image-gen", "text-to-image", "text-to-video",
            "s2s", "transcribe",
            // Native image, video & music generation models (not text LLMs)
            "lyria", "nano-banana", "nano banana", "imagen", "veo-", "veo ", "sora",
            "gpt-image", "dall-e", "flux", "stable-diffusion", "midjourney", "music"
        )
        private val NON_TEXT_OUTPUT_MODALITIES = setOf("image", "audio", "video")
        private val RESTRICTED_ACCESS_REGEX = Regex(
            "(access is limited|limited access|restricted access|trusted access|" +
                "verified through|verification program|cyber verification|" +
                "invite[- ]only|waitlist|by application|allowlist|whitelist|" +
                "not publicly available|not yet public|private preview|closed beta|" +
                "early access only|authorized security|authorized vulnerability|" +
                "approved defenders|approved organizations|select customers)",
            RegexOption.IGNORE_CASE
        )

        fun isRestrictedAccessDescription(description: String): Boolean {
            if (description.isBlank()) return false
            return RESTRICTED_ACCESS_REGEX.containsMatchIn(description)
        }

        private val OPEN_WEIGHT_LAB_SLUGS = setOf(
            "deepseek", "meta-llama", "qwen", "z-ai", "mistralai", "moonshotai",
            "allenai", "nousresearch", "nvidia", "tiiuae", "ibm-granite", "stepfun"
        )
        private val OPEN_WEIGHT_FAMILY_REGEX = Regex(
            "(?:^|[^a-z0-9])(" +
                "gemma|qwen|qwq|llama|deepseek|mistral|mixtral|codestral|devstral|magistral|pixtral|" +
                "glm|chatglm|kimi|phi[-_ ]?[34]|nemotron|olmo|internlm|command[-_ ]?[ra]|gpt[-_ ]?oss|" +
                "minimax[-_ ]?m\\d|granite|falcon|hunyuan|yi[-_ ]?\\d" +
                ")(?:$|[^a-z0-9])",
            RegexOption.IGNORE_CASE
        )

        /**
         * Determines whether a model has open weights by combining explicit API flags,
         * Hugging Face repository presence, known open-weights labs, and family names.
         */
        fun inferOpenWeights(
            explicitFlag: Boolean? = null,
            huggingFaceId: String? = null,
            modelId: String = "",
            displayName: String = "",
            openRouterId: String? = null
        ): Boolean {
            if (explicitFlag == true) return true
            if (!huggingFaceId.isNullOrBlank()) return true
            if (explicitFlag == false) return false

            val labSlug = openRouterId?.substringBefore("/", "")?.lowercase(Locale.US).orEmpty()
            if (labSlug in OPEN_WEIGHT_LAB_SLUGS) return true

            val combined = "$modelId $displayName ${openRouterId.orEmpty()}"
            return OPEN_WEIGHT_FAMILY_REGEX.containsMatchIn(combined)
        }
        private val LEADING_CREATOR_PREFIXES = listOf(
            "openai ", "anthropic ", "google ", "deepseek ", "meta ", "mistral ai ",
            "moonshot ai ", "alibaba ", "amazon ", "stepfun ", "z ai ", "zhipu ",
            "minimax ", "nvidia ", "xai ", "spacexsi ", "tencent "
        )

        data class ParsedLiveFeed(
            val models: List<AiModel>,
            val asOf: String? = null
        )

        data class MergeResult(
            val models: List<AiModel>,
            val matchedCount: Int,
            val addedCount: Int
        )

        fun parseLiveFeedPayload(
            body: String,
            jsonParser: Json = Json { ignoreUnknownKeys = true; isLenient = true }
        ): ParsedLiveFeed {
            val trimmed = body.trim()
            if (trimmed.isEmpty()) return ParsedLiveFeed(emptyList(), null)
            return if (trimmed.startsWith("[")) {
                ParsedLiveFeed(
                    models = jsonParser.decodeFromString<List<AiModel>>(trimmed),
                    asOf = null
                )
            } else {
                val root = jsonParser.parseToJsonElement(trimmed).jsonObject
                val asOf = root["as_of"]?.jsonPrimitive?.contentOrNull
                    ?: root["asOf"]?.jsonPrimitive?.contentOrNull
                val modelsEl = root["models"] ?: return ParsedLiveFeed(emptyList(), asOf)
                val parsedModels = jsonParser.decodeFromJsonElement(
                    kotlinx.serialization.builtins.ListSerializer(AiModel.serializer()),
                    modelsEl
                )
                ParsedLiveFeed(models = parsedModels, asOf = asOf)
            }
        }

        fun mergeLiveFeedModels(
            baseModels: List<AiModel>,
            feedModels: List<AiModel>
        ): MergeResult {
            val feedById = feedModels.associateBy { it.id.lowercase(Locale.US) }
            val feedByOrId = feedModels.mapNotNull { m ->
                m.openRouterId?.lowercase(Locale.US)?.let { it to m }
            }.toMap()
            val feedByNormName = feedModels.associateBy { normalizeKey(it.name) }
            val feedByCanon = feedModels.associateBy { canonicalMatchKey(it.name) }

            val matchedFeedIds = mutableSetOf<String>()
            var matchedCount = 0

            val updated = baseModels.map { base ->
                val match = feedById[base.id.lowercase(Locale.US)]
                    ?: base.openRouterId?.lowercase(Locale.US)?.let { feedByOrId[it] }
                    ?: feedByNormName[normalizeKey(base.name)]
                    ?: feedByCanon[canonicalMatchKey(base.name)]?.takeIf {
                        !hasConflictingCheckpointDate(base.name, it.name)
                    }

                if (match == null) {
                    base
                } else {
                    matchedCount++
                    matchedFeedIds += match.id.lowercase(Locale.US)

                    val mergedScores = base.scores.toMutableMap().apply {
                        match.scores.forEach { (k, v) -> if (v > 0.0) put(k, v) }
                    }
                    val mergedLevels = mergeReasoningLevels(base.reasoningLevels, match.reasoningLevels)
                    val mergedProviders = if (match.providers.isNotEmpty()) {
                        val byName = base.providers.associateBy { it.providerName.lowercase(Locale.US) }.toMutableMap()
                        match.providers.forEach { incoming ->
                            val key = incoming.providerName.lowercase(Locale.US)
                            val existing = byName[key]
                            byName[key] = if (existing == null) {
                                incoming
                            } else {
                                existing.copy(
                                    inputPricePer1M = incoming.inputPricePer1M.takeIf { it > 0.0 } ?: existing.inputPricePer1M,
                                    outputPricePer1M = incoming.outputPricePer1M.takeIf { it > 0.0 } ?: existing.outputPricePer1M,
                                    outputTokensPerSec = incoming.outputTokensPerSec.takeIf { it > 0.0 } ?: existing.outputTokensPerSec,
                                    ttftSeconds = incoming.ttftSeconds.takeIf { it > 0.0 } ?: existing.ttftSeconds
                                )
                            }
                        }
                        byName.values.toList()
                    } else base.providers

                    base.copy(
                        scores = mergedScores,
                        reasoningLevels = mergedLevels,
                        inputPricePer1M = match.inputPricePer1M.takeIf { it > 0.0 } ?: base.inputPricePer1M,
                        outputPricePer1M = match.outputPricePer1M.takeIf { it > 0.0 } ?: base.outputPricePer1M,
                        outputTokensPerSec = match.outputTokensPerSec.takeIf { it > 0.0 } ?: base.outputTokensPerSec,
                        ttftSeconds = match.ttftSeconds.takeIf { it > 0.0 } ?: base.ttftSeconds,
                        contextWindowTokens = maxOf(base.contextWindowTokens, match.contextWindowTokens),
                        maxOutputTokens = maxOf(base.maxOutputTokens, match.maxOutputTokens),
                        openRouterId = match.openRouterId ?: base.openRouterId,
                        aaSlug = match.aaSlug ?: base.aaSlug,
                        totalParamsB = match.totalParamsB ?: base.totalParamsB,
                        activeParamsB = match.activeParamsB ?: base.activeParamsB,
                        providers = mergedProviders,
                        statusNoteIt = if (base.isAutoDiscovered && mergedScores.isNotEmpty()) {
                            match.statusNoteIt ?: "Aggiornato live · Benchmark ufficiali"
                        } else base.statusNoteIt
                    )
                }
            }.toMutableList()

            val existingIds = updated.map { it.id.lowercase(Locale.US) }.toMutableSet()
            val existingNames = updated.map { normalizeKey(it.name) }.toMutableSet()
            var addedCount = 0

            for (feedModel in feedModels) {
                val idKey = feedModel.id.lowercase(Locale.US)
                val normName = normalizeKey(feedModel.name)
                if (idKey in matchedFeedIds || idKey in existingIds || normName in existingNames) continue
                existingIds += idKey
                existingNames += normName
                updated += feedModel
                addedCount++
            }

            return MergeResult(models = updated, matchedCount = matchedCount, addedCount = addedCount)
        }

        private fun mergeReasoningLevels(
            existing: List<ReasoningEffortProfile>,
            incoming: List<ReasoningEffortProfile>
        ): List<ReasoningEffortProfile> {
            if (incoming.isEmpty()) return existing
            if (existing.isEmpty()) return incoming
            val byKey = existing.associateBy { it.level.lowercase(Locale.US) }.toMutableMap()
            for (inc in incoming) {
                val key = inc.level.lowercase(Locale.US)
                val old = byKey[key]
                byKey[key] = if (old == null) {
                    inc
                } else {
                    old.copy(
                        aaIndexV51 = inc.aaIndexV51 ?: old.aaIndexV51,
                        benchLeaderIndex = inc.benchLeaderIndex ?: old.benchLeaderIndex,
                        costPerTaskUsd = inc.costPerTaskUsd ?: old.costPerTaskUsd,
                        tokensPerTaskK = inc.tokensPerTaskK ?: old.tokensPerTaskK,
                        timePerTaskMinutes = inc.timePerTaskMinutes ?: old.timePerTaskMinutes
                    )
                }
            }
            val peakAa = byKey.values.mapNotNull { it.aaIndexV51 }.maxOrNull()
            val peakBl = byKey.values.mapNotNull { it.benchLeaderIndex }.maxOrNull()
            return byKey.values
                .sortedBy { lvl ->
                    val idx = EFFORT_ORDER.indexOf(lvl.level.lowercase(Locale.US))
                    if (idx >= 0) idx else EFFORT_ORDER.size
                }
                .map { lvl ->
                    val best = when {
                        peakAa != null -> lvl.aaIndexV51 == peakAa
                        peakBl != null -> lvl.benchLeaderIndex == peakBl
                        else -> lvl.isBest
                    }
                    lvl.copy(isBest = best)
                }
        }

        private data class ParsedBenchLeaderRow(
            val baseModelId: String,
            val modelName: String,
            val provider: String,
            val effort: String?,
            val index: Double,
            val openWeights: Boolean,
            val inputPrice: Double?,
            val outputPrice: Double?,
            val outputTokensPerSec: Double?,
            val ttfaSeconds: Double?
        )

        /**
         * Merges BenchLeader Open Data (`/data/leaderboard.json`, CC BY 4.0, updated hourly, no API key)
         * into [baseModels]:
         * - Groups model x reasoning-effort rows under ONE model.
         * - Updates `scores["benchleader"]` and `reasoningLevels[*].benchLeaderIndex`.
         * - Adds top newly ranked models (e.g. Claude Opus 5.6, Claude Sonnet 5.6, Kimi K3.2 Flash)
         *   with real index scores, pricing, speeds and reasoning efforts.
         */
        fun mergeBenchLeaderPayload(
            baseModels: List<AiModel>,
            rows: JsonArray,
            asOf: String? = null
        ): MergeResult {
            val parsed = mutableListOf<ParsedBenchLeaderRow>()
            for (el in rows) {
                val obj = el.jsonObject
                val modelName = obj["model"]?.jsonPrimitive?.contentOrNull?.trim() ?: continue
                val index = obj["index"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 } ?: continue
                val configId = obj["configuration_id"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US).orEmpty()
                val baseId = configId.substringBefore("@").ifBlank {
                    modelName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')
                }
                val provider = obj["provider"]?.jsonPrimitive?.contentOrNull
                    ?: obj["developer"]?.jsonPrimitive?.contentOrNull
                    ?: "AI Lab"
                val effortRaw = obj["effort"]?.jsonPrimitive?.contentOrNull
                val effort = effortRaw?.let(::canonicalEffortLevel)
                val openWeights = obj["open_weights"]?.jsonPrimitive?.booleanOrNull ?: false
                val pIn = obj["price_input_usd_per_mtok"]?.jsonPrimitive?.doubleOrNull?.takeIf { it >= 0.0 }
                val pOut = obj["price_output_usd_per_mtok"]?.jsonPrimitive?.doubleOrNull?.takeIf { it >= 0.0 }
                val tps = obj["output_tokens_per_second"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
                val ttfa = obj["time_to_first_answer_s"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }

                parsed += ParsedBenchLeaderRow(
                    baseModelId = baseId,
                    modelName = modelName,
                    provider = canonicalLabName(provider),
                    effort = effort,
                    index = index,
                    openWeights = openWeights,
                    inputPrice = pIn,
                    outputPrice = pOut,
                    outputTokensPerSec = tps,
                    ttfaSeconds = ttfa
                )
            }

            val groupsById = parsed.groupBy { it.baseModelId }
            val groupsByNormName = parsed.groupBy { normalizeKey(it.modelName) }
            val groupsByCanon = parsed.groupBy { canonicalMatchKey(it.modelName) }
            val matchedGroupIds = mutableSetOf<String>()
            var matchedCount = 0

            val updatedModels = baseModels.map { model ->
                val group = groupsById[model.id.lowercase(Locale.US)]
                    ?: model.aaSlug?.lowercase(Locale.US)?.let { groupsById[it] }
                    ?: groupsByNormName[normalizeKey(model.name)]
                    ?: groupsByCanon[canonicalMatchKey(model.name)]?.takeIf { grp ->
                        grp.none { hasConflictingCheckpointDate(model.name, it.modelName) }
                    }

                if (group.isNullOrEmpty()) {
                    model
                } else {
                    matchedCount++
                    group.forEach { matchedGroupIds += it.baseModelId }
                    val peakRow = group.maxBy { it.index }
                    val newScores = model.scores.toMutableMap()
                    newScores["benchleader"] = peakRow.index

                    val incomingLevels = group.mapNotNull { row ->
                        row.effort?.let { eff ->
                            ReasoningEffortProfile(
                                level = eff,
                                labelIt = effortLabelIt(eff),
                                isBest = row.index == peakRow.index,
                                benchLeaderIndex = row.index
                            )
                        }
                    }
                    val mergedLevels = mergeReasoningLevels(model.reasoningLevels, incomingLevels)

                    val updatedIn = if (model.inputPricePer1M <= 0.0 && peakRow.inputPrice != null) {
                        peakRow.inputPrice
                    } else model.inputPricePer1M
                    val updatedOut = if (model.outputPricePer1M <= 0.0 && peakRow.outputPrice != null) {
                        peakRow.outputPrice
                    } else model.outputPricePer1M
                    val updatedTps = if (model.outputTokensPerSec <= 0.0 && peakRow.outputTokensPerSec != null) {
                        peakRow.outputTokensPerSec
                    } else model.outputTokensPerSec

                    model.copy(
                        scores = newScores,
                        reasoningLevels = mergedLevels,
                        inputPricePer1M = updatedIn,
                        outputPricePer1M = updatedOut,
                        outputTokensPerSec = updatedTps,
                        statusNoteIt = if (model.isAutoDiscovered) {
                            "Aggiornato live · BenchLeader Index (${asOf ?: "Live"})"
                        } else model.statusNoteIt
                    )
                }
            }.toMutableList()

            val existingIds = updatedModels.map { it.id.lowercase(Locale.US) }.toMutableSet()
            val existingNormNames = updatedModels.map { normalizeKey(it.name) }.toMutableSet()
            var addedCount = 0

            for ((baseId, group) in groupsById) {
                if (baseId in matchedGroupIds) continue
                val peakRow = group.maxBy { it.index }
                val normName = normalizeKey(peakRow.modelName)
                val newId = "bl-$baseId"
                if (newId in existingIds || baseId in existingIds || normName in existingNormNames) continue

                // Skip proprietary models without public API pricing (typically unreleased/private/benchmark-only)
                val hasPublicPrice = (peakRow.inputPrice != null && peakRow.inputPrice > 0.0) ||
                    (peakRow.outputPrice != null && peakRow.outputPrice > 0.0)
                if (!peakRow.openWeights && !hasPublicPrice) continue

                val isCkpt = isCheckpointIdentifier(baseId) || isCheckpointIdentifier(peakRow.modelName)
                val isFlash = peakRow.modelName.contains("flash", ignoreCase = true) ||
                    peakRow.modelName.contains("lite", ignoreCase = true) ||
                    peakRow.modelName.contains("mini", ignoreCase = true) ||
                    peakRow.modelName.contains("nano", ignoreCase = true) ||
                    peakRow.modelName.contains("haiku", ignoreCase = true) ||
                    peakRow.modelName.contains("ember", ignoreCase = true)

                val effortProfiles = group
                    .mapNotNull { r -> r.effort?.let { it to r.index } }
                    .groupBy { it.first }
                    .map { (lvl, items) ->
                        val bestIdx = items.maxOf { it.second }
                        ReasoningEffortProfile(
                            level = lvl,
                            labelIt = effortLabelIt(lvl),
                            isBest = bestIdx == peakRow.index,
                            benchLeaderIndex = bestIdx
                        )
                    }
                    .sortedBy { lvl ->
                        val idx = EFFORT_ORDER.indexOf(lvl.level)
                        if (idx >= 0) idx else EFFORT_ORDER.size
                    }

                val pIn = peakRow.inputPrice ?: 0.0
                val pOut = peakRow.outputPrice ?: 0.0
                val tps = peakRow.outputTokensPerSec ?: 0.0
                val ttft = 0.0

                val built = AiModel(
                    id = newId,
                    name = peakRow.modelName,
                    creator = peakRow.provider,
                    family = peakRow.provider,
                    releaseDate = asOf ?: "Live",
                    openWeights = peakRow.openWeights,
                    reasoningCapable = effortProfiles.isNotEmpty() || peakRow.index >= 60.0,
                    multimodal = true,
                    contextWindowTokens = 256_000,
                    maxOutputTokens = 32_000,
                    inputPricePer1M = pIn,
                    outputPricePer1M = pOut,
                    outputTokensPerSec = tps,
                    ttftSeconds = ttft,
                    scores = mapOf("benchleader" to peakRow.index),
                    providers = listOf(
                        ProviderEndpoint(
                            providerName = "${peakRow.provider} API",
                            inputPricePer1M = pIn,
                            outputPricePer1M = pOut,
                            outputTokensPerSec = tps,
                            ttftSeconds = ttft,
                            isOfficial = true,
                            badge = "Live BenchLeader"
                        )
                    ),
                    bestForTag = "BenchLeader ${String.format(Locale.US, "%.1f", peakRow.index)}",
                    taglineIt = "Aggiunto live da BenchLeader Open Data (CC BY 4.0): indice ${String.format(Locale.US, "%.1f", peakRow.index)} su 78 benchmark indipendenti.",
                    strengthsIt = listOf(
                        "BenchLeader Index v1.9 live: ${String.format(Locale.US, "%.1f", peakRow.index)}"
                    ),
                    caveatsIt = listOf(
                        "Punteggi sui singoli sotto-benchmark in aggiornamento automatico col prossimo sync completo"
                    ),
                    aaSlug = baseId,
                    accentHex = accentForLab(peakRow.provider),
                    tier = if (isFlash) "Flash" else if (peakRow.openWeights) "Open" else "Frontier",
                    reasoningLevels = effortProfiles,
                    statusNoteIt = "Aggiornato live · BenchLeader Open Data (${asOf ?: "orario"})",
                    isAutoDiscovered = true,
                    isCheckpoint = isCkpt
                )

                existingIds += newId
                existingNormNames += normName
                updatedModels += built
                addedCount++
            }

            val pruned = pruneSupersededModels(updatedModels)
            val prunedIds = pruned.map { it.id }.toSet()
            val baseIds = baseModels.map { it.id }.toSet()
            val netAdded = prunedIds.count { it !in baseIds }

            return MergeResult(
                models = pruned,
                matchedCount = matchedCount,
                addedCount = netAdded
            )
        }

        private data class ModelLineage(
            val family: String,
            val major: Int,
            val minor: Int,
            val patch: Int = 0
        ) : Comparable<ModelLineage> {
            override fun compareTo(other: ModelLineage): Int {
                if (major != other.major) return major.compareTo(other.major)
                if (minor != other.minor) return minor.compareTo(other.minor)
                return patch.compareTo(other.patch)
            }
        }

        private val RE_CLAUDE_LINE = Regex("^claude (opus|sonnet|fable|haiku) (\\d+)(?: (\\d+))?$")
        private val RE_GPT_NAMED = Regex("^gpt (\\d+)(?: (\\d+))? (astra|sol|terra|luna)$")
        private val RE_GPT_LEGACY_5 = Regex("^gpt 5(?:\\b| .*)")
        private val RE_GEMINI_FLASH_LITE = Regex("^gemini (\\d+)(?: (\\d+))? flash lite$")
        private val RE_GEMINI_FLASH = Regex("^gemini (\\d+)(?: (\\d+))? flash$")
        private val RE_GEMINI_PRO = Regex("^gemini (\\d+)(?: (\\d+))? pro$")
        private val RE_DEEPSEEK_FLASH = Regex("^deepseek v(\\d+)(?: (\\d+))? flash(?: (\\d{4}))?$")
        private val RE_MUSE_EMBER = Regex("^muse ember(?: (\\d+)(?: (\\d+))?)?$")
        private val RE_MUSE_GLIMMER = Regex("^muse glimmer(?: (\\d+)(?: (\\d+))?)?$")
        private val RE_QWEN_MAX = Regex("^qwen ?(\\d+)(?: (\\d+))? max$")
        private val RE_KIMI_PRO = Regex("^kimi k(\\d+)(?: (\\d+))?(?: pro)?$")
        private val RE_KIMI_FLASH = Regex("^kimi k(\\d+)(?: (\\d+))? flash$")
        private val RE_GROK = Regex("^grok (\\d+)(?: (\\d+))?$")

        private fun extractModelLineage(name: String): ModelLineage? {
            val n = normalizeKey(name)
            RE_CLAUDE_LINE.matchEntire(n)?.let { m ->
                return ModelLineage("claude-${m.groupValues[1]}", m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull() ?: 0)
            }
            RE_GPT_NAMED.matchEntire(n)?.let { m ->
                return ModelLineage("gpt-${m.groupValues[3]}", m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0)
            }
            if (RE_GPT_LEGACY_5.matches(n)) return ModelLineage("gpt-legacy-5", 5, 0)
            RE_GEMINI_FLASH_LITE.matchEntire(n)?.let { m ->
                return ModelLineage("gemini-flash-lite", m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0)
            }
            RE_GEMINI_FLASH.matchEntire(n)?.let { m ->
                return ModelLineage("gemini-flash", m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0)
            }
            RE_GEMINI_PRO.matchEntire(n)?.let { m ->
                return ModelLineage("gemini-pro", m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0)
            }
            RE_DEEPSEEK_FLASH.matchEntire(n)?.let { m ->
                return ModelLineage(
                    "deepseek-v${m.groupValues[1]}-flash",
                    m.groupValues[1].toInt(),
                    m.groupValues[2].toIntOrNull() ?: 0,
                    m.groupValues[3].toIntOrNull() ?: 0
                )
            }
            RE_MUSE_EMBER.matchEntire(n)?.let { m ->
                return ModelLineage("muse-ember", m.groupValues[1].toIntOrNull() ?: 1, m.groupValues[2].toIntOrNull() ?: 0)
            }
            RE_MUSE_GLIMMER.matchEntire(n)?.let { m ->
                return ModelLineage("muse-glimmer", m.groupValues[1].toIntOrNull() ?: 1, m.groupValues[2].toIntOrNull() ?: 0)
            }
            if (n.startsWith("muse spark")) return ModelLineage("muse-spark-legacy", 1, 0)
            if (n == "muse wonder") return ModelLineage("muse-wonder", 1, 0)
            if (n == "muse wonder full") return ModelLineage("muse-wonder", 2, 0)
            RE_QWEN_MAX.matchEntire(n)?.let { m ->
                return ModelLineage("qwen-max", m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0)
            }
            RE_KIMI_PRO.matchEntire(n)?.let { m ->
                return ModelLineage("kimi-pro", m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0)
            }
            RE_KIMI_FLASH.matchEntire(n)?.let { m ->
                return ModelLineage("kimi-flash", m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0)
            }
            RE_GROK.matchEntire(n)?.let { m ->
                return ModelLineage("grok", m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0)
            }
            if (n == "mistral large 4") return ModelLineage("mistral-legacy-4", 4, 0)
            return null
        }

        /**
         * Automatically removes superseded older-generation models (e.g. GPT-5.x when GPT-6 exists,
         * Claude Opus 4.x/5.0/5.5 when Opus 5.6 exists, Gemini 3.5/3.6/3.7 Flash when 3.8 Flash exists,
         * old DeepSeek checkpoints, Muse Spark legacy) so the leaderboard stays focused on active models.
         */
        fun pruneSupersededModels(models: List<AiModel>): List<AiModel> {
            val hasGpt6 = models.any { normalizeKey(it.name).startsWith("gpt 6") }
            val hasGemini4 = models.any { normalizeKey(it.name).startsWith("gemini 4") }
            val hasMistral5 = models.any { normalizeKey(it.name).startsWith("mistral 5") }
            val hasMuseNext = models.any {
                val k = normalizeKey(it.name)
                k.startsWith("muse wonder") || k.startsWith("muse ember") || k.startsWith("muse glimmer")
            }

            val bestByFamily = mutableMapOf<String, ModelLineage>()
            for (m in models) {
                val lin = extractModelLineage(m.name) ?: continue
                val prev = bestByFamily[lin.family]
                if (prev == null || lin > prev) {
                    bestByFamily[lin.family] = lin
                }
            }

            return models.filter { m ->
                val lin = extractModelLineage(m.name) ?: return@filter true
                if (lin.family == "gpt-legacy-5" && hasGpt6) return@filter false
                if (lin.family == "gemini-pro" && lin.major < 4 && hasGemini4) return@filter false
                if (lin.family == "mistral-legacy-4" && hasMistral5) return@filter false
                if (lin.family == "muse-spark-legacy" && hasMuseNext) return@filter false
                val best = bestByFamily[lin.family]
                best == null || lin >= best
            }
        }

        fun cleanOpenRouterDisplayName(rawDisplayName: String, remoteId: String): String {
            return rawDisplayName.substringAfter(": ").trim().ifBlank { remoteId.substringAfter("/") }
        }

        fun isCheckpointIdentifier(raw: String): Boolean {
            val lower = raw.lowercase(Locale.US)
            return CHECKPOINT_DATE_REGEX.containsMatchIn(lower) ||
                lower.contains("preview") ||
                lower.contains("-exp") ||
                lower.contains("checkpoint")
        }

        private fun hasConflictingCheckpointDate(a: String, b: String): Boolean {
            val tokensA = CHECKPOINT_TOKEN_REGEX.findAll(a).map { it.groupValues[1] }.toSet()
            val tokensB = CHECKPOINT_TOKEN_REGEX.findAll(b).map { it.groupValues[1] }.toSet()
            return tokensA != tokensB && (tokensA.isNotEmpty() || tokensB.isNotEmpty())
        }

        fun shouldAutoAddOpenRouterModel(
            remoteId: String,
            displayName: String,
            isCheckpoint: Boolean = isCheckpointIdentifier(remoteId) || isCheckpointIdentifier(displayName),
            modality: String = "",
            outputModalities: List<String> = emptyList(),
            tokenizer: String = "",
            description: String = ""
        ): Boolean {
            val lowerId = remoteId.lowercase(Locale.US).trim()
            val lowerName = displayName.lowercase(Locale.US).trim()

            // Exclude OpenRouter router aliases (~...) and endpoint modifier variants (:tee, :batch, :free, etc.)
            if (lowerId.startsWith("~") || ":" in lowerId) return false
            if (tokenizer.equals("Router", ignoreCase = true)) return false

            // Exclude non-public / invite-only / verification-gated models automatically from description metadata
            if (isRestrictedAccessDescription(description)) return false

            // Exclude non-LLM audio/music/image/video generators by OpenRouter architecture metadata
            if (outputModalities.isNotEmpty()) {
                val lowerOuts = outputModalities.map { it.lowercase(Locale.US).trim() }.toSet()
                if ("text" !in lowerOuts) return false
                if (lowerOuts.any { it in NON_TEXT_OUTPUT_MODALITIES }) return false
            } else if ("->" in modality) {
                val outPart = modality.substringAfter("->").lowercase(Locale.US)
                if ("text" !in outPart) return false
                if (NON_TEXT_OUTPUT_MODALITIES.any { it in outPart }) return false
            }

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
                "x-ai", "xai", "spacexai", "spacexsi" -> "xAI"
                "meta", "meta-llama" -> "Meta"
                "mistralai", "mistral", "mistral ai" -> "Mistral AI"
                "moonshotai", "moonshot", "moonshot ai" -> "Moonshot AI"
                "qwen", "alibaba" -> "Alibaba"
                "z-ai", "z.ai", "zhipu", "zhipu ai" -> "Z.AI"
                "minimax" -> "MiniMax"
                "nvidia" -> "NVIDIA"
                "amazon" -> "Amazon"
                "tencent" -> "Tencent"
                "stepfun" -> "StepFun"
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
            "amazon" -> 0xFFF59E0B
            "stepfun" -> 0xFF6366F1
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
            modality: String,
            isOpenWeight: Boolean? = null,
            huggingFaceId: String? = null
        ): AiModel {
            val labSlug = remoteId.substringBefore("/", "other")
            val creator = canonicalLabName(labSlug)
            val cleanName = cleanOpenRouterDisplayName(rawDisplayName, remoteId)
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
            val openWeights = inferOpenWeights(
                explicitFlag = isOpenWeight,
                huggingFaceId = huggingFaceId,
                modelId = safeId,
                displayName = cleanName,
                openRouterId = remoteId.lowercase(Locale.US)
            )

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
                taglineIt = "Rilevato automaticamente su OpenRouter il $releaseLabel. I punteggi entreranno automaticamente appena pubblicati dai valutatori indipendenti.",
                strengthsIt = listOf("Aggiunto automaticamente appena pubblicato su OpenRouter"),
                caveatsIt = listOf("Non ancora valutato dai benchmark indipendenti pubblici (N/D)"),
                openRouterId = remoteId.lowercase(Locale.US),
                accentHex = accentForLab(creator),
                tier = if (isFlash) "Flash" else if (openWeights) "Open" else "Frontier",
                statusNoteIt = if (isCkpt) "Checkpoint rilevato live · In attesa benchmark" else "Nuovo modello rilevato live · In attesa benchmark",
                isAutoDiscovered = true,
                isCheckpoint = isCkpt
            )
        }

        data class ParsedAaEntry(
            val rawSlug: String,
            val baseSlug: String,
            val baseName: String,
            val effortLevel: String?,
            val obj: JsonObject
        )

        private val EFFORT_ORDER = listOf("none", "minimal", "low", "medium", "high", "xhigh", "max")

        private val PAREN_EFFORT_REGEX = Regex(
            """\s*\(([^)]+)\)\s*$""",
            RegexOption.IGNORE_CASE
        )

        private val SLUG_EFFORT_REGEX = Regex(
            """(?:^|-)(non-reasoning|no-reasoning|minimal|xhigh|medium|high|low|max|none|persistent|adaptive)$""",
            RegexOption.IGNORE_CASE
        )

        fun canonicalEffortLevel(token: String): String? {
            val cleaned = token.lowercase(Locale.US)
                .substringBefore(",")
                .trim()
                .replace("_", "-")
            return when (cleaned) {
                "none", "no-reasoning", "non-reasoning", "no reasoning", "off" -> "none"
                "minimal", "min" -> "minimal"
                "low" -> "low"
                "medium", "med" -> "medium"
                "high" -> "high"
                "xhigh", "extra-high", "extra high" -> "xhigh"
                "max" -> "max"
                else -> null
            }
        }

        private fun effortLabelIt(level: String): String = when (level) {
            "none" -> "Nessuno"
            "minimal" -> "Minimo"
            "low" -> "Basso"
            "medium" -> "Medio"
            "high" -> "Alto"
            "xhigh" -> "Extra-Alto"
            "max" -> "Max"
            else -> level.replaceFirstChar { it.titlecase(Locale.US) }
        }

        fun extractBaseAndEffort(slug: String, name: String): ParsedAaEntry {
            val lowerSlug = slug.lowercase(Locale.US).trim()
            val trimmedName = name.trim()

            var detectedEffort: String? = null
            var baseName = trimmedName
            val parenMatch = PAREN_EFFORT_REGEX.find(trimmedName)
            if (parenMatch != null) {
                val inside = parenMatch.groupValues[1]
                val parsed = canonicalEffortLevel(inside)
                if (parsed != null || inside.contains("persistent", ignoreCase = true) || inside.contains("adaptive", ignoreCase = true)) {
                    detectedEffort = parsed
                    baseName = trimmedName.removeRange(parenMatch.range).trim()
                }
            }

            var baseSlug = lowerSlug
            val slugMatch = SLUG_EFFORT_REGEX.find(lowerSlug)
            if (slugMatch != null) {
                val slugToken = slugMatch.groupValues[1]
                val parsed = canonicalEffortLevel(slugToken)
                if (detectedEffort == null) detectedEffort = parsed
                baseSlug = lowerSlug.removeRange(slugMatch.range).trimEnd('-')
            }

            return ParsedAaEntry(
                rawSlug = lowerSlug,
                baseSlug = baseSlug.ifBlank { lowerSlug },
                baseName = baseName.ifBlank { trimmedName },
                effortLevel = detectedEffort,
                obj = JsonObject(emptyMap())
            )
        }

        private fun extractEvalPercent(evals: JsonObject?, vararg keys: String): Double? {
            if (evals == null) return null
            for (k in keys) {
                val v = evals[k]?.jsonPrimitive?.doubleOrNull ?: continue
                if (v <= 0.0) continue
                return if (v <= 1.0) v * 100.0 else v
            }
            return null
        }

        private fun extractAaThroughput(obj: JsonObject): Double? {
            val perfV3 = obj["performance_v3"]?.jsonObject
            val v3Tps = perfV3?.get("mean_output_tokens_per_second")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
            if (v3Tps != null) return v3Tps
            val perfOld = obj["performance"]?.jsonObject
            return perfOld?.get("median_output_tokens_per_second")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
                ?: obj["median_output_tokens_per_second"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
        }

        private fun extractAaTtft(obj: JsonObject): Double? {
            val perfV3 = obj["performance_v3"]?.jsonObject
            val v3Ttft = perfV3?.get("mean_time_to_first_token_seconds")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
            if (v3Ttft != null) return v3Ttft
            val perfOld = obj["performance"]?.jsonObject
            return perfOld?.get("median_time_to_first_token_seconds")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
                ?: obj["median_time_to_first_token_seconds"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
        }

        private fun extractAaCostPerTask(obj: JsonObject): Double? {
            return obj["artificial_analysis_intelligence_index_cost"]?.jsonObject
                ?.get("cost_per_task")?.jsonObject
                ?.get("total_cost")?.jsonPrimitive?.doubleOrNull
                ?.takeIf { it > 0.0 }
        }

        /**
         * Merges an Artificial Analysis `/api/v2/language/models/free` (or Pro/legacy) array into [baseModels]:
         * - Groups effort-suffixed entries under a single base model instead of duplicating them.
         * - Updates matching `reasoningLevels` entries per effort level (including cost_per_task).
         * - Updates `scores["aa_intel"]` ONLY with the peak effort's score.
         * - Reads `performance_v3` throughput & TTFT (with legacy fallback).
         */
        fun mergeArtificialAnalysisPayload(
            baseModels: List<AiModel>,
            data: JsonArray
        ): MergeResult {
            val parsedEntries = mutableListOf<ParsedAaEntry>()
            for (el in data) {
                val obj = el.jsonObject
                val slug = obj["slug"]?.jsonPrimitive?.contentOrNull?.lowercase(Locale.US) ?: continue
                val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: continue
                val parsed = extractBaseAndEffort(slug, name)
                parsedEntries += parsed.copy(obj = obj)
            }

            val groupsByBaseSlug = parsedEntries.groupBy { it.baseSlug }
            val groupsByNormBaseName = parsedEntries.groupBy { normalizeKey(it.baseName) }
            val matchedRawSlugs = mutableSetOf<String>()
            var matchedCount = 0

            val updatedModels = baseModels.map { model ->
                val slugKey = model.aaSlug?.lowercase(Locale.US)?.let { extractBaseAndEffort(it, model.name).baseSlug }
                val group = slugKey?.let { groupsByBaseSlug[it] }
                    ?: groupsByNormBaseName[normalizeKey(model.name)]

                if (group.isNullOrEmpty()) {
                    model
                } else {
                    matchedCount++
                    group.forEach { matchedRawSlugs += it.rawSlug }

                    val newScores = model.scores.toMutableMap()
                    val levelsByKey = model.reasoningLevels.associateBy { it.level.lowercase(Locale.US) }.toMutableMap()

                    var bestEntry: JsonObject? = null
                    var bestAaIntel = -1.0
                    var bestAaCoding: Double? = null
                    var bestHle: Double? = null
                    var bestTb: Double? = null
                    var bestTbSci: Double? = null

                    for (entry in group) {
                        val evals = entry.obj["evaluations"]?.jsonObject
                        val aaIntel = evals?.get("artificial_analysis_intelligence_index")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
                        val aaCoding = evals?.get("artificial_analysis_coding_index")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
                        val hle = extractEvalPercent(evals, "hle_diamond", "hle")
                        val tb = extractEvalPercent(evals, "terminalbench_v4_1", "terminalbench_hard", "terminal_bench")
                        val tbSci = extractEvalPercent(evals, "terminalbench_science", "terminal_bench_science")
                        val costPerTask = extractAaCostPerTask(entry.obj)

                        if (aaIntel != null && aaIntel > bestAaIntel) {
                            bestAaIntel = aaIntel
                            bestEntry = entry.obj
                        }
                        if (aaCoding != null && (bestAaCoding == null || aaCoding > bestAaCoding)) bestAaCoding = aaCoding
                        if (hle != null && (bestHle == null || hle > bestHle)) bestHle = hle
                        if (tb != null && (bestTb == null || tb > bestTb)) bestTb = tb
                        if (tbSci != null && (bestTbSci == null || tbSci > bestTbSci)) bestTbSci = tbSci

                        val effort = entry.effortLevel
                        if (effort != null && aaIntel != null) {
                            val existingLvl = levelsByKey[effort]
                            levelsByKey[effort] = existingLvl?.copy(
                                aaIndexV51 = aaIntel,
                                costPerTaskUsd = costPerTask ?: existingLvl.costPerTaskUsd
                            ) ?: ReasoningEffortProfile(
                                level = effort,
                                labelIt = effortLabelIt(effort),
                                aaIndexV51 = aaIntel,
                                costPerTaskUsd = costPerTask
                            )
                        }
                    }

                    val peakFromLevels = levelsByKey.values.mapNotNull { it.aaIndexV51 }.maxOrNull()
                    val finalPeakAa = listOfNotNull(
                        bestAaIntel.takeIf { it > 0.0 },
                        peakFromLevels
                    ).maxOrNull()

                    if (finalPeakAa != null && finalPeakAa > 0.0) newScores["aa_intel"] = finalPeakAa
                    if (bestAaCoding != null) newScores["aa_coding"] = bestAaCoding
                    if (bestHle != null) newScores["hle_diamond"] = bestHle
                    if (bestTb != null) newScores["terminal_bench"] = bestTb
                    if (bestTbSci != null) newScores["terminal_bench_science"] = bestTbSci

                    val updatedLevels = if (levelsByKey.isNotEmpty()) {
                        val peakLvlAa = levelsByKey.values.mapNotNull { it.aaIndexV51 }.maxOrNull()
                        levelsByKey.values
                            .sortedBy { lvl ->
                                val idx = EFFORT_ORDER.indexOf(lvl.level.lowercase(Locale.US))
                                if (idx >= 0) idx else EFFORT_ORDER.size
                            }
                            .map { lvl ->
                                if (peakLvlAa != null) {
                                    lvl.copy(isBest = lvl.aaIndexV51 == peakLvlAa)
                                } else lvl
                            }
                    } else model.reasoningLevels

                    val refObj = bestEntry ?: group.first().obj
                    val tps = extractAaThroughput(refObj)
                    val ttft = extractAaTtft(refObj)
                    val pricing = refObj["pricing"]?.jsonObject
                    val pIn = pricing?.get("price_1m_input_tokens")?.jsonPrimitive?.doubleOrNull
                    val pOut = pricing?.get("price_1m_output_tokens")?.jsonPrimitive?.doubleOrNull

                    model.copy(
                        scores = newScores,
                        reasoningLevels = updatedLevels,
                        outputTokensPerSec = tps ?: model.outputTokensPerSec,
                        ttftSeconds = ttft ?: model.ttftSeconds,
                        inputPricePer1M = pIn?.takeIf { it >= 0.0 } ?: model.inputPricePer1M,
                        outputPricePer1M = pOut?.takeIf { it >= 0.0 } ?: model.outputPricePer1M,
                        statusNoteIt = if (model.isAutoDiscovered && finalPeakAa != null) {
                            "Auto-aggiunto · Benchmark live da Artificial Analysis"
                        } else model.statusNoteIt
                    )
                }
            }.toMutableList()

            val existingIds = updatedModels.map { it.id }.toMutableSet()
            val existingNormNames = updatedModels.map { normalizeKey(it.name) }.toMutableSet()
            val aaAdded = mutableListOf<AiModel>()

            for ((_, group) in groupsByBaseSlug) {
                val unmatched = group.filter { it.rawSlug !in matchedRawSlugs }
                if (unmatched.isEmpty()) continue
                val built = buildDiscoveredAaModelGroup(unmatched) ?: continue
                val normBuiltName = normalizeKey(built.name)
                if (built.id in existingIds || normBuiltName in existingNormNames) continue
                existingIds += built.id
                existingNormNames += normBuiltName
                aaAdded += built
            }

            updatedModels.addAll(aaAdded)
            return MergeResult(
                models = updatedModels,
                matchedCount = matchedCount,
                addedCount = aaAdded.size
            )
        }

        private fun buildDiscoveredAaModelGroup(group: List<ParsedAaEntry>): AiModel? {
            val scoredEntries = group.mapNotNull { entry ->
                val aaIntel = entry.obj["evaluations"]?.jsonObject
                    ?.get("artificial_analysis_intelligence_index")?.jsonPrimitive?.doubleOrNull
                    ?.takeIf { it > 0.0 } ?: return@mapNotNull null
                entry to aaIntel
            }
            if (scoredEntries.isEmpty()) return null

            val (peakEntry, peakAaIntel) = scoredEntries.maxBy { it.second }
            val obj = peakEntry.obj
            val baseSlug = peakEntry.baseSlug
            val baseName = peakEntry.baseName

            val evals = obj["evaluations"]?.jsonObject
            val aaCoding = evals?.get("artificial_analysis_coding_index")?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }
            val hle = extractEvalPercent(evals, "hle_diamond", "hle")
            val tb = extractEvalPercent(evals, "terminalbench_v4_1", "terminalbench_hard", "terminal_bench")
            val tbSci = extractEvalPercent(evals, "terminalbench_science", "terminal_bench_science")

            val creatorRaw = obj["model_creator"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull ?: "AI Lab"
            val creator = canonicalLabName(creatorRaw)
            val tps = extractAaThroughput(obj) ?: 0.0
            val ttft = extractAaTtft(obj) ?: 0.0
            val pricing = obj["pricing"]?.jsonObject
            val pIn = pricing?.get("price_1m_input_tokens")?.jsonPrimitive?.doubleOrNull?.coerceAtLeast(0.0) ?: 0.0
            val pOut = pricing?.get("price_1m_output_tokens")?.jsonPrimitive?.doubleOrNull?.coerceAtLeast(0.0) ?: 0.0
            val isCkpt = isCheckpointIdentifier(baseSlug) || isCheckpointIdentifier(baseName)

            val scores = buildMap {
                put("aa_intel", peakAaIntel)
                if (aaCoding != null) put("aa_coding", aaCoding)
                if (hle != null) put("hle_diamond", hle)
                if (tb != null) put("terminal_bench", tb)
                if (tbSci != null) put("terminal_bench_science", tbSci)
            }

            val effortProfiles = scoredEntries
                .mapNotNull { (e, score) -> e.effortLevel?.let { Triple(it, score, extractAaCostPerTask(e.obj)) } }
                .groupBy { it.first }
                .map { (lvl, items) ->
                    val bestItem = items.maxBy { it.second }
                    ReasoningEffortProfile(
                        level = lvl,
                        labelIt = effortLabelIt(lvl),
                        isBest = bestItem.second == peakAaIntel,
                        aaIndexV51 = bestItem.second,
                        costPerTaskUsd = bestItem.third
                    )
                }
                .sortedBy { lvl ->
                    val idx = EFFORT_ORDER.indexOf(lvl.level)
                    if (idx >= 0) idx else EFFORT_ORDER.size
                }

            return AiModel(
                id = "aa-$baseSlug",
                name = baseName,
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
                strengthsIt = listOf("AA Intelligence Index live: $peakAaIntel"),
                caveatsIt = listOf("Altri benchmark esterni non ancora sincronizzati (N/D)"),
                aaSlug = baseSlug,
                accentHex = accentForLab(creator),
                tier = if (baseName.contains("flash", ignoreCase = true) || baseName.contains("lite", ignoreCase = true)) "Flash" else "Frontier",
                reasoningLevels = effortProfiles,
                statusNoteIt = "Auto-aggiunto · Benchmark live da Artificial Analysis",
                isAutoDiscovered = true,
                isCheckpoint = isCkpt
            )
        }

        fun normalizeKey(raw: String): String {
            return raw.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
        }

        fun canonicalMatchKey(raw: String): String {
            var norm = normalizeKey(raw.substringAfter(": "))
            for (prefix in LEADING_CREATOR_PREFIXES) {
                if (norm.startsWith(prefix) && norm.length > prefix.length + 1) {
                    norm = norm.removePrefix(prefix).trim()
                    break
                }
            }
            // Strip redundant trailing "1 0" minor version (e.g. "ergo 1 0" <-> "ergo")
            norm = norm.replace(Regex("\\s+1\\s+0$"), "").trim()
            return norm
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
