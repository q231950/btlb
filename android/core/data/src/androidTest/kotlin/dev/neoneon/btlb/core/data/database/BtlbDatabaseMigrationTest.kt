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
