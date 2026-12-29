# Критика `docs/BRIEF_FULL.md`

- Об'єкт: `docs/BRIEF_FULL.md`; контекст: `docs/BRIEF_0_2.md`, `docs/TZ.md`, `app/src`, `docs/CRITIC_0_2.md`.
- Вердикт: **ПОТРІБНІ ПРАВКИ** (грань модулів і кілька суперечностей не дають виконати бриф буквально).

## CRITICAL

### 1. Грань core/feature не реалізується для M01/M04/M05 та спільних моделей
- Бриф: `BRIEF_FULL.md:15-27` — ядро не імпортує feature, модуль живе в `feature.<name>`, прибирання рядка в `Features.kt` прибирає модуль.
- Код: розмір/малюнок/дотики/перетягування й сервіс зараз у `overlay/DockView.kt`, `overlay/CircleTouchRegion.kt`, `overlay/DockPosition.kt`, `gesture/GestureClassifier.kt`, `service/DockService.kt`. M01 (розмір), M04 (позиція), M05 (скіни/форма/дотики) мусять їх змінювати, тобто або імпортувати feature з core, або правити core.
- Також не визначено, де живуть спільні типи: `ActionId`, `GestureId`, `VisibilityReason`, Appearance/Position-налаштування, ключі DataStore. Їх потрібно мати в core, інакше M03↔M11, M05↔M14, M02↔M10 почнуть імпортувати feature один одного.
- Правка: у M00 зафіксувати `DockFeature` з хуками (metrics/layout, appearance/renderer, actions, settings-секції, window/gesture/service hooks), core-моделі та префікси ключів; перенести змінювані частини `DockView`/`DockService` за ці хуки або в `feature.*`. `Features.kt` винести в composition root поза core (напр. `ua.corvus.dock.Features`) і в тесті грані дозволити лише його.

### 2. «Прибрати рядок у Features.kt = модуля нема» — неправда для manifest/resources і міжмодульних залежностей
- Бриф: `BRIEF_FULL.md:21-22`. Але M08 додає exported `TileService` і дозволи, M10 — `<queries>` MAIN/LAUNCHER, M05/M12/M13 — дозволи; усе це лишається в manifest навіть без рядка. Класи feature і `res/values/strings_<name>.xml` теж лишаються скомпільованими.
- M11 (пошук програм) залежить від `<queries>` з M10; M13 — від `VIBRATE` з M12; M14 (свої скіни) — від моделі/експорту M05/M12.
- Правка: спільні `<queries>`, дозволи й базові компоненти тримати в M00/core; для M08 явно описати, як прибирається `TileService`; визначити чесну семантику («рядок вимикає гачки; файли feature, res і manifest-записи видаляються разом») або робити Mxx окремими Gradle-модулями з manifest merge. Спільний експорт/модель скінів покласти в core-інтерфейс.

## HIGH

### 3. Суперечливий і неповний перелік дозволів
- `BRIEF_FULL.md:10` — «дозволи лише ті, що перелічені в модулі»; `:46` M07 перелічує лише `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `POST_NOTIFICATIONS`; але `:49` M08 — `WRITE_SECURE_SETTINGS`, `:54` M10 — `WRITE_SETTINGS`, `:57` M12 — `VIBRATE`. `BRIEF_0_2.md:9` взагалі забороняє будь-які `uses-permission`.
- Правка: зафіксувати в M00 єдиний manifest-allowlist і явно скасувати заборону з `BRIEF_0_2.md:9`: `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (manifest + системний діалог/MIUI fallback), `POST_NOTIFICATIONS` (runtime API 33+), `VIBRATE` (normal), `WRITE_SETTINGS` (manifest + `Settings.ACTION_MANAGE_WRITE_SETTINGS` + `canWrite`, запит у момент вибору, `tools:ignore="ProtectedPermissions"` для lint), `WRITE_SECURE_SETTINGS` (лише ADB `pm grant`, не runtime; показати в M07 діагностиці). M07 має показувати статус/інструкції й для `WRITE_SETTINGS`/`WRITE_SECURE_SETTINGS`, а не лише два дозволи.

### 4. «Розділений екран» лишається мертвою дією
- `BRIEF_FULL.md:34` посилається на список дій `BRIEF_0_2.md:40-42`, де є «розділений екран», попри виправлення `CRITIC_0_2.md:9-13`: на Android 13+ (а `minSdk 33`) `GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN` відсутній у `getSystemActions()` AOSP і `performGlobalAction` поверне `false`.
- Правка: у M02/M10 або прибрати дію, або явно фільтрувати її за `getSystemActions()` (API 30+; перевіряти при `onServiceConnected` і перед меню; `onSystemActionsChanged()` доступний з API 30) та ховати зі списку, якщо недоступна. Додати пункт перевірки на HyperOS.

