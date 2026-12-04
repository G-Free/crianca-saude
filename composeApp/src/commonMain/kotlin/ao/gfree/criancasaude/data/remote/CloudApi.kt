package ao.gfree.criancasaude.data.remote

import ao.gfree.criancasaude.core.formatMillis
import ao.gfree.criancasaude.core.nowMillis
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.platform.AppLog
import dev.gitlive.firebase.firestore.BaseTimestamp
import dev.gitlive.firebase.firestore.Direction
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.ServerTimestampBehavior
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.seconds

@Serializable data class CreateShareRequest(val childId: String, val professionalTitle: String, val modules: List<String>, val durationHours: Int)
@Serializable data class CreateShareResponse(val shareId: String, val token: String, val expiresAt: Long)
@Serializable data class ShareIdRequest(val shareId: String)
@Serializable data class TokenRequest(val token: String)
@Serializable data class OkResponse(val ok: Boolean = true)

/** Dados de uma criança partilhados com um profissional (apenas módulos autorizados). */
@Serializable
data class SharedChildSnapshot(
  val shareId: String = "",
  val childId: String = "",
  val modules: List<String> = emptyList(),
  val expiresAt: Long = 0L,
  val professionalTitle: String = "",
  val child: Child = Child(),
  val vaccines: List<VaccineRecord> = emptyList(),
  val growth: List<GrowthRecord> = emptyList(),
  val consultations: List<Consultation> = emptyList(),
  val medications: List<Medication> = emptyList(),
  val exams: List<ClinicalExam> = emptyList(),
  val diary: List<ClinicalDiaryEntry> = emptyList(),
  val history: List<ClinicalHistoryEvent> = emptyList(),
)

@Serializable data class ProfessionalWriteRequest(val token: String, val kind: String, val recordJson: String)
@Serializable data class ProfessionalWriteResponse(val id: String = "")

@Serializable data class ChatTurn(val role: String, val text: String)
@Serializable data class AssistantRequest(val message: String, val context: String, val language: String, val history: List<ChatTurn>)
@Serializable data class AssistantResponse(val reply: String = "")

@Serializable data class ExportResponse(val json: String = "")

@Serializable data class FacilitySuggestionRequest(val facilityJson: String)
@Serializable data class FacilityReportRequest(val facilityId: String, val facilityName: String, val field: String, val details: String)

@Serializable
data class ShareDoc(
  val shareId: String = "",
  val childId: String = "",
  val professionalTitle: String = "",
  val modules: List<String> = emptyList(),
  val durationHours: Int = 0,
  val expiresAt: BaseTimestamp? = null,
  val revoked: Boolean = false,
  val accessCount: Int = 0,
  val tokenHint: String = "",
)

@Serializable
data class AuditDoc(
  val action: String = "",
  val actorRole: String = "",
  val actorName: String = "",
  val childId: String = "",
  val details: String = "",
  val at: BaseTimestamp? = null,
)

private fun BaseTimestamp?.millis(): Long = (this as? Timestamp)?.let { it.seconds * 1000 + it.nanoseconds / 1_000_000 } ?: 0L

class CloudException(message: String) : Exception(message)

