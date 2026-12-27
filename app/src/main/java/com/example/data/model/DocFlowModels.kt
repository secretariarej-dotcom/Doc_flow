package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ClientRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val personType: String = "PF",
    val name: String = "",
    val tradeName: String = "",
    val documentNumber: String = "",
    val rgOrStateReg: String = "",
    val email: String = "",
    val phone: String = "",
    val street: String = "",
    val number: String = "",
    val complement: String = "",
    val neighborhood: String = "",
    val city: String = "",
    val state: String = "",
    val zipCode: String = "",
    val notes: String = "",
    val source: String = "MANUAL",
    val externalId: String = "",
    val syncStatus: String = "LOCAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun fullAddressLine(): String {
        val main = listOfNotNull(
            street.takeIf { it.isNotBlank() },
            number.takeIf { it.isNotBlank() }?.let { "nº $it" }
        ).joinToString(", ")
        val tail = listOfNotNull(
            neighborhood.takeIf { it.isNotBlank() },
            listOfNotNull(city.takeIf { it.isNotBlank() }, state.takeIf { it.isNotBlank() })
                .joinToString("/")
                .takeIf { it.isNotBlank() }
        ).joinToString(" • ")
        return listOf(main, tail).filter { it.isNotBlank() }.joinToString(" — ")
    }
}

@Keep
@IgnoreExtraProperties
data class ProposalItem(
    val description: String = "",
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0,
    val dueDate: String = ""
) {
    fun lineTotal(): Double = quantity * unitPrice
}

@Keep
@IgnoreExtraProperties
data class ProponentData(
    val fullName: String = "",
    val cpf: String = "",
    val rgIssuer: String = "",
    val phone: String = "",
    val email: String = "",
    val birthDate: String = "",
    val maritalStatus: String = "",
    val profession: String = "",
    val address: String = "",
    val numberComplement: String = "",
    val neighborhood: String = "",
    val cityState: String = "",
    val zipCode: String = ""
) {
    fun hasAnyData(): Boolean = listOf(
        fullName, cpf, rgIssuer, phone, email, birthDate, maritalStatus,
        profession, address, numberComplement, neighborhood, cityState, zipCode
    ).any { it.isNotBlank() }

    fun toMap(): Map<String, Any> = mapOf(
        "fullName" to fullName.trim().take(160),
        "cpf" to cpf.trim().take(32),
        "rgIssuer" to rgIssuer.trim().take(60),
        "phone" to phone.trim().take(40),
        "email" to email.trim().take(160),
        "birthDate" to birthDate.trim().take(30),
        "maritalStatus" to maritalStatus.trim().take(60),
        "profession" to profession.trim().take(100),
        "address" to address.trim().take(200),
        "numberComplement" to numberComplement.trim().take(80),
        "neighborhood" to neighborhood.trim().take(100),
        "cityState" to cityState.trim().take(100),
        "zipCode" to zipCode.trim().take(20)
    )
}

@Keep
@IgnoreExtraProperties
data class CommercialProposal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val proposalNumber: String = "",
    val proposalDate: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientDocument: String = "",
    val title: String = "",
    val description: String = "",
    // Seção 01 — Dados do Imóvel e Vendas (REJ Imóveis)
    val enterprise: String = "",
    val unit: String = "",
    val towerBlock: String = "",
    val broker1: String = "",
    val manager1: String = "",
    val broker2: String = "",
    val teamDirector: String = "",
    // Seção 02 — Dados dos Proponentes
    val proponent1: ProponentData = ProponentData(),
    val proponent2: ProponentData = ProponentData(),
    // Seção 03 — Fluxo de Pagamento Detalhado
    val items: List<ProposalItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val totalValue: Double = 0.0,
    val paymentTerms: String = "",
    val validityDays: Long = 15L,
    val status: String = "RASCUNHO",
    // Seção 04 — Observações e Condições Especiais
    val notes: String = "",
    val externalId: String = "",
    val syncStatus: String = "LOCAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialCommitment(
    val type: String = "", // Empréstimo, Financiamento, Crediário, Consórcio
    val installment: String = "",
    val remainingInstallments: String = "",
    val creditor: String = "",
    val value: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "type" to type.trim().take(40),
        "installment" to installment.trim().take(30),
        "remainingInstallments" to remainingInstallments.trim().take(20),
        "creditor" to creditor.trim().take(100),
        "value" to value.trim().take(30)
    )
}

