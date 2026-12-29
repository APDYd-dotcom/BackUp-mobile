package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64

/** Plans and payments: public sign-up, Super Admin billing and the Owner console. */
class BillingRepository(private val apiClient: VaultApiClient) {

    suspend fun register(name: String, email: String, password: String): RegisterResponse =
        apiClient.post("/auth/register", RegisterRequest(name.trim(), email.trim(), password), token = null)

    // ---- Super Admin ----

    suspend fun status(): BillingStatus = apiClient.get("/billing/status")

    suspend fun submitPayment(request: SubmitPaymentRequest): SubmitPaymentResponse =
        apiClient.post("/billing/payments", request)

    // ---- Owner ----

    suspend fun overview(): OwnerOverview = apiClient.get("/owner/overview")

    suspend fun payments(status: String?): List<PlanPayment> =
        apiClient.get("/owner/payments" + (status?.let { "?status=$it" } ?: ""))

    /** The payment photo as a data URL, ready for [bi.apdy.backup.ui.components.DataUrlImage]. */
    suspend fun paymentProof(id: Int): String {
        val response = apiClient.client.get("${apiClient.baseUrl}/owner/payments/$id/proof") {
            apiClient.authToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        }
        if (!response.status.isSuccess()) throw apiClient.parseError(response)
        val mime = response.contentType()?.withoutParameters()?.toString() ?: "image/jpeg"
        val bytes: ByteArray = response.body()
        return "data:$mime;base64," + Base64.encode(bytes)
    }

    suspend fun approve(id: Int, note: String): ReviewResult =
        apiClient.post("/owner/payments/$id/approve", NoteRequest(note))

    suspend fun reject(id: Int, note: String): ReviewResult =
        apiClient.post("/owner/payments/$id/reject", NoteRequest(note))

    suspend fun superAdmins(): List<SuperAdminSummary> = apiClient.get("/owner/superadmins")

    suspend fun grant(superAdminId: Int, planId: Int, cycle: BillingCycle): JsonObject =
        apiClient.post("/owner/superadmins/$superAdminId/subscription", GrantRequest(planId, cycle.apiValue))

    suspend fun deactivate(superAdminId: Int): JsonObject =
        apiClient.post("/owner/superadmins/$superAdminId/deactivate", emptyMap<String, String>())

    suspend fun ownerPlans(): List<Plan> = apiClient.get("/owner/plans")

    /** Sends limits as explicit JSON nulls for "unlimited" (the client otherwise drops null fields). */
    suspend fun updatePlan(id: Int, update: PlanUpdate): Plan {
        val body = buildJsonObject {
            put("name", update.name)
            put("monthlyPrice", update.monthlyPrice)
            put("yearlyPrice", update.yearlyPrice)
            put("currency", update.currency)
            put("maxAdmins", update.maxAdmins?.let(::JsonPrimitive) ?: JsonNull)
            put("maxUsersPerAdmin", update.maxUsersPerAdmin?.let(::JsonPrimitive) ?: JsonNull)
            put("maxAccountsPerUser", update.maxAccountsPerUser)
            put("isActive", update.isActive)
        }
        return apiClient.put("/owner/plans/$id", body)
    }

    suspend fun ownerNotifications(): List<VaultNotification> = apiClient.get("/owner/notifications")

    suspend fun markOwnerNotificationRead(id: String) {
        apiClient.post<JsonObject, Map<String, String>>("/owner/notifications/$id/read", emptyMap())
    }

    suspend fun paymentSettings(): PaymentSettings = apiClient.get("/owner/settings")

    suspend fun savePaymentSettings(settings: PaymentSettings): PaymentSettings = apiClient.put("/owner/settings", settings)
}
