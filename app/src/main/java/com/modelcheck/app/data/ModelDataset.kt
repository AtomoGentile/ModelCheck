package com.modelcheck.app.data

import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkCategory
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.ProviderEndpoint
import com.modelcheck.app.model.ReasoningEffortProfile

/**
 * Verified December 19, 2026 dataset aggregated from official primary leaderboards:
 *  - Artificial Analysis Intelligence Index v5.1 (published Dec 18, 2026)
 *  - Vals Index v2.3 (updated Dec 17, 2026)
 *  - LMArena Text Elo with style control (Dec 2026)
 *  - LiveBench 2.0 (Dec 16, 2026 refresh)
 *  - Terminal-Bench 4.1 (AA / Vals Dec 17-18, 2026)
 *  - SWE-bench Pro (Dec 19, 2026)
 *  - BenchLeader Index v1.9 per reasoning effort (Dec 19, 2026)
 *
 * Unmeasured or unpublished scores are strictly omitted (displayed as "N/D", never fabricated).
 */
object ModelDataset {

    const val SNAPSHOT_DATE = "23 Dic 2026"

    val benchmarks: List<BenchmarkSource> = listOf(
        // --- GENERALE / COMPOSITE ---
        BenchmarkSource(
            id = "aa_intel",
            name = "AA Intelligence Index v5.1",
            shortName = "AA v5.1",
            evaluator = "Artificial Analysis",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Indice composito AA v5.1 (18 Dic 2026) su 9 test tra cui FrontierPhysics, Terminal-Bench 4.1 e AutomationBench 1.5.",
            unit = "pts",
            minScale = 15.0,
            maxScale = 65.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://artificialanalysis.ai/evaluations/artificial-analysis-intelligence-index",
            lastUpdated = "18 Dic 2026",
            isComposite = true,
            overlapsWithIds = setOf("aa_coding", "terminal_bench", "hle_diamond", "terminal_bench_science"),
            overlapNoteIt = "AA Intelligence Index v5.1 include già Terminal-Bench 4.1, Terminal-Bench Science e HLE-Diamond."
        ),
        BenchmarkSource(
            id = "livebench",
            name = "LiveBench 2.0",
            shortName = "LiveBench 2.0",
            evaluator = "LiveBench",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Benchmark contamination-free su lavori long-horizon reali (refresh 16 Dic 2026).",
            unit = "pts",
            minScale = 55.0,
            maxScale = 90.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "16 Dic 2026",
            isComposite = true,
            overlapsWithIds = setOf("livebench_coding", "livebench_reasoning", "livebench_language"),
            overlapNoteIt = "LiveBench 2.0 aggrega le categorie LiveBench Coding e Reasoning."
        ),
        BenchmarkSource(
            id = "benchleader",
            name = "BenchLeader Index v1.9",
            shortName = "BenchLeader",
            evaluator = "BenchLeader",
            category = BenchmarkCategory.COMPOSITE,
            descriptionIt = "Meta-indice indipendente su 78 benchmark da 60 editori, valutato per singolo livello di ragionamento (19 Dic 2026).",
            unit = "pts",
            minScale = 42.0,
            maxScale = 90.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.benchleader.com/",
            lastUpdated = "19 Dic 2026",
            isComposite = true,
            overlapsWithIds = setOf(
                "aa_intel", "vals_index", "lmarena", "livebench", "swe_pro",
                "terminal_bench", "livebench_coding", "livebench_reasoning",
                "aa_coding", "hle_diamond", "vals_science", "terminal_bench_science"
            ),
            overlapNoteIt = "BenchLeader Index combina già LMArena, LiveBench, SWE-bench e Terminal-Bench: usalo da solo come classifica unificata."
        ),

        // --- ENTERPRISE ---
        BenchmarkSource(
            id = "vals_index",
            name = "Vals Index v2.3",
            shortName = "Vals v2.3",
            evaluator = "Vals AI",
            category = BenchmarkCategory.ENTERPRISE,
            descriptionIt = "Lavoro agentico reale su finanza, coding, legale e fiscale pesato per quota PIL USA.",
            unit = "%",
            minScale = 45.0,
            maxScale = 75.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.vals.ai/benchmarks/vals_index",
            lastUpdated = "17 Dic 2026",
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
            maxScale = 98.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.swebench.com/",
            lastUpdated = "19 Dic 2026"
        ),
        BenchmarkSource(
            id = "terminal_bench",
            name = "Terminal-Bench 4.1",
            shortName = "TermBench 4.1",
            evaluator = "Terminal-Bench / AA",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Task autonomi di sistema, shell e ingegneria software su terminale reale (verificatori 4.1).",
            unit = "%",
            minScale = 35.0,
            maxScale = 72.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.tbench.ai/",
            lastUpdated = "18 Dic 2026",
            overlapsWithIds = setOf("aa_intel", "aa_coding"),
            overlapNoteIt = "Incluso in AA Intelligence Index v5.1 e AA Coding Agent."
        ),
        BenchmarkSource(
            id = "livebench_coding",
            name = "LiveBench 2.0 Coding",
            shortName = "LB Coding",
            evaluator = "LiveBench",
            category = BenchmarkCategory.CODING,
            descriptionIt = "Sezione ufficiale Coding di LiveBench 2.0 (suite aggiornata 16 Dic 2026).",
            unit = "%",
            minScale = 55.0,
            maxScale = 92.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "16 Dic 2026",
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
            lastUpdated = "17 Dic 2026",
            isComposite = true,
            overlapsWithIds = setOf("aa_intel", "terminal_bench"),
            overlapNoteIt = "Condivide valutazioni con AA Intelligence Index v5.1 e Terminal-Bench."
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
            maxScale = 96.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "19 Dic 2026",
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
            minScale = 10.0,
            maxScale = 85.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://agi.safe.ai/",
            lastUpdated = "19 Dic 2026",
            overlapsWithIds = setOf("aa_intel"),
            overlapNoteIt = "Incluso come uno dei 9 test dentro AA Intelligence Index v5.1."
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
            minScale = 5.0,
            maxScale = 88.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://www.tbench.ai/",
            lastUpdated = "19 Dic 2026",
            overlapsWithIds = setOf("aa_intel"),
            overlapNoteIt = "Incluso come uno dei 9 test dentro AA Intelligence Index v5.1."
        ),

        // --- CHAT & SCRITTURA ---
        BenchmarkSource(
            id = "lmarena",
            name = "LMArena Text Elo",
            shortName = "LMArena",
            evaluator = "Arena Intelligence",
            category = BenchmarkCategory.CHAT,
            descriptionIt = "Text Arena con style control: rating Elo da sfide cieche 1v1 votate da utenti reali.",
            unit = "Elo",
            minScale = 1445.0,
            maxScale = 1535.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://arena.ai/leaderboard/chat/text",
            lastUpdated = "14 Dic 2026"
        ),
        BenchmarkSource(
            id = "livebench_language",
            name = "LiveBench Language",
            shortName = "LB Language",
            evaluator = "LiveBench",
            category = BenchmarkCategory.CHAT,
            descriptionIt = "Sezione storica Language di LiveBench su comprensione fine e scrittura.",
            unit = "pts",
            minScale = 55.0,
            maxScale = 92.0,
            defaultWeight = 1.0f,
            sourceUrl = "https://livebench.ai/",
            lastUpdated = "Storico",
            overlapsWithIds = setOf("livebench"),
            overlapNoteIt = "Sotto-categoria storica di LiveBench."
        )
    )

