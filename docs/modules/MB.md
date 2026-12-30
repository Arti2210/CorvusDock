# MB — OEM-картки й швидкий старт

## Що зроблено
- **Картки топ-8 оболонок (п.4, 12).** Додано `feature/onboarding/OemQuickStart.kt`: дані для Xiaomi (HyperOS/MIUI), Samsung (One UI), Google Pixel, OPPO/realme/OnePlus (ColorOS), vivo/iQOO, Honor (MagicOS), Huawei (EMUI/HarmonyOS), Motorola (My UX) та generic-картки для невідомої оболонки. Для кожної є назва, кроки українською, дії (енергозбереження, автозапуск, фонові вікна, сторінка застосунку) та впорядкований список цілей-інтентів.
- **Неофіційні OEM-переходи з fallback (п.15).** Кожна дія містить неофіційні компоненти/дії OEM і завершується стандартним системним екраном: запит/список оптимізації батареї або сторінка застосунку. `buildQuickStartIntents` перетворює описи на `Intent`-и (компонент, дія з пакетом, `package:`-URI, extras `package_name`/`package_label`/`extra_pkgname`); невалідні описи пропускаються.
- **Запуск переходів.** `PermissionActions.openFirstWorking(context, intents)` додає `ACTION_APPLICATION_DETAILS_SETTINGS` як остаточний запасний варіант і запускає перший робочий інтент через наявний `launchFirst` (`resolveActivity` + `try/catch` + `LocalLog` + тост лише коли нічого не відкрилось). Наявні методи й переходи MA не змінювались.
- **Підключення картки в майстрі дозволів.** `PermissionWizardSectionContent` отримав слот `quickStart: @Composable () -> Unit = {}`; `PermissionWizardFeature` приймає цей слот, а `Features.kt` (композиційний корінь) передає `OemQuickStartPanel`, який викликає `PermissionActions.openFirstWorking`. Це зроблено через інверсію залежностей, бо `BoundaryTest` забороняє прямі імпорти між feature-модулями (`feature.onboarding` ↔ `feature.permissions`); поведінка MA (кнопка «Підказки для пристрою» й діалог `OemGuideDialog`) лишилася без змін.
- **Визначення виробника.** `OemQuickStart.detect(manufacturer, brand)` / `match(raw)`: точні аліаси й входження підрядка (Xiaomi/Redmi/POCO/HyperOS/MIUI, Samsung, Google/Pixel, OPPO/realme/OnePlus/ColorOS, vivo/iQOO, Honor, Huawei, Motorola/Moto); невідомий/порожній → generic.
- **Ресурси.** Додано `res/values/strings_oem_guides.xml` лише українською; `values-en` не створювався.
- **Маніфест.** У `<queries>` додано лише відсутні відомі OEM-пакети: `com.samsung.android.sm`, `com.oplus.safecenter`, `com.vivo.permissionmanager`. Дублікатів немає, `INTERNET` і нових дозволів немає.
- **Тести.** `OemQuickStartTest.kt` (8 тестів): склад топ-8 і унікальні id, непорожні кроки/дії, валідність усіх і першого інтенту, наявність системного fallback останнім, дія батареї в кожного з топ-8, аліаси виробників/брендів, generic для невідомого, відхилення невалідних описів, відсутність дублікатів і покриття всіх OEM-пакетів у `<queries>`, відсутність `INTERNET`.

## Файли
### Нові
- `app/src/main/java/ua/corvus/dock/feature/onboarding/OemQuickStart.kt` — дані карток, побудова інтентів і composable `OemQuickStartPanel`.
- `app/src/test/java/ua/corvus/dock/feature/onboarding/OemQuickStartTest.kt` — unit-тести карток, аліасів і `<queries>`.
- `app/src/main/res/values/strings_oem_guides.xml` — українські тексти карток/кроків/дій.
- `docs/modules/MB.md`.

