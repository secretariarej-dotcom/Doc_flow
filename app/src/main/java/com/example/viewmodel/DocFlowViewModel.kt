package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AttachmentProcessor
import com.example.core.PdfFormExporter
import com.example.core.PreparedAttachmentChunk
import com.example.core.UiState
import com.example.data.model.AccessRequest
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.ExternalDbConfig
import com.example.data.model.LocalAttachmentDraft
import com.example.data.model.OcrExtractionDraft
import com.example.data.model.OcrScanRecord
import com.example.data.model.RegistrationForm
import com.example.data.model.SubmissionPackage
import com.example.data.model.TeamInvite
import com.example.data.remote.ExternalDbSyncService
import com.example.data.remote.MAX_OCR_PAGES
import com.example.data.remote.OcrExtractorService
import com.example.data.repository.ADMIN_EMAIL
import com.example.data.repository.DocFlowRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface OcrProcessState {
    data object Idle : OcrProcessState
    data object Processing : OcrProcessState
    data class Success(val draft: OcrExtractionDraft) : OcrProcessState
    data class Error(val message: String) : OcrProcessState
}

sealed interface TeamAccessState {
    data object Checking : TeamAccessState
    data object Allowed : TeamAccessState
    data class Restricted(val pendingRequest: AccessRequest?) : TeamAccessState
}

data class SyncFeedback(
    val isBusy: Boolean = false,
    val isError: Boolean = false,
    val message: String = ""
)

data class QueuedOcrPage(
    val id: String,
    val uri: Uri,
    val label: String,
    val isPdf: Boolean
)

data class SendDossierProgress(
    val isSending: Boolean = false,
    val progressText: String = "",
    val lastError: String? = null
)

data class SendSheetRequest(
    val initialProposal: CommercialProposal? = null,
    val initialForm: RegistrationForm? = null,
    val initialAttachments: List<LocalAttachmentDraft> = emptyList()
)

