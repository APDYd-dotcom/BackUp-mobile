package bi.apdy.backup.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class LoginNeedsTwoFactor(
    val requires2fa: Boolean = true,
    val challengeToken: String,
    val setupRequired: Boolean = false
)

@Serializable
data class LoginTwoFactorRequest(
    val challengeToken: String,
    val emailCode: String? = null,
    val totpCode: String? = null,
    val backupCode: String? = null
)

@Serializable
data class SuperAdminMasterKeyChallenge(
    val masterKeyChallengeToken: String,
    val masterKeySetupRequired: Boolean
)

@Serializable
data class ExistingMasterKeyLoginRequest(
    val masterKeyChallengeToken: String,
    val masterKey: String
)

@Serializable
data class FirstMasterKeyLoginRequest(
    val masterKeyChallengeToken: String,
    val masterKey: String,
    val confirmMasterKey: String
)

@Serializable
data class LoginApprovalChallenge(
    val approvalToken: String,
    val approvalId: String,
    val status: String = "pending"
)

@Serializable
data class LoginApprovalStatusResponse(
    val status: String,
    val token: String? = null,
    val user: User? = null
)

@Serializable
data class LoginSuccess(
    val token: String,
    val user: User
)

@Serializable
data class User(
    val id: String,
    val email: String,
    val name: String,
    val role: String // user, admin, superadmin
)

@Serializable
data class AccountEntry(
    val id: String,
    val platform: String,
    val username: String,
    val password: String? = null,
    val clientLabel: String? = null,
    val backupCodes: List<String>? = null,
    val notes: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

@Serializable
data class ApiError(
    val error: String,
    val message: String
)
