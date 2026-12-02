package dev.neoneon.btlb.core.model

/**
 * A library account as the library knows it: what signing in or updating the account loads.
 */
data class Account(
    /** The account ID the library has for the account, usually the number of the library card */
    val accountId: String,
    /** The name of the account holder as the library has it */
    val name: String,
    val loans: List<Loan>,
)
