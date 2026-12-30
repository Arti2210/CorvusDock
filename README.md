**English** | [Українська](README.uk.md)

<p align="center">
  <img src="docs/assets/banner.svg" alt="CorvusDock — floating navigation button for Android" width="100%">
</p>

<p align="center">
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin 2.4.21" src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Version 0.3.0" src="https://img.shields.io/badge/version-0.3.0-F59E0B">
  <img alt="No INTERNET permission" src="https://img.shields.io/badge/INTERNET-not%20requested-2EA44F">
</p>

CorvusDock is a personal Android app in the spirit of the Huawei Navigation Dock: a floating navigation button — tap for **Back**, hold and release for **Home**, hold and drag sideways for **Recents**, drag to move the button. The circle is drawn by the `AccessibilityService` itself in a `TYPE_ACCESSIBILITY_OVERLAY` window, so no "display over other apps" permission and no permanent notification are needed.

There are no ads, no analytics, no third-party SDKs and no `INTERNET` permission. The interface is Ukrainian; strings live in resources, so more languages can be added through `res/values-xx` and `localeConfig` (the in-app language picker is available on Android 13+).

Current version in the code: `0.3.0` (`versionCode 3`), `applicationId ua.corvus.dock`, `minSdk 29` (Android 10+). Turning an open app into a small floating window (HyperOS style) is not implemented — the check of public Android and HyperOS APIs is written down in [`docs/modules/N03.md`](docs/modules/N03.md).

## Contents

