package bi.apdy.backup.viewmodel

import bi.apdy.backup.data.remote.toUserMessage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bi.apdy.backup.data.remote.ApiException
import bi.apdy.backup.data.remote.LoginTwoFactorRequest
import bi.apdy.backup.data.remote.PlanState
import bi.apdy.backup.data.remote.TotpSetup
import bi.apdy.backup.data.remote.User
import bi.apdy.backup.data.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The step of the sign-in flow currently shown, mirroring the web Login page. */
sealed class LoginStep {
    data object Password : LoginStep()
    data object ForgotPassword : LoginStep()
    /** Public sign-up: creates a Super Admin who then signs in and chooses a plan. */
    data object Register : LoginStep()
    data class Setup(
        val challengeToken: String,
        val totpSetup: TotpSetup? = null,
        val emailCodeSent: Boolean = false
    ) : LoginStep()
    data class TwoFactor(
        val challengeToken: String,
        val emailEnabled: Boolean,
        val totpEnabled: Boolean
    ) : LoginStep()
    data class MasterKey(val challengeToken: String, val setupRequired: Boolean) : LoginStep()
    data class WaitingForApproval(
        val approvalId: String,
        val approvalToken: String,
        val userNumber: Int?,
        val totalSeconds: Int,
        val remainingSeconds: Int
    ) : LoginStep()
}

