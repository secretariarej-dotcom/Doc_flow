package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.UiState
import com.example.core.configureAppCheck
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutUser
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.RegistrationForm
import com.example.data.remote.ExternalDbSyncService
import com.example.data.remote.OcrExtractorService
import com.example.data.repository.DocFlowRepository
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateBox
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FormsScreen
import com.example.ui.screens.IntegrationsSheet
import com.example.ui.screens.OcrScannerScreen
import com.example.ui.screens.ProposalsScreen
import com.example.ui.theme.DocFlowTheme
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyGlow
import com.example.viewmodel.DocFlowViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before setContent, ViewModels, or Firebase ops
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            DocFlowTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation()
                }
            }
        }
    }
}

private enum class AppTab(
    val route: String,
    val label: String,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector
) {
    HOME("dashboard", "Início", Icons.Outlined.Home, Icons.Filled.Home),
    CLIENTS("clients", "Clientes", Icons.Outlined.People, Icons.Filled.People),
    OCR("ocr", "OCR", Icons.Outlined.DocumentScanner, Icons.Filled.DocumentScanner),
    PROPOSALS("proposals", "Propostas", Icons.Outlined.Description, Icons.Filled.Description),
    FORMS("forms", "Fichas", Icons.Outlined.Assignment, Icons.Filled.Assignment)
}

