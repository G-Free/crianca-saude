package ao.gfree.criancasaude.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.fragment.app.FragmentActivity
import ao.gfree.criancasaude.app.AppConfig
import ao.gfree.criancasaude.app.PlatformDeps
import ao.gfree.criancasaude.core.urlEncode
import ao.gfree.criancasaude.data.local.AppDatabase
import ao.gfree.criancasaude.data.remote.IdentityProvider
import ao.gfree.criancasaude.security.BiometricAuthenticator
import ao.gfree.criancasaude.security.CryptoBox
import ao.gfree.criancasaude.security.KeyValueStore
import ao.gfree.criancasaude.security.PrivateFiles
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.io.File
import java.lang.ref.WeakReference

/** Atividade em primeiro plano (para diálogos do sistema: biometria, Credential Manager). */
object CurrentActivity {
  private var ref: WeakReference<FragmentActivity>? = null
  fun set(activity: FragmentActivity?) { ref = activity?.let { WeakReference(it) } }
  fun get(): FragmentActivity? = ref?.get()
}

class AndroidPlatformActions(private val activity: Activity) : PlatformActions {
  override fun toast(message: String, long: Boolean) {
    Toast.makeText(activity, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
  }

  private fun start(intent: Intent): Boolean = try {
    activity.startActivity(intent); true
  } catch (_: ActivityNotFoundException) { false }

  override fun dial(phoneNumber: String) {
    if (!start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber")))) toast("Sem aplicação de telefone. Número: $phoneNumber", true)
  }

  override fun sendSms(phoneNumber: String) {
    if (!start(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phoneNumber")))) toast("Sem aplicação de SMS.")
  }

  override fun openMap(latitude: Double, longitude: Double, label: String) {
    val geo = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${urlEncode(label)})")
    if (!start(Intent(Intent.ACTION_VIEW, geo))) {
      if (!openUrl("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")) toast("Coordenadas: $latitude, $longitude", true)
    }
  }

  override fun openUrl(url: String): Boolean {
    if (!url.startsWith("https://")) return false
    return start(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
  }

  override fun shareFile(bytes: ByteArray, fileName: String, mimeType: String) {
    val dir = File(activity.cacheDir, "shared").apply { mkdirs() }
    cleanupSharedFiles(activity, maxAgeMs = 0) // só existe um ficheiro partilhado de cada vez
    val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val file = File(dir, safe).apply { writeBytes(bytes) }
    val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    start(Intent.createChooser(send, "Partilhar").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
  }

  override fun hapticSuccess() {
    activity.window?.decorView?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    AndroidChime.playSuccess()
  }

  override fun hapticNotification() {
    activity.window?.decorView?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    AndroidChime.playNotification()
  }

  companion object {
    /** Apaga ficheiros temporários de partilha (PDF/JSON) mais antigos que [maxAgeMs]. */
    fun cleanupSharedFiles(context: Context, maxAgeMs: Long = 10 * 60_000L) {
      val now = System.currentTimeMillis()
      File(context.cacheDir, "shared").listFiles()?.forEach { if (now - it.lastModified() >= maxAgeMs) it.delete() }
    }
  }
}

/** Google Sign-In via Credential Manager. O ID de cliente Web está em AppConfig.GOOGLE_WEB_CLIENT_ID. */
class AndroidIdentityProvider(private val appContext: Context) : IdentityProvider {
  override val supportsApple: Boolean = false

  override suspend fun googleIdToken(): Result<String> {
    val activity = CurrentActivity.get() ?: return Result.failure(IllegalStateException("Indisponível"))
    val clientId = AppConfig.GOOGLE_WEB_CLIENT_ID.takeIf { it.isNotBlank() }
      ?: return Result.failure(IllegalStateException("O início de sessão com a Google ainda não está configurado."))
    return try {
      val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
      val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
      val response = CredentialManager.create(activity).getCredential(activity, request)
      val credential = response.credential
      if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
      } else {
        Result.failure(IllegalStateException("Credencial não suportada."))
      }
    } catch (e: GetCredentialCancellationException) {
      Result.failure(IllegalStateException("Início de sessão cancelado."))
    } catch (e: Exception) {
      AppLog.w("Identity", "Google Sign-In falhou", e)
      Result.failure(IllegalStateException("Não foi possível iniciar sessão com a Google."))
    }
  }

  /** Em Android, a Apple usa o fluxo pelo navegador (ver AuthService.signInWithOAuth). */
  override suspend fun appleIdToken(): Result<Pair<String, String>> =
    Result.failure(UnsupportedOperationException("Disponível apenas em iOS."))

  override suspend fun clearCredentialState() {
    runCatching { CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest()) }
  }
}

class AndroidPlatformDeps(private val context: Context) : PlatformDeps {
  override val crypto: CryptoBox = AndroidCryptoBox()
  override val keyValueStore: KeyValueStore = AndroidKeyValueStore(context)
  override val files: PrivateFiles = AndroidPrivateFiles(context)
  override val identity: IdentityProvider = AndroidIdentityProvider(context)
  override val biometrics: BiometricAuthenticator = AndroidBiometricAuthenticator { CurrentActivity.get() }

  override fun databaseBuilder(): RoomDatabase.Builder<AppDatabase> {
    val dbFile = File(context.noBackupFilesDir, AppDatabase.FILE_NAME)
    return Room.databaseBuilder<AppDatabase>(context = context.applicationContext, name = dbFile.absolutePath)
  }
}
