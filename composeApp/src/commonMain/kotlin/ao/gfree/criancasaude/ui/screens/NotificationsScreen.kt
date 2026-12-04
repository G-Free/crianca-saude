package ao.gfree.criancasaude.ui.screens

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

import ao.gfree.criancasaude.platform.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.domain.AppNotificationItem
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.domain.NotificationSeverity
import ao.gfree.criancasaude.ui.components.MainNavTab
import ao.gfree.criancasaude.ui.i18n.LocalAppStrings
import ao.gfree.criancasaude.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
  child: Child,
  notifications: List<AppNotificationItem>,
  readIds: Set<String>,
  onBack: () -> Unit,
  onMarkRead: (String) -> Unit,
  onMarkAllRead: (List<String>) -> Unit,
  onNavigateTab: (MainNavTab) -> Unit,
  onOpenUserProfile: () -> Unit
) {
  BackHandler { onBack() }
  val strings = LocalAppStrings.current
  val unreadCount = notifications.count { it.id !in readIds }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = strings.notificationsTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
              text = "${child.fullName} • $unreadCount por ler",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("notifications_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Voltar"
            )
          }
        },
        actions = {
          if (unreadCount > 0) {
            TextButton(
              onClick = { onMarkAllRead(notifications.map { it.id }) },
              modifier = Modifier.testTag("notifications_mark_all_read")
            ) {
              Text("Marcar lidas", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface
        )
      )
    }
  ) { innerPadding ->
    if (notifications.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(24.dp),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = Emerald100,
            modifier = Modifier.size(64.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.NotificationsNone, contentDescription = null, tint = Emerald700, modifier = Modifier.size(32.dp))
            }
          }
          Text(
            text = "Tudo em dia para ${child.fullName}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
          )
          Text(
            text = "Não existem alertas urgentes de vacinação, consultas ou sincronização neste momento.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
      ) {
        items(notifications, key = { it.id }) { item ->
          val isRead = item.id in readIds
          val (accent, container, icon) = when (item.severity) {
            NotificationSeverity.URGENT -> Triple(EmergencyRedText, EmergencyRedContainer, Icons.Default.Warning)
            NotificationSeverity.SYNC -> Triple(Amber700, Amber100, Icons.Default.CloudSync)
            NotificationSeverity.INFO -> Triple(Blue700, Blue50, Icons.Default.NotificationsActive)
          }

          Card(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                onMarkRead(item.id)
                onBack()
                when (item.targetArea) {
                  "VACCINES" -> onNavigateTab(MainNavTab.VACCINES)
                  "RECORDS" -> onNavigateTab(MainNavTab.HEALTH)
                  "GROWTH" -> onNavigateTab(MainNavTab.HEALTH)
                  "FACILITIES" -> onNavigateTab(MainNavTab.FACILITIES)
                  "SYNC" -> onOpenUserProfile()
                }
              }
              .testTag("notification_card_${item.id}"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
              containerColor = if (isRead) MaterialTheme.colorScheme.surface else container.copy(alpha = 0.55f)
            ),
            border = BorderStroke(
              width = if (isRead) 1.dp else 1.5.dp,
              color = if (isRead) MaterialTheme.colorScheme.outline.copy(alpha = 0.2f) else accent.copy(alpha = 0.45f)
            )
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalAlignment = Alignment.Top
            ) {
              Surface(
                shape = CircleShape,
                color = container,
                modifier = Modifier.size(40.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isRead) MaterialTheme.colorScheme.onSurface else accent,
                    modifier = Modifier.weight(1f)
                  )
                  if (!isRead) {
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = accent
                    ) {
                      Text(
                        text = "Nova",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontSize = 9.sp,
                          color = Color.White,
                          fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                  }
                }
                Text(
                  text = item.body,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = item.dateLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.outline
                )
              }
            }
          }
        }
      }
    }
  }
}
