package ao.gfree.criancasaude.data.remote

import ao.gfree.criancasaude.domain.UserRole
import ao.gfree.criancasaude.platform.AppLog
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.FirebaseUser
import dev.gitlive.firebase.auth.GoogleAuthProvider
import dev.gitlive.firebase.auth.OAuthProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppUser(
  val uid: String,
  val email: String?,
  val phoneNumber: String? = null,
  val displayName: String?,
  val emailVerified: Boolean,
  val providers: List<String>,
  val role: UserRole,
) {
  /** Contas Google/Apple/Microsoft/telemóvel são verificadas pelo próprio fornecedor. */
  val canSync: Boolean get() = emailVerified || providers.any { it in VERIFIED_PROVIDERS }
  /** Identificação a mostrar (e-mail ou, para contas por SMS, o número). */
  val label: String get() = email?.takeIf { it.isNotBlank() } ?: phoneNumber.orEmpty()
  val isProfessional: Boolean get() = role == UserRole.PEDIATRICIAN || role == UserRole.NURSE
}

/** Fornecedores com verificação própria (não exigem confirmação de e-mail para sincronizar). */
val VERIFIED_PROVIDERS = setOf("google.com", "apple.com", "microsoft.com", "phone")

/** Resultado do envio do código SMS. [signedIn] = o Android verificou o número automaticamente. */
data class PhoneCodeStep(val verificationId: String, val signedIn: Boolean)

/**
 * Métodos de início de sessão que dependem dos SDKs nativos de cada plataforma.
 * Os métodos "native*" iniciam sessão diretamente no SDK Firebase nativo; o estado propaga-se
 * automaticamente ao SDK multiplataforma (é a mesma instância de FirebaseAuth).
 */
interface IdentityProvider {
  val supportsApple: Boolean
  suspend fun googleIdToken(): Result<String>
  /** Apple no iOS (ecrã nativo). Devolve (idToken, rawNonce). Em Android usa-se [nativeOAuthSignIn]. */
  suspend fun appleIdToken(): Result<Pair<String, String>>
  /** Fluxo OAuth genérico do Firebase (ex.: "microsoft.com", "apple.com" em Android). */
  suspend fun nativeOAuthSignIn(providerId: String): Result<Unit>
  /** Envia o SMS de verificação para um número no formato internacional (+244…). */
  suspend fun sendPhoneCode(phoneNumber: String): Result<PhoneCodeStep>
  suspend fun confirmPhoneCode(verificationId: String, code: String): Result<Unit>
  suspend fun clearCredentialState()
}

class AuthException(message: String) : Exception(message)

/**
 * Autenticação Firebase (multiplataforma). As mensagens de erro são deliberadamente genéricas
 * para não revelar se um e-mail tem conta (proteção contra enumeração).
 */
