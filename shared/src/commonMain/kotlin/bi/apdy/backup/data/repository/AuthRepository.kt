package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.*
import com.russhwolf.settings.Settings

class AuthRepository(
    private val apiClient: VaultApiClient,
    private val settings: Settings = Settings()
) {
    companion object {
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_ROLE = "user_role"
    }

    var savedToken: String?
        get() = settings.getStringOrNull(KEY_AUTH_TOKEN)
        set(value) {
            if (value != null) {
                settings.putString(KEY_AUTH_TOKEN, value)
                apiClient.authToken = value
            } else {
                settings.remove(KEY_AUTH_TOKEN)
                apiClient.authToken = null
            }
        }

    init {
        apiClient.authToken = savedToken
    }

    val isLoggedIn: Boolean
        get() = !savedToken.isNullOrBlank()

    suspend fun startLogin(email: String, password: String): LoginNeedsTwoFactor {
        return apiClient.post("/auth/login", LoginRequest(email, password), token = null)
    }

    suspend fun complete2fa(request: LoginTwoFactorRequest): Any {
        return apiClient.post<kotlinx.serialization.json.JsonObject, LoginTwoFactorRequest>("/auth/login/2fa", request, token = null)
    }

    suspend fun completeMasterKey(challengeToken: String, masterKey: String, isFirstTime: Boolean, confirmKey: String? = null): LoginSuccess {
        return if (isFirstTime) {
            apiClient.post("/auth/login/master-key", FirstMasterKeyLoginRequest(challengeToken, masterKey, confirmKey ?: masterKey), token = null)
        } else {
            apiClient.post("/auth/login/master-key", ExistingMasterKeyLoginRequest(challengeToken, masterKey), token = null)
        }
    }

    suspend fun checkApprovalStatus(approvalId: String, approvalToken: String): LoginApprovalStatusResponse {
        return apiClient.get("/auth/login/approval/$approvalId", token = approvalToken)
    }

    fun logout() {
        savedToken = null
        settings.remove(KEY_USER_EMAIL)
        settings.remove(KEY_USER_ROLE)
    }
}
