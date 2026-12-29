package bi.apdy.backup.data.remote

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonPrimitive

/** Accepts ids sent as JSON numbers or strings and keeps them as strings. */
object LenientStringIdSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LenientStringId", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }
    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return ""
        return element.jsonPrimitive.content
    }
}

// ---------- Errors ----------

@Serializable
data class ApiError(
    val message: String = "",
    val error: String? = null,
    val code: String? = null,
    val retryAfterSeconds: Int? = null,
    val attemptsRemaining: Int? = null,
    val smtpConfigured: Boolean? = null
)

class ApiException(
    val status: Int,
    override val message: String,
    val code: String? = null
) : Exception(message) {
    /** The organization has no active plan (HTTP 402). */
    val isPlanBlocked: Boolean get() = status == 402

    /** The auth middleware rejected the bearer token itself (expired, revoked or missing). */
    val isSessionExpired: Boolean
        get() = (status == 401 || status == 403) && message.trim().lowercase() in sessionExpiredMessages

    private companion object {
        val sessionExpiredMessages = setOf(
            "unauthorized", "invalid token", "access denied", "invalid session",
            "a signed-in session is required", "authentication required", "jwt expired", "token expired"
        )
    }
}

@Serializable
data class MessageResult(val message: String = "")

// ---------- Users ----------

@Serializable
data class User(
    @Serializable(with = LenientStringIdSerializer::class)
    val id: String = "0",
    val email: String = "",
    val name: String = "",
    val role: String = "user",
    val isSuperAdminImpersonation: Boolean = false,
    val hasStoredPassword: Boolean = false
) {
    val isAdmin: Boolean get() = role == "admin" || role == "superadmin"
    val isSuperAdmin: Boolean get() = role == "superadmin"
    /** The platform Owner who manages every Super Admin's plan. */
    val isOwner: Boolean get() = role == "owner"
    /** Roles that sign in with a master key and can manage it in Profile. */
    val hasMasterKey: Boolean get() = isSuperAdmin || isOwner
    /** Sessions whose account secrets are locked behind the Super Admin master key. */
    val isMasterKeySession: Boolean get() = isSuperAdmin || isSuperAdminImpersonation
    val initial: String get() = name.trim().firstOrNull()?.uppercase() ?: "?"
}

@Serializable
data class CurrentUserResponse(
    val user: User,
    val isImpersonating: Boolean = false,
    val plan: PlanState? = null
)

/** Organization plan state from GET /auth/me (null for the Owner). */
@Serializable
data class PlanState(
    val active: Boolean = true,
    val name: String? = null,
    val expiresAt: String? = null
)

// ---------- Login flow ----------

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

/** Response of POST /auth/login (HTTP 200, or 428 when 2FA setup is required). */
@Serializable
data class LoginStartResponse(
    val requires2fa: Boolean = true,
    val setupRequired: Boolean = false,
    val emailEnabled: Boolean = false,
    val totpEnabled: Boolean = false,
    val challengeToken: String = "",
    val code: String? = null,
    val message: String? = null,
    val user: User? = null
)

@Serializable
data class LoginTwoFactorRequest(
    val challengeToken: String,
    val emailCode: String? = null,
    val totpCode: String? = null,
    val backupCode: String? = null
)

/** Response of POST /auth/login/2fa: either a master-key challenge or an approval challenge. */
@Serializable
data class LoginTwoFactorResponse(
    val requiresMasterKey: Boolean = false,
    val masterKeySetupRequired: Boolean = false,
    val masterKeyChallengeToken: String? = null,
    @Serializable(with = LenientStringIdSerializer::class)
    val approvalId: String = "",
    val approvalToken: String? = null,
    val userNumber: Int? = null,
    val expiresInSeconds: Int = 180,
    val token: String? = null,
    val user: User? = null
)

@Serializable
data class ExistingMasterKeyLoginRequest(
    val challengeToken: String,
    val masterKey: String
)

@Serializable
data class FirstMasterKeyLoginRequest(
    val challengeToken: String,
    val newMasterKey: String,
    val confirmMasterKey: String
)

@Serializable
data class LoginSuccess(
    val token: String? = null,
    val user: User
)

@Serializable
data class LoginApprovalStatusResponse(
    val status: String,
    val token: String? = null,
    val user: User? = null
)

@Serializable
data class EmailRequest(val email: String)

// ---------- Accounts ----------

@Serializable
data class AccountEntry(
    @Serializable(with = LenientStringIdSerializer::class)
    val id: String = "0",
    val platform: String = "Unknown",
    val username: String? = null,
    val password: String? = null,
    @SerialName("client_name")
    val clientName: String? = null,
    @SerialName("backup_codes")
    val backupCodes: String? = null,
    val notes: String? = null
)

@Serializable
data class AccountListWrapper(
    val accounts: List<AccountEntry>? = null,
    val data: List<AccountEntry>? = null,
    val items: List<AccountEntry>? = null
)

@Serializable
data class AccountInput(
    val platform: String,
    val username: String,
    val password: String,
    val notes: String? = null,
    @SerialName("client_name")
    val clientName: String? = null,
    @SerialName("backup_codes")
    val backupCodes: String? = null
)

@Serializable
data class AccountUpdate(
    val platform: String,
    val username: String,
    val password: String,
    val notes: String = "",
    @SerialName("client_name")
    val clientName: String = "",
    @SerialName("backup_codes")
    val backupCodes: String = "",
    val approvalId: Int? = null,
    val masterKey: String? = null
)

