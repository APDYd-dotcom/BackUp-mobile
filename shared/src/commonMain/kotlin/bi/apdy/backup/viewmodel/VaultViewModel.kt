package bi.apdy.backup.viewmodel

import bi.apdy.backup.data.remote.toUserMessage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bi.apdy.backup.data.remote.*
import bi.apdy.backup.data.repository.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VaultUiState(
    val loading: Boolean = true,
    val accounts: List<AccountEntry> = emptyList(),
    val query: String = "",
    val error: String? = null
) {
    val filtered: List<AccountEntry>
        get() = if (query.isBlank()) accounts else accounts.filter {
            it.platform.contains(query, ignoreCase = true) ||
                it.username?.contains(query, ignoreCase = true) == true ||
                it.clientName?.contains(query, ignoreCase = true) == true
        }
}

/** The form fields shared by the add and edit screens. */
data class AccountForm(
    val platform: String = "",
    val username: String = "",
    val password: String = "",
    val clientName: String = "",
    val backupCodes: String = "",
    val notes: String = ""
) {
    val isValid: Boolean get() = platform.isNotBlank() && username.isNotBlank() && password.isNotBlank()

    fun toInput() = AccountInput(
        platform = platform.trim(),
        username = username.trim(),
        password = password,
        notes = notes,
        clientName = clientName.trim(),
        backupCodes = backupCodes
    )

    fun toPayload() = AccountActionPayload(platform.trim(), username.trim(), password, notes, clientName.trim(), backupCodes)

    fun toUpdate(approvalId: Int?, masterKey: String?) = AccountUpdate(
        platform = platform.trim(),
        username = username.trim(),
        password = password,
        notes = notes,
        clientName = clientName.trim(),
        backupCodes = backupCodes,
        approvalId = approvalId,
        masterKey = masterKey
    )

    companion object {
        fun from(account: AccountEntry, secrets: AccountSecrets? = null) = AccountForm(
            platform = account.platform,
            username = secrets?.username ?: account.username.orEmpty(),
            password = secrets?.password ?: account.password.orEmpty(),
            clientName = account.clientName.orEmpty(),
            backupCodes = secrets?.backupCodes ?: account.backupCodes.orEmpty(),
            notes = secrets?.notes ?: account.notes.orEmpty()
        )
    }
}

/**
 * Accounts of the signed-in user, or of a managed client when [ownerId] is set (Admin view).
 * Actions return [Result] so the account card can drive its own dialogs.
 */
class VaultViewModel(
    private val vaultRepository: VaultRepository,
    private val ownerId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    init {
        loadAccounts()
    }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }

    fun loadAccounts() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val accounts = io { vaultRepository.getAccounts(ownerId) }
                _uiState.update { it.copy(loading = false, accounts = accounts) }
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.toUserMessage("Could not load your vault.")) }
            }
        }
    }

    fun search(query: String) = _uiState.update { it.copy(query = query) }

    suspend fun addAccount(form: AccountForm): Result<AccountCreated> = runCatching {
        val created = io { vaultRepository.addAccount(form.toInput(), ownerId) }
        loadAccounts()
        created
    }

    /** Super Admin sessions send the master key; everyone else sends a verified approval id. */
    suspend fun updateAccount(account: AccountEntry, form: AccountForm, approvalId: Int?, masterKey: String?): Result<Unit> =
        runCatching {
            val updated = io { vaultRepository.updateAccount(account.id, form.toUpdate(approvalId, masterKey)) }
            _uiState.update { state ->
                state.copy(accounts = state.accounts.map { if (it.id == account.id) mergeUpdate(it, updated, form) else it })
            }
        }

    private fun mergeUpdate(old: AccountEntry, updated: AccountEntry, form: AccountForm): AccountEntry =
        if (updated.id == old.id && updated.platform.isNotBlank() && updated.platform != "Unknown") updated
        else old.copy(platform = form.platform, clientName = form.clientName)

    suspend fun deleteAccount(account: AccountEntry, password: String, approvalId: Int?): Result<Unit> = runCatching {
        io { vaultRepository.deleteAccount(account.id, password, approvalId) }
        _uiState.update { state -> state.copy(accounts = state.accounts.filterNot { it.id == account.id }) }
    }

    suspend fun requestApproval(action: String, account: AccountEntry, form: AccountForm?): Result<ApprovalRequested> =
        runCatching { io { vaultRepository.requestApproval(action, account.id, form?.toPayload()) } }

    suspend fun verifyApproval(approvalId: Int, otp: String): Result<Unit> =
        runCatching { io { vaultRepository.verifyApproval(approvalId, otp) } }

    suspend fun reveal(account: AccountEntry, masterKey: String): Result<AccountSecrets> =
        runCatching { io { vaultRepository.revealAccount(account.id, masterKey, "reveal") } }

    suspend fun copyField(account: AccountEntry, masterKey: String, field: String): Result<String> =
        runCatching { io { vaultRepository.revealAccount(account.id, masterKey, "copy", field) }.value.orEmpty() }

    fun recordEvent(account: AccountEntry, event: String) {
        viewModelScope.launch { io { vaultRepository.recordCredentialEvent(account.id, event) } }
    }
}
