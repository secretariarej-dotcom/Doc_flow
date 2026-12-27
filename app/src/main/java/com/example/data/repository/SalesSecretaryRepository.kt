package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.validateSafeHttpUrl
import com.example.data.model.CommissionRecord
import com.example.data.model.ContractRecord
import com.example.data.model.SalesSecretaryEnums
import com.example.data.model.SignatureRequest
import com.example.data.model.WeboPayRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val MAX_SIG_BASE64 = 59_000

class SalesSecretaryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun teamRoot() = db.collection("teams").document(TEAM_ID)

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")

    private fun currentEmailLower(): String = auth.currentUser?.email.orEmpty().trim().lowercase()

    private fun currentDisplayName(): String = auth.currentUser?.displayName.orEmpty().trim().take(120)

    private fun <T> observeTeamCollection(
        collectionName: String,
        clazz: Class<T>,
        userId: String,
        isAdmin: Boolean
    ): Flow<List<T>> = flow {
        val col = teamRoot().collection(collectionName)
        val query = if (isAdmin) col else col.whereEqualTo("userId", userId)
        val path = "teams/$TEAM_ID/$collectionName"
        emitAll(
            query.snapshots()
                .map { it.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val ex = fsError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCommissions(userId: String, isAdmin: Boolean): Flow<List<CommissionRecord>> =
        observeTeamCollection("commissions", CommissionRecord::class.java, userId, isAdmin)

    fun observeContracts(userId: String, isAdmin: Boolean): Flow<List<ContractRecord>> =
        observeTeamCollection("contracts", ContractRecord::class.java, userId, isAdmin)

    fun observeWeboPayRecords(userId: String, isAdmin: Boolean): Flow<List<WeboPayRecord>> =
        observeTeamCollection("webopayRecords", WeboPayRecord::class.java, userId, isAdmin)

    fun observeSignatureRequests(userId: String, isAdmin: Boolean): Flow<List<SignatureRequest>> =
        observeTeamCollection("signatureRequests", SignatureRequest::class.java, userId, isAdmin)

    suspend fun saveCommission(record: CommissionRecord): Result<String> {
        val isNew = record.id.isBlank()
        var path = "teams/$TEAM_ID/commissions"
        return try {
            val uid = requireUserId()
            require(record.clientName.isNotBlank()) { "Informe o nome do cliente." }
            val saleVal = record.saleValue.coerceIn(0.0, 1_000_000_000.0)
            val pct = record.commissionPercent.coerceIn(0.0, 100.0)
            val commVal = (if (record.commissionValue > 0.0) record.commissionValue else (saleVal * pct) / 100.0)
                .coerceIn(0.0, 1_000_000_000.0)
            val col = teamRoot().collection("commissions")
            val docRef = if (isNew) col.document() else col.document(record.id)
            path = docRef.path
            val status = record.status.takeIf { it in SalesSecretaryEnums.COMMISSION_STATUSES } ?: "PENDENTE"

            val base = hashMapOf<String, Any>(
                "proposalId" to record.proposalId.trim().take(128),
                "proposalNumber" to record.proposalNumber.trim().take(40),
                "clientName" to record.clientName.trim().take(160),
                "enterprise" to record.enterprise.trim().take(160),
                "unit" to record.unit.trim().take(60),
                "saleValue" to saleVal,
                "commissionPercent" to pct,
                "commissionValue" to commVal,
                "brokerName" to record.brokerName.trim().take(120),
                "brokerShare" to record.brokerShare.coerceIn(0.0, 1_000_000_000.0),
                "managerName" to record.managerName.trim().take(120),
                "managerShare" to record.managerShare.coerceIn(0.0, 1_000_000_000.0),
                "agencyShare" to record.agencyShare.coerceIn(0.0, 1_000_000_000.0),
                "expectedPayDate" to record.expectedPayDate.trim().take(30),
                "status" to status,
                "notes" to record.notes.trim().take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                base["userId"] = uid
                base["createdByEmail"] = currentEmailLower().take(160)
                base["createdByName"] = currentDisplayName()
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            } else {
                docRef.update(base).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCommission(id: String): Result<Unit> =
        deleteTeamDoc("commissions", id)

    suspend fun saveContract(record: ContractRecord): Result<String> {
        val isNew = record.id.isBlank()
        var path = "teams/$TEAM_ID/contracts"
        return try {
            val uid = requireUserId()
            require(record.contractNumber.isNotBlank()) { "Informe o número do contrato." }
            require(record.clientName.isNotBlank()) { "Informe o nome do cliente." }
            val col = teamRoot().collection("contracts")
            val docRef = if (isNew) col.document() else col.document(record.id)
            path = docRef.path
            val type = record.contractType.takeIf { it in SalesSecretaryEnums.CONTRACT_TYPES } ?: "CCV"
            val status = record.status.takeIf { it in SalesSecretaryEnums.CONTRACT_STATUSES } ?: "MINUTA"

            val base = hashMapOf<String, Any>(
                "proposalId" to record.proposalId.trim().take(128),
                "proposalNumber" to record.proposalNumber.trim().take(40),
                "formId" to record.formId.trim().take(128),
                "contractNumber" to record.contractNumber.trim().take(60),
                "contractType" to type,
                "clientName" to record.clientName.trim().take(160),
                "clientDocument" to record.clientDocument.trim().take(32),
                "enterprise" to record.enterprise.trim().take(160),
                "unit" to record.unit.trim().take(60),
                "contractValue" to record.contractValue.coerceIn(0.0, 1_000_000_000.0),
                "brokerName" to record.brokerName.trim().take(120),
                "signedDate" to record.signedDate.trim().take(30),
                "registryDate" to record.registryDate.trim().take(30),
                "status" to status,
                "notes" to record.notes.trim().take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                base["userId"] = uid
                base["createdByEmail"] = currentEmailLower().take(160)
                base["createdByName"] = currentDisplayName()
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            } else {
                docRef.update(base).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContract(id: String): Result<Unit> =
        deleteTeamDoc("contracts", id)

    suspend fun saveWeboPayRecord(record: WeboPayRecord): Result<String> {
        val isNew = record.id.isBlank()
        var path = "teams/$TEAM_ID/webopayRecords"
        return try {
            val uid = requireUserId()
            require(record.referenceCode.isNotBlank()) { "Informe o código de referência." }
            require(record.payerName.isNotBlank()) { "Informe o nome do pagador." }
            val trimmedLink = record.paymentLink.trim()
            require(trimmedLink.isEmpty() || validateSafeHttpUrl(trimmedLink)) {
                "O link de pagamento deve começar com https:// ou http://."
            }
            val col = teamRoot().collection("webopayRecords")
            val docRef = if (isNew) col.document() else col.document(record.id)
            path = docRef.path
            val chargeType = record.chargeType.takeIf { it in SalesSecretaryEnums.WEBOPAY_CHARGE_TYPES } ?: "SINAL"
            val status = record.status.takeIf { it in SalesSecretaryEnums.WEBOPAY_STATUSES } ?: "AGUARDANDO"

            val base = hashMapOf<String, Any>(
                "proposalId" to record.proposalId.trim().take(128),
                "proposalNumber" to record.proposalNumber.trim().take(40),
                "contractId" to record.contractId.trim().take(128),
                "referenceCode" to record.referenceCode.trim().take(60),
                "chargeType" to chargeType,
                "payerName" to record.payerName.trim().take(160),
                "payerDocument" to record.payerDocument.trim().take(32),
                "payerEmail" to record.payerEmail.trim().take(160),
                "payerPhone" to record.payerPhone.trim().take(40),
                "amount" to record.amount.coerceIn(0.0, 1_000_000_000.0),
                "dueDate" to record.dueDate.trim().take(30),
                "paidDate" to record.paidDate.trim().take(30),
                "paymentLink" to trimmedLink.take(500),
                "status" to status,
                "notes" to record.notes.trim().take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                base["userId"] = uid
                base["createdByEmail"] = currentEmailLower().take(160)
                base["createdByName"] = currentDisplayName()
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            } else {
                docRef.update(base).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWeboPayRecord(id: String): Result<Unit> =
        deleteTeamDoc("webopayRecords", id)

    suspend fun saveSignatureRequest(record: SignatureRequest): Result<String> {
        val isNew = record.id.isBlank()
        var path = "teams/$TEAM_ID/signatureRequests"
        return try {
            val uid = requireUserId()
            require(record.documentTitle.isNotBlank()) { "Informe o título do documento." }
            require(record.signerName.isNotBlank()) { "Informe o nome do signatário." }
            val trimmedUrl = record.externalUrl.trim()
            require(trimmedUrl.isEmpty() || validateSafeHttpUrl(trimmedUrl)) {
                "O link externo deve começar com https:// ou http://."
            }
            require(record.signatureBase64.length <= MAX_SIG_BASE64) {
                "A imagem da assinatura excedeu o limite permitido."
            }
            val col = teamRoot().collection("signatureRequests")
            val docRef = if (isNew) col.document() else col.document(record.id)
            path = docRef.path
            val docType = record.documentType.takeIf { it in SalesSecretaryEnums.SIGNATURE_DOC_TYPES } ?: "CONTRATO"
            val channel = record.channel.takeIf { it in SalesSecretaryEnums.SIGNATURE_CHANNELS } ?: "WHATSAPP"
            val status = record.status.takeIf { it in SalesSecretaryEnums.SIGNATURE_STATUSES } ?: "PENDENTE"

            val base = hashMapOf<String, Any>(
                "documentType" to docType,
                "documentId" to record.documentId.trim().take(128),
                "documentTitle" to record.documentTitle.trim().take(200),
                "signerName" to record.signerName.trim().take(160),
                "signerDocument" to record.signerDocument.trim().take(32),
                "signerEmail" to record.signerEmail.trim().take(160),
                "signerPhone" to record.signerPhone.trim().take(40),
                "channel" to channel,
                "externalUrl" to trimmedUrl.take(500),
                "signatureBase64" to record.signatureBase64,
                "sentDate" to record.sentDate.trim().take(30),
                "signedDate" to record.signedDate.trim().take(30),
                "status" to status,
                "notes" to record.notes.trim().take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                base["userId"] = uid
                base["createdByEmail"] = currentEmailLower().take(160)
                base["createdByName"] = currentDisplayName()
                base["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(base).await()
            } else {
                docRef.update(base).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSignatureRequest(id: String): Result<Unit> =
        deleteTeamDoc("signatureRequests", id)

    private suspend fun deleteTeamDoc(collectionName: String, id: String): Result<Unit> {
        var path = "teams/$TEAM_ID/$collectionName/$id"
        return try {
            requireUserId()
            require(id.isNotBlank())
            val docRef = teamRoot().collection(collectionName).document(id)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
