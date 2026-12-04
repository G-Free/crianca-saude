package ao.gfree.criancasaude.ui.auth

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*
import ao.gfree.criancasaude.data.remote.AuthService
import criancasaude.composeapp.generated.resources.Res
import criancasaude.composeapp.generated.resources.img_bebes_logo
import org.jetbrains.compose.resources.painterResource

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Ações de autenticação fornecidas pela app; a UI não fala com o servidor diretamente. */
interface AuthActions {
  val supportsApple: Boolean
  suspend fun signInEmail(email: String, password: String): Result<Unit>
  /** Devolve true quando é preciso introduzir o código de 6 dígitos enviado por e-mail. */
  suspend fun signUpEmail(email: String, password: String, displayName: String): Result<Boolean>
  suspend fun verifyEmailCode(email: String, code: String): Result<Unit>
  suspend fun resendEmailCode(email: String): Result<Unit>
  suspend fun resetPassword(email: String): Result<Unit>
  suspend fun confirmPasswordReset(email: String, code: String, newPassword: String): Result<Unit>
  suspend fun signInGoogle(): Result<Unit>
  suspend fun signInApple(): Result<Unit>
  suspend fun signInMicrosoft(): Result<Unit>
  suspend fun sendPhoneCode(phoneNumber: String): Result<ao.gfree.criancasaude.data.remote.PhoneCodeStep>
  suspend fun confirmPhoneCode(verificationId: String, code: String): Result<Unit>
}

val LocalAuthActions = staticCompositionLocalOf<AuthActions> { error("AuthActions não fornecido") }

