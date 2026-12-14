package com.modelcheck.app.notifications

import com.modelcheck.app.data.DiscoveredRemoteModel
import com.modelcheck.app.data.ScoringEngine
import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.BenchmarkSource
import com.modelcheck.app.model.NotificationAlert
import com.modelcheck.app.model.NotificationAlertType
import com.modelcheck.app.model.NotificationSettings
import com.modelcheck.app.model.ScoringConfig
import java.util.Locale

/**
 * Pure, unit-testable alert detector comparing previous and newly synced model snapshots
 * against the user's selected providers and alert thresholds.
 */
object AlertDetector {

    val labProviders: List<String> = listOf(
        "Anthropic",
        "OpenAI",
        "Google",
        "DeepSeek",
        "xAI",
        "Meta",
        "MiniMax",
        "Moonshot AI",
        "Z.AI"
    )

    val hostingProviders: List<String> = listOf(
        "OpenRouter",
        "AWS Bedrock",
        "Google Vertex AI",
        "Azure AI Foundry",
        "Groq",
        "Cerebras",
        "Fireworks AI",
        "Together AI",
        "DeepInfra"
    )

    fun canonicalizeProviderSlug(slug: String): String {
        val norm = slug.lowercase(Locale.US).trim()
        return when {
            norm.contains("anthropic") || norm.contains("claude") -> "Anthropic"
            norm.contains("openai") -> "OpenAI"
            norm.contains("vertex") -> "Google Vertex AI"
            norm.contains("google") -> "Google"
            norm.contains("deepseek") -> "DeepSeek"
            norm == "x-ai" || norm.contains("xai") || norm.contains("grok") -> "xAI"
            norm.contains("meta") -> "Meta"
            norm.contains("minimax") -> "MiniMax"
            norm.contains("moonshot") || norm.contains("kimi") -> "Moonshot AI"
            norm.contains("z-ai") || norm.contains("zhipu") || norm.contains("glm") -> "Z.AI"
            norm.contains("openrouter") -> "OpenRouter"
            norm.contains("bedrock") -> "AWS Bedrock"
            norm.contains("azure") -> "Azure AI Foundry"
            norm.contains("groq") -> "Groq"
            norm.contains("cerebras") -> "Cerebras"
            norm.contains("fireworks") -> "Fireworks AI"
            norm.contains("together") -> "Together AI"
            norm.contains("deepinfra") -> "DeepInfra"
            else -> slug.replaceFirstChar { it.uppercase(Locale.US) }
        }
    }

    fun matchingWatchedProvider(model: AiModel, watchedProviders: Set<String>): String? {
        if (watchedProviders.isEmpty()) return null
        val watchedNorm = watchedProviders.associateBy { it.lowercase(Locale.US) }

        watchedNorm[model.creator.lowercase(Locale.US)]?.let { return it }

        for (ep in model.providers) {
            watchedNorm[ep.providerName.lowercase(Locale.US)]?.let { return it }
            val canonical = canonicalizeProviderSlug(ep.providerName)
            watchedNorm[canonical.lowercase(Locale.US)]?.let { return it }
        }
        return null
    }

