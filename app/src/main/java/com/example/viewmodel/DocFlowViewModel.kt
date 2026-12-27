package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.ExternalDbConfig
import com.example.data.model.OcrExtractionDraft
import com.example.data.model.OcrScanRecord
import com.example.data.model.RegistrationForm
import com.example.data.remote.ExternalDbSyncService
import com.example.data.remote.OcrExtractorService
import com.example.data.repository.DocFlowRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface OcrProcessState {
    data object Idle : OcrProcessState
    data object Processing : OcrProcessState
    data class Success(val draft: OcrExtractionDraft) : OcrProcessState
    data class Error(val message: String) : OcrProcessState
}

data class SyncFeedback(
    val isBusy: Boolean = false,
    val isError: Boolean = false,
    val message: String = ""
)

class DocFlowViewModel(
    private val repository: DocFlowRepository,
    private val ocrService: OcrExtractorService,
    private val syncService: ExternalDbSyncService,
    private val currentUserId: String
) : ViewModel() {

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
        repository.observeClients(currentUserId)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("clientes")

    val proposalsState: StateFlow<UiState<List<CommercialProposal>>> =
        repository.observeProposals(currentUserId)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("propostas")

    val formsState: StateFlow<UiState<List<RegistrationForm>>> =
        repository.observeForms(currentUserId)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("fichas cadastrais")

    val ocrHistoryState: StateFlow<UiState<List<OcrScanRecord>>> =
        repository.observeOcrHistory(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("histórico OCR")

    val integrationsState: StateFlow<UiState<List<ExternalDbConfig>>> =
        repository.observeIntegrations(currentUserId)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("integrações")

    private val _ocrState = MutableStateFlow<OcrProcessState>(OcrProcessState.Idle)
    val ocrState: StateFlow<OcrProcessState> = _ocrState.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    private val _syncFeedback = MutableStateFlow(SyncFeedback())
    val syncFeedback: StateFlow<SyncFeedback> = _syncFeedback.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Cross-tab draft handoff (OCR -> Client / Form / Proposal, Client -> Proposal / Form)
    private val _pendingClientDraft = MutableStateFlow<ClientRecord?>(null)
    val pendingClientDraft: StateFlow<ClientRecord?> = _pendingClientDraft.asStateFlow()

    private val _pendingProposalDraft = MutableStateFlow<CommercialProposal?>(null)
    val pendingProposalDraft: StateFlow<CommercialProposal?> = _pendingProposalDraft.asStateFlow()

    private val _pendingFormDraft = MutableStateFlow<RegistrationForm?>(null)
    val pendingFormDraft: StateFlow<RegistrationForm?> = _pendingFormDraft.asStateFlow()

    fun notifyUser(message: String) { _toastMessage.value = message }
    fun consumeToast() { _toastMessage.value = null }
    fun clearSyncFeedback() { _syncFeedback.value = SyncFeedback() }
    fun queueClientDraft(draft: ClientRecord) { _pendingClientDraft.value = draft }
    fun consumeClientDraft(): ClientRecord? = _pendingClientDraft.value.also { _pendingClientDraft.value = null }
    fun queueProposalDraft(draft: CommercialProposal) { _pendingProposalDraft.value = draft }
    fun consumeProposalDraft(): CommercialProposal? = _pendingProposalDraft.value.also { _pendingProposalDraft.value = null }
    fun queueFormDraft(draft: RegistrationForm) { _pendingFormDraft.value = draft }
    fun consumeFormDraft(): RegistrationForm? = _pendingFormDraft.value.also { _pendingFormDraft.value = null }

    // --- OCR ---

    fun resetOcr() {
        _ocrState.value = OcrProcessState.Idle
        _previewBitmap.value = null
    }

    fun processImageUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _ocrState.value = OcrProcessState.Processing
            try {
                val bitmap = ocrService.loadScaledBitmap(context, uri)
                _previewBitmap.value = bitmap
                val result = ocrService.extractDocument(bitmap)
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
                    val savedDraft = draft.copy(ocrHistoryId = historyResult.getOrNull().orEmpty())
                    _ocrState.value = OcrProcessState.Success(savedDraft)
                }.onFailure { err ->
                    _ocrState.value = OcrProcessState.Error(err.message ?: "Falha ao ler documento.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ocrState.value = OcrProcessState.Error(e.localizedMessage ?: "Erro ao abrir imagem.")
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
