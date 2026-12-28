package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.AccountEntry
import bi.apdy.backup.data.remote.VaultApiClient

class VaultRepository(
    private val apiClient: VaultApiClient
) {
    suspend fun getAccounts(): List<AccountEntry> {
        return apiClient.get("/accounts")
    }

    suspend fun addAccount(entry: AccountEntry): AccountEntry {
        return apiClient.post("/accounts", entry)
    }

    suspend fun updateAccount(id: String, entry: AccountEntry): AccountEntry {
        return apiClient.put("/accounts/$id", entry)
    }

    suspend fun deleteAccount(id: String): Map<String, String> {
        return apiClient.delete("/accounts/$id")
    }
}
