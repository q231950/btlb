package dev.neoneon.btlb.core.data.credentials

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The credential store as the app creates it, with Tink's keyset encrypted by a key in the
 * Android Keystore, on an emulator or device (ADR 0008, ADR 0013).
 */
@RunWith(AndroidJUnit4::class)
class TinkCredentialStoreKeystoreTest {

    private val accountId = 4711L

    @After
    fun tearDown() = runTest {
        store.deletePassword(accountId)
    }

    @Test
    fun aStoredPasswordCanBeReadAgain() = runTest {
        store.savePassword(accountId, "secret")

        assertEquals("secret", store.password(accountId))
    }

    @Test
    fun aDeletedPasswordIsGone() = runTest {
        store.savePassword(accountId, "secret")

        store.deletePassword(accountId)

        assertNull(store.password(accountId))
    }

    private companion object {
        /** One store for all tests, as DataStore allows one instance per file */
        val store: TinkCredentialStore by lazy {
            TinkCredentialStore.create(ApplicationProvider.getApplicationContext<Context>())
        }
    }
}