@Keep
@IgnoreExtraProperties
data class AssetItem(
    val marketValue: String = "",
    val assetType: String = "", // Apartamento/Casa/Terreno or Automóvel/Caminhão/Motocicleta
    val city: String = "",
    val status: String = "Quitado", // Quitado / Financiado
    val installmentValue: String = "",
    val remainingTerm: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "marketValue" to marketValue.trim().take(40),
        "assetType" to assetType.trim().take(40),
        "city" to city.trim().take(80),
        "status" to status.trim().take(30),
        "installmentValue" to installmentValue.trim().take(30),
        "remainingTerm" to remainingTerm.trim().take(30)
    )
}

@Keep
@IgnoreExtraProperties
data class BankAccountItem(
    val bank: String = "",
    val accountType: String = "Comum", // Comum / Especial
    val limitValue: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "bank" to bank.trim().take(80),
        "accountType" to accountType.trim().take(30),
        "limitValue" to limitValue.trim().take(30)
    )
}

@Keep
@IgnoreExtraProperties
data class InvestmentItem(
    val bank: String = "",
    val investmentType: String = "Poupança", // Poupança / Fundos / Previdência Privada
    val value: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "bank" to bank.trim().take(80),
        "investmentType" to investmentType.trim().take(40),
        "value" to value.trim().take(30)
    )
}

@Keep
@IgnoreExtraProperties
data class CreditCardItem(
    val bank: String = "",
    val brand: String = "",
    val limitValue: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "bank" to bank.trim().take(80),
        "brand" to brand.trim().take(40),
        "limitValue" to limitValue.trim().take(30)
    )
}

