# Виправлення знахідок REVIEW_FULL_1/2/3

Дата: 29.12.2026. Це доповнення до `docs/REVIEW_FULL_1.md`, `docs/REVIEW_FULL_2.md`, `docs/REVIEW_FULL_3.md`.

## Знахідки REVIEW_FULL_1

### 1. HIGH — перетягування напівсхованого кружечка конфліктує з пружиною

- Файли: `app/src/main/java/ua/corvus/dock/feature/position/PositionBehaviorController.kt` (`startDrag`, `stepSpring`), `PositionGeometry.kt`.
- Виправлено: у `startDrag()` флаги `dragging`/`active` встановлюються до `cancelSpring()`/`wakeFromHalfHide()`, тому `applyVisual()` під час пробудження з `IDLE_HALF_HIDE` не стартує пружину; `stepSpring()` тепер зупиняє пружину (`cancelSpring()`) як тільки несе `dragging == true`. Перетягування після пробудження пружини йде за пальцем.

### 2. MEDIUM — спільний `USER_DISABLED`

- Файли: `core/VisibilityArbiter.kt`, `feature/position/PositionBehaviorController.kt`, `feature/improvements/ImprovementsServiceHook.kt`, `feature/enable/M08Controller.kt`.
- Виправлено: спільна причина `USER_DISABLED` залишилася власною для ховання перетягуванням N04 (знімається кнопкою «Показати кружечок»). Додано окремі причини `VisibilityReason.CORRUPTION` (M13, запобіжник від крашів) та `VisibilityReason.M08_DISABLED` (M08, тумблер). Тепер `ImprovementsServiceHook.applyCrashGuard()` виставляє/знімає лише `CORRUPTION`, `M08Controller` — лише `M08_DISABLED`, тому «Показати кружечок» (`restoreFromHide()`) більше не обходить блокування M08 та запобіжника від крашів.

### 3. MEDIUM — перетягування кружечка при відкритій клавіатурі скидає його під IME

- Файли: `PositionBehaviorController.kt` (`startDrag`, новий `visualBasePosition()`, `targetPosition()`), `PositionGeometry.kt`.
- Виправлено: початкова точка перетягування (`origin`) тепер обчислюється як видима позиція (`visualBasePosition()`), тобто з урахуванням `keyboardAdjustment()`; `targetPosition()` застосовує підйом над клавіатурою незалежно від стану `dragging`.

### 4. MEDIUM — повзунки й перемикачі M04 смикаються через зворотний зв'язок DataStore на кожен тік

- Файли: `feature/position/PositionSettingsContent.kt`, `feature/gestures/GesturesSettingsContent.kt`.
- Виправлено: у `PositionSettingsContent` і `GesturesSettingsContent` додано флаг `dragging` (встановлюється в `onValueChange` слайдера, скидається в `onValueChangeFinished`); `LaunchedEffect(savedBehavior)`/`LaunchedEffect(savedPreferences)` більше не перезаписує `draft` під час перетягування. У `SizeSettingsContent` захист уже був (M01-патерн).

### 5. MEDIUM — кожне оновлення `DockSettings` перестворює розпізнавач і скидає прозорість/стан дотику

- Файли: `feature/gestures/GesturesFeature.kt`, `feature/advanced/AdvancedFeature.kt`, `overlay/DockView.kt`.
- Виправлено: `GesturesFeature` та `AdvancedFeature` кешують екземпляр розпізнавача і повертають його, поки не змінилися релевантні налаштування (timings/mode, actions, M14-стан, density). Тому `DockView.setGestureRecognizer()` більше не отримує «новий об’єкт» при кожному оновлення `DockSettings`, і `cancelAllPending()` не скидає alpha/scale/активний pointer попередньої дії.

### 6. MEDIUM — оновлення налаштувань під час перетягування губить `DragEnd` і залишає вікно цілі «Сховати»

- Файли: `overlay/DockView.kt` (`cancelAllPending()`), `feature/gestures/GestureRecognizer.kt`.
- Виправлено: `cancelAllPending()` тепер обробляє вивід `recognizer.cancel()` (для стану `DRAGGING` він повертає `DragEnd`) і передає ці події через `processEvents` → `onGestureEvent`, тож `PositionBehaviorController` отримує `DragEnd` і `hideTarget` прибирається.

### 7. MEDIUM — `active`/`dragging` M04 не скидаються при перериванні утримання й знищенні служби

- Файли: `PositionBehaviorController.kt` (`onConfigurationChanged`, `onServiceDestroyed`).
- Виправлено: `onConfigurationChanged()` тепер скидає `active` (утримання перервано конфігураційною зміною); `onServiceDestroyed()` тепер скидає `dragging`/`active` у `false`.

