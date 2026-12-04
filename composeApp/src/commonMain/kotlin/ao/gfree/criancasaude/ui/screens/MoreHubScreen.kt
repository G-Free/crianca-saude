package ao.gfree.criancasaude.ui.screens

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*
import criancasaude.composeapp.generated.resources.Res
import criancasaude.composeapp.generated.resources.img_bebes_banner
import criancasaude.composeapp.generated.resources.img_bebes_logo
import org.jetbrains.compose.resources.painterResource

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.platform.BackHandler
import ao.gfree.criancasaude.platform.AudioChime
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.ui.components.EditChildDialog
import ao.gfree.criancasaude.ui.components.DeleteChildDialog
import ao.gfree.criancasaude.ui.i18n.AppLanguage
import ao.gfree.criancasaude.ui.i18n.LocalAppStrings
import ao.gfree.criancasaude.ui.theme.*
import kotlinx.coroutines.launch

fun sendSmsMessage(context: PlatformActions, phoneNumber: String, @Suppress("UNUSED_PARAMETER") body: String = "") {
  if (phoneNumber.isNotBlank()) context.sendSms(cleanPhone(phoneNumber))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoreHubScreen(
  child: Child,
  allChildren: List<Child>,
  healthGoal: HealthGoal,
  doctors: List<DoctorContact>,
  shares: List<AccessShare>,
  biometricAvailable: Boolean = false,
  biometricEnabled: Boolean = false,
  onToggleBiometric: (Boolean) -> Unit = {},
  autoLockMinutes: Int = 1,
  onChangeAutoLock: (Int) -> Unit = {},
  isHighContrast: Boolean,
  onToggleHighContrast: (Boolean) -> Unit,
  isWhiteLayout: Boolean = true,
  onToggleWhiteLayout: (Boolean) -> Unit = {},
  onChangePin: (current: String, new: String) -> Result<Unit>,
  onAddWater: (Int) -> Unit,
  onAddPlayMinutes: (Int) -> Unit,
  onCreateShare: suspend (doctorTitle: String, modules: String, duration: String) -> Result<String>,
  onRevokeShare: suspend (String) -> Result<Unit>,
  onAddDoctor: (DoctorContact) -> Unit,
  onExportData: suspend () -> Result<Unit> = { Result.success(Unit) },
  onOpenDoctorMode: () -> Unit = {},
  onEditChild: (Child) -> Unit = {},
  onDeleteChild: (String) -> Unit = {},
  onOpenUserProfile: () -> Unit = {},
  activeRole: UserRole = UserRole.PARENT,
  consents: List<ConsentSetting> = emptyList(),
  onToggleConsent: (String, Boolean) -> Unit = { _, _ -> },
  auditLogs: List<AuditLogEntry> = emptyList(),
  pendingOfflineOpsCount: Int = 0,
  isSignedIn: Boolean = false,
  onSyncOfflineNow: suspend () -> Result<Int> = { Result.success(0) },
  selectedLanguage: AppLanguage = AppLanguage.PT,
  onChangeLanguage: (AppLanguage) -> Unit = {},
  onReplayOnboarding: () -> Unit = {},
  directoryFacilities: List<HealthDirectoryFacility> = ReferenceData.HEALTH_DIRECTORY_ANGOLA,
  onAddFacility: (HealthDirectoryFacility) -> Unit = {},
  activePlanTier: String = "FAMILIA",
  onSelectPlanTier: (String) -> Unit = {},
  onOpenAssistant: () -> Unit = {},
  onOpenUnidadesTab: () -> Unit = {},
  initialSection: Int = 0
) {
  val context = LocalPlatform.current
  val strings = LocalAppStrings.current
  val coroutineScope = rememberCoroutineScope()
  var activeSection by remember(initialSection) { mutableStateOf(initialSection.coerceIn(0, 7)) }
  // 0: Menu, 1: Perfil/Tutores, 2: Partilha & QR, 3: Directório Angola & Médicos, 4: Metas Saúde, 5: Definições, 6: Consentimentos & Auditoria, 7: Planos

  var lastCreatedToken by remember { mutableStateOf<String?>(null) }
  var shareBusy by remember { mutableStateOf(false) }
  var showNewShareDialog by remember { mutableStateOf(false) }
  var showNewDoctorDialog by remember { mutableStateOf(false) }
  var showNewFacilityDialog by remember { mutableStateOf(false) }
  var selectedDirectoryCategory by remember { mutableStateOf("ALL") }
  var showPinDialog by remember { mutableStateOf(false) }
  var exportNotice by remember { mutableStateOf<String?>(null) }
  var syncNotice by remember { mutableStateOf<String?>(null) }
  var isSyncingNow by remember { mutableStateOf(false) }
  var showEditChildModal by remember { mutableStateOf(false) }
  var showDeleteChildModal by remember { mutableStateOf(false) }

  BackHandler(enabled = activeSection != 0) {
    activeSection = 0
  }

  Scaffold { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
    ) {
      if (activeSection != 0) {
        // Back Navigation Row
        Surface(
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(onClick = { activeSection = 0 }) {
              Icon(Icons.Default.ArrowBack, contentDescription = "Voltar ao Menu")
            }
            Text(
              text = when (activeSection) {
                1 -> "Perfil da Criança & Tutores"
                2 -> "Partilha Médica & Código QR"
                3 -> strings.directoryTitle
                4 -> "Metas de Saúde & Lembretes"
                5 -> "Definições, Segurança & Idioma"
                6 -> "${strings.consentsTitle} & Auditoria"
                7 -> strings.plansTitle
                else -> "Mais Opções"
              },
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
          }
        }
      }

      when (activeSection) {
        0 -> {
          // Main Menu Hub
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Column {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(110.dp)
                  ) {
                    Image(
                      painter = painterResource(Res.drawable.img_bebes_banner),
                      contentDescription = "CriançaSaúde Katondo",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize()
                    )
                  }
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Image(
                      painter = painterResource(Res.drawable.img_bebes_logo),
                      contentDescription = "Emblema Katondo",
                      modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                      Text(
                        text = "${strings.brandTitle} • CriançaSaúde",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                      )
                      Text(
                        text = strings.slogan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                      )
                    }
                  }
                }
              }
            }

            item {
              Text(
                text = "Central de Gestão Parental",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "Controlo absoluto, privacidade restrita e personalização familiar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            // User Profile & Firestore Child Registration Card
            item {
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onOpenUserProfile() }
                  .testTag("more_user_profile_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                  ) {
                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(42.dp)
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Default.PersonAdd,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(22.dp)
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                      Text(
                        text = "Perfil dos pais & conta",
                        style = MaterialTheme.typography.titleMedium.copy(
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                      )
                      Text(
                        text = "Registar criança (nome, nascimento, grupo sanguíneo) e gerir conta",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                      )
                    }
                  }
                  Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                  )
                }
              }
            }

            // Portal do Médico Pediatra Feature Card
            item {
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onOpenDoctorMode() }
                  .testTag("more_doctor_mode_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Teal700),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                  ) {
                    Surface(
                      shape = CircleShape,
                      color = Color.White.copy(alpha = 0.2f),
                      modifier = Modifier.size(42.dp)
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Default.MedicalServices,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(24.dp)
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                      Text(
                        text = "Portal do Médico Pediatra",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = Color.White)
                      )
                      Text(
                        text = "Acesso de profissionais verificados a dados partilhados pelos pais",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f))
                      )
                    }
                  }
                  Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Color.White
                  )
                }
              }
            }

            // Crescer+ Assistente (IA) Card
            item {
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onOpenAssistant() }
                  .testTag("more_assistant_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Emerald700),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                  ) {
                    Surface(
                      shape = CircleShape,
                      color = Color.White.copy(alpha = 0.2f),
                      modifier = Modifier.size(42.dp)
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Default.AutoAwesome,
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(22.dp)
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                      Text(
                        text = strings.assistantTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = Color.White)
                      )
                      Text(
                        text = "Perguntas educativas, resumo clínico e preparação para consulta",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = Color.White.copy(alpha = 0.9f))
                      )
                    }
                  }
                  Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Color.White
                  )
                }
              }
            }

            val menuItems = listOf(
              Triple(1, "Perfil da Criança & Responsáveis", "Identificação civil, tutores, custódia e regra dos 18 anos"),
              Triple(2, "Partilha & QR Code Médico", "Acessos temporários por especialidade e simulador 'Ver como Médico'"),
              Triple(3, strings.directoryTitle, "Clínicas, hospitais, pediatras, laboratórios, farmácias e agenda privada"),
              Triple(4, "Metas de Saúde Infantil", "Hidratação com aviso sonoro, 60m brincadeira ativa e streak OMS"),
              Triple(7, strings.plansTitle, "Planos Crescer+ Família, Premium e Profissional (Angola)"),
              Triple(6, "${strings.consentsTitle} & Auditoria", "Permissões por perfil, consentimentos LGPD/privacidade e registo clínico"),
              Triple(5, "Definições, Idioma & Sincronização", "PT/EN/FR, PIN, alto contraste, sincronização offline e onboarding")
            )

            items(menuItems) { (idx, title, subtitle) ->
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { activeSection = idx }
                  .testTag("menu_item_$idx"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = title,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                      text = subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                  )
                }
              }
            }
          }
        }

        1 -> {
          // Perfil da Criança & Tutores
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(text = "Dados Civis da Criança", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      FilledTonalButton(
                        onClick = { showEditChildModal = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                      ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Editar", fontSize = 11.sp)
                      }
                      OutlinedButton(
                        onClick = { showDeleteChildModal = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyRedText),
                        border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.4f))
                      ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = EmergencyRedText)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Eliminar", fontSize = 11.sp)
                      }
                    }
                  }
                  Text("Nome Completo: ${child.fullName}")
                  Text("Data de Nascimento: ${child.birthDate}")
                  Text("Grupo Sanguíneo: ${child.bloodType}")
                  Text("Centro de Saúde de Referência: ${child.healthCenter}")
                  Text("Alergias: ${child.allergies}")
                  Text("Filiação / Tutor: ${child.emergencyContactName} (${child.emergencyContactPhone})")
                }
              }
            }

            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(text = "Tutores & Níveis de Permissão", fontWeight = FontWeight.Bold)
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text("1. Teresa Paulo (Mãe - Titular)")
                    Text("Pode Editar", color = SuccessGreen, fontWeight = FontWeight.Bold)
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text("2. Mateus Paulo (Pai)")
                    Text("Pode Editar", color = SuccessGreen, fontWeight = FontWeight.Bold)
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text("3. Avó Rosa (Familiar Cuidador)")
                    Text("Só Consultar", color = Sky700, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }

            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Amber100)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("Regra de Maioridade aos 18 Anos", fontWeight = FontWeight.Bold, color = Amber700)
                  Text(
                    text = "Aos 18 anos, a custódia do registo clínico passa automaticamente para o próprio jovem, resguardando o histórico integral de saúde da infância.",
                    style = MaterialTheme.typography.bodySmall
                  )
                }
              }
            }
          }
        }

        2 -> {
          // Partilha & QR Code Médico
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Column(
                  modifier = Modifier.padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Text(
                    text = "Partilha Temporária para Consulta",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                  )
                  Text(
                    text = "Gere um código temporário para um pediatra ou enfermeiro verificado. O acesso limita-se aos módulos escolhidos e expira automaticamente; cada consulta fica registada na auditoria.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                  )

                  val token = lastCreatedToken
                  if (token != null) {
                    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                    Surface(shape = RoundedCornerShape(12.dp), color = Slate900, modifier = Modifier.fillMaxWidth()) {
                      Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Código de acesso (mostrado só agora)", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        Text(
                          text = token,
                          style = MaterialTheme.typography.titleSmall.copy(color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
                          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                          modifier = Modifier.testTag("share_token_text")
                        )
                        TextButton(onClick = {
                          clipboard.setText(androidx.compose.ui.text.AnnotatedString(token))
                          context.toast("Código copiado. Entregue-o apenas ao profissional.")
                        }) { Text("Copiar código", color = Color.White) }
                      }
                    }
                    Text(
                      "Por segurança o código completo não fica guardado. Se o perder, revogue esta partilha e gere outra.",
                      style = MaterialTheme.typography.bodySmall,
                      color = Slate500,
                      textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                  } else if (!isSignedIn) {
                    Text(
                      "Inicie sessão e ative o consentimento de partilha para gerar códigos.",
                      style = MaterialTheme.typography.bodySmall,
                      color = Amber700,
                      textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                  }

                  Button(
                    onClick = { showNewShareDialog = true },
                    enabled = isSignedIn && !shareBusy,
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Criar Nova Partilha com Permissões")
                  }
                }
              }
            }

            // Active Shares List
            item {
              Text(
                text = "Partilhas Concedidas & Revogação Imediata",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
              )
            }

            items(shares) { share ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(share.professionalTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Módulos: ${share.allowedModules}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    Text("Expira: ${formatMillis(share.expiresAt)} • Acessos: ${share.accessCount}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (share.tokenCode.isNotBlank()) Text("Código: ${share.tokenCode}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Slate500)
                  }

                  if (share.active) {
                    Button(
                      onClick = {
                        coroutineScope.launch {
                          onRevokeShare(share.id).onSuccess { context.toast("Partilha revogada.") }.onFailure { context.toast(it.message ?: "Erro ao revogar.") }
                        }
                      },
                      colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                      shape = RoundedCornerShape(8.dp),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                      Text("Revogar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                  } else {
                    Text("Inativa", fontSize = 12.sp, color = Slate400, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }

        3 -> {
          // Directório de Saúde Angola & Agenda Privada de Médicos
          val filteredFacilities = if (selectedDirectoryCategory == "ALL") {
            directoryFacilities
          } else {
            directoryFacilities.filter { it.category == selectedDirectoryCategory }
          }

          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Sky100.copy(alpha = 0.65f)),
                border = BorderStroke(1.dp, Sky600.copy(alpha = 0.3f))
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = strings.directoryTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Slate900
                      )
                      Text(
                        text = "${filteredFacilities.size} unidade(s) verificada(s) em Angola",
                        style = MaterialTheme.typography.bodySmall,
                        color = Sky700
                      )
                    }
                    FilledTonalButton(
                      onClick = { showNewFacilityDialog = true },
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      modifier = Modifier.testTag("add_facility_button")
                    ) {
                      Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Unidade", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                  }

                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    listOf(
                      "ALL" to "Todos",
                      "HOSPITAL" to "Hospitais",
                      "CLINIC" to "Clínicas",
                      "PEDIATRICIAN" to "Pediatras",
                      "LAB" to "Laboratórios",
                      "PHARMACY" to "Farmácias"
                    ).forEach { (catKey, label) ->
                      FilterChip(
                        selected = selectedDirectoryCategory == catKey,
                        onClick = { selectedDirectoryCategory = catKey },
                        label = { Text(label, fontSize = 11.sp) },
                        modifier = Modifier.testTag("dir_filter_$catKey")
                      )
                    }
                  }

                  Button(
                    onClick = onOpenUnidadesTab,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                  ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir Mapa, Sessões de Vacinação e Filtros Completos", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }

            items(filteredFacilities, key = { it.id }) { fac ->
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("directory_facility_${fac.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(fac.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                      Text("${fac.provinceCity} • ${fac.hours}", style = MaterialTheme.typography.labelSmall, color = Sky700)
                    }
                    if (fac.verified) {
                      Surface(shape = RoundedCornerShape(6.dp), color = Emerald100) {
                        Row(
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          Icon(Icons.Default.Verified, contentDescription = null, tint = Emerald800, modifier = Modifier.size(12.dp))
                          Spacer(modifier = Modifier.width(3.dp))
                          Text("Verificado", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Emerald800)
                        }
                      }
                    }
                  }
                  if (fac.address.isNotBlank()) {
                    Text(fac.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = if (fac.acceptsInsurance) Blue50 else Slate100
                    ) {
                      Text(
                        text = if (fac.acceptsInsurance) "Aceita Seguros" else "Serviço Público / Directo",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (fac.acceptsInsurance) Blue700 else Slate700,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                      )
                    }
                    Button(
                      onClick = { dialPhoneNumber(context, fac.phone) },
                      shape = RoundedCornerShape(8.dp),
                      colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                      Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Ligar", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }

            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("Agenda Confidencial dos Pais", fontWeight = FontWeight.Bold)
                  Text(
                    text = "Estes contactos são estritamente privados para a família. Nenhum médico externo pode visualizar os contactos de outro profissional.",
                    style = MaterialTheme.typography.bodySmall
                  )
                  Button(
                    onClick = { showNewDoctorDialog = true },
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Adicionar Médico à Agenda")
                  }
                }
              }
            }

            items(doctors) { doc ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(doc.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                  Text("${doc.specialty} • ${doc.facility}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                  Text("Notas: ${doc.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Button(
                      onClick = { dialPhoneNumber(context, doc.phoneNumber) },
                      modifier = Modifier.weight(1f),
                      shape = RoundedCornerShape(10.dp),
                      colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                      Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Ligar")
                    }

                    OutlinedButton(
                      onClick = { sendSmsMessage(context, doc.phoneNumber, "Olá ${doc.name}, sobre a consulta...") },
                      modifier = Modifier.weight(1f),
                      shape = RoundedCornerShape(10.dp)
                    ) {
                      Icon(Icons.Default.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("SMS")
                    }
                  }
                }
              }
            }
          }
        }

        4 -> {
          // Metas de Saúde Infantil (HealthGoalsManager)
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
          ) {
            // Streak Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column {
                    Text(
                      text = "${healthGoal.streakDays} Dias Consecutivos",
                      style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    )
                    Text(
                      text = "Sequência de metas de hidratação e brincadeira cumpridas!",
                      style = MaterialTheme.typography.bodySmall
                    )
                  }
                  Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = Amber600,
                    modifier = Modifier.size(44.dp)
                  )
                }
              }
            }

            // Hydration Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Default.WaterDrop, contentDescription = null, tint = Sky600)
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Meta de Hidratação Diária", fontWeight = FontWeight.Bold)
                    }
                    Text(
                      "${healthGoal.hydrationCurrentMl} / ${healthGoal.hydrationTargetMl} ml",
                      fontWeight = FontWeight.Bold,
                      color = Sky600
                    )
                  }

                  LinearProgressIndicator(
                    progress = { (healthGoal.hydrationCurrentMl.toFloat() / healthGoal.hydrationTargetMl).coerceIn(0f, 1f) },
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(10.dp)
                      .clip(RoundedCornerShape(5.dp)),
                    color = Sky600,
                    trackColor = Slate100
                  )

                  Text(
                    text = "Registo Rápido de Água (com som de confirmação):",
                    style = MaterialTheme.typography.labelSmall
                  )

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    listOf(200, 250, 500).forEach { ml ->
                      Button(
                        onClick = {
                          AudioChime.playPleasantChime()
                          onAddWater(ml)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Sky600)
                      ) {
                        Text("+$ml ml", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                }
              }
            }

            // Play & Activity Card (OMS 60 min)
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Default.DirectionsRun, contentDescription = null, tint = Teal700)
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Brincadeira Ativa (OMS 60 min)", fontWeight = FontWeight.Bold)
                    }
                    Text(
                      "${healthGoal.activityCurrentMinutes} / ${healthGoal.activityTargetMinutes} min",
                      fontWeight = FontWeight.Bold,
                      color = Teal700
                    )
                  }

                  LinearProgressIndicator(
                    progress = { (healthGoal.activityCurrentMinutes.toFloat() / healthGoal.activityTargetMinutes).coerceIn(0f, 1f) },
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(10.dp)
                      .clip(RoundedCornerShape(5.dp)),
                    color = Teal700,
                    trackColor = Slate100
                  )

                  Text(
                    text = "Adicionar Tempo de Atividade:",
                    style = MaterialTheme.typography.labelSmall
                  )

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    listOf(15, 30, 45).forEach { min ->
                      Button(
                        onClick = {
                          AudioChime.playPleasantChime()
                          onAddPlayMinutes(min)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                      ) {
                        Text("+$min min", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                }
              }
            }

            // Angola context health tip
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Teal50)
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("Dica de Saúde Infantil (Angola)", fontWeight = FontWeight.Bold, color = Teal900)
                  Text(
                    "Em dias de calor intenso em Luanda ou províncias, ofereça água tratada ou água de coco frequentemente à criança para prevenir a desidratação infantil.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Teal800
                  )
                }
              }
            }
          }
        }

        5 -> {
          // Definições, PIN & Backup
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Text("Segurança & Bloqueio", fontWeight = FontWeight.Bold)
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column {
                      Text("PIN de Acesso dos Pais", fontWeight = FontWeight.Medium)
                      Text("6 dígitos • guardado apenas como hash cifrado", style = MaterialTheme.typography.bodySmall, color = Slate500)
                    }
                    Button(onClick = { showPinDialog = true }) {
                      Text("Alterar PIN")
                    }
                  }

                  HorizontalDivider()

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("Desbloqueio biométrico", fontWeight = FontWeight.Medium)
                      Text(
                        if (biometricAvailable) "Impressão digital / rosto verificados pelo sistema" else "Sem biometria configurada neste dispositivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                      )
                    }
                    Switch(checked = biometricEnabled && biometricAvailable, enabled = biometricAvailable, onCheckedChange = onToggleBiometric)
                  }

                  HorizontalDivider()

                  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Bloqueio automático", fontWeight = FontWeight.Medium)
                    Text("Pedir o PIN quando a app volta do segundo plano após:", style = MaterialTheme.typography.bodySmall, color = Slate500)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      listOf(0 to "Imediato", 1 to "1 min", 5 to "5 min", 15 to "15 min").forEach { (m, label) ->
                        FilterChip(selected = autoLockMinutes == m, onClick = { onChangeAutoLock(m) }, label = { Text(label, fontSize = 11.sp) })
                      }
                    }
                  }

                  HorizontalDivider()

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("Modo Alto Contraste", fontWeight = FontWeight.Medium)
                      Text("Letras e contornos nítidos para melhor leitura", style = MaterialTheme.typography.bodySmall, color = Slate500)
                    }
                    Switch(
                      checked = isHighContrast,
                      onCheckedChange = onToggleHighContrast
                    )
                  }

                  Divider()

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("Layout Branco Puro", fontWeight = FontWeight.Medium)
                      Text("Fundo branco hospitalar limpo com máxima claridade", style = MaterialTheme.typography.bodySmall, color = Slate500)
                    }
                    Switch(
                      checked = isWhiteLayout,
                      onCheckedChange = onToggleWhiteLayout
                    )
                  }

                  Divider()

                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Teal50,
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Row(
                      modifier = Modifier.padding(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      Icon(Icons.Default.Storage, contentDescription = null, tint = Teal700, modifier = Modifier.size(18.dp))
                      Text(
                        text = "Dados guardados neste dispositivo com cifra AES-256 (chave protegida pelo sistema operativo).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Teal900
                      )
                    }
                  }
                }
              }
            }

            // Language Switcher (Real reactive PT / EN / FR)
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text("Língua / Idioma da Interface", fontWeight = FontWeight.Bold)
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    AppLanguage.entries.forEach { lang ->
                      FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { onChangeLanguage(lang) },
                        label = { Text(lang.displayName, fontSize = 11.sp) },
                        modifier = Modifier.testTag("settings_lang_chip_${lang.code}")
                      )
                    }
                  }
                }
              }
            }

            // Offline Sync Control & Onboarding Replay
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(strings.offlineSyncTitle, fontWeight = FontWeight.Bold)
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = if (pendingOfflineOpsCount > 0) Amber100 else Emerald100
                    ) {
                      Text(
                        text = if (pendingOfflineOpsCount > 0) "$pendingOfflineOpsCount pendente(s)" else "Em dia",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.Bold,
                          color = if (pendingOfflineOpsCount > 0) Amber700 else Emerald800
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                      )
                    }
                  }
                  Text(
                    text = if (isSignedIn) "Conta autenticada. As alterações são enviadas automaticamente; pode forçar a sincronização aqui."
                    else "A usar a app só neste dispositivo. Inicie sessão no Perfil para guardar uma cópia na sua conta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Button(
                      onClick = {
                        isSyncingNow = true
                        coroutineScope.launch {
                          val res = onSyncOfflineNow()
                          isSyncingNow = false
                          syncNotice = res.fold(
                            onSuccess = { count -> "Sincronização concluída ($count alterações conciliadas)." },
                            onFailure = { err -> err.localizedMessage ?: "Inicie sessão para sincronizar." }
                          )
                        }
                      },
                      enabled = !isSyncingNow,
                      modifier = Modifier
                        .weight(1f)
                        .testTag("sync_offline_now_button")
                    ) {
                      Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(if (isSyncingNow) "A sincronizar..." else "Sincronizar Agora", fontSize = 12.sp)
                    }

                    OutlinedButton(
                      onClick = onReplayOnboarding,
                      modifier = Modifier
                        .weight(1f)
                        .testTag("replay_onboarding_button")
                    ) {
                      Icon(Icons.Default.Slideshow, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Rever Onboarding", fontSize = 12.sp)
                    }
                  }

                  if (syncNotice != null) {
                    Surface(
                      color = Blue50,
                      shape = RoundedCornerShape(8.dp),
                      modifier = Modifier.fillMaxWidth()
                    ) {
                      Text(
                        text = syncNotice ?: "",
                        color = Blue800,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                      )
                    }
                  }
                }
              }
            }

            // Offline Backup & Export
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text("Exportar os meus dados (JSON)", fontWeight = FontWeight.Bold)
                  Text(
                    text = "Gera um ficheiro com todos os registos desta caderneta (direito de portabilidade). O ficheiro NÃO é cifrado: partilhe-o apenas com quem confia.",
                    style = MaterialTheme.typography.bodySmall
                  )

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Button(
                      onClick = {
                        coroutineScope.launch {
                          onExportData()
                            .onSuccess { exportNotice = "Ficheiro de exportação gerado. Guarde-o num local seguro: contém dados de saúde." }
                            .onFailure { exportNotice = it.message ?: "Não foi possível exportar." }
                        }
                      },
                      modifier = Modifier.weight(1f)
                    ) {
                      Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Exportar JSON")
                    }

                  }

                  if (exportNotice != null) {
                    Surface(
                      color = SuccessGreenContainer,
                      shape = RoundedCornerShape(8.dp),
                      modifier = Modifier.fillMaxWidth()
                    ) {
                      Text(
                        text = exportNotice ?: "",
                        color = SuccessGreen,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                      )
                    }
                  }
                }
              }
            }

            }
          }
        }

        6 -> {
          // 6. Gestão de Perfis/Permissões, Consentimentos & Registo de Auditoria Clínica
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
          ) {
            // 6.1 Active Role & Permissions Matrix
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text("Perfil de acesso", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                  Surface(shape = RoundedCornerShape(12.dp), color = Blue50, border = BorderStroke(1.dp, Blue700), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                      Text(activeRole.titlePt, fontWeight = FontWeight.Bold, color = Blue800)
                      Text(activeRole.descriptionPt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                  Text(
                    text = "O perfil é atribuído pelo servidor e não pode ser alterado na app. Pediatras e enfermeiros obtêm o perfil profissional " +
                      "após verificação da cédula profissional pela equipa Crescer+ (contacto: suporte da app).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }

            // 6.2 Consent Management
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text(strings.consentsTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                  consents.forEach { consent ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(consent.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(consent.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Atualizado: ${consent.updatedAtLabel}", style = MaterialTheme.typography.labelSmall, color = Blue700)
                      }
                      Switch(
                        checked = consent.granted,
                        enabled = consent.id != "consent_audit_trail",
                        onCheckedChange = { granted -> onToggleConsent(consent.id, granted) },
                        enabled = activeRole.canManageConsentsAndSettings,
                        modifier = Modifier.testTag("consent_switch_${consent.id}")
                      )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                  }
                }
              }
            }

            // 6.3 Clinical Audit Trail
            item {
              Text(
                text = "${strings.auditTitle} (${auditLogs.size})",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
              )
            }

            items(auditLogs, key = { it.id }) { log ->
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(log.action, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = Blue800)
                    Text(log.timestampLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                  }
                  Text("Autor: ${log.actorName} (${log.actorRole})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                  if (log.details.isNotBlank()) {
                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }
          }
        }

        7 -> {
          // 7. Planos Comerciais Crescer+ Saúde (Famílias & Instituições)
          LazyColumn(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
          ) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Blue50),
                border = BorderStroke(1.dp, Blue100)
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(strings.plansTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Blue900)
                  Text(
                    text = "Modelo híbrido para famílias e unidades pediátricas em Angola. A seleção abaixo personaliza a experiência da sua conta sem cobrança externa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Blue800
                  )
                }
              }
            }

            items(ReferenceData.COMMERCIAL_PLANS, key = { it.id }) { plan ->
              val isCurrent = activePlanTier == plan.tierCode
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("plan_card_${plan.tierCode}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                  containerColor = if (isCurrent) Emerald50 else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(if (isCurrent) 2.dp else 1.dp, if (isCurrent) Emerald600 else Slate200)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(plan.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                      Text(plan.audience, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = if (isCurrent) Emerald600 else Blue100
                    ) {
                      Text(
                        text = if (isCurrent) "Plano Actual" else plan.badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isCurrent) Color.White else Blue800,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                      )
                    }
                  }

                  Text(
                    text = plan.priceLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold, color = Teal800)
                  )

                  HorizontalDivider(color = Slate200.copy(alpha = 0.7f))

                  plan.features.forEach { feat ->
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Emerald600, modifier = Modifier.size(16.dp))
                      Text(feat, style = MaterialTheme.typography.bodySmall)
                    }
                  }

                  Button(
                    onClick = {
                      onSelectPlanTier(plan.tierCode)
                      AudioChime.playPleasantChime()
                      context.toast("Plano atualizado para ${plan.name}")
                    },
                    enabled = !isCurrent,
                    colors = ButtonDefaults.buttonColors(
                      containerColor = if (isCurrent) Emerald700 else Blue700
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("select_plan_${plan.tierCode}")
                  ) {
                    Text(if (isCurrent) "Plano Ativo" else "Selecionar ${plan.name}", fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Change PIN Dialog
  if (showPinDialog) {
    var currentPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { showPinDialog = false },
      title = { Text("Alterar PIN de Bloqueio", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val pinField: @Composable (String, String, (String) -> Unit) -> Unit = { label, value, onChange ->
            OutlinedTextField(
              value = value,
              onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() }) onChange(v) },
              label = { Text(label) },
              singleLine = true,
              visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
              keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
              modifier = Modifier.fillMaxWidth()
            )
          }
          pinField("PIN atual", currentPinInput) { currentPinInput = it }
          pinField("Novo PIN (6 dígitos)", newPinInput) { newPinInput = it }
          pinField("Confirmar novo PIN", confirmPinInput) { confirmPinInput = it }
          pinError?.let { Text(it, color = EmergencyRedText, style = MaterialTheme.typography.bodySmall) }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (newPinInput != confirmPinInput) {
              pinError = "Os novos PINs não coincidem."
            } else {
              onChangePin(currentPinInput, newPinInput)
                .onSuccess { showPinDialog = false; context.toast("PIN alterado.") }
                .onFailure { pinError = it.message }
            }
          }
        ) {
          Text("Guardar Novo PIN")
        }
      },
      dismissButton = {
        TextButton(onClick = { showPinDialog = false }) {
          Text("Cancelar")
        }
      }
    )
  }

  // New Share Dialog
  if (showNewShareDialog) {
    var docTitle by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("24 horas") }
    val moduleOptions = listOf("vacinas" to "Vacinas", "crescimento" to "Crescimento", "consultas" to "Consultas", "medicacao" to "Medicação", "exames" to "Exames", "diario" to "Diário de sintomas", "antecedentes" to "Antecedentes")
    var selectedModules by remember { mutableStateOf(setOf("vacinas", "crescimento", "consultas")) }
    var shareError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { showNewShareDialog = false },
      title = { Text("Nova Partilha Temporária", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = docTitle,
            onValueChange = { docTitle = it },
            label = { Text("Nome / título do profissional") },
            placeholder = { Text("Ex.: Dra. Pediatra da consulta") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          Text("Duração do Acesso:", style = MaterialTheme.typography.labelSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("1 hora", "24 horas", "7 dias").forEach { d ->
              FilterChip(
                selected = duration == d,
                onClick = { duration = d },
                label = { Text(d, fontSize = 10.sp) }
              )
            }
          }
          Text("Módulos autorizados:", style = MaterialTheme.typography.labelSmall)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            moduleOptions.forEach { (key, label) ->
              FilterChip(
                selected = key in selectedModules,
                onClick = { selectedModules = if (key in selectedModules) selectedModules - key else selectedModules + key },
                label = { Text(label, fontSize = 10.sp) }
              )
            }
          }
          shareError?.let { Text(it, color = EmergencyRedText, style = MaterialTheme.typography.bodySmall) }
        }
      },
      confirmButton = {
        Button(
          enabled = !shareBusy && docTitle.isNotBlank() && selectedModules.isNotEmpty(),
          onClick = {
            shareBusy = true
            coroutineScope.launch {
              onCreateShare(docTitle, selectedModules.joinToString(","), duration)
                .onSuccess { token -> lastCreatedToken = token; showNewShareDialog = false }
                .onFailure { shareError = it.message ?: "Não foi possível criar a partilha." }
              shareBusy = false
            }
          }
        ) {
          Text("Gerar Código")
        }
      },
      dismissButton = {
        TextButton(onClick = { showNewShareDialog = false }) {
          Text("Cancelar")
        }
      }
    )
  }

  // New Doctor Dialog
  if (showNewDoctorDialog) {
    var docName by remember { mutableStateOf("") }
    var docSpec by remember { mutableStateOf("Pediatria") }
    var docPhone by remember { mutableStateOf("+244 ") }
    var docFac by remember { mutableStateOf("") }

    AlertDialog(
      onDismissRequest = { showNewDoctorDialog = false },
      title = { Text("Adicionar Médico à Agenda Privada", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = docName,
            onValueChange = { docName = it },
            label = { Text("Nome do Médico") },
            placeholder = { Text("Ex: Dra. Teresa Carvalho") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = docSpec,
            onValueChange = { docSpec = it },
            label = { Text("Especialidade") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = docPhone,
            onValueChange = { docPhone = it },
            label = { Text("Telemóvel Pessoal (Confidencial)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = docFac,
            onValueChange = { docFac = it },
            label = { Text("Hospital / Clínica") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val d = DoctorContact(
              name = docName.ifBlank { "Dr(a). Médico(a)" },
              specialty = docSpec,
              phoneNumber = docPhone,
              facility = docFac,
              notes = "Contacto adicionado pelos pais."
            )
            onAddDoctor(d)
            showNewDoctorDialog = false
          }
        ) {
          Text("Guardar Contacto")
        }
      },
      dismissButton = {
        TextButton(onClick = { showNewDoctorDialog = false }) {
          Text("Cancelar")
        }
      }
    )
  }

  if (showNewFacilityDialog) {
    var facName by remember { mutableStateOf("") }
    var facCat by remember { mutableStateOf("CLINIC") }
    var facCity by remember { mutableStateOf("Luanda") }
    var facAddr by remember { mutableStateOf("") }
    var facPhone by remember { mutableStateOf("+244 923 ") }

    AlertDialog(
      onDismissRequest = { showNewFacilityDialog = false },
      title = { Text("Registar Unidade no Directório", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf("CLINIC" to "Clínica", "HOSPITAL" to "Hospital", "PEDIATRICIAN" to "Pediatra", "LAB" to "Lab", "PHARMACY" to "Farmácia").forEach { (k, l) ->
              FilterChip(selected = facCat == k, onClick = { facCat = k }, label = { Text(l, fontSize = 10.sp) })
            }
          }
          OutlinedTextField(value = facName, onValueChange = { facName = it }, label = { Text("Nome da Unidade / Profissional") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = facCity, onValueChange = { facCity = it }, label = { Text("Província / Município") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = facAddr, onValueChange = { facAddr = it }, label = { Text("Endereço") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = facPhone, onValueChange = { facPhone = it }, label = { Text("Telefone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (facName.isNotBlank()) {
              onAddFacility(
                HealthDirectoryFacility(
                  name = facName.trim(),
                  category = facCat,
                  provinceCity = facCity.trim().ifBlank { "Luanda" },
                  address = facAddr.trim(),
                  phone = facPhone.trim(),
                  verified = false,
                  acceptsInsurance = true
                )
              )
              showNewFacilityDialog = false
            }
          }
        ) { Text("Adicionar") }
      },
      dismissButton = {
        TextButton(onClick = { showNewFacilityDialog = false }) { Text("Cancelar") }
      }
    )
  }

  if (showEditChildModal) {
    EditChildDialog(
      child = child,
      onDismiss = { showEditChildModal = false },
      onSave = { updated ->
        onEditChild(updated)
        showEditChildModal = false
        AudioChime.playSuccess(context)
      }
    )
  }

  if (showDeleteChildModal) {
    DeleteChildDialog(
      child = child,
      allChildrenCount = allChildren.size,
      onDismiss = { showDeleteChildModal = false },
      onConfirmDelete = {
        onDeleteChild(child.id)
        showDeleteChildModal = false
        activeSection = 0
        AudioChime.playNotification(context)
      }
    )
  }
}
