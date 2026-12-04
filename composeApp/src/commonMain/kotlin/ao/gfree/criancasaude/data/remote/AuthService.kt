package ao.gfree.criancasaude.data.remote

import ao.gfree.criancasaude.app.AppConfig
import ao.gfree.criancasaude.domain.UserRole
import ao.gfree.criancasaude.platform.AppLog
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.Apple
import io.github.jan.supabase.auth.providers.Azure
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class AppUser(
  val uid: String,
  val email: String?,
  val phoneNumber: String? = null,
  val displayName: String?,
  val emailVerified: Boolean,
  val providers: List<String>,
  val role: UserRole,
) {
  /**
   * O servidor só cria sessão depois de o e-mail (código de 6 dígitos) ou o telemóvel (SMS) serem
   * confirmados, ou quando o fornecedor (Google, Apple, Microsoft) já garante a identidade.
   */
  val canSync: Boolean get() = emailVerified || providers.any { it in VERIFIED_PROVIDERS }
  /** Identificação a mostrar (e-mail ou, para contas por SMS, o número). */
  val label: String get() = email?.takeIf { it.isNotBlank() } ?: phoneNumber.orEmpty()
  val isProfessional: Boolean get() = role == UserRole.PEDIATRICIAN || role == UserRole.NURSE
}

/** Fornecedores com verificação própria. */
val VERIFIED_PROVIDERS = setOf("google", "apple", "azure", "phone")

/** Resultado do envio do código SMS. [verificationId] é o número normalizado (E.164). */
data class PhoneCodeStep(val verificationId: String, val signedIn: Boolean)

/** Ecrãs nativos de identidade de cada plataforma (devolvem tokens que o Supabase valida). */
interface IdentityProvider {
  /** true quando há "Iniciar sessão com a Apple" nativo (iOS). Em Android usa-se o navegador. */
  val supportsApple: Boolean
  /** Google: devolve o ID token da conta escolhida. */
  suspend fun googleIdToken(): Result<String>
  /** Apple (iOS): devolve (idToken, rawNonce). */
  suspend fun appleIdToken(): Result<Pair<String, String>>
  suspend fun clearCredentialState()
}

/** Erro apresentável. [needsEmailCode] = a conta existe mas o e-mail ainda não foi confirmado. */
class AuthException(message: String, val needsEmailCode: Boolean = false) : Exception(message)

/**
 * Autenticação Supabase. A confirmação da conta e a recuperação da palavra-passe usam um código de
 * 6 dígitos enviado por e-mail e introduzido na app. As mensagens não revelam se um e-mail tem conta.
 */
