package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BrazilMasks
import com.example.core.formatTimestampPtBr
import com.example.data.model.ClientRecord
import com.example.data.remote.ViaCepService
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyRecordsState
import com.example.ui.components.SectionHeader
import com.example.ui.components.SourcePill
import com.example.ui.components.StatusPill
import com.example.ui.components.SyncBadge
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import kotlinx.coroutines.launch

@Composable
fun ClientsScreen(
    clients: List<ClientRecord>,
    initialDraft: ClientRecord?,
    onDraftConsumed: () -> Unit,
    onSaveClient: (ClientRecord, () -> Unit) -> Unit,
    onDeleteClient: (String) -> Unit,
    onOpenOcr: () -> Unit,
    onCreateProposalForClient: (ClientRecord) -> Unit,
    onCreateFormForClient: (ClientRecord) -> Unit,
    isAdmin: Boolean = false,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("TODOS") }
    var editingClient by remember { mutableStateOf<ClientRecord?>(null) }
    var deleteCandidate by remember { mutableStateOf<ClientRecord?>(null) }

    LaunchedEffect(initialDraft) {
        if (initialDraft != null) {
            editingClient = initialDraft
            onDraftConsumed()
        }
    }

    val filtered = remember(clients, searchQuery, typeFilter) {
        val q = searchQuery.trim().lowercase()
        clients.filter { client ->
            val matchType = typeFilter == "TODOS" || client.personType == typeFilter
            val matchText = q.isEmpty() ||
                client.name.lowercase().contains(q) ||
                client.tradeName.lowercase().contains(q) ||
                client.documentNumber.lowercase().contains(q) ||
                client.email.lowercase().contains(q) ||
                client.city.lowercase().contains(q)
            matchType && matchText
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplit = maxWidth >= 820.dp

        if (!isSplit && editingClient != null) {
            BackHandler { editingClient = null }
            ClientEditorPane(
                client = editingClient!!,
                onSave = { updated ->
                    onSaveClient(updated) { editingClient = null }
                },
                onCancel = { editingClient = null },
                onDelete = editingClient!!.id.takeIf { it.isNotBlank() }?.let {
                    { deleteCandidate = editingClient }
                },
                onCreateProposal = editingClient!!.id.takeIf { it.isNotBlank() }?.let {
                    { onCreateProposalForClient(editingClient!!) }
                },
                onCreateForm = editingClient!!.id.takeIf { it.isNotBlank() }?.let {
                    { onCreateFormForClient(editingClient!!) }
                },
                onOpenOcr = onOpenOcr,
                onNotify = onNotify,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                // List Pane
                Column(
                    modifier = Modifier
                        .weight(if (isSplit) 0.46f else 1f)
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
                                Text("Clientes", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    "${clients.size} registro(s) na nuvem",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { editingClient = ClientRecord() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("new_client_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Novo")
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Buscar por nome, CPF/CNPJ, cidade...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Limpar busca")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("TODOS" to "Todos", "PF" to "Pessoa Física", "PJ" to "Pessoa Jurídica").forEach { (key, label) ->
                                FilterChip(
                                    selected = typeFilter == key,
                                    onClick = { typeFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyRecordsState(
                            title = if (clients.isEmpty()) "Nenhum cliente cadastrado" else "Nenhum resultado encontrado",
                            subtitle = if (clients.isEmpty()) {
                                "Cadastre manualmente ou use o OCR para ler RG, CNH ou Cartão CNPJ."
                            } else {
                                "Tente ajustar sua busca ou filtro PF/PJ."
                            },
                            actionLabel = "Novo cliente",
                            onAction = { editingClient = ClientRecord() },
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
                            items(filtered, key = { it.id }) { client ->
                                val selected = isSplit && editingClient?.id == client.id && client.id.isNotBlank()
                                Surface(
                                    color = if (selected) CeruleanSoft.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingClient = client }
                                        .testTag("client_item_${client.id}")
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
                                                StatusPill(client.personType, CeruleanSoft, NavyPrimary)
                                                SourcePill(client.source)
                                            }
                                            SyncBadge(client.syncStatus)
                                        }
                                        Text(
                                            text = client.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (client.documentNumber.isNotBlank()) {
                                            Text(
                                                text = client.documentNumber,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val meta = listOfNotNull(
                                            client.phone.takeIf { it.isNotBlank() },
                                            client.city.takeIf { it.isNotBlank() }?.let {
                                                if (client.state.isNotBlank()) "$it/${client.state}" else it
                                            }
                                        ).joinToString(" • ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isAdmin && (client.createdByName.isNotBlank() || client.createdByEmail.isNotBlank())) {
                                            Text(
                                                text = "Corretor: ${client.createdByName.ifBlank { client.createdByEmail }}",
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

                // Detail/Editor Pane on Wide Screens
                if (isSplit) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    ) {
                        val active = editingClient
                        if (active == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Selecione um cliente ou clique em Novo", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(onClick = { editingClient = ClientRecord() }) {
                                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Cadastrar cliente")
                                    }
                                }
                            }
                        } else {
                            ClientEditorPane(
                                client = active,
                                onSave = { updated -> onSaveClient(updated) { editingClient = null } },
                                onCancel = { editingClient = null },
                                onDelete = active.id.takeIf { it.isNotBlank() }?.let { { deleteCandidate = active } },
                                onCreateProposal = active.id.takeIf { it.isNotBlank() }?.let { { onCreateProposalForClient(active) } },
                                onCreateForm = active.id.takeIf { it.isNotBlank() }?.let { { onCreateFormForClient(active) } },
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
            title = "Excluir cliente?",
            message = "Deseja remover \"${target.name}\" permanentemente da nuvem?",
            onConfirm = {
                onDeleteClient(target.id)
                if (editingClient?.id == target.id) editingClient = null
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun ClientEditorPane(
    client: ClientRecord,
    onSave: (ClientRecord) -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
    onCreateProposal: (() -> Unit)?,
    onCreateForm: (() -> Unit)?,
    onOpenOcr: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var isLookingUpCep by remember { mutableStateOf(false) }

    var personType by remember(client) { mutableStateOf(client.personType.ifBlank { "PF" }) }
    var name by remember(client) { mutableStateOf(client.name) }
    var tradeName by remember(client) { mutableStateOf(client.tradeName) }
    var documentNumber by remember(client) { mutableStateOf(client.documentNumber) }
    var rgOrStateReg by remember(client) { mutableStateOf(client.rgOrStateReg) }
    var email by remember(client) { mutableStateOf(client.email) }
    var phone by remember(client) { mutableStateOf(client.phone) }
    var street by remember(client) { mutableStateOf(client.street) }
    var number by remember(client) { mutableStateOf(client.number) }
    var complement by remember(client) { mutableStateOf(client.complement) }
    var neighborhood by remember(client) { mutableStateOf(client.neighborhood) }
    var city by remember(client) { mutableStateOf(client.city) }
    var state by remember(client) { mutableStateOf(client.state) }
    var zipCode by remember(client) { mutableStateOf(client.zipCode) }
    var notes by remember(client) { mutableStateOf(client.notes) }
    var validationError by remember(client) { mutableStateOf<String?>(null) }

    Column(modifier = modifier) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (client.id.isBlank()) "Novo Cliente" else "Editar Cliente",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (client.id.isNotBlank()) {
                        Text(
                            text = "Atualizado: ${formatTimestampPtBr(client.updatedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir cliente", tint = MaterialTheme.colorScheme.error)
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
            // Quick actions row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenOcr, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.DocumentScanner, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ler OCR", maxLines = 1)
                }
                if (onCreateProposal != null) {
                    OutlinedButton(onClick = onCreateProposal, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Description, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Proposta", maxLines = 1)
                    }
                }
                if (onCreateForm != null) {
                    OutlinedButton(onClick = onCreateForm, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Assignment, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ficha", maxLines = 1)
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf("PF" to "Pessoa Física", "PJ" to "Pessoa Jurídica")
                options.forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        selected = personType == value,
                        onClick = { personType = value },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size)
                    ) {
                        Text(label)
                    }
                }
            }

            SectionHeader("Identificação")
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; validationError = null },
                label = { Text(if (personType == "PJ") "Razão Social *" else "Nome Completo *") },
                isError = validationError != null,
                supportingText = validationError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("client_name_input")
            )
            if (personType == "PJ") {
                OutlinedTextField(
                    value = tradeName,
                    onValueChange = { tradeName = it },
                    label = { Text("Nome Fantasia") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = documentNumber,
                    onValueChange = {
                        documentNumber = if (personType == "PJ") BrazilMasks.maskCnpj(it) else BrazilMasks.maskCpf(it)
                    },
                    label = { Text(if (personType == "PJ") "CNPJ" else "CPF") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1.2f).testTag("client_doc_input")
                )
                OutlinedTextField(
                    value = rgOrStateReg,
                    onValueChange = { rgOrStateReg = it },
                    label = { Text(if (personType == "PJ") "Inscrição Est." else "RG") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            SectionHeader("Contato")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("E-mail") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = BrazilMasks.maskPhone(it) },
                    label = { Text("Telefone / WhatsApp") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            SectionHeader("Endereço")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = zipCode,
                    onValueChange = { zipCode = BrazilMasks.maskCep(it) },
                    label = { Text("CEP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                isLookingUpCep = true
                                scope.launch {
                                    ViaCepService.lookup(zipCode)
                                        .onSuccess { res ->
                                            zipCode = res.zipCode
                                            if (res.street.isNotBlank()) street = res.street
                                            if (res.neighborhood.isNotBlank()) neighborhood = res.neighborhood
                                            if (res.city.isNotBlank()) city = res.city
                                            if (res.state.isNotBlank()) state = res.state
                                            onNotify("Endereço preenchido pelo ViaCEP!")
                                        }
                                        .onFailure { err ->
                                            onNotify(err.message ?: "CEP não encontrado.")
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
                    modifier = Modifier.weight(1.05f)
                )
                OutlinedTextField(
                    value = street,
                    onValueChange = { street = it },
                    label = { Text("Logradouro") },
                    singleLine = true,
                    modifier = Modifier.weight(1.6f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Número") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
                OutlinedTextField(
                    value = complement,
                    onValueChange = { complement = it },
                    label = { Text("Complemento") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = neighborhood,
                    onValueChange = { neighborhood = it },
                    label = { Text("Bairro") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("Cidade") },
                    singleLine = true,
                    modifier = Modifier.weight(1.1f)
                )
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text("UF") },
                    singleLine = true,
                    modifier = Modifier.weight(0.55f)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observações internas") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Cancelar") }
                Button(
                    onClick = {
                        if (name.isBlank()) {
                            validationError = "Informe o nome ou razão social."
                            return@Button
                        }
                        onSave(
                            client.copy(
                                personType = personType,
                                name = name.trim(),
                                tradeName = tradeName.trim(),
                                documentNumber = documentNumber.trim(),
                                rgOrStateReg = rgOrStateReg.trim(),
                                email = email.trim(),
                                phone = phone.trim(),
                                street = street.trim(),
                                number = number.trim(),
                                complement = complement.trim(),
                                neighborhood = neighborhood.trim(),
                                city = city.trim(),
                                state = state.trim().uppercase(),
                                zipCode = zipCode.trim(),
                                notes = notes.trim()
                            )
                        )
                    },
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_client_button")
                ) {
                    Icon(Icons.Outlined.Save, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Salvar cliente")
                }
            }
        }
    }
}
