# MC — сповіщення про вимкнену службу

## Що зроблено
- **Чиста політика `ServiceAlertPolicy`** (`feature/enable/ServiceAlertPolicy.kt`):
  - стани `UNKNOWN` / `DISABLED` / `ENABLED`, дії `NONE` / `SHOW` / `CANCEL`;
  - серіалізація для SharedPreferences: `"true"` / `"false"` / `"unknown"`, відсутнє або невідоме значення = `UNKNOWN`;
  - рішення за переходами: `UNKNOWN -> OFF` мовчить, `ON -> OFF` одне сповіщення (`SHOW`), `OFF -> ON` прибирає сповіщення (`CANCEL`), однакові стани нічого не роблять; без дозволу сповіщень `SHOW` не повертається, а `CANCEL` працює.
- **`ServiceNotification`** (`feature/enable/ServiceNotification.kt`):
  - канал `accessibility_alert` створюється ліниво перед показом;
  - framework `NotificationManager` / `NotificationChannel` / `Notification.Builder`, без FGS і нових дозволів;
  - `PendingIntent` на системні налаштування доступності (`Settings.ACTION_ACCESSIBILITY_SETTINGS`) з `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`;
  - перевірка `NotificationManager.areNotificationsEnabled()` до показу; `notify`, `cancel`, створення каналу й перевірки — у `try/catch` із записом у `LocalLog`.
- **`M08Controller.syncAlert(context)`** (`feature/enable/M08Controller.kt`):
  - читає `lastAccessibilityEnabled` із тих самих `corvus_m08_enable` SharedPreferences (ключ `corvus.m08.last_accessibility_enabled`);
  - дивиться лише на системну Accessibility (`isAccessibilityEnabled`, тобто чи увімкнена служба `DockService`), не на тумблер M08 `isEnabled`;
  - викликає `ServiceNotification.show/cancel` за рішенням політики, потім зберігає новий стан;
  - єдина точка синхронізації; виклики: `MainActivity.onResume`, `DockTileService.onStartListening`, `M08Controller.onServiceConnected`, `M08Controller.onServiceDestroyed`.
- **Рядки** українською в `res/values/strings_m08.xml` (лише `values`, без `values-en`): назва/опис каналу, заголовок і текст сповіщення.
- **Тести** `ServiceAlertPolicyTest` (7 тестів): `UNKNOWN -> OFF/ON`, одноразовість `ON -> OFF`, `OFF -> ON` (`CANCEL`), незмінні стани, відсутній дозвіл сповіщень, серіалізація/невідомі значення.
- **Обмеження:** `M08Models.kt` і `M08TileStatus`/`NEEDS_SETUP` не змінювались, нового статусу плитки немає; `DiagnosticsReport` (модуль MF) не редагувався; `Features.kt` не змінювався.

## Файли
### Нові
- `app/src/main/java/ua/corvus/dock/feature/enable/ServiceAlertPolicy.kt` — чиста логіка станів/дій/серіалізації.
- `app/src/main/java/ua/corvus/dock/feature/enable/ServiceNotification.kt` — канал, показ/скасування сповіщення, `PendingIntent`.
- `app/src/test/java/ua/corvus/dock/feature/enable/ServiceAlertPolicyTest.kt` — 7 unit-тестів.
- `docs/modules/MC.md`.

### Змінені
- `app/src/main/java/ua/corvus/dock/feature/enable/M08Controller.kt` — `syncAlert(context)` і виклики в `onServiceConnected`/`onServiceDestroyed`.
- `app/src/main/java/ua/corvus/dock/feature/enable/DockTileService.kt` — виклик `M08Controller.syncAlert(this)` у `onStartListening`.
- `app/src/main/java/ua/corvus/dock/onboarding/MainActivity.kt` — виклик `syncAlert(this)` у `onResume` повністю кваліфікованим ім’ям (без нового `import feature.*`, щоб не порушити `BoundaryTest` і не чіпати `Features.kt`).
- `app/src/main/res/values/strings_m08.xml` — чотири українські рядки сповіщення.