@Keep
@IgnoreExtraProperties
data class BuyerProfile(
    // Dados pessoais
    val fullName: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val nationality: String = "Brasileira",
    val birthplace: String = "",
    val education: String = "",
    val birthDate: String = "",
    val gender: String = "", // Masculino / Feminino
    val dependents: String = "0",
    val profession: String = "",
    val maritalStatus: String = "",
    // Documentação
    val cpf: String = "",
    val rg: String = "",
    val rgIssuer: String = "",
    val rgIssueDate: String = "",
    val notaryOffice: String = "",
    // Dados residenciais
    val address: String = "",
    val number: String = "",
    val complement: String = "",
    val neighborhood: String = "",
    val city: String = "",
    val state: String = "",
    val zipCode: String = "",
    val residingSince: String = "",
    val residenceType: String = "", // Alugada / Própria Quitada / Própria Financiada / Mora Com Parentes
    val homePhone: String = "",
    val mobilePhone: String = "",
    val email: String = "",
    // Dados profissionais - Renda formal
    val companyName: String = "",
    val companyCnpj: String = "",
    val admissionDate: String = "",
    val jobTitle: String = "",
    val workPhone: String = "",
    val workAddress: String = "",
    val workNumber: String = "",
    val workComplement: String = "",
    val workNeighborhood: String = "",
    val workCity: String = "",
    val workState: String = "",
    val formalGrossIncome: String = "",
    val formalProofDoc: String = "Holerite",
    // Dados profissionais - Renda informal
    val informalActivityName: String = "",
    val informalLocation: String = "",
    val informalStartDate: String = "",
    val informalGrossIncome: String = "",
    val informalProofDocs: List<String> = emptyList(),
    // Empréstimos e financiamentos
    val hasCommitments: Boolean = false,
    val commitments: List<FinancialCommitment> = emptyList(),
    // Patrimônio
    val hasRealEstate: Boolean = false,
    val realEstates: List<AssetItem> = emptyList(),
    val hasVehicle: Boolean = false,
    val vehicles: List<AssetItem> = emptyList(),
    // Financeiro
    val hasCheckingAccount: Boolean = false,
    val checkingAccounts: List<BankAccountItem> = emptyList(),
    val hasInvestments: Boolean = false,
    val investments: List<InvestmentItem> = emptyList(),
    val hasCreditCard: Boolean = false,
    val creditCards: List<CreditCardItem> = emptyList(),
    // Financiamento / FGTS
    val fgtsValue: String = "",
    val fgtsThreeYears: String = "", // Sim / Não
    val preferredTerm: String = "", // 240 meses / 300 meses / 360 meses / 420 meses / Outro
    val preferredTermOther: String = "",
    // Referências
    val referenceType: String = "Comerciais", // Comerciais / Pessoais
    val ref1Name: String = "",
    val ref1Phone: String = "",
    val ref2Name: String = "",
    val ref2Phone: String = ""
) {
    fun hasAnyData(): Boolean = fullName.isNotBlank() || cpf.isNotBlank()

    fun fullAddressLine(): String = listOfNotNull(
        address.takeIf { it.isNotBlank() },
        number.takeIf { it.isNotBlank() }?.let { "nº $it" },
        complement.takeIf { it.isNotBlank() },
        neighborhood.takeIf { it.isNotBlank() }
    ).joinToString(", ")

    fun cityStateLine(): String = listOfNotNull(
        city.takeIf { it.isNotBlank() },
        state.takeIf { it.isNotBlank() }
    ).joinToString("/")

    fun toMap(): Map<String, Any> = mapOf(
        "fullName" to fullName.trim().take(160),
        "fatherName" to fatherName.trim().take(140),
        "motherName" to motherName.trim().take(140),
        "nationality" to nationality.trim().take(60),
        "birthplace" to birthplace.trim().take(80),
        "education" to education.trim().take(80),
        "birthDate" to birthDate.trim().take(30),
        "gender" to gender.trim().take(20),
        "dependents" to dependents.trim().take(10),
        "profession" to profession.trim().take(100),
        "maritalStatus" to maritalStatus.trim().take(60),
        "cpf" to cpf.trim().take(32),
        "rg" to rg.trim().take(40),
        "rgIssuer" to rgIssuer.trim().take(40),
        "rgIssueDate" to rgIssueDate.trim().take(30),
        "notaryOffice" to notaryOffice.trim().take(120),
        "address" to address.trim().take(200),
        "number" to number.trim().take(20),
        "complement" to complement.trim().take(80),
        "neighborhood" to neighborhood.trim().take(100),
        "city" to city.trim().take(80),
        "state" to state.trim().take(20),
        "zipCode" to zipCode.trim().take(20),
        "residingSince" to residingSince.trim().take(30),
        "residenceType" to residenceType.trim().take(40),
        "homePhone" to homePhone.trim().take(30),
        "mobilePhone" to mobilePhone.trim().take(30),
        "email" to email.trim().take(160),
        "companyName" to companyName.trim().take(140),
        "companyCnpj" to companyCnpj.trim().take(32),
        "admissionDate" to admissionDate.trim().take(30),
        "jobTitle" to jobTitle.trim().take(80),
        "workPhone" to workPhone.trim().take(30),
        "workAddress" to workAddress.trim().take(200),
        "workNumber" to workNumber.trim().take(20),
        "workComplement" to workComplement.trim().take(80),
        "workNeighborhood" to workNeighborhood.trim().take(80),
        "workCity" to workCity.trim().take(80),
        "workState" to workState.trim().take(20),
        "formalGrossIncome" to formalGrossIncome.trim().take(40),
        "formalProofDoc" to formalProofDoc.trim().take(60),
        "informalActivityName" to informalActivityName.trim().take(120),
        "informalLocation" to informalLocation.trim().take(120),
        "informalStartDate" to informalStartDate.trim().take(30),
        "informalGrossIncome" to informalGrossIncome.trim().take(40),
        "informalProofDocs" to informalProofDocs.take(6),
        "hasCommitments" to hasCommitments,
        "commitments" to commitments.take(3).map { it.toMap() },
        "hasRealEstate" to hasRealEstate,
        "realEstates" to realEstates.take(2).map { it.toMap() },
        "hasVehicle" to hasVehicle,
        "vehicles" to vehicles.take(2).map { it.toMap() },
        "hasCheckingAccount" to hasCheckingAccount,
        "checkingAccounts" to checkingAccounts.take(2).map { it.toMap() },
        "hasInvestments" to hasInvestments,
        "investments" to investments.take(3).map { it.toMap() },
        "hasCreditCard" to hasCreditCard,
        "creditCards" to creditCards.take(3).map { it.toMap() },
        "fgtsValue" to fgtsValue.trim().take(40),
        "fgtsThreeYears" to fgtsThreeYears.trim().take(10),
        "preferredTerm" to preferredTerm.trim().take(30),
        "preferredTermOther" to preferredTermOther.trim().take(40),
        "referenceType" to referenceType.trim().take(30),
        "ref1Name" to ref1Name.trim().take(120),
        "ref1Phone" to ref1Phone.trim().take(30),
        "ref2Name" to ref2Name.trim().take(120),
        "ref2Phone" to ref2Phone.trim().take(30)
    )
}