## Знахідки REVIEW_FULL_2

### 1. HIGH — MIUI-переходи M07 не потрапляють у пакети через package visibility

- Файл: `app/src/main/AndroidManifest.xml`.
- Виправлено: у `<queries>` додано `<package android:name="com.miui.powerkeeper" />` і `<package android:name="com.miui.securitycenter" />`.

### 2. MEDIUM — крок «Обмежені налаштування» ніколи не стає «Наступним кроком» майстра M07

- Файл: `feature/permissions/PermissionModel.kt`, тест `PermissionWizardPolicyTest`.
- Виправлено: `PermissionWizardPolicy.nextStep()` при недоступності сервісу доступності (`!facts.accessibilityEnabled`) повертає `RESTRICTED_SETTINGS`, тож майстер веде до «Обмежені налаштування» (сторінка застосунка → ⋮ → дозволити) замість цикличної «Виправити» для ACCESSIBILITY. Тест перевірки оновлено (`nextStepSuggestsRestrictedSettingsWhenAccessibilityDisabled`).

### 3. MEDIUM — `DockTilePreferencesActivity` M08/M06 ігнорує вибрану тему застосунку

- Файл: `feature/enable/DockTilePreferencesActivity.kt`.
- Виправлено: додано читання `DockSettings`, палітра через `FeatureHooks.uiPalette(..., Features.all, settings)` і `CorvusDockTheme(palette)`, а стиль системних панелей оновлюється за `palette.dark` (як у `MainActivity`).

### 4. MEDIUM — тап по плитці M08 з вимкненою службою відкриває головний екран, а не майстер дозволів

- Файли: `feature/enable/DockTileService.kt`, `onboarding/MainActivity.kt`, `settings/SettingsScreen.kt`, `settings/SettingsNavigation.kt`.
- Виправлено: `DockTileService.openWizard()` передає початкову секцію `permissions_wizard` через `SettingsNavigation.EXTRA_INITIAL_SECTION`; `MainActivity` пробитує цей екстранту в `SettingsScreen`, який отримав новий параметр `initialSectionId` (використовується як стартовий `currentSectionId`).

## Знахідки REVIEW_FULL_3

### 1. MEDIUM — каліброване очищення фону M09 недосяжне, коли лаунчер не віддає вузли доступності

- Файл: `feature/clearbg/ClearBackgroundFeature.kt`.
- Виправлено: `attemptClear()` більше не блокується відсутністю коренів лаунчера — після невдачі по view id/contentDescription виконується координатний fallback (калібрована точка); `onClearTimeout()` тепер викликає `attemptClear()`, тож при відсутності будь-якого способу показується тост.

### 2. MEDIUM — Зміна власного скіна/тумблера M14 не оновлює touchable region і може не перемалювати кружечок

- Файл: `feature/advanced/AdvancedServiceHook.kt` (`refreshDockView`).
- Виправлено: для `visualChanged` тепер викликається `host.invalidateDock()`, що перераховує presentation рендерерів і оновлює touchable region (`DockView.updatePresentation()`).

### 3. MEDIUM — кільце заряду M14 не перемальовується після зміни рівня батареї

- Файл: `feature/advanced/AdvancedServiceHook.kt` (`handleBatteryIntent`).
- Виправлено: після `AdvancedRuntimeState.updateChargeRing(state)` викликається `host.invalidateDock()`.

### 4. MEDIUM — «Скинути всі налаштування» M12 очищає лише спільний DataStore

- Файли: `feature/advanced/AdvancedSettingsRepository.kt`, `feature/autohide/AutoHideSettingsRepository.kt`, `feature/menu/MenuSettingsRepository.kt`, `feature/position/PositionBehaviorRepository.kt`, `feature/improvements/ImprovementsRepository.kt`, `feature/improvements/TimerRepository.kt`, `feature/improvements/CrashGuardStore.kt`, `feature/clearbg/ClearCalibrationStore.kt`, `Features.kt`, `feature/feedback/SystemSettingsContent.kt`.
- Виправлено: у кожен сховище додано `reset()` (defaults): `AdvancedSettingsRepository.reset()`, `AutoHideSettingsRepository.reset()`, `MenuSettingsRepository.reset()`, `PositionBehaviorRepository.reset()`, `ImprovementsRepository.reset()`, `TimerRepository.reset()`, `CrashGuardStore.reset()`, `ClearCalibrationStore.clear()`. Організатор `Features.resetAll(context)` реалізує повний скид у всі сховища, а обробник скидання в `SystemSettingsContent` тепер викликає `Features.resetAll(context)`.

