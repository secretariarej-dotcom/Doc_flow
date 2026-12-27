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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.PdfFormExporter
import com.example.data.model.AttorneyData
import com.example.data.model.BuyerProfile
import com.example.data.model.ClientRecord
import com.example.data.model.RegistrationForm
import com.example.ui.components.BuyerProfileEditorSection
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyRecordsState
import com.example.ui.components.FormStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SyncBadge
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary

private val ATTACHED_DOC_CHECKLIST = listOf(
    "Documentos de Identidade",
    "CPF",
    "Comprovante de residência",
    "Certidão de estado civil",
    "Comprovante de Renda",
    "Extrato de FGTS",
    "Carteira de trabalho",
    "Declaração de Imposto de Renda"
)

private val PURCHASE_GOALS = listOf("Investimento", "Filhos", "Moradia", "Outros")

@Composable
fun FormsScreen(
    forms: List<RegistrationForm>,
    clients: List<ClientRecord>,
    initialDraft: RegistrationForm?,
    onDraftConsumed: () -> Unit,
    onSaveForm: (RegistrationForm, () -> Unit) -> Unit,
    onDeleteForm: (String) -> Unit,
    onOpenOcr: () -> Unit,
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
                                    "${forms.size} ficha(s) Plano&Plano",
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
                            placeholder = { Text("Buscar nome, CPF, empreendimento...") },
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
                            subtitle = "Preencha o modelo completo Plano&Plano (4 páginas A4) com 1º e 2º comprador, patrimônio, FGTS e procurador.",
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
                                        val detail = listOfNotNull(
                                            form.enterprise.takeIf { it.isNotBlank() },
                                            form.tower.takeIf { it.isNotBlank() },
                                            form.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" }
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
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember(form) { mutableIntStateOf(0) }
    var showClientPicker by remember { mutableStateOf(false) }
    var validationError by remember(form) { mutableStateOf<String?>(null) }

    var clientId by remember(form) { mutableStateOf(form.clientId) }
    var personType by remember(form) { mutableStateOf(form.personType.ifBlank { "PF" }) }
    var status by remember(form) { mutableStateOf(form.status.ifBlank { "PENDENTE" }) }
    var howFound by remember(form) { mutableStateOf(form.howFoundEnterprise) }
    var purchaseGoal by remember(form) { mutableStateOf(form.purchaseGoal.ifBlank { "Moradia" }) }
    var purchaseGoalOther by remember(form) { mutableStateOf(form.purchaseGoalOther) }
    var attachedDocs by remember(form) { mutableStateOf(form.attachedDocs) }
    var enterprise by remember(form) { mutableStateOf(form.enterprise) }
    var tower by remember(form) { mutableStateOf(form.tower) }
    var unit by remember(form) { mutableStateOf(form.unit) }
    var salesCompany by remember(form) { mutableStateOf(form.salesCompany) }
    var brokerName by remember(form) { mutableStateOf(form.brokerName) }
    var brokerPhone by remember(form) { mutableStateOf(form.brokerPhone) }
    var managerName by remember(form) { mutableStateOf(form.managerName) }
    var managerPhone by remember(form) { mutableStateOf(form.managerPhone) }
    var signatureDateText by remember(form) { mutableStateOf(form.signatureDateText) }
    var observations by remember(form) { mutableStateOf(form.observations) }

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
    var attorney by remember(form) { mutableStateOf(form.attorney) }
    var includeAttorney by remember(form) { mutableStateOf(form.attorney.hasAnyData()) }

    fun buildSnapshot(): RegistrationForm {
        val resolvedName = buyer1.fullName.trim().ifBlank { form.fullNameOrCompany.trim() }
        val resolvedCpf = buyer1.cpf.trim().ifBlank { form.cpfOrCnpj.trim() }
        val firstAcc = buyer1.checkingAccounts.firstOrNull()
        return form.copy(
            personType = personType,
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
            monthlyIncomeOrRevenue = buyer1.formalGrossIncome.trim().ifBlank { buyer1.informalGrossIncome.trim() },
            bankName = firstAcc?.bank?.trim().orEmpty(),
            commercialRef1 = listOfNotNull(buyer1.ref1Name.takeIf { it.isNotBlank() }, buyer1.ref1Phone.takeIf { it.isNotBlank() }).joinToString(" "),
            commercialRef2 = listOfNotNull(buyer1.ref2Name.takeIf { it.isNotBlank() }, buyer1.ref2Phone.takeIf { it.isNotBlank() }).joinToString(" "),
            observations = observations.trim(),
            status = status,
            howFoundEnterprise = howFound.trim(),
            purchaseGoal = purchaseGoal,
            purchaseGoalOther = purchaseGoalOther.trim(),
            attachedDocs = attachedDocs,
            enterprise = enterprise.trim(),
            tower = tower.trim(),
            unit = unit.trim(),
            salesCompany = salesCompany.trim(),
            brokerName = brokerName.trim(),
            brokerPhone = brokerPhone.trim(),
            managerName = managerName.trim(),
            managerPhone = managerPhone.trim(),
            buyer1 = buyer1,
            buyer2 = if (includeBuyer2) buyer2 else BuyerProfile(),
            attorney = if (includeAttorney) attorney else AttorneyData(),
            signatureDateText = signatureDateText.trim()
        )
    }

    val tabs = listOf("Cabeçalho", "1º Comprador", "2º Comprador", "Procurador")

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
                        if (form.id.isBlank()) "Nova Ficha Plano&Plano" else "Editar Ficha Plano&Plano",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("Modelo completo • 4 páginas A4", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Icon(Icons.Outlined.PictureAsPdf, "Gerar PDF (4 págs)", tint = MaterialTheme.colorScheme.primary)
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
            if (validationError != null) {
                Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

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
                                                personType = c.personType
                                                buyer1 = buyer1.copy(
                                                    fullName = c.name,
                                                    cpf = c.documentNumber,
                                                    rg = c.rgOrStateReg,
                                                    email = c.email,
                                                    mobilePhone = c.phone,
                                                    address = c.street,
                                                    number = c.number,
                                                    complement = c.complement,
                                                    neighborhood = c.neighborhood,
                                                    city = c.city,
                                                    state = c.state,
                                                    zipCode = c.zipCode
                                                )
                                                validationError = null
                                                showClientPicker = false
                                                activeTab = 1
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val opts = listOf("PF" to "Pessoa Física", "PJ" to "Pessoa Jurídica")
                        opts.forEachIndexed { index, (value, label) ->
                            SegmentedButton(
                                selected = personType == value,
                                onClick = { personType = value },
                                shape = SegmentedButtonDefaults.itemShape(index, opts.size)
                            ) { Text(label) }
                        }
                    }

                    Text("Status da análise", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PENDENTE" to "Pendente", "EM_ANALISE" to "Em análise", "APROVADA" to "Aprovada", "AJUSTES" to "Ajustes")
                            .forEach { (k, l) ->
                                FilterChip(selected = status == k, onClick = { status = k }, label = { Text(l) })
                            }
                    }

                    SectionHeader("Empreendimento & Vendas")
                    OutlinedTextField(
                        value = howFound,
                        onValueChange = { howFound = it },
                        label = { Text("Como você conheceu este empreendimento?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Objetivo da compra", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PURCHASE_GOALS.forEach { goal ->
                            FilterChip(selected = purchaseGoal == goal, onClick = { purchaseGoal = goal }, label = { Text(goal) })
                        }
                    }
                    if (purchaseGoal == "Outros") {
                        OutlinedTextField(
                            value = purchaseGoalOther,
                            onValueChange = { purchaseGoalOther = it },
                            label = { Text("Especifique o objetivo") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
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
                            value = tower,
                            onValueChange = { tower = it },
                            label = { Text("Torre") },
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
                        value = salesCompany,
                        onValueChange = { salesCompany = it },
                        label = { Text("Empresa de vendas") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = brokerName,
                            onValueChange = { brokerName = it },
                            label = { Text("Corretor") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = brokerPhone,
                            onValueChange = { brokerPhone = it },
                            label = { Text("Telefone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = managerName,
                            onValueChange = { managerName = it },
                            label = { Text("Gerente") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = managerPhone,
                            onValueChange = { managerPhone = it },
                            label = { Text("Telefone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SectionHeader("Documentos Anexos")
                    ATTACHED_DOC_CHECKLIST.forEach { doc ->
                        val checked = attachedDocs.contains(doc)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    attachedDocs = if (isChecked) (attachedDocs + doc).distinct()
                                    else attachedDocs.filterNot { it == doc }
                                }
                            )
                            Text(doc, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    SectionHeader("Assinatura & Observações")
                    OutlinedTextField(
                        value = signatureDateText,
                        onValueChange = { signatureDateText = it },
                        label = { Text("Local e data de assinatura") },
                        placeholder = { Text("São Paulo, 27 de dezembro de 2026") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = observations,
                        onValueChange = { observations = it },
                        label = { Text("Observações / parecer") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                        Text("Gerar PDF (4 págs Plano&Plano)")
                    }
                }

                1 -> {
                    BuyerProfileEditorSection(
                        prefixTag = "buyer1",
                        buyer = buyer1,
                        onChange = { buyer1 = it; validationError = null },
                        isRequiredName = true,
                        validationError = validationError
                    )
                }

                2 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Incluir Segundo Comprador", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = includeBuyer2, onCheckedChange = { includeBuyer2 = it })
                    }
                    if (includeBuyer2) {
                        BuyerProfileEditorSection(
                            prefixTag = "buyer2",
                            buyer = buyer2,
                            onChange = { buyer2 = it },
                            isRequiredName = false
                        )
                    } else {
                        Text(
                            "Ative a opção acima para preencher os dados completos do 2º comprador (páginas 3 e 4 do PDF).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                3 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Incluir Dados do Procurador", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = includeAttorney, onCheckedChange = { includeAttorney = it })
                    }
                    if (includeAttorney) {
                        Text(
                            "Para clientes residentes em outros estados ou no exterior, as correspondências serão remetidas ao procurador.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = attorney.fullName,
                            onValueChange = { attorney = attorney.copy(fullName = it) },
                            label = { Text("Nome completo (sem abreviações)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = attorney.fatherName,
                            onValueChange = { attorney = attorney.copy(fatherName = it) },
                            label = { Text("Filiação — Nome do pai") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = attorney.motherName,
                            onValueChange = { attorney = attorney.copy(motherName = it) },
                            label = { Text("Filiação — Nome da mãe") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = attorney.address,
                                onValueChange = { attorney = attorney.copy(address = it) },
                                label = { Text("Endereço") },
                                singleLine = true,
                                modifier = Modifier.weight(1.7f)
                            )
                            OutlinedTextField(
                                value = attorney.number,
                                onValueChange = { attorney = attorney.copy(number = it) },
                                label = { Text("Nº") },
                                singleLine = true,
                                modifier = Modifier.weight(0.6f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = attorney.complement,
                                onValueChange = { attorney = attorney.copy(complement = it) },
                                label = { Text("Complemento") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = attorney.city,
                                onValueChange = { attorney = attorney.copy(city = it) },
                                label = { Text("Cidade") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = attorney.state,
                                onValueChange = { attorney = attorney.copy(state = it.uppercase().take(2)) },
                                label = { Text("UF") },
                                singleLine = true,
                                modifier = Modifier.weight(0.55f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = attorney.nationality,
                                onValueChange = { attorney = attorney.copy(nationality = it) },
                                label = { Text("Nacionalidade") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = attorney.profession,
                                onValueChange = { attorney = attorney.copy(profession = it) },
                                label = { Text("Profissão") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = attorney.birthDate,
                                onValueChange = { attorney = attorney.copy(birthDate = it) },
                                label = { Text("Data nascimento") },
                                placeholder = { Text("dd/mm/aaaa") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1.2f)) {
                                listOf("Masculino", "Feminino").forEach { g ->
                                    FilterChip(selected = attorney.gender == g, onClick = { attorney = attorney.copy(gender = g) }, label = { Text(g) })
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = attorney.homePhone,
                                onValueChange = { attorney = attorney.copy(homePhone = it) },
                                label = { Text("Tel. Residencial") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = attorney.mobilePhone,
                                onValueChange = { attorney = attorney.copy(mobilePhone = it) },
                                label = { Text("Celular") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = attorney.workPhone,
                                onValueChange = { attorney = attorney.copy(workPhone = it) },
                                label = { Text("Tel. Comercial") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = attorney.email,
                                onValueChange = { attorney = attorney.copy(email = it) },
                                label = { Text("E-mail") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    } else {
                        Text(
                            "Ative caso o comprador utilize procurador para correspondências no Brasil.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancelar") }
                Button(
                    onClick = {
                        val snap = buildSnapshot()
                        if (snap.fullNameOrCompany.isBlank()) {
                            validationError = "Informe o nome completo do 1º Comprador."
                            activeTab = 1
                            return@Button
                        }
                        onSave(snap)
                    },
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_form_button")
                ) {
                    Icon(Icons.Outlined.Save, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Salvar ficha")
                }
            }
        }
    }
}
