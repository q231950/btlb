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

/**
 * Version 3 (Step 3): charges. Accounts gain the total of their fees and get a table of charges;
 * both stay empty until the account is refreshed. Accounts and loans keep everything they had.
 */
val MIGRATION_2_3: Migration = Migration(startVersion = 2, endVersion = 3) { connection ->
    connection.execSQL("ALTER TABLE `account` ADD COLUMN `balance_cents` INTEGER")
    connection.execSQL(
        "CREATE TABLE IF NOT EXISTS `charge` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`account_id` INTEGER NOT NULL, `reason` TEXT NOT NULL, `item` TEXT NOT NULL, " +
            "`date` INTEGER, `amount_cents` INTEGER NOT NULL, FOREIGN KEY(`account_id`) " +
            "REFERENCES `account`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    )
    connection.execSQL(
        "CREATE INDEX IF NOT EXISTS `index_charge_account_id` ON `charge` (`account_id`)",
    )
}

/**
 * Version 4 (Step 4): several accounts. Accounts gain a name of their own, an avatar and whether
 * they are active. Accounts stored before keep everything they had, go by the account holder's
 * name as the library has it (what Step 3 showed above the loans), get the cat, iOS's avatar for
 * accounts without one, and stay active.
 *
 * The columns' defaults are only for the rows that are already there; Room compares no defaults
 * here, as the entity declares none.
 */
val MIGRATION_3_4: Migration = Migration(startVersion = 3, endVersion = 4) { connection ->
    connection.execSQL("ALTER TABLE `account` ADD COLUMN `display_name` TEXT NOT NULL DEFAULT ''")
    connection.execSQL("UPDATE `account` SET `display_name` = `name`")
    connection.execSQL(
        "ALTER TABLE `account` ADD COLUMN `avatar` TEXT NOT NULL DEFAULT 'avatar-cat'",
    )
    connection.execSQL("ALTER TABLE `account` ADD COLUMN `is_active` INTEGER NOT NULL DEFAULT 1")
}
