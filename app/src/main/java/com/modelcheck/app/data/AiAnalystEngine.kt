package com.modelcheck.app.data

import com.modelcheck.app.model.AiProviderType
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ComparisonResult
import com.modelcheck.app.model.RankedModel
import com.modelcheck.app.model.RankingViewMode
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.model.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Hybrid editorial & verdict engine that explicitly distinguishes
 * Pure Performance verdicts from Value (Qualità/Prezzo) and Speed verdicts.
 */
class AiAnalystEngine(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun generateLocalLeaderboardNarrative(
        ranked: List<RankedModel>,
        benchmarks: List<BenchmarkSource>,
        config: ScoringConfig
    ): String {
        if (ranked.isEmpty()) {
            return "Nessun modello valutato corrisponde ai filtri attuali nella sezione ${config.activeDomain.titleIt}. Prova ad allargare i filtri o cambiare sezione."
        }
        val top1 = ranked.first()
        val top2 = ranked.getOrNull(1)
        val bestValue = ranked.maxByOrNull { it.valueScore }
        val fastest = ranked.maxByOrNull { it.model.outputTokensPerSec }
        val domainName = config.activeDomain.titleIt

        val sb = StringBuilder()
        when (config.rankingViewMode) {
            RankingViewMode.PERFORMANCE -> {
                sb.append("Nella sezione $domainName (Prestazioni Pure, senza interferenza di prezzo), ")
                sb.append("${top1.model.name} guida con ${String.format(Locale.US, "%.1f/100", top1.performanceScore)}")
                if (top2 != null) {
                    val gap = top1.performanceScore - top2.performanceScore
                    if (gap < 1.2) {
                        sb.append(", in un testa a testa ravvicinato con ${top2.model.name} (${String.format(Locale.US, "+%.1f", gap)} pt).")
                    } else {
                        sb.append(", precedendo ${top2.model.name} di ${String.format(Locale.US, "%.1f", gap)} punti.")
                    }
                } else {
                    sb.append(".")
                }
                if (bestValue != null && bestValue.model.id != top1.model.id) {
                    sb.append(" Guardando invece il solo rapporto Qualità/Prezzo, il miglior affare è ${bestValue.model.name} (${ScoringEngine.formatPrice(bestValue.model.blendedPricePer1M)}/1M, valore ${bestValue.valueScore.toInt()}/100).")
                }
            }

            RankingViewMode.VALUE -> {
                sb.append("In classifica Qualità/Prezzo ($domainName), ")
                sb.append("${top1.model.name} ottiene il miglior indice di efficienza (${top1.valueScore.toInt()}/100) ")
                sb.append("combinando ${String.format(Locale.US, "%.1f", top1.performanceScore)} di prestazioni pure a soli ${ScoringEngine.formatPrice(top1.model.blendedPricePer1M)}/1M blended.")
                val pureLeader = ranked.maxByOrNull { it.performanceScore }
                if (pureLeader != null && pureLeader.model.id != top1.model.id) {
                    sb.append(" Per qualità assoluta senza limiti di budget resta invece #1 ${pureLeader.model.name} (${String.format(Locale.US, "%.1f", pureLeader.performanceScore)}/100 a ${ScoringEngine.formatPrice(pureLeader.model.blendedPricePer1M)}/1M).")
                }
            }

            RankingViewMode.SPEED -> {
                sb.append("In classifica Velocità ($domainName), ")
                sb.append("${top1.model.name} domina con ${top1.model.outputTokensPerSec.toInt()} tok/s e primo token in ${String.format(Locale.US, "%.2fs", top1.model.ttftSeconds)}.")
                if (fastest != null && top2 != null) {
                    sb.append(" Alle sue spalle ${top2.model.name} (${top2.model.outputTokensPerSec.toInt()} tok/s, prestazioni ${String.format(Locale.US, "%.1f", top2.performanceScore)}/100).")
                }
            }
        }
        return sb.toString()
    }

    fun generateLocalComparisonNarrative(
        result: ComparisonResult,
        config: ScoringConfig
    ): String {
        val a = result.rankedA.model
        val b = result.rankedB.model
        val perfDiff = abs(result.rankedA.performanceScore - result.rankedB.performanceScore)
        val domainName = config.activeDomain.titleIt

        val sb = StringBuilder()
        // 1. Pure Performance Verdict
        sb.append("Prestazioni ($domainName): ")
        when (result.performanceWinnerSide) {
            -1 -> sb.append("${a.name} prevale con ${String.format(Locale.US, "%.1f", result.rankedA.performanceScore)} vs ${String.format(Locale.US, "%.1f", result.rankedB.performanceScore)} (+${String.format(Locale.US, "%.1f", perfDiff)} pt, ${result.benchmarkWinsA}-${result.benchmarkWinsB} nei benchmark). ")
            1 -> sb.append("${b.name} prevale con ${String.format(Locale.US, "%.1f", result.rankedB.performanceScore)} vs ${String.format(Locale.US, "%.1f", result.rankedA.performanceScore)} (+${String.format(Locale.US, "%.1f", perfDiff)} pt, ${result.benchmarkWinsB}-${result.benchmarkWinsA} nei benchmark). ")
            else -> sb.append("sostanziale parità tra ${a.name} e ${b.name} (${String.format(Locale.US, "%.1f", result.rankedA.performanceScore)} vs ${String.format(Locale.US, "%.1f", result.rankedB.performanceScore)}). ")
        }

        // 2. Separate Value & Speed Verdict
        sb.append("Qualità/Prezzo & Velocità: ")
        when (result.valueWinnerSide) {
            -1 -> sb.append("${a.name} vince nettamente l'efficienza (${result.rankedA.valueScore.toInt()} vs ${result.rankedB.valueScore.toInt()}/100); ")
            1 -> sb.append("${b.name} vince l'efficienza economica (${result.rankedB.valueScore.toInt()} vs ${result.rankedA.valueScore.toInt()}/100); ")
            else -> sb.append("valore simile; ")
        }
        sb.append("${result.costRatioText.replaceFirstChar { it.lowercase() }} e ${result.speedRatioText.replaceFirstChar { it.lowercase() }}.")

        return sb.toString()
    }

    suspend fun generateExternalLeaderboardNarrative(
        ranked: List<RankedModel>,
        benchmarks: List<BenchmarkSource>,
        config: ScoringConfig,
        settings: UserSettings
    ): Result<String> {
        val activeNames = benchmarks.filter { it.id in config.selectedBenchmarkIds }.joinToString(", ") { it.name }
        val topRows = ranked.take(6).joinToString("\n") { r ->
            "#${r.rank} ${r.model.name} (${r.model.creator}) — Prestazioni ${String.format(Locale.US, "%.1f", r.performanceScore)} | Qualità/Prezzo ${r.valueScore.toInt()} | Prezzo ${ScoringEngine.formatPrice(r.model.blendedPricePer1M)}/1M | Velocità ${r.model.outputTokensPerSec.toInt()} tok/s | Pareto=${r.isParetoOptimal}"
        }
        val prompt = """
            Sei l'analista editoriale di ModelCheck (app Android di benchmark AI).
            Scrivi un commento chiaro e concreto in italiano (massimo 90 parole) distinguendo nettamente Prestazioni Pure da Qualità/Prezzo.
            Sezione attiva: ${config.activeDomain.titleIt} | Vista: ${config.rankingViewMode.titleIt}.
            Benchmark attivi: $activeNames
            Top 6 attuale:
            $topRows
            Indica chi domina le prestazioni pure e qual è il miglior modello qualità/prezzo.
        """.trimIndent()

        return callConfiguredLlm(prompt, settings)
    }

    suspend fun generateExternalComparisonNarrative(
        result: ComparisonResult,
        settings: UserSettings
    ): Result<String> {
        val a = result.rankedA
        val b = result.rankedB
        val duelLines = (result.benchmarkDuels + result.operationalDuels).joinToString("\n") { d ->
            "- ${d.label}: ${a.model.name}=${d.formattedA} vs ${b.model.name}=${d.formattedB}"
        }
        val prompt = """
            Sei l'analista di ModelCheck. Scrivi un verdetto 1v1 incisivo in italiano (massimo 95 parole) tra ${a.model.name} e ${b.model.name}, separando chiaramente Prestazioni Pure da Qualità/Prezzo.
            Prestazioni Pure: ${a.model.name}=${String.format(Locale.US, "%.1f", a.performanceScore)} vs ${b.model.name}=${String.format(Locale.US, "%.1f", b.performanceScore)} (benchmark vinti: ${result.benchmarkWinsA}-${result.benchmarkWinsB}).
            Qualità/Prezzo: ${a.model.name}=${a.valueScore.toInt()}/100 vs ${b.model.name}=${b.valueScore.toInt()}/100.
            Dettaglio metriche:
            $duelLines
            Concludi dicendo quando scegliere l'uno (prestazioni) e quando l'altro (valore/velocità).
        """.trimIndent()

        return callConfiguredLlm(prompt, settings)
    }

    suspend fun testConnection(settings: UserSettings): Result<String> {
        if (settings.aiProviderType == AiProviderType.LOCAL_ENGINE) {
            return Result.success("Motore Locale attivo e pronto (0 ms, offline).")
        }
        return callConfiguredLlm(
            prompt = "Rispondi in italiano con una sola frase brevissima: conferma che ModelCheck è connesso.",
            settings = settings
        )
    }

    private suspend fun callConfiguredLlm(
        prompt: String,
        settings: UserSettings
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            when (settings.aiProviderType) {
                AiProviderType.LOCAL_ENGINE -> error("Usa il motore locale direttamente")

                AiProviderType.GEMINI -> {
                    val key = settings.aiApiKey.trim()
                    require(key.isNotEmpty()) { "Inserisci la tua API key Gemini nelle impostazioni." }
                    val model = settings.aiModelName.ifBlank { AiProviderType.GEMINI.defaultModel }.trim()
                    val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$key"
                    val payload = buildJsonObject {
                        put("contents", buildJsonArray {
                            add(buildJsonObject {
                                put("parts", buildJsonArray {
                                    add(buildJsonObject { put("text", prompt) })
                                })
                            })
                        })
                        put("generationConfig", buildJsonObject {
                            put("temperature", 0.4)
                            put("maxOutputTokens", 260)
                        })
                    }.toString()

                    val req = Request.Builder()
                        .url(url)
                        .post(payload.toRequestBody(jsonMediaType))
                        .build()

                    client.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) error("Gemini HTTP ${resp.code}: ${body.take(140)}")
                        val root = json.parseToJsonElement(body).jsonObject
                        val text = root["candidates"]?.jsonArray?.firstOrNull()
                            ?.jsonObject?.get("content")?.jsonObject
                            ?.get("parts")?.jsonArray?.firstOrNull()
                            ?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
                        text?.trim().takeUnless { it.isNullOrBlank() } ?: error("Risposta Gemini vuota")
                    }
                }

                AiProviderType.OPENAI, AiProviderType.OPENROUTER, AiProviderType.LOCAL_OLLAMA -> {
                    val isLocal = settings.aiProviderType == AiProviderType.LOCAL_OLLAMA
                    val key = settings.aiApiKey.trim()
                    if (!isLocal) {
                        require(key.isNotEmpty()) { "Inserisci l'API key per ${settings.aiProviderType.labelIt}." }
                    }
                    val baseUrl = when (settings.aiProviderType) {
                        AiProviderType.OPENAI -> AiProviderType.OPENAI.defaultBaseUrl
                        AiProviderType.OPENROUTER -> AiProviderType.OPENROUTER.defaultBaseUrl
                        AiProviderType.LOCAL_OLLAMA -> settings.aiBaseUrl.ifBlank { AiProviderType.LOCAL_OLLAMA.defaultBaseUrl }
                        else -> ""
                    }.trimEnd('/')
                    val model = settings.aiModelName.ifBlank { settings.aiProviderType.defaultModel }.trim()

                    val payload = buildJsonObject {
                        put("model", model)
                        put("temperature", 0.4)
                        put("max_tokens", 260)
                        put("messages", buildJsonArray {
                            add(buildJsonObject {
                                put("role", "system")
                                put("content", "Sei un analista tecnico AI sintetico e preciso. Rispondi sempre in italiano.")
                            })
                            add(buildJsonObject {
                                put("role", "user")
                                put("content", prompt)
                            })
                        })
                    }.toString()

                    val reqBuilder = Request.Builder()
                        .url("$baseUrl/chat/completions")
                        .post(payload.toRequestBody(jsonMediaType))
                    if (key.isNotEmpty()) {
                        reqBuilder.header("Authorization", "Bearer $key")
                    }
                    if (settings.aiProviderType == AiProviderType.OPENROUTER) {
                        reqBuilder.header("HTTP-Referer", "https://github.com/AtomoGentile/ModelCheck")
                        reqBuilder.header("X-Title", "ModelCheck Android")
                    }

                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) error("HTTP ${resp.code}: ${body.take(140)}")
                        val root = json.parseToJsonElement(body).jsonObject
                        val text = root["choices"]?.jsonArray?.firstOrNull()
                            ?.jsonObject?.get("message")?.jsonObject
                            ?.get("content")?.jsonPrimitive?.contentOrNull
                        text?.trim().takeUnless { it.isNullOrBlank() } ?: error("Risposta AI vuota")
                    }
                }
            }
        }
    }
}
