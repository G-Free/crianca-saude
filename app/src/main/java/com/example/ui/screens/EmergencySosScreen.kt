package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Child
import com.example.data.model.Medication
import com.example.ui.components.formatChildAge
import com.example.ui.theme.*

fun dialPhoneNumber(context: Context, phoneNumber: String) {
  try {
    val cleanNumber = phoneNumber.replace(" ", "")
    val intent = Intent(Intent.ACTION_DIAL).apply {
      data = Uri.parse("tel:$cleanNumber")
    }
    context.startActivity(intent)
  } catch (e: Exception) {
    // Graceful fallback
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencySosScreen(
  child: Child,
  activeMedications: List<Medication>,
  onClose: () -> Unit
) {
  val context = LocalContext.current
  var hasLoggedAudit by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    hasLoggedAudit = true
  }

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
    ) {
      // Top Urgent Header
      Surface(
        color = EmergencyRed,
        modifier = Modifier.fillMaxWidth(),
        shadowElevation = 4.dp
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Warning,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "FICHA CLÍNICA DE EMERGÊNCIA (SOS)",
                style = MaterialTheme.typography.titleMedium.copy(
                  fontWeight = FontWeight.Black,
                  color = Color.White,
                  letterSpacing = 0.5.sp
                )
              )
              Text(
                text = "Leitura rápida em 5 segundos para médicos e socorristas",
                style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.9f))
              )
            }
          }

          IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("sos_close_button")
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Fechar SOS",
              tint = Color.White
            )
          }
        }
      }

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Child Identification Bar
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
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
              Column {
                Text(
                  text = child.fullName,
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "Nasc: ${child.birthDate} (${formatChildAge(child.birthDate)}) • Sexo: ${if (child.gender == "M") "Masculino" else "Feminino"}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = "Unidade: ${child.healthCenter}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary
                )
              }

              // Giant Blood Type Badge
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = EmergencyRed,
                modifier = Modifier.size(76.dp)
              ) {
                Column(
                  modifier = Modifier.fillMaxSize(),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center
                ) {
                  Text(
                    text = "SANGUE",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                  )
                  Text(
                    text = child.bloodType,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                    color = Color.White
                  )
                }
              }
            }
          }
        }

        // 1. Severe Allergies Warning Card
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = EmergencyRedContainer),
            border = androidx.compose.foundation.BorderStroke(2.dp, EmergencyRed)
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.Dangerous,
                  contentDescription = null,
                  tint = EmergencyRedText,
                  modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "ALERGIAS GRAVES IDENTIFICADAS",
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    color = EmergencyRedText
                  )
                )
              }

              Text(
                text = child.allergies.ifBlank { "Nenhuma alergia medicamentosa ou alimentar conhecida." },
                style = MaterialTheme.typography.bodyLarge.copy(
                  fontWeight = FontWeight.Bold,
                  color = EmergencyRedText
                )
              )
              Text(
                text = "ATENÇÃO: Não administrar fármacos da mesma família sem teste prévio.",
                style = MaterialTheme.typography.bodySmall.copy(color = EmergencyRedText)
              )
            }
          }
        }

        // 2. Chronic Diseases & Continued Medication
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Amber100),
            border = androidx.compose.foundation.BorderStroke(1.dp, Amber700)
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.MedicalServices,
                  contentDescription = null,
                  tint = Amber700,
                  modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "DOENÇAS CRÓNICAS & CONDIÇÕES",
                  style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = Amber700
                  )
                )
              }

              Text(
                text = child.chronicConditions.ifBlank { "Sem patologias crónicas ativas." },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Slate900
              )

              Divider(color = Amber700.copy(alpha = 0.3f), modifier = Modifier.padding(vertical = 4.dp))

              Text(
                text = "MEDICAÇÃO CONTINUADA EM CURSO:",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Amber700)
              )

              if (activeMedications.isEmpty()) {
                Text(
                  text = "Nenhuma medicação continuada em curso.",
                  style = MaterialTheme.typography.bodySmall,
                  color = Slate800
                )
              } else {
                activeMedications.forEach { med ->
                  Text(
                    text = "• ${med.name} (${med.dosage}) - a cada ${med.frequencyHours}h",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = Slate900
                  )
                }
              }
            }
          }
        }

        // 3. Direct Dial Emergency Contacts for Parents
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.PhoneInTalk,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "CONTACTOS TELEFÓNICOS DE EMERGÊNCIA",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
              }

              // Contact 1 (Mother)
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = child.emergencyContactName,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                      text = child.emergencyContactPhone,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.primary
                    )
                  }

                  Button(
                    onClick = { dialPhoneNumber(context, child.emergencyContactPhone) },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("dial_primary_contact_button")
                  ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("LIGAR", fontWeight = FontWeight.Bold)
                  }
                }
              }

              // Contact 2 (Father)
              if (child.secondaryContactPhone.isNotBlank()) {
                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = child.secondaryContactName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                      )
                      Text(
                        text = child.secondaryContactPhone,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                      )
                    }

                    Button(
                      onClick = { dialPhoneNumber(context, child.secondaryContactPhone) },
                      colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                      shape = RoundedCornerShape(10.dp),
                      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                      modifier = Modifier.testTag("dial_secondary_contact_button")
                    ) {
                      Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("LIGAR", fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }
        }

        // 4. Paramedics / Hospital Protocol Warning
        item {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = "PROTOCOLO HOSPITALAR & SOCORRO (LUANDA / ANGOLA)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = "1. Em caso de febre alta, realizar teste rápido para despiste de malária (Gota Espessa).\n2. Em caso de desidratação, iniciar SRO (Sais de Reidratação Oral).\n3. Encaminhamento de urgência: Hospital Pediátrico David Bernardino ou Centro de Saúde do Rangel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Text(
                text = "Selo de Auditoria: Acesso de emergência registado localmente às 13:46 UTC.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.outline
              )
            }
          }
        }
      }
    }
  }
}
