package bi.apdy.backup.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bi.apdy.backup.data.remote.LoginTwoFactorRequest
import bi.apdy.backup.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class AuthUiState {
    object Idle : AuthUiState()
    object Loading : AuthUiState()
    data class NeedsTwoFactor(val challengeToken: String, val setupRequired: Boolean) : AuthUiState()
    data class NeedsMasterKey(val challengeToken: String, val setupRequired: Boolean) : AuthUiState()
    data class WaitingForApproval(val approvalId: String, val approvalToken: String) : AuthUiState()
    object LoggedIn : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(
        if (authRepository.isLoggedIn) AuthUiState.LoggedIn else AuthUiState.Idle
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var currentChallengeToken: String? = null

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val res = authRepository.startLogin(email, password)
                currentChallengeToken = res.challengeToken
                _uiState.value = AuthUiState.NeedsTwoFactor(res.challengeToken, res.setupRequired)
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Login failed")
            }
        }
    }

    fun submitTwoFactor(emailCode: String?, totpCode: String?, backupCode: String?) {
        val token = currentChallengeToken ?: return
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val req = LoginTwoFactorRequest(
                    challengeToken = token,
                    emailCode = emailCode?.takeIf { it.isNotBlank() },
                    totpCode = totpCode?.takeIf { it.isNotBlank() },
                    backupCode = backupCode?.takeIf { it.isNotBlank() }
                )
                // We parse response as JsonObject or handle based on fields
                // For safety, let's execute the raw json post or handle in repository
                val jsonRes: kotlinx.serialization.json.JsonObject = authRepository.complete2fa(req) as kotlinx.serialization.json.JsonObject
                
                val masterKeyToken = jsonRes["masterKeyChallengeToken"]?.toString()?.trim('"')
                val approvalId = jsonRes["approvalId"]?.toString()?.trim('"')
                val approvalToken = jsonRes["approvalToken"]?.toString()?.trim('"')
                val jwtToken = jsonRes["token"]?.toString()?.trim('"')

                if (!jwtToken.isNullOrBlank()) {
                    authRepository.savedToken = jwtToken
                    _uiState.value = AuthUiState.LoggedIn
                } else if (!masterKeyToken.isNullOrBlank()) {
                    val setupReq = jsonRes["masterKeySetupRequired"]?.toString()?.toBoolean() ?: false
                    currentChallengeToken = masterKeyToken
                    _uiState.value = AuthUiState.NeedsMasterKey(masterKeyToken, setupReq)
                } else if (!approvalId.isNullOrBlank() && !approvalToken.isNullOrBlank()) {
                    _uiState.value = AuthUiState.WaitingForApproval(approvalId, approvalToken)
                } else {
                    _uiState.value = AuthUiState.Error("Unexpected response from server")
                }
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "2FA verification failed")
            }
        }
    }

    fun submitMasterKey(masterKey: String, isFirstTime: Boolean, confirmKey: String? = null) {
        val token = currentChallengeToken ?: return
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val res = authRepository.completeMasterKey(token, masterKey, isFirstTime, confirmKey)
                authRepository.savedToken = res.token
                _uiState.value = AuthUiState.LoggedIn
            } catch (e: Exception) {
                _uiState.value = AuthUiState.Error(e.message ?: "Master key verification failed")
            }
        }
    }

    fun logout() {
        authRepository.logout()
        _uiState.value = AuthUiState.Idle
    }
}
