# Рецензія: CorvusDock, модулі M09–M14 і N01–N04 (повна)

Дата: 29.12.2026. Переглянуто `docs/TZ.md`, `docs/BRIEF_FULL.md`, `docs/BEHAVIOR.md`, `docs/BRIEF_0_2.md`, `docs/CRITIC_0_2.md`, `docs/modules/M09.md`–`M14.md`, `N01.md`–`N04.md` і код модулів M09–M14, N01–N04 та їхню взаємодію з `DockService`/`DockView`/`FeatureHooks`. Gradle не запускався, git не змінювався; єдиний створений файл — цей звіт.

## Знахідки

### 1. HIGH — Каліброване очищення фону M09 недосяжне, коли лаунчер не віддає вузли доступності

- Файл:рядки: `app/src/main/java/ua/corvus/dock/feature/clearbg/ClearBackgroundFeature.kt:239-247`, `ClearBackgroundFeature.kt:264-304`, `ClearBackgroundFeature.kt:223-236`, `docs/modules/M09.md:43`
- Сценарій: HyperOS 4 / будь-який випадок, коли `service.windows` порожні або `window.root`/`rootInActiveWindow` лаунчера повертають `null` (саме цей випадок описано в `M09.md:43` як штатний для HyperOS 4). `attemptClear()` викликає `launcherRootsIfForeground()`; вона повертає `null` на `ClearBackgroundFeature.kt:288` (немає пакета переднього вікна) або `:303` (немає жодного root лаунчера). `attemptClear()` на `:243` просто виходить, тож код каліброваного `dispatchTap()` на `:247-260` ніколи не виконується. Через 2 с `onClearTimeout()` знову отримує `null`, на `:233` скидає `pendingClear` і виходить без тоста.
- Наслідок: на пристрої, де вузли лаунчера недоступні, дія «Очистити фон» не натискає навіть попередньо відкалібровану точку і завершується без будь-якого повідомлення. Користувач не розуміє, що потрібно калібрування, хоча сценарій M09.3–M09.4 обіцяє роботу через координати. Потрібно не блокувати координатний fallback відсутністю root (перевіряти foreground-пакет доступним способом або дозволяти калібрований тап за наявності точки) і показувати тост при таймауті.

### 2. MEDIUM — Зміна власного скіна/тумблера M14 не оновлює touchable region і може не перемалювати кружечок

- Файл:рядки: `app/src/main/java/ua/corvus/dock/feature/advanced/AdvancedServiceHook.kt:55-63`, `AdvancedServiceHook.kt:171-177`, `app/src/main/java/ua/corvus/dock/service/DockService.kt:316-320`, `DockService.kt:500-513`, `app/src/main/java/ua/corvus/dock/overlay/DockView.kt:258-263`, `DockView.kt:457-473`
- Сценарій: увімкнути «Свої скіни» або вибрати скін із іншою формою (наприклад, перейти з кола на капсулу чи шестикутник). `AdvancedServiceHook` для `visualChanged` викликає лише `refreshDockView()`, а та — лише `host.setDockPosition()` → `applyLayout()`, який оновлює `WindowManager.LayoutParams` і не викликає `DockView.updatePresentation()` чи `updateTouchableRegion()`. Регіон дотику лишається від попереднього скіна/форми. `draw` читає новий скін із `AdvancedRuntimeState`, але безумовного `invalidate()` теж немає — без стороннього перемальовування новий вигляд може не з'явитися одразу.
- Наслідок: після вибору скіна частина нової форми не приймає дотиків (або зайва стара область перехоплює дотики), а вигляд оновлюється із запізненням до наступного дотику/зміни розміру. Це ламає M14.6–M14.7 і безпосередньо визнано в `docs/modules/M14.md` («може знадобитися додатковий `invalidate`»). Потрібно після зміни візуальних налаштувань M14 викликати `host.invalidateDock()` (або окремий хук перерахунку регіону/перемальовування).

### 3. MEDIUM — Кільце заряду M14 не перемальовується після зміни рівня батареї

- Файл:рядки: `app/src/main/java/ua/corvus/dock/feature/advanced/AdvancedServiceHook.kt:273-289`, `app/src/main/java/ua/corvus/dock/feature/advanced/AdvancedCompositeRenderer.kt:72-75`, `app/src/main/java/ua/corvus/dock/overlay/DockView.kt:258-263`
- Сценарій: увімкнути «Кільце заряду», залишити кружечок на екрані без дотиків. На `ACTION_BATTERY_CHANGED` `handleBatteryIntent()` оновлює лише `AdvancedRuntimeState.updateChargeRing(state)` і не викликає `host.invalidateDock()`; `DockView` малює кільце лише в `draw()` при наступному `invalidate()`. Інших постійних тікерів у M14 немає.
- Наслідок: рівень заряду на кільці застигає на значенні з моменту останнього дотику/перемальовування й не відповідає реальному заряду, доки користувач не торкнеться кружечка або не станеться інша подія перемальовування. Потрібно викликати `host.invalidateDock()` після `updateChargeRing()`.

