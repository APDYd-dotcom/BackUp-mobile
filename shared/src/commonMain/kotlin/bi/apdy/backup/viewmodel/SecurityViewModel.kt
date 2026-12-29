package bi.apdy.backup.viewmodel

import bi.apdy.backup.data.remote.toUserMessage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bi.apdy.backup.data.remote.*
import bi.apdy.backup.data.repository.SecurityRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SecurityUiState(
    val loading: Boolean = true,
    val status: TwoFactorStatus = TwoFactorStatus(),
    val masterKeyConfigured: Boolean? = null,
    val error: String? = null
)

/** Two-factor settings (all roles) and profile security (Admin / Super Admin). */
class SecurityViewModel(
    private val repository: SecurityRepository,
    private val isSuperAdmin: Boolean
) : ViewModel() {

    private val _uiState = MutableStateFlow(SecurityUiState())
    val uiState: StateFlow<SecurityUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val status = io { repository.getTwoFactorStatus() }
                val masterKey = if (isSuperAdmin) runCatching { io { repository.getMasterKeyStatus() }.configured }.getOrNull() else null
                _uiState.update { it.copy(loading = false, status = status, masterKeyConfigured = masterKey) }
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.toUserMessage("Could not load security settings")) }
            }
        }
    }

    private fun updateStatus(block: (TwoFactorStatus) -> TwoFactorStatus) =
        _uiState.update { it.copy(status = block(it.status)) }

    suspend fun startTotpSetup(): Result<TotpSetup> = runCatching { io { repository.setupTotp() } }

    suspend fun verifyTotp(code: String, reconfiguring: Boolean): Result<TotpEnabled> = runCatching {
        val result = io { if (reconfiguring) repository.verifyTotpReconfiguration(code) else repository.verifyTotp(code) }
        updateStatus { it.copy(totpEnabled = true) }
        result
    }

    suspend fun beginReconfiguration(password: String, code: String): Result<TotpSetup> =
        runCatching { io { repository.beginTotpReconfiguration(password, code) } }

    suspend fun removeTotp(password: String, code: String): Result<TwoFactorDisabled> = runCatching {
        val result = io { repository.removeTotp(password, code) }
        updateStatus { it.copy(totpEnabled = false, emailEnabled = result.emailEnabled) }
        result
    }

    suspend fun sendEmailCode(): Result<Unit> = runCatching { io { repository.sendEmailCode("enable-email") }; Unit }

    suspend fun verifyEmailCode(code: String): Result<Unit> = runCatching {
        io { repository.verifyEmailCode(code, "enable-email") }
        updateStatus { it.copy(emailEnabled = true) }
    }

    suspend fun disableTwoFactor(password: String, totpCode: String?): Result<Unit> = runCatching {
        val result = io { repository.disableTwoFactor(password, totpCode) }
        updateStatus { it.copy(totpEnabled = false, emailEnabled = result.emailEnabled) }
    }

    suspend fun changePassword(current: String, new: String): Result<String> =
        runCatching { io { repository.changePassword(current, new) }.message.ifBlank { "Password changed" } }

    suspend fun changeName(name: String): Result<String> =
        runCatching { io { repository.changeName(name) }.message.ifBlank { "Name updated" } }

    suspend fun changeEmail(currentPassword: String, newEmail: String): Result<String> =
        runCatching { io { repository.changeEmail(currentPassword, newEmail) }.message.ifBlank { "Email updated" } }

    suspend fun setMasterKey(currentPassword: String, newKey: String, currentKey: String?): Result<String> = runCatching {
        val message = io { repository.setMasterKey(currentPassword, newKey, currentKey) }.message
        _uiState.update { it.copy(masterKeyConfigured = true) }
        message.ifBlank { "Master key saved" }
    }
}
