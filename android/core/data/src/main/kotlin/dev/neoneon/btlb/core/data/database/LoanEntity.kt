package dev.neoneon.btlb.core.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A loan of an account. Removing the account removes its loans.
 */
@Entity(
    tableName = "loan",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("account_id")],
)
data class LoanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** The [AccountEntity.id] of the account the loan belongs to */
    @ColumnInfo(name = "account_id")
    val accountId: Long,
    val title: String,
    val author: String,
    val barcode: String,
    /** The due date as a day ([java.time.LocalDate.toEpochDay]), `null` if there is none */
    @ColumnInfo(name = "due_date")
    val dueDate: Long?,
    @ColumnInfo(name = "can_renew")
    val canRenew: Boolean,
    @ColumnInfo(name = "renewals_count")
    val renewalsCount: Int,
    @ColumnInfo(name = "renewal_token")
    val renewalToken: String?,
    @ColumnInfo(name = "locked_by_preorder")
    val lockedByPreorder: Boolean,
    // The details, since version 2. Loans stored before have none until the next refresh.
    @ColumnInfo(name = "shelf_mark")
    val shelfMark: String? = null,
    val volume: String? = null,
    @ColumnInfo(name = "cover_url")
    val coverUrl: String? = null,
    /**
     * The extra information as a JSON array of objects with `label` and `value`, `null` if there
     * is none. It is only ever shown with its loan, never queried, so it needs no table of its own.
     */
    @ColumnInfo(name = "extra_info")
    val extraInfo: String? = null,
)
