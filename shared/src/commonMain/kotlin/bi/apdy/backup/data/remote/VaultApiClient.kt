package bi.apdy.backup.data.remote

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
/**/import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

class VaultApiClient(
    val baseUrl: String = "https://bi.apdy.backup/vault/api"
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
        val text = try {
            val apiError = response.body<ApiError>()
            if (apiError.message.isNotBlank()) apiError.message else apiError.error
        } catch (_: Exception) {
            try {
                response.bodyAsText()
            } catch (_: Exception) {
                "HTTP error ${response.status.value}"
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