    fun detectAlerts(
        previousModels: List<AiModel>,
        updatedModels: List<AiModel>,
        discoveredRemoteModels: List<DiscoveredRemoteModel>,
        alreadyNotifiedIds: Set<String>,
        settings: NotificationSettings,
        benchmarks: List<BenchmarkSource>,
        scoringConfig: ScoringConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): List<NotificationAlert> {
        if (!settings.enabled || settings.watchedProviders.isEmpty()) return emptyList()

        val alerts = mutableListOf<NotificationAlert>()
        val prevById = previousModels.associateBy { it.id }

        // 1. Price drops & Speed boosts on existing models from watched providers
        for (updated in updatedModels) {
            val prev = prevById[updated.id] ?: continue
            val matchedProvider = matchingWatchedProvider(updated, settings.watchedProviders) ?: continue

            if (settings.notifyPriceDrops && prev.blendedPricePer1M > 0.0) {
                val dropPct = ((prev.blendedPricePer1M - updated.blendedPricePer1M) / prev.blendedPricePer1M) * 100.0
                if (dropPct >= settings.priceDropThresholdPercent) {
                    val alertId = "price_${updated.id}_${updated.blendedPricePer1M.toInt()}_${dropPct.toInt()}"
                    if (alertId !in alreadyNotifiedIds) {
                        alerts += NotificationAlert(
                            id = alertId,
                            providerName = matchedProvider,
                            modelName = updated.name,
                            title = "$matchedProvider: -${dropPct.toInt()}% su ${updated.name}",
                            message = "Prezzo blended sceso da ${ScoringEngine.formatPrice(prev.blendedPricePer1M)} a ${ScoringEngine.formatPrice(updated.blendedPricePer1M)} per 1M token.",
                            type = NotificationAlertType.PRICE_DROP,
                            timestampMillis = nowMillis
                        )
                    }
                }
            }

            if (settings.notifySpeedBoosts && prev.outputTokensPerSec > 0.0) {
                val boostPct = ((updated.outputTokensPerSec - prev.outputTokensPerSec) / prev.outputTokensPerSec) * 100.0
                if (boostPct >= 15.0) {
                    val alertId = "speed_${updated.id}_${updated.outputTokensPerSec.toInt()}"
                    if (alertId !in alreadyNotifiedIds) {
                        alerts += NotificationAlert(
                            id = alertId,
                            providerName = matchedProvider,
                            modelName = updated.name,
                            title = "$matchedProvider: ${updated.name} più veloce (+${boostPct.toInt()}%)",
                            message = "Throughput salito da ${prev.outputTokensPerSec.toInt()} a ${updated.outputTokensPerSec.toInt()} tok/s.",
                            type = NotificationAlertType.SPEED_BOOST,
                            timestampMillis = nowMillis
                        )
                    }
                }
            }
        }

        // 2. Rank changes (#1 takeover or podium entry) for watched providers
        if (settings.notifyRankChanges && previousModels.isNotEmpty() && updatedModels.isNotEmpty()) {
            val prevRanked = ScoringEngine.rankModels(previousModels, benchmarks, scoringConfig)
                .associate { it.model.id to it.rank }
            val newRanked = ScoringEngine.rankModels(updatedModels, benchmarks, scoringConfig)

            for (item in newRanked.take(3)) {
                val oldRank = prevRanked[item.model.id]
                val matchedProvider = matchingWatchedProvider(item.model, settings.watchedProviders) ?: continue
                if (oldRank != null && item.rank < oldRank) {
                    val isNewChampion = item.rank == 1
                    val alertId = "rank_${item.model.id}_${item.rank}"
                    if (alertId !in alreadyNotifiedIds) {
                        alerts += NotificationAlert(
                            id = alertId,
                            providerName = matchedProvider,
                            modelName = item.model.name,
                            title = if (isNewChampion) {
                                "Nuovo #1 ($matchedProvider): ${item.model.name}"
                            } else {
                                "$matchedProvider sul podio: ${item.model.name} (#${item.rank})"
                            },
                            message = "${item.model.name} sale dal #$oldRank al #${item.rank} con ${String.format(Locale.US, "%.1f", item.compositeScore)}/100 nei tuoi benchmark attivi.",
                            type = NotificationAlertType.RANK_CHANGE,
                            timestampMillis = nowMillis
                        )
                    }
                }
            }
        }

        // 3. Newly discovered remote models from watched providers
        if (settings.notifyNewModels && discoveredRemoteModels.isNotEmpty()) {
            val watchedNorm = settings.watchedProviders.associateBy { it.lowercase(Locale.US) }
            for (remote in discoveredRemoteModels) {
                val canonicalLab = canonicalizeProviderSlug(remote.providerSlug)
                val canonicalSource = canonicalizeProviderSlug(remote.sourceName)
                val matched = watchedNorm[canonicalLab.lowercase(Locale.US)]
                    ?: watchedNorm[canonicalSource.lowercase(Locale.US)]
                    ?: continue

                val alertId = "new_${remote.remoteId.lowercase(Locale.US)}"
                if (alertId !in alreadyNotifiedIds) {
                    val priceNote = remote.blendedPricePer1M?.let {
                        " · ~${ScoringEngine.formatPrice(it)}/1M blended"
                    } ?: ""
                    alerts += NotificationAlert(
                        id = alertId,
                        providerName = matched,
                        modelName = remote.displayName,
                        title = "Nuovo modello da $matched: ${remote.displayName}",
                        message = "Rilevato su ${remote.sourceName} (${remote.remoteId})$priceNote.",
                        type = NotificationAlertType.NEW_MODEL,
                        timestampMillis = nowMillis
                    )
                }
            }
        }

        return alerts
    }
}
