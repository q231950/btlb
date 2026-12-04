package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.model.Account
import dev.neoneon.btlb.core.model.Availability
import dev.neoneon.btlb.core.model.AvailabilityStatus
import dev.neoneon.btlb.core.model.Avatar
import dev.neoneon.btlb.core.model.Balance
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.SearchResult
import dev.neoneon.btlb.core.model.SearchResultDetail
import java.time.LocalDate

/**
 * Libraries, accounts, loans and charges for tests, made up but shaped like paper's.
 */
object TestData {

    val berlin = Library(
        identifier = "BERLIN",
        name = "Berlin",
        subtitle = "Staatsbibliothek Preußischer Kulturbesitz",
        enabledForLogin = true,
        enabledForSearch = true,
    )

    val hamburg = Library(
        identifier = "HAMBURGPUBLIC",
        name = "Hamburg",
        subtitle = "Bücherhallen Hamburg",
        enabledForLogin = true,
        enabledForSearch = true,
    )

    /** A library that can be searched but not signed in to */
    val searchOnly = Library(
        identifier = "K10PLUS",
        name = "K10plus",
        subtitle = "Verbundkatalog",
        enabledForLogin = false,
        enabledForSearch = true,
    )

    val libraries: List<Library> = listOf(berlin, hamburg, searchOnly)

    val credentials = Credentials(username = "A123456789", password = "secret")

    /** The name a new account gets with its avatar in tests, for example "Reading cat" */
    fun suggestedName(avatar: Avatar): String = "Reading ${avatar.id.removePrefix("avatar-")}"

    fun loan(
        title: String = "Effi Briest",
        author: String = "Theodor Fontane",
        barcode: String = "M12345",
        dueDate: LocalDate? = LocalDate.of(2026, 11, 3),
        canRenew: Boolean = true,
        renewalsCount: Int = 0,
        renewalToken: String? = null,
        lockedByPreorder: Boolean = false,
        shelfMark: String? = null,
        volume: String? = null,
        coverUrl: String? = null,
        extraInfo: List<LoanInfo> = emptyList(),
    ) = Loan(
        title = title,
        author = author,
        barcode = barcode,
        dueDate = dueDate,
        canRenew = canRenew,
        renewalsCount = renewalsCount,
        renewalToken = renewalToken,
        lockedByPreorder = lockedByPreorder,
        shelfMark = shelfMark,
        volume = volume,
        coverUrl = coverUrl,
        extraInfo = extraInfo,
    )

    fun account(
        accountId: String = "A123456789",
        name: String = "Erika Mustermann",
        loans: List<Loan> = listOf(
            loan(title = "Effi Briest", barcode = "M1", dueDate = LocalDate.of(2026, 11, 17)),
            loan(title = "Der Process", barcode = "M2", dueDate = LocalDate.of(2026, 11, 3)),
        ),
        balance: Balance? = null,
    ) = Account(accountId = accountId, name = name, loans = loans, balance = balance)

    fun charge(
        reason: String = "Säumnisgebühr",
        item: String = "Effi Briest",
        date: LocalDate? = LocalDate.of(2026, 10, 27),
        amount: Euros = Euros(150),
    ) = Charge(reason = reason, item = item, date = date, amount = amount)

    /** A balance with the given charges, its total their sum, as PAIA sends it */
    fun balance(charges: List<Charge> = listOf(charge())) = Balance(
        total = charges.fold(Euros.ZERO) { sum, charge -> sum + charge.amount },
        charges = charges,
    )

    fun searchResult(
        number: String = "T020861691",
        title: String = "Effi Briest",
        subtitle: String = "Fontane, Theodor",
        detailUrl: String? = "suchergebnis-detail/medium/$number.html",
        coverUrl: String? = null,
    ) = SearchResult(
        identifier = "result-$number",
        title = title,
        subtitle = subtitle,
        number = number,
        detailUrl = detailUrl,
        coverUrl = coverUrl,
    )

    /** Results with numbers `T1`, `T2` and so on and the titles "Book 1", "Book 2" */
    fun searchResults(count: Int): List<SearchResult> =
        (1..count).map { searchResult(number = "T$it", title = "Book $it") }

    fun searchResultDetail(
        title: String? = "Effi Briest",
        author: String? = "Theodor Fontane",
        shelfMark: String? = "DE 5 FON",
        entries: List<CatalogEntry> = listOf(
            CatalogEntry("Verlag", "Insel"),
            CatalogEntry("Sprache", "Deutsch"),
        ),
        availabilities: List<Availability> = emptyList(),
        status: AvailabilityStatus = AvailabilityStatus.NONE_AVAILABLE,
    ) = SearchResultDetail(
        title = title,
        author = author,
        fullTitle = null,
        coverUrl = null,
        shelfMark = shelfMark,
        entries = entries,
        hint = null,
        availabilities = availabilities,
        status = status,
    )
}

/**
 * The loans without their IDs on this device, to compare stored loans with the loans a library
 * sent, which have none.
 */
fun List<Loan>.withoutIds(): List<Loan> = map { it.copy(id = 0) }
