# Рецензія A

Діапазон перевірки: `d2c86f4..da9f394`.

## Знайдені дефекти

- **HIGH** — `app/src/main/java/ua/corvus/dock/feature/permissions/OemPermissionGuide.kt:173-176`
  - **Сценарій:** на OPPO / Realme / OnePlus (ColorOS / Realme UI / OxygenOS) користувач відкриває «Майстер дозволів» і на кроці «Без обмежень батареї» натискає «Виправити» або в OEM-підказці натискає «Відкрити» для потоку «Батарея». `OemPermissionGuide.guideForDevice` вибирає гілку `oppo`, у якій `battery.targets` вказує на `com.coloros.safecenter/.permission.startup.StartupAppListActivity`.
  - **Наслідок:** відкривається екран «Автозапуск» (той самий компонент використано для `autostart` у `OemPermissionGuide.kt:182-186`), а не екран оптимізації батареї / споживання. Компонент успішно резолвиться, тому запасний шлях `OemFallback.BATTERY_REQUEST` не спрацьовує — користувач бачить не той екран без можливості перейти далі кнопкою. У сусідньому модулі MB для ColorOS battery використовується саме `com.coloros.safecenter.powercomsuption.PowerConsumptionActivity` (`app/src/main/java/ua/corvus/dock/feature/onboarding/OemQuickStart.kt:239`), тобто ціль для battery обрана помилково.

Інших підтверджених дефектів рівня CRITICAL/HIGH/MEDIUM у перевірених production-файлах немає. Дозволи й `<queries>` у маніфесті відповідають плану; зайвих дозволів, зокрема `INTERNET`, немає.
# Рецензія B

Діапазон перевірки: `v03-md..HEAD` (`da9f394..7fb956b`), зміни MG і MH та вплив `minSdk 29`.

## Знайдені дефекти

- **HIGH** — `app/src/main/java/ua/corvus/dock/overlay/DockView.kt:338-345`, `app/src/main/java/ua/corvus/dock/overlay/DockView.kt:460-491`, `app/src/main/java/ua/corvus/dock/service/DockService.kt:516-521`
  - **Сценарій:** Android 10–12 (API 29–32). `DockService.createDockView()` створює `DockView(applyTouchableRegion = true, ...)` (`DockService.kt:516-521`). У `onTouchEvent()` перевірка `!isInsideDockShape(...)` виконується лише за `!applyTouchableRegion` (`DockView.kt:338-345`), тому для робочого кружечка пропускається. `updateTouchableRegion()` викликає `rootSurfaceControl.setTouchableRegion(region)` тільки на API 33+ (`DockView.kt:480-482`), `clearTouchableRegion()` — так само (`489-491`). На API 29–32 регіон не встановлюється, а `applyTouchableRegion` лишається `true`.
  - **Наслідок:** вікно кружечка має квадратні межі з полем під тінь, і всі дотики в цьому квадраті, включно з кутами та смугою поза видимим колом/скіном, споживає `DockView`. Звичайний тап у прозорому куті запускає дію тапу (типово `BACK`) або блокує дотик до застосунку під кружечком, хоча `README.md:21` вимагає «дотики лише в межах поточної форми». На Android 13+ цей шлях не змінювався.

- **MEDIUM** — `app/src/main/java/ua/corvus/dock/feature/advanced/MacroSettingsSection.kt:276`, `app/src/main/java/ua/corvus/dock/feature/autohide/AutoHideSettingsSection.kt:340`, `app/src/main/java/ua/corvus/dock/feature/actions/GestureActionsFeature.kt:176-177, 207-210`
  - **Сценарій:** Android 10 (API 29) або Android 11+ без `GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN` у `getSystemActions()`. `detectSplitScreen()` повертає `false` (`GestureActionsFeature.kt:176-177`), тому `splitScreenAvailable` і `ActionAvailability.splitScreen` дорівнюють `false`. Меню й жести це враховують (`MenuActionPolicy`, `ActionCatalog`), але `ActionPickerDialog` у макросах будує список з усіх `ActionId.entries.filter { it != ActionId.NOTHING }` (`MacroSettingsSection.kt:276`), а AutoHide-профілі — з усіх `ActionId.entries` (`AutoHideSettingsSection.kt:340`). Обидва показують пункт «Розділений екран».
  - **Наслідок:** користувач може додати крок макросу або перевизначення жесту в профілі, яке ніколи не працює: `executeAction()` для `SPLIT_SCREEN` (`GestureActionsFeature.kt:207-210`) показує тост «дія відхилена». Для AutoHide це ще й замінює звичайну дію жесту на відхилений виклик (`onGesture`/`dispatchOverride`, `AutoHideServiceHook.kt:140-165`). Порушено вимогу «кожен пункт меню працює або його немає» і `README.md:26` про прихованість на Android 10.

