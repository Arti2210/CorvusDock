# Бриф CorvusDock 0.3.0: універсальність для різних оболонок

Основа: docs/PLAN_0_3.md (розділ 2 описує модулі M-A..M-G: файли, захист, тести, відкат). Виконуй ЛИШЕ свій модуль.

## Рішення власника (чинні, замінюють відкриті питання плану)
1. Банер Advanced Protection лише на Android 16+ (API 36).
2. Неофіційні OEM-переходи додавати, кожен із запасним стандартним екраном системи.
3. Сповіщення про вимкнену службу: одне на перехід увімкнено->вимкнено, не постійне.
4. Діагностика: поділитися звичайним текстом (ACTION_SEND), без файлів.
5. «Очистити все»: пріоритет мов українська, англійська, російська (наявні не прибирати).
6. Складані екрани й DeX відкладені: не робити.

## Заборони
- Жодного дозволу INTERNET, нових бібліотек, заглушок, TODO. Кожен пункт меню працює або його немає.
- Наявна поведінка (docs/BEHAVIOR.md) не змінюється. Нова логіка окремо, виклики системи в try/catch.
- Не читати й не чіпати /root/CorvusDock-keys та будь-які .env/ключі. Не push, не тегувати, не зливати.
- Не зупиняти служби сервера. Видаляти файли лише `git rm`.
- Нові файли за шляхами PLAN §2; у наявних файлах лише зміни з PLAN §2 для свого модуля або прямо названі в правках. Інші теки й копії репозиторію не чіпати.
- minSdk 33, targetSdk 36. Рівень API кожного нового виклику перевірити; виклики вище minSdk під перевіркою SDK_INT.

## Модулі
- W0: лише характеризаційні тести НАЯВНОЇ поведінки, перелік у PLAN §4 (PermissionWizardPolicy, M08Models, ClearBackgroundLogic, MenuLogic, CircleTouchRegion). Виробничий код не змінювати.
- MA: дозволи й онбординг (пункти 1, 2, 5). MB: картки оболонок і переходи (4, 12, 15). MF: діагностика (13).
- MC: сповіщення про вимкнену службу (3, 10, 17). Врахуй: якщо оболонка зупинила весь процес, сповіщення не прийде; стан треба перевіряти і при наступному запуску/відкритті, а в docs/modules чесно описати межу. Жодних FGS. POST_NOTIFICATIONS може бути не надано.
- ME: яскравість/поворот без дозволу (11). MD: виключення системних жестів біля краю (7). MG: «Очистити все» (6, 14): хибних натискань бути не може; при сумніві не тиснути.

