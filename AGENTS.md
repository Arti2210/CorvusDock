# AGENTS.md

Rules for AI agents working on CorvusDock (Android, Kotlin, Jetpack Compose). Follow the code, `docs/` and `README.md` as the source of truth.

**Українською:** правила для ШІ-агентів: факти лише з коду й `docs/`, збірка й тести обов'язкові, без `INTERNET`, без заглушок, ключі не комітити.

## Build and verification

- Requirements: JDK 21, Android SDK with `compileSdk 37`, `targetSdk 36`, `minSdk 29`; Gradle wrapper 9.7.1.
- Run the required checks after code changes:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

- `lintDebug` must report no errors. Guard APIs above `minSdk 29` with `SDK_INT` checks or AndroidX compat APIs.
- Gradle is not needed for documentation-only changes.
- Do not claim a device check, Android 10-12 check or release build was performed unless it was actually run.
- CI runs on JDK 21 with `contents: read`, no secrets and no release signing.

## Code and tests

- Work only from facts in the code, `docs/` and `git log`; do not invent features, devices, emails, SLAs or behavior.
- No stubs, `TODO`s or non-working menu items: every item works or is not present.
- Keep modules isolated: `feature/*` modules do not import each other, `core` does not import `feature.*`, and `Features.kt` is the composition root. `BoundaryTest` must stay green.
- Add pure JUnit tests for new logic. Add characterization tests before changing existing behavior; keep `docs/BEHAVIOR.md` behavior unchanged unless the task explicitly changes it.
- User-facing strings stay Ukrainian in `res/values/`; do not create `values-en`.
- Keep changes minimal and within the requested scope. Do not revert or overwrite unrelated uncommitted changes.

## Permissions, privacy and security

- Do not add the `INTERNET` permission, `CAMERA`, `QUERY_ALL_PACKAGES`, new libraries or new permissions without an explicit requirement. The app has no ads, analytics or third-party SDKs.
- Keep the manifest allowlist and `android:allowBackup="false"`. Do not set `isAccessibilityTool`.
- `WRITE_SECURE_SETTINGS` is granted only via ADB and is never requested from the UI.
- Do not store or log screen content. Diagnostics are shared as plain text via `ACTION_SEND`, without files or network access.
- Never commit keystores, `*.jks`, `keystore.properties`, passwords, `local.properties`, APKs or other secrets. Release signing stays external; do not build or configure release signing in CI.
- Do not include machine-specific paths, server details or private credentials in files or commits.

## Git and docs

- Do not push, force-push, tag or rewrite history unless explicitly requested. Do not create commits unless asked.
- Update `CHANGELOG.md` and relevant `docs/` when behavior changes. Do not create a `LICENSE` file or modify `README*` unless explicitly requested.
