package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkCategory
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ProviderEndpoint

/**
 * Curated December 2026 baseline dataset combining public results from
 * Artificial Analysis (v5.0.2), Vals AI (Vals Index v2.2), LMArena / Arena Intelligence,
 * SWE-bench Pro, LiveBench 2.0, and Frontier Science evaluations.
 *
 * Live sync via OpenRouter API and optional Artificial Analysis API overlays real-time
 * updates directly onto these baseline entries.
 */
object ModelDataset {

    const val SNAPSHOT_DATE = "14 Dic 2026"

    val benchmarks: List<BenchmarkSource> = listOf(
        BenchmarkSource(
            id = "aa_intel",
            name = "AA Intelligence Index v5",
            shortName = "AA Index",
            evaluator = "Artificial Analysis",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Indice composito v5.0.2 su 9 valutazioni indipendenti (Knowledge Work, Coding, Scienza, General).",
            unit = "pts",
            minScale = 20.0,
            maxScale = 70.0,
            defaultWeight = 1.25f,
            sourceUrl = "https://artificialanalysis.ai/evaluations/artificial-analysis-intelligence-index",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "vals_index",
            name = "Vals Index v2.2",
            shortName = "Vals Index",
            evaluator = "Vals AI",
            category = BenchmarkCategory.ENTERPRISE,
            descriptionIt = "Misura l'impatto economico reale su task agentici di finanza, coding, legale e fiscale pesati per PIL.",
            unit = "%",
            minScale = 35.0,
            maxScale = 80.0,
            defaultWeight = 1.20f,
            sourceUrl = "https://www.vals.ai/benchmarks/vals_index",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "lmarena",
            name = "LMArena Text Elo",
            shortName = "LMArena",
            evaluator = "Arena Intelligence",
            category = BenchmarkCategory.PREFERENCE,
            descriptionIt = "Classifica Elo basata su milioni di sfide cieche 1v1 votate da utenti reali su prompt quotidiani e tecnici.",
            unit = "Elo",
            minScale = 1240.0,
            maxScale = 1440.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://arena.ai/leaderboard",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "swe_pro",
            name = "SWE-bench Pro",
            shortName = "SWE Pro",
            evaluator = "SWE-bench / Epoch",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Risoluzione autonoma di issue reali multi-file su repository software complessi (versione anti-saturazione).",
            unit = "%",
            minScale = 25.0,
            maxScale = 75.0,
            defaultWeight = 1.15f,
            sourceUrl = "https://www.swebench.com/",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "aa_coding",
            name = "AA Coding Agent Index",
            shortName = "AA Coding",
            evaluator = "Artificial Analysis",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Indice composito di programmazione agentica (FrontierCode 2.0 + Terminal-Bench 4.0).",
            unit = "pts",
            minScale = 25.0,
            maxScale = 75.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://artificialanalysis.ai/agents/coding-agents",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "livebench",
            name = "LiveBench 2.0",
            shortName = "LiveBench",
            evaluator = "LiveBench",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Benchmark contamination-free su lavori long-horizon reali: report di ricerca, deck, bug-fix e app.",
            unit = "pts",
            minScale = 35.0,
            maxScale = 85.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "Nov 2026"
        ),
        BenchmarkSource(
            id = "vals_enterprise",
            name = "Vals Finanza & Legal",
            shortName = "Vals Fin/Leg",
            evaluator = "Vals AI",
            category = BenchmarkCategory.ENTERPRISE,
            descriptionIt = "Accuratezza su analisi bilanci, due diligence contrattuale e fiscalità complessa in ambito professionale.",
            unit = "%",
            minScale = 40.0,
            maxScale = 85.0,
            defaultWeight = 0.90f,
            sourceUrl = "https://www.vals.ai/benchmarks",
            lastUpdated = "Dic 2026"
        ),
        BenchmarkSource(
            id = "frontier_science",
            name = "Frontier Science (HLE)",
            shortName = "Scienza HLE",
            evaluator = "Vals / AA Science",
            category = BenchmarkCategory.REASONING,
            descriptionIt = "Ragionamento scientifico avanzato (HLE-Diamond, CritPt v2 e Vals Science Index).",
            unit = "%",
            minScale = 20.0,
            maxScale = 70.0,
            defaultWeight = 0.95f,
            sourceUrl = "https://www.vals.ai/benchmarks/science_index",
            lastUpdated = "Dic 2026"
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
            contextWindowTokens = 400_000,
            maxOutputTokens = 128_000,
            inputPricePer1M = 8.00,
            outputPricePer1M = 32.00,
            outputTokensPerSec = 94.0,
            ttftSeconds = 1.35,
            scores = mapOf(
                "aa_intel" to 64.8,
                "vals_index" to 70.4,
                "lmarena" to 1422.0,
                "swe_pro" to 69.2,
                "aa_coding" to 69.5,
                "livebench" to 81.4,
                "vals_enterprise" to 76.2,
                "frontier_science" to 63.8
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 8.00, 32.00, 94.0, 1.35, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("Anthropic Fast Mode", 16.00, 64.00, 225.0, 0.72, isOfficial = true, badge = "2.4x Speed"),
                ProviderEndpoint("AWS Bedrock", 8.00, 32.00, 88.0, 1.48, badge = "Enterprise"),
                ProviderEndpoint("Google Vertex AI", 8.00, 32.00, 91.0, 1.40, badge = "EU Region"),
                ProviderEndpoint("OpenRouter", 8.00, 32.00, 92.0, 1.52)
            ),
            bestForTag = "Re assoluto Coding & Qualità",
            taglineIt = "Il punto di riferimento assoluto per ingegneria software, scienza e preferenza umana.",
            strengthsIt = listOf(
                "#1 su Artificial Analysis Intelligence Index v5 (64.8) e LMArena (1422 Elo)",
                "Leader indiscusso su SWE-bench Pro e lavori agentici multi-step complessi",
                "Disponibile modalità Fast ufficiale oltre 220 tok/s"
            ),
            caveatsIt = listOf(
                "Costo API premium ($8/$32 per 1M token), tra i più alti del mercato",
                "Velocità standard inferiore rispetto a Gemini 4 Carbon e GPT-6.3 Astra"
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
            contextWindowTokens = 512_000,
            maxOutputTokens = 128_000,
            inputPricePer1M = 2.50,
            outputPricePer1M = 10.00,
            outputTokensPerSec = 138.0,
            ttftSeconds = 0.95,
            scores = mapOf(
                "aa_intel" to 64.0,
                "vals_index" to 71.7,
                "lmarena" to 1415.0,
                "swe_pro" to 67.4,
                "aa_coding" to 68.0,
                "livebench" to 80.6,
                "vals_enterprise" to 79.4,
                "frontier_science" to 65.1
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 2.50, 10.00, 138.0, 0.95, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("Azure AI Foundry", 2.50, 10.00, 132.0, 1.05, badge = "SLA Enterprise"),
                ProviderEndpoint("OpenRouter", 2.50, 10.00, 135.0, 1.12)
            ),
            bestForTag = "Top Enterprise & Rapporto Qualità/Prezzo Frontier",
            taglineIt = "Quasi identico a Fable 5.2 in intelligenza, #1 su Vals Index e costa meno di un terzo.",
            strengthsIt = listOf(
                "#1 sul Vals Index v2.2 (71.7%) e su task Finanza, Legale e Scienza",
                "Costa ~3.2x meno di Claude Fable 5.2 mantenendo 64.0 su AA Index",
                "Ottima velocità di generazione (138 tok/s) e contesto da 512K"
            ),
            caveatsIt = listOf(
                "Leggermente dietro Claude Fable 5.2 nel refactoring codebase molto estesi",
                "Modalità reasoning Max aumenta i token di output fatturati"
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
            contextWindowTokens = 2_000_000,
            maxOutputTokens = 128_000,
            inputPricePer1M = 3.00,
            outputPricePer1M = 15.00,
            outputTokensPerSec = 165.0,
            ttftSeconds = 0.85,
            scores = mapOf(
                "aa_intel" to 61.5,
                "vals_index" to 69.8,
                "lmarena" to 1408.0,
                "swe_pro" to 64.8,
                "aa_coding" to 64.2,
                "livebench" to 78.9,
                "vals_enterprise" to 76.8,
                "frontier_science" to 62.7
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 3.00, 15.00, 165.0, 0.85, isOfficial = true, badge = "2M Context"),
                ProviderEndpoint("Google Vertex AI", 3.00, 15.00, 160.0, 0.90, isOfficial = true, badge = "Enterprise"),
                ProviderEndpoint("OpenRouter", 3.00, 15.00, 158.0, 1.02)
            ),
            bestForTag = "Contesto 2M & Multimodalità",
            taglineIt = "Flagship Google ad altissima intelligenza con finestra da 2 milioni di token e multimodalità nativa.",
            strengthsIt = listOf(
                "Finestra di contesto leader da 2M token (interi repo, video e PDF)",
                "Top 3 su Vals Index (69.8%) e fortissimo nel ragionamento scientifico",
                "165 tok/s: nettamente più rapido dei rivali diretti di pari fascia"
            ),
            caveatsIt = listOf(
                "Prompt oltre 200K token applicano tariffe long-context maggiorate",
                "Lieve distacco da Fable 5.2 sui task agentici puro terminale"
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
            maxOutputTokens = 128_000,
            inputPricePer1M = 4.00,
            outputPricePer1M = 20.00,
            outputTokensPerSec = 349.0,
            ttftSeconds = 0.48,
            scores = mapOf(
                "aa_intel" to 60.1,
                "vals_index" to 67.5,
                "lmarena" to 1398.0,
                "swe_pro" to 63.2,
                "aa_coding" to 63.5,
                "livebench" to 77.6,
                "vals_enterprise" to 74.1,
                "frontier_science" to 60.8
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 4.00, 20.00, 349.0, 0.48, isOfficial = true, badge = "349 tok/s"),
                ProviderEndpoint("Google Vertex AI", 4.00, 20.00, 340.0, 0.52, isOfficial = true),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 328.0, 0.65)
            ),
            bestForTag = "Frontier Ultra-Veloce",
            taglineIt = "Intelligenza di fascia 60+ AA a 349 token al secondo: reattività istantanea su task pesanti.",
            strengthsIt = listOf(
                "349 tok/s e 0.48s TTFT: il modello frontier più scattante sul mercato",
                "Supera quota 60 sull'AA Intelligence Index con contesto da 1M token",
                "Ideale per IDE agentici e applicazioni interattive ad alta frequenza"
            ),
            caveatsIt = listOf(
                "Prezzo ($4/$20) superiore a GPT-6.3 Astra e Gemini 4 Neon per l'accelerazione",
                "Leggermente meno accurato di Neon sui problemi scientifici estremi"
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
            releaseDate = "Ott 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 300_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 5.00,
            outputPricePer1M = 25.00,
            outputTokensPerSec = 82.0,
            ttftSeconds = 1.45,
            scores = mapOf(
                "aa_intel" to 58.0,
                "vals_index" to 66.8,
                "lmarena" to 1404.0,
                "swe_pro" to 64.0,
                "aa_coding" to 63.1,
                "livebench" to 76.2,
                "vals_enterprise" to 73.5,
                "frontier_science" to 58.4
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 5.00, 25.00, 82.0, 1.45, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 5.00, 25.00, 79.0, 1.55),
                ProviderEndpoint("Google Vertex AI", 5.00, 25.00, 80.0, 1.50),
                ProviderEndpoint("OpenRouter", 5.00, 25.00, 80.0, 1.60)
            ),
            bestForTag = "Scrittura & Analisi Profonda",
            taglineIt = "Stile di scrittura naturale imbattibile e solidità su ricerca, documenti e coding strutturato.",
            strengthsIt = listOf(
                "Punteggio LMArena altissimo (1404 Elo) per tono, chiarezza e aderenza",
                "Più economico di Claude Fable 5.2 mantenendo alta affidabilità",
                "Eccellente sintesi documentale e redazione tecnica/creativa"
            ),
            caveatsIt = listOf(
                "Superato dal nuovo Fable 5.2 in coding estremo e scienza",
                "Velocità moderata (82 tok/s)"
            ),
            openRouterId = "anthropic/claude-opus-5.5",
            aaSlug = "claude-opus-5-5",
            accentHex = 0xFFB45309
        ),
        AiModel(
            id = "gpt-6-1-sol",
            name = "GPT-6.1 Sol",
            creator = "OpenAI",
            family = "GPT-6",
            releaseDate = "Ott 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 400_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 1.75,
            outputPricePer1M = 7.00,
            outputTokensPerSec = 152.0,
            ttftSeconds = 0.80,
            scores = mapOf(
                "aa_intel" to 56.5,
                "vals_index" to 65.4,
                "lmarena" to 1392.0,
                "swe_pro" to 60.8,
                "aa_coding" to 61.5,
                "livebench" to 74.8,
                "vals_enterprise" to 72.0,
                "frontier_science" to 56.9
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 1.75, 7.00, 152.0, 0.80, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("Azure AI Foundry", 1.75, 7.00, 148.0, 0.88),
                ProviderEndpoint("OpenRouter", 1.75, 7.00, 149.0, 0.95)
            ),
            bestForTag = "Tuttofare Quotidiano",
            taglineIt = "Equilibrio impeccabile tra costi contenuti, velocità sostenuta e qualità di ragionamento.",
            strengthsIt = listOf(
                "Prezzo contenuto ($1.75/$7.00) per un modello sopra 56 AA Index",
                "152 tok/s con TTFT sotto il secondo",
                "Molto stabile su tool-calling e output JSON strutturati"
            ),
            caveatsIt = listOf(
                "GPT-6.3 Astra offre un salto netto per un costo poco più alto",
                "Meno conveniente di DeepSeek V4 Pro su volumi massivi"
            ),
            openRouterId = "openai/gpt-6.1-sol",
            aaSlug = "gpt-6-1-sol",
            accentHex = 0xFF059669
        ),
        AiModel(
            id = "grok-4-2",
            name = "Grok 4.2",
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
            outputTokensPerSec = 142.0,
            ttftSeconds = 0.92,
            scores = mapOf(
                "aa_intel" to 55.8,
                "vals_index" to 63.9,
                "lmarena" to 1389.0,
                "swe_pro" to 58.6,
                "aa_coding" to 59.4,
                "livebench" to 74.1,
                "vals_enterprise" to 68.5,
                "frontier_science" to 61.2
            ),
            providers = listOf(
                ProviderEndpoint("xAI API", 2.00, 10.00, 142.0, 0.92, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 139.0, 1.05)
            ),
            bestForTag = "Scienza & Real-Time",
            taglineIt = "Spicca nel ragionamento matematico/scientifico e nei workflow con informazioni aggiornate.",
            strengthsIt = listOf(
                "Punteggio Frontier Science molto competitivo (61.2%)",
                "Buona velocità (142 tok/s) e risposte dirette poco prolisse",
                "Forte su analisi quantitative e ricerca tecnica"
            ),
            caveatsIt = listOf(
                "Meno provider cloud enterprise (assente su Bedrock/Vertex)",
                "Leggermente dietro Claude/GPT sui benchmark legali e di coding puro"
            ),
            openRouterId = "x-ai/grok-4.2",
            aaSlug = "grok-4-2",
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
                "aa_intel" to 55.2,
                "vals_index" to 62.8,
                "lmarena" to 1384.0,
                "swe_pro" to 62.5,
                "aa_coding" to 62.0,
                "livebench" to 73.5,
                "vals_enterprise" to 67.2,
                "frontier_science" to 59.8
            ),
            providers = listOf(
                ProviderEndpoint("DeepSeek Direct", 0.55, 1.90, 95.0, 1.25, isOfficial = true, badge = "Più economico"),
                ProviderEndpoint("Fireworks AI", 0.80, 2.40, 148.0, 0.78, badge = "US / Veloce"),
                ProviderEndpoint("Together AI", 0.85, 2.50, 132.0, 0.85, badge = "US Hosted"),
                ProviderEndpoint("OpenRouter", 0.80, 2.40, 118.0, 0.98)
            ),
            bestForTag = "Re Open-Weights & Best Value Frontier",
            taglineIt = "Prestazioni da modello frontier a una frazione del prezzo, con pesi aperti e hosting US/EU.",
            strengthsIt = listOf(
                "Sulla frontiera di Pareto: qualità quasi da top-5 a soli $0.80/$2.40",
                "Open weights: hostabile in autonomia o tramite provider occidentali (Fireworks/Together)",
                "Eccellente su coding (SWE-bench Pro 62.5%) e matematica"
            ),
            caveatsIt = listOf(
                "Solo testo (nessuna visione/audio nativa)",
                "Endpoint diretto talvolta soggetto a latenza nelle ore di punta"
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
                "swe_pro" to 63.4,
                "aa_coding" to 63.8,
                "livebench" to 73.2,
                "vals_enterprise" to 71.0,
                "frontier_science" to 53.5
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 3.00, 15.00, 126.0, 0.88, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 3.00, 15.00, 120.0, 0.95),
                ProviderEndpoint("Google Vertex AI", 3.00, 15.00, 124.0, 0.92),
                ProviderEndpoint("OpenRouter", 3.00, 15.00, 122.0, 1.02)
            ),
            bestForTag = "Coding Quotidiano Veloce",
            taglineIt = "Il cavallo di battaglia di Anthropic per IDE, agenti continui e sviluppo full-stack.",
            strengthsIt = listOf(
                "Eccellente sui benchmark di coding (63.8 AA Coding) rispetto al suo tier",
                "Ottima velocità (126 tok/s) e bassa latenza per autocompletamento e chat",
                "Ampia disponibilità cloud (Anthropic, Bedrock, Vertex)"
            ),
            caveatsIt = listOf(
                "A $3/$15 subisce la concorrenza diretta di GPT-6.3 Astra ($2.50/$10)",
                "Ragionamento scientifico meno spinto dei top frontier"
            ),
            openRouterId = "anthropic/claude-sonnet-5.5",
            aaSlug = "claude-sonnet-5-5",
            accentHex = 0xFFEA580C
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
                "vals_index" to 60.4,
                "lmarena" to 1378.0,
                "swe_pro" to 54.5,
                "aa_coding" to 55.2,
                "livebench" to 70.8,
                "vals_enterprise" to 66.5,
                "frontier_science" to 52.0
            ),
            providers = listOf(
                ProviderEndpoint("Meta AI API", 1.60, 6.40, 158.0, 0.78, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 1.65, 6.60, 150.0, 0.88),
                ProviderEndpoint("OpenRouter", 1.60, 6.40, 152.0, 0.92)
            ),
            bestForTag = "Generale & Multimodale Veloce",
            taglineIt = "La generazione Meta Muse 2026: buona qualità trasversale e generazione molto scorrevole.",
            strengthsIt = listOf(
                "Ottima velocità (158 tok/s) e buona qualità conversazionale",
                "Prezzo competitivo nella fascia media ($1.60/$6.40)",
                "Multimodalità nativa curata su immagini e documenti"
            ),
            caveatsIt = listOf(
                "A differenza della linea Llama storica, Wonder Full è API-only",
                "Staccato dai leader su SWE-bench Pro e finanza avanzata"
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
                "vals_index" to 59.6,
                "lmarena" to 1375.0,
                "swe_pro" to 54.2,
                "aa_coding" to 55.8,
                "livebench" to 70.1,
                "vals_enterprise" to 65.0,
                "frontier_science" to 51.4
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 1.25, 5.00, 262.0, 0.55, isOfficial = true, badge = "262 tok/s"),
                ProviderEndpoint("Google Vertex AI", 1.25, 5.00, 255.0, 0.60, isOfficial = true),
                ProviderEndpoint("OpenRouter", 1.25, 5.00, 248.0, 0.72)
            ),
            bestForTag = "1M Contesto ad Alta Velocità",
            taglineIt = "Il punto dolce della famiglia Gemini 4: 262 tok/s, 1M di contesto e quota 50 su AA Index.",
            strengthsIt = listOf(
                "Velocità eccezionale (262 tok/s) e TTFT di 0.55s",
                "Contesto da 1 milione di token a $1.25/$5.00",
                "Ottimo compromesso per pipeline RAG e analisi multimodale in produzione"
            ),
            caveatsIt = listOf(
                "Inferiore ai modelli frontier su bug complessi multi-repository"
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
                "vals_index" to 57.8,
                "lmarena" to 1368.0,
                "swe_pro" to 56.8,
                "aa_coding" to 57.5,
                "livebench" to 69.2,
                "vals_enterprise" to 62.1,
                "frontier_science" to 49.5
            ),
            providers = listOf(
                ProviderEndpoint("MiniMax API", 0.80, 3.10, 145.0, 0.82, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("OpenRouter", 0.80, 3.10, 140.0, 0.94),
                ProviderEndpoint("DeepInfra", 0.75, 2.90, 152.0, 0.80, badge = "Conveniente")
            ),
            bestForTag = "Repository Analysis Low-Cost",
            taglineIt = "Sorpresa di dicembre 2026: analizza 200K token di codice con soli ~21 centesimi.",
            strengthsIt = listOf(
                "Ottimo AA Engineering/Coding (57.5) con costi molto bassi ($0.80/$3.10)",
                "Buona velocità (145 tok/s) e contesto da 200K",
                "Disponibile anche su provider terzi veloci come DeepInfra"
            ),
            caveatsIt = listOf(
                "Meno forte su benchmark legali/fiscali occidentali (Vals Enterprise)"
            ),
            openRouterId = "minimax/minimax-m4",
            aaSlug = "minimax-m4",
            accentHex = 0xFFEC4899
        ),
        AiModel(
            id = "deepseek-v4-flash",
            name = "DeepSeek V4 Flash",
            creator = "DeepSeek",
            family = "DeepSeek V4",
            releaseDate = "Lug 2026",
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
                "vals_index" to 56.5,
                "lmarena" to 1364.0,
                "swe_pro" to 58.2,
                "aa_coding" to 58.6,
                "livebench" to 68.4,
                "vals_enterprise" to 60.4,
                "frontier_science" to 50.8
            ),
            providers = listOf(
                ProviderEndpoint("DeepSeek Direct", 0.44, 1.32, 165.0, 0.72, isOfficial = true, badge = "Budget King"),
                ProviderEndpoint("Fireworks AI", 0.50, 1.50, 240.0, 0.52, badge = "240 tok/s"),
                ProviderEndpoint("Together AI", 0.48, 1.45, 210.0, 0.58),
                ProviderEndpoint("OpenRouter", 0.44, 1.32, 195.0, 0.66)
            ),
            bestForTag = "Campione Coding Budget",
            taglineIt = "Rapporto coding-per-dollaro impressionante: sfiora 60 su SWE Pro a $0.44/$1.32.",
            strengthsIt = listOf(
                "Sulla frontiera di Pareto: prestazioni coding da fascia alta a 1/10 del prezzo",
                "195 tok/s di media (fino a 240 tok/s su Fireworks)",
                "Pesi aperti con grande ecosistema di provider"
            ),
            caveatsIt = listOf(
                "Solo testo, contesto 160K più contenuto rispetto a Gemini 4"
            ),
            openRouterId = "deepseek/deepseek-v4-flash",
            aaSlug = "deepseek-v4-flash",
            accentHex = 0xFF6366F1
        ),
        AiModel(
            id = "kimi-k2-6",
            name = "Kimi K2.6",
            creator = "Moonshot AI",
            family = "Kimi K2",
            releaseDate = "Set 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = false,
            contextWindowTokens = 256_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 0.50,
            outputPricePer1M = 1.80,
            outputTokensPerSec = 160.0,
            ttftSeconds = 0.70,
            scores = mapOf(
                "aa_intel" to 47.5,
                "vals_index" to 55.2,
                "lmarena" to 1362.0,
                "swe_pro" to 54.0,
                "aa_coding" to 54.8,
                "livebench" to 67.6,
                "vals_enterprise" to 60.8,
                "frontier_science" to 48.2
            ),
            providers = listOf(
                ProviderEndpoint("Moonshot API", 0.50, 1.80, 145.0, 0.78, isOfficial = true),
                ProviderEndpoint("Groq", 0.60, 2.00, 310.0, 0.32, badge = "310 tok/s"),
                ProviderEndpoint("OpenRouter", 0.50, 1.80, 160.0, 0.72)
            ),
            bestForTag = "Open Agentico Economico",
            taglineIt = "Architettura MoE open-weights molto apprezzata per agenti e tool-use a costi minimi.",
            strengthsIt = listOf(
                "Disponibile su Groq oltre i 300 tok/s con latenza 0.32s",
                "Ottimo tool-calling e gestione di contesti lunghi 256K",
                "Prezzo API molto accessibile ($0.50/$1.80)"
            ),
            caveatsIt = listOf(
                "Meno adatto a compiti multimodali (vision assente)"
            ),
            openRouterId = "moonshotai/kimi-k2.6",
            aaSlug = "kimi-k2-6",
            accentHex = 0xFF8B5CF6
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
                "aa_intel" to 46.8,
                "vals_index" to 54.0,
                "lmarena" to 1358.0,
                "swe_pro" to 55.5,
                "aa_coding" to 56.0,
                "livebench" to 66.9,
                "vals_enterprise" to 58.6,
                "frontier_science" to 47.4
            ),
            providers = listOf(
                ProviderEndpoint("Z.AI API", 1.10, 3.50, 135.0, 0.85, isOfficial = true),
                ProviderEndpoint("OpenRouter", 1.10, 3.50, 130.0, 0.96),
                ProviderEndpoint("DeepInfra", 1.00, 3.20, 148.0, 0.80)
            ),
            bestForTag = "Open Weights Multimodale",
            taglineIt = "Modello open-weights bilanciato con supporto multimodale e buone doti di coding.",
            strengthsIt = listOf(
                "Uno dei pochi modelli open-weights ad avere buona visione + coding",
                "Punteggi solidi su agenti software e browser automation"
            ),
            caveatsIt = listOf(
                "Prezzo superiore a DeepSeek V4 Pro a fronte di punteggi leggermente inferiori"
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
                "vals_index" to 52.4,
                "lmarena" to 1348.0,
                "swe_pro" to 47.6,
                "aa_coding" to 49.2,
                "livebench" to 64.5,
                "vals_enterprise" to 57.8,
                "frontier_science" to 43.2
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 0.10, 0.50, 290.0, 0.36, isOfficial = true, badge = "Ultra-Low Cost"),
                ProviderEndpoint("Azure AI Foundry", 0.10, 0.50, 280.0, 0.42),
                ProviderEndpoint("OpenRouter", 0.10, 0.50, 285.0, 0.46)
            ),
            bestForTag = "Micro-Costo & Alto Volume",
            taglineIt = "Solo $0.10/$0.50 per milione di token con 290 tok/s: perfetto per classificatori e app mobile.",
            strengthsIt = listOf(
                "Sulla frontiera di Pareto: costo quasi azzerato ($0.20 blended per 1M)",
                "290 tok/s e 0.36s TTFT: risposte istantanee",
                "Multimodale con 256K di contesto"
            ),
            caveatsIt = listOf(
                "Non adatto a ragionamento scientifico o refactoring architetturale complesso"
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
                "vals_index" to 51.6,
                "lmarena" to 1352.0,
                "swe_pro" to 46.8,
                "aa_coding" to 48.5,
                "livebench" to 63.8,
                "vals_enterprise" to 56.9,
                "frontier_science" to 41.5
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 0.10, 0.50, 268.0, 0.34, isOfficial = true, badge = "0.34s TTFT"),
                ProviderEndpoint("AWS Bedrock", 0.10, 0.50, 260.0, 0.39),
                ProviderEndpoint("Google Vertex AI", 0.10, 0.50, 262.0, 0.38),
                ProviderEndpoint("OpenRouter", 0.10, 0.50, 260.0, 0.44)
            ),
            bestForTag = "Latenza Minima & Scrittura Agile",
            taglineIt = "La qualità stilistica Claude al prezzo mini di $0.10/$0.50 con primo token in 340 ms.",
            strengthsIt = listOf(
                "TTFT fulmineo (0.34s) e 268 tok/s per chat reattive e routing agenti",
                "Preferito a GPT-6 Luna in LMArena per naturalezza delle risposte",
                "Stesso prezzo ultra-aggressivo ($0.10/$0.50)"
            ),
            caveatsIt = listOf(
                "Senza modalità extended reasoning profonda"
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
                "vals_index" to 49.5,
                "lmarena" to 1344.0,
                "swe_pro" to 44.2,
                "aa_coding" to 46.0,
                "livebench" to 62.1,
                "vals_enterprise" to 54.0,
                "frontier_science" to 40.2
            ),
            providers = listOf(
                ProviderEndpoint("Cerebras", 0.12, 0.36, 920.0, 0.18, badge = "920 tok/s!"),
                ProviderEndpoint("Groq", 0.10, 0.32, 540.0, 0.22, badge = "540 tok/s"),
                ProviderEndpoint("Together AI", 0.08, 0.28, 385.0, 0.26, badge = "Più economico"),
                ProviderEndpoint("OpenRouter", 0.08, 0.28, 370.0, 0.30)
            ),
            bestForTag = "Re Velocità & Costo 1/100",
            taglineIt = "Prestazioni solide a un centesimo del costo dei top di gamma, fino a 920 tok/s su Cerebras.",
            strengthsIt = listOf(
                "Campione assoluto di velocità (385 tok/s medi, fino a 920 tok/s su Cerebras)",
                "Il modello più economico del dataset ($0.08/$0.28 per 1M token)",
                "Open weights e sulla frontiera di Pareto per costi ultra-ridotti"
            ),
            caveatsIt = listOf(
                "Divario evidente sui benchmark di ragionamento complesso rispetto ai frontier",
                "Contesto limitato a 128K"
            ),
            openRouterId = "meta-llama/muse-ember-1.1",
            aaSlug = "muse-ember-1-1",
            accentHex = 0xFF06B6D4
        )
    )

    val popularMatchups: List<Pair<String, String>> = listOf(
        "claude-fable-5-2" to "gpt-6-3-astra",
        "gpt-6-3-astra" to "gemini-4-neon",
        "gemini-4-carbon" to "deepseek-v4-pro",
        "claude-sonnet-5-5" to "deepseek-v4-flash",
        "gpt-6-luna" to "claude-haiku-5-5",
        "deepseek-v4-pro" to "muse-ember-1-1"
    )
}
