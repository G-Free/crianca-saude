package ao.gfree.criancasaude.ui.components

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*
import criancasaude.composeapp.generated.resources.Res
import criancasaude.composeapp.generated.resources.img_bebes_logo
import org.jetbrains.compose.resources.painterResource

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.domain.UserRole
import ao.gfree.criancasaude.ui.i18n.LocalAppStrings
import ao.gfree.criancasaude.ui.theme.*

fun formatChildAge(birthDateStr: String): String {
  try {
    val parts = birthDateStr.split("-")
    if (parts.size == 3) {
      val y = parts[0].toInt()
      val m = parts[1].toInt()
      val d = parts[2].toInt()
      // Current anchor date 2026-10-15
      val curY = 2026
      val curM = 10
      val curD = 15

      var years = curY - y
      var months = curM - m
      var days = curD - d

      if (days < 0) {
        months -= 1
        days += 30
      }
      if (months < 0) {
        years -= 1
        months += 12
      }

      return when {
        years > 0 && months > 0 -> "$years anos, $months meses"
        years > 0 -> "$years anos"
        months > 0 && days > 0 -> "$months meses e $days dias"
        months > 0 -> "$months meses"
        else -> "$days dias de vida"
      }
    }
  } catch (e: Exception) {
    // Fallback
  }
  return "2 anos"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
  currentChild: Child,
  allChildren: List<Child>,
  isReadingMode: Boolean,
  isCloudSynced: Boolean,
  onToggleReadingMode: () -> Unit,
  onSelectChild: (String) -> Unit,
  onAddNewChild: () -> Unit,
  onLockScreen: () -> Unit,
  onOpenSos: () -> Unit,
  onOpenDoctorMode: () -> Unit = {},
  onOpenUserProfile: () -> Unit = {},
  activeRole: UserRole = UserRole.PARENT,
  unreadNotificationsCount: Int = 0,
  onOpenNotifications: () -> Unit = {},
  onOpenAssistant: () -> Unit = {}
) {
  var showChildMenu by remember { mutableStateOf(false) }
  val strings = LocalAppStrings.current

  Surface(
    modifier = Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
    shadowElevation = 3.dp
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(top = 8.dp, bottom = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // Tier 1: Child Switcher (Left, generous width) & Critical Actions (Bell, Lock, SOS)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Child Selector Pill
        Row(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .clickable { showChildMenu = true }
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("topbar_child_switcher"),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = CircleShape,
            color = Blue50,
            modifier = Modifier
              .size(42.dp)
              .border(1.5.dp, Blue500.copy(alpha = 0.45f), CircleShape)
          ) {
            Image(
              painter = painterResource(Res.drawable.img_bebes_logo),
              contentDescription = "Logótipo Crescer+ Saúde",
              modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(CircleShape)
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = currentChild.fullName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
              )
              Spacer(modifier = Modifier.width(2.dp))
              Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Trocar criança",
                tint = Blue700,
                modifier = Modifier.size(18.dp)
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = formatChildAge(currentChild.birthDate),
                style = MaterialTheme.typography.labelMedium.copy(
                  color = Blue700,
                  fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = Slate400
              )
              Text(
                text = currentChild.bloodType,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.ExtraBold,
                  color = EmergencyRedText
                )
              )
            }
          }
        }

        // Right-aligned compact critical utilities: Notifications, Lock, SOS
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          IconButton(
            onClick = onOpenNotifications,
            modifier = Modifier.testTag("topbar_notifications_button")
          ) {
            BadgedBox(
              badge = {
                if (unreadNotificationsCount > 0) {
                  Badge(containerColor = EmergencyRed, contentColor = Color.White) {
                    Text(
                      text = unreadNotificationsCount.coerceAtMost(9).toString(),
                      fontSize = 10.sp
                    )
                  }
                }
              }
            ) {
              Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = strings.notificationsTitle,
                tint = Slate700
              )
            }
          }

          IconButton(
            onClick = onLockScreen,
            modifier = Modifier.testTag("lock_app_button")
          ) {
            Icon(
              imageVector = Icons.Default.Lock,
              contentDescription = "Bloquear Aplicação",
              tint = Slate700
            )
          }

          Button(
            onClick = onOpenSos,
            colors = ButtonDefaults.buttonColors(
              containerColor = EmergencyRed,
              contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier
              .height(36.dp)
              .testTag("top_sos_button")
          ) {
            Icon(
              imageVector = Icons.Default.Warning,
              contentDescription = "SOS",
              modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "SOS", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
      }

      HorizontalDivider(
        color = Slate200.copy(alpha = 0.7f),
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 14.dp)
      )

      // Tier 2: Clean Horizontally Scrollable Action & Context Strip
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        // 1. Sync & Active Role Status Chip
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (isCloudSynced) Emerald50 else Slate100,
          border = BorderStroke(
            width = 1.dp,
            color = if (isCloudSynced) Emerald500.copy(alpha = 0.35f) else Slate300
          )
        ) {
          Row(
            modifier = Modifier
              .height(36.dp)
              .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Box(
              modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (isCloudSynced) Emerald600 else Slate500)
            )
            Text(
              text = "${if (isCloudSynced) "Sincronizado" else "Local"} • ${activeRole.shortLabel}",
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isCloudSynced) Emerald800 else Slate700
              ),
              maxLines = 1
            )
          }
        }

        // 2. Portal Clínico (Médico / Enfermeiro / Encarregado) Chip
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Blue50,
          border = BorderStroke(1.dp, Blue500.copy(alpha = 0.35f)),
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onOpenDoctorMode() }
            .testTag("doctor_mode_toggle_button")
        ) {
          Row(
            modifier = Modifier
              .height(36.dp)
              .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = Icons.Default.MedicalServices,
              contentDescription = "Portal Clínico",
              tint = Blue700,
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = when (activeRole) {
                UserRole.NURSE -> "Enfermeiro"
                UserRole.GUARDIAN -> "Encarregado"
                else -> "Portal Médico"
              },
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Blue800
              ),
              maxLines = 1
            )
          }
        }

        // 3. Perfil & Registo Chip
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, Blue500.copy(alpha = 0.3f)),
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onOpenUserProfile() }
            .testTag("topbar_user_profile_button")
        ) {
          Row(
            modifier = Modifier
              .height(36.dp)
              .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = Icons.Default.AccountCircle,
              contentDescription = strings.profileRegisterLabel,
              tint = Blue700,
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = strings.profileRegisterLabel,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Blue800
              ),
              maxLines = 1
            )
          }
        }

        // 3.5. Crescer+ Assistente IA Chip
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Emerald50,
          border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.35f)),
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onOpenAssistant() }
            .testTag("topbar_assistant_button")
        ) {
          Row(
            modifier = Modifier
              .height(36.dp)
              .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = Icons.Default.AutoAwesome,
              contentDescription = strings.assistantShort,
              tint = Emerald700,
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = strings.assistantShort,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Emerald800
              ),
              maxLines = 1
            )
          }
        }

        // 4. Reading Mode Toggle Chip
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (isReadingMode) Blue700 else MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, if (isReadingMode) Blue700 else Slate300),
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggleReadingMode() }
            .testTag("reading_mode_toggle")
        ) {
          Row(
            modifier = Modifier
              .height(36.dp)
              .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = if (isReadingMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
              contentDescription = "Modo Leitura",
              tint = if (isReadingMode) Color.White else Slate600,
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = if (isReadingMode) "Leitura Ativa" else "Leitura",
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isReadingMode) Color.White else Slate700
              ),
              maxLines = 1
            )
          }
        }
      }
    }
  }

  // Child Switcher Modal
  if (showChildMenu) {
    AlertDialog(
      onDismissRequest = { showChildMenu = false },
      title = {
        Text(
          text = "Filhos e Dependentes",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          allChildren.forEach { child ->
            val isSelected = child.id == currentChild.id
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSelectChild(child.id)
                  showChildMenu = false
                },
              colors = CardDefaults.cardColors(
                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
              ),
              shape = RoundedCornerShape(12.dp)
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Surface(
                  shape = CircleShape,
                  color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                  modifier = Modifier.size(36.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = child.fullName.take(1),
                      color = Color.White,
                      fontWeight = FontWeight.Bold
                    )
                  }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = child.fullName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                  )
                  Text(
                    text = "${formatChildAge(child.birthDate)} • Sangue: ${child.bloodType}",
                    style = MaterialTheme.typography.bodySmall
                  )
                }
                if (isSelected) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selecionado",
                    tint = MaterialTheme.colorScheme.primary
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(4.dp))

          OutlinedButton(
            onClick = {
              showChildMenu = false
              onAddNewChild()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Adicionar Nova Criança")
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showChildMenu = false }) {
          Text("Fechar")
        }
      }
    )
  }
}

