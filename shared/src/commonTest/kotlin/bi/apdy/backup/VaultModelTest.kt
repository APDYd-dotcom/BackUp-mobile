package bi.apdy.backup

import bi.apdy.backup.data.remote.AccountEntry
import bi.apdy.backup.data.remote.LoginRequest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class VaultModelTest {

    @Test
    fun testLoginRequestSerialization() {
        val request = LoginRequest("admin@vault.local", "password123")
        val json = Json.encodeToString(LoginRequest.serializer(), request)
        val decoded = Json.decodeFromString(LoginRequest.serializer(), json)

        assertEquals(request.email, decoded.email)
        assertEquals(request.password, decoded.password)
    }

    @Test
    fun testAccountEntrySerialization() {
        val entry = AccountEntry(
            id = "123",
            platform = "GitHub",
            username = "user@example.com",
            password = "secretpassword",
            clientLabel = "Personal"
        )
        val json = Json.encodeToString(AccountEntry.serializer(), entry)
        val decoded = Json.decodeFromString(AccountEntry.serializer(), json)

        assertEquals(entry.id, decoded.id)
        assertEquals(entry.platform, decoded.platform)
        assertEquals(entry.username, decoded.username)
        assertEquals(entry.password, decoded.password)
    }
}
