package dev.neoneon.btlb.core.model

import java.time.LocalDate

/**
 * What the library says about the fees of an account: its total and every fee, the counterpart of
 * paper's `Balance`.
 */
data class Balance(
    /**
     * The total as the library sends it, `null` if it can't be read. Libraries count it
     * differently: PAIA libraries send the sum of the fees (`1.00 EUR`), Bücherhallen Hamburg the
     * account's balance, which is negative when fees are owed (`-2,00 €`). The account screen shows
     * the [sum] of the charges instead, as iOS does.
     */
    val total: Euros?,
    val charges: List<Charge>,
)

/**
 * A fee of a library account, for example a late fee for a loan.
 */
data class Charge(
    /** What the fee is for, in the library's words, for example "Säumnisgebühr" */
    val reason: String,
    /** The item the fee is for, for example "Kinder- und Hausmärchen", empty if there is none */
    val item: String,
    /** The day the fee was charged, `null` if the library sent none */
    val date: LocalDate?,
    /** What is still owed, nothing once the fee is settled */
    val amount: Euros,
) {
    /** Whether nothing is owed any more, so iOS adds "(settled)" to the reason */
    val isSettled: Boolean get() = !amount.isPositive
}

/**
 * What is owed for the charges together, `null` if there are none or nothing is owed, like the
 * `sum` of charges in `Charges+Extensions.swift` on iOS.
 */
val List<Charge>.sum: Euros?
    get() = fold(Euros.ZERO) { sum, charge -> sum + charge.amount }.takeIf { it.isPositive }
