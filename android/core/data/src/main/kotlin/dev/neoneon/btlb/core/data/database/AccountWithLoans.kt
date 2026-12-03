package dev.neoneon.btlb.core.data.database

import androidx.room3.Embedded
import androidx.room3.Relation

/**
 * An account with all its loans and charges, as Room loads them. The loans and charges come in no
 * particular order.
 */
data class AccountWithLoans(
    @Embedded
    val account: AccountEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["account_id"])
    val loans: List<LoanEntity>,
    @Relation(parentColumns = ["id"], entityColumns = ["account_id"])
    val charges: List<ChargeEntity>,
)
