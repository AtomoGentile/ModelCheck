# ModelCheck

**ModelCheck** è un'app Android nativa (**Kotlin + Jetpack Compose + Material 3 / Material You**) progettata per dispositivi Android di fascia alta (display 120Hz, Dynamic Color, edge-to-edge) che aggrega i principali valutatori AI in un'unica interfaccia chiara e animata.

## Funzionalità principali

- **Aggregazione multi-valutatore (snapshot 19 Dic 2026)**:
  - **Artificial Analysis**: AA Intelligence Index v5.1 (18 Dic 2026) & AA Coding Agent Index
  - **BenchLeader**: Index v1.9 per livello di ragionamento (`none` / `minimal` / `low` / `medium` / `high` / `xhigh` / `max`)
  - **Vals AI**: Vals Index v2.3 & Vals Science Index
  - **Arena Intelligence (LMArena)**: Text Arena Elo (style control)
  - **SWE-bench Pro** (ingegneria software reale)
  - **LiveBench 2.0** (valutazione long-horizon anti-contaminazione)
  - **Frontier Science (HLE-Diamond / CritPt v2)**
- **Classifica dinamica & selezione benchmark**:
  - Scegli esattamente quali valutatori includere nel calcolo o usa uno dei **7 profili rapidi** (*Bilanciato, Pura Intelligenza, Coding & Agenti, Enterprise Vals, Qualità/Prezzo, Velocità Turbo, Open Weights*).
  - Regola i pesi di **Intelligenza**, **Qualità/Prezzo** e **Velocità** con riordinamento animato.
  - **Mappa interattiva Pareto (Intelligenza vs Costo)** con dimensione bolla proporzionale ai `tok/s`.
- **Arena 1v1**:
  - Confronto diretto con grafico **Radar/Spider a 6 assi**, barre animate **Tug-of-War** su ogni benchmark selezionato, moltiplicatori di costo/velocità e migliori fornitori per ciascun modello.
- **Costi, Velocità e Fornitori**:
  - Prezzo Input, Output e Blended (3:1), throughput (`tok/s`), latenza al primo token (`TTFT`), finestra di contesto e matrice completa dei fornitori API (ufficiali, OpenRouter, AWS Bedrock, Google Vertex AI, Fireworks, Together, Groq, Cerebras, DeepInfra).
  - **Simulatore interattivo costo mensile API** nella scheda dettaglio di ogni modello.
- **Analista Testuale AI Ibrido**:
  - Sintesi editoriale e verdetti 1v1 istantanei offline in italiano.
  - Supporto opzionale a **Google Gemini API**, **OpenAI API**, **OpenRouter** o **AI Locale (Ollama / LM Studio in LAN)**.
- **Dati Ibridi (Offline + Sync Live)**:
  - Dataset curato integrato (snapshot Dicembre 2026) + sincronizzazione live gratuita da **OpenRouter API**, supporto chiave opzionale **Artificial Analysis Data API** e URL feed JSON personalizzato.
- **Notifiche Personalizzate per Provider**:
  - Seleziona quali **Laboratori AI** (Anthropic, OpenAI, Google, DeepSeek, xAI, Meta, ecc.) e **Fornitori API** (OpenRouter, Bedrock, Vertex, Groq, Cerebras, Fireworks, Together, DeepInfra) monitorare.
  - Scegli gli eventi da notificare (**nuovi modelli rilasciati**, **tagli di prezzo** con soglia `%`, **cambio #1/podio**, **boost velocità ≥ 15%**) con controllo periodico in background tramite **AndroidX WorkManager** (6h/12h/24h/72h), notifica di prova e cronologia avvisi in-app.

## Build da sorgente

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

L'APK compilato viene generato in `app/build/outputs/apk/release/app-release.apk`.

## Attribuzioni

I benchmark aggregati fanno riferimento a valutazioni pubbliche di [Artificial Analysis](https://artificialanalysis.ai/), [Vals AI](https://www.vals.ai/), [LMArena / Arena Intelligence](https://arena.ai/), [SWE-bench](https://www.swebench.com/), [LiveBench](https://livebench.ai/) e [OpenRouter](https://openrouter.ai/).