@Composable
private fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates state automatically */ })
    } else {
        key(user.uid) {
            val viewModel: DocFlowViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        DocFlowViewModel(
                            repository = DocFlowRepository(db),
                            ocrService = OcrExtractorService(),
                            syncService = ExternalDbSyncService(app),
                            currentUserId = user.uid
                        )
                    }
                }
            )
            DocFlowWorkspace(
                userName = user.displayName ?: user.email.orEmpty(),
                viewModel = viewModel
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocFlowWorkspace(
    userName: String,
    viewModel: DocFlowViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showIntegrations by remember { mutableStateOf(false) }

    val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
    val proposalsState by viewModel.proposalsState.collectAsStateWithLifecycle()
    val formsState by viewModel.formsState.collectAsStateWithLifecycle()
    val ocrHistoryState by viewModel.ocrHistoryState.collectAsStateWithLifecycle()
    val integrationsState by viewModel.integrationsState.collectAsStateWithLifecycle()
    val ocrProcessState by viewModel.ocrState.collectAsStateWithLifecycle()
    val previewBitmap by viewModel.previewBitmap.collectAsStateWithLifecycle()
    val syncFeedback by viewModel.syncFeedback.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val pendingClientDraft by viewModel.pendingClientDraft.collectAsStateWithLifecycle()
    val pendingProposalDraft by viewModel.pendingProposalDraft.collectAsStateWithLifecycle()
    val pendingFormDraft by viewModel.pendingFormDraft.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    val clientsList = (clientsState as? UiState.Success)?.data.orEmpty()
    val proposalsList = (proposalsState as? UiState.Success)?.data.orEmpty()
    val formsList = (formsState as? UiState.Success)?.data.orEmpty()
    val ocrHistoryList = (ocrHistoryState as? UiState.Success)?.data.orEmpty()
    val integrationsList = (integrationsState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "DocFlow",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    actions = {
                        IconButton(
                            onClick = { showIntegrations = true },
                            modifier = Modifier.testTag("open_integrations_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudSync,
                                contentDescription = "Integração com banco de dados externo"
                            )
                        }
                        IconButton(
                            onClick = {
                                signOutUser(credentialManager, scope)
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = "Sair da conta Google"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.iconFilled else tab.iconOutlined,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            Surface(
                                color = NavyPrimary,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.DocumentScanner,
                                        contentDescription = "DocFlow",
                                        tint = SkyGlow,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        if (selected) tab.iconFilled else tab.iconOutlined,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AppTab.HOME -> {
                            DashboardScreen(
                                userName = userName,
                                clients = clientsList,
                                proposals = proposalsList,
                                forms = formsList,
                                ocrCount = ocrHistoryList.size,
                                integrations = integrationsList,
                                onOpenOcr = { currentTab = AppTab.OCR },
                                onOpenClients = { currentTab = AppTab.CLIENTS },
                                onNewClient = {
                                    viewModel.queueClientDraft(ClientRecord())
                                    currentTab = AppTab.CLIENTS
                                },
                                onOpenProposals = { currentTab = AppTab.PROPOSALS },
                                onNewProposal = {
                                    viewModel.queueProposalDraft(
                                        CommercialProposal(
                                            proposalNumber = "PROP-2026-${(proposalsList.size + 1).toString().padStart(3, '0')}"
                                        )
                                    )
                                    currentTab = AppTab.PROPOSALS
                                },
                                onOpenForms = { currentTab = AppTab.FORMS },
                                onNewForm = {
                                    viewModel.queueFormDraft(RegistrationForm())
                                    currentTab = AppTab.FORMS
                                },
                                onOpenIntegrations = { showIntegrations = true }
                            )
                        }

                        AppTab.CLIENTS -> {
                            when (val st = clientsState) {
                                is UiState.Loading -> LoadingStateBox("Carregando clientes...")
                                is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(st.message) }
                                is UiState.Success -> ClientsScreen(
                                    clients = st.data,
                                    initialDraft = pendingClientDraft,
                                    onDraftConsumed = { viewModel.consumeClientDraft() },
                                    onSaveClient = { client, done -> viewModel.saveClient(client, done) },
                                    onDeleteClient = { id -> viewModel.deleteClient(id) },
                                    onOpenOcr = { currentTab = AppTab.OCR },
                                    onCreateProposalForClient = { client ->
                                        val today = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("pt", "BR")).format(java.util.Date())
                                        viewModel.queueProposalDraft(
                                            CommercialProposal(
                                                proposalNumber = "PROP-2026-${(proposalsList.size + 1).toString().padStart(3, '0')}",
                                                proposalDate = today,
                                                clientId = client.id,
                                                clientName = client.name,
                                                clientDocument = client.documentNumber,
                                                title = "Proposta para ${client.name}",
                                                proponent1 = com.example.data.model.ProponentData(
                                                    fullName = client.name,
                                                    cpf = client.documentNumber,
                                                    rgIssuer = client.rgOrStateReg,
                                                    phone = client.phone,
                                                    email = client.email,
                                                    address = client.street,
                                                    numberComplement = listOfNotNull(
                                                        client.number.takeIf { it.isNotBlank() },
                                                        client.complement.takeIf { it.isNotBlank() }
                                                    ).joinToString(" / "),
                                                    neighborhood = client.neighborhood,
                                                    cityState = listOfNotNull(
                                                        client.city.takeIf { it.isNotBlank() },
                                                        client.state.takeIf { it.isNotBlank() }
                                                    ).joinToString(" / "),
                                                    zipCode = client.zipCode
                                                )
                                            )
                                        )
                                        currentTab = AppTab.PROPOSALS
                                    },
                                    onCreateFormForClient = { client ->
                                        viewModel.queueFormDraft(
                                            RegistrationForm(
                                                personType = client.personType,
                                                clientId = client.id,
                                                fullNameOrCompany = client.name,
                                                cpfOrCnpj = client.documentNumber,
                                                rgOrIe = client.rgOrStateReg,
                                                email = client.email,
                                                phone = client.phone,
                                                fullAddress = client.fullAddressLine(),
                                                zipCode = client.zipCode,
                                                cityState = listOfNotNull(
                                                    client.city.takeIf { it.isNotBlank() },
                                                    client.state.takeIf { it.isNotBlank() }
                                                ).joinToString("/"),
                                                buyer1 = com.example.data.model.BuyerProfile(
                                                    fullName = client.name,
                                                    cpf = client.documentNumber,
                                                    rg = client.rgOrStateReg,
                                                    address = client.street,
                                                    number = client.number,
                                                    complement = client.complement,
                                                    neighborhood = client.neighborhood,
                                                    city = client.city,
                                                    state = client.state,
                                                    zipCode = client.zipCode,
                                                    mobilePhone = client.phone,
                                                    email = client.email
                                                )
                                            )
                                        )
                                        currentTab = AppTab.FORMS
                                    }
                                )
                            }
                        }

                        AppTab.OCR -> {
                            OcrScannerScreen(
                                ocrState = ocrProcessState,
                                previewBitmap = previewBitmap,
                                history = ocrHistoryList,
                                onImageSelected = { uri -> viewModel.processImageUri(context, uri) },
                                onDraftChange = { fn -> viewModel.updateOcrDraft(fn) },
                                onReset = { viewModel.resetOcr() },
                                onCreateClientFromOcr = { draft ->
                                    viewModel.markOcrHistoryApplied(draft.ocrHistoryId, "CLIENT")
                                    viewModel.queueClientDraft(draft.toClientDraft())
                                    currentTab = AppTab.CLIENTS
                                },
                                onCreateFormFromOcr = { draft ->
                                    viewModel.markOcrHistoryApplied(draft.ocrHistoryId, "FORM")
                                    viewModel.queueFormDraft(draft.toFormDraft())
                                    currentTab = AppTab.FORMS
                                },
                                onCreateProposalFromOcr = { draft ->
                                    val today = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("pt", "BR")).format(java.util.Date())
                                    viewModel.markOcrHistoryApplied(draft.ocrHistoryId, "PROPOSAL")
                                    viewModel.queueProposalDraft(
                                        draft.toProposalDraft().copy(
                                            proposalNumber = "PROP-2026-${(proposalsList.size + 1).toString().padStart(3, '0')}",
                                            proposalDate = today
                                        )
                                    )
                                    currentTab = AppTab.PROPOSALS
                                },
                                onApplyAsSpouseProposal = { draft ->
                                    viewModel.markOcrHistoryApplied(draft.ocrHistoryId, "PROPOSAL_TITULAR_2")
                                    val base = proposalsList.firstOrNull()
                                    val nextDraft = if (base != null) {
                                        base.copy(proponent2 = draft.toProponentData())
                                    } else {
                                        val today = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("pt", "BR")).format(java.util.Date())
                                        CommercialProposal(
                                            proposalNumber = "PROP-2026-${(proposalsList.size + 1).toString().padStart(3, '0')}",
                                            proposalDate = today,
                                            proponent2 = draft.toProponentData()
                                        )
                                    }
                                    viewModel.queueProposalDraft(nextDraft)
                                    currentTab = AppTab.PROPOSALS
                                },
                                onApplyAsBuyer2Form = { draft ->
                                    viewModel.markOcrHistoryApplied(draft.ocrHistoryId, "FORM_BUYER_2")
                                    val base = formsList.firstOrNull()
                                    val nextDraft = if (base != null) {
                                        base.copy(buyer2 = draft.toBuyerProfile())
                                    } else {
                                        RegistrationForm(buyer2 = draft.toBuyerProfile())
                                    }
                                    viewModel.queueFormDraft(nextDraft)
                                    currentTab = AppTab.FORMS
                                },
                                onDeleteHistory = { id -> viewModel.deleteOcrRecord(id) },
                                onNotify = { msg -> viewModel.notifyUser(msg) }
                            )
                        }

                        AppTab.PROPOSALS -> {
                            when (val st = proposalsState) {
                                is UiState.Loading -> LoadingStateBox("Carregando propostas...")
                                is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(st.message) }
                                is UiState.Success -> ProposalsScreen(
                                    proposals = st.data,
                                    clients = clientsList,
                                    initialDraft = pendingProposalDraft,
                                    onDraftConsumed = { viewModel.consumeProposalDraft() },
                                    onSaveProposal = { prop, done -> viewModel.saveProposal(prop, done) },
                                    onDeleteProposal = { id -> viewModel.deleteProposal(id) },
                                    onOpenOcr = { currentTab = AppTab.OCR },
                                    onNotify = { msg -> viewModel.notifyUser(msg) }
                                )
                            }
                        }

                        AppTab.FORMS -> {
                            when (val st = formsState) {
                                is UiState.Loading -> LoadingStateBox("Carregando fichas cadastrais...")
                                is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorBanner(st.message) }
                                is UiState.Success -> FormsScreen(
                                    forms = st.data,
                                    clients = clientsList,
                                    initialDraft = pendingFormDraft,
                                    onDraftConsumed = { viewModel.consumeFormDraft() },
                                    onSaveForm = { form, done -> viewModel.saveForm(form, done) },
                                    onDeleteForm = { id -> viewModel.deleteForm(id) },
                                    onOpenOcr = { currentTab = AppTab.OCR },
                                    onNotify = { msg -> viewModel.notifyUser(msg) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showIntegrations) {
        IntegrationsSheet(
            integrations = integrationsList,
            syncFeedback = syncFeedback,
            getLocalApiKey = { id -> viewModel.getLocalApiKey(id) },
            onSaveConfig = { cfg, key -> viewModel.saveIntegration(cfg, key) },
            onDeleteConfig = { id -> viewModel.deleteIntegration(id) },
            onTestConnection = { cfg, key -> viewModel.testExternalConnection(cfg, key) },
            onPushAll = { cfg -> viewModel.pushToExternalDb(cfg) },
            onPullClients = { cfg -> viewModel.pullClientsFromExternalDb(cfg) },
            onBuildExportJson = { viewModel.buildJsonExport() },
            onDismiss = {
                viewModel.clearSyncFeedback()
                showIntegrations = false
            }
        )
    }
}
