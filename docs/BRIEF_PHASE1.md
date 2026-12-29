# Бриф: CorvusDock, фаза 1 (редакція 2, після критика)

Виконавець: otm (opencode). Куратор: Claude. Дата: 29.12.2026.
Проєкт: `/root/CorvusDock` (власний git). Повне ТЗ: `docs/TZ.md`. Дизайн: `docs/design.py`,
`docs/corvusdock-design.png`: береться варіант «А. Перо» (функція `feather()`), лише він.
Коментарі в коді й рядки інтерфейсу українською. Жодних TODO, заглушок і кнопок, що нічого не роблять.

## Межі
- Писати ЛИШЕ всередині `/root/CorvusDock`. Журнал задач і сигнали веде куратор, тобі їх писати не треба.
- Інші репозиторії, сервіси systemd, ключі підпису не чіпати. Нічого не пушити. Коміти в цьому репо дозволені й потрібні.
- Залежності: Kotlin, `androidx.activity:activity-compose`, Compose BOM + `material3` + `ui`, JUnit 4. Більше нічого.
  DataStore/Flow з ТЗ §2 у фазі 1 не потрібні (прийдуть у фазі 2 зі збереженням позиції).

## Середовище і версії
`export ANDROID_HOME=/opt/android-sdk`, JDK 21, `GRADLE_USER_HOME=/root/.gradle`, Gradle wrapper 9.7.1 (дистрибутив є,
залежності завантажаться з мережі). `gradle/libs.versions.toml`, точні версії: AGP `9.5.3`, Kotlin `2.4.21`,
compose-bom `2026.12.00`, activity-compose `1.13.1`, junit `4.13.2`.
AGP 9 має вбудований Kotlin: `org.jetbrains.kotlin.android` НЕ підключати; версію Kotlin піднімати через
`buildscript { dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21") } }` у кореневому
`build.gradle.kts`; у модулі `id("org.jetbrains.kotlin.plugin.compose")` тієї ж версії і `buildFeatures { compose = true }`.
У кореневому `plugins {}`: `id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false` (і так само AGP).
Якщо якась із версій не збирається, візьми найближчу робочу й напиши про це у звіті.

`applicationId`/namespace `ua.corvus.dock`, minSdk 33, targetSdk 36, compileSdk 37, versionName `0.1.0`, versionCode 1.

Release: `isMinifyEnabled = true`, `isShrinkResources = true`. Дані підпису читати з файлу, шлях якого дає змінна
середовища `CORVUSDOCK_KEYSTORE_PROPERTIES` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Без змінної
debug і тести працюють як завжди, а `packageRelease` падає з зрозумілим повідомленням (непідписаний release не створювати).
Release з ключем збирає й перевіряє куратор; тобі `assembleRelease` не запускати.

## Етап A: каркас і чиста логіка (зібрати, закомітити)

### `gesture/GestureClassifier.kt` (жодних імпортів `android.*`/`androidx.*`)
```kotlin
sealed interface GestureEvent {
    data object Back : GestureEvent; data object Home : GestureEvent; data object Recents : GestureEvent
    data object HoldStarted : GestureEvent; data object DragStart : GestureEvent
    data class DragBy(val dx: Float, val dy: Float) : GestureEvent   // СУМАРНЕ зміщення від точки onDown
    data object DragEnd : GestureEvent
}
class GestureClassifier(private val slopPx: Float, val holdMs: Long = 350) {
    fun onDown(x: Float, y: Float, timeMs: Long): List<GestureEvent>   // timeMs = MotionEvent.eventTime
    fun onMove(x: Float, y: Float, timeMs: Long): List<GestureEvent>
    fun onHoldTimeout(): List<GestureEvent>
    fun onUp(timeMs: Long): List<GestureEvent>
    fun onCancel(): List<GestureEvent>
}
```
Стани IDLE, PRESSED, HELD, DRAGGING, DONE. «Рух за slop» = відстань від точки onDown СТРОГО більша за slopPx
(рівно slop ще не рух). Повна таблиця (чого немає в таблиці, те нічого не емітить і не змінює стан):

| Стан | Подія | Емітить | Новий стан |
|---|---|---|---|
| будь-який | onDown | нічого | PRESSED (новий жест, старий відкидається) |
| PRESSED | onMove за slop, `t - down < holdMs` | DragStart, DragBy | DRAGGING |
| PRESSED | onMove за slop, `t - down >= holdMs` | HoldStarted, далі як рядки HELD для того ж руху | HELD → DONE |
| PRESSED | onHoldTimeout | HoldStarted | HELD |
| PRESSED | onUp, `t - down < holdMs` | Back | IDLE |
| PRESSED | onUp, `t - down >= holdMs` | Home | IDLE |
| HELD | onMove: `\|dx\| > slop` і `\|dx\| > \|dy\|` | Recents | DONE |
| HELD | onMove: `\|dy\| > slop` і `\|dy\| >= \|dx\|` | нічого | DONE |
| HELD | onUp | Home | IDLE |
| DRAGGING | onMove | DragBy | DRAGGING |
| DRAGGING | onUp або onCancel | DragEnd | IDLE |
| PRESSED, HELD | onCancel | нічого | IDLE |
| DONE | onUp або onCancel | нічого | IDLE |

