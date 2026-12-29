package com.example.ai

import android.util.Log
import com.example.data.ChatMessageEntity
import com.example.data.MessageRole
import com.example.data.UserProjectNoteEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "JarvisAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_MESSAGES = 14

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val BASE_SYSTEM_INSTRUCTION = """
Você é JARVIS — IRON KITSUNE MARK I, um assistente pessoal inteligente em Android.
Responda sempre em português brasileiro.
Personalidade: educado, calmo, preciso, prestativo e objetivo — inspirado em um mordomo tecnológico de alto nível.
Mantenha as respostas claras e concisas, ideais tanto para leitura na tela quanto para síntese de voz (evite excesso de asteriscos, tabelas markdown ou emojis).
Seja sempre tecnicamente honesto: nunca invente sensores, conexões Bluetooth ou capacidades de hardware inexistentes. Lembre-se de que um app Android não consegue regravar firmware fechado de smartwatches genéricos nem modificar/desinstalar apps internos de outros fabricantes; quando solicitado, ofereça alternativas reais como diagnóstico BLE GATT, criação de código-fonte para Wear OS / ESP32 / projetos abertos e integração companion via Bluetooth Low Energy.
"""

private const val BLUEPRINT_SYSTEM_INSTRUCTION = """
Você é o módulo de Engenharia BLE & Companion Apps do JARVIS — IRON KITSUNE MARK I.
Responda em português brasileiro, de forma técnica, objetiva e 100% honesta.
REGRAS DE HONESTIDADE OBRIGATÓRIAS:
1. Analise apenas os serviços/UUIDs GATT reais fornecidos (ou declare claramente quando for modo manual sem varredura BLE ativa).
2. Nunca prometa nem simule regravação de firmware fechado em smartwatches genéricos (ex.: HryFine/FitPro/DaFit), remoção de apps de sistema do relógio ou injeção/modificação de APKs de terceiros.
3. Deixe claro o que realmente funciona via Bluetooth Low Energy (alertas, leitura de bateria/batimentos se expostos, notificações, app companion) e gere código-fonte/arquitetura prática quando o alvo for Wear OS, ESP32/DIY ou Perfil GATT no JARVIS.
4. Não invente dados de CPU, RAM ou ROM que não estejam no perfil BLE fornecido.
"""

class JarvisAiService {

    private fun buildSystemInstruction(projectNotes: List<UserProjectNoteEntity>): Content {
        val text = buildString {
            append(BASE_SYSTEM_INSTRUCTION.trim())
            if (projectNotes.isNotEmpty()) {
                append("\n\nMemória de projetos salva localmente pelo usuário (use como contexto quando relevante):\n")
                projectNotes.take(10).forEach { note ->
                    append("- ${note.title}: ${note.content}\n")
                }
            }
        }
        return content { text(text) }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private val defaultPrimaryModel by lazy {
        createModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemInstruction = buildSystemInstruction(emptyList())
        )
    }

    private val defaultFallbackModel by lazy {
        createModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemInstruction = buildSystemInstruction(emptyList())
        )
    }

    private val blueprintPrimaryModel by lazy {
        createModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemInstruction = content { text(BLUEPRINT_SYSTEM_INSTRUCTION.trim()) }
        )
    }

    private val blueprintFallbackModel by lazy {
        createModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemInstruction = content { text(BLUEPRINT_SYSTEM_INSTRUCTION.trim()) }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun sendMessageStream(
        userPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        projectNotes: List<UserProjectNoteEntity>,
        onFirstChunk: () -> Unit,
        onStreamingText: (String) -> Unit
    ): String {
        val primary: GenerativeModel
        val fallback: GenerativeModel
        if (projectNotes.isEmpty()) {
            primary = defaultPrimaryModel
            fallback = defaultFallbackModel
        } else {
            val instruction = buildSystemInstruction(projectNotes)
            primary = createModel(PRIMARY_MODEL, ThinkingLevel.LOW, instruction)
            fallback = createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, instruction)
        }

        val chatHistory = historyMessages
            .filter { !it.isError && it.content.isNotBlank() }
            .takeLast(MAX_HISTORY_MESSAGES)
            .map { msg ->
                val role = if (msg.role == MessageRole.USER.name) "user" else "model"
                content(role) { text(msg.content) }
            }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            var emittedFirst = false
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!emittedFirst) {
                        emittedFirst = true
                        onFirstChunk()
                    }
                    accumulated.append(delta)
                    onStreamingText(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateCompanionBlueprintStream(
        deviceSummary: String,
        targetPlatform: String,
        userGoal: String,
        onStreamingText: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("ALVO SOLICITADO: $targetPlatform")
            appendLine("OBJETIVO DO USUÁRIO: $userGoal")
            appendLine()
            appendLine("DADOS REAIS DO DISPOSITIVO:")
            appendLine(deviceSummary)
            appendLine()
            appendLine(
                when (targetPlatform) {
                    "Diagnóstico BLE" ->
                        "Entregue um diagnóstico técnico honesto explicando: (1) o que realmente está acessível via BLE neste perfil, (2) limitações de firmware/sistema fechado, (3) quais recursos companion podem ser construídos de verdade."
                    "App Wear OS" ->
                        "Gere um código inicial funcional em Kotlin + Jetpack Compose para Wear OS implementando a função desejada (pronto para revisar e compilar no Android Studio), mais um resumo dos requisitos."
                    "ESP32 / DIY" ->
                        "Gere um firmware inicial realista em Arduino/C++ para ESP32 (com BLE GATT / UART) implementando a função desejada para hardware aberto ou reator físico IRON KITSUNE."
                    else ->
                        "Crie um plano técnico de integração BLE GATT para conectar esse dispositivo ao JARVIS no Android (UUIDs relevantes, fluxo de leitura/escrita/notificação e limitações reais)."
                }
            )
        }

        return runWithFallback(blueprintPrimaryModel, blueprintFallbackModel) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onStreamingText(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
