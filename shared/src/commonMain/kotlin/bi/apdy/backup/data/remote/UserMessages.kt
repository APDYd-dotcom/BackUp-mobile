package bi.apdy.backup.data.remote

/**
 * Turns any failure into a short sentence for the screen. Raw exception text (URLs, stack traces,
 * engine names, HTML pages) is never shown: only short, human-written server messages pass through.
 */
fun Throwable.toUserMessage(fallback: String): String {
    val api = causeChain().filterIsInstance<ApiException>().firstOrNull()
    if (api != null) return api.friendlyMessage(fallback)

    val names = causeChain().map { (it::class.simpleName ?: "") + " " + (it.message ?: "") }.joinToString(" ")
    return when {
        names.contains("Timeout", ignoreCase = true) || names.contains("timed out", ignoreCase = true) ->
            "The server is taking too long to respond. Check your connection and try again."
        listOf("UnknownHost", "UnresolvedAddress", "Unable to resolve host", "No address associated").any { names.contains(it, true) } ->
            "No internet connection. Check your network and try again."
        listOf("ConnectException", "Connection refused", "Network is unreachable", "SocketException", "SSL", "EOF", "IOException", "Connection reset")
            .any { names.contains(it, true) } ->
            "Can't reach the server right now. Check your connection and try again."
        names.contains("Serialization", true) || names.contains("JsonDecoding", true) || names.contains("NoTransformationFound", true) ->
            "The server sent an unexpected response. Please try again."
        else -> fallback
    }
}

private fun Throwable.causeChain(): List<Throwable> {
    val chain = mutableListOf<Throwable>()
    var current: Throwable? = this
    while (current != null && current !in chain && chain.size < 8) {
        chain += current
        current = current.cause
    }
    return chain
}

private val technicalMarkers = listOf(
    "exception", "http", "url=", "<", "{", "[", "stack", "jwt", "token", "econn", "sql", "mongo", "undefined", "null", "cannot read", "errno"
)

private fun looksHumanWritten(text: String): Boolean =
    text.isNotBlank() && text.length <= 160 && technicalMarkers.none { text.contains(it, ignoreCase = true) }

private fun ApiException.friendlyMessage(fallback: String): String {
    val text = message.orEmpty().trim()
    if (isSessionExpired) return "Your session has expired. Please sign in again."
    return when (status) {
        401 -> if (looksHumanWritten(text) && !text.contains("expired", true)) text
               else "Your session has expired. Please sign in again."
        403 -> if (looksHumanWritten(text)) text else "You don't have permission to do this."
        404 -> if (looksHumanWritten(text) && !text.equals("Not found", true)) text else "This item no longer exists."
        402 -> if (looksHumanWritten(text)) text else "Your organization needs an active plan to continue."
        408 -> "The request took too long. Please try again."
        413 -> "That is too large to upload."
        423 -> if (looksHumanWritten(text)) text else "This account is temporarily locked. Try again later."
        429 -> "Too many attempts. Please wait a moment and try again."
        in 500..599 -> "Something went wrong on our side. Please try again in a moment."
        in 400..499 -> if (looksHumanWritten(text)) text else fallback
        else -> fallback
    }
}
