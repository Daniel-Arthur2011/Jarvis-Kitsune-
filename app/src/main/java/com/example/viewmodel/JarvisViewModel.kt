package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.JarvisAiService
import com.example.bluetooth.BleDeviceManager
import com.example.bluetooth.BleUiState
import com.example.data.ChatMessageEntity
import com.example.data.CompanionBlueprintEntity
import com.example.data.CustomCommandEntity
import com.example.data.JarvisRepository
import com.example.data.JarvisSettings
import com.example.data.MessageRole
import com.example.data.ReactorShape
import com.example.data.UserProjectNoteEntity
import com.example.voice.JarvisTtsManager
import com.example.voice.VoiceOption
import com.example.voice.VoiceRecognitionListener
import com.example.voice.VoiceRecognitionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "JarvisViewModel"

enum class AssistantStatus {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

data class JarvisUiState(
    val status: AssistantStatus = AssistantStatus.IDLE,
    val streamingReply: String = "",
    val partialTranscript: String = "",
    val voiceRmsLevel: Float = 0f,
    val isTtsReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isListening: Boolean = false,
    val availableVoices: List<VoiceOption> = emptyList(),
    val preferredVoiceId: String? = null,
    val errorBanner: String? = null,
    val infoBanner: String? = null,
    val inputText: String = "",
    val autoConversationPending: Boolean = false,
    val isGeneratingBlueprint: Boolean = false,
    val streamingBlueprint: String = "",
    val blueprintError: String? = null
)

class JarvisViewModel(
    appContext: Context,
    private val repository: JarvisRepository,
    private val aiService: JarvisAiService = JarvisAiService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(JarvisUiState())
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projectNotes: StateFlow<List<UserProjectNoteEntity>> = repository.projectNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCommands: StateFlow<List<CustomCommandEntity>> = repository.customCommands
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blueprints: StateFlow<List<CompanionBlueprintEntity>> = repository.blueprints
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<JarvisSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JarvisSettings())

    private val bleManager = BleDeviceManager(appContext)
    val bleState: StateFlow<BleUiState> = bleManager.state

    private var activeRequestJob: Job? = null
    private var activeBlueprintJob: Job? = null
    private var voiceManager: VoiceRecognitionManager? = null
    private val ttsManager: JarvisTtsManager

    init {
        ttsManager = JarvisTtsManager(
            context = appContext,
            onInitialized = { ready ->
                _uiState.update { it.copy(isTtsReady = ready) }
            },
            onVoicesLoaded = { voices, preferredId ->
                _uiState.update {
                    it.copy(
                        availableVoices = voices,
                        preferredVoiceId = preferredId
                    )
                }
            },
            onSpeakingStateChanged = { speaking ->
                _uiState.update { current ->
                    val nextStatus = when {
                        speaking -> AssistantStatus.SPEAKING
                        current.isListening -> AssistantStatus.LISTENING
                        activeRequestJob?.isActive == true -> AssistantStatus.THINKING
                        else -> AssistantStatus.IDLE
                    }
                    current.copy(isSpeaking = speaking, status = nextStatus)
                }
            }
        )

        voiceManager = VoiceRecognitionManager(
            context = appContext,
            listener = object : VoiceRecognitionListener {
                override fun onListeningStarted() {
                    _uiState.update {
                        it.copy(
                            isListening = true,
                            status = AssistantStatus.LISTENING,
                            partialTranscript = "",
                            errorBanner = null
                        )
                    }
                }

                override fun onPartialText(text: String) {
                    _uiState.update { it.copy(partialTranscript = text) }
                }

                override fun onFinalText(text: String) {
                    _uiState.update {
                        it.copy(
                            isListening = false,
                            partialTranscript = "",
                            voiceRmsLevel = 0f,
                            inputText = ""
                        )
                    }
                    sendMessage(text)
                }

                override fun onRmsChanged(level: Float) {
                    _uiState.update { it.copy(voiceRmsLevel = level) }
                }

                override fun onErrorMessage(message: String) {
                    _uiState.update {
                        it.copy(
                            isListening = false,
                            voiceRmsLevel = 0f,
                            partialTranscript = "",
                            status = if (it.isSpeaking) AssistantStatus.SPEAKING else AssistantStatus.IDLE,
                            errorBanner = message
                        )
                    }
                }

                override fun onListeningStopped() {
                    _uiState.update { current ->
                        val nextStatus = when {
                            current.isSpeaking -> AssistantStatus.SPEAKING
                            activeRequestJob?.isActive == true -> AssistantStatus.THINKING
                            else -> AssistantStatus.IDLE
                        }
                        current.copy(
                            isListening = false,
                            voiceRmsLevel = 0f,
                            status = nextStatus
                        )
                    }
                }
            }
        )

        // Sync DataStore settings into TTS engine reactively
        viewModelScope.launch {
            repository.settings.collect { current ->
                ttsManager.updateSpeechSettings(
                    pitch = current.speechPitch,
                    rate = current.speechRate,
                    volume = current.volumeLevel
                )
                if (current.selectedVoiceName != null) {
                    ttsManager.selectVoice(current.selectedVoiceName)
                }
            }
        }
    }