class AuthService(
  private val client: SupabaseClient,
  private val identity: IdentityProvider,
  /** Sessão guardada no dispositivo (para abrir a app sem rede quando o token expirou). */
  private val storedSession: suspend () -> UserSession? = { null },
) {
  private var lastUser: AppUser? = null

  /** Emite o utilizador quando o estado de sessão fica conhecido (ignora o arranque). */
  val userFlow: Flow<AppUser?> = client.auth.sessionStatus
    .filter { it !is SessionStatus.Initializing }
    .map { status ->
      val user = when (status) {
        is SessionStatus.Authenticated -> (status.session.user ?: client.auth.currentUserOrNull())?.toAppUser() ?: lastUser
        // Sem rede não é possível renovar o token: mantém a sessão local (os dados ficam no dispositivo).
        is SessionStatus.RefreshFailure -> lastUser ?: storedSession()?.user?.toAppUser()
        else -> null
      }
      lastUser = user
      user
    }

  val currentUid: String? get() = client.auth.currentUserOrNull()?.id ?: lastUser?.uid

  private fun UserInfo.toAppUser(): AppUser {
    val providers = (appMetadata?.get("providers") as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }
      ?: listOfNotNull(appMetadata?.get("provider")?.jsonPrimitive?.contentOrNull)
    val meta = userMetadata
    return AppUser(
      uid = id,
      email = email?.takeIf { it.isNotBlank() },
      phoneNumber = phone?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("+")) it else "+$it" },
      displayName = (meta?.get("full_name") ?: meta?.get("name"))?.jsonPrimitive?.contentOrNull,
      emailVerified = emailConfirmedAt != null || phoneConfirmedAt != null,
      providers = providers,
      role = UserRole.fromClaim(appMetadata?.get("role")?.jsonPrimitive?.contentOrNull),
    )
  }

  suspend fun currentUser(): AppUser? = client.auth.currentUserOrNull()?.toAppUser() ?: lastUser

  /** Renova a sessão (ex.: depois de um administrador atribuir um papel profissional). */
  suspend fun reloadUser(): AppUser? {
    runCatching { client.auth.refreshCurrentSession() }
      .onFailure { AppLog.w("Auth", "Não foi possível renovar a sessão", it) }
    return currentUser()?.also { lastUser = it }
  }

  suspend fun signInWithEmail(email: String, password: String): Result<Unit> = runAuth {
    client.auth.signInWith(Email) {
      this.email = email.trim()
      this.password = password
    }
  }

  /** Cria a conta. Devolve true quando é preciso introduzir o código enviado por e-mail. */
  suspend fun signUpWithEmail(email: String, password: String, displayName: String = ""): Result<Boolean> {
    validatePassword(password)?.let { return Result.failure(AuthException(it)) }
    return try {
      client.auth.signUpWith(Email) {
        this.email = email.trim()
        this.password = password
        if (displayName.isNotBlank()) data = buildJsonObject { put("full_name", displayName.trim().take(80)) }
      }
      Result.success(client.auth.currentSessionOrNull() == null)
    } catch (e: Exception) {
      AppLog.w("Auth", "Registo falhou", e)
      Result.failure(AuthException(friendlyMessage(e)))
    }
  }

  /** Confirma a conta com o código de 6 dígitos recebido por e-mail (inicia sessão). */
  suspend fun verifyEmailCode(email: String, code: String): Result<Unit> {
    val clean = code.filter { it.isDigit() }
    if (clean.length != 6) return Result.failure(AuthException("O código tem 6 dígitos."))
    return runAuth { client.auth.verifyEmailOtp(type = OtpType.Email.SIGNUP, email = email.trim(), token = clean) }
  }

  suspend fun resendEmailCode(email: String): Result<Unit> = runAuth {
    client.auth.resendEmail(OtpType.Email.SIGNUP, email.trim())
  }

  /** Envia o código de recuperação. A resposta é sempre igual, exista ou não a conta. */
  suspend fun sendPasswordReset(email: String): Result<Unit> {
    runCatching { client.auth.resetPasswordForEmail(email.trim()) }
      .onFailure { AppLog.w("Auth", "Pedido de recuperação falhou", it) }
    return Result.success(Unit)
  }

  /** Confirma o código de recuperação e define a nova palavra-passe. */
  suspend fun confirmPasswordReset(email: String, code: String, newPassword: String): Result<Unit> {
    validatePassword(newPassword)?.let { return Result.failure(AuthException(it)) }
    val clean = code.filter { it.isDigit() }
    if (clean.length != 6) return Result.failure(AuthException("O código tem 6 dígitos."))
    return runAuth {
      client.auth.verifyEmailOtp(type = OtpType.Email.RECOVERY, email = email.trim(), token = clean)
      client.auth.updateUser { password = newPassword }
    }
  }

  suspend fun signInWithGoogle(): Result<Unit> {
    val token = identity.googleIdToken().getOrElse { return Result.failure(AuthException(it.message ?: "Início de sessão cancelado.")) }
    return runAuth {
      client.auth.signInWith(IDToken) {
        idToken = token
        provider = Google
      }
    }
  }

  suspend fun signInWithApple(): Result<Unit> {
    if (!identity.supportsApple) return signInWithOAuth("apple")
    val (token, rawNonce) = identity.appleIdToken().getOrElse { return Result.failure(AuthException(it.message ?: "Início de sessão cancelado.")) }
    return runAuth {
      client.auth.signInWith(IDToken) {
        idToken = token
        provider = Apple
        nonce = rawNonce
      }
    }
  }

  /**
   * Microsoft (Outlook/Hotmail/Office 365) e Apple em Android: abre o navegador e regressa à app
   * pelo endereço ao.gfree.criancasaude://login-callback. A sessão chega pelo deep link.
   */
  suspend fun signInWithOAuth(provider: String): Result<Unit> = runAuth {
    when (provider) {
      "apple" -> client.auth.signInWith(Apple, redirectUrl = AppConfig.AUTH_REDIRECT_URL)
      else -> client.auth.signInWith(Azure, redirectUrl = AppConfig.AUTH_REDIRECT_URL) { scopes.add("email") }
    }
  }

  suspend fun sendPhoneCode(rawPhone: String): Result<PhoneCodeStep> {
    val phone = normalizePhone(rawPhone) ?: return Result.failure(AuthException("Número inválido. Use o formato +244 9XX XXX XXX."))
    return try {
      client.auth.signInWith(OTP) { this.phone = phone }
      Result.success(PhoneCodeStep(verificationId = phone, signedIn = false))
    } catch (e: Exception) {
      AppLog.w("Auth", "Envio de SMS falhou", e)
      Result.failure(AuthException(friendlyMessage(e)))
    }
  }

  suspend fun confirmPhoneCode(phone: String, code: String): Result<Unit> {
    val clean = code.filter { it.isDigit() }
    if (clean.length != 6) return Result.failure(AuthException("O código tem 6 dígitos."))
    return runAuth { client.auth.verifyPhoneOtp(type = OtpType.Phone.SMS, phone = phone, token = clean) }
  }

  suspend fun signOut() {
    lastUser = null
    runCatching { identity.clearCredentialState() }
    runCatching { client.auth.signOut() }
    runCatching { client.auth.clearSession() }
  }

  private suspend fun runAuth(block: suspend () -> Unit): Result<Unit> = try {
    block()
    Result.success(Unit)
  } catch (e: Exception) {
    AppLog.w("Auth", "Operação de autenticação falhou", e)
    Result.failure(AuthException(friendlyMessage(e), needsEmailCode = errorCode(e) == "email_not_confirmed"))
  }

  private fun errorCode(e: Throwable): String =
    (e as? AuthRestException)?.error?.lowercase() ?: e.message.orEmpty().lowercase()

  private fun friendlyMessage(e: Throwable): String {
    if (e is AuthException) return e.message.orEmpty()
    val msg = errorCode(e) + " " + e.message.orEmpty().lowercase()
    return when {
      "email_not_confirmed" in msg || "not confirmed" in msg -> "Confirme o seu e-mail com o código que enviámos."
      "invalid_credentials" in msg || "invalid login" in msg -> "E-mail ou palavra-passe incorretos."
      "user_already_exists" in msg || "already registered" in msg || "email_exists" in msg ->
        "Não foi possível criar a conta com este e-mail. Se já tem conta, inicie sessão ou recupere a palavra-passe."
      "otp_expired" in msg || "expired" in msg -> "O código expirou ou está incorreto. Peça um novo."
      "provider_disabled" in msg || "not enabled" in msg || "unsupported provider" in msg || "phone_provider_disabled" in msg ->
        "Este método de entrada ainda não está ativo. Use outro método."
      "sms_send_failed" in msg -> "Não foi possível enviar o SMS. Tente mais tarde ou use outro método."
      "weak_password" in msg -> "Palavra-passe demasiado fraca."
      "rate_limit" in msg || "rate limit" in msg || "too many" in msg || "429" in msg -> "Demasiadas tentativas. Aguarde alguns minutos."
      "same_password" in msg -> "A nova palavra-passe tem de ser diferente da anterior."
      "phone" in msg && "invalid" in msg -> "Número de telemóvel inválido."
      "timeout" in msg || "unable to resolve" in msg || "network" in msg || "connect" in msg -> "Sem ligação à internet. Tente novamente."
      "cancel" in msg -> "Início de sessão cancelado."
      else -> "Não foi possível concluir a operação. Verifique os dados e tente novamente."
    }
  }

  companion object {
    /** Converte para E.164; aceita números angolanos sem indicativo (9XX XXX XXX). */
    fun normalizePhone(raw: String): String? {
      val digits = raw.filter { it.isDigit() }
      val e164 = when {
        raw.trim().startsWith("+") -> "+$digits"
        digits.startsWith("00") -> "+${digits.drop(2)}"
        digits.length == 9 && digits.startsWith("9") -> "+244$digits"
        else -> "+$digits"
      }
      return e164.takeIf { Regex("^\\+[1-9]\\d{7,14}$").matches(it) }
    }

    /** Mínimo 10 caracteres com letras e números. */
    fun validatePassword(password: String): String? = when {
      password.length < 10 -> "A palavra-passe deve ter pelo menos 10 caracteres."
      password.none { it.isLetter() } || password.none { it.isDigit() } -> "Use letras e números na palavra-passe."
      else -> null
    }
  }
}
