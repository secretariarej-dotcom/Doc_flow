package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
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
import com.example.data.model.AccessRequest
import com.example.data.model.BuyerProfile
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.ProponentData
import com.example.data.model.RegistrationForm
import com.example.data.remote.ExternalDbSyncService
import com.example.data.remote.OcrExtractorService
import com.example.data.repository.DocFlowRepository
import com.example.data.repository.SalesSecretaryRepository
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.SendToWebAppSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FormsScreen
import com.example.ui.screens.IntegrationsSheet
import com.example.ui.screens.OcrScannerScreen
import com.example.ui.screens.ProposalsScreen
import com.example.ui.screens.SalesSecretaryScreen
import com.example.ui.screens.TeamScreen
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.DocFlowTheme
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyGlow
import com.example.viewmodel.DocFlowViewModel
import com.example.viewmodel.SalesSecretaryViewModel
import com.example.viewmodel.TeamAccessState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val iconFilled: ImageVector,
    val adminOnly: Boolean = false
) {
    HOME("dashboard", "Início", Icons.Outlined.Home, Icons.Filled.Home),
    CLIENTS("clients", "Clientes", Icons.Outlined.People, Icons.Filled.People),
    OCR("ocr", "OCR", Icons.Outlined.DocumentScanner, Icons.Filled.DocumentScanner),
    PROPOSALS("proposals", "Propostas", Icons.Outlined.Description, Icons.Filled.Description),
    FORMS("forms", "Fichas", Icons.Outlined.Assignment, Icons.Filled.Assignment),
    TEAM("team", "Equipe", Icons.Outlined.Groups, Icons.Filled.Groups, adminOnly = true)
}

@Composable
private fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates state automatically */ })
    } else {
        val email = user.email.orEmpty()
        val displayName = user.displayName ?: email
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
                            currentUserId = user.uid,
                            currentUserEmail = email,
                            currentUserName = displayName
                        )
                    }
                }
            )
            val secretaryViewModel: SalesSecretaryViewModel = viewModel(
                key = "sec_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        SalesSecretaryViewModel(
                            repository = SalesSecretaryRepository(db),
                            currentUserId = user.uid,
                            currentUserEmail = email
                        )
                    }
                }
            )
            DocFlowAccessGate(
                userName = displayName,
                userEmail = email,
                viewModel = viewModel,
                secretaryViewModel = secretaryViewModel
            )
        }
    }
}

@Composable
private fun DocFlowAccessGate(
    userName: String,
    userEmail: String,
    viewModel: DocFlowViewModel,
    secretaryViewModel: SalesSecretaryViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val accessState by viewModel.teamAccessState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmittingRequest.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    when (val state = accessState) {
        is TeamAccessState.Checking -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingStateBox("Verificando acesso à equipe R&J Imóveis...")
            }
        }
        is TeamAccessState.Allowed -> {
            DocFlowWorkspace(
                userName = userName,
                viewModel = viewModel,
                secretaryViewModel = secretaryViewModel
            )
        }
        is TeamAccessState.Restricted -> {
            LaunchedEffect(toastMessage) {
                val msg = toastMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.consumeToast()
                }
            }
            RestrictedAccessScreen(
                userEmail = userEmail,
                pendingRequest = state.pendingRequest,
                isSubmitting = isSubmitting,
                snackbarHostState = snackbarHostState,
                onRequestAccess = { viewModel.requestTeamAccess() },
                onSignOut = { signOutUser(credentialManager, scope) }
            )
        }
    }
}

