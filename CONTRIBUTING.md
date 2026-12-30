# Contributing to CorvusDock

CorvusDock is an Android app written in Kotlin with Jetpack Compose. The UI is Ukrainian, and the app works without the `INTERNET` permission.

**Українською:** внески вітаються; зміни мають відповідати коду й документації, збиратися без помилок і не додавати `INTERNET`, заглушок чи секретів.

## Requirements

- JDK 21
- Android SDK with `compileSdk 37`, `targetSdk 36`, `minSdk 29`; set `ANDROID_HOME` to the installed SDK
- Gradle wrapper 9.7.1 (`./gradlew`)

## Build and checks

Run the same checks as CI:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

Release builds use an external signing configuration and are not part of CI. Never commit keystores, `*.jks`, `keystore.properties`, passwords, `local.properties` or APKs.

## Project rules

- Work only from facts in the code, `docs/` and the current behavior; do not invent features or claims.
- Do not add stubs, `TODO`s or non-working menu items: each item works or is not present.
- Do not add the `INTERNET` permission, `CAMERA`, `QUERY_ALL_PACKAGES`, new libraries or new permissions without an explicit need. The manifest allowlist is documented in `docs/BRIEF_FULL.md` and `SECURITY.md`.
- Do not set `isAccessibilityTool`; keep `android:allowBackup="false"`.
- Keep modules isolated: `feature/*` modules do not import each other, `core` does not import `feature.*`, and `Features.kt` is the composition root. `BoundaryTest` enforces this.
- Preserve existing behavior unless the change explicitly targets it. Add pure JUnit tests for new logic and characterization tests before changing existing behavior.
- Guard API calls above `minSdk 29` with `SDK_INT` checks or AndroidX compat APIs; `lintDebug` must report no errors.
- Keep user-facing strings in Ukrainian under `res/values/`; do not create `values-en`.
- Keep diagnostics and logs free of screen content; diagnostics are shared as text via `ACTION_SEND`, without files or network access.
- Update `CHANGELOG.md` and relevant `docs/` when behavior changes.
- Do not commit secrets, signing keys or machine-specific paths. Do not force-push or rewrite shared history.

## Pull requests

Describe what changed and how it was tested. Note any checks that were not performed on a physical device or emulator. Use the pull request template.
