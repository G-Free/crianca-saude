package ao.gfree.criancasaude.security

import ao.gfree.criancasaude.core.nowMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Autenticação biométrica nativa (BiometricPrompt + CryptoObject / LocalAuthentication). */
interface BiometricAuthenticator {
  /** true se o dispositivo tem biometria forte inscrita. */
  fun isAvailable(): Boolean
  /** Mostra o diálogo do sistema; [onResult] recebe true apenas após verificação real. */
  fun authenticate(title: String, subtitle: String, onResult: (BiometricResult) -> Unit)
}

sealed interface BiometricResult {
  data object Success : BiometricResult
  data object Cancelled : BiometricResult
  data class Error(val message: String) : BiometricResult
}

sealed interface PinCheck {
  data object Ok : PinCheck
  data class Wrong(val remainingBeforeLockout: Int) : PinCheck
  data class LockedOut(val untilMillis: Long) : PinCheck
}

/**
 * Gestão do PIN dos pais:
 * - definido pelo utilizador no primeiro uso (6 dígitos), nunca um valor por defeito;
 * - guardado apenas como hash PBKDF2-HMAC-SHA256 com sal aleatório, dentro de [SecureSettings]
 *   (cifrado com chave do Keystore/Keychain);
 * - bloqueio progressivo após tentativas falhadas (30 s, 1 min, 2 min … até 15 min).
 */
class PinManager(
  private val settings: SecureSettings,
  private val clock: () -> Long = ::nowMillis,
  private val iterations: Int = DEFAULT_ITERATIONS,
) {
  companion object {
    const val PIN_LENGTH = 6
    const val DEFAULT_ITERATIONS = 30_000
    const val ATTEMPTS_BEFORE_LOCKOUT = 5
    private const val BASE_LOCKOUT_MS = 30_000L
    private const val MAX_LOCKOUT_MS = 15 * 60_000L

    private const val K_HASH = "pin.hash"
    private const val K_SALT = "pin.salt"
    private const val K_ITER = "pin.iter"
    private const val K_FAILS = "pin.fails"
    private const val K_LOCKOUTS = "pin.lockouts"
    private const val K_LOCKED_UNTIL = "pin.lockedUntil"

    private val WEAK_PINS = setOf("000000", "111111", "123456", "654321", "123123", "112233", "121212")

    /** Rejeita PINs triviais (repetidos, sequências e os mais comuns). */
    fun validateNewPin(pin: String): String? {
      if (pin.length != PIN_LENGTH || !pin.all { it.isDigit() }) return "O PIN deve ter exatamente $PIN_LENGTH dígitos."
      if (pin in WEAK_PINS || pin.toSet().size == 1) return "PIN demasiado fácil de adivinhar. Escolha outro."
      val ascending = pin.zipWithNext().all { (a, b) -> b - a == 1 }
      val descending = pin.zipWithNext().all { (a, b) -> a - b == 1 }
      if (ascending || descending) return "Evite sequências (ex.: 123456)."
      return null
    }
  }

  fun isPinSet(): Boolean = settings.get(K_HASH) != null

  fun setPin(pin: String): Result<Unit> {
    validateNewPin(pin)?.let { return Result.failure(IllegalArgumentException(it)) }
    val salt = secureRandomBytes(16)
    val hash = Pbkdf2.deriveSha256(pin.encodeToByteArray(), salt, iterations)
    settings.put(K_SALT, Base64Url.encode(salt))
    settings.put(K_HASH, Base64Url.encode(hash))
    settings.putInt(K_ITER, iterations)
    resetFailures()
    return Result.success(Unit)
  }

  fun lockedUntil(): Long = settings.getLong(K_LOCKED_UNTIL, 0L).takeIf { it > clock() } ?: 0L

  fun verify(pin: String): PinCheck {
    val until = lockedUntil()
    if (until > 0) return PinCheck.LockedOut(until)
    val hash = settings.get(K_HASH)?.let { Base64Url.decode(it) } ?: return PinCheck.Wrong(0)
    val salt = settings.get(K_SALT)?.let { Base64Url.decode(it) } ?: return PinCheck.Wrong(0)
    val iter = settings.getInt(K_ITER, iterations)
    val candidate = Pbkdf2.deriveSha256(pin.encodeToByteArray(), salt, iter)
    if (constantTimeEquals(candidate, hash)) {
      resetFailures()
      return PinCheck.Ok
    }
    val fails = settings.getInt(K_FAILS, 0) + 1
    settings.putInt(K_FAILS, fails)
    if (fails >= ATTEMPTS_BEFORE_LOCKOUT) {
      val lockouts = settings.getInt(K_LOCKOUTS, 0)
      val duration = (BASE_LOCKOUT_MS shl lockouts.coerceAtMost(5)).coerceAtMost(MAX_LOCKOUT_MS)
      val lockUntil = clock() + duration
      settings.putLong(K_LOCKED_UNTIL, lockUntil)
      settings.putInt(K_LOCKOUTS, lockouts + 1)
      settings.putInt(K_FAILS, 0)
      return PinCheck.LockedOut(lockUntil)
    }
    return PinCheck.Wrong(ATTEMPTS_BEFORE_LOCKOUT - fails)
  }

  fun clearPin() {
    listOf(K_HASH, K_SALT, K_ITER).forEach { settings.put(it, null) }
    resetFailures()
  }

  private fun resetFailures() {
    settings.putInt(K_FAILS, 0)
    settings.putInt(K_LOCKOUTS, 0)
    settings.put(K_LOCKED_UNTIL, null)
  }
}

/**
 * Estado de bloqueio da aplicação: bloqueia no arranque e quando a app volta do segundo plano
 * depois de [autoLockAfterMs] (por defeito 60 s).
 */
class AppLockController(
  private val pinManager: PinManager,
  private val settings: SecureSettings,
  private val clock: () -> Long = ::nowMillis,
) {
  private val _locked = MutableStateFlow(true)
  val locked: StateFlow<Boolean> = _locked.asStateFlow()
  private var backgroundedAt: Long? = null

  var biometricEnabled: Boolean
    get() = settings.getBoolean("lock.biometric", false)
    set(value) = settings.putBoolean("lock.biometric", value)

  var autoLockAfterMs: Long
    get() = settings.getLong("lock.autoLockMs", 60_000L)
    set(value) = settings.putLong("lock.autoLockMs", value.coerceIn(0L, 30 * 60_000L))

  fun needsPinSetup(): Boolean = !pinManager.isPinSet()

  fun unlockWithPin(pin: String): PinCheck {
    val r = pinManager.verify(pin)
    if (r is PinCheck.Ok) _locked.value = false
    return r
  }

  /** Só chamado após [BiometricResult.Success] devolvido pelo sistema operativo. */
  fun unlockAfterBiometric() {
    if (pinManager.lockedUntil() == 0L) _locked.value = false
  }

  fun completePinSetup(pin: String): Result<Unit> = pinManager.setPin(pin).onSuccess { _locked.value = false }

  fun lockNow() { _locked.value = true }

  fun onAppBackgrounded() { backgroundedAt = clock() }

  fun onAppForegrounded() {
    val since = backgroundedAt ?: return
    backgroundedAt = null
    if (clock() - since >= autoLockAfterMs) _locked.value = true
  }

  /** Usado ao terminar sessão: o próximo utilizador terá de definir um novo PIN. */
  fun reset() {
    pinManager.clearPin()
    biometricEnabled = false
    _locked.value = true
  }
}
