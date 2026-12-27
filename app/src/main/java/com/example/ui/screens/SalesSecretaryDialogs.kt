package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatCurrencyBrl
import com.example.core.parsePtBrDouble
import com.example.core.validateSafeHttpUrl
import com.example.data.model.CommissionRecord
import com.example.data.model.ContractRecord
import com.example.data.model.SalesSecretaryEnums
import com.example.data.model.SignatureRequest
import com.example.data.model.WeboPayRecord
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.SignatureSlotCard
import java.util.Locale

private fun Double.toPtBrInput(): String =
    if (this <= 0.0) "" else String.format(Locale("pt", "BR"), "%.2f", this)

@Composable
private fun OptionChipRow(
    options: List<String>,
    selected: String,
    labelOf: (String) -> String,
    onSelect: (String) -> Unit,
    testTagPrefix: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(labelOf(option)) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_${option.lowercase()}")
            )
        }
    }
}

@Composable
fun CommissionEditorDialog(
    initial: CommissionRecord,
    onDismiss: () -> Unit,
    onSave: (CommissionRecord) -> Unit
) {
    var clientName by remember { mutableStateOf(initial.clientName) }
    var proposalNumber by remember { mutableStateOf(initial.proposalNumber) }
    var enterprise by remember { mutableStateOf(initial.enterprise) }
    var unit by remember { mutableStateOf(initial.unit) }
    var saleValueText by remember { mutableStateOf(initial.saleValue.toPtBrInput()) }
    var pctText by remember {
        mutableStateOf(
            if (initial.commissionPercent <= 0.0) "5,00"
            else initial.commissionPercent.toPtBrInput()
        )
    }
    var brokerName by remember { mutableStateOf(initial.brokerName) }
    var brokerShareText by remember { mutableStateOf(initial.brokerShare.toPtBrInput()) }
    var managerName by remember { mutableStateOf(initial.managerName) }
    var managerShareText by remember { mutableStateOf(initial.managerShare.toPtBrInput()) }
    var agencyShareText by remember { mutableStateOf(initial.agencyShare.toPtBrInput()) }
    var expectedPayDate by remember { mutableStateOf(initial.expectedPayDate) }
    var status by remember { mutableStateOf(initial.status.ifBlank { "PENDENTE" }) }
    var notes by remember { mutableStateOf(initial.notes) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val saleVal = parsePtBrDouble(saleValueText)
    val pctVal = parsePtBrDouble(pctText).coerceIn(0.0, 100.0)
    val totalComm = (saleVal * pctVal) / 100.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial.id.isBlank()) "Nova Comissão" else "Editar Comissão",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Cliente *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("commission_client_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = proposalNumber,
                        onValueChange = { proposalNumber = it },
                        label = { Text("Nº Proposta") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unidade") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = enterprise,
                    onValueChange = { enterprise = it },
                    label = { Text("Empreendimento") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = saleValueText,
                        onValueChange = { saleValueText = it },
                        label = { Text("Valor da Venda (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("commission_sale_input")
                    )
                    OutlinedTextField(
                        value = pctText,
                        onValueChange = { pctText = it },
                        label = { Text("%") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Total comissão: ${formatCurrencyBrl(totalComm)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = {
                            brokerShareText = (totalComm * 0.50).toPtBrInput()
                            managerShareText = (totalComm * 0.15).toPtBrInput()
                            agencyShareText = (totalComm * 0.35).toPtBrInput()
                        },
                        modifier = Modifier.testTag("commission_autosplit_btn")
                    ) {
                        Text("Rateio 50/15/35")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = brokerName,
                        onValueChange = { brokerName = it },
                        label = { Text("Corretor(a)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                    OutlinedTextField(
                        value = brokerShareText,
                        onValueChange = { brokerShareText = it },
                        label = { Text("Parte (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = managerName,
                        onValueChange = { managerName = it },
                        label = { Text("Gerente") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                    OutlinedTextField(
                        value = managerShareText,
                        onValueChange = { managerShareText = it },
                        label = { Text("Parte (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = agencyShareText,
                        onValueChange = { agencyShareText = it },
                        label = { Text("Imobiliária (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = expectedPayDate,
                        onValueChange = { expectedPayDate = it },
                        label = { Text("Previsão pag.") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Status", style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    options = SalesSecretaryEnums.COMMISSION_STATUSES,
                    selected = status,
                    labelOf = SalesSecretaryEnums::statusLabel,
                    onSelect = { status = it },
                    testTagPrefix = "commission_status"
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (clientName.isBlank()) {
                        errorText = "Informe o nome do cliente."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            clientName = clientName.trim(),
                            proposalNumber = proposalNumber.trim(),
                            enterprise = enterprise.trim(),
                            unit = unit.trim(),
                            saleValue = saleVal,
                            commissionPercent = pctVal,
                            commissionValue = totalComm,
                            brokerName = brokerName.trim(),
                            brokerShare = parsePtBrDouble(brokerShareText),
                            managerName = managerName.trim(),
                            managerShare = parsePtBrDouble(managerShareText),
                            agencyShare = parsePtBrDouble(agencyShareText),
                            expectedPayDate = expectedPayDate.trim(),
                            status = status,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("commission_save_btn")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun ContractEditorDialog(
    initial: ContractRecord,
    onDismiss: () -> Unit,
    onSave: (ContractRecord) -> Unit
) {
    var contractNumber by remember { mutableStateOf(initial.contractNumber) }
    var contractType by remember { mutableStateOf(initial.contractType.ifBlank { "CCV" }) }
    var clientName by remember { mutableStateOf(initial.clientName) }
    var clientDocument by remember { mutableStateOf(initial.clientDocument) }
    var proposalNumber by remember { mutableStateOf(initial.proposalNumber) }
    var enterprise by remember { mutableStateOf(initial.enterprise) }
    var unit by remember { mutableStateOf(initial.unit) }
    var contractValueText by remember { mutableStateOf(initial.contractValue.toPtBrInput()) }
    var brokerName by remember { mutableStateOf(initial.brokerName) }
    var signedDate by remember { mutableStateOf(initial.signedDate) }
    var registryDate by remember { mutableStateOf(initial.registryDate) }
    var status by remember { mutableStateOf(initial.status.ifBlank { "MINUTA" }) }
    var notes by remember { mutableStateOf(initial.notes) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial.id.isBlank()) "Novo Contrato" else "Editar Contrato",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = contractNumber,
                        onValueChange = { contractNumber = it },
                        label = { Text("Nº Contrato *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("contract_number_input")
                    )
                    OutlinedTextField(
                        value = proposalNumber,
                        onValueChange = { proposalNumber = it },
                        label = { Text("Nº Proposta") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Tipo de contrato", style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    options = SalesSecretaryEnums.CONTRACT_TYPES,
                    selected = contractType,
                    labelOf = SalesSecretaryEnums::contractTypeLabel,
                    onSelect = { contractType = it },
                    testTagPrefix = "contract_type"
                )
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Cliente *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("contract_client_input")
                )
                OutlinedTextField(
                    value = clientDocument,
                    onValueChange = { clientDocument = it },
                    label = { Text("CPF / CNPJ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = enterprise,
                        onValueChange = { enterprise = it },
                        label = { Text("Empreendimento") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unidade") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = contractValueText,
                        onValueChange = { contractValueText = it },
                        label = { Text("Valor (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = brokerName,
                        onValueChange = { brokerName = it },
                        label = { Text("Corretor(a)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = signedDate,
                        onValueChange = { signedDate = it },
                        label = { Text("Assinatura") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = registryDate,
                        onValueChange = { registryDate = it },
                        label = { Text("Registro") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Status", style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    options = SalesSecretaryEnums.CONTRACT_STATUSES,
                    selected = status,
                    labelOf = SalesSecretaryEnums::statusLabel,
                    onSelect = { status = it },
                    testTagPrefix = "contract_status"
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (contractNumber.isBlank() || clientName.isBlank()) {
                        errorText = "Informe número do contrato e cliente."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            contractNumber = contractNumber.trim(),
                            contractType = contractType,
                            clientName = clientName.trim(),
                            clientDocument = clientDocument.trim(),
                            proposalNumber = proposalNumber.trim(),
                            enterprise = enterprise.trim(),
                            unit = unit.trim(),
                            contractValue = parsePtBrDouble(contractValueText),
                            brokerName = brokerName.trim(),
                            signedDate = signedDate.trim(),
                            registryDate = registryDate.trim(),
                            status = status,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("contract_save_btn")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun WeboPayEditorDialog(
    initial: WeboPayRecord,
    onDismiss: () -> Unit,
    onSave: (WeboPayRecord) -> Unit
) {
    var referenceCode by remember { mutableStateOf(initial.referenceCode) }
    var chargeType by remember { mutableStateOf(initial.chargeType.ifBlank { "SINAL" }) }
    var payerName by remember { mutableStateOf(initial.payerName) }
    var payerDocument by remember { mutableStateOf(initial.payerDocument) }
    var payerEmail by remember { mutableStateOf(initial.payerEmail) }
    var payerPhone by remember { mutableStateOf(initial.payerPhone) }
    var proposalNumber by remember { mutableStateOf(initial.proposalNumber) }
    var amountText by remember { mutableStateOf(initial.amount.toPtBrInput()) }
    var dueDate by remember { mutableStateOf(initial.dueDate) }
    var paidDate by remember { mutableStateOf(initial.paidDate) }
    var paymentLink by remember { mutableStateOf(initial.paymentLink) }
    var status by remember { mutableStateOf(initial.status.ifBlank { "AGUARDANDO" }) }
    var notes by remember { mutableStateOf(initial.notes) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial.id.isBlank()) "Nova Cobrança WeboPay" else "Editar Cobrança WeboPay",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = referenceCode,
                        onValueChange = { referenceCode = it },
                        label = { Text("Referência *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("webopay_ref_input")
                    )
                    OutlinedTextField(
                        value = proposalNumber,
                        onValueChange = { proposalNumber = it },
                        label = { Text("Nº Proposta") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Tipo de cobrança", style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    options = SalesSecretaryEnums.WEBOPAY_CHARGE_TYPES,
                    selected = chargeType,
                    labelOf = SalesSecretaryEnums::chargeTypeLabel,
                    onSelect = { chargeType = it },
                    testTagPrefix = "webopay_type"
                )
                OutlinedTextField(
                    value = payerName,
                    onValueChange = { payerName = it },
                    label = { Text("Pagador *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("webopay_payer_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = payerDocument,
                        onValueChange = { payerDocument = it },
                        label = { Text("CPF / CNPJ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = payerPhone,
                        onValueChange = { payerPhone = it },
                        label = { Text("WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = payerEmail,
                    onValueChange = { payerEmail = it },
                    label = { Text("E-mail") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Valor (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("webopay_amount_input")
                    )
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { Text("Vencimento") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = paidDate,
                    onValueChange = { paidDate = it },
                    label = { Text("Data de pagamento") },
                    placeholder = { Text("dd/mm/aaaa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = paymentLink,
                    onValueChange = { paymentLink = it },
                    label = { Text("Link de pagamento WeboPay (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("webopay_link_input")
                )
                Text("Status", style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    options = SalesSecretaryEnums.WEBOPAY_STATUSES,
                    selected = status,
                    labelOf = SalesSecretaryEnums::statusLabel,
                    onSelect = { status = it },
                    testTagPrefix = "webopay_status"
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedLink = paymentLink.trim()
                    if (referenceCode.isBlank() || payerName.isBlank()) {
                        errorText = "Informe referência e pagador."
                        return@Button
                    }
                    if (trimmedLink.isNotEmpty() && !validateSafeHttpUrl(trimmedLink)) {
                        errorText = "Use um link válido iniciando com https:// ou http://."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            referenceCode = referenceCode.trim(),
                            chargeType = chargeType,
                            payerName = payerName.trim(),
                            payerDocument = payerDocument.trim(),
                            payerEmail = payerEmail.trim(),
                            payerPhone = payerPhone.trim(),
                            proposalNumber = proposalNumber.trim(),
                            amount = parsePtBrDouble(amountText),
                            dueDate = dueDate.trim(),
                            paidDate = paidDate.trim(),
                            paymentLink = trimmedLink,
                            status = status,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("webopay_save_btn")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun SignatureEditorDialog(
    initial: SignatureRequest,
    onDismiss: () -> Unit,
    onSave: (SignatureRequest) -> Unit
) {
    var documentType by remember { mutableStateOf(initial.documentType.ifBlank { "CONTRATO" }) }
    var documentTitle by remember { mutableStateOf(initial.documentTitle) }
    var signerName by remember { mutableStateOf(initial.signerName) }
    var signerDocument by remember { mutableStateOf(initial.signerDocument) }
    var signerEmail by remember { mutableStateOf(initial.signerEmail) }
    var signerPhone by remember { mutableStateOf(initial.signerPhone) }
    var channel by remember { mutableStateOf(initial.channel.ifBlank { "WHATSAPP" }) }
    var externalUrl by remember { mutableStateOf(initial.externalUrl) }
    var sentDate by remember { mutableStateOf(initial.sentDate.ifBlank { SalesSecretaryEnums.todayPtBr() }) }
    var signedDate by remember { mutableStateOf(initial.signedDate) }
    var status by remember { mutableStateOf(initial.status.ifBlank { "PENDENTE" }) }
    var signatureBase64 by remember { mutableStateOf(initial.signatureBase64) }
    var notes by remember { mutableStateOf(initial.notes) }
    var showPad by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial.id.isBlank()) "Nova Assinatura" else "Editar Assinatura",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Tipo de documento", style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    options = SalesSecretaryEnums.SIGNATURE_DOC_TYPES,
                    selected = documentType,
                    labelOf = SalesSecretaryEnums::documentTypeLabel,
                    onSelect = { documentType = it },
                    testTagPrefix = "sig_doctype"
                )
                OutlinedTextField(
                    value = documentTitle,
                    onValueChange = { documentTitle = it },
                    label = { Text("Título do documento *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sig_title_input")
                )
                OutlinedTextField(
                    value = signerName,
                    onValueChange = { signerName = it },
                    label = { Text("Signatário *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sig_signer_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = signerDocument,
                        onValueChange = { signerDocument = it },
                        label = { Text("CPF / CNPJ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = signerPhone,
                        onValueChange = { signerPhone = it },
                        label = { Text("WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = signerEmail,
                    onValueChange = { signerEmail = it },
                    label = { Text("E-mail") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Canal de coleta", style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    options = SalesSecretaryEnums.SIGNATURE_CHANNELS,
                    selected = channel,
                    labelOf = SalesSecretaryEnums::channelLabel,
                    onSelect = { channel = it },
                    testTagPrefix = "sig_channel"
                )
                OutlinedTextField(
                    value = externalUrl,
                    onValueChange = { externalUrl = it },
                    label = { Text("Link externo (ClickSign/DocuSign, opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sentDate,
                        onValueChange = { sentDate = it },
                        label = { Text("Envio") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = signedDate,
                        onValueChange = { signedDate = it },
                        label = { Text("Assinado em") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                SignatureSlotCard(
                    label = "Assinatura coletada no app",
                    base64Png = signatureBase64,
                    onSignClick = { showPad = true },
                    onClearClick = { signatureBase64 = "" },
                    testTagPrefix = "sig_request_pad"
                )
                Text("Status", style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    options = SalesSecretaryEnums.SIGNATURE_STATUSES,
                    selected = status,
                    labelOf = SalesSecretaryEnums::statusLabel,
                    onSelect = { status = it },
                    testTagPrefix = "sig_status"
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedUrl = externalUrl.trim()
                    if (documentTitle.isBlank() || signerName.isBlank()) {
                        errorText = "Informe título do documento e signatário."
                        return@Button
                    }
                    if (trimmedUrl.isNotEmpty() && !validateSafeHttpUrl(trimmedUrl)) {
                        errorText = "Use um link válido iniciando com https:// ou http://."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            documentType = documentType,
                            documentTitle = documentTitle.trim(),
                            signerName = signerName.trim(),
                            signerDocument = signerDocument.trim(),
                            signerEmail = signerEmail.trim(),
                            signerPhone = signerPhone.trim(),
                            channel = channel,
                            externalUrl = trimmedUrl,
                            signatureBase64 = signatureBase64,
                            sentDate = sentDate.trim(),
                            signedDate = signedDate.trim(),
                            status = status,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("sig_save_btn")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (showPad) {
        SignaturePadDialog(
            title = "Assinar: ${signerName.ifBlank { "Signatário" }}",
            onDismiss = { showPad = false },
            onSaveBase64 = { encoded ->
                signatureBase64 = encoded
                if (signedDate.isBlank()) signedDate = SalesSecretaryEnums.todayPtBr()
                status = "ASSINADO"
                showPad = false
            }
        )
    }
}
