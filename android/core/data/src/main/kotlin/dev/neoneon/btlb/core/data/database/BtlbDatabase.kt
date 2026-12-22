package dev.neoneon.btlb.core.data.database

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration

/**
 * BTLB's database (ADR 0007). It stays on the device and isn't backed up (ADR 0010).
 *
 * Every new version comes with a migration and a migration test from the previous version that
 * reached testers; its schema is exported to `core/data/schemas/`.
 */
@Database(
    entities = [
        AccountEntity::class,
        LoanEntity::class,
        ChargeEntity::class,
        BookmarkEntity::class,
        BookmarkInfoEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class BtlbDatabase : RoomDatabase() {

    abstract fun accountDao(): AccountDao

    abstract fun bookmarkDao(): BookmarkDao

    companion object {

        private const val FILE_NAME = "btlb.db"

        /** Every migration, from version 1 on (see `Migrations.kt`) */
        val MIGRATIONS: List<Migration> = listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)

        /** The database in the app's files. Create it once per process. */
        fun create(context: Context): BtlbDatabase =
            Room.databaseBuilder(context.applicationContext, BtlbDatabase::class.java, FILE_NAME)
                .addMigrations(*MIGRATIONS.toTypedArray())
                .build()
    }
}
