package bi.apdy.backup.data.remote

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

/**
 * Thin Ktor wrapper for the Vault REST API (see backend/openapi.yaml).
 *
 * Authenticated requests send `Authorization: Bearer <JWT>`. Request and response bodies are never
 * logged, because they carry passwords, master keys, OTPs and tokens.
 */
class VaultApiClient(
    val baseUrl: String = "https://poweroftheword.bi/vault/api"
) {
    var authToken: String? = null

    /** Called when the server rejects the stored session token, so the app can return to sign-in. */
    var onSessionExpired: (() -> Unit)? = null

    /** Called on HTTP 402: `PLAN_REQUIRED` (Super Admin must choose a plan) or `PLAN_INACTIVE` (team locked). */
    var onPlanBlocked: ((ApiException) -> Unit)? = null

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    val client = HttpClient {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 20_000
            socketTimeoutMillis = 30_000
            requestTimeoutMillis = 45_000
        }
        install(ContentNegotiation) {
            json(json)
        }
        install(Logging) {
            logger = object : Logger {
                override fun log(message: String) {
                    println("VaultAPI: $message")
                }
            }
            level = LogLevel.INFO
            sanitizeHeader { it == HttpHeaders.Authorization || it.startsWith("X-", ignoreCase = true) }
        }
    }

    suspend fun parseError(response: HttpResponse): ApiException {
        val status = response.status.value
        val rawBody = try { response.bodyAsText() } catch (_: Exception) { "" }
        val apiError = try { json.decodeFromString(ApiError.serializer(), rawBody) } catch (_: Exception) { null }
        val text = apiError?.message?.takeIf { it.isNotBlank() }
            ?: apiError?.error?.takeIf { it.isNotBlank() }
            ?: when (status) {
                401 -> "Your session has expired. Please sign in again."
                403 -> "Access forbidden"
                404 -> "Not found"
                423 -> "Account temporarily locked"
                429 -> "Too many attempts. Please wait and try again."
                in 500..599 -> "Server error ($status). Please try again later."
                else -> if (rawBody.contains("<html", ignoreCase = true)) {
                    "Server error ($status): unexpected response."
                } else {
                    rawBody.ifBlank { "HTTP error $status" }
                }
            }
        return ApiException(status, text, apiError?.code)
    }

    fun HttpRequestBuilder.applyHeaders(token: String?, headers: Map<String, String>) {
        token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        headers.forEach { (name, value) -> header(name, value) }
    }

    suspend inline fun <reified T> handle(response: HttpResponse): T {
        if (!response.status.isSuccess()) {
            val error = parseError(response)
            if (error.isSessionExpired && response.request.headers.contains(HttpHeaders.Authorization)) {
                onSessionExpired?.invoke()
            }
            if (error.isPlanBlocked && response.request.headers.contains(HttpHeaders.Authorization)) {
                onPlanBlocked?.invoke(error)
            }
            throw error
        }
        return response.body()
    }

    suspend inline fun <reified T> get(
        path: String,
        token: String? = authToken,
        headers: Map<String, String> = emptyMap()
    ): T = handle(client.get("$baseUrl$path") { applyHeaders(token, headers) })

    suspend inline fun <reified T, reified B> post(
        path: String,
        body: B,
        token: String? = authToken,
        headers: Map<String, String> = emptyMap()
    ): T = handle(postRaw(path, body, token, headers))

    /** POST that returns the raw response, for endpoints whose non-2xx statuses carry a usable body. */
    suspend inline fun <reified B> postRaw(
        path: String,
        body: B,
        token: String? = authToken,
        headers: Map<String, String> = emptyMap()
    ): HttpResponse = client.post("$baseUrl$path") {
        contentType(ContentType.Application.Json)
        applyHeaders(token, headers)
        setBody(body)
    }

    suspend inline fun <reified T, reified B> put(
        path: String,
        body: B,
        token: String? = authToken
    ): T = handle(client.put("$baseUrl$path") {
        contentType(ContentType.Application.Json)
        applyHeaders(token, emptyMap())
        setBody(body)
    })

    suspend inline fun <reified T, reified B> delete(
        path: String,
        body: B,
        token: String? = authToken
    ): T = handle(client.delete("$baseUrl$path") {
        contentType(ContentType.Application.Json)
        applyHeaders(token, emptyMap())
        setBody(body)
    })
}
