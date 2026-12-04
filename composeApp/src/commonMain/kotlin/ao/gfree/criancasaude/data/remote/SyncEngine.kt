package ao.gfree.criancasaude.data.remote

import ao.gfree.criancasaude.data.local.RecordKind
import ao.gfree.criancasaude.data.local.RecordStore
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.platform.AppLog
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.ServerTimestampBehavior
import dev.gitlive.firebase.firestore.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer

/** Liga um tipo de registo local ao respetivo documento Firestore. */
class SyncAdapter<D>(
  val kind: RecordKind,
  val serializer: KSerializer<D>,
  val idOf: (D) -> String,
  val childIdOf: (D) -> String,
  val write: suspend (FirebaseFirestore, path: String, value: D, uid: String) -> Unit,
  /** Devolve o registo e o carimbo de atualização do servidor (ms). */
  val read: (DocumentSnapshot) -> Pair<D, Long>?,
)

private fun timestampMillis(ts: Any?): Long = when (ts) {
  is Timestamp -> ts.seconds * 1000 + ts.nanoseconds / 1_000_000
  else -> 0L
}

private inline fun <reified D, reified R : Any> adapter(
  kind: RecordKind,
  serializer: KSerializer<D>,
  noinline idOf: (D) -> String,
  noinline childIdOf: (D) -> String,
  crossinline toDto: (D, String) -> R,
  crossinline toDomain: (R, Long) -> D,
  crossinline updatedAtOf: (R) -> Any?,
): SyncAdapter<D> = SyncAdapter(
  kind = kind,
  serializer = serializer,
  idOf = idOf,
  childIdOf = childIdOf,
  write = { fs, path, value, uid -> fs.document(path).set(toDto(value, uid)) },
  read = { snap ->
    runCatching {
      val dto = snap.data<R>(ServerTimestampBehavior.ESTIMATE)
      val millis = timestampMillis(updatedAtOf(dto))
      toDomain(dto, millis) to millis
    }.onFailure { AppLog.w("Sync", "Documento remoto ignorado (${kind.name})", it) }.getOrNull()
  },
)

