# 8. Credential storage with Android Keystore and Tink

Date: 2026-12-02

## Status

Proposed

## Context

The library password is needed for every account update and renewal, because paper signs in each time. iOS keeps passwords in the keychain only (`Utilities/AccountCredentialStore.swift`, `KeychainManager.swift`); the App Store text promises that login details stay in the keychain "and nowhere else". Jetpack Security's `EncryptedSharedPreferences` is deprecated. Background workers must read passwords while the phone is locked after the first unlock, as iOS does with `NSFileProtectionCompleteUntilFirstUserAuthentication`.

## Decision

- Passwords are encrypted with **Tink** AEAD (AES-256-GCM), whose keyset is wrapped by a master key in the **Android Keystore** (hardware-backed where available). Ciphertexts are stored in a dedicated DataStore file keyed by account ID; the account ID is the associated data.
- The key does not require user authentication, so background refresh works after the first unlock.
- The credential file and the keyset stay on the device: the app has no backup at all (ADR 0010), and Keystore keys can't leave the device anyway, so copied ciphertexts would be useless.
- Deleting an account deletes its password. If decryption fails (key lost or invalidated by the system), the account asks for the password again instead of failing silently.
- Passwords are never logged, never put into crash reports, and are sent only to paper.

## Consequences

- Same promise as on iOS: credentials stay on the device, encrypted with a device key.
- On a new phone or after a reinstall, nothing comes back: people add their accounts again (ADR 0010).
- Tink is an additional dependency, maintained by Google.

## Alternatives considered

- **`EncryptedSharedPreferences`:** deprecated, with known keyset corruption problems.
- **Keystore without Tink:** possible with `Cipher` directly, but Tink handles key wrapping, nonces and formats correctly.
- **Credential Manager / Block Store:** meant for app sign-in credentials and backups, not for third-party library passwords used by background work.