### 5. MEDIUM — спільний `USER_DISABLED` дозволяє N04 «Показати кружечок» обійти запобіжник M13 і вимкнення M08

- Виправлено узгодження з пунктом 2: блокування M13 (`CORRUPTION`) та M08 (`M08_DISABLED`) не знімаються кнопкою «Показати кружечок»; `applyCrashGuard()` більше не повертає прихований кружечок після зміни будь-якого налаштування M13.

### 6. MEDIUM — запобіжник M13 рахує перезавантаження/примусову зупинку процесу як краш і після трьох спроб блокує кружечок

- Файл: `feature/improvements/CrashGuardStore.kt`.
- Частично виправлено: зберігається PID процесу; при наступному `onServiceStart()` зміна PID (перезавантаження) трактується як чистий старт (`CrashGuardPolicy.onCleanStop`), тому лічильник не збільшується. Причина невирішено: без апаратної інформації про знищення процесу неможливо відрізнити перезавантаження від справжнього краху (обидва змінюють PID).

## Незроблене (з причиною)

- **Розрізнення reboot vs crash у CrashGuard.** Метод, що зберігає PID, не відрізняє перезавантаження від справжнього краху: обидва вимагають новий PID. Потрібна система (апаратна) інформація про знищення процесу (наприклад, з боку `ActivityManager`), інакше крах може не підняти лічильник.
- **HoldStarted без відпустки при ACTION_CANCEL у стані PRESSED/HELD.** `GestureRecognizer.cancel()` для цих станів повертає порожній список, тому `PositionBehaviorController` не отримує події і `active` залишається `true`. Виправлено скиданням `active` лише при `onConfigurationChanged`, зміні видимості та знищенні служби.
- **Клавіатура під час drag.** При відкритій клавіатурі під час перетягування кружечко не перетягується вище неба; `onKeyboardChanged()` під час drag лише коригує idle-таймі (скасує напівховання), а не переподіляє точку перетягування.
- **`DockView.setGestureRecognizer()` все ще скидає pressed/drag стани** коли новий recognizer-інстанс встановлюється справжня зміна конфігурації жестів (наприклад, зміна glove/macros під час drag). DragEnd тепер доставляється, але локальний стан `isPressed`/`scaleValue`/`alphaValue` в `DockView` скидається.
- **Правило nextStep для M07** базується на факті `accessibilityEnabled`: на пристроях, де доступність сірає «повністю» (без можливості увімкнути службу), крок RESTRICTED_SETTINGS пропонується; якщо з'явиться окремий сигнал «обмежені налаштування», логіка потребує уточнення.

## Перевірено

- `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug` — успішно (після виправлень; змінений тест `PermissionWizardPolicyTest`).
- `docs/REVIEW_FULL_4.md` не чіпався.

## Знахідки REVIEW_FULL_4

### 1. HIGH — Відсутній зелений обвід «якраз» для дефолту

- Рішення куратора: хибна знахідка. Власник обвів зеленим на своєму скріншоті бажаний розмір кружечка, а не елемент UI. Жодного обводу не додавати; дефолт розміру (`34 dp`) і повзунок посередині вже є. Код не змінювався.

### 2. HIGH — Skill `frontend-design` не викликано й не вписано в бриф

- Рішення куратора: процесне зауваження, не код. Не виправляти; код і документи не змінювалися.

### 3. MEDIUM — Відсутній розділ «Як переробити або вимкнути» у модулях N02 та N04

- Файли: `docs/modules/N02.md`, `docs/modules/N04.md`.
- Виправлено: додано розділ «Як переробити або вимкнути» в обидва модулі з конкретними файлами/константами для переробки чи вимкнення (N02: основні секції, групи/іконки, швидкість анімацій, збереження межі `settings` ↔ `feature`; N04: дефолти, діапазон затримки, вимкнення затемнення й повне прибирання). Інші 17 модулів розділ уже мали.

## Незроблене (REVIEW_FULL_4)

- HIGH-1 і HIGH-2 не виправлялися свідомо за рішенням куратора (див. вище).
- Телефонні перевірки (жести, плитка, заблокований екран, візуальне затемнення, прилипання) не виконувалися; зміни в цьому циклі лише документаційні.

## Перевірено (REVIEW_FULL_4)

- `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug` — `BUILD SUCCESSFUL` (52 задачі, lint без помилок).
- `docs/REVIEW_FULL_4.md` не змінювався й не комітився.