data class LoginUiState(
    val step: LoginStep = LoginStep.Password,
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _session = MutableStateFlow(if (authRepository.isLoggedIn) authRepository.savedUser ?: User() else null)
    /** The signed-in user, or null when signed out. */
    val session: StateFlow<User?> = _session.asStateFlow()

    private val _isImpersonating = MutableStateFlow(authRepository.isImpersonating)
    val isImpersonating: StateFlow<Boolean> = _isImpersonating.asStateFlow()

    /** Plan state of the signed-in organization; null until known (and always null for the Owner). */
    private val _plan = MutableStateFlow<PlanState?>(null)
    val plan: StateFlow<PlanState?> = _plan.asStateFlow()

    private val _login = MutableStateFlow(LoginUiState())
    val login: StateFlow<LoginUiState> = _login.asStateFlow()

    private var approvalJob: Job? = null

    init {
        if (authRepository.isLoggedIn) refreshUser()
    }

    private fun refreshUser() {
        viewModelScope.launch {
            try {
                val response = withContext(Dispatchers.Default) { authRepository.refreshSession() }
                _session.value = response.user
                _plan.value = response.plan
            } catch (e: ApiException) {
                if (e.status == 401 || e.status == 403) expireSession()
            } catch (_: Exception) {
                // Offline: keep the stored user.
            }
        }
    }

    private fun setStep(step: LoginStep, info: String? = null) {
        _login.value = LoginUiState(step = step, info = info)
    }

    private fun setError(message: String?) {
        _login.update { it.copy(loading = false, error = message, info = null) }
    }

    private fun run(defaultError: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _login.update { it.copy(loading = true, error = null, info = null) }
            try {
                block()
                _login.update { it.copy(loading = false) }
            } catch (e: Exception) {
                setError(e.toUserMessage(defaultError))
            }
        }
    }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }

    private fun finishLogin(token: String?, user: User?) {
        if (token.isNullOrBlank() || user == null) {
            setError("The server did not return a session token.")
            return
        }
        authRepository.saveSession(token, user)
        _session.value = user
        _isImpersonating.value = false
        _login.value = LoginUiState()
        _plan.value = null
        refreshUser()
    }

    /** Re-reads the plan, e.g. after the Owner approved a payment. */
    fun refreshPlan() = refreshUser()

    /** Re-reads the signed-in user after a name or email change. */
    fun refreshProfile() = refreshUser()

    /**
     * HTTP 402 from any request. A Super Admin without a plan is sent to billing; Admins and
     * users of a locked organization are signed out with the server's explanation.
     */
    fun onPlanBlocked(error: ApiException) {
        viewModelScope.launch {
            val user = _session.value ?: return@launch
            if (error.code == "PLAN_REQUIRED" && user.isSuperAdmin && !user.isSuperAdminImpersonation) {
                _plan.value = PlanState(active = false)
            } else {
                logout()
                _login.value = LoginUiState(error = error.toUserMessage("Your organization's plan has ended."))
            }
        }
    }

    /** Shows a message on the sign-in page, e.g. after registering. */
    fun showSignInInfo(message: String) {
        _login.value = LoginUiState(info = message)
    }

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            setError("Enter your email address and password.")
            return
        }
        run("Invalid credentials. Please try again.") {
            val res = io { authRepository.startLogin(email, password) }
            if (res.setupRequired) {
                setStep(LoginStep.Setup(res.challengeToken))
            } else {
                setStep(LoginStep.TwoFactor(res.challengeToken, res.emailEnabled, res.totpEnabled))
            }
        }
    }

    // ---- 2FA setup during sign-in ----

    fun startTotpSetup() {
        val step = _login.value.step as? LoginStep.Setup ?: return
        run("Could not start 2FA setup") {
            val setup = io { authRepository.setupTotpWithChallenge(step.challengeToken) }
            setStep(step.copy(totpSetup = setup, emailCodeSent = false))
        }
    }

    fun startEmailSetup() {
        val step = _login.value.step as? LoginStep.Setup ?: return
        run("Could not send verification email") {
            io { authRepository.sendEmailCodeWithChallenge(step.challengeToken, "enable-email") }
            setStep(step.copy(totpSetup = null, emailCodeSent = true), info = "Verification code sent to your email.")
        }
    }

    fun verifySetupCode(code: String) {
        val step = _login.value.step as? LoginStep.Setup ?: return
        run("Invalid code") {
            if (step.totpSetup != null) {
                io { authRepository.verifyTotpWithChallenge(step.challengeToken, code) }
            } else {
                io { authRepository.verifyEmailWithChallenge(step.challengeToken, code, "enable-email") }
            }
            setStep(LoginStep.Password, info = "Two-factor authentication is set up. Sign in again to continue.")
        }
    }

    // ---- 2FA verification ----

    fun sendLoginEmailCode() {
        val step = _login.value.step as? LoginStep.TwoFactor ?: return
        run("Could not send email code") {
            io { authRepository.sendEmailCodeWithChallenge(step.challengeToken, "login") }
            _login.update { it.copy(info = "A code was sent to your email.") }
        }
    }

    fun submitTwoFactor(rawCode: String) {
        val step = _login.value.step as? LoginStep.TwoFactor ?: return
        val code = rawCode.trim()
        if (code.isEmpty()) return
        // Six digits is an email or authenticator code; anything else is a backup code.
        val isOtp = code.length == 6 && code.all { it.isDigit() }
        val request = LoginTwoFactorRequest(
            challengeToken = step.challengeToken,
            emailCode = if (isOtp && step.emailEnabled) code else null,
            totpCode = if (isOtp && step.totpEnabled) code else null,
            backupCode = if (!isOtp) code else null
        )
        run("2FA verification failed") {
            val res = io { authRepository.completeTwoFactor(request) }
            when {
                !res.token.isNullOrBlank() -> finishLogin(res.token, res.user)
                res.requiresMasterKey && !res.masterKeyChallengeToken.isNullOrBlank() ->
                    setStep(LoginStep.MasterKey(res.masterKeyChallengeToken, res.masterKeySetupRequired))
                res.approvalId.isNotBlank() && !res.approvalToken.isNullOrBlank() ->
                    startWaiting(res.approvalId, res.approvalToken, res.userNumber, res.expiresInSeconds)
                else -> setError("Unexpected response from server")
            }
        }
    }

    // ---- Super Admin master key ----

    fun submitMasterKey(masterKey: String, confirmKey: String?) {
        val step = _login.value.step as? LoginStep.MasterKey ?: return
        if (step.setupRequired) {
            if (masterKey.length < 12) return setError("Use at least 12 characters for the master key.")
            if (masterKey != confirmKey) return setError("Master key confirmation does not match.")
        }
        run("Master key verification failed") {
            val res = io { authRepository.completeMasterKey(step.challengeToken, masterKey, step.setupRequired, confirmKey) }
            finishLogin(res.token, res.user)
        }
    }

    // ---- Login approval ----

    private fun startWaiting(approvalId: String, approvalToken: String, userNumber: Int?, expiresIn: Int) {
        val total = expiresIn.coerceAtLeast(1)
        setStep(LoginStep.WaitingForApproval(approvalId, approvalToken, userNumber, total, total))
        approvalJob?.cancel()
        approvalJob = viewModelScope.launch {
            var tick = 0
            while (isActive) {
                delay(1000)
                tick++
                val current = _login.value.step as? LoginStep.WaitingForApproval ?: return@launch
                val remaining = (current.remainingSeconds - 1).coerceAtLeast(0)
                _login.update { it.copy(step = current.copy(remainingSeconds = remaining)) }
                if (tick % 2 != 0) continue
                try {
                    val res = io { authRepository.checkApprovalStatus(approvalId, approvalToken) }
                    when (res.status) {
                        "approved" -> {
                            finishLogin(res.token, res.user)
                            return@launch
                        }
                        "denied", "expired" -> {
                            _login.value = LoginUiState(
                                error = if (res.status == "expired") "Approval request expired" else "Login denied"
                            )
                            return@launch
                        }
                    }
                } catch (_: Exception) {
                    // Keep polling while the approval record remains available.
                }
                if (remaining == 0 && tick > total + 10) {
                    _login.value = LoginUiState(error = "Approval request expired")
                    return@launch
                }
            }
        }
    }

    // ---- Navigation inside the sign-in flow ----

    fun showForgotPassword() = setStep(LoginStep.ForgotPassword)

    fun showRegister() = setStep(LoginStep.Register)

    fun requestPasswordReset(email: String) {
        if (email.isBlank()) return setError("Enter your email address.")
        run("Could not request a password reset") {
            val res = io { authRepository.requestPasswordReset(email) }
            _login.update {
                it.copy(info = res.message.ifBlank { "If that email belongs to an account, a reset link is on its way." })
            }
        }
    }

    fun restartSignIn() {
        approvalJob?.cancel()
        _login.value = LoginUiState()
    }

    fun clearMessages() = _login.update { it.copy(error = null, info = null) }

    // ---- Session ----

    /** Super Admin: open a session as the given Admin. */
    suspend fun impersonate(userId: String): Result<User> = runCatching {
        val user = io { authRepository.impersonate(userId) }
        _session.value = user
        _isImpersonating.value = true
        user
    }

    fun stopImpersonating(onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                _session.value = io { authRepository.stopImpersonating() }
            } catch (e: Exception) {
                onError(e.toUserMessage("Could not return to the Super Admin session"))
                if (!authRepository.isLoggedIn) _session.value = null
            }
            _isImpersonating.value = authRepository.isImpersonating
        }
    }

    /** The server rejected the stored token: sign out and explain why on the sign-in screen. */
    fun onSessionExpired() {
        viewModelScope.launch { expireSession() }
    }

    private fun expireSession() {
        if (_session.value == null) return
        logout()
        _login.value = LoginUiState(error = "Your session has expired. Please sign in again.")
    }

    fun logout() {
        approvalJob?.cancel()
        authRepository.logout()
        _session.value = null
        _plan.value = null
        _isImpersonating.value = false
        _login.value = LoginUiState()
    }
}
