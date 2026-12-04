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

/** Ações de autenticação fornecidas pela app (ver AppViewModel); a UI não fala com o Firebase diretamente. */
interface AuthActions {
  val supportsApple: Boolean
  suspend fun signInEmail(email: String, password: String): Result<Unit>
  suspend fun signUpEmail(email: String, password: String, displayName: String): Result<Unit>
  suspend fun resetPassword(email: String): Result<Unit>
  suspend fun signInGoogle(): Result<Unit>
  suspend fun signInApple(): Result<Unit>
}

val LocalAuthActions = staticCompositionLocalOf<AuthActions> { error("AuthActions não fornecido") }

@Composable
fun AppleSignInButton(
  modifier: Modifier = Modifier,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit
) {
  val actions = LocalAuthActions.current
  if (!actions.supportsApple) return
  val scope = rememberCoroutineScope()
  var isLoading by remember { mutableStateOf(false) }
  Button(
    onClick = {
      isLoading = true
      scope.launch {
        actions.signInApple()
          .onSuccess { onAuthSuccess() }
          .onFailure { onAuthError(it.message ?: "Não foi possível iniciar sessão com a Apple.") }
        isLoading = false
      }
    },
    enabled = !isLoading,
    colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
    modifier = modifier.fillMaxWidth().height(50.dp).testTag("apple_signin_button"),
    shape = RoundedCornerShape(12.dp)
  ) {
    Text("Continuar com a Apple", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
  }
}

@Composable
fun GoogleSignInButton(
  modifier: Modifier = Modifier,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit
) {
  val actions = LocalAuthActions.current
  val coroutineScope = rememberCoroutineScope()
  var isLoading by remember { mutableStateOf(false) }

  OutlinedButton(
    onClick = {
      isLoading = true
      coroutineScope.launch {
        actions.signInGoogle()
          .onSuccess { onAuthSuccess() }
          .onFailure { onAuthError(it.message ?: "Não foi possível iniciar sessão com a Google.") }
        isLoading = false
      }
    },
    enabled = !isLoading,
    modifier = modifier
      .fillMaxWidth()
      .height(50.dp)
      .testTag("google_signin_button"),
    shape = RoundedCornerShape(12.dp)
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        color = MaterialTheme.colorScheme.primary,
        strokeWidth = 2.dp
      )
    } else {
      Icon(
        imageVector = Icons.Default.AccountCircle,
        contentDescription = "Ícone Google",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp)
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "Entrar com Conta Google",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
      )
    }
  }
}

@Composable
fun AuthGateScreen(
  onContinueOffline: () -> Unit,
  onAuthSuccess: () -> Unit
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
            placeholder = { Text("Mínimo 6 caracteres") },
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
                val result = if (selectedTab == 1) auth.signUpEmail(email, password, parentName.trim())
                else auth.signInEmail(email, password)
                isLoading = false
                result
                  .onSuccess {
                    if (selectedTab == 1) context.toast("Conta criada. Enviámos um e-mail de confirmação.", long = true)
                    onAuthSuccess()
                  }
                  .onFailure { errorMessage = it.message }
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

          // Divider with "OU"
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Text(
              text = " OU ",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
          }

          // Google Sign-In Alternative
          GoogleSignInButton(
            onAuthSuccess = onAuthSuccess,
            onAuthError = { errorMessage = it }
          )
          AppleSignInButton(
            onAuthSuccess = onAuthSuccess,
            onAuthError = { errorMessage = it }
          )

          // Offline Access Button
          TextButton(
            onClick = onContinueOffline,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("continue_offline_button")
          ) {
            Icon(Icons.Default.OfflinePin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Usar só neste dispositivo (sem conta)",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
            )
          }

          Text(
            text = "Autenticação segura via Firebase. Os dados ficam cifrados neste dispositivo e só são sincronizados com a sua conta.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
          )
        }
      }
    }
  }

  // Forgot Password Dialog
  if (showForgotPasswordDialog) {
    var resetEmail by remember { mutableStateOf(email) }
    var resetLoading by remember { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { showForgotPasswordDialog = false },
      title = { Text("Recuperar Palavra-passe", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Introduza o e-mail associado à sua conta. Enviaremos um link seguro para redefinir a palavra-passe.",
            style = MaterialTheme.typography.bodySmall
          )
          OutlinedTextField(
            value = resetEmail,
            onValueChange = { resetEmail = it.trim() },
            label = { Text("E-mail de recuperação") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (resetEmail.isBlank() || !resetEmail.contains("@")) {
              context.toast("Introduza um e-mail válido")
              return@Button
            }
            resetLoading = true
            coroutineScope.launch {
              auth.resetPassword(resetEmail)
              resetLoading = false
              showForgotPasswordDialog = false
              successMessage = "Se existir uma conta com este e-mail, receberá um link para redefinir a palavra-passe."
            }
          },
          enabled = !resetLoading
        ) {
          if (resetLoading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White)
          } else {
            Text("Enviar E-mail")
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { showForgotPasswordDialog = false }) {
          Text("Cancelar")
        }
      }
    )
  }
}
