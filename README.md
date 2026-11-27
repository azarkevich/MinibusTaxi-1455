# MinibusTaxi-1455

Расписание маршрутки **Чертяж — Великий Лес** (Минск / Боровляны) с поиском
ближайшей остановки и таймером до следующего рейса.

## Как открыть

1. Android Studio → **File → Open** → выберите папку `MinibusTaxi-1455`.
2. Дождитесь **Gradle Sync** (скачает зависимости, несколько минут).
3. Запустите на устройстве или эмуляторе (API 26+).

Из консоли:

```bash
./gradlew assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # юнит-тесты

python tools/publish_schedule.py   # firebase/hosting/: version.json + schedule.json
firebase deploy --only hosting     # залить расписание (нужен firebase-tools)
```

`local.properties` уже указывает на установленный Android SDK. JDK — тот,
что идёт с Android Studio (JBR 21).

## Что внутри

```
app/src/main/java/by/azarkevich/minibustaxi/chertyazh/
  MainActivity.kt          единственная Activity, дальше всё на Compose
  ChertyazhApp.kt          Application: инициализация аналитики
  Analytics.kt             обёртка Firebase Analytics (no-op без google-services.json)
  MainViewModel.kt         расписание (с обновлением из Firebase) + координаты
  LocationTracker.kt       геопозиция через LocationManager (без Play Services)
  data/ScheduleModels.kt   модели: остановка, направление, рейс
  data/ScheduleRepository.kt  выбор: встроенное расписание или скачанное
  data/ScheduleStore.kt    assets-копия и кеш в filesDir, атомарная запись
  data/ScheduleUpdater.kt  проверка version.json → скачивание schedule.json
  data/ScheduleManifest.kt разбор version.json с Firebase Hosting
  domain/ScheduleLogic.kt  чистые функции: ближайшая остановка, следующее отправление
  domain/ScheduleUpdateLogic.kt  версии, sha256, адреса файлов — чистая логика
  domain/CardPause.kt      пометки «карта не работает» — с сбросом на новый день
  data/SettingsStore.kt    настройки в SharedPreferences
  ui/                      Compose: главный экран, остановка, настройки,
                           «о приложении», тема
app/src/main/assets/schedule.json   данные расписания (50 КБ)
app/src/test/              JUnit-тесты логики и разбора JSON
firebase.json              конфиг Firebase Hosting (public = firebase/hosting)
tools/publish_schedule.py  сборка файлов для Hosting
```

## Данные

`data/schedule.json` — единственный источник правды: 41 остановка с координатами,
30 рейсов в двух направлениях, время прохождения каждой остановки. Оттуда файл
копируется в `app/src/main/assets/` (эту копию читает приложение).

Схема (сокращённо):

```json
{
  "schemaVersion": 1,
  "revision": 1,
  "stops": { "st-moskovskaya": { "id": "...", "name": "...", "lat": 53.928, "lon": 27.628,
                                  "osm": "node/12532814183", "osmRef": null } },
  "directions": [{
    "id": "chertyazh-to-velikiy-les",
    "name": "Чертяж → Великий Лес",
    "stops": [ { "id": "...", "name": "...", "lat": 0, "lon": 0 } ],
    "trips": [ { "id": "1-0650", "variant": "1",
                 "times": ["06:50", "06:54"] } ]
  }]
}
```

`trips[].times` идёт параллельно `stops[]` — время на остановке берётся по
индексу. Координаты у остановки в направлении могут отличаться от общего
справочника: это разные стороны дороги.

Данные восстанавливаются из фотографий расписания (`data/source/*.jpg`)
скриптом `tools/build_schedule.py`, координаты — `tools/geocode_stops.py`
(OpenStreetMap). После перегенерации файл автоматически копируется в
`app/src/main/assets/`.

## Обновление расписания из Firebase

Расписание можно обновлять без выпуска новой версии в Play. На Firebase Hosting
лежат два файла (`firebase.json` указывает на каталог `firebase/hosting/`):

- `version.json` — «маленький» манифест: версия, дата, sha256;
- `schedule.json` — само расписание, байт в байт как `data/schedule.json`.

