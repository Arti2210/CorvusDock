# Рецензія: CorvusDock, чек-лист власника (OWNER_CHECKLIST)

Дата: 29.12.2026. Джерела: `docs/OWNER_CHECKLIST.md`, `docs/TZ.md`, `docs/BRIEF_FULL.md`, `docs/BEHAVIOR.md`, код (`app/src/main/java`, `app/src/main/res`), `docs/modules/M00.md`–`M14.md`, `N01.md`–`N04.md`. Gradle і git не викликалися/не змінювалися; єдиний створений файл — цей звіт.

## Знахідки

### 1. HIGH — Відсутній зелений обвод «якраз» для дефолту (пункт E: «Повзунок розміру»)

- Файл:рядки: `app/src/main/res/values/strings_size.xml:3-8` (рядків «якраз»/зеленого обводу немає), `app/src/main/java/ua/corvus/dock/feature/size/SizeSettingsContent.kt:47-95` (секція «Розмір» містить лише повзунок `Slider` і кнопку «За замовчуванням»; жодної позначки дефолту), `app/src/main/java/ua/corvus/dock/feature/size/SizeModel.kt:6-8` (дефолт `34 dp`, середина повзунка `0.5`), `docs/OWNER_CHECKLIST.md:7`.
- Сценарій: відкрити застосунок → «Налаштування» → розділ «Розмір». Повзунок центристований на дефолті (`34 dp`), але ніколи не відображає дефолт із зеленим обводом «якраз», що вимагає чек-лист. Пункт E не виконано.
- Наслідок: користувач не бачить, який розмір є за замовчуванням; можливе випадкове вваження іншого значення дефолтним.

### 2. HIGH — Skill `frontend-design` не викликано й не вписано в бриф воркеру (пункт K)

- Файл:рядки: `docs/OWNER_CHECKLIST.md:13`, `docs/TZ.md:9`; grep по проєкту: `frontend-design` згадується лише в цих двох документах.
- Сценарій: для правок інтерфейсу (меню, скіни) ТЗ вимагає спершу завантажити skill `frontend-design` і показати дизайн-план, або вписати його в бриф воркеру. Ні викликано, ні вписано.
- Наслідок: процесний пункт чек-листа не виконано.

### 3. MEDIUM — Відсутній розділ «Як переробити або вимкнути» у модулях N02 та N04

- Файл:рядки: `docs/modules/N02.md` (розділ «Як переробити або вимкнути» відсутній), `docs/modules/N04.md` (аналогічно), відносно `docs/OWNER_CHECKLIST.md:16` («кожен пункт окремим модулем, який можна переробити) та `docs/BRIEF_FULL.md` (правило переробки кожного модуля).
- Сценарій: жоден файл N02.md/N04.md не дає способу відключити/переробити пункт модуля, навіть попади M00–M14 мають такий розділ.
- Наслідок: правило «кожен пункт окремим модулем, який можна переробити» виконується для 17 з 19 модулів.

## Позначення пунктів чеклиста OWNER_CHECKLIST.md

