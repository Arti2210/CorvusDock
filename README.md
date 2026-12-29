# CorvusDock

Плаваюча кнопка навігації для Android: тап — Назад, утримання й відпустити — Домів,
утримання й потягнути вбік — Недавні, перетягування — перемістити кнопку.

## Зібрати

Потрібні JDK 21 і Android SDK (змінна `ANDROID_HOME`).

```bash
export ANDROID_HOME=/opt/android-sdk
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

Release збирається з підписом із файлу, на який указує змінна
`CORVUSDOCK_KEYSTORE_PROPERTIES` (поля `storeFile`, `storePassword`, `keyAlias`,
`keyPassword`). Без неї `packageRelease` завершується помилкою.

## Встановити

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Якщо APK встановлено не з магазину і служба доступності сіра, відкрийте сторінку
застосунку й увімкніть «Дозволити обмежені налаштування» (⋮ у правому верхньому куті).

## Увімкнути

1. Відкрийте CorvusDock.
2. Натисніть «Увімкнути службу доступності».
3. У списку служб доступності виберіть «CorvusDock — кнопка навігації» й увімкніть її.
4. Поверніться в застосунок — статус має стати «Служба доступності: увімкнена».

Після цього праворуч на екрані з'явиться кружечок із пером.
