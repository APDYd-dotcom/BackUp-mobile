package bi.apdy.backup.data.remote

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

class VaultApiClient(
    val baseUrl: String = "https://poweroftheword.bi/vault/api"
) {
    var authToken: String? = null

    val client = HttpClient {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                coerceInputValues = true
                prettyPrint = true
            })
        }
        install(Logging) {
            level = LogLevel.INFO
        }
    }

    suspend fun parseError(response: HttpResponse): Exception {
        val status = response.status.value
        val text = try {
            val apiError = response.body<ApiError>()
            if (apiError.message.isNotBlank()) apiError.message else apiError.error
        } catch (_: Exception) {
            when (status) {
                401 -> "Invalid email or password"
                403 -> "Access forbidden"
                404 -> "API endpoint not found ($baseUrl)"
                423 -> "Account temporarily locked"
                in 500..599 -> "Server error ($status). Please try again later."
                else -> {
                    val raw = try { response.bodyAsText() } catch (_: Exception) { "" }
                    if (raw.contains("<html", ignoreCase = true) || raw.contains("<!DOCTYPE", ignoreCase = true)) {
                        "Server error ($status): Bad gateway or HTML response received."
                    } else {
                        raw.ifBlank { "HTTP error $status" }
                    }
                }
            }
        }
        return Exception(text)
    }

    suspend inline fun <reified T> get(path: String, token: String? = authToken): T {
        val response = client.get("$baseUrl$path") {
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        }
        if (!response.status.isSuccess()) {
            throw parseError(response)
        }
        return response.body()
    }

    suspend inline fun <reified T, reified B> post(path: String, body: B, token: String? = authToken): T {
        val response = client.post("$baseUrl$path") {
            contentType(ContentType.Application.Json)
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            setBody(body)
        }
        if (!response.status.isSuccess()) {
            throw parseError(response)
        }
        return response.body()
    }

    suspend inline fun <reified T, reified B> put(path: String, body: B, token: String? = authToken): T {
        val response = client.put("$baseUrl$path") {
            contentType(ContentType.Application.Json)
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            setBody(body)
        }
        if (!response.status.isSuccess()) {
            throw parseError(response)
        }
        return response.body()
    }

    suspend inline fun <reified T> delete(path: String, token: String? = authToken): T {
        val response = client.delete("$baseUrl$path") {
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        }
        if (!response.status.isSuccess()) {
            throw parseError(response)
        }
        return response.body()
    }
}
