# Критика брифу 0.2

- Об'єкт: `docs/BRIEF_0_2.md` (73 рядки)
- Контекст: `docs/TZ.md`, код фази 1 у `app/src`, Android SDK 37 у середовищі Android SDK
- Вердикт: **ПОТРІБНІ ПРАВКИ**

## CRITICAL/HIGH

### 1. HIGH — «розділений екран» не гарантований на Android 13+

- Бриф: `docs/BRIEF_0_2.md:40-42` додає дію «розділений екран», а `docs/BRIEF_0_2.md:47` каже виконувати навігацію й систему через `performGlobalAction`.
- Проблема: у AOSP `GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN` прибрано з обробки SystemUI ще з Android 12L/13; в `SystemActions.java` Android 16 (гілки `android16-release` і `main`) цієї дії немає. Документація API прямо зазначає: дія ефективна лише тоді, коли вона є в `getSystemActions()`. Отже, на AOSP-подібних пристроях (а `minSdk 33` означає, що всі цільові ОС — 13+) `performGlobalAction` поверне `false`; навіть якщо HyperOS реєструє дію зараз, бриф не має на це спиратися. Тост при кожному натисканні — це не робоча дія, а вимога `рядок 8` («кожен пункт меню працює або його немає») порушується.
- Правка: прибирати «розділений екран» зі списку дій, якщо в `service.getSystemActions()` немає id `GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN` (перевірку робити в службі, доступність передавати в екран; оновлювати в `onSystemActionsChanged()`), або вилучити дію з 0.2, або описати окремий fallback. Додати перевірку на реальному HyperOS.

### 2. HIGH — геометрія вікна/прев'ю не вміщує реальний розмір 88 dp і тінь «Пера»

- Бриф: `docs/BRIEF_0_2.md:18` — «вікно = діаметр + 6 dp з кожного боку»; `:20` — «Перо» має масштабуватись цілком; `:61` — прев'ю реального розміру на пластині «висота під 88 dp».
- Код: `DockView.kt:41,114` бере фіксоване поле тіні 6 dp (`circleRadius = сторона/2 - 6 dp`); `DockView.kt:119-125,197` малює тінь радіусом `128 * unitScale = 1.28R` зі зсувом вниз `12 * unitScale = 0.12R`.
- Наслідки:
  - Для діаметра 88 dp (`R = 44 dp`) вікно мусить бути 100 dp. Якщо `DockView` у прев'ю отримає висоту 88 dp, його радіус стане `44 - 6 = 38 dp`, тобто видимий діаметр буде 76 dp, а не 88 dp; реальний розмір у прев'ю недосяжний.
  - Тінь виходить за межі вікна: знизу потрібно `0.12R + 1.28R = 1.4R = 61.6 dp` від центра, а вікно дає лише `R + 6 = 50 dp` — зрізається 11.6 dp; з боків `1.28R = 56.32 dp` проти 50 dp (зріз 6.3 dp); зверху `1.16R = 51.04 dp` (зріз 1 dp). На старому діаметрі 56 dp знизу вже зрізалося ~5 dp, на 88 dp дефект стане явним. Це суперечить «масштабуватись цілком» і ТЗ §3 («поле під тінь»).
- Правка: або перерахувати поле під тінь і формулу вікна (`margin >= 0.40R`, за потреби з урахуванням масштабу натискання 1.06; вікно = діаметр + 2·margin), або зменшити радіус/зсув тіні так, щоб вона вміщалася в 6 dp. Висоту пластини прев'ю зробити не 88 dp, а щонайменше як реальне вікно (100 dp за фіксованих 6 dp або більше за новою формулою) плюс відступи; сам `DockView` не масштабувати.

## Перевірено без CRITICAL/HIGH

- `CameraManager.setTorchMode` і `getCameraCharacteristics(FLASH_INFO_AVAILABLE)` не потребують `CAMERA` permission; `registerTorchCallback` також.
- `AudioManager.dispatchMediaKeyEvent` і `adjustVolume(ADJUST_SAME, FLAG_SHOW_UI)` не мають manifest-permission у документації/сигнатурах.
- `GLOBAL_ACTION_TAKE_SCREENSHOT` через `performGlobalAction` не потребує `canTakeScreenshot` (це прапорець для `AccessibilityService.takeScreenshot()`, API 30); `accessibility_service.xml` змінювати не треба.
- `GLOBAL_ACTION_LOCK_SCREEN`, `POWER_DIALOG`, `NOTIFICATIONS`, `QUICK_SETTINGS` доступні на `minSdk 33`; попередження про `rootSurfaceControl` у прев'ю Activity правильне.
- Формули розміру, подвійний тап, DataStore/`ReplaceFileCorruptionHandler` і скасування runnable не містять інших CRITICAL/HIGH.

Gradle не запускався, на телефоні не перевірялося; зміни лише в цьому звіті.

CRITIC-DONE
