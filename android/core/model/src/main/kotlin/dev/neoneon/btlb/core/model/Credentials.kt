package dev.neoneon.btlb.core.model

/**
 * The username and password of a library account.
 */
data class Credentials(
    val username: String,
    val password: String,
) {
    /** Leaves the password out, so it doesn't end up in logs or crash reports. */
    override fun toString(): String = "Credentials(username=$username, password=***)"
}
