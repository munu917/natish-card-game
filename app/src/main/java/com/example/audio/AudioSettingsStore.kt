package com.example.audio

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.audioSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "natish_audio_settings"
)

data class AudioSettings(
    val musicEnabled: Boolean = true,
    val musicVolume: Float = 0.40f,
    val sfxEnabled: Boolean = true,
    val sfxVolume: Float = 0.55f,
    val illegalMoveSoundEnabled: Boolean = true
)

class AudioSettingsStore(context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val ILLEGAL_MOVE_SOUND_ENABLED = booleanPreferencesKey("illegal_move_sound_enabled")
    }

    val settingsFlow: Flow<AudioSettings> = appContext.audioSettingsDataStore.data.map { prefs ->
        AudioSettings(
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            musicVolume = (prefs[Keys.MUSIC_VOLUME] ?: 0.40f).coerceIn(0f, 1f),
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            sfxVolume = (prefs[Keys.SFX_VOLUME] ?: 0.55f).coerceIn(0f, 1f),
            illegalMoveSoundEnabled = prefs[Keys.ILLEGAL_MOVE_SOUND_ENABLED] ?: true
        )
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        appContext.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.MUSIC_ENABLED] = enabled
        }
    }

    suspend fun setMusicVolume(volume: Float) {
        appContext.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setSfxEnabled(enabled: Boolean) {
        appContext.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.SFX_ENABLED] = enabled
        }
    }

    suspend fun setSfxVolume(volume: Float) {
        appContext.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.SFX_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setIllegalMoveSoundEnabled(enabled: Boolean) {
        appContext.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.ILLEGAL_MOVE_SOUND_ENABLED] = enabled
        }
    }
}
