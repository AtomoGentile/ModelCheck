package com.modelcheck.app.data

import com.modelcheck.app.model.AiProviderType
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ComparisonResult
import com.modelcheck.app.model.RankedModel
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
 * Hybrid editorial & verdict engine:
 * - Instant zero-latency local analytical prose in Italian
 * - Optional deep AI generation via Gemini API, OpenAI API, OpenRouter, or local Ollama/LM Studio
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
            return "Nessun modello corrisponde ai filtri attuali. Prova ad alzare il tetto di prezzo o ad allentare i filtri per ricalcolare la classifica."
        }
        val activeBenchmarks = benchmarks.filter { it.id in config.selectedBenchmarkIds }
            .ifEmpty { benchmarks }
        val top1 = ranked.first()
        val top2 = ranked.getOrNull(1)
        val bestValue = ranked.maxByOrNull { it.valueScore }
        val fastest = ranked.maxByOrNull { it.model.outputTokensPerSec }
        val cheapest = ranked.minByOrNull { it.model.blendedPricePer1M }

        val sb = StringBuilder()
        val presetName = config.activePreset?.titleIt ?: "selezione personalizzata (${activeBenchmarks.size} benchmark)"
        sb.append("Con il profilo $presetName, ")
        sb.append("${top1.model.name} (${top1.model.creator}) conquista il 1° posto con ")
        sb.append(String.format(Locale.US, "%.1f/100", top1.compositeScore))

        if (top2 != null) {
            val gap = top1.compositeScore - top2.compositeScore
            if (gap < 1.2) {
                sb.append(", in un testa a testa serratissimo con ${top2.model.name} (distacco di soli ${String.format(Locale.US, "%.1f", gap)} punti).")
            } else {
                sb.append(", staccando ${top2.model.name} di ${String.format(Locale.US, "%.1f", gap)} punti.")
            }
        } else {
            sb.append(".")
        }

        if (bestValue != null && bestValue.model.id != top1.model.id) {
            sb.append(" Per massimizzare il budget spicca ${bestValue.model.name} (${ScoringEngine.formatPrice(bestValue.model.blendedPricePer1M)}/1M blended, indice qualità/prezzo ${bestValue.valueScore.toInt()}/100).")
        } else if (cheapest != null && cheapest.model.id != top1.model.id) {
            sb.append(" L'opzione più leggera sul portafoglio è ${cheapest.model.name} a ${ScoringEngine.formatPrice(cheapest.model.blendedPricePer1M)}/1M.")
        }

        if (fastest != null && fastest.model.id != top1.model.id) {
            sb.append(" Se conti ogni millisecondo, ${fastest.model.name} guida la velocità con ${fastest.model.outputTokensPerSec.toInt()} tok/s.")
        }

        return sb.toString()
    }

    fun generateLocalComparisonNarrative(
        result: ComparisonResult,
        config: ScoringConfig
    ): String {
        val a = result.rankedA.model
        val b = result.rankedB.model
        val scoreDiff = abs(result.rankedA.compositeScore - result.rankedB.compositeScore)

        val sb = StringBuilder()
        when (result.overallWinnerSide) {
            -1 -> sb.append("${a.name} vince il confronto 1v1 con ${String.format(Locale.US, "%.1f", result.rankedA.compositeScore)} contro ${String.format(Locale.US, "%.1f", result.rankedB.compositeScore)} (+${String.format(Locale.US, "%.1f", scoreDiff)} pt, ${result.roundsWonA} round vinti a ${result.roundsWonB}). ")
            1 -> sb.append("${b.name} vince il confronto 1v1 con ${String.format(Locale.US, "%.1f", result.rankedB.compositeScore)} contro ${String.format(Locale.US, "%.1f", result.rankedA.compositeScore)} (+${String.format(Locale.US, "%.1f", scoreDiff)} pt, ${result.roundsWonB} round vinti a ${result.roundsWonA}). ")
            else -> sb.append("Pareggio sostanziale tra ${a.name} e ${b.name} (${String.format(Locale.US, "%.1f", result.rankedA.compositeScore)} vs ${String.format(Locale.US, "%.1f", result.rankedB.compositeScore)}): la scelta dipende dal tuo caso d'uso. ")
        }

        // Highlight key benchmark advantages
        val bestA = result.benchmarkDuels.filter { it.winnerSide == -1 }
            .maxByOrNull { it.normalizedA - it.normalizedB }
        val bestB = result.benchmarkDuels.filter { it.winnerSide == 1 }
            .maxByOrNull { it.normalizedB - it.normalizedA }

        if (bestA != null) {
            sb.append("${a.name} prevale soprattutto su ${bestA.label} (${bestA.formattedA} vs ${bestA.formattedB}). ")
        }
        if (bestB != null) {
            sb.append("${b.name} risponde su ${bestB.label} (${bestB.formattedB} vs ${bestB.formattedA}). ")
        }

        sb.append("Sul piano operativo: ${result.costRatioText.replaceFirstChar { it.lowercase() }} e ${result.speedRatioText.replaceFirstChar { it.lowercase() }}. ")

        // Practical takeaway
        val cheaper = if (a.blendedPricePer1M <= b.blendedPricePer1M) a else b
        val smarter = if (result.rankedA.benchmarkScore >= result.rankedB.benchmarkScore) a else b
        if (cheaper.id == smarter.id) {
            sb.append("Verdetto pratico: ${smarter.name} domina sia per qualità sia per costo sui ${config.selectedBenchmarkIds.size} benchmark selezionati.")
        } else {
            sb.append("Verdetto pratico: scegli ${smarter.name} quando conta l'accuratezza massima, oppure ${cheaper.name} per scalare in produzione tenendo sotto controllo la spesa API.")
        }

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
            "#${r.rank} ${r.model.name} (${r.model.creator}) — ModelCheck ${String.format(Locale.US, "%.1f", r.compositeScore)} | Bench ${String.format(Locale.US, "%.1f", r.benchmarkScore)} | Prezzo ${ScoringEngine.formatPrice(r.model.blendedPricePer1M)}/1M | Velocità ${r.model.outputTokensPerSec.toInt()} tok/s | Pareto=${r.isParetoOptimal}"
        }
        val prompt = """
            Sei l'analista editoriale di ModelCheck (un'app Android di comparazione modelli AI).
            Scrivi un commento chiaro, brillante e concreto in italiano (massimo 90 parole, niente elenchi puntati lunghi, tono da guida tecnica moderna) che decreti il miglior modello in base ai dati seguenti.
            Benchmark attivi: $activeNames
            Pesi: Qualità ${(config.qualityWeight * 100).toInt()}%, Valore/Prezzo ${(config.valueWeight * 100).toInt()}%, Velocità ${(config.speedWeight * 100).toInt()}%.
            Top 6 attuale:
            $topRows
            Spiega chi vince, se il distacco giustifica il prezzo e indica il miglior compromesso qualità/prezzo o velocità.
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
            Sei l'analista di ModelCheck. Scrivi un verdetto 1v1 incisivo e pratico in italiano (massimo 95 parole) tra ${a.model.name} (${a.model.creator}) e ${b.model.name} (${b.model.creator}).
            Punteggio complessivo: ${a.model.name}=${String.format(Locale.US, "%.1f", a.compositeScore)} vs ${b.model.name}=${String.format(Locale.US, "%.1f", b.compositeScore)}.
            Round vinti: ${result.roundsWonA} a ${result.roundsWonB}.
            Dettaglio metriche:
            $duelLines
            Provider A: ${a.model.providers.joinToString { it.providerName }}.
            Provider B: ${b.model.providers.joinToString { it.providerName }}.
            Concludi dicendo esattamente quando scegliere l'uno e quando l'altro.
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
