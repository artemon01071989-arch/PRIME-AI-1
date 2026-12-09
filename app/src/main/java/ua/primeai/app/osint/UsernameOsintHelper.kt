package ua.primeai.app.osint

class UsernameOsintHelper(private val web: OpenWebSearchHelper = OpenWebSearchHelper()) {
    fun search(username: String): OsintSearchReport {
        val clean = username.trim().removePrefix("@")
        require(clean.matches(Regex("[A-Za-z0-9._-]{2,64}"))) {
            "Username має містити 2–64 символи: літери, цифри, крапку, _ або -."
        }
        return web.search("\"$clean\" (profile OR username OR user)", 30)
    }
}
