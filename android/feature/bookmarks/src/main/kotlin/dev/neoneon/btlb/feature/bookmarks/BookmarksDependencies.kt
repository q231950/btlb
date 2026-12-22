package dev.neoneon.btlb.feature.bookmarks

import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.paper.PaperGateway

/**
 * What the bookmark screens need from the app's container (manual dependency injection, ADR 0004).
 * The app's `AppContainer` implements it; tests pass their own with fakes.
 */
interface BookmarksDependencies {

    /** The bookmarks; the screens follow it */
    val bookmarkRepository: BookmarkRepository

    /** For paper's library list, to name the library of each bookmark */
    val paperGateway: PaperGateway
}
