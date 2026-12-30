# MF — Діагностика без INTERNET

## Що зроблено
- **Чистий формувальник звіту `DiagnosticsReport`** (`core/DiagnosticsReport.kt`):
  - моделі `DiagnosticsFacts` і `DiagnosticsPermission`;
  - поля звіту: виробник, модель, Android API, версія застосунку, пакет, стан служби доступності, перемикач M08, дозвіл сповіщень і список дозволів майстра;
  - останні `MAX_LOG_ENTRIES = 50` записів `LocalLog.snapshot()` (хронологічно, старіші відкидаються);
  - порожні поля й порожній лог позначаються `—`, `\r`/`\n` у полях замінюються на пробіл, щоб один запис був одним рядком;
  - час у UTC у фіксованому форматі `yyyy-MM-dd'T'HH:mm:ss.SSS'Z'` через `DateTimeFormatter` із `Locale.ROOT` і `ZoneOffset.UTC` — вивід не залежить від локалі та часового поясу пристрою.
- **Кнопка «Поділитися» в `DiagnosticsDialog`** (діалог лишився `private` у `PermissionWizardUi.kt`):
  - звіт збирається з `PermissionFacts`, `Build`, `PackageManager`, `LocalLog.snapshot()`;
  - MF не залежить від MC: стан служби читається на місці через `AccessibilityManager` (та сама перевірка `DockService`, що в `M08Controller.isAccessibilityEnabled`) і тумблер M08 через кореневий `Features.isDockEnabled` (делегує в `M08Controller.isEnabled`), сповіщення — через `NotificationManager.areNotificationsEnabled()`;
  - поширення лише текстом: `Intent(Intent.ACTION_SEND)`, `type = "text/plain"`, `EXTRA_SUBJECT`/`EXTRA_TEXT` через `Intent.createChooser`; без файлів, `FileProvider` і мережі, увесь шлях у `try/catch` із записом помилки в `LocalLog` і тостом, якщо нічого не відкрилось.
- **Рядки** в `res/values/strings_permissions.xml` (лише українською, `values-en` не створювався): `permissions_diagnostics_share`, `permissions_diagnostics_share_title`, `permissions_diagnostics_share_subject`.
- **Тести** `DiagnosticsReportTest` (6 тестів): детермінований вивід для фейкових фактів, незалежність від локалі й часового поясу, обрізка логу до 50, порожній лог, порожні поля, санітизація порожніх/багаторядкових записів.

## Файли
### Нові
- `app/src/main/java/ua/corvus/dock/core/DiagnosticsReport.kt` — чисті моделі й формувальник тексту звіту.
- `app/src/test/java/ua/corvus/dock/core/DiagnosticsReportTest.kt` — 6 unit-тестів.
- `docs/modules/MF.md`.

### Змінені
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionWizardUi.kt` — кнопка «Поділитися» в `DiagnosticsDialog` (діалог лишився private), збір фактів і `ACTION_SEND` chooser у `try/catch`.
- `app/src/main/res/values/strings_permissions.xml` — три українські рядки для кнопки/заголовка/теми поширення.

## Відхилення й рішення
- **Межа модулів:** `BoundaryTest.featureModuleDoesNotImportAnotherFeature` забороняє `feature.permissions` імпортувати `feature.enable`, тому прямий виклик `M08Controller.isAccessibilityEnabled/isEnabled` із `PermissionWizardUi.kt` неможливий без порушення тесту. Замість цього стан служби читається тією самою перевіркою `AccessibilityManager` (без залежності від коду MC), а тумблер M08 — через наявний кореневий міст `Features.isDockEnabled` (делегує в `M08Controller.isEnabled`). Залежності від нових класів MC немає.
- `DiagnosticsDialog` залишено `private` у `PermissionWizardUi.kt`, як вимагають правки після критика.
- «Останні 50 рядків LocalLog» трактуються як останні 50 записів кільцевого логу; нові рядки всередині запису схлопуються в пробіл, тож один запис = один рядок звіту.
- Список дозволів береться з `PermissionWizardPolicy.wizardOrder` і поточних `PermissionFacts`; назви — наявні рядки `permissions_title_*`. Advanced Protection у список не додавався (це окремий банер MA, не `PermissionKey`).
- Використано `getPackageInfo(packageName, PackageInfoFlags.of(0))` (API 33+, відповідає поточному minSdk), без `@Suppress` і без попереджень lint.

## Як переробити або вимкнути
- Прибрати кнопку й поширення: видалити `OutlinedButton` у `DiagnosticsDialog`, функції `buildDiagnosticsFacts`/`isAccessibilityServiceEnabled`/`shareDiagnostics` та імпорти в `PermissionWizardUi.kt`; рядки `permissions_diagnostics_share*` можна лишити або прибрати.
- Змінити склад/формат звіту: редагувати лише `DiagnosticsReport.build` і `DiagnosticsFacts`; оновити `DiagnosticsReportTest`.
- Змінити кількість записів логу: константа `DiagnosticsReport.MAX_LOG_ENTRIES`.
- Змінити спосіб поширення: `shareDiagnostics` у `PermissionWizardUi.kt` (лише `ACTION_SEND` `text/plain`, без файлів і нових дозволів).

## Перевірки
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew testDebugUnitTest assembleDebug lintDebug` — успішно.
  - `testDebugUnitTest`: `458` тестів, `0` падінь/помилок; `DiagnosticsReportTest` — `6` тестів.
  - `assembleDebug` — успішно.
  - `lintDebug` — успішно; попереджень lint у файлах MF (`PermissionWizardUi.kt`, `DiagnosticsReport.kt`, `strings_permissions.xml`) немає.