## Правила роботи
- Gradle лише так: flock /tmp/corvusdock-gradle.lock ./gradlew ... (пам'яті мало, чекай черги); ANDROID_HOME=/opt/android-sdk.
- Готово = зелені testDebugUnitTest assembleDebug lintDebug, файл docs/modules/<МОДУЛЬ>.md (що зроблено, чеклист перевірки на телефоні, що не перевірено), коміт із префіксом [МОДУЛЬ], чисте дерево.

## Правки після критика (мають ПРІОРИТЕТ над планом)
1. W0: прогнати всі наявні тести і додати лише характеризаційні тести наявних API (негативні кейси ClearBackgroundLogic, PermissionWizardPolicy, M08Models, MenuLogic). Тести нових класів пише модуль, що їх створює.
2. Ідентифікатори: W0, MA..MG (у плані M-A = MA); докладно: docs/modules/MA.md, коміт [MA]. Нові файли в теці свого модуля; у наявних файлах лише зміни, перелічені в PLAN §2 для цього модуля.
3. Порядок: MA раніше за MB і MF. res/values/strings_oem_guides.xml створює лише MB; MA пише в strings_permissions.xml.
4. MA: Advanced Protection НЕ додавати в PermissionKey/wizardOrder. Окремий банер лише при SDK_INT>=36 з PermissionFacts.advancedProtection: Boolean?; null не впливає на прогрес.
5. MC: зберігати lastAccessibilityEnabled (unknown/true/false) у SharedPreferences; одна функція syncAlert(context), виклики з MainActivity.onResume, DockTileService.onStartListening, M08Controller.onServiceConnected/onServiceDestroyed. unknown->OFF мовчить, ON->OFF одне сповіщення, OFF->ON прибрати. PendingIntent FLAG_IMMUTABLE|FLAG_UPDATE_CURRENT. Дивитися лише на системну accessibility, не на тумблер M08.
6. MC: M08TileStatus і NEEDS_SETUP не змінювати, нового статусу плитки не додавати. DiagnosticsReport належить MF: MC його не редагує.
7. MF: DiagnosticsDialog це private всередині PermissionWizardUi.kt. Стан служби й сповіщень MF читає сам. Останні 50 рядків LocalLog, формат без залежності від локалі й часового поясу, тест на порожній лог.
8. ME: виправляти гілки !canWriteSettings і putInt=false/виняток у cycleBrightness/toggleRotation (не reject): відкрити writeSettingsIntent, запасний ACTION_DISPLAY_SETTINGS, FLAG_ACTIVITY_NEW_TASK + resolveActivity; тост лише якщо нічого не відкрилось. Успішний шлях не змінювати.
9. MG: match повертає кандидата з пріоритетом uk->en->ru->наявні (zh лишити); обирається один найкращий; повторне сканування можливе, але не більше ОДНОГО натискання; калібрування не повторювати. Негативні тести: «очистить кэш», «закрыть», кілька кандидатів.
10. Застосунок лише українською: тексти в res/values/, values-en не створювати.
11. M-D: insets у DockService не змінювати.

## Правки після повторної перевірки (найвищий пріоритет)
- Пункти PLAN, що суперечать правкам, не виконувати. Паралельні модулі працюють в окремих git worktree, зливає їх конвеєр.
- MC може змінювати M08Controller.kt, MainActivity.kt, DockTileService.kt, strings_m08.xml. M08Models.kt не змінювати.
- MA: банер лише коли SDK_INT>=36 && facts.advancedProtection == true; QUERY_ADVANCED_PROTECTION_MODE додає в маніфест MA.
- MF не залежить від MC: стан служби з M08Controller.isAccessibilityEnabled/isEnabled, сповіщення з NotificationManager.areNotificationsEnabled().
- MG: match(text): Match? з пріоритетом uk->en->ru->наявні; isClearButtonDescription лишити обгорткою; сканувати всі вузли (до MAX_SCANNED_NODES) і клікати лише єдиного найкращого; за рівного пріоритету чи сумніву не клікати; нормалізувати тире й пробіли; поодинокі «Очистить»/«Закрыть» не клікати (негативні тести).

## MH: підтримка з Android 10 (рішення власника 30.12, скасовує minSdk 33 у цьому брифі, PLAN і TZ)
Робиться ОСТАННІМ. minSdk = 29, targetSdk 36. На Android 13+ поведінка не змінюється.
- Усі виклики вище API 29 під SDK_INT або через androidx-compat: currentWindowMetrics і WindowInsets.Type (30), VibratorManager (31, нижче Vibrator), requestAddTileService (33, нижче інструкція як додати плитку вручну), POST_NOTIFICATIONS (33, нижче вважати наданим і не показувати крок), registerReceiver з RECEIVER_NOT_EXPORTED (ContextCompat, щоб приймач не став відкритим на 29-32).
- Це не повний список: пройти lint NewApi (0 помилок, без @SuppressLint замість перевірки) і переглянути ресурси, маніфест, теми, залежності.
- Функція, яка на старій версії не працює, не показується (кожен пункт меню працює або його немає); записати в docs/modules/MH.md таблицю функція/версія.
- Чисті тести на розгалуження за версією. README і OWNER_CHECKLIST: мінімум Android 10, живої перевірки на 10-12 не було.

## Чернетки
Якщо є гілка draft/<МОДУЛЬ> (git log master..draft/<МОДУЛЬ>), почни з неї: переглянь `git diff master...draft/<МОДУЛЬ>` і перенеси придатне. Вона писалась без збірки й без коду попередніх модулів: перевіряй кожен рядок.
