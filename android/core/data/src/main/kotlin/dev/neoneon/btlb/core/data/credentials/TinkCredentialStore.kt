package dev.neoneon.btlb.core.data.credentials

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import com.google.crypto.tink.integration.android.AndroidKeystore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.util.Base64

/**
 * [CredentialStore] with Tink and the Android Keystore (ADR 0008).
 *
 * Passwords are encrypted with Tink AEAD (AES-256-GCM), with the account ID as associated data, so
 * a password can't be read as another account's. Tink's keyset is encrypted with a key in the
 * Android Keystore that can't leave the device and needs no user authentication, so background
 * refreshes can read passwords after the first unlock. Ciphertexts and the encrypted keyset are
 * kept in their own DataStore file, which isn't backed up (ADR 0010).
 *
 * If the keyset can't be decrypted any more, for example because the system dropped the Keystore
 * key, the stored passwords can't be either: they are removed and a new keyset is made, and the
 * accounts ask for their passwords again.
 *
 * @param dataStore the credential file; no other code may use it
 * @param keysetEncryption the AEAD that encrypts Tink's keyset: the Android Keystore key in the
 * app, a key in memory in JVM tests, where there is no Android Keystore
 * @param ioDispatcher where the Keystore and the encryption run, as they block
 */
class TinkCredentialStore(
    private val dataStore: DataStore<Preferences>,
    private val keysetEncryption: () -> Aead,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CredentialStore {

    private val mutex = Mutex()
    private var passwordEncryption: Aead? = null

    override suspend fun savePassword(accountId: Long, password: String) {
        val aead = passwordEncryption()
        val ciphertext = withContext(ioDispatcher) {
            aead.encrypt(password.toByteArray(Charsets.UTF_8), associatedData(accountId))
        }
        dataStore.edit { it[passwordKey(accountId)] = encode(ciphertext) }
    }

    override suspend fun password(accountId: Long): String? {
        val aead = passwordEncryption()
        val stored = dataStore.data.first()[passwordKey(accountId)] ?: return null

        val plaintext = withContext(ioDispatcher) {
            try {
                aead.decrypt(decode(stored), associatedData(accountId))
            } catch (e: GeneralSecurityException) {
                null
            } catch (e: IllegalArgumentException) {
                // not Base64
                null
            }
        }
        if (plaintext == null) {
            // it won't become readable again
            deletePassword(accountId)
            return null
        }
        return String(plaintext, Charsets.UTF_8)
    }

    override suspend fun deletePassword(accountId: Long) {
        dataStore.edit { it.remove(passwordKey(accountId)) }
    }

    /** Tink's AEAD for passwords, from the stored keyset or a new one */
    private suspend fun passwordEncryption(): Aead = mutex.withLock {
        passwordEncryption ?: loadOrCreateKeyset().also { passwordEncryption = it }
    }

    private suspend fun loadOrCreateKeyset(): Aead {
        val stored = dataStore.data.first()[KEYSET_KEY]

        val keyset = withContext(ioDispatcher) {
            AeadConfig.register()
            val encryption = keysetEncryption()
            val existing = stored?.let { readKeyset(it, encryption) }
            if (existing != null) {
                existing to null
            } else {
                val created = KeysetHandle.generateNew(
                    PredefinedAeadParameters.AES256_GCM,
                    RegistryConfiguration.get(),
                )
                val serialized = TinkProtoKeysetFormat.serializeEncryptedKeyset(
                    created,
                    encryption,
                    KEYSET_ASSOCIATED_DATA,
                    RegistryConfiguration.get(),
                )
                created to encode(serialized)
            }
        }

        val (handle, newKeyset) = keyset
        if (newKeyset != null) {
            // Passwords encrypted with a keyset that can't be read any more can't be read either.
            dataStore.edit { preferences ->
                preferences.clear()
                preferences[KEYSET_KEY] = newKeyset
            }
        }
        return withContext(ioDispatcher) {
            handle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        }
    }

    /** The stored keyset, or `null` if it can't be decrypted or read */
    private fun readKeyset(stored: String, encryption: Aead): KeysetHandle? = try {
        TinkProtoKeysetFormat.parseEncryptedKeyset(
            decode(stored),
            encryption,
            KEYSET_ASSOCIATED_DATA,
            RegistryConfiguration.get(),
        )
    } catch (e: GeneralSecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    companion object {

        private const val FILE_NAME = "credentials"
        private const val MASTER_KEY_ALIAS = "btlb_credentials_master_key"

        private val KEYSET_KEY = stringPreferencesKey("keyset")
        private val KEYSET_ASSOCIATED_DATA = "btlb-credentials-keyset".toByteArray(Charsets.UTF_8)

        private fun passwordKey(accountId: Long) = stringPreferencesKey("password.$accountId")

        private fun associatedData(accountId: Long) =
            "btlb-account-$accountId".toByteArray(Charsets.UTF_8)

        /**
         * The credential store of the app, in the file `credentials.preferences_pb`, with its
         * keyset encrypted by a key in the Android Keystore. Create it once per process, as
         * DataStore allows only one instance per file.
         */
        fun create(context: Context): TinkCredentialStore {
            val dataStore = PreferenceDataStoreFactory.create(
                produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
            )
            return TinkCredentialStore(dataStore, keysetEncryption = ::androidKeystoreAead)
        }

        /** The Android Keystore key that encrypts Tink's keyset, made the first time */
        private fun androidKeystoreAead(): Aead {
            if (!AndroidKeystore.hasKey(MASTER_KEY_ALIAS)) {
                AndroidKeystore.generateNewAes256GcmKey(MASTER_KEY_ALIAS)
            }
            return AndroidKeystore.getAead(MASTER_KEY_ALIAS)
        }
    }
}

// Base64 without line breaks, to keep bytes as text in DataStore
private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

private fun decode(text: String): ByteArray = Base64.getDecoder().decode(text)
