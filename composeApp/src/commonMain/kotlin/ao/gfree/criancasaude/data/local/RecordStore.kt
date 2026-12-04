package ao.gfree.criancasaude.data.local

import ao.gfree.criancasaude.core.nowMillis
import ao.gfree.criancasaude.platform.AppLog
import ao.gfree.criancasaude.security.CryptoBox
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** Tipos de registo guardados localmente. [collection] é o nome da coleção no Firestore (null = só local). */
enum class RecordKind(val collection: String?) {
  CHILD("children"),
  VACCINE("vaccines"),
  GROWTH("growth"),
  MEDICATION("medications"),
  CONSULTATION("consultations"),
  EXAM("exams"),
  DIARY("diary"),
  GOAL("goals"),
  DOCTOR("doctors"),
  MILESTONE("milestones"),
  ROUTINE("routines"),
  HISTORY("history"),
  CONSENT("consents"),
  /** Metadados de anexos: os ficheiros ficam cifrados no dispositivo e não são enviados. */
  ATTACHMENT(null),
  /** Unidades sugeridas pelo utilizador (enviadas para moderação via Cloud Function). */
  FACILITY(null),
}

/** Dono dos registos quando o utilizador usa a app sem conta (modo apenas neste dispositivo). */
const val LOCAL_OWNER = "local"

val StoreJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
  explicitNulls = false
}

/**
 * Armazenamento cifrado de registos. Todas as escritas locais passam por aqui;
 * as escritas de utilizadores autenticados entram também na outbox para sincronização.
 */
class RecordStore(private val dao: RecordDao, private val crypto: CryptoBox) {

  fun <T> encode(serializer: KSerializer<T>, value: T): ByteArray =
    crypto.seal(StoreJson.encodeToString(serializer, value).encodeToByteArray())

  fun <T> decode(serializer: KSerializer<T>, payload: ByteArray): T? = try {
    StoreJson.decodeFromString(serializer, crypto.open(payload).decodeToString())
  } catch (e: Exception) {
    AppLog.w("RecordStore", "Registo ilegível ignorado", e)
    null
  }

  fun <T> observe(ownerId: String, kind: RecordKind, serializer: KSerializer<T>): Flow<List<T>> =
    dao.observeKind(ownerId, kind.name).map { rows -> rows.mapNotNull { decode(serializer, it.payload) } }

  suspend fun <T> list(ownerId: String, kind: RecordKind, serializer: KSerializer<T>): List<T> =
    dao.listKind(ownerId, kind.name).mapNotNull { decode(serializer, it.payload) }

  suspend fun <T> get(ownerId: String, kind: RecordKind, id: String, serializer: KSerializer<T>): T? =
    dao.get(ownerId, kind.name, id)?.let { decode(serializer, it.payload) }

  /** Grava localmente e, se [sync] e o tipo tiver coleção remota, agenda o envio. */
  suspend fun <T> put(
    ownerId: String,
    kind: RecordKind,
    id: String,
    childId: String,
    serializer: KSerializer<T>,
    value: T,
    sync: Boolean = true,
    updatedAt: Long = nowMillis(),
    remoteKnown: Boolean? = null,
  ) {
    val existing = dao.get(ownerId, kind.name, id)
    dao.upsert(
      RecordEntity(
        ownerId = ownerId,
        kind = kind.name,
        id = id,
        childId = childId,
        updatedAt = updatedAt,
        remoteKnown = remoteKnown ?: (existing?.remoteKnown ?: false),
        payload = encode(serializer, value),
      ),
    )
    if (sync && kind.collection != null) {
      dao.enqueue(OutboxEntity(ownerId = ownerId, kind = kind.name, recordId = id, op = "UPSERT", createdAt = nowMillis()))
    }
  }

  suspend fun delete(ownerId: String, kind: RecordKind, id: String, sync: Boolean = true) {
    val existing = dao.get(ownerId, kind.name, id)
    dao.delete(ownerId, kind.name, id)
    if (sync && kind.collection != null && existing != null) {
      dao.enqueue(OutboxEntity(ownerId = ownerId, kind = kind.name, recordId = id, op = "DELETE", createdAt = nowMillis()))
    }
  }

  /** Elimina a criança e todos os registos associados (cascata local + remota via outbox). */
  suspend fun deleteChildCascade(ownerId: String, childId: String) {
    dao.listForChild(ownerId, childId).forEach { row ->
      delete(ownerId, RecordKind.valueOf(row.kind), row.id)
    }
    delete(ownerId, RecordKind.CHILD, childId)
  }

  suspend fun entity(ownerId: String, kind: RecordKind, id: String): RecordEntity? = dao.get(ownerId, kind.name, id)
  suspend fun entities(ownerId: String, kind: RecordKind): List<RecordEntity> = dao.listKind(ownerId, kind.name)
  suspend fun allForOwner(ownerId: String): List<RecordEntity> = dao.listOwner(ownerId)
  suspend fun rawUpsert(entity: RecordEntity) = dao.upsert(entity)
  suspend fun rawDelete(ownerId: String, kind: RecordKind, id: String) = dao.delete(ownerId, kind.name, id)

  fun pendingCount(ownerId: String): Flow<Int> = dao.observePendingCount(ownerId)
  suspend fun pendingOps(ownerId: String): List<OutboxEntity> = dao.pendingOps(ownerId)
  suspend fun hasPending(ownerId: String, kind: RecordKind, id: String): Boolean = dao.pendingFor(ownerId, kind.name, id) > 0
  suspend fun completeOp(seq: Long) = dao.removeOp(seq)
  suspend fun failOp(seq: Long, error: String) = dao.markFailed(seq, error.take(200))

  /** Ao iniciar sessão, os dados criados sem conta passam a pertencer ao utilizador e são enviados. */
  suspend fun adoptLocalData(uid: String) {
    val local = dao.listOwner(LOCAL_OWNER)
    if (local.isEmpty()) return
    dao.adoptLocalData(LOCAL_OWNER, uid)
    dao.clearOutbox(uid)
    local.forEach { row ->
      if (RecordKind.valueOf(row.kind).collection != null) {
        dao.enqueue(OutboxEntity(ownerId = uid, kind = row.kind, recordId = row.id, op = "UPSERT", createdAt = nowMillis()))
      }
    }
  }

  /** Apaga TODOS os dados locais (usado ao terminar sessão). */
  suspend fun wipeAll() {
    dao.deleteAll()
    dao.clearAllOutbox()
  }
}
