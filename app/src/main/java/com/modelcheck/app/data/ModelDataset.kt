package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkCategory
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ProviderEndpoint

/**
 * Curated December 15, 2026 baseline dataset audited to eliminate repeated/overlapping benchmarks
 * and fix pricing/score inaccuracies.
 *
 * Default independent set (5 distinct organizations, 0% test overlap):
 *  - Artificial Analysis Intelligence Index v5.0.2
 *  - Vals Index v2.3 (Finance, Coding, Legal, Tax)
 *  - LMArena Text Elo (Arena Intelligence)
 *  - LiveBench 2.0 (Contamination-free long-horizon work)
 *  - SWE-bench Pro (Scale / SWE-bench)
 *
 * Optional specialized benchmarks (Vals Science Index, Terminal-Bench 4.1, AA Coding Agent Index)
 * explicitly declare overlaps via `overlapsWithIds` so ScoringEngine prevents double counting.
 *
 * Missing scores are intentionally omitted (rendered as "N/D") instead of fabricated.
 */
object ModelDataset {

    const val SNAPSHOT_DATE = "15 Dic 2026"

    val benchmarks: List<BenchmarkSource> = listOf(
        BenchmarkSource(
            id = "aa_intel",
            name = "AA Intelligence Index v5.0.2",
            shortName = "AA Index",
            evaluator = "Artificial Analysis",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Indice composito di 9 test (Knowledge Work, Coding, Science, General). Indipendente da Vals, LMArena, LiveBench e SWE Pro.",
            unit = "pts",
            minScale = 25.0,
            maxScale = 70.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://artificialanalysis.ai/evaluations/artificial-analysis-intelligence-index",
            lastUpdated = "Dic 2026",
            isComposite = true,
            overlapsWithIds = setOf("aa_coding", "terminal_bench"),
            overlapNoteIt = "AA Intelligence Index v5 include già FrontierCode 2.0 e Terminal-Bench 4.0."
        ),
        BenchmarkSource(
            id = "vals_index",
            name = "Vals Index v2.3",
            shortName = "Vals Index",
            evaluator = "Vals AI",
            category = BenchmarkCategory.ENTERPRISE,
            descriptionIt = "Performance agentica reale su finanza, coding, legale e fiscale pesata per quota PIL USA. Zero sovrapposizione con Vals Science.",
            unit = "%",
            minScale = 40.0,
            maxScale = 80.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.vals.ai/benchmarks/vals_index",
            lastUpdated = "Dic 2026",
            isComposite = true
        ),
        BenchmarkSource(
            id = "lmarena",
            name = "LMArena Text Elo",
            shortName = "LMArena",
            evaluator = "Arena Intelligence",
            category = BenchmarkCategory.PREFERENCE,
            descriptionIt = "Classifica Elo da sfide cieche 1v1 votate da utenti reali su prompt quotidiani e tecnici.",
            unit = "Elo",
            minScale = 1280.0,
            maxScale = 1450.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://arena.ai/leaderboard",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "livebench",
            name = "LiveBench 2.0",
            shortName = "LiveBench",
            evaluator = "LiveBench",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Benchmark contamination-free su lavori long-horizon reali (report, deck, bug-fix e app eseguibili).",
            unit = "pts",
            minScale = 50.0,
            maxScale = 95.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "swe_pro",
            name = "SWE-bench Pro",
            shortName = "SWE Pro",
            evaluator = "Scale / SWE-bench",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Risoluzione autonoma di issue reali multi-file su repository software complessi (anti-saturazione).",
            unit = "%",
            minScale = 45.0,
            maxScale = 100.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.swebench.com/",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "vals_science",
            name = "Vals Science Index",
            shortName = "Vals Science",
            evaluator = "Vals AI",
            category = BenchmarkCategory.REASONING,
            descriptionIt = "Suite scientifica separata da Vals Index (analisi dataset e ragionamento scientifico sperimentale).",
            unit = "%",
            minScale = 30.0,
            maxScale = 80.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.vals.ai/benchmarks/science_index",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "terminal_bench",
            name = "Terminal-Bench 4.1",
            shortName = "TermBench",
            evaluator = "Terminal-Bench",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Esecuzione autonoma di task di sistema, shell e ingegneria su terminale reale.",
            unit = "%",
            minScale = 30.0,
            maxScale = 75.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.tbench.ai/",
            lastUpdated = "Dic 2026",
            overlapsWithIds = setOf("aa_intel", "aa_coding"),
            overlapNoteIt = "Parzialmente incluso (versione 4.0) in AA Intelligence Index v5 e AA Coding Agent Index."
        ),
        BenchmarkSource(
            id = "aa_coding",
            name = "AA Coding Agent Index",
            shortName = "AA Coding",
            evaluator = "Artificial Analysis",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Sotto-indice specialistico AA per agenti di programmazione. Consigliato nel profilo Coding al posto di AA Index.",
            unit = "pts",
            minScale = 25.0,
            maxScale = 68.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://artificialanalysis.ai/agents/coding-agents",
            lastUpdated = "Dic 2026",
            overlapsWithIds = setOf("aa_intel", "terminal_bench"),
            overlapNoteIt = "Sotto-indice di AA Intelligence Index v5: attivarli insieme duplica i test di coding AA."
        )
    )

