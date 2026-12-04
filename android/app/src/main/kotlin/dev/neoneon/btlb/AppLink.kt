package dev.neoneon.btlb

import android.content.Intent
import android.net.Uri

/**
 * A `btlb://` link that was opened, which the navigation follows. A new link has a new [id], so the
 * same link can be opened again.
 *
 * `btlb://search?query=...` is iOS's link ([SearchLink]); the others are Android's own, for what
 * the home screen widgets open (Step 9): `btlb://loan?id=...` and `btlb://accounts`.
 */
sealed interface AppLink {
    val id: Long
}

/** Opens the details of the loan with the given ID on this device */
data class LoanLink(val loanId: Long, override val id: Long) : AppLink

/** Opens the list of accounts, from wherever the app is */
data class AccountsLink(override val id: Long) : AppLink

/**
 * The ID of the loan in a `btlb://loan?id=...` link, `null` for other links and for links whose ID
 * isn't the ID of a stored loan (a number above zero).
 */
internal fun loanIdFrom(uri: Uri): Long? {
    if (uri.scheme != "btlb" || uri.host != "loan") return null

    return uri.getQueryParameter("id")?.toLongOrNull()?.takeIf { it > 0 }
}

/** Whether the link is `btlb://accounts` */
internal fun isAccountsLink(uri: Uri): Boolean = uri.scheme == "btlb" && uri.host == "accounts"

/** The link this intent opens, `null` if it opens none of BTLB's links. */
internal fun Intent.appLink(id: Long = System.nanoTime()): AppLink? {
    if (action != Intent.ACTION_VIEW) return null

    searchLink(id)?.let { return it }
    val uri = data ?: return null
    loanIdFrom(uri)?.let { return LoanLink(loanId = it, id = id) }
    return if (isAccountsLink(uri)) AccountsLink(id) else null
}
