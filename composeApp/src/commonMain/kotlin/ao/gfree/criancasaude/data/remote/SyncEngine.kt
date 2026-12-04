package ao.gfree.criancasaude.data.remote

import ao.gfree.criancasaude.data.local.RecordKind
import ao.gfree.criancasaude.data.local.RecordStore
import ao.gfree.criancasaude.data.local.StoreJson
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.platform.AppLog
import ao.gfree.criancasaude.security.SecureSettings
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.time.Instant

/** Linha enviada para a tabela public.records (o conteúdo clínico vai em [data]). */
@Serializable
data class RecordRow(
  val owner: String,
  val kind: String,
  val id: String,
  @SerialName("child_id") val childId: String = "",
  val data: JsonObject = JsonObject(emptyMap()),
  val deleted: Boolean = false,
)

/** Linha recebida da tabela public.records. */
@Serializable
data class RemoteRecordRow(
  val kind: String,
  val id: String,
  @SerialName("child_id") val childId: String = "",
  val data: JsonObject = JsonObject(emptyMap()),
  val deleted: Boolean = false,
  @SerialName("updated_at") val updatedAt: String,
)

/** Serializador de domínio de cada tipo sincronizado. */
@Suppress("UNCHECKED_CAST")
internal val SyncSerializers: Map<RecordKind, KSerializer<Any?>> = mapOf<RecordKind, KSerializer<*>>(
  RecordKind.CHILD to Child.serializer(),
  RecordKind.VACCINE to VaccineRecord.serializer(),
  RecordKind.GROWTH to GrowthRecord.serializer(),
  RecordKind.MEDICATION to Medication.serializer(),
  RecordKind.CONSULTATION to Consultation.serializer(),
  RecordKind.EXAM to ClinicalExam.serializer(),
  RecordKind.DIARY to ClinicalDiaryEntry.serializer(),
  RecordKind.GOAL to HealthGoal.serializer(),
  RecordKind.DOCTOR to DoctorContact.serializer(),
  RecordKind.MILESTONE to DevelopmentalMilestone.serializer(),
  RecordKind.ROUTINE to BabyRoutineEntry.serializer(),
  RecordKind.HISTORY to ClinicalHistoryEvent.serializer(),
  RecordKind.CONSENT to ConsentSetting.serializer(),
).mapValues { it.value as KSerializer<Any?> }

sealed interface SyncStatus {
  data object Idle : SyncStatus
  data object LocalOnly : SyncStatus
  data object Syncing : SyncStatus
  data class Synced(val atMillis: Long) : SyncStatus
  data class Blocked(val reason: String) : SyncStatus
  data class Error(val message: String) : SyncStatus
}

/**
 * Sincronização com a base Postgres (Supabase):
 * - envio: a outbox local é enviada em lotes (upsert); remoções são "lápides" (deleted = true);
 * - receção: pede só as linhas alteradas desde o último carimbo do servidor (cursor),
 *   sem sobrepor alterações locais ainda por enviar.
 * O servidor valida cada registo (lista branca de campos, criança existente) e isola cada conta (RLS).
 */
