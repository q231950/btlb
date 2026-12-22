package dev.neoneon.btlb.core.data

import dev.neoneon.btlb.core.data.database.BookmarkDao
import dev.neoneon.btlb.core.data.database.infoEntities
import dev.neoneon.btlb.core.data.database.toEntity
import dev.neoneon.btlb.core.data.database.toModel
import dev.neoneon.btlb.core.model.Bookmark
import dev.neoneon.btlb.core.model.BookmarkDraft
import dev.neoneon.btlb.core.model.BookmarkKey
import dev.neoneon.btlb.core.model.bookmarkOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock

/**
 * The bookmarks on this device (ADR 0004), the counterpart of iOS's `BookmarkService`. Room is the
 * single source of truth: screens observe bookmarks here, and bookmarking and removing write into
 * Room. Bookmarks need no library and no network; they keep what was known when they were saved.
 */
class BookmarkRepository(
    private val bookmarkDao: BookmarkDao,
    private val clock: Clock = Clock.systemDefaultZone(),
) {

    /** Every bookmark with its information, sorted as iOS does ([bookmarkOrder]) */
    fun observeBookmarks(): Flow<List<Bookmark>> =
        bookmarkDao.observeBookmarks().map { bookmarks ->
            bookmarks.map { it.toModel() }.sortedWith(bookmarkOrder)
        }

    /** The bookmark with the given ID, `null` while there is none, for example once it is removed */
    fun observeBookmark(id: Long): Flow<Bookmark?> =
        bookmarkDao.observeBookmark(id).map { it?.toModel() }

    /** Whether the item is bookmarked at the library; follows bookmarks being saved and removed */
    fun observeIsBookmarked(libraryIdentifier: String, identifier: String): Flow<Boolean> =
        bookmarkDao.observeIsBookmarked(libraryIdentifier, identifier).distinctUntilChanged()

    /** The keys of all bookmarks, to tell which items in a list are bookmarked */
    fun observeKeys(): Flow<Set<BookmarkKey>> =
        bookmarkDao.observeKeys()
            .map { rows -> rows.map { BookmarkKey(it.libraryIdentifier, it.identifier) }.toSet() }
            .distinctUntilChanged()

    /**
     * Saves a bookmark. An item that is bookmarked at its library already isn't bookmarked twice;
     * the bookmark that is there stays as it is.
     *
     * @return the ID of the bookmark
     */
    suspend fun add(draft: BookmarkDraft): Long =
        bookmarkDao.insertIfAbsent(draft.toEntity(createdAt = clock.instant()), draft.infoEntities())

    /** Removes the bookmark with the given ID. Does nothing if it is gone. */
    suspend fun remove(id: Long) {
        bookmarkDao.deleteBookmark(id)
    }

    /**
     * Bookmarks the item if it isn't bookmarked and removes the bookmark if it is, as the bookmark
     * buttons do (`toggleBookmarked` on iOS).
     *
     * @return whether the item is bookmarked now
     */
    suspend fun toggle(draft: BookmarkDraft): Boolean {
        if (bookmarkDao.deleteByIdentifier(draft.libraryIdentifier, draft.identifier)) return false

        add(draft)
        return true
    }
}
