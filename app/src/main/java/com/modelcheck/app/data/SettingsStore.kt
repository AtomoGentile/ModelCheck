package com.modelcheck.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.modelcheck.app.model.AiModel
import com.modelcheck.app.model.AiProviderType
import com.modelcheck.app.model.NotificationAlert
import com.modelcheck.app.model.NotificationSettings
import com.modelcheck.app.model.PresetProfile
import com.modelcheck.app.model.ThemeMode
import com.modelcheck.app.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "modelcheck_prefs")

class SettingsStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_MODEL_NAME = stringPreferencesKey("ai_model_name")
        val AA_API_KEY = stringPreferencesKey("aa_api_key")
        val CUSTOM_FEED_URL = stringPreferencesKey("custom_feed_url")
        val SELECTED_BENCHMARKS = stringSetPreferencesKey("selected_benchmarks")

        // Personalized provider notifications
        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val NOTIF_PROVIDERS = stringSetPreferencesKey("notif_watched_providers")
        val NOTIF_NEW_MODELS = booleanPreferencesKey("notif_new_models")
        val NOTIF_PRICE_DROPS = booleanPreferencesKey("notif_price_drops")
        val NOTIF_PRICE_THRESHOLD = intPreferencesKey("notif_price_threshold")
        val NOTIF_RANK_CHANGES = booleanPreferencesKey("notif_rank_changes")
        val NOTIF_SPEED_BOOSTS = booleanPreferencesKey("notif_speed_boosts")
        val NOTIF_INTERVAL_HOURS = intPreferencesKey("notif_interval_hours")
        val NOTIF_HISTORY_JSON = stringPreferencesKey("notif_history_json")
        val NOTIF_SEEN_IDS = stringSetPreferencesKey("notif_seen_ids")

        // GitHub Releases auto-update preferences
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val INCLUDE_BETA_UPDATES = booleanPreferencesKey("include_beta_updates")

        // User-added custom models (manual or auto-looked-up)
        val CUSTOM_MODELS_JSON = stringPreferencesKey("custom_models_json")

        // Manual Open Weights / Closed overrides keyed by lowercase model ID
        val OPEN_WEIGHTS_OVERRIDES_JSON = stringPreferencesKey("open_weights_overrides_json")
    }

    private fun readSettings(prefs: Preferences): UserSettings {
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val provider = prefs[Keys.AI_PROVIDER]?.let { runCatching { AiProviderType.valueOf(it) }.getOrNull() }
            ?: AiProviderType.LOCAL_ENGINE
        val defaults = NotificationSettings()
        val notif = NotificationSettings(
            enabled = prefs[Keys.NOTIF_ENABLED] ?: defaults.enabled,
            watchedProviders = prefs[Keys.NOTIF_PROVIDERS] ?: defaults.watchedProviders,
            notifyNewModels = prefs[Keys.NOTIF_NEW_MODELS] ?: defaults.notifyNewModels,
            notifyPriceDrops = prefs[Keys.NOTIF_PRICE_DROPS] ?: defaults.notifyPriceDrops,
            priceDropThresholdPercent = prefs[Keys.NOTIF_PRICE_THRESHOLD] ?: defaults.priceDropThresholdPercent,
            notifyRankChanges = prefs[Keys.NOTIF_RANK_CHANGES] ?: defaults.notifyRankChanges,
            notifySpeedBoosts = prefs[Keys.NOTIF_SPEED_BOOSTS] ?: defaults.notifySpeedBoosts,
            checkIntervalHours = prefs[Keys.NOTIF_INTERVAL_HOURS] ?: defaults.checkIntervalHours
        )
        return UserSettings(
            themeMode = theme,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            aiProviderType = provider,
            aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: AiProviderType.LOCAL_OLLAMA.defaultBaseUrl,
            aiModelName = prefs[Keys.AI_MODEL_NAME] ?: provider.defaultModel,
            artificialAnalysisApiKey = prefs[Keys.AA_API_KEY] ?: "",
            customFeedUrl = prefs[Keys.CUSTOM_FEED_URL] ?: "",
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            includeBetaUpdates = prefs[Keys.INCLUDE_BETA_UPDATES] ?: true,
            notifications = notif
        )
    }

    val userSettings: Flow<UserSettings> = context.dataStore.data.map(::readSettings)

    val selectedBenchmarks: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val validIds = ModelDataset.benchmarks.map { it.id }.toSet()
        val saved = prefs[Keys.SELECTED_BENCHMARKS]?.filter { it in validIds }?.toSet()
        val legacyOverall = setOf("aa_intel", "vals_index", "lmarena", "livebench", "swe_pro")
        when {
            saved.isNullOrEmpty() -> PresetProfile.BALANCED.selectedBenchmarkIds
            saved == legacyOverall -> PresetProfile.BALANCED.selectedBenchmarkIds
            else -> saved
        }
    }

    val alertHistory: Flow<List<NotificationAlert>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.NOTIF_HISTORY_JSON].orEmpty()
        if (raw.isBlank()) emptyList()
        else runCatching { json.decodeFromString<List<NotificationAlert>>(raw) }.getOrDefault(emptyList())
    }

    val notifiedAlertIds: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.NOTIF_SEEN_IDS] ?: emptySet()
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        context.dataStore.edit { prefs ->
            val next = transform(readSettings(prefs))
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = next.dynamicColor
            prefs[Keys.AI_PROVIDER] = next.aiProviderType.name
            prefs[Keys.AI_API_KEY] = next.aiApiKey
            prefs[Keys.AI_BASE_URL] = next.aiBaseUrl
            prefs[Keys.AI_MODEL_NAME] = next.aiModelName
            prefs[Keys.AA_API_KEY] = next.artificialAnalysisApiKey
            prefs[Keys.CUSTOM_FEED_URL] = next.customFeedUrl
            prefs[Keys.AUTO_CHECK_UPDATES] = next.autoCheckUpdates
            prefs[Keys.INCLUDE_BETA_UPDATES] = next.includeBetaUpdates

            prefs[Keys.NOTIF_ENABLED] = next.notifications.enabled
            prefs[Keys.NOTIF_PROVIDERS] = next.notifications.watchedProviders
            prefs[Keys.NOTIF_NEW_MODELS] = next.notifications.notifyNewModels
            prefs[Keys.NOTIF_PRICE_DROPS] = next.notifications.notifyPriceDrops
            prefs[Keys.NOTIF_PRICE_THRESHOLD] = next.notifications.priceDropThresholdPercent
            prefs[Keys.NOTIF_RANK_CHANGES] = next.notifications.notifyRankChanges
            prefs[Keys.NOTIF_SPEED_BOOSTS] = next.notifications.notifySpeedBoosts
            prefs[Keys.NOTIF_INTERVAL_HOURS] = next.notifications.checkIntervalHours
        }
    }

    suspend fun saveSelectedBenchmarks(ids: Set<String>) {
        if (ids.isEmpty()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_BENCHMARKS] = ids
        }
    }

    suspend fun appendAlertHistory(newAlerts: List<NotificationAlert>) {
        if (newAlerts.isEmpty()) return
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.NOTIF_HISTORY_JSON]?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<List<NotificationAlert>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val merged = (newAlerts + existing).distinctBy { it.id }.take(30)
            prefs[Keys.NOTIF_HISTORY_JSON] = json.encodeToString(merged)
            val seen = (prefs[Keys.NOTIF_SEEN_IDS] ?: emptySet()) + newAlerts.map { it.id }
            prefs[Keys.NOTIF_SEEN_IDS] = seen
        }
    }

    val customModels: Flow<List<AiModel>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.CUSTOM_MODELS_JSON].orEmpty()
        if (raw.isBlank()) emptyList()
        else runCatching { json.decodeFromString<List<AiModel>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun saveCustomModel(model: AiModel) {
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.CUSTOM_MODELS_JSON]?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<List<AiModel>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = listOf(model) + existing.filterNot { it.id.equals(model.id, ignoreCase = true) }
            prefs[Keys.CUSTOM_MODELS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun deleteCustomModel(modelId: String) {
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.CUSTOM_MODELS_JSON]?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<List<AiModel>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = existing.filterNot { it.id.equals(modelId, ignoreCase = true) }
            prefs[Keys.CUSTOM_MODELS_JSON] = json.encodeToString(updated)
        }
    }

    val openWeightsOverrides: Flow<Map<String, Boolean>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.OPEN_WEIGHTS_OVERRIDES_JSON].orEmpty()
        if (raw.isBlank()) emptyMap()
        else runCatching { json.decodeFromString<Map<String, Boolean>>(raw) }.getOrDefault(emptyMap())
    }

    suspend fun setOpenWeightsOverride(modelId: String, openWeights: Boolean) {
        val key = modelId.lowercase(java.util.Locale.US)
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.OPEN_WEIGHTS_OVERRIDES_JSON]?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<Map<String, Boolean>>(it) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            prefs[Keys.OPEN_WEIGHTS_OVERRIDES_JSON] = json.encodeToString(existing + (key to openWeights))
        }
    }

    suspend fun removeOpenWeightsOverride(modelId: String) {
        val key = modelId.lowercase(java.util.Locale.US)
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.OPEN_WEIGHTS_OVERRIDES_JSON]?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<Map<String, Boolean>>(it) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            if (key in existing) {
                prefs[Keys.OPEN_WEIGHTS_OVERRIDES_JSON] = json.encodeToString(existing - key)
            }
        }
    }

    suspend fun clearAlertHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.NOTIF_HISTORY_JSON)
            prefs.remove(Keys.NOTIF_SEEN_IDS)
        }
    }
}