### 4. MEDIUM — «Скинути всі налаштування» M12 очищає лише спільний DataStore, а не сховища модулів

- Файл:рядки: `app/src/main/java/ua/corvus/dock/settings/DockSettingsRepository.kt:203-209`, `app/src/main/java/ua/corvus/dock/feature/feedback/SystemSettingsContent.kt:177-195`, `app/src/main/java/ua/corvus/dock/feature/advanced/AdvancedSettingsRepository.kt:20-21`, `app/src/main/java/ua/corvus/dock/feature/autohide/AutoHideSettingsRepository.kt:20-21`, `app/src/main/java/ua/corvus/dock/feature/menu/MenuSettingsRepository.kt:16-17`, `app/src/main/java/ua/corvus/dock/feature/improvements/ImprovementsRepository.kt:20-21`, `app/src/main/java/ua/corvus/dock/feature/improvements/TimerRepository.kt:15-16`, `app/src/main/java/ua/corvus/dock/feature/position/PositionBehaviorRepository.kt:20-21`, `app/src/main/java/ua/corvus/dock/feature/clearbg/ClearCalibrationStore.kt:41`, `app/src/main/java/ua/corvus/dock/feature/improvements/CrashGuardStore.kt:48`
- Сценарій: змінити налаштування автоховання M11, меню M10, позиції/поведінки N04, очищення фону M09, покращень/таймерів/запобіжника M13, «Додатково» M14, потім натиснути «Скинути всі налаштування» в M12. Обробник викликає лише `DockSettingsRepository.resetToDefaults()`, який очищає `corvus_dock_settings`; решта перелічених DataStore/SharedPreferences не змінюється.
- Наслідок: після «скидання всіх налаштувань» модулі M09–M14 і N04 зберігають старі значення (профілі автоховання, слоти меню, поведінку позиції, калібрування, таймери, макроси, власні скіни, запобіжник). Це суперечить `docs/modules/M12.md:9` («повертає всі розділи (не лише M12) до дефолтів») і очікуванню користувача; потрібно скидати й локальні сховища модулів або мати відповідні `reset`-хуки.

### 5. MEDIUM — Спільний `USER_DISABLED` дозволяє N04 «Показати кружечок» обійти запобіжник M13 і вимкнення M08

- Файл:рядки: `app/src/main/java/ua/corvus/dock/feature/position/PositionBehaviorController.kt:802-809`, `PositionBehaviorController.kt:290-295`, `app/src/main/java/ua/corvus/dock/feature/improvements/ImprovementsServiceHook.kt:142-145`, `app/src/main/java/ua/corvus/dock/feature/enable/M08Controller.kt:77-80`, `M08Controller.kt:104`, `app/src/main/java/ua/corvus/dock/core/VisibilityArbiter.kt:15-21`
- Сценарій: запобіжник M13 заблокував кружечок (`USER_DISABLED=true`), або користувач вимкнув кружечок тумблером M08. У налаштуваннях «Позиція й поведінка» натиснути «Показати кружечок»: `restoreFromHide()` безумовно виконує `host.setVisibilityReason(VisibilityReason.USER_DISABLED, false)` і показує кружечок, хоча запобіжник/M08 лишаються в стані «вимкнено». Зворотний бік: після перетягування в зону приховування N04 `applyCrashGuard()` M13 на будь-якій емісії налаштувань виставляє `USER_DISABLED=false` (бо `blocked=false`) і повертає прихований кружечок.
- Наслідок: один модуль скидає прапорець видимості, виставлений іншим; блокування запобіжника/M08 обходиться без відповідного скидання, а drag-hide N04 зникає після зміни будь-якого налаштування M13. Потрібні окремі причини видимості для власника (або лічильник/володіння причиною), щоб модуль знімав лише свій прапорець.

### 6. MEDIUM — Запобіжник M13 рахує перезавантаження/примусову зупинку процесу як краш і після трьох спроб блокує кружечок

