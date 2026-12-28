package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.AccountEntry
import bi.apdy.backup.data.remote.AccountInput
import bi.apdy.backup.data.remote.VaultApiClient

class VaultRepository(
    private val apiClient: VaultApiClient
) {
    suspend fun getAccounts(): List<AccountEntry> {
        return apiClient.get("/accounts")
    }

    suspend fun addAccount(input: AccountInput): Any {
        return apiClient.post<kotlinx.serialization.json.JsonObject, AccountInput>("/accounts", input)
    }

    suspend fun updateAccount(id: String, input: AccountInput): Any {
        return apiClient.put<kotlinx.serialization.json.JsonObject, AccountInput>("/accounts/$id", input)
    }

    suspend fun deleteAccount(id: String): Map<String, String> {
        return apiClient.delete("/accounts/$id")
    }
}
