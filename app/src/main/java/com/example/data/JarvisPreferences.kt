package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_preferences"
)

enum class ReactorShape {
    CIRCULAR,
    TRIANGULAR
}

data class JarvisSettings(
    val selectedVoiceName: String? = null,
    val speechPitch: Float = 0.88f,
    val speechRate: Float = 1.0f,
    val volumeLevel: Float = 0.9f,
    val autoSpeakEnabled: Boolean = true,
    val reactorShape: ReactorShape = ReactorShape.TRIANGULAR
)

class JarvisPreferences(private val context: Context) {
    private object Keys {
        val VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val VOLUME_LEVEL = floatPreferencesKey("volume_level")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_enabled")
        val REACTOR_SHAPE = stringPreferencesKey("reactor_shape")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        val shapeRaw = prefs[Keys.REACTOR_SHAPE] ?: ReactorShape.TRIANGULAR.name
        val shape = runCatching { ReactorShape.valueOf(shapeRaw) }
            .getOrDefault(ReactorShape.TRIANGULAR)
        JarvisSettings(
            selectedVoiceName = prefs[Keys.VOICE_NAME],
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 0.88f).coerceIn(0.6f, 1.4f),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.6f),
            volumeLevel = (prefs[Keys.VOLUME_LEVEL] ?: 0.9f).coerceIn(0f, 1f),
            autoSpeakEnabled = prefs[Keys.AUTO_SPEAK] ?: true,
            reactorShape = shape
        )
    }

    suspend fun setSelectedVoice(name: String?) {
        context.jarvisDataStore.edit { prefs ->
            if (name.isNullOrBlank()) prefs.remove(Keys.VOICE_NAME)
            else prefs[Keys.VOICE_NAME] = name
        }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.6f, 1.4f) }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.jarvisDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setVolumeLevel(volume: Float) {
        context.jarvisDataStore.edit { it[Keys.VOLUME_LEVEL] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setReactorShape(shape: ReactorShape) {
        context.jarvisDataStore.edit { it[Keys.REACTOR_SHAPE] = shape.name }
    }
}
