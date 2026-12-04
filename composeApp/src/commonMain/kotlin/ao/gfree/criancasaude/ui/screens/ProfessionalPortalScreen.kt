package ao.gfree.criancasaude.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ao.gfree.criancasaude.core.DateUtils
import ao.gfree.criancasaude.core.formatMillis
import ao.gfree.criancasaude.data.remote.SharedChildSnapshot
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.platform.BackHandler
import ao.gfree.criancasaude.platform.LocalPlatform
import ao.gfree.criancasaude.ui.theme.EmergencyRedText
import kotlinx.coroutines.launch

/** Operações do portal profissional (executadas no servidor, com validação do código e do papel). */
interface ProfessionalActions {
  suspend fun redeem(token: String): Result<SharedChildSnapshot>
  suspend fun write(token: String, kind: String, record: Any): Result<Unit>
}

/**
 * Portal para pediatras/enfermeiros verificados: o profissional introduz o código temporário
 * gerado pelos pais e vê apenas os módulos autorizados. Os registos que cria são gravados pelo
 * servidor na caderneta da criança e ficam na auditoria.
 */
@Composable
fun ProfessionalPortalScreen(
  role: UserRole,
  actions: ProfessionalActions,
  onExit: () -> Unit,
) {
  val context = LocalPlatform.current
  val scope = rememberCoroutineScope()
  var token by remember { mutableStateOf("") }
  var snapshot by remember { mutableStateOf<SharedChildSnapshot?>(null) }
  var loading by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }

  fun reload() {
    scope.launch {
      loading = true
      actions.redeem(token).onSuccess { snapshot = it; error = null }.onFailure { error = it.message; snapshot = null }
      loading = false
    }
  }

  fun write(kind: String, record: Any) {
    scope.launch {
      actions.write(token, kind, record)
        .onSuccess { context.toast("Registo enviado para a caderneta da criança."); reload() }
        .onFailure { context.toast(it.message ?: "Não foi possível gravar.", long = true) }
    }
  }

  val snap = snapshot
  if (snap == null) {
    BackHandler { onExit() }
    Surface(Modifier.fillMaxSize()) {
      Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onExit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
          Text("Portal profissional", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        }
        Card(shape = RoundedCornerShape(16.dp)) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Spacer(Modifier.width(8.dp))
              Text("Perfil verificado: ${role.titlePt}", fontWeight = FontWeight.Bold)
            }
            Text(
              "Introduza o código temporário fornecido pelos pais. O acesso é limitado aos módulos autorizados, " +
                "expira automaticamente e cada consulta fica registada na auditoria da família.",
              style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
              value = token,
              onValueChange = { token = it.take(60) },
              label = { Text("Código de partilha (CS-…)") },
              singleLine = true,
              textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
              modifier = Modifier.fillMaxWidth().testTag("professional_token_input"),
            )
            error?.let { Text(it, color = EmergencyRedText, style = MaterialTheme.typography.bodySmall) }
            Button(
              onClick = { reload() },
              enabled = !loading && token.length >= 10,
              modifier = Modifier.fillMaxWidth(),
            ) { Text(if (loading) "A validar…" else "Abrir registo autorizado") }
          }
        }
      }
    }
    return
  }

  val modules = snap.modules.toSet()
  val canWrite = { module: String -> module in modules }
  DoctorModeScreen(
    child = snap.child,
    allChildren = listOf(snap.child),
    consultations = snap.consultations,
    vaccines = snap.vaccines,
    diaryEntries = snap.diary,
    growthRecords = snap.growth,
    exams = snap.exams,
    medications = snap.medications,
    onSelectChild = {},
    onAddConsultation = { if (canWrite("consultas")) write("consultation", it) else context.toast("Módulo não autorizado.") },
    onAddGrowthRecord = { w, h, head, notes ->
      if (canWrite("crescimento")) write("growth", GrowthRecord(childId = snap.childId, date = DateUtils.todayIso(), ageMonths = DateUtils.ageInMonths(snap.child.birthDate), weightKg = w, heightCm = h, headCircumferenceCm = head, notes = notes))
      else context.toast("Módulo não autorizado.")
    },
    onAddMedication = { if (canWrite("medicacao")) write("medication", it) else context.toast("Módulo não autorizado.") },
    onAddExam = { if (canWrite("exames")) write("exam", it) else context.toast("Módulo não autorizado.") },
    onUpdateVaccine = { vacId, status, lot, post, vaccinator, date ->
      val v = snap.vaccines.firstOrNull { it.id == vacId }
      if (v != null && canWrite("vacinas")) {
        write("vaccine", v.copy(status = status, batchNumber = lot, healthPost = post, vaccinatorName = vaccinator, administeredDate = date))
      } else context.toast("Módulo não autorizado.")
    },
    onExitDoctorMode = { snapshot = null; token = ""; onExit() },
    activeRole = role,
    accessInfo = "Partilhado por: ${snap.professionalTitle.ifBlank { "família" }} • módulos: ${snap.modules.joinToString(", ")} • expira ${formatMillis(snap.expiresAt)}",
    allowPdfExport = false,
  )
}
