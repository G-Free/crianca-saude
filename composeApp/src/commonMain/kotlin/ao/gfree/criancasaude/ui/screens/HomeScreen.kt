package ao.gfree.criancasaude.ui.screens

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*
import criancasaude.composeapp.generated.resources.Res
import criancasaude.composeapp.generated.resources.img_bebes_banner
import criancasaude.composeapp.generated.resources.img_bebes_logo
import org.jetbrains.compose.resources.painterResource

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.platform.AudioChime
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.domain.Consultation
import ao.gfree.criancasaude.domain.Medication
import ao.gfree.criancasaude.domain.UserRole
import ao.gfree.criancasaude.domain.VaccineRecord
import ao.gfree.criancasaude.ui.components.DeleteChildDialog
import ao.gfree.criancasaude.ui.components.EditChildDialog
import ao.gfree.criancasaude.ui.components.MainNavTab
import ao.gfree.criancasaude.ui.components.VaccineProgressChart
import ao.gfree.criancasaude.ui.components.formatChildAge
import ao.gfree.criancasaude.ui.i18n.LocalAppStrings
import ao.gfree.criancasaude.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  child: Child,
  allChildren: List<Child>,
  vaccines: List<VaccineRecord>,
  medications: List<Medication>,
  consultations: List<Consultation>,
  isReadingMode: Boolean,
  onSelectChild: (String) -> Unit,
  onAddNewChild: () -> Unit,
  onEditChild: (Child) -> Unit = {},
  onDeleteChild: (String) -> Unit = {},
  onNavigateTab: (MainNavTab) -> Unit,
  onOpenSos: () -> Unit,
  onMarkMedTaken: (String) -> Unit,
  onPostponeMed: (String) -> Unit,
  onOpenDoctorMode: () -> Unit = {},
  onOpenUserProfile: () -> Unit = {},
  parentDisplayName: String = "",
  activeRole: UserRole = UserRole.PARENT,
  unreadNotificationsCount: Int = 0,
  pendingOfflineCount: Int = 0,
  onOpenNotifications: () -> Unit = {},
  onOpenAssistant: () -> Unit = {},
  onOpenTimeline: () -> Unit = {},
  onOpenMilestones: () -> Unit = {},
  onOpenDirectory: () -> Unit = {},
  onOpenRecords: () -> Unit = {},
  onOpenGrowth: () -> Unit = {},
  onFindVaccineFacilities: (String) -> Unit = {}
) {
  val context = LocalPlatform.current
  val strings = LocalAppStrings.current
  var showEditChildDialog by remember { mutableStateOf(false) }
  var showDeleteChildDialog by remember { mutableStateOf(false) }

  val greetingText = remember(strings, parentDisplayName) {
    val hour = DateUtils.currentHour()
    val base = when {
      hour < 12 -> strings.greetingMorning
      hour < 19 -> strings.greetingAfternoon
      else -> strings.greetingEvening
    }
    val who = parentDisplayName.trim().ifBlank { activeRole.titlePt }
    "$base, $who"
  }

  val overdueVaccines = vaccines.filter { it.status == "OVERDUE" }
  val upcomingVaccines = vaccines.filter { it.status == "UPCOMING" }.sortedBy { it.scheduledDate }
  val completedVaccines = vaccines.filter { it.status == "COMPLETED" }
  val totalVaccines = vaccines.size
  val coveragePercent = if (totalVaccines > 0) (completedVaccines.size * 100) / totalVaccines else 0

  val activeMeds = medications.filter { it.active }
  val totalDosesRequired = activeMeds.sumOf { it.totalDosesToday }
  val totalDosesTaken = activeMeds.sumOf { it.dosesTakenToday }
  val adherencePercent = if (totalDosesRequired > 0) (totalDosesTaken * 100) / totalDosesRequired else 100

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
  ) {
    // 0. Personalized Greeting, Crescer+ Saúde Branding & Notifications Strip
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, Blue100),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = greetingText,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = Blue800
                )
                Text(
                  text = strings.slogan,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }

              FilledTonalButton(
                onClick = onOpenNotifications,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                  containerColor = if (unreadNotificationsCount > 0) Blue50 else MaterialTheme.colorScheme.surfaceVariant,
                  contentColor = Blue700
                ),
                modifier = Modifier.testTag("home_notifications_button")
              ) {
                Icon(Icons.Default.Notifications, contentDescription = strings.notificationsTitle, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = if (unreadNotificationsCount > 0) "$unreadNotificationsCount alertas" else "Alertas",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = Emerald100
              ) {
                Text(
                  text = "Perfil: ${activeRole.titlePt}",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Emerald800),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }

              if (pendingOfflineCount > 0) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = Amber100
                ) {
                  Text(
                    text = "$pendingOfflineCount pendente(s) offline",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Amber700),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                  )
                }
              }
            }
          }
        }

        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(124.dp)
          ) {
            Image(
              painter = painterResource(Res.drawable.img_bebes_banner),
              contentDescription = "${strings.brandTitle} - Dois Bebés",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize()
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Blue900.copy(alpha = 0.78f))
                  )
                )
            )
            Row(
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Image(
                painter = painterResource(Res.drawable.img_bebes_logo),
                contentDescription = "Emblema ${strings.brandTitle}",
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .border(1.5.dp, Color.White, CircleShape)
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "${strings.brandTitle} • Diário Clínico",
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                  )
                )
                Text(
                  text = "CriançaSaúde • Caderneta digital segura",
                  style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White.copy(alpha = 0.9f)
                  )
                )
              }
            }
          }
        }
      }
    }

    // 1. Resumo da Saúde da Criança (Child Profile Summary Card) with Edit & Delete actions
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(56.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = child.fullName.take(2).uppercase(),
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                  )
                )
              }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
              if (child.userId.isBlank()) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = Amber100,
                  modifier = Modifier.padding(bottom = 4.dp)
                ) {
                  Text(
                    text = strings.demoDataBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = Amber700
                    ),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
              }
              Text(
                text = child.fullName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Idade: ${formatChildAge(child.birthDate)}",
                style = MaterialTheme.typography.bodyMedium.copy(
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.SemiBold
                )
              )
              Text(
                text = "Nasc: ${child.birthDate} • Género: ${if (child.gender == "M") "Masculino" else "Feminino"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            // Blood Type Badge
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = EmergencyRedContainer,
              modifier = Modifier.padding(start = 4.dp)
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Text(
                  text = "GRUPO",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                  color = EmergencyRedText,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = child.bloodType,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = EmergencyRedText
                )
              }
            }
          }

          // Medical details row
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.LocationOn, contentDescription = null, tint = Teal700, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = child.healthCenter,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Person, contentDescription = null, tint = Teal700, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Tutor: ${child.emergencyContactName} (${child.emergencyContactPhone})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          // Allergies banner if present
          if (child.allergies.isNotBlank() && child.allergies != "Nenhuma alergia conhecida" && child.allergies != "Nenhuma") {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = EmergencyRedContainer.copy(alpha = 0.5f),
              border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.3f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = EmergencyRedText, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Alergia: ${child.allergies}",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, color = EmergencyRedText)
                )
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

          // Action buttons: Edit, Delete, SOS (gated by role permissions)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            if (activeRole.canEditChild) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { showEditChildDialog = true },
                  shape = RoundedCornerShape(8.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  modifier = Modifier.testTag("edit_child_button")
                ) {
                  Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Editar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                  onClick = { showDeleteChildDialog = true },
                  shape = RoundedCornerShape(8.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyRedText),
                  border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.4f)),
                  modifier = Modifier.testTag("delete_child_button")
                ) {
                  Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = EmergencyRedText)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Eliminar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
              }
            } else {
              Text(
                text = "Edição reservada aos Pais / Admin",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            TextButton(
              onClick = onOpenSos,
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Text(
                text = "Ficha SOS >",
                color = EmergencyRed,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
            }
          }
        }
      }
    }

    // 2. Visualização Gráfica de Conclusão de Vacinas (Compose Charts)
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text(
                text = "Cobertura Vacinal (PAV Angola)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "${completedVaccines.size} de $totalVaccines doses administradas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (coveragePercent >= 80) SuccessGreenContainer else Amber100
            ) {
              Text(
                text = "$coveragePercent% Concluído",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  color = if (coveragePercent >= 80) SuccessGreen else Amber700
                ),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }

          // Progress Bar with Animated Fill
          val animatedProgress by animateFloatAsState(
            targetValue = coveragePercent / 100f,
            animationSpec = tween(700),
            label = "vaccine_progress"
          )
          LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
              .fillMaxWidth()
              .height(10.dp)
              .clip(RoundedCornerShape(5.dp)),
            color = if (coveragePercent >= 80) SuccessGreen else Teal600,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
          )

          // Embedded Compose Chart for Milestone Ages
          VaccineProgressChart(
            vaccines = vaccines,
            modifier = Modifier.fillMaxWidth()
          )

          // Quick link button to Cartão de Saúde
          Button(
            onClick = { onNavigateTab(MainNavTab.VACCINES) },
            colors = ButtonDefaults.buttonColors(containerColor = Teal700),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Default.ContactPage, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Abrir Cartão de Saúde (Vacinas PAV)", fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // 3. Quick Links Grid to Clinical Records (Clean Material 3 Design)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = strings.quickLinksTitle,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Cartão de Saúde (Vacinas)
          QuickLinkCard(
            title = "Cartão de Saúde",
            subtitle = "Vacinas PAV",
            icon = Icons.Default.Vaccines,
            badge = "$coveragePercent%",
            containerColor = Blue50,
            iconTint = Blue700,
            onClick = { onNavigateTab(MainNavTab.VACCINES) },
            modifier = Modifier.weight(1f)
          )

          // Consultas Médicas
          QuickLinkCard(
            title = "Consultas Médicas",
            subtitle = "${consultations.size} registadas",
            icon = Icons.Default.EventNote,
            badge = "${consultations.size}",
            containerColor = Sky100.copy(alpha = 0.6f),
            iconTint = Sky700,
            onClick = onOpenRecords,
            modifier = Modifier.weight(1f)
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Perfil & Registo (Firestore)
          QuickLinkCard(
            title = strings.profileRegisterLabel,
            subtitle = "Dados da conta",
            icon = Icons.Default.PersonAdd,
            badge = "${allChildren.size} perfis",
            containerColor = Amber100.copy(alpha = 0.7f),
            iconTint = Amber700,
            onClick = onOpenUserProfile,
            modifier = Modifier
              .weight(1f)
              .testTag("home_user_profile_quick_link")
          )

          // Curvas de Crescimento
          QuickLinkCard(
            title = "Peso & Altura",
            subtitle = "Gráfico histórico",
            icon = Icons.Default.Timeline,
            badge = "Curvas",
            containerColor = SuccessGreenContainer.copy(alpha = 0.6f),
            iconTint = SuccessGreen,
            onClick = onOpenGrowth,
            modifier = Modifier.weight(1f)
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Crescer+ Assistente (IA)
          QuickLinkCard(
            title = strings.assistantShort,
            subtitle = "Orientação pediátrica",
            icon = Icons.Default.AutoAwesome,
            badge = "IA",
            containerColor = Emerald50,
            iconTint = Emerald700,
            onClick = onOpenAssistant,
            modifier = Modifier
              .weight(1f)
              .testTag("home_assistant_quick_link")
          )

          // Linha Temporal 0-18 Anos
          QuickLinkCard(
            title = "Linha Temporal",
            subtitle = "Histórico 0–18 anos",
            icon = Icons.Default.History,
            badge = "0–18a",
            containerColor = Blue50,
            iconTint = Blue700,
            onClick = onOpenTimeline,
            modifier = Modifier
              .weight(1f)
              .testTag("home_timeline_quick_link")
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // Marcos & Rotina do Bebé
          QuickLinkCard(
            title = "Marcos & Rotina",
            subtitle = "Desenvolvimento infantil",
            icon = Icons.Default.ChildCare,
            badge = "Marcos",
            containerColor = Emerald100.copy(alpha = 0.45f),
            iconTint = Emerald800,
            onClick = onOpenMilestones,
            modifier = Modifier
              .weight(1f)
              .testTag("home_milestones_quick_link")
          )

          // Unidades de Saúde Angola
          QuickLinkCard(
            title = "Unidades de Saúde",
            subtitle = "Postos PAV e clínicas",
            icon = Icons.Default.LocalHospital,
            badge = "Mapa",
            containerColor = Sky100.copy(alpha = 0.6f),
            iconTint = Sky700,
            onClick = onOpenDirectory,
            modifier = Modifier
              .weight(1f)
              .testTag("home_directory_quick_link")
          )
        }
      }
    }

    // 4. Portal do Médico Pediatra Feature Card
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onOpenDoctorMode() }
          .testTag("home_doctor_mode_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Teal700),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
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
              modifier = Modifier.size(38.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.MedicalServices,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = when (activeRole) {
                  UserRole.NURSE -> "Portal do Enfermeiro (Vacinas & Peso)"
                  UserRole.GUARDIAN -> "Visão Autorizada (Encarregado)"
                  else -> "Modo Visão do Médico Pediatra"
                },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White
              )
              Text(
                text = when (activeRole) {
                  UserRole.NURSE -> "Validar vacinas PAV e registar medições de crescimento"
                  UserRole.GUARDIAN -> "Consultar histórico clínico autorizado com segurança"
                  else -> "Ver todos os dados clínicos e registar consultas"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = Color.White.copy(alpha = 0.85f)
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White.copy(alpha = 0.25f)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Entrar",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
              Spacer(modifier = Modifier.width(4.dp))
              Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
              )
            }
          }
        }
      }
    }

    // 5. Clinical Alerts & Notifications
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Alertas Clínicos & Próximos Eventos",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )

        if (overdueVaccines.isNotEmpty()) {
          val overdueVac = overdueVaccines.first()
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = EmergencyRedContainer)
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = EmergencyRedText, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Vacina em atraso (PAV Angola)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = EmergencyRedText
                  )
                  Text(
                    text = "${overdueVac.vaccineName} (${overdueVac.doseLabel})",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmergencyRedText
                  )
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(
                  onClick = { onNavigateTab(MainNavTab.VACCINES) },
                  colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = EmergencyRed,
                    contentColor = Color.White
                  ),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.weight(1f)
                ) {
                  Text("Regularizar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                  onClick = { onFindVaccineFacilities(overdueVac.vaccineCode) },
                  border = BorderStroke(1.dp, EmergencyRed.copy(alpha = 0.5f)),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.weight(1f).testTag("home_overdue_find_facility")
                ) {
                  Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(14.dp), tint = EmergencyRedText)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Onde Vacinar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EmergencyRedText)
                }
              }
            }
          }
        }

        if (upcomingVaccines.isNotEmpty()) {
          val nextVac = upcomingVaccines.first()
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Sky100)
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Sky700, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Próxima Vacinação Programada",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Sky700
                  )
                  Text(
                    text = "${nextVac.vaccineName} (${nextVac.doseLabel}) • Previsão: ${nextVac.scheduledDate}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sky700
                  )
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { onNavigateTab(MainNavTab.VACCINES) }) {
                  Text("Ver Caderneta", color = Sky700, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.weight(1f))
                FilledTonalButton(
                  onClick = { onFindVaccineFacilities(nextVac.vaccineCode) },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("home_upcoming_find_facility")
                ) {
                  Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Onde Vacinar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }

    // 6. Tomas de Hoje (Medications)
    if (activeMeds.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Medication, contentDescription = null, tint = Teal700, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tomas de Hoje", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
              }
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (adherencePercent == 100) SuccessGreenContainer else Amber100
              ) {
                Text(
                  text = "Adesão: $adherencePercent%",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = if (adherencePercent == 100) SuccessGreen else Amber700),
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
            }

            activeMeds.forEach { med ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                  .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(med.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  Text("Dose: ${med.dosage} • ${med.dosesTakenToday}/${med.totalDosesToday} doses tomadas", style = MaterialTheme.typography.bodySmall, color = Slate600)
                }
                if (!isReadingMode) {
                  Button(
                    onClick = {
                      AudioChime.playPleasantChime()
                      onMarkMedTaken(med.id)
                    },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Teal700)
                  ) {
                    Text("Tomado", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    }

    // 7. Children Carousel
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Filhos Registados (${allChildren.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
          if (activeRole.canRegisterChild) {
            TextButton(onClick = onAddNewChild) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Adicionar Filho")
            }
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(allChildren) { itemChild ->
            val isCurrent = itemChild.id == child.id
            Card(
              modifier = Modifier
                .width(180.dp)
                .clickable { onSelectChild(itemChild.id) },
              shape = RoundedCornerShape(16.dp),
              colors = CardDefaults.cardColors(
                containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
              ),
              border = BorderStroke(1.dp, if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
              elevation = CardDefaults.cardElevation(defaultElevation = if (isCurrent) 2.dp else 1.dp)
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Surface(
                    shape = CircleShape,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(34.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        text = itemChild.fullName.take(1),
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface
                      )
                    }
                  }
                  if (itemChild.userId.isBlank()) {
                    Surface(
                      shape = RoundedCornerShape(4.dp),
                      color = Amber100
                    ) {
                      Text(
                        text = "Demo",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = Amber700, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                      )
                    }
                  }
                }
                Text(
                  text = itemChild.fullName,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = formatChildAge(itemChild.birthDate),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary
                )
                Text(
                  text = "Sangue: ${itemChild.bloodType}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }
    }

    // 8. Aviso Clínico Responsável
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("home_clinical_disclaimer_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalAlignment = Alignment.Top
        ) {
          Icon(
            imageVector = Icons.Default.VerifiedUser,
            contentDescription = null,
            tint = Blue700,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = strings.clinicalDisclaimerTitle,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = strings.clinicalDisclaimerBody,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }

  // Edit Child Dialog
  if (showEditChildDialog) {
    EditChildDialog(
      child = child,
      onDismiss = { showEditChildDialog = false },
      onSave = { updatedChild ->
        onEditChild(updatedChild)
        showEditChildDialog = false
        AudioChime.playSuccess(context)
        context.toast("Dados da criança atualizados!")
      }
    )
  }

  // Delete Child Dialog
  if (showDeleteChildDialog) {
    DeleteChildDialog(
      child = child,
      allChildrenCount = allChildren.size,
      onDismiss = { showDeleteChildDialog = false },
      onConfirmDelete = {
        onDeleteChild(child.id)
        showDeleteChildDialog = false
        AudioChime.playNotification(context)
        context.toast("Perfil da criança eliminado.")
      }
    )
  }
}

@Composable
private fun QuickLinkCard(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  badge: String,
  containerColor: Color,
  iconTint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Card(
    modifier = modifier
      .clickable { onClick() },
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(1.dp, iconTint.copy(alpha = 0.2f))
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          shape = CircleShape,
          color = Color.White,
          modifier = Modifier.size(32.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
          }
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = Color.White.copy(alpha = 0.8f)
        ) {
          Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = iconTint,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
      }

      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = Slate900,
          maxLines = 1
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
          color = Slate600,
          maxLines = 1
        )
      }
    }
  }
}
