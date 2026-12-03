package dev.neoneon.btlb.core.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A fee of an account, since version 3. Removing the account removes its charges.
 */
@Entity(
    tableName = "charge",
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
data class ChargeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** The [AccountEntity.id] of the account the charge belongs to */
    @ColumnInfo(name = "account_id")
    val accountId: Long,
    val reason: String,
    val item: String,
    /** The day of the charge ([java.time.LocalDate.toEpochDay]), `null` if there is none */
    val date: Long?,
    /** What is still owed, in cents ([dev.neoneon.btlb.core.model.Euros.cents]) */
    @ColumnInfo(name = "amount_cents")
    val amountCents: Long,
)
