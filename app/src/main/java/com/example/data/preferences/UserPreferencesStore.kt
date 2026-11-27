package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.tourMateDataStore: DataStore<Preferences> by preferencesDataStore(name = "tourmate_prefs")

enum class ThemeModePref { SYSTEM, LIGHT, DARK }

data class LocalAppPrefs(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeModePref = ThemeModePref.SYSTEM,
    val dynamicColorEnabled: Boolean = true,
    val seniorFriendlyMode: Boolean = false,
    val largeTextMode: Boolean = false,
    val wheelchairOnlyFilter: Boolean = false,
    val lowBandwidthMode: Boolean = false,
    val voiceAutoSpeak: Boolean = true,
    val onboardingSeen: Boolean = false,
    val languageChosen: Boolean = false
)

@Singleton
class UserPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("preferred_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SENIOR_MODE = booleanPreferencesKey("senior_friendly")
        val LARGE_TEXT = booleanPreferencesKey("large_text")
        val WHEELCHAIR_ONLY = booleanPreferencesKey("wheelchair_only")
        val LOW_BANDWIDTH = booleanPreferencesKey("low_bandwidth")
        val VOICE_AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
        val LANGUAGE_CHOSEN = booleanPreferencesKey("language_chosen")
    }

    val prefsFlow: Flow<LocalAppPrefs> = context.tourMateDataStore.data.map { prefs ->
        LocalAppPrefs(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: "en"),
            themeMode = runCatching {
                ThemeModePref.valueOf(prefs[Keys.THEME_MODE] ?: ThemeModePref.SYSTEM.name)
            }.getOrDefault(ThemeModePref.SYSTEM),
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: true,
            seniorFriendlyMode = prefs[Keys.SENIOR_MODE] ?: false,
            largeTextMode = prefs[Keys.LARGE_TEXT] ?: false,
            wheelchairOnlyFilter = prefs[Keys.WHEELCHAIR_ONLY] ?: false,
            lowBandwidthMode = prefs[Keys.LOW_BANDWIDTH] ?: false,
            voiceAutoSpeak = prefs[Keys.VOICE_AUTO_SPEAK] ?: true,
            onboardingSeen = prefs[Keys.ONBOARDING_SEEN] ?: false,
            languageChosen = prefs[Keys.LANGUAGE_CHOSEN] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.tourMateDataStore.edit {
            it[Keys.LANGUAGE] = language.code
            it[Keys.LANGUAGE_CHOSEN] = true
        }
    }

    suspend fun setThemeMode(mode: ThemeModePref) {
        context.tourMateDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.tourMateDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun updateAccessibility(
        seniorFriendly: Boolean? = null,
        largeText: Boolean? = null,
        wheelchairOnly: Boolean? = null,
        lowBandwidth: Boolean? = null,
        voiceAutoSpeak: Boolean? = null
    ) {
        context.tourMateDataStore.edit { prefs ->
            seniorFriendly?.let { prefs[Keys.SENIOR_MODE] = it }
            largeText?.let { prefs[Keys.LARGE_TEXT] = it }
            wheelchairOnly?.let { prefs[Keys.WHEELCHAIR_ONLY] = it }
            lowBandwidth?.let { prefs[Keys.LOW_BANDWIDTH] = it }
            voiceAutoSpeak?.let { prefs[Keys.VOICE_AUTO_SPEAK] = it }
        }
    }

    suspend fun markOnboardingSeen(done: Boolean) {
        context.tourMateDataStore.edit { it[Keys.ONBOARDING_SEEN] = done }
    }

    suspend fun clearAll() {
        context.tourMateDataStore.edit { it.clear() }
    }
}
