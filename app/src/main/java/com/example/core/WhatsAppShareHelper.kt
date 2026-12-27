package com.example.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.example.data.model.CommercialProposal
import com.example.data.model.RegistrationForm

object WhatsAppShareHelper {

    fun buildProposalSummary(proposal: CommercialProposal): String = buildString {
        appendLine("*PROPOSTA COMERCIAL — R&J IMÓVEIS*")
        appendLine("Nº: ${proposal.proposalNumber} • Data: ${proposal.proposalDate}")
        if (proposal.enterprise.isNotBlank()) {
            appendLine("*Imóvel:* ${proposal.enterprise}")
            val unitInfo = listOfNotNull(
                proposal.towerBlock.takeIf { it.isNotBlank() },
                proposal.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" }
            ).joinToString(" • ")
            if (unitInfo.isNotBlank()) appendLine(unitInfo)
        }
        val p1 = proposal.proponent1.fullName.ifBlank { proposal.clientName }
        if (p1.isNotBlank()) appendLine("*Titular 01:* $p1")
        if (proposal.proponent2.fullName.isNotBlank()) appendLine("*Titular 02:* ${proposal.proponent2.fullName}")
        if (proposal.items.isNotEmpty()) {
            appendLine()
            appendLine("*Fluxo de Pagamento:*")
            proposal.items.forEach { item ->
                val qty = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else item.quantity.toString()
                val due = if (item.dueDate.isNotBlank()) " (venc. ${item.dueDate})" else ""
                appendLine("• ${qty}x ${item.description}: ${formatCurrencyBrl(item.lineTotal())}$due")
            }
        }
        appendLine()
        if (proposal.discount > 0.0) appendLine("Desconto: -${formatCurrencyBrl(proposal.discount)}")
        appendLine("*VALOR TOTAL: ${formatCurrencyBrl(proposal.totalValue)}*")
        if (proposal.broker1.isNotBlank()) appendLine("Corretor(a): ${proposal.broker1}")
    }.trim()

    fun buildFormSummary(form: RegistrationForm): String = buildString {
        val ca = form.creditAnalysis
        appendLine("*FICHA CADASTRAL — R&J IMÓVEIS*")
        appendLine("Financiamento Imobiliário")
        val property = listOfNotNull(
            ca.propertyAddress.ifBlank { form.enterprise }.takeIf { it.isNotBlank() },
            ca.propertyComplement.ifBlank { form.unit.takeIf { it.isNotBlank() }?.let { "Unid. $it" }.orEmpty() }.takeIf { it.isNotBlank() }
        ).joinToString(" • ")
        if (property.isNotBlank()) appendLine("*Imóvel:* $property")
        appendLine("*1º Proponente:* ${form.buyer1.fullName.ifBlank { form.fullNameOrCompany }}")
        val cpf = form.buyer1.cpf.ifBlank { form.cpfOrCnpj }
        if (cpf.isNotBlank()) appendLine("CPF: $cpf")
        if (form.buyer2.fullName.isNotBlank()) {
            val rel = ca.secondProponentRelation.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            appendLine("*2º Proponente$rel:* ${form.buyer2.fullName}")
        }
        if (ca.saleValue.isNotBlank()) appendLine("*Valor de venda:* R$ ${ca.saleValue}")
        if (ca.downPayment.isNotBlank()) appendLine("Entrada (rec. próprios): R$ ${ca.downPayment}")
        if (ca.willUseFgts.equals("Sim", ignoreCase = true) && ca.fgtsAmount.isNotBlank()) {
            appendLine("FGTS: R$ ${ca.fgtsAmount}")
        }
        if (ca.financingAmount.isNotBlank()) appendLine("Financiamento: R$ ${ca.financingAmount}")
        if (ca.termYears.isNotBlank() || ca.amortizationSystem.isNotBlank()) {
            val meta = listOfNotNull(
                ca.termYears.takeIf { it.isNotBlank() }?.let { "Prazo: $it anos" },
                ca.amortizationSystem.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            appendLine(meta)
        }
        appendLine("Status: ${form.status}")
        if (form.brokerName.isNotBlank()) appendLine("Corretor(a): ${form.brokerName} ${form.brokerPhone}".trim())
    }.trim()

    fun sharePdfToWhatsApp(
        context: Context,
        pdfIntent: Intent,
        summaryText: String,
        chooserTitle: String
    ) {
        val streamUri: Uri? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            pdfIntent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            pdfIntent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        val whatsappPkg = findInstalledWhatsApp(context)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            if (streamUri != null) putExtra(Intent.EXTRA_STREAM, streamUri)
            putExtra(Intent.EXTRA_TEXT, summaryText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (whatsappPkg != null) setPackage(whatsappPkg)
        }
        try {
            if (whatsappPkg != null) {
                context.startActivity(sendIntent)
            } else {
                context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
            }
        } catch (_: Exception) {
            val fallback = Intent(sendIntent).apply { `package` = null }
            context.startActivity(Intent.createChooser(fallback, chooserTitle))
        }
    }

    private fun findInstalledWhatsApp(context: Context): String? {
        val pm = context.packageManager
        return listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }
}
