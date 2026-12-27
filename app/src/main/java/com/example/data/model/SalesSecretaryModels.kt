package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class CommissionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val proposalId: String = "",
    val proposalNumber: String = "",
    val clientName: String = "",
    val enterprise: String = "",
    val unit: String = "",
    val saleValue: Double = 0.0,
    val commissionPercent: Double = 5.0,
    val commissionValue: Double = 0.0,
    val brokerName: String = "",
    val brokerShare: Double = 0.0,
    val managerName: String = "",
    val managerShare: Double = 0.0,
    val agencyShare: Double = 0.0,
    val expectedPayDate: String = "",
    val status: String = "PENDENTE",
    val notes: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContractRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val proposalId: String = "",
    val proposalNumber: String = "",
    val formId: String = "",
    val contractNumber: String = "",
    val contractType: String = "CCV",
    val clientName: String = "",
    val clientDocument: String = "",
    val enterprise: String = "",
    val unit: String = "",
    val contractValue: Double = 0.0,
    val brokerName: String = "",
    val signedDate: String = "",
    val registryDate: String = "",
    val status: String = "MINUTA",
    val notes: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WeboPayRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val proposalId: String = "",
    val proposalNumber: String = "",
    val contractId: String = "",
    val referenceCode: String = "",
    val chargeType: String = "SINAL",
    val payerName: String = "",
    val payerDocument: String = "",
    val payerEmail: String = "",
    val payerPhone: String = "",
    val amount: Double = 0.0,
    val dueDate: String = "",
    val paidDate: String = "",
    val paymentLink: String = "",
    val status: String = "AGUARDANDO",
    val notes: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SignatureRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentType: String = "CONTRATO",
    val documentId: String = "",
    val documentTitle: String = "",
    val signerName: String = "",
    val signerDocument: String = "",
    val signerEmail: String = "",
    val signerPhone: String = "",
    val channel: String = "WHATSAPP",
    val externalUrl: String = "",
    val signatureBase64: String = "",
    val sentDate: String = "",
    val signedDate: String = "",
    val status: String = "PENDENTE",
    val notes: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object SalesSecretaryEnums {
    val COMMISSION_STATUSES = listOf("PENDENTE", "FATURADA", "PAGA", "CANCELADA")
    val CONTRACT_TYPES = listOf("CCV", "FINANCIAMENTO", "PERMUTA", "DISTRATO", "ADITIVO")
    val CONTRACT_STATUSES = listOf("MINUTA", "EM_CONFERENCIA", "ASSINADO", "REGISTRADO", "CANCELADO")
    val WEBOPAY_CHARGE_TYPES = listOf("SINAL", "COMISSAO", "ATO", "MENSALIDADE", "INTERMEDIARIA", "REPASSE")
    val WEBOPAY_STATUSES = listOf("AGUARDANDO", "LINK_ENVIADO", "PAGO", "VENCIDO", "ESTORNADO")
    val SIGNATURE_DOC_TYPES = listOf("PROPOSTA", "FICHA_CADASTRAL", "CONTRATO", "DISTRATO", "ADITIVO", "OUTRO")
    val SIGNATURE_CHANNELS = listOf("APP_TELA", "WHATSAPP", "EMAIL", "PRESENCIAL", "CLICKSIGN", "DOCUSIGN")
    val SIGNATURE_STATUSES = listOf("PENDENTE", "ENVIADO", "ASSINADO", "RECUSADO")

    fun statusLabel(status: String): String = when (status.uppercase()) {
        "PENDENTE" -> "Pendente"
        "FATURADA" -> "Faturada"
        "PAGA" -> "Paga"
        "CANCELADA" -> "Cancelada"
        "MINUTA" -> "Minuta"
        "EM_CONFERENCIA" -> "Em conferência"
        "ASSINADO" -> "Assinado"
        "REGISTRADO" -> "Registrado"
        "CANCELADO" -> "Cancelado"
        "AGUARDANDO" -> "Aguardando"
        "LINK_ENVIADO" -> "Link enviado"
        "PAGO" -> "Pago"
        "VENCIDO" -> "Vencido"
        "ESTORNADO" -> "Estornado"
        "ENVIADO" -> "Enviado"
        "RECUSADO" -> "Recusado"
        else -> status
    }

    fun contractTypeLabel(type: String): String = when (type.uppercase()) {
        "CCV" -> "CCV"
        "FINANCIAMENTO" -> "Financiamento"
        "PERMUTA" -> "Permuta"
        "DISTRATO" -> "Distrato"
        "ADITIVO" -> "Aditivo"
        else -> type
    }

    fun chargeTypeLabel(type: String): String = when (type.uppercase()) {
        "SINAL" -> "Sinal"
        "COMISSAO" -> "Comissão"
        "ATO" -> "Ato"
        "MENSALIDADE" -> "Mensalidade"
        "INTERMEDIARIA" -> "Intermediária"
        "REPASSE" -> "Repasse"
        else -> type
    }

    fun documentTypeLabel(type: String): String = when (type.uppercase()) {
        "PROPOSTA" -> "Proposta"
        "FICHA_CADASTRAL" -> "Ficha Cadastral"
        "CONTRATO" -> "Contrato"
        "DISTRATO" -> "Distrato"
        "ADITIVO" -> "Aditivo"
        "OUTRO" -> "Outro"
        else -> type
    }

    fun channelLabel(channel: String): String = when (channel.uppercase()) {
        "APP_TELA" -> "No App"
        "WHATSAPP" -> "WhatsApp"
        "EMAIL" -> "E-mail"
        "PRESENCIAL" -> "Presencial"
        "CLICKSIGN" -> "ClickSign"
        "DOCUSIGN" -> "DocuSign"
        else -> channel
    }

    fun todayPtBr(): String = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
}

