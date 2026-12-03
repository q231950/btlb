package dev.neoneon.btlb.core.data.credentials

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

/**
 * [TinkCredentialStore] on Robolectric, with its DataStore file in a temporary folder.
 *
 * Robolectric has no Android Keystore, so Tink's keyset is encrypted here with a key in memory
 * instead of the Keystore key. Everything else is what the app does.
 */
@RunWith(AndroidJUnit4::class)
class TinkCredentialStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** Stands in for the Android Keystore key */
    private val masterKey: Aead = newAead()

    private fun TestScope.dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "credentials.preferences_pb")
        }

    private fun TestScope.store(
        dataStore: DataStore<Preferences>,
        keysetEncryption: Aead = masterKey,
    ) = TinkCredentialStore(
        dataStore = dataStore,
        keysetEncryption = { keysetEncryption },
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun aStoredPasswordCanBeReadAgain() = runTest {
        val store = store(dataStore())

        store.savePassword(accountId = 1, password = "secret")

        assertEquals("secret", store.password(accountId = 1))
    }

    @Test
    fun passwordsWithAnyCharactersCanBeReadAgain() = runTest {
        val store = store(dataStore())
        val password = "Grüße, 図書館 € \"' \\"

        store.savePassword(accountId = 1, password = password)

        assertEquals(password, store.password(accountId = 1))
    }

    @Test
    fun eachAccountHasItsOwnPassword() = runTest {
        val store = store(dataStore())

        store.savePassword(accountId = 1, password = "first")
        store.savePassword(accountId = 2, password = "second")

        assertEquals("first", store.password(accountId = 1))
        assertEquals("second", store.password(accountId = 2))
    }

    @Test
    fun savingAgainReplacesThePassword() = runTest {
        val store = store(dataStore())

        store.savePassword(accountId = 1, password = "old")
        store.savePassword(accountId = 1, password = "new")

        assertEquals("new", store.password(accountId = 1))
    }

    @Test
    fun anAccountWithoutPasswordHasNone() = runTest {
        val store = store(dataStore())

        assertNull(store.password(accountId = 1))
    }

    @Test
    fun aDeletedPasswordIsGone() = runTest {
        val store = store(dataStore())
        store.savePassword(accountId = 1, password = "secret")
        store.savePassword(accountId = 2, password = "other")

        store.deletePassword(accountId = 1)

        assertNull(store.password(accountId = 1))
        assertEquals("other", store.password(accountId = 2))
    }

    @Test
    fun passwordsAreStoredEncrypted() = runTest {
        val dataStore = dataStore()
        val store = store(dataStore)

        store.savePassword(accountId = 1, password = "secret")

        val stored = dataStore.data.first().asMap().values.map { it.toString() }
        assertEquals(2, stored.size)
        assertFalse(stored.any { it.contains("secret") })
        assertFalse(File(folder.root, "credentials.preferences_pb").readText().contains("secret"))
    }

    @Test
    fun anotherStoreWithTheSameKeyReadsThePasswords() = runTest {
        val dataStore = dataStore()
        store(dataStore).savePassword(accountId = 1, password = "secret")

        // as after the app was started again: the keyset is read from the file
        val storeAfterRestart = store(dataStore)

        assertEquals("secret", storeAfterRestart.password(accountId = 1))
    }

    @Test
    fun aPasswordCantBeReadAsAnotherAccounts() = runTest {
        val dataStore = dataStore()
        val store = store(dataStore)
        store.savePassword(accountId = 1, password = "secret")

        // the ciphertext of account 1 copied to account 2
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("password.2")] =
                preferences[stringPreferencesKey("password.1")]!!
        }

        assertNull(store.password(accountId = 2))
        assertEquals("secret", store.password(accountId = 1))
    }

    @Test
    fun withoutTheKeyThePasswordsAreGoneAndNewOnesCanBeStored() = runTest {
        val dataStore = dataStore()
        store(dataStore).savePassword(accountId = 1, password = "secret")

        // as after the system dropped the Keystore key
        val storeWithNewKey = store(dataStore, keysetEncryption = newAead())

        assertNull(storeWithNewKey.password(accountId = 1))
        storeWithNewKey.savePassword(accountId = 1, password = "entered again")
        assertEquals("entered again", storeWithNewKey.password(accountId = 1))
        assertNotNull(dataStore.data.first()[stringPreferencesKey("keyset")])
    }

    private companion object {

        fun newAead(): Aead {
            AeadConfig.register()
            return KeysetHandle
                .generateNew(PredefinedAeadParameters.AES256_GCM, RegistryConfiguration.get())
                .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        }
    }
}
