package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.formatCurrencyBrl
import com.example.core.validateSafeHttpUrl
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.CommissionRecord
import com.example.data.model.ContractRecord
import com.example.data.model.RegistrationForm
import com.example.data.model.SalesSecretaryEnums
import com.example.data.model.SignatureRequest
import com.example.data.model.WeboPayRecord
import com.example.ui.components.EmptyRecordsState
import com.example.ui.components.FormStatusPill
import com.example.ui.components.ProposalStatusPill
import com.example.ui.components.SourcePill
import com.example.ui.components.StatusPill
import com.example.ui.components.decodeBase64ToBitmap
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NavyPrimary

@Composable
private fun SecretaryStatusPill(status: String) {
    val label = SalesSecretaryEnums.statusLabel(status)
    val (bg, fg) = when (status.uppercase()) {
        "PAGA", "PAGO", "ASSINADO", "REGISTRADO" -> EmeraldContainer to EmeraldSuccess
        "FATURADA", "LINK_ENVIADO", "EM_CONFERENCIA", "ENVIADO" -> CeruleanSoft to NavyPrimary
        "CANCELADA", "CANCELADO", "VENCIDO", "ESTORNADO", "RECUSADO" -> CrimsonContainer to CrimsonError
        else -> AmberContainer to AmberWarning
    }
    StatusPill(label = label, containerColor = bg, contentColor = fg)
}