class SyncEngine(
  private val store: RecordStore,
  private val client: SupabaseClient,
  private val prefs: SecureSettings,
  private val clock: () -> Long,
) {
  private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
  val status: StateFlow<SyncStatus> = _status.asStateFlow()
  private val mutex = Mutex()

  companion object {
    const val MAX_ATTEMPTS = 5
    private const val BATCH = 200
    private const val PAGE = 500L
    private const val EPOCH = "1970-01-01T00:00:00Z"
  }

  fun setLocalOnly() { _status.value = SyncStatus.LocalOnly }
  fun setBlocked(reason: String) { _status.value = SyncStatus.Blocked(reason) }

  private fun cursorKey(uid: String) = "sync.cursor.$uid"

  /** Envia o que está pendente e depois recebe as alterações do servidor. */
  suspend fun syncNow(uid: String): Result<Int> = mutex.withLock {
    _status.value = SyncStatus.Syncing
    val pushed = runCatching { push(uid) }
    val pulled = runCatching { pull(uid) }
    val error = pushed.exceptionOrNull() ?: pulled.exceptionOrNull()
    if (error != null) {
      AppLog.w("Sync", "Sincronização incompleta", error)
      _status.value = SyncStatus.Error("Sem ligação ao servidor. As alterações ficam guardadas e serão enviadas automaticamente.")
      Result.failure(error)
    } else {
      _status.value = SyncStatus.Synced(clock())
      Result.success(pushed.getOrDefault(0))
    }
  }

  private suspend fun push(uid: String): Int {
    val ops = store.pendingOps(uid)
    if (ops.isEmpty()) return 0
    // Crianças primeiro: os restantes registos exigem que a criança já exista no servidor.
    val groups = ops.groupBy { it.kind to it.recordId }.entries
      .sortedBy { (key, _) -> if (key.first == RecordKind.CHILD.name) 0 else 1 }
    val rows = mutableListOf<Pair<RecordRow, List<Long>>>()
    for ((key, group) in groups) {
      val seqs = group.map { it.seq }
      val kind = runCatching { RecordKind.valueOf(key.first) }.getOrNull()
      val serializer = kind?.let { SyncSerializers[it] }
      if (kind?.collection == null || serializer == null || group.last().attempts >= MAX_ATTEMPTS) {
        seqs.forEach { store.completeOp(it) }
        continue
      }
      val row = if (group.last().op == "DELETE") {
        RecordRow(owner = uid, kind = kind.name, id = key.second, deleted = true)
      } else {
        val entity = store.entity(uid, kind, key.second)
        val value = entity?.let { store.decode(serializer, it.payload) }
        if (entity == null || value == null) {
          seqs.forEach { store.completeOp(it) }
          continue
        }
        val json = StoreJson.encodeToJsonElement(serializer, value).jsonObject
        RecordRow(owner = uid, kind = kind.name, id = key.second, childId = entity.childId, data = json)
      }
      rows += row to seqs
    }
    var sent = 0
    for (chunk in rows.chunked(BATCH)) {
      try {
        client.from("records").upsert(chunk.map { it.first }) { onConflict = "owner,kind,id" }
        chunk.forEach { (row, seqs) -> markSent(uid, row, seqs) }
        sent += chunk.size
      } catch (e: Exception) {
        if (isNetworkError(e)) throw e
        // Um registo recusado não pode bloquear os outros: reenvia um a um para o isolar.
        for ((row, seqs) in chunk) {
          try {
            client.from("records").upsert(listOf(row)) { onConflict = "owner,kind,id" }
            markSent(uid, row, seqs)
            sent++
          } catch (single: Exception) {
            if (isNetworkError(single)) throw single
            AppLog.w("Sync", "Registo ${row.kind} recusado pelo servidor", single)
            store.failOp(seqs.last(), single::class.simpleName ?: "erro")
          }
        }
      }
    }
    return sent
  }

  private suspend fun markSent(uid: String, row: RecordRow, seqs: List<Long>) {
    seqs.forEach { store.completeOp(it) }
    if (!row.deleted) {
      store.entity(uid, RecordKind.valueOf(row.kind), row.id)?.let { store.rawUpsert(it.copy(remoteKnown = true)) }
    }
  }

  private fun isNetworkError(e: Exception): Boolean {
    val name = e::class.simpleName.orEmpty()
    return name.contains("HttpRequest") || name.contains("Timeout") || name.contains("IOException") ||
      name.contains("UnresolvedAddress") || name.contains("Connect")
  }

  private suspend fun pull(uid: String) {
    var cursor = prefs.get(cursorKey(uid)) ?: EPOCH
    while (true) {
      val since = cursor
      val rows = client.from("records").select {
        filter {
          eq("owner", uid)
          gt("updated_at", since)
        }
        order("updated_at", Order.ASCENDING)
        limit(PAGE)
      }.decodeList<RemoteRecordRow>()
      if (rows.isEmpty()) break
      rows.forEach { apply(uid, it) }
      cursor = rows.last().updatedAt
      prefs.put(cursorKey(uid), cursor)
      if (rows.size < PAGE) break
    }
  }

  private suspend fun apply(uid: String, row: RemoteRecordRow) {
    val kind = runCatching { RecordKind.valueOf(row.kind) }.getOrNull() ?: return
    if (store.hasPending(uid, kind, row.id)) return
    if (row.deleted) {
      store.rawDelete(uid, kind, row.id)
      return
    }
    val serializer = SyncSerializers[kind] ?: return
    val value = runCatching { StoreJson.decodeFromJsonElement(serializer, row.data) }
      .onFailure { AppLog.w("Sync", "Registo remoto ilegível (${kind.name})", it) }
      .getOrNull() ?: return
    val millis = runCatching { Instant.parse(row.updatedAt).toEpochMilliseconds() }.getOrDefault(clock())
    store.put(
      ownerId = uid, kind = kind, id = row.id, childId = row.childId, serializer = serializer, value = value,
      sync = false, updatedAt = millis, remoteKnown = true,
    )
  }
}
