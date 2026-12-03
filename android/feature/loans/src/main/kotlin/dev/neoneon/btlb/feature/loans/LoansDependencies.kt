package dev.neoneon.btlb.feature.loans

import dev.neoneon.btlb.core.data.AccountRepository
import java.time.Clock

/**
 * What the loan screens need from the app's container (manual dependency injection, ADR 0004).
 * The app's `AppContainer` implements it; tests pass their own with fakes.
 */
interface LoansDependencies {

    /** The stored loans, which renewals go through */
    val accountRepository: AccountRepository

    /** The clock that says which day it is, for the due status of loans */
    val clock: Clock
}
