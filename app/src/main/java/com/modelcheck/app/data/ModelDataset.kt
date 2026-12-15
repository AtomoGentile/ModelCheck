package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkCategory
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ProviderEndpoint

/**
 * Curated December 15, 2026 dataset structured around official benchmark site sections:
 *  - Generale (Overall): AA Intelligence Index v5.0.2, Vals Index v2.3, LMArena Text Elo, LiveBench 2.0, SWE-bench Pro
 *  - Coding: SWE-bench Pro, Terminal-Bench 4.1, LiveBench Coding (+ optional AA Coding Agent)
 *  - Ragionamento: LiveBench Reasoning, HLE-Diamond, AA Intelligence Index
 *  - Scienza: Vals Science Index, Terminal-Bench Science
 *  - Enterprise: Vals Index v2.3 (Finanza, Legale, Fiscale, Coding), LiveBench 2.0
 *  - Chat & Scrittura: LMArena Text Elo, LiveBench Language
 *
 * Missing scores are omitted (displayed as "N/D", never fabricated).
 */
object ModelDataset {

    const val SNAPSHOT_DATE = "15 Dic 2026"

    val benchmarks: List<BenchmarkSource> = listOf(
        // --- GENERALE / COMPOSITE ---
        BenchmarkSource(
            id = "aa_intel",
            name = "AA Intelligence Index v5.0.2",
            shortName = "AA Index",
            evaluator = "Artificial Analysis",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Indice composito AA su 9 valutazioni (Knowledge Work, Coding, Scienza, General).",
            unit = "pts",
            minScale = 30.0,
            maxScale = 68.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://artificialanalysis.ai/evaluations/artificial-analysis-intelligence-index",
            lastUpdated = "Dic 2026",
            isComposite = true,
            overlapsWithIds = setOf("aa_coding", "terminal_bench", "hle_diamond", "terminal_bench_science"),
            overlapNoteIt = "AA Intelligence Index v5 include già sotto-test di coding, Terminal-Bench e HLE-Diamond."
        ),
        BenchmarkSource(
            id = "livebench",
            name = "LiveBench 2.0",
            shortName = "LiveBench 2.0",
            evaluator = "LiveBench",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Benchmark contamination-free su lavori long-horizon reali (report, deck, bug-fix e app).",
            unit = "pts",
            minScale = 55.0,
            maxScale = 92.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "Dic 2026",
            isComposite = true,
            overlapsWithIds = setOf("livebench_coding", "livebench_reasoning", "livebench_language"),
            overlapNoteIt = "LiveBench 2.0 aggrega le categorie LiveBench Coding, Reasoning e Language."
        ),

        // --- ENTERPRISE ---
        BenchmarkSource(
            id = "vals_index",
            name = "Vals Index v2.3",
            shortName = "Vals Index",
            evaluator = "Vals AI",
            category = BenchmarkCategory.ENTERPRISE,
            descriptionIt = "Lavoro agentico reale su finanza, coding, legale e fiscale pesato per quota PIL USA.",
            unit = "%",
            minScale = 45.0,
            maxScale = 76.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.vals.ai/benchmarks/vals_index",
            lastUpdated = "Dic 2026",
            isComposite = true
        ),

        // --- CODING ---
        BenchmarkSource(
            id = "swe_pro",
            name = "SWE-bench Pro",
            shortName = "SWE Pro",
            evaluator = "Scale / SWE-bench",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Risoluzione autonoma di issue reali multi-file su repository software complessi.",
            unit = "%",
            minScale = 55.0,
            maxScale = 100.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.swebench.com/",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "terminal_bench",
            name = "Terminal-Bench 4.1",
            shortName = "TermBench 4.1",
            evaluator = "Terminal-Bench",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Task autonomi di sistema, shell e ingegneria software su terminale reale.",
            unit = "%",
            minScale = 35.0,
            maxScale = 72.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.tbench.ai/",
            lastUpdated = "Dic 2026",
            overlapsWithIds = setOf("aa_intel", "aa_coding"),
            overlapNoteIt = "Parzialmente incluso (v4.0) in AA Intelligence Index e AA Coding Agent."
        ),
        BenchmarkSource(
            id = "livebench_coding",
            name = "LiveBench 2.0 Coding",
            shortName = "LB Coding",
            evaluator = "LiveBench",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Sezione ufficiale Coding di LiveBench 2.0 (generazione e debug codice anti-contaminazione).",
            unit = "%",
            minScale = 55.0,
            maxScale = 96.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "Dic 2026",
            overlapsWithIds = setOf("livebench"),
            overlapNoteIt = "Sotto-categoria di LiveBench 2.0."
        ),
        BenchmarkSource(
            id = "aa_coding",
            name = "AA Coding Agent Index",
            shortName = "AA Coding",
            evaluator = "Artificial Analysis",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Indice composito AA Coding Agents su 3 valutazioni agentiche (include Terminal-Bench).",
            unit = "pts",
            minScale = 30.0,
            maxScale = 64.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://artificialanalysis.ai/agents/coding-agents",
            lastUpdated = "Dic 2026",
            isComposite = true,
            overlapsWithIds = setOf("aa_intel", "terminal_bench"),
            overlapNoteIt = "Indice composito AA di coding: condivide test con AA Intelligence Index v5 e Terminal-Bench."
        ),

        // --- RAGIONAMENTO ---
        BenchmarkSource(
            id = "livebench_reasoning",
            name = "LiveBench 2.0 Reasoning",
            shortName = "LB Reasoning",
            evaluator = "LiveBench",
            category = BenchmarkCategory.REASONING,
            descriptionIt = "Sezione ufficiale Reasoning di LiveBench 2.0 su deduzione logica e matematica.",
            unit = "pts",
            minScale = 50.0,
            maxScale = 95.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "Dic 2026",
            overlapsWithIds = setOf("livebench"),
            overlapNoteIt = "Sotto-categoria di LiveBench 2.0."
        ),
        BenchmarkSource(
            id = "hle_diamond",
            name = "HLE-Diamond",
            shortName = "HLE-Diamond",
            evaluator = "CAIS / Scale",
            category = BenchmarkCategory.REASONING,
            descriptionIt = "Humanity's Last Exam (subset Diamond): quesiti di ragionamento a livello dottorato.",
            unit = "%",
            minScale = 15.0,
            maxScale = 58.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://agi.safe.ai/",
            lastUpdated = "Dic 2026",
            overlapsWithIds = setOf("aa_intel"),
            overlapNoteIt = "Incluso come uno dei 9 test dentro AA Intelligence Index v5."
        ),

        // --- SCIENZA ---
        BenchmarkSource(
            id = "vals_science",
            name = "Vals Science Index",
            shortName = "Vals Science",
            evaluator = "Vals AI",
            category = BenchmarkCategory.SCIENCE,
            descriptionIt = "Sezione ufficiale Science di Vals AI: analisi di dataset scientifici reali e ricerca.",
            unit = "%",
            minScale = 35.0,
            maxScale = 75.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.vals.ai/benchmarks/science_index",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "terminal_bench_science",
            name = "Terminal-Bench Science",
            shortName = "TB Science",
            evaluator = "Terminal-Bench",
            category = BenchmarkCategory.SCIENCE,
            descriptionIt = "Esperimenti scientifici computazionali in ambiente terminale (fisica, bio, chimica).",
            unit = "%",
            minScale = 35.0,
            maxScale = 85.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.tbench.ai/",
            lastUpdated = "Dic 2026",
            overlapsWithIds = setOf("aa_intel"),
            overlapNoteIt = "Incluso come uno dei 9 test dentro AA Intelligence Index v5."
        ),

        // --- CHAT & SCRITTURA ---
        BenchmarkSource(
            id = "lmarena",
            name = "LMArena Text Elo",
            shortName = "LMArena",
            evaluator = "Arena Intelligence",
            category = BenchmarkCategory.CHAT,
            descriptionIt = "Sezione Text Arena: classifica Elo da sfide cieche 1v1 votate da utenti reali.",
            unit = "Elo",
            minScale = 1310.0,
            maxScale = 1440.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://arena.ai/leaderboard/chat/text",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "livebench_language",
            name = "LiveBench Language",
            shortName = "LB Language",
            evaluator = "LiveBench",
            category = BenchmarkCategory.CHAT,
            descriptionIt = "Sezione Language di LiveBench: comprensione fine, istruzioni e redazione linguistica.",
            unit = "pts",
            minScale = 55.0,
            maxScale = 92.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "Dic 2026",
            overlapsWithIds = setOf("livebench"),
            overlapNoteIt = "Sotto-categoria di LiveBench."
        )
    )