@Composable
fun AuthGateScreen(
  onAuthSuccess: () -> Unit = {}
) {
  val context = LocalPlatform.current
  val auth = LocalAuthActions.current
  val coroutineScope = rememberCoroutineScope()

  var selectedTab by remember { mutableStateOf(0) } // 0: Entrar, 1: Registar
  var parentName by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var successMessage by remember { mutableStateOf<String?>(null) }
  var showForgotPasswordDialog by remember { mutableStateOf(false) }
  /** E-mail à espera do código de confirmação (null = diálogo fechado). */
  var pendingCodeEmail by remember { mutableStateOf<String?>(null) }

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp, vertical = 24.dp),
      contentAlignment = Alignment.Center
    ) {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 480.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          // App Logo and Title
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(72.dp)
          ) {
            Image(
              painter = painterResource(Res.drawable.img_bebes_logo),
              contentDescription = "Logótipo CriançaSaúde Katondo",
              modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
            )
          }

          Text(
            text = "Crescer+ Saúde",
            style = MaterialTheme.typography.headlineSmall.copy(
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary
            )
          )

          Text(
            text = "Cada etapa do crescimento merece ser acompanhada.\nCaderneta pediátrica digital CriançaSaúde.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          // Error or Success Banner
          if (errorMessage != null) {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = errorMessage ?: "",
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(10.dp)
              )
            }
          }

          if (successMessage != null) {
            Card(
              colors = CardDefaults.cardColors(containerColor = Color(0xFFDCFCE7)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = successMessage ?: "",
                color = Color(0xFF15803D),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(10.dp)
              )
            }
          }

          Text(
            "Entrar ou criar conta com",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.fillMaxWidth()
          )
          SocialSignInButtons(
            onAuthSuccess = onAuthSuccess,
            onAuthError = { errorMessage = it }
          )

          OrDivider("OU COM E-MAIL")

          // Tabs: Iniciar Sessão vs Criar Conta
          TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clip(RoundedCornerShape(12.dp))
          ) {
            Tab(
              selected = selectedTab == 0,
              onClick = {
                selectedTab = 0
                errorMessage = null
                successMessage = null
              },
              text = { Text("Iniciar Sessão", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) }
            )
            Tab(
              selected = selectedTab == 1,
              onClick = {
                selectedTab = 1
                errorMessage = null
                successMessage = null
              },
              text = { Text("Criar Conta", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) }
            )
          }

          // Form fields based on tab
          if (selectedTab == 1) {
            // Registration mode: Parent Name
            OutlinedTextField(
              value = parentName,
              onValueChange = { parentName = it },
              label = { Text("Nome do Pai / Mãe / Encarregado") },
              placeholder = { Text("Ex: Maria Teresa Paulo") },
              leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("parent_name_input")
            )
          }

          // Email Field
          OutlinedTextField(
            value = email,
            onValueChange = { email = it.trim() },
            label = { Text("E-mail dos Pais") },
            placeholder = { Text("exemplo@email.com") },
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
          )

          // Password Field
          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Palavra-passe") },
            placeholder = { Text(if (selectedTab == 1) "Mínimo 10 caracteres, letras e números" else "A sua palavra-passe") },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                  imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                  contentDescription = if (passwordVisible) "Ocultar senha" else "Mostrar senha"
                )
              }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (selectedTab == 1) ImeAction.Next else ImeAction.Done),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
          )

          if (selectedTab == 1) {
            // Confirm Password Field
            OutlinedTextField(
              value = confirmPassword,
              onValueChange = { confirmPassword = it },
              label = { Text("Confirmar Palavra-passe") },
              leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null) },
              visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("auth_confirm_password_input")
            )
          }

          if (selectedTab == 0) {
            // Forgot Password Link
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End
            ) {
              Text(
                text = "Esqueceu-se da palavra-passe?",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                  .clickable { showForgotPasswordDialog = true }
                  .padding(vertical = 2.dp)
              )
            }
          }

          // Main Submit Button: Login or Register
          Button(
            onClick = {
              errorMessage = null
              successMessage = null

              if (email.isBlank() || !email.contains("@") || !email.contains(".")) {
                errorMessage = "Por favor, introduza um e-mail válido."
                return@Button
              }
              if (selectedTab == 1) {
                AuthService.validatePassword(password)?.let {
                  errorMessage = it
                  return@Button
                }
                if (password != confirmPassword) {
                  errorMessage = "As palavras-passe introduzidas não coincidem."
                  return@Button
                }
              } else if (password.isBlank()) {
                errorMessage = "Introduza a palavra-passe."
                return@Button
              }
              isLoading = true
              coroutineScope.launch {
                if (selectedTab == 1) {
                  auth.signUpEmail(email, password, parentName.trim())
                    .onSuccess { needsCode -> if (needsCode) pendingCodeEmail = email else onAuthSuccess() }
                    .onFailure { errorMessage = it.message }
                } else {
                  auth.signInEmail(email, password)
                    .onSuccess { onAuthSuccess() }
                    .onFailure { e ->
                      if ((e as? ao.gfree.criancasaude.data.remote.AuthException)?.needsEmailCode == true) {
                        auth.resendEmailCode(email)
                        pendingCodeEmail = email
                      } else {
                        errorMessage = e.message
                      }
                    }
                }
                isLoading = false
              }
            },
            enabled = !isLoading,
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("auth_submit_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
          ) {
            if (isLoading) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
              )
            } else {
              Icon(
                imageVector = if (selectedTab == 0) Icons.Default.Login else Icons.Default.PersonAdd,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (selectedTab == 0) "Entrar com E-mail" else "Criar Conta de Encarregado",
                fontWeight = FontWeight.Bold
              )
            }
          }

          Text(
            text = "É necessária uma conta para usar a app. Os dados ficam guardados na sua conta (acesso exclusivo seu) e cifrados neste dispositivo.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
          )
        }
      }
    }
  }

  pendingCodeEmail?.let { target ->
    EmailCodeDialog(
      email = target,
      onDismiss = { pendingCodeEmail = null },
      onVerified = {
        pendingCodeEmail = null
        onAuthSuccess()
      },
    )
  }

  if (showForgotPasswordDialog) {
    PasswordResetDialog(
      initialEmail = email,
      onDismiss = { showForgotPasswordDialog = false },
      onDone = {
        showForgotPasswordDialog = false
        successMessage = "Palavra-passe alterada. Sessão iniciada."
        onAuthSuccess()
      },
    )
  }
}

