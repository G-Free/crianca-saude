package ao.gfree.criancasaude.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ao.gfree.criancasaude.core.newId
import ao.gfree.criancasaude.data.remote.AssistantRequest
import ao.gfree.criancasaude.data.remote.ChatTurn
import ao.gfree.criancasaude.ui.i18n.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AssistantChatMessage(
  val id: String = newId(),
  val isUser: Boolean,
  val text: String,
)

sealed interface AssistantUiState {
  data object Idle : AssistantUiState
  data object Loading : AssistantUiState
  data class Streaming(val partialText: String) : AssistantUiState
  data class Success(val lastResponse: String) : AssistantUiState
  data class Error(val message: String) : AssistantUiState
}

/**
 * O modelo de IA é chamado através de uma Cloud Function (App Check + autenticação + verificação
 * de consentimento no servidor). O nome da criança é removido das perguntas antes do envio.
 */
class AssistantViewModel(
  private val send: suspend (AssistantRequest) -> String,
) : ViewModel() {
  private val _uiState = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
  val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()
  private val _messages = MutableStateFlow<List<AssistantChatMessage>>(emptyList())
  val messages: StateFlow<List<AssistantChatMessage>> = _messages.asStateFlow()

  private val history = mutableListOf<ChatTurn>()
  private var lastFailed: Triple<String, String, List<String>>? = null

  fun sendMessage(userPrompt: String, childContextSummary: String, language: AppLanguage = AppLanguage.PT, namesToHide: List<String> = emptyList()) {
    val clean = userPrompt.trim().take(2000)
    if (clean.isBlank() || _uiState.value is AssistantUiState.Loading) return
    _messages.value = _messages.value + AssistantChatMessage(isUser = true, text = clean)
    _uiState.value = AssistantUiState.Loading
    lastFailed = Triple(clean, childContextSummary, namesToHide)
    val outgoing = pseudonymize(clean, namesToHide)
    viewModelScope.launch {
      try {
        val reply = send(AssistantRequest(outgoing, childContextSummary, language.code, history.takeLast(10)))
        if (reply.isBlank()) {
          _uiState.value = AssistantUiState.Error("O assistente não devolveu texto. Tente reformular a pergunta.")
        } else {
          history += ChatTurn("user", outgoing)
          history += ChatTurn("model", reply.take(4000))
          _messages.value = _messages.value + AssistantChatMessage(isUser = false, text = reply)
          _uiState.value = AssistantUiState.Success(reply)
          lastFailed = null
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _uiState.value = AssistantUiState.Error(e.message ?: "Falha ao obter resposta do assistente.")
      }
    }
  }

  fun retryLastMessage(language: AppLanguage) {
    val (prompt, ctx, names) = lastFailed ?: return
    _messages.value = _messages.value.dropLast(1)
    _uiState.value = AssistantUiState.Idle
    sendMessage(prompt, ctx, language, names)
  }

  fun clearConversation() {
    history.clear()
    _messages.value = emptyList()
    _uiState.value = AssistantUiState.Idle
  }

  companion object {
    /** Substitui o nome (e partes do nome) da criança por "a criança". */
    fun pseudonymize(text: String, names: List<String>): String {
      var out = text
      names.flatMap { full -> listOf(full) + full.split(" ").filter { it.length >= 3 } }
        .filter { it.isNotBlank() }
        .sortedByDescending { it.length }
        .forEach { n -> out = out.replace(n, "a criança", ignoreCase = true) }
      return out
    }
  }
}
