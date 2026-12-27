package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BrazilMasks
import com.example.data.model.AssetItem
import com.example.data.model.BankAccountItem
import com.example.data.model.BuyerProfile
import com.example.data.model.CreditCardItem
import com.example.data.model.FinancialCommitment
import com.example.data.model.InvestmentItem
import com.example.data.remote.ViaCepService
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.launch

private val MARITAL_OPTIONS = listOf(
    "Solteiro(a)",
    "Casado(a) (separação total)",
    "Casado(a) (comunhão parcial)",
    "Casado(a) (comunhão universal)",
    "Separado(a) judicialmente",
    "Divorciado(a)",
    "Viúvo(a)"
)

private val RESIDENCE_OPTIONS = listOf(
    "Alugada",
    "Própria Quitada",
    "Própria Financiada",
    "Mora Com Parentes"
)

private val INFORMAL_DOC_OPTIONS = listOf(
    "Extrato Bancário",
    "Contrato de Prestação de Serviços",
    "Declaração Cooperativa/Sindicato/Associação"
)

private val COMMITMENT_TYPES = listOf("Empréstimo", "Financiamento", "Crediário", "Consórcio")
private val REAL_ESTATE_TYPES = listOf("Apartamento", "Casa", "Terreno")
private val VEHICLE_TYPES = listOf("Automóvel", "Caminhão", "Motocicleta")
private val INVESTMENT_TYPES = listOf("Poupança", "Fundos", "Previdência Privada")
private val TERM_OPTIONS = listOf("240 meses", "300 meses", "360 meses", "420 meses", "Outro")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuyerProfileEditorSection(
    prefixTag: String,
    buyer: BuyerProfile,
    onChange: (BuyerProfile) -> Unit,
    isRequiredName: Boolean = false,
    validationError: String? = null,
    onCepFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var isLookingUpCep by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader("Dados Pessoais")
        OutlinedTextField(
            value = buyer.fullName,
            onValueChange = { onChange(buyer.copy(fullName = it)) },
            label = { Text(if (isRequiredName) "Nome Completo *" else "Nome Completo") },
            isError = validationError != null,
            supportingText = validationError?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("${prefixTag}_name_input")
        )
        OutlinedTextField(
            value = buyer.fatherName,
            onValueChange = { onChange(buyer.copy(fatherName = it)) },
            label = { Text("Filiação — Nome do pai") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = buyer.motherName,
            onValueChange = { onChange(buyer.copy(motherName = it)) },
            label = { Text("Filiação — Nome da mãe") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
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
                label = { Text("Naturalidade") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.education,
                onValueChange = { onChange(buyer.copy(education = it)) },
                label = { Text("Escolaridade") },
                singleLine = true,
                modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
                value = buyer.birthDate,
                onValueChange = { onChange(buyer.copy(birthDate = BrazilMasks.maskDate(it))) },
                label = { Text("Nascimento") },
                placeholder = { Text("dd/mm/aaaa") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Text("Sexo", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Masculino", "Feminino").forEach { opt ->
                FilterChip(
                    selected = buyer.gender.equals(opt, ignoreCase = true),
                    onClick = { onChange(buyer.copy(gender = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.dependents,
                onValueChange = { onChange(buyer.copy(dependents = it)) },
                label = { Text("Nº dependentes") },
                singleLine = true,
                modifier = Modifier.weight(0.75f)
            )
            OutlinedTextField(
                value = buyer.profession,
                onValueChange = { onChange(buyer.copy(profession = it)) },
                label = { Text("Profissão") },
                singleLine = true,
                modifier = Modifier.weight(1.45f)
            )
        }
        Text("Estado Civil", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MARITAL_OPTIONS.forEach { opt ->
                FilterChip(
                    selected = buyer.maritalStatus.equals(opt, ignoreCase = true),
                    onClick = { onChange(buyer.copy(maritalStatus = opt)) },
                    label = { Text(opt) }
                )
            }
        }

        SectionHeader("Documentação")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.cpf,
                onValueChange = { onChange(buyer.copy(cpf = BrazilMasks.maskCpf(it))) },
                label = { Text("CPF") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
                value = buyer.rg,
                onValueChange = { onChange(buyer.copy(rg = it)) },
                label = { Text("RG") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.rgIssuer,
                onValueChange = { onChange(buyer.copy(rgIssuer = it)) },
                label = { Text("Órgão expedidor") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.rgIssueDate,
                onValueChange = { onChange(buyer.copy(rgIssueDate = BrazilMasks.maskDate(it))) },
                label = { Text("Data emissão") },
                placeholder = { Text("dd/mm/aaaa") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = buyer.notaryOffice,
            onValueChange = { onChange(buyer.copy(notaryOffice = it)) },
            label = { Text("Cartório que possui firma") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Dados Residenciais")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.address,
                onValueChange = { onChange(buyer.copy(address = it)) },
                label = { Text("Endereço") },
                singleLine = true,
                modifier = Modifier.weight(1.8f)
            )
            OutlinedTextField(
                value = buyer.number,
                onValueChange = { onChange(buyer.copy(number = it)) },
                label = { Text("Nº") },
                singleLine = true,
                modifier = Modifier.weight(0.6f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.complement,
                onValueChange = { onChange(buyer.copy(complement = it)) },
                label = { Text("Complemento") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.neighborhood,
                onValueChange = { onChange(buyer.copy(neighborhood = it)) },
                label = { Text("Bairro") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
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
                            isLookingUpCep = true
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
                        if (isLookingUpCep) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.Search, contentDescription = "Buscar CEP")
                    }
                },
                singleLine = true,
                modifier = Modifier.weight(1.1f)
            )
            OutlinedTextField(
                value = buyer.city,
                onValueChange = { onChange(buyer.copy(city = it)) },
                label = { Text("Cidade") },
                singleLine = true,
                modifier = Modifier.weight(1.15f)
            )
            OutlinedTextField(
                value = buyer.state,
                onValueChange = { onChange(buyer.copy(state = it.uppercase().take(2))) },
                label = { Text("UF") },
                singleLine = true,
                modifier = Modifier.weight(0.55f)
            )
        }
        OutlinedTextField(
            value = buyer.residingSince,
            onValueChange = { onChange(buyer.copy(residingSince = it)) },
            label = { Text("Reside desde") },
            placeholder = { Text("mm/aaaa") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("Tipo de Residência", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RESIDENCE_OPTIONS.forEach { opt ->
                FilterChip(
                    selected = buyer.residenceType.equals(opt, ignoreCase = true),
                    onClick = { onChange(buyer.copy(residenceType = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.homePhone,
                onValueChange = { onChange(buyer.copy(homePhone = BrazilMasks.maskPhone(it))) },
                label = { Text("Tel. Residencial") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.mobilePhone,
                onValueChange = { onChange(buyer.copy(mobilePhone = BrazilMasks.maskPhone(it))) },
                label = { Text("Tel. Celular") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = buyer.email,
            onValueChange = { onChange(buyer.copy(email = it)) },
            label = { Text("E-mail") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Dados Profissionais — Renda Formal")
        OutlinedTextField(
            value = buyer.companyName,
            onValueChange = { onChange(buyer.copy(companyName = it)) },
            label = { Text("Nome da empresa") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.companyCnpj,
                onValueChange = { onChange(buyer.copy(companyCnpj = BrazilMasks.maskCnpj(it))) },
                label = { Text("CNPJ") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1.2f)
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
                value = buyer.jobTitle,
                onValueChange = { onChange(buyer.copy(jobTitle = it)) },
                label = { Text("Cargo") },
                singleLine = true,
                modifier = Modifier.weight(1.1f)
            )
            OutlinedTextField(
                value = buyer.workPhone,
                onValueChange = { onChange(buyer.copy(workPhone = BrazilMasks.maskPhone(it))) },
                label = { Text("Tel. Comercial") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.workAddress,
                onValueChange = { onChange(buyer.copy(workAddress = it)) },
                label = { Text("Endereço comercial") },
                singleLine = true,
                modifier = Modifier.weight(1.7f)
            )
            OutlinedTextField(
                value = buyer.workNumber,
                onValueChange = { onChange(buyer.copy(workNumber = it)) },
                label = { Text("Nº") },
                singleLine = true,
                modifier = Modifier.weight(0.6f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.workNeighborhood,
                onValueChange = { onChange(buyer.copy(workNeighborhood = it)) },
                label = { Text("Bairro") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.workCity,
                onValueChange = { onChange(buyer.copy(workCity = it)) },
                label = { Text("Cidade") },
                singleLine = true,
                modifier = Modifier.weight(1f)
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
                value = buyer.formalGrossIncome,
                onValueChange = { onChange(buyer.copy(formalGrossIncome = it)) },
                label = { Text("Valor bruto (R$)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.formalProofDoc,
                onValueChange = { onChange(buyer.copy(formalProofDoc = it)) },
                label = { Text("Comprovante") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        SectionHeader("Dados Profissionais — Renda Informal")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.informalActivityName,
                onValueChange = { onChange(buyer.copy(informalActivityName = it)) },
                label = { Text("Nome da atividade") },
                singleLine = true,
                modifier = Modifier.weight(1.1f)
            )
            OutlinedTextField(
                value = buyer.informalLocation,
                onValueChange = { onChange(buyer.copy(informalLocation = it)) },
                label = { Text("Local") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.informalStartDate,
                onValueChange = { onChange(buyer.copy(informalStartDate = BrazilMasks.maskDate(it))) },
                label = { Text("Início") },
                placeholder = { Text("dd/mm/aaaa") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = buyer.informalGrossIncome,
                onValueChange = { onChange(buyer.copy(informalGrossIncome = it)) },
                label = { Text("Valor bruto (R$)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Text("Comprovantes (renda informal)", style = MaterialTheme.typography.labelLarge)
        INFORMAL_DOC_OPTIONS.forEach { doc ->
            val checked = buyer.informalProofDocs.contains(doc)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { isChecked ->
                        val next = if (isChecked) (buyer.informalProofDocs + doc).distinct()
                        else buyer.informalProofDocs.filterNot { it == doc }
                        onChange(buyer.copy(informalProofDocs = next))
                    }
                )
                Text(doc, style = MaterialTheme.typography.bodyMedium)
            }
        }

        SectionHeader("Empréstimos e Financiamentos")
        SwitchRow("Possui compromissos financeiros?", buyer.hasCommitments) { enabled ->
            val list = if (enabled && buyer.commitments.isEmpty()) listOf(FinancialCommitment(type = "Empréstimo")) else buyer.commitments
            onChange(buyer.copy(hasCommitments = enabled, commitments = list))
        }
        if (buyer.hasCommitments) {
            buyer.commitments.forEachIndexed { idx, item ->
                SubCard(
                    title = "Compromisso #${idx + 1}",
                    onRemove = {
                        val next = buyer.commitments.toMutableList().apply { removeAt(idx) }
                        onChange(buyer.copy(commitments = next))
                    }
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        COMMITMENT_TYPES.forEach { type ->
                            FilterChip(
                                selected = item.type == type,
                                onClick = {
                                    val next = buyer.commitments.toMutableList()
                                    next[idx] = item.copy(type = type)
                                    onChange(buyer.copy(commitments = next))
                                },
                                label = { Text(type) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = item.creditor,
                            onValueChange = { v ->
                                val next = buyer.commitments.toMutableList()
                                next[idx] = item.copy(creditor = v)
                                onChange(buyer.copy(commitments = next))
                            },
                            label = { Text("Credora") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = item.value,
                            onValueChange = { v ->
                                val next = buyer.commitments.toMutableList()
                                next[idx] = item.copy(value = v)
                                onChange(buyer.copy(commitments = next))
                            },
                            label = { Text("Valor (R$)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = item.installment,
                            onValueChange = { v ->
                                val next = buyer.commitments.toMutableList()
                                next[idx] = item.copy(installment = v)
                                onChange(buyer.copy(commitments = next))
                            },
                            label = { Text("Parcela") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = item.remainingInstallments,
                            onValueChange = { v ->
                                val next = buyer.commitments.toMutableList()
                                next[idx] = item.copy(remainingInstallments = v)
                                onChange(buyer.copy(commitments = next))
                            },
                            label = { Text("Qtd. restante") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            if (buyer.commitments.size < 3) {
                AddMiniButton("Adicionar compromisso") {
                    onChange(buyer.copy(commitments = buyer.commitments + FinancialCommitment(type = "Empréstimo")))
                }
            }
        }

        SectionHeader("Informações Patrimoniais")
        SwitchRow("Possui imóvel?", buyer.hasRealEstate) { enabled ->
            val list = if (enabled && buyer.realEstates.isEmpty()) listOf(AssetItem(assetType = "Apartamento")) else buyer.realEstates
            onChange(buyer.copy(hasRealEstate = enabled, realEstates = list))
        }
        if (buyer.hasRealEstate) {
            AssetListEditor(
                items = buyer.realEstates,
                titlePrefix = "Imóvel",
                typeOptions = REAL_ESTATE_TYPES,
                showCity = true,
                maxCount = 2,
                onChange = { onChange(buyer.copy(realEstates = it)) }
            )
        }

        SwitchRow("Possui veículo?", buyer.hasVehicle) { enabled ->
            val list = if (enabled && buyer.vehicles.isEmpty()) listOf(AssetItem(assetType = "Automóvel")) else buyer.vehicles
            onChange(buyer.copy(hasVehicle = enabled, vehicles = list))
        }
        if (buyer.hasVehicle) {
            AssetListEditor(
                items = buyer.vehicles,
                titlePrefix = "Veículo",
                typeOptions = VEHICLE_TYPES,
                showCity = false,
                maxCount = 2,
                onChange = { onChange(buyer.copy(vehicles = it)) }
            )
        }

        SectionHeader("Informações Financeiras")
        SwitchRow("Possui conta corrente?", buyer.hasCheckingAccount) { enabled ->
            val list = if (enabled && buyer.checkingAccounts.isEmpty()) listOf(BankAccountItem()) else buyer.checkingAccounts
            onChange(buyer.copy(hasCheckingAccount = enabled, checkingAccounts = list))
        }
        if (buyer.hasCheckingAccount) {
            buyer.checkingAccounts.forEachIndexed { idx, acc ->
                SubCard(
                    title = "Conta #${idx + 1}",
                    onRemove = {
                        onChange(buyer.copy(checkingAccounts = buyer.checkingAccounts.toMutableList().apply { removeAt(idx) }))
                    }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = acc.bank,
                            onValueChange = { v ->
                                val next = buyer.checkingAccounts.toMutableList()
                                next[idx] = acc.copy(bank = v)
                                onChange(buyer.copy(checkingAccounts = next))
                            },
                            label = { Text("Banco") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = acc.limitValue,
                            onValueChange = { v ->
                                val next = buyer.checkingAccounts.toMutableList()
                                next[idx] = acc.copy(limitValue = v)
                                onChange(buyer.copy(checkingAccounts = next))
                            },
                            label = { Text("Limite (R$)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Comum", "Especial").forEach { t ->
                            FilterChip(
                                selected = acc.accountType == t,
                                onClick = {
                                    val next = buyer.checkingAccounts.toMutableList()
                                    next[idx] = acc.copy(accountType = t)
                                    onChange(buyer.copy(checkingAccounts = next))
                                },
                                label = { Text(t) }
                            )
                        }
                    }
                }
            }
            if (buyer.checkingAccounts.size < 2) {
                AddMiniButton("Adicionar conta") {
                    onChange(buyer.copy(checkingAccounts = buyer.checkingAccounts + BankAccountItem()))
                }
            }
        }

        SwitchRow("Possui investimentos?", buyer.hasInvestments) { enabled ->
            val list = if (enabled && buyer.investments.isEmpty()) listOf(InvestmentItem()) else buyer.investments
            onChange(buyer.copy(hasInvestments = enabled, investments = list))
        }
        if (buyer.hasInvestments) {
            buyer.investments.forEachIndexed { idx, inv ->
                SubCard(
                    title = "Investimento #${idx + 1}",
                    onRemove = {
                        onChange(buyer.copy(investments = buyer.investments.toMutableList().apply { removeAt(idx) }))
                    }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = inv.bank,
                            onValueChange = { v ->
                                val next = buyer.investments.toMutableList()
                                next[idx] = inv.copy(bank = v)
                                onChange(buyer.copy(investments = next))
                            },
                            label = { Text("Banco") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = inv.value,
                            onValueChange = { v ->
                                val next = buyer.investments.toMutableList()
                                next[idx] = inv.copy(value = v)
                                onChange(buyer.copy(investments = next))
                            },
                            label = { Text("Valor (R$)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        INVESTMENT_TYPES.forEach { t ->
                            FilterChip(
                                selected = inv.investmentType == t,
                                onClick = {
                                    val next = buyer.investments.toMutableList()
                                    next[idx] = inv.copy(investmentType = t)
                                    onChange(buyer.copy(investments = next))
                                },
                                label = { Text(t) }
                            )
                        }
                    }
                }
            }
            if (buyer.investments.size < 3) {
                AddMiniButton("Adicionar investimento") {
                    onChange(buyer.copy(investments = buyer.investments + InvestmentItem()))
                }
            }
        }

        SwitchRow("Possui cartão de crédito?", buyer.hasCreditCard) { enabled ->
            val list = if (enabled && buyer.creditCards.isEmpty()) listOf(CreditCardItem()) else buyer.creditCards
            onChange(buyer.copy(hasCreditCard = enabled, creditCards = list))
        }
        if (buyer.hasCreditCard) {
            buyer.creditCards.forEachIndexed { idx, card ->
                SubCard(
                    title = "Cartão #${idx + 1}",
                    onRemove = {
                        onChange(buyer.copy(creditCards = buyer.creditCards.toMutableList().apply { removeAt(idx) }))
                    }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = card.bank,
                            onValueChange = { v ->
                                val next = buyer.creditCards.toMutableList()
                                next[idx] = card.copy(bank = v)
                                onChange(buyer.copy(creditCards = next))
                            },
                            label = { Text("Banco") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = card.brand,
                            onValueChange = { v ->
                                val next = buyer.creditCards.toMutableList()
                                next[idx] = card.copy(brand = v)
                                onChange(buyer.copy(creditCards = next))
                            },
                            label = { Text("Bandeira") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = card.limitValue,
                            onValueChange = { v ->
                                val next = buyer.creditCards.toMutableList()
                                next[idx] = card.copy(limitValue = v)
                                onChange(buyer.copy(creditCards = next))
                            },
                            label = { Text("Limite") },
                            singleLine = true,
                            modifier = Modifier.weight(0.95f)
                        )
                    }
                }
            }
            if (buyer.creditCards.size < 3) {
                AddMiniButton("Adicionar cartão") {
                    onChange(buyer.copy(creditCards = buyer.creditCards + CreditCardItem()))
                }
            }
        }

        SectionHeader("Dados para Financiamento & FGTS")
        OutlinedTextField(
            value = buyer.fgtsValue,
            onValueChange = { onChange(buyer.copy(fgtsValue = it)) },
            label = { Text("Valor de FGTS (R$)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("Possui 3 anos de contribuição FGTS?", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Sim", "Não").forEach { opt ->
                FilterChip(
                    selected = buyer.fgtsThreeYears.equals(opt, ignoreCase = true),
                    onClick = { onChange(buyer.copy(fgtsThreeYears = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        Text("Preferência de prazo", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TERM_OPTIONS.forEach { opt ->
                FilterChip(
                    selected = buyer.preferredTerm == opt,
                    onClick = { onChange(buyer.copy(preferredTerm = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        if (buyer.preferredTerm == "Outro") {
            OutlinedTextField(
                value = buyer.preferredTermOther,
                onValueChange = { onChange(buyer.copy(preferredTermOther = it)) },
                label = { Text("Especifique o prazo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        SectionHeader("Referências")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Comerciais", "Pessoais").forEach { opt ->
                FilterChip(
                    selected = buyer.referenceType == opt,
                    onClick = { onChange(buyer.copy(referenceType = opt)) },
                    label = { Text(opt) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.ref1Name,
                onValueChange = { onChange(buyer.copy(ref1Name = it)) },
                label = { Text("Referência 1 — Nome") },
                singleLine = true,
                modifier = Modifier.weight(1.25f)
            )
            OutlinedTextField(
                value = buyer.ref1Phone,
                onValueChange = { onChange(buyer.copy(ref1Phone = BrazilMasks.maskPhone(it))) },
                label = { Text("Telefone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(0.95f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = buyer.ref2Name,
                onValueChange = { onChange(buyer.copy(ref2Name = it)) },
                label = { Text("Referência 2 — Nome") },
                singleLine = true,
                modifier = Modifier.weight(1.25f)
            )
            OutlinedTextField(
                value = buyer.ref2Phone,
                onValueChange = { onChange(buyer.copy(ref2Phone = BrazilMasks.maskPhone(it))) },
                label = { Text("Telefone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(0.95f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetListEditor(
    items: List<AssetItem>,
    titlePrefix: String,
    typeOptions: List<String>,
    showCity: Boolean,
    maxCount: Int,
    onChange: (List<AssetItem>) -> Unit
) {
    items.forEachIndexed { idx, asset ->
        SubCard(
            title = "$titlePrefix #${idx + 1}",
            onRemove = { onChange(items.toMutableList().apply { removeAt(idx) }) }
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                typeOptions.forEach { t ->
                    FilterChip(
                        selected = asset.assetType == t,
                        onClick = {
                            val next = items.toMutableList()
                            next[idx] = asset.copy(assetType = t)
                            onChange(next)
                        },
                        label = { Text(t) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = asset.marketValue,
                    onValueChange = { v ->
                        val next = items.toMutableList()
                        next[idx] = asset.copy(marketValue = v)
                        onChange(next)
                    },
                    label = { Text("Valor mercado (R$)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (showCity) {
                    OutlinedTextField(
                        value = asset.city,
                        onValueChange = { v ->
                            val next = items.toMutableList()
                            next[idx] = asset.copy(city = v)
                            onChange(next)
                        },
                        label = { Text("Cidade") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Quitado", "Financiado").forEach { st ->
                    FilterChip(
                        selected = asset.status == st,
                        onClick = {
                            val next = items.toMutableList()
                            next[idx] = asset.copy(status = st)
                            onChange(next)
                        },
                        label = { Text(st) }
                    )
                }
            }
            if (asset.status == "Financiado") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = asset.installmentValue,
                        onValueChange = { v ->
                            val next = items.toMutableList()
                            next[idx] = asset.copy(installmentValue = v)
                            onChange(next)
                        },
                        label = { Text("Parcela (R$)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = asset.remainingTerm,
                        onValueChange = { v ->
                            val next = items.toMutableList()
                            next[idx] = asset.copy(remainingTerm = v)
                            onChange(next)
                        },
                        label = { Text("Prazo restante") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
    if (items.size < maxCount) {
        AddMiniButton("Adicionar ${titlePrefix.lowercase()}") {
            onChange(items + AssetItem(assetType = typeOptions.first()))
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SubCard(title: String, onRemove: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onRemove) {
                    Icon(Icons.Outlined.Close, contentDescription = "Remover $title", tint = MaterialTheme.colorScheme.error)
                }
            }
            content()
        }
    }
}

@Composable
private fun AddMiniButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) {
        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}