fun CommercialProposal.toCommissionDraft(defaultPercent: Double = 5.0): CommissionRecord {
    val totalComm = (totalValue * defaultPercent) / 100.0
    val brokerShare = totalComm * 0.50
    val managerShare = totalComm * 0.15
    val agencyShare = (totalComm - brokerShare - managerShare).coerceAtLeast(0.0)
    return CommissionRecord(
        proposalId = id,
        proposalNumber = proposalNumber,
        clientName = clientName.ifBlank { proponent1.fullName },
        enterprise = enterprise,
        unit = unit,
        saleValue = totalValue,
        commissionPercent = defaultPercent,
        commissionValue = totalComm,
        brokerName = broker1,
        brokerShare = brokerShare,
        managerName = manager1,
        managerShare = managerShare,
        agencyShare = agencyShare,
        status = "PENDENTE"
    )
}

fun CommercialProposal.toContractDraft(nextNumber: String): ContractRecord = ContractRecord(
    proposalId = id,
    proposalNumber = proposalNumber,
    contractNumber = nextNumber,
    contractType = "CCV",
    clientName = clientName.ifBlank { proponent1.fullName },
    clientDocument = clientDocument.ifBlank { proponent1.cpf },
    enterprise = enterprise,
    unit = unit,
    contractValue = totalValue,
    brokerName = broker1,
    status = "MINUTA"
)

fun CommercialProposal.toWeboPayDraft(nextRef: String): WeboPayRecord {
    val sinalItem = items.firstOrNull {
        it.description.contains("ato", ignoreCase = true) || it.description.contains("sinal", ignoreCase = true)
    }
    return WeboPayRecord(
        proposalId = id,
        proposalNumber = proposalNumber,
        referenceCode = nextRef,
        chargeType = "SINAL",
        payerName = clientName.ifBlank { proponent1.fullName },
        payerDocument = clientDocument.ifBlank { proponent1.cpf },
        payerEmail = proponent1.email,
        payerPhone = proponent1.phone,
        amount = sinalItem?.lineTotal() ?: totalValue,
        dueDate = sinalItem?.dueDate.orEmpty(),
        status = "AGUARDANDO"
    )
}

fun CommercialProposal.toSignatureRequestDraft(): SignatureRequest = SignatureRequest(
    documentType = "PROPOSTA",
    documentId = id,
    documentTitle = "Proposta $proposalNumber — ${enterprise.ifBlank { title }}".trim(),
    signerName = clientName.ifBlank { proponent1.fullName },
    signerDocument = clientDocument.ifBlank { proponent1.cpf },
    signerEmail = proponent1.email,
    signerPhone = proponent1.phone,
    channel = "WHATSAPP",
    sentDate = SalesSecretaryEnums.todayPtBr(),
    status = "PENDENTE"
)

fun RegistrationForm.toSignatureRequestDraft(): SignatureRequest = SignatureRequest(
    documentType = "FICHA_CADASTRAL",
    documentId = id,
    documentTitle = "Ficha Cadastral — ${fullNameOrCompany.ifBlank { buyer1.fullName }}".trim(),
    signerName = fullNameOrCompany.ifBlank { buyer1.fullName },
    signerDocument = cpfOrCnpj.ifBlank { buyer1.cpf },
    signerEmail = email.ifBlank { buyer1.email },
    signerPhone = phone.ifBlank { buyer1.mobilePhone },
    channel = "WHATSAPP",
    sentDate = SalesSecretaryEnums.todayPtBr(),
    status = "PENDENTE"
)
