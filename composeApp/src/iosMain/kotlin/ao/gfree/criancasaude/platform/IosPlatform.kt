package ao.gfree.criancasaude.platform

import androidx.room.Room
import androidx.room.RoomDatabase
import ao.gfree.criancasaude.app.PlatformDeps
import ao.gfree.criancasaude.data.local.AppDatabase
import ao.gfree.criancasaude.data.remote.IdentityProvider
import ao.gfree.criancasaude.data.remote.PhoneCodeStep
import ao.gfree.criancasaude.security.BiometricAuthenticator
import ao.gfree.criancasaude.security.BiometricResult
import ao.gfree.criancasaude.security.CryptoBox
import ao.gfree.criancasaude.security.KeyValueStore
import ao.gfree.criancasaude.security.PrivateFiles
import kotlin.coroutines.resume
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Funcionalidades implementadas em Swift (iosApp/iosApp/NativeBridge.swift) porque dependem de
 * APIs só disponíveis em Swift ou de SDKs nativos: CryptoKit + Keychain, Google/Apple Sign-In,
 * PHPicker, folha de partilha e localização.
 */
interface IosNativeBridge {
  /** AES-256-GCM (CryptoKit) com chave no Keychain (ThisDeviceOnly). */
  fun seal(plain: NSData): NSData?
  fun open(sealed: NSData): NSData?
  /** completion(idToken, erro) */
  fun googleSignIn(completion: (String?, String?) -> Unit)
  /** completion(idToken, rawNonce, erro) */
  fun appleSignIn(completion: (String?, String?, String?) -> Unit)
  fun signOutProviders()
  /** Fluxo OAuth do Firebase (Microsoft). completion(erro ou null se a sessão foi iniciada). */
  fun oauthSignIn(providerId: String, completion: (String?) -> Unit)
  /** completion(verificationId, erro) */
  fun sendPhoneCode(phoneNumber: String, completion: (String?, String?) -> Unit)
  /** completion(erro ou null se a sessão foi iniciada) */
  fun confirmPhoneCode(verificationId: String, code: String, completion: (String?) -> Unit)
  fun pickImage(completion: (NSData?) -> Unit)
  fun shareFile(data: NSData, fileName: String, mimeType: String)
  /** completion(lat, lng, estado: 0 = encontrado, 1 = sem permissão, 2 = indisponível) */
  fun requestLocation(completion: (Double, Double, Int) -> Unit)
}

object IosBridge {
  lateinit var native: IosNativeBridge
}

class IosCryptoBox : CryptoBox {
  override fun seal(plain: ByteArray): ByteArray =
    IosBridge.native.seal(plain.toNSData())?.toByteArray() ?: error("Falha ao cifrar")
  override fun open(sealed: ByteArray): ByteArray =
    IosBridge.native.open(sealed.toNSData())?.toByteArray() ?: error("Falha ao decifrar")
}

class IosKeyValueStore : KeyValueStore {
  private val defaults = NSUserDefaults(suiteName = "ao.gfree.criancasaude.secure")
  override fun getString(key: String): String? = defaults.stringForKey(key)
  override fun putString(key: String, value: String?) {
    if (value == null) defaults.removeObjectForKey(key) else defaults.setObject(value, forKey = key)
  }
  override fun clear() {
    defaults.dictionaryRepresentation().keys.forEach { k -> (k as? String)?.let { defaults.removeObjectForKey(it) } }
  }
}

@OptIn(ExperimentalForeignApi::class)
internal fun appSupportDir(sub: String): String {
  val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
  val path = "$base/$sub"
  NSFileManager.defaultManager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)
  excludeFromBackup(path)
  return path
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal fun excludeFromBackup(path: String) {
  runCatching { NSURL.fileURLWithPath(path).setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null) }
}

@OptIn(ExperimentalForeignApi::class)
class IosPrivateFiles : PrivateFiles {
  private val dir by lazy { appSupportDir("vault") }
  override suspend fun write(name: String, bytes: ByteArray) {
    bytes.toNSData().writeToFile("$dir/$name", atomically = true)
  }
  override suspend fun read(name: String): ByteArray? = NSData.dataWithContentsOfFile("$dir/$name")?.toByteArray()
  override suspend fun delete(name: String) { NSFileManager.defaultManager.removeItemAtPath("$dir/$name", error = null) }
  override suspend fun deleteAll() {
    val fm = NSFileManager.defaultManager
    fm.contentsOfDirectoryAtPath(dir, error = null)?.forEach { fm.removeItemAtPath("$dir/$it", error = null) }
  }
}

/** Face ID / Touch ID através do LocalAuthentication (verificação feita pelo sistema operativo). */
@OptIn(ExperimentalForeignApi::class)
class IosBiometricAuthenticator : BiometricAuthenticator {
  override fun isAvailable(): Boolean = LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error = null)

  override fun authenticate(title: String, subtitle: String, onResult: (BiometricResult) -> Unit) {
    val ctx = LAContext()
    ctx.localizedFallbackTitle = "Usar PIN"
    ctx.evaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, localizedReason = title) { success, error ->
      dispatch_async(dispatch_get_main_queue()) {
        onResult(
          when {
            success -> BiometricResult.Success
            error?.code == -2L || error?.code == -3L || error?.code == -4L -> BiometricResult.Cancelled
            else -> BiometricResult.Error(error?.localizedDescription ?: "Falha na biometria")
          },
        )
      }
    }
  }
}