enum class MainNavTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
  HOME("Início", Icons.Default.Home),
  VACCINES("Vacinas", Icons.Default.Vaccines),
  HEALTH("Saúde", Icons.Default.Timeline),
  FACILITIES("Unidades", Icons.Default.LocalHospital),
  MORE("Mais", Icons.Default.Menu)
}

@Composable
fun AppBottomNavBar(
  currentTab: MainNavTab,
  onTabSelected: (MainNavTab) -> Unit
) {
  val strings = LocalAppStrings.current
  NavigationBar(
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 6.dp
  ) {
    MainNavTab.values().forEach { tab ->
      val isSelected = currentTab == tab
      val localizedLabel = when (tab) {
        MainNavTab.HOME -> strings.tabHome
        MainNavTab.VACCINES -> strings.tabVaccines
        MainNavTab.HEALTH -> strings.tabHealth
        MainNavTab.FACILITIES -> strings.tabFacilities
        MainNavTab.MORE -> strings.tabMore
      }
      NavigationBarItem(
        selected = isSelected,
        onClick = { onTabSelected(tab) },
        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
        icon = {
          Icon(
            imageVector = tab.icon,
            contentDescription = localizedLabel
          )
        },
        label = {
          Text(
            text = localizedLabel,
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            ),
            maxLines = 1
          )
        },
        colors = NavigationBarItemDefaults.colors(
          selectedIconColor = MaterialTheme.colorScheme.primary,
          selectedTextColor = MaterialTheme.colorScheme.primary,
          indicatorColor = MaterialTheme.colorScheme.primaryContainer
        )
      )
    }
  }
}
