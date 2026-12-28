package bi.apdy.backup.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bi.apdy.backup.data.remote.AccountEntry
import bi.apdy.backup.data.remote.AccountInput
import bi.apdy.backup.data.repository.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class VaultUiState {
    object Loading : VaultUiState()
    data class Success(val accounts: List<AccountEntry>) : VaultUiState()
    data class Error(val message: String) : VaultUiState()
}

class VaultViewModel(
    private val vaultRepository: VaultRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<VaultUiState>(VaultUiState.Loading)
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    private var allAccounts = listOf<AccountEntry>()

    init {
        loadAccounts()
    }

    fun loadAccounts() {
        viewModelScope.launch {
            _uiState.value = VaultUiState.Loading
            try {
                allAccounts = withContext(Dispatchers.Default) {
                    vaultRepository.getAccounts()
                }
                _uiState.value = VaultUiState.Success(allAccounts)
            } catch (e: Exception) {
                _uiState.value = VaultUiState.Error(e.message ?: "Failed to load accounts")
            }
        }
    }

    fun search(query: String) {
        if (query.isBlank()) {
            _uiState.value = VaultUiState.Success(allAccounts)
            return
        }
        val filtered = allAccounts.filter {
            it.platform.contains(query, ignoreCase = true) ||
            (it.username?.contains(query, ignoreCase = true) == true) ||
            (it.clientLabel?.contains(query, ignoreCase = true) == true)
        }
        _uiState.value = VaultUiState.Success(filtered)
    }

    fun addAccount(input: AccountInput, onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.Default) {
                    vaultRepository.addAccount(input)
                }
                loadAccounts()
                onSuccess()
            } catch (e: Exception) {
                _uiState.value = VaultUiState.Error(e.message ?: "Failed to add account")
            }
        }
    }

    fun deleteAccount(id: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.Default) {
                    vaultRepository.deleteAccount(id)
                }
                loadAccounts()
            } catch (e: Exception) {
                _uiState.value = VaultUiState.Error(e.message ?: "Failed to delete account")
            }
        }
    }
}
