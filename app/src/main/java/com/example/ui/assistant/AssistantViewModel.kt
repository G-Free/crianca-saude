package com.example.ui.assistant

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ui.i18n.AppLanguage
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "AssistantViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

data class AssistantChatMessage(
  val id: String = UUID.randomUUID().toString(),
  val isUser: Boolean,
  val text: String
)

sealed interface AssistantUiState {
  data object Idle : AssistantUiState
  data object Loading : AssistantUiState
  data class Streaming(val partialText: String) : AssistantUiState
  data class Success(val lastResponse: String) : AssistantUiState
  data class Error(val message: String) : AssistantUiState
}

class AssistantViewModel : ViewModel() {

  private val clinicalSystemInstruction: Content by lazy {
    content {
      text(
        """
        És o "Crescer+ Assistente", um assistente de apoio informativo para pais, encarregados de educação e profissionais de saúde na plataforma Crescer+ Saúde (contexto Angola / PAV).
        Funções permitidas:
        1. Explicar termos médicos, resultados de análises e siglas clínicas em linguagem simples e acessível.
        2. Resumir o histórico clínico registado da criança (vacinas PAV, crescimento, alergias, consultas, marcos).
        3. Sugerir perguntas úteis para levar à próxima consulta pediátrica.
        4. Identificar registos preventivos pendentes (vacinas em atraso ou próximas, marcos por observar, retornos).

        REGRAS DE SEGURANÇA CLÍNICA OBRIGATÓRIAS:
        - NUNCA faças diagnósticos médicos nem afirmes que a criança tem uma doença específica.
        - NUNCA prescrevas medicamentos nem calcules ou recomendes dosagens (ml, mg, gotas).
        - Se o utilizador descrever sinais de alarme (febre alta persistente, dificuldade respiratória, convulsões, prostração extrema, desidratação grave ou reação alérgica severa), recomenda avaliação médica presencial imediata ou utilização do botão SOS de emergência.
        - Responde de forma empática, estruturada com tópicos curtos, no idioma da pergunta (Português, Inglês ou Francês) e termina lembrando que não substituis o médico pediatra.
        """.trimIndent()
      )
    }
  }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = clinicalSystemInstruction
    )

  private val primaryModel by lazy {
    // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL with HTTP 400; LOW keeps latency low safely.
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val _uiState = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
  val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

  private val _messages = MutableStateFlow<List<AssistantChatMessage>>(emptyList())
  val messages: StateFlow<List<AssistantChatMessage>> = _messages.asStateFlow()

  private val modelHistory = mutableListOf<Content>()
  private var lastFailedPrompt: String? = null
  private var lastFailedChildContext: String = ""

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
    block: suspend (GenerativeModel) -> T
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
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
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  fun sendMessage(
    userPrompt: String,
    childContextSummary: String,
    language: AppLanguage = AppLanguage.PT
  ) {
    val cleanPrompt = userPrompt.trim()
    if (cleanPrompt.isBlank()) return
    if (_uiState.value is AssistantUiState.Loading || _uiState.value is AssistantUiState.Streaming) return

    lastFailedPrompt = cleanPrompt
    lastFailedChildContext = childContextSummary

    _messages.value = _messages.value + AssistantChatMessage(isUser = true, text = cleanPrompt)
    _uiState.value = AssistantUiState.Loading

    val languageHint = when (language) {
      AppLanguage.PT -> "Responda em Português."
      AppLanguage.EN -> "Reply in English."
      AppLanguage.FR -> "Répondez en Français."
    }

    val enrichedPrompt = """
      [Contexto Clínico Atual da Criança]
      $childContextSummary
      
      [Instrução de Idioma]: $languageHint
      [Pergunta do Utilizador]:
      $cleanPrompt
    """.trimIndent()

    viewModelScope.launch {
      try {
        val replyText = runWithFallback { model ->
          val chat = model.startChat(history = modelHistory.toList())
          val buffer = StringBuilder()
          chat.sendMessageStream(enrichedPrompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
              buffer.append(delta)
              _uiState.value = AssistantUiState.Streaming(buffer.toString())
            }
          }
          buffer.toString()
        }

        if (replyText.isNotBlank()) {
          modelHistory.add(content("user") { text(enrichedPrompt) })
          modelHistory.add(content("model") { text(replyText) })
          _messages.value = _messages.value + AssistantChatMessage(isUser = false, text = replyText)
          _uiState.value = AssistantUiState.Success(replyText)
          lastFailedPrompt = null
        } else {
          _uiState.value = AssistantUiState.Error("O assistente não devolveu texto. Tente reformular a pergunta.")
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Assistant request timed out after fallback attempt", e)
        _uiState.value = AssistantUiState.Error(
          "Tempo limite excedido ao contactar o Crescer+ Assistente. Verifique a ligação e tente novamente."
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Assistant generation failed", e)
        _uiState.value = AssistantUiState.Error(
          e.localizedMessage ?: "Falha ao obter resposta do Crescer+ Assistente."
        )
      }
    }
  }

  fun retryLastMessage(language: AppLanguage) {
    val prompt = lastFailedPrompt ?: return
    sendMessage(prompt, lastFailedChildContext, language)
  }

  fun clearConversation() {
    modelHistory.clear()
    _messages.value = emptyList()
    _uiState.value = AssistantUiState.Idle
  }
}