| # | Пункт | Статус | Файл:рядок | Примітка |
|---|---|---|---|---|
| 1 | Усе з docs/TZ.md (повністю; без заглушк, TODO, дозволу INTERNET) | є | `app/src/main/AndroidManifest.xml:5-12` | allowlist = 5 дозволів з TZ §13; INTERNET нема; TODO/заглушок нема в коді; `queries` MAIN/LAUNCHER є |
| 2 | До 10 варіантів кружечка й усі скіни та теми, які перелічувалися | є | `app/src/main/java/ua/corvus/dock/settings/SkinModel.kt:6-17` (10 скінів), `app/src/main/java/ua/corvus/dock/feature/appearance/SkinCatalog.kt:22-100` (усі 10), `app/src/main/java/ua/corvus/dock/feature/theme/AppThemes.kt:16-45` (7 тем) | TZ вимагає мінімум 6 скінів, BRIEF_FULL — 10; реалізовано 10 |
| 3 | Перемикач мови в архітектурі, поки що лише українська | є | `app/src/main/java/ua/corvus/dock/feature/theme/ThemeSettingsUi.kt:161-170` (форсуються `uk`), `app/src/main/res/values/strings_m06.xml:20-22` (лише «Українська») | жодної іншої мови в списку нема |
| 4 | Меню з налаштуваннями, видиме в самому застасунку | є | `app/src/main/java/ua/corvus/dock/onboarding/MainActivity.kt:65` (`SettingsScreen`), `app/src/main/java/ua/corvus/dock/settings/SettingsScreen.kt:204-260` (drawer, кнопка меню, окремі екрани розділів) | меню доступне в самому застасунку |
| 5 | Повзунок розміру: даний завеликий, дефолт із зеленим обводом «якраз», повзунок посередині | нема (HIGH — пункт 1) | `app/src/main/java/ua/corvus/dock/feature/size/SizeSettingsContent.kt:85-95`, `app/src/main/res/values/strings_size.xml:3-8` | зелений обвод «якраз» відсутній; лише дефолт 34 dp у середині повзунка |
| 6 | Призначення інших дій на жести з меню; стандартні дії за дефолтом лишаються | є | `app/src/main/java/ua/corvus/dock/feature/gestures/GesturePresets.kt:26-37`, `app/src/main/java/ua/corvus/dock/feature/gestures/GesturePresets.kt:31-38` (`GestureActionRouter.actionFor`), `app/src/main/java/ua/corvus/dock/feature/actions/GestureSettingsSection.kt:53` | збережені пресети Huawei/стандартні, інші дії призначаються на жести |
| 7 | Кружечка НЕМАЇ на заблокованому екрані | є | `app/src/main/java/ua/corvus/dock/core/VisibilityArbiter.kt:11` (`KEYGUARD_LOCKED → HIDDEN`), `app/src/main/java/ua/corvus/dock/core/VisibilityArbiter.kt:41`, `app/src/main/java/ua/corvus/dock/service/DockService.kt:104-111, 128, 593-596` | при старті служби на заблокованому екрані `keyguardLocked` читається; причина `KEYGUARD_LOCKED` приховує вікно |
| 8 | Продумано, де кнопка ховається, як ховається, куди переміщається і куди ні (docs/BEHAVIOR.md) | лише на телефоні | `app/src/main/java/ua/corvus/dock/core/VisibilityArbiter.kt:15-60`, `docs/BEHAVIOR.md` таблиця ховання | кодова база (причини в `VisibilityReason`) є; поведінка на пристрої перевірялась б не було |
| 9 | Увімкнення/вимкнення зі шторки (плитка) | лише на телефоні | `app/src/main/java/ua/corvus/dock/feature/enable/DockTileService.kt:13-80` (toggle у `onClick`, відкриття налаштувань APK), `app/src/main/java/ua/corvus/dock/feature/enable/M08Controller.kt:187-196` (`requestAddTileService`), `app/src/main/AndroidManifest.xml` (TileService, `ACTION_QS_TILE_PREFERENCES`) | кодова реалізація є; реалізація на HyperOS 3 потребує телефона |
| 10 | Один APK з усім, а не 50 перевустунк; кожен пункт окремим модулем, який можна переробити | є (з замечанням) | `settings.gradle.kts:9` (`include(":app")` — один APK), `app/build/outputs/apk/debug`, 19 файлів `docs/modules/M0*.md`/`N0*.md` | один APK; 17 з 19 модулів мають розділ «Як переробити або вимкнути»; N02.md і N04.md його не мають |
| 11 | «Перед UI завантаж skill frontend-design»: для правок інтерфейсу (меню, скіни) викликати його або вписати в бриф воркеру | нема (HIGH — пункт 2) | `docs/OWNER_CHECKLIST.md:13`, `docs/TZ.md:9` | skill не викликано, в бриф воркеру не вписано |
| 12 | Після кожної APK чекліст перевірки на телефоні | є | 19 файлів `docs/modules/M00.md`–`M14.md`, `N01.md`–`N04.md` («## Чекліст для телефона») | усі модулі мають чек-лист |
| N01 | Притиснута до краю кнопка заходить трохи за край (docs/modules/N01.md) | лише на телефоні | `app/src/main/java/ua/corvus/dock/feature/position/PositionGeometry.kt:36-97` (`EdgeTuck`, `tuckToEdge`, `EDGE_OVERLAP_FRACTION = 0.08`), `docs/modules/N01.md` | геометрія перевірена JUnit; вихід за край візуально — на телефоні |
| N02 | На головному лише основне, решта в боковому меню з окремими екранами | лише на телефоні | `app/src/main/java/ua/corvus/dock/settings/SettingsMenuModel.kt:30` (`primaryOrder = size, appearance, m06_theme, m02-gestures`), `app/src/main/java/ua/corvus/dock/settings/SettingsScreen.kt:426` (головний екран показує лише primary-розділи) | кодова структура відповідає; відкриття drawer/екранів — на телефоні |
| N03 | Довгий тап може переводити відкриту програму у плаваюче вікно (або чесно задокументовано, чому ні) | є | `docs/modules/N03.md` («Висновок»: публічних API немає; пункт не додано) | рішення задокументовано, код без змін |
| N04 | Без дотику 15 с кнопка стає майже прозорою (20%), дотик повертає (docs/modules/N04.md) | лише на телефоні | `app/src/main/java/ua/corvus/dock/core/DockFeature.kt:37-39` (`DEFAULT_IDLE_OPACITY = 0.2f`, `DEFAULT_FADE_DELAY_MS = 15_000L`), `app/src/main/java/ua/corvus/dock/feature/position/PositionBehavior.kt:78-82`, `docs/modules/N04.md` | дефолти кодово узгоджені; плавне затемнення та повернення на дотик — на телефоні |

## Не перевірено

- Телефонні перевірки (Xiaomi 14T Pro / HyperOS 3.0.307.0 EEA, Android 16) не виконувалися: жести, калібрування, дозволи MIUI, плитка, поведінка на заблокованому екрані, вікна дозволів, витоки таймерів. Це чесно записано, не було вигадано.
- Пункт E (зелений обвод «якраз») немає навіть у коді, незалежно від телефона.

REVIEW-DONE

## Рішення куратора (обов'язково для виконавця правок)
- HIGH-1 «зелений обвід якраз» — ХИБНА знахідка: власник обвів зеленим на СВОЄМУ скріншоті бажаний РОЗМІР кружечка. Жодного обводу в UI не додавати. Дефолт розміру й повзунок посередині вже є.
- HIGH-2 «frontend-design не викликано» — процесне зауваження, не код: не виправляти.
