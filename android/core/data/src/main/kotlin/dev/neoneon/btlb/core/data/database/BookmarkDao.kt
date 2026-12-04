package dev.neoneon.btlb.core.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Bookmarks with their information. Screens observe the Flows; saving writes a bookmark and its
 * information in one transaction (ADR 0004).
 */
@Dao
abstract class BookmarkDao {

    /** Every bookmark with its information, in the order they were saved */
    @Transaction
    @Query("SELECT * FROM bookmark ORDER BY id")
    abstract fun observeBookmarks(): Flow<List<BookmarkWithInfos>>

    /** The bookmark with the given ID, `null` while there is none */
    @Transaction
    @Query("SELECT * FROM bookmark WHERE id = :id")
    abstract fun observeBookmark(id: Long): Flow<BookmarkWithInfos?>

    /** Whether the item is bookmarked at the library; follows bookmarks being saved and removed */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM bookmark WHERE library_identifier = :libraryIdentifier " +
            "AND identifier = :identifier)",
    )
    abstract fun observeIsBookmarked(libraryIdentifier: String, identifier: String): Flow<Boolean>

    /** The library and identifier of every bookmark, to tell which loans are bookmarked */
    @Query("SELECT library_identifier, identifier FROM bookmark")
    abstract fun observeKeys(): Flow<List<BookmarkKeyRow>>

    @Query(
        "SELECT * FROM bookmark WHERE library_identifier = :libraryIdentifier " +
            "AND identifier = :identifier",
    )
    abstract suspend fun bookmarkByIdentifier(libraryIdentifier: String, identifier: String): BookmarkEntity?

    @Insert
    abstract suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Insert
    abstract suspend fun insertInfos(infos: List<BookmarkInfoEntity>)

    /** Removes the bookmark; its information goes with it. */
    @Query("DELETE FROM bookmark WHERE id = :id")
    abstract suspend fun deleteBookmark(id: Long)

    /**
     * Saves a bookmark with its information, unless the item is bookmarked at its library already.
     *
     * @param infos the information, whose [BookmarkInfoEntity.bookmarkId] is set here
     * @return the ID of the new bookmark, or of the one that was there
     */
    @Transaction
    open suspend fun insertIfAbsent(bookmark: BookmarkEntity, infos: List<BookmarkInfoEntity>): Long {
        bookmarkByIdentifier(bookmark.libraryIdentifier, bookmark.identifier)?.let { return it.id }

        val id = insertBookmark(bookmark.copy(id = 0))
        insertInfos(infos.map { it.copy(id = 0, bookmarkId = id) })
        return id
    }

    /**
     * Removes the bookmark of the item at the library, if there is one.
     *
     * @return whether a bookmark was removed
     */
    @Transaction
    open suspend fun deleteByIdentifier(libraryIdentifier: String, identifier: String): Boolean {
        val bookmark = bookmarkByIdentifier(libraryIdentifier, identifier) ?: return false
        deleteBookmark(bookmark.id)
        return true
    }
}

/** The library and identifier of a bookmark, as [BookmarkDao.observeKeys] reads them */
data class BookmarkKeyRow(
    @ColumnInfo(name = "library_identifier")
    val libraryIdentifier: String,
    val identifier: String,
)
