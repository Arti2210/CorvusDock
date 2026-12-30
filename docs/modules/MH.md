# MH — підтримка Android 10 (API 29+)

## Що зроблено
- **`minSdk` знижено з 33 до 29** (`app/build.gradle.kts`); `targetSdk 36` і `compileSdk 37` не змінювались.
- **Версійні предикати й чиста математика відступів** (`core/PlatformCompat.kt`):
  - `supportsWindowMetrics`, `supportsRoundedCorner`, `supportsVibratorManager`, `supportsSystemActions`, `supportsRootSurfaceTouchableRegion`, `supportsRequestAddTile`, `requiresNotificationPermission`, `notificationsGrantedByDefault`, `supportsPerAppLocale`, `supportsImeInsets`, `supportsAlwaysCutoutMode`, `supportsSystemPalette`, `supportsStartActivityAndCollapsePendingIntent`;
  - `legacyInsets(widthPx, heightPx, usableWidthPx, usableHeightPx, statusBarHeightPx)` — наближені системні відступи для API 29 без `WindowMetrics`.
- **Сумісність вікон** (`overlay/WindowCompat.kt`):
  - API 30+ читає `WindowManager.currentWindowMetrics`, `WindowInsets.Type`, `RoundedCorner` (API 31+);
  - API 29 використовує `Display.getRealMetrics/getMetrics` і `status_bar_height` через `legacyInsets`, радіус кутів = 0;
  - `applyCutoutAndFit(params)` на API 30+ зберігає `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` і `fitInsetsTypes = 0`, на API 29 — лише `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`;
  - `readImeBottomPx()` на API 29 повертає 0, далі працює наявний запасний шлях `DockService.readKeyboardTop()` через `AccessibilityWindowInfo.TYPE_INPUT_METHOD`.
- **Вібрація** (`core/VibratorCompat.kt`): API 31+ через `VibratorManager.defaultVibrator`, API 29–30 через `Context.VIBRATOR_SERVICE` (`Vibrator`).
- **Приймачі** (`DockService`, `AutoHideServiceHook`, `AdvancedServiceHook`, `ImprovementsServiceHook`, `M08Controller`, `PositionBehaviorController`): `ContextCompat.registerReceiver` з `RECEIVER_EXPORTED`/`RECEIVER_NOT_EXPORTED` замість голих прапорців API 33. На Android 13+ семантика прапорців та сама; на 29–32 AndroidX застосовує власний захист not-exported замість відкритого приймача.
- **Сповіщення** (`PermissionWizardPolicy.wizardOrderForSdk`, `PermissionStatusReader`, `PermissionWizardUi`):
  - на API 29–32 крок `POST_NOTIFICATIONS` не показується в майстрі/діагностиці, дозвіл вважається наданим;
  - на API 33+ жест/крок/запит залишились без змін; службове попередження все одно перевіряє `NotificationManager.areNotificationsEnabled()`.
- **Плитка** (`M08Controller`, `M08SettingsContent`, `strings_m08.xml`):
  - `requestAddTileService` викликається лише на API 33+;
  - на API 29–32 кнопки «Додати в шторку» немає, замість неї текст `m08_add_tile_manual_hint` із ручною інструкцією;
  - сама плитка й `TileService` працюють і на старіших версіях.
- **Мова** (`ThemeSettingsUi`): на API 29–32 рядок вибору мови приховано, `LocaleManager` не викликається; на API 33+ без змін.
- **Системна палітра** (`AppThemes`, `AppearanceRenderer`): на API 29–30 `android.R.color.system_accent*` не читається, використовуються наявні резервні кольори; на API 31+ без змін.
- **Розділений екран** (`GestureActionsFeature`, `MenuActionExecutor`): на API 29 `getSystemActions()` не викликається, доступність split screen = false; меню/жести приховують недоступну дію. На API 30+ логіка та сама.
- **Область дотику вікна** (`DockView`): `rootSurfaceControl.setTouchableRegion(...)` лише на API 33+; на 29–32 вікно лишається чутливим у повних межах (наявний запасний режим).
- **Перевірені ресурси/маніфест/теми/залежності:** нових бібліотек, дозволів, `INTERNET` чи сервісів немає; `android:localeConfig` на 29–32 ігнорується системою; `mipmap-anydpi-v26` лишається коректним для нових версій. Єдиний новий рядок — `m08_add_tile_manual_hint`.

## Таблиця підтримки за версіями

