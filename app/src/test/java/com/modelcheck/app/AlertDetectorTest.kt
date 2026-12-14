package com.modelcheck.app

import com.modelcheck.app.data.DiscoveredRemoteModel
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.model.NotificationAlertType
import com.modelcheck.app.model.NotificationSettings
import com.modelcheck.app.model.ScoringConfig
import com.modelcheck.app.notifications.AlertDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertDetectorTest {

    @Test
    fun disabledNotificationsProduceNoAlerts() {
        val base = ModelDataset.models
        val cheaper = base.map {
            if (it.id == "claude-fable-5-2") it.copy(inputPricePer1M = 2.0, outputPricePer1M = 8.0) else it
        }
        val alerts = AlertDetector.detectAlerts(
            previousModels = base,
            updatedModels = cheaper,
            discoveredRemoteModels = emptyList(),
            alreadyNotifiedIds = emptySet(),
            settings = NotificationSettings(enabled = false, watchedProviders = setOf("Anthropic")),
            benchmarks = ModelDataset.benchmarks,
            scoringConfig = ScoringConfig()
        )
        assertTrue(alerts.isEmpty())
    }

    @Test
    fun priceDropFiresOnlyForSelectedProviderAboveThreshold() {
        val base = ModelDataset.models
        // Drop Anthropic by 25% and OpenAI by 25%, but only watch Anthropic with 15% threshold
        val updated = base.map {
            when (it.id) {
                "claude-fable-5-2" -> it.copy(inputPricePer1M = 6.0, outputPricePer1M = 24.0)
                "gpt-6-3-astra" -> it.copy(inputPricePer1M = 1.8, outputPricePer1M = 7.2)
                else -> it
            }
        }
        val settings = NotificationSettings(
            enabled = true,
            watchedProviders = setOf("Anthropic"),
            notifyPriceDrops = true,
            priceDropThresholdPercent = 15,
            notifyRankChanges = false,
            notifyNewModels = false,
            notifySpeedBoosts = false
        )
        val alerts = AlertDetector.detectAlerts(
            previousModels = base,
            updatedModels = updated,
            discoveredRemoteModels = emptyList(),
            alreadyNotifiedIds = emptySet(),
            settings = settings,
            benchmarks = ModelDataset.benchmarks,
            scoringConfig = ScoringConfig()
        )
        assertEquals(1, alerts.size)
        assertEquals(NotificationAlertType.PRICE_DROP, alerts.first().type)
        assertEquals("Anthropic", alerts.first().providerName)
        assertEquals("Claude Fable 5.2", alerts.first().modelName)
    }

    @Test
    fun hostingProviderFilterMatchesHostedModel() {
        val base = ModelDataset.models
        // Muse Ember 1.1 is hosted on Cerebras; boost its speed by 30%
        val updated = base.map {
            if (it.id == "muse-ember-1-1") it.copy(outputTokensPerSec = it.outputTokensPerSec * 1.30) else it
        }
        val settings = NotificationSettings(
            enabled = true,
            watchedProviders = setOf("Cerebras"),
            notifyPriceDrops = false,
            notifyNewModels = false,
            notifyRankChanges = false,
            notifySpeedBoosts = true
        )
        val alerts = AlertDetector.detectAlerts(
            previousModels = base,
            updatedModels = updated,
            discoveredRemoteModels = emptyList(),
            alreadyNotifiedIds = emptySet(),
            settings = settings,
            benchmarks = ModelDataset.benchmarks,
            scoringConfig = ScoringConfig()
        )
        assertEquals(1, alerts.size)
        assertEquals(NotificationAlertType.SPEED_BOOST, alerts.first().type)
        assertEquals("Cerebras", alerts.first().providerName)
    }

    @Test
    fun newlyDiscoveredRemoteModelMatchesCanonicalProviderAndDeduplicates() {
        val discovered = listOf(
            DiscoveredRemoteModel(
                remoteId = "anthropic/claude-fable-5.5-preview",
                displayName = "Claude Fable 5.5 Preview",
                providerSlug = "anthropic",
                sourceName = "OpenRouter",
                blendedPricePer1M = 9.50
            ),
            DiscoveredRemoteModel(
                remoteId = "x-ai/grok-5-beta",
                displayName = "Grok 5 Beta",
                providerSlug = "x-ai",
                sourceName = "OpenRouter",
                blendedPricePer1M = 4.00
            )
        )
        val settings = NotificationSettings(
            enabled = true,
            watchedProviders = setOf("Anthropic"),
            notifyNewModels = true,
            notifyPriceDrops = false,
            notifyRankChanges = false,
            notifySpeedBoosts = false
        )
        val alerts = AlertDetector.detectAlerts(
            previousModels = ModelDataset.models,
            updatedModels = ModelDataset.models,
            discoveredRemoteModels = discovered,
            alreadyNotifiedIds = emptySet(),
            settings = settings,
            benchmarks = ModelDataset.benchmarks,
            scoringConfig = ScoringConfig()
        )
        assertEquals(1, alerts.size)
        assertEquals(NotificationAlertType.NEW_MODEL, alerts.first().type)
        assertEquals("Anthropic", alerts.first().providerName)

        // Second run with seen ID must not re-fire
        val secondRun = AlertDetector.detectAlerts(
            previousModels = ModelDataset.models,
            updatedModels = ModelDataset.models,
            discoveredRemoteModels = discovered,
            alreadyNotifiedIds = alerts.map { it.id }.toSet(),
            settings = settings,
            benchmarks = ModelDataset.benchmarks,
            scoringConfig = ScoringConfig()
        )
        assertTrue(secondRun.isEmpty())
    }
}
