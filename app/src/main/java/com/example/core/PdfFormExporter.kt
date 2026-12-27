package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.BuyerProfile
import com.example.data.model.CommercialProposal
import com.example.data.model.ProponentData
import com.example.data.model.RegistrationForm
import java.io.File
import java.io.FileOutputStream

object PdfFormExporter {

    private const val PAGE_W = 595 // A4 width in pt
    private const val PAGE_H = 842 // A4 height in pt
    private const val MARGIN = 28f

    private val navy = Color.parseColor("#0F2942")
    private val blue = Color.parseColor("#115B97")
    private val slate = Color.parseColor("#475569")
    private val lightBg = Color.parseColor("#F1F5F9")
    private val borderGray = Color.parseColor("#CBD5E1")
    private val darkText = Color.parseColor("#0F172A")
    private val planoRed = Color.parseColor("#B91C2E")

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

    private fun strokePaint(color: Int, width: Float = 0.7f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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
        value: String
    ) {
        val rect = RectF(x, y, x + w, y + h)
        drawRoundRect(rect, 3f, 3f, strokePaint(borderGray, 0.7f))
        drawText(label.uppercase(), x + 5f, y + 8.5f, textPaint(5.5f, slate, bold = true))
        val safeVal = value.trim()
        if (safeVal.isNotEmpty()) {
            val maxChars = (w / 4.2f).toInt().coerceAtLeast(8)
            val clipped = if (safeVal.length > maxChars) safeVal.take(maxChars - 1) + "…" else safeVal
            drawText(clipped, x + 5f, y + h - 6f, textPaint(7.8f, darkText))
        }
    }

    private fun Canvas.drawSectionBar(y: Float, num: String, title: String): Float {
        val h = 18f
        drawRect(MARGIN, y, MARGIN + 22f, y + h, fillPaint(navy))
        drawText(num, MARGIN + 6f, y + 12.5f, textPaint(8.5f, Color.WHITE, bold = true))
        drawRect(MARGIN + 22f, y, PAGE_W - MARGIN, y + h, fillPaint(lightBg))
        drawText(title.uppercase(), MARGIN + 29f, y + 12.5f, textPaint(8.5f, navy, bold = true))
        return y + h + 5f
    }

