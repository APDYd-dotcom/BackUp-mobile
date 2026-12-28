package bi.apdy.backup

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
