package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.CommissionRecord
import com.example.data.model.ContractRecord
import com.example.data.model.RegistrationForm
import com.example.data.model.SalesSecretaryEnums
import com.example.data.model.SignatureRequest
import com.example.data.model.WeboPayRecord
import com.example.data.model.toCommissionDraft
import com.example.data.model.toContractDraft
import com.example.data.model.toSignatureRequestDraft
import com.example.data.model.toWeboPayDraft
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.SignaturePadDialog
import com.example.viewmodel.SalesSecretaryViewModel

enum class SecretaryTab(val label: String, val icon: ImageVector, val testTag: String) {
    CADASTRO("Cadastro", Icons.Outlined.Assignment, "sec_tab_cadastro"),
    PROPOSTA("Proposta", Icons.Outlined.Description, "sec_tab_proposta"),
    COMISSAO("Comissão", Icons.Outlined.RequestQuote, "sec_tab_comissao"),
    CONTRATOS("Contratos", Icons.Outlined.Description, "sec_tab_contratos"),
    WEBOPAY("WeboPay", Icons.Outlined.Payments, "sec_tab_webopay"),
    ASSINATURAS("Assinaturas", Icons.Outlined.Draw, "sec_tab_assinaturas")
}

@Composable
fun SalesSecretaryScreen(
    secretaryViewModel: SalesSecretaryViewModel,
    clients: List<ClientRecord>,
    proposals: List<CommercialProposal>,
    forms: List<RegistrationForm>,
    onBack: () -> Unit,
    onOpenClients: () -> Unit,
    onNewClient: () -> Unit,
    onOpenForms: () -> Unit,
    onNewForm: () -> Unit,
    onNewProposal: () -> Unit,
    onSendProposalToWebApp: (CommercialProposal) -> Unit,
    onSendFormToWebApp: (RegistrationForm) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableStateOf(SecretaryTab.CADASTRO) }
    var searchQuery by remember { mutableStateOf("") }

    val commissionsState by secretaryViewModel.commissionsState.collectAsStateWithLifecycle()
    val contractsState by secretaryViewModel.contractsState.collectAsStateWithLifecycle()
    val weboPayState by secretaryViewModel.weboPayState.collectAsStateWithLifecycle()
    val signatureState by secretaryViewModel.signatureRequestsState.collectAsStateWithLifecycle()

    val commissionsList = (commissionsState as? UiState.Success)?.data.orEmpty()
    val contractsList = (contractsState as? UiState.Success)?.data.orEmpty()
    val weboPayList = (weboPayState as? UiState.Success)?.data.orEmpty()
    val signaturesList = (signatureState as? UiState.Success)?.data.orEmpty()

    var editingCommission by remember { mutableStateOf<CommissionRecord?>(null) }
    var editingContract by remember { mutableStateOf<ContractRecord?>(null) }
    var editingWeboPay by remember { mutableStateOf<WeboPayRecord?>(null) }
    var editingSignature by remember { mutableStateOf<SignatureRequest?>(null) }
    var quickSigningTarget by remember { mutableStateOf<SignatureRequest?>(null) }
    var deleteTarget by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        SecretaryTab.CADASTRO -> onNewForm()
                        SecretaryTab.PROPOSTA -> onNewProposal()
                        SecretaryTab.COMISSAO -> editingCommission = CommissionRecord()
                        SecretaryTab.CONTRATOS -> editingContract = ContractRecord(
                            contractNumber = "CTR-2026-${(contractsList.size + 1).toString().padStart(3, '0')}"
                        )
                        SecretaryTab.WEBOPAY -> editingWeboPay = WeboPayRecord(
                            referenceCode = "WP-2026-${(weboPayList.size + 1).toString().padStart(4, '0')}"
                        )
                        SecretaryTab.ASSINATURAS -> editingSignature = SignatureRequest(
                            sentDate = SalesSecretaryEnums.todayPtBr()
                        )
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("secretary_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Novo registro em ${selectedTab.label}")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("secretary_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar ao início")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Secretaria de Vendas",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Cadastro • Proposta • Comissão • Contratos • WeboPay • Assinaturas",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar em ${selectedTab.label.lowercase()}...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Limpar busca")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("secretary_search_input")
            )

            ScrollableTabRow(
                selectedTabIndex = selectedTab.ordinal,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                SecretaryTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab.label) },
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    SecretaryTab.CADASTRO -> SecretaryCadastroTab(
                        clients = clients,
                        forms = forms,
                        query = searchQuery,
                        onOpenClients = onOpenClients,
                        onNewClient = onNewClient,
                        onOpenForms = onOpenForms,
                        onNewForm = onNewForm,
                        onRequestFormSignature = { form ->
                            editingSignature = form.toSignatureRequestDraft()
                        },
                        onSendFormToWebApp = onSendFormToWebApp
                    )

                    SecretaryTab.PROPOSTA -> SecretaryPropostaTab(
                        proposals = proposals,
                        query = searchQuery,
                        onNewProposal = onNewProposal,
                        onCreateCommission = { prop ->
                            editingCommission = prop.toCommissionDraft()
                        },
                        onCreateContract = { prop ->
                            editingContract = prop.toContractDraft(
                                "CTR-2026-${(contractsList.size + 1).toString().padStart(3, '0')}"
                            )
                        },
                        onCreateWeboPay = { prop ->
                            editingWeboPay = prop.toWeboPayDraft(
                                "WP-2026-${(weboPayList.size + 1).toString().padStart(4, '0')}"
                            )
                        },
                        onCreateSignature = { prop ->
                            editingSignature = prop.toSignatureRequestDraft()
                        },
                        onSendToWebApp = onSendProposalToWebApp
                    )

                    SecretaryTab.COMISSAO -> when (val st = commissionsState) {
                        is UiState.Loading -> LoadingStateBox("Carregando comissões...")
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(st.message) }
                        is UiState.Success -> SecretaryComissaoTab(
                            commissions = st.data,
                            query = searchQuery,
                            onNew = { editingCommission = CommissionRecord() },
                            onEdit = { editingCommission = it },
                            onDelete = { rec ->
                                deleteTarget = Triple(
                                    "Excluir comissão",
                                    "Deseja excluir a comissão de ${rec.clientName}?",
                                    {
                                        secretaryViewModel.deleteCommission(rec.id) { res ->
                                            onNotify(if (res.isSuccess) "Comissão excluída." else (res.exceptionOrNull()?.message ?: "Erro ao excluir."))
                                        }
                                    }
                                )
                            }
                        )
                    }

                    SecretaryTab.CONTRATOS -> when (val st = contractsState) {
                        is UiState.Loading -> LoadingStateBox("Carregando contratos...")
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(st.message) }
                        is UiState.Success -> SecretaryContratosTab(
                            contracts = st.data,
                            query = searchQuery,
                            onNew = {
                                editingContract = ContractRecord(
                                    contractNumber = "CTR-2026-${(contractsList.size + 1).toString().padStart(3, '0')}"
                                )
                            },
                            onEdit = { editingContract = it },
                            onDelete = { rec ->
                                deleteTarget = Triple(
                                    "Excluir contrato",
                                    "Deseja excluir o contrato ${rec.contractNumber}?",
                                    {
                                        secretaryViewModel.deleteContract(rec.id) { res ->
                                            onNotify(if (res.isSuccess) "Contrato excluído." else (res.exceptionOrNull()?.message ?: "Erro ao excluir."))
                                        }
                                    }
                                )
                            },
                            onRequestSignature = { ctr ->
                                editingSignature = SignatureRequest(
                                    documentType = "CONTRATO",
                                    documentId = ctr.id,
                                    documentTitle = "${ctr.contractNumber} — ${ctr.enterprise.ifBlank { ctr.clientName }}",
                                    signerName = ctr.clientName,
                                    signerDocument = ctr.clientDocument,
                                    channel = "WHATSAPP",
                                    sentDate = SalesSecretaryEnums.todayPtBr(),
                                    status = "PENDENTE"
                                )
                            }
                        )
                    }

                    SecretaryTab.WEBOPAY -> when (val st = weboPayState) {
                        is UiState.Loading -> LoadingStateBox("Carregando cobranças WeboPay...")
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(st.message) }
                        is UiState.Success -> SecretaryWeboPayTab(
                            records = st.data,
                            query = searchQuery,
                            onNew = {
                                editingWeboPay = WeboPayRecord(
                                    referenceCode = "WP-2026-${(weboPayList.size + 1).toString().padStart(4, '0')}"
                                )
                            },
                            onEdit = { editingWeboPay = it },
                            onDelete = { rec ->
                                deleteTarget = Triple(
                                    "Excluir cobrança WeboPay",
                                    "Deseja excluir a cobrança ${rec.referenceCode}?",
                                    {
                                        secretaryViewModel.deleteWeboPayRecord(rec.id) { res ->
                                            onNotify(if (res.isSuccess) "Cobrança excluída." else (res.exceptionOrNull()?.message ?: "Erro ao excluir."))
                                        }
                                    }
                                )
                            },
                            onNotify = onNotify
                        )
                    }

                    SecretaryTab.ASSINATURAS -> when (val st = signatureState) {
                        is UiState.Loading -> LoadingStateBox("Carregando assinaturas...")
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(st.message) }
                        is UiState.Success -> SecretaryAssinaturasTab(
                            requests = st.data,
                            query = searchQuery,
                            onNew = {
                                editingSignature = SignatureRequest(sentDate = SalesSecretaryEnums.todayPtBr())
                            },
                            onEdit = { editingSignature = it },
                            onDelete = { rec ->
                                deleteTarget = Triple(
                                    "Excluir solicitação de assinatura",
                                    "Deseja excluir o registro de ${rec.signerName}?",
                                    {
                                        secretaryViewModel.deleteSignatureRequest(rec.id) { res ->
                                            onNotify(if (res.isSuccess) "Assinatura excluída." else (res.exceptionOrNull()?.message ?: "Erro ao excluir."))
                                        }
                                    }
                                )
                            },
                            onQuickSign = { quickSigningTarget = it }
                        )
                    }
                }
            }
        }
    }

    editingCommission?.let { draft ->
        CommissionEditorDialog(
            initial = draft,
            onDismiss = { editingCommission = null },
            onSave = { updated ->
                secretaryViewModel.saveCommission(updated) { res ->
                    if (res.isSuccess) {
                        editingCommission = null
                        selectedTab = SecretaryTab.COMISSAO
                        onNotify("Comissão salva!")
                    } else {
                        onNotify(res.exceptionOrNull()?.message ?: "Erro ao salvar comissão.")
                    }
                }
            }
        )
    }

    editingContract?.let { draft ->
        ContractEditorDialog(
            initial = draft,
            onDismiss = { editingContract = null },
            onSave = { updated ->
                secretaryViewModel.saveContract(updated) { res ->
                    if (res.isSuccess) {
                        editingContract = null
                        selectedTab = SecretaryTab.CONTRATOS
                        onNotify("Contrato salvo!")
                    } else {
                        onNotify(res.exceptionOrNull()?.message ?: "Erro ao salvar contrato.")
                    }
                }
            }
        )
    }

    editingWeboPay?.let { draft ->
        WeboPayEditorDialog(
            initial = draft,
            onDismiss = { editingWeboPay = null },
            onSave = { updated ->
                secretaryViewModel.saveWeboPayRecord(updated) { res ->
                    if (res.isSuccess) {
                        editingWeboPay = null
                        selectedTab = SecretaryTab.WEBOPAY
                        onNotify("Cobrança WeboPay salva!")
                    } else {
                        onNotify(res.exceptionOrNull()?.message ?: "Erro ao salvar cobrança.")
                    }
                }
            }
        )
    }

    editingSignature?.let { draft ->
        SignatureEditorDialog(
            initial = draft,
            onDismiss = { editingSignature = null },
            onSave = { updated ->
                secretaryViewModel.saveSignatureRequest(updated) { res ->
                    if (res.isSuccess) {
                        editingSignature = null
                        selectedTab = SecretaryTab.ASSINATURAS
                        onNotify("Assinatura salva!")
                    } else {
                        onNotify(res.exceptionOrNull()?.message ?: "Erro ao salvar assinatura.")
                    }
                }
            }
        )
    }

    quickSigningTarget?.let { target ->
        SignaturePadDialog(
            title = "Assinar: ${target.signerName}",
            onDismiss = { quickSigningTarget = null },
            onSaveBase64 = { encoded ->
                val updated = target.copy(
                    signatureBase64 = encoded,
                    signedDate = target.signedDate.ifBlank { SalesSecretaryEnums.todayPtBr() },
                    status = "ASSINADO"
                )
                secretaryViewModel.saveSignatureRequest(updated) { res ->
                    if (res.isSuccess) {
                        quickSigningTarget = null
                        onNotify("Assinatura coletada e salva!")
                    } else {
                        onNotify(res.exceptionOrNull()?.message ?: "Erro ao salvar assinatura.")
                    }
                }
            }
        )
    }

    deleteTarget?.let { (title, message, action) ->
        ConfirmDeleteDialog(
            title = title,
            message = message,
            onConfirm = {
                deleteTarget = null
                action()
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
