# 6. paper changes for Android builds

Date: 2026-12-02

## Status

Accepted. Implemented in q231950/paper#25 (`c4224a1`) and paper#26 (`2a31c75`), both on paper's `main`; the `Packages/shared/paper` submodule points at `2a31c75`.

## Context

Before this decision paper built for Apple platforms only. On `main` (`78840d8`, the commit the submodule pointed at then):

- `paper/Cargo.toml` has `crate-type = ["staticlib", "lib"]`. Android loads shared libraries, so it needs a `cdylib`.
- `reqwest` 0.11 uses its default features, so TLS is `native-tls`, which on Android means cross-compiling and shipping OpenSSL.
- `async-openai` (used only by `Recommender`, which the iOS app doesn't call; iOS uses its own neoneon.dev client) brings `reqwest` 0.13 with `rustls-platform-verifier`, which on Android must be initialised through JNI with an Android `Context` before use.
- The root `Makefile` has a `prepare-android` target (Rust targets for the four Android ABIs and `x86_64-unknown-linux-gnu`), but nothing builds for Android.
- There is no `uniffi.toml`, so Kotlin would get uniffi's default package.
- `Library::search_api()` is a Rust method on a record, which uniffi doesn't export; iOS re-implements it in `PaperMapper.swift`.
- Google Play requires native libraries to support 16 KB memory pages for apps targeting Android 15 and later.

## Decision

Step 0 of the plan changes paper, keeping everything the iOS app uses as it is:

1. `crate-type = ["staticlib", "cdylib", "lib"]`.
2. `reqwest` with `default-features = false`; `native-tls` for non-Android targets (the current behaviour) and `rustls-tls` (bundled web PKI roots) for `target_os = "android"`, through target-specific dependency tables.
3. Cargo feature `openai-recommender`, default on, gating `api/recommender.rs` and `async-openai`. The Android build disables it.
4. `paper/uniffi.toml` with `[bindings.kotlin] package_name = "dev.neoneon.paper"` and `cdylib_name = "paper"`.
5. `#[uniffi::export] fn library_search_api(library: Library) -> API`.
6. `paper/Makefile` targets `android`, `android-release` (cargo-ndk for `arm64-v8a`, `armeabi-v7a`, `x86_64`, then `uniffi-bindgen generate --library ... --language kotlin`) and `host` (for JVM tests); 16 KB page alignment of the `.so` files.
7. `prepare-android` also installs `cargo-ndk`.
8. A JVM smoke test, `kotlin-smoke-test/`, that loads the host library and calls `LibraryList().libraries()`.
9. README section on the Kotlin bindings.

There is no Android CI job in paper (ADR 0014). Building the Android libraries and bindings, checking their 16 KB alignment (`llvm-readelf -l`) and running the smoke test are done locally; paper's existing `cargo build` and `cargo test` workflow stays as it is.

## Consequences

- iOS keeps `native-tls` and its API; the only API addition is `library_search_api`. This must be confirmed with `make apple` and an Xcode build, which can't run on Linux.
- With the `cdylib`, rustc links a dylib for iOS too, by default for iOS 10, which lacks `___chkstk_darwin` that aws-lc-sys needs. `make apple` and `make apple-release` therefore set the deployment targets of `Package.swift` (iOS 13, macOS 10.15) (paper#26).
- Android uses a different TLS stack than iOS. Servers with incomplete certificate chains can fail on Android only; Step 1 checks every library system.
- Android doesn't get the OpenAI recommender, which no app uses. The neoneon client planned for Step 11 is separate (ADR 0016).
- `x86` (32-bit emulators) is not built; `prepare-android` may keep installing the target.

## Alternatives considered

- **Vendored OpenSSL for Android:** no TLS difference between platforms, but a heavier, slower and more fragile cross-compile, and OpenSSL security updates become ours.
- **`rustls-platform-verifier` for Android too:** uses Android's trust store (and user-installed CAs), but needs JNI initialisation from Kotlin and its Maven component. A possible later improvement if certificate problems show up.
- **rustls everywhere:** simpler configuration, but changes iOS's TLS behaviour without need.
