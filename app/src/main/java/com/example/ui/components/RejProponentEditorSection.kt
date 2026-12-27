package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BrazilMasks
import com.example.data.model.BuyerProfile
import com.example.data.remote.ViaCepService
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch

private val REGIME_OPTIONS = listOf("Com. Parcial", "Com. Total", "Separação Total", "Outros")
private val MARITAL_OPTIONS_REJ = listOf(
    "Solteiro(a)", "Casado(a)", "União Estável", "Divorciado(a)", "Separado(a)", "Viúvo(a)"
)
private val RESIDENCE_OPTIONS_REJ = listOf("Própria", "Financiada", "Alugada", "Com os pais")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RejProponentEditorSection(
    prefixTag: String,
    buyer: BuyerProfile,
    onChange: (BuyerProfile) -> Unit,
    isRequiredName: Boolean = false,
    validationError: String? = null,
    onCepFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var isLookingUpHomeCep by remember { mutableStateOf(false) }
    var isLookingUpWorkCep by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader("Dados Pessoais")
        OutlinedTextField(
            value = buyer.fullName,
            onValueChange = { onChange(buyer.copy(fullName = it)) },
            label = { Text(if (isRequiredName) "Nome completo *" else "Nome completo") },
            isError = validationError != null,
            supportingText = validationError?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("${prefixTag}_name_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.cpf,
                onValueChange = { onChange(buyer.copy(cpf = BrazilMasks.maskCpfOrCnpj(it))) },
                label = { Text("CPF") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1.15f).testTag("${prefixTag}_cpf_input")
            )
            OutlinedTextField(
                value = buyer.rg,
                onValueChange = { onChange(buyer.copy(rg = it)) },
                label = { Text("RG") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Text("Sexo", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("M" to "Masculino (M)", "F" to "Feminino (F)").forEach { (code, label) ->
                val selected = buyer.gender.equals(code, true) ||
                    (code == "M" && buyer.gender.equals("Masculino", true)) ||
                    (code == "F" && buyer.gender.equals("Feminino", true))
                FilterChip(
                    selected = selected,
                    onClick = { onChange(buyer.copy(gender = code)) },
                    label = { Text(label) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.nationality,
                onValueChange = { onChange(buyer.copy(nationality = it)) },
                label = { Text("Nacionalidade") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.birthplace,
                onValueChange = { onChange(buyer.copy(birthplace = it)) },
                label = { Text("Natural de") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.birthDate,
                onValueChange = { onChange(buyer.copy(birthDate = BrazilMasks.maskDate(it))) },
                label = { Text("Nascimento") },
                placeholder = { Text("dd/mm/aaaa") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.dependents,
                onValueChange = { onChange(buyer.copy(dependents = it.filter(Char::isDigit).take(2))) },
                label = { Text("Nº filhos") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.75f)
            )
        }
        OutlinedTextField(
            value = buyer.motherName,
            onValueChange = { onChange(buyer.copy(motherName = it)) },
            label = { Text("Nome da mãe") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("Estado Civil", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MARITAL_OPTIONS_REJ.forEach { opt ->
                FilterChip(
                    selected = buyer.maritalStatus.equals(opt, ignoreCase = true),
                    onClick = { onChange(buyer.copy(maritalStatus = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        Text("Regime de Bens", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            REGIME_OPTIONS.forEach { opt ->
                FilterChip(
                    selected = buyer.propertyRegime.equals(opt, ignoreCase = true),
                    onClick = { onChange(buyer.copy(propertyRegime = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        OutlinedTextField(
            value = buyer.education,
            onValueChange = { onChange(buyer.copy(education = it)) },
            label = { Text("Grau de escolaridade") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Contatos & Redes Sociais")
        OutlinedTextField(
            value = buyer.email,
            onValueChange = { onChange(buyer.copy(email = it)) },
            label = { Text("E-mail (principal)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = buyer.secondaryEmail,
            onValueChange = { onChange(buyer.copy(secondaryEmail = it)) },
            label = { Text("E-mail (secundário)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.homePhone,
                onValueChange = { onChange(buyer.copy(homePhone = BrazilMasks.maskPhone(it))) },
                label = { Text("Tel. residencial") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.mobilePhone,
                onValueChange = { onChange(buyer.copy(mobilePhone = BrazilMasks.maskPhone(it))) },
                label = { Text("Celular") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = buyer.recadoPhone,
            onValueChange = { onChange(buyer.copy(recadoPhone = BrazilMasks.maskPhone(it))) },
            label = { Text("Telefone para recado") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.facebook,
                onValueChange = { onChange(buyer.copy(facebook = it)) },
                label = { Text("Facebook") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.instagram,
                onValueChange = { onChange(buyer.copy(instagram = it)) },
                label = { Text("Instagram") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        SectionHeader("Endereço Residencial")
        Text("Residência", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RESIDENCE_OPTIONS_REJ.forEach { opt ->
                FilterChip(
                    selected = buyer.residenceType.equals(opt, ignoreCase = true),
                    onClick = { onChange(buyer.copy(residenceType = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.zipCode,
                onValueChange = { onChange(buyer.copy(zipCode = BrazilMasks.maskCep(it))) },
                label = { Text("CEP") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            isLookingUpHomeCep = true
                            scope.launch {
                                ViaCepService.lookup(buyer.zipCode)
                                    .onSuccess { res ->
                                        onChange(
                                            buyer.copy(
                                                zipCode = res.zipCode,
                                                address = res.street.ifBlank { buyer.address },
                                                neighborhood = res.neighborhood.ifBlank { buyer.neighborhood },
                                                city = res.city.ifBlank { buyer.city },
                                                state = res.state.ifBlank { buyer.state }
                                            )
                                        )
                                        onCepFeedback("Endereço residencial preenchido via CEP!")
                                    }
                                    .onFailure { err -> onCepFeedback(err.message ?: "CEP não encontrado.") }
                                isLookingUpHomeCep = false
                            }
                        },
                        enabled = !isLookingUpHomeCep
                    ) {
                        if (isLookingUpHomeCep) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.Search, contentDescription = "Buscar CEP residencial")
                    }
                },
                singleLine = true,
                modifier = Modifier.weight(1.1f)
            )
            OutlinedTextField(
                value = buyer.residingSince,
                onValueChange = { onChange(buyer.copy(residingSince = it)) },
                label = { Text("Tempo de residência") },
                placeholder = { Text("Ex.: 5 anos") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.address,
                onValueChange = { onChange(buyer.copy(address = it)) },
                label = { Text("Endereço residencial") },
                singleLine = true,
                modifier = Modifier.weight(1.6f)
            )
            OutlinedTextField(
                value = buyer.complement,
                onValueChange = { onChange(buyer.copy(complement = it)) },
                label = { Text("Complemento") },
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.neighborhood,
                onValueChange = { onChange(buyer.copy(neighborhood = it)) },
                label = { Text("Bairro") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.city,
                onValueChange = { onChange(buyer.copy(city = it)) },
                label = { Text("Município") },
                singleLine = true,
                modifier = Modifier.weight(1.1f)
            )
            OutlinedTextField(
                value = buyer.state,
                onValueChange = { onChange(buyer.copy(state = it.uppercase().take(2))) },
                label = { Text("UF") },
                singleLine = true,
                modifier = Modifier.weight(0.55f)
            )
        }

        SectionHeader("Dados Profissionais e Renda")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.profession,
                onValueChange = { onChange(buyer.copy(profession = it)) },
                label = { Text("Profissão") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.companyName,
                onValueChange = { onChange(buyer.copy(companyName = it)) },
                label = { Text("Empresa onde trabalha") },
                singleLine = true,
                modifier = Modifier.weight(1.2f)
            )
        }
        Text("É proprietário da mesma?", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Sim", "Não").forEach { opt ->
                FilterChip(
                    selected = buyer.isCompanyOwner.equals(opt, ignoreCase = true),
                    onClick = { onChange(buyer.copy(isCompanyOwner = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        OutlinedTextField(
            value = buyer.workAddress,
            onValueChange = { onChange(buyer.copy(workAddress = it)) },
            label = { Text("Endereço comercial") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.workZipCode,
                onValueChange = { onChange(buyer.copy(workZipCode = BrazilMasks.maskCep(it))) },
                label = { Text("CEP com.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            isLookingUpWorkCep = true
                            scope.launch {
                                ViaCepService.lookup(buyer.workZipCode)
                                    .onSuccess { res ->
                                        onChange(
                                            buyer.copy(
                                                workZipCode = res.zipCode,
                                                workAddress = res.street.ifBlank { buyer.workAddress },
                                                workCity = res.city.ifBlank { buyer.workCity },
                                                workState = res.state.ifBlank { buyer.workState }
                                            )
                                        )
                                        onCepFeedback("Endereço comercial preenchido via CEP!")
                                    }
                                    .onFailure { err -> onCepFeedback(err.message ?: "CEP não encontrado.") }
                                isLookingUpWorkCep = false
                            }
                        },
                        enabled = !isLookingUpWorkCep
                    ) {
                        if (isLookingUpWorkCep) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.Search, contentDescription = "Buscar CEP comercial")
                    }
                },
                singleLine = true,
                modifier = Modifier.weight(1.05f)
            )
            OutlinedTextField(
                value = buyer.workCity,
                onValueChange = { onChange(buyer.copy(workCity = it)) },
                label = { Text("Município") },
                singleLine = true,
                modifier = Modifier.weight(1.1f)
            )
            OutlinedTextField(
                value = buyer.workState,
                onValueChange = { onChange(buyer.copy(workState = it.uppercase().take(2))) },
                label = { Text("UF") },
                singleLine = true,
                modifier = Modifier.weight(0.55f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.jobTitle,
                onValueChange = { onChange(buyer.copy(jobTitle = it)) },
                label = { Text("Cargo atual") },
                singleLine = true,
                modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
                value = buyer.serviceTime,
                onValueChange = { onChange(buyer.copy(serviceTime = it)) },
                label = { Text("Tempo de serviço") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.workPhone,
                onValueChange = { onChange(buyer.copy(workPhone = BrazilMasks.maskPhone(it))) },
                label = { Text("Tel. comercial") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.formalGrossIncome,
                onValueChange = { onChange(buyer.copy(formalGrossIncome = it)) },
                label = { Text("Salário (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.admissionDate,
                onValueChange = { onChange(buyer.copy(admissionDate = BrazilMasks.maskDate(it))) },
                label = { Text("Admissão") },
                placeholder = { Text("dd/mm/aaaa") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.otherIncomeValue,
                onValueChange = { onChange(buyer.copy(otherIncomeValue = it)) },
                label = { Text("Outras rendas (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(0.95f)
            )
            OutlinedTextField(
                value = buyer.otherIncomeSource,
                onValueChange = { onChange(buyer.copy(otherIncomeSource = it)) },
                label = { Text("Origem das outras rendas") },
                singleLine = true,
                modifier = Modifier.weight(1.25f)
            )
        }
        OutlinedTextField(
            value = buyer.otherIncomeConfirmation,
            onValueChange = { onChange(buyer.copy(otherIncomeConfirmation = it)) },
            label = { Text("Dados para confirmação outras rendas") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
