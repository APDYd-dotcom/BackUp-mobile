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
import kotlinx.serialization.json.jsonPrimitive

object LenientStringIdSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LenientStringId", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }
    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val element = jsonDecoder.decodeJsonElement()
        return element.jsonPrimitive.content
    }
}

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
    @Serializable(with = LenientStringIdSerializer::class)
    val id: String = "0",
    val email: String = "",
    val name: String = "",
    val role: String = "user"
)

@Serializable
data class AccountEntry(
    @Serializable(with = LenientStringIdSerializer::class)
    val id: String = "0",
    val platform: String = "Unknown",
    val username: String? = null,
    val password: String? = null,
    @SerialName("client_name")
    val clientLabel: String? = null,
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
data class ApiError(
    val error: String,
    val message: String
)
