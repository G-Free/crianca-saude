package ao.gfree.criancasaude.ui.security

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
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
import ao.gfree.criancasaude.core.nowMillis
import ao.gfree.criancasaude.security.PinCheck
import ao.gfree.criancasaude.security.PinManager
import ao.gfree.criancasaude.ui.theme.EmergencyRed
import ao.gfree.criancasaude.ui.theme.EmergencyRedText
import criancasaude.composeapp.generated.resources.Res
import criancasaude.composeapp.generated.resources.img_bebes_logo
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

enum class PinMode { SETUP, UNLOCK }

/**
 * Ecrã de bloqueio dos pais.
 * - SETUP: o utilizador escolhe e confirma um PIN de 6 dígitos (não há PIN por defeito).
 * - UNLOCK: verificação com bloqueio progressivo e, se ativada, biometria do sistema.
 */
@Composable
fun PinLockScreen(
  mode: PinMode,
  onSubmitPin: (String) -> PinCheck,
  onSetupPin: (String) -> Result<Unit>,
  biometricAvailable: Boolean,
  onBiometric: () -> Unit,
  onOpenSosEmergency: () -> Unit,
  onForgotPin: () -> Unit,
) {
  val length = PinManager.PIN_LENGTH
  var entered by remember { mutableStateOf("") }
  var firstEntry by remember { mutableStateOf<String?>(null) }
  var message by remember(mode) {
    mutableStateOf(if (mode == PinMode.SETUP) "Crie um PIN de $length dígitos para proteger os dados" else "Introduza o PIN de $length dígitos")
  }
  var isError by remember { mutableStateOf(false) }
  var lockedUntil by remember { mutableStateOf(0L) }
  var now by remember { mutableStateOf(nowMillis()) }
  var showForgotDialog by remember { mutableStateOf(false) }

  LaunchedEffect(lockedUntil) {
    while (lockedUntil > nowMillis()) { now = nowMillis(); delay(500) }
    now = nowMillis()
  }
  val isLockedOut = lockedUntil > now

  LaunchedEffect(mode, biometricAvailable) {
    if (mode == PinMode.UNLOCK && biometricAvailable) onBiometric()
  }

  fun complete(pin: String) {
    when (mode) {
      PinMode.UNLOCK -> when (val r = onSubmitPin(pin)) {
        PinCheck.Ok -> Unit
        is PinCheck.Wrong -> {
          isError = true
          message = if (r.remainingBeforeLockout > 0) "PIN incorreto. ${r.remainingBeforeLockout} tentativa(s) antes do bloqueio temporário." else "PIN incorreto."
        }
        is PinCheck.LockedOut -> {
          isError = true
          lockedUntil = r.untilMillis
        }
      }
      PinMode.SETUP -> {
        val first = firstEntry
        if (first == null) {
          val problem = PinManager.validateNewPin(pin)
          if (problem != null) {
            isError = true; message = problem
          } else {
            firstEntry = pin; isError = false; message = "Confirme o PIN"
          }
        } else if (first != pin) {
          firstEntry = null; isError = true; message = "Os PINs não coincidem. Comece de novo."
        } else {
          onSetupPin(pin).onFailure { isError = true; message = it.message ?: "Não foi possível guardar o PIN." ; firstEntry = null }
        }
      }
    }
    entered = ""
  }

  fun handleKey(digit: String) {
    if (isLockedOut || entered.length >= length) return
    entered += digit
    isError = false
    if (entered.length == length) complete(entered)
  }

  Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
          Text("CriançaSaúde", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary))
          Text("Bloqueio de segurança dos pais", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(
          onClick = onOpenSosEmergency,
          colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed, contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.testTag("sos_emergency_button_lock"),
        ) {
          Icon(Icons.Default.Warning, contentDescription = "SOS Emergência", modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("SOS", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(72.dp)) {
          Image(painterResource(Res.drawable.img_bebes_logo), contentDescription = "Logótipo CriançaSaúde", modifier = Modifier.fillMaxSize().clip(CircleShape))
        }
        Text(
          text = if (isLockedOut) "Demasiadas tentativas" else message,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = if (isError || isLockedOut) EmergencyRedText else MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("pin_message"),
        )
        if (isLockedOut) {
          val secs = ((lockedUntil - now) / 1000).coerceAtLeast(0)
          Text("Tente novamente dentro de ${secs / 60}:${(secs % 60).toString().padStart(2, '0')}", color = EmergencyRedText, style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
          repeat(length) { i ->
            val filled = i < entered.length
            Box(
              modifier = Modifier.size(16.dp).clip(CircleShape)
                .background(if (filled) MaterialTheme.colorScheme.primary else Color.Transparent)
                .border(2.dp, if (isError) EmergencyRed else MaterialTheme.colorScheme.primary, CircleShape),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("BIO", "0", "DEL"))
        for (row in keys) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (key in row) {
              when (key) {
                "BIO" -> if (mode == PinMode.UNLOCK && biometricAvailable && !isLockedOut) {
                  IconButton(
                    onClick = onBiometric,
                    modifier = Modifier.size(68.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).testTag("biometric_unlock_button"),
                  ) { Icon(Icons.Default.Fingerprint, contentDescription = "Desbloquear com biometria", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp)) }
                } else Spacer(Modifier.size(68.dp))
                "DEL" -> IconButton(
                  onClick = { if (entered.isNotEmpty()) entered = entered.dropLast(1) },
                  modifier = Modifier.size(68.dp).testTag("pin_delete_button"),
                ) { Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Apagar dígito", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                else -> Surface(
                  onClick = { handleKey(key) },
                  enabled = !isLockedOut,
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier.size(68.dp).testTag("pin_key_$key"),
                ) {
                  Box(contentAlignment = Alignment.Center) { Text(key, fontSize = 26.sp, fontWeight = FontWeight.SemiBold) }
                }
              }
            }
          }
        }
        if (mode == PinMode.UNLOCK) {
          TextButton(onClick = { showForgotDialog = true }) { Text("Esqueci o PIN") }
        }
      }
    }
  }

  if (showForgotDialog) {
    AlertDialog(
      onDismissRequest = { showForgotDialog = false },
      title = { Text("Esqueceu o PIN?", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "Por segurança, o PIN não pode ser recuperado. Para definir um novo, a sessão é terminada e os dados guardados " +
            "neste dispositivo são apagados. Se usa uma conta, os dados sincronizados voltam a ser descarregados quando iniciar sessão. " +
            "Dados criados sem conta e nunca sincronizados serão perdidos.",
        )
      },
      confirmButton = {
        TextButton(onClick = { showForgotDialog = false; onForgotPin() }) { Text("Apagar e reiniciar", color = EmergencyRedText) }
      },
      dismissButton = { TextButton(onClick = { showForgotDialog = false }) { Text("Cancelar") } },
    )
  }
}
