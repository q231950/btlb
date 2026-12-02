package dev.neoneon.btlb.core.model

/**
 * A library BTLB knows, from paper's library list.
 *
 * Libraries aren't stored; accounts keep the [identifier] (ADR 0007).
 */
data class Library(
    /** paper's identifier of the library, for example `BERLIN` */
    val identifier: String,
    /** for example "Berlin" */
    val name: String,
    /** for example "Staatsbibliothek Preußischer Kulturbesitz" */
    val subtitle: String,
    /** Whether people can sign in to the library to see their loans */
    val enabledForLogin: Boolean,
    /** Whether the library's catalogue can be searched */
    val enabledForSearch: Boolean,
)