    fun exportProposalPdf(context: Context, proposal: CommercialProposal): Result<Intent> {
        return runCatching {
            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
            val page = pdf.startPage(pageInfo)
            val c = page.canvas

            // Header
            c.drawRect(MARGIN, 24f, MARGIN + 44f, 64f, fillPaint(navy))
            c.drawText("REJ", MARGIN + 10f, 44f, textPaint(11f, Color.WHITE, bold = true))
            c.drawText("IMÓVEIS", MARGIN + 6f, 55f, textPaint(6.5f, Color.parseColor("#93C5FD"), bold = true))

            c.drawText(
                "PROPOSTA COMERCIAL — FICHA CADASTRAL E FLUXO DE VENDA",
                MARGIN + 54f,
                40f,
                textPaint(10.5f, blue, bold = true)
            )
            c.drawText(
                "FORMULÁRIO DIGITAL • ${proposal.proposalNumber} • STATUS: ${proposal.status}",
                MARGIN + 54f,
                53f,
                textPaint(6.5f, slate)
            )
            c.drawFieldBox(PAGE_W - MARGIN - 102f, 24f, 102f, 36f, "Data da proposta", proposal.proposalDate)

            c.drawLine(MARGIN, 70f, PAGE_W - MARGIN, 70f, strokePaint(borderGray, 1f))

            var y = 80f
            val contentW = PAGE_W - MARGIN * 2

            // 01 DADOS DO IMÓVEL E VENDAS
            y = c.drawSectionBar(y, "01", "Dados do Imóvel e Vendas")
            val gap = 5f
            val empW = contentW * 0.56f
            val uniW = contentW * 0.21f
            val torreW = contentW - empW - uniW - gap * 2
            c.drawFieldBox(MARGIN, y, empW, 28f, "Empreendimento", proposal.enterprise)
            c.drawFieldBox(MARGIN + empW + gap, y, uniW, 28f, "Unidade", proposal.unit)
            c.drawFieldBox(MARGIN + empW + uniW + gap * 2, y, torreW, 28f, "Torre / Bloco", proposal.towerBlock)
            y += 33f

            val halfW = (contentW - gap) / 2f
            c.drawFieldBox(MARGIN, y, halfW, 28f, "Corretor(a) 01", proposal.broker1)
            c.drawFieldBox(MARGIN + halfW + gap, y, halfW, 28f, "Gerente 01", proposal.manager1)
            y += 33f
            c.drawFieldBox(MARGIN, y, halfW, 28f, "Corretor(a) 02", proposal.broker2)
            c.drawFieldBox(MARGIN + halfW + gap, y, halfW, 28f, "Equipe / Diretor", proposal.teamDirector)
            y += 38f

            // 02 DADOS DOS PROPONENTES
            y = c.drawSectionBar(y, "02", "Dados dos Proponentes")
            val colW = (contentW - 8f) / 2f
            val p1End = drawProponentColumn(c, MARGIN, y, colW, "TITULAR 01", navy, proposal.proponent1.ifEmptyFallback(proposal.clientName, proposal.clientDocument))
            val p2End = drawProponentColumn(c, MARGIN + colW + 8f, y, colW, "TITULAR 02 / CÔNJUGE", blue, proposal.proponent2)
            y = maxOf(p1End, p2End) + 10f

            // 03 FLUXO DE PAGAMENTO DETALHADO
            y = c.drawSectionBar(y, "03", "Fluxo de Pagamento Detalhado")
            val qW = 38f
            val descW = contentW * 0.44f
            val unitW = contentW * 0.16f
            val dueW = contentW * 0.16f
            val subW = contentW - qW - descW - unitW - dueW

            // Table header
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
                if (i % 2 == 1) {
                    c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, fillPaint(Color.parseColor("#F8FAFC")))
                }
                c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, strokePaint(borderGray, 0.5f))
                if (item != null) {
                    tx = MARGIN
                    val qtyStr = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else item.quantity.toString()
                    c.drawText(qtyStr, tx + 6f, y + 12.5f, textPaint(7.4f))
                    tx += qW
                    val descClip = if (item.description.length > 42) item.description.take(41) + "…" else item.description
                    c.drawText(descClip, tx + 5f, y + 12.5f, textPaint(7.4f))
                    tx += descW
                    c.drawText(formatCurrencyBrl(item.unitPrice), tx + 4f, y + 12.5f, textPaint(7.2f))
                    tx += unitW
                    c.drawText(item.dueDate, tx + 4f, y + 12.5f, textPaint(7.2f))
                    tx += dueW
                    c.drawText(formatCurrencyBrl(item.lineTotal()), tx + 4f, y + 12.5f, textPaint(7.4f, navy, bold = true))
                }
                y += rowH
            }

            // Total bar
            c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 26f, fillPaint(lightBg))
            c.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 26f, strokePaint(borderGray, 0.8f))
            val totalLabel = if (proposal.discount > 0.0) {
                "DESCONTO: -${formatCurrencyBrl(proposal.discount)}   |   VALOR TOTAL DA PROPOSTA:"
            } else {
                "VALOR TOTAL DA PROPOSTA:"
            }
            c.drawText(totalLabel, PAGE_W - MARGIN - 270f, y + 16.5f, textPaint(8f, navy, bold = true))
            val totalBox = RectF(PAGE_W - MARGIN - 115f, y + 4f, PAGE_W - MARGIN - 4f, y + 22f)
            c.drawRoundRect(totalBox, 2f, 2f, fillPaint(Color.WHITE))
            c.drawRoundRect(totalBox, 2f, 2f, strokePaint(blue, 1.2f))
            c.drawText(
                formatCurrencyBrl(proposal.totalValue),
                totalBox.left + 6f,
                totalBox.bottom - 5.5f,
                textPaint(8.8f, navy, bold = true)
            )
            y += 35f

            // 04 OBSERVAÇÕES E CONDIÇÕES ESPECIAIS
            y = c.drawSectionBar(y, "04", "Observações e Condições Especiais")
            val obsBox = RectF(MARGIN, y, PAGE_W - MARGIN, y + 66f)
            c.drawRoundRect(obsBox, 3f, 3f, strokePaint(borderGray, 0.8f))
            val obsText = buildString {
                if (proposal.paymentTerms.isNotBlank()) appendLine("Condições: ${proposal.paymentTerms} • Validade: ${proposal.validityDays} dias")
                if (proposal.notes.isNotBlank()) append(proposal.notes)
            }.trim()
            drawWrappedText(c, obsText, MARGIN + 7f, y + 13f, contentW - 14f, 11f, textPaint(7.6f), maxLines = 5)

            // Signature lines
            val sigY = PAGE_H - 42f
            val sigGap = 18f
            val sigW = (contentW - sigGap * 2) / 3f
            listOf("Assinatura do Proponente 01", "Assinatura do Proponente 02", "Corretor(a) Responsável").forEachIndexed { idx, label ->
                val sx = MARGIN + idx * (sigW + sigGap)
                c.drawLine(sx, sigY, sx + sigW, sigY, strokePaint(slate, 0.9f))
                c.drawText(label, sx + 12f, sigY + 11f, textPaint(7f, slate, bold = true))
            }

            pdf.finishPage(page)
            saveAndSharePdf(context, pdf, "proposta_${proposal.proposalNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf", "Proposta Comercial ${proposal.proposalNumber}")
        }
    }

    private fun ProponentData.ifEmptyFallback(name: String, doc: String): ProponentData {
        return if (fullName.isBlank() && cpf.isBlank()) copy(fullName = name, cpf = doc) else this
    }

    private fun drawProponentColumn(
        c: Canvas,
        x: Float,
        startY: Float,
        w: Float,
        header: String,
        headerColor: Int,
        p: ProponentData
    ): Float {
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

    // --- FICHA CADASTRAL PLANO & PLANO (4 PÁGINAS A4) ---

    fun exportRegistrationFormPdf(context: Context, form: RegistrationForm): Result<Intent> {
        return runCatching {
            val pdf = PdfDocument()
            val cw = PAGE_W - MARGIN * 2

            // PAGE 1: Cabeçalho + Primeiro Comprador (Pessoais / Doc / Residencial / Formal)
            val p1 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            val c1 = p1.canvas
            var y = drawPlanoHeader(c1, "FICHA CADASTRAL — PÁGINA 1/4")
            y = drawPlanoTopLine(c1, y, "Como você conheceu este empreendimento?", form.howFoundEnterprise, cw)
            y = drawCheckboxLine(c1, y, "OBJETIVO:", listOf("Investimento", "Filhos", "Moradia", "Outros"), form.purchaseGoal)
            if (form.purchaseGoal == "Outros" && form.purchaseGoalOther.isNotBlank()) {
                y = drawPlanoTopLine(c1, y, "Outro objetivo", form.purchaseGoalOther, cw)
            }
            y = drawCheckboxLine(c1, y, "ADQUIRENTE:", listOf("Pessoa Física", "Pessoa Jurídica"), if (form.personType == "PJ") "Pessoa Jurídica" else "Pessoa Física")
            y = drawMultiCheckboxBlock(c1, y, "DOCUMENTOS ANEXOS", listOf(
                "Documentos de Identidade", "CPF", "Comprovante de residência", "Certidão de estado civil",
                "Comprovante de Renda", "Extrato de FGTS", "Carteira de trabalho", "Declaração de Imposto de Renda"
            ), form.attachedDocs)
            y = drawPlanoRow3(c1, y, cw, "Empreendimento" to form.enterprise, "Torre" to form.tower, "Unidade" to form.unit)
            y = drawPlanoRow3(c1, y, cw, "Empresa de Vendas" to form.salesCompany, "Corretor" to "${form.brokerName} ${form.brokerPhone}", "Gerente" to "${form.managerName} ${form.managerPhone}")
            y += 6f
            drawBuyerPagePart1(c1, y, cw, "PRIMEIRO COMPRADOR", form.buyer1)
            drawPlanoFooter(c1, 1)
            pdf.finishPage(p1)

            // PAGE 2: Primeiro Comprador (Informal / Empréstimos / Patrimônio / Financeiro / FGTS / Referências)
            val p2 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 2).create())
            val c2 = p2.canvas
            y = drawPlanoHeader(c2, "PRIMEIRO COMPRADOR — PÁGINA 2/4")
            drawBuyerPagePart2(c2, y, cw, form.buyer1)
            drawPlanoFooter(c2, 2)
            pdf.finishPage(p2)

            // PAGE 3: Segundo Comprador (Parte 1 + Informal + Empréstimos + Patrimônio)
            val p3 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 3).create())
            val c3 = p3.canvas
            y = drawPlanoHeader(c3, "SEGUNDO COMPRADOR — PÁGINA 3/4")
            y = drawBuyerPagePart1(c3, y, cw, "SEGUNDO COMPRADOR", form.buyer2)
            y += 4f
            drawBuyerInformalAndAssets(c3, y, cw, form.buyer2)
            drawPlanoFooter(c3, 3)
            pdf.finishPage(p3)

            // PAGE 4: Segundo Comprador (Financeiro + FGTS + Refs) + Procurador + Declaração + Assinaturas
            val p4 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 4).create())
            val c4 = p4.canvas
            y = drawPlanoHeader(c4, "FINANCEIRO, PROCURADOR E ASSINATURAS — PÁGINA 4/4")
            y = drawBuyerFinancialAndFgts(c4, y, cw, form.buyer2)
            y += 10f
            c4.drawText("DADOS DO PROCURADOR", MARGIN, y + 9f, textPaint(10f, planoRed, bold = true)); y += 14f
            val at = form.attorney
            y = drawPlanoRow2(c4, y, cw, "Nome Completo" to at.fullName, "Profissão" to at.profession)
            y = drawPlanoRow2(c4, y, cw, "Pai" to at.fatherName, "Mãe" to at.motherName)
            y = drawPlanoRow3(c4, y, cw, "Endereço" to "${at.address} ${at.number}", "Cidade/UF" to "${at.city}/${at.state}", "Nacionalidade" to at.nationality)
            y = drawPlanoRow3(c4, y, cw, "Data Nasc." to at.birthDate, "Sexo" to at.gender, "E-mail" to at.email)
            y = drawPlanoRow3(c4, y, cw, "Tel. Residencial" to at.homePhone, "Celular" to at.mobilePhone, "Tel. Comercial" to at.workPhone)

            y += 18f
            val decl = "Declaro que as informações contidas nesta ficha cadastral, de caráter confidencial, são exatas e de minha inteira responsabilidade sujeitando-me, se inverídicas, às penas estabelecidas no Código Penal Vigente. Autorizo a consulta às informações vinculadas e o arquivamento para solicitação de aprovação de crédito."
            y = drawWrappedText(c4, decl, MARGIN, y + 8f, cw, 11f, textPaint(7.4f, slate), maxLines = 5)
            y += 16f
            c4.drawText(form.signatureDateText.ifBlank { "São Paulo, _____ de _______________ de 20_____" }, MARGIN, y, textPaint(8.5f, darkText))

            val sigY = PAGE_H - 96f
            val sW = (cw - 36f) / 2f
            c4.drawLine(MARGIN, sigY, MARGIN + sW, sigY, strokePaint(darkText, 0.9f))
            c4.drawText("Assinatura 1º Comprador", MARGIN + 34f, sigY + 12f, textPaint(8f, darkText, bold = true))
            c4.drawLine(MARGIN + sW + 36f, sigY, PAGE_W - MARGIN, sigY, strokePaint(darkText, 0.9f))
            c4.drawText("Assinatura 2º Comprador", MARGIN + sW + 70f, sigY + 12f, textPaint(8f, darkText, bold = true))
            drawPlanoFooter(c4, 4)
            pdf.finishPage(p4)

            val fileName = "ficha_${form.fullNameOrCompany.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)}.pdf"
            saveAndSharePdf(context, pdf, fileName, "Ficha Cadastral — ${form.fullNameOrCompany}")
        }
    }

    private fun drawPlanoHeader(c: Canvas, subtitle: String): Float {
        c.drawRect(0f, 0f, PAGE_W.toFloat(), 16f, fillPaint(planoRed))
        c.drawText("PLANO&PLANO", MARGIN, 40f, textPaint(15f, planoRed, bold = true))
        c.drawText("CONSTRUÇÕES E PARTICIPAÇÕES", MARGIN, 49f, textPaint(6f, slate, bold = true))
        c.drawRect(MARGIN, 56f, PAGE_W - MARGIN, 72f, fillPaint(lightBg))
        c.drawText(subtitle, MARGIN + 8f, 67f, textPaint(9f, darkText, bold = true))
        return 80f
    }

    private fun drawPlanoFooter(c: Canvas, pageNum: Int) {
        c.drawLine(MARGIN, PAGE_H - 28f, PAGE_W - MARGIN, PAGE_H - 28f, strokePaint(borderGray, 0.6f))
        c.drawText("Plano&Plano Construções e Participações Ltda. • Gerado por DocFlow", MARGIN, PAGE_H - 16f, textPaint(6.8f, slate))
        c.drawText("Pág. $pageNum/4", PAGE_W - MARGIN - 35f, PAGE_H - 16f, textPaint(6.8f, slate, bold = true))
    }

    private fun drawPlanoTopLine(c: Canvas, y: Float, label: String, value: String, w: Float): Float {
        c.drawFieldBox(MARGIN, y, w, 24f, label, value)
        return y + 28f
    }

    private fun drawPlanoRow2(c: Canvas, y: Float, cw: Float, f1: Pair<String, String>, f2: Pair<String, String>): Float {
        val hw = (cw - 5f) / 2f
        c.drawFieldBox(MARGIN, y, hw, 24f, f1.first, f1.second)
        c.drawFieldBox(MARGIN + hw + 5f, y, hw, 24f, f2.first, f2.second)
        return y + 28f
    }

    private fun drawPlanoRow3(
        c: Canvas,
        y: Float,
        cw: Float,
        f1: Pair<String, String>,
        f2: Pair<String, String>,
        f3: Pair<String, String>
    ): Float {
        val tw = (cw - 10f) / 3f
        c.drawFieldBox(MARGIN, y, tw, 24f, f1.first, f1.second)
        c.drawFieldBox(MARGIN + tw + 5f, y, tw, 24f, f2.first, f2.second)
        c.drawFieldBox(MARGIN + (tw + 5f) * 2, y, tw, 24f, f3.first, f3.second)
        return y + 28f
    }

    private fun drawCheckboxLine(c: Canvas, y: Float, label: String, options: List<String>, selected: String): Float {
        c.drawText(label, MARGIN, y + 10f, textPaint(7f, navy, bold = true))
        var x = MARGIN + 72f
        options.forEach { opt ->
            val checked = selected.equals(opt, ignoreCase = true)
            c.drawRect(x, y + 2f, x + 9f, y + 11f, strokePaint(darkText, 0.8f))
            if (checked) c.drawText("X", x + 2f, y + 9.5f, textPaint(7.2f, planoRed, bold = true))
            c.drawText(opt, x + 13f, y + 10f, textPaint(7.2f, darkText))
            x += (opt.length * 4.4f) + 28f
        }
        return y + 17f
    }

    private fun drawMultiCheckboxBlock(c: Canvas, y: Float, title: String, options: List<String>, selected: List<String>): Float {
        c.drawText(title, MARGIN, y + 9f, textPaint(7f, navy, bold = true))
        var cy = y + 13f
        options.chunked(2).forEach { pair ->
            var x = MARGIN
            pair.forEach { opt ->
                val checked = selected.any { it.equals(opt, ignoreCase = true) }
                c.drawRect(x, cy, x + 9f, cy + 9f, strokePaint(darkText, 0.8f))
                if (checked) c.drawText("X", x + 2f, cy + 7.5f, textPaint(7.2f, planoRed, bold = true))
                c.drawText(opt, x + 13f, cy + 7.5f, textPaint(7.1f, darkText))
                x += 250f
            }
            cy += 13f
        }
        return cy + 3f
    }

    private fun drawBuyerPagePart1(c: Canvas, startY: Float, cw: Float, heading: String, b: BuyerProfile): Float {
        var y = startY
        c.drawText(heading, MARGIN, y + 10f, textPaint(10.5f, planoRed, bold = true)); y += 15f
        c.drawText("DADOS PESSOAIS", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        y = drawPlanoTopLine(c, y, "Nome Completo", b.fullName, cw)
        y = drawPlanoRow2(c, y, cw, "Filiação — Pai" to b.fatherName, "Filiação — Mãe" to b.motherName)
        y = drawPlanoRow3(c, y, cw, "Nacionalidade" to b.nationality, "Naturalidade" to b.birthplace, "Escolaridade" to b.education)
        y = drawPlanoRow3(c, y, cw, "Data de Nascimento" to b.birthDate, "Sexo" to b.gender, "Dependentes / Profissão" to "${b.dependents} • ${b.profession}")
        y = drawPlanoTopLine(c, y, "Estado Civil", b.maritalStatus, cw)

        c.drawText("DOCUMENTAÇÃO", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        y = drawPlanoRow3(c, y, cw, "CPF" to b.cpf, "RG / Órgão" to "${b.rg} ${b.rgIssuer}".trim(), "Emissão / Cartório" to "${b.rgIssueDate} ${b.notaryOffice}".trim())

        c.drawText("DADOS RESIDENCIAIS", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        y = drawPlanoRow2(c, y, cw, "Endereço" to "${b.address}, nº ${b.number} ${b.complement}".trim(), "Bairro / Cidade / UF" to "${b.neighborhood} — ${b.cityStateLine()}".trim())
        y = drawPlanoRow3(c, y, cw, "CEP" to b.zipCode, "Reside desde" to b.residingSince, "Tipo Residência" to b.residenceType)
        y = drawPlanoRow3(c, y, cw, "Tel. Residencial" to b.homePhone, "Celular" to b.mobilePhone, "E-mail" to b.email)

        c.drawText("DADOS PROFISSIONAIS (RENDA FORMAL)", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        y = drawPlanoRow2(c, y, cw, "Empresa" to b.companyName, "CNPJ" to b.companyCnpj)
        y = drawPlanoRow3(c, y, cw, "Admissão" to b.admissionDate, "Cargo" to b.jobTitle, "Tel. Comercial" to b.workPhone)
        y = drawPlanoRow2(c, y, cw, "Endereço Comercial" to "${b.workAddress} ${b.workNumber} ${b.workCity}/${b.workState}".trim(), "Renda Bruta / Comprovante" to "${b.formalGrossIncome} (${b.formalProofDoc})")
        return y
    }

    private fun drawBuyerPagePart2(c: Canvas, startY: Float, cw: Float, b: BuyerProfile) {
        var y = drawBuyerInformalAndAssets(c, startY, cw, b)
        y += 6f
        drawBuyerFinancialAndFgts(c, y, cw, b)
    }

    private fun drawBuyerInformalAndAssets(c: Canvas, startY: Float, cw: Float, b: BuyerProfile): Float {
        var y = startY
        c.drawText("DADOS PROFISSIONAIS (RENDA INFORMAL)", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        y = drawPlanoRow2(c, y, cw, "Atividade" to b.informalActivityName, "Local" to b.informalLocation)
        y = drawPlanoRow3(c, y, cw, "Início" to b.informalStartDate, "Valor Bruto" to b.informalGrossIncome, "Comprovante" to b.informalProofDocs.joinToString(", "))

        c.drawText("EMPRÉSTIMOS E FINANCIAMENTOS", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        val commText = if (!b.hasCommitments || b.commitments.isEmpty()) "Não possui" else b.commitments.joinToString(" | ") {
            "${it.type}: ${it.creditor} Parc ${it.installment} (${it.remainingInstallments} rest.) R$ ${it.value}"
        }
        y = drawPlanoTopLine(c, y, "Compromissos Financeiros", commText, cw)

        c.drawText("INFORMAÇÕES PATRIMONIAIS", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        val immText = if (!b.hasRealEstate || b.realEstates.isEmpty()) "Não possui imóveis" else b.realEstates.joinToString(" | ") {
            "${it.assetType} (${it.city}) R$ ${it.marketValue} — ${it.status} ${it.installmentValue}"
        }
        val vehText = if (!b.hasVehicle || b.vehicles.isEmpty()) "Não possui veículos" else b.vehicles.joinToString(" | ") {
            "${it.assetType} R$ ${it.marketValue} — ${it.status} ${it.installmentValue}"
        }
        y = drawPlanoTopLine(c, y, "Imóveis", immText, cw)
        y = drawPlanoTopLine(c, y, "Veículos", vehText, cw)
        return y
    }

    private fun drawBuyerFinancialAndFgts(c: Canvas, startY: Float, cw: Float, b: BuyerProfile): Float {
        var y = startY
        c.drawText("INFORMAÇÕES FINANCEIRAS", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        val accText = if (!b.hasCheckingAccount || b.checkingAccounts.isEmpty()) "Não possui" else b.checkingAccounts.joinToString(" | ") {
            "${it.bank} (${it.accountType}) Lim: ${it.limitValue}"
        }
        val invText = if (!b.hasInvestments || b.investments.isEmpty()) "Não possui" else b.investments.joinToString(" | ") {
            "${it.bank} (${it.investmentType}) R$ ${it.value}"
        }
        val ccText = if (!b.hasCreditCard || b.creditCards.isEmpty()) "Não possui" else b.creditCards.joinToString(" | ") {
            "${it.bank} ${it.brand} Lim: ${it.limitValue}"
        }
        y = drawPlanoTopLine(c, y, "Conta Corrente", accText, cw)
        y = drawPlanoTopLine(c, y, "Investimentos", invText, cw)
        y = drawPlanoTopLine(c, y, "Cartão de Crédito", ccText, cw)

        c.drawText("DADOS PARA FINANCIAMENTO", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        y = drawPlanoRow3(c, y, cw, "Valor FGTS (R$)" to b.fgtsValue, "3 anos contrib. FGTS?" to b.fgtsThreeYears, "Prazo preferido" to "${b.preferredTerm} ${b.preferredTermOther}".trim())

        c.drawText("REFERÊNCIAS (${b.referenceType.uppercase()})", MARGIN, y + 8f, textPaint(7.5f, navy, bold = true)); y += 11f
        y = drawPlanoRow2(c, y, cw, "Referência 1" to "${b.ref1Name} ${b.ref1Phone}".trim(), "Referência 2" to "${b.ref2Name} ${b.ref2Phone}".trim())
        return y
    }

    private fun drawWrappedText(
        c: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint,
        maxLines: Int
    ): Float {
        if (text.isBlank()) return startY
        var y = startY
        var lineCount = 0
        text.split("\n").forEach { paragraph ->
            val words = paragraph.split(" ")
            var line = ""
            words.forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                    if (lineCount < maxLines) {
                        c.drawText(line, x, y, paint)
                        y += lineHeight
                        lineCount++
                    }
                    line = word
                } else {
                    line = candidate
                }
            }
            if (line.isNotEmpty() && lineCount < maxLines) {
                c.drawText(line, x, y, paint)
                y += lineHeight
                lineCount++
            }
        }
        return y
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
