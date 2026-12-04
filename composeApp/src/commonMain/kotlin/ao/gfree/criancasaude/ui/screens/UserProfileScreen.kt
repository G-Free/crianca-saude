package ao.gfree.criancasaude.ui.screens

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*
import ao.gfree.criancasaude.data.remote.AppUser

import ao.gfree.criancasaude.platform.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.platform.AudioChime
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.data.FirestoreSyncState
import ao.gfree.criancasaude.ui.auth.GoogleSignInButton
import ao.gfree.criancasaude.ui.components.DeleteChildDialog
import ao.gfree.criancasaude.ui.components.EditChildDialog
import ao.gfree.criancasaude.ui.components.formatChildAge
import ao.gfree.criancasaude.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserProfileScreen(
  firebaseUser: AppUser?,
  currentChild: Child,
  allChildren: List<Child>,
  profileSyncState: FirestoreSyncState,
  onBack: () -> Unit,
  onSelectChild: (String) -> Unit,
  onRegisterChildInFirestore: suspend (Child) -> Result<Child>,
  onEditChild: (Child) -> Unit,
  onDeleteChild: (String) -> Unit,
  onSignOut: () -> Unit,
  onAuthSuccess: () -> Unit,
  onOpenEmailAuth: () -> Unit,
  onResendVerification: suspend () -> Result<Unit> = { Result.success(Unit) },
  onRefreshUser: suspend () -> Unit = {},
  onExportData: suspend () -> Result<Unit> = { Result.success(Unit) },
  onDeleteAccount: suspend () -> Result<Unit> = { Result.success(Unit) },
) {
  BackHandler { onBack() }

  val context = LocalPlatform.current
  val coroutineScope = rememberCoroutineScope()
  var showSignOutDialog by remember { mutableStateOf(false) }
  var showDeleteAccountDialog by remember { mutableStateOf(false) }
  var accountBusy by remember { mutableStateOf(false) }

  // Child registration form state
  var childName by remember { mutableStateOf("") }
  var birthDate by remember { mutableStateOf("") }
  var gender by remember { mutableStateOf("M") }
  var bloodType by remember { mutableStateOf("") }
  var showOptionalFields by remember { mutableStateOf(false) }
  var allergies by remember { mutableStateOf("") }
  var healthCenter by remember { mutableStateOf("Centro de Saúde do Rangel (Luanda)") }
  var emergencyContactName by remember { mutableStateOf(firebaseUser?.displayName ?: "Encarregado de Educação") }
  var emergencyContactPhone by remember { mutableStateOf("+244 923 000 000") }

  var isSaving by remember { mutableStateOf(false) }
  var formFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // true=success, false=error
  var authError by remember { mutableStateOf<String?>(null) }

  var editingChild by remember { mutableStateOf<Child?>(null) }
  var deletingChild by remember { mutableStateOf<Child?>(null) }

  val bloodTypes = listOf("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")
  val isValidDatePreview = remember(birthDate) {
    Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(birthDate.trim())
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = "Perfil & Registo Familiar",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
              text = if (firebaseUser != null) "Conta ligada • sincronização na nuvem" else "Apenas neste dispositivo",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("user_profile_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Voltar"
            )
          }
        },
        actions = {
          val (badgeBg, badgeFg, badgeText) = when (profileSyncState) {
            is FirestoreSyncState.Synced -> Triple(SuccessGreenContainer, SuccessGreen, "Sincronizado")
            is FirestoreSyncState.Loading -> Triple(Sky100, Sky700, "A sincronizar")
            is FirestoreSyncState.Error -> Triple(EmergencyRedContainer, EmergencyRedText, "Erro Sync")
            is FirestoreSyncState.Offline -> Triple(Amber100, Amber700, "Offline")
            is FirestoreSyncState.Idle -> if (firebaseUser != null) {
              Triple(SuccessGreenContainer, SuccessGreen, "Sincronizado")
            } else {
              Triple(Amber100, Amber700, "Offline")
            }
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = badgeBg,
            modifier = Modifier.padding(end = 12.dp)
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = badgeFg),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface
        )
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp)
    ) {
      // 1. Parent Account & Cloud Status Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (firebaseUser != null) {
              val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: "Pai / Mãe / Encarregado"
              val email = firebaseUser.email?.takeIf { it.isNotBlank() } ?: "Conta autenticada"

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier.size(50.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = displayName.take(2).uppercase(),
                      style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                      )
                    )
                  }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Default.CloudDone,
                      contentDescription = null,
                      tint = SuccessGreen,
                      modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = if (firebaseUser.canSync) "Sincronização na nuvem ativa" else "E-mail por confirmar",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = SuccessGreen
                      )
                    )
                  }
                }
              }

              if (!firebaseUser.canSync) {
                Surface(shape = RoundedCornerShape(10.dp), color = Amber100, modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Confirme o seu e-mail", fontWeight = FontWeight.Bold, color = Amber700)
                    Text(
                      "Enviámos um link de confirmação. Até confirmar, os dados ficam apenas neste dispositivo.",
                      style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      TextButton(onClick = {
                        coroutineScope.launch {
                          onResendVerification().onSuccess { context.toast("E-mail reenviado.") }.onFailure { context.toast(it.message ?: "Erro") }
                        }
                      }) { Text("Reenviar") }
                      TextButton(onClick = { coroutineScope.launch { onRefreshUser() } }) { Text("Já confirmei") }
                    }
                  }
                }
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                  onClick = {
                    accountBusy = true
                    coroutineScope.launch {
                      onExportData().onFailure { context.toast(it.message ?: "Não foi possível exportar.") }
                      accountBusy = false
                    }
                  },
                  enabled = !accountBusy,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.weight(1f).testTag("export_data_button")
                ) {
                  Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Exportar dados", fontSize = 12.sp)
                }
                OutlinedButton(
                  onClick = { showDeleteAccountDialog = true },
                  enabled = !accountBusy,
                  shape = RoundedCornerShape(10.dp),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyRedText),
                  modifier = Modifier.weight(1f).testTag("delete_account_button")
                ) {
                  Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Eliminar conta", fontSize = 12.sp)
                }
              }

              OutlinedButton(
                onClick = { showSignOutDialog = true },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyRedText),
                border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.4f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("user_profile_sign_out_button")
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Terminar Sessão", fontWeight = FontWeight.SemiBold)
              }
            } else {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                  shape = CircleShape,
                  color = Amber100,
                  modifier = Modifier.size(44.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CloudOff, contentDescription = null, tint = Amber700)
                  }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Sessão Não Iniciada",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                  )
                  Text(
                    text = "Inicie sessão para guardar uma cópia segura dos registos na sua conta e usá-los noutros dispositivos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }

              if (authError != null) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = EmergencyRedContainer,
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Text(
                    text = authError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmergencyRedText,
                    modifier = Modifier.padding(10.dp)
                  )
                }
              }

              GoogleSignInButton(
                onAuthSuccess = {
                  authError = null
                  onAuthSuccess()
                },
                onAuthError = { msg -> authError = msg }
              )

              FilledTonalButton(
                onClick = onOpenEmailAuth,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("user_profile_email_auth_button")
              ) {
                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Entrar / Registar com E-mail", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      // 2. Register Child Basic Info in Firestore Form
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(38.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Default.ChildCare,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                  )
                }
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Registar Dados da Criança",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                  text = "Nome, data de nascimento e grupo sanguíneo",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            OutlinedTextField(
              value = childName,
              onValueChange = {
                childName = it
                formFeedback = null
              },
              label = { Text("Nome Completo da Criança *") },
              placeholder = { Text("Ex: Lueji Mateus Paulo") },
              leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("register_child_name_input")
            )

            OutlinedTextField(
              value = birthDate,
              onValueChange = {
                birthDate = it
                formFeedback = null
              },
              label = { Text("Data de Nascimento (AAAA-MM-DD) *") },
              placeholder = { Text("Ex: 2025-06-15") },
              leadingIcon = { Icon(Icons.Default.Cake, contentDescription = null) },
              supportingText = {
                Text(
                  text = if (isValidDatePreview) {
                    "Idade calculada: ${formatChildAge(birthDate.trim())}"
                  } else {
                    "Formato obrigatório: AAAA-MM-DD (ex: 2025-06-15)"
                  },
                  color = if (isValidDatePreview) Teal700 else EmergencyRedText
                )
              },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("register_child_birthdate_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Sexo",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
              )
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                  selected = gender == "M",
                  onClick = { gender = "M" },
                  label = { Text("Menino (M)") },
                  leadingIcon = if (gender == "M") {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                  } else null,
                  modifier = Modifier.testTag("register_gender_m_chip")
                )
                FilterChip(
                  selected = gender == "F",
                  onClick = { gender = "F" },
                  label = { Text("Menina (F)") },
                  leadingIcon = if (gender == "F") {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                  } else null,
                  modifier = Modifier.testTag("register_gender_f_chip")
                )
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Grupo Sanguíneo *",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                bloodTypes.forEach { bt ->
                  FilterChip(
                    selected = bloodType == bt,
                    onClick = { bloodType = bt },
                    label = {
                      Text(
                        text = bt,
                        fontWeight = if (bloodType == bt) FontWeight.Bold else FontWeight.Medium
                      )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                      selectedContainerColor = EmergencyRedContainer,
                      selectedLabelColor = EmergencyRedText
                    ),
                    modifier = Modifier.testTag("blood_type_chip_$bt")
                  )
                }
              }
            }

            // Optional clinical/contact details accordion
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { showOptionalFields = !showOptionalFields }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = "Detalhes Clínicos e Contactos (Opcional)",
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.primary
                )
              )
              Icon(
                imageVector = if (showOptionalFields) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (showOptionalFields) "Ocultar detalhes opcionais" else "Mostrar detalhes opcionais",
                tint = MaterialTheme.colorScheme.primary
              )
            }

            AnimatedVisibility(visible = showOptionalFields) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                  value = allergies,
                  onValueChange = { allergies = it },
                  label = { Text("Alergias Conhecidas") },
                  placeholder = { Text("Ex: Penicilina, Amendoim ou Nenhuma") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                  value = healthCenter,
                  onValueChange = { healthCenter = it },
                  label = { Text("Centro de Saúde / Unidade PAV") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                  value = emergencyContactName,
                  onValueChange = { emergencyContactName = it },
                  label = { Text("Nome do Encarregado / Tutor") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                  value = emergencyContactPhone,
                  onValueChange = { emergencyContactPhone = it },
                  label = { Text("Telefone de Emergência") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth()
                )
              }
            }

            formFeedback?.let { (isSuccess, message) ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSuccess) SuccessGreenContainer else EmergencyRedContainer,
                border = BorderStroke(
                  1.dp,
                  if (isSuccess) SuccessGreen.copy(alpha = 0.4f) else EmergencyRed.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(
                    imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = if (isSuccess) SuccessGreen else EmergencyRedText,
                    modifier = Modifier.size(18.dp)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall.copy(
                      fontWeight = FontWeight.Medium,
                      color = if (isSuccess) SuccessGreen else EmergencyRedText
                    )
                  )
                }
              }
            }

            Button(
              onClick = {
                formFeedback = null
                val cleanName = childName.trim()
                val cleanBirth = birthDate.trim()
                if (cleanName.length < 2) {
                  formFeedback = false to "Introduza o nome completo da criança (mínimo 2 letras)."
                  return@Button
                }
                if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanBirth)) {
                  formFeedback = false to "Data de nascimento inválida. Use o formato AAAA-MM-DD."
                  return@Button
                }

                isSaving = true
                val newChild = Child(
                  id = newId(),
                  fullName = cleanName,
                  birthDate = cleanBirth,
                  gender = gender,
                  bloodType = bloodType,
                  allergies = allergies.trim().ifBlank { "Nenhuma conhecida" },
                  healthCenter = healthCenter.trim().ifBlank { "Centro de Saúde do Rangel" },
                  emergencyContactName = emergencyContactName.trim().ifBlank { "Encarregado" },
                  emergencyContactPhone = emergencyContactPhone.trim()
                )

                coroutineScope.launch {
                  val result = onRegisterChildInFirestore(newChild)
                  isSaving = false
                  result.onSuccess { saved ->
                    AudioChime.playSuccess(context)
                    childName = ""
                    allergies = ""
                    formFeedback = true to "${saved.fullName} registado e ativado na caderneta!"
                  }.onFailure { err ->
                    formFeedback = false to (err.localizedMessage ?: "Não foi possível guardar.")
                  }
                }
              },
              enabled = !isSaving,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("register_child_firestore_button")
            ) {
              if (isSaving) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = Color.White,
                  strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("A guardar...", fontWeight = FontWeight.Bold)
              } else {
                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Registar criança",
                  fontWeight = FontWeight.Bold
                )
              }
            }
          }
        }
      }

      // 3. Registered Children List
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Crianças Registadas (${allChildren.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
          Text(
            text = "Toque para gerir",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      items(allChildren, key = { it.id }) { itemChild ->
        val isActive = itemChild.id == currentChild.id
        Card(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectChild(itemChild.id) }
            .testTag("registered_child_card_${itemChild.id}"),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
          ),
          border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
          )
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = CircleShape,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(44.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = itemChild.fullName.take(2).uppercase(),
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(
                    text = itemChild.fullName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  if (isActive) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = SuccessGreenContainer
                    ) {
                      Text(
                        text = "Ativa",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontSize = 10.sp,
                          fontWeight = FontWeight.Bold,
                          color = SuccessGreen
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                  }
                }
                Text(
                  text = "Nasc: ${itemChild.birthDate} • ${formatChildAge(itemChild.birthDate)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = if (itemChild.userId.isNotBlank()) "Sincronizado na conta" else "Apenas neste dispositivo",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (itemChild.userId.isNotBlank()) Teal700 else MaterialTheme.colorScheme.outline
                )
              }

              // Blood type badge
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = EmergencyRedContainer
              ) {
                Text(
                  text = itemChild.bloodType,
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = EmergencyRedText
                  ),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              if (!isActive) {
                FilledTonalButton(
                  onClick = { onSelectChild(itemChild.id) },
                  modifier = Modifier.heightIn(min = 48.dp)
                ) {
                  Icon(Icons.Default.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Selecionar", fontSize = 12.sp)
                }
              }
              OutlinedButton(
                onClick = { editingChild = itemChild },
                modifier = Modifier.heightIn(min = 48.dp)
              ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Editar", fontSize = 12.sp)
              }
              OutlinedButton(
                onClick = { deletingChild = itemChild },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyRedText),
                border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.4f)),
                modifier = Modifier.heightIn(min = 48.dp)
              ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmergencyRedText)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Eliminar", fontSize = 12.sp)
              }
            }
          }
        }
      }
    }
  }

  editingChild?.let { childToEdit ->
    EditChildDialog(
      child = childToEdit,
      onDismiss = { editingChild = null },
      onSave = { updated ->
        onEditChild(updated)
        editingChild = null
        AudioChime.playSuccess(context)
      }
    )
  }

  if (showSignOutDialog) {
    AlertDialog(
      onDismissRequest = { showSignOutDialog = false },
      title = { Text("Terminar sessão?", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "Por segurança, todos os dados guardados neste dispositivo (incluindo o PIN e anexos) serão apagados. " +
            "Os registos sincronizados ficam na sua conta e voltam a ser descarregados quando iniciar sessão. " +
            "Anexos fotográficos existem apenas neste dispositivo e serão perdidos."
        )
      },
      confirmButton = {
        TextButton(onClick = { showSignOutDialog = false; onSignOut() }) { Text("Terminar sessão", color = EmergencyRedText) }
      },
      dismissButton = { TextButton(onClick = { showSignOutDialog = false }) { Text("Cancelar") } }
    )
  }

  if (showDeleteAccountDialog) {
    var confirmText by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { if (!accountBusy) showDeleteAccountDialog = false },
      title = { Text("Eliminar conta definitivamente", fontWeight = FontWeight.Bold, color = EmergencyRedText) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Esta ação apaga a sua conta e TODOS os registos das crianças na nuvem e neste dispositivo, " +
              "revoga as partilhas ativas e não pode ser desfeita. Considere exportar os dados primeiro."
          )
          OutlinedTextField(
            value = confirmText,
            onValueChange = { confirmText = it },
            label = { Text("Escreva ELIMINAR para confirmar") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        TextButton(
          enabled = confirmText.trim() == "ELIMINAR" && !accountBusy,
          onClick = {
            accountBusy = true
            coroutineScope.launch {
              onDeleteAccount()
                .onSuccess { showDeleteAccountDialog = false }
                .onFailure { context.toast(it.message ?: "Não foi possível eliminar a conta.", long = true) }
              accountBusy = false
            }
          }
        ) { Text("Eliminar tudo", color = EmergencyRedText) }
      },
      dismissButton = { TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancelar") } }
    )
  }

  deletingChild?.let { childToDelete ->
    DeleteChildDialog(
      child = childToDelete,
      allChildrenCount = allChildren.size,
      onDismiss = { deletingChild = null },
      onConfirmDelete = {
        onDeleteChild(childToDelete.id)
        deletingChild = null
        AudioChime.playNotification(context)
      }
    )
  }
}