@Keep
@IgnoreExtraProperties
data class AttorneyData(
    val fullName: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val address: String = "",
    val number: String = "",
    val complement: String = "",
    val city: String = "",
    val state: String = "",
    val nationality: String = "",
    val profession: String = "",
    val birthDate: String = "",
    val gender: String = "",
    val homePhone: String = "",
    val mobilePhone: String = "",
    val workPhone: String = "",
    val email: String = ""
) {
    fun hasAnyData(): Boolean = fullName.isNotBlank() || email.isNotBlank() || mobilePhone.isNotBlank()

    fun toMap(): Map<String, Any> = mapOf(
        "fullName" to fullName.trim().take(160),
        "fatherName" to fatherName.trim().take(140),
        "motherName" to motherName.trim().take(140),
        "address" to address.trim().take(200),
        "number" to number.trim().take(20),
        "complement" to complement.trim().take(80),
        "city" to city.trim().take(80),
        "state" to state.trim().take(20),
        "nationality" to nationality.trim().take(60),
        "profession" to profession.trim().take(100),
        "birthDate" to birthDate.trim().take(30),
        "gender" to gender.trim().take(20),
        "homePhone" to homePhone.trim().take(30),
        "mobilePhone" to mobilePhone.trim().take(30),
        "workPhone" to workPhone.trim().take(30),
        "email" to email.trim().take(160)
    )
}

