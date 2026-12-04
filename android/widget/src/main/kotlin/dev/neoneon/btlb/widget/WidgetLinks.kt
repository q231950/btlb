package dev.neoneon.btlb.widget

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * The links tapping a widget opens, as `btlb://` links for the app's activity, which reads them
 * (`AppLink` in the app module): a loan opens its details, anything else the list of accounts.
 * They are explicit to this app, so no other app can answer them.
 */
object WidgetLinks {

    /** Opens the loan with the given ID on this device, as `btlb://loan?id=42` */
    fun loan(context: Context, loanId: Long): Intent =
        view(context, Uri.Builder().scheme("btlb").authority("loan").appendQueryParameter("id", loanId.toString()).build())

    /** Opens the list of accounts, as `btlb://accounts`, where accounts are added and activated */
    fun accounts(context: Context): Intent =
        view(context, Uri.Builder().scheme("btlb").authority("accounts").build())

    private fun view(context: Context, uri: Uri): Intent =
        Intent(Intent.ACTION_VIEW, uri)
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
