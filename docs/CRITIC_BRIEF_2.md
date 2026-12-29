# Повторний аудит: `BRIEF_PHASE1.md` (редакція 2)

- Об'єкт: `/root/CorvusDock/docs/BRIEF_PHASE1.md` (163 рядки)
- Порівняння: `docs/CRITIC_BRIEF.md`, `docs/TZ.md`, `docs/PLAN.md`, `docs/design.py`, Android SDK 37
- Вердикт: **ПОТРІБНІ ПРАВКИ**

## Що закрито
- **CRITICAL (manifest):** додано `intent-filter` + `meta-data` для `DockService`, launcher для `MainActivity`, `xmlns:tools`, label/icon/theme (рядки 86–101).
- **HIGH:** зафіксовано Kotlin `2.4.21` і Compose plugin (15–21); ланцюг drag із сумарним `DragBy` (37, 109–121); `activePointerId` замість `getPointerId(0)` (111–114); повна таблиця станів (51–67); platform-free `DockPosition` (32, 69); release без ключа падає (25–28); статус служби через `AccessibilityManager` (139–140); посилання на дизайн (4–5); критерії маркерів (161–163).

## Не закрито (HIGH)
- **[HIGH] Touchable-зона й краєві свайпи.** Рядок 125 прямо закріплює «Усе вікно є зоною дотику (так і задумано)». Це суперечить ТЗ §3 («Решта екрана приймає дотики як завжди») і §8 («крайові системні свайпи не перехоплювати»): прозоре поле тіні 6 dp і кути квадратного вікна далі перехоплюють дотики. Немає ні touchable region (`OnComputeInternalInsetsListener`/інше обмеження зони), ні явного hit-test; інсети беруться лише `systemBars() or displayCutout()` (121), без `systemGestures()`/`mandatorySystemGestures()`, тож вікно біля краю може сісти на системну gesture-зону.
- **[HIGH] Ручний чекліст лише названо, але не задано.** Рядок 161 вимагає розділ «Перевірити на телефоні», проте не містить обов'язкових пунктів із попередньої знахідки (зокрема перевірки прозорого поля/країв і системних екранів дозволів/встановлення, ТЗ §12). Без цього обов'язковий перелік перевірок ТЗ §0 не гарантовано.

## Нові CRITICAL/HIGH
Нових окремих CRITICAL/HIGH не знайдено. Manifest, версії та Android API з ред. 2 виглядають сумісними з `minSdk 33`/`compileSdk 37` і збіркою (перевірено сигнатури SDK 37).

## Дрібніше (не блокери)
- `remap` (74) не захищений від ділення на нуль при виродженій області; окремі portrait/landscape якорі (ТЗ §8) у моделі не передбачені.
- 2-секундний fade (132–134) не скасовується на вимкненні екрана/зміні видимості вікна (ТЗ §8, §14).
- `grep -E '...|exported'` (155) може бути зеленим без `DockService`, бо `exported` є в `MainActivity`.
- Варто явно зафіксувати підключення `compose-compiler-gradle-plugin` (plugin/classpath), бо кореневого `kotlin-gradle-plugin` classpath недостатньо для `id("org.jetbrains.kotlin.plugin.compose")` без версії.

CRITIC-DONE