class DocFlowViewModel(
    private val repository: DocFlowRepository,
    private val ocrService: OcrExtractorService,
    private val syncService: ExternalDbSyncService,
    private val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    private val emailLower: String = currentUserEmail.trim().lowercase()
    val isAdmin: Boolean = emailLower == ADMIN_EMAIL

    val teamAccessState: StateFlow<TeamAccessState> = if (isAdmin) {
        MutableStateFlow(TeamAccessState.Allowed)
    } else {
        combine(
            repository.observeMyInvite(emailLower, currentUserId),
            repository.observeMyAccessRequest(currentUserId)
        ) { invite, request ->
            if (invite != null && invite.active) {
                TeamAccessState.Allowed
            } else {
                TeamAccessState.Restricted(request)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = TeamAccessState.Checking
        )
    }

    private fun <T> Flow<List<T>>.toUiState(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Erro ao carregar $label."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val clientsState: StateFlow<UiState<List<ClientRecord>>> =
        repository.observeClients(currentUserId, isAdmin)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("clientes")

    val proposalsState: StateFlow<UiState<List<CommercialProposal>>> =
        repository.observeProposals(currentUserId, isAdmin)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("propostas")

    val formsState: StateFlow<UiState<List<RegistrationForm>>> =
        repository.observeForms(currentUserId, isAdmin)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("fichas cadastrais")

    val submissionsState: StateFlow<UiState<List<SubmissionPackage>>> =
        repository.observeSubmissions(currentUserId, isAdmin)
            .map { list -> list.sortedByDescending { it.sentAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("envios")

    val ocrHistoryState: StateFlow<UiState<List<OcrScanRecord>>> =
        repository.observeOcrHistory(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("histórico OCR")

    val integrationsState: StateFlow<UiState<List<ExternalDbConfig>>> =
        repository.observeIntegrations(currentUserId)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("integrações")

    val invitesState: StateFlow<UiState<List<TeamInvite>>> =
        (if (isAdmin) repository.observeInvites(currentUserId) else flowOf(emptyList()))
            .map { list -> list.sortedBy { it.displayName.lowercase() } }
            .toUiState("equipe")

    val accessRequestsState: StateFlow<UiState<List<AccessRequest>>> =
        (if (isAdmin) repository.observeAccessRequests(currentUserId) else flowOf(emptyList()))
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("solicitações")

    private val _ocrState = MutableStateFlow<OcrProcessState>(OcrProcessState.Idle)
    val ocrState: StateFlow<OcrProcessState> = _ocrState.asStateFlow()

    private val _previewBitmaps = MutableStateFlow<List<Bitmap>>(emptyList())
    val previewBitmaps: StateFlow<List<Bitmap>> = _previewBitmaps.asStateFlow()

    private val _queuedOcrPages = MutableStateFlow<List<QueuedOcrPage>>(emptyList())
    val queuedOcrPages: StateFlow<List<QueuedOcrPage>> = _queuedOcrPages.asStateFlow()

    private val _syncFeedback = MutableStateFlow(SyncFeedback())
    val syncFeedback: StateFlow<SyncFeedback> = _syncFeedback.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isSubmittingRequest = MutableStateFlow(false)
    val isSubmittingRequest: StateFlow<Boolean> = _isSubmittingRequest.asStateFlow()

    private val _isMigrating = MutableStateFlow(false)
    val isMigrating: StateFlow<Boolean> = _isMigrating.asStateFlow()

    // Cross-tab draft handoff (OCR -> Client / Form / Proposal, Client -> Proposal / Form, Proposal <-> Form)
    private val _pendingClientDraft = MutableStateFlow<ClientRecord?>(null)
    val pendingClientDraft: StateFlow<ClientRecord?> = _pendingClientDraft.asStateFlow()

    private val _pendingProposalDraft = MutableStateFlow<CommercialProposal?>(null)
    val pendingProposalDraft: StateFlow<CommercialProposal?> = _pendingProposalDraft.asStateFlow()

    private val _pendingFormDraft = MutableStateFlow<RegistrationForm?>(null)
    val pendingFormDraft: StateFlow<RegistrationForm?> = _pendingFormDraft.asStateFlow()

    private val _sendProgress = MutableStateFlow(SendDossierProgress())
    val sendProgress: StateFlow<SendDossierProgress> = _sendProgress.asStateFlow()

    private val _sendSheetRequest = MutableStateFlow<SendSheetRequest?>(null)
    val sendSheetRequest: StateFlow<SendSheetRequest?> = _sendSheetRequest.asStateFlow()

    fun notifyUser(message: String) { _toastMessage.value = message }
    fun consumeToast() { _toastMessage.value = null }
    fun clearSyncFeedback() { _syncFeedback.value = SyncFeedback() }
    fun queueClientDraft(draft: ClientRecord) { _pendingClientDraft.value = draft }
    fun consumeClientDraft(): ClientRecord? = _pendingClientDraft.value.also { _pendingClientDraft.value = null }
    fun queueProposalDraft(draft: CommercialProposal) { _pendingProposalDraft.value = draft }
    fun consumeProposalDraft(): CommercialProposal? = _pendingProposalDraft.value.also { _pendingProposalDraft.value = null }
    fun queueFormDraft(draft: RegistrationForm) { _pendingFormDraft.value = draft }
    fun consumeFormDraft(): RegistrationForm? = _pendingFormDraft.value.also { _pendingFormDraft.value = null }

    fun openSendSheet(
        proposal: CommercialProposal? = null,
        form: RegistrationForm? = null,
        includeQueuedOcr: Boolean = false
    ) {
        _sendProgress.value = SendDossierProgress()
        _sendSheetRequest.value = SendSheetRequest(
            initialProposal = proposal,
            initialForm = form,
            initialAttachments = emptyList()
        )
    }

    fun closeSendSheet() {
        if (!_sendProgress.value.isSending) {
            _sendSheetRequest.value = null
            _sendProgress.value = SendDossierProgress()
        }
    }

    // --- TEAM ACCESS & ADMIN ---

    fun requestTeamAccess() {
        viewModelScope.launch {
            _isSubmittingRequest.value = true
            repository.submitAccessRequest(currentUserEmail, currentUserName)
                .onSuccess { _toastMessage.value = "Solicitação enviada para a Secretaria!" }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao enviar solicitação." }
            _isSubmittingRequest.value = false
        }
    }

    fun inviteBroker(email: String, displayName: String, role: String = "BROKER", onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveInvite(email, displayName, role, active = true)
                .onSuccess {
                    _toastMessage.value = "Acesso liberado para ${email.trim().lowercase()}!"
                    onSuccess()
                }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao adicionar corretor." }
        }
    }

    fun toggleInviteActive(invite: TeamInvite) {
        viewModelScope.launch {
            repository.saveInvite(invite.email, invite.displayName, invite.role, active = !invite.active)
                .onSuccess {
                    _toastMessage.value = if (!invite.active) "Acesso reativado." else "Acesso desativado."
                }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao atualizar acesso." }
        }
    }

    fun removeInvite(invite: TeamInvite) {
        viewModelScope.launch {
            repository.deleteInvite(invite.email)
                .onSuccess { _toastMessage.value = "Convite removido." }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao remover convite." }
        }
    }

    fun approveAccessRequest(request: AccessRequest) {
        viewModelScope.launch {
            val inviteRes = repository.saveInvite(
                email = request.email,
                displayName = request.displayName.ifBlank { request.email.substringBefore("@") },
                role = "BROKER",
                active = true
            )
            if (inviteRes.isSuccess) {
                repository.updateAccessRequestStatus(request.uid.ifBlank { request.id }, "APPROVED")
                _toastMessage.value = "Acesso aprovado para ${request.email}!"
            } else {
                _toastMessage.value = inviteRes.exceptionOrNull()?.message ?: "Erro ao aprovar acesso."
            }
        }
    }

    fun rejectAccessRequest(request: AccessRequest) {
        viewModelScope.launch {
            repository.updateAccessRequestStatus(request.uid.ifBlank { request.id }, "REJECTED")
                .onSuccess { _toastMessage.value = "Solicitação recusada." }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao recusar solicitação." }
        }
    }

    fun migrateLegacyData() {
        viewModelScope.launch {
            _isMigrating.value = true
            repository.migrateLegacyUserRecords()
                .onSuccess { msg -> _toastMessage.value = msg }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao migrar registros antigos." }
            _isMigrating.value = false
        }
    }

    // --- OCR (Multi-photo & PDF) ---

    fun resetOcr() {
        _ocrState.value = OcrProcessState.Idle
        _previewBitmaps.value = emptyList()
        _queuedOcrPages.value = emptyList()
    }

    fun addOcrUris(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val current = _queuedOcrPages.value.toMutableList()
        var added = 0
        uris.forEach { uri ->
            if (current.size >= MAX_OCR_PAGES) return@forEach
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val isPdf = mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")
            val indexLabel = current.size + 1
            val label = if (isPdf) "PDF #$indexLabel" else "Foto #$indexLabel"
            current.add(
                QueuedOcrPage(
                    id = "${System.currentTimeMillis()}_${indexLabel}_${uri.hashCode()}",
                    uri = uri,
                    label = label,
                    isPdf = isPdf
                )
            )
            added++
        }
        _queuedOcrPages.value = current
        if (added < uris.size) {
            _toastMessage.value = "Limite máximo de $MAX_OCR_PAGES arquivos/páginas por leitura."
        }
    }

    fun removeQueuedOcrPage(id: String) {
        _queuedOcrPages.value = _queuedOcrPages.value.filterNot { it.id == id }
    }

    fun processQueuedDocuments(context: Context) {
        val uris = _queuedOcrPages.value.map { it.uri }
        if (uris.isEmpty()) {
            _toastMessage.value = "Adicione pelo menos uma foto ou PDF antes de extrair."
            return
        }
        processDocumentUris(context, uris)
    }

    fun processDocumentUris(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _ocrState.value = OcrProcessState.Processing
            try {
                val bitmaps = ocrService.loadBitmapsFromUris(context, uris, MAX_OCR_PAGES)
                if (bitmaps.isEmpty()) {
                    _ocrState.value = OcrProcessState.Error("Não foi possível renderizar os arquivos selecionados.")
                    return@launch
                }
                _previewBitmaps.value = bitmaps
                val result = ocrService.extractDocuments(bitmaps)
                result.onSuccess { draft ->
                    val historyResult = repository.saveOcrHistory(
                        OcrScanRecord(
                            documentType = draft.documentType,
                            extractedName = draft.fullName,
                            extractedDocument = draft.documentNumber,
                            rawText = draft.rawText,
                            confidenceNote = draft.confidenceNote
                        )
                    )
                    historyResult.onFailure { err ->
                        _toastMessage.value = "Leitura concluída, mas falhou ao salvar no histórico: ${err.localizedMessage ?: "erro no Firestore"}"
                    }
                    val savedDraft = draft.copy(ocrHistoryId = historyResult.getOrNull().orEmpty())
                    _ocrState.value = OcrProcessState.Success(savedDraft)
                }.onFailure { err ->
                    _ocrState.value = OcrProcessState.Error(err.message ?: "Falha ao ler documentos.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ocrState.value = OcrProcessState.Error(e.localizedMessage ?: "Erro ao abrir imagens ou PDF.")
            }
        }
    }

    fun updateOcrDraft(transform: (OcrExtractionDraft) -> OcrExtractionDraft) {
        val current = _ocrState.value
        if (current is OcrProcessState.Success) {
            _ocrState.value = OcrProcessState.Success(transform(current.draft))
        }
    }

    fun markOcrHistoryApplied(ocrId: String, target: String) {
        if (ocrId.isBlank()) return
        viewModelScope.launch {
            repository.markOcrApplied(ocrId, target)
        }
    }

    fun deleteOcrRecord(ocrId: String) {
        viewModelScope.launch {
            repository.deleteOcrHistory(ocrId)
                .onSuccess { _toastMessage.value = "Registro OCR removido." }
                .onFailure { _toastMessage.value = "Erro ao remover registro OCR." }
        }
    }

    // --- CLIENTS CRUD ---

    fun saveClient(client: ClientRecord, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveClient(client)
                .onSuccess {
                    _toastMessage.value = if (client.id.isBlank()) "Cliente cadastrado com sucesso!" else "Cliente atualizado!"
                    onSuccess()
                }
                .onFailure { err ->
                    _toastMessage.value = err.message ?: "Erro ao salvar cliente."
                }
        }
    }

    fun deleteClient(clientId: String) {
        viewModelScope.launch {
            repository.deleteClient(clientId)
                .onSuccess { _toastMessage.value = "Cliente excluído." }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao excluir cliente." }
        }
    }

    // --- PROPOSALS CRUD ---

    fun saveProposal(proposal: CommercialProposal, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveProposal(proposal)
                .onSuccess {
                    _toastMessage.value = if (proposal.id.isBlank()) "Proposta comercial criada!" else "Proposta atualizada!"
                    onSuccess()
                }
                .onFailure { err ->
                    _toastMessage.value = err.message ?: "Erro ao salvar proposta."
                }
        }
    }

    fun deleteProposal(proposalId: String) {
        viewModelScope.launch {
            repository.deleteProposal(proposalId)
                .onSuccess { _toastMessage.value = "Proposta excluída." }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao excluir proposta." }
        }
    }

    // --- REGISTRATION FORMS CRUD ---

    fun saveForm(form: RegistrationForm, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveForm(form)
                .onSuccess {
                    _toastMessage.value = if (form.id.isBlank()) "Ficha cadastral salva!" else "Ficha cadastral atualizada!"
                    onSuccess()
                }
                .onFailure { err ->
                    _toastMessage.value = err.message ?: "Erro ao salvar ficha."
                }
        }
    }

    fun deleteForm(formId: String) {
        viewModelScope.launch {
            repository.deleteForm(formId)
                .onSuccess { _toastMessage.value = "Ficha cadastral excluída." }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao excluir ficha." }
        }
    }

    // --- AUTOMATED SUBMISSION TO WEBAPP ---

    fun sendDossierPackage(
        context: Context,
        proposal: CommercialProposal?,
        form: RegistrationForm?,
        localAttachments: List<LocalAttachmentDraft>,
        notes: String,
        autoAttachPdfs: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (proposal == null && form == null && localAttachments.isEmpty()) {
            _sendProgress.value = SendDossierProgress(lastError = "Selecione ao menos uma proposta, ficha ou documento anexo.")
            return
        }
        viewModelScope.launch {
            try {
                _sendProgress.value = SendDossierProgress(isSending = true, progressText = "Preparando documentos...")

                var savedProposal = proposal
                if (proposal != null) {
                    val hasName = proposal.proponent1.fullName.isNotBlank() || proposal.clientName.isNotBlank()
                    if (!hasName) {
                        _sendProgress.value = SendDossierProgress(lastError = "Preencha o nome do cliente na Proposta antes de enviar.")
                        return@launch
                    }
                    _sendProgress.value = SendDossierProgress(isSending = true, progressText = "Salvando proposta comercial...")
                    val savePropRes = repository.saveProposal(proposal)
                    if (savePropRes.isFailure) {
                        _sendProgress.value = SendDossierProgress(lastError = savePropRes.exceptionOrNull()?.message ?: "Erro ao salvar proposta.")
                        return@launch
                    }
                    savedProposal = proposal.copy(id = savePropRes.getOrThrow())
                }

                var savedForm = form
                if (form != null) {
                    val hasName = form.buyer1.fullName.isNotBlank() || form.fullNameOrCompany.isNotBlank()
                    if (!hasName) {
                        _sendProgress.value = SendDossierProgress(lastError = "Preencha o nome do 1º proponente na Ficha antes de enviar.")
                        return@launch
                    }
                    _sendProgress.value = SendDossierProgress(isSending = true, progressText = "Salvando ficha cadastral...")
                    val saveFormRes = repository.saveForm(form)
                    if (saveFormRes.isFailure) {
                        _sendProgress.value = SendDossierProgress(lastError = saveFormRes.exceptionOrNull()?.message ?: "Erro ao salvar ficha.")
                        return@launch
                    }
                    savedForm = form.copy(id = saveFormRes.getOrThrow())
                }

                val allChunks = mutableListOf<PreparedAttachmentChunk>()
                var fileCount = 0

                if (autoAttachPdfs && savedProposal != null) {
                    _sendProgress.value = SendDossierProgress(isSending = true, progressText = "Gerando PDF da Proposta...")
                    val (fileName, bytes) = withContext(Dispatchers.Default) {
                        PdfFormExporter.generateProposalPdfBytes(context, savedProposal).getOrThrow()
                    }
                    allChunks += withContext(Dispatchers.Default) {
                        AttachmentProcessor.chunkBytes(bytes, fileName, "application/pdf", "PROPOSTA_PDF")
                    }
                    fileCount++
                }

                if (autoAttachPdfs && savedForm != null) {
                    _sendProgress.value = SendDossierProgress(isSending = true, progressText = "Gerando PDF da Ficha Cadastral...")
                    val (fileName, bytes) = withContext(Dispatchers.Default) {
                        PdfFormExporter.generateRegistrationFormPdfBytes(context, savedForm).getOrThrow()
                    }
                    allChunks += withContext(Dispatchers.Default) {
                        AttachmentProcessor.chunkBytes(bytes, fileName, "application/pdf", "FICHA_PDF")
                    }
                    fileCount++
                }

                localAttachments.forEachIndexed { idx, draft ->
                    _sendProgress.value = SendDossierProgress(
                        isSending = true,
                        progressText = "Processando anexo ${idx + 1}/${localAttachments.size}: ${draft.fileName}..."
                    )
                    val chunksRes = AttachmentProcessor.prepareFromUri(
                        context = context,
                        uri = Uri.parse(draft.uriString),
                        fileName = draft.fileName,
                        mimeType = draft.mimeType,
                        category = draft.category
                    )
                    if (chunksRes.isFailure) {
                        _sendProgress.value = SendDossierProgress(
                            lastError = chunksRes.exceptionOrNull()?.message ?: "Erro ao processar ${draft.fileName}."
                        )
                        return@launch
                    }
                    allChunks += chunksRes.getOrThrow()
                    fileCount++
                }

                val clientName = savedForm?.buyer1?.fullName?.ifBlank { savedForm.fullNameOrCompany }?.takeIf { it.isNotBlank() }
                    ?: savedProposal?.proponent1?.fullName?.ifBlank { savedProposal.clientName }?.takeIf { it.isNotBlank() }
                    ?: "Documentos Avulsos"
                val clientDoc = savedForm?.buyer1?.cpf?.ifBlank { savedForm.cpfOrCnpj }?.takeIf { it.isNotBlank() }
                    ?: savedProposal?.proponent1?.cpf?.ifBlank { savedProposal.clientDocument }?.takeIf { it.isNotBlank() }
                    ?: ""
                val enterprise = savedProposal?.enterprise?.takeIf { it.isNotBlank() }
                    ?: savedForm?.enterprise?.takeIf { it.isNotBlank() }
                    ?: ""
                val unit = savedProposal?.unit?.takeIf { it.isNotBlank() }
                    ?: savedForm?.unit?.takeIf { it.isNotBlank() }
                    ?: ""
                val brokerName = savedProposal?.broker1?.takeIf { it.isNotBlank() }
                    ?: savedForm?.brokerName?.takeIf { it.isNotBlank() }
                    ?: currentUserName
                val parts = listOfNotNull(
                    "Proposta".takeIf { savedProposal != null },
                    "Ficha".takeIf { savedForm != null },
                    "${localAttachments.size} anexo(s)".takeIf { localAttachments.isNotEmpty() }
                )
                val title = "${parts.joinToString(" + ")} — $clientName"

                val createRes = repository.createSubmissionPackage(
                    title = title,
                    clientName = clientName,
                    clientDocument = clientDoc,
                    enterprise = enterprise,
                    unit = unit,
                    totalValue = savedProposal?.totalValue ?: 0.0,
                    proposalId = savedProposal?.id.orEmpty(),
                    proposalNumber = savedProposal?.proposalNumber.orEmpty(),
                    formId = savedForm?.id.orEmpty(),
                    hasProposal = savedProposal != null,
                    hasForm = savedForm != null,
                    attachmentCount = fileCount,
                    brokerName = brokerName,
                    notes = notes,
                    chunks = allChunks,
                    onProgress = { msg ->
                        _sendProgress.value = SendDossierProgress(isSending = true, progressText = msg)
                    }
                )

                createRes.onSuccess {
                    _sendProgress.value = SendDossierProgress()
                    _sendSheetRequest.value = null
                    _toastMessage.value = "Enviado com sucesso para o WebApp! ($fileCount arquivo(s))"
                    onSuccess()
                }.onFailure { err ->
                    _sendProgress.value = SendDossierProgress(lastError = err.message ?: "Erro ao enviar pacote ao WebApp.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _sendProgress.value = SendDossierProgress(lastError = e.localizedMessage ?: "Falha ao preparar o envio.")
            }
        }
    }

    fun updateSubmissionStatus(submissionId: String, status: String) {
        viewModelScope.launch {
            repository.updateSubmissionStatus(submissionId, status)
                .onSuccess { _toastMessage.value = "Status do envio atualizado." }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao atualizar envio." }
        }
    }

    fun deleteSubmission(submissionId: String) {
        viewModelScope.launch {
            repository.deleteSubmission(submissionId)
                .onSuccess { _toastMessage.value = "Envio excluído." }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao excluir envio." }
        }
    }

    // --- EXTERNAL DATABASE INTEGRATION ---

    fun getLocalApiKey(integrationId: String): String = syncService.getApiKey(integrationId)

    fun saveIntegration(config: ExternalDbConfig, apiKey: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveIntegration(config)
                .onSuccess { id ->
                    if (apiKey.isNotBlank()) syncService.saveApiKey(id, apiKey)
                    else if (config.id.isNotBlank() && apiKey.isEmpty()) syncService.clearApiKey(id)
                    _toastMessage.value = "Integração salva com segurança!"
                    onSaved()
                }
                .onFailure { err ->
                    _toastMessage.value = err.message ?: "Erro ao salvar integração."
                }
        }
    }

    fun deleteIntegration(integrationId: String) {
        viewModelScope.launch {
            syncService.clearApiKey(integrationId)
            repository.deleteIntegration(integrationId)
                .onSuccess { _toastMessage.value = "Integração removida." }
                .onFailure { err -> _toastMessage.value = err.message ?: "Erro ao remover integração." }
        }
    }

    fun testExternalConnection(config: ExternalDbConfig, apiKeyOverride: String? = null) {
        viewModelScope.launch {
            _syncFeedback.value = SyncFeedback(isBusy = true, message = "Testando conexão com ${config.name}...")
            val res = syncService.testConnection(config, apiKeyOverride)
            _syncFeedback.value = SyncFeedback(
                isBusy = false,
                isError = !res.success,
                message = res.message
            )
            if (config.id.isNotBlank()) {
                repository.updateIntegrationSyncStatus(config.id, res.message)
            }
        }
    }

    fun pushToExternalDb(config: ExternalDbConfig) {
        val clients = (clientsState.value as? UiState.Success)?.data.orEmpty()
        val proposals = (proposalsState.value as? UiState.Success)?.data.orEmpty()
        val forms = (formsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _syncFeedback.value = SyncFeedback(isBusy = true, message = "Enviando registros para ${config.name}...")
            val res = syncService.pushAllData(config, clients, proposals, forms)
            _syncFeedback.value = SyncFeedback(
                isBusy = false,
                isError = !res.success,
                message = res.message
            )
            if (config.id.isNotBlank()) {
                repository.updateIntegrationSyncStatus(config.id, res.message)
            }
            if (res.success) {
                clients.filter { it.syncStatus != "SYNCED" }.forEach {
                    repository.saveClient(it.copy(syncStatus = "SYNCED"))
                }
                proposals.filter { it.syncStatus != "SYNCED" }.forEach {
                    repository.saveProposal(it.copy(syncStatus = "SYNCED"))
                }
                forms.filter { it.syncStatus != "SYNCED" }.forEach {
                    repository.saveForm(it.copy(syncStatus = "SYNCED"))
                }
            }
        }
    }

    fun pullClientsFromExternalDb(config: ExternalDbConfig) {
        val existingClients = (clientsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _syncFeedback.value = SyncFeedback(isBusy = true, message = "Importando clientes de ${config.name}...")
            val result = syncService.pullClients(config)
            result.onSuccess { pull ->
                var imported = 0
                val existingDocs = existingClients
                    .mapNotNull { it.documentNumber.replace(Regex("[^0-9]"), "").takeIf(String::isNotBlank) }
                    .toMutableSet()
                val existingExtIds = existingClients
                    .mapNotNull { it.externalId.takeIf(String::isNotBlank) }
                    .toMutableSet()

                for (incoming in pull.clients) {
                    val cleanDoc = incoming.documentNumber.replace(Regex("[^0-9]"), "")
                    val isDuplicate = (cleanDoc.isNotBlank() && cleanDoc in existingDocs) ||
                        (incoming.externalId.isNotBlank() && incoming.externalId in existingExtIds)
                    if (!isDuplicate) {
                        val saved = repository.saveClient(incoming)
                        if (saved.isSuccess) {
                            imported++
                            if (cleanDoc.isNotBlank()) existingDocs.add(cleanDoc)
                            if (incoming.externalId.isNotBlank()) existingExtIds.add(incoming.externalId)
                        }
                    }
                }
                val summary = "$imported novo(s) cliente(s) importado(s) (${pull.clients.size} lidos)."
                _syncFeedback.value = SyncFeedback(isBusy = false, isError = false, message = summary)
                if (config.id.isNotBlank()) repository.updateIntegrationSyncStatus(config.id, summary)
            }.onFailure { err ->
                val msg = err.message ?: "Falha ao importar clientes."
                _syncFeedback.value = SyncFeedback(isBusy = false, isError = true, message = msg)
                if (config.id.isNotBlank()) repository.updateIntegrationSyncStatus(config.id, msg)
            }
        }
    }

    fun buildJsonExport(): String {
        val clients = (clientsState.value as? UiState.Success)?.data.orEmpty()
        val proposals = (proposalsState.value as? UiState.Success)?.data.orEmpty()
        val forms = (formsState.value as? UiState.Success)?.data.orEmpty()
        return syncService.buildExportJson(clients, proposals, forms)
    }

    private companion object {
        const val TAG = "DocFlowVM"
    }
}
