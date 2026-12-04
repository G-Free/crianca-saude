package ao.gfree.criancasaude.platform

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ao.gfree.criancasaude.security.BiometricAuthenticator
import ao.gfree.criancasaude.security.BiometricResult
import ao.gfree.criancasaude.security.CryptoBox
import ao.gfree.criancasaude.security.KeyValueStore
import ao.gfree.criancasaude.security.PrivateFiles
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val KEYSTORE = "AndroidKeyStore"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

private fun keyStore(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

/**
 * AES-256-GCM com chave gerada e guardada no Android Keystore (hardware/StrongBox quando disponível).
 * A chave nunca sai do Keystore; formato: [12 bytes IV][ciphertext+tag].
 */
class AndroidCryptoBox(private val alias: String = "cs_data_key_v1") : CryptoBox {
  private val key: SecretKey by lazy { loadOrCreate() }

  private fun loadOrCreate(): SecretKey {
    (keyStore().getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
    val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
    val spec = { strongBox: Boolean ->
      KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setRandomizedEncryptionRequired(true)
        .apply { if (strongBox && android.os.Build.VERSION.SDK_INT >= 28) setIsStrongBoxBacked(true) }
        .build()
    }
    return runCatching { gen.init(spec(true)); gen.generateKey() }.getOrElse { gen.init(spec(false)); gen.generateKey() }
  }

  override fun seal(plain: ByteArray): ByteArray {
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, key)
    return cipher.iv + cipher.doFinal(plain)
  }

  override fun open(sealed: ByteArray): ByteArray {
    require(sealed.size > 12) { "Dados cifrados inválidos" }
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 0, 12))
    return cipher.doFinal(sealed, 12, sealed.size - 12)
  }
}

class AndroidKeyValueStore(context: Context) : KeyValueStore {
  private val prefs = context.getSharedPreferences("cs_secure_prefs", Context.MODE_PRIVATE)
  override fun getString(key: String): String? = prefs.getString(key, null)
  override fun putString(key: String, value: String?) {
    prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
  }
  override fun clear() { prefs.edit().clear().apply() }
}

/** Ficheiros em noBackupFilesDir: nunca incluídos em backups automáticos. */
class AndroidPrivateFiles(context: Context) : PrivateFiles {
  private val dir = File(context.noBackupFilesDir, "vault").apply { mkdirs() }
  override suspend fun write(name: String, bytes: ByteArray) = withContext(Dispatchers.IO) { File(dir, name).writeBytes(bytes) }
  override suspend fun read(name: String): ByteArray? = withContext(Dispatchers.IO) { File(dir, name).takeIf { it.exists() }?.readBytes() }
  override suspend fun delete(name: String) { withContext(Dispatchers.IO) { File(dir, name).delete() } }
  override suspend fun deleteAll() { withContext(Dispatchers.IO) { dir.listFiles()?.forEach { it.delete() } } }
}

/**
 * Biometria forte com CryptoObject: o desbloqueio só é aceite se o sistema libertar
 * uma chave do Keystore que exige autenticação biométrica (não basta um callback).
 */
class AndroidBiometricAuthenticator(private val activityProvider: () -> FragmentActivity?) : BiometricAuthenticator {
  private val alias = "cs_biometric_key_v1"

  override fun isAvailable(): Boolean {
    val activity = activityProvider() ?: return false
    return BiometricManager.from(activity).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
  }

  private fun biometricKey(): SecretKey {
    (keyStore().getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
    val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
    gen.init(
      KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setUserAuthenticationRequired(true)
        .setInvalidatedByBiometricEnrollment(true)
        .apply {
          if (android.os.Build.VERSION.SDK_INT >= 30) setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        .build(),
    )
    return gen.generateKey()
  }

  private fun initCipher(): Cipher? = try {
    Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, biometricKey()) }
  } catch (e: KeyPermanentlyInvalidatedException) {
    // Biometria alterada no dispositivo: a chave é invalidada e o utilizador tem de usar o PIN.
    runCatching { keyStore().deleteEntry(alias) }
    null
  }

  override fun authenticate(title: String, subtitle: String, onResult: (BiometricResult) -> Unit) {
    val activity = activityProvider() ?: return onResult(BiometricResult.Error("Indisponível"))
    val cipher = initCipher() ?: return onResult(BiometricResult.Error("A biometria do dispositivo foi alterada. Use o PIN e volte a ativar a biometria."))
    val prompt = BiometricPrompt(
      activity,
      ContextCompat.getMainExecutor(activity),
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          val ok = runCatching { result.cryptoObject?.cipher?.doFinal(ByteArray(16)) != null }.getOrDefault(false)
          onResult(if (ok) BiometricResult.Success else BiometricResult.Error("Verificação biométrica inválida"))
        }
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          onResult(
            if (errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) BiometricResult.Cancelled
            else BiometricResult.Error(errString.toString()),
          )
        }
      },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
      .setTitle(title)
      .setSubtitle(subtitle)
      .setNegativeButtonText("Usar PIN")
      .setAllowedAuthenticators(BIOMETRIC_STRONG)
      .build()
    prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
  }
}
