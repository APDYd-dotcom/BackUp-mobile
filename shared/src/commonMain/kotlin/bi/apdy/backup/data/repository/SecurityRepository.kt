package bi.apdy.backup.data.repository

import bi.apdy.backup.data.remote.*
import kotlinx.serialization.json.JsonObject

/** Two-factor settings and the signed-in Admin / Super Admin profile. */
class SecurityRepository(
    private val apiClient: VaultApiClient
) {
    suspend fun getTwoFactorStatus(): TwoFactorStatus = apiClient.get("/2fa/status")

    suspend fun setupTotp(): TotpSetup = apiClient.post("/2fa/totp/setup", emptyMap<String, String>())

    suspend fun verifyTotp(code: String): TotpEnabled = apiClient.post("/2fa/totp/verify", CodeRequest(code))

    suspend fun beginTotpReconfiguration(password: String, code: String): TotpSetup =
        apiClient.post("/2fa/totp/reconfigure", PasswordCodeRequest(password, code))

    suspend fun verifyTotpReconfiguration(code: String): TotpEnabled =
        apiClient.post("/2fa/totp/reconfigure/verify", CodeRequest(code))

    suspend fun removeTotp(password: String, code: String): TwoFactorDisabled =
        apiClient.delete("/2fa/totp", PasswordCodeRequest(password, code))

    suspend fun sendEmailCode(purpose: String = "enable-email"): EmailCodeSent =
        apiClient.post("/2fa/email/send", EmailCodeSendRequest(purpose))

    suspend fun verifyEmailCode(code: String, purpose: String = "enable-email") {
        apiClient.post<JsonObject, EmailCodeVerifyRequest>("/2fa/email/verify", EmailCodeVerifyRequest(code, purpose))
    }

    suspend fun disableTwoFactor(password: String, totpCode: String?): TwoFactorDisabled =
        apiClient.post("/2fa/disable", DisableTwoFactorRequest(password, totpCode?.takeIf { it.isNotBlank() }))

    suspend fun changePassword(currentPassword: String, newPassword: String): MessageResult =
        apiClient.put("/profile/password", ChangePasswordRequest(currentPassword, newPassword))

    suspend fun changeName(name: String): NameChanged =
        apiClient.put("/profile/name", ChangeNameRequest(name))

    suspend fun changeEmail(currentPassword: String, newEmail: String): EmailChanged =
        apiClient.put("/profile/email", ChangeEmailRequest(currentPassword, newEmail))

    suspend fun getMasterKeyStatus(): MasterKeyStatus = apiClient.get("/profile/master-key")

    suspend fun setMasterKey(currentPassword: String, newMasterKey: String, currentMasterKey: String?): MessageResult =
        apiClient.put(
            "/profile/master-key",
            SetMasterKeyRequest(currentPassword, newMasterKey, currentMasterKey?.takeIf { it.isNotBlank() })
        )
}