    val models: List<AiModel> = listOf(
        // ==================== FRONTIER ====================
        AiModel(
            id = "claude-opus-5-6",
            name = "Claude Opus 5.6",
            creator = "Anthropic",
            family = "Claude 5",
            releaseDate = "21 Dic 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 128_000,
            inputPricePer1M = 4.00,
            outputPricePer1M = 20.00,
            outputTokensPerSec = 129.0,
            ttftSeconds = 1.20,
            scores = mapOf(
                "aa_intel" to 64.82,
                "vals_index" to 70.03,
                "livebench" to 88.59,
                "livebench_coding" to 88.5,
                "livebench_reasoning" to 92.1,
                "terminal_bench" to 73.23,
                "hle_diamond" to 75.9,
                "terminal_bench_science" to 77.62,
                "benchleader" to 87.6
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 4.00, 20.00, 129.0, 1.20, isOfficial = true, badge = "Metà prezzo vs Fable"),
                ProviderEndpoint("AWS Bedrock", 4.00, 20.00, 118.0, 1.32, badge = "Enterprise"),
                ProviderEndpoint("Google Vertex AI", 4.00, 20.00, 120.0, 1.28, badge = "EU Region"),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 125.0, 1.35)
            ),
            bestForTag = "#1 Assoluto · AA 64.8 & LiveBench 88.6",
            taglineIt = "Nuovo #1 assoluto (21 Dic 2026): 64.82 AA v5.1, 88.59 LiveBench 2.0, 73.23% TermBench 4.1 e 87.6 BenchLeader a metà prezzo di Fable.",
            strengthsIt = listOf(
                "#1 assoluto su AA v5.1 (64.82), BenchLeader (87.6), LiveBench 2.0 (88.59) e Terminal-Bench 4.1 (73.23%)",
                "Prezzo dimezzato rispetto a Fable 5.2: $4/$20 ($8/1M blended) con 1M contesto e 129 tok/s",
                "Forte anche su Vals Index (70.03%), HLE-Diamond (75.9%) e TB-Science (77.62%)"
            ),
            caveatsIt = listOf(
                "LMArena Text Elo non ancora consolidato (N/D)"
            ),
            openRouterId = "anthropic/claude-opus-5.6",
            aaSlug = "claude-opus-5-6",
            accentHex = 0xFFD97706,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", benchLeaderIndex = 86.3),
                ReasoningEffortProfile("medium", "Medio", benchLeaderIndex = 86.7),
                ReasoningEffortProfile("high", "Alto", isDefault = true, benchLeaderIndex = 86.8),
                ReasoningEffortProfile("xhigh", "Extra-Alto", isBest = true, benchLeaderIndex = 87.6),
                ReasoningEffortProfile("max", "Max", benchLeaderIndex = 85.2)
            )
        ),
        AiModel(
            id = "claude-sonnet-5-6",
            name = "Claude Sonnet 5.6",
            creator = "Anthropic",
            family = "Claude 5",
            releaseDate = "21 Dic 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 128_000,
            inputPricePer1M = 2.00,
            outputPricePer1M = 10.00,
            outputTokensPerSec = 165.0,
            ttftSeconds = 0.85,
            scores = mapOf(
                "aa_intel" to 59.14,
                "vals_index" to 68.28,
                "livebench" to 83.29,
                "livebench_coding" to 88.1,
                "livebench_reasoning" to 89.2,
                "terminal_bench" to 62.63,
                "hle_diamond" to 65.7,
                "terminal_bench_science" to 70.48,
                "benchleader" to 84.6
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 2.00, 10.00, 165.0, 0.85, isOfficial = true, badge = "Frontier Value"),
                ProviderEndpoint("AWS Bedrock", 2.00, 10.00, 152.0, 0.95),
                ProviderEndpoint("Google Vertex AI", 2.00, 10.00, 155.0, 0.92),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 160.0, 0.98)
            ),
            bestForTag = "Frontier a $4/1M · 88.1 LB Coding",
            taglineIt = "Pari a Fable 5.2 su BenchLeader (84.6), 59.14 AA v5.1 e 88.1 LiveBench Coding a soli $2/$10 ($4/1M blended) e 165 tok/s.",
            strengthsIt = listOf(
                "Qualità da flagship (84.6 BenchLeader, 59.14 AA v5.1) a 1/4 del prezzo di Fable 5.2",
                "Eccezionale su coding (88.1 LiveBench Coding) e veloce (165 tok/s)",
                "Contesto da 1M token con 5 livelli di ragionamento"
            ),
            caveatsIt = listOf(
                "LMArena Text Elo non ancora consolidato (N/D)"
            ),
            openRouterId = "anthropic/claude-sonnet-5.6",
            aaSlug = "claude-sonnet-5-6",
            accentHex = 0xFFF59E0B,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", benchLeaderIndex = 76.4),
                ReasoningEffortProfile("medium", "Medio", benchLeaderIndex = 79.4),
                ReasoningEffortProfile("high", "Alto", isDefault = true, benchLeaderIndex = 83.0),
                ReasoningEffortProfile("xhigh", "Extra-Alto", isBest = true, benchLeaderIndex = 84.6),
                ReasoningEffortProfile("max", "Max", benchLeaderIndex = 80.6)
            )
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
            outputTokensPerSec = 109.0,
            ttftSeconds = 1.35,
            scores = mapOf(
                "aa_intel" to 61.6,
                "aa_coding" to 58.5,
                "vals_index" to 70.35,
                "lmarena" to 1502.0,
                "livebench" to 85.1,
                "swe_pro" to 93.0,
                "terminal_bench" to 65.15,
                "hle_diamond" to 80.2,
                "terminal_bench_science" to 73.3,
                "benchleader" to 86.3
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 8.00, 40.00, 109.0, 1.35, isOfficial = true, badge = "1M Flat Price"),
                ProviderEndpoint("AWS Bedrock", 8.00, 40.00, 96.0, 1.48, badge = "Enterprise"),
                ProviderEndpoint("Google Vertex AI", 8.00, 40.00, 98.0, 1.42, badge = "EU Region"),
                ProviderEndpoint("OpenRouter", 8.00, 40.00, 102.0, 1.50)
            ),
            bestForTag = "#1 AA v5.1, HLE & BenchLeader",
            taglineIt = "Leader su AA v5.1 (61.6 a max), BenchLeader (86.3), HLE-Diamond (80.2%) e SWE-bench Pro (93.0%).",
            strengthsIt = listOf(
                "#1 su AA Intelligence Index v5.1 (61.6 a max) e BenchLeader Index v1.9 (86.3 a xhigh)",
                "#1 su SWE-bench Pro (93.0%), #1 su HLE-Diamond (80.2%) e #2 su Vals Index v2.3 (70.35%)",
                "Prezzo piatto $8/$40 su tutta la finestra da 1M token"
            ),
            caveatsIt = listOf(
                "Costo per task molto alto: $18.26 a xhigh (59 AA) e $32.63 a max (61.6 AA, circa 4x più di Astra)",
                "Passare da high ($11/task, 58 AA) a max ($32.63/task, 61.6 AA) quasi triplica spesa e tempi"
            ),
            openRouterId = "anthropic/claude-fable-5.2",
            aaSlug = "claude-fable-5-2",
            accentHex = 0xFFD97706,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 51.0, costPerTaskUsd = 3.74, tokensPerTaskK = 46.0, timePerTaskMinutes = 7.0, benchLeaderIndex = 78.2),
                ReasoningEffortProfile("medium", "Medio", aaIndexV51 = 54.0, costPerTaskUsd = 4.61, tokensPerTaskK = 55.0, timePerTaskMinutes = 8.4, benchLeaderIndex = 80.8),
                ReasoningEffortProfile("high", "Alto", isDefault = true, aaIndexV51 = 58.0, costPerTaskUsd = 11.00, tokensPerTaskK = 122.0, timePerTaskMinutes = 18.5, benchLeaderIndex = 80.0),
                ReasoningEffortProfile("xhigh", "Extra-Alto", aaIndexV51 = 59.0, costPerTaskUsd = 18.26, tokensPerTaskK = 199.0, timePerTaskMinutes = 30.1, benchLeaderIndex = 86.3),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 61.6, costPerTaskUsd = 32.63, tokensPerTaskK = 333.0, timePerTaskMinutes = 50.8, benchLeaderIndex = 78.5)
            )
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
            outputTokensPerSec = 55.0,
            ttftSeconds = 0.92,
            scores = mapOf(
                "aa_intel" to 61.5,
                "aa_coding" to 55.3,
                "vals_index" to 71.74,
                "livebench" to 85.0,
                "livebench_coding" to 88.6,
                "terminal_bench" to 66.7,
                "hle_diamond" to 73.9,
                "terminal_bench_science" to 82.9,
                "benchleader" to 82.9
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 8.00, 40.00, 55.0, 0.92, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("Azure AI Foundry", 8.00, 40.00, 58.0, 1.02, badge = "Enterprise"),
                ProviderEndpoint("OpenRouter", 8.00, 40.00, 56.0, 1.05)
            ),
            bestForTag = "#1 Vals, LB Coding & TB Science",
            taglineIt = "Leader su Vals v2.3 (71.74%), LiveBench Coding (88.6%) e Terminal-Bench Science (82.9%).",
            strengthsIt = listOf(
                "#1 su Vals Index v2.3 (71.74%), LiveBench 2.0 Coding (88.6%) e TB-Science (82.9%)",
                "Estremamente più conciso di Fable 5.2: $8.06/task a max (61.5 AA) e $3.37 a xhigh (59 AA)",
                "Scala in modo netto e progressivo da low (39 AA) fino a max (61.5 AA)"
            ),
            caveatsIt = listOf(
                "Throughput di generazione contenuto (55 tok/s medi su AA)",
                "Non ha ancora un punteggio pubblico su LMArena Text con style control (N/D)"
            ),
            openRouterId = "openai/gpt-6.3-astra",
            aaSlug = "gpt-6-3-astra",
            accentHex = 0xFF10B981,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 39.0, costPerTaskUsd = 0.41, tokensPerTaskK = 4.0, timePerTaskMinutes = 1.2, benchLeaderIndex = 69.0),
                ReasoningEffortProfile("medium", "Medio", isDefault = true, aaIndexV51 = 53.7, costPerTaskUsd = 1.20, tokensPerTaskK = 10.0, timePerTaskMinutes = 3.0, benchLeaderIndex = 79.6),
                ReasoningEffortProfile("high", "Alto", aaIndexV51 = 58.0, costPerTaskUsd = 2.39, tokensPerTaskK = 17.0, timePerTaskMinutes = 5.1, benchLeaderIndex = 82.1),
                ReasoningEffortProfile("xhigh", "Extra-Alto", aaIndexV51 = 59.0, costPerTaskUsd = 3.37, tokensPerTaskK = 24.0, timePerTaskMinutes = 7.5, benchLeaderIndex = 82.9),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 61.5, costPerTaskUsd = 8.06, tokensPerTaskK = 52.6, timePerTaskMinutes = 16.4, benchLeaderIndex = 82.1)
            )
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
            outputTokensPerSec = 121.0,
            ttftSeconds = 0.85,
            scores = mapOf(
                "aa_intel" to 59.1,
                "aa_coding" to 58.6,
                "vals_index" to 69.76,
                "lmarena" to 1512.0,
                "livebench" to 85.7,
                "terminal_bench" to 65.2,
                "hle_diamond" to 71.3,
                "terminal_bench_science" to 70.0,
                "benchleader" to 82.3
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 3.00, 15.00, 121.0, 0.85, isOfficial = true, badge = "-62% vs $8/$40"),
                ProviderEndpoint("Google Vertex AI", 3.00, 15.00, 118.0, 0.90, isOfficial = true, badge = "Enterprise"),
                ProviderEndpoint("OpenRouter", 3.00, 15.00, 115.0, 1.02)
            ),
            bestForTag = "#1 LiveBench 2.0 & AA Coding",
            taglineIt = "#1 su LiveBench 2.0 (85.7) e AA Coding Agent (58.6) a $3/$15. Imposta High o Xhigh.",
            strengthsIt = listOf(
                "#1 su LiveBench 2.0 (85.7) e AA Coding Agent Index (58.6)",
                "Costa 62.5% meno di Fable 5.2 e Astra ($3/$15 per 1M token)",
                "Supera persino Carbon su AA v5.1 già a livello High (56.8 vs 55.1) a metà costo/task ($4.39 vs $8.80)"
            ),
            caveatsIt = listOf(
                "A livello Low scende a 38.8 su AA v5.1 (peggio di Hydrogen High a 46.8!): usalo sempre su High/Xhigh",
                "Nessun risultato pubblico SWE-bench Pro (N/D)"
            ),
            openRouterId = "google/gemini-4-neon",
            aaSlug = "gemini-4-neon",
            accentHex = 0xFF2563EB,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 38.8, costPerTaskUsd = 1.02, timePerTaskMinutes = 3.5),
                ReasoningEffortProfile("medium", "Medio", aaIndexV51 = 50.5, costPerTaskUsd = 2.18, timePerTaskMinutes = 7.6),
                ReasoningEffortProfile("high", "Alto", isDefault = true, aaIndexV51 = 56.8, costPerTaskUsd = 4.39, timePerTaskMinutes = 13.6, benchLeaderIndex = 82.3),
                ReasoningEffortProfile("xhigh", "Extra-Alto", isBest = true, aaIndexV51 = 59.1, costPerTaskUsd = 7.52, tokensPerTaskK = 158.0, timePerTaskMinutes = 20.3)
            )
        ),
        AiModel(
            id = "gpt-6-2-astra",
            name = "GPT-6.2 Astra",
            creator = "OpenAI",
            family = "GPT-6",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_050_000,
            maxOutputTokens = 128_000,
            inputPricePer1M = 8.00,
            outputPricePer1M = 40.00,
            outputTokensPerSec = 56.0,
            ttftSeconds = 1.05,
            scores = mapOf(
                "vals_index" to 66.91,
                "lmarena" to 1467.0,
                "terminal_bench" to 66.2,
                "hle_diamond" to 72.2,
                "terminal_bench_science" to 78.6,
                "benchleader" to 78.7
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 8.00, 40.00, 56.0, 1.05, isOfficial = true),
                ProviderEndpoint("Azure AI Foundry", 8.00, 40.00, 58.0, 1.12, badge = "Enterprise"),
                ProviderEndpoint("OpenRouter", 8.00, 40.00, 54.0, 1.18)
            ),
            bestForTag = "#2 TB-Science & #4 BenchLeader",
            taglineIt = "Ex flagship OpenAI: #2 su TB-Science (78.6%), 72.2% HLE-Diamond e #4 BenchLeader (78.7).",
            strengthsIt = listOf(
                "#2 su Terminal-Bench Science (78.6%) e #3 su HLE-Diamond (72.2%)",
                "66.91% su Vals Index v2.3 e 66.2% su Terminal-Bench 4.1"
            ),
            caveatsIt = listOf(
                "Stesso prezzo di GPT-6.3 Astra ($8/$40), che lo supera nettamente su quasi ogni test"
            ),
            openRouterId = "openai/gpt-6.2-astra",
            aaSlug = "gpt-6-2-astra",
            accentHex = 0xFF047857,
            tier = "Frontier"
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
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 4.00,
            outputPricePer1M = 20.00,
            outputTokensPerSec = 117.0,
            ttftSeconds = 1.38,
            scores = mapOf(
                "aa_intel" to 55.1,
                "aa_coding" to 58.2,
                "vals_index" to 68.60,
                "lmarena" to 1507.0,
                "livebench" to 82.3,
                "livebench_coding" to 79.3,
                "swe_pro" to 89.9,
                "livebench_reasoning" to 92.2,
                "hle_diamond" to 67.9,
                "terminal_bench_science" to 59.0,
                "benchleader" to 78.6
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 4.00, 20.00, 117.0, 1.38, isOfficial = true, badge = "Metà di Fable"),
                ProviderEndpoint("AWS Bedrock", 4.00, 20.00, 108.0, 1.48, badge = "Multi-Cloud"),
                ProviderEndpoint("Google Vertex AI", 4.00, 20.00, 112.0, 1.42),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 110.0, 1.52)
            ),
            bestForTag = "#1 LB Reasoning & Top 5 Globale",
            taglineIt = "A pari merito #1 su LiveBench Reasoning (92.2%), 89.9% SWE-Pro e 1507 Elo su LMArena a $4/$20.",
            strengthsIt = listOf(
                "#1 su LiveBench 2.0 Reasoning (92.2%, pari con Qwen4 Max) e 82.3 su LiveBench 2.0",
                "89.9% su SWE-bench Pro, 67.9% HLE-Diamond e 1507 Elo su LMArena Text",
                "Scala in modo netto su AA v5.1 da low (31.8) fino a xhigh (54.0) e max (55.1)"
            ),
            caveatsIt = listOf(
                "A max è lento per task (28.6 min) e costa $12.22/task; xhigh offre 54.0 AA a $7.40/task"
            ),
            openRouterId = "anthropic/claude-opus-5.5",
            aaSlug = "claude-opus-5-5",
            accentHex = 0xFFB45309,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 31.8, costPerTaskUsd = 1.16, tokensPerTaskK = 24.0, timePerTaskMinutes = 3.6, benchLeaderIndex = 65.6),
                ReasoningEffortProfile("medium", "Medio", isDefault = true, aaIndexV51 = 45.0, costPerTaskUsd = 2.91, tokensPerTaskK = 53.0, timePerTaskMinutes = 8.1, benchLeaderIndex = 71.9),
                ReasoningEffortProfile("high", "Alto", aaIndexV51 = 47.6, costPerTaskUsd = 4.17, tokensPerTaskK = 73.0, timePerTaskMinutes = 11.2, benchLeaderIndex = 71.8),
                ReasoningEffortProfile("xhigh", "Extra-Alto", aaIndexV51 = 54.0, costPerTaskUsd = 7.40, tokensPerTaskK = 125.0, timePerTaskMinutes = 18.7, benchLeaderIndex = 77.5),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 55.1, costPerTaskUsd = 12.22, tokensPerTaskK = 202.0, timePerTaskMinutes = 28.6, benchLeaderIndex = 78.6)
            )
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
            outputTokensPerSec = 86.0,
            ttftSeconds = 0.85,
            scores = mapOf(
                "aa_intel" to 55.1,
                "vals_index" to 69.27,
                "lmarena" to 1527.0,
                "livebench_coding" to 83.3,
                "terminal_bench" to 66.2,
                "hle_diamond" to 69.1,
                "terminal_bench_science" to 64.8,
                "benchleader" to 78.5
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 4.00, 20.00, 86.0, 0.85, isOfficial = true, badge = "Ultra Plan"),
                ProviderEndpoint("Google Vertex AI", 4.00, 20.00, 84.0, 0.92, isOfficial = true, badge = "Enterprise"),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 82.0, 1.05)
            ),
            bestForTag = "#1 LMArena Text (1527 Elo)",
            taglineIt = "Re indiscusso di LMArena Text (1527 Elo) e stabilissimo anche a livello Low (50.2 AA v5.1).",
            strengthsIt = listOf(
                "#1 su LMArena Text Elo con style control (1527 Elo) e 69.27% su Vals v2.3",
                "Tra tutti i Gemini 4, è quello che perde meno abbassando il ragionamento (50.2 a Low vs 55.1 a High)",
                "66.2% su Terminal-Bench 4.1, 83.3% su LiveBench Coding e 69.1% su HLE-Diamond"
            ),
            caveatsIt = listOf(
                "Dal 1 Dic 2026 costa $4/$20 (più caro di Gemini 4 Neon $3/$15) e va a ~86 tok/s",
                "Calato da 60 a 55.1 in AA v5.1 per via di FrontierPhysics (12.7%)"
            ),
            openRouterId = "google/gemini-4-carbon",
            aaSlug = "gemini-4-carbon",
            accentHex = 0xFF0EA5E9,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 50.2, costPerTaskUsd = 8.01, timePerTaskMinutes = 20.4),
                ReasoningEffortProfile("medium", "Medio", isDefault = true, aaIndexV51 = 53.4, costPerTaskUsd = 7.53, timePerTaskMinutes = 21.0),
                ReasoningEffortProfile("high", "Alto", isBest = true, aaIndexV51 = 55.1, costPerTaskUsd = 8.80, tokensPerTaskK = 134.0, timePerTaskMinutes = 24.5, benchLeaderIndex = 78.5)
            )
        ),

        // ==================== GOOGLE HELIUM, HYDROGEN & FLASH LINEUP ====================
        AiModel(
            id = "gemini-helium",
            name = "Gemini Helium",
            creator = "Google",
            family = "Gemini 4",
            releaseDate = "18 Dic 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 65_536,
            inputPricePer1M = 1.50,
            outputPricePer1M = 7.50,
            outputTokensPerSec = 256.0,
            ttftSeconds = 0.58,
            scores = mapOf(
                "aa_intel" to 54.8,
                "vals_index" to 63.55,
                "terminal_bench" to 58.1,
                "hle_diamond" to 64.7,
                "terminal_bench_science" to 59.0,
                "benchleader" to 76.3
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 1.50, 7.50, 256.0, 0.58, isOfficial = true, badge = "Free Tier"),
                ProviderEndpoint("Google Vertex AI", 1.50, 7.50, 248.0, 0.62, isOfficial = true, badge = "Batch -50%"),
                ProviderEndpoint("OpenRouter", 1.50, 7.50, 242.0, 0.72)
            ),
            bestForTag = "Nuovo #1 Fascia $1.50/$7.50",
            taglineIt = "Lanciato il 18 Dic 2026: 256 tok/s, free tier API e 5 livelli di ragionamento fino a 54.8 AA v5.1.",
            strengthsIt = listOf(
                "Raggiunge Opus 5.5 su AA v5.1 a xhigh (54.8) a soli $1.50/$7.50 ($3.00 blended)",
                "Velocissimo (256 tok/s) con free tier disponibile su Google AI Studio",
                "64.7% su HLE-Diamond e 59.0% su TB-Science a $3.80/task"
            ),
            caveatsIt = listOf(
                "Enorme divario tra i livelli: 21.0 a Minimal / 25.1 a Low vs 49.8 a High e 54.8 a Xhigh su AA v5.1",
                "Appena rilasciato: non ancora valutato su LMArena Text (N/D)"
            ),
            openRouterId = "google/gemini-helium",
            aaSlug = "gemini-helium",
            accentHex = 0xFF38BDF8,
            tier = "Flash",
            statusNoteIt = "Nuovo · Sostituisce Hydrogen nell'app Gemini dal 18 Dic 2026",
            reasoningLevels = listOf(
                ReasoningEffortProfile("minimal", "Minimo", aaIndexV51 = 21.0, costPerTaskUsd = 0.15, tokensPerTaskK = 11.0, timePerTaskMinutes = 0.8, benchLeaderIndex = 55.1),
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 25.1, costPerTaskUsd = 0.21, tokensPerTaskK = 14.0, timePerTaskMinutes = 1.1, benchLeaderIndex = 60.1),
                ReasoningEffortProfile("medium", "Medio", aaIndexV51 = 39.9, costPerTaskUsd = 0.91, tokensPerTaskK = 44.0, timePerTaskMinutes = 3.0, benchLeaderIndex = 68.3),
                ReasoningEffortProfile("high", "Alto", isDefault = true, aaIndexV51 = 49.8, costPerTaskUsd = 2.28, tokensPerTaskK = 97.0, timePerTaskMinutes = 6.4, benchLeaderIndex = 75.2),
                ReasoningEffortProfile("xhigh", "Extra-Alto", isBest = true, aaIndexV51 = 54.8, costPerTaskUsd = 3.80, tokensPerTaskK = 166.0, timePerTaskMinutes = 11.3, benchLeaderIndex = 76.3)
            )
        ),
        AiModel(
            id = "gemini-4-hydrogen",
            name = "Gemini 4 Hydrogen",
            creator = "Google",
            family = "Gemini 4",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 65_536,
            inputPricePer1M = 1.50,
            outputPricePer1M = 7.50,
            outputTokensPerSec = 177.0,
            ttftSeconds = 0.60,
            scores = mapOf(
                "aa_intel" to 49.9,
                "vals_index" to 67.30,
                "lmarena" to 1490.0,
                "benchleader" to 76.3
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 1.50, 7.50, 177.0, 0.60, isOfficial = true, badge = "Free Tier"),
                ProviderEndpoint("Google Vertex AI", 1.50, 7.50, 170.0, 0.65, isOfficial = true),
                ProviderEndpoint("OpenRouter", 1.50, 7.50, 168.0, 0.78)
            ),
            bestForTag = "Top Efficiency ($2–$5/1M)",
            taglineIt = "Forte su Vals v2.3 (67.3%) e LMArena (1490 Elo) con scaling netto da 22.0 (low) a 49.9 (xhigh) su AA v5.1.",
            strengthsIt = listOf(
                "Top qualità/prezzo tra i top 10 BenchLeader ($3.00 blended) e 67.30% su Vals v2.3",
                "1490 Elo su LMArena Text e 177 tok/s con free tier API",
                "Scala in modo netto da low (22.0 AA) a high (46.8) e xhigh (49.9)"
            ),
            caveatsIt = listOf(
                "Sostituito da Gemini Helium nell'app Gemini, ma resta attivo su API",
                "A livello Low crolla a 22.0 su AA v5.1"
            ),
            openRouterId = "google/gemini-4-hydrogen",
            aaSlug = "gemini-4-hydrogen",
            accentHex = 0xFF0284C7,
            tier = "Flash",
            statusNoteIt = "Attivo su API (sostituito da Helium nell'app consumer)",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 22.0, costPerTaskUsd = 0.41, tokensPerTaskK = 16.0, timePerTaskMinutes = 1.5, benchLeaderIndex = 59.4),
                ReasoningEffortProfile("medium", "Medio", aaIndexV51 = 36.0, costPerTaskUsd = 0.90, tokensPerTaskK = 45.0, timePerTaskMinutes = 4.0, benchLeaderIndex = 70.3),
                ReasoningEffortProfile("high", "Alto", isDefault = true, aaIndexV51 = 46.8, costPerTaskUsd = 2.17, tokensPerTaskK = 96.0, timePerTaskMinutes = 8.5, benchLeaderIndex = 76.3),
                ReasoningEffortProfile("xhigh", "Extra-Alto", isBest = true, aaIndexV51 = 49.9, costPerTaskUsd = 3.61, tokensPerTaskK = 169.0, timePerTaskMinutes = 14.1, benchLeaderIndex = 73.9)
            )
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
                "aa_intel" to 53.8,
                "vals_index" to 65.00,
                "hle_diamond" to 64.0,
                "terminal_bench_science" to 67.6,
                "benchleader" to 75.7
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 2.00, 10.00, 158.0, 0.78, isOfficial = true, badge = "Best Value OpenAI"),
                ProviderEndpoint("Azure AI Foundry", 2.00, 10.00, 152.0, 0.86),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 154.0, 0.92)
            ),
            bestForTag = "Frontiera Pareto OpenAI ($2/$10)",
            taglineIt = "53.8 su AA v5.1 a soli $1.14/task a max (o 47.9 a $0.47 a medium) con listino $2/$10.",
            strengthsIt = listOf(
                "Occupa la frontiera Pareto AA v5.1: 53.8 a max per soli $1.14/task",
                "Già a medium raggiunge 47.9 AA v5.1 spendendo $0.47/task",
                "65.00% su Vals Index v2.3, 64.0% HLE-Diamond e 67.6% TB-Science"
            ),
            caveatsIt = listOf(
                "Distacco da GPT-6.3 Astra sui task scientifici più complessi"
            ),
            openRouterId = "openai/gpt-6.2-sol",
            aaSlug = "gpt-6-2-sol",
            accentHex = 0xFF059669,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 36.0, costPerTaskUsd = 0.22, tokensPerTaskK = 8.0, timePerTaskMinutes = 2.2, benchLeaderIndex = 67.2),
                ReasoningEffortProfile("medium", "Medio", isDefault = true, aaIndexV51 = 47.9, costPerTaskUsd = 0.47, tokensPerTaskK = 17.0, timePerTaskMinutes = 4.3, benchLeaderIndex = 75.4),
                ReasoningEffortProfile("high", "Alto", aaIndexV51 = 51.0, costPerTaskUsd = 0.65, tokensPerTaskK = 24.0, timePerTaskMinutes = 6.0, benchLeaderIndex = 75.7),
                ReasoningEffortProfile("xhigh", "Extra-Alto", aaIndexV51 = 52.0, costPerTaskUsd = 0.73, tokensPerTaskK = 28.0, timePerTaskMinutes = 7.1, benchLeaderIndex = 74.9),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 53.8, costPerTaskUsd = 1.14, tokensPerTaskK = 45.4, timePerTaskMinutes = 11.4, benchLeaderIndex = 75.5)
            )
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
                "aa_intel" to 52.0,
                "vals_index" to 69.67,
                "lmarena" to 1473.0,
                "swe_pro" to 81.3,
                "livebench_reasoning" to 91.6,
                "hle_diamond" to 53.3,
                "terminal_bench_science" to 53.3,
                "benchleader" to 74.3
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 3.00, 15.00, 126.0, 0.88, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 3.00, 15.00, 120.0, 0.95),
                ProviderEndpoint("Google Vertex AI", 3.00, 15.00, 124.0, 0.92),
                ProviderEndpoint("OpenRouter", 3.00, 15.00, 122.0, 1.02)
            ),
            bestForTag = "#4 Vals v2.3 & Top Agenti",
            taglineIt = "Balza al #4 su Vals Index v2.3 (69.67%) e 91.6% su LiveBench Reasoning.",
            strengthsIt = listOf(
                "#4 assoluto su Vals Index v2.3 (69.67%) davanti a Carbon e Opus 5.5",
                "91.6% su LiveBench 2.0 Reasoning e #1 nella categoria agenti su BenchLeader",
                "Enorme salto su AA v5.1 da low (23.0) a high (38.0), xhigh (46.0) e max (52.0)"
            ),
            caveatsIt = listOf(
                "A max è molto verboso ($12.25/task, 347K token medi per task)"
            ),
            openRouterId = "anthropic/claude-sonnet-5.5",
            aaSlug = "claude-sonnet-5-5",
            accentHex = 0xFFEA580C,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 23.0, costPerTaskUsd = 0.63, tokensPerTaskK = 27.0, timePerTaskMinutes = 3.4, benchLeaderIndex = 56.1),
                ReasoningEffortProfile("medium", "Medio", aaIndexV51 = 28.0, costPerTaskUsd = 0.94, tokensPerTaskK = 39.0, timePerTaskMinutes = 4.7, benchLeaderIndex = 58.4),
                ReasoningEffortProfile("high", "Alto", isDefault = true, aaIndexV51 = 38.0, costPerTaskUsd = 1.98, tokensPerTaskK = 73.0, timePerTaskMinutes = 8.7, benchLeaderIndex = 67.4),
                ReasoningEffortProfile("xhigh", "Extra-Alto", aaIndexV51 = 46.0, costPerTaskUsd = 4.96, tokensPerTaskK = 152.0, timePerTaskMinutes = 18.1, benchLeaderIndex = 68.9),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 52.0, costPerTaskUsd = 12.25, tokensPerTaskK = 347.0, timePerTaskMinutes = 38.0, benchLeaderIndex = 74.3)
            )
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
            inputPricePer1M = 2.00,
            outputPricePer1M = 10.00,
            outputTokensPerSec = 148.0,
            ttftSeconds = 0.80,
            scores = mapOf(
                "vals_index" to 62.55,
                "lmarena" to 1482.0,
                "benchleader" to 73.6
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 2.00, 10.00, 148.0, 0.80, isOfficial = true),
                ProviderEndpoint("Azure AI Foundry", 2.00, 10.00, 142.0, 0.88),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 144.0, 0.94)
            ),
            bestForTag = "Mid-tier Solido (1482 Elo)",
            taglineIt = "Precedente Sol molto equilibrato: 1482 Elo su LMArena e 62.55% su Vals v2.3.",
            strengthsIt = listOf(
                "1482 Elo su LMArena Text e 73.6 su BenchLeader",
                "Molto affidabile su instruction following"
            ),
            caveatsIt = listOf(
                "Allo stesso prezzo ($2/$10), GPT-6.2 Sol offre prestazioni superiori"
            ),
            openRouterId = "openai/gpt-6.1-sol",
            aaSlug = "gpt-6-1-sol",
            accentHex = 0xFF0D9488,
            tier = "Frontier"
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
            inputPricePer1M = 4.00,
            outputPricePer1M = 20.00,
            outputTokensPerSec = 158.0,
            ttftSeconds = 0.78,
            scores = mapOf(
                "aa_intel" to 46.0,
                "vals_index" to 63.27,
                "lmarena" to 1512.0,
                "hle_diamond" to 48.5,
                "terminal_bench_science" to 37.1,
                "benchleader" to 71.9
            ),
            providers = listOf(
                ProviderEndpoint("Meta AI API", 4.00, 20.00, 158.0, 0.78, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("AWS Bedrock", 4.00, 20.00, 150.0, 0.88),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 152.0, 0.92)
            ),
            bestForTag = "Top Chat & GDP.pdf v1.1",
            taglineIt = "1512 Elo su LMArena (Wonder max) e #2 su GDP.pdf v1.1 (50.0% all-pass).",
            strengthsIt = listOf(
                "#2 assoluto su GDP.pdf v1.1 (50.0%) e 63.27% su Vals Index v2.3",
                "46 su AA Intelligence Index v5.1"
            ),
            caveatsIt = listOf(
                "Listino elevato rispetto a Neon ($3/$15) e Helium ($1.50/$7.50)"
            ),
            openRouterId = "meta/muse-wonder-full",
            aaSlug = "muse-wonder-full",
            accentHex = 0xFF1D4ED8,
            tier = "Frontier"
        ),
        AiModel(
            id = "gemini-4-argon",
            name = "Gemini 4 Argon",
            creator = "Google",
            family = "Gemini 4",
            releaseDate = "Ott 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 4.00,
            outputPricePer1M = 20.00,
            outputTokensPerSec = 140.0,
            ttftSeconds = 0.70,
            scores = mapOf(
                "lmarena" to 1520.0,
                "benchleader" to 71.8
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 4.00, 20.00, 140.0, 0.70, isOfficial = true, badge = "Deprecato"),
                ProviderEndpoint("OpenRouter", 4.00, 20.00, 138.0, 0.80)
            ),
            bestForTag = "#2 LMArena Text (Deprecato)",
            taglineIt = "Primo Gemini 4 (1520 Elo LMArena). Dal 15 Dic 2026 le chiamate API vengono instradate a Carbon.",
            strengthsIt = listOf(
                "#2 su LMArena Text Elo con style control (1520 Elo)",
                "Buon instruction following su task reali"
            ),
            caveatsIt = listOf(
                "Deprecato: non più nell'app Gemini, dal 15 Dic 2026 ruota verso Gemini 4 Carbon",
                "Nessun punteggio ufficiale AA Index v5.1 (N/D)"
            ),
            openRouterId = "google/gemini-4-argon",
            aaSlug = "gemini-4-argon",
            accentHex = 0xFF60A5FA,
            tier = "Frontier",
            statusNoteIt = "Deprecato · API ruotata su Gemini 4 Carbon dal 15 Dic 2026"
        ),
        AiModel(
            id = "gpt-6-1-terra",
            name = "GPT-6.1 Terra",
            creator = "OpenAI",
            family = "GPT-6",
            releaseDate = "Ott 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 400_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 1.00,
            outputPricePer1M = 5.00,
            outputTokensPerSec = 175.0,
            ttftSeconds = 0.62,
            scores = mapOf(
                "aa_intel" to 47.0,
                "vals_index" to 59.84,
                "lmarena" to 1474.0,
                "hle_diamond" to 47.3,
                "terminal_bench_science" to 57.6,
                "benchleader" to 70.5
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 1.00, 5.00, 175.0, 0.62, isOfficial = true, badge = "Economico"),
                ProviderEndpoint("Azure AI Foundry", 1.00, 5.00, 168.0, 0.70),
                ProviderEndpoint("OpenRouter", 1.00, 5.00, 170.0, 0.75)
            ),
            bestForTag = "6 livelli di ragionamento ($2/M)",
            taglineIt = "47 su AA v5.1 con opzioni da Nessuno a Max e costo $0.08–$1.08 per task.",
            strengthsIt = listOf(
                "Ottimo controllo di spesa: 6 livelli da No Reasoning ($0.27) / Low ($0.08) fino a Max ($1.08)",
                "47 su AA v5.1, 59.84% su Vals Index v2.3 e 57.6% su TB-Science"
            ),
            caveatsIt = listOf(
                "Inferiore a Gemini Helium e Hydrogen sui benchmark agentici"
            ),
            openRouterId = "openai/gpt-6.1-terra",
            aaSlug = "gpt-6-1-terra",
            accentHex = 0xFF34D399,
            tier = "Flash",
            reasoningLevels = listOf(
                ReasoningEffortProfile("none", "Nessuno", aaIndexV51 = 28.0, costPerTaskUsd = 0.27, tokensPerTaskK = 12.0, timePerTaskMinutes = 3.7, benchLeaderIndex = 57.7),
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 25.0, costPerTaskUsd = 0.078, tokensPerTaskK = 6.0, timePerTaskMinutes = 1.8, benchLeaderIndex = 63.0),
                ReasoningEffortProfile("medium", "Medio", isDefault = true, aaIndexV51 = 34.0, costPerTaskUsd = 0.20, tokensPerTaskK = 14.0, timePerTaskMinutes = 4.5, benchLeaderIndex = 67.4),
                ReasoningEffortProfile("high", "Alto", aaIndexV51 = 38.0, costPerTaskUsd = 0.31, tokensPerTaskK = 20.0, timePerTaskMinutes = 6.4, benchLeaderIndex = 68.5),
                ReasoningEffortProfile("xhigh", "Extra-Alto", aaIndexV51 = 41.0, costPerTaskUsd = 0.46, tokensPerTaskK = 30.0, timePerTaskMinutes = 9.5, benchLeaderIndex = 67.3),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 47.0, costPerTaskUsd = 1.08, tokensPerTaskK = 66.4, timePerTaskMinutes = 20.8, benchLeaderIndex = 70.5)
            )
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
            inputPricePer1M = 2.00,
            outputPricePer1M = 10.00,
            outputTokensPerSec = 152.0,
            ttftSeconds = 0.74,
            scores = mapOf(
                "aa_intel" to 43.1,
                "vals_index" to 61.15,
                "lmarena" to 1483.0,
                "terminal_bench" to 68.2,
                "hle_diamond" to 37.3,
                "terminal_bench_science" to 34.3,
                "benchleader" to 69.8
            ),
            providers = listOf(
                ProviderEndpoint("Moonshot API", 2.00, 10.00, 145.0, 0.78, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("Groq", 2.10, 10.00, 295.0, 0.36, badge = "295 tok/s"),
                ProviderEndpoint("Fireworks AI", 2.00, 10.00, 175.0, 0.62, badge = "US Hosted"),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 152.0, 0.74)
            ),
            bestForTag = "#1 Open Weights & Terminal-Bench",
            taglineIt = "Campione open-weights assoluto su AA v5.1 (43.1), BenchLeader (69.8), Terminal-Bench 4.1 (68.2%) e GDP.pdf (50.6%).",
            strengthsIt = listOf(
                "#1 open-weights su AA v5.1 (43.1) e BenchLeader Index v1.9 (69.8)",
                "#1 assoluto su Terminal-Bench 4.1 AA (68.2%) e GDP.pdf v1.1 (50.6%)",
                "61.15% su Vals Index v2.3 e 1483 Elo su LMArena"
            ),
            caveatsIt = listOf(
                "Licenza con restrizioni commerciali; solo testo",
                "Divario ancora ampio su FrontierPhysics (5.0% vs 35.2% Astra)"
            ),
            openRouterId = "moonshotai/kimi-k3.1-pro",
            aaSlug = "kimi-k3-1-pro",
            accentHex = 0xFF8B5CF6,
            tier = "Open"
        ),
        AiModel(
            id = "qwen4-max",
            name = "Qwen4 Max",
            creator = "Alibaba",
            family = "Qwen4",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 1.50,
            outputPricePer1M = 4.50,
            outputTokensPerSec = 95.0,
            ttftSeconds = 0.90,
            scores = mapOf(
                "aa_intel" to 39.0,
                "livebench_reasoning" to 92.2,
                "hle_diamond" to 44.9,
                "terminal_bench_science" to 23.3,
                "benchleader" to 69.3
            ),
            providers = listOf(
                ProviderEndpoint("Alibaba Cloud", 1.50, 4.50, 95.0, 0.90, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("OpenRouter", 1.43, 4.28, 92.0, 1.02, badge = "-5% OpenRouter")
            ),
            bestForTag = "#1 LB Reasoning (92.2%)",
            taglineIt = "Flagship Alibaba da 1M contesto: #1 pari merito su LiveBench Reasoning (92.2%) a $1.50/$4.50.",
            strengthsIt = listOf(
                "#1 pari merito con Claude Opus 5.5 su LiveBench 2.0 Reasoning (92.2%)",
                "Multimodale (testo, immagini, video) con 1M contesto e prezzo competitivo ($1.50/$4.50)"
            ),
            caveatsIt = listOf(
                "Proprietario (non open-weights); 39 su AA v5.1"
            ),
            openRouterId = "qwen/qwen4-max",
            aaSlug = "qwen4-max",
            accentHex = 0xFF7C3AED,
            tier = "Frontier"
        ),
        AiModel(
            id = "gemini-3-8-flash",
            name = "Gemini 3.8 Flash",
            creator = "Google",
            family = "Gemini 3",
            releaseDate = "Set 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 65_536,
            inputPricePer1M = 0.75,
            outputPricePer1M = 3.75,
            outputTokensPerSec = 114.0,
            ttftSeconds = 0.52,
            scores = mapOf(
                "aa_intel" to 31.0,
                "vals_index" to 53.50,
                "lmarena" to 1498.0,
                "benchleader" to 67.7
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 0.75, 3.75, 114.0, 0.52, isOfficial = true, badge = "Intro fino 31 Dic"),
                ProviderEndpoint("Google Vertex AI", 0.75, 3.75, 110.0, 0.56, isOfficial = true),
                ProviderEndpoint("OpenRouter", 0.75, 3.75, 112.0, 0.65)
            ),
            bestForTag = "Top Gemini Flash (1498 Elo)",
            taglineIt = "Il miglior Flash della serie Gemini 3: 1498 Elo su LMArena, 1M contesto e $0.75/$3.75.",
            strengthsIt = listOf(
                "Sorprendente 1498 Elo su LMArena Text (meglio di molti frontier!)",
                "Eccellente su long-context e citation grounding a $0.75/$3.75",
                "Supporta 3 livelli di ragionamento: low, medium (default), high"
            ),
            caveatsIt = listOf(
                "Tariffa promo fino al 31 Dic 2026 (poi raddoppia); valuta Gemini Helium ($1.50/$7.50) per agenti complessi",
                "Punteggio AA v5.0.2 di 31 (ancora in aggiornamento a v5.1)"
            ),
            openRouterId = "google/gemini-3.8-flash",
            aaSlug = "gemini-3-8-flash",
            accentHex = 0xFF0EA5E9,
            tier = "Flash",
            statusNoteIt = "Prezzo promo $0.75/$3.75 valido fino al 31 Dic 2026",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso"),
                ReasoningEffortProfile("medium", "Medio", isDefault = true),
                ReasoningEffortProfile("high", "Alto", isBest = true, benchLeaderIndex = 67.7)
            )
        ),
        AiModel(
            id = "deepseek-v4-1-flash",
            name = "DeepSeek V4.1 Flash 1214",
            creator = "DeepSeek",
            family = "DeepSeek V4",
            releaseDate = "14 Dic 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = false,
            contextWindowTokens = 160_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 0.44,
            outputPricePer1M = 1.32,
            outputTokensPerSec = 233.0,
            ttftSeconds = 0.62,
            scores = mapOf(
                "aa_intel" to 38.0,
                "vals_index" to 61.46,
                "lmarena" to 1474.0,
                "hle_diamond" to 33.1,
                "terminal_bench_science" to 30.5,
                "benchleader" to 65.5
            ),
            providers = listOf(
                ProviderEndpoint("DeepSeek Direct", 0.44, 1.32, 233.0, 0.62, isOfficial = true, badge = "Budget King"),
                ProviderEndpoint("Fireworks AI", 0.50, 1.50, 240.0, 0.52, badge = "US / Veloce"),
                ProviderEndpoint("OpenRouter", 0.44, 1.32, 195.0, 0.66)
            ),
            bestForTag = "#1 Open Weights Permissivo",
            taglineIt = "Aggiornamento 14 Dic 2026: 61.46% Vals v2.3, 38 AA v5.1 e 233 tok/s a $0.44/$1.32.",
            strengthsIt = listOf(
                "#1 open-weights con licenza permissiva su AA v5.1 (38 a max, 36 a high)",
                "61.46% su Vals Index v2.3 a soli $0.87 per test",
                "Velocissimo (233 tok/s medi su AA)"
            ),
            caveatsIt = listOf(
                "Molto verboso a max (235K token/task)"
            ),
            openRouterId = "deepseek/deepseek-v4.1-flash-1214",
            aaSlug = "deepseek-v4-1-flash-1214",
            accentHex = 0xFF6366F1,
            tier = "Flash",
            isCheckpoint = true,
            reasoningLevels = listOf(
                ReasoningEffortProfile("high", "Alto", isDefault = true, aaIndexV51 = 36.0, costPerTaskUsd = 0.96),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 38.0, costPerTaskUsd = 0.97, tokensPerTaskK = 235.0, timePerTaskMinutes = 16.4, benchLeaderIndex = 65.5)
            )
        ),
        AiModel(
            id = "deepseek-v4-1-flash-1017",
            name = "DeepSeek V4.1 Flash 1017",
            creator = "DeepSeek",
            family = "DeepSeek V4",
            releaseDate = "17 Ott 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = false,
            contextWindowTokens = 160_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 0.44,
            outputPricePer1M = 1.32,
            outputTokensPerSec = 215.0,
            ttftSeconds = 0.65,
            scores = mapOf(
                "aa_intel" to 31.0,
                "vals_index" to 59.70
            ),
            providers = listOf(
                ProviderEndpoint("DeepSeek Direct", 0.44, 1.32, 215.0, 0.65, isOfficial = true, badge = "Checkpoint 1017"),
                ProviderEndpoint("OpenRouter", 0.44, 1.32, 195.0, 0.68)
            ),
            bestForTag = "Checkpoint Precedente (AA 31 · Vals 59.7%)",
            taglineIt = "Checkpoint precedente al 1214: 31 su AA v5.1 e 59.70% su Vals Index v2.3 ($0.66/test).",
            strengthsIt = listOf(
                "Ottimo per confronti di regressione rispetto al nuovo checkpoint 1214 (31 vs 38 AA v5.1; 59.70% vs 61.46% Vals)"
            ),
            caveatsIt = listOf(
                "Superato nettamente dal checkpoint DeepSeek V4.1 Flash 1214 (+7 pt AA v5.1, +1.76 pt Vals)"
            ),
            openRouterId = "deepseek/deepseek-v4.1-flash-1017",
            aaSlug = "deepseek-v4-1-flash-1017",
            accentHex = 0xFF818CF8,
            tier = "Flash",
            isCheckpoint = true,
            statusNoteIt = "Checkpoint 1017 · Superato dal checkpoint 1214"
        ),
        AiModel(
            id = "mistral-5-flash",
            name = "Mistral 5 Flash",
            creator = "Mistral AI",
            family = "Mistral 5",
            releaseDate = "17 Dic 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 64_000,
            inputPricePer1M = 0.21,
            outputPricePer1M = 0.60,
            outputTokensPerSec = 214.0,
            ttftSeconds = 0.48,
            scores = mapOf(
                "aa_intel" to 37.0,
                "hle_diamond" to 32.7,
                "terminal_bench_science" to 22.9,
                "benchleader" to 64.5
            ),
            providers = listOf(
                ProviderEndpoint("Mistral API", 0.21, 0.60, 214.0, 0.48, isOfficial = true, badge = "Open Preview"),
                ProviderEndpoint("Mistral EU", 0.23, 0.66, 205.0, 0.52, badge = "EU Data"),
                ProviderEndpoint("OpenRouter", 0.21, 0.60, 210.0, 0.58)
            ),
            bestForTag = "Top Open EU & Coding Flash",
            taglineIt = "Lanciato il 17 Dic 2026: 37 AA v5.1, #3 GDP.pdf v1.1 (47.8%) e 1M contesto a $0.21/$0.60.",
            strengthsIt = listOf(
                "#1 modello open-weights fuori dalla Cina su AA v5.1 (37)",
                "3° assoluto su GDP.pdf v1.1 (47.8%) e 5° su AutomationBench 1.5 (79.3%)",
                "Prezzo incredibile ($0.21/$0.60) e 214 tok/s con opzione EU"
            ),
            caveatsIt = listOf(
                "Appena rilasciato in preview: Vals Index e LMArena non ancora pubblicati (N/D)"
            ),
            openRouterId = "mistralai/mistral-5-flash",
            aaSlug = "mistral-5-0-flash",
            accentHex = 0xFFF97316,
            tier = "Flash",
            statusNoteIt = "Preview · 3 livelli di ragionamento (low, high, max)",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso"),
                ReasoningEffortProfile("high", "Alto", isDefault = true),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 37.0, costPerTaskUsd = 0.99, tokensPerTaskK = 135.0, timePerTaskMinutes = 12.0, benchLeaderIndex = 64.5)
            )
        ),
        AiModel(
            id = "glm-5-3-flash",
            name = "GLM-5.3 Flash",
            creator = "Z.AI",
            family = "GLM-5",
            releaseDate = "Ago 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_048_576,
            maxOutputTokens = 32_000,
            inputPricePer1M = 0.15,
            outputPricePer1M = 0.50,
            outputTokensPerSec = 117.0,
            ttftSeconds = 0.65,
            scores = mapOf(
                "vals_index" to 49.57,
                "lmarena" to 1476.0,
                "benchleader" to 64.5
            ),
            providers = listOf(
                ProviderEndpoint("Z.AI API", 0.15, 0.50, 117.0, 0.65, isOfficial = true, badge = "Ultra-Low Cost"),
                ProviderEndpoint("OpenRouter", 0.04, 0.18, 125.0, 0.72, badge = "34 provider")
            ),
            bestForTag = "Best Under $0.50/M (BenchLeader)",
            taglineIt = "Campione di convenienza sotto $0.50/M: 1476 Elo LMArena, 1M contesto e open weights.",
            strengthsIt = listOf(
                "#1 qualità/prezzo nella fascia sotto $0.50/1M su BenchLeader (64.5)",
                "1476 Elo su LMArena Text e disponibile su 34 provider via OpenRouter"
            ),
            caveatsIt = listOf(
                "Non valutato su AA Intelligence Index v5.1 (N/D)"
            ),
            openRouterId = "z-ai/glm-5.3-flash",
            aaSlug = "glm-5-3-flash",
            accentHex = 0xFF14B8A6,
            tier = "Flash"
        ),
        AiModel(
            id = "claude-haiku-5-5",
            name = "Claude Haiku 5.5",
            creator = "Anthropic",
            family = "Claude 5",
            releaseDate = "Nov 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 200_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 0.10,
            outputPricePer1M = 0.50,
            outputTokensPerSec = 268.0,
            ttftSeconds = 0.34,
            scores = mapOf(
                "aa_intel" to 34.0,
                "vals_index" to 57.18,
                "hle_diamond" to 29.6,
                "terminal_bench_science" to 20.0,
                "benchleader" to 63.7
            ),
            providers = listOf(
                ProviderEndpoint("Anthropic API", 0.10, 0.50, 268.0, 0.34, isOfficial = true, badge = "0.34s TTFT"),
                ProviderEndpoint("AWS Bedrock", 0.10, 0.50, 260.0, 0.39),
                ProviderEndpoint("Google Vertex AI", 0.10, 0.50, 262.0, 0.38),
                ProviderEndpoint("OpenRouter", 0.10, 0.50, 260.0, 0.44)
            ),
            bestForTag = "Latenza Minima & 5 Livelli Thinking",
            taglineIt = "34 su AA v5.1 e 57.18% Vals v2.3 a $0.10/$0.50 con primo token in 340 ms.",
            strengthsIt = listOf(
                "5 livelli di ragionamento AA v5.1 da low (17, $0.18/task) a max (34, $2.28/task)",
                "57.18% su Vals Index v2.3 nonostante il micro-prezzo $0.10/$0.50"
            ),
            caveatsIt = listOf(
                "A max è molto verboso (281K token per task!)"
            ),
            openRouterId = "anthropic/claude-haiku-5.5",
            aaSlug = "claude-haiku-5-5",
            accentHex = 0xFFF59E0B,
            tier = "Flash",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 17.0, costPerTaskUsd = 0.18, tokensPerTaskK = 40.0, timePerTaskMinutes = 2.9, benchLeaderIndex = 53.0),
                ReasoningEffortProfile("medium", "Medio", isDefault = true, aaIndexV51 = 22.0, costPerTaskUsd = 0.46, tokensPerTaskK = 70.0, timePerTaskMinutes = 5.1, benchLeaderIndex = 55.5),
                ReasoningEffortProfile("high", "Alto", aaIndexV51 = 26.0, costPerTaskUsd = 0.84, tokensPerTaskK = 109.0, timePerTaskMinutes = 7.9, benchLeaderIndex = 60.3),
                ReasoningEffortProfile("xhigh", "Extra-Alto", aaIndexV51 = 31.0, costPerTaskUsd = 1.33, tokensPerTaskK = 164.0, timePerTaskMinutes = 12.0, benchLeaderIndex = 62.3),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 34.0, costPerTaskUsd = 2.28, tokensPerTaskK = 281.0, timePerTaskMinutes = 18.2, benchLeaderIndex = 63.7)
            )
        ),
        AiModel(
            id = "muse-ember-1-1",
            name = "Muse Ember 1.1",
            creator = "Meta",
            family = "Muse",
            releaseDate = "8 Dic 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 128_000,
            maxOutputTokens = 16_000,
            inputPricePer1M = 0.08,
            outputPricePer1M = 0.28,
            outputTokensPerSec = 245.0,
            ttftSeconds = 0.26,
            scores = mapOf(
                "aa_intel" to 37.0,
                "vals_index" to 61.72,
                "hle_diamond" to 29.0,
                "terminal_bench_science" to 27.1,
                "benchleader" to 63.1
            ),
            providers = listOf(
                ProviderEndpoint("Cerebras", 0.12, 0.36, 920.0, 0.18, badge = "920 tok/s!"),
                ProviderEndpoint("Groq", 0.10, 0.32, 540.0, 0.22, badge = "540 tok/s"),
                ProviderEndpoint("Together AI", 0.08, 0.28, 245.0, 0.26, badge = "Più economico"),
                ProviderEndpoint("OpenRouter", 0.08, 0.28, 240.0, 0.30)
            ),
            bestForTag = "Re Costo/Task ($0.09 AA)",
            taglineIt = "Incredibile 37 AA v5.1 e 61.72% Vals v2.3 a soli $0.09 per task benchmark!",
            strengthsIt = listOf(
                "Sulla frontiera di Pareto AA v5.1: 37 punti a soli $0.09 per task",
                "61.72% su Vals Index v2.3 ($0.14 per test!) battendo modelli 10x più cari",
                "Velocissimo: 245 tok/s medi, fino a 920 tok/s su Cerebras"
            ),
            caveatsIt = listOf(
                "Contesto limitato a 128K token"
            ),
            openRouterId = "meta/muse-ember-1.1",
            aaSlug = "muse-ember-1-1",
            accentHex = 0xFF06B6D4,
            tier = "Flash"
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
                "aa_intel" to 43.0,
                "vals_index" to 61.90,
                "hle_diamond" to 43.7,
                "terminal_bench_science" to 43.3
            ),
            providers = listOf(
                ProviderEndpoint("MiniMax API", 0.80, 3.10, 145.0, 0.82, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("DeepInfra", 0.75, 2.90, 152.0, 0.80, badge = "Conveniente"),
                ProviderEndpoint("OpenRouter", 0.80, 3.10, 140.0, 0.94)
            ),
            bestForTag = "Top Open AA v5.1 (43 pts)",
            taglineIt = "Pari a Kimi K3.1 Pro su AA v5.1 (43) e 61.90% su Vals Index v2.3 a $0.80/$3.10.",
            strengthsIt = listOf(
                "43 su AA Intelligence Index v5.1 (pari al #1 open-weights Kimi K3.1 Pro)",
                "61.90% verificato su Vals Index v2.3, 43.7% HLE-Diamond e 43.3% TB-Science"
            ),
            caveatsIt = listOf(
                "Non ancora valutato su LMArena Text (N/D)"
            ),
            openRouterId = "minimax/minimax-m4",
            aaSlug = "minimax-m4",
            accentHex = 0xFFEC4899,
            tier = "Open"
        ),
        AiModel(
            id = "gemini-3-6-flash",
            name = "Gemini 3.6 Flash",
            creator = "Google",
            family = "Gemini 3",
            releaseDate = "Lug 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 65_536,
            inputPricePer1M = 0.75,
            outputPricePer1M = 3.75,
            outputTokensPerSec = 157.0,
            ttftSeconds = 0.45,
            scores = mapOf(
                "lmarena" to 1483.0,
                "benchleader" to 63.7
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 0.75, 3.75, 157.0, 0.45, isOfficial = true, badge = "Intro fino 31 Dic"),
                ProviderEndpoint("Google Vertex AI", 0.75, 3.75, 148.0, 0.48, isOfficial = true),
                ProviderEndpoint("OpenRouter", 0.75, 3.75, 145.0, 0.56)
            ),
            bestForTag = "Gemini Flash Bilanciato",
            taglineIt = "Stesso prezzo promo di 3.8 Flash ($0.75/$3.75), 1483 Elo LMArena e 4 livelli thinking.",
            strengthsIt = listOf(
                "1483 Elo su LMArena Text con 1M token di contesto",
                "Livelli minimal, low, medium (default), high; riceve anche le chiamate di Gemini 3.5 Flash"
            ),
            caveatsIt = listOf(
                "Gemini 3.8 Flash costa uguale ($0.75/$3.75) ma ottiene punteggi più alti",
                "Non valutato pubblicamente su AA v5.1 e Vals v2.3 (N/D)"
            ),
            openRouterId = "google/gemini-3.6-flash",
            aaSlug = "gemini-3-6-flash",
            accentHex = 0xFF38BDF8,
            tier = "Flash",
            reasoningLevels = listOf(
                ReasoningEffortProfile("minimal", "Minimo"),
                ReasoningEffortProfile("low", "Basso"),
                ReasoningEffortProfile("medium", "Medio", isDefault = true),
                ReasoningEffortProfile("high", "Alto", isBest = true)
            )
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
                "aa_intel" to 34.0,
                "hle_diamond" to 23.2,
                "terminal_bench_science" to 11.4,
                "benchleader" to 61.6
            ),
            providers = listOf(
                ProviderEndpoint("xAI API", 2.00, 10.00, 138.0, 0.95, isOfficial = true, badge = "Ufficiale"),
                ProviderEndpoint("OpenRouter", 2.00, 10.00, 134.0, 1.08)
            ),
            bestForTag = "GDP.pdf v1.1 (45.2%)",
            taglineIt = "34 su AA v5.1 (xhigh), 33 (high) e 28 (low). Forte su GDP.pdf v1.1 (45.2%).",
            strengthsIt = listOf(
                "45.2% su GDP.pdf v1.1 (top 6 assoluto)",
                "3 livelli AA v5.1 misurati: low (28), high (33), xhigh (34)"
            ),
            caveatsIt = listOf(
                "Passare da high ($11.31, 33 AA) a xhigh ($14.89, 34 AA) costa +32% per solo +1 pt AA",
                "Non ancora valutato su Vals Index v2.3 e LMArena Text (N/D)"
            ),
            openRouterId = "x-ai/grok-4.7",
            aaSlug = "grok-4-7",
            accentHex = 0xFF64748B,
            tier = "Frontier",
            reasoningLevels = listOf(
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 28.0, costPerTaskUsd = 4.28, tokensPerTaskK = 49.0, timePerTaskMinutes = 10.0, benchLeaderIndex = 61.2),
                ReasoningEffortProfile("high", "Alto", isDefault = true, aaIndexV51 = 33.0, costPerTaskUsd = 11.31, timePerTaskMinutes = 19.4),
                ReasoningEffortProfile("xhigh", "Extra-Alto", isBest = true, aaIndexV51 = 34.0, costPerTaskUsd = 14.89, tokensPerTaskK = 119.0, timePerTaskMinutes = 23.2, benchLeaderIndex = 61.6)
            )
        ),
        AiModel(
            id = "gemini-3-1-pro",
            name = "Gemini 3.1 Pro",
            creator = "Google",
            family = "Gemini 3",
            releaseDate = "2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 65_536,
            inputPricePer1M = 2.00,
            outputPricePer1M = 12.00,
            outputTokensPerSec = 95.0,
            ttftSeconds = 0.90,
            scores = mapOf(
                "lmarena" to 1487.0
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 2.00, 12.00, 95.0, 0.90, isOfficial = true),
                ProviderEndpoint("Google Vertex AI", 2.00, 12.00, 92.0, 0.95, isOfficial = true),
                ProviderEndpoint("OpenRouter", 2.00, 12.00, 90.0, 1.05)
            ),
            bestForTag = "Legacy Pro · 1487 Elo",
            taglineIt = "Top della serie Gemini 3.x Pro con 1487 Elo su LMArena, superato dalla serie Gemini 4.",
            strengthsIt = listOf(
                "1487 Elo su LMArena Text e contesto 1M multimodale"
            ),
            caveatsIt = listOf(
                "Oltre 200K token raddoppia a $4/$18; Helium ($1.50/$7.50) e Neon ($3/$15) offrono di più",
                "Nessun punteggio AA Index v5.1 / Vals v2.3 pubblico (N/D)"
            ),
            openRouterId = "google/gemini-3.1-pro",
            aaSlug = "gemini-3-1-pro",
            accentHex = 0xFF1D4ED8,
            tier = "Frontier"
        ),
        AiModel(
            id = "gemini-3-5-flash",
            name = "Gemini 3.5 Flash",
            creator = "Google",
            family = "Gemini 3",
            releaseDate = "2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 65_536,
            inputPricePer1M = 0.75,
            outputPricePer1M = 3.75,
            outputTokensPerSec = 171.0,
            ttftSeconds = 0.42,
            scores = mapOf(
                "lmarena" to 1478.0,
                "benchleader" to 61.2
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 0.75, 3.75, 171.0, 0.42, isOfficial = true, badge = "Instradato a 3.6"),
                ProviderEndpoint("OpenRouter", 0.75, 3.75, 165.0, 0.50)
            ),
            bestForTag = "Gemini 3 Flash (Instradato)",
            taglineIt = "1478 Elo LMArena e ~1.5x più veloce di 3.8 Flash. L'ID API ruota su Gemini 3.6 Flash.",
            strengthsIt = listOf(
                "1478 Elo su LMArena Text e alta velocità (1.5x vs 3.8 Flash)"
            ),
            caveatsIt = listOf(
                "ID deprecato su Google AI Studio: le chiamate vanno a gemini-3.6-flash"
            ),
            openRouterId = "google/gemini-3.5-flash",
            accentHex = 0xFF67E8F9,
            tier = "Flash",
            statusNoteIt = "Instradato automaticamente a gemini-3.6-flash"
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
                "aa_intel" to 24.0,
                "hle_diamond" to 22.2,
                "terminal_bench_science" to 8.6,
                "benchleader" to 59.6
            ),
            providers = listOf(
                ProviderEndpoint("OpenAI API", 0.10, 0.50, 290.0, 0.36, isOfficial = true, badge = "Ultra-Low Cost"),
                ProviderEndpoint("Azure AI Foundry", 0.10, 0.50, 280.0, 0.42),
                ProviderEndpoint("OpenRouter", 0.10, 0.50, 285.0, 0.46)
            ),
            bestForTag = "Micro-Costo & 6 Livelli Thinking",
            taglineIt = "Solo $0.10/$0.50 e fino a $0.27/task a max (24 AA v5.1) con 290 tok/s per altissimo volume.",
            strengthsIt = listOf(
                "Ultra-economico: $0.052/task a medium (16 AA), $0.27/task a max (24 AA)",
                "290 tok/s e 0.36s TTFT"
            ),
            caveatsIt = listOf(
                "24 su AA v5.1: dietro Claude Haiku 5.5 (34) e Muse Ember 1.1 (37) nella stessa fascia prezzo"
            ),
            openRouterId = "openai/gpt-6-luna",
            aaSlug = "gpt-6-luna",
            accentHex = 0xFF22C55E,
            tier = "Flash-Lite",
            reasoningLevels = listOf(
                ReasoningEffortProfile("none", "Nessuno", aaIndexV51 = 9.0, costPerTaskUsd = 0.16, tokensPerTaskK = 14.0, timePerTaskMinutes = 2.2, benchLeaderIndex = 43.9),
                ReasoningEffortProfile("low", "Basso", aaIndexV51 = 9.0, costPerTaskUsd = 0.005, tokensPerTaskK = 4.0, timePerTaskMinutes = 0.5, benchLeaderIndex = 51.0),
                ReasoningEffortProfile("medium", "Medio", isDefault = true, aaIndexV51 = 16.0, costPerTaskUsd = 0.052, tokensPerTaskK = 24.0, timePerTaskMinutes = 3.2, benchLeaderIndex = 55.4),
                ReasoningEffortProfile("high", "Alto", aaIndexV51 = 19.0, costPerTaskUsd = 0.11, tokensPerTaskK = 41.0, timePerTaskMinutes = 5.3, benchLeaderIndex = 56.5),
                ReasoningEffortProfile("xhigh", "Extra-Alto", aaIndexV51 = 21.0, costPerTaskUsd = 0.16, tokensPerTaskK = 53.0, timePerTaskMinutes = 6.8, benchLeaderIndex = 57.8),
                ReasoningEffortProfile("max", "Max", isBest = true, aaIndexV51 = 24.0, costPerTaskUsd = 0.27, tokensPerTaskK = 89.5, timePerTaskMinutes = 10.8, benchLeaderIndex = 59.6)
            )
        ),
        AiModel(
            id = "glm-5-4",
            name = "GLM-5.4",
            creator = "Z.AI",
            family = "GLM-5",
            releaseDate = "Nov 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 200_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 1.40,
            outputPricePer1M = 4.40,
            outputTokensPerSec = 135.0,
            ttftSeconds = 0.85,
            scores = mapOf(
                "aa_intel" to 37.0,
                "vals_index" to 56.09,
                "hle_diamond" to 36.9,
                "terminal_bench_science" to 24.8
            ),
            providers = listOf(
                ProviderEndpoint("Z.AI API", 1.40, 4.40, 135.0, 0.85, isOfficial = true),
                ProviderEndpoint("DeepInfra", 1.25, 4.00, 148.0, 0.80),
                ProviderEndpoint("OpenRouter", 1.40, 4.40, 130.0, 0.96)
            ),
            bestForTag = "Open Weights Multimodale",
            taglineIt = "37 su AA v5.1 e 56.09% verificato su Vals Index v2.3 a $1.40/$4.40.",
            strengthsIt = listOf(
                "Punteggio solido AA v5.1 (37) e GDP.pdf v1.1 (42.8%)",
                "Multimodale open-weights"
            ),
            caveatsIt = listOf(
                "Più caro di Mistral 5 Flash ($0.21/$0.60) e DeepSeek V4.1 Flash ($0.44/$1.32)"
            ),
            openRouterId = "z-ai/glm-5.4",
            aaSlug = "glm-5-4",
            accentHex = 0xFF0F766E,
            tier = "Open"
        ),
        AiModel(
            id = "gemini-3-5-flash-lite",
            name = "Gemini 3.5 Flash-Lite",
            creator = "Google",
            family = "Gemini 3",
            releaseDate = "Lug 2026",
            openWeights = false,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 1_000_000,
            maxOutputTokens = 65_536,
            inputPricePer1M = 0.30,
            outputPricePer1M = 2.50,
            outputTokensPerSec = 155.0,
            ttftSeconds = 0.38,
            scores = mapOf(
                "benchleader" to 55.2
            ),
            providers = listOf(
                ProviderEndpoint("Google AI Studio", 0.30, 2.50, 155.0, 0.38, isOfficial = true, badge = "Flash-Lite"),
                ProviderEndpoint("Google Vertex AI", 0.30, 2.50, 139.0, 0.42, isOfficial = true),
                ProviderEndpoint("OpenRouter", 0.30, 2.50, 155.0, 0.45)
            ),
            bestForTag = "Google Flash Ultra-Leggero",
            taglineIt = "Il più economico Gemini 3 con 1M contesto ($0.30/$2.50), ideale per estrazione, immagini e PDF.",
            strengthsIt = listOf(
                "Finestra da 1M token multimodale a $0.30 input / $2.50 output",
                "Ottima velocità (155 tok/s su OpenRouter) e cache a $0.03/1M"
            ),
            caveatsIt = listOf(
                "Non pensato per coding agentico o matematica avanzata; AA v5.1 / Vals v2.3 non pubblicati (N/D)"
            ),
            openRouterId = "google/gemini-3.5-flash-lite",
            aaSlug = "gemini-3-5-flash-lite",
            accentHex = 0xFF22D3EE,
            tier = "Flash-Lite"
        ),
        AiModel(
            id = "mistral-large-4",
            name = "Mistral Large 4",
            creator = "Mistral AI",
            family = "Mistral 4",
            releaseDate = "Ott 2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 256_000,
            maxOutputTokens = 32_000,
            inputPricePer1M = 2.00,
            outputPricePer1M = 6.00,
            outputTokensPerSec = 98.0,
            ttftSeconds = 0.85,
            scores = mapOf(
                "aa_intel" to 24.0,
                "vals_index" to 54.58
            ),
            providers = listOf(
                ProviderEndpoint("Mistral API", 2.00, 6.00, 98.0, 0.85, isOfficial = true),
                ProviderEndpoint("OpenRouter", 2.00, 6.00, 94.0, 0.95)
            ),
            bestForTag = "Enterprise EU (Legacy)",
            taglineIt = "54.58% su Vals Index v2.3, superato dal nuovo Mistral 5 Flash a 1/10 del prezzo.",
            strengthsIt = listOf(
                "Open weights e 54.58% su Vals Index v2.3"
            ),
            caveatsIt = listOf(
                "Il nuovo Mistral 5 Flash costa 10x meno ($0.21/$0.60) e lo supera su AA v5.1 (37 vs 24)"
            ),
            openRouterId = "mistralai/mistral-large-4",
            aaSlug = "mistral-large-4",
            accentHex = 0xFFFB923C,
            tier = "Open"
        ),
        AiModel(
            id = "gemma-4-31b",
            name = "Gemma 4 31B",
            creator = "Google",
            family = "Gemma 4",
            releaseDate = "2026",
            openWeights = true,
            reasoningCapable = true,
            multimodal = true,
            contextWindowTokens = 256_000,
            maxOutputTokens = 16_000,
            inputPricePer1M = 0.175,
            outputPricePer1M = 0.40,
            outputTokensPerSec = 92.0,
            ttftSeconds = 0.45,
            scores = mapOf(
                "lmarena" to 1452.0,
                "benchleader" to 58.0
            ),
            providers = listOf(
                ProviderEndpoint("DeepInfra", 0.175, 0.40, 92.0, 0.45, badge = "Self-hostable"),
                ProviderEndpoint("OpenRouter", 0.175, 0.40, 92.0, 0.48, badge = "23 provider")
            ),
            bestForTag = "Top Open Weights Google",
            taglineIt = "58.0 su BenchLeader e 1452 Elo su LMArena: il miglior open-weights Google ($0.18/$0.40).",
            strengthsIt = listOf(
                "Totalmente open-weights con contesto 256K e modalità reasoning opzionale",
                "58.0 su BenchLeader Index e 23 provider API via OpenRouter"
            ),
            caveatsIt = listOf(
                "Lontano dai modelli Gemini 4 / Flash; non testato su AA v5.1 o Vals v2.3 (N/D)"
            ),
            openRouterId = "google/gemma-4-31b-it",
            accentHex = 0xFF3B82F6,
            tier = "Open",
            reasoningLevels = listOf(
                ReasoningEffortProfile("none", "Nessuno", benchLeaderIndex = 49.0),
                ReasoningEffortProfile("high", "Thinking", isDefault = true, isBest = true, benchLeaderIndex = 58.0)
            )
        )
    )

    val popularMatchups: List<Pair<String, String>> = listOf(
        "claude-opus-5-6" to "gpt-6-3-astra",
        "claude-opus-5-6" to "claude-sonnet-5-6",
        "claude-fable-5-2" to "gemini-4-neon",
        "gemini-4-neon" to "gemini-4-carbon",
        "gemini-helium" to "gemini-4-hydrogen",
        "deepseek-v4-1-flash" to "kimi-k3-1-pro"
    )
}
