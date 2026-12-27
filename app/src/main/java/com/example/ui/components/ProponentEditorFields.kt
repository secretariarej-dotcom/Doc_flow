package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ProponentData
import com.example.ui.theme.JetBrainsMono

@Composable
fun ProponentCardEditor(
    heading: String,
    headerBg: Color,
    headerTextColor: Color,
    proponent: ProponentData,
    onChange: (ProponentData) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Surface(color = headerBg, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = heading,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = headerTextColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = proponent.fullName,
                    onValueChange = { onChange(proponent.copy(fullName = it)) },
                    label = { Text("Nome completo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proponent.cpf,
                        onValueChange = { onChange(proponent.copy(cpf = it)) },
                        label = { Text("CPF") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = proponent.rgIssuer,
                        onValueChange = { onChange(proponent.copy(rgIssuer = it)) },
                        label = { Text("RG / Órgão") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proponent.phone,
                        onValueChange = { onChange(proponent.copy(phone = it)) },
                        label = { Text("Telefone") },
                        singleLine = true,
                        modifier = Modifier.weight(0.95f)
                    )
                    OutlinedTextField(
                        value = proponent.email,
                        onValueChange = { onChange(proponent.copy(email = it)) },
                        label = { Text("E-mail") },
                        singleLine = true,
                        modifier = Modifier.weight(1.25f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proponent.birthDate,
                        onValueChange = { onChange(proponent.copy(birthDate = it)) },
                        label = { Text("Data nasc.") },
                        placeholder = { Text("dd/mm/aa") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = proponent.maritalStatus,
                        onValueChange = { onChange(proponent.copy(maritalStatus = it)) },
                        label = { Text("Estado civil") },
                        singleLine = true,
                        modifier = Modifier.weight(1.05f)
                    )
                    OutlinedTextField(
                        value = proponent.profession,
                        onValueChange = { onChange(proponent.copy(profession = it)) },
                        label = { Text("Profissão") },
                        singleLine = true,
                        modifier = Modifier.weight(1.05f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proponent.address,
                        onValueChange = { onChange(proponent.copy(address = it)) },
                        label = { Text("Endereço") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = proponent.numberComplement,
                        onValueChange = { onChange(proponent.copy(numberComplement = it)) },
                        label = { Text("Nº / Compl.") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proponent.neighborhood,
                        onValueChange = { onChange(proponent.copy(neighborhood = it)) },
                        label = { Text("Bairro") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = proponent.cityState,
                        onValueChange = { onChange(proponent.copy(cityState = it)) },
                        label = { Text("Cidade / UF") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                    OutlinedTextField(
                        value = proponent.zipCode,
                        onValueChange = { onChange(proponent.copy(zipCode = it)) },
                        label = { Text("CEP") },
                        singleLine = true,
                        modifier = Modifier.weight(0.85f)
                    )
                }
            }
        }
    }
}
