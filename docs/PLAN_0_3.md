# PLAN — універсальність CorvusDock без поломки наявного

Джерело вимог: `BRIEF.md`. Вхід: `REPORT.md`, `src/` (код), `src/docs/`.
Позначки: ВЖЕ Є / ЧАСТКОВО / НЕМАЄ — за кодом; вердикт: РОБИМО / ВІДКЛАСТИ / НЕ РОБИМО.
Кожен пункт — окремий модуль/гілка/коміт; наявна поведінка `BEHAVIOR.md` не змінюється.

## 0. Перевірка API (developer.android.com) і виправлення REPORT

| Твердження REPORT | Перевірка | Висновок |
|---|---|---|
| `GLOBAL_ACTION_TAKE_SCREENSHOT` «API 34, не підтверджено» | **API 28** (`AccessibilityService#GLOBAL_ACTION_TAKE_SCREENSHOT`, https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#GLOBAL_ACTION_TAKE_SCREENSHOT) | ХИБНЕ (34). Працює на minSdk 33 → fallback для Android 13 не потрібен, викинути |
| `attachAccessibilityOverlayToDisplay/Window` «Android 15+» | **API 34** (обидва; https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#attachAccessibilityOverlayToDisplay(int,%20android.view.SurfaceControl), …#attachAccessibilityOverlayToWindow(int,%20android.view.SurfaceControl)) | ХИБНЕ (15+ = 35). Не потрібні, див. п.8 |
| `setSystemGestureExclusionRects` без меж | **API 29**; ліміт **200dp** по вертикалі; ліміт не діє при прихованій навбарі (stickily hidden), IME, home activity (https://developer.android.com/reference/android/view/View#setSystemGestureExclusionRects(java.util.List%3Candroid.graphics.Rect%3E)) | Уточнено: одного прямокутника кружечка (≤~80dp) достатньо, але дія обмежена 200dp і не гарантована на overlay |
| `AdvancedProtectionManager` | **API 36** (https://developer.android.com/reference/android/security/advancedprotection/AdvancedProtectionManager); дозвіл `QUERY_ADVANCED_PROTECTION_MODE` — **API 36** (https://developer.android.com/reference/android/Manifest.permission#QUERY_ADVANCED_PROTECTION_MODE), оголошується в маніфесті; рівень захисту на сторінці не вказано → перевірити наживо, виклик лише на API 36+ у try/catch | РОБИМО як окрема перевірка; на <36 — «невідомо» |
| `takeScreenshot(int, Executor, TakeScreenshotCallback)` (кандидат) | **API 30**; потрібен meta-data `android:canTakeScreenshot="true"` (https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#takeScreenshot(int,%20java.util.concurrent.Executor,%20android.accessibilityservice.AccessibilityService.TakeScreenshotCallback)) | Не потрібен: GLOBAL_ACTION працює з API 28 |
| «WRITE_SECURE_SETTINGS — API?» | дозвіл з **API 3**, `signature\|privileged` (лише ADB `pm grant`), не runtime (https://developer.android.com/reference/android/Manifest.permission#WRITE_SECURE_SETTINGS) | Підтверджено; отримати з UI неможливо |

Усі нові API — framework, без нових бібліотек і без дозволу INTERNET.

## 1. Таблиця 17 пунктів

| № | Пункт REPORT | Стан у коді (файл:рядок) | Вердикт | Причина |
|---|---|---|---|---|
| 1 | Детекція Advanced Protection + екран | НЕМАЄ (`rg AdvancedProtection` — 0) | РОБИМО | API 36 доступний; попередження рятує від «мовчки не працює» |
| 2 | Онбординг Restricted settings | ЧАСТКОВО: `PermissionModel.kt:5,51` (`RESTRICTED_SETTINGS` = `accessibilityEnabled`), `PermissionWizardUi.kt`, `strings_permissions.xml` | РОБИМО | Є лише загальний пункт; немає покрокових текстів для sideload/Play Protect |
| 3 | Анти-вбивство: статус + відновлення + попередження | ЧАСТКОВО: `M08Controller.kt:58-68,122` (статус, `removeService`, `disableSelf`), `M08Models.kt`; немає сповіщень/FGS/детекції Crashed services | РОБИМО (без примусового увімкнення) | Сповіщення + статус реальні; force-enable неможливий без ADB/OEM |
| 4 | OEM-картки фон/автозапуск + deep links | ЧАСТКОВО: `PermissionActions.kt:40-46` (лише Xiaomi `com.miui.powerkeeper/.ui.HiddenAppsConfigActivity` + загальні) | РОБИМО (разом з п.12) | Додати таблицю виробник→екрани (Samsung, Pixel, ColorOS, vivo, Honor, Huawei, Motorola) |
| 5 | ADB-дозволи + graceful degradation | ЧАСТКОВО: `PermissionModel.kt:89-90`, `PermissionActions.kt:97-106`, `PermissionWizardUi.kt:254,326-328`, `strings_permissions.xml:15,49-50` | РОБИМО | Додати OEM-попередження (Xiaomi USB security, ColorOS optimize) і перехід до налаштувань замість тупика |
| 6 | Надійний Clear all | ЧАСТКОВО: `ClearBackgroundLogic.kt` (ID/EN/UK/ZH, `CalPoint`, `ClearCalibration`, `TIMEOUT_MS=2000`, `MAX_SCANNED_NODES=800`), `ClearBackgroundFeature.kt` | РОБИМО (остання хвиля) | Бракує RU-описів, per-launcher таблиці, повторного пошуку; swipe/скрол — ризиковано, лише з ручним тестом |
| 7 | Конфлікт бічних панелей/жесту «назад» | НЕМАЄ (`DockView.kt` без `setSystemGestureExclusionRects`; лише `WindowInsets.Type.mandatorySystemGestures()` `DockService.kt:625`) | РОБИМО | API 29, ризик мінімальний, try/catch, поведінка інших не змінюється |
| 8 | Foldable/планшетна геометрія | ЧАСТКОВО/переважно Є: `DockService.kt:174-224,618-630`, `DockPosition.kt`, `PositionFeature.kt:39-41`, `PositionBehaviorController.kt:101`, `PositionGeometry.kt` (`EdgeTuck`, `EDGE_OVERLAP_FRACTION=0.08`), `AdvancedServiceHook.kt:97,165` | ВІДКЛАСТИ | Код уже перераховує позицію/інсети/кути; `attachAccessibilityOverlay*` не потрібен (API 34); бракує тестів і живого пристрою |
| 9 | Скриншот: приховати + fallback Android 13 | ВЖЕ Є: `GestureActionsFeature.kt:262-271` (`VisibilityReason.SCREENSHOT`, `finally`), `ActionCatalog.kt:52` (150 мс); GLOBAL_ACTION = API 28 | НЕ РОБИМО | Хибне твердження REPORT; працює на всіх minSdk 33+ |
| 10 | Сповіщення/вібрація | ЧАСТКОВО: `AndroidManifest.xml:6-7`, `PermissionStatusReader.kt:21`, `PermissionWizardUi.kt:244-248`; `NotificationManager/Channel` — 0 збігів; вібрація `FeedbackCuePlayer`/`ImprovementsServiceHook.kt` | РОБИМО | Потрібен канал для п.3/17; `areNotificationsEnabled` для діагностики |
| 11 | Яскравість/поворот без WRITE_SECURE_SETTINGS | ЧАСТКОВО/переважно Є: `ActionId.kt:31-32`, `MenuModel.kt:140-141`, `MenuSettingsContent.kt:102,117,557-572`, `MenuActionExecutor.kt:89-100,147-215` (WRITE_SETTINGS, `canWriteSettings`, `ACTION_MANAGE_WRITE_SETTINGS`) | РОБИМО (малий) | Додати fallback «відкрити системні налаштування» замість тоста при відмові; WRITE_SECURE не потрібен |
| 12 | Quick-start картки топ-8 оболонок | НЕМАЄ | РОБИМО (разом з п.4) | Тексти+deep links; окремі ресурси, без зміни логіки |
| 13 | Діагностика без INTERNET | ЧАСТКОВО/НЕМАЄ: `LocalLog.kt` (кільцевий лог), `DiagnosticsDialog` `PermissionWizardUi.kt`; експорт лише налаштувань `SettingsJsonCodec.kt`/`SkinModel.kt:60` | РОБИМО | Додати звіт (OEM, API, дозволи, статус сервісу, останні події) + `ACTION_SEND` text/plain; без мережі |
| 14 | Локалізація/матчинг Clear all | ЧАСТКОВО: `ClearBackgroundLogic.kt:41-44,57-59` (UK є, RU немає), 6 ID | РОБИМО (частина п.6) | Таблиця синонімів + RU/EN нормалізація; без ризику, покривається тестами |
| 15 | OEM-intent-и (неофіційні) | ЧАСТКОВО: лише Xiaomi (`PermissionActions.kt:40-46`), `queries` у `AndroidManifest.xml:14-23` | РОБИМО (частина п.4) | Кожен інтент у try/catch + fallback на `ACTION_APPLICATION_DETAILS_SETTINGS`; retry-таблиця |
| 16 | Зовнішні дисплеї (DeX/Smart Connect) | НЕМАЄ (TZ: основний дисплей; `DisplayManager` — 0 збігів) | ВІДКЛАСТИ | Немає пристрою для перевірки; за межами TZ; потребує окремого дослідження |
| 17 | Сповіщення про вимкнення accessibility на AOD/локскріні | НЕМАЄ (ховання на lockscreen/AOD є в `VisibilityArbiter`/`AutoHideServiceHook.kt`) | РОБИМО (частина п.10) | Одноразове сповіщення після вимкнення, без спаму; стан у `M08Controller` |

## 2. Пункти РОБИМО

### M-A. Дозволи й онбординг (пункти 1, 2, 5)
- **Мета:** користувач бачить, чому Accessibility вимкнено і як надати дозволи саме на його пристрої.
- **Нові файли:** `feature/permissions/AdvancedProtectionPolicy.kt` (чиста логіка: `isEnabled: Boolean?`, `OnboardingHint?`), `feature/permissions/OemPermissionGuide.kt` (чиста таблиця `Manufacturer -> steps/links`), `feature/permissions/AdvancedProtectionEffect.kt`; тести `AdvancedProtectionPolicyTest.kt`, `OemPermissionGuideTest.kt`.
- **Зміни:** `PermissionStatusReader.kt` (+`facts.advancedProtection: Boolean?` через `AdvancedProtectionManager` лише `Build.VERSION.SDK_INT >= 36`, try/catch), `PermissionModel.kt` (нова `PermissionKey.ADVANCED_PROTECTION` або банер, `isManual=true`, не блокує інші), `PermissionWizardUi.kt` (банер/діалог + кроки), `PermissionActions.kt` (deep links з таблиці; без нових `queries`, крім потрібних пакетів), `AndroidManifest.xml` (`QUERY_ADVANCED_PROTECTION_MODE`), `strings_permissions.xml` (+ окремий `strings_oem_guides.xml`).
- **Ризик:** низький — лише нові елементи UI; `PermissionWizardPolicy.status` не змінює порядок/логіку інших ключів.
- **Захист:** окремі policy-функції без Android-залежностей; API 36+ і try/catch; на інших пристроях банер не показується; OEM-інтенти fallback-яться на системні налаштування.
- **Unit-тести:** `AdvancedProtectionPolicyTest` (36+ on/off/null, <36 → null), `OemPermissionGuideTest` (Xiaomi/Samsung/Pixel/OPPO/vivo/Honor/Huawei/Motorola → очікувані кроки й fallback, невідомий виробник → generic), `PermissionWizardPolicyTest` розширити.
- **Ручна перевірка:** Pixel/Android 36 з Advanced Protection on/off; Xiaomi 14T Pro (кнопки Miui powerkeeper, autostart); Samsung (fallback); перевірити, що решта пунктів майстра виглядає як до змін.
- **Відкат:** окремий коміт `feat(permissions): ...`; прибрати ключ/банер/файли — решта не залежить.

### M-B. OEM-картки й quick-start (пункти 4, 12, 15)
- **Мета:** готові екрани «дозвольте фон/автозапуск» для топ-8 оболонок.
- **Нові:** `feature/onboarding/OemQuickStart.kt` (дані: назва, кроки, список Intent-ів), `OemQuickStartTest.kt`, `res/values/strings_oem_guides.xml` (+ локалі en/uk за наявною схемою).
- **Зміни:** екран онбордингу/майстра дозволів підключає картки; `PermissionActions.kt` — запуск першого робочого інтенту зі списку, інакше `ACTION_APPLICATION_DETAILS_SETTINGS`; `AndroidManifest.xml` `<queries>` лише для відомих OEM-пакетів.
- **Ризик:** низький; не змінює наявні переходи кнопок.
- **Захист:** лише `resolveActivity` + try/catch; на невідомих — generic-картка; ніяких прямих викликів без перевірки.
- **Unit-тести:** `OemQuickStartTest` — для кожного виробника непорожні кроки, перший інтент валідний, невідомий → generic, немає дублікатів пакетів у `<queries>`.
- **Ручна перевірка:** Xiaomi/reальний пристрій — кнопка відкриває потрібний екран; Samsung/Pixel — очікуваний fallback; перевірити, що онбординг не перекриває налаштування.
- **Відкат:** один коміт; вимкнути показ карток у UI.

### M-C. Сповіщення й анти-вбивство (пункти 3, 10, 17)
- **Мета:** попередити, коли Accessibility вимкнено, і дати шлях увімкнути.
- **Нові:** `feature/enable/ServiceNotification.kt` (канал `accessibility_alert`, framework `NotificationManager`/`NotificationChannel`, API 26+), `ServiceAlertPolicy.kt` (чиста логіка: коли показати один раз, коли прибрати), `ServiceAlertPolicyTest.kt`; рядки `strings_m08.xml`.
- **Зміни:** `M08Controller.kt` — при виявленні вимкнення/`accessibility_enabled=0`/відсутності в `ENABLED_ACCESSIBILITY_SERVICES` показати сповіщення (один раз на перехід `ON→OFF`), `PendingIntent` на налаштування Accessibility; прибрати при увімкненні; перевіряти `areNotificationsEnabled`; `M08Models.kt` — статус `NEEDS_RECOVERY`; діагностика показує стан сповіщень.
- **Ризик:** середній — `M08Controller` впливає на плитку/повне вимкнення.
- **Захист:** логіка рішень у чистій `ServiceAlertPolicy`; `M08Controller` лише викликає side-effect; `NotificationManager` у try/catch; на всіх пристроях канал створюється ліниво; жодних FGS/нових дозволів.
- **Unit-тести:** `ServiceAlertPolicyTest` (ON→OFF → show; повторний виклик → не дублювати; OFF→ON → cancel; немає дозволу → не падати), `M08ModelsTest` розширити; `PermissionWizardPolicyTest`.
- **Ручна перевірка:** вимкнути службу в налаштуваннях → одне сповіщення, тап відкриває Accessibility; увімкнути → зникає; вимкнути дозвіл сповіщень → застосунок не падає.
- **Відкат:** коміт; сповіщення не впливає на `disableSelf`/`removeService` — прибрати виклики.

### M-D. Жестовий конфлікт бічних панелей (пункт 7)
- **Мета:** кружечок біля краю не перехоплює системний свайп/бічну панель.
- **Нові:** `overlay/GestureExclusionMath.kt` (чиста функція: `rects(view, touchableRect)` → `List<Rect>` з обрізкою вертикалі до 200dp, порожньо коли приховано), `GestureExclusionMathTest.kt`.
- **Зміни:** `DockView.kt` — виклик `setSystemGestureExclusionRects` у `onLayout`/оновленні регіону (API 29+; minSdk 33), лише для видимої кружечкової області; `try/catch`.
- **Ризик:** середній (тач-регіон); може вплинути на `CircleTouchRegionTest`.
- **Захист:** окрема чиста математика; ректи лише в межах view і ≤200dp; при `HIDDEN` — порожній список; на помилку — no-op.
- **Unit-тести:** `GestureExclusionMathTest` (межі екрана, 200dp clamp, hidden → empty, rotating/size), наявний `CircleTouchRegionTest` має лишитись зеленим.
- **Ручна перевірка:** жест «назад» з обох країв; свайп від краю; кружечок у 4 позиціях; після повороту/згортання; перевірити, що натискання на кружечок не зламалось.
- **Відкат:** один коміт; вилучити виклик у `DockView.kt` (математика лишається неиспользуваною, або прибрати файл).

### M-E. Яскравість/поворот: graceful degradation (пункт 11)
- **Мета:** при відмові `WRITE_SETTINGS` відкривати потрібний системний екран, а не лише тост.
- **Зміни:** `MenuActionExecutor.kt` — `reject` повертає причину; додати intent на `Settings.ACTION_DISPLAY_SETTINGS`/`ACTION_MANAGE_WRITE_SETTINGS` (вже є `:100`); `MenuSettingsContent.kt:557-572` — кнопка «Відкрити налаштування» для відмови; нових permission-ів/WRITE_SECURE не додавати.
- **Ризик:** низький; змінюється лише гілка помилки.
- **Захист:** `try/catch`, `resolveActivity`; успішний шлях `putInt` не змінюється.
- **Unit-тести:** чиста `MenuTargetDecision` (або розширити `MenuLogicTest`): `canWrite=false` → `OpenSettings`, `true` → `Toggle`; наявні `MenuLogicTest`/`MenuGeometryTest` зелені.
- **Ручна перевірка:** відкликати WRITE_SETTINGS → дія яскравості/повороту відкриває налаштування; надати дозвіл → працює як раніше.
- **Відкат:** один коміт; повернути попередній `reject`.

### M-F. Діагностика без INTERNET (пункт 13)
- **Мета:** користувач може поділитися звітом про стан (для відладки на пристрої).
- **Нові:** `core/DiagnosticsReport.kt` (чистий формувальник тексту: OEM, API, версія, дозволи, стан служби, останні N подій `LocalLog`), `DiagnosticsReportTest.kt`; кнопка «Поділитися» у `DiagnosticsDialog` (`PermissionWizardUi.kt`), `strings_permissions.xml`.
- **Ризик:** низький; лише читання наявних даних.
- **Захист:** чиста функція; `ACTION_SEND` (`text/plain`) через `Intent.createChooser`, try/catch; без `FileProvider`, без мережі; жодних секретів (лише факти й власні логи).
- **Unit-тести:** `DiagnosticsReportTest` — детермінований вивід для фейкових фактів, кільцевий лог обрізається до N, порожні поля не ламають формат.
- **Ручна перевірка:** відкрити діагностику → «Поділитися» → обрати месенджер/нотатки; перевірити, що звіт містить OEM/API/дозволи/статус.
- **Відкат:** один коміт; прибрати кнопку/файл.

### M-G. Надійний Clear all (пункти 6, 14) — ОСТАННЯ ХВИЛЯ
- **Мета:** знаходити кнопку на більшій кількості лаунчерів без хибних натискань.
- **Зміни:** `ClearBackgroundLogic.kt` — розширити `EXACT_DESCRIPTIONS` (RU: «очистить», «очистить все», «закрыть все»), ID-таблицю (лаунчери/версії), додати нормалізацію (trim/lower/тире/пробіли), повторний пошук у межах таймауту; `ClearBackgroundFeature.kt` — повторний прохід, якщо перший не знайшов (без зміни калібрування).
- **Ризик:** високий — автонатискання в чужому UI; можливі хибні спрацювання.
- **Захист:** пріоритет ID → точний опис → частковий; мінімальна довжина; `MAX_SCANNED_NODES`; калібрування має приоритет; ліміт спроб 1; усі рядки — в одній таблиці для тестів.
- **Unit-тести (ДО змін):** розширити `ClearBackgroundLogicTest` — RU/UK/EN/ZH описи, хибні кандидати («close», «clear» в іншому контексті), нормалізація, пріоритет ID, timeout/порожній список; наявні тести зелені.
- **Ручна перевірка:** Recents на Xiaomi/Stock/Pixel; перевірити, що звичайні додатки не закриваються хибно; калібрування працює; скріншот-жест не зачеплено.
- **Відкат:** один коміт; таблиці/повторний пошук ізольовані в `ClearBackgroundLogic.kt`.

## 3. Хвилі й паралельність

- **Хвиля 0 (до коду):** регресійні тести (див. §4) — `PermissionWizardPolicyTest`, `M08ModelsTest`, `ClearBackgroundLogicTest`, `MenuLogicTest`, `CircleTouchRegionTest`, `VisibilityArbiterTest`, `DockPositionTest`, `PositionGeometryTest`. Нічого не змінює; має бути зелено.
- **Хвиля 1 (нульовий ризик для поведінки):** M-A (1,2,5), M-B (4,12,15), M-F (13). Паралельно: M-A і M-B можна разом лише якщо різні файли; обидва чіпають `PermissionActions.kt`/`AndroidManifest.xml`/`strings_permissions.xml` → **спершу M-A**, потім M-B, або розвести таблиці в окремі файли й `queries` додавати одним комітом M-B. M-F — окремо від них (файли `core/DiagnosticsReport.kt`, `DiagnosticsDialog`).
- **Хвиля 2 (малий/середній ризик):** M-C (3,10,17), M-E (11), M-D (7). M-C і M-E паралельні (різні файли: `feature/enable/` vs `feature/menu/`); M-D окремо (`DockView.kt`).
- **Хвиля 3 (ризик):** M-G (6,14). Тільки після ручної перевірки хвиль 1–2.
- **Відкласти:** п.8 (геометрія — вже покрито, додати тести пізніше), п.16 (зовнішні дисплеї). **Не робити:** п.9 (вже є, API 28).

## 4. Регресійний захист

**Наявні тести (51 файл), які страхують:**
- Дозволи: `feature/permissions/PermissionWizardPolicyTest.kt`.
- M08/плитка: `feature/enable/M08ModelsTest.kt`.
- Clear all: `feature/clearbg/ClearBackgroundLogicTest.kt`.
- Жести/меню: `feature/menu/MenuLogicTest.kt`, `MenuGeometryTest.kt`, `feature/gestures/GestureRecognizerTest.kt`, `GesturePresetsTest.kt`, `gesture/GestureTimingsTest.kt`, `ActionRegistryTest.kt`, `DoubleTapPlannerTest.kt`.
- Видимість/автоховання: `core/VisibilityArbiterTest.kt`, `core/BoundaryTest.kt`, `feature/autohide/*` (6 файлів).
- Геометрія: `overlay/DockPositionTest.kt`, `overlay/CircleTouchRegionTest.kt`, `feature/position/*` (4 файли), `feature/size/SizeModelTest.kt`.
- Налаштування: `settings/SettingsCodecTest.kt`, `SettingsSchemaTest.kt`, `SettingsMenuModelTest.kt`, `SettingsSearchTest.kt`, `SkinModelTest.kt`.
- Інше: `feature/improvements/*`, `feature/advanced/*`, `feature/appearance/*`, `feature/theme/*`, `feature/feedback/FeedbackModelTest.kt`.

**Тестів бракує — написати ДО змін (хвиля 0):**
1. `AdvancedProtectionPolicyTest` — API <36/36+, on/off/null/exception.
2. `OemPermissionGuideTest` — 8 виробників, невідомий, fallback-intent, відсутність дублікатів у `<queries>`.
3. `ServiceAlertPolicyTest` — одноразове створення/скасування сповіщення, переходи ON/OFF, немає дозволу.
4. `DiagnosticsReportTest` — детермінізм, обрізка логів, порожні поля.
5. `GestureExclusionMathTest` — clamp 200dp, межі view, hidden → empty, поворот.
6. `MenuTargetDecisionTest` (або розширення `MenuLogicTest`) — `canWrite` false → open settings.
7. Розширити `ClearBackgroundLogicTest` — RU-описи, нормалізація, хибні кандидати, пріоритет ID.

**Чекліст «нічого не зламалось» після кожної хвилі:**
- [ ] `cd src && ./gradlew testDebugUnitTest` — усі 51 + нові тести зелені.
- [ ] `./gradlew :app:assembleDebug` (або `compileDebugKotlin`) — компіляція без нових дозволів INTERNET.
- [ ] Ручна перевірка на пристрої: кружечок показується/ховається на lockscreen, fullscreen, клавіатурі; жестів 4 сторони; скриншот приховує на кадр; меню відкривається; майстер дозволів і діагностика відкриваються; плитка M08 у 3 станах.
- [ ] `BEHAVIOR.md`: не змінено жодне правило (перевірити diff лише своїх файлів; `VisibilityArbiter`, `DockPosition`, `GestureMappings` — без змін).
- [ ] Немає нових `queries`/permissions, крім `QUERY_ADVANCED_PROTECTION_MODE` і OEM-пакетів у M-A/M-B.
- [ ] Після хвилі — один коміт/модуль, окрема гілка; відкат = revert коміту.

## 5. Відкриті питання до власника

1. Чи дозволено додати `QUERY_ADVANCED_PROTECTION_MODE` (API 36) і показувати банер лише на Android 16+? (на 13–15 пункт не з’явиться).
2. Чи ОК додавати неофіційні OEM-інтенти (Xiaomi/ColorOS/Honor тощо) з fallback, чи обмежитись офіційними системними екранами?
3. Чи потрібне постійне (ongoing) сповіщення про вимкнену службу, чи лише одноразове після переходу ON→OFF (щоб не спамити)?
4. Діагностика: достатньо ділитися текстом (`ACTION_SEND`) чи потрібен файл `.txt` у кеші застосунку?
5. Clear all: які мови/лаунчери пріоритетні (uk/en/ru/zh/de/…), і чи можна додати повторний пошук із затримкою?
6. Чи є пристрій для тестування foldable/планшета та DeX (пункти 8, 16) — чи лишаємо їх відкладеними?
7. Чи потрібні додаткові мови текстів нових карток (крім uk/en, як у наявних ресурсах)?

КІНЕЦЬ ПЛАНУ
