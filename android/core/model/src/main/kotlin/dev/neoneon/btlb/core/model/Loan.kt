package dev.neoneon.btlb.core.model

import java.time.LocalDate

/**
 * An item borrowed from a library.
 */
data class Loan(
    val title: String,
    val author: String,
    /** The barcode of the item, which identifies the loan within its account */
    val barcode: String,
    /** The day the loan is due, `null` if the library sent no due date or one that can't be read */
    val dueDate: LocalDate?,
    val canRenew: Boolean,
    val renewalsCount: Int,
    /** What the library needs to renew the loan, if it needs anything */
    val renewalToken: String?,
    /** Whether someone else has reserved the item, so it can't be renewed */
    val lockedByPreorder: Boolean,
)
