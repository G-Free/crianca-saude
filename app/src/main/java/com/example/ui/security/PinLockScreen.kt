package com.example.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.EmergencyRedContainer
import com.example.ui.theme.EmergencyRedText

@Composable
fun PinLockScreen(
  currentPin: String = "1234",
  onUnlocked: () -> Unit,
  onOpenSosEmergency: () -> Unit
) {
  var enteredPin by remember { mutableStateOf("") }
  var isError by remember { mutableStateOf(false) }

  fun handleKey(digit: String) {
    if (enteredPin.length < 4) {
      val next = enteredPin + digit
      enteredPin = next
      isError = false
      if (next.length == 4) {
        if (next == currentPin || currentPin.isEmpty()) {
          onUnlocked()
        } else {
          isError = true
          enteredPin = ""
        }
      }
    }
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
        .padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top row: App branding & SOS Emergency button
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "CriançaSaúde",
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary
            )
          )
          Text(
            text = "Bloqueio de Segurança dos Pais",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }

        // Direct SOS Emergency button
        Button(
          onClick = onOpenSosEmergency,
          colors = ButtonDefaults.buttonColors(
            containerColor = EmergencyRed,
            contentColor = Color.White
          ),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.testTag("sos_emergency_button_lock")
        ) {
          Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "SOS Emergência",
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "SOS",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
          )
        }
      }

      // Middle: Pin indicators & message
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(72.dp)
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_bebes_logo),
            contentDescription = "Logótipo CriançaSaúde Katondo",
            modifier = Modifier
              .fillMaxSize()
              .clip(CircleShape)
          )
        }

        Text(
          text = "Introduza o PIN de 4 Dígitos",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface
        )

        Text(
          text = if (isError) "PIN incorreto. Tente novamente (padrão: 1234)" else "Protegido exclusivamente pelos pais",
          style = MaterialTheme.typography.bodySmall,
          color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 4 Pin dot indicators
        Row(
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          modifier = Modifier.padding(vertical = 12.dp)
        ) {
          for (i in 0 until 4) {
            val isFilled = i < enteredPin.length
            Box(
              modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(
                  if (isFilled) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.surfaceVariant
                )
                .border(
                  width = 2.dp,
                  color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                  shape = CircleShape
                )
            )
          }
        }
      }

      // Bottom Keypad (3x4 grid)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 340.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        val keys = listOf(
          listOf("1", "2", "3"),
          listOf("4", "5", "6"),
          listOf("7", "8", "9"),
          listOf("BIO", "0", "DEL")
        )

        for (row in keys) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
          ) {
            for (key in row) {
              when (key) {
                "BIO" -> {
                  IconButton(
                    onClick = {
                      // Simulated Biometric success
                      onUnlocked()
                    },
                    modifier = Modifier
                      .size(68.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.surfaceVariant)
                      .testTag("biometric_unlock_button")
                  ) {
                    Icon(
                      imageVector = Icons.Default.Fingerprint,
                      contentDescription = "Desbloquear com Biometria",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(32.dp)
                    )
                  }
                }
                "DEL" -> {
                  IconButton(
                    onClick = {
                      if (enteredPin.isNotEmpty()) {
                        enteredPin = enteredPin.dropLast(1)
                        isError = false
                      }
                    },
                    modifier = Modifier
                      .size(68.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.surfaceVariant)
                      .testTag("pin_delete_button")
                  ) {
                    Icon(
                      imageVector = Icons.Default.Backspace,
                      contentDescription = "Apagar Dígito",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(26.dp)
                    )
                  }
                }
                else -> {
                  Box(
                    modifier = Modifier
                      .size(68.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.surface)
                      .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                      .clickable { handleKey(key) }
                      .testTag("pin_key_$key"),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = key,
                      style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onSurface
                      )
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Quick note
      Text(
        text = "Ficha SOS acessível sem desbloquear para socorristas e hospitais.",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = 8.dp)
      )
    }
  }
}
