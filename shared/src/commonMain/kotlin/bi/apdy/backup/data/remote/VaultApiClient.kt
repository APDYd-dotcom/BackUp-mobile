package bi.apdy.backup.data.remote

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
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

    suspend inline fun <reified T> get(path: String, token: String? = authToken): T {
        return client.get("$baseUrl$path") {
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        }.body()
    }

    suspend inline fun <reified T, reified B> post(path: String, body: B, token: String? = authToken): T {
        return client.post("$baseUrl$path") {
            contentType(ContentType.Application.Json)
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            setBody(body)
        }.body()
    }

    suspend inline fun <reified T, reified B> put(path: String, body: B, token: String? = authToken): T {
        return client.put("$baseUrl$path") {
            contentType(ContentType.Application.Json)
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            setBody(body)
        }.body()
    }

    suspend inline fun <reified T> delete(path: String, token: String? = authToken): T {
        return client.delete("$baseUrl$path") {
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        }.body()
    }
}
