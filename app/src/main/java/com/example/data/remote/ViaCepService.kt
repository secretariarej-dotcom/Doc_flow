package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CepAddressResult(
    val zipCode: String,
    val street: String,
    val neighborhood: String,
    val city: String,
    val state: String
)

object ViaCepService {
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun lookup(rawCep: String): Result<CepAddressResult> = withContext(Dispatchers.IO) {
        val digits = rawCep.filter { it.isDigit() }
        if (digits.length != 8) {
            return@withContext Result.failure(IllegalArgumentException("Informe os 8 dígitos do CEP."))
        }
        try {
            val request = Request.Builder()
                .url("https://viacep.com.br/ws/$digits/json/")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("ViaCEP respondeu HTTP ${response.code}."))
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                if (json.optBoolean("erro", false)) {
                    return@withContext Result.failure(Exception("CEP não encontrado."))
                }
                Result.success(
                    CepAddressResult(
                        zipCode = json.optString("cep", "${digits.substring(0, 5)}-${digits.substring(5)}"),
                        street = json.optString("logradouro", ""),
                        neighborhood = json.optString("bairro", ""),
                        city = json.optString("localidade", ""),
                        state = json.optString("uf", "").uppercase()
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Falha ao consultar CEP."))
        }
    }
}
