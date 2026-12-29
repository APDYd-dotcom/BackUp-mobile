package bi.apdy.backup

import bi.apdy.backup.data.remote.ApiException
import bi.apdy.backup.data.remote.toUserMessage
import kotlin.test.Test
import kotlin.test.assertEquals

class UserMessageTest {
    private class ConnectTimeoutException(msg: String) : Exception(msg)
    private class UnresolvedAddressException : Exception()

    @Test
    fun keepsHumanServerMessages() {
        assertEquals("Invalid credentials", ApiException(401, "Invalid credentials").toUserMessage("x"))
        assertEquals("Email already in use", ApiException(409, "Email already in use").toUserMessage("x"))
    }

    @Test
    fun hidesTechnicalDetails() {
        val timeout = ConnectTimeoutException("Connect timeout has expired [url=https://example.com/api/admin/users, connect_timeout=unknown ms]")
        assertEquals("The server is taking too long to respond. Check your connection and try again.", timeout.toUserMessage("x"))
        assertEquals("No internet connection. Check your network and try again.", UnresolvedAddressException().toUserMessage("x"))
        assertEquals("Your session has expired. Please sign in again.", ApiException(401, "jwt expired").toUserMessage("x"))
        assertEquals("Something went wrong on our side. Please try again in a moment.", ApiException(500, "TypeError: Cannot read properties of undefined").toUserMessage("x"))
        assertEquals("Could not save", ApiException(400, "{\"errors\":[]}").toUserMessage("Could not save"))
        assertEquals("Could not save", IllegalStateException("boom").toUserMessage("Could not save"))
    }
}

class SessionExpiryTest {
    @Test
    fun detectsRejectedTokensOnly() {
        kotlin.test.assertTrue(ApiException(401, "Invalid token").isSessionExpired)
        kotlin.test.assertTrue(ApiException(403, "Invalid token").isSessionExpired)
        kotlin.test.assertTrue(ApiException(401, "Unauthorized").isSessionExpired)
        kotlin.test.assertFalse(ApiException(401, "Invalid password.").isSessionExpired)
        kotlin.test.assertFalse(ApiException(401, "Current password is incorrect").isSessionExpired)
        kotlin.test.assertFalse(ApiException(401, "Invalid credentials").isSessionExpired)
    }
}