`onHoldTimeout` у будь-якому стані, крім PRESSED, ігнорується.

### `overlay/DockPosition.kt` (жодних імпортів `android.*`/`androidx.*`)
`data class Insets4(left, top, right, bottom)`, `data class Pos(x, y)`, усе в пікселях (Int).
Позиція = верхній лівий кут ВІКНА. Інсети рахує служба (див. етап B). Дозволена область: `x ∈ [left, displayW - right - windowW]`,
`y ∈ [top, displayH - bottom - windowH]` (якщо область вироджена, брати нижню межу).
Функції: `clamp(pos, displayW, displayH, windowW, windowH, insets)`; `initial(...)`: `x` = максимум,
`y = minY + 0.6 * (maxY - minY)`; `remap(pos, старі розміри/інсети, нові)`: зберегти частки
`(x-minX)/(maxX-minX)` і так само по y (якщо `maxX == minX`, частка 0). Нічого не зберігати на диск (фаза 2).

### Тести (JUnit, `app/src/test`)
Кожен рядок таблиці окремим тестом; крім того: `dx == slop` (не рух), `|dx| == |dy|` у HELD (DONE без дії),
`t - down == holdMs` (це вже утримання), `onHoldTimeout` після `onUp` і в DRAGGING (ігнор), новий жест після DONE.
Для позиції: межі з інсетами, вироджена область, initial, remap portrait↔landscape.

Перевірка етапу A: `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Коміт `feat: каркас і логіка жестів`.

## Етап B: служба, кружечок, екран (зібрати, закомітити)

### Manifest (обов'язково саме так)
`xmlns:tools`, `android:allowBackup="false"`, label, icon, тема. ЖОДНОГО `uses-permission`.
```xml
<service android:name=".service.DockService" android:exported="true"
    android:label="@string/accessibility_service_label"
    android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
    <intent-filter><action android:name="android.accessibilityservice.AccessibilityService"/></intent-filter>
    <meta-data android:name="android.accessibilityservice" android:resource="@xml/accessibility_service"/>
</service>
<activity android:name=".onboarding.MainActivity" android:exported="true">
    <intent-filter><action android:name="android.intent.action.MAIN"/>
        <category android:name="android.intent.category.LAUNCHER"/></intent-filter>
</activity>
```
Exported-компоненти з бібліотек (`androidx.profileinstaller.ProfileInstallReceiver`) прибрати через
`tools:node="remove"` і перевірити merged manifest.

`res/xml/accessibility_service.xml`: `accessibilityEventTypes="typeWindowStateChanged|typeWindowsChanged"`,
`accessibilityFeedbackType="feedbackGeneric"`, `canPerformGestures="true"`, `canRetrieveWindowContent="true"`,
`accessibilityFlags="flagRetrieveInteractiveWindows|flagReportViewIds"`, `description`, `settingsActivity`.
`isAccessibilityTool` НЕ ставити.

### Хто за що відповідає
- `overlay/DockView.kt` (власний `View` + `Canvas`): володіє `GestureClassifier` (slop = `ViewConfiguration.get(context).scaledTouchSlop`),
  таймером утримання й малюнком; події `GestureEvent` віддає у callback. Дотик:
  `ACTION_DOWN`: `activePointerId = event.getPointerId(0)`, `onDown(rawX, rawY)`, `postDelayed(holdRunnable, holdMs)`;
  `ACTION_MOVE`: `findPointerIndex(activePointerId)`, raw-координати саме цього пальця (`getRawX(index)`);
  `ACTION_POINTER_UP` активного пальця = як `ACTION_UP`; інші пальці ігнорувати;
  `ACTION_UP`/`ACTION_CANCEL`: спершу `removeCallbacks`, потім `onUp`/`onCancel`.
  Таймер знімати також на DragStart і в `onDetachedFromWindow`. Коли спрацював: `onHoldTimeout()` +
  `performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)`.
- `service/DockService.kt`: вікно й дії. `onServiceConnected` додає кружечок (не дублювати); `onUnbind`/`onDestroy`
  прибирають. `Back/Home/Recents` → `performGlobalAction`; якщо `false`, тост «Система відхилила дію: <назва>».
  На `DragStart` запам'ятати `startPos`; на `DragBy` `pos = clamp(startPos + (dx, dy))` (НЕ додавати до поточної)
  і `windowManager.updateViewLayout`. Метрики й інсети: `windowManager.currentWindowMetrics`
  (`systemBars() or displayCutout() or mandatorySystemGestures()`). `onConfigurationChanged`: нові розміри в пікселях + `remap`.
  `onAccessibilityEvent` і `onInterrupt` порожні: нічого не читати й не логувати (жодного `Log` з подією чи пакетом).
- Вікно: `TYPE_ACCESSIBILITY_OVERLAY`; `FLAG_NOT_FOCUSABLE or FLAG_LAYOUT_IN_SCREEN or FLAG_LAYOUT_NO_LIMITS`;
  `PixelFormat.TRANSLUCENT`; `TOP or START`; `layoutInDisplayCutoutMode = ALWAYS`; `fitInsetsTypes = 0`.
  Розмір: кружечок 56 dp + поле тіні 6 dp з кожного боку, не більше (ТЗ §3: вікно = кружечок + тінь).
  Дотики обмежити колом кружечка через публічний API Android 13 `view.rootSurfaceControl?.setTouchableRegion(Region)`
  (регіон у координатах вікна; коло складається з горизонтальних прямокутників), встановлювати після attach
  і після кожної зміни розміру; приховані API не використовувати.

### Малюнок «Перо» (як `feather()` у `docs/design.py`, пропорційно радіусу)
Тінь RadialGradient (без `setShadowLayer`); тіло RadialGradient `#232838` → `#0E1016`; тонке кільце `#3B4A8C`;
півмісяць переливу (дуга ~190°, `#5B74E0` → `#8A5FC4` → прозорий); бородки пера (короткі лінії вздовж дуги);
центр `#07080C` і крапка `#E9EAF2`; відблиск `#AEB8E8`. Підпис скіна: перелив повертається за пальцем
(кут дуги = напрямок від центру до точки дотику).
Стани: спокій alpha 0.55; дотик alpha 1.0, scale 0.92; перетягування alpha 1.0, scale 1.06. Через 2 с після
відпускання плавно назад у 0.55; цей таймер і аніматор скасовувати на `ACTION_DOWN`, в `onDetachedFromWindow` і коли `onWindowVisibilityChanged` дає не VISIBLE;
після завершення жодних таймерів і `invalidate()`. Шейдери, `Paint`, `Path`, `Matrix` створювати в
`onSizeChanged`/конструкторі, в `onDraw` без алокацій. `contentDescription` «Кнопка навігації».