    fun onInputTextChanged(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun clearBanners() {
        _uiState.update { it.copy(errorBanner = null, infoBanner = null) }
    }

    fun showInfo(message: String) {
        _uiState.update { it.copy(infoBanner = message, errorBanner = null) }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(errorBanner = message, infoBanner = null) }
    }

    fun startVoiceListening() {
        ttsManager.stop()
        val manager = voiceManager ?: return
        if (!manager.isAvailable()) {
            showError("Reconhecimento de voz não está disponível neste aparelho.")
            return
        }
        manager.startListening()
    }

    fun stopVoiceListening() {
        voiceManager?.stopListening()
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun speakMessage(text: String) {
        if (!_uiState.value.isTtsReady) {
            showError("Síntese de voz Android ainda não está pronta.")
            return
        }
        voiceManager?.stopListening()
        ttsManager.speak(text)
    }

    fun testSelectedVoice(phrase: String) {
        speakMessage(phrase)
    }

    fun sendCurrentInput() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty()) return
        _uiState.update { it.copy(inputText = "") }
        sendMessage(text)
    }

    fun sendMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        ttsManager.stop()
        voiceManager?.stopListening()
        activeRequestJob?.cancel()

        activeRequestJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    status = AssistantStatus.THINKING,
                    streamingReply = "",
                    errorBanner = null,
                    infoBanner = null
                )
            }

            // Capture previous history before inserting current prompt so startChat doesn't duplicate it
            val previousHistory = repository.messages.first()
            val notes = repository.projectNotes.first()
            repository.saveMessage(MessageRole.USER, prompt)

            try {
                val reply = aiService.sendMessageStream(
                    userPrompt = prompt,
                    historyMessages = previousHistory,
                    projectNotes = notes,
                    onFirstChunk = {
                        _uiState.update { it.copy(status = AssistantStatus.SPEAKING) }
                    },
                    onStreamingText = { partial ->
                        _uiState.update { it.copy(streamingReply = partial) }
                    }
                )

                val finalReply = reply.trim()
                if (finalReply.isNotEmpty()) {
                    repository.saveMessage(MessageRole.ASSISTANT, finalReply)
                    _uiState.update { it.copy(streamingReply = "") }
                    val currentSettings = settings.value
                    if (currentSettings.autoSpeakEnabled && _uiState.value.isTtsReady) {
                        ttsManager.speak(finalReply)
                    } else {
                        _uiState.update {
                            it.copy(status = if (it.isListening) AssistantStatus.LISTENING else AssistantStatus.IDLE)
                        }
                    }
                } else {
                    val emptyMsg = "O modelo Gemini retornou uma resposta vazia."
                    repository.saveMessage(MessageRole.ASSISTANT, emptyMsg, isError = true)
                    _uiState.update {
                        it.copy(
                            streamingReply = "",
                            status = AssistantStatus.IDLE,
                            errorBanner = emptyMsg
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out", e)
                val msg = "Tempo de resposta esgotado. Verifique sua conexão e tente novamente."
                repository.saveMessage(MessageRole.ASSISTANT, msg, isError = true)
                _uiState.update {
                    it.copy(
                        streamingReply = "",
                        status = AssistantStatus.IDLE,
                        errorBanner = msg
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini request failed", e)
                val rawMessage = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Falha ao conectar com o serviço Gemini."
                repository.saveMessage(MessageRole.ASSISTANT, rawMessage, isError = true)
                _uiState.update {
                    it.copy(
                        streamingReply = "",
                        status = AssistantStatus.IDLE,
                        errorBanner = rawMessage
                    )
                }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            ttsManager.stop()
            repository.clearMessages()
            showInfo("Histórico local limpo.")
        }
    }

    fun toggleReactorShape() {
        viewModelScope.launch {
            val next = if (settings.value.reactorShape == ReactorShape.TRIANGULAR) {
                ReactorShape.CIRCULAR
            } else {
                ReactorShape.TRIANGULAR
            }
            repository.setReactorShape(next)
        }
    }

    fun selectVoice(voiceName: String?) {
        viewModelScope.launch {
            ttsManager.selectVoice(voiceName)
            repository.setSelectedVoice(voiceName)
        }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch {
            repository.setSpeechPitch(pitch)
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch {
            repository.setSpeechRate(rate)
        }
    }

    fun setVolumeLevel(volume: Float) {
        viewModelScope.launch {
            repository.setVolumeLevel(volume)
            ttsManager.applySystemMediaVolume(volume)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSpeak(enabled)
        }
    }

    fun addProjectNote(title: String, content: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            repository.addProjectNote(title, content)
            showInfo("Nota de projeto salva na memória local.")
        }
    }

    fun updateProjectNote(note: UserProjectNoteEntity, title: String, content: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            repository.updateProjectNote(note.copy(title = title.trim(), content = content.trim()))
            showInfo("Nota atualizada.")
        }
    }

    fun deleteProjectNote(id: Long) {
        viewModelScope.launch {
            repository.deleteProjectNote(id)
        }
    }

    fun addCustomCommand(label: String, prompt: String) {
        if (label.isBlank() || prompt.isBlank()) return
        viewModelScope.launch {
            repository.addCustomCommand(label, prompt)
            showInfo("Comando personalizado criado.")
        }
    }

    fun deleteCustomCommand(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomCommand(id)
        }
    }

    // --- Real BLE Scanner & GATT Lab ---
    fun refreshBleAdapterState() = bleManager.refreshAdapterState()
    fun startBleScan() = bleManager.startScan()
    fun stopBleScan() = bleManager.stopScan()
    fun connectBleDevice(address: String) = bleManager.connectToDevice(address)
    fun disconnectBleDevice() = bleManager.disconnect()
    fun clearBleMessages() = bleManager.clearMessages()

    fun sendBleImmediateAlert() {
        val error = bleManager.sendImmediateAlert(highAlert = true)
        if (error != null) showError(error)
    }

    fun generateCompanionBlueprint(
        targetPlatform: String,
        manualDeviceName: String,
        userGoal: String
    ) {
        val trimmedGoal = userGoal.trim()
        if (trimmedGoal.isEmpty()) {
            _uiState.update { it.copy(blueprintError = "Descreva a função desejada antes de gerar.") }
            return
        }

        val connected = bleState.value.connectedProfile
        val deviceLabel = connected?.name ?: manualDeviceName.trim().ifEmpty { "Smartwatch / Dispositivo BLE (manual)" }
        val deviceSummary = connected?.toSummaryText()
            ?: "MODO MANUAL (nenhum dispositivo BLE conectado no momento). Dispositivo informado pelo usuário: $deviceLabel."

        activeBlueprintJob?.cancel()
        activeBlueprintJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingBlueprint = true,
                    streamingBlueprint = "",
                    blueprintError = null
                )
            }
            try {
                val result = aiService.generateCompanionBlueprintStream(
                    deviceSummary = deviceSummary,
                    targetPlatform = targetPlatform,
                    userGoal = trimmedGoal,
                    onStreamingText = { partial ->
                        _uiState.update { it.copy(streamingBlueprint = partial) }
                    }
                )
                val finalContent = result.trim()
                if (finalContent.isNotEmpty()) {
                    val title = "$targetPlatform • ${trimmedGoal.take(36)}"
                    repository.saveBlueprint(
                        deviceName = deviceLabel,
                        targetPlatform = targetPlatform,
                        title = title,
                        content = finalContent
                    )
                    _uiState.update {
                        it.copy(
                            isGeneratingBlueprint = false,
                            streamingBlueprint = "",
                            blueprintError = null
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isGeneratingBlueprint = false,
                            streamingBlueprint = "",
                            blueprintError = "O Gemini retornou uma resposta vazia."
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Blueprint generation timed out", e)
                _uiState.update {
                    it.copy(
                        isGeneratingBlueprint = false,
                        streamingBlueprint = "",
                        blueprintError = "Tempo esgotado ao gerar blueprint. Tente novamente."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Blueprint generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingBlueprint = false,
                        streamingBlueprint = "",
                        blueprintError = e.localizedMessage ?: "Falha ao gerar análise técnica."
                    )
                }
            }
        }
    }

    fun deleteBlueprint(id: Long) {
        viewModelScope.launch {
            repository.deleteBlueprint(id)
        }
    }

    fun clearBlueprintError() {
        _uiState.update { it.copy(blueprintError = null) }
    }

    override fun onCleared() {
        activeRequestJob?.cancel()
        activeBlueprintJob?.cancel()
        voiceManager?.destroy()
        bleManager.release()
        ttsManager.shutdown()
        super.onCleared()
    }
}

class JarvisViewModelFactory(
    private val appContext: Context,
    private val repository: JarvisRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(JarvisViewModel::class.java)) {
            return JarvisViewModel(appContext.applicationContext, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