@Keep
@IgnoreExtraProperties
data class RegistrationForm(
    @DocumentId val id: String = "",
    val userId: String = "",
    val personType: String = "PF",
    val clientId: String = "",
    // Campos resumo (pesquisa, dashboard e compatibilidade externa)
    val fullNameOrCompany: String = "",
    val cpfOrCnpj: String = "",
    val rgOrIe: String = "",
    val birthOrFoundingDate: String = "",
    val nationalityOrSegment: String = "",
    val maritalStatusOrTaxRegime: String = "",
    val professionOrLegalNature: String = "",
    val email: String = "",
    val phone: String = "",
    val secondaryPhone: String = "",
    val fullAddress: String = "",
    val zipCode: String = "",
    val cityState: String = "",
    val monthlyIncomeOrRevenue: String = "",
    val creditLimitRequested: String = "",
    val bankName: String = "",
    val bankAgency: String = "",
    val bankAccount: String = "",
    val pixKey: String = "",
    val commercialRef1: String = "",
    val commercialRef2: String = "",
    val observations: String = "",
    val status: String = "PENDENTE",
    // Cabeçalho Ficha Cadastral Plano&Plano
    val howFoundEnterprise: String = "",
    val purchaseGoal: String = "Moradia", // Investimento / Filhos / Moradia / Outros
    val purchaseGoalOther: String = "",
    val attachedDocs: List<String> = emptyList(),
    val enterprise: String = "",
    val tower: String = "",
    val unit: String = "",
    val salesCompany: String = "",
    val brokerName: String = "",
    val brokerPhone: String = "",
    val managerName: String = "",
    val managerPhone: String = "",
    // Compradores & Procurador
    val buyer1: BuyerProfile = BuyerProfile(),
    val buyer2: BuyerProfile = BuyerProfile(),
    val attorney: AttorneyData = AttorneyData(),
    val signatureDateText: String = "",
    val externalId: String = "",
    val syncStatus: String = "LOCAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OcrScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentType: String = "OUTRO",
    val extractedName: String = "",
    val extractedDocument: String = "",
    val rawText: String = "",
    val confidenceNote: String = "",
    val appliedTo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExternalDbConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Banco Externo",
    val providerType: String = "REST_API",
    val baseUrl: String = "",
    val authHeaderName: String = "Authorization",
    val clientsEndpoint: String = "/clients",
    val proposalsEndpoint: String = "/proposals",
    val formsEndpoint: String = "/registration_forms",
    val autoSyncEnabled: Boolean = false,
    val lastSyncAt: Timestamp? = null,
    val lastSyncStatus: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class OcrExtractionDraft(
    val ocrHistoryId: String = "",
    val documentType: String = "OUTRO",
    val personType: String = "PF",
    val fullName: String = "",
    val tradeName: String = "",
    val documentNumber: String = "",
    val rgOrStateReg: String = "",
    val rgIssuer: String = "",
    val rgIssueDate: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val birthplace: String = "",
    val birthOrFoundingDate: String = "",
    val email: String = "",
    val phone: String = "",
    val street: String = "",
    val number: String = "",
    val complement: String = "",
    val neighborhood: String = "",
    val city: String = "",
    val state: String = "",
    val zipCode: String = "",
    val nationalityOrSegment: String = "",
    val maritalStatusOrTaxRegime: String = "",
    val professionOrLegalNature: String = "",
    val companyName: String = "",
    val companyCnpj: String = "",
    val admissionDate: String = "",
    val jobTitle: String = "",
    val monthlyIncomeOrRevenue: String = "",
    val bankName: String = "",
    val bankAgency: String = "",
    val bankAccount: String = "",
    val rawText: String = "",
    val confidenceNote: String = ""
) {
    fun toClientDraft(): ClientRecord = ClientRecord(
        personType = if (personType == "PJ") "PJ" else "PF",
        name = fullName.trim(),
        tradeName = tradeName.trim(),
        documentNumber = documentNumber.trim(),
        rgOrStateReg = listOfNotNull(
            rgOrStateReg.takeIf { it.isNotBlank() },
            rgIssuer.takeIf { it.isNotBlank() }
        ).joinToString(" "),
        email = email.trim(),
        phone = phone.trim(),
        street = street.trim(),
        number = number.trim(),
        complement = complement.trim(),
        neighborhood = neighborhood.trim(),
        city = city.trim(),
        state = state.trim(),
        zipCode = zipCode.trim(),
        notes = buildString {
            append("Importado via OCR ($documentType)")
            if (confidenceNote.isNotBlank()) append(" — $confidenceNote")
        },
        source = "OCR",
        syncStatus = "LOCAL"
    )

    fun toProponentData(): ProponentData = ProponentData(
        fullName = fullName.trim(),
        cpf = documentNumber.trim(),
        rgIssuer = listOfNotNull(
            rgOrStateReg.takeIf { it.isNotBlank() },
            rgIssuer.takeIf { it.isNotBlank() }
        ).joinToString(" "),
        phone = phone.trim(),
        email = email.trim(),
        birthDate = birthOrFoundingDate.trim(),
        maritalStatus = maritalStatusOrTaxRegime.trim(),
        profession = professionOrLegalNature.trim(),
        address = street.trim(),
        numberComplement = listOfNotNull(
            number.takeIf { it.isNotBlank() },
            complement.takeIf { it.isNotBlank() }
        ).joinToString(" / "),
        neighborhood = neighborhood.trim(),
        cityState = listOfNotNull(
            city.takeIf { it.isNotBlank() },
            state.takeIf { it.isNotBlank() }
        ).joinToString(" / "),
        zipCode = zipCode.trim()
    )

    fun toBuyerProfile(): BuyerProfile = BuyerProfile(
        fullName = fullName.trim(),
        fatherName = fatherName.trim(),
        motherName = motherName.trim(),
        nationality = nationalityOrSegment.trim().ifBlank { "Brasileira" },
        birthplace = birthplace.trim(),
        birthDate = birthOrFoundingDate.trim(),
        profession = professionOrLegalNature.trim(),
        maritalStatus = maritalStatusOrTaxRegime.trim(),
        cpf = documentNumber.trim(),
        rg = rgOrStateReg.trim(),
        rgIssuer = rgIssuer.trim(),
        rgIssueDate = rgIssueDate.trim(),
        address = street.trim(),
        number = number.trim(),
        complement = complement.trim(),
        neighborhood = neighborhood.trim(),
        city = city.trim(),
        state = state.trim().uppercase(),
        zipCode = zipCode.trim(),
        mobilePhone = phone.trim(),
        email = email.trim(),
        companyName = companyName.trim(),
        companyCnpj = companyCnpj.trim(),
        admissionDate = admissionDate.trim(),
        jobTitle = jobTitle.trim(),
        formalGrossIncome = monthlyIncomeOrRevenue.trim()
    )

    fun toFormDraft(): RegistrationForm {
        val buyer = toBuyerProfile()
        return RegistrationForm(
            personType = if (personType == "PJ") "PJ" else "PF",
            fullNameOrCompany = fullName.trim(),
            cpfOrCnpj = documentNumber.trim(),
            rgOrIe = rgOrStateReg.trim(),
            birthOrFoundingDate = birthOrFoundingDate.trim(),
            nationalityOrSegment = nationalityOrSegment.trim(),
            maritalStatusOrTaxRegime = maritalStatusOrTaxRegime.trim(),
            professionOrLegalNature = professionOrLegalNature.trim(),
            email = email.trim(),
            phone = phone.trim(),
            fullAddress = buyer.fullAddressLine(),
            zipCode = zipCode.trim(),
            cityState = buyer.cityStateLine(),
            monthlyIncomeOrRevenue = monthlyIncomeOrRevenue.trim(),
            bankName = bankName.trim(),
            bankAgency = bankAgency.trim(),
            bankAccount = bankAccount.trim(),
            observations = "Pré-preenchido via OCR ($documentType).",
            status = "PENDENTE",
            buyer1 = buyer,
            attachedDocs = autoChecklistFor(documentType),
            syncStatus = "LOCAL"
        )
    }

    fun toProposalDraft(): CommercialProposal {
        val prop = toProponentData()
        return CommercialProposal(
            clientName = fullName.trim(),
            clientDocument = documentNumber.trim(),
            title = if (fullName.isNotBlank()) "Proposta — $fullName" else "Nova Proposta Comercial",
            description = "Criada a partir de leitura OCR ($documentType).",
            proponent1 = prop,
            items = listOf(ProposalItem(description = "Ato / Sinal", quantity = 1.0, unitPrice = 0.0, dueDate = "")),
            paymentTerms = "Conforme fluxo de pagamento",
            validityDays = 15L,
            status = "RASCUNHO",
            syncStatus = "LOCAL"
        )
    }

    private fun autoChecklistFor(type: String): List<String> = when (type.uppercase()) {
        "RG", "CNH" -> listOf("Documentos de Identidade", "CPF")
        "CPF" -> listOf("CPF")
        "COMPROVANTE_ENDERECO" -> listOf("Comprovante de residência")
        else -> emptyList()
    }
}