### Змінені
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionActions.kt` — новий `openFirstWorking`; решта логіки без змін.
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionWizardFeature.kt` — параметр-слот `quickStart` для картки.
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionWizardUi.kt` — виклик слота `quickStart()` після кнопки OEM-підказок.
- `app/src/main/java/ua/corvus/dock/Features.kt` — підключення `OemQuickStartPanel` до `PermissionActions.openFirstWorking`.
- `app/src/main/AndroidManifest.xml` — три OEM-пакети в `<queries>`.

## Як переробити або вимкнути
- Вимкнути картку: у `Features.kt` прибрати аргумент `quickStart` у `PermissionWizardFeature(...)` (слот має порожній default) — решта змін лишається.
- Прибрати картку повністю: видалити `OemQuickStart.kt`, `OemQuickStartTest.kt`, `strings_oem_guides.xml`, параметр `quickStart` у `PermissionWizardFeature`/`PermissionWizardUi`, `openFirstWorking` у `PermissionActions`, підключення в `Features.kt` та нові `<package>` у `<queries>`.
- Змінити кроки/цілі для оболонки: редагувати відповідну картку в `OemQuickStart` і тексти в `strings_oem_guides.xml`; новий пакет додати один раз у картку й `<queries>`.
- Інша оболонка: додати аліас у `aliases` і картку в `topEight`/`detect`; generic залишиться fallback-ом.

## Відхилення й рішення
- Клас опису інтенту названо `OemQuickStartIntentSpec`, щоб не конфліктувати з `OemIntentSpec` модуля MA у сусідньому пакеті.
- Прямий імпорт `feature.onboarding` у `feature.permissions` заборонений наявним `BoundaryTest`, тому картка підключається через слот у `PermissionWizardFeature` і композиційний корінь `Features.kt`; логіка запуску першого робочого інтенту лишилася в `PermissionActions`.
- Картка показує лише поточного виробника (за `Build.MANUFACTURER`/`Build.BRAND`), а не всі 8 одночасно, щоб не перекривати майстер дозволів. Діалог MA «Підказки для пристрою» не дублює його дані й не змінювався.
- Неофіційні OEM-компоненти можуть відрізнятися між версіями прошивок; кожен ланцюжок перевіряється через `resolveActivity`, тож відсутній компонент пропускається і відкривається стандартний системний екран.
- Для Motorola окремих неофіційних інтентів немає — лише системні екрани батареї/застосунку, бо окремого OEM-менеджера автозапуску в My UX немає.

## Перевірки
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew testDebugUnitTest` — успішно: `460` тестів, `0` падінь/помилок (зокрема `OemQuickStartTest` — 8, `BoundaryTest`, `OemPermissionGuideTest`, `PermissionWizardPolicyTest`).
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew assembleDebug lintDebug` — успішно, нових помилок lint немає.

## Не перевірено
- Живі переходи на реальних Xiaomi/HyperOS, Samsung/One UI, Pixel, OPPO/ColorOS, vivo, Honor, Huawei, Motorola: точні класи активностей OEM не підтверджені на пристроях; перевірено лише, що кожен ланцюжок має системний fallback і не падає на етапі побудови/компіляції.
- Реальний вигляд картки в майстрі дозволів (відступи, прокрутка, великий шрифт) і те, що вона не заважає наявним пунктам MA.
- Тост «Не вдалося відкрити потрібний екран» при повній відсутності будь-якого обробника (наприклад, якщо навіть сторінка застосунку недоступна).
- Ручна перевірка на телефоні не виконувалася.

## Чеклист для телефона
1. `MB.1` — У «Майстрі дозволів» під кнопкою «Підказки для пристрою» видно картку «Швидкий старт для вашої оболонки» з назвою поточної оболонки (Xiaomi/Samsung/Pixel/OPPO/vivo/Honor/Huawei/Motorola) або «Інша оболонка» на невідомому пристрої.
2. `MB.2` — Картка містить кроки для батареї/автозапуску/фонових вікон і кнопки дій; майстер дозволів і прогрес не зламані, кнопка MA «Підказки для пристрою» працює як раніше.
3. `MB.3` — Xiaomi/HyperOS: кнопка енергозбереження відкриває `HiddenAppsConfigActivity` (або системний запит/список оптимізації), автозапуск — `AutoStartManagementActivity` (або сторінку застосунку), фонові вікна — MIUI-редактор дозволів (або сторінку застосунку).
4. `MB.4` — Samsung/One UI: батарея/автозапуск відкривають BatteryActivity (або системний fallback), якщо компонента немає — сторінка застосунку без крашу.
5. `MB.5` — Google Pixel / Motorola: відкривається системний запит/список оптимізації батареї або сторінка застосунку; окремих автозапусків немає.
6. `MB.6` — OPPO/ColorOS/realme/OnePlus: переходи ColorOS/oplus safecenter відкривають потрібний екран, інакше — системний fallback без крашу.
7. `MB.7` — vivo/iQOO, Honor, Huawei: кнопки автозапуску/батареї відкривають відповідні OEM-екрани або сторінку застосунку; жоден невідомий компонент не валить застосунок.
8. `MB.8` — Для кожної дії на будь-якому пристрої, якщо всі OEM-цілі відсутні, відкривається сторінка застосунку CorvusDock; тост з’являється лише якщо не відкрилось нічого.
9. `MB.9` — Поворот/перезапуск застосунку: картка не дублюється, стан майстра зберігається.
10. `MB.10` — `aapt2 dump permissions` або огляд манифеста: немає `INTERNET`; у `<queries>` є пакети OEM без дублікатів (`com.miui.powerkeeper`, `com.miui.securitycenter`, `com.samsung.android.lool`, `com.samsung.android.sm`, `com.coloros.safecenter`, `com.oplus.safecenter`, `com.iqoo.secure`, `com.vivo.permissionmanager`, `com.hihonor.systemmanager`, `com.huawei.systemmanager`).
