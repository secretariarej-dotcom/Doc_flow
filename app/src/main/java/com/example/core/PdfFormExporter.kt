package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.BuyerProfile
import com.example.data.model.CommercialProposal
import com.example.data.model.ProponentData
import com.example.data.model.RegistrationForm
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object PdfFormExporter {

    private const val PAGE_W = 595 // A4 width in pt
    private const val PAGE_H = 842 // A4 height in pt
    private const val MARGIN = 26f

    private val navy = Color.parseColor("#0F2942")
    private val blue = Color.parseColor("#115B97")
    private val slate = Color.parseColor("#475569")
    private val lightBg = Color.parseColor("#F1F5F9")
    private val borderGray = Color.parseColor("#CBD5E1")
    private val darkText = Color.parseColor("#0F172A")

    private fun textPaint(size: Float, color: Int = darkText, bold: Boolean = false) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            else Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun strokePaint(color: Int, width: Float = 0.65f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.color = color
        strokeWidth = width
    }

    private fun Canvas.drawFieldBox(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        label: String,
        value: String,
        highlight: Boolean = false
    ) {
        val rect = RectF(x, y, x + w, y + h)
        if (highlight) drawRoundRect(rect, 3f, 3f, fillPaint(Color.parseColor("#EFF6FF")))
        drawRoundRect(rect, 3f, 3f, strokePaint(if (highlight) blue else borderGray, if (highlight) 1.0f else 0.65f))
        drawText(label.uppercase(), x + 4.5f, y + 7.6f, textPaint(5.1f, if (highlight) blue else slate, bold = true))
        val safeVal = value.trim()
        if (safeVal.isNotEmpty()) {
            val maxChars = (w / 4.0f).toInt().coerceAtLeast(6)
            val clipped = if (safeVal.length > maxChars) safeVal.take(maxChars - 1) + "…" else safeVal
            drawText(clipped, x + 4.5f, y + h - 5f, textPaint(if (highlight) 8.2f else 7.3f, if (highlight) navy else darkText, bold = highlight))
        }
    }

    private fun Canvas.drawInlineCheck(x: Float, y: Float, label: String, checked: Boolean): Float {
        drawRect(x, y - 6.5f, x + 7.5f, y + 1f, strokePaint(slate, 0.7f))
        if (checked) {
            drawText("X", x + 1.5f, y + 0.1f, textPaint(6.4f, blue, bold = true))
        }
        drawText(label, x + 10.5f, y, textPaint(6.3f, darkText, bold = checked))
        return x + 10.5f + textPaint(6.3f, darkText, bold = checked).measureText(label) + 10f
    }

    private fun Canvas.drawCheckGroupBox(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        label: String,
        options: List<String>,
        selected: String,
        twoCols: Boolean = false
    ) {
        drawRoundRect(RectF(x, y, x + w, y + h), 3f, 3f, strokePaint(borderGray, 0.65f))
        drawText(label.uppercase(), x + 4.5f, y + 7.6f, textPaint(5.1f, slate, bold = true))
        if (twoCols) {
            val colW = (w - 8f) / 2f
            options.forEachIndexed { idx, opt ->
                val col = idx % 2
                val row = idx / 2
                val cx = x + 6f + col * colW
                val cy = y + 16f + row * 8.5f
                drawInlineCheck(cx, cy, opt, selected.equals(opt, ignoreCase = true))
            }
        } else {
            var cx = x + 6f
            options.forEach { opt ->
                val checked = selected.equals(opt, ignoreCase = true) ||
                    (opt == "M" && selected.equals("Masculino", true)) ||
                    (opt == "F" && selected.equals("Feminino", true))
                cx = drawInlineCheck(cx, y + h - 5.5f, opt, checked)
            }
        }
    }

    private fun Canvas.drawSectionBar(y: Float, num: String, title: String, trailingChecks: Pair<List<String>, String>? = null): Float {
        val h = 16.5f
        drawRect(MARGIN, y, MARGIN + 21f, y + h, fillPaint(navy))
        drawText(num, MARGIN + 5.5f, y + 11.3f, textPaint(8f, Color.WHITE, bold = true))
        drawRect(MARGIN + 21f, y, PAGE_W - MARGIN, y + h, fillPaint(lightBg))
        drawText(title.uppercase(), MARGIN + 27f, y + 11.3f, textPaint(8f, navy, bold = true))
        if (trailingChecks != null) {
            var cx = MARGIN + 205f
            trailingChecks.first.forEach { opt ->
                cx = drawInlineCheck(cx, y + 11f, opt, trailingChecks.second.equals(opt, ignoreCase = true))
            }
        }
        return y + h + 4f
    }

    private fun Canvas.drawRejHeader(logo: Bitmap?, title: String, pageLabel: String) {
        if (logo != null) {
            val dest = RectF(MARGIN, 18f, MARGIN + 40f, 58f)
            drawBitmap(logo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        } else {
            drawRect(MARGIN, 20f, MARGIN + 40f, 56f, fillPaint(navy))
            drawText("REJ", MARGIN + 8f, 38f, textPaint(10f, Color.WHITE, bold = true))
            drawText("IMÓVEIS", MARGIN + 4f, 49f, textPaint(6f, Color.parseColor("#93C5FD"), bold = true))
        }
        drawLine(MARGIN + 46f, 20f, MARGIN + 46f, 56f, strokePaint(blue, 2.2f))
        drawText(title, MARGIN + 54f, 35f, textPaint(10.2f, blue, bold = true))
        drawText("FORMULÁRIO INTERATIVO • PREENCHIMENTO DIGITAL OU MANUAL", MARGIN + 54f, 47f, textPaint(6.2f, slate))
        drawText(pageLabel, PAGE_W - MARGIN - 58f, 47f, textPaint(6.8f, slate, bold = true))
        drawLine(MARGIN, 62f, PAGE_W - MARGIN, 62f, strokePaint(borderGray, 0.9f))
    }

    // --- 1. PROPOSTA COMERCIAL R&J IMÓVEIS (1 PÁGINA A4) ---

    fun exportProposalPdf(context: Context, proposal: CommercialProposal): Result<Intent> {
        return runCatching {
            val pdf = buildProposalPdf(context, proposal)
            saveAndSharePdf(context, pdf, proposalFileName(proposal), "Proposta Comercial ${proposal.proposalNumber}")
        }
    }

    fun generateProposalPdfBytes(context: Context, proposal: CommercialProposal): Result<Pair<String, ByteArray>> {
        return runCatching {
            val pdf = buildProposalPdf(context, proposal)
            proposalFileName(proposal) to pdfToBytes(pdf)
        }
    }

    private fun proposalFileName(proposal: CommercialProposal): String =
        "proposta_${proposal.proposalNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf"

    private fun buildProposalPdf(context: Context, proposal: CommercialProposal): PdfDocument {
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            val c = page.canvas
            val rejLogo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_rej_imoveis)

            if (rejLogo != null) {
                val dest = RectF(MARGIN, 20f, MARGIN + 42f, 62f)
                c.drawBitmap(rejLogo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            } else {
                c.drawRect(MARGIN, 22f, MARGIN + 42f, 60f, fillPaint(navy))
                c.drawText("REJ", MARGIN + 10f, 41f, textPaint(10.5f, Color.WHITE, bold = true))
            }
            c.drawText("PROPOSTA COMERCIAL — FICHA CADASTRAL E FLUXO DE VENDA", MARGIN + 52f, 38f, textPaint(10.2f, blue, bold = true))
            c.drawText("FORMULÁRIO DIGITAL • ${proposal.proposalNumber} • STATUS: ${proposal.status}", MARGIN + 52f, 51f, textPaint(6.4f, slate))
            c.drawFieldBox(PAGE_W - MARGIN - 100f, 22f, 100f, 36f, "Data da proposta", proposal.proposalDate)
            c.drawLine(MARGIN, 67f, PAGE_W - MARGIN, 67f, strokePaint(borderGray, 1f))

            var y = 76f
            val cw = PAGE_W - MARGIN * 2
            val gap = 4.5f

            y = c.drawSectionBar(y, "01", "Dados do Imóvel e Vendas")
            val empW = cw * 0.56f
            val uniW = cw * 0.21f
            val torreW = cw - empW - uniW - gap * 2
            c.drawFieldBox(MARGIN, y, empW, 27f, "Empreendimento", proposal.enterprise)
            c.drawFieldBox(MARGIN + empW + gap, y, uniW, 27f, "Unidade", proposal.unit)
            c.drawFieldBox(MARGIN + empW + uniW + gap * 2, y, torreW, 27f, "Torre / Bloco", proposal.towerBlock)
            y += 31f
            val halfW = (cw - gap) / 2f
            c.drawFieldBox(MARGIN, y, halfW, 27f, "Corretor(a) 01", proposal.broker1)
            c.drawFieldBox(MARGIN + halfW + gap, y, halfW, 27f, "Gerente 01", proposal.manager1)
            y += 31f
            c.drawFieldBox(MARGIN, y, halfW, 27f, "Corretor(a) 02", proposal.broker2)
            c.drawFieldBox(MARGIN + halfW + gap, y, halfW, 27f, "Equipe / Diretor", proposal.teamDirector)
            y += 36f

            y = c.drawSectionBar(y, "02", "Dados dos Proponentes")
            val colW = (cw - 8f) / 2f
            val p1End = drawProponentColumn(c, MARGIN, y, colW, "TITULAR 01", navy, proposal.proponent1.ifEmptyFallback(proposal.clientName, proposal.clientDocument))
            val p2End = drawProponentColumn(c, MARGIN + colW + 8f, y, colW, "TITULAR 02 / CÔNJUGE", blue, proposal.proponent2)
            y = maxOf(p1End, p2End) + 10f

            y = c.drawSectionBar(y, "03", "Fluxo de Pagamento Detalhado")
            val qW = 38f
            val descW = cw * 0.44f
            val unitW = cw * 0.16f
            val dueW = cw * 0.16f
            c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 18f, fillPaint(navy))
            var tx = MARGIN
            val hp = textPaint(6.8f, Color.WHITE, bold = true)
            c.drawText("QTD", tx + 6f, y + 12f, hp); tx += qW
            c.drawText("DESCRIÇÃO DA PARCELA", tx + 5f, y + 12f, hp); tx += descW
            c.drawText("VALOR UNIT. (R$)", tx + 4f, y + 12f, hp); tx += unitW
            c.drawText("VENCIMENTO", tx + 4f, y + 12f, hp); tx += dueW
            c.drawText("SUBTOTAL (R$)", tx + 4f, y + 12f, hp)
            y += 18f

            val rows = maxOf(10, proposal.items.size.coerceAtMost(12))
            val rowH = 19f
            for (i in 0 until rows) {
                val item = proposal.items.getOrNull(i)
                if (i % 2 == 1) c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, fillPaint(Color.parseColor("#F8FAFC")))
                c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, strokePaint(borderGray, 0.5f))
                if (item != null) {
                    tx = MARGIN
                    val qtyStr = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else item.quantity.toString()
                    c.drawText(qtyStr, tx + 6f, y + 12.5f, textPaint(7.4f)); tx += qW
                    val descClip = if (item.description.length > 42) item.description.take(41) + "…" else item.description
                    c.drawText(descClip, tx + 5f, y + 12.5f, textPaint(7.4f)); tx += descW
                    c.drawText(formatCurrencyBrl(item.unitPrice), tx + 4f, y + 12.5f, textPaint(7.2f)); tx += unitW
                    c.drawText(item.dueDate, tx + 4f, y + 12.5f, textPaint(7.2f)); tx += dueW
                    c.drawText(formatCurrencyBrl(item.lineTotal()), tx + 4f, y + 12.5f, textPaint(7.4f, navy, bold = true))
                }
                y += rowH
            }

            c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 26f, fillPaint(lightBg))
            c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 26f, strokePaint(borderGray, 0.8f))
            val totalLabel = if (proposal.discount > 0.0) "DESCONTO: -${formatCurrencyBrl(proposal.discount)}   |   VALOR TOTAL DA PROPOSTA:" else "VALOR TOTAL DA PROPOSTA:"
            c.drawText(totalLabel, PAGE_W - MARGIN - 270f, y + 16.5f, textPaint(8f, navy, bold = true))
            val totalBox = RectF(PAGE_W - MARGIN - 115f, y + 4f, PAGE_W - MARGIN - 4f, y + 22f)
            c.drawRoundRect(totalBox, 2f, 2f, fillPaint(Color.WHITE))
            c.drawRoundRect(totalBox, 2f, 2f, strokePaint(blue, 1.2f))
            c.drawText(formatCurrencyBrl(proposal.totalValue), totalBox.left + 6f, totalBox.bottom - 5.5f, textPaint(8.8f, navy, bold = true))
            y += 35f

            y = c.drawSectionBar(y, "04", "Observações e Condições Especiais")
            c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 66f), 3f, 3f, strokePaint(borderGray, 0.8f))
            val obsText = buildString {
                if (proposal.paymentTerms.isNotBlank()) appendLine("Condições: ${proposal.paymentTerms} • Validade: ${proposal.validityDays} dias")
                if (proposal.notes.isNotBlank()) append(proposal.notes)
            }.trim()
            drawWrappedText(c, obsText, MARGIN + 7f, y + 13f, cw - 14f, 11f, textPaint(7.6f), maxLines = 5)

            val sigY = PAGE_H - 42f
            val sigGap = 18f
            val sigW = (cw - sigGap * 2) / 3f
            listOf(
                "Assinatura do Proponente 01" to proposal.signatureProponent1Base64,
                "Assinatura do Proponente 02" to proposal.signatureProponent2Base64,
                "Corretor(a) Responsável" to proposal.signatureBrokerBase64
            ).forEachIndexed { idx, (label, sig) ->
                val sx = MARGIN + idx * (sigW + sigGap)
                drawSignatureImage(c, sig, sx + 8f, sigY - 38f, sigW - 16f, 36f)
                c.drawLine(sx, sigY, sx + sigW, sigY, strokePaint(slate, 0.9f))
                c.drawText(label, sx + 12f, sigY + 11f, textPaint(7f, slate, bold = true))
            }

            rejLogo?.recycle()
            pdf.finishPage(page)
            return pdf
    }

    private fun ProponentData.ifEmptyFallback(name: String, doc: String): ProponentData =
        if (fullName.isBlank() && cpf.isBlank()) copy(fullName = name, cpf = doc) else this

    private fun drawProponentColumn(c: Canvas, x: Float, startY: Float, w: Float, header: String, headerColor: Int, p: ProponentData): Float {
        var y = startY
        c.drawRoundRect(RectF(x, y, x + w, y + 16f), 2f, 2f, fillPaint(headerColor))
        c.drawText(header, x + (w / 2f) - 34f, y + 11f, textPaint(7.5f, Color.WHITE, bold = true))
        y += 20f
        val gap = 4f
        c.drawFieldBox(x, y, w, 25f, "Nome Completo", p.fullName); y += 29f
        val h1 = (w - gap) / 2f
        c.drawFieldBox(x, y, h1, 25f, "CPF", p.cpf)
        c.drawFieldBox(x + h1 + gap, y, h1, 25f, "RG / Órgão", p.rgIssuer); y += 29f
        val tW = w * 0.44f
        c.drawFieldBox(x, y, tW, 25f, "Telefone", p.phone)
        c.drawFieldBox(x + tW + gap, y, w - tW - gap, 25f, "E-mail", p.email); y += 29f
        val dW = (w - gap * 2) / 3f
        c.drawFieldBox(x, y, dW, 25f, "Data Nasc.", p.birthDate)
        c.drawFieldBox(x + dW + gap, y, dW, 25f, "Estado Civil", p.maritalStatus)
        c.drawFieldBox(x + (dW + gap) * 2, y, dW, 25f, "Profissão", p.profession); y += 29f
        val eW = w * 0.62f
        c.drawFieldBox(x, y, eW, 25f, "Endereço", p.address)
        c.drawFieldBox(x + eW + gap, y, w - eW - gap, 25f, "N.º / Complemento", p.numberComplement); y += 29f
        val bW = w * 0.34f
        val cW = w * 0.42f
        c.drawFieldBox(x, y, bW, 25f, "Bairro", p.neighborhood)
        c.drawFieldBox(x + bW + gap, y, cW, 25f, "Cidade / Estado", p.cityState)
        c.drawFieldBox(x + bW + cW + gap * 2, y, w - bW - cW - gap * 2, 25f, "CEP", p.zipCode)
        return y + 25f
    }

    // --- 2. NOVA FICHA CADASTRAL R&J IMÓVEIS (2 PÁGINAS A4) ---

    fun exportRegistrationFormPdf(context: Context, form: RegistrationForm): Result<Intent> {
        return runCatching {
            val pdf = buildRegistrationFormPdf(context, form)
            saveAndSharePdf(context, pdf, registrationFormFileName(form), "Ficha Cadastral R&J — ${form.fullNameOrCompany}")
        }
    }

    fun generateRegistrationFormPdfBytes(context: Context, form: RegistrationForm): Result<Pair<String, ByteArray>> {
        return runCatching {
            val pdf = buildRegistrationFormPdf(context, form)
            registrationFormFileName(form) to pdfToBytes(pdf)
        }
    }

    private fun registrationFormFileName(form: RegistrationForm): String =
        "ficha_rej_${form.fullNameOrCompany.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "cadastro" }}.pdf"

    private fun buildRegistrationFormPdf(context: Context, form: RegistrationForm): PdfDocument {
        val pdf = PdfDocument()
        val cw = PAGE_W - MARGIN * 2
            val rejLogo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_rej_imoveis)

            // PAGE 1: Seção 01 (1º Proponente) + Seção 02 (2º Proponente)
            val p1 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            val c1 = p1.canvas
            c1.drawRejHeader(rejLogo, "FICHA CADASTRAL — AQUISIÇÃO DE IMÓVEL POR FINANCIAMENTO IMOBILIÁRIO", "PÁGINA 1 DE 2")
            var y = 70f
            y = c1.drawSectionBar(y, "01", "Dados do Primeiro Proponente")
            y = drawRejProponentBlock(c1, y, cw, form.buyer1)
            y += 9f
            val rel = form.creditAnalysis.secondProponentRelation.ifBlank { form.buyer2.relationshipToProponent1 }
            y = c1.drawSectionBar(
                y,
                "02",
                "Dados do Segundo Proponente",
                listOf("Cônjuge", "União Estável", "Noivo(a)", "Outros") to rel
            )
            drawRejProponentBlock(c1, y, cw, form.buyer2)
            pdf.finishPage(p1)

            // PAGE 2: Seções 03, 04, 05 e 06
            val p2 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 2).create())
            val c2 = p2.canvas
            val cr = form.creditAnalysis
            c2.drawRejHeader(rejLogo, "FICHA CADASTRAL — ANÁLISE DE CRÉDITO E VALORES DA OPERAÇÃO", "PÁGINA 2 DE 2")
            y = 74f

            // Seção 03
            y = c2.drawSectionBar(y, "03", "Dados para Análise de Crédito")
            y = drawQuestionYesNoBar(c2, y, cw, "Já utilizou recursos do FGTS para aquisição de imóvel?", cr.usedFgtsBefore)
            y = drawQuestionYesNoBar(c2, y, cw, "Já foi beneficiado com subsídio do FGTS para aquisição de imóvel?", cr.receivedFgtsSubsidy)
            y = drawQuestionYesNoBar(c2, y, cw, "É proprietário de imóvel ou fração?", cr.ownsPropertyOrFraction)
            y += 3f
            c2.drawText("SE SIM, QUAL O ENDEREÇO E FRAÇÃO?", MARGIN, y + 6.5f, textPaint(5.6f, slate, bold = true))
            y += 10f
            val fW = cw * 0.16f
            val gap = 4.5f
            c2.drawFieldBox(MARGIN, y, fW, 24f, "Fração (%)", cr.fraction1Percent)
            c2.drawFieldBox(MARGIN + fW + gap, y, cw - fW - gap, 24f, "Endereço", cr.fraction1Address)
            y += 28f
            c2.drawFieldBox(MARGIN, y, fW, 24f, "Fração (%)", cr.fraction2Percent)
            c2.drawFieldBox(MARGIN + fW + gap, y, cw - fW - gap, 24f, "Endereço", cr.fraction2Address)
            y += 28f
            c2.drawFieldBox(MARGIN, y, cw, 44f, "Outros bens (aplicações financeiras / investimentos / ações / empresas em que participa)", cr.otherAssets)
            y += 50f
            val imW = cw * 0.68f
            c2.drawFieldBox(MARGIN, y, imW, 25f, "Endereço do imóvel", cr.propertyAddress.ifBlank { form.enterprise })
            c2.drawFieldBox(MARGIN + imW + gap, y, cw - imW - gap, 25f, "Complemento", cr.propertyComplement.ifBlank { form.unit })
            y += 29f
            val nbW = cw * 0.30f
            val mnW = cw * 0.34f
            val ufW = cw * 0.10f
            c2.drawFieldBox(MARGIN, y, nbW, 25f, "Bairro", cr.propertyNeighborhood)
            c2.drawFieldBox(MARGIN + nbW + gap, y, mnW, 25f, "Município", cr.propertyCity)
            c2.drawFieldBox(MARGIN + nbW + mnW + gap * 2, y, ufW, 25f, "UF", cr.propertyState)
            c2.drawFieldBox(MARGIN + nbW + mnW + ufW + gap * 3, y, cw - nbW - mnW - ufW - gap * 3, 25f, "Nº de vagas de garagem", cr.parkingSpaces)
            y += 38f

            // Seção 04
            y = c2.drawSectionBar(y, "04", "Valores da Operação")
            val q1 = cw * 0.27f
            val q2 = cw * 0.27f
            val q3 = cw * 0.20f
            val q4 = cw - q1 - q2 - q3 - gap * 3
            c2.drawFieldBox(MARGIN, y, q1, 28f, "1 - Valor de venda (2+4+5) (R$)", cr.saleValue, highlight = true)
            c2.drawFieldBox(MARGIN + q1 + gap, y, q2, 28f, "2 - Entrada (rec. próprios) (R$)", cr.downPayment)
            c2.drawCheckGroupBox(MARGIN + q1 + q2 + gap * 2, y, q3, 28f, "3 - Utilizará FGTS?", listOf("Sim", "Não"), cr.willUseFgts)
            c2.drawFieldBox(MARGIN + q1 + q2 + q3 + gap * 3, y, q4, 28f, "4 - Valor do FGTS a utilizar (R$)", cr.fgtsAmount)
            y += 32f
            val f5W = cw * 0.34f
            val pzW = cw * 0.25f
            c2.drawFieldBox(MARGIN, y, f5W, 28f, "5 - Valor do financiamento (R$)", cr.financingAmount)
            c2.drawFieldBox(MARGIN + f5W + gap, y, pzW, 28f, "Prazo (anos)", cr.termYears)
            c2.drawCheckGroupBox(MARGIN + f5W + pzW + gap * 2, y, cw - f5W - pzW - gap * 2, 28f, "Amortização", listOf("Tabela Price", "SAC"), cr.amortizationSystem)
            y += 42f

            // Seção 05
            y = c2.drawSectionBar(y, "05", "Declaração, Autorização e Assinaturas")
            val declRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 84f)
            c2.drawRoundRect(declRect, 3f, 3f, strokePaint(borderGray, 0.7f))
            val declText = buildString {
                appendLine("O(s) Proponente(s) declara(m) que as informações aqui prestadas são corretas e verdadeiras, ficando as partes envolvidas na aquisição (Incorporadora, Empresa de Vendas, Empresas especializadas em processamento imobiliário e Corretores) isentas de quaisquer responsabilidades sobre as mesmas.")
                appendLine()
                appendLine("O(s) Proponente(s) autoriza(m) que as empresas envolvidas busquem informações cadastrais nos Órgãos de Proteção de Crédito: Segan / Serasa ou outros.")
                appendLine()
                append("Os documentos solicitados para análise são exigências das instituições financeiras, sendo tratados com confidencialidade.")
            }
            drawWrappedText(c2, declText, MARGIN + 8f, y + 13f, cw - 16f, 10.2f, textPaint(7.2f, darkText), maxLines = 8)
            y += 92f

            val locW = cw * 0.66f
            c2.drawFieldBox(MARGIN, y, locW, 26f, "Local", cr.signatureCity)
            c2.drawFieldBox(MARGIN + locW + gap, y, cw - locW - gap, 26f, "Data", cr.signatureDate)
            y += 66f

            val sigGap = 28f
            val sigW = (cw - sigGap) / 2f
            drawSignatureImage(c2, form.signatureBuyer1Base64, MARGIN + 12f, y - 36f, sigW - 24f, 34f)
            c2.drawLine(MARGIN, y, MARGIN + sigW, y, strokePaint(slate, 0.9f))
            c2.drawText("PRIMEIRO PROPONENTE", MARGIN + (sigW / 2f) - 44f, y + 11f, textPaint(7.3f, navy, bold = true))

            val s2x = MARGIN + sigW + sigGap
            drawSignatureImage(c2, form.signatureBuyer2Base64, s2x + 12f, y - 36f, sigW - 24f, 34f)
            c2.drawLine(s2x, y, s2x + sigW, y, strokePaint(slate, 0.9f))
            c2.drawText("SEGUNDO PROPONENTE", s2x + (sigW / 2f) - 44f, y + 11f, textPaint(7.3f, navy, bold = true))
            y += 26f

            // Seção 06
            y = c2.drawSectionBar(y, "06", "Observações")
            val obsBottom = PAGE_H - 28f
            c2.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, obsBottom), 3f, 3f, strokePaint(borderGray, 0.7f))
            val dashPaint = strokePaint(Color.parseColor("#E2E8F0"), 0.6f).apply {
                pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f)
            }
            var ly = y + 18f
            while (ly < obsBottom - 10f) {
                c2.drawLine(MARGIN + 8f, ly, PAGE_W - MARGIN - 8f, ly, dashPaint)
                ly += 16f
            }
            drawWrappedText(c2, form.observations, MARGIN + 8f, y + 14f, cw - 16f, 16f, textPaint(7.6f, darkText), maxLines = 10)

            rejLogo?.recycle()
            pdf.finishPage(p2)
            return pdf
    }

    private fun drawQuestionYesNoBar(c: Canvas, y: Float, cw: Float, question: String, value: String): Float {
        val h = 20f
        c.drawRoundRect(RectF(MARGIN, y, MARGIN + cw, y + h), 3f, 3f, fillPaint(Color.parseColor("#F8FAFC")))
        c.drawRoundRect(RectF(MARGIN, y, MARGIN + cw, y + h), 3f, 3f, strokePaint(borderGray, 0.65f))
        c.drawText(question, MARGIN + 6f, y + 12.8f, textPaint(7.1f, navy, bold = true))
        val sx = PAGE_W - MARGIN - 86f
        c.drawInlineCheck(sx, y + 12.8f, "Sim", value.equals("Sim", ignoreCase = true))
        c.drawInlineCheck(sx + 44f, y + 12.8f, "Não", value.equals("Não", ignoreCase = true))
        return y + h + 4f
    }

    private fun drawRejProponentBlock(c: Canvas, startY: Float, cw: Float, b: BuyerProfile): Float {
        var y = startY
        val gap = 3.5f
        val rh = 22.5f
        val step = 25.5f

        // Row 1: Nome Completo | CPF
        val nW = cw * 0.72f
        c.drawFieldBox(MARGIN, y, nW, rh, "Nome completo", b.fullName)
        c.drawFieldBox(MARGIN + nW + gap, y, cw - nW - gap, rh, "CPF", b.cpf)
        y += step

        // Row 2: Sexo | Nacionalidade | Natural de | Nascimento | RG
        val sW = cw * 0.14f
        val naW = cw * 0.18f
        val ntW = cw * 0.24f
        val dtW = cw * 0.16f
        c.drawCheckGroupBox(MARGIN, y, sW, rh, "Sexo", listOf("M", "F"), b.gender)
        c.drawFieldBox(MARGIN + sW + gap, y, naW, rh, "Nacionalidade", b.nationality)
        c.drawFieldBox(MARGIN + sW + naW + gap * 2, y, ntW, rh, "Natural de", b.birthplace)
        c.drawFieldBox(MARGIN + sW + naW + ntW + gap * 3, y, dtW, rh, "Nascimento", b.birthDate)
        c.drawFieldBox(MARGIN + sW + naW + ntW + dtW + gap * 4, y, cw - sW - naW - ntW - dtW - gap * 4, rh, "RG", b.rg)
        y += step

        // Row 3: Nome da mãe
        c.drawFieldBox(MARGIN, y, cw, rh, "Nome da mãe", b.motherName)
        y += step

        // Row 4: Estado Civil | Regime de Bens | Nº filhos | E-mail principal
        val ecW = cw * 0.18f
        val rgW = cw * 0.38f
        val flW = cw * 0.10f
        val rhTall = 27.5f
        c.drawFieldBox(MARGIN, y, ecW, rhTall, "Estado civil", b.maritalStatus)
        c.drawCheckGroupBox(MARGIN + ecW + gap, y, rgW, rhTall, "Regime de bens", listOf("Com. Parcial", "Separação Total", "Com. Total", "Outros"), b.propertyRegime, twoCols = true)
        c.drawFieldBox(MARGIN + ecW + rgW + gap * 2, y, flW, rhTall, "Nº filhos", b.dependents)
        c.drawFieldBox(MARGIN + ecW + rgW + flW + gap * 3, y, cw - ecW - rgW - flW - gap * 3, rhTall, "E-mail (principal)", b.email)
        y += rhTall + 3f

        // Row 5: Telefones
        val tw = (cw - gap * 2) / 3f
        c.drawFieldBox(MARGIN, y, tw, rh, "Telefone residencial", b.homePhone)
        c.drawFieldBox(MARGIN + tw + gap, y, tw, rh, "Celular", b.mobilePhone)
        c.drawFieldBox(MARGIN + (tw + gap) * 2, y, tw, rh, "Telefone para recado", b.recadoPhone)
        y += step

        // Row 6: Escolaridade | Facebook | Instagram
        c.drawFieldBox(MARGIN, y, tw, rh, "Grau de escolaridade", b.education)
        c.drawFieldBox(MARGIN + tw + gap, y, tw, rh, "Facebook", b.facebook)
        c.drawFieldBox(MARGIN + (tw + gap) * 2, y, tw, rh, "Instagram", b.instagram)
        y += step

        // Row 7: Residência | E-mail secundário
        val resW = cw * 0.56f
        c.drawCheckGroupBox(MARGIN, y, resW, rhTall, "Residência", listOf("Própria", "Alugada", "Financiada", "Com os pais"), b.residenceType, twoCols = true)
        c.drawFieldBox(MARGIN + resW + gap, y, cw - resW - gap, rhTall, "E-mail (secundário)", b.secondaryEmail)
        y += rhTall + 3f

        // Row 8: Endereço residencial | Complemento
        val addrW = cw * 0.68f
        c.drawFieldBox(MARGIN, y, addrW, rh, "Endereço residencial", listOfNotNull(b.address.takeIf { it.isNotBlank() }, b.number.takeIf { it.isNotBlank() }?.let { "nº $it" }).joinToString(", "))
        c.drawFieldBox(MARGIN + addrW + gap, y, cw - addrW - gap, rh, "Complemento", b.complement)
        y += step

        // Row 9: Bairro | Município | UF | CEP | Tempo de residência
        val b1W = cw * 0.27f
        val b2W = cw * 0.26f
        val b3W = cw * 0.08f
        val b4W = cw * 0.17f
        c.drawFieldBox(MARGIN, y, b1W, rh, "Bairro", b.neighborhood)
        c.drawFieldBox(MARGIN + b1W + gap, y, b2W, rh, "Município", b.city)
        c.drawFieldBox(MARGIN + b1W + b2W + gap * 2, y, b3W, rh, "UF", b.state)
        c.drawFieldBox(MARGIN + b1W + b2W + b3W + gap * 3, y, b4W, rh, "CEP", b.zipCode)
        c.drawFieldBox(MARGIN + b1W + b2W + b3W + b4W + gap * 4, y, cw - b1W - b2W - b3W - b4W - gap * 4, rh, "Tempo de residência", b.residingSince)
        y += step

        // Row 10: Profissão | Empresa | É proprietário?
        val prW = cw * 0.29f
        val emW = cw * 0.45f
        c.drawFieldBox(MARGIN, y, prW, rh, "Profissão", b.profession)
        c.drawFieldBox(MARGIN + prW + gap, y, emW, rh, "Empresa onde trabalha", b.companyName)
        c.drawCheckGroupBox(MARGIN + prW + emW + gap * 2, y, cw - prW - emW - gap * 2, rh, "É proprietário da mesma?", listOf("Sim", "Não"), b.isCompanyOwner)
        y += step

        // Row 11: Endereço comercial | Município | UF | CEP
        val wcW = cw * 0.44f
        val wmW = cw * 0.26f
        val wuW = cw * 0.09f
        c.drawFieldBox(MARGIN, y, wcW, rh, "Endereço comercial", b.workAddress)
        c.drawFieldBox(MARGIN + wcW + gap, y, wmW, rh, "Município", b.workCity)
        c.drawFieldBox(MARGIN + wcW + wmW + gap * 2, y, wuW, rh, "UF", b.workState)
        c.drawFieldBox(MARGIN + wcW + wmW + wuW + gap * 3, y, cw - wcW - wmW - wuW - gap * 3, rh, "CEP", b.workZipCode)
        y += step

        // Row 12: Cargo | Tempo de serviço | Tel. com. | Salário | Data admissão
        val c1W = cw * 0.22f
        val c2W = cw * 0.21f
        val c3W = cw * 0.20f
        val c4W = cw * 0.18f
        c.drawFieldBox(MARGIN, y, c1W, rh, "Cargo atual", b.jobTitle)
        c.drawFieldBox(MARGIN + c1W + gap, y, c2W, rh, "Tempo de serviço", b.serviceTime)
        c.drawFieldBox(MARGIN + c1W + c2W + gap * 2, y, c3W, rh, "Telefone comercial", b.workPhone)
        c.drawFieldBox(MARGIN + c1W + c2W + c3W + gap * 3, y, c4W, rh, "Salário (R$)", b.formalGrossIncome)
        c.drawFieldBox(MARGIN + c1W + c2W + c3W + c4W + gap * 4, y, cw - c1W - c2W - c3W - c4W - gap * 4, rh, "Data admissão", b.admissionDate)
        y += step

        // Row 13: Outras rendas | Origem | Dados para confirmação
        val o1W = cw * 0.22f
        val o2W = cw * 0.34f
        c.drawFieldBox(MARGIN, y, o1W, rh, "Outras rendas (R$)", b.otherIncomeValue)
        c.drawFieldBox(MARGIN + o1W + gap, y, o2W, rh, "Origem das outras rendas", b.otherIncomeSource)
        c.drawFieldBox(MARGIN + o1W + o2W + gap * 2, y, cw - o1W - o2W - gap * 2, rh, "Dados para confirmação outras rendas", b.otherIncomeConfirmation)
        return y + rh
    }

    private fun drawSignatureImage(c: Canvas, base64Png: String, left: Float, top: Float, width: Float, height: Float) {
        if (base64Png.isBlank()) return
        val bmp = runCatching {
            val bytes = Base64.decode(base64Png, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull() ?: return
        try {
            val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
            val boxAspect = width / height.coerceAtLeast(1f)
            val drawW: Float
            val drawH: Float
            if (bmpAspect > boxAspect) { drawW = width; drawH = width / bmpAspect }
            else { drawH = height; drawW = height * bmpAspect }
            val dx = left + (width - drawW) / 2f
            val dy = top + (height - drawH)
            c.drawBitmap(bmp, null, RectF(dx, dy, dx + drawW, dy + drawH), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        } finally {
            bmp.recycle()
        }
    }

    private fun drawWrappedText(c: Canvas, text: String, x: Float, startY: Float, maxWidth: Float, lineHeight: Float, paint: Paint, maxLines: Int): Float {
        if (text.isBlank()) return startY
        var y = startY
        var lineCount = 0
        text.split("\n").forEach { paragraph ->
            val words = paragraph.split(" ")
            var line = ""
            words.forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                    if (lineCount < maxLines) { c.drawText(line, x, y, paint); y += lineHeight; lineCount++ }
                    line = word
                } else {
                    line = candidate
                }
            }
            if (line.isNotEmpty() && lineCount < maxLines) { c.drawText(line, x, y, paint); y += lineHeight; lineCount++ }
        }
        return y
    }

    private fun pdfToBytes(pdf: PdfDocument): ByteArray {
        val out = ByteArrayOutputStream()
        try {
            pdf.writeTo(out)
            return out.toByteArray()
        } finally {
            pdf.close()
        }
    }

    private fun saveAndSharePdf(context: Context, pdf: PdfDocument, fileName: String, subject: String): Intent {
        val dir = File(context.cacheDir, "generated_pdfs").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
