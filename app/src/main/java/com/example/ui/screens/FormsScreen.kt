package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.BuyerProfile
import com.example.data.model.ClientRecord
import com.example.data.model.CreditAnalysisData
import com.example.data.model.RegistrationForm
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CreditAnalysisEditorSection
import com.example.ui.components.EmptyRecordsState
import com.example.ui.components.FormStatusPill
import com.example.ui.components.RejProponentEditorSection
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.SignatureSlotCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SyncBadge
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary

private val RELATION_OPTIONS = listOf("Cônjuge", "União Estável", "Noivo(a)", "Outros")

@Composable
fun FormsScreen(
    forms: List<RegistrationForm>,
    clients: List<ClientRecord>,
    initialDraft: RegistrationForm?,
    onDraftConsumed: () -> Unit,
    onSaveForm: (RegistrationForm, () -> Unit) -> Unit,
    onDeleteForm: (String) -> Unit,
    onOpenOcr: () -> Unit,
    isAdmin: Boolean = false,
    onConvertToProposal: (RegistrationForm) -> Unit = {},
    onSendToWebApp: (RegistrationForm) -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("TODAS") }
    var editingForm by remember { mutableStateOf<RegistrationForm?>(null) }
    var deleteCandidate by remember { mutableStateOf<RegistrationForm?>(null) }

    LaunchedEffect(initialDraft) {
        if (initialDraft != null) {
            editingForm = initialDraft
            onDraftConsumed()
        }
    }

    val filtered = remember(forms, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        forms.filter { f ->
            val matchStatus = statusFilter == "TODAS" || f.status == statusFilter
            val matchText = q.isEmpty() ||
                f.fullNameOrCompany.lowercase().contains(q) ||
                f.cpfOrCnpj.lowercase().contains(q) ||
                f.creditAnalysis.propertyAddress.lowercase().contains(q) ||
                f.enterprise.lowercase().contains(q) ||
                f.unit.lowercase().contains(q)
            matchStatus && matchText
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplit = maxWidth >= 820.dp

        if (!isSplit && editingForm != null) {
            BackHandler { editingForm = null }
            FormEditorPane(
                form = editingForm!!,
                clients = clients,
                onSave = { updated -> onSaveForm(updated) { editingForm = null } },
                onCancel = { editingForm = null },
                onDelete = editingForm!!.id.takeIf { it.isNotBlank() }?.let { { deleteCandidate = editingForm } },
                onOpenOcr = onOpenOcr,
                onConvertToProposal = onConvertToProposal,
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
                                Text("Fichas Cadastrais", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    "${forms.size} ficha(s) R&J Imóveis",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { editingForm = RegistrationForm() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("new_form_button")
                            ) {
                                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Nova")
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Buscar proponente, CPF, imóvel...") },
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
                            listOf("TODAS" to "Todas", "PENDENTE" to "Pendente", "EM_ANALISE" to "Em análise", "APROVADA" to "Aprovada", "AJUSTES" to "Ajustes")
                                .forEach { (key, label) ->
                                    item(key = key) {
                                        FilterChip(
                                            selected = statusFilter == key,
                                            onClick = { statusFilter = key },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyRecordsState(
                            title = if (forms.isEmpty()) "Nenhuma ficha cadastral" else "Nenhuma ficha encontrada",
                            subtitle = "Preencha o novo modelo R&J Imóveis (2 páginas A4) para financiamento imobiliário com 1º e 2º proponente, análise de crédito e assinaturas.",
                            actionLabel = "Nova ficha",
                            onAction = { editingForm = RegistrationForm() },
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
                            items(filtered, key = { it.id }) { form ->
                                val selected = isSplit && editingForm?.id == form.id && form.id.isNotBlank()
                                Surface(
                                    color = if (selected) CeruleanSoft.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingForm = form }
                                        .testTag("form_item_${form.id}")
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
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusPill(form.personType, CeruleanSoft, NavyPrimary)
                                                FormStatusPill(form.status)
                                            }
                                            SyncBadge(form.syncStatus)
                                        }
                                        Text(
                                            form.fullNameOrCompany,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            form.cpfOrCnpj.ifBlank { "Documento pendente" },
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val propSummary = form.creditAnalysis.propertyAddress.ifBlank { form.enterprise }
                                        val detail = listOfNotNull(
                                            propSummary.takeIf { it.isNotBlank() },
                                            form.creditAnalysis.saleValue.takeIf { it.isNotBlank() }?.let { "Venda R$ $it" }
                                        ).joinToString(" • ")
                                        if (detail.isNotBlank()) {
                                            Text(
                                                detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isAdmin && (form.createdByName.isNotBlank() || form.createdByEmail.isNotBlank())) {
                                            Text(
                                                text = "Corretor: ${form.createdByName.ifBlank { form.createdByEmail }}",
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
                        val active = editingForm
                        if (active == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Selecione uma ficha ou crie uma nova", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(onClick = { editingForm = RegistrationForm() }) {
                                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Nova ficha")
                                    }
                                }
                            }
                        } else {
                            FormEditorPane(
                                form = active,
                                clients = clients,
                                onSave = { updated -> onSaveForm(updated) { editingForm = null } },
                                onCancel = { editingForm = null },
                                onDelete = active.id.takeIf { it.isNotBlank() }?.let { { deleteCandidate = active } },
                                onOpenOcr = onOpenOcr,
                                onConvertToProposal = onConvertToProposal,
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
            title = "Excluir ficha cadastral?",
            message = "Deseja excluir a ficha de \"${target.fullNameOrCompany}\"?",
            onConfirm = {
                onDeleteForm(target.id)
                if (editingForm?.id == target.id) editingForm = null
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormEditorPane(
    form: RegistrationForm,
    clients: List<ClientRecord>,
    onSave: (RegistrationForm) -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
    onOpenOcr: () -> Unit,
    onConvertToProposal: (RegistrationForm) -> Unit,
    onSendToWebApp: (RegistrationForm) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember(form) { mutableIntStateOf(0) }
    var showClientPicker by remember { mutableStateOf(false) }
    var validationError by remember(form) { mutableStateOf<String?>(null) }

    var clientId by remember(form) { mutableStateOf(form.clientId) }
    var status by remember(form) { mutableStateOf(form.status.ifBlank { "PENDENTE" }) }
    var observations by remember(form) { mutableStateOf(form.observations) }
    var sigBuyer1 by remember(form) { mutableStateOf(form.signatureBuyer1Base64) }
    var sigBuyer2 by remember(form) { mutableStateOf(form.signatureBuyer2Base64) }
    var activeSignatureTarget by remember { mutableStateOf<String?>(null) }

    var buyer1 by remember(form) {
        val base = form.buyer1
        mutableStateOf(
            if (!base.hasAnyData() && form.fullNameOrCompany.isNotBlank()) {
                base.copy(
                    fullName = form.fullNameOrCompany,
                    cpf = form.cpfOrCnpj,
                    rg = form.rgOrIe,
                    birthDate = form.birthOrFoundingDate,
                    nationality = form.nationalityOrSegment.ifBlank { "Brasileira" },
                    maritalStatus = form.maritalStatusOrTaxRegime,
                    profession = form.professionOrLegalNature,
                    email = form.email,
                    mobilePhone = form.phone,
                    homePhone = form.secondaryPhone,
                    address = form.fullAddress,
                    zipCode = form.zipCode,
                    formalGrossIncome = form.monthlyIncomeOrRevenue
                )
            } else base
        )
    }
    var buyer2 by remember(form) { mutableStateOf(form.buyer2) }
    var includeBuyer2 by remember(form) { mutableStateOf(form.buyer2.hasAnyData()) }
    var credit by remember(form) { mutableStateOf(form.creditAnalysis) }

    fun buildSnapshot(): RegistrationForm {
        val resolvedName = buyer1.fullName.trim().ifBlank { form.fullNameOrCompany.trim() }
        val resolvedCpf = buyer1.cpf.trim().ifBlank { form.cpfOrCnpj.trim() }
        return form.copy(
            personType = "PF",
            clientId = clientId,
            fullNameOrCompany = resolvedName,
            cpfOrCnpj = resolvedCpf,
            rgOrIe = listOfNotNull(buyer1.rg.takeIf { it.isNotBlank() }, buyer1.rgIssuer.takeIf { it.isNotBlank() }).joinToString(" "),
            birthOrFoundingDate = buyer1.birthDate.trim(),
            nationalityOrSegment = buyer1.nationality.trim(),
            maritalStatusOrTaxRegime = buyer1.maritalStatus.trim(),
            professionOrLegalNature = buyer1.profession.trim(),
            email = buyer1.email.trim(),
            phone = buyer1.mobilePhone.trim().ifBlank { buyer1.homePhone.trim() },
            secondaryPhone = buyer1.homePhone.trim(),
            fullAddress = buyer1.fullAddressLine(),
            zipCode = buyer1.zipCode.trim(),
            cityState = buyer1.cityStateLine(),
            monthlyIncomeOrRevenue = buyer1.formalGrossIncome.trim().ifBlank { buyer1.otherIncomeValue.trim() },
            enterprise = credit.propertyAddress.trim().ifBlank { form.enterprise.trim() },
            unit = form.unit.ifBlank { credit.propertyComplement.trim() },
            observations = observations.trim(),
            status = status,
            buyer1 = buyer1,
            buyer2 = if (includeBuyer2) buyer2 else BuyerProfile(),
            creditAnalysis = credit,
            signatureDateText = listOfNotNull(
                credit.signatureCity.takeIf { it.isNotBlank() },
                credit.signatureDate.takeIf { it.isNotBlank() }
            ).joinToString(" — ").ifBlank { form.signatureDateText },
            signatureBuyer1Base64 = sigBuyer1,
            signatureBuyer2Base64 = if (includeBuyer2) sigBuyer2 else ""
        )
    }

    val tabs = listOf("01 Proponente", "02 Cônjuge / 2º", "03/04 Crédito", "05/06 Assinar")

    Column(modifier = modifier) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (form.id.isBlank()) "Nova Ficha R&J Imóveis" else "Editar Ficha R&J Imóveis",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("Financiamento imobiliário • 2 páginas A4", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(
                    onClick = {
                        val snap = buildSnapshot()
                        PdfFormExporter.exportRegistrationFormPdf(context, snap)
                            .onSuccess { intent -> context.startActivity(Intent.createChooser(intent, "Compartilhar PDF da ficha")) }
                            .onFailure { err -> onNotify("Erro ao gerar PDF: ${err.localizedMessage ?: "tente novamente"}") }
                    },
                    modifier = Modifier.testTag("export_form_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, "Gerar PDF (2 págs)", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(
                    onClick = { onSendToWebApp(buildSnapshot()) },
                    modifier = Modifier.testTag("send_form_webapp_icon")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Enviar ficha para o WebApp", tint = NavyPrimary)
                }
                IconButton(
                    onClick = {
                        val snap = buildSnapshot()
                        val summary = WhatsAppShareHelper.buildFormSummary(snap)
                        PdfFormExporter.exportRegistrationFormPdf(context, snap)
                            .onSuccess { pdfIntent ->
                                WhatsAppShareHelper.sharePdfToWhatsApp(
                                    context = context,
                                    pdfIntent = pdfIntent,
                                    summaryText = summary,
                                    chooserTitle = "Enviar ficha via WhatsApp"
                                )
                            }
                            .onFailure { err -> onNotify("Erro ao gerar PDF: ${err.localizedMessage ?: "tente novamente"}") }
                    },
                    modifier = Modifier.testTag("whatsapp_form_button")
                ) {
                    Icon(Icons.Outlined.Share, "Enviar PDF e resumo no WhatsApp")
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, "Excluir ficha", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        PrimaryScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { index, label ->
                Tab(
                    selected = activeTab == index,
                    onClick = { activeTab = index },
                    text = { Text(label) },
                    modifier = Modifier.testTag("form_tab_$index")
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenOcr, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.DocumentScanner, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Importar OCR")
                        }
                        if (clients.isNotEmpty()) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(onClick = { showClientPicker = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Copiar de cliente", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                DropdownMenu(expanded = showClientPicker, onDismissRequest = { showClientPicker = false }) {
                                    clients.forEach { c ->
                                        DropdownMenuItem(
                                            text = { Text(c.name) },
                                            onClick = {
                                                clientId = c.id
                                                buyer1 = buyer1.copy(
                                                    fullName = c.name,
                                                    cpf = c.documentNumber,
                                                    rg = c.rgOrStateReg,
                                                    email = c.email,
                                                    mobilePhone = c.phone,
                                                    address = listOfNotNull(c.street.takeIf { it.isNotBlank() }, c.number.takeIf { it.isNotBlank() }?.let { "nº $it" }).joinToString(", "),
                                                    complement = c.complement,
                                                    neighborhood = c.neighborhood,
                                                    city = c.city,
                                                    state = c.state,
                                                    zipCode = c.zipCode
                                                )
                                                validationError = null
                                                showClientPicker = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text("Status da ficha", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PENDENTE" to "Pendente", "EM_ANALISE" to "Em análise", "APROVADA" to "Aprovada", "AJUSTES" to "Ajustes")
                            .forEach { (k, l) ->
                                FilterChip(selected = status == k, onClick = { status = k }, label = { Text(l) })
                            }
                    }

                    RejProponentEditorSection(
                        prefixTag = "buyer1",
                        buyer = buyer1,
                        onChange = { buyer1 = it; validationError = null },
                        isRequiredName = true,
                        validationError = validationError,
                        onCepFeedback = onNotify
                    )
                }

                1 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Incluir Segundo Proponente", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = includeBuyer2, onCheckedChange = { includeBuyer2 = it })
                    }
                    if (includeBuyer2) {
                        Text("Vínculo com o 1º Proponente", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RELATION_OPTIONS.forEach { rel ->
                                FilterChip(
                                    selected = credit.secondProponentRelation.equals(rel, true) ||
                                        buyer2.relationshipToProponent1.equals(rel, true),
                                    onClick = {
                                        credit = credit.copy(secondProponentRelation = rel)
                                        buyer2 = buyer2.copy(relationshipToProponent1 = rel)
                                    },
                                    label = { Text(rel) }
                                )
                            }
                        }
                        RejProponentEditorSection(
                            prefixTag = "buyer2",
                            buyer = buyer2,
                            onChange = { buyer2 = it },
                            isRequiredName = false,
                            onCepFeedback = onNotify
                        )
                    } else {
                        Text(
                            "Ative a opção acima para preencher os dados do Cônjuge, União Estável, Noivo(a) ou outro segundo proponente.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                2 -> {
                    CreditAnalysisEditorSection(
                        credit = credit,
                        onChange = { credit = it }
                    )
                }

                3 -> {
                    SectionHeader("05 — Declaração, Autorização e Assinaturas")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "O(s) Proponente(s) declara(m) que as informações prestadas são corretas e verdadeiras e autoriza(m) consulta cadastral nos Órgãos de Proteção de Crédito (Segan / Serasa ou outros), com sigilo garantido.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = credit.signatureCity,
                            onValueChange = { credit = credit.copy(signatureCity = it) },
                            label = { Text("Local") },
                            placeholder = { Text("São Paulo") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = credit.signatureDate,
                            onValueChange = { credit = credit.copy(signatureDate = BrazilMasks.maskDate(it)) },
                            label = { Text("Data") },
                            placeholder = { Text("dd/mm/aaaa") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SignatureSlotCard(
                        label = "Primeiro Proponente",
                        base64Png = sigBuyer1,
                        onSignClick = { activeSignatureTarget = "BUYER1" },
                        onClearClick = { sigBuyer1 = "" },
                        testTagPrefix = "sig_buyer1"
                    )
                    if (includeBuyer2) {
                        SignatureSlotCard(
                            label = "Segundo Proponente",
                            base64Png = sigBuyer2,
                            onSignClick = { activeSignatureTarget = "BUYER2" },
                            onClearClick = { sigBuyer2 = "" },
                            testTagPrefix = "sig_buyer2"
                        )
                    }

                    SectionHeader("06 — Observações")
                    OutlinedTextField(
                        value = observations,
                        onValueChange = { observations = it },
                        label = { Text("Observações") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onConvertToProposal(buildSnapshot()) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("convert_form_to_proposal_btn")
                        ) {
                            Icon(Icons.Outlined.SwapHoriz, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gerar Proposta", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val snap = buildSnapshot()
                                val summary = WhatsAppShareHelper.buildFormSummary(snap)
                                PdfFormExporter.exportRegistrationFormPdf(context, snap)
                                    .onSuccess { pdfIntent ->
                                        WhatsAppShareHelper.sharePdfToWhatsApp(
                                            context = context,
                                            pdfIntent = pdfIntent,
                                            summaryText = summary,
                                            chooserTitle = "Enviar ficha via WhatsApp"
                                        )
                                    }
                                    .onFailure { err -> onNotify("Erro ao gerar PDF: ${err.localizedMessage ?: "tente novamente"}") }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("whatsapp_form_footer_btn")
                        ) {
                            Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val snap = buildSnapshot()
                            PdfFormExporter.exportRegistrationFormPdf(context, snap)
                                .onSuccess { intent -> context.startActivity(Intent.createChooser(intent, "Compartilhar PDF da ficha")) }
                                .onFailure { err -> onNotify("Erro ao gerar PDF: ${err.localizedMessage ?: "tente novamente"}") }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Gerar PDF (2 págs R&J Imóveis)")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        activeSignatureTarget?.let { target ->
            SignaturePadDialog(
                title = if (target == "BUYER1") "Assinatura — Primeiro Proponente" else "Assinatura — Segundo Proponente",
                onDismiss = { activeSignatureTarget = null },
                onSaveBase64 = { encoded ->
                    if (target == "BUYER1") sigBuyer1 = encoded else sigBuyer2 = encoded
                    activeSignatureTarget = null
                    onNotify("Assinatura capturada! Salve a ficha para gravar na nuvem.")
                }
            )
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(0.8f).height(48.dp)
                    ) { Text("Voltar") }
                    Button(
                        onClick = {
                            val snap = buildSnapshot()
                            if (snap.fullNameOrCompany.isBlank()) {
                                validationError = "Informe o nome completo do 1º Proponente."
                                activeTab = 0
                                return@Button
                            }
                            onSave(snap)
                        },
                        modifier = Modifier.weight(1.1f).height(48.dp).testTag("save_form_button")
                    ) {
                        Icon(Icons.Outlined.Save, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salvar", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val snap = buildSnapshot()
                            if (snap.fullNameOrCompany.isBlank()) {
                                validationError = "Informe o nome completo do 1º Proponente."
                                activeTab = 0
                                return@Button
                            }
                            onSendToWebApp(snap)
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier.weight(1.15f).height(48.dp).testTag("send_form_webapp_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enviar", maxLines = 1)
                    }
                }
            }
        }
    }
}
