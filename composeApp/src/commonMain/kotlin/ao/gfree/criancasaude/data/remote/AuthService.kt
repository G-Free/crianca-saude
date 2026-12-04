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
  val displayName: String?,
  val emailVerified: Boolean,
  val providers: List<String>,
  val role: UserRole,
) {
  /** Contas Google/Apple têm o e-mail verificado pelo fornecedor. */
  val canSync: Boolean get() = emailVerified || providers.any { it == "google.com" || it == "apple.com" }
  val isProfessional: Boolean get() = role == UserRole.PEDIATRICIAN || role == UserRole.NURSE
}

/** Fornecedor nativo de tokens de identidade (Google / Apple), implementado por plataforma. */
interface IdentityProvider {
  val supportsApple: Boolean
  suspend fun googleIdToken(): Result<String>
  /** Devolve (idToken, rawNonce). */
  suspend fun appleIdToken(): Result<Pair<String, String>>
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
    val (token, nonce) = identity.appleIdToken().getOrElse { return Result.failure(it) }
    return runAuth {
      auth().signInWithCredential(OAuthProvider.credential(providerId = "apple.com", idToken = token, rawNonce = nonce))
    }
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

  private fun friendlyMessage(e: Exception): String {
    val name = e::class.simpleName.orEmpty()
    val msg = e.message.orEmpty().lowercase()
    return when {
      "network" in name.lowercase() || "network" in msg -> "Sem ligação à internet. Tente novamente."
      "weakpassword" in name.lowercase() -> "Palavra-passe demasiado fraca."
      "toomanyrequests" in name.lowercase() || "too-many" in msg -> "Demasiadas tentativas. Aguarde alguns minutos."
      "cancel" in msg -> "Início de sessão cancelado."
      else -> "Não foi possível concluir a operação. Verifique os dados e tente novamente."
    }
  }

  companion object {
    /** Mínimo 10 caracteres com letras e números. */
    fun validatePassword(password: String): String? = when {
      password.length < 10 -> "A palavra-passe deve ter pelo menos 10 caracteres."
      password.none { it.isLetter() } || password.none { it.isDigit() } -> "Use letras e números na palavra-passe."
      else -> null
    }
  }
}
