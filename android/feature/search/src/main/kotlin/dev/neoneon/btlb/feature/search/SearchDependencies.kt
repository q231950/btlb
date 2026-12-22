package dev.neoneon.btlb.feature.search

import dev.neoneon.btlb.core.data.BookmarkRepository
import dev.neoneon.btlb.core.data.search.SearchStore
import dev.neoneon.btlb.core.paper.PaperGateway
import java.time.Clock

/**
 * What the search screens need from the app's container (manual dependency injection, ADR 0004).
 * The app's `AppContainer` implements it; tests pass their own with fakes.
 */
interface SearchDependencies {

    /** Searches catalogues and loads result details, through paper */
    val paperGateway: PaperGateway

    /** The recent searches and the library searches are made in */
    val searchStore: SearchStore

    /** The bookmarks, which a result's details bookmark the result in */
    val bookmarkRepository: BookmarkRepository

    /** Dates the searches in the history */
    val clock: Clock
}