class IosIdentityProvider : IdentityProvider {
  override val supportsApple: Boolean = true

  override suspend fun googleIdToken(): Result<String> = suspendCancellableCoroutine { cont ->
    IosBridge.native.googleSignIn { token, error ->
      if (cont.isActive) cont.resume(if (token != null) Result.success(token) else Result.failure(IllegalStateException(error ?: "Início de sessão cancelado.")))
    }
  }

  override suspend fun appleIdToken(): Result<Pair<String, String>> = suspendCancellableCoroutine { cont ->
    IosBridge.native.appleSignIn { token, nonce, error ->
      if (cont.isActive) {
        cont.resume(
          if (token != null && nonce != null) Result.success(token to nonce)
          else Result.failure(IllegalStateException(error ?: "Início de sessão cancelado.")),
        )
      }
    }
  }

  override suspend fun nativeOAuthSignIn(providerId: String): Result<Unit> = suspendCancellableCoroutine { cont ->
    IosBridge.native.oauthSignIn(providerId) { error ->
      if (cont.isActive) cont.resume(if (error == null) Result.success(Unit) else Result.failure(IllegalStateException(error)))
    }
  }

  override suspend fun sendPhoneCode(phoneNumber: String): Result<PhoneCodeStep> = suspendCancellableCoroutine { cont ->
    IosBridge.native.sendPhoneCode(phoneNumber) { verificationId, error ->
      if (cont.isActive) {
        cont.resume(
          if (verificationId != null) Result.success(PhoneCodeStep(verificationId, signedIn = false))
          else Result.failure(IllegalStateException(error ?: "Não foi possível enviar o SMS.")),
        )
      }
    }
  }

  override suspend fun confirmPhoneCode(verificationId: String, code: String): Result<Unit> = suspendCancellableCoroutine { cont ->
    IosBridge.native.confirmPhoneCode(verificationId, code) { error ->
      if (cont.isActive) cont.resume(if (error == null) Result.success(Unit) else Result.failure(IllegalStateException(error)))
    }
  }

  override suspend fun clearCredentialState() = IosBridge.native.signOutProviders()
}

/** Mensagens curtas (equivalente ao Toast do Android), mostradas por cima da interface. */
object IosToasts {
  private val _message = MutableStateFlow<Pair<String, Long>?>(null)
  val message: StateFlow<Pair<String, Long>?> = _message.asStateFlow()
  private var counter = 0L
  fun show(text: String) { _message.value = text to ++counter }
  fun clear() { _message.value = null }
}

class IosPlatformActions : PlatformActions {
  override fun toast(message: String, long: Boolean) = IosToasts.show(message)

  private fun open(url: String): Boolean {
    val nsUrl = NSURL.URLWithString(url) ?: return false
    val app = UIApplication.sharedApplication
    if (!app.canOpenURL(nsUrl)) return false
    app.openURL(nsUrl, options = emptyMap<Any?, Any>(), completionHandler = null)
    return true
  }

  override fun dial(phoneNumber: String) { if (!open("tel:$phoneNumber")) toast("Número: $phoneNumber") }
  override fun sendSms(phoneNumber: String) { if (!open("sms:$phoneNumber")) toast("Sem aplicação de SMS.") }
  override fun openMap(latitude: Double, longitude: Double, label: String) {
    open("https://maps.apple.com/?ll=$latitude,$longitude&q=${ao.gfree.criancasaude.core.urlEncode(label)}")
  }
  override fun openUrl(url: String): Boolean = url.startsWith("https://") && open(url)
  override fun shareFile(bytes: ByteArray, fileName: String, mimeType: String) =
    IosBridge.native.shareFile(bytes.toNSData(), fileName, mimeType)
  override fun hapticSuccess() = playSystemFeedback(FeedbackKind.SUCCESS)
  override fun hapticNotification() = playSystemFeedback(FeedbackKind.NOTIFICATION)
}

class IosPlatformDeps(override val firebaseAvailable: Boolean) : PlatformDeps {
  override val crypto: CryptoBox = IosCryptoBox()
  override val keyValueStore: KeyValueStore = IosKeyValueStore()
  override val files: PrivateFiles = IosPrivateFiles()
  override val identity: IdentityProvider = IosIdentityProvider()
  override val biometrics: BiometricAuthenticator = IosBiometricAuthenticator()

  override fun databaseBuilder(): RoomDatabase.Builder<AppDatabase> {
    val dir = appSupportDir("db")
    return Room.databaseBuilder<AppDatabase>(name = "$dir/${AppDatabase.FILE_NAME}")
  }
}
