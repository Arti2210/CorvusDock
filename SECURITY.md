# Security Policy

## Reporting a vulnerability

This repository is private, so report security issues directly to the repository owner. If the repository becomes public, use **Security** -> **Advisories** -> **Report a vulnerability** instead of a public issue. This is a personal project, so no response time or fix deadline is guaranteed.

**Українською:** репозиторій приватний, тож про вразливості повідомляйте напряму власнику репозиторію. Якщо репозиторій стане публічним, використовуйте **Security** -> **Advisories**, а не публічний issue. Час відповіді не гарантується.

## Network access

CorvusDock does not request the `INTERNET` permission. The app has no ads, analytics or third-party SDKs, and it does not send data over the network. Diagnostics are shared as plain text through the system share sheet (`ACTION_SEND`), without files and without network access by the app.

**Українською:** застосунок не має дозволу `INTERNET`, без реклами, аналітики й сторонніх SDK; діагностика поширюється лише як звичайний текст через системне меню «Поділитися».

## Sensitive permissions

The app's own manifest declares six permissions; there is no `INTERNET`, `CAMERA` or `QUERY_ALL_PACKAGES`:

| Permission | Purpose |
|---|---|
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Prevent the system from killing the accessibility service in the background |
| `POST_NOTIFICATIONS` | Optional warning when the accessibility service is turned off |
| `VIBRATE` | Haptic feedback and vibration warnings |
| `WRITE_SETTINGS` | Brightness and rotation actions |
| `WRITE_SECURE_SETTINGS` | Full disable/restore of the accessibility service without opening system settings; granted only via ADB, never requested from the UI |
| `QUERY_ADVANCED_PROTECTION_MODE` | Advanced Protection banner on Android 16+ |

Additional manifest details:

- The core component is an `AccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`), which draws the dock in a `TYPE_ACCESSIBILITY_OVERLAY` window.
- `android:allowBackup="false"`.
- Exported components are limited to the accessibility service, the Quick Settings tile and its preferences screen, and the launcher activity.
- `<queries>` lists only `MAIN`/`LAUNCHER` intents and known OEM packages.
- `isAccessibilityTool` is intentionally not set.
- The "Clear all" action reads window content only while that action runs and does not store it. The local event log contains no screen content.
- Release signing keys and passwords are not part of the repository and are not used in CI.

**Українською:** у власному manifest шість дозволів; `INTERNET`, `CAMERA` і `QUERY_ALL_PACKAGES` немає. `WRITE_SECURE_SETTINGS` надається лише через ADB. `allowBackup="false"`, вміст екрана не зберігається, ключі підпису не комітяться.
