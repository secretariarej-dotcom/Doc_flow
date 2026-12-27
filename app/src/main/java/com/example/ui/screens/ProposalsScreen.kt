package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BrazilMasks
import com.example.core.PdfFormExporter
import com.example.core.WhatsAppShareHelper
import com.example.core.formatCurrencyBrl
import com.example.core.parsePtBrDouble
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.ProponentData
import com.example.data.model.ProposalItem
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyRecordsState
import com.example.ui.components.PaymentFlowGeneratorDialog
import com.example.ui.components.ProponentCardEditor
import com.example.ui.components.ProposalStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.SignatureSlotCard
import com.example.ui.components.SyncBadge
import com.example.ui.theme.CeruleanAccent
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProposalsScreen(
    proposals: List<CommercialProposal>,
    clients: List<ClientRecord>,
    initialDraft: CommercialProposal?,
    onDraftConsumed: () -> Unit,
    onSaveProposal: (CommercialProposal, () -> Unit) -> Unit,
    onDeleteProposal: (String) -> Unit,
    onOpenOcr: () -> Unit,
    isAdmin: Boolean = false,
    onConvertToForm: (CommercialProposal) -> Unit = {},
    onSendToWebApp: (CommercialProposal) -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("TODAS") }
    var editingProposal by remember { mutableStateOf<CommercialProposal?>(null) }
    var deleteCandidate by remember { mutableStateOf<CommercialProposal?>(null) }

    LaunchedEffect(initialDraft) {
        if (initialDraft != null) {
            editingProposal = initialDraft
            onDraftConsumed()
        }
    }

    val filtered = remember(proposals, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        proposals.filter { p ->
            val matchStatus = statusFilter == "TODAS" || p.status == statusFilter
            val matchText = q.isEmpty() ||
                p.title.lowercase().contains(q) ||
                p.clientName.lowercase().contains(q) ||
                p.enterprise.lowercase().contains(q) ||
                p.unit.lowercase().contains(q) ||
                p.proposalNumber.lowercase().contains(q)
            matchStatus && matchText
        }
    }

    fun newBlankProposal(): CommercialProposal {
        val nextNum = "PROP-2026-${(proposals.size + 1).toString().padStart(3, '0')}"
        val today = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
        return CommercialProposal(
            proposalNumber = nextNum,
            proposalDate = today,
            items = listOf(ProposalItem(description = "Ato / Sinal", quantity = 1.0, unitPrice = 0.0)),
            validityDays = 15L,
            status = "RASCUNHO"
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplit = maxWidth >= 820.dp

        if (!isSplit && editingProposal != null) {
            BackHandler { editingProposal = null }
            ProposalEditorPane(
                proposal = editingProposal!!,
                clients = clients,
                onSave = { updated -> onSaveProposal(updated) { editingProposal = null } },
                onCancel = { editingProposal = null },
                onDelete = editingProposal!!.id.takeIf { it.isNotBlank() }?.let { { deleteCandidate = editingProposal } },
                onConvertToForm = onConvertToForm,
                onSendToWebApp = onSendToWebApp,
                onNotify = onNotify,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(if (isSplit) 0.42f else 1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Propostas Comerciais", style = MaterialTheme.typography.headlineMedium)
                                val sum = proposals.sumOf { it.totalValue }
                                Text(
                                    "${proposals.size} proposta(s) • ${formatCurrencyBrl(sum)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { editingProposal = newBlankProposal() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("new_proposal_button")
                            ) {
                                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Nova")
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Buscar número, empreendimento, unidade...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Outlined.Close, "Limpar busca")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val filters = listOf(
                                "TODAS" to "Todas",
                                "RASCUNHO" to "Rascunho",
                                "ENVIADA" to "Enviada",
                                "APROVADA" to "Aprovada",
                                "RECUSADA" to "Recusada"
                            )
                            items(filters) { (key, label) ->
                                FilterChip(
                                    selected = statusFilter == key,
                                    onClick = { statusFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyRecordsState(
                            title = if (proposals.isEmpty()) "Nenhuma proposta comercial" else "Nenhuma proposta neste filtro",
                            subtitle = "Preencha o modelo REJ Imóveis com dados do imóvel, proponentes, fluxo de pagamento e gere o PDF pronto.",
                            actionLabel = "Nova proposta",
                            onAction = { editingProposal = newBlankProposal() },
                            secondaryActionLabel = "Ler OCR",
                            onSecondaryAction = onOpenOcr,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(filtered, key = { it.id }) { proposal ->
                                val selected = isSplit && editingProposal?.id == proposal.id && proposal.id.isNotBlank()
                                Surface(
                                    color = if (selected) CeruleanSoft.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingProposal = proposal }
                                        .testTag("proposal_item_${proposal.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                proposal.proposalNumber,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            ProposalStatusPill(proposal.status)
                                        }
                                        Text(
                                            proposal.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val propertyLine = listOfNotNull(
                                            proposal.enterprise.takeIf { it.isNotBlank() },
                                            proposal.towerBlock.takeIf { it.isNotBlank() },
                                            proposal.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" }
                                        ).joinToString(" • ")
                                        Text(
                                            propertyLine.ifBlank { proposal.clientName },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                formatCurrencyBrl(proposal.totalValue),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = JetBrainsMono,
                                                    color = EmeraldSuccess
                                                )
                                            )
                                            SyncBadge(proposal.syncStatus)
                                        }
                                        if (isAdmin && (proposal.createdByName.isNotBlank() || proposal.createdByEmail.isNotBlank())) {
                                            Text(
                                                text = "Corretor: ${proposal.createdByName.ifBlank { proposal.createdByEmail }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isSplit) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    ) {
                        val active = editingProposal
                        if (active == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Selecione uma proposta ou crie uma nova", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(onClick = { editingProposal = newBlankProposal() }) {
                                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Nova proposta")
                                    }
                                }
                            }
                        } else {
                            ProposalEditorPane(
                                proposal = active,
                                clients = clients,
                                onSave = { updated -> onSaveProposal(updated) { editingProposal = null } },
                                onCancel = { editingProposal = null },
                                onDelete = active.id.takeIf { it.isNotBlank() }?.let { { deleteCandidate = active } },
                                onConvertToForm = onConvertToForm,
                                onSendToWebApp = onSendToWebApp,
                                onNotify = onNotify,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        ConfirmDeleteDialog(
            title = "Excluir proposta?",
            message = "Deseja excluir a proposta \"${target.title}\" (${target.proposalNumber})?",
            onConfirm = {
                onDeleteProposal(target.id)
                if (editingProposal?.id == target.id) editingProposal = null
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

private data class EditableItem(
    val description: String = "",
    val qtyText: String = "1",
    val priceText: String = "",
    val dueDate: String = ""
)

@Composable
private fun ProposalEditorPane(
    proposal: CommercialProposal,
    clients: List<ClientRecord>,
    onSave: (CommercialProposal) -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
    onConvertToForm: (CommercialProposal) -> Unit,
    onSendToWebApp: (CommercialProposal) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayFallback = remember { SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date()) }

    var proposalNumber by remember(proposal) { mutableStateOf(proposal.proposalNumber.ifBlank { "PROP-2026-001" }) }
    var proposalDate by remember(proposal) { mutableStateOf(proposal.proposalDate.ifBlank { todayFallback }) }
    var selectedClientId by remember(proposal) { mutableStateOf(proposal.clientId) }
    var title by remember(proposal) { mutableStateOf(proposal.title) }
    var enterprise by remember(proposal) { mutableStateOf(proposal.enterprise) }
    var unit by remember(proposal) { mutableStateOf(proposal.unit) }
    var towerBlock by remember(proposal) { mutableStateOf(proposal.towerBlock) }
    var broker1 by remember(proposal) { mutableStateOf(proposal.broker1) }
    var manager1 by remember(proposal) { mutableStateOf(proposal.manager1) }
    var broker2 by remember(proposal) { mutableStateOf(proposal.broker2) }
    var teamDirector by remember(proposal) { mutableStateOf(proposal.teamDirector) }
    var proponent1 by remember(proposal) {
        val base = proposal.proponent1
        mutableStateOf(
            if (base.fullName.isBlank() && proposal.clientName.isNotBlank()) {
                base.copy(fullName = proposal.clientName, cpf = proposal.clientDocument)
            } else base
        )
    }
    var proponent2 by remember(proposal) { mutableStateOf(proposal.proponent2) }
    var includeProp2 by remember(proposal) { mutableStateOf(proposal.proponent2.hasAnyData()) }
    var discountText by remember(proposal) { mutableStateOf(if (proposal.discount > 0) proposal.discount.toString() else "") }
    var paymentTerms by remember(proposal) { mutableStateOf(proposal.paymentTerms.ifBlank { "Conforme fluxo de pagamento" }) }
    var validityText by remember(proposal) { mutableStateOf(proposal.validityDays.coerceAtLeast(1L).toString()) }
    var status by remember(proposal) { mutableStateOf(proposal.status.ifBlank { "RASCUNHO" }) }
    var notes by remember(proposal) { mutableStateOf(proposal.notes) }
    var sigProp1 by remember(proposal) { mutableStateOf(proposal.signatureProponent1Base64) }
    var sigProp2 by remember(proposal) { mutableStateOf(proposal.signatureProponent2Base64) }
    var sigBroker by remember(proposal) { mutableStateOf(proposal.signatureBrokerBase64) }
    var activeSignatureTarget by remember { mutableStateOf<String?>(null) }
    var showFlowGenerator by remember { mutableStateOf(false) }
    var showClientPicker by remember { mutableStateOf(false) }
    var validationError by remember(proposal) { mutableStateOf<String?>(null) }

    val itemsState = remember(proposal) {
        mutableStateListOf<EditableItem>().apply {
            if (proposal.items.isEmpty()) add(EditableItem(description = "Ato / Sinal"))
            else proposal.items.forEach {
                add(
                    EditableItem(
                        description = it.description,
                        qtyText = if (it.quantity % 1.0 == 0.0) it.quantity.toInt().toString() else it.quantity.toString(),
                        priceText = if (it.unitPrice > 0) it.unitPrice.toString() else "",
                        dueDate = it.dueDate
                    )
                )
            }
        }
    }

    val subtotal = itemsState.sumOf { parsePtBrDouble(it.qtyText) * parsePtBrDouble(it.priceText) }
    val discountVal = parsePtBrDouble(discountText).coerceIn(0.0, subtotal)
    val total = (subtotal - discountVal).coerceAtLeast(0.0)

    fun buildSnapshot(): CommercialProposal {
        val mappedItems = itemsState.mapNotNull {
            if (it.description.isBlank()) null
            else ProposalItem(
                description = it.description.trim(),
                quantity = parsePtBrDouble(it.qtyText).coerceAtLeast(0.01),
                unitPrice = parsePtBrDouble(it.priceText),
                dueDate = it.dueDate.trim()
            )
        }
        val resolvedClientName = proponent1.fullName.trim().ifBlank { proposal.clientName.trim() }
        val resolvedTitle = title.trim().ifBlank {
            listOfNotNull(
                enterprise.takeIf { it.isNotBlank() },
                unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" }
            ).joinToString(" — ").ifBlank {
                if (resolvedClientName.isNotBlank()) "Proposta — $resolvedClientName" else ""
            }
        }
        return proposal.copy(
            proposalNumber = proposalNumber.trim(),
            proposalDate = proposalDate.trim(),
            clientId = selectedClientId,
            clientName = resolvedClientName,
            clientDocument = proponent1.cpf.trim(),
            title = resolvedTitle,
            enterprise = enterprise.trim(),
            unit = unit.trim(),
            towerBlock = towerBlock.trim(),
            broker1 = broker1.trim(),
            manager1 = manager1.trim(),
            broker2 = broker2.trim(),
            teamDirector = teamDirector.trim(),
            proponent1 = proponent1,
            proponent2 = if (includeProp2) proponent2 else ProponentData(),
            signatureProponent1Base64 = sigProp1,
            signatureProponent2Base64 = if (includeProp2) sigProp2 else "",
            signatureBrokerBase64 = sigBroker,
            items = mappedItems,
            subtotal = subtotal,
            discount = discountVal,
            totalValue = total,
            paymentTerms = paymentTerms.trim(),
            validityDays = (validityText.toLongOrNull() ?: 15L).coerceIn(1L, 365L),
            status = status,
            notes = notes.trim()
        )
    }

    Column(modifier = modifier) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (proposal.id.isBlank()) "Nova Proposta REJ" else "Editar Proposta REJ",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(proposalNumber, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(
                    onClick = { onSendToWebApp(buildSnapshot()) },
                    modifier = Modifier.testTag("send_proposal_webapp_icon")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar proposta para o WebApp", tint = NavyPrimary)
                }
                IconButton(
                    onClick = {
                        val snap = buildSnapshot()
                        PdfFormExporter.exportProposalPdf(context, snap)
                            .onSuccess { intent -> context.startActivity(Intent.createChooser(intent, "Compartilhar PDF da proposta")) }
                            .onFailure { err -> onNotify("Erro ao gerar PDF: ${err.localizedMessage ?: "tente novamente"}") }
                    },
                    modifier = Modifier.testTag("export_proposal_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Gerar PDF da proposta", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(
                    onClick = {
                        val snap = buildSnapshot()
                        val summary = WhatsAppShareHelper.buildProposalSummary(snap)
                        PdfFormExporter.exportProposalPdf(context, snap)
                            .onSuccess { pdfIntent ->
                                WhatsAppShareHelper.sharePdfToWhatsApp(
                                    context = context,
                                    pdfIntent = pdfIntent,
                                    summaryText = summary,
                                    chooserTitle = "Enviar proposta via WhatsApp"
                                )
                            }
                            .onFailure { err -> onNotify("Erro ao gerar PDF: ${err.localizedMessage ?: "tente novamente"}") }
                    },
                    modifier = Modifier.testTag("whatsapp_proposal_button")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = "Enviar PDF e resumo no WhatsApp")
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, "Excluir proposta", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (validationError != null) {
                Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = proposalNumber,
                    onValueChange = { proposalNumber = it },
                    label = { Text("Número") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = proposalDate,
                    onValueChange = { proposalDate = BrazilMasks.maskDate(it) },
                    label = { Text("Data da proposta") },
                    placeholder = { Text("dd/mm/aaaa") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "RASCUNHO" to "Rascunho",
                        "ENVIADA" to "Enviada",
                        "APROVADA" to "Aprovada",
                        "RECUSADA" to "Recusada"
                    )
                ) { (key, label) ->
                    FilterChip(selected = status == key, onClick = { status = key }, label = { Text(label) })
                }
            }

            // 01 DADOS DO IMÓVEL E VENDAS
            SectionHeader("01 — Dados do Imóvel e Vendas")
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; validationError = null },
                label = { Text("Identificação / Título da proposta") },
                placeholder = { Text("Ex: Residencial Horizonte — Unid. 402") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("proposal_title_input")
            )
            OutlinedTextField(
                value = enterprise,
                onValueChange = { enterprise = it },
                label = { Text("Empreendimento") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("proposal_enterprise_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unidade") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = towerBlock,
                    onValueChange = { towerBlock = it },
                    label = { Text("Torre / Bloco") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = broker1,
                    onValueChange = { broker1 = it },
                    label = { Text("Corretor(a) 01") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = manager1,
                    onValueChange = { manager1 = it },
                    label = { Text("Gerente 01") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = broker2,
                    onValueChange = { broker2 = it },
                    label = { Text("Corretor(a) 02") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = teamDirector,
                    onValueChange = { teamDirector = it },
                    label = { Text("Equipe / Diretor") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // 02 DADOS DOS PROPONENTES
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader("02 — Dados dos Proponentes", modifier = Modifier.weight(1f))
                if (clients.isNotEmpty()) {
                    Box {
                        OutlinedButton(onClick = { showClientPicker = true }) {
                            Text("Copiar cliente")
                        }
                        DropdownMenu(expanded = showClientPicker, onDismissRequest = { showClientPicker = false }) {
                            clients.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} ${if (c.documentNumber.isNotBlank()) "(${c.documentNumber})" else ""}") },
                                    onClick = {
                                        selectedClientId = c.id
                                        proponent1 = proponent1.copy(
                                            fullName = c.name,
                                            cpf = c.documentNumber,
                                            rgIssuer = c.rgOrStateReg,
                                            phone = c.phone,
                                            email = c.email,
                                            address = c.street,
                                            numberComplement = listOfNotNull(c.number.takeIf { it.isNotBlank() }, c.complement.takeIf { it.isNotBlank() }).joinToString(" / "),
                                            neighborhood = c.neighborhood,
                                            cityState = listOfNotNull(c.city.takeIf { it.isNotBlank() }, c.state.takeIf { it.isNotBlank() }).joinToString(" / "),
                                            zipCode = c.zipCode
                                        )
                                        showClientPicker = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Incluir Titular 02 / Cônjuge", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = includeProp2, onCheckedChange = { includeProp2 = it })
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val twoColumns = maxWidth >= 680.dp && includeProp2
                if (twoColumns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProponentCardEditor(
                            heading = "TITULAR 01",
                            headerBg = NavyPrimary,
                            headerTextColor = MaterialTheme.colorScheme.onPrimary,
                            proponent = proponent1,
                            onChange = { proponent1 = it; validationError = null },
                            onCepFeedback = onNotify,
                            modifier = Modifier.weight(1f)
                        )
                        ProponentCardEditor(
                            heading = "TITULAR 02 / CÔNJUGE",
                            headerBg = CeruleanAccent,
                            headerTextColor = MaterialTheme.colorScheme.onSecondary,
                            proponent = proponent2,
                            onChange = { proponent2 = it },
                            onCepFeedback = onNotify,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProponentCardEditor(
                            heading = "TITULAR 01",
                            headerBg = NavyPrimary,
                            headerTextColor = MaterialTheme.colorScheme.onPrimary,
                            proponent = proponent1,
                            onChange = { proponent1 = it; validationError = null },
                            onCepFeedback = onNotify
                        )
                        if (includeProp2) {
                            ProponentCardEditor(
                                heading = "TITULAR 02 / CÔNJUGE",
                                headerBg = CeruleanAccent,
                                headerTextColor = MaterialTheme.colorScheme.onSecondary,
                                proponent = proponent2,
                                onChange = { proponent2 = it },
                                onCepFeedback = onNotify
                            )
                        }
                    }
                }
            }

            // 03 FLUXO DE PAGAMENTO DETALHADO
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader("03 — Fluxo (${itemsState.size})", modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = { showFlowGenerator = true },
                    modifier = Modifier.testTag("open_flow_generator_btn")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Gerar")
                }
                OutlinedButton(onClick = { if (itemsState.size < 30) itemsState.add(EditableItem()) }) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Linha")
                }
            }

            itemsState.forEachIndexed { idx, item ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = item.description,
                                onValueChange = { v -> itemsState[idx] = item.copy(description = v) },
                                label = { Text("Descrição da parcela #${idx + 1}") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (itemsState.size > 1) {
                                IconButton(onClick = { itemsState.removeAt(idx) }) {
                                    Icon(Icons.Outlined.Close, "Remover parcela", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = item.qtyText,
                                onValueChange = { v -> itemsState[idx] = item.copy(qtyText = v) },
                                label = { Text("Qtd") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(0.6f)
                            )
                            OutlinedTextField(
                                value = item.priceText,
                                onValueChange = { v -> itemsState[idx] = item.copy(priceText = v) },
                                label = { Text("Unit. (R$)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1.1f)
                            )
                            OutlinedTextField(
                                value = item.dueDate,
                                onValueChange = { v -> itemsState[idx] = item.copy(dueDate = v) },
                                label = { Text("Vencimento") },
                                placeholder = { Text("dd/mm/aa") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        val lineTotal = parsePtBrDouble(item.qtyText) * parsePtBrDouble(item.priceText)
                        Text(
                            "Subtotal: ${formatCurrencyBrl(lineTotal)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.bodyMedium)
                        Text(formatCurrencyBrl(subtotal), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono))
                    }
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text("Desconto (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text("VALOR TOTAL DA PROPOSTA", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            formatCurrencyBrl(total),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono, color = EmeraldSuccess)
                        )
                    }
                }
            }

            // 04 OBSERVAÇÕES E CONDIÇÕES ESPECIAIS
            SectionHeader("04 — Observações e Condições Especiais")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = paymentTerms,
                    onValueChange = { paymentTerms = it },
                    label = { Text("Condições gerais") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = validityText,
                    onValueChange = { validityText = it },
                    label = { Text("Validade (dias)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observações e condições especiais") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            // 05 ASSINATURAS DIGITAIS
            SectionHeader("05 — Assinaturas Digitais (inseridas no PDF)")
            SignatureSlotCard(
                label = "Proponente 01",
                base64Png = sigProp1,
                onSignClick = { activeSignatureTarget = "PROP1" },
                onClearClick = { sigProp1 = "" },
                testTagPrefix = "sig_prop1"
            )
            if (includeProp2) {
                SignatureSlotCard(
                    label = "Proponente 02 / Cônjuge",
                    base64Png = sigProp2,
                    onSignClick = { activeSignatureTarget = "PROP2" },
                    onClearClick = { sigProp2 = "" },
                    testTagPrefix = "sig_prop2"
                )
            }
            SignatureSlotCard(
                label = "Corretor(a) Responsável",
                base64Png = sigBroker,
                onSignClick = { activeSignatureTarget = "BROKER" },
                onClearClick = { sigBroker = "" },
                testTagPrefix = "sig_broker"
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val snap = buildSnapshot()
                        onConvertToForm(snap)
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("convert_proposal_to_form_btn")
                ) {
                    Icon(Icons.Outlined.SwapHoriz, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gerar Ficha", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val snap = buildSnapshot()
                        val summary = WhatsAppShareHelper.buildProposalSummary(snap)
                        PdfFormExporter.exportProposalPdf(context, snap)
                            .onSuccess { pdfIntent ->
                                WhatsAppShareHelper.sharePdfToWhatsApp(
                                    context = context,
                                    pdfIntent = pdfIntent,
                                    summaryText = summary,
                                    chooserTitle = "Enviar proposta via WhatsApp"
                                )
                            }
                            .onFailure { err -> onNotify("Erro ao gerar PDF: ${err.localizedMessage ?: "tente novamente"}") }
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("whatsapp_proposal_footer_btn")
                ) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = {
                    val snap = buildSnapshot()
                    PdfFormExporter.exportProposalPdf(context, snap)
                        .onSuccess { intent -> context.startActivity(Intent.createChooser(intent, "Compartilhar PDF da proposta")) }
                        .onFailure { err -> onNotify("Erro ao gerar PDF: ${err.localizedMessage ?: "tente novamente"}") }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Gerar PDF da proposta (modelo REJ)")
            }
            Button(
                onClick = {
                    val snap = buildSnapshot()
                    if (snap.clientName.isBlank()) {
                        validationError = "Informe o nome do Proponente 01 antes de enviar."
                        return@Button
                    }
                    onSendToWebApp(snap)
                },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("send_proposal_webapp_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Enviar Proposta + Anexos para o WebApp")
            }
            Spacer(Modifier.height(16.dp))
        }

        if (showFlowGenerator) {
            PaymentFlowGeneratorDialog(
                initialBaseDate = proposalDate,
                onDismiss = { showFlowGenerator = false },
                onGenerate = { generatedItems, termsSummary ->
                    itemsState.clear()
                    generatedItems.forEach { itItem ->
                        itemsState.add(
                            EditableItem(
                                description = itItem.description,
                                qtyText = if (itItem.quantity % 1.0 == 0.0) itItem.quantity.toInt().toString() else itItem.quantity.toString(),
                                priceText = itItem.unitPrice.toString(),
                                dueDate = itItem.dueDate
                            )
                        )
                    }
                    if (termsSummary.isNotBlank()) paymentTerms = termsSummary
                    showFlowGenerator = false
                    onNotify("${generatedItems.size} linha(s) de pagamento geradas!")
                }
            )
        }

        activeSignatureTarget?.let { target ->
            val padTitle = when (target) {
                "PROP1" -> "Assinatura do Proponente 01"
                "PROP2" -> "Assinatura do Proponente 02"
                else -> "Assinatura do Corretor(a)"
            }
            SignaturePadDialog(
                title = padTitle,
                onDismiss = { activeSignatureTarget = null },
                onSaveBase64 = { encoded ->
                    when (target) {
                        "PROP1" -> sigProp1 = encoded
                        "PROP2" -> sigProp2 = encoded
                        else -> sigBroker = encoded
                    }
                    activeSignatureTarget = null
                    onNotify("Assinatura capturada! Salve a proposta para gravar na nuvem.")
                }
            )
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancelar") }
                Button(
                    onClick = {
                        val snap = buildSnapshot()
                        if (snap.clientName.isBlank()) {
                            validationError = "Informe pelo menos o nome do Titular 01."
                            return@Button
                        }
                        onSave(snap)
                    },
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_proposal_button")
                ) {
                    Icon(Icons.Outlined.Save, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Salvar proposta")
                }
            }
        }
    }
}
