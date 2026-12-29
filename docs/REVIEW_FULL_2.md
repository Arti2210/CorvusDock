# Рецензія: CorvusDock, модулі M05–M08 (повна)

Дата: 29.12.2026. Переглянуто `docs/TZ.md`, `docs/BRIEF_FULL.md`, `docs/BEHAVIOR.md`, `docs/modules/M05.md`–`M08.md` і код модулів M05–M08. Gradle не запускався, git не змінювався; єдиний створений файл — цей звіт.

## Знахідки

### 1. HIGH — MIUI-переходи M07 не потрапляють у пакети через package visibility

- Файл:рядки: `app/src/main/AndroidManifest.xml:13-18`, `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionActions.kt:40-48`, `PermissionActions.kt:63-77`, `PermissionActions.kt:125`
- Сценарій: на Xiaomi 14T Pro з HyperOS 3 / Android 16 (targetSdk 36) відкрити «Майстер дозволів» і натиснути рядок «Без обмежень батареї». `launchFirst()` перевіряє `intent.resolveActivity(packageManager)`; для явного MIUI-інтента `com.miui.powerkeeper/.ui.HiddenAppsConfigActivity` пакет не видимий застосунку, бо в `<queries>` manifestу є лише `MAIN/LAUNCHER` і немає ні `com.miui.powerkeeper`, ні відповідного action/package. `resolveActivity()` повертає `null`, MIUI-інтент пропускається, і відкривається системний діалог або список батареї замість сторінки HyperOS. Для `com.miui.securitycenter` (`openAutostart`, `openBackgroundWindows`) видимість залежить від того, чи підпадає пакет під `MAIN/LAUNCHER`-запит; явного `<queries>` для нього також немає, тому на частині збірок HyperOS ці переходи теж падають у fallback на сторінку застосунку, де потрібного перемикача немає.
- Наслідок: на цільовому пристрої ключові MIUI-екрани M07 (енергозбереження, автозапуск, вікна у фоні) не відкриваються напряму, хоча пакети встановлені; користувач потрапляє на загальні налаштування й не може виконати крок за інструкцією. Це порушує TZ §5 («кожен рядок веде прямо туди, де його вмикати») і вимогу M07 про MIUI-шлях із fallback. Потрібно додати `<queries>` для `com.miui.powerkeeper` і `com.miui.securitycenter` (або action-запити) чи не відсікати явні MIUI-інтенти через `resolveActivity`, зберігаючи `try/catch` і fallback.

### 2. MEDIUM — крок «Обмежені налаштування» ніколи не стає «Наступним кроком» майстра M07

- Файл:рядки: `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionModel.kt:46-52`, `PermissionModel.kt:70-78`, `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionWizardUi.kt:95-149`
- Сценарій: свіжий APK на HyperOS, служба доступності заблокована «обмеженими налаштуваннями». У `PermissionFacts` `accessibilityEnabled=false`, тому `status(ACCESSIBILITY)` і `status(RESTRICTED_SETTINGS)` обидва `MISSING`. `nextStep()` повертає перший незавершений обов’язковий ключ — `ACCESSIBILITY`, бо в `wizardOrder` він стоїть першим. Кнопка «Виправити» знову відкриває список доступності, де пункт CorvusDock сірий; після повернення `nextStep()` знову повертає `ACCESSIBILITY`. Коли службу врешті ввімкнено, `RESTRICTED_SETTINGS` автоматично стає `GRANTED`, бо його статус дорівнює `accessibilityEnabled`, тож крок фактично ніколи не пропонується.
- Наслідок: на цільовому Xiaomi перший запуск зациклює основну кнопку майстра на заблокованій службі доступності й не веде до «Сторінки застосунку → ⋮ → Дозволити обмежені налаштування», як вимагає TZ §5 («якщо заблоковано, вести в обмежені налаштування → повернутись»). Рядок «Обмежені налаштування» залишається клікабельним, але «Наступний крок» його не пропонує. Потрібно пам’ятати невдалу спробу ввімкнення доступності або інакше визначати, коли пропонувати restricted settings, не змінюючи підсумкову перевірку «сервіс увімкнено».

### 3. MEDIUM — `DockTilePreferencesActivity` M08/M06 ігнорує вибрану тему застосунку