/** Chamadas às Cloud Functions (lógica sensível que não pode ficar no cliente). */
class CloudApi(
  private val functions: () -> FirebaseFunctions,
  private val firestore: () -> FirebaseFirestore,
) {
  private suspend inline fun <reified Req, reified Resp> call(name: String, req: Req): Resp = try {
    functions().httpsCallable(name, timeout = 60.seconds)(req).data<Resp>()
  } catch (e: Exception) {
    AppLog.w("Cloud", "Chamada $name falhou", e)
    throw CloudException(friendly(e))
  }

  private fun friendly(e: Exception): String {
    val m = e.message.orEmpty()
    return when {
      "UNAUTHENTICATED" in m || "unauthenticated" in m -> "Inicie sessão para usar esta funcionalidade."
      "PERMISSION_DENIED" in m || "permission-denied" in m -> "Sem permissão para esta operação."
      "NOT_FOUND" in m || "not-found" in m -> "Código inválido, expirado ou revogado."
      "FAILED_PRECONDITION" in m || "failed-precondition" in m -> m.substringAfterLast(":").trim().ifBlank { "Operação não permitida neste momento." }
      "RESOURCE_EXHAUSTED" in m || "resource-exhausted" in m -> "Demasiados pedidos. Aguarde um pouco."
      "UNAVAILABLE" in m || "network" in m.lowercase() -> "Sem ligação ao servidor. Verifique a internet."
      else -> "Ocorreu um erro no servidor. Tente novamente."
    }
  }

  suspend fun createShare(childId: String, professionalTitle: String, modules: List<String>, durationHours: Int): CreateShareResponse =
    call("createShare", CreateShareRequest(childId, professionalTitle.trim().take(120), modules, durationHours))

  suspend fun revokeShare(shareId: String) { call<ShareIdRequest, OkResponse>("revokeShare", ShareIdRequest(shareId)) }

  suspend fun redeemShare(token: String): SharedChildSnapshot =
    call("redeemShare", TokenRequest(normalizeToken(token)))

  suspend fun professionalWrite(token: String, kind: String, recordJson: String): String =
    call<ProfessionalWriteRequest, ProfessionalWriteResponse>("professionalWrite", ProfessionalWriteRequest(normalizeToken(token), kind, recordJson)).id

  suspend fun assistantChat(req: AssistantRequest): String =
    call<AssistantRequest, AssistantResponse>("assistantChat", req).reply

  suspend fun deleteAccount() { call<OkResponse, OkResponse>("deleteAccount", OkResponse()) }

  suspend fun exportData(): String = call<OkResponse, ExportResponse>("exportData", OkResponse()).json

  suspend fun suggestFacility(facilityJson: String) { call<FacilitySuggestionRequest, OkResponse>("suggestFacility", FacilitySuggestionRequest(facilityJson)) }

  suspend fun reportFacility(facilityId: String, facilityName: String, field: String, details: String) {
    call<FacilityReportRequest, OkResponse>("reportFacility", FacilityReportRequest(facilityId, facilityName, field, details.take(1000)))
  }

  fun observeShares(uid: String?): Flow<List<AccessShare>> {
    if (uid == null) return emptyFlow()
    return firestore().collection("users/$uid/shares").snapshots
      .map { snap ->
        snap.documents.mapNotNull { doc ->
          runCatching { doc.data<ShareDoc>(ServerTimestampBehavior.ESTIMATE) }.getOrNull()?.let { d ->
            val expires = d.expiresAt.millis()
            AccessShare(
              id = d.shareId.ifBlank { doc.id },
              userId = uid,
              childId = d.childId,
              professionalTitle = d.professionalTitle,
              allowedModules = d.modules.joinToString(","),
              durationLabel = "${d.durationHours}h",
              validUntil = expires.toString(),
              active = !d.revoked && expires > nowMillis(),
              tokenCode = d.tokenHint,
              expiresAt = expires,
              accessCount = d.accessCount,
            )
          }
        }.sortedByDescending { it.expiresAt }
      }
      .catch { AppLog.w("Cloud", "Partilhas indisponíveis", it); emit(emptyList()) }
  }

  fun observeAudit(uid: String?): Flow<List<AuditLogEntry>> {
    if (uid == null) return emptyFlow()
    return firestore().collection("users/$uid/auditLogs").orderBy("at", Direction.DESCENDING).limit(100).snapshots
      .map { snap ->
        snap.documents.mapNotNull { doc ->
          runCatching { doc.data<AuditDoc>(ServerTimestampBehavior.ESTIMATE) }.getOrNull()?.let { a ->
            AuditLogEntry(
              id = doc.id,
              actorName = a.actorName,
              actorRole = a.actorRole,
              action = a.action,
              targetChildId = a.childId,
              timestampLabel = formatMillis(a.at.millis()),
              details = a.details,
            )
          }
        }
      }
      .catch { AppLog.w("Cloud", "Auditoria indisponível", it); emit(emptyList()) }
  }

  companion object {
    /** Aceita o código com ou sem hífens/espaços e em minúsculas. */
    fun normalizeToken(raw: String): String = raw.uppercase().filter { it.isLetterOrDigit() }

    /** Formata o código para leitura: CS-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX. */
    fun formatToken(token: String): String {
      val clean = normalizeToken(token).removePrefix("CS")
      return "CS-" + clean.chunked(4).joinToString("-")
    }
  }
}
