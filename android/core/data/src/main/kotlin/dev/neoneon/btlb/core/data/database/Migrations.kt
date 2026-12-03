package dev.neoneon.btlb.core.data.database

import androidx.room3.migration.Migration
import androidx.sqlite.execSQL

// The migrations of BtlbDatabase, one per version (ADR 0007). Each has a test in
// BtlbDatabaseMigrationTest, from the version before, with the schemas in core/data/schemas.

/**
 * Version 2 (Step 2): the loan details. Loans keep everything they had; their details stay empty
 * until the account is refreshed.
 */
val MIGRATION_1_2: Migration = Migration(startVersion = 1, endVersion = 2) { connection ->
    connection.execSQL("ALTER TABLE `loan` ADD COLUMN `shelf_mark` TEXT")
    connection.execSQL("ALTER TABLE `loan` ADD COLUMN `volume` TEXT")
    connection.execSQL("ALTER TABLE `loan` ADD COLUMN `cover_url` TEXT")
    connection.execSQL("ALTER TABLE `loan` ADD COLUMN `extra_info` TEXT")
}
