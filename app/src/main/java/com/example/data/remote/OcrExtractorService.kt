package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIMENSION = 1600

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
            "rawText" to Schema.string(description = "Transcrição completa OCR do texto legível no documento"),
            "confidenceNote" to Schema.string(description = "Resumo curto em português da nitidez/confiança da leitura")
        ),
        optionalProperties = listOf(
            "tradeName", "rgOrStateReg", "rgIssuer", "rgIssueDate", "fatherName", "motherName",
            "birthplace", "birthOrFoundingDate", "email", "phone", "street", "number", "complement",
            "neighborhood", "city", "state", "zipCode", "nationalityOrSegment", "maritalStatusOrTaxRegime",
            "professionOrLegalNature", "companyName", "companyCnpj", "admissionDate", "jobTitle",
            "monthlyIncomeOrRevenue", "bankName", "bankAgency", "bankAccount"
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

    suspend fun extractDocument(bitmap: Bitmap): Result<OcrExtractionDraft> {
        val prompt = content {
            image(bitmap)
            text(
                """
                Faça a leitura OCR completa e precisa deste documento brasileiro para preenchimento de Proposta Comercial imobiliária e Ficha Cadastral (RG, CNH, CPF, CNPJ, Comprovante de Endereço, Holerite, Extrato de FGTS, Certidão ou Contrato).
                Extraia filiação (pai/mãe), órgão expedidor e data de emissão do RG, naturalidade, dados do empregador e renda bruta se estiverem legíveis.
                Não invente dados ausentes. Deixe null ou vazio o que não estiver visível.
                No campo rawText, transcreva fielmente todo o texto legível organizado por linhas.
                No campo confidenceNote, escreva uma nota curta em português sobre a nitidez da imagem.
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
                rawText = json.optStringOrEmpty("rawText").take(7900),
                confidenceNote = json.optStringOrEmpty("confidenceNote").take(195)
            )
            Result.success(draft)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "OCR timed out after fallback attempt", e)
            Result.failure(Exception("A leitura OCR demorou demais. Tente novamente com uma foto mais próxima e iluminada."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "OCR extraction failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Falha na leitura OCR do documento."))
        }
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