@Composable
private fun SummaryBanner(items: List<Pair<String, String>>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { (label, value) ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SecretaryCadastroTab(
    clients: List<ClientRecord>,
    forms: List<RegistrationForm>,
    query: String,
    onOpenClients: () -> Unit,
    onNewClient: () -> Unit,
    onOpenForms: () -> Unit,
    onNewForm: () -> Unit,
    onRequestFormSignature: (RegistrationForm) -> Unit,
    onSendFormToWebApp: (RegistrationForm) -> Unit
) {
    val q = query.trim().lowercase()
    val filteredClients = remember(clients, q) {
        if (q.isEmpty()) clients else clients.filter {
            it.name.lowercase().contains(q) || it.documentNumber.lowercase().contains(q)
        }
    }
    val filteredForms = remember(forms, q) {
        if (q.isEmpty()) forms else forms.filter {
            it.fullNameOrCompany.lowercase().contains(q) || it.cpfOrCnpj.lowercase().contains(q) || it.enterprise.lowercase().contains(q)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SummaryBanner(
                listOf(
                    "Clientes" to clients.size.toString(),
                    "Fichas" to forms.size.toString(),
                    "Em análise" to forms.count { it.status == "EM_ANALISE" || it.status == "PENDENTE" }.toString(),
                    "Aprovadas" to forms.count { it.status == "APROVADA" }.toString()
                )
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = onNewClient,
                    label = { Text("Novo cliente") },
                    leadingIcon = { Icon(Icons.Outlined.People, null, Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sec_cadastro_new_client")
                )
                AssistChip(
                    onClick = onNewForm,
                    label = { Text("Nova ficha") },
                    leadingIcon = { Icon(Icons.Outlined.Assignment, null, Modifier.size(18.dp)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sec_cadastro_new_form")
                )
                AssistChip(
                    onClick = onOpenClients,
                    label = { Text("Ver clientes") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                AssistChip(
                    onClick = onOpenForms,
                    label = { Text("Ver fichas") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        if (filteredForms.isEmpty() && filteredClients.isEmpty()) {
            item {
                EmptyRecordsState(
                    title = "Nenhum cadastro encontrado",
                    subtitle = "Cadastre clientes ou preencha uma ficha cadastral para iniciar o fluxo da Secretaria de Vendas.",
                    actionLabel = "Nova ficha",
                    onAction = onNewForm
                )
            }
        } else {
            if (filteredForms.isNotEmpty()) {
                item {
                    Text("Fichas Cadastrais (${filteredForms.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(filteredForms, key = { "sec_form_${it.id}" }) { form ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(form.fullNameOrCompany, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(
                                            form.cpfOrCnpj.takeIf { it.isNotBlank() },
                                            form.enterprise.takeIf { it.isNotBlank() },
                                            form.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" }
                                        ).joinToString(" • ").ifBlank { "Ficha ${form.personType}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FormStatusPill(form.status)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                AssistChip(
                                    onClick = { onRequestFormSignature(form) },
                                    label = { Text("Pedir assinatura") },
                                    leadingIcon = { Icon(Icons.Outlined.Draw, null, Modifier.size(16.dp)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                                AssistChip(
                                    onClick = { onSendFormToWebApp(form) },
                                    label = { Text("Enviar WebApp") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(16.dp)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (filteredClients.isNotEmpty()) {
                item {
                    Text("Clientes (${filteredClients.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(filteredClients, key = { "sec_client_${it.id}" }) { client ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(client.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(
                                        client.documentNumber.takeIf { it.isNotBlank() },
                                        client.phone.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { client.email.ifBlank { client.personType } },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SourcePill(client.source)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun SecretaryPropostaTab(
    proposals: List<CommercialProposal>,
    query: String,
    onNewProposal: () -> Unit,
    onCreateCommission: (CommercialProposal) -> Unit,
    onCreateContract: (CommercialProposal) -> Unit,
    onCreateWeboPay: (CommercialProposal) -> Unit,
    onCreateSignature: (CommercialProposal) -> Unit,
    onSendToWebApp: (CommercialProposal) -> Unit
) {
    val q = query.trim().lowercase()
    val filtered = remember(proposals, q) {
        if (q.isEmpty()) proposals else proposals.filter {
            it.clientName.lowercase().contains(q) ||
                it.proposalNumber.lowercase().contains(q) ||
                it.enterprise.lowercase().contains(q)
        }
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SummaryBanner(
                listOf(
                    "Propostas" to proposals.size.toString(),
                    "Aprovadas" to proposals.count { it.status == "APROVADA" }.toString(),
                    "Volume aprovado" to formatCurrencyBrl(proposals.filter { it.status == "APROVADA" }.sumOf { it.totalValue }),
                    "Em negociação" to formatCurrencyBrl(proposals.filter { it.status == "ENVIADA" || it.status == "RASCUNHO" }.sumOf { it.totalValue })
                )
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyRecordsState(
                    title = "Nenhuma proposta encontrada",
                    subtitle = "Crie uma proposta comercial para gerar comissão, contrato, cobrança WeboPay e assinatura em 1 toque.",
                    actionLabel = "Nova proposta",
                    onAction = onNewProposal
                )
            }
        } else {
            items(filtered, key = { "sec_prop_${it.id}" }) { proposal ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${proposal.proposalNumber} • ${proposal.clientName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    listOfNotNull(
                                        proposal.enterprise.takeIf { it.isNotBlank() },
                                        proposal.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" },
                                        formatCurrencyBrl(proposal.totalValue)
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ProposalStatusPill(proposal.status)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AssistChip(
                                onClick = { onCreateCommission(proposal) },
                                label = { Text("Comissão") },
                                leadingIcon = { Icon(Icons.Outlined.RequestQuote, null, Modifier.size(16.dp)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            AssistChip(
                                onClick = { onCreateContract(proposal) },
                                label = { Text("Contrato") },
                                leadingIcon = { Icon(Icons.Outlined.Description, null, Modifier.size(16.dp)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            AssistChip(
                                onClick = { onCreateWeboPay(proposal) },
                                label = { Text("WeboPay") },
                                leadingIcon = { Icon(Icons.Outlined.Payments, null, Modifier.size(16.dp)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            AssistChip(
                                onClick = { onCreateSignature(proposal) },
                                label = { Text("Assinatura") },
                                leadingIcon = { Icon(Icons.Outlined.Draw, null, Modifier.size(16.dp)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            AssistChip(
                                onClick = { onSendToWebApp(proposal) },
                                label = { Text("WebApp") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(16.dp)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun SecretaryComissaoTab(
    commissions: List<CommissionRecord>,
    query: String,
    onNew: () -> Unit,
    onEdit: (CommissionRecord) -> Unit,
    onDelete: (CommissionRecord) -> Unit
) {
    val q = query.trim().lowercase()
    val filtered = remember(commissions, q) {
        if (q.isEmpty()) commissions else commissions.filter {
            it.clientName.lowercase().contains(q) ||
                it.brokerName.lowercase().contains(q) ||
                it.proposalNumber.lowercase().contains(q) ||
                it.enterprise.lowercase().contains(q)
        }
    }
    val totalPending = commissions.filter { it.status == "PENDENTE" || it.status == "FATURADA" }.sumOf { it.commissionValue }
    val totalPaid = commissions.filter { it.status == "PAGA" }.sumOf { it.commissionValue }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SummaryBanner(
                listOf(
                    "Lançamentos" to commissions.size.toString(),
                    "A receber" to formatCurrencyBrl(totalPending),
                    "Pagas" to formatCurrencyBrl(totalPaid)
                )
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyRecordsState(
                    title = "Nenhuma comissão registrada",
                    subtitle = "Lance comissões manualmente ou converta a partir de uma proposta aprovada.",
                    actionLabel = "Nova comissão",
                    onAction = onNew
                )
            }
        } else {
            items(filtered, key = { "comm_${it.id}" }) { rec ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rec.clientName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(
                                        rec.proposalNumber.takeIf { it.isNotBlank() },
                                        rec.enterprise.takeIf { it.isNotBlank() },
                                        rec.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" }
                                    ).joinToString(" • ").ifBlank { "Venda: ${formatCurrencyBrl(rec.saleValue)}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SecretaryStatusPill(rec.status)
                        }
                        Text(
                            "Comissão ${String.format(java.util.Locale("pt", "BR"), "%.2f", rec.commissionPercent)}%: ${formatCurrencyBrl(rec.commissionValue)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Corretor: ${formatCurrencyBrl(rec.brokerShare)} • Gerente: ${formatCurrencyBrl(rec.managerShare)} • Imob.: ${formatCurrencyBrl(rec.agencyShare)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (rec.expectedPayDate.isNotBlank()) "Prev.: ${rec.expectedPayDate}" else rec.brokerName.ifBlank { "Sem previsão" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row {
                                IconButton(onClick = { onEdit(rec) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Editar comissão")
                                }
                                IconButton(onClick = { onDelete(rec) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir comissão", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun SecretaryContratosTab(
    contracts: List<ContractRecord>,
    query: String,
    onNew: () -> Unit,
    onEdit: (ContractRecord) -> Unit,
    onDelete: (ContractRecord) -> Unit,
    onRequestSignature: (ContractRecord) -> Unit
) {
    val q = query.trim().lowercase()
    val filtered = remember(contracts, q) {
        if (q.isEmpty()) contracts else contracts.filter {
            it.clientName.lowercase().contains(q) ||
                it.contractNumber.lowercase().contains(q) ||
                it.enterprise.lowercase().contains(q)
        }
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SummaryBanner(
                listOf(
                    "Contratos" to contracts.size.toString(),
                    "Minutas" to contracts.count { it.status == "MINUTA" || it.status == "EM_CONFERENCIA" }.toString(),
                    "Assinados" to contracts.count { it.status == "ASSINADO" || it.status == "REGISTRADO" }.toString()
                )
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyRecordsState(
                    title = "Nenhum contrato cadastrado",
                    subtitle = "Controle CCV, financiamento, permuta, aditivo e distrato da equipe.",
                    actionLabel = "Novo contrato",
                    onAction = onNew
                )
            }
        } else {
            items(filtered, key = { "ctr_${it.id}" }) { rec ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${rec.contractNumber} • ${SalesSecretaryEnums.contractTypeLabel(rec.contractType)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(rec.clientName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SecretaryStatusPill(rec.status)
                        }
                        Text(
                            listOfNotNull(
                                rec.enterprise.takeIf { it.isNotBlank() },
                                rec.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" },
                                formatCurrencyBrl(rec.contractValue)
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            AssistChip(
                                onClick = { onRequestSignature(rec) },
                                label = { Text("Pedir assinatura") },
                                leadingIcon = { Icon(Icons.Outlined.Draw, null, Modifier.size(16.dp)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            Row {
                                IconButton(onClick = { onEdit(rec) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Editar contrato")
                                }
                                IconButton(onClick = { onDelete(rec) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir contrato", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun SecretaryWeboPayTab(
    records: List<WeboPayRecord>,
    query: String,
    onNew: () -> Unit,
    onEdit: (WeboPayRecord) -> Unit,
    onDelete: (WeboPayRecord) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val q = query.trim().lowercase()
    val filtered = remember(records, q) {
        if (q.isEmpty()) records else records.filter {
            it.payerName.lowercase().contains(q) ||
                it.referenceCode.lowercase().contains(q) ||
                it.proposalNumber.lowercase().contains(q)
        }
    }
    val openAmount = records.filter { it.status == "AGUARDANDO" || it.status == "LINK_ENVIADO" || it.status == "VENCIDO" }.sumOf { it.amount }
    val paidAmount = records.filter { it.status == "PAGO" }.sumOf { it.amount }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SummaryBanner(
                listOf(
                    "Cobranças" to records.size.toString(),
                    "Em aberto" to formatCurrencyBrl(openAmount),
                    "Recebido" to formatCurrencyBrl(paidAmount)
                )
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyRecordsState(
                    title = "Nenhuma cobrança WeboPay",
                    subtitle = "Registre sinais, atos, comissões e links de pagamento WeboPay para acompanhamento e envio rápido.",
                    actionLabel = "Nova cobrança",
                    onAction = onNew
                )
            }
        } else {
            items(filtered, key = { "wp_${it.id}" }) { rec ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${rec.referenceCode} • ${SalesSecretaryEnums.chargeTypeLabel(rec.chargeType)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(rec.payerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SecretaryStatusPill(rec.status)
                        }
                        Text(
                            "${formatCurrencyBrl(rec.amount)}${if (rec.dueDate.isNotBlank()) " • Venc. ${rec.dueDate}" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (validateSafeHttpUrl(rec.paymentLink)) {
                                    AssistChip(
                                        onClick = { openExternalUrl(context, rec.paymentLink, onNotify) },
                                        label = { Text("Abrir link") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp)) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                    AssistChip(
                                        onClick = { copyText(context, "Link WeboPay", rec.paymentLink, onNotify) },
                                        label = { Text("Copiar") },
                                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp)) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                                AssistChip(
                                    onClick = {
                                        val msg = buildString {
                                            appendLine("*COBRANÇA WEBOPAY — R&J IMÓVEIS*")
                                            appendLine("Ref.: ${rec.referenceCode} (${SalesSecretaryEnums.chargeTypeLabel(rec.chargeType)})")
                                            appendLine("Pagador: ${rec.payerName}")
                                            appendLine("Valor: ${formatCurrencyBrl(rec.amount)}")
                                            if (rec.dueDate.isNotBlank()) appendLine("Vencimento: ${rec.dueDate}")
                                            if (validateSafeHttpUrl(rec.paymentLink)) appendLine("Link de pagamento: ${rec.paymentLink}")
                                        }.trim()
                                        shareTextMessage(context, msg, "Enviar cobrança WeboPay")
                                    },
                                    label = { Text("WhatsApp") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, null, Modifier.size(16.dp)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                            Row {
                                IconButton(onClick = { onEdit(rec) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Editar cobrança")
                                }
                                IconButton(onClick = { onDelete(rec) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir cobrança", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun SecretaryAssinaturasTab(
    requests: List<SignatureRequest>,
    query: String,
    onNew: () -> Unit,
    onEdit: (SignatureRequest) -> Unit,
    onDelete: (SignatureRequest) -> Unit,
    onQuickSign: (SignatureRequest) -> Unit
) {
    val context = LocalContext.current
    val q = query.trim().lowercase()
    val filtered = remember(requests, q) {
        if (q.isEmpty()) requests else requests.filter {
            it.signerName.lowercase().contains(q) ||
                it.documentTitle.lowercase().contains(q) ||
                it.documentType.lowercase().contains(q)
        }
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SummaryBanner(
                listOf(
                    "Solicitações" to requests.size.toString(),
                    "Pendentes" to requests.count { it.status == "PENDENTE" || it.status == "ENVIADO" }.toString(),
                    "Assinadas" to requests.count { it.status == "ASSINADO" }.toString()
                )
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyRecordsState(
                    title = "Nenhuma assinatura pendente",
                    subtitle = "Solicite assinaturas via WhatsApp/e-mail ou colete diretamente na tela do celular.",
                    actionLabel = "Nova assinatura",
                    onAction = onNew
                )
            }
        } else {
            items(filtered, key = { "sig_${it.id}" }) { rec ->
                val sigBitmap = remember(rec.signatureBase64) { decodeBase64ToBitmap(rec.signatureBase64) }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rec.documentTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${rec.signerName} • ${SalesSecretaryEnums.documentTypeLabel(rec.documentType)} • ${SalesSecretaryEnums.channelLabel(rec.channel)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SecretaryStatusPill(rec.status)
                        }
                        if (sigBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = sigBitmap.asImageBitmap(),
                                    contentDescription = "Assinatura de ${rec.signerName}",
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AssistChip(
                                    onClick = { onQuickSign(rec) },
                                    label = { Text(if (sigBitmap != null) "Refazer" else "Assinar") },
                                    leadingIcon = { Icon(Icons.Outlined.Draw, null, Modifier.size(16.dp)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                                AssistChip(
                                    onClick = {
                                        val msg = buildString {
                                            appendLine("*ASSINATURA DE DOCUMENTO — R&J IMÓVEIS*")
                                            appendLine("Olá, ${rec.signerName}!")
                                            appendLine("Documento: ${rec.documentTitle}")
                                            appendLine("Status: ${SalesSecretaryEnums.statusLabel(rec.status)}")
                                            if (validateSafeHttpUrl(rec.externalUrl)) appendLine("Link para assinatura: ${rec.externalUrl}")
                                        }.trim()
                                        shareTextMessage(context, msg, "Lembrete de assinatura")
                                    },
                                    label = { Text("WhatsApp") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, null, Modifier.size(16.dp)) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                            Row {
                                IconButton(onClick = { onEdit(rec) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Editar assinatura")
                                }
                                IconButton(onClick = { onDelete(rec) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir assinatura", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

private fun openExternalUrl(context: Context, url: String, onNotify: (String) -> Unit) {
    if (!validateSafeHttpUrl(url)) {
        onNotify("Link inválido.")
        return
    }
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())))
    }.onFailure {
        onNotify("Não foi possível abrir o link.")
    }
}

private fun copyText(context: Context, label: String, text: String, onNotify: (String) -> Unit) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    onNotify("Link copiado!")
}

private fun shareTextMessage(context: Context, text: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}
