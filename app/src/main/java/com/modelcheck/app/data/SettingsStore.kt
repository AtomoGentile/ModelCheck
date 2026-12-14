package com.modelcheck.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.modelcheck.app.model.AiProviderType
import com.modelcheck.app.model.PresetProfile
import com.modelcheck.app.model.ThemeMode
import com.modelcheck.app.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "modelcheck_prefs")

class SettingsStore(private val context: Context) {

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
    }

    val userSettings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val provider = prefs[Keys.AI_PROVIDER]?.let { runCatching { AiProviderType.valueOf(it) }.getOrNull() }
            ?: AiProviderType.LOCAL_ENGINE
        UserSettings(
            themeMode = theme,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            aiProviderType = provider,
            aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: AiProviderType.LOCAL_OLLAMA.defaultBaseUrl,
            aiModelName = prefs[Keys.AI_MODEL_NAME] ?: provider.defaultModel,
            artificialAnalysisApiKey = prefs[Keys.AA_API_KEY] ?: "",
            customFeedUrl = prefs[Keys.CUSTOM_FEED_URL] ?: ""
        )
    }

    val selectedBenchmarks: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.SELECTED_BENCHMARKS]?.takeIf { it.isNotEmpty() }
            ?: PresetProfile.BALANCED.selectedBenchmarkIds
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        context.dataStore.edit { prefs ->
            val current = UserSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
                aiProviderType = prefs[Keys.AI_PROVIDER]?.let { runCatching { AiProviderType.valueOf(it) }.getOrNull() }
                    ?: AiProviderType.LOCAL_ENGINE,
                aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
                aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: AiProviderType.LOCAL_OLLAMA.defaultBaseUrl,
                aiModelName = prefs[Keys.AI_MODEL_NAME] ?: AiProviderType.GEMINI.defaultModel,
                artificialAnalysisApiKey = prefs[Keys.AA_API_KEY] ?: "",
                customFeedUrl = prefs[Keys.CUSTOM_FEED_URL] ?: ""
            )
            val next = transform(current)
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = next.dynamicColor
            prefs[Keys.AI_PROVIDER] = next.aiProviderType.name
            prefs[Keys.AI_API_KEY] = next.aiApiKey
            prefs[Keys.AI_BASE_URL] = next.aiBaseUrl
            prefs[Keys.AI_MODEL_NAME] = next.aiModelName
            prefs[Keys.AA_API_KEY] = next.artificialAnalysisApiKey
            prefs[Keys.CUSTOM_FEED_URL] = next.customFeedUrl
        }
    }

    suspend fun saveSelectedBenchmarks(ids: Set<String>) {
        if (ids.isEmpty()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_BENCHMARKS] = ids
        }
    }
}