/** Campo para o código de 6 dígitos enviado por e-mail ou SMS. */
@Composable
fun OtpCodeField(code: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
  OutlinedTextField(
    value = code,
    onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(6)) },
    label = { Text("Código de 6 dígitos") },
    placeholder = { Text("000000") },
    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
    singleLine = true,
    textStyle = MaterialTheme.typography.titleLarge.copy(letterSpacing = 6.sp, textAlign = TextAlign.Center),
    modifier = modifier.fillMaxWidth().testTag("otp_code_input"),
  )
}

/** Confirmação da conta: o utilizador introduz o código recebido por e-mail. */
@Composable
fun EmailCodeDialog(email: String, onDismiss: () -> Unit, onVerified: () -> Unit) {
  val auth = LocalAuthActions.current
  val scope = rememberCoroutineScope()
  var code by remember { mutableStateOf("") }
  var loading by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  var info by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!loading) onDismiss() },
    title = { Text("Confirme o seu e-mail", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          "Enviámos um código de 6 dígitos para $email. Introduza-o para ativar a conta. Se não o encontrar, veja a pasta de spam.",
          style = MaterialTheme.typography.bodySmall,
        )
        OtpCodeField(code, { code = it; error = null })
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        info?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        TextButton(
          onClick = {
            scope.launch {
              auth.resendEmailCode(email)
                .onSuccess { info = "Novo código enviado." }
                .onFailure { error = it.message }
            }
          },
          enabled = !loading,
        ) { Text("Reenviar código") }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          loading = true
          scope.launch {
            auth.verifyEmailCode(email, code)
              .onSuccess { onVerified() }
              .onFailure { error = it.message }
            loading = false
          }
        },
        enabled = !loading && code.length == 6,
      ) {
        if (loading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        else Text("Confirmar")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Cancelar") } },
  )
}

/** Recuperação da palavra-passe em dois passos: pedir o código por e-mail e definir a nova palavra-passe. */
@Composable
fun PasswordResetDialog(initialEmail: String, onDismiss: () -> Unit, onDone: () -> Unit) {
  val auth = LocalAuthActions.current
  val scope = rememberCoroutineScope()
  var resetEmail by remember { mutableStateOf(initialEmail) }
  var codeSent by remember { mutableStateOf(false) }
  var code by remember { mutableStateOf("") }
  var newPassword by remember { mutableStateOf("") }
  var loading by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!loading) onDismiss() },
    title = { Text("Recuperar palavra-passe", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!codeSent) {
          Text(
            "Introduza o e-mail da sua conta. Se existir, enviaremos um código de 6 dígitos.",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = resetEmail,
            onValueChange = { resetEmail = it.trim() },
            label = { Text("E-mail") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        } else {
          Text(
            "Se existir uma conta com $resetEmail, recebeu um código. Introduza-o e escolha a nova palavra-passe.",
            style = MaterialTheme.typography.bodySmall,
          )
          OtpCodeField(code, { code = it; error = null })
          OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it },
            label = { Text("Nova palavra-passe") },
            placeholder = { Text("Mínimo 10 caracteres, letras e números") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          error = null
          if (!codeSent) {
            if (!resetEmail.contains("@") || !resetEmail.contains(".")) {
              error = "Introduza um e-mail válido."
              return@Button
            }
            loading = true
            scope.launch {
              auth.resetPassword(resetEmail)
              codeSent = true
              loading = false
            }
          } else {
            AuthService.validatePassword(newPassword)?.let { error = it; return@Button }
            loading = true
            scope.launch {
              auth.confirmPasswordReset(resetEmail, code, newPassword)
                .onSuccess { onDone() }
                .onFailure { error = it.message }
              loading = false
            }
          }
        },
        enabled = !loading && (!codeSent || code.length == 6),
      ) {
        if (loading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        else Text(if (codeSent) "Alterar palavra-passe" else "Enviar código")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Cancelar") } },
  )
}