- Файл:рядки: `app/src/main/java/ua/corvus/dock/feature/enable/DockTilePreferencesActivity.kt:37-42`, `DockTilePreferencesActivity.kt:55-59`, `app/src/main/java/ua/corvus/dock/settings/SettingsScreen.kt:82-90`, `app/src/main/java/ua/corvus/dock/onboarding/MainActivity.kt:42-59`
- Сценарій: вибрати в M06 тему «Світла», «Чорна», «Янтарна», «Тактична», «Зі шпалер» або «Як у телефоні», потім зробити довгий тап по плитці CorvusDock у шторці HyperOS. `DockTilePreferencesActivity` викликає `CorvusDockTheme { ... }` без аргументу, тому використовується `AppPalette.default()` («Крило ворона», темна), а не палітра з налаштувань; `enableEdgeToEdge` також примусово задає `SystemBarStyle.dark`. Екран налаштувань плитки завжди темний, навіть коли весь застосунок світлий/інший.
- Наслідок: довгий тап по плитці на Xiaomi відкриває екран в іншій темі, ніж вибрана в M06; порушується вимога M06 «вибір теми застосовується до всього екрана налаштувань одразу». Потрібно читати `DockSettings` і брати палітру через `FeatureHooks.uiPalette`, як у `MainActivity`, та оновлювати стиль системних панелей за `palette.dark`.

### 4. MEDIUM — тап по плитці M08 з вимкненою службою відкриває головний екран, а не майстер дозволів

- Файл:рядки: `app/src/main/java/ua/corvus/dock/feature/enable/DockTileService.kt:46-58`, `app/src/main/java/ua/corvus/dock/onboarding/MainActivity.kt:65-69`, `app/src/main/java/ua/corvus/dock/settings/SettingsScreen.kt:147`, `SettingsScreen.kt:282-299`
- Сценарій: вимкнути службу доступності в системних налаштуваннях HyperOS (або повністю вимкнути її в M08) і тапнути плитку CorvusDock. `openWizard()` створює `Intent(this, MainActivity::class.java)` без extras і викликає `startActivityAndCollapse`; `MainActivity` передає в `SettingsScreen` лише `sections`, а `currentSectionId` стартує з `null`, тому відкривається `MainSettingsContent`, а не секція `permissions_wizard`. Якщо MainActivity вже відкрита на іншій секції, тап узагалі може повернути користувача до неї без переходу в майстер.
- Наслідок: порушується TZ §4 («Якщо сервіс не увімкнений: `startActivityAndCollapse(PendingIntent)` у майстер»): на цільовому пристрої плитка не веде до майстра, а лише відкриває застосунок; користувачу треба самому відкривати меню й шукати «Майстер дозволів». Потрібно передавати в `MainActivity`/`SettingsScreen` початкову секцію `permissions_wizard` (або відкривати окремий екран майстра).

## Перевірено без знахідок

- M05: дефолтний скін «Перо» (`crow_wing`) за геометрією й кольорами збігається з виглядом 0.1; `requiredMarginDp` з урахуванням `1.06` і базового 6 dp не дає обрізання тіні в діапазоні 36–88 dp. Геометрія `CIRCLE/SQUIRCLE/HEXAGON/CAPSULE` узгоджена між `DockShapeGeometry`, `AppearanceRenderer.buildShapePath` і `DockShapeGeometry.bands`; у прев'ю `applyTouchableRegion=false`, у службі регіон будується за формою.
- M05: запис `AppearanceSettings` іде через `SettingsCodec`/`DataStore`, некоректні кольори й числа нормалізуються, порожні/биті значення дають дефолти без крашу; Photo Picker і persistable URI на реальному HyperOS не перевірялися.
- M06: `MainActivity` застосовує обрану палітру й оновлює системні панелі; `AppThemeCatalog` має fallback для невідомих id і системних кольорів; `LocaleManager` викликається через minSdk 33 з перехопленням винятків.
- M07: `PermissionStatusReader` читає доступність, батарею, `POST_NOTIFICATIONS`, `VIBRATE`, `WRITE_SETTINGS`, `WRITE_SECURE_SETTINGS` і ручні відмітки; `PermissionWizardUi` оновлює факти на `ON_START/ON_RESUME` і прибирає observer у `onDispose`; `launchFirst()` має `try/catch` і fallback, явних крашів немає.
- M08: `M08Controller` реєструє не-exported receiver у `onServiceConnected` і знімає його в `onServiceDestroyed`; `DockService` викликає `notifyServiceDestroyed` до очищення; `AccessibilityServiceList.removeService` зберігає чужі сервіси; `DockTileService` має гілки API 33/34+ і `try/catch` для `startActivityAndCollapse`.
- Телефонні перевірки (HyperOS 3, реальні MIUI-актівності, `requestAddTileService`, доставка broadcast у не-exported receiver, довгий тап по плитці, Photo Picker) не виконувалися; Gradle/JUnit не запускалися.

REVIEW-DONE