    val models: List<AiModel> = listOf(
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
                "terminal_bench" to 65.8,
                "livebench_coding" to 89.2,
                "aa_coding" to 57.5,
                "livebench_reasoning" to 87.6,
                "hle_diamond" to 48.8,
                "vals_science" to 67.2,
                "terminal_bench_science" to 74.2,
                "livebench_language" to 86.4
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
                "Cache read a $0.20/1M e disponibilità su Anthropic, Bedrock e Vertex"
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
                "terminal_bench" to 67.3,
                "livebench_coding" to 91.5,
                "aa_coding" to 58.2,
                "livebench_reasoning" to 89.1,
                "hle_diamond" to 50.4,
                "vals_science" to 68.4,
                "terminal_bench_science" to 78.9,
                "livebench_language" to 85.2
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 8.00, 40.00, 142.0, 0.92, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("Azure AI Foundry", 8.00, 40.00, 136.0, 1.02, badge = "Enterprise"),
                ProviderEndpoint("AWS Bedrock", 8.00, 40.00, 134.0, 1.08),
                ProviderEndpoint("OpenRouter", 8.00, 40.00, 138.0, 1.05)
            ),
            bestForTag = "#1 Vals, Coding & Scienza",
            taglineIt = "Leader su Vals Index (71.7%), SWE-bench Pro (96.2%), Terminal-Bench 4.1 (67.3%) e Scienza.",
            strengthsIt = listOf(
                "#1 su Vals Index v2.3 (71.74%), SWE-bench Pro (96.2%), Terminal-Bench 4.1 (67.3%) e TB Science (78.9%)",
                "Stesso listino per token di Fable 5.2 ($8/$40), ma costa ~4x meno per task grazie a meno token di ragionamento",
                "Contesto 1.05M con audio/video nativo e modalità Persistent"
            ),
            caveatsIt = listOf(
                "Listino premium ($8/$40 per 1M token); oltre 272K token di input ritariffa a $16/$60",
                "0.8 punti dietro Claude Fable 5.2 su AA Intelligence Index v5 (64.0 vs 64.8)"
            ),
            openRouterId = "openai/gpt-6.3-astra",
            aaSlug = "gpt-6-3-astra",
            accentHex = 0xFF10B981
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
                "terminal_bench" to 63.4,
                "livebench_coding" to 89.7,
                "aa_coding" to 59.0,
                "livebench_reasoning" to 88.2,
                "hle_diamond" to 44.4,
                "vals_science" to 65.8,
                "terminal_bench_science" to 70.5,
                "livebench_language" to 84.8
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 3.00, 15.00, 165.0, 0.85, isOfficial = true, badge = "-62% vs $8/$40"),
                ProviderEndpoint("Google Vertex AI", 3.00, 15.00, 160.0, 0.90, isOfficial = true, badge = "Enterprise"),
                ProviderEndpoint("OpenRouter", 3.00, 15.00, 158.0, 1.02)
            ),
            bestForTag = "#1 LiveBench 2.0 & Top Value Frontier",
            taglineIt = "Domina LiveBench 2.0 (87.4) e AA Coding Agent (59.0) a $3/$15: 62.5% sotto Astra e Fable.",
            strengthsIt = listOf(
                "#1 su LiveBench 2.0 (87.4) e AA Coding Agent Index (59.0)",
                "Listino $3/$15 per 1M token (62.5% sotto GPT-6.3 Astra e Claude Fable 5.2)",
                "Multimodalità completa (testo, immagini, audio e video) con 1M contesto e 165 tok/s"
            ),
            caveatsIt = listOf(
                "Usa molti thinking token su task difficili",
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
                "livebench_coding" to 91.0,
                "aa_coding" to 55.4,
                "livebench_reasoning" to 83.4,
                "livebench_language" to 81.8
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 4.00, 20.00, 349.0, 0.48, isOfficial = true, badge = "349 tok/s"),
                ProviderEndpoint("Google Vertex AI", 4.00, 20.00, 340.0, 0.52, isOfficial = true),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 328.0, 0.65)
            ),
            bestForTag = "Frontier Ultra-Veloce (349 tok/s)",
            taglineIt = "60.1 AA Index, 91.8% SWE Pro e 91.0% LiveBench Coding a 349 tok/s reali.",
            strengthsIt = listOf(
                "349 tok/s e 0.48s TTFT: il modello frontier più scattante sul mercato",
                "91.0% su LiveBench Coding e 91.8% su SWE-bench Pro",
                "Ideale per IDE interattivi e agenti realtime"
            ),
            caveatsIt = listOf(
                "Costa $4/$20 (più di Gemini 4 Neon) per la corsia ad alta velocità",
                "Non valutato pubblicamente su Vals Science e Terminal-Bench (N/D)"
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
                "terminal_bench" to 65.8,
                "livebench_coding" to 83.5,
                "aa_coding" to 53.5,
                "livebench_reasoning" to 81.2,
                "hle_diamond" to 40.5,
                "vals_science" to 62.0,
                "livebench_language" to 84.5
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
                "Disponibile su tutti i principali cloud enterprise"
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
                "livebench_coding" to 85.4,
                "aa_coding" to 52.8,
                "livebench_reasoning" to 82.0,
                "hle_diamond" to 38.0,
                "livebench_language" to 80.5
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
                "livebench_reasoning" to 82.8,
                "hle_diamond" to 42.1,
                "vals_science" to 63.5,
                "livebench_language" to 78.2
            ),
            providers = listOf(
                ProviderEndpoint("xAI API", 2.00, 10.00, 138.0, 0.95, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 134.0, 1.08)
            ),
            bestForTag = "Ragionamento Scientifico & STEM",
            taglineIt = "Spicca su Scienza (Vals Science 63.5%) e Ragionamento (HLE 42.1%) a $2/$10.",
            strengthsIt = listOf(
                "Molto competitivo su ragionamento scientifico e matematico",
                "Prezzo allineato a GPT-6.2 Sol ($2/$10) con buone prestazioni Arena"
            ),
            caveatsIt = listOf(
                "Catene di pensiero lunghe (>64K token sui task complessi)",
                "Non valutato pubblicamente su SWE-bench Pro / Terminal-Bench (N/D)"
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
                "livebench_coding" to 81.8,
                "livebench_reasoning" to 80.5,
                "hle_diamond" to 36.8,
                "vals_science" to 60.2,
                "livebench_language" to 76.4
            ),
            providers = listOf(
                ProviderEndpoint("DeepSeek Direct", 0.55, 1.90, 95.0, 1.25, isOfficial = true, badge = "Più economico"),
                ProviderEndpoint("Fireworks AI", 0.80, 2.40, 148.0, 0.78, badge = "US / Veloce"),
                ProviderEndpoint("Together AI", 0.85, 2.50, 132.0, 0.85, badge = "US Hosted"),
                ProviderEndpoint("OpenRouter", 0.80, 2.40, 118.0, 0.98)
            ),
            bestForTag = "Best Value Open-Weights",
            taglineIt = "Qualità da alta classifica a $0.80/$2.40 con pesi aperti e hosting US/EU.",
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
                "livebench_coding" to 80.2,
                "aa_coding" to 51.2,
                "livebench_reasoning" to 76.0,
                "livebench_language" to 81.2
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 3.00, 15.00, 126.0, 0.88, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 3.00, 15.00, 120.0, 0.95),
                ProviderEndpoint("Google Vertex AI", 3.00, 15.00, 124.0, 0.92),
                ProviderEndpoint("OpenRouter", 3.00, 15.00, 122.0, 1.02)
            ),
            bestForTag = "Coding & Scrittura Quotidiana",
            taglineIt = "Stile Claude rapido e affidabile per IDE e workflow continui, disponibile su tutti i cloud.",
            strengthsIt = listOf(
                "Buon bilanciamento tra velocità (126 tok/s), qualità coding e scrittura",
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
                "livebench_coding" to 79.4,
                "aa_coding" to 49.0,
                "livebench_reasoning" to 76.2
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
                "Solo testo; Vals Index non ancora pubblicato (N/D)"
            ),
            openRouterId = "moonshotai/kimi-k3.1-pro",
            aaSlug = "kimi-k3-1-pro",
            accentHex = 0xFF8B5CF6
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
                "swe_pro" to 89.5,
                "livebench_coding" to 82.0,
                "livebench_reasoning" to 74.5,
                "livebench_language" to 75.8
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
                "livebench" to 73.5,
                "livebench_language" to 77.4
            ),
            providers = listOf(
                ProviderEndpoint("Meta AI API", 1.60, 6.40, 158.0, 0.78, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 1.65, 6.60, 150.0, 0.88),
                ProviderEndpoint("OpenRouter", 1.60, 6.40, 152.0, 0.92)
            ),
            bestForTag = "Enterprise Medio & Multimodale",
            taglineIt = "Solido su Vals Index (63.27%) nella fascia media con buona velocità (158 tok/s).",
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
                "Analisi di un repo da 200K token in ~21 centesimi"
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
                "swe_pro" to 82.4,
                "livebench_coding" to 76.5,
                "livebench_reasoning" to 73.0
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
                "swe_pro" to 68.4,
                "livebench_coding" to 68.0,
                "livebench_reasoning" to 66.2,
                "livebench_language" to 68.5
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
                "swe_pro" to 66.8,
                "livebench_coding" to 66.2,
                "livebench_language" to 70.4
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
                "Preferito a GPT-6 Luna in LMArena e LiveBench Language"
            ),
            caveatsIt = listOf(
                "Senza extended reasoning; Vals Index non pubblicato (N/D)"
            ),
            openRouterId = "anthropic/claude-haiku-5.5",
            aaSlug = "claude-haiku-5-5",
            accentHex = 0xFFF59E0B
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
                "swe_pro" to 78.6,
                "livebench_coding" to 74.0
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
                "livebench" to 63.8,
                "livebench_language" to 66.0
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