@Serializable
data class AccountNotification(
    val emailSent: Boolean = false,
    val emailsSent: Int = 0,
    val recipients: Int = 0
)

@Serializable
data class AccountCreated(
    @Serializable(with = LenientStringIdSerializer::class)
    val id: String = "0",
    val platform: String = "",
    val notification: AccountNotification? = null
)

@Serializable
data class DeleteAccountRequest(
    val password: String,
    val approvalId: Int? = null
)

@Serializable
data class RevealAccountRequest(
    val masterKey: String,
    val event: String = "reveal",
    val field: String? = null
)

@Serializable
data class AccountSecrets(
    val username: String? = null,
    val password: String? = null,
    val notes: String? = null,
    @SerialName("backup_codes")
    val backupCodes: String? = null,
    val value: String? = null
)

@Serializable
data class CredentialEventRequest(val event: String)

// ---------- Protected actions ----------

@Serializable
data class ProtectedActionRequest(
    val action: String,
    val resourceType: String = "account",
    val resourceId: Int,
    val payload: AccountActionPayload? = null
)

@Serializable
data class AccountActionPayload(
    val platform: String? = null,
    val username: String? = null,
    val password: String? = null,
    val notes: String? = null,
    @SerialName("client_name")
    val clientName: String? = null,
    @SerialName("backup_codes")
    val backupCodes: String? = null
)

@Serializable
data class ApprovalRequested(
    val approvalId: Int = 0,
    val expiresInSeconds: Int = 600,
    val message: String = ""
)

@Serializable
data class OtpRequest(val otp: String)

// ---------- Two-factor ----------

@Serializable
data class TwoFactorStatus(
    val emailEnabled: Boolean = false,
    val totpEnabled: Boolean = false,
    val smtpConfigured: Boolean = false,
    val smtpFrom: String? = null
)

@Serializable
data class TotpSetup(
    val qrCodeDataUrl: String = "",
    val manualKey: String = "",
    val expiresInSeconds: Int? = null
)

@Serializable
data class TotpEnabled(
    val enabled: Boolean = true,
    val backupCodes: List<String> = emptyList()
)

@Serializable
data class CodeRequest(val code: String)

@Serializable
data class PasswordCodeRequest(val password: String, val code: String)

@Serializable
data class EmailCodeSendRequest(val purpose: String = "login")

@Serializable
data class EmailCodeVerifyRequest(val code: String, val purpose: String = "login")

@Serializable
data class EmailCodeSent(
    val sent: Boolean = false,
    val expiresInSeconds: Int = 300,
    val smtpConfigured: Boolean = true
)

@Serializable
data class DisableTwoFactorRequest(val password: String, val totpCode: String? = null)

@Serializable
data class TwoFactorDisabled(
    val disabled: Boolean = true,
    val emailEnabled: Boolean = false,
    val setupRequired: Boolean = false
)

// ---------- Profile ----------

@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@Serializable
data class ChangeNameRequest(val name: String)

@Serializable
data class NameChanged(val message: String = "", val name: String = "")

@Serializable
data class ChangeEmailRequest(val currentPassword: String, val newEmail: String)

@Serializable
data class EmailChanged(val message: String = "", val email: String = "")

@Serializable
data class MasterKeyStatus(val configured: Boolean = false)

@Serializable
data class SetMasterKeyRequest(
    val currentPassword: String,
    val newMasterKey: String,
    val currentMasterKey: String? = null
)

// ---------- Administration ----------

@Serializable
data class CreateUserRequest(
    val name: String,
    val email: String,
    val password: String? = null,
    val role: String = "user"
)

@Serializable
data class PasswordRequest(val password: String)

@Serializable
data class MasterKeyRequest(val masterKey: String)

@Serializable
data class RevealedPassword(val password: String = "")

@Serializable
data class ImpersonationResult(
    val token: String? = null,
    val user: User
)

@Serializable
data class StopImpersonationResult(
    val token: String? = null,
    val user: User,
    val isImpersonating: Boolean = false
)

@Serializable
data class LoginApprovalDecision(
    val selectedNumber: Int? = null,
    val deny: Boolean = false
)

@Serializable
data class PendingLoginApproval(
    @Serializable(with = LenientStringIdSerializer::class)
    val id: String = "",
    @SerialName("user_name")
    val userName: String? = null,
    @SerialName("user_email")
    val userEmail: String? = null,
    val numbers: List<Int> = emptyList(),
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("expires_at")
    val expiresAt: String? = null,
    @SerialName("ip_address")
    val ipAddress: String? = null,
    @SerialName("user_agent")
    val userAgent: String? = null,
    val location: String? = null
)

@Serializable
data class VaultNotification(
    @Serializable(with = LenientStringIdSerializer::class)
    val id: String = "",
    val type: String? = null,
    val title: String? = null,
    val message: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("read_at")
    val readAt: String? = null
)

@Serializable
data class AuditEvent(
    @Serializable(with = LenientStringIdSerializer::class)
    val id: String = "",
    @SerialName("user_name")
    val userName: String? = null,
    @SerialName("user_email")
    val userEmail: String? = null,
    val action: String = "",
    @SerialName("resource_type")
    val resourceType: String? = null,
    @SerialName("resource_id")
    val resourceId: String? = null,
    val result: String? = null,
    @SerialName("ip_address")
    val ipAddress: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null
)
