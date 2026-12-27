package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.PreparedAttachmentChunk
import com.example.data.model.AccessRequest
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.ExternalDbConfig
import com.example.data.model.OcrScanRecord
import com.example.data.model.RegistrationForm
import com.example.data.model.SubmissionPackage
import com.example.data.model.TeamInvite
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

const val TEAM_ID = "rej-imoveis"
const val ADMIN_EMAIL = "secretaria.rej@gmail.com"
private const val MAX_SIGNATURE_LEN = 59_000

class DocFlowRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun teamRoot() = db.collection("teams").document(TEAM_ID)

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")
    }

    private fun currentEmailLower(): String =
        auth.currentUser?.email.orEmpty().trim().lowercase()

    private fun currentDisplayName(): String =
        auth.currentUser?.displayName.orEmpty().trim().take(120)

    private fun <T> observeQuery(
        path: String,
        expectedUid: String,
        query: com.google.firebase.firestore.Query,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private fun <T> observeUserCollection(
        collectionName: String,
        clazz: Class<T>,
        expectedUid: String
    ): Flow<List<T>> = observeQuery(
        path = "users/$expectedUid/$collectionName",
        expectedUid = expectedUid,
        query = db.collection("users").document(expectedUid).collection(collectionName),
        clazz = clazz
    )

    private fun <T> observeTeamCollection(
        collectionName: String,
        clazz: Class<T>,
        userId: String,
        isAdmin: Boolean
    ): Flow<List<T>> {
        val col = teamRoot().collection(collectionName)
        val query = if (isAdmin) col else col.whereEqualTo("userId", userId)
        return observeQuery(
            path = "teams/$TEAM_ID/$collectionName",
            expectedUid = userId,
            query = query,
            clazz = clazz
        )
    }

    fun observeClients(userId: String, isAdmin: Boolean): Flow<List<ClientRecord>> =
        observeTeamCollection("clients", ClientRecord::class.java, userId, isAdmin)

    fun observeProposals(userId: String, isAdmin: Boolean): Flow<List<CommercialProposal>> =
        observeTeamCollection("proposals", CommercialProposal::class.java, userId, isAdmin)

    fun observeForms(userId: String, isAdmin: Boolean): Flow<List<RegistrationForm>> =
        observeTeamCollection("registrationForms", RegistrationForm::class.java, userId, isAdmin)

    fun observeSubmissions(userId: String, isAdmin: Boolean): Flow<List<SubmissionPackage>> =
        observeTeamCollection("submissions", SubmissionPackage::class.java, userId, isAdmin)

    fun observeOcrHistory(userId: String): Flow<List<OcrScanRecord>> =
        observeUserCollection("ocrHistory", OcrScanRecord::class.java, userId)

    fun observeIntegrations(userId: String): Flow<List<ExternalDbConfig>> =
        observeUserCollection("integrations", ExternalDbConfig::class.java, userId)

    // --- TEAM ACCESS, INVITES & REQUESTS ---

    fun observeMyInvite(emailLower: String, expectedUid: String): Flow<TeamInvite?> = flow {
        val safeEmail = emailLower.trim().lowercase()
        if (safeEmail.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "teams/$TEAM_ID/invites/$safeEmail"
        emitAll(
            teamRoot().collection("invites").document(safeEmail)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(TeamInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(firestoreError, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    fun observeMyAccessRequest(userId: String): Flow<AccessRequest?> = flow {
        val path = "teams/$TEAM_ID/accessRequests/$userId"
        emitAll(
            teamRoot().collection("accessRequests").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(AccessRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    fun observeInvites(adminUid: String): Flow<List<TeamInvite>> =
        observeQuery(
            path = "teams/$TEAM_ID/invites",
            expectedUid = adminUid,
            query = teamRoot().collection("invites"),
            clazz = TeamInvite::class.java
        )

    fun observeAccessRequests(adminUid: String): Flow<List<AccessRequest>> =
        observeQuery(
            path = "teams/$TEAM_ID/accessRequests",
            expectedUid = adminUid,
            query = teamRoot().collection("accessRequests"),
            clazz = AccessRequest::class.java
        )

    suspend fun saveInvite(email: String, displayName: String, role: String = "BROKER", active: Boolean = true): Result<Unit> {
        val emailKey = email.trim().lowercase()
        val path = "teams/$TEAM_ID/invites/$emailKey"
        return try {
            require(emailKey.matches(Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
                "Informe um e-mail Google válido."
            }
            val safeName = displayName.trim().take(120).ifEmpty { emailKey.substringBefore("@") }
            val safeRole = if (role == "ADMIN") "ADMIN" else "BROKER"
            val docRef = teamRoot().collection("invites").document(emailKey)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "role" to safeRole,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "email" to emailKey,
                        "displayName" to safeName,
                        "role" to safeRole,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInvite(emailKeyRaw: String): Result<Unit> {
        val emailKey = emailKeyRaw.trim().lowercase()
        val path = "teams/$TEAM_ID/invites/$emailKey"
        return try {
            require(emailKey.isNotBlank())
            teamRoot().collection("invites").document(emailKey).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitAccessRequest(email: String, displayName: String): Result<Unit> {
        val uid = requireUserId()
        val path = "teams/$TEAM_ID/accessRequests/$uid"
        return try {
            val emailLower = email.trim().lowercase()
            require(emailLower.isNotBlank()) { "Conta Google sem e-mail válido." }
            teamRoot().collection("accessRequests").document(uid).set(
                mapOf(
                    "uid" to uid,
                    "email" to emailLower,
                    "displayName" to displayName.trim().take(120),
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccessRequestStatus(reqUid: String, status: String): Result<Unit> {
        val path = "teams/$TEAM_ID/accessRequests/$reqUid"
        return try {
            require(status in listOf("PENDING", "APPROVED", "REJECTED"))
            teamRoot().collection("accessRequests").document(reqUid).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun migrateLegacyUserRecords(): Result<String> {
        return try {
            val uid = requireUserId()
            val email = currentEmailLower()
            val name = currentDisplayName()
            var copied = 0

            val legacyClients = db.collection("users").document(uid).collection("clients").get().await()
            for (doc in legacyClients.documents) {
                val target = teamRoot().collection("clients").document(doc.id)
                if (!target.get().await().exists()) {
                    val data = doc.data?.toMutableMap() ?: continue
                    data["userId"] = uid
                    if (email.isNotBlank() && !data.containsKey("createdByEmail")) data["createdByEmail"] = email
                    if (name.isNotBlank() && !data.containsKey("createdByName")) data["createdByName"] = name
                    data["updatedAt"] = FieldValue.serverTimestamp()
                    data["createdAt"] = data["createdAt"] ?: FieldValue.serverTimestamp()
                    target.set(data).await()
                    copied++
                }
            }

            val legacyProps = db.collection("users").document(uid).collection("proposals").get().await()
            for (doc in legacyProps.documents) {
                val target = teamRoot().collection("proposals").document(doc.id)
                if (!target.get().await().exists()) {
                    val data = doc.data?.toMutableMap() ?: continue
                    data["userId"] = uid
                    if (email.isNotBlank() && !data.containsKey("createdByEmail")) data["createdByEmail"] = email
                    if (name.isNotBlank() && !data.containsKey("createdByName")) data["createdByName"] = name
                    data["updatedAt"] = FieldValue.serverTimestamp()
                    data["createdAt"] = data["createdAt"] ?: FieldValue.serverTimestamp()
                    target.set(data).await()
                    copied++
                }
            }

            val legacyForms = db.collection("users").document(uid).collection("registrationForms").get().await()
            for (doc in legacyForms.documents) {
                val target = teamRoot().collection("registrationForms").document(doc.id)
                if (!target.get().await().exists()) {
                    val data = doc.data?.toMutableMap() ?: continue
                    data["userId"] = uid
                    if (email.isNotBlank() && !data.containsKey("createdByEmail")) data["createdByEmail"] = email
                    if (name.isNotBlank() && !data.containsKey("createdByName")) data["createdByName"] = name
                    data["updatedAt"] = FieldValue.serverTimestamp()
                    data["createdAt"] = data["createdAt"] ?: FieldValue.serverTimestamp()
                    target.set(data).await()
                    copied++
                }
            }

            Result.success(
                if (copied == 0) "Nenhum registro antigo pendente de migração."
                else "$copied registro(s) migrado(s) para o workspace da equipe!"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- CLIENTS CRUD (Shared Team Workspace) ---

    suspend fun saveClient(client: ClientRecord): Result<String> {
        val isNew = client.id.isBlank()
        var path = "teams/$TEAM_ID/clients"
        return try {
            val uid = requireUserId()
            require(client.name.isNotBlank()) { "Informe o nome ou razão social do cliente." }
            val col = teamRoot().collection("clients")
            val docRef = if (isNew) col.document() else col.document(client.id)
            path = docRef.path

            val baseFields = mapOf<String, Any?>(
                "personType" to if (client.personType == "PJ") "PJ" else "PF",
                "name" to client.name.trim().take(160),
                "tradeName" to client.tradeName.trim().take(160).ifEmpty { null },
                "documentNumber" to client.documentNumber.trim().take(32),
                "rgOrStateReg" to client.rgOrStateReg.trim().take(60).ifEmpty { null },
                "email" to client.email.trim().take(160).ifEmpty { null },
                "phone" to client.phone.trim().take(40).ifEmpty { null },
                "street" to client.street.trim().take(200).ifEmpty { null },
                "number" to client.number.trim().take(30).ifEmpty { null },
                "complement" to client.complement.trim().take(100).ifEmpty { null },
                "neighborhood" to client.neighborhood.trim().take(100).ifEmpty { null },
                "city" to client.city.trim().take(100).ifEmpty { null },
                "state" to client.state.trim().take(40).ifEmpty { null },
                "zipCode" to client.zipCode.trim().take(20).ifEmpty { null },
                "notes" to client.notes.trim().take(2000).ifEmpty { null },
                "source" to client.source.takeIf { it in listOf("MANUAL", "OCR", "EXTERNAL_DB") }.orEmpty().ifEmpty { "MANUAL" },
                "externalId" to client.externalId.trim().take(128).ifEmpty { null },
                "syncStatus" to client.syncStatus.takeIf { it in listOf("LOCAL", "SYNCED", "ERROR") }.orEmpty().ifEmpty { "LOCAL" },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (isNew) {
                val payload = baseFields + mapOf(
                    "userId" to uid,
                    "createdByEmail" to currentEmailLower().take(160),
                    "createdByName" to currentDisplayName().take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClient(clientId: String): Result<Unit> {
        var path = "teams/$TEAM_ID/clients/$clientId"
        return try {
            requireUserId()
            require(clientId.isNotBlank())
            val docRef = teamRoot().collection("clients").document(clientId)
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

    // --- PROPOSALS CRUD (REJ Imóveis Template — Shared Team Workspace) ---

    suspend fun saveProposal(proposal: CommercialProposal): Result<String> {
        val isNew = proposal.id.isBlank()
        var path = "teams/$TEAM_ID/proposals"
        return try {
            val uid = requireUserId()
            val effectiveClientName = proposal.proponent1.fullName.ifBlank { proposal.clientName }
            require(effectiveClientName.isNotBlank()) { "Informe o nome do Proponente 01 / Cliente." }
            val effectiveTitle = proposal.title.ifBlank {
                listOfNotNull(
                    proposal.enterprise.takeIf { it.isNotBlank() },
                    proposal.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" }
                ).joinToString(" — ").ifBlank { "Proposta $effectiveClientName" }
            }
            val effectiveDoc = proposal.proponent1.cpf.ifBlank { proposal.clientDocument }

            val col = teamRoot().collection("proposals")
            val docRef = if (isNew) col.document() else col.document(proposal.id)
            path = docRef.path

            val sanitizedItems = proposal.items
                .filter { it.description.isNotBlank() || it.unitPrice > 0.0 }
                .take(30)
                .map { item ->
                    mapOf(
                        "description" to item.description.trim().take(200),
                        "quantity" to item.quantity.coerceAtLeast(0.0),
                        "unitPrice" to item.unitPrice.coerceAtLeast(0.0),
                        "dueDate" to item.dueDate.trim().take(40)
                    )
                }
            val subtotal = sanitizedItems.sumOf {
                ((it["quantity"] as Number).toDouble()) * ((it["unitPrice"] as Number).toDouble())
            }
            val discount = proposal.discount.coerceIn(0.0, subtotal)
            val total = (subtotal - discount).coerceAtLeast(0.0)

            val baseFields = mapOf<String, Any?>(
                "proposalNumber" to proposal.proposalNumber.trim().take(40).ifEmpty { "PROP-${System.currentTimeMillis() % 100000}" },
                "proposalDate" to proposal.proposalDate.trim().take(30).ifEmpty { null },
                "clientId" to proposal.clientId.trim().take(128).ifEmpty { null },
                "clientName" to effectiveClientName.trim().take(160),
                "clientDocument" to effectiveDoc.trim().take(32).ifEmpty { null },
                "title" to effectiveTitle.trim().take(200),
                "description" to proposal.description.trim().take(2000).ifEmpty { null },
                "enterprise" to proposal.enterprise.trim().take(160).ifEmpty { null },
                "unit" to proposal.unit.trim().take(60).ifEmpty { null },
                "towerBlock" to proposal.towerBlock.trim().take(60).ifEmpty { null },
                "broker1" to proposal.broker1.trim().take(120).ifEmpty { null },
                "manager1" to proposal.manager1.trim().take(120).ifEmpty { null },
                "broker2" to proposal.broker2.trim().take(120).ifEmpty { null },
                "teamDirector" to proposal.teamDirector.trim().take(120).ifEmpty { null },
                "proponent1" to proposal.proponent1.toMap(),
                "proponent2" to if (proposal.proponent2.hasAnyData()) proposal.proponent2.toMap() else null,
                "signatureProponent1Base64" to proposal.signatureProponent1Base64.take(MAX_SIGNATURE_LEN),
                "signatureProponent2Base64" to proposal.signatureProponent2Base64.take(MAX_SIGNATURE_LEN),
                "signatureBrokerBase64" to proposal.signatureBrokerBase64.take(MAX_SIGNATURE_LEN),
                "items" to sanitizedItems,
                "subtotal" to subtotal,
                "discount" to discount,
                "totalValue" to total,
                "paymentTerms" to proposal.paymentTerms.trim().take(200).ifEmpty { null },
                "validityDays" to proposal.validityDays.coerceIn(1L, 365L),
                "status" to proposal.status.takeIf { it in listOf("RASCUNHO", "ENVIADA", "APROVADA", "RECUSADA") }.orEmpty().ifEmpty { "RASCUNHO" },
                "notes" to proposal.notes.trim().take(2000).ifEmpty { null },
                "externalId" to proposal.externalId.trim().take(128).ifEmpty { null },
                "syncStatus" to proposal.syncStatus.takeIf { it in listOf("LOCAL", "SYNCED", "ERROR") }.orEmpty().ifEmpty { "LOCAL" },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (isNew) {
                val payload = baseFields + mapOf(
                    "userId" to uid,
                    "createdByEmail" to currentEmailLower().take(160),
                    "createdByName" to currentDisplayName().take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProposal(proposalId: String): Result<Unit> {
        var path = "teams/$TEAM_ID/proposals/$proposalId"
        return try {
            requireUserId()
            require(proposalId.isNotBlank())
            val docRef = teamRoot().collection("proposals").document(proposalId)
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

    // --- REGISTRATION FORMS (Plano&Plano Ficha Cadastral — Shared Team Workspace) ---

    suspend fun saveForm(form: RegistrationForm): Result<String> {
        val isNew = form.id.isBlank()
        var path = "teams/$TEAM_ID/registrationForms"
        return try {
            val uid = requireUserId()
            val effectiveName = form.buyer1.fullName.ifBlank { form.fullNameOrCompany }
            require(effectiveName.isNotBlank()) { "Informe o nome completo do 1º comprador na ficha." }

            val col = teamRoot().collection("registrationForms")
            val docRef = if (isNew) col.document() else col.document(form.id)
            path = docRef.path

            val effectiveCpf = form.buyer1.cpf.ifBlank { form.cpfOrCnpj }
            val effectiveRg = form.buyer1.rg.ifBlank { form.rgOrIe }
            val effectiveEmail = form.buyer1.email.ifBlank { form.email }
            val effectivePhone = form.buyer1.mobilePhone.ifBlank { form.phone }
            val effectiveAddr = form.buyer1.fullAddressLine().ifBlank { form.fullAddress }
            val effectiveCity = form.buyer1.cityStateLine().ifBlank { form.cityState }
            val effectiveZip = form.buyer1.zipCode.ifBlank { form.zipCode }
            val effectiveIncome = form.buyer1.formalGrossIncome
                .ifBlank { form.buyer1.informalGrossIncome }
                .ifBlank { form.monthlyIncomeOrRevenue }
            val effectiveBank = form.buyer1.checkingAccounts.firstOrNull()?.bank.orEmpty().ifBlank { form.bankName }

            val baseFields = mapOf<String, Any?>(
                "personType" to if (form.personType == "PJ") "PJ" else "PF",
                "clientId" to form.clientId.trim().take(128).ifEmpty { null },
                "fullNameOrCompany" to effectiveName.trim().take(160),
                "cpfOrCnpj" to effectiveCpf.trim().take(32),
                "rgOrIe" to effectiveRg.trim().take(60).ifEmpty { null },
                "birthOrFoundingDate" to form.buyer1.birthDate.ifBlank { form.birthOrFoundingDate }.trim().take(30).ifEmpty { null },
                "nationalityOrSegment" to form.buyer1.nationality.ifBlank { form.nationalityOrSegment }.trim().take(100).ifEmpty { null },
                "maritalStatusOrTaxRegime" to form.buyer1.maritalStatus.ifBlank { form.maritalStatusOrTaxRegime }.trim().take(80).ifEmpty { null },
                "professionOrLegalNature" to form.buyer1.profession.ifBlank { form.professionOrLegalNature }.trim().take(120).ifEmpty { null },
                "email" to effectiveEmail.trim().take(160).ifEmpty { null },
                "phone" to effectivePhone.trim().take(40).ifEmpty { null },
                "secondaryPhone" to form.buyer1.homePhone.ifBlank { form.secondaryPhone }.trim().take(40).ifEmpty { null },
                "fullAddress" to effectiveAddr.trim().take(300).ifEmpty { null },
                "zipCode" to effectiveZip.trim().take(20).ifEmpty { null },
                "cityState" to effectiveCity.trim().take(120).ifEmpty { null },
                "monthlyIncomeOrRevenue" to effectiveIncome.trim().take(60).ifEmpty { null },
                "creditLimitRequested" to form.creditLimitRequested.trim().take(60).ifEmpty { null },
                "bankName" to effectiveBank.trim().take(100).ifEmpty { null },
                "bankAgency" to form.bankAgency.trim().take(30).ifEmpty { null },
                "bankAccount" to form.bankAccount.trim().take(40).ifEmpty { null },
                "pixKey" to form.pixKey.trim().take(120).ifEmpty { null },
                "commercialRef1" to form.buyer1.ref1Name.ifBlank { form.commercialRef1 }.trim().take(200).ifEmpty { null },
                "commercialRef2" to form.buyer1.ref2Name.ifBlank { form.commercialRef2 }.trim().take(200).ifEmpty { null },
                "observations" to form.observations.trim().take(2000).ifEmpty { null },
                "howFoundEnterprise" to form.howFoundEnterprise.trim().take(200).ifEmpty { null },
                "purchaseGoal" to form.purchaseGoal.trim().take(40).ifEmpty { null },
                "purchaseGoalOther" to form.purchaseGoalOther.trim().take(100).ifEmpty { null },
                "attachedDocs" to form.attachedDocs.take(16),
                "enterprise" to form.enterprise.trim().take(160).ifEmpty { null },
                "tower" to form.tower.trim().take(60).ifEmpty { null },
                "unit" to form.unit.trim().take(60).ifEmpty { null },
                "salesCompany" to form.salesCompany.trim().take(140).ifEmpty { null },
                "brokerName" to form.brokerName.trim().take(120).ifEmpty { null },
                "brokerPhone" to form.brokerPhone.trim().take(40).ifEmpty { null },
                "managerName" to form.managerName.trim().take(120).ifEmpty { null },
                "managerPhone" to form.managerPhone.trim().take(40).ifEmpty { null },
                "buyer1" to form.buyer1.toMap(),
                "buyer2" to if (form.buyer2.hasAnyData()) form.buyer2.toMap() else null,
                "attorney" to if (form.attorney.hasAnyData()) form.attorney.toMap() else null,
                "creditAnalysis" to if (form.creditAnalysis.hasAnyData()) form.creditAnalysis.toMap() else null,
                "signatureDateText" to form.signatureDateText.trim().take(80).ifEmpty { null },
                "signatureBuyer1Base64" to form.signatureBuyer1Base64.take(MAX_SIGNATURE_LEN),
                "signatureBuyer2Base64" to form.signatureBuyer2Base64.take(MAX_SIGNATURE_LEN),
                "status" to form.status.takeIf { it in listOf("PENDENTE", "EM_ANALISE", "APROVADA", "AJUSTES") }.orEmpty().ifEmpty { "PENDENTE" },
                "externalId" to form.externalId.trim().take(128).ifEmpty { null },
                "syncStatus" to form.syncStatus.takeIf { it in listOf("LOCAL", "SYNCED", "ERROR") }.orEmpty().ifEmpty { "LOCAL" },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (isNew) {
                val payload = baseFields + mapOf(
                    "userId" to uid,
                    "createdByEmail" to currentEmailLower().take(160),
                    "createdByName" to currentDisplayName().take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteForm(formId: String): Result<Unit> {
        var path = "teams/$TEAM_ID/registrationForms/$formId"
        return try {
            requireUserId()
            require(formId.isNotBlank())
            val docRef = teamRoot().collection("registrationForms").document(formId)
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

    // --- AUTOMATED SUBMISSIONS (Dossiês enviados ao WebApp) ---

    suspend fun createSubmissionPackage(
        title: String,
        clientName: String,
        clientDocument: String,
        enterprise: String,
        unit: String,
        totalValue: Double,
        proposalId: String,
        proposalNumber: String,
        formId: String,
        hasProposal: Boolean,
        hasForm: Boolean,
        attachmentCount: Int,
        brokerName: String,
        notes: String,
        chunks: List<PreparedAttachmentChunk>,
        onProgress: (String) -> Unit = {}
    ): Result<String> {
        var path = "teams/$TEAM_ID/submissions"
        return try {
            val uid = requireUserId()
            val safeClient = clientName.trim().take(160).ifBlank { "Cliente sem nome" }
            val safeTitle = title.trim().take(200).ifBlank { "Dossiê — $safeClient" }
            val subRef = teamRoot().collection("submissions").document()
            path = subRef.path

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "status" to "ENVIADO",
                "title" to safeTitle,
                "clientName" to safeClient,
                "clientDocument" to clientDocument.trim().take(32).ifEmpty { null },
                "enterprise" to enterprise.trim().take(160).ifEmpty { null },
                "unit" to unit.trim().take(60).ifEmpty { null },
                "totalValue" to totalValue.coerceIn(0.0, 1_000_000_000.0),
                "proposalId" to proposalId.trim().take(128).ifEmpty { null },
                "proposalNumber" to proposalNumber.trim().take(40).ifEmpty { null },
                "formId" to formId.trim().take(128).ifEmpty { null },
                "hasProposal" to hasProposal,
                "hasForm" to hasForm,
                "attachmentCount" to attachmentCount.coerceIn(0, 30),
                "brokerName" to brokerName.trim().take(120).ifEmpty { null },
                "createdByEmail" to currentEmailLower().take(160),
                "createdByName" to currentDisplayName().take(120),
                "notes" to notes.trim().take(2000).ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "sentAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            onProgress("Criando envio no WebApp...")
            subRef.set(payload).await()

            val attCol = subRef.collection("attachments")
            val uploadedRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            try {
                chunks.forEachIndexed { idx, chunk ->
                    onProgress("Enviando arquivo ${idx + 1} de ${chunks.size}: ${chunk.fileName}...")
                    val attDoc = attCol.document()
                    val attPayload = mapOf<String, Any>(
                        "userId" to uid,
                        "submissionId" to subRef.id,
                        "fileName" to chunk.fileName.take(160),
                        "mimeType" to chunk.mimeType,
                        "category" to chunk.category,
                        "originalSizeBytes" to chunk.originalSizeBytes,
                        "chunkIndex" to chunk.chunkIndex,
                        "chunkCount" to chunk.chunkCount,
                        "dataBase64" to chunk.dataBase64,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    attDoc.set(attPayload).await()
                    uploadedRefs += attDoc
                }
            } catch (uploadError: Exception) {
                uploadedRefs.forEach { ref -> runCatching { ref.delete().await() } }
                runCatching { subRef.delete().await() }
                throw uploadError
            }

            if (proposalId.isNotBlank()) {
                runCatching {
                    teamRoot().collection("proposals").document(proposalId).update(
                        mapOf(
                            "status" to "ENVIADA",
                            "syncStatus" to "SYNCED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            if (formId.isNotBlank()) {
                runCatching {
                    teamRoot().collection("registrationForms").document(formId).update(
                        mapOf(
                            "status" to "EM_ANALISE",
                            "syncStatus" to "SYNCED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            Result.success(subRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubmissionStatus(submissionId: String, status: String): Result<Unit> {
        val path = "teams/$TEAM_ID/submissions/$submissionId"
        return try {
            requireUserId()
            require(submissionId.isNotBlank())
            require(status in listOf("ENVIADO", "EM_ANALISE", "APROVADO", "AJUSTES"))
            teamRoot().collection("submissions").document(submissionId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubmission(submissionId: String): Result<Unit> {
        val path = "teams/$TEAM_ID/submissions/$submissionId"
        return try {
            requireUserId()
            require(submissionId.isNotBlank())
            val subRef = teamRoot().collection("submissions").document(submissionId)
            val attSnap = subRef.collection("attachments").get().await()
            for (doc in attSnap.documents) {
                doc.reference.delete().await()
            }
            subRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- OCR HISTORY (Per-user private) ---

    suspend fun saveOcrHistory(record: OcrScanRecord): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/ocrHistory"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("ocrHistory").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "documentType" to record.documentType.trim().take(60).ifEmpty { "OUTRO" },
                "extractedName" to record.extractedName.trim().take(160).ifEmpty { null },
                "extractedDocument" to record.extractedDocument.trim().take(40).ifEmpty { null },
                "rawText" to record.rawText.take(8000),
                "confidenceNote" to record.confidenceNote.trim().take(200).ifEmpty { null },
                "appliedTo" to record.appliedTo.trim().take(40).ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markOcrApplied(ocrId: String, appliedTo: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/ocrHistory/$ocrId"
        return try {
            val uid = requireUserId()
            if (ocrId.isBlank()) return Result.success(Unit)
            val docRef = db.collection("users").document(uid).collection("ocrHistory").document(ocrId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "appliedTo" to appliedTo.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOcrHistory(ocrId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/ocrHistory/$ocrId"
        return try {
            val uid = requireUserId()
            require(ocrId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("ocrHistory").document(ocrId)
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

    // --- EXTERNAL INTEGRATIONS CONFIG (Per-user private) ---

    suspend fun saveIntegration(config: ExternalDbConfig): Result<String> {
        val isNew = config.id.isBlank()
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/integrations"
        return try {
            val uid = requireUserId()
            require(config.name.isNotBlank()) { "Informe um nome para a integração." }
            require(config.baseUrl.isNotBlank()) { "Informe a URL base do banco externo." }
            val col = db.collection("users").document(uid).collection("integrations")
            val docRef = if (isNew) col.document() else col.document(config.id)
            path = docRef.path

            val baseFields = mapOf<String, Any?>(
                "name" to config.name.trim().take(100),
                "providerType" to config.providerType.takeIf { it in listOf("REST_API", "SUPABASE", "FIREBASE_REST", "WEBHOOK") }.orEmpty().ifEmpty { "REST_API" },
                "baseUrl" to config.baseUrl.trim().take(300),
                "authHeaderName" to config.authHeaderName.trim().take(80).ifEmpty { "Authorization" },
                "clientsEndpoint" to config.clientsEndpoint.trim().take(120).ifEmpty { "/clients" },
                "proposalsEndpoint" to config.proposalsEndpoint.trim().take(120).ifEmpty { "/proposals" },
                "formsEndpoint" to config.formsEndpoint.trim().take(120).ifEmpty { "/registration_forms" },
                "autoSyncEnabled" to config.autoSyncEnabled,
                "lastSyncStatus" to config.lastSyncStatus.trim().take(200).ifEmpty { null },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            if (isNew) {
                val payload = baseFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateIntegrationSyncStatus(integrationId: String, status: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/integrations/$integrationId"
        return try {
            val uid = requireUserId()
            if (integrationId.isBlank()) return Result.success(Unit)
            val docRef = db.collection("users").document(uid).collection("integrations").document(integrationId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "lastSyncAt" to FieldValue.serverTimestamp(),
                    "lastSyncStatus" to status.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteIntegration(integrationId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/integrations/$integrationId"
        return try {
            val uid = requireUserId()
            require(integrationId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("integrations").document(integrationId)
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
