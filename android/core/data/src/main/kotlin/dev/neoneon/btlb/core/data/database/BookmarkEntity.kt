package dev.neoneon.btlb.core.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Relation

/**
 * A bookmark of a loan or a search result, since version 5 (the fields of iOS's Core Data `EDItem`
 * that are used). It belongs to no account and no loan: it keeps what was known when it was saved.
 *
 * An item is bookmarked once: the same identifier at the same library is the same bookmark.
 */
@Entity(
    tableName = "bookmark",
    indices = [Index("library_identifier", "identifier", unique = true)],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** A loan's barcode or a search result's number, see [dev.neoneon.btlb.core.model.Bookmark.identifier] */
    val identifier: String,
    /** paper's identifier of the library, `""` if unknown */
    @ColumnInfo(name = "library_identifier")
    val libraryIdentifier: String,
    val title: String,
    val author: String?,
    val barcode: String?,
    val isbn: String?,
    @ColumnInfo(name = "shelf_mark")
    val shelfMark: String?,
    @ColumnInfo(name = "image_url")
    val imageUrl: String?,
    /** When the bookmark was saved, in milliseconds since the epoch */
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    /** [dev.neoneon.btlb.core.model.BookmarkSource.name] */
    val source: String,
)

/**
 * What a library said about a bookmarked item, one label and value (iOS's `InfoPair`), since
 * version 5. Removing the bookmark removes them.
 */
@Entity(
    tableName = "bookmark_info",
    foreignKeys = [
        ForeignKey(
            entity = BookmarkEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookmark_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookmark_id")],
)
data class BookmarkInfoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "bookmark_id")
    val bookmarkId: Long,
    /** The place in the library's order, from 0 */
    val position: Int,
    val label: String,
    val value: String,
)

/** A bookmark with its information, as Room loads it. The information comes in no particular order. */
data class BookmarkWithInfos(
    @Embedded
    val bookmark: BookmarkEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["bookmark_id"])
    val infos: List<BookmarkInfoEntity>,
)