| Функція | Android 10 (29) | Android 11–12 (30–31/32) | Android 13+ (33+) |
|---|---|---|---|
| Кружечок, жести, позиція, розмір, теми, налаштування | Так | Так | Без змін |
| Системні метрики/відступи | `Display.getRealMetrics` + наближені `legacyInsets` | `WindowMetrics` + `WindowInsets.Type` | Без змін |
| Радіус заокруглення кутів | 0 (невідомо) | API 31+ `RoundedCorner`, API 30 — 0 | Без змін |
| Підйом над клавіатурою | Запасний шлях через вікна IME | `WindowInsets.Type.ime` (API 30+) | Без змін |
| Вібрація | `Vibrator` | API 31+ `VibratorManager`, API 30 — `Vibrator` | Без змін |
| Системна палітра «Зі шпалер» | Резервні кольори | API 31+ справжня палітра | Без змін |
| Сповіщення про вимкнену службу | Крок приховано, дозвіл вважається наданим | Крок приховано, дозвіл вважається наданим | `POST_NOTIFICATIONS` runtime-запит |
| Вибір мови застосунку (M06) | Пункт приховано | Пункт приховано | `LocaleManager` |
| Додавання плитки M08 у шторку | Ручна інструкція | Ручна інструкція | Кнопка `requestAddTileService` |
| Плитка M08 у шторці | Так | Так | Без змін |
| Розділений екран (M10) | Дія прихована | Так | Так |
| Публічна область дотику (shape hit-test) | Повні межі вікна | Повні межі вікна | `setTouchableRegion` |
| Сповіщення про вимкнену службу (показ) | Так, якщо сповіщення застосунку не вимкнені | Так | Без змін |

## Файли
### Нові
- `app/src/main/java/ua/corvus/dock/core/PlatformCompat.kt` — предикати API й чиста математика `legacyInsets`.
- `app/src/main/java/ua/corvus/dock/core/VibratorCompat.kt` — сумісна вібрація.
- `app/src/main/java/ua/corvus/dock/overlay/WindowCompat.kt` — метрики, IME, cutout/fit.
- `app/src/test/java/ua/corvus/dock/core/PlatformCompatTest.kt` — 7 тестів.
- `app/src/test/java/ua/corvus/dock/feature/permissions/PermissionWizardSdkTest.kt` — 3 тести.
- `docs/modules/MH.md`.

### Змінені
- `app/build.gradle.kts` — `minSdk = 29`.
- `app/src/main/java/ua/corvus/dock/service/DockService.kt` — метрики, IME, cutout, `ContextCompat.registerReceiver`.
- `app/src/main/java/ua/corvus/dock/overlay/DockView.kt` — guard для `setTouchableRegion`.
- `app/src/main/java/ua/corvus/dock/feature/menu/DockMenuOverlay.kt` — метрики й cutout.
- `app/src/main/java/ua/corvus/dock/feature/clearbg/ClearBackgroundFeature.kt`, `ClearCalibrationOverlay.kt` — метрики й cutout.
- `app/src/main/java/ua/corvus/dock/feature/position/HideTargetOverlay.kt`, `PositionBehaviorController.kt` — cutout і `registerReceiver`.
- `app/src/main/java/ua/corvus/dock/feature/autohide/AutoHideServiceHook.kt` — метрики й `registerReceiver`.
- `app/src/main/java/ua/corvus/dock/feature/advanced/AdvancedServiceHook.kt` — `registerReceiver`.
- `app/src/main/java/ua/corvus/dock/feature/improvements/ImprovementsServiceHook.kt` — `registerReceiver` і вібрація.
- `app/src/main/java/ua/corvus/dock/feature/feedback/FeedbackCuePlayer.kt` — вібрація.
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionModel.kt`, `PermissionStatusReader.kt`, `PermissionWizardUi.kt` — крок `POST_NOTIFICATIONS`, сумісне `getPackageInfo`.
- `app/src/main/java/ua/corvus/dock/feature/enable/M08Controller.kt`, `M08SettingsContent.kt`, `app/src/main/res/values/strings_m08.xml` — сумісне додавання плитки й ручна інструкція.
- `app/src/main/java/ua/corvus/dock/feature/theme/ThemeSettingsUi.kt`, `AppThemes.kt`, `feature/appearance/AppearanceRenderer.kt` — мова й системна палітра.
- `app/src/main/java/ua/corvus/dock/feature/actions/GestureActionsFeature.kt`, `feature/menu/MenuActionExecutor.kt` — split screen на API 30+.
- `README.md`, `docs/OWNER_CHECKLIST.md` — вимоги Android 10+ і чесне застереження про відсутність живих тестів на 10–12.

## Відхилення й рішення
- **`fitInsetsTypes` і cutout на API 29:** `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` і `fitInsetsTypes` з’явились у API 30, тому на API 29 використовується `SHORT_EDGES`; на 30+ параметри ті самі, що раніше.
- **Наближені відступи на API 29:** точного `WindowInsets.Type` немає; беремо різницю між real/usable метриками й висоту статус-бару. Якщо система не віддає usable-розмір, відступи = 0 (краще, ніж падіння). Це може дати неточне позиціонування біля вирізів/навігаційної панелі на окремих прошивках Android 10.
- **Повна область дотику на API 29–32:** без `setTouchableRegion` вікно ловить дотики поза видимою формою кружечка; це наявний запасний режим, а не нова функція. На Android 13+ поведінка не змінилась.
- **`ContextCompat` на 29–32:** AndroidX не має системного прапорця not-exported до API 33, тому захист емулюється бібліотекою; для системних broadcast’ів це не ламає доставку, але не є криптографічним бар’єром рівня API 33.
- **`@SuppressLint` не використовувався замість перевірок:** усі NewApi-виклики за ApplicationCompat/`Build.VERSION.SDK_INT` або перенесені в `@RequiresApi`-хелпери після явної перевірки. Lint `NewApi` — 0 помилок.
- **Попередження lint, що лишились:** `InlinedApi` на константах `Manifest.permission.POST_NOTIFICATIONS`, `StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED` і `android.R.color.system_accent*` (усі звернення захищені перевірками); `OldTargetApi` (targetSdk 36); `UnusedAttribute` для `localeConfig`; `ObsoleteSdkInt` для `mipmap-anydpi-v26`; наявні `UseKtx`, `ApplySharedPref`, `DiscouragedApi`, `UnusedResources` тощо.

## Як переробити або вимкнути
- Повернути тільки Android 13+: у `app/build.gradle.kts` повернути `minSdk = 33`; файли сумісності можна лишити (вони не заважають) або прибрати разом із викликами.
- Змінити пороги API: `core/PlatformCompat.kt` і тести `PlatformCompatTest.kt`.
- Змінити метрики/cutout/IME: `overlay/WindowCompat.kt` (виклики в `DockService`, `DockMenuOverlay`, `ClearBackgroundFeature`, `AutoHideServiceHook`, overlay-класах).
- Вимкнути плитку/мову/сповіщення на старих версіях: відповідні умови в `M08SettingsContent.kt`, `ThemeSettingsUi.kt`, `PermissionWizardPolicy.wizardOrderForSdk`.
- Повернути split screen на API 29: спеціального обходу немає — `getSystemActions()` там відсутній; можна лише прибрати дію з каталогу.

## Перевірки
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` — успішно.
  - `testDebugUnitTest`: `499` тестів, `0` падінь/помилок; нові `PlatformCompatTest` (7) і `PermissionWizardSdkTest` (3).
  - `assembleDebug` — успішно.
  - `lintDebug` — успішно; `Error:` немає, `NewApi` — 0 помилок (лишились лише попередження, перелічені вище).