/** Todos os tipos sincronizados com o Firestore. */
val SyncAdapters: List<SyncAdapter<*>> = listOf(
  adapter(RecordKind.CHILD, Child.serializer(), { it.id }, { it.id }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.VACCINE, VaccineRecord.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.GROWTH, GrowthRecord.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.MEDICATION, Medication.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.CONSULTATION, Consultation.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.EXAM, ClinicalExam.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.DIARY, ClinicalDiaryEntry.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.GOAL, HealthGoal.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.DOCTOR, DoctorContact.serializer(), { it.id }, { "" }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.MILESTONE, DevelopmentalMilestone.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.ROUTINE, BabyRoutineEntry.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.HISTORY, ClinicalHistoryEvent.serializer(), { it.id }, { it.childId }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
  adapter(RecordKind.CONSENT, ConsentSetting.serializer(), { it.id }, { "" }, { d, u -> d.toDto(u) }, { r, t -> r.toDomain(t) }, { it.updatedAt }),
)

sealed interface SyncStatus {
  data object Idle : SyncStatus
  data object LocalOnly : SyncStatus
  data object Syncing : SyncStatus
  data class Synced(val atMillis: Long) : SyncStatus
  data class Blocked(val reason: String) : SyncStatus
  data class Error(val message: String) : SyncStatus
}

/**
 * Sincronização bidirecional:
 * - envio: processa a outbox (última versão de cada registo ganha), com reintentos;
 * - receção: ouve as coleções do utilizador e aplica alterações remotas mais recentes,
 *   sem sobrepor alterações locais ainda por enviar;
 * - remoções remotas são refletidas localmente.
 */
class SyncEngine(
  private val store: RecordStore,
  private val firestore: () -> FirebaseFirestore,
  private val scope: CoroutineScope,
  private val clock: () -> Long,
) {
  private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
  val status: StateFlow<SyncStatus> = _status.asStateFlow()

  private val pushMutex = Mutex()
  private val listeners = mutableListOf<Job>()
  private var listeningUid: String? = null
  private val adapters = SyncAdapters.associateBy { it.kind }

  companion object {
    const val MAX_ATTEMPTS = 5
  }

  fun setLocalOnly() { stopListening(); _status.value = SyncStatus.LocalOnly }
  fun setBlocked(reason: String) { stopListening(); _status.value = SyncStatus.Blocked(reason) }

  fun startListening(uid: String) {
    if (listeningUid == uid) return
    stopListening()
    listeningUid = uid
    SyncAdapters.forEach { adapter ->
      val col = adapter.kind.collection ?: return@forEach
      listeners += scope.launch {
        firestore().collection("users/$uid/$col").snapshots
          .catch { e ->
            AppLog.w("Sync", "Listener ${adapter.kind.name} falhou", e)
            _status.value = SyncStatus.Error("Não foi possível receber dados da nuvem.")
          }
          .collect { snapshot ->
            // Um snapshot vindo da cache (ex.: sem rede) pode estar vazio: nunca o usar para apagar dados locais.
            reconcile(uid, adapter, snapshot.documents, allowDeletes = !snapshot.metadata.isFromCache)
          }
      }
    }
  }

  fun stopListening() {
    listeners.forEach { it.cancel() }
    listeners.clear()
    listeningUid = null
  }

  private suspend fun <D> reconcile(uid: String, adapter: SyncAdapter<D>, docs: List<DocumentSnapshot>, allowDeletes: Boolean) {
    val remoteIds = HashSet<String>()
    for (doc in docs) {
      val (value, remoteUpdated) = adapter.read(doc) ?: continue
      val id = adapter.idOf(value)
      remoteIds += id
      if (store.hasPending(uid, adapter.kind, id)) continue
      val local = store.entity(uid, adapter.kind, id)
      if (local == null || remoteUpdated > local.updatedAt || !local.remoteKnown) {
        store.put(
          ownerId = uid, kind = adapter.kind, id = id, childId = adapter.childIdOf(value),
          serializer = adapter.serializer, value = value, sync = false,
          updatedAt = maxOf(remoteUpdated, local?.updatedAt ?: 0L), remoteKnown = true,
        )
      }
    }
    // Registos que existiam na nuvem e foram apagados noutro dispositivo.
    if (!allowDeletes) return
    store.entities(uid, adapter.kind)
      .filter { it.remoteKnown && it.id !in remoteIds && !store.hasPending(uid, adapter.kind, it.id) }
      .forEach { store.rawDelete(uid, adapter.kind, it.id) }
  }

  /** Envia a outbox. Devolve o número de registos sincronizados. */
  suspend fun pushPending(uid: String): Result<Int> = pushMutex.withLock {
    val ops = store.pendingOps(uid)
    if (ops.isEmpty()) {
      if (_status.value !is SyncStatus.Blocked) _status.value = SyncStatus.Synced(clock())
      return Result.success(0)
    }
    _status.value = SyncStatus.Syncing
    var done = 0
    var lastError: Throwable? = null
    val groups = ops.groupBy { it.kind to it.recordId }
    for ((key, group) in groups) {
      val (kindName, recordId) = key
      val kind = runCatching { RecordKind.valueOf(kindName) }.getOrNull()
      val last = group.last()
      val col = kind?.collection
      if (kind == null || col == null) { group.forEach { store.completeOp(it.seq) }; continue }
      if (last.attempts >= MAX_ATTEMPTS) {
        // Evita bloquear a fila para sempre; o registo continua guardado localmente.
        group.forEach { store.completeOp(it.seq) }
        continue
      }
      val path = "users/$uid/$col/$recordId"
      try {
        if (last.op == "DELETE") {
          firestore().document(path).delete()
        } else {
          val entity = store.entity(uid, kind, recordId)
          if (entity != null) writeEntity(uid, kind, path, entity.payload)
        }
        group.forEach { store.completeOp(it.seq) }
        if (last.op != "DELETE") {
          store.entity(uid, kind, recordId)?.let { store.rawUpsert(it.copy(remoteKnown = true)) }
        }
        done++
      } catch (e: Throwable) {
        lastError = e
        AppLog.w("Sync", "Falha a enviar ${kind.name}", e)
        store.failOp(last.seq, e::class.simpleName ?: "erro")
      }
    }
    _status.value = if (lastError == null) SyncStatus.Synced(clock())
    else SyncStatus.Error("Algumas alterações ficaram pendentes. Serão reenviadas automaticamente.")
    if (lastError != null && done == 0) Result.failure(lastError) else Result.success(done)
  }

  @Suppress("UNCHECKED_CAST")
  private suspend fun writeEntity(uid: String, kind: RecordKind, path: String, payload: ByteArray) {
    val adapter = adapters[kind] as? SyncAdapter<Any?> ?: return
    val value = store.decode(adapter.serializer, payload) ?: return
    adapter.write(firestore(), path, value, uid)
  }
}