### `onboarding/MainActivity.kt` (Compose, Material 3, у фазі 1 лише темна схема)
Фон `#0E1016`, поверхня `#171A24`, primary `#8E9AE0`, secondary `#A98BD8`, текст `#E9EAF2`.
- Стан служби «увімкнена»/«вимкнена», оновлюється в `onResume` через
  `AccessibilityManager.getEnabledAccessibilityServiceList(FEEDBACK_ALL_MASK)` (порівняти пакет і клас), у `runCatching`.
- «Увімкнути службу доступності» → `ACTION_ACCESSIBILITY_SETTINGS`.
- «Відкрити сторінку застосунку» → `Intent(ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))`,
  підказка «Якщо службу не дає увімкнути: ⋮ → Дозволити обмежені налаштування».
- Таблиця жестів: тап = Назад; утримати й відпустити = Домів; утримати й потягнути вбік = Недавні; перетягнути = перемістити.
- Кожен інтент у `try/catch` з тостом; кнопки не нижче 48 dp; `enableEdgeToEdge` + `safeDrawingPadding`; прокрутка.
  Усі рядки в `res/values/strings.xml` українською (це мова за замовчуванням).

Також: adaptive-іконка вектором (темне коло, перелив, крапка); `README.md` (зібрати, встановити, увімкнути).
Кільце прогресу утримання, підсвітка напрямку, скіни, світла тема: фаза 4, зараз НЕ робити.

Перевірка етапу B (без lint baseline і без глушіння):
```
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
$ANDROID_HOME/build-tools/36.0.0/aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk   # без INTERNET
$ANDROID_HOME/build-tools/36.0.0/aapt2 dump xmltree --file AndroidManifest.xml app/build/outputs/apk/debug/app-debug.apk | grep -E 'DockService|android.accessibilityservice|BIND_ACCESSIBILITY'   # має бути всі три
```
Коміт `feat: фаза 1: служба, кружечок, екран увімкнення`.

## Звіт
`docs/REPORT_PHASE1.md`: створені файли, точні версії, останні рядки кожної перевірки, відхилення від брифу з причиною,
розділ «Перевірити на телефоні», мінімум такі пункти:
1) служба видна в налаштуваннях доступності й вмикається (за потреби через обмежені налаштування);
2) кружечок з'являється праворуч, не дублюється після вимкнення/увімкнення служби;
3) тап = Назад, утримати й відпустити = Домів, утримати й потягнути вбік = Недавні (Telegram, Chrome, налаштування);
4) перетягування не виводить кружечок за екран; після повороту він на екрані;
5) дотик поруч із кружечком і біля краю проходить у програму під ним;
6) на системному запиті дозволу та екрані встановлення APK кружечок не заважає натискати;
7) через 2 с після дотику кружечок тьмяніє. Останній рядок відповіді:
`PHASE1-OK` (усі перевірки зелені, відхилень нема), `PHASE1-PARTIAL` (зелені, але є описані відхилення) або
`PHASE1-FAIL` (щось червоне). Не писати «працює на телефоні»: телефона тут немає.