- Нові дозволи, бібліотеки, `INTERNET`, FGS і зміни манифесту не додавались.

## Не перевірено
- Живий запуск на Android 10, 11 чи 12: пристрою/емулятора цих версій не було. Не перевірено наближені `legacyInsets`, позиціонування біля вирізів/навігаційної панелі, повну область дотику, `ContextCompat`-приймачі, плитку без кнопки додавання, роботу `Vibrator`, резервні кольори й приховані пункти.
- Поведінка на Android 13+ живим запуском теж не перевірялась цього разу; зміни зводяться до тих самих викликів під тими самими умовами `SDK_INT >= 33`.
- Попередження lint `InlinedApi` на захищених константах не прибирались, щоб не додавати зайвих придушень.

## Чеклист для телефона (Android 10–12; живої перевірки не було)
1. `MH.1` — Встановити APK на Android 10/11/12: служба доступності вмикається, кружечок з’являється й не падає при старті/повороті екрана.
2. `MH.2` — Перетягнути кружечок, змінити розмір/скіни/теми, згорнути й розгорнути застосунок: позиція й відступи виглядають прийнятно, без вильоту за екран.
3. `MH.3` — Відкрити «Теми»: на Android 10–12 немає пункту вибору мови; «Зі шпалер» показує кольори без падіння; на Android 12+ системна палітра працює.
4. `MH.4` — Відкрити «Увімкнення/вимкнення»: на Android 10–12 немає кнопки «Додати в шторку», є ручна інструкція; плитка додається вручну й перемикає стан.
5. `MH.5` — Відкрити «Майстер дозволів» і «Діагностику»: кроку сповіщень немає на 10–12; на 13+ він на місці.
6. `MH.6` — Вимкнути службу доступності: попередження з’являється (якщо сповіщення застосунку не вимкнені) й не падає на 10–12.
7. `MH.7` — Меню кружечка на Android 10: пункту розділеного екрана немає; на Android 11+ він є за наявності системної дії.
8. `MH.8` — Жести, хаптика, звук, «Очистити фон», автоховання, профілі програм, таймери, нічний режим, макроси, розумне положення: перевірити базові сценарії без падінь; на 10 хіт-зона кружечка може бути ширшою за видиму форму.
9. `MH.9` — Ввімкнути/вимкнути екран і локскрін: кружечок ховається/повертається; підйом над клавіатурою на 10 працює через запасний шлях, на 11+ — через insets.
10. `MH.10` — Повторити ключові сценарії на Android 13+: поведінка має бути ідентичною попередній версії.
