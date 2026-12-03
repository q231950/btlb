package dev.neoneon.btlb.core.model

/**
 * What went wrong when talking to a library, mapped once from paper's errors (ADR 0004), the
 * counterpart of `PaperErrorInternal` on iOS.
 *
 * Screens show a message for each kind; the details are for logs and bug reports, not for people.
 */
sealed interface LibraryError {

    /** The library refused the username or password. */
    data object IncorrectCredentials : LibraryError

    /** The username or password is empty. */
    data object MissingCredentials : LibraryError

    /** The library is down, refuses sign-ins for now, or didn't send what was expected. */
    data object LibraryUnavailable : LibraryError

    /** BTLB can't sign in to this library, or the library is no longer in paper's list. */
    data object NotSupported : LibraryError

    /**
     * The library didn't renew a loan, for example because it is reserved by someone else or was
     * renewed as often as the library allows.
     *
     * @property reason why, in the library's words and language, if it said
     */
    data class RenewalRefused(val reason: String?) : LibraryError

    /** A loan that was to be renewed isn't on loan to the account any more. */
    data object NotOnLoan : LibraryError

    /** The library couldn't be reached, for example without a network connection. */
    data class Network(val details: String) : LibraryError

    /** Anything else. */
    data class Unknown(val details: String) : LibraryError
}

/**
 * Thrown with a [LibraryError] by calls that talk to a library.
 */
class LibraryException(
    val error: LibraryError,
    cause: Throwable? = null,
) : Exception(error.toString(), cause)