    val models: List<AiModel> = listOf(
        AiModel(
            id = "gpt-6-3-astra",
            name = "GPT-6.3 Astra",
            creator = "OpenAI",
            family = "GPT-6",
            releaseDate = "Dic 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_050_000,
            maxOutputTokens = 128_000,
            inputPricePer1M = 8.00,
            outputPricePer1M = 40.00,
            outputTokensPerSec = 142.0,
            ttftSeconds = 0.92,
            scores = mapOf(
                "aa_intel" to 64.0,
                "vals_index" to 71.74,
                "lmarena" to 1415.0,
                "livebench" to 85.0,
                "swe_pro" to 96.2,
                "vals_science" to 68.4,
                "terminal_bench" to 67.3,
                "aa_coding" to 58.2
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 8.00, 40.00, 142.0, 0.92, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("Azure AI Foundry", 8.00, 40.00, 136.0, 1.02, badge = "Enterprise"),
                ProviderEndpoint("AWS Bedrock", 8.00, 40.00, 134.0, 1.08),
                ProviderEndpoint("OpenRouter", 8.00, 40.00, 138.0, 1.05)
            ),
            bestForTag = "#1 Vals Index & Coding Agentico",
            taglineIt = "Leader su Vals Index (71.7%), SWE-bench Pro (96.2%) e Terminal-Bench 4.1 (67.3%) con consumo token molto parco per task.",
            strengthsIt = listOf(
                "#1 su Vals Index v2.3 (71.74%), SWE-bench Pro (96.2%) e Terminal-Bench 4.1 (67.3%)",
                "Stesso listino per token di Fable 5.2 ($8/$40), ma costa ~4x meno per task grazie a meno token di ragionamento",
                "Contesto 1.05M (attenzione: ritariffa a $16/$60 oltre 272K input)"
            ),
            caveatsIt = listOf(
                "Listino premium ($8/$40 per 1M token); oltre 272K token di input il prezzo raddoppia",
                "0.8 punti dietro Claude Fable 5.2 su AA Intelligence Index v5 (64.0 vs 64.8)"
            ),
            openRouterId = "openai/gpt-6.3-astra",
            aaSlug = "gpt-6-3-astra",
            accentHex = 0xFF10B981
        ),
        AiModel(
            id = "claude-fable-5-2",
            name = "Claude Fable 5.2",
            creator = "Anthropic",
            family = "Claude 5",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 128_000,
            inputPricePer1M = 8.00,
            outputPricePer1M = 40.00,
            outputTokensPerSec = 94.0,
            ttftSeconds = 1.35,
            scores = mapOf(
                "aa_intel" to 64.8,
                "vals_index" to 70.35,
                "lmarena" to 1422.0,
                "livebench" to 84.9,
                "swe_pro" to 92.4,
                "vals_science" to 67.2,
                "terminal_bench" to 65.8,
                "aa_coding" to 57.5
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 8.00, 40.00, 94.0, 1.35, isOfficial = true, badge = "1M Flat Price"),
                ProviderEndpoint("Anthropic Fast Mode", 16.00, 80.00, 225.0, 0.72, isOfficial = true, badge = "2.4x Speed"),
                ProviderEndpoint("AWS Bedrock", 8.00, 40.00, 88.0, 1.48, badge = "Enterprise"),
                ProviderEndpoint("Google Vertex AI", 8.00, 40.00, 91.0, 1.40, badge = "EU Region"),
                ProviderEndpoint("OpenRouter", 8.00, 40.00, 92.0, 1.50)
            ),
            bestForTag = "#1 AA Index & LMArena",
            taglineIt = "Campione su AA Intelligence Index v5 (64.8) e LMArena (1422 Elo) con tariffa piatta $8/$40 su tutto il milione di token.",
            strengthsIt = listOf(
                "#1 su Artificial Analysis Intelligence Index v5 (64.8) e LMArena (1422 Elo)",
                "Nessun rincaro long-context: resta $8/$40 sull'intera finestra da 1M token",
                "Cache read a $0.20/1M e disponibilità nativa su Anthropic, Bedrock e Vertex"
            ),
            caveatsIt = listOf(
                "Molto verboso nei task xhigh: costo reale per task (~$26.54 AA) circa 4x superiore ad Astra",
                "Velocità standard più bassa (94 tok/s); Fast Mode costa il doppio ($16/$80)"
            ),
            openRouterId = "anthropic/claude-fable-5.2",
            aaSlug = "claude-fable-5-2",
            accentHex = 0xFFD97706
        ),
        AiModel(
            id = "gemini-4-neon",
            name = "Gemini 4 Neon",
            creator = "Google",
            family = "Gemini 4",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_048_576,
            maxOutputTokens = 65_536,
            inputPricePer1M = 3.00,
            outputPricePer1M = 15.00,
            outputTokensPerSec = 165.0,
            ttftSeconds = 0.85,
            scores = mapOf(
                "aa_intel" to 61.5,
                "vals_index" to 69.76,
                "lmarena" to 1408.0,
                "livebench" to 87.4,
                "swe_pro" to 92.4,
                "vals_science" to 65.8,
                "terminal_bench" to 63.4,
                "aa_coding" to 59.0
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 3.00, 15.00, 165.0, 0.85, isOfficial = true, badge = "-62% vs $8/$40"),
                ProviderEndpoint("Google Vertex AI", 3.00, 15.00, 160.0, 0.90, isOfficial = true, badge = "Enterprise"),
                ProviderEndpoint("OpenRouter", 3.00, 15.00, 158.0, 1.02)
            ),
            bestForTag = "#1 LiveBench 2.0 & Best Value Top-3",
            taglineIt = "Domina LiveBench 2.0 (87.4) e AA Coding Agent (59.0) a $3/$15: 62.5% più economico per token di Astra e Fable.",
            strengthsIt = listOf(
                "#1 su LiveBench 2.0 (87.4) e AA Coding Agent Index (59.0)",
                "Listino $3/$15 per 1M token (62.5% sotto GPT-6.3 Astra e Claude Fable 5.2)",
                "Multimodalità completa (testo, immagini, audio e video) con 1M contesto e 165 tok/s"
            ),
            caveatsIt = listOf(
                "Usa molti thinking token su task difficili (costo effettivo per task vicino ad Astra)",
                "Max output 65K contro 128K di Astra e Fable"
            ),
            openRouterId = "google/gemini-4-neon",
            aaSlug = "gemini-4-neon",
            accentHex = 0xFF2563EB
        ),
        AiModel(
            id = "gemini-4-carbon",
            name = "Gemini 4 Carbon",
            creator = "Google",
            family = "Gemini 4",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 65_536,
            inputPricePer1M = 4.00,
            outputPricePer1M = 20.00,
            outputTokensPerSec = 349.0,
            ttftSeconds = 0.48,
            scores = mapOf(
                "aa_intel" to 60.1,
                "vals_index" to 67.2,
                "lmarena" to 1396.0,
                "livebench" to 83.2,
                "swe_pro" to 91.8,
                "aa_coding" to 55.4
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 4.00, 20.00, 349.0, 0.48, isOfficial = true, badge = "349 tok/s"),
                ProviderEndpoint("Google Vertex AI", 4.00, 20.00, 340.0, 0.52, isOfficial = true),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 328.0, 0.65)
            ),
            bestForTag = "Frontier Ultra-Veloce (349 tok/s)",
            taglineIt = "Oltre 60 su AA Intelligence Index e 91.8% su SWE-bench Pro a 349 tok/s reali.",
            strengthsIt = listOf(
                "349 tok/s e 0.48s TTFT: il modello frontier più rapido sul mercato",
                "60.1 su AA Intelligence Index v5 e 91.8% su SWE-bench Pro",
                "Ideale per IDE interattivi e agenti realtime senza sacrificare intelligenza"
            ),
            caveatsIt = listOf(
                "Costa $4/$20 (più di Gemini 4 Neon) per la corsia ad alta velocità",
                "Non valutato pubblicamente su Vals Science e Terminal-Bench 4.1 (N/D)"
            ),
            openRouterId = "google/gemini-4-carbon",
            aaSlug = "gemini-4-carbon",
            accentHex = 0xFF0EA5E9
        ),
        AiModel(
            id = "claude-opus-5-5",
            name = "Claude Opus 5.5",
            creator = "Anthropic",
            family = "Claude 5",
            releaseDate = "Set 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 300_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 4.00,
            outputPricePer1M = 20.00,
            outputTokensPerSec = 86.0,
            ttftSeconds = 1.38,
            scores = mapOf(
                "aa_intel" to 58.0,
                "vals_index" to 68.6,
                "lmarena" to 1404.0,
                "livebench" to 80.4,
                "swe_pro" to 88.2,
                "vals_science" to 62.0,
                "terminal_bench" to 65.8,
                "aa_coding" to 53.5
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 4.00, 20.00, 86.0, 1.38, isOfficial = true, badge = "Metà di Fable"),
                ProviderEndpoint("AWS Bedrock", 4.00, 20.00, 82.0, 1.48, badge = "Multi-Cloud"),
                ProviderEndpoint("Google Vertex AI", 4.00, 20.00, 84.0, 1.42),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 83.0, 1.52)
            ),
            bestForTag = "Qualità Claude a Metà Prezzo",
            taglineIt = "Pari a Fable 5.2 su Terminal-Bench 4.1 (65.8%) e 68.6% su Vals Index a metà tariffa ($4/$20).",
            strengthsIt = listOf(
                "Pareggia Claude Fable 5.2 su Terminal-Bench 4.1 (65.8%) a $4/$20",
                "Ottimo punteggio Vals Index v2.3 (68.6%) e LMArena (1404 Elo)",
                "Disponibile su tutti i principali cloud enterprise (AWS, GCP, Azure)"
            ),
            caveatsIt = listOf(
                "Velocità di output inferiore alla media frontier (86 tok/s)",
                "Contesto 300K inferiore al milione di token di Fable 5.2 e Gemini 4"
            ),
            openRouterId = "anthropic/claude-opus-5.5",
            aaSlug = "claude-opus-5-5",
            accentHex = 0xFFB45309
        ),
        AiModel(
            id = "gpt-6-2-sol",
            name = "GPT-6.2 Sol",
            creator = "OpenAI",
            family = "GPT-6",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 400_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 2.00,
            outputPricePer1M = 10.00,
            outputTokensPerSec = 158.0,
            ttftSeconds = 0.78,
            scores = mapOf(
                "aa_intel" to 57.0,
                "vals_index" to 65.8,
                "lmarena" to 1392.0,
                "livebench" to 81.2,
                "swe_pro" to 87.6,
                "terminal_bench" to 61.2,
                "aa_coding" to 52.8
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 2.00, 10.00, 158.0, 0.78, isOfficial = true, badge = "Best Value OpenAI"),
                ProviderEndpoint("Azure AI Foundry", 2.00, 10.00, 152.0, 0.86),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 154.0, 0.92)
            ),
            bestForTag = "Miglior Rapporto Costo/Task Frontier",
            taglineIt = "57 su AA Index a un quarto del listino di Astra ($2/$10) e ~$1.01 per task benchmark.",
            strengthsIt = listOf(
                "Costo per task (~$1.01) circa 6x più basso di GPT-6.3 Astra con 57.0 AA Index",
                "158 tok/s e bassa latenza (0.78s TTFT) per sviluppo quotidiano",
                "Molto affidabile su codice web, tool-use e output strutturati"
            ),
            caveatsIt = listOf(
                "Distacco di ~7 punti AA rispetto al vertice assoluto (Fable 5.2 / Astra 6.3)"
            ),
            openRouterId = "openai/gpt-6.2-sol",
            aaSlug = "gpt-6-2-sol",
            accentHex = 0xFF059669
        ),
        AiModel(
            id = "grok-4-7",
            name = "Grok 4.7",
            creator = "xAI",
            family = "Grok 4",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 256_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 2.00,
            outputPricePer1M = 10.00,
            outputTokensPerSec = 138.0,
            ttftSeconds = 0.95,
            scores = mapOf(
                "aa_intel" to 55.8,
                "vals_index" to 63.8,
                "lmarena" to 1390.0,
                "livebench" to 78.4,
                "vals_science" to 63.5
            ),
            providers = listOf(
                ProviderEndpoint("xAI API", 2.00, 10.00, 138.0, 0.95, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 134.0, 1.08)
            ),
            bestForTag = "Ragionamento Scientifico & Analisi",
            taglineIt = "Solido su scienza (Vals Science 63.5%) e preferenze Arena, con listino $2/$10.",
            strengthsIt = listOf(
                "Ottimo su ragionamento scientifico e quantitativo",
                "Prezzo allineato a GPT-6.2 Sol ($2/$10) con buone prestazioni Arena"
            ),
            caveatsIt = listOf(
                "Tende a generare catene di pensiero molto lunghe (>64K token sui task complessi)",
                "Non valutato su SWE-bench Pro / Terminal-Bench 4.1 (N/D)"
            ),
            openRouterId = "x-ai/grok-4.7",
            aaSlug = "grok-4-7",
            accentHex = 0xFF64748B
        ),
        AiModel(
            id = "deepseek-v4-pro",
            name = "DeepSeek V4 Pro",
            creator = "DeepSeek",
            family = "DeepSeek V4",
            releaseDate = "Ott 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = false,
            contextWindowTokens = 256_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 0.80,
            outputPricePer1M = 2.40,
            outputTokensPerSec = 112.0,
            ttftSeconds = 1.05,
            scores = mapOf(
                "aa_intel" to 54.5,
                "vals_index" to 62.4,
                "lmarena" to 1382.0,
                "livebench" to 77.2,
                "swe_pro" to 85.4,
                "vals_science" to 60.2
            ),
            providers = listOf(
                ProviderEndpoint("DeepSeek Direct", 0.55, 1.90, 95.0, 1.25, isOfficial = true, badge = "Più economico"),
                ProviderEndpoint("Fireworks AI", 0.80, 2.40, 148.0, 0.78, badge = "US / Veloce"),
                ProviderEndpoint("Together AI", 0.85, 2.50, 132.0, 0.85, badge = "US Hosted"),
                ProviderEndpoint("OpenRouter", 0.80, 2.40, 118.0, 0.98)
            ),
            bestForTag = "Best Value Open-Weights",
            taglineIt = "Qualità da alta classifica a $0.80/$2.40 con pesi aperti e hosting US/EU su Fireworks e Together.",
            strengthsIt = listOf(
                "Sulla frontiera di Pareto: prestazioni solide a 1/10 del costo dei flagship",
                "Open weights con ampia scelta di provider occidentali ad alta velocità",
                "Forte su coding e ragionamento matematico"
            ),
            caveatsIt = listOf(
                "Solo testo (nessuna visione/audio nativa)",
                "Latenza variabile sull'endpoint diretto nelle ore di picco"
            ),
            openRouterId = "deepseek/deepseek-v4-pro",
            aaSlug = "deepseek-v4-pro",
            accentHex = 0xFF4F46E5
        ),
        AiModel(
            id = "claude-sonnet-5-5",
            name = "Claude Sonnet 5.5",
            creator = "Anthropic",
            family = "Claude 5",
            releaseDate = "Ott 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 300_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 3.00,
            outputPricePer1M = 15.00,
            outputTokensPerSec = 126.0,
            ttftSeconds = 0.88,
            scores = mapOf(
                "aa_intel" to 54.0,
                "vals_index" to 64.2,
                "lmarena" to 1391.0,
                "livebench" to 76.8,
                "swe_pro" to 86.2,
                "aa_coding" to 51.2
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 3.00, 15.00, 126.0, 0.88, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 3.00, 15.00, 120.0, 0.95),
                ProviderEndpoint("Google Vertex AI", 3.00, 15.00, 124.0, 0.92),
                ProviderEndpoint("OpenRouter", 3.00, 15.00, 122.0, 1.02)
            ),
            bestForTag = "Coding Quotidiano Claude",
            taglineIt = "Stile Claude rapido e affidabile per IDE e workflow continui, disponibile ovunque in cloud.",
            strengthsIt = listOf(
                "Buon bilanciamento tra velocità (126 tok/s), qualità coding e latenza",
                "Ampia disponibilità enterprise (Anthropic, Bedrock, Vertex)"
            ),
            caveatsIt = listOf(
                "Allo stesso listino $3/$15 oggi Gemini 4 Neon offre punteggi nettamente più alti"
            ),
            openRouterId = "anthropic/claude-sonnet-5.5",
            aaSlug = "claude-sonnet-5-5",
            accentHex = 0xFFEA580C
        ),
        AiModel(
            id = "kimi-k3-1-pro",
            name = "Kimi K3.1 Pro",
            creator = "Moonshot AI",
            family = "Kimi K3",
            releaseDate = "Nov 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = false,
            contextWindowTokens = 256_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 0.60,
            outputPricePer1M = 2.20,
            outputTokensPerSec = 152.0,
            ttftSeconds = 0.74,
            scores = mapOf(
                "aa_intel" to 53.0,
                "lmarena" to 1378.0,
                "livebench" to 75.6,
                "swe_pro" to 84.8,
                "terminal_bench" to 59.7,
                "aa_coding" to 49.0
            ),
            providers = listOf(
                ProviderEndpoint("Moonshot API", 0.60, 2.20, 145.0, 0.78, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("Groq", 0.75, 2.50, 295.0, 0.36, badge = "295 tok/s"),
                ProviderEndpoint("Fireworks AI", 0.65, 2.30, 175.0, 0.62, badge = "US Hosted"),
                ProviderEndpoint("OpenRouter", 0.60, 2.20, 152.0, 0.74)
            ),
            bestForTag = "Top Open-Weights per Agenti & CLI",
            taglineIt = "Il leader open-weights su AA Coding Agent (49.0) e Terminal-Bench 4.1 (59.7%) a $0.60/$2.20.",
            strengthsIt = listOf(
                "Miglior modello open-weights su AA Coding Agent (49.0) e Terminal-Bench 4.1 (59.7%)",
                "Self-hostabile o accelerato su Groq fino a 295 tok/s",
                "Prezzo API ultra-competitivo ($0.60/$2.20)"
            ),
            caveatsIt = listOf(
                "Solo testo; punteggio Vals Index non ancora pubblicato (N/D)"
            ),
            openRouterId = "moonshotai/kimi-k3.1-pro",
            aaSlug = "kimi-k3-1-pro",
            accentHex = 0xFF8B5CF6
        ),
        AiModel(
            id = "muse-wonder-full",
            name = "Muse Wonder Full",
            creator = "Meta",
            family = "Muse",
            releaseDate = "Ott 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 256_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 1.60,
            outputPricePer1M = 6.40,
            outputTokensPerSec = 158.0,
            ttftSeconds = 0.78,
            scores = mapOf(
                "aa_intel" to 51.5,
                "vals_index" to 63.27,
                "lmarena" to 1379.0,
                "livebench" to 73.5
            ),
            providers = listOf(
                ProviderEndpoint("Meta AI API", 1.60, 6.40, 158.0, 0.78, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 1.65, 6.60, 150.0, 0.88),
                ProviderEndpoint("OpenRouter", 1.60, 6.40, 152.0, 0.92)
            ),
            bestForTag = "Enterprise Medio & Multimodale",
            taglineIt = "Sorprende su Vals Index (63.27%) nella fascia media con buona velocità (158 tok/s).",
            strengthsIt = listOf(
                "Punteggio Vals Index v2.3 solido (63.27%) a $1.60/$6.40",
                "Generazione scorrevole (158 tok/s) e buona comprensione visiva"
            ),
            caveatsIt = listOf(
                "API-only (non open-weights); non testato su SWE-bench Pro / Terminal-Bench (N/D)"
            ),
            openRouterId = "meta/muse-wonder-full",
            aaSlug = "muse-wonder-full",
            accentHex = 0xFF1D4ED8
        ),
        AiModel(
            id = "gemini-4-argon",
            name = "Gemini 4 Argon",
            creator = "Google",
            family = "Gemini 4",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 1.25,
            outputPricePer1M = 5.00,
            outputTokensPerSec = 262.0,
            ttftSeconds = 0.55,
            scores = mapOf(
                "aa_intel" to 50.0,
                "vals_index" to 60.4,
                "lmarena" to 1375.0,
                "livebench" to 74.2,
                "swe_pro" to 89.5
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 1.25, 5.00, 262.0, 0.55, isOfficial = true, badge = "262 tok/s"),
                ProviderEndpoint("Google Vertex AI", 1.25, 5.00, 255.0, 0.60, isOfficial = true),
                ProviderEndpoint("OpenRouter", 1.25, 5.00, 248.0, 0.72)
            ),
            bestForTag = "1M Contesto & Coding Veloce",
            taglineIt = "Spicca su SWE-bench Pro (89.5%) con 262 tok/s, 1M di contesto e $1.25/$5.00.",
            strengthsIt = listOf(
                "Eccellente su SWE-bench Pro (89.5%) per la sua fascia di prezzo",
                "262 tok/s e 0.55s TTFT con finestra da 1 milione di token"
            ),
            caveatsIt = listOf(
                "50.0 su AA Index: meno indicato di Neon su ricerca scientifica complessa"
            ),
            openRouterId = "google/gemini-4-argon",
            aaSlug = "gemini-4-argon",
            accentHex = 0xFF0284C7
        ),
        AiModel(
            id = "minimax-m4",
            name = "MiniMax M4",
            creator = "MiniMax",
            family = "MiniMax M4",
            releaseDate = "Dic 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 200_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 0.80,
            outputPricePer1M = 3.10,
            outputTokensPerSec = 145.0,
            ttftSeconds = 0.82,
            scores = mapOf(
                "aa_intel" to 49.2,
                "vals_index" to 61.90,
                "lmarena" to 1368.0,
                "livebench" to 72.1,
                "aa_coding" to 51.0
            ),
            providers = listOf(
                ProviderEndpoint("MiniMax API", 0.80, 3.10, 145.0, 0.82, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("DeepInfra", 0.75, 2.90, 152.0, 0.80, badge = "Conveniente"),
                ProviderEndpoint("OpenRouter", 0.80, 3.10, 140.0, 0.94)
            ),
            bestForTag = "Vals Enterprise Low-Cost",
            taglineIt = "61.9% verificato su Vals Index e 51.0 su AA Engineering a soli $0.80/$3.10.",
            strengthsIt = listOf(
                "Risultato Vals Index v2.3 notevole (61.90%) per un modello sotto $1 input",
                "Analisi di un repo da 200K token in ~21 centesimi",
                "Pesi aperti con hosting anche su DeepInfra e OpenRouter"
            ),
            caveatsIt = listOf(
                "Non ancora valutato pubblicamente su SWE-bench Pro / Vals Science (N/D)"
            ),
            openRouterId = "minimax/minimax-m4",
            aaSlug = "minimax-m4",
            accentHex = 0xFFEC4899
        ),
        AiModel(
            id = "deepseek-v4-1-flash",
            name = "DeepSeek V4.1 Flash",
            creator = "DeepSeek",
            family = "DeepSeek V4",
            releaseDate = "Dic 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = false,
            contextWindowTokens = 160_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 0.44,
            outputPricePer1M = 1.32,
            outputTokensPerSec = 195.0,
            ttftSeconds = 0.62,
            scores = mapOf(
                "aa_intel" to 48.5,
                "lmarena" to 1366.0,
                "livebench" to 71.8,
                "swe_pro" to 82.4
            ),
            providers = listOf(
                ProviderEndpoint("DeepSeek Direct", 0.44, 1.32, 165.0, 0.72, isOfficial = true, badge = "Budget King"),
                ProviderEndpoint("Fireworks AI", 0.50, 1.50, 240.0, 0.52, badge = "240 tok/s"),
                ProviderEndpoint("Together AI", 0.48, 1.45, 210.0, 0.58),
                ProviderEndpoint("OpenRouter", 0.44, 1.32, 195.0, 0.66)
            ),
            bestForTag = "Campione Coding Economico",
            taglineIt = "Aggiornamento Dic 2026: 82.4% su SWE-bench Pro e 195 tok/s a $0.44/$1.32.",
            strengthsIt = listOf(
                "Sulla frontiera di Pareto: ottimo coding a meno di $0.70 blended per 1M",
                "Fino a 240 tok/s su Fireworks AI con pesi aperti"
            ),
            caveatsIt = listOf(
                "Solo testo; Vals Index non pubblicato (N/D)"
            ),
            openRouterId = "deepseek/deepseek-v4.1-flash",
            aaSlug = "deepseek-v4-1-flash",
            accentHex = 0xFF6366F1
        ),
        AiModel(
            id = "glm-5-4",
            name = "GLM-5.4",
            creator = "Z.AI",
            family = "GLM-5",
            releaseDate = "Dic 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 200_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 1.10,
            outputPricePer1M = 3.50,
            outputTokensPerSec = 135.0,
            ttftSeconds = 0.85,
            scores = mapOf(
                "aa_intel" to 42.0,
                "lmarena" to 1356.0,
                "livebench" to 68.2,
                "swe_pro" to 78.6
            ),
            providers = listOf(
                ProviderEndpoint("Z.AI API", 1.10, 3.50, 135.0, 0.85, isOfficial = true),
                ProviderEndpoint("DeepInfra", 1.00, 3.20, 148.0, 0.80),
                ProviderEndpoint("OpenRouter", 1.10, 3.50, 130.0, 0.96)
            ),
            bestForTag = "Open Weights Multimodale",
            taglineIt = "Modello open-weights multimodale con punteggio AA Index 42.0 verificato.",
            strengthsIt = listOf(
                "Visione nativa + coding in un modello a pesi aperti",
                "Buona affidabilità su bug-fix rapidi e browser automation"
            ),
            caveatsIt = listOf(
                "AA Index (42.0) inferiore ai rivali nella fascia sopra $1/1M"
            ),
            openRouterId = "z-ai/glm-5.4",
            aaSlug = "glm-5-4",
            accentHex = 0xFF14B8A6
        ),
        AiModel(
            id = "gpt-6-luna",
            name = "GPT-6 Luna",
            creator = "OpenAI",
            family = "GPT-6",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 256_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 0.10,
            outputPricePer1M = 0.50,
            outputTokensPerSec = 290.0,
            ttftSeconds = 0.36,
            scores = mapOf(
                "aa_intel" to 44.0,
                "lmarena" to 1348.0,
                "livebench" to 66.5,
                "swe_pro" to 68.4
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 0.10, 0.50, 290.0, 0.36, isOfficial = true, badge = "Ultra-Low Cost"),
                ProviderEndpoint("Azure AI Foundry", 0.10, 0.50, 280.0, 0.42),
                ProviderEndpoint("OpenRouter", 0.10, 0.50, 285.0, 0.46)
            ),
            bestForTag = "Micro-Costo & Alto Volume",
            taglineIt = "Solo $0.10/$0.50 per milione di token con 290 tok/s: ideale per app ad alto volume.",
            strengthsIt = listOf(
                "Sulla frontiera di Pareto: $0.20 blended per 1M token",
                "290 tok/s e 0.36s TTFT con supporto multimodale e contesto 256K"
            ),
            caveatsIt = listOf(
                "Non adatto a ragionamento scientifico avanzato; Vals Index non pubblicato (N/D)"
            ),
            openRouterId = "openai/gpt-6-luna",
            aaSlug = "gpt-6-luna",
            accentHex = 0xFF22C55E
        ),
        AiModel(
            id = "claude-haiku-5-5",
            name = "Claude Haiku 5.5",
            creator = "Anthropic",
            family = "Claude 5",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = false,
            multimodal = true,
            contextWindowTokens = 200_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 0.10,
            outputPricePer1M = 0.50,
            outputTokensPerSec = 268.0,
            ttftSeconds = 0.34,
            scores = mapOf(
                "aa_intel" to 43.2,
                "lmarena" to 1352.0,
                "livebench" to 65.4,
                "swe_pro" to 66.8
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 0.10, 0.50, 268.0, 0.34, isOfficial = true, badge = "0.34s TTFT"),
                ProviderEndpoint("AWS Bedrock", 0.10, 0.50, 260.0, 0.39),
                ProviderEndpoint("Google Vertex AI", 0.10, 0.50, 262.0, 0.38),
                ProviderEndpoint("OpenRouter", 0.10, 0.50, 260.0, 0.44)
            ),
            bestForTag = "Latenza Minima & Scrittura Agile",
            taglineIt = "Stile Claude al prezzo mini di $0.10/$0.50 con primo token in 340 ms.",
            strengthsIt = listOf(
                "TTFT fulmineo (0.34s) e 268 tok/s per chat reattive e routing agenti",
                "Preferito a GPT-6 Luna in LMArena per naturalezza espressiva"
            ),
            caveatsIt = listOf(
                "Senza extended reasoning; Vals Index non pubblicato (N/D)"
            ),
            openRouterId = "anthropic/claude-haiku-5.5",
            aaSlug = "claude-haiku-5-5",
            accentHex = 0xFFF59E0B
        ),
        AiModel(
            id = "muse-ember-1-1",
            name = "Muse Ember 1.1",
            creator = "Meta",
            family = "Muse",
            releaseDate = "Nov 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 128_000,
            maxOutputTokens = 16_000,
            inputPricePer1M = 0.08,
            outputPricePer1M = 0.28,
            outputTokensPerSec = 385.0,
            ttftSeconds = 0.26,
            scores = mapOf(
                "aa_intel" to 41.8,
                "lmarena" to 1344.0,
                "livebench" to 63.8
            ),
            providers = listOf(
                ProviderEndpoint("Cerebras", 0.12, 0.36, 920.0, 0.18, badge = "920 tok/s!"),
                ProviderEndpoint("Groq", 0.10, 0.32, 540.0, 0.22, badge = "540 tok/s"),
                ProviderEndpoint("Together AI", 0.08, 0.28, 385.0, 0.26, badge = "Più economico"),
                ProviderEndpoint("OpenRouter", 0.08, 0.28, 370.0, 0.30)
            ),
            bestForTag = "Re Velocità & Costo 1/100",
            taglineIt = "Prestazioni solide a un centesimo dei flagship, fino a 920 tok/s su Cerebras.",
            strengthsIt = listOf(
                "Campione di velocità (385 tok/s medi, fino a 920 tok/s su Cerebras)",
                "Il modello più economico del dataset ($0.08/$0.28 per 1M token)",
                "Open weights e sulla frontiera di Pareto"
            ),
            caveatsIt = listOf(
                "Contesto 128K; copertura parziale sui benchmark enterprise (Vals/SWE N/D)"
            ),
            openRouterId = "meta-llama/muse-ember-1.1",
            aaSlug = "muse-ember-1-1",
            accentHex = 0xFF06B6D4
        )
    )

    val popularMatchups: List<Pair<String, String>> = listOf(
        "gpt-6-3-astra" to "claude-fable-5-2",
        "gpt-6-3-astra" to "gemini-4-neon",
        "claude-fable-5-2" to "gemini-4-neon",
        "gemini-4-carbon" to "gpt-6-2-sol",
        "deepseek-v4-pro" to "kimi-k3-1-pro",
        "gpt-6-luna" to "claude-haiku-5-5"
    )
}