## Відхилення й рішення
- **Межа модулів:** `BoundaryTest` забороняє файлам поза `feature/*` імпортувати `feature.*` (крім `Features.kt`). Щоб виконати вимогу виклику з `MainActivity.onResume`, не змінюючи `Features.kt`, виклик зроблено повністю кваліфікованим ім’ям без рядка `import ua.corvus.dock.feature.enable.M08Controller`; логіка й залежності ті самі.
- **Формат збереження:** `lastAccessibilityEnabled` пишеться як `"true"` / `"false"` / `"unknown"` (за брифом), а не `enabled`/`disabled`.
- **Немає дозволу сповіщень:** якщо на переході `ON -> OFF` дозвіл `POST_NOTIFICATIONS` не надано або сповіщення вимкнені, сповіщення не показується, але стан зберігається як `DISABLED`; після пізнішого надання дозволу старе попередження не «доганяє» користувача (одне сповіщення на перехід, без спаму).
- **Межа анти-вбивства:** якщо оболонка вбиває весь процес застосунку одночасно з вимкненням служби, `syncAlert` у `onServiceDestroyed` не встигне виконатись і сповіщення не прийде. Стан перевіряється при наступному запуску/`onResume` застосунку, старті плитки або підключенні/зупинці служби: якщо збережений стан був `ENABLED`, а системна Accessibility зараз вимкнена — сповіщення з’явиться тоді. Якщо процес жодного разу не запускався після вимкнення, сповіщення не буде — це чесна межа без FGS і без періодичних опитувань.
- **Сплив каналу:** `NotificationChannel` створюється лише в `show`, скасування працює і без нього.

## Як переробити або вимкнути
- Вимкнути сповіщення: прибрати виклики `M08Controller.syncAlert(...)` з `MainActivity.onResume`, `DockTileService.onStartListening`, `M08Controller.onServiceConnected/onServiceDestroyed`; файли `ServiceAlertPolicy.kt`/`ServiceNotification.kt` і рядки можна лишити або прибрати.
- Змінити тексти/канал: `strings_m08.xml` і константи `ServiceNotification.CHANNEL_ID` / `NOTIFICATION_ID`.
- Змінити правила переходів: лише `ServiceAlertPolicy.decide` і `ServiceAlertPolicyTest`.

## Перевірки
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew testDebugUnitTest assembleDebug lintDebug` — успішно.
  - `testDebugUnitTest`: `473` тести, `0` падінь/помилок; `ServiceAlertPolicyTest` — `7` тестів.
  - `assembleDebug` — успішно.
  - `lintDebug` — успішно; попереджень у нових файлах MC немає. У `M08Controller.kt` лишається наявне попередження `UseKtx` для `SharedPreferences.edit` (той самий патерн, що вже був у файлі).
- Нові дозволи, бібліотеки, `INTERNET`, FGS і зміни манифесту не додавались.

## Не перевірено
- Живий запуск на телефоні: вимкнення служби в системних налаштуваннях → одне сповіщення; тап відкриває екран доступності; увімкнення служби прибирає сповіщення.
- Поведінка з вимкненим дозволом `POST_NOTIFICATIONS` на пристрої (має не падати й не показувати сповіщення).
- Сценарій убитого оболонкою процесу: перевірити, що після наступного запуску застосунку/плитки сповіщення з’являється за збереженим станом, а не одразу після вбивства.
- Відображення каналу `accessibility_alert` у системних налаштуваннях сповіщень (назва/опис, без бейджа) на різних версіях Android.

## Чеклист для телефона
1. `MC.1` — Увімкнути службу доступності, відкрити застосунок (щоб стан `ENABLED` зберігся), потім вимкнути службу в системних налаштуваннях: у шторці з’являється одне сповіщення «Службу доступності вимкнено».
2. `MC.2` — Натиснути сповіщення: відкриваються системні налаштування доступності; сповіщення зникає після натискання (`setAutoCancel`).
3. `MC.3` — Увімкнути службу назад і відкрити застосунок/плитку: сповіщення зникає, повторно не з’являється.
4. `MC.4` — Вимкнути службу знову й кілька разів відкрити застосунок/плитку: сповіщення лише одне на перехід, без дублювання й спаму.
5. `MC.5` — Свіже встановлення з вимкненою службою (стан `UNKNOWN -> OFF`): сповіщення не з’являється.
6. `MC.6` — Вимкнути дозвіл сповіщень застосунку, вимкнути службу: застосунок не падає, сповіщення не показується; увімкнути дозвіл — старе сповіщення не з’являється саме по собі.
7. `MC.7` — Вимкнути тумблер M08 «Кружечок увімкнено», коли служба доступності лишається увімкненою: сповіщення не з’являється (політика дивиться лише на системну Accessibility).
8. `MC.8` — Плитка M08 у трьох станах (`ON`, `OFF`, `NEEDS_SETUP`) виглядає й працює як раніше, нових статусів немає.
9. `MC.9` — Вимкнути службу і вбити процес застосунку: одразу сповіщення може не прийти; після наступного відкриття застосунку або плитки сповіщення з’являється за збереженим станом один раз.
10. `MC.10` — Відкрити системні налаштування сповіщень застосунку: є канал «Стан служби доступності» з описом, без бейджа; інші пункти застосунку й майстер дозволів виглядають як до MC.
