# MA — Дозволи й онбординг

## Що зроблено
- **П.1 Advanced Protection (Android 16+, API 36).**
  - Чиста політика `AdvancedProtectionPolicy`: `isEnabled(sdkInt, reported)`, `shouldShowBanner(sdkInt, reported)`, `onboardingHint(...)`, `state(...)`; нижче API 36 завжди `null`/`false`, на 36+ банер і підказка лише коли `reported == true`. `null` і `false` не впливають на прогрес і не показують банер.
  - `PermissionStatusReader` додає до `PermissionFacts` поле `advancedProtection: Boolean?` через `AdvancedProtectionEffect.readEnabled(...)` (SDK_INT >= 36, `AdvancedProtectionManager.isAdvancedProtectionEnabled()`, `try/catch`, помилка пише в `LocalLog`).
  - `AdvancedProtectionEffect.openSettings(...)` відкриває системні «Безпека» (`Settings.ACTION_SECURITY_SETTINGS`) з fallback на сторінку застосунку; обидва переходи через `resolveActivity` + `try/catch`. Окремої публічної дії для екрана Advanced Protection у SDK немає, тому відкривається стандартний екран безпеки, а в діалозі-інструкції описано шлях до перемикача.
  - У майстрі — окремий банер лише при `SDK_INT >= 36 && facts.advancedProtection == true` (не пункт списку й не `PermissionKey`), кнопки «Відкрити налаштування безпеки» та «Інструкція».
  - У маніфест додано `android.permission.QUERY_ADVANCED_PROTECTION_MODE` (API 36; на старіших ігнорується).
- **П.2 Онбординг Restricted settings.**
  - Для рядка «Обмежені налаштування» з’явилася кнопка «Інструкція» з покроковим діалогом: сторінка застосунку → ⋮ → «Дозволити обмежені налаштування», окремі пояснення для sideload (пункт сірий до першого запуску) і Play Protect (сканування/«Встановити без перевірки»).
  - Основна кнопка рядка й логіка статусу лишилися як були.
- **П.5 ADB-дозволи + graceful degradation і OEM-підказки.**
  - Чиста таблиця `OemPermissionGuide`: виробник (Xiaomi/HyperOS, Samsung, Pixel, OPPO/ColorOS, vivo, Honor, Huawei, Motorola) → кроки, неофіційні цілі-інтенти й обов’язковий стандартний fallback; невідомий виробник → generic. Визначення виробника за `Build.MANUFACTURER`/`Build.BRAND` (`Xiaomi`/`Redmi`/`POCO`, `Google`/`Pixel`, `realme`/`OnePlus` → ColorOS тощо).
  - `PermissionActions` будує інтенти з таблиці й завжди додає fallback: батарея → `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` → список оптимізації → сторінка застосунку; автозапуск/фонові вікна → сторінка застосунку; розробка → `ACTION_APPLICATION_DEVELOPMENT_SETTINGS` → сторінка застосунку. Усі виклики через `resolveActivity` + `try/catch` + `LocalLog`.
  - У `AndroidManifest.xml` додано `<queries>` лише для OEM-пакетів із таблиці: `com.samsung.android.lool`, `com.coloros.safecenter`, `com.iqoo.secure`, `com.hihonor.systemmanager`, `com.huawei.systemmanager` (Xiaomi-пакети вже були, дублікатів немає).
  - У рядку `WRITE_SECURE_SETTINGS` показується OEM-попередження для Xiaomi (USB-налагодження «налаштування безпеки») і ColorOS (оптимізація ADB після `pm grant`), а також кнопка «Параметри розробника» — перехід замість тупика.
  - Додано діалог «Підказки для пристрою» з кроками для батареї, автозапуску, фонових вікон і ADB; у кожного розділу є кнопка «Відкрити».
- **Обмеження брифа:** Advanced Protection не додавався в `PermissionKey`/`wizardOrder`, порядок і прогрес майстра не змінилися. Усі рядки — українською в `res/values/strings_permissions.xml` (`strings_oem_guides.xml` не створювався, він за MB). Нових бібліотек, `INTERNET`, FGS і runtime-дозволів немає. Інші feature-модулі не імпортуються.

