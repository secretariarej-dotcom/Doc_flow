package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.data.model.CommissionRecord
import com.example.data.model.ContractRecord
import com.example.data.model.SignatureRequest
import com.example.data.model.WeboPayRecord
import com.example.data.repository.ADMIN_EMAIL
import com.example.data.repository.SalesSecretaryRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SalesSecretaryViewModel(
    private val repository: SalesSecretaryRepository,
    private val currentUserId: String,
    currentUserEmail: String
) : ViewModel() {

    val isAdmin: Boolean = currentUserEmail.trim().lowercase() == ADMIN_EMAIL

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

    val commissionsState: StateFlow<UiState<List<CommissionRecord>>> =
        repository.observeCommissions(currentUserId, isAdmin)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("comissões")

    val contractsState: StateFlow<UiState<List<ContractRecord>>> =
        repository.observeContracts(currentUserId, isAdmin)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("contratos")

    val weboPayState: StateFlow<UiState<List<WeboPayRecord>>> =
        repository.observeWeboPayRecords(currentUserId, isAdmin)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("WeboPay")

    val signatureRequestsState: StateFlow<UiState<List<SignatureRequest>>> =
        repository.observeSignatureRequests(currentUserId, isAdmin)
            .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("assinaturas")

    fun saveCommission(record: CommissionRecord, onDone: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onDone(repository.saveCommission(record))
        }
    }

    fun deleteCommission(id: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(repository.deleteCommission(id))
        }
    }

    fun saveContract(record: ContractRecord, onDone: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onDone(repository.saveContract(record))
        }
    }

    fun deleteContract(id: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(repository.deleteContract(id))
        }
    }

    fun saveWeboPayRecord(record: WeboPayRecord, onDone: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onDone(repository.saveWeboPayRecord(record))
        }
    }

    fun deleteWeboPayRecord(id: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(repository.deleteWeboPayRecord(id))
        }
    }

    fun saveSignatureRequest(record: SignatureRequest, onDone: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onDone(repository.saveSignatureRequest(record))
        }
    }

    fun deleteSignatureRequest(id: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(repository.deleteSignatureRequest(id))
        }
    }

    companion object {
        private const val TAG = "SalesSecretaryVM"
    }
}
