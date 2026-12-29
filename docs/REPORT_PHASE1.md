# Звіт: CorvusDock, фаза 1

Виконавець: otm (opencode). Дата: 29.12.2026.

Зроблено етап A (коміт `0c26acd` + правка `49bcc94`) і етап B (коміт
`feat: фаза 1: служба, кружечок, екран увімкнення`). Телефона й емулятора тут немає,
перевірка на пристрої не виконувалася.

## Створені файли

- `app/src/main/java/ua/corvus/dock/overlay/DockView.kt` — власний `View` із малюнком «Перо»,
  жестами, таймером утримання, анімаціями й `contentDescription`.
- `app/src/main/java/ua/corvus/dock/service/DockService.kt` — `AccessibilityService`, вікно
  `TYPE_ACCESSIBILITY_OVERLAY`, глобальні дії, перетягування, `onConfigurationChanged`.
- `app/src/main/java/ua/corvus/dock/onboarding/MainActivity.kt` — Compose-екран увімкнення,
  темна схема, статус служби, таблиця жестів.
- `app/src/main/res/xml/accessibility_service.xml`.
- `app/src/main/res/values/colors.xml`, `app/src/main/res/values/themes.xml`.
- `app/src/main/res/drawable/ic_launcher_foreground.xml`,
  `app/src/main/res/drawable/ic_launcher_monochrome.xml`,
  `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` — адаптивна векторна іконка.
- `README.md` — збірка, встановлення, увімкнення.
- `docs/REPORT_PHASE1.md` — цей звіт.

Змінені файли: `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`,
`app/src/main/java/ua/corvus/dock/overlay/DockPosition.kt` (лишився тільки `object DockPosition`,
без дублів top-level і `*Impl`), `app/src/test/java/ua/corvus/dock/overlay/DockPositionTest.kt`.

## Точні версії

- Gradle wrapper: `9.7.1`
- AGP: `9.5.3`
- Kotlin / плагін Compose: `2.4.21`
- Compose BOM: `2026.09.00` (лишено за вказівкою замовника; у брифі було `2026.12.00`)
- `androidx.activity:activity-compose`: `1.13.1`
- JUnit: `4.13.2`
- JDK: 21 (`21.0.13.1`)
- `compileSdk 37`, `targetSdk 36`, `minSdk 33`, `versionName 0.1.0`, `versionCode 1`
- `aapt2`: `build-tools/36.0.0`

## Перевірки

### `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`

```
> Task :app:lintDebug

BUILD SUCCESSFUL in 55s
52 actionable tasks: 24 executed, 28 up-to-date
```

Тести: `GestureClassifierTest` — 26, `DockPositionTest` — 8; разом 34, падінь 0.
Lint: `0 errors, 7 warnings` (лише попередження: targetSdk 36 при SDK 37, доступні новіші
Gradle/Kotlin/BOM, `allowBackup` deprecated, `mipmap-anydpi-v26` при minSdk 33, попередження
вбудованого lint-чека lifecycle).

### `aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk`

```
package: ua.corvus.dock
permission: ua.corvus.dock.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
uses-permission: name='ua.corvus.dock.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
```

`INTERNET` немає. `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` — службовий підписний дозвіл
androidx.core, автоматично доданий бібліотекою в merged manifest; у власному manifest
жодного `uses-permission` немає.

### `aapt2 dump xmltree --file AndroidManifest.xml app/build/outputs/apk/debug/app-debug.apk | grep -E 'DockService|android.accessibilityservice|BIND_ACCESSIBILITY'`

```
A: ...:name="ua.corvus.dock.service.DockService"
A: ...:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"
A: ...:name="android.accessibilityservice.AccessibilityService"
A: ...:name="android.accessibilityservice"
```

Merged manifest: `androidx.profileinstaller.ProfileInstallReceiver` видалено (`tools:node="remove"`),
експортованими лишилися тільки `DockService` (з `BIND_ACCESSIBILITY_SERVICE`) і `MainActivity`
(launcher). `InitializationProvider` має `exported="false"`.

## Відхилення від брифу та примітки

- Compose BOM `2026.09.00` замість `2026.12.00` — пряма вказівка замовника лишити `2026.09.00`.
- До вузла видалення `ProfileInstallReceiver` додано `tools:ignore="MissingClass"`: клас є
  в runtime-класпасі `androidx.profileinstaller`, але не в compile-класпасі lint, і без цього
  `lintDebug` падав з `MissingClass`. Baseline і вимкнення перевірок не використано.
- `FEEDBACK_ALL_MASK` у коді взято з `AccessibilityServiceInfo.FEEDBACK_ALL_MASK`: саме там
  оголошена ця константа, у `AccessibilityManager` її немає.
- Інсети читаються через `getInsetsIgnoringVisibility(...)`, щоб позиція не стрибала під час
  приховування системних смуг.
- Додано монохромний шар іконки (`<monochrome>`) для адаптивних іконок; папка
  `mipmap-anydpi-v26` лишилася, бо AAPT не приймає `<adaptive-icon>` без кваліфікатора v26.

## Перевірити на телефоні

1. Служба видна в налаштуваннях доступності й вмикається (за потреби через обмежені налаштування).
2. Кружечок з'являється праворуч, не дублюється після вимкнення/увімкнення служби.
3. Тап = Назад, утримати й відпустити = Домів, утримати й потягнути вбік = Недавні (Telegram, Chrome, налаштування).
4. Перетягування не виводить кружечок за екран; після повороту він на екрані.
5. Дотик поруч із кружечком і біля краю проходить у програму під ним.
6. На системному запиті дозволу та екрані встановлення APK кружечок не заважає натискати.
7. Через 2 с після дотику кружечок тьмяніє.


## Правки після рецензії

Виправлено знахідки 1, 2, 3 і 5 з `docs/REVIEW_PHASE1.md`; знахідку 4 не чіпано (конфіг служби
відповідає ТЗ).

- 1: `DockView` встановлює `rootSurfaceControl?.setTouchableRegion(Region)` після attach і в
  `onSizeChanged`; коло складається з горизонтальних смуг, які рахує чиста функція
  `CircleTouchRegion.bands(...)` без android-залежностей, покрита `CircleTouchRegionTest`.
  Хибне твердження в `docs/BRIEF_PHASE1.md` про відсутність публічного API виправлено.
- 2: `cancelAllPending()` при приховуванні вікна/від'єднанні скидає натиск, alpha, scale і стан
  класифікатора (`GestureClassifier.reset()`), знімає таймери й аніматори.
- 3: `DockService.onConfigurationChanged` викликає `DockView.cancelGesture()`, тож активний жест
  скасовується і застаріла точка старту не дає стрибка.
- 5: `DockService` пам'ятає щільність; після її зміни `DockView` створюється наново, тому поле тіні,
  розмір кружечка й touch slop перераховуються.

Перевірки після правок: `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` —
`BUILD SUCCESSFUL`, тестів 39 (додано 5 у `CircleTouchRegionTest`), падінь 0; lint без помилок.
