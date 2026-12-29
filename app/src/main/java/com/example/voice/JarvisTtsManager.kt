package com.example.voice

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale
import java.util.UUID

private const val TAG = "JarvisTtsManager"

data class VoiceOption(
    val id: String,
    val displayName: String,
    val localeTag: String,
    val isBrazilianPortuguese: Boolean,
    val isLikelyMale: Boolean,
    val isOffline: Boolean
)

class JarvisTtsManager(
    private val context: Context,
    private val onInitialized: (Boolean) -> Unit,
    private val onVoicesLoaded: (List<VoiceOption>, preferredVoiceId: String?) -> Unit,
    private val onSpeakingStateChanged: (Boolean) -> Unit
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isReady = false
    private val voiceMap = mutableMapOf<String, Voice>()
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var currentPitch: Float = 0.88f
    private var currentRate: Float = 1.0f
    private var currentVolume: Float = 0.9f
    private var currentVoiceName: String? = null

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create TextToSpeech", e)
            onInitialized(false)
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "TTS initialization failed with status=$status")
            isReady = false
            onInitialized(false)
            return
        }

        val engine = tts ?: return
        val ptBr = Locale.forLanguageTag("pt-BR")
        val langResult = engine.setLanguage(ptBr)
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            Log.w(TAG, "pt-BR language not fully available ($langResult), falling back to Portuguese/default")
            engine.setLanguage(Locale.forLanguageTag("pt"))
        }

        engine.setPitch(currentPitch)
        engine.setSpeechRate(currentRate)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                onSpeakingStateChanged(true)
            }

            override fun onDone(utteranceId: String?) {
                onSpeakingStateChanged(false)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onSpeakingStateChanged(false)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.w(TAG, "TTS utterance error code=$errorCode")
                onSpeakingStateChanged(false)
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                onSpeakingStateChanged(false)
            }
        })

        isReady = true
        loadAvailableVoices(engine)
        onInitialized(true)
    }

    private fun loadAvailableVoices(engine: TextToSpeech) {
        voiceMap.clear()
        val rawVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        val options = rawVoices
            .filter { it.locale != null }
            .map { voice ->
                voiceMap[voice.name] = voice
                val tag = voice.locale.toLanguageTag()
                val isPtBr = tag.equals("pt-BR", ignoreCase = true) ||
                    (voice.locale.language.equals("pt", ignoreCase = true) &&
                        voice.locale.country.equals("BR", ignoreCase = true))
                val lower = voice.name.lowercase(Locale.ROOT)
                val isMale = MALE_VOICE_TOKENS.any { token -> token in lower }
                val label = buildReadableVoiceLabel(voice, isPtBr, isMale)
                VoiceOption(
                    id = voice.name,
                    displayName = label,
                    localeTag = tag,
                    isBrazilianPortuguese = isPtBr,
                    isLikelyMale = isMale,
                    isOffline = !voice.isNetworkConnectionRequired
                )
            }
            .sortedWith(
                compareByDescending<VoiceOption> { it.isBrazilianPortuguese }
                    .thenByDescending { it.isLikelyMale }
                    .thenByDescending { it.isOffline }
                    .thenBy { it.displayName }
            )

        val preferred = options.firstOrNull { it.isBrazilianPortuguese && it.isLikelyMale }?.id
            ?: options.firstOrNull { it.isBrazilianPortuguese }?.id
            ?: options.firstOrNull { it.isLikelyMale }?.id

        // Apply saved voice if present, otherwise apply preferred male pt-BR voice.
        val voiceToApply = currentVoiceName?.takeIf { voiceMap.containsKey(it) } ?: preferred
        if (voiceToApply != null) {
            applyVoiceInternal(voiceToApply)
        }
        onVoicesLoaded(options, preferred)
    }

    private fun buildReadableVoiceLabel(voice: Voice, isPtBr: Boolean, isMale: Boolean): String {
        val raw = voice.name
        val shortCode = raw.substringAfterLast("-x-").substringBefore("-local").substringBefore("-network")
        val mode = if (voice.isNetworkConnectionRequired) "Online" else "Offline"
        return when {
            isPtBr && isMale -> "PT-BR Grave • ${shortCode.uppercase(Locale.ROOT)} ($mode)"
            isPtBr -> "PT-BR • ${shortCode.uppercase(Locale.ROOT)} ($mode)"
            else -> "${voice.locale.displayName} • ${raw.take(18)} ($mode)"
        }
    }

    fun selectVoice(voiceName: String?) {
        currentVoiceName = voiceName
        if (isReady && voiceName != null) {
            applyVoiceInternal(voiceName)
        }
    }

    private fun applyVoiceInternal(voiceName: String) {
        val voice = voiceMap[voiceName] ?: return
        runCatching {
            tts?.voice = voice
        }.onFailure { e ->
            Log.w(TAG, "Unable to set voice $voiceName", e)
        }
    }

    fun updateSpeechSettings(pitch: Float, rate: Float, volume: Float) {
        currentPitch = pitch.coerceIn(0.6f, 1.4f)
        currentRate = rate.coerceIn(0.6f, 1.6f)
        currentVolume = volume.coerceIn(0f, 1f)
        if (isReady) {
            tts?.setPitch(currentPitch)
            tts?.setSpeechRate(currentRate)
        }
    }

    fun applySystemMediaVolume(normalizedVolume: Float) {
        val manager = audioManager ?: return
        runCatching {
            val maxVol = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (maxVol > 0) {
                val target = (normalizedVolume.coerceIn(0f, 1f) * maxVol).toInt()
                manager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
        }.onFailure { e ->
            Log.w(TAG, "Could not adjust STREAM_MUSIC volume", e)
        }
    }

    fun readSystemMediaVolumeNormalized(): Float {
        val manager = audioManager ?: return currentVolume
        return runCatching {
            val maxVol = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (maxVol <= 0) 0.9f
            else manager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat()
        }.getOrDefault(currentVolume)
    }

    fun speak(rawText: String) {
        val engine = tts ?: return
        if (!isReady) {
            Log.w(TAG, "TTS not ready yet; skipping speak request")
            return
        }
        val cleanText = sanitizeForSpeech(rawText)
        if (cleanText.isBlank()) return

        engine.setPitch(currentPitch)
        engine.setSpeechRate(currentRate)
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume.coerceIn(0f, 1f))
        }
        val utteranceId = UUID.randomUUID().toString()
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stop() {
        runCatching {
            tts?.stop()
            onSpeakingStateChanged(false)
        }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }

    private fun sanitizeForSpeech(text: String): String {
        return text
            .replace(Regex("```[\\s\\S]*?```"), " bloco de código omitido ")
            .replace(Regex("[*_#`~]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    companion object {
        // Common Android / Google TTS male voice tokens (especially pt-BR engines)
        private val MALE_VOICE_TOKENS = listOf(
            "male",
            "masculin",
            "ptd",
            "pte",
            "wavenet-b",
            "wavenet-d",
            "standard-b",
            "neural2-b",
            "brb",
            "-b-",
            "-d-",
            "ricardo",
            "felipe",
            "antonio",
            "daniel"
        )
    }
}
