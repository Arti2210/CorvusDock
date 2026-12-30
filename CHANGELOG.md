# Changelog

All notable changes to CorvusDock are documented here. Versions follow the `versionName` / `versionCode` values in `app/build.gradle.kts`.

## 0.3.0 (versionCode 3)

- **Android 10+ support (MH):** lowered `minSdk` to 29; version-gated APIs and hid unavailable features on older Android versions; manual Quick Settings tile instructions on Android 10-12.
- **Permissions and onboarding (MA):** Advanced Protection banner only on Android 16+ (API 36), Restricted settings guidance, OEM hints, and `QUERY_ADVANCED_PROTECTION_MODE`.
- **OEM shell support (MB):** quick-start cards for the top eight OEM shells and OEM permission-guide transitions with system fallbacks.
- **Service-off notification (MC):** one notification per accessibility service ON -> OFF transition, without a foreground service; optional `POST_NOTIFICATIONS`.
- **System gesture exclusion (MD):** excluded the system gesture area near the dock edge.
- **Brightness and rotation (ME):** when `WRITE_SETTINGS` is missing, open system settings instead of rejecting the action.
- **Text diagnostics (MF):** in-app diagnostics report (device, Android API, app version, package, service state, notifications, permissions and the last 50 `LocalLog` entries) shared via `ACTION_SEND` as text, without files or `INTERNET`.
- **Clear all (MG):** priority matching for Ukrainian, English and Russian descriptions, a single best candidate, at most one click, repeated scan allowed, normalized dashes/spaces and negative cases; calibration is not repeated.
- **Review fixes:** version set to `0.3.0`, documentation updated; build `testDebugUnitTest assembleDebug lintDebug` verified with 513 unit tests and no lint errors. Physical-device and Android 10-12 testing were not performed.

## 0.2.0 (versionCode 2)

- **Foundation (M00):** module hooks, single visibility arbiter, DataStore settings, manifest allowlist; fixed the 0.1 issue where the dock stayed visible on a turned-off/locked screen.
- **Size (M01):** 20-88 dp diameter, default 34 dp, live slider, default button and scaled shadow field.
- **Gestures and actions (M02):** gesture-to-action table, double tap (250 ms window), back, two back, home, recents, previous app, split screen where available, notification shade, quick settings, power menu, lock screen, screenshot with temporary hide, media keys, volume, torch, hide for 10 seconds and settings.
- **Gesture modes (M03):** Huawei and gesture modes, timings, gesture trainer, presets and reset to defaults.
- **Position and behavior (M04):** left/right or four-edge snapping, free mode, separate portrait/landscape memory, transparency, half-hide, keyboard lift, position lock, center reset, burn-in protection and no animations when the screen is off.
- **Appearance (M05):** ten skins, HSV/HEX colors, shapes (circle, squircle, hexagon, capsule), bevel, volume, shadow, highlight, emblems including a custom image via the system Photo Picker, and Material You.
- **Themes and language (M06):** seven app themes and Android 13+ locale support; Ukrainian only.
- **Permission wizard and diagnostics (M07):** step-by-step permission status, fix/open actions and a diagnostics screen without files or network.
- **Enable/disable (M08):** in-app toggle, Quick Settings tile with states, add-to-shade action and full disable via `disableSelf()` or `Settings.Secure` while preserving other accessibility services.
- **Clear background (M09):** recents flow, clear-button lookup by view id, content description and calibrated coordinates, with separate portrait/landscape calibration.
- **Remaining actions and dock menu (M10):** launch app, shortcut, brightness, rotation, split screen and a 4-8 slot dock menu (default 6).
- **Auto-hide and profiles (M11):** fullscreen video/game, landscape, lock screen and per-app hide/half-hide/transparency profiles through the visibility arbiter.
- **Feedback and system (M12):** haptics, sound (off by default), animation speed, respect for system animation settings, JSON export/import via SAF, reset with confirmation, local log without screen content, version display and settings search.
- **Improvements (M13):** hold hints, enlarged touch zone, crash guard, timers and night mode.
- **Advanced (M14):** gloves/rain mode, charge ring, 2-5 action macros, custom skin editor and smart position; all off by default.
- **N01:** edge sticking with slide behind the edge.
- **N02:** settings navigation drawer, separate section screens and initial section.
- **N03:** floating-window research; feature not added.
- **N04:** idle dimming to 20% after 15 seconds by default.
- **Settings:** DataStore Preferences schema, migration and corruption recovery; changes apply without a save button.

## 0.1 (versionName 0.1.0, versionCode 1)

- Initial accessibility service and dock drawn in a `TYPE_ACCESSIBILITY_OVERLAY` window.
- Default "Feather" / crow-wing look with a circular touch region.
- Gestures: tap = Back, hold and release = Home, hold and swipe left/right = Recents, drag to move.
- Onboarding/enable screen with service status; position clamped to screen bounds and restored across rotation and density changes.
- Adaptive vector launcher icon.
- Unit tests for gesture classification, position and touch-region math.