class AuthService(
  private val auth: () -> FirebaseAuth,
  private val identity: IdentityProvider,
) {
  /** Avaliado só quando usado (o Firebase pode não estar configurado). */
  val userFlow: Flow<AppUser?> get() = auth().authStateChanged.map { it?.toAppUser() }

  val currentUid: String? get() = runCatching { auth().currentUser?.uid }.getOrNull()

  suspend fun currentUser(forceRefreshClaims: Boolean = false): AppUser? =
    auth().currentUser?.toAppUser(forceRefreshClaims)

  private suspend fun FirebaseUser.toAppUser(forceRefresh: Boolean = false): AppUser {
    val role = runCatching {
      val claims = getIdTokenResult(forceRefresh).claims
      UserRole.fromClaim(claims["role"]?.toString())
    }.getOrDefault(UserRole.PARENT)
    return AppUser(
      uid = uid,
      email = email,
      phoneNumber = phoneNumber,
      displayName = displayName,
      emailVerified = isEmailVerified,
      providers = providerData.map { it.providerId },
      role = role,
    )
  }

  suspend fun signInWithEmail(email: String, password: String): Result<Unit> = runAuth {
    auth().signInWithEmailAndPassword(email.trim(), password)
  }

  suspend fun signUpWithEmail(email: String, password: String, displayName: String = ""): Result<Unit> {
    validatePassword(password)?.let { return Result.failure(AuthException(it)) }
    return runAuth {
      val result = auth().createUserWithEmailAndPassword(email.trim(), password)
      val user = result.user
      if (user != null && displayName.isNotBlank()) runCatching { user.updateProfile(displayName = displayName.take(80)) }
      user?.sendEmailVerification()
    }
  }

  suspend fun resendVerification(): Result<Unit> = runAuth { auth().currentUser?.sendEmailVerification() }

  suspend fun reloadUser(): AppUser? {
    runCatching { auth().currentUser?.reload() }
    return currentUser(forceRefreshClaims = true)
  }

  /** Resposta sempre igual, exista ou não a conta. */
  suspend fun sendPasswordReset(email: String): Result<Unit> {
    runCatching { auth().sendPasswordResetEmail(email.trim()) }
      .onFailure { AppLog.w("Auth", "Pedido de reposição falhou", it) }
    return Result.success(Unit)
  }

  suspend fun signInWithGoogle(): Result<Unit> {
    val token = identity.googleIdToken().getOrElse { return Result.failure(it) }
    return runAuth { auth().signInWithCredential(GoogleAuthProvider.credential(token, null)) }
  }

  suspend fun signInWithApple(): Result<Unit> {
    if (!identity.supportsApple) return signInWithOAuth("apple.com")
    val (token, nonce) = identity.appleIdToken().getOrElse { return Result.failure(it) }
    return runAuth {
      auth().signInWithCredential(OAuthProvider.credential(providerId = "apple.com", idToken = token, rawNonce = nonce))
    }
  }

  /** Microsoft (Outlook/Hotmail/Office 365) e Apple em Android, via fluxo OAuth do Firebase. */
  suspend fun signInWithOAuth(providerId: String): Result<Unit> =
    identity.nativeOAuthSignIn(providerId).recoverCatching { throw AuthException(friendlyMessage(it)) }

  suspend fun sendPhoneCode(rawPhone: String): Result<PhoneCodeStep> {
    val phone = normalizePhone(rawPhone) ?: return Result.failure(AuthException("Número inválido. Use o formato +244 9XX XXX XXX."))
    return identity.sendPhoneCode(phone).recoverCatching { throw AuthException(friendlyMessage(it)) }
  }

  suspend fun confirmPhoneCode(verificationId: String, code: String): Result<Unit> {
    val clean = code.filter { it.isDigit() }
    if (clean.length != 6) return Result.failure(AuthException("O código tem 6 dígitos."))
    return identity.confirmPhoneCode(verificationId, clean).recoverCatching { throw AuthException(friendlyMessage(it)) }
  }

  suspend fun signOut() {
    runCatching { identity.clearCredentialState() }
    runCatching { auth().signOut() }
  }

  private suspend fun runAuth(block: suspend () -> Unit): Result<Unit> = try {
    block()
    Result.success(Unit)
  } catch (e: Exception) {
    AppLog.w("Auth", "Operação de autenticação falhou", e)
    Result.failure(AuthException(friendlyMessage(e)))
  }

  private fun friendlyMessage(e: Throwable): String {
    if (e is AuthException) return e.message.orEmpty()
    val name = e::class.simpleName.orEmpty()
    val msg = e.message.orEmpty().lowercase()
    return when {
      "exists-with-different-credential" in msg || "existswithdifferentcredential" in msg || "collision" in name.lowercase() ->
        "Já existe uma conta com este e-mail criada com outro método. Entre com o método que usou da primeira vez."
      "invalid-verification-code" in msg || "invalidverificationcode" in msg || ("code" in msg && "invalid" in msg) -> "Código SMS incorreto."
      "session-expired" in msg || "code-expired" in msg -> "O código expirou. Peça um novo."
      "invalid-phone-number" in msg || "phone number" in msg && "invalid" in msg -> "Número de telemóvel inválido."
      "operation-not-allowed" in msg || "not enabled" in msg || "operation is not allowed" in msg ->
        "Este método de entrada ainda não está ativo. Use outro método."
      "quota" in msg -> "Limite de SMS atingido. Tente mais tarde ou use outro método."
      "network" in name.lowercase() || "network" in msg -> "Sem ligação à internet. Tente novamente."
      "weakpassword" in name.lowercase() -> "Palavra-passe demasiado fraca."
      "toomanyrequests" in name.lowercase() || "too-many" in msg -> "Demasiadas tentativas. Aguarde alguns minutos."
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
