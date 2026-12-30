# MD — виключення системних жестів біля краю (пункт 7)

## Що зроблено
- **Чиста математика `GestureExclusionMath`** (`overlay/GestureExclusionMath.kt`):
  - `rects(viewWidth, viewHeight, density, touchable, visible): List<ExclusionRect>` повертає один прямокутник видимої області дотику кружечка (або порожній список).
  - Прямокутник обрізається до меж вікна (`0..viewWidth`, `0..viewHeight`); порожній/перевернутий після обрізки → порожній список.
  - Вертикальний розмір обмежується `MAX_VERTICAL_EDGE_DP = 200dp` (`floor(200 * density)`), щоб не перевищити системний ліміт; якщо область вища — береться вікно висотою 200dp, центроване на області дотику, зі зсувом у межі вікна.
  - Порожній результат для `visible=false`, відсутньої області, некоректних розмірів вікна або `density` (`<=0`, `NaN`, `Infinity`).
  - Власна модель `ExclusionRect` (не `android.graphics.Rect`), щоб unit-тести були чистими JVM-тестами без Android stub-ів.
- **`DockView.kt`**:
  - Після побудови touchable-`Region` у `updateTouchableRegion()` запам'ятовується `region.bounds` (фактична форма дотику: коло або кастомна форма скіна, без тіні й порожнього поля вікна) і викликається `applyGestureExclusion()`.
  - `setSystemGestureExclusionRects` (API 29; чинний minSdk 33, сумісно з майбутнім minSdk 29 у MH) викликається лише для overlay-вікна (`applyTouchableRegion = true`) і лише коли view приєднаний і видимий (`windowVisibility == VISIBLE && isShown`); інакше передається порожній список.
  - Очищення/оновлення виключення: `clearTouchableRegion()` (викликається `DockService.detachDock()` перед `removeView` у стані `HIDDEN`), `onDetachedFromWindow()`, `onWindowVisibilityChanged()`, а також при `width/height <= 0`.
  - Усі системні виклики обгорнуті в `try/catch` із записом у `LocalLog.error("dock", ...)`.
- **Тести** `GestureExclusionMathTest` (11 тестів): приховання, некоректні розміри/щільність/порожній або перевернутий прямокутник, обрізка до меж вікна, область поза вікном, звичайне коло в межах вікна, обмеження 200dp із центруванням, обмеження 200dp на щільності 2x, рівно 200dp без змін, відсутність горизонтального обмеження, мале вікно, зміна орієнтації.

## Файли
### Нові
- `app/src/main/java/ua/corvus/dock/overlay/GestureExclusionMath.kt`.
- `app/src/test/java/ua/corvus/dock/overlay/GestureExclusionMathTest.kt`.
- `docs/modules/MD.md`.

### Змінені
- `app/src/main/java/ua/corvus/dock/overlay/DockView.kt` — розрахунок і застосування exclusion-прямокутників, очищення, try/catch.

`DockService.kt` (інсети, `WindowInsets.Type.mandatorySystemGestures()`), `CircleTouchRegion.kt`, манифест, ресурси й рядки не змінювались.

## Рішення й межі
- Оскільки `DockService` у стані `HIDDEN` прибирає view з вікна, `clearTouchableRegion()`/`onDetachedFromWindow()` гарантують порожній список виключень для прихованого кружечка; додатково враховуються `windowVisibility` і `isShown`.
- За основу береться `bounds` фактичного touchable-`Region` (його повертає і кастомний renderer через `touchableRegion(...)`), а не прямокутник усього вікна з тінню.
- Для overlay-вікна системне обмеження 200dp діє по вертикалі; на прихованій навбарі, IME та home activity виключення може не застосовуватись системою — це поведінка ОС, а не застосунку.
- `applyTouchableRegion = false` (прев'ю в налаштуваннях) не викликає ні `setTouchableRegion`, ні `setSystemGestureExclusionRects`.

## Відкат
- Один коміт `[MD]`: прибрати виклики `applyGestureExclusion`/`clearGestureExclusion` та поле `gestureTouchableBounds` у `DockView.kt`; видалити `GestureExclusionMath.kt` і `GestureExclusionMathTest.kt` (або лишити математику невикористаною). Інші модулі від цього не залежать.

## Перевірки
- `ANDROID_HOME=/opt/android-sdk flock /tmp/corvusdock-gradle.lock ./gradlew testDebugUnitTest assembleDebug lintDebug` — `BUILD SUCCESSFUL`.
  - `testDebugUnitTest`: `477` тестів, `0` падінь/помилок; `GestureExclusionMathTest` — `11` тестів, `0` падінь; наявний `CircleTouchRegionTest` зелений.
  - `assembleDebug` — успішно.
  - `lintDebug` — успішно (0 помилок); у змінених/нових файлах MD нових попереджень немає (лишилось наявне `ClickableViewAccessibility` у `DockView.kt:337`, яке було до модуля).
- Нових дозволів, бібліотек, `INTERNET`, `queries`, ресурсів і рядків не додавалось.

## Не перевірено
- Живий запуск на телефоні: жест «назад»/свайп від обох країв при кружечку в 4 позиціях і з різних боків екрана.
- Поведінка після повороту екрана, згортання/розгортання, зміни розміру кружечка й товщини тіні.
- Відсутність впливу на натискання/утримання/свайп самого кружечка (має лишитись зеленим ручний сценарій `CircleTouchRegionTest` + жести).
- Робота при прихованій навбарі, відкритій клавіатурі (IME) та на home activity — система може ігнорувати exclusion-регіон.
- Конкретні OEM-оболонки (Xiaomi/Samsung/Pixel) і системний ліміт 200dp наживо.

## Чеклист для телефона
1. `MD.1` — Кружечок біля лівого краю: свайп від лівого краю вправо не викликає системний «назад» у зоні кружечка; поза кружечком жест працює як раніше.
2. `MD.2` — Те саме для правого краю, верхнього й нижнього країв (усі 4 позиції кружечка).
3. `MD.3` — Жест «назад» з обох боків екрана працює; бічні панелі (якщо є) не конфліктують із кружечком.
4. `MD.4` — Натискання, утримання й свайп по самому кружечку працюють як до змін (жести з мапи не зламані).
5. `MD.5` — Після повороту екрана в landscape/portrait виключення перераховується під новий розмір і позицію кружечка.
6. `MD.6` — Після приховування кружечка (lockscreen, fullscreen, клавіатура, дзвінок) системні жести від краю працюють повністю, без «мертвої» зони.
7. `MD.7` — Після згортання/розгортання кружечка (зміна діаметра/тіні) зона виключення відповідає новій видимій формі.
8. `MD.8` — У налаштуваннях прев'ю кружечка не створює виключень і не впливає на жести системи.
9. `MD.9` — На пристрої з прихованою навбарою/жестовою навігацією перевірити, що «назад» працює поза кружечком і не завжди блокується (особливість ОС).
10. `MD.10` — Після перезапуску служби й повторного ввімкнення кружечка виключення знову застосовується; у `LocalLog` немає помилок `setSystemGestureExclusionRects`.
