# ME — Яскравість і поворот без дозволу (пункт 11)

## Що зроблено
- **Чиста логіка рішень `MenuTargetDecision.kt`** (`feature/menu/`):
  - `MenuTargetDecision.forWritePermission(canWriteSettings)` → `TOGGLE` / `OPEN_SETTINGS`;
  - `MenuTargetDecision.afterWriteResult(succeeded)` → `TOGGLE` / `OPEN_SETTINGS`;
  - `MenuSettingsTarget` (`WRITE_SETTINGS`, `DISPLAY_SETTINGS`) і `MenuSettingsFallback.ORDER` — порядок цілей: спершу `ACTION_MANAGE_WRITE_SETTINGS` із пакетом застосунку, запасна — `ACTION_DISPLAY_SETTINGS`.
- **`MenuActionExecutor.kt`**:
  - `MenuTargets.openWriteSettings(context)` проходить цілі з `MenuSettingsFallback.ORDER`, додає `FLAG_ACTIVITY_NEW_TASK`, перевіряє `resolveActivity` і запускає в `try/catch` із записом помилки в `LocalLog`; повертає `true`, якщо щось відкрилось.
  - `cycleBrightness` / `toggleRotation`: гілки `!canWriteSettings`, `putInt == false` і виняток тепер відкривають системний екран (`openWriteSettings`) замість `reject` із тостом. Тост `menu_toast_write_settings_needed` показується лише якщо жоден інтент не відкрився.
  - Успішний шлях (`putInt`, тости повороту `menu_toast_rotation_on/off`, повернені значення) не змінювався.
- **`MenuSettingsContent.kt`**: `requestWriteSettings` використовує ту саму послідовність `MenuTargets.openWriteSettings`; тост `menu_toast_write_settings_needed` лише якщо нічого не відкрилось. Прибрано невикористані імпорти `Intent` і `Settings` (логіка й рядки лишились).
- **Тести** `MenuTargetDecisionTest.kt` (5 тестів): `canWrite=false → OPEN_SETTINGS`, `true → TOGGLE`, невдалий запис → `OPEN_SETTINGS`, успішний → `TOGGLE`, порядок fallback `WRITE_SETTINGS` перед `DISPLAY_SETTINGS`.
- Нових дозволів, `WRITE_SECURE_SETTINGS`, бібліотек, `queries` чи манифест-змін немає; API викликів доступні з minSdk 33.

## Файли
### Нові
- `app/src/main/java/ua/corvus/dock/feature/menu/MenuTargetDecision.kt` — `MenuSettingsTarget`, `MenuTargetDecision`, `MenuSettingsFallback`.
- `app/src/test/java/ua/corvus/dock/feature/menu/MenuTargetDecisionTest.kt` — 5 unit-тестів.
- `docs/modules/ME.md`.

### Змінені
- `app/src/main/java/ua/corvus/dock/feature/menu/MenuActionExecutor.kt` — `MenuTargets.openWriteSettings`, відкриття налаштувань у гілках відмови яскравості/повороту, тост лише якщо нічого не відкрилось.
- `app/src/main/java/ua/corvus/dock/feature/menu/MenuSettingsContent.kt` — `requestWriteSettings` через спільну послідовність `MenuTargets.openWriteSettings`, без невикористаних імпортів.

## Відхилення й рішення
- Правка 8 (вищий пріоритет) описує безпосереднє відкриття системного екрана при відмові; окремої кнопки «Відкрити налаштування» в UI не додавав, бо в наявному UI немає екрана відмови (налаштування й так відкриваються при дії).
- `FLAG_ACTIVITY_NEW_TASK` додається завжди, навіть для Activity-контексту — це безпечно й відповідає правці.
- Тост використовує наявний рядок `menu_toast_write_settings_needed`; рядок `menu_permission_write_settings_toast` лишився в ресурсах невикористаним (не видаляв, щоб не чіпати зайве).
- `reject(host, ActionId.BRIGHTNESS/ROTATION)` більше не викликається для яскравості/повороту; `reject` далі використовується `toggleSplitScreen`.
- Чернетка `draft/ME` перенесена й вивірена: додано використання `afterWriteResult` в обох success/failure гілках, файл `docs/draft-ME.md` не включено.

## Як переробити або вимкнути
- Повернути старий `reject`: у `cycleBrightness`/`toggleRotation` замінити виклики `openWriteSettings(host)` на `reject(host, ActionId.BRIGHTNESS/ROTATION)` і гілки `!canWriteSettings` на тост.
- Змінити порядок/набір системних екранів: лише `MenuSettingsFallback.ORDER` і `MenuTargets.openWriteSettings`.
- Вимкнути зміни повністю: прибрати `MenuTargetDecision.kt` і тест, повернути `MenuActionExecutor.kt` та `MenuSettingsContent.kt` до попередньої версії.

## Перевірки
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew testDebugUnitTest assembleDebug lintDebug` — успішно.
  - `testDebugUnitTest`: `471` тест, `0` падінь/помилок; `MenuTargetDecisionTest` — `5` тестів.
  - `assembleDebug` — успішно.
  - `lintDebug` — успішно; згадок `MenuTargetDecision`/ME у звіті lint немає.
- Нові дозволи, бібліотеки, `INTERNET`, `queries` не додавались; манифест не змінювався.

## Не перевірено
- Живий запуск на телефоні.
- Відкликання `WRITE_SETTINGS` (Налаштування → Спеціальний доступ → Зміна системних налаштувань) і натискання яскравості/повороту в меню: має відкритись `ACTION_MANAGE_WRITE_SETTINGS` для застосунку, а якщо він недоступний — `ACTION_DISPLAY_SETTINGS`; тост лише коли не відкрилось жодне.
- Поведінка на пристрої, де `writeSettingsIntent` не резолвиться: перевірити, що відкривається запасний екран дисплея й застосунок не падає.
- Успішний шлях із наданим дозволом: яскравість циклічно змінюється, поворот перемикається з тостами, як раніше.
- Перехід із `MenuSettingsContent` (кнопка дозволу в налаштуваннях меню): відкриває екран дозволу, як раніше, без дубльованого тосту.

## Чеклист для телефона
1. `ME.1` — Відкликати дозвіл «Зміна системних налаштувань» у системних налаштуваннях.
2. `ME.2` — У меню док-панелі натиснути «Яскравість»: відкривається екран дозволу `ACTION_MANAGE_WRITE_SETTINGS` (або екран дисплея, якщо перший недоступний), без тоста `menu_toast_write_settings_needed`.
3. `ME.3` — Повернутися в застосунок і натиснути «Поворот»: так само відкривається системний екран налаштувань, без `reject`-тоста.
4. `ME.4` — Надати дозвіл «Зміна системних налаштувань» і повторити: яскравість перемикається по рівнях 64→150→235→64, поворот показує тости `menu_toast_rotation_on/off`, як раніше.
5. `ME.5` — У налаштуваннях меню натиснути кнопку дозволу `WRITE_SETTINGS`: відкривається той самий екран дозволу, без подвійного тосту.
6. `ME.6` — На пристрої без доступного `ACTION_MANAGE_WRITE_SETTINGS` (за наявності) перевірити запасний `ACTION_DISPLAY_SETTINGS`; якщо й він недоступний — тост про потребу дозволу, застосунок не падає.
7. `ME.7` — Перевірити, що поворот із наданим дозволом не показує зайвих тостів, а `toggleSplitScreen` так само показує `action_rejected` при відмові.
8. `ME.8` — `aapt2 dump permissions` не містить нових дозволів чи `INTERNET`; `WRITE_SECURE_SETTINGS` не додавався.
