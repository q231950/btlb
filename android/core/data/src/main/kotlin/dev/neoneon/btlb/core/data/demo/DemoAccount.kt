package dev.neoneon.btlb.core.data.demo

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import java.time.LocalDate

/**
 * The demo account shows made-up loans and charges instead of the ones of a real library account.
 * A Kotlin rewrite of `DemoAccount.swift` in the iOS `LibraryCore` package, kept in the app and not
 * in paper (ADR 0016).
 *
 * People sign in to it at any library with the username `demo` and the password `demo`, for example
 * to try the app or to review it on Google Play. The demo account never reaches a library: it is
 * checked before paper is called, as `PaperMapper.swift` does on iOS.
 * - signing in always succeeds
 * - signing in loads the loans and charges of [account]
 * - refreshing the demo account and renewing its loans change nothing, so its due dates stay the
 *   ones from signing in (renewals are answered by `AccountRepository.renew`)
 */
object DemoAccount {

    /** The username of the demo account */
    const val USERNAME = "demo"

    /** The password of the demo account */
    const val PASSWORD = "demo"

    /** The prefix of the barcodes of the demo loans, which keeps them apart from real loans */
    const val BARCODE_PREFIX = "DEMO-"

    /**
     * Whether the given credentials are the ones of the demo account.
     *
     * Both the username and the password need to match, so a real account that happens to be
     * called `demo` stays a real account.
     */
    fun matches(username: String?, password: String?): Boolean =
        username == USERNAME && password == PASSWORD

    /** Whether the given credentials are the ones of the demo account, see the other [matches]. */
    fun matches(credentials: Credentials): Boolean =
        matches(username = credentials.username, password = credentials.password)

    /**
     * The made-up library account with loans in every state a loan can be in and a charge for the
     * overdue loan.
     *
     * @param today the day the demo account is loaded; the due dates are relative to it
     */
    fun account(today: LocalDate): Account = Account(
        accountId = USERNAME,
        name = "Demo",
        loans = loans.map { it.toLoan(today) },
        balance = Balance(total = Euros(150), charges = charges(today)),
    )

    /**
     * The charge of `DemoAccount.swift`: 1,50 € ("Säumnisgebühr") for the overdue "Kinder- und
     * Hausmärchen", charged today. Its total is the one iOS gives as text, `1,50 €`.
     */
    private fun charges(today: LocalDate): List<Charge> = listOf(
        Charge(
            reason = "Säumnisgebühr",
            item = "Kinder- und Hausmärchen",
            date = today,
            amount = Euros(150),
        ),
    )

    /**
     * A demo loan as on iOS, with the same details: the shelf mark ("Signatur") and the data
     * entries of `DemoAccount.swift`, and no cover. The day it was borrowed is kept as on iOS,
     * though neither app shows it yet.
     */
    private class DemoLoan(
        val number: Int,
        val title: String,
        val author: String,
        val signature: String,
        val dueInDays: Long,
        val borrowedDaysAgo: Long,
        val renewalsCount: Int,
        val canRenew: Boolean,
        val lockedByPreorder: Boolean = false,
    ) {
        fun toLoan(today: LocalDate): Loan = Loan(
            title = title,
            author = author,
            barcode = BARCODE_PREFIX + number.toString().padStart(4, '0'),
            dueDate = today.plusDays(dueInDays),
            canRenew = canRenew,
            renewalsCount = renewalsCount,
            renewalToken = if (canRenew) "demo-renewal-token-$number" else null,
            lockedByPreorder = lockedByPreorder,
            shelfMark = signature,
            extraInfo = listOf(
                LoanInfo(label = "Verfasser", value = author),
                LoanInfo(label = "Medienart", value = "Buch"),
                LoanInfo(label = "Standort", value = "Erwachsenenbibliothek"),
                LoanInfo(label = "Signatur", value = signature),
            ),
        )
    }

    private val loans = listOf(
        DemoLoan(
            number = 1,
            title = "Der Process",
            author = "Franz Kafka",
            signature = "DE 5 KAF",
            dueInDays = 2,
            borrowedDaysAgo = 26,
            renewalsCount = 0,
            canRenew = true,
        ),
        DemoLoan(
            number = 2,
            title = "Effi Briest",
            author = "Theodor Fontane",
            signature = "DE 5 FON",
            dueInDays = 9,
            borrowedDaysAgo = 47,
            renewalsCount = 1,
            canRenew = true,
        ),
        DemoLoan(
            number = 3,
            title = "Faust. Der Tragödie erster Teil",
            author = "Johann Wolfgang von Goethe",
            signature = "DE 5 GOE",
            dueInDays = 0,
            borrowedDaysAgo = 84,
            renewalsCount = 2,
            canRenew = false,
        ),
        DemoLoan(
            number = 4,
            title = "Der Schimmelreiter",
            author = "Theodor Storm",
            signature = "DE 5 STO",
            dueInDays = 21,
            borrowedDaysAgo = 7,
            renewalsCount = 0,
            canRenew = false,
            lockedByPreorder = true,
        ),
        DemoLoan(
            number = 5,
            title = "Kinder- und Hausmärchen",
            author = "Jacob Grimm, Wilhelm Grimm",
            signature = "DE 3 GRI",
            dueInDays = -3,
            borrowedDaysAgo = 31,
            renewalsCount = 0,
            canRenew = false,
        ),
    )
}
