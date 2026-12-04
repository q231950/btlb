package dev.neoneon.btlb.widget

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The intents tapping a widget starts: `btlb://` links, explicit to this app */
@RunWith(AndroidJUnit4::class)
class WidgetLinksTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun aLoanOpensWithItsId() {
        val intent = WidgetLinks.loan(context, loanId = 42)

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("btlb://loan?id=42", intent.dataString)
        assertEquals(context.packageName, intent.`package`)
    }

    @Test
    fun theAccountsOpenWithoutParameters() {
        val intent = WidgetLinks.accounts(context)

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("btlb://accounts", intent.dataString)
        assertEquals(context.packageName, intent.`package`)
    }
}
