package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BrazilMasks
import com.example.data.model.ProponentData
import com.example.data.remote.ViaCepService
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch

@Composable
fun ProponentCardEditor(
    heading: String,
    headerBg: Color,
    headerTextColor: Color,
    proponent: ProponentData,
    onChange: (ProponentData) -> Unit,
    onCepFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var isLookingUpCep by remember { mutableStateOf(false) }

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
                        onValueChange = { onChange(proponent.copy(cpf = BrazilMasks.maskCpf(it))) },
                        label = { Text("CPF") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                        onValueChange = { onChange(proponent.copy(phone = BrazilMasks.maskPhone(it))) },
                        label = { Text("Telefone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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
                        onValueChange = { onChange(proponent.copy(birthDate = BrazilMasks.maskDate(it))) },
                        label = { Text("Data nasc.") },
                        placeholder = { Text("dd/mm/aaaa") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.95f)
                    )
                    OutlinedTextField(
                        value = proponent.maritalStatus,
                        onValueChange = { onChange(proponent.copy(maritalStatus = it)) },
                        label = { Text("Estado civil") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = proponent.profession,
                        onValueChange = { onChange(proponent.copy(profession = it)) },
                        label = { Text("Profissão") },
                        singleLine = true,
                        modifier = Modifier.weight(1.05f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = proponent.zipCode,
                        onValueChange = { onChange(proponent.copy(zipCode = BrazilMasks.maskCep(it))) },
                        label = { Text("CEP") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    isLookingUpCep = true
                                    scope.launch {
                                        ViaCepService.lookup(proponent.zipCode)
                                            .onSuccess { res ->
                                                onChange(
                                                    proponent.copy(
                                                        zipCode = res.zipCode,
                                                        address = res.street.ifBlank { proponent.address },
                                                        neighborhood = res.neighborhood.ifBlank { proponent.neighborhood },
                                                        cityState = listOfNotNull(
                                                            res.city.takeIf { it.isNotBlank() },
                                                            res.state.takeIf { it.isNotBlank() }
                                                        ).joinToString(" / ")
                                                    )
                                                )
                                                onCepFeedback("Endereço preenchido pelo ViaCEP!")
                                            }
                                            .onFailure { err ->
                                                onCepFeedback(err.message ?: "CEP não encontrado.")
                                            }
                                        isLookingUpCep = false
                                    }
                                },
                                enabled = !isLookingUpCep
                            ) {
                                if (isLookingUpCep) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Outlined.Search, contentDescription = "Buscar CEP")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1.05f)
                    )
                    OutlinedTextField(
                        value = proponent.address,
                        onValueChange = { onChange(proponent.copy(address = it)) },
                        label = { Text("Endereço") },
                        singleLine = true,
                        modifier = Modifier.weight(1.35f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proponent.numberComplement,
                        onValueChange = { onChange(proponent.copy(numberComplement = it)) },
                        label = { Text("Nº / Compl.") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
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
                }
            }
        }
    }
}