@Composable
private fun RestrictedAccessScreen(
    userEmail: String,
    pendingRequest: AccessRequest?,
    isSubmitting: Boolean,
    snackbarHostState: SnackbarHostState,
    onRequestAccess: () -> Unit,
    onSignOut: () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = CeruleanSoft,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = NavyPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Text(
                        "Acesso restrito à equipe",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = when (pendingRequest?.status) {
                            "PENDING" -> "Sua solicitação para $userEmail está aguardando aprovação da Secretaria (secretaria.rej@gmail.com)."
                            "REJECTED" -> "Sua solicitação anterior para $userEmail foi recusada. Caso necessário, solicite novamente."
                            else -> "O e-mail $userEmail ainda não está liberado na equipe R&J Imóveis. Envie uma solicitação para a Secretaria liberar seu acesso."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (pendingRequest?.status != "PENDING") {
                        Button(
                            onClick = onRequestAccess,
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("request_access_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (isSubmitting) "Enviando..." else "Solicitar acesso à Secretaria")
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restricted_sign_out_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Trocar conta Google")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocFlowWorkspace(
    userName: String,
    viewModel: DocFlowViewModel,
    secretaryViewModel: SalesSecretaryViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val availableTabs = remember(viewModel.isAdmin) {
        AppTab.entries.filter { !it.adminOnly || viewModel.isAdmin }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showIntegrations by remember { mutableStateOf(false) }
    var showSalesSecretary by remember { mutableStateOf(false) }

    val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
    val proposalsState by viewModel.proposalsState.collectAsStateWithLifecycle()
    val formsState by viewModel.formsState.collectAsStateWithLifecycle()
    val ocrHistoryState by viewModel.ocrHistoryState.collectAsStateWithLifecycle()
    val integrationsState by viewModel.integrationsState.collectAsStateWithLifecycle()
    val invitesState by viewModel.invitesState.collectAsStateWithLifecycle()
    val accessRequestsState by viewModel.accessRequestsState.collectAsStateWithLifecycle()
    val ocrProcessState by viewModel.ocrState.collectAsStateWithLifecycle()
    val previewBitmaps by viewModel.previewBitmaps.collectAsStateWithLifecycle()
    val queuedOcrPages by viewModel.queuedOcrPages.collectAsStateWithLifecycle()
    val syncFeedback by viewModel.syncFeedback.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isMigrating by viewModel.isMigrating.collectAsStateWithLifecycle()
    val pendingClientDraft by viewModel.pendingClientDraft.collectAsStateWithLifecycle()
    val pendingProposalDraft by viewModel.pendingProposalDraft.collectAsStateWithLifecycle()
    val pendingFormDraft by viewModel.pendingFormDraft.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val sendProgress by viewModel.sendProgress.collectAsStateWithLifecycle()
    val sendSheetRequest by viewModel.sendSheetRequest.collectAsStateWithLifecycle()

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
    val invitesList = (invitesState as? UiState.Success)?.data.orEmpty()
    val accessRequestsList = (accessRequestsState as? UiState.Success)?.data.orEmpty()
    val submissionsList = (submissionsState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (viewModel.isAdmin) "DocFlow • Admin" else "DocFlow",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    actions = {
                        IconButton(
                            onClick = { showSalesSecretary = true },
                            modifier = Modifier.testTag("open_sales_secretary_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WorkOutline,
                                contentDescription = "Secretaria de Vendas"
                            )
                        }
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
                            onClick = { signOutUser(credentialManager, scope) },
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
                        availableTabs.forEach { tab ->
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
                        availableTabs.forEach { tab ->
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
                                submissions = submissionsList,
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
                                onOpenIntegrations = { showIntegrations = true },
                                onOpenSendSheet = {
                                    viewModel.openSendSheet(
                                        proposal = proposalsList.firstOrNull(),
                                        form = formsList.firstOrNull()
                                    )
                                },
                                onOpenSalesSecretary = { showSalesSecretary = true }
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
                                        val today = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
                                        viewModel.queueProposalDraft(
                                            CommercialProposal(
                                                proposalNumber = "PROP-2026-${(proposalsList.size + 1).toString().padStart(3, '0')}",
                                                proposalDate = today,
                                                clientId = client.id,
                                                clientName = client.name,
                                                clientDocument = client.documentNumber,
                                                title = "Proposta para ${client.name}",
                                                proponent1 = ProponentData(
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
                                                buyer1 = BuyerProfile(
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
                                    },
                                    isAdmin = viewModel.isAdmin,
                                    onNotify = { msg -> viewModel.notifyUser(msg) }
                                )
                            }
                        }

                        AppTab.OCR -> {
                            OcrScannerScreen(
                                ocrState = ocrProcessState,
                                previewBitmaps = previewBitmaps,
                                queuedPages = queuedOcrPages,
                                history = ocrHistoryList,
                                onAddUris = { uris -> viewModel.addOcrUris(context, uris) },
                                onRemoveQueuedPage = { id -> viewModel.removeQueuedOcrPage(id) },
                                onProcessQueue = { viewModel.processQueuedDocuments(context) },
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
                                    val today = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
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
                                        val today = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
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
                                    isAdmin = viewModel.isAdmin,
                                    onConvertToForm = { proposal ->
                                        viewModel.queueFormDraft(proposal.toRegistrationForm())
                                        currentTab = AppTab.FORMS
                                        viewModel.notifyUser("Dados transferidos para nova Ficha R&J Imóveis!")
                                    },
                                    onSendToWebApp = { proposal ->
                                        val matchingForm = formsList.firstOrNull { f ->
                                            (proposal.clientId.isNotBlank() && f.clientId == proposal.clientId) ||
                                                (proposal.clientDocument.isNotBlank() && f.cpfOrCnpj == proposal.clientDocument)
                                        }
                                        viewModel.openSendSheet(proposal = proposal, form = matchingForm)
                                    },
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
                                    isAdmin = viewModel.isAdmin,
                                    onConvertToProposal = { form ->
                                        val today = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
                                        val nextNum = "PROP-2026-${(proposalsList.size + 1).toString().padStart(3, '0')}"
                                        viewModel.queueProposalDraft(form.toCommercialProposal(nextNum, today))
                                        currentTab = AppTab.PROPOSALS
                                        viewModel.notifyUser("Dados transferidos para nova Proposta REJ!")
                                    },
                                    onSendToWebApp = { form ->
                                        val matchingProp = proposalsList.firstOrNull { p ->
                                            (form.clientId.isNotBlank() && p.clientId == form.clientId) ||
                                                (form.cpfOrCnpj.isNotBlank() && p.clientDocument == form.cpfOrCnpj)
                                        }
                                        viewModel.openSendSheet(proposal = matchingProp, form = form)
                                    },
                                    onNotify = { msg -> viewModel.notifyUser(msg) }
                                )
                            }
                        }

                        AppTab.TEAM -> {
                            TeamScreen(
                                invites = invitesList,
                                accessRequests = accessRequestsList,
                                clients = clientsList,
                                proposals = proposalsList,
                                forms = formsList,
                                isMigrating = isMigrating,
                                onInviteBroker = { email, name, role, done ->
                                    viewModel.inviteBroker(email, name, role, done)
                                },
                                onToggleInviteActive = { invite -> viewModel.toggleInviteActive(invite) },
                                onRemoveInvite = { invite -> viewModel.removeInvite(invite) },
                                onApproveRequest = { req -> viewModel.approveAccessRequest(req) },
                                onRejectRequest = { req -> viewModel.rejectAccessRequest(req) },
                                onMigrateLegacy = { viewModel.migrateLegacyData() }
                            )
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

    if (showSalesSecretary) {
        Surface(modifier = Modifier.fillMaxSize()) {
            SalesSecretaryScreen(
                secretaryViewModel = secretaryViewModel,
                clients = clientsList,
                proposals = proposalsList,
                forms = formsList,
                onBack = { showSalesSecretary = false },
                onOpenClients = {
                    showSalesSecretary = false
                    currentTab = AppTab.CLIENTS
                },
                onNewClient = {
                    showSalesSecretary = false
                    viewModel.queueClientDraft(ClientRecord())
                    currentTab = AppTab.CLIENTS
                },
                onOpenForms = {
                    showSalesSecretary = false
                    currentTab = AppTab.FORMS
                },
                onNewForm = {
                    showSalesSecretary = false
                    viewModel.queueFormDraft(RegistrationForm())
                    currentTab = AppTab.FORMS
                },
                onNewProposal = {
                    showSalesSecretary = false
                    viewModel.queueProposalDraft(
                        CommercialProposal(
                            proposalNumber = "PROP-2026-${(proposalsList.size + 1).toString().padStart(3, '0')}"
                        )
                    )
                    currentTab = AppTab.PROPOSALS
                },
                onSendProposalToWebApp = { proposal ->
                    val matchingForm = formsList.firstOrNull { f ->
                        (proposal.clientId.isNotBlank() && f.clientId == proposal.clientId) ||
                            (proposal.clientDocument.isNotBlank() && f.cpfOrCnpj == proposal.clientDocument)
                    }
                    viewModel.openSendSheet(proposal = proposal, form = matchingForm)
                },
                onSendFormToWebApp = { form ->
                    val matchingProp = proposalsList.firstOrNull { p ->
                        (form.clientId.isNotBlank() && p.clientId == form.clientId) ||
                            (form.cpfOrCnpj.isNotBlank() && p.clientDocument == form.cpfOrCnpj)
                    }
                    viewModel.openSendSheet(proposal = matchingProp, form = form)
                },
                onNotify = { msg -> viewModel.notifyUser(msg) }
            )
        }
    }

    sendSheetRequest?.let { req ->
        SendToWebAppSheet(
            proposals = proposalsList,
            forms = formsList,
            initialProposal = req.initialProposal,
            initialForm = req.initialForm,
            progress = sendProgress,
            onSend = { prop, form, attachments, notes, autoAttachPdfs ->
                viewModel.sendDossierPackage(
                    context = context,
                    proposal = prop,
                    form = form,
                    localAttachments = attachments,
                    notes = notes,
                    autoAttachPdfs = autoAttachPdfs
                )
            },
            onDismiss = { viewModel.closeSendSheet() }
        )
    }
}
