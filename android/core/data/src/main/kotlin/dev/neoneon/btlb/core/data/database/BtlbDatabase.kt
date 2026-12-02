package dev.neoneon.btlb.core.data.database

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase

/**
 * BTLB's database (ADR 0007). It stays on the device and isn't backed up (ADR 0010).
 *
 * Every new version comes with a migration and a migration test from the previous version that
 * reached testers; its schema is exported to `core/data/schemas/`.
 */
@Database(
    entities = [AccountEntity::class, LoanEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class BtlbDatabase : RoomDatabase() {

    abstract fun accountDao(): AccountDao

    companion object {

        private const val FILE_NAME = "btlb.db"

        /** The database in the app's files. Create it once per process. */
        fun create(context: Context): BtlbDatabase =
            Room.databaseBuilder(context.applicationContext, BtlbDatabase::class.java, FILE_NAME)
                .build()
    }
}
