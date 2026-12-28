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
            val list = apiClient.get<List<AccountEntry>>("/accounts")
            println("VaultRepository: Fetched ${list.size} accounts successfully.")
            list
        } catch (e: Exception) {
            println("VaultRepository: Direct list decode failed (${e.message}), trying AccountListWrapper...")
            try {
                val wrapper = apiClient.get<AccountListWrapper>("/accounts")
                val list = wrapper.accounts ?: wrapper.data ?: wrapper.items ?: emptyList()
                println("VaultRepository: Fetched ${list.size} accounts via wrapper successfully.")
                list
            } catch (e2: Exception) {
                println("VaultRepository: Failed to fetch accounts: ${e2.message}")
                throw e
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
