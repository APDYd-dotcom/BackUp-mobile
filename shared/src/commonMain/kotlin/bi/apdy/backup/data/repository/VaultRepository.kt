package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.*
import kotlinx.serialization.json.JsonObject

/** Vault accounts, credential reveal/copy and the protected-action (approval OTP) flow. */
class VaultRepository(
    private val apiClient: VaultApiClient
) {
    private suspend fun fetchList(path: String): List<AccountEntry> = try {
        apiClient.get<List<AccountEntry>>(path)
    } catch (e: ApiException) {
        throw e
    } catch (e: Exception) {
        // Some deployments wrap the list in an object.
        val wrapper = apiClient.get<AccountListWrapper>(path)
        wrapper.accounts ?: wrapper.data ?: wrapper.items ?: throw e
    }

    /** Accounts visible to the signed-in user, or to a managed user when [ownerId] is set. */
    suspend fun getAccounts(ownerId: String? = null): List<AccountEntry> =
        fetchList(if (ownerId == null) "/accounts" else "/admin/users/$ownerId/accounts")

    suspend fun addAccount(input: AccountInput, ownerId: String? = null): AccountCreated =
        apiClient.post(if (ownerId == null) "/accounts" else "/admin/users/$ownerId/accounts", input)

    suspend fun updateAccount(id: String, update: AccountUpdate): AccountEntry =
        apiClient.put("/accounts/$id", update)

    suspend fun deleteAccount(id: String, password: String, approvalId: Int?): MessageResult =
        apiClient.delete("/accounts/$id", DeleteAccountRequest(password, approvalId))

    /** Super Admin: reveal all secrets ("reveal") or one field ("copy") with the master key. */
    suspend fun revealAccount(id: String, masterKey: String, event: String = "reveal", field: String? = null): AccountSecrets =
        apiClient.post("/accounts/$id/reveal", RevealAccountRequest(masterKey, event, field))

    suspend fun recordCredentialEvent(id: String, event: String) {
        runCatching {
            apiClient.post<JsonObject, CredentialEventRequest>("/accounts/$id/credential-event", CredentialEventRequest(event))
        }
    }

    /** Non-Super Admins: ask a Super Admin to approve an update/delete. Returns the approval id. */
    suspend fun requestApproval(action: String, accountId: String, payload: AccountActionPayload?): ApprovalRequested =
        apiClient.post(
            "/actions/request",
            ProtectedActionRequest(
                action = action,
                resourceType = "account",
                resourceId = accountId.toIntOrNull() ?: 0,
                payload = payload
            )
        )

    suspend fun verifyApproval(approvalId: Int, otp: String) {
        apiClient.post<JsonObject, OtpRequest>("/actions/$approvalId/verify", OtpRequest(otp))
    }
}
