package ao.gfree.criancasaude.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ao.gfree.criancasaude.data.remote.PhoneCodeStep
import kotlinx.coroutines.launch

/** Métodos disponíveis para entrar ou criar conta (a conta é criada automaticamente no primeiro acesso). */
enum class SignInMethod { GOOGLE, APPLE, MICROSOFT, PHONE }

@Composable
private fun ProviderButton(
  label: String,
  icon: ImageVector?,
  tag: String,
  loading: Boolean,
  enabled: Boolean,
  dark: Boolean = false,
  onClick: () -> Unit,
) {
  val colors = if (dark) ButtonDefaults.outlinedButtonColors(containerColor = Color.Black, contentColor = Color.White)
  else ButtonDefaults.outlinedButtonColors()
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    colors = colors,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth().height(50.dp).testTag(tag),
  ) {
    if (loading) {
      CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    } else {
      if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
      } else {
        Text("", fontWeight = FontWeight.Bold) // logótipo Apple (só visível em sistemas Apple)
        Spacer(Modifier.width(6.dp))
      }
      Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
    }
  }
}

/**
 * Botões "Continuar com …". Servem tanto para entrar como para criar conta:
 * se ainda não existir conta, o Firebase cria-a automaticamente.
 */
@Composable
fun SocialSignInButtons(
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val actions = LocalAuthActions.current
  val scope = rememberCoroutineScope()
  var busy by remember { mutableStateOf<SignInMethod?>(null) }
  var showPhone by remember { mutableStateOf(false) }

  fun run(method: SignInMethod, block: suspend () -> Result<Unit>) {
    busy = method
    scope.launch {
      block().onSuccess { onAuthSuccess() }.onFailure { onAuthError(it.message ?: "Não foi possível iniciar sessão.") }
      busy = null
    }
  }

  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    ProviderButton("Continuar com Google", Icons.Default.AccountCircle, "google_signin_button", busy == SignInMethod.GOOGLE, busy == null) {
      run(SignInMethod.GOOGLE) { actions.signInGoogle() }
    }
    ProviderButton("Continuar com a Apple", null, "apple_signin_button", busy == SignInMethod.APPLE, busy == null, dark = true) {
      run(SignInMethod.APPLE) { actions.signInApple() }
    }
    ProviderButton("Continuar com Microsoft (Outlook)", Icons.Default.Window, "microsoft_signin_button", busy == SignInMethod.MICROSOFT, busy == null) {
      run(SignInMethod.MICROSOFT) { actions.signInMicrosoft() }
    }
    ProviderButton("Continuar com número de telemóvel", Icons.Default.PhoneAndroid, "phone_signin_button", busy == SignInMethod.PHONE, busy == null) {
      showPhone = true
    }
    Text(
      "Se ainda não tiver conta, é criada automaticamente.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
  }

  if (showPhone) {
    PhoneSignInDialog(
      onDismiss = { showPhone = false },
      onSignedIn = { showPhone = false; onAuthSuccess() },
    )
  }
}

/** Entrada por SMS: número → código de 6 dígitos. */
@Composable
fun PhoneSignInDialog(onDismiss: () -> Unit, onSignedIn: () -> Unit) {
  val actions = LocalAuthActions.current
  val scope = rememberCoroutineScope()
  var phone by remember { mutableStateOf("+244 ") }
  var code by remember { mutableStateOf("") }
  var step by remember { mutableStateOf<PhoneCodeStep?>(null) }
  var loading by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }

  fun sendCode() {
    loading = true; error = null
    scope.launch {
      actions.sendPhoneCode(phone)
        .onSuccess { s -> if (s.signedIn) onSignedIn() else step = s }
        .onFailure { error = it.message }
      loading = false
    }
  }

  AlertDialog(
    onDismissRequest = { if (!loading) onDismiss() },
    title = { Text("Entrar com o telemóvel", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val current = step
        if (current == null) {
          Text("Enviaremos um código por SMS para confirmar o número. Podem aplicar-se custos do operador.", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(
            value = phone,
            onValueChange = { v -> phone = v.filter { it.isDigit() || it == '+' || it == ' ' }.take(20) },
            label = { Text("Número de telemóvel") },
            placeholder = { Text("+244 9XX XXX XXX") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().testTag("phone_number_input"),
          )
        } else {
          Text("Introduza o código de 6 dígitos enviado para ${phone.trim()}.", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(
            value = code,
            onValueChange = { v -> code = v.filter { it.isDigit() }.take(6) },
            label = { Text("Código SMS") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth().testTag("phone_code_input"),
          )
          TextButton(onClick = { code = ""; sendCode() }, enabled = !loading) { Text("Reenviar código") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      val current = step
      Button(
        enabled = !loading && (current == null || code.length == 6),
        onClick = {
          if (current == null) sendCode()
          else {
            loading = true; error = null
            scope.launch {
              actions.confirmPhoneCode(current.verificationId, code).onSuccess { onSignedIn() }.onFailure { error = it.message }
              loading = false
            }
          }
        },
      ) {
        if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        else Text(if (current == null) "Enviar código" else "Confirmar")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Cancelar") } },
  )
}

@Composable
fun OrDivider(label: String) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    Text(" $label ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
  }
}
