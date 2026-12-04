package dev.neoneon.btlb.core.data.database

import android.content.Context
import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Every migration of [BtlbDatabase] from the version before, with the schemas in
 * `core/data/schemas`, which the Room Gradle plugin copies into the test's assets (ADR 0007,
 * ADR 0013). Runs on an emulator.
 */
@RunWith(AndroidJUnit4::class)
class BtlbDatabaseMigrationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val file = context.getDatabasePath(DATABASE_NAME)

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = instrumentation,
        file = file,
        driver = AndroidSQLiteDriver(),
        databaseClass = BtlbDatabase::class,
    )

    @Before
    fun setUp() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun migrating1To2KeepsAccountsAndLoansAndAddsTheDetails() = runTest {
        createVersion1WithAnAccountAndALoan()

        helper.runMigrationsAndValidate(version = 2, migrations = listOf(MIGRATION_1_2)).use { db ->
            db.prepare(
                "SELECT title, due_date, renewal_token, shelf_mark, volume, cover_url, extra_info " +
                    "FROM loan",
            ).use { statement ->
                assertTrue(statement.step())
                assertEquals("Effi Briest", statement.getText(0))
                assertEquals(DUE_DATE.toEpochDay(), statement.getLong(1))
                assertEquals("urn:item:1", statement.getText(2))
                for (column in 3..6) {
                    assertTrue("column $column", statement.isNull(column))
                }
                assertFalse(statement.step())
            }
            db.prepare("SELECT username, name FROM account").use { statement ->
                assertTrue(statement.step())
                assertEquals("A123456789", statement.getText(0))
                assertEquals("Erika Mustermann", statement.getText(1))
            }
        }
    }

    @Test
    fun theAppOpensADatabaseOfVersion1WithItsLoans() = runTest {
        createVersion1WithAnAccountAndALoan()

        val database = Room.databaseBuilder(context, BtlbDatabase::class.java, DATABASE_NAME)
            .addMigrations(*BtlbDatabase.MIGRATIONS.toTypedArray())
            .build()
        try {
            val account = database.accountDao().observeAccountsWithLoans().first().single()
            val loan = account.loans.single()

            assertEquals("Erika Mustermann", account.account.name)
            assertEquals("Effi Briest", loan.title)
            assertEquals(DUE_DATE.toEpochDay(), loan.dueDate)
            assertEquals(1, loan.renewalsCount)
            assertNull(loan.shelfMark)
            assertNull(loan.volume)
            assertNull(loan.coverUrl)
            assertNull(loan.extraInfo)
        } finally {
            database.close()
        }
    }

    @Test
    fun migrating2To3KeepsAccountsAndLoansAndAddsTheCharges() = runTest {
        createVersion2WithAnAccountAndALoan()

        helper.runMigrationsAndValidate(version = 3, migrations = listOf(MIGRATION_2_3)).use { db ->
            db.prepare("SELECT username, name, balance_cents FROM account").use { statement ->
                assertTrue(statement.step())
                assertEquals("A123456789", statement.getText(0))
                assertEquals("Erika Mustermann", statement.getText(1))
                assertTrue(statement.isNull(2))
                assertFalse(statement.step())
            }
            db.prepare("SELECT title, shelf_mark FROM loan").use { statement ->
                assertTrue(statement.step())
                assertEquals("Effi Briest", statement.getText(0))
                assertEquals("DE 5 FON", statement.getText(1))
                assertFalse(statement.step())
            }
            db.prepare("SELECT COUNT(*) FROM charge").use { statement ->
                assertTrue(statement.step())
                assertEquals(0L, statement.getLong(0))
            }
        }
    }

    @Test
    fun theAppOpensADatabaseOfVersion2AndStoresCharges() = runTest {
        createVersion2WithAnAccountAndALoan()

        val database = Room.databaseBuilder(context, BtlbDatabase::class.java, DATABASE_NAME)
            .addMigrations(*BtlbDatabase.MIGRATIONS.toTypedArray())
            .build()
        try {
            val dao = database.accountDao()
            val before = dao.observeAccountsWithLoans().first().single()
            assertNull(before.account.balanceCents)
            assertEquals("DE 5 FON", before.loans.single().shelfMark)
            assertTrue(before.charges.isEmpty())

            val charge = ChargeEntity(
                accountId = before.account.id,
                reason = "Säumnisgebühr",
                item = "Effi Briest",
                date = DUE_DATE.toEpochDay(),
                amountCents = 150,
            )
            dao.updateFromLibrary(
                id = before.account.id,
                name = before.account.name,
                libraryAccountId = before.account.libraryAccountId,
                balanceCents = 150,
                loans = before.loans,
                charges = listOf(charge),
            )

            val after = dao.observeAccountsWithLoans().first().single()
            assertEquals(150L, after.account.balanceCents)
            assertEquals(listOf(charge), after.charges.map { it.copy(id = 0) })

            // The charges go with their account
            dao.deleteAccount(before.account.id)
            assertEquals(0, dao.chargeCount())
        } finally {
            database.close()
        }
    }

    @Test
    fun migrating3To4KeepsTheAccountAndGivesItANameAnAvatarAndActivatesIt() = runTest {
        createVersion3WithAnAccountALoanAndACharge()

        helper.runMigrationsAndValidate(version = 4, migrations = listOf(MIGRATION_3_4)).use { db ->
            db.prepare(
                "SELECT username, name, balance_cents, display_name, avatar, is_active FROM account",
            ).use { statement ->
                assertTrue(statement.step())
                assertEquals("A123456789", statement.getText(0))
                assertEquals("Erika Mustermann", statement.getText(1))
                assertEquals(150L, statement.getLong(2))
                // The name Step 3 showed above the loans, and iOS's avatar for accounts without one
                assertEquals("Erika Mustermann", statement.getText(3))
                assertEquals("avatar-cat", statement.getText(4))
                assertEquals(1L, statement.getLong(5))
                assertFalse(statement.step())
            }
            db.prepare("SELECT title, shelf_mark FROM loan").use { statement ->
                assertTrue(statement.step())
                assertEquals("Effi Briest", statement.getText(0))
                assertEquals("DE 5 FON", statement.getText(1))
                assertFalse(statement.step())
            }
            db.prepare("SELECT reason, amount_cents FROM charge").use { statement ->
                assertTrue(statement.step())
                assertEquals("Säumnisgebühr", statement.getText(0))
                assertEquals(150L, statement.getLong(1))
                assertFalse(statement.step())
            }
        }
    }

    @Test
    fun theAppOpensADatabaseOfVersion3AndShowsItsAccountAsActive() = runTest {
        createVersion3WithAnAccountALoanAndACharge()

        val database = Room.databaseBuilder(context, BtlbDatabase::class.java, DATABASE_NAME)
            .addMigrations(*BtlbDatabase.MIGRATIONS.toTypedArray())
            .build()
        try {
            val dao = database.accountDao()
            val account = dao.observeAccountsWithLoans().first().single()

            assertEquals("Erika Mustermann", account.account.displayName)
            assertEquals("avatar-cat", account.account.avatar)
            assertTrue(account.account.isActive)
            assertEquals(150L, account.account.balanceCents)
            assertEquals("Effi Briest", account.loans.single().title)
            assertEquals("Säumnisgebühr", account.charges.single().reason)
            assertEquals(listOf(account.account), dao.activeAccounts())

            // Accounts can be deactivated and renamed from version 4 on
            dao.updateActive(account.account.id, isActive = false)
            dao.updateDecoration(account.account.id, displayName = "Stabi", avatar = "avatar-fox")
            val changed = dao.accountById(account.account.id)
            assertEquals(false, changed?.isActive)
            assertEquals("Stabi", changed?.displayName)
            assertEquals("avatar-fox", changed?.avatar)
            assertTrue(dao.activeAccounts().isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun migrating4To5KeepsEverythingAndAddsEmptyBookmarkTables() = runTest {
        createVersion4WithAnAccountALoanAndACharge()

        helper.runMigrationsAndValidate(version = 5, migrations = listOf(MIGRATION_4_5)).use { db ->
            db.prepare("SELECT username, display_name, avatar, is_active FROM account").use { statement ->
                assertTrue(statement.step())
                assertEquals("A123456789", statement.getText(0))
                assertEquals("Reading Cat", statement.getText(1))
                assertEquals("avatar-fox", statement.getText(2))
                assertEquals(1L, statement.getLong(3))
                assertFalse(statement.step())
            }
            db.prepare("SELECT title FROM loan").use { statement ->
                assertTrue(statement.step())
                assertEquals("Effi Briest", statement.getText(0))
            }
            db.prepare("SELECT reason FROM charge").use { statement ->
                assertTrue(statement.step())
                assertEquals("Säumnisgebühr", statement.getText(0))
            }
            for (table in listOf("bookmark", "bookmark_info")) {
                db.prepare("SELECT COUNT(*) FROM $table").use { statement ->
                    assertTrue(statement.step())
                    assertEquals(table, 0L, statement.getLong(0))
                }
            }
        }
    }

    @Test
    fun theAppOpensADatabaseOfVersion4AndStoresBookmarks() = runTest {
        createVersion4WithAnAccountALoanAndACharge()

        val database = Room.databaseBuilder(context, BtlbDatabase::class.java, DATABASE_NAME)
            .addMigrations(*BtlbDatabase.MIGRATIONS.toTypedArray())
            .build()
        try {
            assertEquals("Effi Briest", database.accountDao().observeAccountsWithLoans().first().single().loans.single().title)

            val dao = database.bookmarkDao()
            val id = dao.insertIfAbsent(
                BookmarkEntity(
                    identifier = "M1",
                    libraryIdentifier = "BERLIN",
                    title = "Effi Briest",
                    author = "Theodor Fontane",
                    barcode = "M1",
                    isbn = null,
                    shelfMark = "DE 5 FON",
                    imageUrl = null,
                    createdAt = 1_000,
                    source = "LOAN",
                ),
                listOf(BookmarkInfoEntity(bookmarkId = 0, position = 0, label = "Standort", value = "Freihand")),
            )

            val stored = dao.observeBookmark(id).first()
            assertEquals("Effi Briest", stored?.bookmark?.title)
            assertEquals(listOf("Standort"), stored?.infos?.map { it.label })

            // The information goes with its bookmark
            dao.deleteBookmark(id)
            assertTrue(dao.observeBookmarks().first().isEmpty())
        } finally {
            database.close()
        }
    }

    /**
     * A database of version 4, as Step 5 left it (and Step 4 before it), with one account, one of
     * its loans and one of its charges
     */
    private suspend fun createVersion4WithAnAccountALoanAndACharge() {
        helper.createDatabase(version = 4).use { db ->
            db.execSQL(
                "INSERT INTO account (id, library_identifier, username, library_account_id, name, " +
                    "balance_cents, display_name, avatar, is_active) VALUES (1, 'BERLIN', " +
                    "'A123456789', 'A123456789', 'Erika Mustermann', 150, 'Reading Cat', " +
                    "'avatar-fox', 1)",
            )
            db.execSQL(
                "INSERT INTO loan (id, account_id, title, author, barcode, due_date, can_renew, " +
                    "renewals_count, renewal_token, locked_by_preorder, shelf_mark, volume, " +
                    "cover_url, extra_info) VALUES (1, 1, 'Effi Briest', 'Theodor Fontane', 'M1', " +
                    "${DUE_DATE.toEpochDay()}, 1, 1, 'urn:item:1', 0, 'DE 5 FON', NULL, NULL, NULL)",
            )
            db.execSQL(
                "INSERT INTO charge (id, account_id, reason, item, date, amount_cents) VALUES " +
                    "(1, 1, 'Säumnisgebühr', 'Effi Briest', ${DUE_DATE.toEpochDay()}, 150)",
            )
        }
    }

    /**
     * A database of version 3, as Step 3 left it, with one account, one of its loans and one of its
     * charges
     */
    private suspend fun createVersion3WithAnAccountALoanAndACharge() {
        helper.createDatabase(version = 3).use { db ->
            db.execSQL(
                "INSERT INTO account (id, library_identifier, username, library_account_id, name, " +
                    "balance_cents) VALUES (1, 'BERLIN', 'A123456789', 'A123456789', " +
                    "'Erika Mustermann', 150)",
            )
            db.execSQL(
                "INSERT INTO loan (id, account_id, title, author, barcode, due_date, can_renew, " +
                    "renewals_count, renewal_token, locked_by_preorder, shelf_mark, volume, " +
                    "cover_url, extra_info) VALUES (1, 1, 'Effi Briest', 'Theodor Fontane', 'M1', " +
                    "${DUE_DATE.toEpochDay()}, 1, 1, 'urn:item:1', 0, 'DE 5 FON', NULL, NULL, NULL)",
            )
            db.execSQL(
                "INSERT INTO charge (id, account_id, reason, item, date, amount_cents) VALUES " +
                    "(1, 1, 'Säumnisgebühr', 'Effi Briest', ${DUE_DATE.toEpochDay()}, 150)",
            )
        }
    }

    /** A database of version 2, as Step 2 left it, with one account and one of its loans */
    private suspend fun createVersion2WithAnAccountAndALoan() {
        helper.createDatabase(version = 2).use { db ->
            db.execSQL(
                "INSERT INTO account (id, library_identifier, username, library_account_id, name) " +
                    "VALUES (1, 'BERLIN', 'A123456789', 'A123456789', 'Erika Mustermann')",
            )
            db.execSQL(
                "INSERT INTO loan (id, account_id, title, author, barcode, due_date, can_renew, " +
                    "renewals_count, renewal_token, locked_by_preorder, shelf_mark, volume, " +
                    "cover_url, extra_info) VALUES (1, 1, 'Effi Briest', 'Theodor Fontane', 'M1', " +
                    "${DUE_DATE.toEpochDay()}, 1, 1, 'urn:item:1', 0, 'DE 5 FON', NULL, NULL, NULL)",
            )
        }
    }

    /** A database of version 1, as Step 1 left it, with one account and one of its loans */
    private suspend fun createVersion1WithAnAccountAndALoan() {
        helper.createDatabase(version = 1).use { db ->
            db.execSQL(
                "INSERT INTO account (id, library_identifier, username, library_account_id, name) " +
                    "VALUES (1, 'BERLIN', 'A123456789', 'A123456789', 'Erika Mustermann')",
            )
            db.execSQL(
                "INSERT INTO loan (id, account_id, title, author, barcode, due_date, can_renew, " +
                    "renewals_count, renewal_token, locked_by_preorder) VALUES (1, 1, " +
                    "'Effi Briest', 'Theodor Fontane', 'M1', ${DUE_DATE.toEpochDay()}, 1, 1, " +
                    "'urn:item:1', 0)",
            )
        }
    }

    private companion object {
        const val DATABASE_NAME = "migration-test.db"
        val DUE_DATE: LocalDate = LocalDate.of(2026, 11, 17)
    }
}
