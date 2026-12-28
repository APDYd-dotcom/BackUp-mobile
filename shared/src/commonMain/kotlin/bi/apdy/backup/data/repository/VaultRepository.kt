package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.AccountEntry
import bi.apdy.backup.data.remote.AccountInput
import bi.apdy.backup.data.remote.AccountListWrapper
import bi.apdy.backup.data.remote.VaultApiClient

class VaultRepository(
    private val apiClient: VaultApiClient
) {
    suspend fun getAccounts(): List<AccountEntry> {
        return try {
            apiClient.get<List<AccountEntry>>("/accounts")
        } catch (e: Exception) {
            try {
                val wrapper = apiClient.get<AccountListWrapper>("/accounts")
                wrapper.accounts ?: wrapper.data ?: wrapper.items ?: emptyList()
            } catch (_: Exception) {
                throw e // throw original exception with details
            }
        }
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
