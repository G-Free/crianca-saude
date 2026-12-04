package ao.gfree.criancasaude.data.remote

import ao.gfree.criancasaude.core.formatMillis
import ao.gfree.criancasaude.core.nowMillis
import ao.gfree.criancasaude.data.local.StoreJson
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.platform.AppLog
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.time.Instant

@Serializable data class CreateShareResponse(val shareId: String, val token: String, val expiresAt: Long)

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

@Serializable data class ChatTurn(val role: String, val text: String)
@Serializable data class AssistantRequest(val message: String, val context: String, val language: String, val history: List<ChatTurn>)
@Serializable data class AssistantResponse(val reply: String = "", val error: String? = null)

@Serializable
data class ShareRow(
  @SerialName("share_id") val shareId: String,
  @SerialName("child_id") val childId: String,
  val modules: List<String> = emptyList(),
  @SerialName("professional_title") val professionalTitle: String = "",
  @SerialName("duration_hours") val durationHours: Int = 0,
  @SerialName("expires_at") val expiresAt: String,
  val revoked: Boolean = false,
  @SerialName("access_count") val accessCount: Int = 0,
  @SerialName("token_hint") val tokenHint: String = "",
)

@Serializable
data class AuditRow(
  val id: Long,
  val action: String,
  @SerialName("actor_role") val actorRole: String,
  @SerialName("actor_name") val actorName: String,
  @SerialName("child_id") val childId: String = "",
  val details: String = "",
  val at: String,
)

@Serializable
data class FacilityReportRow(
  @SerialName("facility_id") val facilityId: String,
  @SerialName("facility_name") val facilityName: String,
  val field: String,
  val details: String,
)

@Serializable data class FacilitySuggestionRow(val payload: JsonObject)

class CloudException(message: String) : Exception(message)

private fun isoToMillis(iso: String): Long = runCatching { Instant.parse(iso).toEpochMilliseconds() }.getOrDefault(0L)

/** Operações no servidor: funções Postgres (RPC) protegidas e Edge Functions. */
class CloudApi(private val client: SupabaseClient) {

  private inline fun <T> call(name: String, block: () -> T): T = try {
    block()
  } catch (e: CloudException) {
    throw e
  } catch (e: Exception) {
    AppLog.w("Cloud", "Chamada $name falhou", e)
    throw CloudException(friendly(e))
  }

  /** As funções do servidor devolvem mensagens já em português; aproveita-as quando existem. */
  private fun friendly(e: Exception): String {
    val m = e.message.orEmpty()
    // Edge Functions: corpo {"error": "..."}
    Regex("\"error\"\\s*:\\s*\"([^\"]{3,200})\"").find(m)?.let { return it.groupValues[1] }
    val known = listOf(
      "Ative o consentimento", "Sincronize a criança", "Escolha pelo menos", "Indique o profissional",
      "Código inválido", "Disponível apenas para profissionais", "Módulo não autorizado", "O seu perfil não pode",
      "Vacina não encontrada", "Demasiados pedidos", "Partilha não encontrada", "Sessão necessária",
      "Registo inválido", "Criança não encontrada",
    )
    known.firstOrNull { it in m }?.let { k -> return m.substring(m.indexOf(k)).substringBefore("\n").substringBefore("\"").trim() }
    val lower = m.lowercase()
    return when {
      "jwt" in lower || "401" in lower || "unauthorized" in lower -> "A sessão expirou. Inicie sessão novamente."
      "timeout" in lower || "unable to resolve" in lower || "network" in lower || "connect" in lower ->
        "Sem ligação ao servidor. Verifique a internet."
      else -> "Ocorreu um erro no servidor. Tente novamente."
    }
  }

  suspend fun createShare(childId: String, professionalTitle: String, modules: List<String>, durationHours: Int): CreateShareResponse = call("create_share") {
    val raw = client.postgrest.rpc("create_share", buildJsonObject {
      put("p_child_id", childId)
      put("p_professional_title", professionalTitle.trim().take(120))
      putJsonArray("p_modules") { modules.forEach { add(it) } }
      put("p_duration_hours", durationHours)
    }).data
    StoreJson.decodeFromString(CreateShareResponse.serializer(), raw)
  }

