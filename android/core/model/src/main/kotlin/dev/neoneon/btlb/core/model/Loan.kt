package dev.neoneon.btlb.core.model

import java.time.LocalDate

/**
 * An item borrowed from a library.
 *
 * The fields after [lockedByPreorder] are the loan's details, which the loan detail shows; libraries
 * send some of them, not all.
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
    /** Where the item stands in the library, for example `DE 5 FON` */
    val shelfMark: String? = null,
    /** The volume of a work in several volumes, for example `2` */
    val volume: String? = null,
    /** The address of a picture of the item's cover */
    val coverUrl: String? = null,
    /** What else the library says about the item, in the library's order and language */
    val extraInfo: List<LoanInfo> = emptyList(),
    /**
     * The ID of the loan on this device, `0` for a loan that isn't stored, for example one that
     * paper just loaded
     */
    val id: Long = 0,
)

/**
 * Something a library says about a loan, for example "Standort" and "Erwachsenenbibliothek".
 */
data class LoanInfo(
    val label: String,
    val value: String,
)
