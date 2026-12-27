package com.example.data.remote

import android.content.Context
import android.os.SystemClock
import com.example.core.validateSafeHttpUrl
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.ExternalDbConfig
import com.example.data.model.RegistrationForm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ExternalSyncResult(
    val success: Boolean,
    val statusCode: Int,
    val latencyMs: Long,
    val message: String,
    val syncedCount: Int = 0
)

data class ExternalPullResult(
    val clients: List<ClientRecord>,
    val statusCode: Int,
    val latencyMs: Long,
    val message: String
)

class ExternalDbSyncService(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "docflow_external_secrets",
        Context.MODE_PRIVATE
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // API keys stay strictly on device private storage, never uploaded to Firestore rules/docs.
    fun saveApiKey(integrationId: String, apiKey: String) {
        prefs.edit().putString("key_$integrationId", apiKey.trim()).apply()
    }

    fun getApiKey(integrationId: String): String {
        return prefs.getString("key_$integrationId", "").orEmpty()
    }

    fun clearApiKey(integrationId: String) {
        prefs.edit().remove("key_$integrationId").apply()
    }

    private fun joinUrl(base: String, endpoint: String): String {
        val cleanBase = base.trim().trimEnd('/')
        val cleanPath = endpoint.trim().let { if (it.startsWith("/")) it else "/$it" }
        return if (cleanPath == "/") cleanBase else "$cleanBase$cleanPath"
    }

    private fun Request.Builder.applyAuth(config: ExternalDbConfig, apiKey: String): Request.Builder {
        if (apiKey.isBlank()) return this
        when (config.providerType) {
            "SUPABASE" -> {
                header("apikey", apiKey)
                header("Authorization", "Bearer $apiKey")
                header("Prefer", "return=representation")
            }
            else -> {
                val headerName = config.authHeaderName.ifBlank { "Authorization" }
                val value = if (headerName.equals("Authorization", ignoreCase = true) && !apiKey.startsWith("Bearer ", ignoreCase = true)) {
                    "Bearer $apiKey"
                } else {
                    apiKey
                }
                header(headerName, value)
            }
        }
        return this
    }

    suspend fun testConnection(config: ExternalDbConfig, apiKeyOverride: String? = null): ExternalSyncResult =
        withContext(Dispatchers.IO) {
            val url = joinUrl(config.baseUrl, config.clientsEndpoint)
            if (!validateSafeHttpUrl(url)) {
                return@withContext ExternalSyncResult(
                    success = false,
                    statusCode = 0,
                    latencyMs = 0L,
                    message = "URL inválida. Informe um endereço http:// ou https:// válido."
                )
            }
            val apiKey = apiKeyOverride ?: getApiKey(config.id)
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .applyAuth(config, apiKey)
                .build()

            val start = SystemClock.elapsedRealtime()
            try {
                client.newCall(request).execute().use { response ->
                    val latency = SystemClock.elapsedRealtime() - start
                    if (response.isSuccessful) {
                        ExternalSyncResult(
                            success = true,
                            statusCode = response.code,
                            latencyMs = latency,
                            message = "Conexão estabelecida (${response.code}) em ${latency} ms."
                        )
                    } else {
                        ExternalSyncResult(
                            success = false,
                            statusCode = response.code,
                            latencyMs = latency,
                            message = "Servidor respondeu HTTP ${response.code}: ${response.message}"
                        )
                    }
                }
            } catch (e: Exception) {
                val latency = SystemClock.elapsedRealtime() - start
                ExternalSyncResult(
                    success = false,
                    statusCode = 0,
                    latencyMs = latency,
                    message = "Erro de conexão: ${e.localizedMessage ?: "Falha de rede"}"
                )
            }
        }

    suspend fun pushAllData(
        config: ExternalDbConfig,
        clients: List<ClientRecord>,
        proposals: List<CommercialProposal>,
        forms: List<RegistrationForm>,
        apiKeyOverride: String? = null
    ): ExternalSyncResult = withContext(Dispatchers.IO) {
        val apiKey = apiKeyOverride ?: getApiKey(config.id)
        if (!validateSafeHttpUrl(config.baseUrl)) {
            return@withContext ExternalSyncResult(
                success = false,
                statusCode = 0,
                latencyMs = 0L,
                message = "Configure uma URL base http(s) válida antes de sincronizar."
            )
        }

        val start = SystemClock.elapsedRealtime()
        try {
            if (config.providerType == "WEBHOOK") {
                val payload = buildExportJson(clients, proposals, forms)
                val targetUrl = joinUrl(config.baseUrl, config.clientsEndpoint)
                val req = Request.Builder()
                    .url(targetUrl)
                    .post(payload.toRequestBody(jsonMediaType))
                    .applyAuth(config, apiKey)
                    .build()
                client.newCall(req).execute().use { res ->
                    val latency = SystemClock.elapsedRealtime() - start
                    val total = clients.size + proposals.size + forms.size
                    return@withContext ExternalSyncResult(
                        success = res.isSuccessful,
                        statusCode = res.code,
                        latencyMs = latency,
                        message = if (res.isSuccessful) {
                            "Pacote enviado via Webhook ($total registros) • HTTP ${res.code}"
                        } else {
                            "Webhook retornou HTTP ${res.code}: ${res.message}"
                        },
                        syncedCount = if (res.isSuccessful) total else 0
                    )
                }
            }

            // REST API / Supabase / Firebase REST batch POST
            var pushedCount = 0
            val errors = mutableListOf<String>()

            if (clients.isNotEmpty()) {
                val clientsArray = JSONArray().apply { clients.forEach { put(clientToJson(it)) } }
                val res = postJson(joinUrl(config.baseUrl, config.clientsEndpoint), clientsArray.toString(), config, apiKey)
                if (res.isSuccessful) pushedCount += clients.size else errors.add("Clientes HTTP ${res.code}")
            }
            if (proposals.isNotEmpty()) {
                val propsArray = JSONArray().apply { proposals.forEach { put(proposalToJson(it)) } }
                val res = postJson(joinUrl(config.baseUrl, config.proposalsEndpoint), propsArray.toString(), config, apiKey)
                if (res.isSuccessful) pushedCount += proposals.size else errors.add("Propostas HTTP ${res.code}")
            }
            if (forms.isNotEmpty()) {
                val formsArray = JSONArray().apply { forms.forEach { put(formToJson(it)) } }
                val res = postJson(joinUrl(config.baseUrl, config.formsEndpoint), formsArray.toString(), config, apiKey)
                if (res.isSuccessful) pushedCount += forms.size else errors.add("Fichas HTTP ${res.code}")
            }

            val latency = SystemClock.elapsedRealtime() - start
            if (errors.isEmpty()) {
                ExternalSyncResult(
                    success = true,
                    statusCode = 200,
                    latencyMs = latency,
                    message = "$pushedCount registros sincronizados com sucesso em ${latency} ms.",
                    syncedCount = pushedCount
                )
            } else {
                ExternalSyncResult(
                    success = false,
                    statusCode = 0,
                    latencyMs = latency,
                    message = "Envio parcial ($pushedCount ok). Erros: ${errors.joinToString(", ")}",
                    syncedCount = pushedCount
                )
            }
        } catch (e: Exception) {
            val latency = SystemClock.elapsedRealtime() - start
            ExternalSyncResult(
                success = false,
                statusCode = 0,
                latencyMs = latency,
                message = "Falha na sincronização: ${e.localizedMessage ?: "Erro de rede"}"
            )
        }
    }

    private fun postJson(url: String, body: String, config: ExternalDbConfig, apiKey: String): SimpleHttpResult {
        val req = Request.Builder()
            .url(url)
            .post(body.toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .applyAuth(config, apiKey)
            .build()
        return client.newCall(req).execute().use { res ->
            SimpleHttpResult(res.isSuccessful, res.code)
        }
    }

    private data class SimpleHttpResult(val isSuccessful: Boolean, val code: Int)

    suspend fun pullClients(config: ExternalDbConfig, apiKeyOverride: String? = null): Result<ExternalPullResult> =
        withContext(Dispatchers.IO) {
            val url = joinUrl(config.baseUrl, config.clientsEndpoint)
            if (!validateSafeHttpUrl(url)) {
                return@withContext Result.failure(IllegalArgumentException("URL de clientes inválida."))
            }
            val apiKey = apiKeyOverride ?: getApiKey(config.id)
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .applyAuth(config, apiKey)
                .build()

            val start = SystemClock.elapsedRealtime()
            try {
                client.newCall(request).execute().use { response ->
                    val latency = SystemClock.elapsedRealtime() - start
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            Exception("Servidor retornou HTTP ${response.code}: ${response.message}")
                        )
                    }
                    val raw = response.body?.string().orEmpty().trim()
                    val parsed = parseFlexibleClientsJson(raw)
                    Result.success(
                        ExternalPullResult(
                            clients = parsed,
                            statusCode = response.code,
                            latencyMs = latency,
                            message = "${parsed.size} cliente(s) recebido(s) do banco externo (${latency} ms)."
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(Exception("Erro ao importar clientes: ${e.localizedMessage ?: "Falha de rede"}"))
            }
        }

    fun parseFlexibleClientsJson(raw: String): List<ClientRecord> {
        if (raw.isBlank()) return emptyList()
        val array = when {
            raw.startsWith("[") -> JSONArray(raw)
            raw.startsWith("{") -> {
                val obj = JSONObject(raw)
                when {
                    obj.has("data") && obj.optJSONArray("data") != null -> obj.getJSONArray("data")
                    obj.has("clients") && obj.optJSONArray("clients") != null -> obj.getJSONArray("clients")
                    obj.has("clientes") && obj.optJSONArray("clientes") != null -> obj.getJSONArray("clientes")
                    else -> {
                        val collected = JSONArray()
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val child = obj.optJSONObject(key)
                            if (child != null) {
                                if (!child.has("externalId")) child.put("externalId", key)
                                collected.put(child)
                            }
                        }
                        if (collected.length() > 0) collected else JSONArray().put(obj)
                    }
                }
            }
            else -> return emptyList()
        }

        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.firstNonBlank("name", "nome", "razao_social", "fullName", "company")
                if (name.isBlank()) continue
                val doc = obj.firstNonBlank("documentNumber", "document", "cpf", "cnpj", "cpf_cnpj")
                val typeRaw = obj.firstNonBlank("personType", "tipo", "type").uppercase()
                val personType = when {
                    typeRaw.contains("PJ") || doc.replace(Regex("[^0-9]"), "").length > 11 -> "PJ"
                    else -> "PF"
                }
                add(
                    ClientRecord(
                        personType = personType,
                        name = name.take(160),
                        tradeName = obj.firstNonBlank("tradeName", "nome_fantasia").take(160),
                        documentNumber = doc.take(32),
                        rgOrStateReg = obj.firstNonBlank("rgOrStateReg", "rg", "ie", "inscricao_estadual").take(40),
                        email = obj.firstNonBlank("email", "e_mail").take(160),
                        phone = obj.firstNonBlank("phone", "telefone", "celular", "whatsapp").take(40),
                        street = obj.firstNonBlank("street", "logradouro", "endereco", "address").take(200),
                        number = obj.firstNonBlank("number", "numero").take(30),
                        complement = obj.firstNonBlank("complement", "complemento").take(100),
                        neighborhood = obj.firstNonBlank("neighborhood", "bairro").take(100),
                        city = obj.firstNonBlank("city", "cidade").take(100),
                        state = obj.firstNonBlank("state", "uf", "estado").take(40),
                        zipCode = obj.firstNonBlank("zipCode", "cep").take(20),
                        notes = obj.firstNonBlank("notes", "observacoes").take(2000),
                        source = "EXTERNAL_DB",
                        externalId = obj.firstNonBlank("externalId", "id", "uuid").take(128),
                        syncStatus = "SYNCED"
                    )
                )
            }
        }
    }

    private fun JSONObject.firstNonBlank(vararg keys: String): String {
        for (key in keys) {
            if (!isNull(key)) {
                val value = optString(key, "").trim()
                if (value.isNotBlank()) return value
            }
        }
        return ""
    }

    fun buildExportJson(
        clients: List<ClientRecord>,
        proposals: List<CommercialProposal>,
        forms: List<RegistrationForm>
    ): String {
        return JSONObject().apply {
            put("app", "DocFlow")
            put("version", "1.0")
            put("exportedAt", System.currentTimeMillis())
            put("clients", JSONArray().apply { clients.forEach { put(clientToJson(it)) } })
            put("proposals", JSONArray().apply { proposals.forEach { put(proposalToJson(it)) } })
            put("registrationForms", JSONArray().apply { forms.forEach { put(formToJson(it)) } })
        }.toString(2)
    }

    private fun clientToJson(c: ClientRecord) = JSONObject().apply {
        put("id", c.id)
        put("personType", c.personType)
        put("name", c.name)
        put("tradeName", c.tradeName)
        put("documentNumber", c.documentNumber)
        put("rgOrStateReg", c.rgOrStateReg)
        put("email", c.email)
        put("phone", c.phone)
        put("street", c.street)
        put("number", c.number)
        put("complement", c.complement)
        put("neighborhood", c.neighborhood)
        put("city", c.city)
        put("state", c.state)
        put("zipCode", c.zipCode)
        put("notes", c.notes)
        put("source", c.source)
    }

    private fun proposalToJson(p: CommercialProposal) = JSONObject().apply {
        put("id", p.id)
        put("proposalNumber", p.proposalNumber)
        put("proposalDate", p.proposalDate)
        put("enterprise", p.enterprise)
        put("unit", p.unit)
        put("towerBlock", p.towerBlock)
        put("broker1", p.broker1)
        put("manager1", p.manager1)
        put("broker2", p.broker2)
        put("teamDirector", p.teamDirector)
        put("clientId", p.clientId)
        put("clientName", p.clientName)
        put("clientDocument", p.clientDocument)
        put("proponent1", JSONObject(p.proponent1.toMap()))
        if (p.proponent2.hasAnyData()) put("proponent2", JSONObject(p.proponent2.toMap()))
        put("title", p.title)
        put("description", p.description)
        put("items", JSONArray().apply {
            p.items.forEach { item ->
                put(JSONObject().apply {
                    put("description", item.description)
                    put("quantity", item.quantity)
                    put("unitPrice", item.unitPrice)
                    put("dueDate", item.dueDate)
                    put("total", item.lineTotal())
                })
            }
        })
        put("subtotal", p.subtotal)
        put("discount", p.discount)
        put("totalValue", p.totalValue)
        put("paymentTerms", p.paymentTerms)
        put("validityDays", p.validityDays)
        put("status", p.status)
        put("notes", p.notes)
    }

    private fun formToJson(f: RegistrationForm) = JSONObject().apply {
        put("id", f.id)
        put("personType", f.personType)
        put("clientId", f.clientId)
        put("howFoundEnterprise", f.howFoundEnterprise)
        put("purchaseGoal", f.purchaseGoal)
        put("purchaseGoalOther", f.purchaseGoalOther)
        put("attachedDocs", JSONArray(f.attachedDocs))
        put("enterprise", f.enterprise)
        put("tower", f.tower)
        put("unit", f.unit)
        put("salesCompany", f.salesCompany)
        put("brokerName", f.brokerName)
        put("brokerPhone", f.brokerPhone)
        put("managerName", f.managerName)
        put("managerPhone", f.managerPhone)
        put("fullNameOrCompany", f.fullNameOrCompany)
        put("cpfOrCnpj", f.cpfOrCnpj)
        put("buyer1", JSONObject(f.buyer1.toMap()))
        if (f.buyer2.hasAnyData()) put("buyer2", JSONObject(f.buyer2.toMap()))
        if (f.attorney.hasAnyData()) put("attorney", JSONObject(f.attorney.toMap()))
        put("observations", f.observations)
        put("signatureDateText", f.signatureDateText)
        put("status", f.status)
    }
}
