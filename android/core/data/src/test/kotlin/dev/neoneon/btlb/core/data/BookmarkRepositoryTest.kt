package dev.neoneon.btlb.core.data

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.data.database.BtlbDatabase
import dev.neoneon.btlb.core.model.Bookmark
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.BookmarkKey
import dev.neoneon.btlb.core.model.BookmarkSource
import dev.neoneon.btlb.core.model.CatalogEntry
import dev.neoneon.btlb.core.model.Credentials
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.TestData
import dev.neoneon.btlb.core.testing.testAccountRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * [BookmarkRepository] with an in-memory Room database on Robolectric: saving, toggling, removing,
 * ordering, and that bookmarks stay independent of accounts and loans.
 */
@RunWith(AndroidJUnit4::class)
class BookmarkRepositoryTest {

    private lateinit var database: BtlbDatabase
    private lateinit var repository: BookmarkRepository

    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BtlbDatabase::class.java).build()
        repository = BookmarkRepository(database.bookmarkDao(), clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun draft(
        identifier: String = "M1",
        libraryIdentifier: String = "BERLIN",
        title: String = "Effi Briest",
        author: String? = "Theodor Fontane",
        source: BookmarkSource = BookmarkSource.LOAN,
        infos: List<CatalogEntry> = emptyList(),
    ) = BookmarkDraft(
        identifier = identifier,
        libraryIdentifier = libraryIdentifier,
        title = title,
        author = author,
        barcode = identifier,
        isbn = null,
        shelfMark = "DE 5 FON",
        imageUrl = "https://example.com/cover.jpg",
        source = source,
        infos = infos,
    )

    private suspend fun bookmarks(): List<Bookmark> = repository.observeBookmarks().first()

    @Test
    fun aBookmarkKeepsEverythingItWasSavedWith() = runTest {
        val infos = listOf(CatalogEntry("Verlag", "Insel"), CatalogEntry("Sprache", "Deutsch"), CatalogEntry("Aaa", "Zuletzt"))

        val id = repository.add(draft(infos = infos))

        assertEquals(
            Bookmark(
                id = id,
                identifier = "M1",
                libraryIdentifier = "BERLIN",
                title = "Effi Briest",
                author = "Theodor Fontane",
                barcode = "M1",
                isbn = null,
                shelfMark = "DE 5 FON",
                imageUrl = "https://example.com/cover.jpg",
                createdAt = now,
                source = BookmarkSource.LOAN,
                // The library's order, not the alphabet's
                infos = infos,
            ),
            bookmarks().single(),
        )
    }

    @Test
    fun anItemIsBookmarkedOnceAtItsLibrary() = runTest {
        val first = repository.add(draft(title = "Effi Briest"))

        val second = repository.add(draft(title = "Another title"))

        assertEquals(first, second)
        assertEquals(listOf("Effi Briest"), bookmarks().map { it.title })
    }

    @Test
    fun theSameIdentifierAtAnotherLibraryIsAnotherBookmark() = runTest {
        repository.add(draft(libraryIdentifier = "BERLIN"))
        repository.add(draft(libraryIdentifier = "HAMBURGPUBLIC"))

        assertEquals(2, bookmarks().size)
    }

    @Test
    fun togglingBookmarksAndThenRemovesTheBookmark() = runTest {
        assertTrue(repository.toggle(draft()))
        assertTrue(repository.observeIsBookmarked("BERLIN", "M1").first())
        assertEquals(1, bookmarks().size)

        assertFalse(repository.toggle(draft()))

        assertFalse(repository.observeIsBookmarked("BERLIN", "M1").first())
        assertTrue(bookmarks().isEmpty())
    }

    @Test
    fun removingAlsoRemovesTheInformation() = runTest {
        val id = repository.add(draft(infos = listOf(CatalogEntry("Verlag", "Insel"))))

        repository.remove(id)

        assertTrue(bookmarks().isEmpty())
        assertNull(repository.observeBookmark(id).first())
        // Saving the item again starts from nothing
        val again = repository.add(draft(infos = emptyList()))
        assertEquals(emptyList<CatalogEntry>(), repository.observeBookmark(again).first()?.infos)
    }

    @Test
    fun removingABookmarkThatIsGoneDoesNothing() = runTest {
        repository.add(draft())

        repository.remove(id = 12345)

        assertEquals(1, bookmarks().size)
    }

    @Test
    fun theListIsSortedByAuthorThenTitle() = runTest {
        repository.add(draft(identifier = "1", title = "Faust", author = "Goethe"))
        repository.add(draft(identifier = "2", title = "Effi Briest", author = "Fontane"))
        repository.add(draft(identifier = "3", title = "Anonym", author = null))
        repository.add(draft(identifier = "4", title = "Der Stechlin", author = "Fontane"))

        assertEquals(
            listOf("Anonym", "Der Stechlin", "Effi Briest", "Faust"),
            bookmarks().map { it.title },
        )
    }

    @Test
    fun theKeysTellWhichItemsAreBookmarked() = runTest {
        repository.add(draft(identifier = "1", libraryIdentifier = "BERLIN"))
        repository.add(draft(identifier = "2", libraryIdentifier = "HAMBURGPUBLIC"))

        assertEquals(
            setOf(BookmarkKey("BERLIN", "1"), BookmarkKey("HAMBURGPUBLIC", "2")),
            repository.observeKeys().first(),
        )
    }

    @Test
    fun aBookmarkOutlivesItsLoanAndItsAccount() = runTest {
        val gateway = FakePaperGateway()
        val accounts = testAccountRepository(database.accountDao(), gateway, clock = clock)
        val credentials = Credentials("A123456789", "secret")
        gateway.addAccount("BERLIN", credentials, TestData.account(loans = listOf(TestData.loan(barcode = "M1"))))
        val accountId = accounts.addAccount("BERLIN", credentials)
        val loan = accounts.observeAccount(accountId).first()!!.account.loans.single()
        val libraryIdentifier = accounts.libraryIdentifierOfLoan(loan.id)!!
        repository.add(BookmarkDraft.fromLoan(loan, libraryIdentifier))

        accounts.deleteAccount(accountId)

        assertEquals("BERLIN", libraryIdentifier)
        assertEquals(listOf("Effi Briest"), bookmarks().map { it.title })
        assertNull(accounts.libraryIdentifierOfLoan(loan.id))
    }
}
