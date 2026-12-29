package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

private const val TAG = "VoiceRecognition"

interface VoiceRecognitionListener {
    fun onListeningStarted()
    fun onPartialText(text: String)
    fun onFinalText(text: String)
    fun onRmsChanged(level: Float)
    fun onErrorMessage(message: String)
    fun onListeningStopped()
}

class VoiceRecognitionManager(
    private val context: Context,
    private val listener: VoiceRecognitionListener
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening() {
        if (!isAvailable()) {
            listener.onErrorMessage("Reconhecimento de voz não disponível neste dispositivo.")
            return
        }
        stopListeningInternal(cancel = true)

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                listener.onListeningStarted()
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                listener.onRmsChanged(normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListening = false
                listener.onListeningStopped()
            }

            override fun onError(error: Int) {
                isListening = false
                listener.onListeningStopped()
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Erro ao capturar áudio do microfone."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Não entendi o que foi dito. Tente falar novamente."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tempo de escuta esgotado sem fala detectada."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sem conexão para reconhecimento de voz."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone necessária."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Reconhecedor ocupado. Aguarde um instante."
                    SpeechRecognizer.ERROR_CLIENT -> null
                    else -> "Falha no reconhecimento de voz (código $error)."
                }
                if (msg != null) {
                    Log.w(TAG, "Speech error $error: $msg")
                    listener.onErrorMessage(msg)
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                listener.onListeningStopped()
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    listener.onFinalText(text)
                } else {
                    listener.onErrorMessage("Nenhuma fala reconhecida.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    listener.onPartialText(text)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            isListening = false
            listener.onErrorMessage("Não foi possível iniciar o microfone: ${e.localizedMessage ?: "erro desconhecido"}")
        }
    }

    fun stopListening() {
        stopListeningInternal(cancel = false)
    }

    private fun stopListeningInternal(cancel: Boolean) {
        try {
            speechRecognizer?.let {
                if (cancel) it.cancel() else it.stopListening()
                it.destroy()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping recognizer", e)
        } finally {
            speechRecognizer = null
            if (isListening) {
                isListening = false
                listener.onListeningStopped()
            }
        }
    }

    fun destroy() {
        stopListeningInternal(cancel = true)
    }
}
