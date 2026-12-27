package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AttachmentProcessor
import com.example.core.formatCurrencyBrl
import com.example.data.model.AttachmentCategories
import com.example.data.model.CommercialProposal
import com.example.data.model.LocalAttachmentDraft
import com.example.data.model.RegistrationForm
import com.example.ui.theme.CeruleanAccent
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.NavyPrimary
import com.example.viewmodel.SendDossierProgress

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SendToWebAppSheet(
    proposals: List<CommercialProposal>,
    forms: List<RegistrationForm>,
    initialProposal: CommercialProposal?,
    initialForm: RegistrationForm?,
    progress: SendDossierProgress,
    onSend: (
        proposal: CommercialProposal?,
        form: RegistrationForm?,
        attachments: List<LocalAttachmentDraft>,
        notes: String,
        autoAttachPdfs: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedProposal by remember(initialProposal) { mutableStateOf(initialProposal) }
    var selectedForm by remember(initialForm) { mutableStateOf(initialForm) }
    var autoAttachPdfs by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var attachments by remember { mutableStateOf<List<LocalAttachmentDraft>>(emptyList()) }
    var showProposalMenu by remember { mutableStateOf(false) }
    var showFormMenu by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val added = uris.take((12 - attachments.size).coerceAtLeast(0)).map { uri ->
                val (name, size) = AttachmentProcessor.resolveDisplayNameAndSize(context, uri)
                val mime = AttachmentProcessor.resolveMimeType(context, uri, name)
                val guessedCategory = when {
                    name.contains("rg", true) || name.contains("cnh", true) -> "RG_CNH"
                    name.contains("cpf", true) -> "CPF"
                    name.contains("resid", true) || name.contains("endereco", true) || name.contains("luz", true) || name.contains("agua", true) -> "COMPROVANTE_RESIDENCIA"
                    name.contains("holerite", true) || name.contains("renda", true) || name.contains("irpf", true) || name.contains("extrato", true) -> "COMPROVANTE_RENDA"
                    else -> "DOC_ANEXO"
                }
                LocalAttachmentDraft(
                    uriString = uri.toString(),
                    fileName = name,
                    mimeType = mime,
                    category = guessedCategory,
                    sizeBytes = size
                )
            }
            attachments = attachments + added
        }
    }

    val totalDocsToSend = (if (autoAttachPdfs && selectedProposal != null) 1 else 0) +
        (if (autoAttachPdfs && selectedForm != null) 1 else 0) +
        attachments.size

    ModalBottomSheet(
        onDismissRequest = { if (!progress.isSending) onDismiss() },
        sheetState = sheetState,
        modifier = Modifier.testTag("send_webapp_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Enviar para o WebApp",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Text(
                        "Envia automaticamente Proposta, Ficha Cadastral e anexos para o painel da equipe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !progress.isSending,
                    modifier = Modifier.testTag("close_send_sheet_btn")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Fechar")
                }
            }

            HorizontalDivider()

            // Proposta Comercial selector
            Surface(
                color = if (selectedProposal != null) CeruleanSoft.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (selectedProposal != null) CeruleanAccent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = CeruleanAccent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Proposta Comercial", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                val sp = selectedProposal
                                Text(
                                    text = if (sp != null) {
                                        val cli = sp.proponent1.fullName.ifBlank { sp.clientName }.ifBlank { "Sem nome" }
                                        "${sp.proposalNumber.ifBlank { "Rascunho" }} • $cli" +
                                            if (sp.totalValue > 0) " • ${formatCurrencyBrl(sp.totalValue)}" else ""
                                    } else "Nenhuma selecionada (opcional)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row {
                            if (selectedProposal != null) {
                                IconButton(
                                    onClick = { selectedProposal = null },
                                    enabled = !progress.isSending
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Remover proposta")
                                }
                            }
                            OutlinedButton(
                                onClick = { showProposalMenu = true },
                                enabled = !progress.isSending && (proposals.isNotEmpty() || initialProposal != null),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (selectedProposal == null) "Escolher" else "Trocar")
                            }
                            DropdownMenu(
                                expanded = showProposalMenu,
                                onDismissRequest = { showProposalMenu = false }
                            ) {
                                val options = buildList {
                                    if (initialProposal != null && proposals.none { it.id == initialProposal.id && it.id.isNotBlank() }) {
                                        add(initialProposal)
                                    }
                                    addAll(proposals)
                                }
                                options.forEach { prop ->
                                    val cli = prop.proponent1.fullName.ifBlank { prop.clientName }.ifBlank { "Sem nome" }
                                    DropdownMenuItem(
                                        text = { Text("${prop.proposalNumber.ifBlank { "Atual" }} — $cli", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        onClick = {
                                            selectedProposal = prop
                                            showProposalMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Ficha Cadastral selector
            Surface(
                color = if (selectedForm != null) CeruleanSoft.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (selectedForm != null) CeruleanAccent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Assignment, contentDescription = null, tint = CeruleanAccent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Ficha Cadastral R&J", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                val sf = selectedForm
                                Text(
                                    text = if (sf != null) {
                                        val cli = sf.buyer1.fullName.ifBlank { sf.fullNameOrCompany }.ifBlank { "Sem nome" }
                                        listOfNotNull(cli, sf.enterprise.takeIf { it.isNotBlank() }).joinToString(" • ")
                                    } else "Nenhuma selecionada (opcional)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row {
                            if (selectedForm != null) {
                                IconButton(
                                    onClick = { selectedForm = null },
                                    enabled = !progress.isSending
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Remover ficha")
                                }
                            }
                            OutlinedButton(
                                onClick = { showFormMenu = true },
                                enabled = !progress.isSending && (forms.isNotEmpty() || initialForm != null),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (selectedForm == null) "Escolher" else "Trocar")
                            }
                            DropdownMenu(
                                expanded = showFormMenu,
                                onDismissRequest = { showFormMenu = false }
                            ) {
                                val options = buildList {
                                    if (initialForm != null && forms.none { it.id == initialForm.id && it.id.isNotBlank() }) {
                                        add(initialForm)
                                    }
                                    addAll(forms)
                                }
                                options.forEach { form ->
                                    val cli = form.buyer1.fullName.ifBlank { form.fullNameOrCompany }.ifBlank { "Sem nome" }
                                    DropdownMenuItem(
                                        text = { Text(cli, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        onClick = {
                                            selectedForm = form
                                            showFormMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Auto-attach official PDFs switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !progress.isSending) { autoAttachPdfs = !autoAttachPdfs }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Gerar e anexar PDFs oficiais automaticamente", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Cria os PDFs com logo e assinatura da Proposta e da Ficha para download direto no painel web.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoAttachPdfs,
                    onCheckedChange = { autoAttachPdfs = it },
                    enabled = !progress.isSending,
                    modifier = Modifier.testTag("toggle_auto_pdfs")
                )
            }

            // Documentos Anexos
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Documentos anexos (${attachments.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { filePickerLauncher.launch(arrayOf("image/*", "application/pdf")) },
                        enabled = !progress.isSending && attachments.size < 12,
                        modifier = Modifier.height(48.dp).testTag("pick_attachments_btn")
                    ) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Anexar fotos / PDF")
                    }
                }

                if (attachments.isEmpty()) {
                    Text(
                        "Adicione RG/CNH, CPF, comprovante de residência, holerite ou outros PDFs/imagens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    attachments.forEach { att ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            if (att.mimeType == "application/pdf") Icons.Outlined.PictureAsPdf else Icons.Outlined.PhotoLibrary,
                                            contentDescription = null,
                                            tint = CeruleanAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(att.fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val sz = AttachmentProcessor.formatSize(att.sizeBytes)
                                            Text(
                                                listOfNotNull(AttachmentCategories.labelFor(att.category), sz.takeIf { it.isNotBlank() }).joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { attachments = attachments.filterNot { it.id == att.id } },
                                        enabled = !progress.isSending
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover anexo")
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    AttachmentCategories.options.forEach { (code, label) ->
                                        FilterChip(
                                            selected = att.category == code,
                                            enabled = !progress.isSending,
                                            onClick = {
                                                attachments = attachments.map {
                                                    if (it.id == att.id) it.copy(category = code) else it
                                                }
                                            },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                enabled = !progress.isSending,
                label = { Text("Observação para a Secretaria (opcional)") },
                placeholder = { Text("Ex.: Documentos completos para análise Caixa") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("send_notes_input")
            )

            if (!progress.lastError.isNullOrBlank()) {
                ErrorBanner(progress.lastError)
            }

            if (progress.isSending) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        progress.progressText.ifBlank { "Enviando..." },
                        style = MaterialTheme.typography.bodySmall,
                        color = CeruleanAccent,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Button(
                onClick = {
                    onSend(selectedProposal, selectedForm, attachments, notes, autoAttachPdfs)
                },
                enabled = !progress.isSending && (selectedProposal != null || selectedForm != null || attachments.isNotEmpty()),
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_send_webapp_btn")
            ) {
                if (progress.isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Enviando...")
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (totalDocsToSend > 0) "Enviar para WebApp ($totalDocsToSend arquivo(s))"
                        else "Enviar para WebApp"
                    )
                }
            }
        }
    }
}
