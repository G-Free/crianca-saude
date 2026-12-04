package ao.gfree.criancasaude.security

/** Acesso a ficheiros no diretório privado da app (excluído de backups). */
interface PrivateFiles {
  suspend fun write(name: String, bytes: ByteArray)
  suspend fun read(name: String): ByteArray?
  suspend fun delete(name: String)
  suspend fun deleteAll()
}

/** Ficheiros (fotos de receitas, exames…) cifrados com AES-GCM antes de tocarem no disco. */
class BlobVault(private val files: PrivateFiles, private val crypto: CryptoBox) {
  private val safeName = Regex("^[a-zA-Z0-9_\\-]{1,140}$")

  suspend fun write(name: String, bytes: ByteArray) {
    require(safeName.matches(name)) { "Nome de ficheiro inválido" }
    files.write(name, crypto.seal(bytes))
  }

  suspend fun read(name: String): ByteArray? {
    if (!safeName.matches(name)) return null
    return files.read(name)?.let { runCatching { crypto.open(it) }.getOrNull() }
  }

  suspend fun delete(name: String) { if (safeName.matches(name)) files.delete(name) }
  suspend fun deleteAll() = files.deleteAll()
}
