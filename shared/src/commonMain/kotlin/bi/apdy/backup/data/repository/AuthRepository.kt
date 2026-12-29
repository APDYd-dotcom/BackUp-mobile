package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.*
import com.russhwolf.settings.Settings
import io.ktor.client.call.*
import io.ktor.http.*

/**
 * Sign-in flow and the stored session (JWT and signed-in user).
 *
 * Login is multi-step: password -> 2FA (or 2FA setup) -> Super Admin master key or login approval.
 */
class AuthRepository(
    private val apiClient: VaultApiClient,
    private val settings: Settings = Settings()
) {
    companion object {
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_USER = "user_json"
        private const val KEY_ORIGINAL_TOKEN = "original_token"
        private const val KEY_ORIGINAL_USER = "original_user_json"
        const val HEADER_2FA_CHALLENGE = "X-2FA-Challenge"
        const val HEADER_APPROVAL_TOKEN = "X-Login-Approval-Token"
    }

    init {
        apiClient.authToken = settings.getStringOrNull(KEY_AUTH_TOKEN)
    }

    val savedToken: String? get() = settings.getStringOrNull(KEY_AUTH_TOKEN)

    val savedUser: User?
        get() = settings.getStringOrNull(KEY_USER)?.let {
            runCatching { apiClient.json.decodeFromString(User.serializer(), it) }.getOrNull()
        }

    val isImpersonating: Boolean get() = settings.getStringOrNull(KEY_ORIGINAL_TOKEN) != null

    val isLoggedIn: Boolean get() = !savedToken.isNullOrBlank()

    fun saveSession(token: String, user: User) {
        settings.putString(KEY_AUTH_TOKEN, token)
        settings.putString(KEY_USER, apiClient.json.encodeToString(User.serializer(), user))
        apiClient.authToken = token
    }

    private fun saveUser(user: User) {
        settings.putString(KEY_USER, apiClient.json.encodeToString(User.serializer(), user))
    }

    // ---- Login ----

    /** POST /auth/login. A 428 with `2FA_SETUP_REQUIRED` is a normal next step, not an error. */
    suspend fun startLogin(email: String, password: String): LoginStartResponse {
        val response = apiClient.postRaw("/auth/login", LoginRequest(email.trim(), password), token = null)
        if (response.status.isSuccess()) return response.body()
        if (response.status.value == 428) {
            val body = runCatching { response.body<LoginStartResponse>() }.getOrNull()
            if (body != null && body.challengeToken.isNotBlank()) return body.copy(setupRequired = true)
        }
        throw apiClient.parseError(response)
    }

    suspend fun completeTwoFactor(request: LoginTwoFactorRequest): LoginTwoFactorResponse =
        apiClient.post("/auth/login/2fa", request, token = null)

    suspend fun completeMasterKey(
        challengeToken: String,
        masterKey: String,
        setupRequired: Boolean,
        confirmKey: String?
    ): LoginSuccess = if (setupRequired) {
        apiClient.post(
            "/auth/login/master-key",
            FirstMasterKeyLoginRequest(challengeToken, masterKey, confirmKey ?: ""),
            token = null
        )
    } else {
        apiClient.post("/auth/login/master-key", ExistingMasterKeyLoginRequest(challengeToken, masterKey), token = null)
    }

    /** Polls a login approval. The approval token goes in a header, never in the URL. */
    suspend fun checkApprovalStatus(approvalId: String, approvalToken: String): LoginApprovalStatusResponse =
        apiClient.get(
            "/auth/login/approval/$approvalId",
            token = null,
            headers = mapOf(HEADER_APPROVAL_TOKEN to approvalToken)
        )

    suspend fun requestPasswordReset(email: String): MessageResult =
        apiClient.post("/auth/forgot-password", EmailRequest(email.trim()), token = null)

    // ---- 2FA setup during sign-in (uses the login challenge instead of a session) ----

    private fun challengeHeaders(challengeToken: String) = mapOf(HEADER_2FA_CHALLENGE to challengeToken)

    suspend fun setupTotpWithChallenge(challengeToken: String): TotpSetup =
        apiClient.post("/2fa/totp/setup", emptyMap<String, String>(), token = null, headers = challengeHeaders(challengeToken))

    suspend fun verifyTotpWithChallenge(challengeToken: String, code: String): TotpEnabled =
        apiClient.post("/2fa/totp/verify", CodeRequest(code), token = null, headers = challengeHeaders(challengeToken))

    suspend fun sendEmailCodeWithChallenge(challengeToken: String, purpose: String): EmailCodeSent =
        apiClient.post("/2fa/email/send", EmailCodeSendRequest(purpose), token = null, headers = challengeHeaders(challengeToken))

    suspend fun verifyEmailWithChallenge(challengeToken: String, code: String, purpose: String) {
        apiClient.post<kotlinx.serialization.json.JsonObject, EmailCodeVerifyRequest>(
            "/2fa/email/verify",
            EmailCodeVerifyRequest(code, purpose),
            token = null,
            headers = challengeHeaders(challengeToken)
        )
    }

    // ---- Session ----

    /** Refreshes the stored user from GET /auth/me, with the organization's plan state. */
    suspend fun refreshSession(): CurrentUserResponse {
        val response: CurrentUserResponse = apiClient.get("/auth/me")
        val user = response.user.copy(
            isSuperAdminImpersonation = response.user.isSuperAdminImpersonation || response.isImpersonating
        )
        saveUser(user)
        return response.copy(user = user)
    }

    suspend fun refreshCurrentUser(): User = refreshSession().user

    /** Super Admin only: switch to a 6-hour session as the given Admin, keeping the original session. */
    suspend fun impersonate(userId: String): User {
        val result: ImpersonationResult = apiClient.post("/admin/users/$userId/impersonate", emptyMap<String, String>())
        val token = result.token ?: throw ApiException(500, "The server did not return an impersonation token")
        val original = savedToken
        val originalUser = settings.getStringOrNull(KEY_USER)
        if (original != null) settings.putString(KEY_ORIGINAL_TOKEN, original)
        if (originalUser != null) settings.putString(KEY_ORIGINAL_USER, originalUser)
        val user = result.user.copy(isSuperAdminImpersonation = true)
        saveSession(token, user)
        return user
    }

    /** Returns to the original Super Admin session. */
    suspend fun stopImpersonating(): User {
        val result = runCatching {
            apiClient.post<StopImpersonationResult, Map<String, String>>("/auth/impersonation/stop", emptyMap())
        }.getOrNull()
        val originalToken = settings.getStringOrNull(KEY_ORIGINAL_TOKEN)
        val originalUser = settings.getStringOrNull(KEY_ORIGINAL_USER)?.let {
            runCatching { apiClient.json.decodeFromString(User.serializer(), it) }.getOrNull()
        }
        settings.remove(KEY_ORIGINAL_TOKEN)
        settings.remove(KEY_ORIGINAL_USER)
        val token = result?.token ?: originalToken
        val user = result?.user ?: originalUser
        if (token == null || user == null) {
            logout()
            throw ApiException(401, "Could not return to the Super Admin session. Please sign in again.")
        }
        saveSession(token, user)
        return user
    }

    fun logout() {
        settings.remove(KEY_AUTH_TOKEN)
        settings.remove(KEY_USER)
        settings.remove(KEY_ORIGINAL_TOKEN)
        settings.remove(KEY_ORIGINAL_USER)
        apiClient.authToken = null
    }
}