При запуске приложение за несколько сотен байт проверяет `version.json`
(условный запрос: если файл не менялся, Hosting вернёт `304` без тела).
Большой файл скачивается, **только если версия в манифесте больше** уже
установленной. Скачанное сверяется по sha256, разбирается парсером и только
потом атомарно заменяет кеш в `filesDir`. Недоступная сеть или битый ответ
ничего не ломают: остаётся прежняя копия — встроенная из assets или прошлая
сетевая. Назад не откатываемся: если версия на сервере меньше, файл не
скачивается.

Как выпустить новое расписание:

1. Повысить `REVISION` в `tools/build_schedule.py` (или `revision` в
   `data/schedule.json` вручную).
2. `python tools/build_schedule.py` — пересобрать JSON и копию в assets.
3. `python tools/publish_schedule.py` — собрать `firebase/hosting/`
   (каталог генерируется и в git не попадает).
4. `firebase deploy --only hosting`.

Адрес хостинга задаётся в `local.properties` (файл в git не лежит):

```properties
scheduleBaseUrl=https://<project-id>.web.app
```

Без этой строки, как в свежем клоне, обновление по сети выключено — приложение
работает на встроенном расписании.

## Firebase и аналитика

Firebase подключается, только когда в `app/` лежит `google-services.json`
(Firebase Console → Project settings → Your apps; пакет приложения —
`by.azarkevich.minibustaxi.chertyazh`). Файл не секретный, его можно держать
в репозитории. Без файла проект собирается и запускается, просто `Analytics.kt`
ничего не отправляет.

Что собирается:

- `screen_view` — home / stop / settings / about;
- `stop_opened` — какую остановку открыли;
- `favorite_toggle`, `card_working_toggle`, `show_terminal_toggle`;
- `schedule_source` (bundled / cached), `schedule_updated`,
  `schedule_update_failed`, `schedule_check` (up_to_date / disabled) — откуда
  взялось расписание и чем закончилась проверка при запуске.

Аналитика Firebase требует Google Play services: на устройствах без них
(например, Huawei) статистика не отправляется, но само приложение работает.
Для публикации в Play с аналитикой понадобятся «Безопасность данных»
(Data safety) и политика конфиденциальности.

Версия Firebase BOM (33.7.0) подобрана под Kotlin 2.0.21: более новые BOM
тянут `play-services-measurement`, скомпилированный Kotlin 2.4, метаданные
которого текущий компилятор не читает.

## Если остановка стоит не там

Интерактивный редактор координат:

```bash
python tools/coord_editor.py        # откроет http://127.0.0.1:8765/
```

Каждая остановка — перетаскиваемый маркер; после отпускания координата сразу
пишется в `tools/stop_overrides.json`. Остановки соединены линией в порядке
следования (сплошная синяя — туда, пунктирная оранжевая — обратно), линия
тянется за маркером; галочка «Номера остановок» подписывает место остановки
в маршруте. Правки накладываются поверх данных OSM при следующей сборке
расписания:

```bash
python tools/build_schedule.py      # пересобирает data/schedule.json и копирует в assets
```

У исправленных вручную точек в JSON нет поля `osm` (координата больше не
совпадает с OSM-нодой) и стоит `"source": "manual"`.

## Главный экран

Ближайшая остановка по GPS, фильтр по названию и список остановок. Звёздочка
рядом с остановкой добавляет её в **избранное**: избранные идут отдельным
блоком над общим списком (и остаются в нём тоже). Фильтр действует на оба
списка, «ё» и регистр не важны. Отсчёт до рейса пишется в минутах («10 мин»),
от часа — в часах («1 ч 25 мин»).

## Меню приложения

Кнопка **⋮** в шапке главного экрана открывает «Настройки» и «О приложении».

- **Показывать конечный пункт** — по умолчанию выключено. Для последней
  остановки направления показывается только приезд, а не отправление, поэтому
  такие рейсы скрыты. Включите, если они всё-таки нужны.
- **Карты** — номера машин из шапки таблицы (1 и 3). Если машина сошла
  с линии, выключите её: рейсы останутся в расписании, но время будет
  зачёркнуто. Пометка сбрасывается на следующий день сама или переключением
  обратно.

## Что дальше

- Дни действия: в исходных фото будь то будни или выходные не указано —
  `meta.days` пуст, нужно уточнить у перевозчика.
- Живые данные: у 16 остановок известен официальный код (`osmRef`) — можно
  попробовать подключить онлайн-прибытие.

## Лицензия данных

Координаты и названия остановок — © OpenStreetMap contributors, ODbL 1.0.
Указание авторства обязательно, если будете публиковать приложение.
