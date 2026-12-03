package dev.neoneon.btlb.core.model

import java.time.LocalDate

/**
 * What the library says about a loan it renewed: what the iOS app takes from paper's renewed loan
 * in `RenewUseCase.swift`.
 */
data class RenewedLoan(
    /** The new due date, `null` if the library sent none that can be read */
    val dueDate: LocalDate?,
    /** How often the loan has been renewed now */
    val renewalsCount: Int,
    /** Whether the loan can be renewed again */
    val canRenew: Boolean,
)
