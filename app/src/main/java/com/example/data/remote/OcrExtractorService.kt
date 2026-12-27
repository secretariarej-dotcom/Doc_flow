package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.data.model.OcrExtractionDraft
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "OcrExtractor"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L
private const val MAX_IMAGE_DIMENSION = 1600
const val MAX_OCR_PAGES = 6

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class OcrExtractorService {

    private val ocrSchema = Schema.obj(
        properties = mapOf(
            "documentType" to Schema.enumeration(
                values = listOf(
                    "RG", "CNH", "CPF", "CNPJ", "COMPROVANTE_ENDERECO",
                    "HOLERITE", "EXTRATO_FGTS", "CONTRATO_SOCIAL", "PROPOSTA", "OUTRO"
                ),
                description = "Tipo do documento brasileiro identificado"
            ),
            "personType" to Schema.enumeration(
                values = listOf("PF", "PJ"),
                description = "PF para Pessoa Física ou PJ para Pessoa Jurídica"
            ),
            "fullName" to Schema.string(description = "Nome completo ou Razão Social", nullable = true),
            "tradeName" to Schema.string(description = "Nome fantasia se houver", nullable = true),
            "documentNumber" to Schema.string(description = "CPF ou CNPJ formatado", nullable = true),
            "rgOrStateReg" to Schema.string(description = "Número do RG ou Inscrição Estadual", nullable = true),
            "rgIssuer" to Schema.string(description = "Órgão expedidor do RG (ex: SSP/SP)", nullable = true),
            "rgIssueDate" to Schema.string(description = "Data de emissão do RG/CNH (DD/MM/AAAA)", nullable = true),
            "fatherName" to Schema.string(description = "Nome do pai (filiação) se visível", nullable = true),
            "motherName" to Schema.string(description = "Nome da mãe (filiação) se visível", nullable = true),
            "birthplace" to Schema.string(description = "Naturalidade (cidade/UF de nascimento)", nullable = true),
            "birthOrFoundingDate" to Schema.string(description = "Data de nascimento ou abertura (DD/MM/AAAA)", nullable = true),
            "email" to Schema.string(description = "E-mail encontrado", nullable = true),
            "phone" to Schema.string(description = "Telefone ou celular encontrado", nullable = true),
            "street" to Schema.string(description = "Logradouro/rua/avenida", nullable = true),
            "number" to Schema.string(description = "Número do imóvel", nullable = true),
            "complement" to Schema.string(description = "Complemento", nullable = true),
            "neighborhood" to Schema.string(description = "Bairro", nullable = true),
            "city" to Schema.string(description = "Cidade/Município", nullable = true),
            "state" to Schema.string(description = "Sigla UF (ex: SP, RJ, MG)", nullable = true),
            "zipCode" to Schema.string(description = "CEP formatado", nullable = true),
            "nationalityOrSegment" to Schema.string(description = "Nacionalidade ou segmento/CNAE", nullable = true),
            "maritalStatusOrTaxRegime" to Schema.string(description = "Estado civil ou regime tributário", nullable = true),
            "professionOrLegalNature" to Schema.string(description = "Profissão ou natureza jurídica", nullable = true),
            "companyName" to Schema.string(description = "Nome do empregador se for holerite/carteira", nullable = true),
            "companyCnpj" to Schema.string(description = "CNPJ do empregador se visível", nullable = true),
            "admissionDate" to Schema.string(description = "Data de admissão se visível", nullable = true),
            "jobTitle" to Schema.string(description = "Cargo/função se visível", nullable = true),
            "monthlyIncomeOrRevenue" to Schema.string(description = "Renda bruta ou salário se visível", nullable = true),
            "bankName" to Schema.string(description = "Nome do banco se visível", nullable = true),
            "bankAgency" to Schema.string(description = "Agência bancária se visível", nullable = true),
            "bankAccount" to Schema.string(description = "Conta bancária se visível", nullable = true),
            "detectedDocs" to Schema.array(
                items = Schema.string(),
                description = "Lista de documentos identificados usando EXATAMENTE os rótulos: 'Documentos de Identidade', 'CPF', 'Comprovante de residência', 'Certidão de estado civil', 'Comprovante de Renda', 'Extrato de FGTS', 'Carteira de trabalho', 'Declaração de Imposto de Renda'"
            ),
            "rawText" to Schema.string(description = "Transcrição completa OCR do texto legível nos documentos"),
            "confidenceNote" to Schema.string(description = "Resumo curto em português da nitidez/confiança da leitura")
        ),
        optionalProperties = listOf(
            "tradeName", "rgOrStateReg", "rgIssuer", "rgIssueDate", "fatherName", "motherName",
            "birthplace", "birthOrFoundingDate", "email", "phone", "street", "number", "complement",
            "neighborhood", "city", "state", "zipCode", "nationalityOrSegment", "maritalStatusOrTaxRegime",
            "professionOrLegalNature", "companyName", "companyCnpj", "admissionDate", "jobTitle",
            "monthlyIncomeOrRevenue", "bankName", "bankAgency", "bankAccount", "detectedDocs"
        )
    )

    private fun ocrConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = ocrSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = ocrConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = ocrConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun loadScaledBitmap(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (maxSide / sampleSize > MAX_IMAGE_DIMENSION * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: throw IllegalStateException("Não foi possível carregar a imagem selecionada.")

        val currentMax = max(decoded.width, decoded.height)
        if (currentMax > MAX_IMAGE_DIMENSION) {
            val scale = MAX_IMAGE_DIMENSION.toFloat() / currentMax.toFloat()
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled != decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
    }

    suspend fun loadBitmapsFromUris(
        context: Context,
        uris: List<Uri>,
        maxPages: Int = MAX_OCR_PAGES
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Bitmap>()
        for (uri in uris) {
            if (result.size >= maxPages) break
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val isPdf = mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")
            if (isPdf) {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: continue
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val remaining = (maxPages - result.size).coerceAtLeast(0)
                        val count = minOf(renderer.pageCount, remaining)
                        for (i in 0 until count) {
                            renderer.openPage(i).use { page ->
                                val scale = (MAX_IMAGE_DIMENSION.toFloat() / max(page.width, page.height).coerceAtLeast(1)).coerceAtMost(2f)
                                val bmpW = (page.width * scale).toInt().coerceAtLeast(1)
                                val bmpH = (page.height * scale).toInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                result.add(bmp)
                            }
                        }
                    }
                }
            } else {
                result.add(loadScaledBitmap(context, uri))
            }
        }
        result
    }

    suspend fun extractDocument(bitmap: Bitmap): Result<OcrExtractionDraft> =
        extractDocuments(listOf(bitmap))

    suspend fun extractDocuments(bitmaps: List<Bitmap>): Result<OcrExtractionDraft> {
        if (bitmaps.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nenhuma imagem ou página PDF foi carregada."))
        }
        val limited = bitmaps.take(MAX_OCR_PAGES)
        val prompt = content {
            limited.forEach { bmp -> image(bmp) }
            text(
                """
                Faça a leitura OCR completa e consolidada de ${limited.size} imagem(ns)/página(s) de documentos brasileiros enviados juntos para preenchimento de Proposta Comercial imobiliária e Ficha Cadastral (RG, CNH, CPF, CNPJ, Comprovante de Endereço, Certidão de estado civil, Holerite, Extrato de FGTS, Carteira de trabalho ou Declaração de Imposto de Renda).
                Combine informações complementares entre páginas (ex: nome e RG de uma página, endereço de outra, renda e empresa do holerite).
                Extraia filiação (pai/mãe), órgão expedidor e data de emissão do RG, naturalidade, dados do empregador e renda bruta se legíveis.
                No array detectedDocs, liste EXATAMENTE os rótulos correspondentes aos tipos presentes nas imagens:
                'Documentos de Identidade', 'CPF', 'Comprovante de residência', 'Certidão de estado civil', 'Comprovante de Renda', 'Extrato de FGTS', 'Carteira de trabalho', 'Declaração de Imposto de Renda'.
                Não invente dados ausentes. Deixe null ou vazio o que não estiver visível.
                No campo rawText, transcreva fielmente todo o texto legível separado por página.
                No campo confidenceNote, escreva uma nota curta em português sobre a nitidez e quantos documentos foram combinados.
                """.trimIndent()
            )
        }

        return try {
            val jsonString = try {
                withTimeout(PRIMARY_TIMEOUT_MS) { collectStreamText(primaryModel, prompt) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary OCR timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
                withTimeout(FALLBACK_TIMEOUT_MS) { collectStreamText(fallbackModel, prompt) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                Log.w(TAG, "Primary OCR hit transient error; falling back", e)
                withTimeout(FALLBACK_TIMEOUT_MS) { collectStreamText(fallbackModel, prompt) }
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("O serviço de OCR retornou resposta vazia."))
            }

            val json = JSONObject(jsonString)
            val detectedDocsList = mutableListOf<String>()
            val docsArray = json.optJSONArray("detectedDocs")
            if (docsArray != null) {
                for (i in 0 until docsArray.length()) {
                    val value = docsArray.optString(i, "").trim()
                    if (value.isNotEmpty() && value in ALLOWED_CHECKLIST_DOCS && value !in detectedDocsList) {
                        detectedDocsList.add(value)
                    }
                }
            }

            val draft = OcrExtractionDraft(
                documentType = json.optString("documentType", "OUTRO").ifBlank { "OUTRO" },
                personType = if (json.optString("personType") == "PJ") "PJ" else "PF",
                fullName = json.optStringOrEmpty("fullName"),
                tradeName = json.optStringOrEmpty("tradeName"),
                documentNumber = json.optStringOrEmpty("documentNumber"),
                rgOrStateReg = json.optStringOrEmpty("rgOrStateReg"),
                rgIssuer = json.optStringOrEmpty("rgIssuer"),
                rgIssueDate = json.optStringOrEmpty("rgIssueDate"),
                fatherName = json.optStringOrEmpty("fatherName"),
                motherName = json.optStringOrEmpty("motherName"),
                birthplace = json.optStringOrEmpty("birthplace"),
                birthOrFoundingDate = json.optStringOrEmpty("birthOrFoundingDate"),
                email = json.optStringOrEmpty("email"),
                phone = json.optStringOrEmpty("phone"),
                street = json.optStringOrEmpty("street"),
                number = json.optStringOrEmpty("number"),
                complement = json.optStringOrEmpty("complement"),
                neighborhood = json.optStringOrEmpty("neighborhood"),
                city = json.optStringOrEmpty("city"),
                state = json.optStringOrEmpty("state"),
                zipCode = json.optStringOrEmpty("zipCode"),
                nationalityOrSegment = json.optStringOrEmpty("nationalityOrSegment"),
                maritalStatusOrTaxRegime = json.optStringOrEmpty("maritalStatusOrTaxRegime"),
                professionOrLegalNature = json.optStringOrEmpty("professionOrLegalNature"),
                companyName = json.optStringOrEmpty("companyName"),
                companyCnpj = json.optStringOrEmpty("companyCnpj"),
                admissionDate = json.optStringOrEmpty("admissionDate"),
                jobTitle = json.optStringOrEmpty("jobTitle"),
                monthlyIncomeOrRevenue = json.optStringOrEmpty("monthlyIncomeOrRevenue"),
                bankName = json.optStringOrEmpty("bankName"),
                bankAgency = json.optStringOrEmpty("bankAgency"),
                bankAccount = json.optStringOrEmpty("bankAccount"),
                detectedDocs = detectedDocsList,
                rawText = json.optStringOrEmpty("rawText").take(7900),
                confidenceNote = json.optStringOrEmpty("confidenceNote").take(195)
            )
            Result.success(draft)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "OCR timed out after fallback attempt", e)
            Result.failure(Exception("A leitura OCR demorou demais. Tente novamente com menos páginas ou fotos mais leves."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "OCR extraction failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Falha na leitura OCR dos documentos."))
        }
    }

    private companion object {
        val ALLOWED_CHECKLIST_DOCS = setOf(
            "Documentos de Identidade",
            "CPF",
            "Comprovante de residência",
            "Certidão de estado civil",
            "Comprovante de Renda",
            "Extrato de FGTS",
            "Carteira de trabalho",
            "Declaração de Imposto de Renda"
        )
    }

    private suspend fun collectStreamText(
        model: GenerativeModel,
        prompt: com.google.firebase.ai.type.Content
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) sb.append(delta)
        }
        return sb.toString()
    }

    private fun JSONObject.optStringOrEmpty(key: String): String {
        return if (isNull(key)) "" else optString(key, "").trim()
    }
}