## Файли
### Нові
- `app/src/main/java/ua/corvus/dock/feature/permissions/AdvancedProtectionPolicy.kt` — `OnboardingHint`, `AdvancedProtectionState`, політика.
- `app/src/main/java/ua/corvus/dock/feature/permissions/AdvancedProtectionEffect.kt` — читання API 36 у `try/catch`, відкриття системного екрана безпеки з fallback.
- `app/src/main/java/ua/corvus/dock/feature/permissions/OemPermissionGuide.kt` — таблиця виробників, кроків, інтентів і fallback.
- `app/src/test/java/ua/corvus/dock/feature/permissions/AdvancedProtectionPolicyTest.kt` — 6 тестів (API <36/36+, true/false/null).
- `app/src/test/java/ua/corvus/dock/feature/permissions/OemPermissionGuideTest.kt` — 8 тестів (виробники, generic, fallback, MIUI-цілі, попередження ADB, валідність інтентів, `<queries>` без дублікатів).
- `docs/modules/MA.md`.

### Змінені
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionModel.kt` — лише поле `advancedProtection: Boolean? = null` у `PermissionFacts`; `PermissionKey` і `PermissionWizardPolicy` без змін.
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionStatusReader.kt` — заповнює `advancedProtection` через `AdvancedProtectionEffect`.
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionActions.kt` — переходи з таблиці `OemPermissionGuide` + fallback; новий `openDeveloperOptions`.
- `app/src/main/java/ua/corvus/dock/feature/permissions/PermissionWizardUi.kt` — банер/діалог Advanced Protection, діалог-інструкція Restricted settings, OEM-підказки, кнопки «Інструкція»/«Параметри розробника», попередження ADB у рядку `WRITE_SECURE_SETTINGS`.
- `app/src/main/res/values/strings_permissions.xml` — українські тексти нових банерів/діалогів/кроків OEM.
- `app/src/main/AndroidManifest.xml` — `QUERY_ADVANCED_PROTECTION_MODE` і п’ять OEM-пакетів у `<queries>`.
- `app/src/test/java/ua/corvus/dock/feature/permissions/PermissionWizardPolicyTest.kt` — тести, що Advanced Protection не є ключем майстра й не впливає на прогрес/наступний крок.

## Як переробити або вимкнути
- Вимкнути банер Advanced Protection: у `PermissionWizardUi.kt` прибрати блок `if (AdvancedProtectionPolicy.shouldShowBanner(...))` і діалог `showAdvancedProtectionHint`; політика й читання факту можуть лишитися.
- Прибрати Advanced Protection повністю: видалити `AdvancedProtectionPolicy.kt`, `AdvancedProtectionEffect.kt`, тест, поле `advancedProtection` із `PermissionFacts`, виклик у `PermissionStatusReader`, банер/діалог у UI та дозвіл `QUERY_ADVANCED_PROTECTION_MODE` із маніфесту.
- Змінити кроки/цілі OEM: редагувати лише `OemPermissionGuide` (дані) та тексти в `strings_permissions.xml`; логіку запуску й fallback змінювати в `PermissionActions.launchFlow`/`fallbackIntents`. Новий OEM-пакет додати в таблицю й у `<queries>` один раз.
- Змінити тексти Restricted settings/Play Protect: рядки `permissions_restricted_*` у `strings_permissions.xml`; діалог — `RestrictedSettingsHintDialog` у `PermissionWizardUi.kt`.
- Вимкнути OEM-підказки: прибрати кнопку `permissions_oem_guide_button`, діалог `OemGuideDialog`, warning у `PermissionRow` та відповідні `<queries>` (Xiaomi-записи потрібні для наявних переходів).

## Відхилення й рішення
- `AdvancedProtection` навмисно не є `PermissionKey`: банер не бере участі в `wizardOrder`, `requiredProgress` і `nextStep`; `null` (невідомо/нижче API 36) нічого не змінює.
- Публічного `Settings.ACTION_*` для Advanced Protection у SDK немає, тому кнопка відкриває `ACTION_SECURITY_SETTINGS` (fallback — сторінка застосунку), а покроковий шлях описано текстом.
- Неофіційні OEM-компоненти можуть змінюватися між версіями оболонок; кожен перехід перевіряється через `resolveActivity` і має стандартний fallback, тому на невідомому/оновленому екрані відкриється система, без крашу.
- Тексти OEM-підказок покладено в `strings_permissions.xml` (за правками критика `strings_oem_guides.xml` створює лише MB).

## Перевірки
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew testDebugUnitTest` — успішно, `452` тести, `0` падінь/помилок (`AdvancedProtectionPolicyTest` — 6, `OemPermissionGuideTest` — 8, `PermissionWizardPolicyTest` — 21).
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew assembleDebug lintDebug` — успішно; нових попереджень від коду MA немає (`BatteryLife` придушено анотацією, як у M07).
- У `AndroidManifest.xml` додано лише `QUERY_ADVANCED_PROTECTION_MODE` і OEM-пакети в `<queries>`; `INTERNET` і нові runtime-дозволи не додавались.

## Не перевірено
- Реальний Android 16/17 з увімкненим/вимкненим Advanced Protection: чи справді повертається `isAdvancedProtectionEnabled()`, чи показується банер лише при `true`, чи веде кнопка на потрібний екран безпеки (окремого публічного інтенту немає).
- Реальний Xiaomi 14T Pro/HyperOS: відкриття MIUI-екранів з таблиці, попередження про USB-налагодження, `pm grant` після ввімкнення «Налагодження USB (налаштування безпеки)».
- Реальні Samsung/Pixel/OPPO/vivo/Honor/Huawei/Motorola: чи існують вибрані OEM-компоненти, чи спрацьовує fallback без крашу; на ColorOS — попередження про оптимізацію ADB.
- Діалог Restricted settings (тексти, прокрутка, розкладка кнопок) і діалог OEM-підказок на реальному екрані, зокрема з великим шрифтом.
- Оновлення `PermissionFacts.advancedProtection` після повернення з налаштувань (має читатися в `onResume` через наявний `LifecycleEventObserver`).
- Перевірка на телефоні не виконувалася.

## Чеклист для телефона
1. `MA.1` — На Android <16 (13–15): у майстрі немає банера Advanced Protection, прогрес і порядок пунктів такі самі, як до MA.
2. `MA.2` — На Android 16+ з Advanced Protection off/невідомо: банеру немає; прогрес майстра не змінюється.
3. `MA.3` — На Android 16+ з увімкненим Advanced Protection: над списком є банер; «Відкрити налаштування безпеки» відкриває системний екран безпеки (або сторінку застосунку), «Інструкція» показує кроки; застосунок не падає.
4. `MA.4` — Рядок «Обмежені налаштування»: основна кнопка й далі відкриває сторінку застосунку; кнопка «Інструкція» показує покроковий діалог із поясненнями sideload і Play Protect.
5. `MA.5` — Кнопка «Підказки для пристрою: …» показує назву виробника й кроки для батареї/автозапуску/фонових вікон; кожна кнопка «Відкрити» веде на відповідний екран або fallback.
6. `MA.6` — Xiaomi/HyperOS: батарея відкриває сторінку енергозбереження (або системний діалог/список), автозапуск і фонові вікна — MIUI-екрани або сторінку застосунку; попередження про «Налагодження USB (налаштування безпеки)» видно в рядку `WRITE_SECURE_SETTINGS`.
7. `MA.7` — Samsung/Pixel/OPPO/vivo/Honor/Huawei/Motorola: кнопки не падають; якщо OEM-екран недоступний — відкривається стандартний системний екран/сторінка застосунку з тостом лише коли нічого не відкрилось.
8. `MA.8` — Рядок `WRITE_SECURE_SETTINGS`: команда ADB копіюється як раніше, кнопка «Параметри розробника» відкриває відповідний екран (або сторінку застосунку).
9. `MA.9` — На ColorOS видно попередження про оптимізацію ADB; після ввімкнення налагодження `pm grant` видає дозвіл і статус оновлюється після повернення.
10. `MA.10` — `aapt2 dump permissions` не містить `INTERNET`; у манифесті є `QUERY_ADVANCED_PROTECTION_MODE`, немає дублікатів у `<queries>`.