### 5. Прев'ю в Activity зламає екран налаштувань
- `BRIEF_FULL.md:30-32` додає живий кружечок у головному екрані, `:43` M05 каже «`setTouchableRegion`, як зараз», але `DockView.kt:300-308` викликає `rootSurfaceControl?.setTouchableRegion(region)` безумовно з `onAttachedToWindow`/`onSizeChanged`. `BRIEF_0_2.md:62-64` прямо попереджає: в Activity це обріже дотики всього екрана.
- Правка: у M00/M05 обов'язковий прапорець `DockView(..., applyTouchableRegion)` (у Activity `false`, у службі `true`); закріпити в чеклісті й тесті, що прев'ю не викликає `setTouchableRegion`. Окремо: для скінів M05 форма може бути squircle/шестикутник/капсула, тому `CircleTouchRegion` зараз дає лише коло — регіон дотику має будуватися за поточною формою.

### 6. Дефолти й пресет «Huawei» суперечать один одному
- `TZ.md:87-92`: у пресеті «Huawei» подвійний тап = два кроки назад. `BRIEF_0_2.md:25,35-39`: дефолт подвійного тапу = «Нічого», поведінка 0.1 не змінюється. `BRIEF_FULL.md:34-36` посилається і на `BRIEF_0_2 §2`, і на `TZ §6`, не визначаючи склад пресета й «Повернути стандартні жести».
- Правка: у M03 явно зафіксувати, що пресет «Huawei» і скидання беруть таблицю власника з `BRIEF_0_2 §2` (подвійний тап = «Нічого»), або прямо оголосити іншу волю власника; покрити таблицю JUnit-тестом.

### 7. M08: `disableSelf()` і довгий тап плитки несумісні з описаною архітектурою
- `BRIEF_FULL.md:47-49`: `disableSelf()` — це метод екземпляра `AccessibilityService`; `TileService`/`MainActivity` не можуть викликати його в живій службі. Також TZ §4 вимагає довгий тап `ACTION_QS_TILE_PREFERENCES`, але правило `:10` дозволяє exported лише службу, плитку й launcher-activity; для системного довгого тапу потрібна exported-activity з цим intent-filter.
- Правка: у M08 описати внутрішній не-exported канал команд до живої служби (напр. динамічний receiver з явним пакетом або bound Binder) для `disableSelf`, а без служби — `Settings.Secure` з `WRITE_SECURE_SETTINGS` (зберігаючи чужі сервіси) або відкриття налаштувань доступності. Для довгого тапу додати intent-filter `ACTION_QS_TILE_PREFERENCES` на `MainActivity` (вона вже exported) або явно дозволити окрему preferences-activity. Для API 34+ `startActivityAndCollapse(PendingIntent)` з явним immutable Intent, для API 33 — гілка з `Intent`.

### 8. Немає єдиного арбітра видимості кружечка
- `BRIEF_FULL.md:67-71` (M00: lock/SCREEN_OFF), `:45` (M02: сховати на 10 с), `:52` (M08: тумблер), `:55-56` (M11: автоховання/профілі), `:38` (M04: ховання наполовину) — кілька модулів незалежно ховають/показують вікно, без спільного стану. Через заборону імпортів feature вони не можуть узгодити стан; можливі показ на блокуванні або конфлікт «сховати на 10 с» із профілем.
- Правка: у M00 зробити один чистий арбітр видимості (набір причин → ПОКАЗАНИЙ/ПРИХОВАНИЙ/НАПІВСХОВАНИЙ, з JUnit-тестом); модулі лише додають/знімають причини. При прихованні M00 скасовує жест, відкладений тап, таймери й анімації та знімає дотики.

### 9. Скіни: зник обов'язковий за ТЗ «Крило ворона»
- `TZ.md:152-163` вимагає мінімум 6 скінів і дефолт «Крило ворона»; `BRIEF_FULL.md:40-43` перелічує 10 назв із `design.py`, дефолт «Перо», а «Крило ворона» немає. Воля власника може перейменувати дефолт, але це не сказано явно.
- Правка: у M05 явно зафіксувати «Крило ворона (TZ) = Перо (вигляд 0.1)», щоб не було двох дефолтів і двох назв, або додати 11-й скін.

### 10. M13 суперечить «жодних таймерів на вимкненому екрані» і не має дозволів для нагадувань
- `TZ.md:136` — на вимкненому екрані жодних таймерів; `TZ.md:262-263` і `BRIEF_FULL.md:60-61` — таймери з вібронагадуваннями/інтервалом і нічний режим за розкладом. Не вказано механізм (AlarmManager/WorkManager/Handler) і дозволи; точні нагадування на targetSdk 36 потребують `SCHEDULE_EXACT_ALARM` (спеціальний доступ), а відновлення після перезавантаження — `RECEIVE_BOOT_COMPLETED`; сповіщення — `POST_NOTIFICATIONS`.
- Правка: у M13 розділити «жодних UI-таймерів/анімацій кружечка на вимкненому екрані» і фонові нагадування; або дозволити лише неточні `AlarmManager`/перерахунок при старті служби без нових дозволів, або додати `SCHEDULE_EXACT_ALARM` + `RECEIVE_BOOT_COMPLETED` у allowlist і майстер дозволів. Явно вказати, що `VIBRATE`/`POST_NOTIFICATIONS` потрібні й для M13.

Gradle не запускався, git не змінювався; єдиний змінений файл — цей звіт.

CRITIC-DONE