  suspend fun revokeShare(shareId: String) = call("revoke_share") {
    client.postgrest.rpc("revoke_share", buildJsonObject { put("p_share_id", shareId) })
    Unit
  }

  suspend fun redeemShare(token: String): SharedChildSnapshot = call("redeem_share") {
    val raw = client.postgrest.rpc("redeem_share", buildJsonObject { put("p_token", token) }).data
    StoreJson.decodeFromString(SharedChildSnapshot.serializer(), raw)
  }

  suspend fun professionalWrite(token: String, kind: String, recordJson: String): String = call("professional_write") {
    val record = StoreJson.parseToJsonElement(recordJson).jsonObject
    val raw = client.postgrest.rpc("professional_write", buildJsonObject {
      put("p_token", token)
      put("p_kind", kind)
      put("p_record", record)
    }).data
    StoreJson.parseToJsonElement(raw).jsonPrimitive.contentOrNull.orEmpty()
  }

  suspend fun assistantChat(req: AssistantRequest): String = call("assistant-chat") {
    val response = client.functions.invoke("assistant-chat") {
      contentType(ContentType.Application.Json)
      setBody(StoreJson.encodeToString(AssistantRequest.serializer(), req))
    }
    val parsed = StoreJson.decodeFromString(AssistantResponse.serializer(), response.bodyAsText())
    parsed.error?.let { throw CloudException(it) }
    parsed.reply
  }

  /** Apaga a conta e, em cascata, todos os dados no servidor. */
  suspend fun deleteAccount() = call("delete_my_account") {
    client.postgrest.rpc("delete_my_account")
    Unit
  }

  suspend fun suggestFacility(facilityJson: String) = call("facility_suggestions") {
    val payload = StoreJson.parseToJsonElement(facilityJson).jsonObject
    client.from("facility_suggestions").insert(FacilitySuggestionRow(payload))
    Unit
  }

  suspend fun reportFacility(facilityId: String, facilityName: String, field: String, details: String) = call("facility_reports") {
    client.from("facility_reports").insert(
      FacilityReportRow(facilityId.take(128), facilityName.take(150), field.take(60), details.take(1000)),
    )
    Unit
  }

  suspend fun listShares(uid: String): List<AccessShare> = call("my_shares") {
    client.from("my_shares").select {
      order("created_at", Order.DESCENDING)
      limit(100)
    }.decodeList<ShareRow>().map { r ->
      val expires = isoToMillis(r.expiresAt)
      AccessShare(
        id = r.shareId,
        userId = uid,
        childId = r.childId,
        professionalTitle = r.professionalTitle,
        allowedModules = r.modules.joinToString(","),
        durationLabel = "${r.durationHours}h",
        validUntil = formatMillis(expires),
        active = !r.revoked && expires > nowMillis(),
        tokenCode = r.tokenHint,
        expiresAt = expires,
        accessCount = r.accessCount,
      )
    }
  }

  suspend fun listAudit(): List<AuditLogEntry> = call("audit_logs") {
    client.from("audit_logs").select {
      order("at", Order.DESCENDING)
      limit(100)
    }.decodeList<AuditRow>().map { a ->
      AuditLogEntry(
        id = a.id.toString(),
        actorName = a.actorName,
        actorRole = a.actorRole,
        action = a.action,
        targetChildId = a.childId,
        timestampLabel = formatMillis(isoToMillis(a.at)),
        details = a.details,
      )
    }
  }

  companion object {
    /** Aceita o código com ou sem hífens/espaços e em minúsculas. */
    fun normalizeToken(raw: String): String = raw.uppercase().filter { it.isLetterOrDigit() }

    /** Formata o código para leitura: CS-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX. */
    fun formatToken(token: String): String {
      val n = normalizeToken(token)
      // O prefixo "CS" só é removido quando vem do código formatado (24 caracteres + "CS").
      val clean = if (n.length == 26 && n.startsWith("CS")) n.substring(2) else n
      return "CS-" + clean.chunked(4).joinToString("-")
    }
  }
}
