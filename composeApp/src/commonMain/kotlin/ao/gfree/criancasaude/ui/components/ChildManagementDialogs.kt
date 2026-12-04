package ao.gfree.criancasaude.ui.components

import ao.gfree.criancasaude.platform.*
import ao.gfree.criancasaude.core.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ao.gfree.criancasaude.domain.Child
import ao.gfree.criancasaude.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditChildDialog(
  child: Child,
  onDismiss: () -> Unit,
  onSave: (Child) -> Unit
) {
  var fullName by remember { mutableStateOf(child.fullName) }
  var birthDate by remember { mutableStateOf(child.birthDate) }
  var gender by remember { mutableStateOf(child.gender) }
  var bloodType by remember { mutableStateOf(child.bloodType) }
  var allergies by remember { mutableStateOf(child.allergies) }
  var chronicConditions by remember { mutableStateOf(child.chronicConditions) }
  var emergencyName by remember { mutableStateOf(child.emergencyContactName) }
  var emergencyPhone by remember { mutableStateOf(child.emergencyContactPhone) }
  var secondaryName by remember { mutableStateOf(child.secondaryContactName) }
  var secondaryPhone by remember { mutableStateOf(child.secondaryContactPhone) }
  var healthCenter by remember { mutableStateOf(child.healthCenter) }

  val bloodTypes = listOf("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Edit, contentDescription = null, tint = Teal700)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Editar Dados da Criança",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it },
          label = { Text("Nome Completo") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
          value = birthDate,
          onValueChange = { birthDate = it },
          label = { Text("Data de Nascimento (AAAA-MM-DD)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        Text("Género:", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = gender == "M",
            onClick = { gender = "M" },
            label = { Text("Masculino (M)") }
          )
          FilterChip(
            selected = gender == "F",
            onClick = { gender = "F" },
            label = { Text("Feminino (F)") }
          )
        }

        Text("Grupo Sanguíneo:", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          bloodTypes.take(4).forEach { bt ->
            FilterChip(
              selected = bloodType == bt,
              onClick = { bloodType = bt },
              label = { Text(bt, fontSize = 11.sp) }
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          bloodTypes.drop(4).forEach { bt ->
            FilterChip(
              selected = bloodType == bt,
              onClick = { bloodType = bt },
              label = { Text(bt, fontSize = 11.sp) }
            )
          }
        }

        OutlinedTextField(
          value = healthCenter,
          onValueChange = { healthCenter = it },
          label = { Text("Unidade de Saúde de Referência") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
          value = allergies,
          onValueChange = { allergies = it },
          label = { Text("Alergias / Cuidados Médicos") },
          placeholder = { Text("Ex: Penicilina, Amoxicilina, Nenhuma") },
          modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
          value = chronicConditions,
          onValueChange = { chronicConditions = it },
          label = { Text("Condições Crónicas (Opcional)") },
          placeholder = { Text("Ex: Asma, Nenhuma") },
          modifier = Modifier.fillMaxWidth()
        )

        Text("Contactos de Emergência:", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Teal800))
        OutlinedTextField(
          value = emergencyName,
          onValueChange = { emergencyName = it },
          label = { Text("Nome do Contacto Principal (Mãe/Tutor)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
          value = emergencyPhone,
          onValueChange = { emergencyPhone = it },
          label = { Text("Telefone Principal") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
          value = secondaryName,
          onValueChange = { secondaryName = it },
          label = { Text("Contacto Secundário (Pai/Familiar)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
          value = secondaryPhone,
          onValueChange = { secondaryPhone = it },
          label = { Text("Telefone Secundário") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (fullName.isNotBlank()) {
            val updated = child.copy(
              fullName = fullName.trim(),
              birthDate = birthDate.trim(),
              gender = gender,
              bloodType = bloodType,
              allergies = allergies.ifBlank { "Nenhuma alergia conhecida" },
              chronicConditions = chronicConditions.ifBlank { "Nenhuma" },
              emergencyContactName = emergencyName,
              emergencyContactPhone = emergencyPhone,
              secondaryContactName = secondaryName,
              secondaryContactPhone = secondaryPhone,
              healthCenter = healthCenter
            )
            onSave(updated)
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = Teal700)
      ) {
        Text("Guardar Alterações")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancelar")
      }
    }
  )
}

@Composable
fun DeleteChildDialog(
  child: Child,
  allChildrenCount: Int,
  onDismiss: () -> Unit,
  onConfirmDelete: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Default.DeleteForever,
        contentDescription = null,
        tint = EmergencyRed,
        modifier = Modifier.size(36.dp)
      )
    },
    title = {
      Text(
        text = "Eliminar Registo da Criança?",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = EmergencyRedText
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Tem a certeza de que deseja eliminar o perfil de ${child.fullName}?",
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
        )
        Text(
          text = "Esta ação é irreversível. Todos os registos clínicos, histórico de vacinas, medições antropométricas e notas no diário serão permanentemente removidos deste dispositivo e da sua conta na nuvem.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (allChildrenCount <= 1) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Amber100,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Aviso: Esta é a única criança registada na caderneta. Se eliminar, o aplicativo redefinirá os dados padrão.",
              style = MaterialTheme.typography.labelSmall.copy(color = Amber700, fontWeight = FontWeight.Bold),
              modifier = Modifier.padding(8.dp)
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmDelete,
        colors = ButtonDefaults.buttonColors(
          containerColor = EmergencyRed,
          contentColor = Color.White
        )
      ) {
        Text("Eliminar Definitivamente")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancelar")
      }
    }
  )
}
