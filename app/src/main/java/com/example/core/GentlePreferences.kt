package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gentleDataStore by preferencesDataStore(name = "gentle_music_prefs")

data class GentleSettings(
    val language: String = "ar",
    val darkMode: Boolean = true,
    val themePreset: String = "royal_violet",
    val audioQuality: String = "high",
    val crossfadeEnabled: Boolean = true,
    val lastTrackId: String = "",
    val lastPositionMs: Long = 0L,
    val guestMode: Boolean = false,
)

class GentlePreferences(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val CROSSFADE = booleanPreferencesKey("crossfade_enabled")
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
    }

    val settingsFlow: Flow<GentleSettings> = context.applicationContext.gentleDataStore.data.map { prefs ->
        GentleSettings(
            language = prefs[Keys.LANGUAGE] ?: "ar",
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            themePreset = prefs[Keys.THEME_PRESET] ?: "royal_violet",
            audioQuality = prefs[Keys.AUDIO_QUALITY] ?: "high",
            crossfadeEnabled = prefs[Keys.CROSSFADE] ?: true,
            lastTrackId = prefs[Keys.LAST_TRACK_ID] ?: "",
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            guestMode = prefs[Keys.GUEST_MODE] ?: false,
        )
    }

    suspend fun setLanguage(lang: String) {
        context.applicationContext.gentleDataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.applicationContext.gentleDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setThemePreset(preset: String) {
        context.applicationContext.gentleDataStore.edit { it[Keys.THEME_PRESET] = preset }
    }

    suspend fun setAudioQuality(quality: String) {
        context.applicationContext.gentleDataStore.edit { it[Keys.AUDIO_QUALITY] = quality }
    }

    suspend fun setCrossfade(enabled: Boolean) {
        context.applicationContext.gentleDataStore.edit { it[Keys.CROSSFADE] = enabled }
    }

    suspend fun saveLastPlayback(trackId: String, positionMs: Long) {
        context.applicationContext.gentleDataStore.edit {
            it[Keys.LAST_TRACK_ID] = trackId
            it[Keys.LAST_POSITION_MS] = positionMs
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.applicationContext.gentleDataStore.edit { it[Keys.GUEST_MODE] = enabled }
    }
}
