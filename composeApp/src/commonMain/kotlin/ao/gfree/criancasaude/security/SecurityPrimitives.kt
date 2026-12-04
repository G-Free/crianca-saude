package ao.gfree.criancasaude.security

/**
 * Cifra autenticada (AES-256-GCM) com chave não exportável guardada no hardware do dispositivo
 * (Android Keystore / iOS Keychain + Secure Enclave quando disponível).
 * O resultado de [seal] inclui o nonce; [open] falha se os dados tiverem sido alterados.
 */
interface CryptoBox {
  fun seal(plain: ByteArray): ByteArray
  fun open(sealed: ByteArray): ByteArray
}

/** Armazenamento chave-valor simples da plataforma (SharedPreferences / NSUserDefaults). */
interface KeyValueStore {
  fun getString(key: String): String?
  fun putString(key: String, value: String?)
  fun clear()
}

/** Gerador de bytes aleatórios criptograficamente seguro. */
expect fun secureRandomBytes(size: Int): ByteArray

/**
 * Preferências cifradas: cada valor é cifrado com [CryptoBox] antes de ir para o [KeyValueStore],
 * pelo que nem um backup nem acesso ao sistema de ficheiros revelam o conteúdo.
 */
class SecureSettings(private val store: KeyValueStore, private val crypto: CryptoBox) {
  fun get(key: String): String? = runCatching {
    store.getString(key)?.let { crypto.open(Base64Url.decode(it)).decodeToString() }
  }.getOrNull()

  fun put(key: String, value: String?) {
    if (value == null) store.putString(key, null)
    else store.putString(key, Base64Url.encode(crypto.seal(value.encodeToByteArray())))
  }

  fun getBoolean(key: String, default: Boolean = false): Boolean = get(key)?.toBooleanStrictOrNull() ?: default
  fun putBoolean(key: String, value: Boolean) = put(key, value.toString())
  fun getLong(key: String, default: Long = 0L): Long = get(key)?.toLongOrNull() ?: default
  fun putLong(key: String, value: Long) = put(key, value.toString())
  fun getInt(key: String, default: Int = 0): Int = get(key)?.toIntOrNull() ?: default
  fun putInt(key: String, value: Int) = put(key, value.toString())
  fun clear() = store.clear()
}

/** Base64 URL-safe sem padding (implementação comum, sem dependências de plataforma). */
object Base64Url {
  private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

  fun encode(bytes: ByteArray): String {
    val sb = StringBuilder((bytes.size * 4 + 2) / 3)
    var i = 0
    while (i < bytes.size) {
      val b0 = bytes[i].toInt() and 0xFF
      val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else -1
      val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else -1
      sb.append(ALPHABET[b0 shr 2])
      sb.append(ALPHABET[((b0 and 0x03) shl 4) or (if (b1 >= 0) b1 shr 4 else 0)])
      if (b1 >= 0) sb.append(ALPHABET[((b1 and 0x0F) shl 2) or (if (b2 >= 0) b2 shr 6 else 0)])
      if (b2 >= 0) sb.append(ALPHABET[b2 and 0x3F])
      i += 3
    }
    return sb.toString()
  }

  fun decode(text: String): ByteArray {
    val clean = text.trimEnd('=')
    val out = ArrayList<Byte>(clean.length * 3 / 4)
    var buffer = 0
    var bits = 0
    for (ch in clean) {
      val v = when (ch) {
        '+' -> 62
        '/' -> 63
        else -> ALPHABET.indexOf(ch)
      }
      require(v >= 0) { "Base64 inválido" }
      buffer = (buffer shl 6) or v
      bits += 6
      if (bits >= 8) {
        bits -= 8
        out.add(((buffer shr bits) and 0xFF).toByte())
      }
    }
    return out.toByteArray()
  }
}
