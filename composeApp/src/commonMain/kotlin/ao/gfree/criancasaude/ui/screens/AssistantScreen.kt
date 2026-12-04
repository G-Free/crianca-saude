package ao.gfree.criancasaude.ui.screens

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

import ao.gfree.criancasaude.platform.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.ui.assistant.AssistantUiState
import ao.gfree.criancasaude.ui.assistant.AssistantViewModel
import ao.gfree.criancasaude.ui.i18n.AppLanguage
import ao.gfree.criancasaude.ui.i18n.LocalAppStrings
import ao.gfree.criancasaude.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
  child: Child,
  childContextSummary: String,
  language: AppLanguage,
  onBack: () -> Unit,
  onOpenSos: () -> Unit,
  viewModel: AssistantViewModel,
  consentGranted: Boolean,
  isSignedIn: Boolean,
  onGrantConsent: () -> Unit,
) {
  BackHandler { onBack() }

  val strings = LocalAppStrings.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val messages by viewModel.messages.collectAsStateWithLifecycle()
  var inputText by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  val isBusy = uiState is AssistantUiState.Loading || uiState is AssistantUiState.Streaming

  LaunchedEffect(messages.size, uiState) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
    }
  }

  val quickActions = remember(child.id) {
    listOf(
      "Resumir histórico clínico" to "Faz um resumo organizado do histórico clínico atual de da criança, destacando pontos fortes e cuidados a manter.",
      "Pendências preventivas" to "Identifica vacinas em atraso ou próximas, marcos por observar e cuidados preventivos pendentes para a criança.",
      "Perguntas para consulta" to "Prepara 5 perguntas práticas e objetivas para os pais levarem à próxima consulta pediátrica da criança.",
      "Explicar termos médicos" to "Explica de forma simples o que significam termos como 'Eutrófico', 'PAV', 'Hemograma' e 'Gota Espessa' no boletim infantil."
    )
  }

  if (!isSignedIn || !consentGranted) {
    AssistantConsentGate(isSignedIn = isSignedIn, onGrantConsent = onGrantConsent, onBack = onBack)
    return
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(strings.assistantTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(
              text = "${child.fullName} • Acompanhamento Inteligente",
              style = MaterialTheme.typography.labelSmall,
              color = Blue700
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("assistant_back_button")
          ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Voltar")
          }
        },
        actions = {
          if (messages.isNotEmpty()) {
            IconButton(
              onClick = { viewModel.clearConversation() },
              modifier = Modifier.testTag("assistant_clear_button")
            ) {
              Icon(Icons.Default.DeleteSweep, contentDescription = "Limpar conversa")
            }
          }
          FilledTonalButton(
            onClick = onOpenSos,
            colors = ButtonDefaults.filledTonalButtonColors(
              containerColor = EmergencyRedContainer,
              contentColor = EmergencyRedText
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.padding(end = 8.dp)
          ) {
            Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("SOS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    }
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
        .background(MaterialTheme.colorScheme.background)
    ) {
      // Mandatory Non-Diagnostic Clinical Safety Guardrail Banner
      Surface(
        color = Amber100,
        border = BorderStroke(1.dp, Amber600.copy(alpha = 0.4f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp)
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.HealthAndSafety,
            contentDescription = null,
            tint = Amber700,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = "Apoio informativo: O Crescer+ Assistente não faz diagnósticos nem recomenda doses de medicamentos. Em sinais graves, procure atendimento médico ou use o SOS.",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = Slate800
          )
        }
      }

      // Quick Prompt Chips
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        quickActions.forEachIndexed { idx, (label, prompt) ->
          AssistChip(
            onClick = {
              if (!isBusy) {
                viewModel.sendMessage(prompt, childContextSummary, language, listOf(child.fullName))
              }
            },
            label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = Blue700,
                modifier = Modifier.size(15.dp)
              )
            },
            enabled = !isBusy,
            modifier = Modifier.testTag("assistant_quick_chip_$idx")
          )
        }
      }

      // Messages & Streaming Thread
      LazyColumn(
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 10.dp)
      ) {
        if (messages.isEmpty() && uiState is AssistantUiState.Idle) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, Blue100)
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Surface(shape = CircleShape, color = Blue50, modifier = Modifier.size(36.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Blue700, modifier = Modifier.size(20.dp))
                    }
                  }
                  Column {
                    Text(
                      text = "Olá! Como posso ajudar com ${child.fullName}?",
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                      text = "Contexto clínico carregado automaticamente",
                      style = MaterialTheme.typography.labelSmall,
                      color = Emerald700
                    )
                  }
                }
                Text(
                  text = "• Explicar termos técnicos de exames e receitas\n" +
                    "• Resumir vacinas PAV, peso/altura e consultas\n" +
                    "• Organizar perguntas para a próxima visita ao pediatra\n" +
                    "• Alertar sobre pendências preventivas registadas",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }

        items(messages, key = { it.id }) { msg ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
          ) {
            Surface(
              shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (msg.isUser) 16.dp else 4.dp,
                bottomEnd = if (msg.isUser) 4.dp else 16.dp
              ),
              color = if (msg.isUser) Blue700 else MaterialTheme.colorScheme.surface,
              border = if (msg.isUser) null else BorderStroke(1.dp, Slate200),
              modifier = Modifier.widthIn(max = 310.dp)
            ) {
              Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp)
              )
            }
          }
        }

        if (uiState is AssistantUiState.Loading) {
          item {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(vertical = 6.dp)
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text(
                text = "A analisar dados clínicos com segurança...",
                style = MaterialTheme.typography.bodySmall,
                color = Blue700
              )
            }
          }
        }

        if (uiState is AssistantUiState.Streaming) {
          val partial = (uiState as AssistantUiState.Streaming).partialText
          item {
            Surface(
              shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, Blue100),
              modifier = Modifier.widthIn(max = 310.dp)
            ) {
              Text(
                text = partial,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp)
              )
            }
          }
        }

        if (uiState is AssistantUiState.Error) {
          val errMessage = (uiState as AssistantUiState.Error).message
          item {
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .testTag("assistant_error_card"),
              shape = RoundedCornerShape(12.dp),
              colors = CardDefaults.cardColors(containerColor = EmergencyRedContainer),
              border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.4f))
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = errMessage,
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = EmergencyRedText
                )
                OutlinedButton(
                  onClick = { viewModel.retryLastMessage(language) },
                  border = BorderStroke(1.dp, EmergencyRedText)
                ) {
                  Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmergencyRedText)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Tentar Novamente", color = EmergencyRedText, fontSize = 12.sp)
                }
              }
            }
          }
        }
      }

      // Composer Bar
      Surface(
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            placeholder = { Text("Escreva sobre exames, vacinas ou dúvidas...", fontSize = 13.sp) },
            maxLines = 3,
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("assistant_input_field")
          )

          IconButton(
            onClick = {
              val prompt = inputText.trim()
              if (prompt.isNotBlank() && !isBusy) {
                inputText = ""
                viewModel.sendMessage(prompt, childContextSummary, language, listOf(child.fullName))
              }
            },
            enabled = inputText.isNotBlank() && !isBusy,
            modifier = Modifier
              .size(48.dp)
              .background(
                color = if (inputText.isNotBlank() && !isBusy) Blue700 else Slate300,
                shape = CircleShape
              )
              .testTag("assistant_send_button")
          ) {
            Icon(
              imageVector = Icons.Default.Send,
              contentDescription = "Enviar pergunta",
              tint = Color.White,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }
  }
}


@Composable
private fun AssistantConsentGate(isSignedIn: Boolean, onGrantConsent: () -> Unit, onBack: () -> Unit) {
  Surface(Modifier.fillMaxSize()) {
    Column(
      Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
      Text("Assistente IA — consentimento", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
      Text(
        if (!isSignedIn) "O assistente usa um serviço na nuvem e requer sessão iniciada."
        else "Para responder, o assistente envia ao modelo de IA (Google Gemini) um resumo clínico pseudonimizado: " +
          "idade em meses, sexo, vacinas, medições, alergias, medicação e antecedentes — sem nome, contactos, data de nascimento ou unidade de saúde. " +
          "As respostas são informativas e não substituem o pediatra. Pode revogar este consentimento a qualquer momento em Mais › Consentimentos.",
        style = MaterialTheme.typography.bodyMedium
      )
      if (isSignedIn) {
        Button(onClick = onGrantConsent, modifier = Modifier.fillMaxWidth().testTag("assistant_consent_accept")) { Text("Aceito e quero usar o assistente") }
      }
      TextButton(onClick = onBack) { Text("Voltar") }
    }
  }
}