- [Overview](#overview)
- [Features](#features)
- [Default gestures](#default-gestures)
- [Design mockup](#design-mockup)
- [Requirements](#requirements)
- [Permissions](#permissions)
- [Privacy](#privacy)
- [Installation and enabling](#installation-and-enabling)
- [Shell compatibility](#shell-compatibility)
- [Building](#building)
- [Project structure](#project-structure)
- [Documentation](#documentation)
- [Verification and limitations](#verification-and-limitations)

## Overview

The circle lives in an accessibility overlay window: its position stays inside the screen with system insets taken into account, it can be dragged, the position survives configuration changes, and it is hidden on a switched-off or locked screen. Settings are stored in DataStore Preferences with a schema, migration and default restoration after a corrupted file; changes apply immediately, without a "Save" button, and the home screen shows a live preview of the circle.

Settings are grouped in a side menu with search and live statuses; each section opens on its own screen.

## Features

### Service and circle

| Feature | Details |
|---|---|
| Accessibility service and circle (M00) | Drawn by the service in a `TYPE_ACCESSIBILITY_OVERLAY` window — no overlay permission and no permanent notification. Position is clamped to the screen with system insets, dragging is supported, the position is kept across configuration changes, the circle is hidden on an off or locked screen. |
| Size (M01) | Diameter 20–88 dp, default 34 dp; slider with a number field and a "Default" button; changes apply instantly; the shadow field scales together with the circle. |
| Edge snapping (N01) | The window shifts over the edge (shadow/glow padding and an 8% diameter overlap are taken into account); snapping happens only at `x == bounds.minX/maxX` with a 0 dp inset. Modes: free, left/right, four edges; the edge and the height percentage are stored separately for portrait and landscape. |
| Dimming without touch (N04) | Idle opacity 0.2 (20%), active 1.0, delay 15 s (range 0.5–60 s). |
| Settings and navigation (N02) | DataStore Preferences with a schema, migration and restoration of defaults after a broken file; side menu with a header preview, search and current statuses, separate screens per section, live circle preview on the home screen. |

### Gestures and actions

| Feature | Details |
|---|---|
| Gesture → action table (M02) | Editable mapping in the "Жести" (Gestures) section; double tap with a 250 ms window (if it is mapped to "Nothing", a single tap fires without delay), hold + four directions, torch, media keys, volume, screenshot with the circle temporarily hidden, "hide for 10 seconds", reset to defaults. Dragging is never assigned — it always moves the circle. |
| Recognition (M03) | Shared gesture models in the `gesture` package: modes "Huawei" and "Жести" (Gestures), timings with defaults and ranges (see below); the `feature/gestures` module holds the recognizer, modes, timings and a gesture training pad; presets "Huawei" and "Reset to standard gestures". |
| Action catalog | 26 actions in four groups — see the table below. |
| Circle menu (M10) | 4–8 slots (default 6): Back, Home, Recents, Notifications, Quick settings, Lock screen. |
| App, shortcut, brightness, rotation, split screen | `LAUNCH_APP` (shared `<queries>` MAIN/LAUNCHER), `SHORTCUT`, `BRIGHTNESS`, `ROTATION`, `SPLIT_SCREEN`, `DOCK_MENU`. Split screen only when present in `getSystemActions()` (Android 11+; on Android 10 the action is hidden everywhere, including macros and auto-hide profiles). Without `WRITE_SETTINGS`, brightness and rotation open the system settings instead of a toast. |

### Look and themes

| Feature | Details |
|---|---|
| Skins (M05) | All 10 skins generated by `docs/design.py` (Перо, Зіниця, Огранка, Huawei Classic, Скло, Титан, Янтар, Тактичний, Затемнення, Ворон — the in-app names are Ukrainian), drawn on Canvas/AGSL. HSV + HEX colours, opacity, shapes (circle, squircle, hexagon, capsule), bevel, volume, shadow, glare, emblems (dot, ring, raven, none, your own image via the system Photo Picker), Material You; touches are accepted only inside the current shape. |
| Themes and language (M06) | 7 app themes: "Крило ворона" (dark, default), "Світла", "Чорна", "Янтарна", "Тактична", "Зі шпалер" (Material You), "Як у телефоні" — applied instantly and saved. Language: `LocaleManager` and `localeConfig` on Android 13+ (the picker is hidden on 10–12); currently Ukrainian only. |

### Position, hiding and cleanup

| Feature | Details |
|---|---|
| Position and behaviour (M04) | Position geometry (`PositionGeometry`), free/snapping modes, edge and height percentage kept separately for portrait and landscape, idle/active opacity and delay, half-hiding, lifting over the keyboard, position lock, "Re-centre", burn-in protection, zero animations on a switched-off screen. |
| Auto-hide and profiles (M11) | Fullscreen video/game, landscape, lock screen (hidden by default), profiles of selected apps with "Hide", "Half-hide" and "Transparency" modes; visibility goes only through the M00 arbiter; unavailable actions are hidden inside profiles. |
| Clear background (M09) | Opens Recents, waits for the launcher window with a 2 s timeout, looks for the "×" button by view id (including `clearAnimView`), by `contentDescription` and by calibrated coordinates; description priority `uk -> en -> ru -> existing`, one best candidate, at most one re-scan and one tap, calibration is kept separately for portrait and landscape and is not repeated. Window content is read only during this action and is never stored anywhere. |
| Visibility arbiter (M00) | One set of reasons → `VISIBLE` / `HALF_HIDDEN` / `HIDDEN`; hiding cancels a deferred tap, timers and animations. |

### Service control and system

| Feature | Details |
|---|---|
| Permissions wizard and diagnostics (M07) | A list of steps: accessibility service, restricted settings, battery, HyperOS autostart, background windows, lock in Recents, notifications, `VIBRATE`, `WRITE_SETTINGS`, `WRITE_SECURE_SETTINGS`; OEM hints and jumps for Xiaomi, Samsung, Pixel, ColorOS/Realme/OnePlus, vivo/iQOO, Honor, Huawei and Motorola; the Advanced Protection banner is shown only on Android 16+; statuses refresh after returning to the app; a separate "Діагностика" (Diagnostics) screen has "Fix"/"Open" buttons and shares a plain-text report — no files, no network. Every jump has `resolveActivity`, `try/catch` and a fallback. |
| Enable / disable (M08) | A toggle in the app (hides the circle, the service keeps running), a "CorvusDock" quick-settings tile with "On / Off / Setup needed" states, an "Add to tile" button (a manual instruction on Android 10–12), a long press on the tile opens its own preferences screen, full shutdown through `disableSelf()` or `Settings.Secure` while preserving other accessibility services. When the service is switched off, a one-off notification offers to open the accessibility settings (no foreground service). |
| Feedback and system (M12) | Haptics separately for tap and hold (on/off, strength, duration), sound (off by default), animation speed `0.50×..2.00×`, respect for the system "Remove animations", JSON export/import through SAF, reset with confirmation, a local event log without screen content, version display, settings search. |

### Extra (all disabled by default)

| Feature | Details |
|---|---|
| Improvements (M13) | Hold hints (on by default), enlarged invisible touch zone (off), crash guard (on), timers on the circle (off), night mode (off); no UI timers on a switched-off screen. |
| Advanced (M14) | Glove/rain mode (diameter ×1.25 with matching timings), charge ring, macros (a chain of 2–5 actions per gesture), custom skins (layer editor), smart position for selected apps. |

### 0.3.0 — shell universality (MA–MH)

| Feature | Details |
|---|---|
| Quick-start cards (MB) | Cards for the top 8 shells — Xiaomi (HyperOS/MIUI), Samsung (One UI), Google Pixel, OPPO (ColorOS), vivo (OriginOS/Funtouch OS), Honor (MagicOS), Huawei (EMUI/HarmonyOS), Motorola (My UX) — plus a generic card; OEM hints inside the permissions wizard. |
| Service-off notification (MC) | One notification per ON→OFF transition, no foreground service. |
| System gesture exclusion (MD) | System gestures are excluded near the edge of the circle. |
| Text diagnostics (MF) | A report shared via `ACTION_SEND` as text. |
| Reliable "Clear all" (MG) | `uk -> en -> ru` priority, one best candidate, one re-scan. |
| Android 10+ (MH) | `minSdk 29`, version predicates in `core/PlatformCompat.kt`, legacy window metrics on API 29, unavailable features hidden (see the table below). |

Feature availability by platform version (from [`docs/modules/MH.md`](docs/modules/MH.md)):

| Feature | Android 10 (29) | Android 11–12 (30–32) | Android 13+ (33+) |
|---|---|---|---|
| Circle, gestures, position, size, themes, settings | Yes | Yes | Unchanged |
| In-app language picker | Hidden | Hidden | `LocaleManager` |
| "Add to tile" button | Manual instruction | Manual instruction | `requestAddTileService` |
| Split screen action | Hidden | Yes | Yes |
| `POST_NOTIFICATIONS` step in the wizard | Hidden, treated as granted | Hidden, treated as granted | Runtime request |
| Wallpaper theme colours | Fallback colours | Real palette (API 31+) | Unchanged |

### Action catalog

| Navigation | System | Media | Other |
|---|---|---|---|
| Back | Notifications shade | Play / pause | Nothing |
| Back twice | Quick settings | Next track | Torch |
| Home | Power menu | Previous track | Launch app |
| Recents | Lock screen | Volume panel | Shortcut |
| Previous app | Screenshot | | Circle menu |
| Split screen | Clear background | | Hide for 10 seconds |
| | Brightness | | Disable CorvusDock |
| | Rotation | | Open CorvusDock settings |

## Default gestures

| Gesture | Default action |
|---|---|
| Tap | Back |
| Double tap | Nothing |
| Triple tap | Nothing |
| Hold and release | Home |
| Hold + left | Recents |
| Hold + right | Recents |
| Hold + up | Nothing |
| Hold + down | Nothing |
| Swipe up / down / left / right | Nothing |
| Long swipe up / down / left / right | Nothing |

Recognition timings (defaults, with the adjustable range in brackets): motion threshold 8 dp (4–24), hold 350 ms (200–800), double-tap window 250 ms (150–400), flick sensitivity 1× (0.5–2), long-swipe factor 4× (2–8).

## Design mockup

<p align="center">
  <img src="docs/corvusdock-design.png" alt="CorvusDock design mockup" width="420">
</p>

*Design mockup, not a screenshot.* The image is generated by `docs/design.py` as a plan for the look of the circle (10 variants) and is not a picture of the app running on a device.

## Requirements

- JDK 21 (Gradle wrapper 9.7.1, AGP 9.5.3, Kotlin 2.4.21, Compose BOM 2026.09.00).
- Android SDK: `compileSdk 37`, `targetSdk 36`, `minSdk 29`; the `ANDROID_HOME` variable must point at the installed SDK.
- To install: an Android 10+ device and `adb` (or a manual APK install). There has been no live check on Android 10–12; only build/tests/lint — see [Verification and limitations](#verification-and-limitations).
- Development target device: Xiaomi 14T Pro (HyperOS). On-device verification was not performed.

## Permissions

The manifest declares six permissions; there is no `INTERNET`, no `CAMERA` and nothing else:

| Permission | Why | How it is granted |
|---|---|---|
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | so the system does not kill the service in the background | system dialog or the HyperOS page |
| `POST_NOTIFICATIONS` | optional warning if the service was switched off | runtime request (API 33+) |
| `VIBRATE` | haptics and vibration reminders | normal install-time permission |
| `WRITE_SETTINGS` | brightness and screen rotation (M10 actions) | system "Modify system settings" screen |
| `WRITE_SECURE_SETTINGS` | full shutdown/restore of the service without opening settings | ADB `pm grant` only, never requested from the UI |
| `QUERY_ADVANCED_PROTECTION_MODE` | the Advanced Protection banner on Android 16+ | normal (non-runtime) permission, checked on API 36+ only |

Other manifest facts:

- `android:allowBackup="false"`;
- exported components: only the accessibility service (`BIND_ACCESSIBILITY_SERVICE`), the quick-settings tile and its preferences screen (`BIND_QUICK_SETTINGS_TILE`), and the launcher activity;
- `<queries>` covers only `MAIN`/`LAUNCHER` and known OEM packages (Xiaomi, Samsung, ColorOS/oplus, vivo/iQOO, Honor, Huawei) — no `QUERY_ALL_PACKAGES`;
- `android:localeConfig="@xml/locales_config"` (Ukrainian).

Rights and limits:

- The accessibility service is the core of the app; without it the circle does not work.
- `isAccessibilityTool` is deliberately not set. On Android 17 with Advanced Protection enabled the service will be blocked; there is no workaround.
- Full shutdown (`disableSelf()`) exists for banks and apps that dislike accessibility services. Turning it back on from the app/tile is possible only with `WRITE_SECURE_SETTINGS`; otherwise the system accessibility settings are opened.
- "Clear background" does not kill other processes (impossible without root) — it imitates pressing "×" in Recents; if the launcher does not expose the node, calibration is needed.
- The circle does not track the hardware screenshot or screen-record buttons — it can appear in the frame.

## Privacy

- No `INTERNET` permission in the manifest — the app cannot reach the network and works fully offline.
- No ads, no analytics, no third-party SDKs; the only dependencies are AndroidX (Compose, Activity, DataStore) and JUnit for tests.
- `android:allowBackup="false"` — no cloud backup of settings.
- Window content is read only during the "Clear background" action and is never stored or sent anywhere.
- The diagnostics report is shared as plain text through the system share sheet — without files and without a network.
- The local event log keeps events without screen content.
- Settings export/import is a JSON file chosen by the user through the system file picker (SAF).
- `<queries>` is limited to launcher intents and known OEM packages; `QUERY_ALL_PACKAGES` is not used.

## Installation and enabling

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If the APK was installed outside a store and the accessibility entry is greyed out, open the app page and enable **Allow restricted settings** (⋮ → "Allow restricted settings"). If the item is grey until the first launch, open CorvusDock from the launcher, wait a few seconds and come back to the app page. The in-app wizard shows the same steps, plus a hint for a Play Protect blocked install.

Enabling the service:

1. Open CorvusDock.
2. Tap "Увімкнути службу доступності" ("Enable accessibility service").
3. In the accessibility list choose **CorvusDock — кнопка навігації** and switch it on (the in-app interface is Ukrainian).
4. Return to the app — the status should become "Служба доступності: увімкнена". The circle appears on the right side of the screen.

Then you can walk through the "Майстер дозволів" (permissions wizard: battery, HyperOS autostart, background windows and so on) and add the tile with "Додати в шторку" ("Add to tile").

Optionally, to restore the service with a single tap after a full shutdown:

```bash
adb shell pm grant ua.corvus.dock android.permission.WRITE_SECURE_SETTINGS
```

On Xiaomi, `pm grant` may require "USB debugging (Security settings)" in the developer options.

## Shell compatibility

CorvusDock does not depend on a specific launcher: the circle is an accessibility overlay, so it works over any home screen. What differs per shell is getting the required OEM permissions — for that the app ships quick-start cards and wizard hints for:

| Shell | Card |
|---|---|
| Xiaomi (HyperOS / MIUI) | yes |
| Samsung (One UI) | yes |
| Google Pixel (Android) | yes |
| OPPO (ColorOS) | yes (Realme UI / OxygenOS share the ColorOS family hints) |
| vivo (OriginOS / Funtouch OS) | yes (iQOO uses the same card) |
| Honor (MagicOS) | yes |
| Huawei (EMUI / HarmonyOS) | yes |
| Motorola (My UX) | yes |
| Any other shell | generic card with battery request / app details fallback |

Every jump has `resolveActivity`, `try/catch` and a fallback screen, so an unknown shell does not crash the app. Which exact screens were verified only on paper (and which were not checked on a live device at all) is listed in `docs/modules/*`.

## Building

Gradle does not need to be run to read the documentation. Example commands:

```bash
export ANDROID_HOME="$HOME/Android/Sdk"  # path to your Android SDK
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

For a full check, as in the module checklists:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release is built with your own signing key. It requires the `CORVUSDOCK_KEYSTORE_PROPERTIES` environment variable pointing at a file with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`; without it the `packageRelease` task fails with an error. Key files and passwords are not committed (`.gitignore` excludes `*.jks`, `keystore.properties`, `*.apk`, `local.properties`).

## Project structure

```
app/
  build.gradle.kts
  src/main/
    AndroidManifest.xml
    java/ua/corvus/dock/
      Features.kt                 # composition root, list of modules
      actions/ActionId.kt         # action ids, groups, registry
      core/                       # DockFeature, hooks, visibility arbiter, themes, log, search
      gesture/                    # GestureId, classifier, defaults and timings
      overlay/                    # DockView, DockPosition, CircleTouchRegion
      service/DockService.kt      # AccessibilityService, window, gestures, actions
      settings/                   # DataStore repository, schema, codecs, settings screen, skins
      onboarding/MainActivity.kt  # Compose settings screen
      feature/
        actions/                  # M02: gestures → actions, double tap, torch
        advanced/                 # M14: glove mode, charge ring, macros, custom skins, smart position
        appearance/               # M05: skins, colours, shapes
        autohide/                 # M11: auto-hide and profiles
        clearbg/                  # M09: "Clear background" and calibration
        enable/                   # M08: toggle, tile, full shutdown
        feedback/                 # M12: haptics, sound, animations, JSON, log, system
        gestures/                 # M03: recognizer, modes, timings, training pad
        improvements/             # M13: hints, crash guard, timers, night mode
        menu/                     # M10: circle menu
        onboarding/               # OEM quick-start cards
        permissions/              # M07: permissions wizard and diagnostics
        position/                 # M04, N01, N04: position, snapping, dimming
        size/                     # M01: circle size
        theme/                    # M06: app themes and language
    res/
      values/                     # Ukrainian strings (strings*.xml), colours, themes
      xml/                        # accessibility_service.xml, locales_config.xml
      drawable/, mipmap-anydpi-v26/  # app and tile icons
  src/test/java/ua/corvus/dock/   # JUnit tests (gestures, position, schema, module boundaries …)
docs/                             # behaviour rules, per-module notes, design mockup
gradle/                           # libs.versions.toml and wrapper
```

Modules under `feature/*` are isolated: none imports another, `core` never imports `feature.*`, and the `Features.kt` composition root wires them together. Hooks are attached through `Features.all`; removing a module line disables its hooks. This is enforced by the `BoundaryTest` JUnit test.

## Documentation

Everything lives in [`docs/`](docs/):

- [`docs/BEHAVIOR.md`](docs/BEHAVIOR.md) — visibility, position rules and edge cases;
- [`docs/modules/`](docs/modules/) — `M00.md` … `M14.md` (what is done, files, how to disable it, phone checklists), `N01.md` … `N04.md` (edge snapping, settings navigation, floating window — not implemented, dimming), `MA.md` … `MH.md` (0.3.0 modules and Android 10+ support with a version table), `W0.md`;
- [`docs/design.py`](docs/design.py) and [`docs/corvusdock-design.png`](docs/corvusdock-design.png) — generator and image of the circle design mockup;
- [`docs/GITHUB.md`](docs/GITHUB.md) — repository description and topics.

Other files in `docs/` record the development history of the project.

## Verification and limitations

- The 0.3.0 build (`testDebugUnitTest`, `assembleDebug`, `lintDebug`) finished with `BUILD SUCCESSFUL`, 513 unit tests, 0 failures and no lint errors; the record lives in `docs/`.
- **Not verified on live devices:** version `0.3.0` has not been checked on a real device, and Android 10, 11 and 12 have never been tested live — there was no device or emulator of those versions. What exactly was not checked on a phone is listed honestly in `docs/modules/*` (MIUI intents, tile, "×" calibration, SAF, themes, `LocaleManager`, vibration, lock-screen behaviour and so on).
- On Android 17 with Advanced Protection enabled the accessibility service will be blocked; `isAccessibilityTool` is deliberately not set and there is no bypass.
- HyperOS may switch the accessibility service off by itself; the wizard helps to detect that and to configure autostart/battery, but the system behaviour cannot be fully prevented from the app side.
- There is no LICENSE file in the repository, so no license is claimed here.