- **MEDIUM** — `app/src/main/java/ua/corvus/dock/core/PlatformCompat.kt:54-61`, `app/src/main/java/ua/corvus/dock/overlay/DockPosition.kt:19-22`
  - **Сценарій:** Android 10, ландшафт, трикнопкова навігація з навбаром ліворуч (зворотний ландшафт) або навбар знизу на планшеті. `legacyInsets()` обчислює `horizontal = widthPx - usableWidthPx`, але для будь-якого ландшафту повертає `left = 0, right = horizontal, bottom = 0` (`PlatformCompat.kt:57-58`).
  - **Наслідок:** резерв ширини завжди приписується правому краю. `DockPosition.bounds()` бере `minX = insets.left` і `maxX = displayW - insets.right - windowW` (`DockPosition.kt:19-22`), тому кружечок можна затягнути під ліву навбар-панель, а справа лишається штучна заборонена смуга; при навбарі знизу він також не враховується. Це суперечить `docs/BEHAVIOR.md:23` («ніколи не заходить під ... трикнопкову панель (у ландшафті вона збоку)»). Тест `PlatformCompatTest.kt:79-91` фіксує лише праву панель.

- **MEDIUM** — `app/src/main/java/ua/corvus/dock/feature/menu/DockMenuOverlay.kt:36-55`, `app/src/main/java/ua/corvus/dock/overlay/WindowCompat.kt:40-45`
  - **Сценарій:** Android 13+ із навігацією жестами (або будь-який API 30+ з ненульовими `systemGestures`/`mandatorySystemGestures`), кружечок біля лівого/правого краю, відкриття меню. До MH `DockMenuOverlay` брав `insets` з `systemBars() | displayCutout()`; тепер `WindowCompat.readScreenMetricsApi30()` додає `mandatorySystemGestures() | systemGestures()` (`WindowCompat.kt:40-45`), а `DockMenuOverlay` передає їх в `MenuGeometry.anchorFor()` (`DockMenuOverlay.kt:52-55`).
  - **Наслідок:** на Android 13+ бічні жестові відступи тепер зсувають anchor меню всередину екрана на свою ширину (раніше `left/right` були 0), тобто змінюється наявна позиція меню, хоча вимога MH — «на Android 13+ поведінка не змінюється». Меню залишається робочим, але геометрія відкриття інша.

Інших підтверджених дефектів рівня CRITICAL/HIGH/MEDIUM у змінах MG не знайдено: пріоритет `uk -> en -> ru -> existing`, один клік (`actionIssued`), один повторний скан і одноразовий калібрувальний тап збережені. У MH перевірено захисти `Build.VERSION.SDK_INT`/`WindowCompat`/`VibratorCompat` для API 29–32: явних crash-шляхів не знайдено; `lintDebug` не має помилок `NewApi`.

## Виправлення після рецензії (0.3.0)

- **HIGH (OemPermissionGuide, ColorOS battery):** `oppo.battery` тепер вказує на `com.coloros.safecenter.powercomsuption.PowerConsumptionActivity`; `autostart` лишився на `StartupAppListActivity`. Додано тест `oppoBatteryTargetUsesPowerConsumptionNotAutostart`.
- **HIGH (DockView, API 29–32 touchable region):** додано `PlatformCompat.requiresShapeHitTest(applyTouchableRegion, sdkInt)`; `onTouchEvent` перевіряє форму кружечка, коли платформний `setTouchableRegion` недоступний (API < 33) або `applyTouchableRegion == false`. На Android 13+ шлях без змін. Тест `shapeHitTestRequiredWhenPlatformRegionUnavailable`.
- **MEDIUM (split screen у макросах/AutoHide):** `ActionAvailability` перенесено в `core`; `MacroModel.pickerActions` і `profileOverrideActions` приховують `SPLIT_SCREEN`, коли дія недоступна; UI макросів і профілів використовує ці списки. Додано тести обох фільтрів.
- **MEDIUM (legacyInsets):** `PlatformCompat.legacyInsets` отримав `navBarOnLeft` (у `WindowCompat` визначається за `Surface.ROTATION_270` для зворотного ландшафту) і тепер повертає нижній відступ і в ландшафті (планшет із навбаром знизу). Додано тести для лівого навбару й нижнього навбару в ландшафті.
- **MEDIUM (DockMenuOverlay, жестові відступи):** `WindowCompat.readScreenMetrics` отримав параметр `includeSystemGestures` (типово `true` для `DockService`); `DockMenuOverlay` передає `false`, тож anchor меню знову рахується лише з `systemBars() | displayCutout()`, як до MH, і на Android 13+ геометрія не змінюється.
- **Версія/документація:** `versionName 0.3.0`, `versionCode 3`; оновлено `README.md` і `docs/OWNER_CHECKLIST.md` (чеклист телефону для 0.3.0).

Перевірено: `flock /tmp/corvusdock-gradle.lock ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` — `BUILD SUCCESSFUL`, 513 unit-тестів, 0 падінь/помилок, lint без помилок. **Не перевірено на телефоні:** усі сценарії виправлень і модулів 0.3.0 — немає фізичного пристрою; перелік ручних перевірок додано в `docs/OWNER_CHECKLIST.md`. Інших невиправлених знахідок CRITICAL/HIGH/MEDIUM немає.