- Нові дозволи, бібліотеки, `INTERNET`, `FileProvider` не додавались; манифест не змінювався.

## Не перевірено
- Живий запуск на телефоні: відкриття `DiagnosticsDialog`, натискання «Поділитися», вибір месенджера/нотаток у системному chooser, склад і читабельність тексту звіту на реальному екрані.
- Поведінка chooser, коли немає жодного застосунку для `ACTION_SEND`: має спрацювати `try/catch` із тостом `permissions_intent_failed` (не перевірялось на пристрої).
- Реальні значення `Build.MANUFACTURER`/`MODEL`/`versionName` і стан `NotificationManager.areNotificationsEnabled()` на пристрої з вимкненими сповіщеннями.
- Оновлення стану служби/сповіщень у звіті під час відкритого діалогу без повторного відкриття (звіт формується в момент натискання «Поділитися»).
- Тест на порожній лог і незалежність від локалі/часового поясу перевірені лише JVM-тестами, не на пристрої.

## Чеклист для телефона
1. `MF.1` — Відкрити «Майстер дозволів» → «Відкрити діагностику»: унизу/зверху є кнопка «Поділитися», діалог прокручується, кнопка «Закрити» працює як раніше.
2. `MF.2` — Натиснути «Поділитися»: відкривається системний chooser; вибрати месенджер/нотатки — надсилається текстовий звіт із `Виробник`, `Модель`, `Android API`, `Версія застосунку`, `Пакет`, станом служби, перемикачем M08, сповіщеннями, списком дозволів і останніми подіями `LocalLog`.
3. `MF.3` — Вимкнути службу доступності в системних налаштуваннях і повернутися в майстер: у звіті «Служба доступності: ні»; увімкнути — «так».
4. `MF.4` — Перемкнути тумблер M08 у застосунку: у звіті «Перемикач M08» відповідає стану тумблера (`так`/`ні`).
5. `MF.5` — Вимкнути дозвіл сповіщень застосунку: у звіті «Сповіщення: ні»; увімкнути — «так»; застосунок не падає.
6. `MF.6` — Перевірити порожній лог (після очищення/свіжого встановлення, якщо лог порожній): у звіті `Останні події LocalLog (0):` і `- —`, формат не ламається.
7. `MF.7` — Після кількох дій у застосунку: у звіті не більше 50 рядків логу, час у форматі `РРРР-ММ-ДДTГГ:ХХ:СС.мммZ` (UTC), кирилиця й українські підписи відображаються коректно.
8. `MF.8` — У звіті немає шляхів до файлів, секретів чи мережевих даних; поширення не створює файлів і не потребує `INTERNET`.
9. `MF.9` — На пристрої без застосунків для `ACTION_SEND` (або з відсутнім chooser) натискання «Поділитися» не крашить застосунок і показує тост про помилку.
10. `MF.10` — Після повернення з налаштувань у майстер (onResume) дані діагностики оновлюються; інші пункти майстра й банер Advanced Protection виглядають як до MF.