- Файл:рядки: `app/src/main/java/ua/corvus/dock/feature/improvements/CrashGuard.kt:15-28`, `app/src/main/java/ua/corvus/dock/feature/improvements/CrashGuardStore.kt:11-17`, `CrashGuardStore.kt:38-45`, `app/src/main/java/ua/corvus/dock/feature/improvements/ImprovementsServiceHook.kt:38-45`, `ImprovementsServiceHook.kt:77-88`
- Сценарій: служба доступності працює, `serviceRunning=true` записано в `corvus_crash_guard`. Телефон перезавантажують (або систему/процес примусово вбивають); Android не гарантує виклик `onServiceDestroyed()` при reboot, тому `serviceRunning` лишається `true`. Після старту `onServiceStart()` вважає це аварійним стартом і збільшує `consecutiveCrashes`; після трьох перезавантажень/примусових зупинок поспіль `disabled=true`, і `applyCrashGuard()` ховає кружечок через `USER_DISABLED`.
- Наслідок: звичайні перезавантаження телефону без жодного краху CorvusDock можуть вимкнути кружечок і показати екран «Запобіжник» із пропозицією скинути стан. Потрібно розрізняти збій процесу/краш і штатне завершення/reboot (наприклад, скидати лічильник за часом або зберігати мітку завантаження/останнього чистого старту).

## Перевірено без знахідок

- M09: ланцюг `launcherRootsIfForeground`/`clickByViewId`/`clickByContentDescription`/`dispatchTap`, таймаути очищення й калібрування, звільнення overlay і скасування таймерів при `onServiceDestroyed`; окрім знахідки 1, суттєвих витоків чи крашів не виявлено.
- M10: `DockMenuOverlay` закривається на вибір слота, тап поза меню, Back, таймаут, `HIDDEN`, зміну конфігурації та `onServiceDestroyed`; `DockMenuFeature` знімає scope і не лишає overlay після зупинки служби. Обробка Back у `DockMenuView` присутня; на пристрої не перевірялася фокусуваність `TYPE_ACCESSIBILITY_OVERLAY`.
- M11: `AutoHideServiceHook` знімає ресивер екрана, скасовує scope, скидає pending override; `AutoHideResolver`/`AutoHideSettingsCodec` коректно нормалізують профілі; перевірено взаємодію `onGesture`/`interceptAction` з `GesturesFeature` і `GestureActionsFeature`. Окремих підтверджених дефектів немає.
- M12: `FeedbackCuePlayer` ловить помилки вібрації/тону й звільняє `ToneGenerator`; `FeedbackSystemFeature` прибирає ресурси; експорт/імпорт JSON має `runCatching`; окрім знахідки 4 (скидання), крашів не виявлено.
- M13: таймери (`TimerLogic`, `TimerAlarmScheduler`, динамічний non-exported receiver) скасовуються при `onServiceDestroyed`; тікер UI зупиняється при `HIDDEN`; нічний режим і підказки скидаються при приховуванні; окрім знахідки 6 (запобіжник), інших підтверджених дефектів немає.
- M14: макроси скасовуються на новий запуск/приховання/зміну конфігурації/зупинку служби; `AdvancedGestureAdapter` перехоплює жест із макросом і не дає базовій дії виконатися двічі; `AdvancedSettingsRepository` має corruption handler; окрім знахідок 2–3, інших підтверджених дефектів не виявлено.
- N01: геометрія `EdgeTuck`/`tuckToEdge`/`clampRounded`, застосування в `targetPosition`, захист від вигорання й напівховання перевірені по коду; явних виходів за межі екрана/крашів не виявлено.
- N02: навігація `currentSectionId`, `BackHandler`, закриття drawer, пошук по секціях і статуси меню працюють за кодом; суттєвих дефектів не виявлено (статус калібрування в меню оновлюється не миттєво, але це не критично).
- N03: дії «Плаваюче вікно» немає в `ActionId`/`ActionCatalog`/UI, зайвих дозволів і manifest-записів немає — рішення відповідає опису.
- N04: дефолти `0.2/1.0/15_000L` узгоджені між `PositionBehaviorSettings`, `DockOpacityConfig` і `DockView`; `resetAll()` повертає нові дефолти; шлях `opacityConfig() → setDockOpacityConfig() → setOpacityConfig()` перевірено. Окрім знахідки 5 (спільний `USER_DISABLED`), інших підтверджених дефектів немає.

Телефонні перевірки (HyperOS 3, реальні вікна/вузли доступності, доставка broadcast, жести, важільці, SAF, ланцюжок рендерерів і touch region на пристрої) не виконувалися; Gradle/JUnit не запускалися.

REVIEW-DONE
