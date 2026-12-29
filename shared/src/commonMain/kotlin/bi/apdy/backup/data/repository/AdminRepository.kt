package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.*
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.JsonObject

/** User management (Admin / Super Admin) and the Super Admin security center. */
class AdminRepository(
    private val apiClient: VaultApiClient
) {
    suspend fun getUsers(): List<User> = apiClient.get("/admin/users")

    suspend fun createUser(request: CreateUserRequest): User = apiClient.post("/admin/users", request)

    suspend fun deleteUser(id: String, password: String): MessageResult =
        apiClient.delete("/admin/users/$id", PasswordRequest(password))

    suspend fun updateAdminPassword(id: String, password: String): MessageResult =
        apiClient.put("/admin/users/$id", PasswordRequest(password))

    suspend fun revealAdminPassword(id: String, masterKey: String): String =
        apiClient.post<RevealedPassword, MasterKeyRequest>("/admin/users/$id/reveal-password", MasterKeyRequest(masterKey)).password

    suspend fun getPendingLoginApprovals(): List<PendingLoginApproval> = apiClient.get("/admin/login-approvals/pending")

    suspend fun decideLoginApproval(id: String, selectedNumber: Int?, deny: Boolean) {
        apiClient.post<JsonObject, LoginApprovalDecision>(
            "/auth/login/approval/$id/decision",
            LoginApprovalDecision(selectedNumber, deny)
        )
    }

    suspend fun getNotifications(): List<VaultNotification> = apiClient.get("/admin/notifications")

    suspend fun markNotificationRead(id: String) {
        apiClient.post<JsonObject, Map<String, String>>("/admin/notifications/$id/read", emptyMap())
    }

    suspend fun getAuditLog(action: String?): List<AuditEvent> {
        val query = action?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { "?action=" + it.encodeURLParameter() } ?: ""
        return apiClient.get("/admin/audit$query")
    }
}
