package dev.neoneon.btlb.core.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A library account signed in to on this device. The password is not stored here but in the
 * credential store (ADR 0008).
 *
 * An account is one username at one library, so signing in to it again updates it instead of
 * adding it twice.
 */
@Entity(
    tableName = "account",
    indices = [Index("library_identifier", "username", unique = true)],
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** paper's identifier of the library; libraries themselves aren't stored (ADR 0007) */
    @ColumnInfo(name = "library_identifier")
    val libraryIdentifier: String,
    val username: String,
    /** The account ID the library has for the account, see [dev.neoneon.btlb.core.model.Account] */
    @ColumnInfo(name = "library_account_id")
    val libraryAccountId: String,
    /** The name of the account holder as the library has it */
    val name: String,
    /**
     * The total of the account's fees in cents as the library sends it, see
     * [dev.neoneon.btlb.core.model.Balance.total], since version 3. `null` if the library sent no
     * balance or a total that can't be read, and for accounts not refreshed since version 3.
     */
    @ColumnInfo(name = "balance_cents")
    val balanceCents: Long? = null,
)
