---
title: Отличия GeonicalSystem от официального NextGIS Mobile
type: reference
last_verified: 2026-12-13
related_code:
  - maplib/src/main/java/com/nextgis/maplib/util/CollectorCatalog.java
  - app/build.gradle
  - app/src/main
  - app/src/lisa
  - app/src/belka
  - maplib
  - maplibui
---

# Отличия от официального NextGIS Mobile

## Закреплённые версии библиотек от 25 декабря 2026 года

После [слияния изменений приложения](https://github.com/GeonicalSys/nextgis-mobile-custom/pull/113)
приложение ссылается на коммиты слияния трёх библиотек в их основных ветках.

| Библиотека | Проверенный коммит | Коммит слияния |
| --- | --- | --- |
| [easypicker](https://github.com/GeonicalSys/easypicker/pull/10) | `7a80631990f9` | `e3afecee7eb4` |
| [maplib](https://github.com/GeonicalSys/android_maplib/pull/76) | `35a981b134d0` | `f3b57c7dbbd0` |
| [maplibui](https://github.com/GeonicalSys/android_maplibui/pull/58) | `c741865e00dc` | `c68efb5516d5` |

У каждой пары совпадают деревья Git. Смена ссылок сохранила код и ресурсы всех трёх библиотек.

## Полная диагностика

ЛИСА и БЕЛКА поддерживают ручную запись воспроизведения проблемы без ADB. Она изначально выключена, ограничена получасом и независима от подробного GPS-журнала. Можно сохранить ZIP, а в рабочей сборке отправить его с событием GlitchTip. См. [инструкцию](../guides/bug-reports-user-guide.md).

## Вход в NextGIS ID

На экране входа поля называются «Логин» и «Пароль». В поле «Логин» можно
ввести имя пользователя или адрес почты. Для обоих вариантов доступно
автозаполнение имени пользователя.

## Реестр EasyPicker от 22 ноября 2026 года

В первом пакете Android закрепил коммит `26304eac18b7c487d29741a5f7c7552778494c63`. В нём уточнены области
применения записей EasyPicker и привязка манифеста к исходникам библиотеки.
Между прежним закреплением `66a3607ce20b` и новым изменены 16 файлов
реестра и отчётов. [Изменения библиотеки в PR №8](https://github.com/GeonicalSys/easypicker/pull/8).

В пакете из 246 записей Android закрепляет коммит слияния `74d0963d8b90bcdf80070b9f01ed453680fdc153`.
От закрепления `26304eac18b7` до этого коммита изменены пять файлов реестра и отчёта.
Уточнены три записи манифеста и обновлено доказательство его проекции.
[Изменения библиотеки в PR №9](https://github.com/GeonicalSys/easypicker/pull/9).

## История полевых слоёв и первый запуск — подготовка 3.1.2.35/229

26.11.2026 в форке ЛИСА/Белка подготовлены изменения отправки полевых правок.
LisaHistoryFields проверяет свежую metadata исходного PostGIS ресурса ЛИСЫ и
исключает только подтверждённые служебные поля истории из отправляемых данных.
Совместимы прежний локальный набор из четырёх полей и новый из семи; SQLite
история, бизнес-значения и обычные numeric NULL-to-zero правила сохраняются.

Создания прежней версии 226 без квитанции остаются для явной сверки. Ограниченный
поиск совпадений помогает выбрать существующий серверный объект, но сходство
или отсутствие совпадений не определяет идентичность автоматически.
При явной привязке к проверенному объекту локальные поля, геометрия и фотографии
сохраняются, отдельная CHANGED identity удерживает их для UPDATE; локальная
коллизия server ID останавливает привязку без автоматического объединения.

Для явно разрешённого после сверки создания в подтверждённом слое ЛИСЫ NGW >= 5
новый UploadTransactionJournal сохраняет серверную transaction identity до commit.
Снимок SQLite геометрии явно Mercator, подготовка учитывает CRS ресурса и типы полей.
После durable commit_started автоматическое восстановление только читает результат
этой же операции. NotCommitted после внешней записи PostGIS не доказывает её отсутствие.
Положительное сохранённое commit-подтверждение запрещает новое создание;
известный FID используется прежде поиска кандидатов. Прежние неизвестные фото
проверяются отдельно; гарантии автоматической миграции старых исходов не заявляются.

MainApplication передаёт реальный встроенный ZIP с 1436 entries в background worker.
DefaultBasemapInitializer публикует результат только в исходные map/layer при
LAYER_FILL lease, сохраняя скрытый нижний OSM, URL и имеющиеся tiles.
Native cold-start oracle проверяет настоящий ресурс и heartbeat main без preseed.

Это ограниченное описание исходников подготовленного 229, а не результат живого
NGW, телефона, Full или публикации. Текущая 229 emulator-only приёмка ещё ожидается;
прошлые неуспешные попытки сохраняются. Подробные границы находятся в
[архитектуре синхронизации](../architecture/ngw-sync-and-storage.md) и
[пользовательской инструкции](../guides/project-synchronization-user-guide.md).

## Фоновое восстановление до открытия карты — 2026-11-14

Fork-only stationary область recovery-cold-sync добавляет пять native-сценариев:
ранний guard до Application.onCreate/первой модели, parent/thread-scope isolation,
удержанная копия без pull/push, один отправитель и сверка позднего ACK.
Runner снимает ранний probe только для явно выбранного нового класса; остальные
fixtures сохраняют startup barrier и прежний emulator-only admission.
На T40 Plus Android11 пройдены пять сценариев и два существующих controls
SQLite-marker/memory-dialog: recovery-cold-native-03/result.json, 7/7 PASS.

Все account/project/SQLite/archive/photo/form sidecar данные синтетические,
HTTP только loopback, без открытия Activity и смены системных radio/font/display.
Production поведение, форматы, submodule pins и upstream этим шагом не меняются.
Это адресная приёмка текущего guard, без заявления Full, live NGW или выпуска.
Маршрут и границы — [автотесты](../runbooks/automated-tests.md).

## Программная графика эмулятора и реальные касания — 2026-11-11

MOB-03 добавляет developer profile WHPX/system GuestAngle/CPU Lavapipe, проверку
фактически загруженной GLES library и независимые прежние shader/pixel expectations.
Приложение и MapLibre продолжают использовать OpenGL ES; production implementation,
данные, версии и submodule pins этой доработкой не меняются.

Real-window regression больше не хранит координаты X до PNG: первый GPS callback
может изменить высоту статуса и положение панели. Тест воспроизводит этот reflow,
получает свежие transformed bounds перед одним настоящим DOWN/UP и сохраняет
проверки закрытия режима/диалога. Cancel использует тот же путь; прямого
performClick, повторов клика и ослабления layout/pixel ожиданий нет.

Job-owned shutdown и memory-pressure guard ограничивают собственные процессы SDK.
Физическая Full матрица сохранена. Это локальная инфраструктура fork; новое
сравнение upstream/runtime и выпуск APK не заявлены. Уникальная причина прежнего
whole-PC hang не доказана; hardware GPU/performance не сертифицируются.
Команды и границы: [автотесты](../runbooks/automated-tests.md).

## Git tooling: переносы строк — 2026-11-02

MOB-DEV-01 добавляет общий для шести Geonical repositories блок `.gitattributes`:
обычный текст LF, Windows bat/cmd/ps1 — CRLF при checkout/export, ресурсы binary.
App `gradlew.bat` нормализуется отдельным commit (CRLF blob → LF blob), при
checkout остаётся CRLF. Содержимое команд и Android runtime не меняются.
Upstream QuickJS в maplib сохраняет явное `-text -whitespace`; source tripwires
уже нормализуют EOL и не переписываются. После Merge Commit maplib67,
maplibui49 и easypicker6 app90 закрепляет fetched merged pins `7152e3cd`,
`69cccf20`, `d4405ab4`; trees библиотек равны проверенным task tips.
Официальные ветки/upstream не меняются, APK не публикуется.

Подготовка3.1.2.31/225 меняет только production app/maplib version metadata
и собирает уже слитые ниже отличия. Повторная проверка Gradle diff подтвердила
прежние sourceSets, identities и зависимости. Новая функция или отличие от
upstream этим version-only шагом не добавляются; статус device/Full и выпуска
ведётся в [карточке подготовки](mobile-release-3.1.2.31-2026-11-01.md).

Последующий native validation исправляет отдельно ожидания verification suite:
current SQLite source ID вместо прежнего GeoJSON path и structural stack refresh
вместо перестройки карты на sensor tick. Измерение warning text исключает только
конечные wrap-boundary пробелы Android Layout, сохраняя полный текст и действия.
Затем воспроизведён выход кнопки сообщения памяти за тесное окно. Follow-up
использует существующий bounded message layout напоминаний и для этого диалога:
полные действия остаются в окне, длинное сообщение прокручивается. Частота
update/sync reminders, данные и renderer не меняются. A56 component matrix
прошла; зелёный Full и опубликованный выпуск пока не заявлены, pixel FAIL открыты.

## Вложения: terminal404 и публикация кеша — 2026-11-01

Адресно проверен официальный `nextgis/easypicker` на
[9d783d368b408b59f6ac5931291c948595925739](https://github.com/nextgis/easypicker/blob/9d783d368b408b59f6ac5931291c948595925739/easypicker/src/main/java/com/keenfin/easypicker/DownloadPhotoIntentService.java):
именованный service возвращает404 без terminal callback из handler и пишет
поток прямо под конечным именем. Fork fix завершает404 с исходным статусом
и публикует собственный staging после200/close через atomic move без copy
fallback. Старый final и соседние файлы сохраняются при failure.

Сравнение ограничено этим source file; это не whole official App/runtime
comparison. Семь owning-library JVM-регрессий дают7 RED→7 GREEN; они не
проверяют устройство/GUI/сервер. Исправление пока принадлежит library delivery,
а App adoption требует её merge и отдельного gitlink update. Legacy corrupt
cache и полная integrity/silent-truncated200 проверка не добавлены.

## Отдельный prefetch reader NGFP — 2026-10-30

Current own fork добавляет ForPrefetch для двух внутренних callers; прежний public
reader и destructive consumers E66 целиком сохранены. Typed nested/orientation walk
и normalized dedup не меняют defaults/metadata/delete policy. Это адресная fork-доработка
MOB-02, не новый upstream comparison/merge/выпуск. Actual12GREEN2.149с/Gradle49с и
Belka Java/Kotlin0/41с относятся к own-live UI. Failed classifier/prelaunch sequence
NOT_PASS; post-readback exact100/Java JAR и exit7 repair не retroactive gate PASS.
Старые suites не запускались. App committed UI E66/F61 и UI39/142/19 не перепривязаны;
library Merge Commit до App pointer, отдельная runtime/device приёмка. Recipe/scope:
android-20261030-ngfp-lookup-prefetch-regression.

## Подтверждённый process view recovery journal — 2026-10-30

В текущей task-ветке форка failed ACK не должен попадать в последующую успешную
очередь через изменённый Android cache. Journal сохраняет один принятый typed
cohort семи queue/legacy ключей у точного preferences owner, публикует только true
и переносит весь cohort при следующей обычной записи. Нет нового формата,
compensating writes, resend policy или restart rollback. Карточка android-20261030-sync-journal-confirmation,
существующий MOB-02; это не upstream merge, выпуск или native acceptance.
Library clock63/app F61 delivery gate остаётся отдельным.

## Исключительное владение legacy storage/Reset — 2026-10-29

В существующем fork project coordinator оба legacy Settings входа теперь
получают PROJECT_SWITCH до preferences, default-directory resolution и AsyncTask.
Chooser change listener откладывает path/card, Reset defaults/delete — до
подтверждённого actual path. Worker и UI completion удерживают одного владельца;
ошибка/отмена после retirement перепривязывает только согласованный actual map.
Проверка direct mMap/cached path и rebind атомарны, без factory getMap в predicate.
RESULT_OK request777 означает refresh Activity/drawable, а не move ACK.

Адресная source-доработка MOB-02, карточка android-20261029-storage-move-ownership:
baseline5 FAIL/1 контроль PASS; final21 JVM PASS, LisaDebug/BelkaRelease source
compile PASS и независимый разбор CLEAR. Это отличие текущей task-ветки, без
нового upstream merge, выпуска или device/Related/Full приёмки. Renderer read
drain, file/WAL rollback, durable path/restart и миграции11 отдельных stores
остаются открытыми. Library clock63 и app F61 pin имеют отдельный delivery gate;
полный UI/docs PASS до него не заявлен.

28 октября2026, MOB-04: поверх текущего fork SQLite/native path общий индекс
производного PBF cache убирает повторный scan/regex/sort/stat каталога на каждом
новом тайле; атомарные bytes/identity и прежние budgets сохранены. Shared
cancellable admission2 до IO не даёт каждому отменённому SDK ожиданию создавать
blocking payload, не отбрасывая ещё нужные parent/fade tiles. Это fork-only
обслуживание существующего cache/queue, не новый долговременный кэш, не изменение
SQLite/NGW/Collector schema и не upstream merge. Измерение смартфона/Full не
выполнялось; готовится обычный APK с private profiling выключенным.

Final validation D101:allmaplib750PASS/132classes/0fail/error/skip59s. Actual
dense1403/11.7z complete scene gate10.33–12.27s против13.68–15.65s6039 и
32.45–34.09s843d; late map ROI MAE0 с обоими. Один processcold run/build при
retaineddiskcache, не allstyle/2–3s/Full acceptance. TrackLayer сохранён прежним:
saved/active tracks используют полные GeoJSON snapshots; их RAM не измерена.

## Bounded small-BLOB transport — 2026-10-28

Невыпущенный fork-кандидат после actual6039 BLOB1458ms/3051 originals добавляет
geometry-only32-ID cursor: whole BLOB<=16KiB в explicit1MiB window на API28+;
большие, API26/27 и safely unsupported driver сохраняют полный PFD путь.
Attrs projection не расширяется, bytes/order/types/NULL/epochs/style не меняются.
OrdinaryD101 normalall3/matrixPASS,71focusedPASS; physicalAPI30 cold1403 дал
1350inline+2PFD/1352consumed originals без retained read/window failures.
121/110-feature same9counter BLOB stages83.57→13.28ms и134.11→15.37ms, но
IOqueue/limited snapshots не принимают весь кадр.512KiB small payload не означает
общий RAM budget; native PSS/полный кадр и sharp17→12/new extent — отдельные gates.
Freshcurrent787lateRSS820.42→643.06MiB в однойcab9/D101паре при выросшемGraphics
143.36→210.14MiB, не pooledoldABBA/2GiB acceptance. Это не упрощение карты
и не заявленный результат2–3s. Baseline6039 APK сохранён отдельно.

## Локальные фазы SQLite отрисовки — 2026-10-28

После подтверждённых tablet startup read timings подготовлен source-кандидат
attributes-only cursors по32 прежним eligible IDs с exact CASE order и одним
compiled BLOB statement на visit. Full originals/NULL/types/order/epochs и
phase boundaries сохранены; missing/extra/bad rows не дают partial success.
Это ещё не измеренное ускорение: обязательны sharp17→12 и новая область на
том же планшете, old private843d остаётся отдельным baseline.

### Обновление видимой карты после записи в SQLite — 17 ноября 2026

При подключении потокового источника SQLite форк освобождает полный список геометрий, который мог остаться от прежней загрузки. Перед публикацией результата отрисовщик заново проверяет доступность потокового источника. После фиксации удаления слой уведомляет карту об изменении даже при отсутствии объекта в прежнем пространственном кэше.

Адресный сценарий проверяет фактический кадр после записи и изоляцию совпадающих идентификаторов при переключении проектов. Матрица и результаты описаны в [автотестах](../runbooks/automated-tests.md#адресные-проверки-на-устройствах-17-ноября-2026).

В невыпущенном source добавлен bounded `LISA-SqlitePhase` для ordinary private
build: IO/lock/gate/cache, SQLite BLOB/full decode, style/clip/labels, PBF и Main
dispatch без повторных reads или изменения объектов/геометрии. Typed IDs/counts
не содержат URI, координаты или значения полей; лимиты16 scopes/32 summaries,
10s/слой и явные lost observations. Java provider/SDK return отличается от
native content ready.39 focused JVM tests PASS; полная сцена12.1 на
планшете Collector1403 и эффект нового read-кандидата ещё требуют runtime evidence. Это не release,
не результат проекта787 и не закрытие Full/2GiB gate.

## Память карты без упрощения объектов — MOB-04, 2026-10-28

В source tip ordinary Simple/Field Rule vectors всех шести geometry types
читаются напрямую из SQLite/RTree в полные MVT8192 и штатный
CustomVectorSource13.7.1, без HTTP и общей startup GeoJSON коллекции. Edit
получает один полный DB original; native polygon/anchor роли разделены, source
work отменяется до смены owner/style/view. Форматы DB/Collector/project JSON
сохранены. Реальная скорость, Full и2GiB приёмка ещё открыты; APK не опубликован.

Текущая доработка fork отделяет полный rich Java снимок редактора от компактного
`NativeFeaturePayload`, передаваемого SDK. Геометрия/bbox/IDs/unknowns и нужные
paint/label/zoom свойства сохраняются; константы native layout не дублируются
в каждом объекте. Polygon label points создаются только для непустого текста
и несут нужные label поля, line fallback query сохраняет свои inputs.
Штриховки используют меньший bitmap только при полном попиксельном совпадении
повторяемого мотива исходной512×512ARGB решётки. Исходные данные и стиль не
переписываются; новые LOD, отбор ID или отключение слоёв не вводятся.

Cache economy учитывает текущую свободную системную/Java память и OS low-memory,
в том числе занятое устройство8GiB. Used/native/RSS и номинальный low-RAM класс
сами по себе не включают предупреждение/замедление; RSS хранится как диагностика.
SDK cache trim, local MVT coarse-prefetch off, два normal builder/один constrained
и private complete-PBF disk cache32/128MiB снижают лишнюю работу. App предупреждает
один раз за процесс с ручным повторным статусом. Это не hard native cap,
не файл подкачки и не eviction внутреннего GeoJSONVT index. Явный503 никогда
не маскируется неполным200; восстановление SDK после возвращения RAM ещё
требует native приёмки.

Квалифицированная выборка787 отнесла673MiB/74,2% из907MiB retained allocations
к GeoJSONVT index, включая≥564MiB property maps; около128MiB — растровые данные.
Эти числа не разлагают весь RSS. Плато само по себе не доказывает утечку,
точный триггер223→224 неизвестен. Unit/build и текущая native приёмка различаются;
нового Full PASS или выпуска здесь нет.28 октября адресно fetched official
master: app `6113485be698606240b9bc7f0740a18ecc084aaa`, maplib
`014247eea4a424e828c24d9e52e45fefed362f8d`, maplibui
`ed4dac77d51746509a2b59f3cc6b99151b841967`. В прочитанных tracked main-source
деревьях этих revisions нет CustomVectorSource entry point. Это адресная
source-сверка нового пути, не доказательство отсутствия всех аналогичных
оптимизаций official и не upstream merge. [Контракт](../architecture/map-performance.md), карточки
[cache economy](../../maplib/update-reports/entries/maplib-20261027-render-memory-budget.md),
[payload](../../maplib/update-reports/entries/maplib-20261028-native-geojson-payload.md),
[мотивы](../../maplib/update-reports/entries/maplib-20261027-pattern-exact-motif.md).

## Разбор зависаний и завершений 224 — 2026-10-27

MOB-02: fork пропускает пустые editor hit-tests и буферизует чтение GeometryRTree,
а явный ZIP export дополняет системной историей без назначения текущей версии
старому процессу. Official app master проверен через API:6113485be698606240b9bc7f0740a18ecc084aaa;
maplib master:014247eea4a424e828c24d9e52e45fefed362f8d.
Эти правки не являются upstream merge или доказанным устранением native crash 224.
[Разбор и приёмка](mobile-crash-224-2026-10-27.md).

## Native verification после Full14 — 2026-10-27

Только AndroidTest: Home/Back lifecycle наблюдается через main-thread Stage,
Orbit fixture согласует app/native camera, а Cancel layout ждёт реальный dismiss
и подтверждает один DOWN/UP. Системный window driver повторно измеряет цель
только после UID-rejected DOWN до доставки; принятый жест не повторяется.
Production поведение и254 метода не меняются.
Full11 PASS и три неуспешных runs Full14 учитываются отдельно; новая финальная
приёмка обязательна. [Разбор](mobile-release-fixes-2026-10-26.md).

## Offline local MVT и целые слова API30 — 2026-10-26

После удаления HTTP renderer GISApplication следует фактической SDK сети;
сохранённые NetworkUtil/WorkManager guards обслуживают прежние операции.
WrappingLabel подбирает размер слова по измеренным advances,
чтобы Android11 hinting не разрывал слово после пропорционального расчёта.
Сверены official heads через GitHub API: app
`6113485be698606240b9bc7f0740a18ecc084aaa`, maplibui
`ed4dac77d51746509a2b59f3cc6b99151b841967`, maplib
`014247eea4a424e828c24d9e52e45fefed362f8d`. Official GISApplication инициализирует
MapLibre без setConnected override; нового полного upstream merge не выполняли.
Контракты: [карта](../architecture/map-rendering.md),
[крупный интерфейс](../architecture/ui-accessibility.md).

Доставка library части: PR60/44 слиты remote Merge Commits61a0a602/c3253726,
их trees совпадают с исходными heads; consumer закрепляет именно эти merges.
App merge, final-device Full и публикация учитываются отдельно.

## Единый выбор и приоритет полевых линий — 2026-10-25

Форк объединяет видимые треки и SQL-кандидаты всех допустимых типов векторов
в один прокручиваемый список, включая повторный выбор поверх текущего.
«Полевые линейные» с body/labels рисуются над треками и под точками; это не
фильтр hit-test. Official app master 04d57c9fd843db6745c170147d6a2863da807352
и maplib master 014247eea4a424e828c24d9e52e45fefed362f8d повторно проверены
через API, ревизии прежние; named field-line role и TrackMapStyle/queryTrackIds
являются частью fork. [Контракт](../architecture/track-controls.md).

29 октября восстанавливается этот же fork contract для ordinary SQLite
CustomVectorSource: whole groups получают exact current controller alias,
canonical bottom-to-top model relative order независимо от bind/cache arrival
и сохранение cached wrapper/filter identity при order repair. Производители
ресурсов/NGW/Collector и правила выбора объектов не меняются. Новый isolated
`sqlite-priority` проверяет actual sources/passes/labels/pixels/SQL и hide/Undo;
первый native run выявил реальную ошибку порядка; после canonical traversal fix
focused case1/1 PASS на T40/API30 (`priority-related-t40-02`), затем весь класс
10 distinct методов PASS (`sqlite-related-t40-03/result.json`), final83 JVM
PASS. Nested/recreation ещё не проверены; vendor UID logcat `--uid` unsupported —
diagnostic gap. Это уточнение локального rendering consumer,
не новая проверка official master: база upstream comparison выше датирована
25 октября и в этом документационном шаге повторно не проверялась.

## Недельные напоминания полевому пользователю — 2026-10-25

При запуске форк различает давность успешного полного sync онлайн-проекта,
успешной проверки обновлений и давно известного неустановленного APK до/после
проверенной загрузки. Для локальных проектов sync не проверяется; неизвестная
старая история не получает выдуманную дату успеха. Работа остаётся доступной,
установка требует явного действия. Одна сводная подсказка не повторяется на
каждый retry/поворот; постоянно живой процесс повторяет review при открытии
через сутки. [Контракт](../architecture/maintenance-reminders.md).
Official `nextgis/nextgis_mobile_android` master повторно проверен через API:
`04d57c9fd843db6745c170147d6a2863da807352`, ревизия прежняя; tree не содержит
AppUpdateManager, StartupUpdateCheckScheduler или MaintenanceReminders.
Это политика fork self-hosted updater, без изменения NGW/desktop протокола.

## Отложенный тап при закрытии native карты — 2026-10-25

Host форка отменяет ожидающие SDK gestures перед уничтожением MapView,
чтобы single-tap confirmation не обращался к освобождённому renderer. В Full
падение воспроизвелось с strict mode; адресный повтор линейки и три
пересоздания Activity после тапа прошли после исправления. SDK strict mode
сохранён. Контракт: [отрисовка](../architecture/map-rendering.md).
Official app master повторно проверен: `04d57c9fd843db6745c170147d6a2863da807352`,
без изменения ревизии; lifecycle native MapLibre host относится к форку.

Треки можно переименовывать в списке и выбирать тапом на карте. Нижняя панель
даёт цвет, название, видимость и подтверждённое удаление. Новые треки получают
сохранённый насыщенный цвет; native линия имеет сердцевину 1.4 px с затемнением
73% и свечение исходного оттенка 6.5 px / blur 3 / opacity .83. Настоящие
точечные слои с подписями рисуются над треками и другими данными с сохранением
своего порядка. [Контракт и ограничения](../architecture/track-controls.md).

25 октября для этой настройки повторно проверен official maplib master
`014247eea4a424e828c24d9e52e45fefed362f8d`: ревизия прежняя. Производный цвет
сердцевины относится к нашему TrackMapStyle; решение ours, upstream merge нет.

## Эффективный черновик категории — 2026-10-24

Редактор категории форка открывает независимую эффективную копию с наследованием
параметров «Прочие»; Cancel сохраняет исходный JSON, а Save заменяет только
выбранную категорию. Строка открывает диалог независимо от focusable delete.
В текущем [official RuleFeatureRendererUI 6420930](https://github.com/nextgis/android_maplibui/blob/642093037b135442913cd9dd9bf8b46f8b7aecf9/src/main/java/com/nextgis/maplibui/display/RuleFeatureRendererUI.java)
проверен прямой путь getStyle → setStyle без effective clone в этих entry points.
Это адресная сверка данного владельца; решение ours. Native вход/Cancel/Save
и независимое удаление описаны в [контракте](../architecture/polygon-style-controls.md).

## Штриховки, контуры и живой образец — 2026-10-24

В форке добавлены необязательные pattern_options/outline_options, независимая alpha штриховки и offline native предпросмотр символов в редакторе. [Контракт](../architecture/polygon-style-controls.md). Проверены актуальные official master: maplib 014247eea4a424e828c24d9e52e45fefed362f8d, maplibui 642093037b135442913cd9dd9bf8b46f8b7aecf9, app 04d57c9fd843db6745c170147d6a2863da807352. Прочитанные [SimplePolygonStyle](https://github.com/nextgis/android_maplib/blob/014247eea4a424e828c24d9e52e45fefed362f8d/src/main/java/com/nextgis/maplib/display/SimplePolygonStyle.java) (258 строк) и [StyleFragment](https://github.com/nextgis/android_maplibui/blob/642093037b135442913cd9dd9bf8b46f8b7aecf9/src/main/java/com/nextgis/maplibui/fragment/StyleFragment.java) (575 строк) не содержат этих объектов или live MapView preview. Адресная сверка entry points; решение ours, без upstream merge.

## Точечный стиль «Светлячок» — 2026-10-24

В форке добавлен [отдельный тип точки](../architecture/point-firefly.md): чёткое
ядро и ореол только снаружи, независимые цвета/непрозрачность, общий zoom и
живой образец без отдельной кнопки пресета «Полевые точки». Прежнее размытие других типов сохраняется.
Выбор поддерживается в простом и категорийном редакторе; RGBA children
сохраняют обычные picking, видимость и порядок логического слоя.

Проверен актуальный official master 2026-10-24:
[maplib 014247e](https://github.com/nextgis/android_maplib/blob/014247eea4a424e828c24d9e52e45fefed362f8d/src/main/java/com/nextgis/maplib/display/SimpleMarkerStyle.java)
содержит типы 1–8;
[maplibui 6420930](https://github.com/nextgis/android_maplibui/blob/642093037b135442913cd9dd9bf8b46f8b7aecf9/src/main/res/values/arrays.xml)
содержит их восемь пунктов. Отдельного «Светлячка» в этих исходниках нет.
Решение `ours`; перенос upstream нужно согласовывать вместе с новым типом.

## Копирование в слой и сдвиг/поворот — 2026-10-23

В форке у выбранного объекта есть «Копировать в слой», в том числе из read-only источника; совместимое назначение, его категория и совпадающие атрибуты передаются в новую форму. В редакторе есть режим целого объекта: один палец — сдвиг, два — поворот при неподвижной камере, один Undo на жест. [Контракт](../architecture/feature-copy-transform.md).

2026-10-23 повторно проверены official HEAD: app `04d57c9fd843db6745c170147d6a2863da807352`, maplib `014247eea4a424e828c24d9e52e45fefed362f8d`, maplibui `642093037b135442913cd9dd9bf8b46f8b7aecf9`. В [официальном select_action.xml](https://github.com/nextgis/nextgis_mobile_android/blob/04d57c9fd843db6745c170147d6a2863da807352/app/src/main/res/menu/select_action.xml) отсутствует новая команда копирования; проверенный [MODE_EDIT](https://github.com/nextgis/android_maplibui/blob/642093037b135442913cd9dd9bf8b46f8b7aecf9/src/main/java/com/nextgis/maplibui/overlay/EditLayerOverlay.java) не добавляет режим сдвига/поворота. Это адресная сверка этих entry points, без upstream merge или утверждения об отсутствии аналогов во всех инструментах official.


## Подготовка локального Lisa Release — 2026-10-23

Production версия форка повышена до 3.1.2.30/224 с согласованным maplib
VERSION_NAME; Debug остаётся 3.1.2.23/218. Пользователь запросил только
подписанный Lisa APK, отложив Belka APK и публикацию. LisaOnly ограничивает
локальную version matrix; полный default набор перед публикацией сохранён.
[Матрица закрытия](../history/mobile-release-3.1.2.30-2026-10-23.md).

## Обработка GlitchTip — 2026-10-23

Компас переживает отсутствие сервиса/оборудования вибрации. Штатный no-fix,
acquisition/filter wait и явно распознанный локальный tile backpressure остаются
в локальном журнале. GPS callback-stall warning требует 30 s непрерывного сбоя;
snapshot v3 сохраняет длительность причины и интервалы observer/сна устройства.
OS process_exit metadata дополняет historical ANR/native failures только при
совпадении процесса, типа завершения и времени. Native scope хранит operation/phase.
Отдельный restart fallback форка на API30+ пробует OS trace для SIGNALED:
bounded AUTO parser сохраняет native либо ANR frames с возможной связью с прежним
зависанием (`association=may_precede_exit`), без вывода о причине сигнала/OOM.
Пределы и явные unknown/missing/IO состояния описаны в [контракте](../architecture/error-reporting.md).
Сборка 231 учитывает обычные завершения кэшированных процессов OTHER и LOW_MEMORY
в локальной статистике. При прерванном обмене сохраняется отчёт конкретной попытки.
Падения, ANR и сигналы по-прежнему проходят полный путь диагностики.
CLI подключения и workflow закрытия уже находятся в репозитории:
[runbook](../runbooks/glitchtip-triage.md), [разбор](glitchtip-triage-2026-10-23.md).
API комментариев использует nested data.text; wire shape закреплён regression test.
Source GPS integration tests проверяют настоящий prior callback/status silence
и новый snapshot v3; ordinary acquisition больше не служит fixture сбоя доставки.
Это диагностические улучшения и конкретный NPE fix; точные причины старых ANR
и SIGABRT не объявляются установленными, APK этим PR не публикуется.

## Подготовка обновления в фоне — 2026-10-23

В форке WorkManager проверяет новую версию раз в шесть часов и при запуске,
скачивает APK по Wi-Fi и мобильной сети без роуминга. Смена сети/роуминг/остановка
задачи прерывают HTTP; частичные байты продолжаются с проверкой диапазона и
полного hash. Проверенный APK хранится во внутренней папке приложения.
При открытии, в том числе offline, появляется «Обновление готово» с одной кнопкой
«Установить». После отмены в Android окно возвращается. Установка начинается по нажатию, с сохранением
проверок подлинности и продолжения после Android install permission.
[Контракт](../runbooks/release-apk.md), Related `-Area updater`.
В native-сценарии нажатие «Установить» проверяется после обработки очереди
Android на instrumentation thread; само `performClick()` не означает, что
обработчик установки уже выполнен. Жест «Назад» оставляет окно открытым.
Transfer regression ждёт явного уничтожения Activity до отпускания HTTP-ответа;
первый завершившийся MainActivity не переводится обратно в живое состояние.

Приёмка синхронизации форка ждёт завершения pending стартовой миграции
подложек и workspace operations до создания синтетических проектов, с лимитом
30 секунд. Это подготовка native test fixture; runtime-контракты миграции,
синхронизации и создания проектов сохранены.
Общий verification runner дополнительно ждёт marker за отложенным startup recovery
до создания synthetic очередей. Рабочие данные и production Application сохранены.
Graphics acceptance сектора компаса ждёт retained native geometry после resume,
включая скрытое состояние; прежний радиус 56 dp и допуск 1,5 dp сохранены.

## Настройка сектора точности компаса — 2026-10-17

В форке чекбокс «Показывать сектор точности компаса» в настройках
местоположения управляет заливкой и обоими контурами; по умолчанию выключен.
Выбор сохраняется и применяется при возврате на карту без перезапуска,
включая reload. Расчёт, геометрия и стили сохранены для будущей доработки;
стрелка направления и круг GPS независимы от чекбокса. Official app master
`04d57c9fd843db6745c170147d6a2863da807352` и maplib master
`e553e24db3ad01b3e6304df9e328db1d03dc542d` проверены через GitHub API
2026-10-17; в official MapDrawable нет user-location-heading/UserLocationGeometry.
[Контракт и проверка](../architecture/map-rendering.md).

## GPS recovery episodes — 2026-10-17

Короткая потеря спутникового решения остаётся локальным эпизодом. Длительные,
повторяющиеся и delivery/processing случаи получают классифицированный отчёт,
историю и парное recovery/cancel с UUID. Повторная регистрация того же listener
ограничена устойчивым callback stall при свежих used-in-fix statuses; поток записи
и фильтры сохраняются. Контракт: [GPS pipeline](../architecture/location-pipeline.md).

## Разбор GlitchTip и диагностика contract 3 — 2026-10-17

Fork-owned error reporting дополняет upstream Android: cancellation-safe disk
commit sync recovery journal, independent startup snapshots, native scope identity
и отдельный reporter context для delayed ANR. Общий budget дополнений разделён
для сохранения последних операций и GPS/sync/startup сведений. Это продолжение
существующей политики форка; SDK остаётся 8.37.1. Не подтверждённые по старым
событиям причины native abort/GPS acquisition/ANR не объявляются исправленными.
Добавлены meaningful unit и API 36 regressions, Related bugreports включён в CI.
[Разбор](glitchtip-triage-2026-10-17.md). Учёт длительности работы не добавлен.
Для системного выхода с известным владельцем сохраняется время от отметки
запуска этого процесса до выхода. У восстановленных из системной истории
записей с неизвестным запуском поле отсутствует.

## Централизованная статистика — 2026-10-17

Release форка имеет собственный backup-excluded offline outbox и HTTPS
приёмник Геоникл для устройств, WebGIS accounts, проектов и дат открытий.
Длительность работы не собирается, Debug/verification не отправляют события.
Official app master `04d57c9fd843db6745c170147d6a2863da807352` повторно проверен
через GitHub API 2026-10-17; пакет com.nextgis.mobile.usage и собственный
серверный контракт Геоникл принадлежат форку. [Контракт](../architecture/mobile-usage.md).

## Подпись OSM и уведомление MapLibre — 2026-10-17

Форк скрывает значок и кнопку сведений MapLibre на карте. При включённом
штатном слое OSM показывает короткую ссылку «© OpenStreetMap» над статусом;
при выключенном слое подпись скрыта. BSD 2-Clause MapLibre сохранён в диалоге
«Лицензии». Изменены app layout, MapFragment и AboutActivity; библиотеки,
источники тайлов и лицензии карт не менялись. Проверки крупного интерфейса
учитывают новую строку. [Поведение карты](../architecture/map-rendering.md).

## Порог 3 м для отображения встроенного GPS — 2026-10-15

App ограничивает снизу только отображаемую accuracy встроенного GPS в панели
и круге карты. External input, native NMEA/mock GPS, Network и обработка
координат не меняются. Official app master
`04d57c9fd843db6745c170147d6a2863da807352` проверен через GitHub API
2026-10-15: MapFragment.kt выводит `location.accuracy` непосредственно.
Helper и нижний порог принадлежат app, версии и submodule pointers сохраняются.

## Контакты Геоникл — 2026-10-15

ЛИСА/БЕЛКА используют контакты Геоникл и собственное руководство пользователя
вместо контактов NextGIS; Telegram удалён. Ссылка «Связаться с нами» ведёт
на страницу контактов Геоникл. Точные адреса: app/docs/README.md.
Official app master `04d57c9fd843db6745c170147d6a2863da807352` проверен
через GitHub API 2026-10-15: русские contacts/email_src/web_src/manual_url
по-прежнему относятся к NextGIS, присутствует telegram_src. Изменение только app,
версии и library pins сохраняются.

## Одна подпись квартала в локальных MVT — 2026-10-15

Форк вычисляет одну внутреннюю точку исходного Polygon/MultiPolygon до clipping,
с учётом отверстий и наибольшей пригодной части. Служебная Point запись с ID
исходного объекта хранится в том же `features` source-layer только одного
тайла; полигональные фрагменты остаются без текста. Сохраняются один
VectorSource и прежние FillLayer/LineLayer/SymbolLayer; отдельного объектного
слоя и полной коллекции точек нет. Непредставимая внутри полигона после MVT
округления точка пропускается на данном зуме.
Тайлы, целиком лежащие внутри квартала, передаются отсечению без legacy
boundary-only проверки: заливка и подпись сохраняются при увеличении масштаба.
GitHub API 2026-10-15: official
maplib HEAD `fcddbd2c03574a9c897eb45f30dbfb2befaa5cc4`, файл
Прямой `SqliteVectorTileProvider` — renderer форка; прежний HTTP provider удалён2ноября.

## Восстановление старой истории после перехода на общие треки — 2026-10-15

Мигратор форка читает фактический `layers.db` через DatabaseContext. Первый
rollout искал логическое имя без расширения и мог пропустить сохранённую историю;
исправление повторяет импорт рядом с новыми общими треками. Atomic backup/new
checkpoint читается без изменения источника, lost ACK не дублирует точки,
pending Stop сохраняет remap восстановленного сеанса. Wire format NGW не меняется.
GitHub API 2026-10-15: official app master
`31381f7901d6508f09b223cfb8f557b6a616d282`, maplib
`fcddbd2c03574a9c897eb45f30dbfb2befaa5cc4`, maplibui
`29390d0331b9ef7cebcfadbc59d084c4de1e326c`; дерево official maplib содержит
TrackLayer, но не SharedTrackStore. Эта миграция относится к общему хранилищу форка.

## Быстрая доставка и время полного проекта

В fork сохранённые правки NGW отправляются отдельным LocalChangesWorker сразу
после commit при доступной сети, независимо от расписания полного account sync.
Offline/HTTP ошибки сохраняют очередь, TEMP/NOT_SYNC ждут Save. Время списка
слоёв принадлежит открытому проекту и подтверждается только полной успешной
очередью этого проекта; чужие accounts и быстрые local/track uploads его не пишут.
Это consumer-only изменение, без нового NGW/Collector wire format.

## Безопасная отложенная смена вкладок — 2026-10-17

Приёмка отдельно различает блокировку телефона и ошибку приложения: runner ждёт
ручной разблокировки до UI-тестов. Linux CI освобождает build daemon перед
эмулятором и использует host GLES без Vulkan; assertions и каталог не сокращаются.

Tabs сохраняет запрос страницы до безопасного Resume/attach и отменяет callback
после уничтожения host. Это устраняет найденное телефонным Full падение commit
после onSaveInstanceState; значения/правила формы и выбранная вкладка сохраняются.
Новая native регрессия входит в существующий CascadingFormsTest (Related forms/Full).

## Автоматический background GPS и удержание Network — 2026-10-14

С 2026-10-17 смахивание задачи и подтверждённый двойным Back выход снимают
автоматические GPS lease до нового открытия, а обычное сворачивание сохраняет
фон. Track/Walk продолжают запись независимо от закрытого интерфейса.
Контракт записи закреплён в merged maplib #57 и maplibui #40; app потребляет
их remote Merge Commits. Native Home regression возвращает настоящую задачу
на передний план перед проверкой двойного Back, а не имитирует Resume без фокуса.

Форк запускает отдельный не записывающий location foreground service с открытия
приложения. Настройка `background_gps_enabled` default true; таймер — два часа вне
приложения, независимый от Track/Walk/stakeout. Последняя Network-точка сохраняется
с timestamp, ±accuracy и возрастом, не превращаясь в свежий recording fix.
Долгое восстановление автоматически даёт bounded warning snapshot GNSS/raw/filter/
power в существующую диагностическую очередь. Официальный app master
`04d57c9fd843db6745c170147d6a2863da807352`, maplib
`fcddbd2c03574a9c897eb45f30dbfb2befaa5cc4`, maplibui
`29390d0331b9ef7cebcfadbc59d084c4de1e326c` проверены через GitHub API;
новые app controller/service, shared background lease и recovery policy являются
изменениями форка. App закрепляет fetched Merge Commit maplib #52
`527291e0c426c8f32c06813cd799c81d87c6e542` и maplibui #37
`ac19458c3fffa8d99fc820b4b6a729ae33b48856`. Версии не меняются.


GEO-02, 13.11.2026: действие уведомления выключает только автоматический фон до
нового пользовательского сеанса; постоянная настройка и видимый foreground lease
сохраняются. Старый PendingIntent защищён UUID; смахивание последней задачи
закрывает автоматический сеанс. Track/Walk и выбранный вынос продолжают получать
GPS независимо. SharedStakeoutSession хранит живую копию цели в процессе;
холодный Bundle не перезапускает вынос/звук. UX-06 убирает выбор режима трека
из главного меню, сохраняя его на карте; подтверждаемые очистки перенесены
в общие настройки. REL-04 согласует адресный Discard и управление карандашом
с реальным владельцем слоя. Изменения проверены локально на эмуляторе;
новый APK не опубликован.

Форк добавляет MapRuntimeDiagnostics: независимое наблюдение синхронных touch
queries, bounded atomic snapshot для delayed AppExitInfo, этапы/нагрузка локальных
тайлов и точные queue_full/heap_headroom headers. Sync enqueue передаёт исходную
причину и этап ошибки, сохраняя журнал. Это дополнение к [контракту диагностики](../architecture/error-reporting.md).
GitHub API 2026-10-13: official maplib
`fcddbd2c03574a9c897eb45f30dbfb2befaa5cc4` и official app
`04d57c9fd843db6745c170147d6a2863da807352`
не содержат MapRuntimeDiagnostics и SyncRecoveryJournal соответственно.
App закрепляет fetched Merge Commit maplib #52
`527291e0c426c8f32c06813cd799c81d87c6e542`, включающий #51
`28a4300ae308c6f531c9b8073382f09c1d6ad052` и #50
`6f398acb59d98fdb5a858754404646c3dfe73f4f`. Диагностическое дерево равно
проверенному `f6735d2`; production VERSION_NAME — `3.1.2.29`.
Lisa/Belka Release — `3.1.2.29` / `223`. Debug остаётся `3.1.2.23` / `218`.

Форк поддерживает общую адаптацию к крупным font/display scales: перенос
полных названий и подписей, растущие по тексту кнопки, локальное вписывание
панелей с корректными touch transforms и адаптивный заголовок toolbar.
Native LargeTextLayoutTest проверяет текст и реальные границы в обеих темах,
portrait/landscape и при совместном увеличении шрифта и display size.
GitHub API 2026-10-13: official app
`04d57c9fd843db6745c170147d6a2863da807352`, maplibui
`29390d0331b9ef7cebcfadbc59d084c4de1e326c`;
официальная row_layer.xml сохраняет фиксированную listPreferredItemHeight,
maxLines=2 и ellipsize=end. App закрепляет fetched Merge Commit maplibui #37
`ac19458c3fffa8d99fc820b4b6a729ae33b48856`, включающий #36
`d5313944b9ca776819cfc3a28f99e5a691fe4a09`; дерево равно проверенному `5bab1d9f`.
Контракт форка:
[крупный интерфейс](../architecture/ui-accessibility.md).

Нижняя панель сохраняет две группы: координаты/масштаб и GPS/точность.
Если масштаб не помещается рядом с координатами, он переходит к GPS/точности;
короткие показатели располагаются вместе, когда хватает ширины.
Высота и скорость удалены; пустой footer при повышенном display size не добавляется.
Прозрачные слоты свёрнутого меню создания передают карте тапы и жесты,
несмотря на старую AnimatorProxy-анимацию скрытых кнопок. Native regression
проверяет DOWN/MOVE/UP, видимый плюс и компактную панель при разном DPI.

Native CI форка изолирует восемь loopback-тестов доставки треков новой установкой
Debug/test APK после recorder fixtures. EmulatorNetworkFixture ждёт connected
Wi-Fi, исключая исчезающее mobile-data соединение после переключения radios,
и завершения восстановления Wi-Fi adapter перед следующим тестом.
Это только тестовое окружение; production проверки сети и доставка прежние.

Native матрица обычных стилей и подписей использует host OpenGL; в CI его
предоставляет Mesa llvmpipe под Xvfb. Headless SwiftShader возвращает пустые
glyph/bitmap symbols при корректных настройках. Все 14 styles cases и pixel
assertions сохранены; configured Web GIS vector-tile слои исключены.

Форк безопасно завершает перетаскивание слоёв, если fling или обновление списка
убрали перетаскиваемую строку из видимой части. Cancel сбрасывает hover и ожидание
scroll idle. GitHub API 2026-10-10: official app master
`f11d38f77e4caf1b569526c5f620b2ec513c5f9d` всё ещё разыменовывает
mobileView.getTop() без проверки в touchEventsEnded. Фикс принадлежит app;
submodule pointers и порядок модели/карты прежние.
Список сохраняет состав и порядок строк до уведомления интерфейса о фоновой
вставке или удалении. При перетаскивании приложение перемещает слой
к показанной строке с учётом текущего порядка карты.

При добавлении объекта карандашом, по местоположению и обходом форк предлагает
категорию с символом проектного стиля,
а затем заполняет поле типа и связанные родительские поля формы, включая
legacy пары и декларативные каскады. Выбор сохраняется в черновике геометрии
и в фоновой записи обхода до передачи в форму; прерывание записи его не теряет.
Если одному типу подходят разные родительские классы, список показывает каждый
вариант с подписями родителей. Выбранная цепочка заменяет запомненные значения
предыдущего объекта; после изменения родителя форма штатно очищает потомков.
Подробности: [контракт создания](../architecture/feature-type-creation.md).
Смешанные формы с подписями и обычными списками поддерживаются при подготовке
категорий; стандартные шаблоны точек, линий и площадей покрыты отдельной проверкой.
Длинный список категорий сохраняет видимую кнопку отмены; ошибка подготовки
показывается в его содержимом понятным сообщением.
При повторной проверке official app master f11d38f77e4caf1b569526c5f620b2ec513c5f9d,
maplib b8f3e3e6bf4bad56f8ce910c885ea6af1b898998 и maplibui
d9f5241c0e8a4904b6359bba9fae4a56bd62dd33 актуальны; дерево official maplibui
не содержит ChooseFeatureTypeDialog, FeatureTypeDefaults и cascading controller.

В списке слоёв форка жёлтая точка отмечает несинхронизированные изменения
конкретного слоя. Она обновляется вместе с общей точкой на кнопке sync из одного
фонового снимка outbox; отрисовка строк не читает SQLite. Учитываются также
удаления объектов и изменения вложений. После отправки отметка исчезает.

Этот документ предназначен для разработчиков официального NextGIS Mobile. Он
описывает только действующие продуктовые отличия форка GeonicalSystem: что уже
работает у нас и пока отсутствует в официальной кодовой базе. Это не журнал
версий, не перечень коммитов и не техническая спецификация реализации.

## Основа сравнения

Указатели сабмодулей 8 октября 2026 закреплены на merge-коммитах каталогов
карточек для отчёта: maplib `1fd2b96baa1a1a03d7a01695619cb797054fcc9a`,
maplibui `e7d1bb98d7598c3f5b03e3f985ed55e3a892ace7`, easypicker
`d6327f3de7a6d488a18d1896f8c97c60cd28d2a8`. Это служебные инструкции агентам,
не отличие от официального приложения, поэтому в список ниже не входит.

При закрытии library PRs 8 октября повторно проверены official app master
`f11d38f77e4caf1b569526c5f620b2ec513c5f9d`, maplib master
`b8f3e3e6bf4bad56f8ce910c885ea6af1b898998` и maplibui master
`d9f5241c0e8a4904b6359bba9fae4a56bd62dd33`. Новые library commits относятся
к Transactions/MOB-339; они не импортируются сменой fork submodule pins.
Актуальный official SyncAdapter по-прежнему получает карту через
`MapBase.getInstance()`, а дерево official maplibui не содержит
ConditionalRequiredController, FormFieldLayout или CascadingFormElements.
Это поздняя проверка для закрытия #43/#31/#51; ранние pinned проверки ниже
сохранены с их исходными датами.

Ранее 8 октября 2026 проверены указанные ниже pinned SHA app/maplib/maplibui через
GitHub API. Для диагностики позднее дополнительно проверен новый official app master
`f11d38f77e4caf1b569526c5f620b2ec513c5f9d` (commit 8 октября 07:14 UTC).
Его tree/MainApplication/manifest не содержат описанного ниже механизма доставки.
Recursive tree проверенного official app не содержит
stakeout/azimuth. В собственном инструменте форка обычное live-измерение использует
только location service, без Bluetooth-разрешения; отказ Android корректно
завершает owning session и освобождает GPS/audio, а старый Intent не возобновляет
измерение после process death.

Форк синхронизирует все загруженные проекты по общей настройке, включённой
по умолчанию. Единая очередь работает при ручном и scheduled account запуске,
сохраняет открытую карту и черновик, продолжает работу после ошибки другого
проекта и восстанавливает незавершённые пары после перезапуска. В официальном
maplib HEAD f260631d синхронизация обращается к единственному MapBase.getInstance;
общей настройки в preferences_general официального app HEAD 482f26f3 нет.
Оба файла и три HEAD повторно проверены через GitHub API 7 октября 2026 года.
В разделённых каскадных полях форк использует псевдонимы NGFP metadata
keyname/display_name, затем псевдоним слоя, сохраняя технические keys для записи.

Повторная проверка official app/maplib/maplibui 8 октября 2026 через GitHub API
подтвердила те же HEAD. Форк добавляет «Чёткие поля»: постоянные подписи над
рамкой, контрастные значения, перенос длинных имён, inline-ошибки и закреплённый
Save. V2 `lisa_form_rules.visible` управляет полями и отдельными элементами,
сохраняет скрытый текст/черновик и согласует visibility с required. Official
TextEdit/Combobox/Tabs по прежнему HEAD этих расширений не содержат.

Форк закрепляет вкладки NGFP над вертикальной прокруткой и переключает их
горизонтальным взмахом по содержимому. Независимый `lisa_form_rules` задаёт
универсальную условную обязательность с offline-проверкой, динамическими
маркерами и pin черновика. Официальный maplibui HEAD `90cf6769` повторно проверен
через GitHub API 7 октября: сохраняет прежнее расположение Tabs и ошибку
формирования metadata prefix при автоматическом выборе формы.

Форк дополнительно поддерживает декларативные зависимые списки произвольной
глубины в NGFP: несколько родительских условий, общие таблицы, очистка всех
потомков и восстановление черновика с закреплёнными справочниками. В аудите
сотрудник фильтруется одновременно по подрядчику и должности. Официальный
`DoubleCombobox` по проверенному HEAD по-прежнему содержит только два поля.

При автосохранении черновика форк оставляет календарь открытым в обычной
форме атрибутов и в NGFP. В черновик попадает подтверждённая дата. Календарь
закрывается при подтверждении, отмене или отсоединении поля от окна.

В форке управляемый каскадом сдвоенный элемент отображается двумя отдельными
списками с собственными подписями, полной шириной и отступами. Серверная форма
сохраняет совместимый JSON. Взмах работает над обычными списками, флажками,
короткими комментариями и пустой областью страницы; выделение текста, подпись
и собственная горизонтальная прокрутка сохраняют свои жесты. Официальные три
HEAD повторно проверены через GitHub API при этой доработке 7 октября 2026 года;
они совпали с указанными ниже.

Крупные каскадные справочники сохраняются отдельным проверяемым снимком своего
слоя. Поворот экрана и восстановление черновика используют этот снимок после
обновления формы; размер таблиц не увеличивает состояние экрана сверх лимита
Android. Если снимок недоступен или повреждён, приложение сохраняет выбранные
значения в черновике и блокирует запись. Подробности — в
[контракте каскадных списков](../architecture/cascading-form-lists.md).

Сборка Debug без изменения версии закрепляет удалённые Merge Commits
maplib #42 `b4334744bde553dcdb3391a0621de469e54a921d` и maplibui #30
`5a3db1a1926c4548b722401841a43c79fb350197`. Их деревья совпадают с проверенными
исходниками каскадов, закреплённых вкладок и условной обязательности; предыдущие
исправления индикатора слоя включены. Официальные HEAD повторно сверены
7 октября 2026 года и совпали с указанными ниже; upstream merge не выполнялся.

Подготовленные исходники форка: Lisa/Belka Release `3.1.2.27` / `versionCode` 221; Lisa Debug
`3.1.2.23` / `versionCode` 218. Сверено с официальным приложением `3.2.0` и с
головами официальных repositories, повторно проверенными 7 октября 2026 года: app
`482f26f30abea1468ebfefaa45092d86f921d68b`, maplib
`f260631d4f4c2c7ea4ccaa8c0d28311507e30040`, maplibui
`90cf6769aed0a5aa835b142977b9d31f89270e82`. Проверка выполнена через
GitHub API по pinned SHA, так как configured upstream remote в этом checkout
отсутствует. В частности, учтён
официальный выпуск `3.2.0`
[`7152fa3`](https://github.com/nextgis/nextgis_mobile_android/commit/7152fa3),
в котором объявлена поддержка raster MBTiles:

Базовая OpenGL-интеграция содержит Merge Commit:
maplib PR #20 [`4323cb0`](https://github.com/GeonicalSys/android_maplib/commit/4323cb00bc9d03c3e183afdce6dc1b7012266831)
(содержит #19/#18) и
maplibui PR #12 [`5d48122`](https://github.com/GeonicalSys/android_maplibui/commit/5d48122d236769afb0f37247e0b3aa4c0ff8f604)
(содержит #11). Выпуск `3.1.2.18` дополнительно закрепляет Merge Commit
maplib PR #21 [`761d7a2`](https://github.com/GeonicalSys/android_maplib/commit/761d7a244a6a849cba709de1bfc6f0f1b7b034c4)
и maplibui PR #13 [`223f8b04`](https://github.com/GeonicalSys/android_maplibui/commit/223f8b041d05d9261e3a552128a160cb8ffb4b3c).
Каталог подложек закрепляет Merge Commit maplib PR #22
[`998daff`](https://github.com/GeonicalSys/android_maplib/commit/998daff8a26cebc0abe76603d54eb9932ff2f339)
и maplibui PR #14 [`4052cde3`](https://github.com/GeonicalSys/android_maplibui/commit/4052cde3b1f0c4beef19556aec1a2b533f49b1d9).
Исправления NGRc и raster-ссылок закрепляют Merge Commit maplib PR #23
[`96db542`](https://github.com/GeonicalSys/android_maplib/commit/96db5423c5afd50c2ff887068fe7b84a77acbe76),
сохраняющий #21/#22 и дерево проверенного `a5603fb7`.
Выпуск `3.1.2.19` закрепляет Merge Commit maplib PR #24
[`85dbe67`](https://github.com/GeonicalSys/android_maplib/commit/85dbe677fc62812b268a6f64ae300b1988c4c6d9)
(конус направления), maplibui PR #15
[`cc19ef66`](https://github.com/GeonicalSys/android_maplibui/commit/cc19ef66d2b9bf2c88463c998e5b84659c3dcb67)
(шаринг GPX) и maplib PR #25
[`02a9fa4`](https://github.com/GeonicalSys/android_maplib/commit/02a9fa4af1625948b2b5bfe81317acb91245b122)
(диагностическая версия `3.1.2.19`).
Выпуск `3.1.2.20` закрепляет Merge Commit maplib PR #27
[`b698466`](https://github.com/GeonicalSys/android_maplib/commit/b69846662e5a9d2b9f6e56e053f605c4c5bcfb70)
(внешний NMEA GNSS) и maplibui PR #17
[`c9cea108`](https://github.com/GeonicalSys/android_maplibui/commit/c9cea108131e7e51e2b3270024a5c284ab691019)
(foreground GNSS service).
Выпуск `3.1.2.21` закрепляет Merge Commit maplib PR #29
[`18e7e00`](https://github.com/GeonicalSys/android_maplib/commit/18e7e0090bb3bff627978e5a22456eec39e99647)
(sync timeouts, coalesced track reads, linear field comparison) и maplibui PR #18
[`53f9fc9a`](https://github.com/GeonicalSys/android_maplibui/commit/53f9fc9a37d379f5d0c1935f1aed6ba2c0c0e2e6)
(компактное восстановление NGW selector).
Выпуск `3.1.2.22` закрепляет Merge Commit maplib PR #32
[`ffff44f`](https://github.com/GeonicalSys/android_maplib/commit/ffff44fd69fd792eead95ca58ffea1af8ac73226)
(быстрая безопасная отмена sync, сессионный прогресс) и maplibui PR #20
[`56fd1585`](https://github.com/GeonicalSys/android_maplibui/commit/56fd158583613fe51e1c7c470304ae519a46aeb9)
(зелёный значок видимости и прерывание sync перед сменой проекта и загрузкой слоя).
Выпуск `3.1.2.23` закрепляет Merge Commit maplib PR #33
[`d6fde46`](https://github.com/GeonicalSys/android_maplib/commit/d6fde46d4e774d9101a7577780c3f57a5adec6b3)
(имя и прогресс импорта подложки из файла) и maplibui PR #21
[`5fb72ee8`](https://github.com/GeonicalSys/android_maplibui/commit/5fb72ee8159ec22fb87d3c1dfef09f8d0d96b163)
(список загрузки проекта, перенос длинных имён Веб ГИС и имя NGRc-подложки).
Выпуск `3.1.2.24` закрепляет Merge Commit maplib PR #34
[`5100feb`](https://github.com/GeonicalSys/android_maplib/commit/5100feb6caf89e09629eebbeae6933ddb364c47c)
(диагностическая версия `3.1.2.24`) и maplibui PR #22
[`dffe7079`](https://github.com/GeonicalSys/android_maplibui/commit/dffe70790db66cfbe2c174495f9524d644485ab3)
(запись трека и обхода только location foreground service и явное сообщение,
если запись не стартовала).
Выпуск `3.1.2.25` закрепляет Merge Commit maplib PR #35
[`08df9be`](https://github.com/GeonicalSys/android_maplib/commit/08df9be25ab631c9f057d6aca0fce7bd6636042e)
(диагностическая версия `3.1.2.25`) и maplibui PR #23
[`6dadbd7a`](https://github.com/GeonicalSys/android_maplibui/commit/6dadbd7a91745ba5e21dcbdbb2d71e22308540ec)
(меню во время записи показывает завершение трека, а не «не записывается»).
Выпуск `3.1.2.26` закрепляет Merge Commit maplib PR #36
[`f9ab155`](https://github.com/GeonicalSys/android_maplib/commit/f9ab1550cffb41088fbb4f8970f964b422f533ce)
(диагностическая версия `3.1.2.26`) и maplibui PR #24
[`d79f2e98`](https://github.com/GeonicalSys/android_maplibui/commit/d79f2e98c4afd42967c68920e0a936733f378779)
(кнопка трека, отказ старта без системной геопозиции и аварийный сброс обхода).

- GeonicalSystem fork base — [`f6daceb`](https://github.com/GeonicalSys/nextgis-mobile-custom/commit/f6dacebcfa2aed2cea329e6d16aaff33acee012b);
- NextGIS Mobile — [`e098196`](https://github.com/nextgis/nextgis_mobile_android/commit/e0981966c4a5146372e7880d158a95b75305da63);
- Android MapLib — [`21578af`](https://github.com/nextgis/android_maplib/commit/21578af6bfc54bbb3e064c6772a2d596083716de);
- Android MapLib UI — [`a426e0a`](https://github.com/nextgis/android_maplibui/commit/a426e0acfc8d111982918e04236e2e8f896674de);
- EasyPicker — [`36ba558`](https://github.com/nextgis/easypicker/commit/36ba558ba0d1eaadcb7dc6ba46ab9286d7eedaa1).

Все четыре official HEAD повторно проверены 14 сентября 2026 года через
канонические GitHub repositories. Release tag и feature-коммиты MBTiles
рассматриваются отдельно от приведённых baseline hashes форка.
22 сентября повторно проверены HEAD официального приложения `482f26f` и
`android_maplibui` `8b89a9a` перед изменением foreground-записи и проверки
разрешений; это исправление не меняет перечисленные базовые отличия форка.
Проверка разрешений на входе не включает уведомления: их запрос остаётся
контекстным при включении функции в настройках.

23 сентября повторно сверены official app HEAD `482f26f` и maplibui HEAD
`90cf676`; official map layout не содержит fork-кнопку трека и независимую
панель обхода. В форке все конфигурации карты теперь используют единый layout:
инструменты переносятся в соседние столбцы справа при недостатке высоты,
меню создания имеет отдельную нижнюю строку, а preview обхода получает события
сервиса независимо от панели. Исправление не меняет формат сохранённых сессий.

Для доработки sync/ANR все четыре HEAD повторно сверены через `git ls-remote`
18 сентября 2026 года: hashes выше не изменились. Прочитанные official
`NGWVectorLayer.getConnection` по-прежнему не задаёт timeouts, а
`SelectNGWResourceActivity.onSaveInstanceState` сериализует `Connections` целиком.
В рабочей доработке форка добавлены timeouts и interrupt-checks snapshot,
worker-owned sync state, фоновая badge-проверка SQLite, компактное async restore
NGW selector и ограниченный checkpoint объяснённых пропусков геометрии.
После воспроизведённого Debug ANR добавлены coalesced фоновые snapshots треков
и линейный проход по полям в `Feature.equalsData`; official всё ещё выполняет
вложенные indexed schema scans. GPS callback использует durable recording flag
вместо SQLite. Выпуск `3.1.2.22` включает эти исправления;
[фактические проверки и ограничения](sync-hang-verification.md).

20 сентября 2026 года повторно прочитан официальный
`android_maplib/MapDrawable.updateMapBackground`: светлый режим по-прежнему
использует `bk_tile_light` как повторяемый `background-pattern`. Форк задаёт
для него сплошной `background-color: #FFFFFF`.
Официальный `android_maplib/MPLFeaturesUtils.convertToPointFeatures` на ту же
дату усредняет вершины внешних контуров. Форк выбирает внутреннюю точку
Polygon или одной из частей MultiPolygon с учётом отверстий.
Приложение закрепляет эти правки Merge Commit maplib PR #31 `63063ae`.

Официальный app по-прежнему подключает
`org.maplibre.gl:android-sdk:13.0.2`, то есть Vulkan-default backend MapLibre 13.
Форк `3.1.2.22` явно использует `android-sdk-opengl:13.0.2` в `app`, `maplibui`
и `maplib`, чтобы карта запускалась на устройствах без совместимого Vulkan.

Во время активной синхронизации форк предупреждает перед сменой проекта,
созданием/переименованием/удалением проекта, загрузкой слоя или подложки и
предлагает явно остановить sync. Зависшее чтение закрывается сразу, локальный
tracked apply откатывается общей транзакцией, а уже отправленный server write
завершается до однозначного результата; после освобождения рабочего lease
продолжается выбранное действие. Это сохраняет целостность workspace при плохом
соединении и не оставляет пользователя перед безусловным запретом действия.
Вокруг крутящейся иконки sync форк показывает кольцо без процентов: прогресс
сессии взвешивает слои по известным локальным правкам и текущей фазе
(отправка, скачивание, apply), а не по наивному шагу «слой закончился».
Официальный клиент оставляет только вращение иконки и indeterminate
уведомление.

Сравнение консервативное: если возможность уже есть хотя бы в актуальной ветке
официального компонента, ниже она не считается отличием форка.

Обработка ошибки загрузки дерева NGW дополнительно сверена 15 августа 2026 года:
актуальный official `maplibui` уже использует Activity как контекст диалога.
Форк сохраняет совместимое поведение и дополнительно не открывает диалог после
завершения Activity, поэтому это исправление не включено в список продуктовых
отличий ниже.

Локальные векторные слои и GeoJSON дополнительно сверены 15 августа 2026 года.
Официальный `VectorLayer` уже редактируем по умолчанию, поэтому восстановление
этого значения в форке не считается продуктовым отличием. Официальный
`GeoJSONUtil` по-прежнему сравнивает только несколько точных строк CRS; приём
эквивалентных EPSG URN/OGC URL остаётся расширением форка.
Официальный импорт не использует пакетную SQLite-транзакцию форка, поэтому
исправление порядка PRAGMA для Android 16 является совместимостью внутренней
оптимизации, а не отдельной продуктовой возможностью.
Упрощённого маршрута импорта KML/GPX в актуальном official нет; преобразование
каждой содержащейся координаты в точку локального редактируемого слоя является
новым ограниченным расширением форка.

Управление камерой дополнительно сверено 15 августа 2026 года. В актуальном
official `MapFragment` жест вращения по-прежнему принудительно выключен, а
действие текущего положения сохраняет текущий zoom и не имеет fallback к охвату
слоя. Явное разрешение вращения, сохранение bearing, минимальный zoom `12` и
переход к первому слою являются расширением форка.

Выбор слоя для нового объекта дополнительно сверен 15 августа 2026 года. Актуальный
official master всё ещё пропускает список через `removeHideLayers()` и исключает
`visible=false`; форк считает видимость состоянием отображения, а не правом добавления.

Текущие pointers `maplib`, `maplibui` и `easypicker` дополнительно проверены
12 августа 2026 года после обновления инструкций ИИ-агентов. Эти pointer-
изменения не затрагивают runtime-код, пользовательское поведение или перечень
продуктовых отличий ниже.

## Возможности, которые могут быть полезны upstream

Приложение закрепляет слитые Merge Commits maplib PR #39 `a247a16` и
maplibui PR #27 `57e28a60`: обязательность полей и предупреждение об ограничениях
GPS входят в основные ветки обеих библиотек. Деревья этих merge commits совпадают
с проверенными головами PR; версии приложения и библиотек не изменены.

### Обязательные атрибуты NGW в мобильных формах

Форк сохраняет штатный feature_layer.fields[].required и проверяет его
offline перед Save стандартной/NGFP формы. Заглушка «Нет значения» считается
пустотой, «не применимо» допускается; проверяются неактивные вкладки и зависимые
списки, а незавершённый ввод остаётся в черновике. Флаг и подписи обновляются
без пересоздания локальных объектов.

7 октября 2026 проверены official HEAD: app 482f26f30abea1468ebfefaa45092d86f921d68b,
maplib f260631d4f4c2c7ea4ccaa8c0d28311507e30040, maplibui
90cf6769aed0a5aa835b142977b9d31f89270e82. В official Field, NGWUtil и
ModifyAttributesActivity нет поддержки флага required и этой проверки.
Реализация сохраняет формат NGFP и значение last; детали контракта —
[NGW sync and storage](../architecture/ngw-sync-and-storage.md#обязательность-полей).

### Полный lifecycle MapLibre MapView

**Что это.** `MapFragment` передаёт созданному MapLibre `MapView` полный набор
обязательных callbacks view lifecycle: create/start/resume, pause/stop,
сохранение состояния, low-memory и destroy. При `onDestroyView` старый native
renderer освобождается, а его ссылки удаляются из `MapDrawable`, только если они
ещё указывают на уничтожаемый view. После resume и фактического применения
project style запускается ограниченный continuous-render/presentation burst;
успех требует полного кадра при уже отсутствующем foreground. Если app
sources/layers уже готовы, но MapLibre сохранил opaque loading foreground, host
снимает только этот foreground без тяжёлого full style reload. HyperLog фиксирует
первый кадр, результат recovery либо ошибку загрузки карты. Все API используют
`SurfaceView`: в MapLibre OpenGL 13.0.2 он пересоздаёт EGL context/surface после
`EGL_CONTEXT_LOST`, тогда как TextureView может остаться без нового surface
callback уже после app-side `fully=true`. На Android 8–9 выключен tile prefetch.
Потолок 5/30 FPS и постоянный `CONTINUOUS` на Android 8–9 сняты: они не убирали
чёрный экран и делали карту медленнее. Recovery на всех API — короткий burst,
затем прежний `WHEN_DIRTY`. Отложенное касание после уничтожения view
отбрасывается до обращения к native
MapLibre map. Полный style reload освобождает предыдущий GeoJSON snapshot и
detached style wrappers. Тип renderer и prefetch policy записываются в HyperLog.

**Для чего.** На части устройств, особенно Android 9, после перехода в настройки,
фонового режима, блокировки экрана или Activity recreation Android-интерфейс
оставался виден, но render surface карты становился чёрным. Полная перезагрузка
style не исправляет потерянный surface и дорого стоит для больших проектов;
правильное восстановление выполняется на уровне lifecycle renderer. Выключенный
prefetch на Android 8–9 и раннее освобождение старого style snapshot уменьшают
вероятность исходного `GL_OUT_OF_MEMORY`, но не подменяют восстановление EGL.
Очистка snapshot/style wrappers поставляется через слитый `maplib` PR #16;
app/root pointer закрепляется на его итоговом Merge Commit до Squash Merge
приложения. Защита позднего touch после renderer teardown поставляется связанным
`maplib` PR #18; app PR должен ссылаться на его итоговый Merge Commit перед
слиянием.

В актуальном official `MapFragment` на повторно проверенном 24 августа 2026 года
HEAD вызывает только
`MapView.onCreate(savedInstanceState)` и не передаёт остальные lifecycle callbacks.
Его `setMapLayersLoaded()` остаётся пустым, а layout не включает API-зависимый
`maplibre_renderTextureMode`; post-style render recovery также отсутствует.
Поэтому исправление считается действующим отличием форка и проверяется отдельным
`SMOKE-MAP-SURFACE-LIFECYCLE` с переходами между экранами, background/foreground,
блокировкой и пересозданием Activity.

### Упрощённый полевой скетч полигонов

**Что это.** После выбора слоя точка либо первый узел LineString/Polygon и их
Multi-вариантов сразу появляется точно в экранной проекции актуального центра
камеры; линии и полигоны преобразуют экранные вершины через ту же текущую
MapLibre-проекцию, что и линейка. Нижняя панель не дублирует запуск кнопкой `+`,
а отмена нового скетча после подтверждения возвращает на карту.
Следующие узлы создаются тапами,
а промежуточные — нажатием на маркер середины ребра; тот же midpoint-механизм
доступен линейке. В панелях линий и полигонов нет дополнения касанием и overflow-
кнопки. У полигонов также нет добавления/удаления частей и отверстий; новый
MultiPolygon не может получить вторую часть случайным повторным нажатием.
Перед вставкой выбранная вершина остаётся красной, следующая по порядку вершина
той же линии или кольца показывается увеличенной оранжевой точкой, а сегмент до
неё — толстой оранжевой линией. На конце незамкнутой линии направления нет, а
последняя вершина кольца указывает на первую. В проверенном official maplib HEAD
[`21578af`](https://github.com/nextgis/android_maplib/commit/21578af6bfc54bbb3e064c6772a2d596083716de)
такого указателя направления вставки нет.
Существующие multipart/holed объекты при открытии не упрощаются. Площадь в режиме
линейки подписывается в гектарах. Сохранение одноточечного MultiPolygon не запускает
topology repair и сообщает «Недостаточно точек».

Undo/Redo хранит до 100 снимков с различающимся координатным WKT; повторные
callbacks, включая обновление только CRS, не занимают новый шаг и не требуют
дополнительного нажатия. Переполнение не создаёт пустой шаг. В official
`android_maplibui/master` по-прежнему используются лимит 10,
без удаления одинаковых снимков и с предварительным сдвигом курсора истории.
В режиме линейки форк показывает те же кнопки Undo/Redo и применяет эту историю
к добавлению и переносу измерительных точек; official `RulerOverlay` истории
действий и панели отмены/повтора не имеет. Снимки форка берутся из фактически
отображаемого MapLibre `MeasurmentLine`, поэтому восстановление шага меняет
линию на карте, а не только состояние legacy overlay.

При crash recovery и NGW fill WKT Polygon/MultiPolygon разбирается по уровню
скобок без дублирования внешнего кольца как дырки, обрыва member на первой дырке
или потери следующих частей. Поэтому заливка, части и узлы восстанавливаются
согласованно. Для обычного Polygon самопересечение сообщается отдельно от
недостаточного числа точек. При ошибке полного NGW fill форк дополнительно пишет
в локальный HyperLog слой, remote id, нулевой индекс объекта, класс/сообщение и
ограниченный стек без feature payload. В official master сохранены позиционные
WKT parsers, `printStackTrace()` и общий текст ошибки в fill/save path.
Сохранённая линейка ждёт источников нового стиля и затем восстанавливает точки
и историю. Отмена редактирования очищает состояние модели до готовности карты.

**Дополнение обходом.** Команда доступна уже после первого узла. GPS-вершины
вставляются после выбранного узла и до его прежнего соседа, а live-хвост строится
в той же позиции и до текущего местоположения. В активном обходе правая нижняя
кнопка с иконкой идущего человека завершает запись через штатный Save/Stop path;
кнопки настроек местоположения в этой панели больше нет.

**Кнопка и честное состояние трека.** Под линейкой находится отдельная кнопка
с иконкой человека, которая только запускает или останавливает трек. Цвет и
подпись различают ожидание запуска, подтверждённую запись и ошибку; прежнее
мгновенное «Не пишется» при нормальном старте не показывается. При выключенной
системной геопозиции Start требует включить её и не создаёт ложное намерение
записи.

**Звуковой контроль фоновой записи.** Для трека и обхода по умолчанию включён
короткий контрольный сигнал: он звучит только при скрытом UI/выключенном экране,
по фиксированному расписанию каждые 10 секунд, пока отдельная health-подписка
получает свежие пригодные координаты. Библиотечная реализация, слитая в актуальные
`maplib`/`maplibui`, использует порог перемещения 0 м и позволяет отличить
неподвижное устройство от прекращения доставки; health-фиксы сами не добавляются
в геометрию. Явная ошибка записи получает отдельный сигнал не чаще раза в минуту.
Звук идёт через системный alarm stream, поэтому минимальная громкость уведомлений
его не глушит. При нулевой/выключенной громкости будильника используется короткая
вибрация, а для ошибки записи — двойная; DND приложение не обходит. Прекращение
ожидаемых подтверждений сообщает пользователю, что координаты перестали доходить
либо recorder больше не работает. В проверенном official
app/maplibui такого общего fresh-location heartbeat для track/walk нет.
При отзыве location permission активный или sticky-restarted recorder не пытается
запустить запрещённый Android location-FGS: `SecurityException` перехватывается,
трек сохраняет durable intent, а обход — crash draft. После возврата разрешения
запись может продолжиться штатным recovery path без цикла падений.

**Форма без промежуточного сохранения.** После появления геометрии у точки,
линии или полигона кнопка формы активна и выполняет тот же validation/repair и
handoff, что «Сохранить». Это сокращает один обязательный шаг и не создаёт две
формы при быстром повторном нажатии. После успешной записи нового либо
существующего объекта — через форму атрибутов или прямую кнопку «Сохранить» —
форк полностью завершает edit session, снимает выделение feature и возвращает
обычные панели карты вместо промежуточной панели действий выбранного объекта.

### Явное вращение карты и восстановление камеры без GPS

**Что это.** Отдельная кнопка рядом с текущим местоположением разрешает либо
запрещает двухпальцевое вращение. По умолчанию вращение запрещено; наклон и
встроенный MapLibre compass не включаются. Состояние и bearing сохраняются, а
запрет вращения плавно возвращает север вверх. При включённом режиме pinch и
rotate распознаются параллельно с порогом поворота `0.5°`, поэтому быстрое
одновременное касание двумя пальцами не требует паузы или постановки пальцев по
очереди и при этом сохраняет масштабирование.

**Для чего.** Обычный пользователь не поворачивает карту случайно, а полевой
пользователь может осознанно ориентировать её по ходу участка. Кнопка текущего
положения остаётся аварийным возвратом: она всегда ставит север вверх, при zoom
ниже `12` поднимает его до `12`, но не уменьшает более крупный zoom. Камера
вообще не опускается ниже `7.5`. Без текущей
координаты приложение открывает охват первого слоя с валидным конечным
`GeoEnvelope`, центрируется по середине охвата и выставляет zoom `12` независимо
от его размера. Если проект пуст, сохраняется обычное сообщение об отсутствии
местоположения.

**Связь с выносом.** Компасный режим стрелки остаётся независимым от камеры и
сравнивает магнитный азимут с магнитным heading телефона. Если компаса нет,
экранная стрелка вычитает bearing карты из истинного курса, поэтому не врёт
после разрешённого поворота; числовой магнитный азимут доступен в отдельном измерении.

### Локальный GeoJSON с распространёнными именами WGS 84

**Что это.** Импорт локального GeoJSON принимает не только `EPSG:4326`, но и
обычные записи из GIS-инструментов: `urn:ogc:def:crs:EPSG::4326`, URN с версией,
OGC definition URL и `CRS84`. Те же формы для EPSG:3857 проходят существующий
путь Web Mercator; другие системы координат по-прежнему отклоняются.

**Для чего.** Экспортированный из QGIS файл в WGS 84 не требует ручного удаления
или переписывания корректного блока `crs` перед загрузкой в приложение.

GeoJSON без явного `crs` трактуется как WGS 84 по стандартному поведению. После
импорта локальный слой, как и созданный вручную в приложении, доступен для
добавления и изменения объектов.

### Создание объекта в выключенном слое

**Что это.** В выборе слоя для точки, линии, полигона или создания обходом показываются
все редактируемые слои подходящего типа независимо от текущей видимости. Если выбранный
слой был выключен, приложение включает его, сохраняет состояние и только затем запускает
редактор.

**Для чего.** Скрытый для очистки карты рабочий слой не нужно заранее искать и вручную
включать в панели слоёв; новый объект сразу отображается в своём целевом слое.

### Цвет включённого слоя в списке карты

В панели слоёв значок видимого слоя окрашен зелёным. Для выключенного слоя
сохраняются прежние значок и цвет текущей темы. Это помогает быстро отличать
слои, которые сейчас отображаются на карте. В официальном `maplibui` на 20
сентября 2026 года значок включённого слоя использует исходный цвет темы.

### Упрощённый импорт координат KML и GPX

**Что это.** Приложение принимает локальные `.kml` и `.gpx` как WGS 84. Каждый
tuple KML `coordinates`, а также каждый GPX `wpt`, `rtept` и `trkpt` становится
самостоятельной точкой одного редактируемого слоя в исходном порядке. В поля
попадают порядковый номер, тип источника и, при наличии, название, время и высота.

**Для чего.** Полевые координаты из навигаторов и простых обменных файлов можно
быстро загрузить без предварительной конвертации в GeoJSON.

**Ограничение.** Это намеренно не полноценный KML/GPX importer: линии, полигоны,
маршруты, треки и стили не восстанавливаются, KMZ и `gx:Track` не поддерживаются.
Повторная замыкающая координата полигона остаётся отдельной точкой, потому что
контракт требует сохранить каждую координату файла.

### Collector как набор отдельных проектов

**Что это.** Ресурс Collector импортируется как целый рабочий проект, а не как
разовая подборка отдельных слоёв. Проект хранит связь с серверным ресурсом,
собственную карту, локальные слои, выбранный район и состояние последней сверки.

**Для чего.** Полевой сотрудник может работать с несколькими заданиями или
территориями на одном устройстве. Данные разных проектов не смешиваются, а
обновление состава одного проекта не затрагивает остальные карты пользователя.

**Как используется.** В пункте «Загрузить проект» версии 230 показываются
доступные этому подключению проекты из разных папок Веб ГИС. Путь и ID
помогают отличить совпадающие имена. Выберите строку и нажмите «Загрузить».
Остаётся доступным ручной выбор проекта в дереве NGW. Длинные имена
слоёв и групп переносятся, а не обрезаются. Приложение создаёт для него отдельное рабочее
пространство и загружает входящие в проект vector layers. Если элементом
проекта является уже штатно поддерживаемый QGIS vector/raster style, он
добавляется как авторизованный растровый тайловый слой и остаётся read-only.
Vector и style элементы сохраняют общий порядок проекта. Другие style resource
classes этим отличием не добавляются. Быстрый список переключения показывает
только пользовательские имена в отдельных крупных строках с radio: нажатие
выбирает проект, «Открыть» рядом с «Отмена» открывает его. Account, project id,
district, состояние фоновой работы и защитные действия перенесены в
«Настройки → Проект».

В том же разделе можно создать пустой локальный проект, переименовать проект на
устройстве и удалить его локальную копию. Последнее не удаляет resource в Web GIS
или Android account, создаёт backup несинхронизированных NGW-слоёв и переключает
приложение на другой workspace; при удалении последнего создаётся пустой local
fallback. Успешное удаление не пытается открыть fallback-карту из фонового
потока и потому не сопровождается ложным сообщением об ошибке.

На чистой установке ещё до первого открытия карты автоматически создаётся и
выбирается «Локальный проект». Поэтому ручные слои не остаются в отдельной
безымянной карте и после загрузки Collector-проекта к ним можно вернуться через
обычный список проектов. При первом обновлении существующей установки прежняя
штатная standalone-карта безопасно копируется в этот workspace вместе со
слоями и историей треков; уже выбранный корректный проект при этом не
переключается.

Все проекты установки используют одну историю треков: список, карта, GPX,
цвет/видимость и отправка читают общую базу. Старые проектные истории и очереди
переносятся с сохранением исходников; удаление проекта сохраняет треки. Переключение
во время записи остаётся запрещённым. Проверки стилей обычных векторов используют
synthetic SQL/GeoJSON и native pixels; configured local-vector-tiles исключены.
Регрессия GPS-создания синхронизирует native камеру с сохранённой моделью:
750 ms legacy redraw больше не возвращает прежний центр после формы/пересоздания.

14 октября official maplib проверен GitHub API на master
[`fcddbd2`](https://github.com/nextgis/android_maplib/commit/fcddbd2c03574a9c897eb45f30dbfb2befaa5cc4):
TrackLayer читает mMap.getDatabase; application-owned shared store там отсутствует.
Канонические контракты: [треки](../architecture/shared-tracks.md),
[стили и подписи](../architecture/classic-style-verification.md).

Перед началом приложение убеждается, что сервер отдал описание проекта целиком.
Если один из ресурсов не прочитан, импорт отменяется, а не создаёт внешне
успешный, но неполный проект. Уже известные слои определяются по серверному id,
поэтому два разных слоя с одинаковым названием не мешают друг другу. Реестр
проектов записывается с резервной копией и при повреждении может быть восстановлен
по сохранившимся рабочим пространствам.

Если в текущем проекте ещё идёт синхронизация или загрузка данных, подготовка
нового Collector workspace не начинается и не добавляет проект в реестр.
Вместо общей однострочной ошибки приложение показывает модальное окно с просьбой
дождаться завершения операции. Отдельный экран выбора ресурса и встроенный
диалог используют один результат `BUSY`, поэтому не расходятся по поведению.

При следующей сверке приложение сравнивает текущий серверный состав с локальным.
Оно добавляет новые управляемые слои, обновляет существующие и обрабатывает
удалённые с сервера. Слои, которые пользователь добавил вручную, помечаются
отдельно и не удаляются вместе с серверной композицией.

Сверка защищена от повторного импорта по стабильной паре `account + remote_id`.
Если у физически существующего слоя потерялась только project-origin metadata,
она восстанавливается на месте. Неоднозначная identity блокирует применение
состава и записывает диагностику, а HTTP 404 managed-слоя не превращает его
молча в несинхронизируемый локальный слой.

Каждое изолированное рабочее пространство получает стандартную подложку
OpenStreetMap/Mapnik. Она не входит в серверную композицию, остаётся последней
строкой списка слоёв (нижний слой карты) и не исчезает при повторной загрузке
проекта. «Мои треки» при этом остаётся первой строкой списка.

**Фильтр по району (district).** В official NextGIS Mobile такого механизма нет:
при импорте Collector project на устройство обычно попадают все объекты каждого
слоя. В форке проект может быть привязан к одному району — тогда на телефон
загружается и синхронизируется только подмножество данных.

*Настройка на сервере.* Администратор задаёт на ресурсе `collector_project` в NGW
метаданные `resmeta.items.district` — латинское значение района (например,
`vologda` или `olonec`). Это не геометрический фильтр на карте, а **именованный
ключ**. Поле `district` у объектов — список имён через запятую с пробелом
(`karel_west, olonec`), как пишет `technical.district_names_for_geom`. Ключ
проекта должен **входить в этот список**, а не совпадать со всей строкой.
Чек-лист: [collector-project-setup.md](../runbooks/collector-project-setup.md).

*Что хранится локально.* При импорте значение попадает в:

- `CollectorProjectMetadata.district` и `LayerGroup.collector_district` (в
  `map.ngm` workspace);
- реестр проектов `collector_projects_registry.json`; district виден только в
  разделе «Настройки → Проект», а не в быстром списке переключения.

*Когда и как применяется.* Перед первой загрузкой слоя и при каждой синхронизации
`NGWVectorLayer.applyDistrictFilterFromProjectGroup()` вызывает
`DistrictFilterUtil.resolveDistrictFilter()`. Фильтр включается **только если
выполнены все условия**:

| Условие | Если не выполнено |
|---------|-------------------|
| у проекта задан непустой `district` в resmeta | слой грузится целиком |
| слой — vector или PostGIS | фильтр не применяется (lookup, raster и т.д.) |
| в схеме слоя есть атрибут `district` | слой грузится целиком, в лог пишется причина |

При успехе к запросу NGW Feature API добавляется параметр вида
`fld_district__like=%olonec%` (URL-encoded, в SQL LIKE экранируются `\`, `%`
и `_`, поэтому `karel_west` не читается как шаблон с одним произвольным
символом). И первичный импорт (`createFromNGW`), и последующий pull
(`getChangesFromServer`) используют этот `serverWhere`. Объект с
`district=karel_west, olonec` попадает в проект `olonec`; объект только с
`karel_west` — нет. Если одно имя района — подстрока другого (`karel` vs
`karel_west`), короткий ключ может захватить и длинный.

*Поведение синхронизации.* Для отфильтрованного слоя принудительно
`tracked = false`: инкрементальный режим по timestamp отключается, каждая сверка
идёт как выборка по `fld_district__like=…`, а не как полный слепок всех объектов
слоя. Это согласовано с тем, что на устройстве физически нет объектов других
районов. Слои с исходящей синхронизацией подхватывают новый `serverWhere` на
следующем pull. Слои `SYNC_NONE` (кварталы, выдела, ЛВПЦ) feature-sync не ведут:
при каждой синхронизации сравнивается отфильтрованное число объектов, и при
расхождении (если на сервере не 0) слой пересобирается snapshot. Смена фильтра
с равенства на LIKE на уже импортированном `SYNC_NONE` слое не требует ручного
переимпорта — достаточно следующего sync.

*Пример для полевой команды.* На Web GIS один Collector project «Лесничества»
содержит слой «Кварталы» по всей области. Для бригады Олонецкого района в
resmeta проекта указано `district=olonec`. После импорта на планшете в слое
остаются кварталы, у которых в `district` есть токен `olonec`, в том числе
пограничные `karel_west, olonec`; объекты только соседнего района не
скачиваются и не занимают память. Слой без поля `district` в схеме по-прежнему
загрузится полностью — фильтр к нему не применяется.

*Ограничения.* Значение district задаётся на уровне **проекта**, не отдельного
слоя; смена `resmeta` на сервере требует, чтобы composition sync обновил
метаданные проекта (district хранится в snapshot при сверке). Фильтр не заменяет
`server_where` из Description слоя — district добавляется поверх механизма
Collector project. Ручной NGW-слой в том же workspace district проекта не
наследует автоматически, если не лежит внутри той же `LayerGroup` с
`collector_district`.

Длительный первый импорт рассчитан на перезапуск процесса: приложение запоминает
состав незавершённой партии, после запуска проверяет локальные таблицы и повторно
загружает только недостающие. Обычное обновление APK не требует заново создавать
проект или скачивать уже готовые слои.

### Защита локальных данных при изменениях на сервере

**Что это.** Дополнительный защитный этап перед операциями, которые могут
пересоздать локальную таблицу или удалить управляемый слой. Синхронизация
проверяет не только новые поля, но и поля, удалённые или изменённые на сервере.

**Для чего.** Обычное автоматическое пересоздание слоя при изменении схемы может
уничтожить ещё не отправленные полевые данные. В форке такая операция не должна
произойти незаметно и без возможности восстановления.

**Как работает.** Перед изменением локального слоя приложение сначала пытается
отправить допустимые локальные правки, затем создаёт полную резервную копию слоя
и только после этого применяет новую схему или серверное удаление. Новая версия
слоя сначала полностью загружается в отдельное локальное хранилище; рабочая
старая версия удаляется лишь после успешной подготовки замены. Если отправка
или обязательный backup не удались, локальный слой остаётся без разрушительных
изменений. Сохранённые копии можно выгрузить из приложения для восстановления,
анализа или передачи разработчику, а после проверки — удалить через интерфейс.
Обычное получение серверных метаданных вложений не считается разрушением и не
создаёт ZIP: сами файлы могут оставаться только в NGW, а их online metadata
сохраняется в SQLite. Любой backup копирует эту metadata-таблицу, но добавляет в ZIP
только файлы, физически имеющиеся на мобильном устройстве. Он никогда не докачивает
server-only вложения. Полное удаление feature и реальные изменения его геометрии/атрибутов
по-прежнему проходят fail-closed backup gate.

### Управляемая сервером конфигурация слоя

**Что это.** Администратор Web GIS может задать для NGW-слоя не только данные на
сервере, но и то, как этот слой будет выглядеть и вести себя в мобильном
приложении. Настройки хранятся в поле **Description** ресурса слоя в NextGIS Web
в виде JSON. При импорте и при каждой синхронизации приложение скачивает этот
текст, сравнивает с уже применённой версией и при необходимости обновляет
локальный слой.

В официальном NextGIS Mobile описание ресурса почти не участвует в повседневной
работе: стиль и форму пользователь обычно настраивает на устройстве вручную, и
эти правки живут только локально. В форке серверный JSON — **источник правды** для
управляемых слоёв: изменил администратор описание на Web GIS — после синхронизации
полевая команда увидит новое оформление, новые поля формы или другие правила
без переустановки приложения.

**Для чего.** Централизованное управление полевой картой и формами ввода:

- единый стиль объектов для всей команды;
- согласованные подписи полей и видимость атрибутов;
- включение или отключение редактирования и синхронизации данных с сервера;
- ускоренный режим отрисовки для тяжёлых read-only слоёв.

Полевому сотруднику не нужно знать про JSON и Description: он просто открывает
проект, а приложение само подтягивает актуальные настройки в фоне.

**Что именно можно задать на сервере.** Конфигурация в Description — это
«паспорт» слоя для мобильного клиента. Типичные параметры:

| Область | Что задаёт администратор | Что меняется на устройстве |
|--------|--------------------------|----------------------------|
| Отображение | цвета, толщина, rule-based стили, прозрачность, min/max zoom, видимость | вид объектов на карте |
| Схема данных | список полей, типы, псевдонимы (alias) | структура локальной таблицы и подписи в форме |
| Идентификация | `feature_label_field` | одинаковое имя объекта в списке совпадений, верхней панели и таблице атрибутов |
| Редактирование | `is_editable`; для project-managed слоя — галочка `editable` элемента Collector | можно ли создавать и менять объекты |
| Синхронизация | `sync_type`, направление, фильтр `server_where` | загрузка и отправка данных |
| Производительность | `mobile_render_mode` | обычная отрисовка или ускоренный режим для больших read-only полигонов и простых точек |

`feature_label_field` не связан с подписью объекта непосредственно на карте:
карточка и identify используют его, а MapLibre-рендерер продолжает читать поле
подписи из `renderer_properties.style.value`. Пользовательский выбор в
«Настройки слоя → Поля» записывается в `config.json`; старое локальное значение
`layer_label` поддерживается как совместимый fallback и автоматически
переносится в JSON после первого успешного открытия слоя.

**Форма ввода — отдельно от Description.** Макет карточки объекта (какие поля
показать, в каком порядке, с какими виджетами) хранится не в Description, а в
дочернем NGW-ресурсе FormBuilder. Приложение скачивает пакет формы (NGFP),
проверяет его целостность и подключает к слою. Поэтому администратор может
обновить форму на сервере — и после синхронизации полевой сотрудник увидит новую
карточку, даже если геометрии объектов не менялись.

**Конфигурация и данные — разные потоки.** Это ключевое отличие форка. Слой
может быть настроен как «только для просмотра»: синхронизация объектов отключена
(`SYNC_NONE`) или у пользователя нет права `data.write` на сервере. В таком
слое приложение **не** начнёт самовольно загружать или отправлять геометрии, но
**продолжит** получать обновления оформления, полей и формы из Description.
Так можно держать на устройстве справочный или фоновый слой с актуальным
стилем, не рискуя перезаписать локальные данные.

**Как это работает по шагам.**

1. **Первый импорт.** Пользователь добавляет NGW-слой или Collector-проект.
   Приложение скачивает объекты, читает Description, применяет стиль и правила,
   подключает форму и запоминает контрольную сумму (MD5) применённого текста.
2. **Обычная синхронизация.** При очередной сверке с сервером приложение снова
   читает Description. Если текст не изменился — ничего не делает. Если изменился —
   сравнивает старую и новую версии.
3. **«Мягкое» обновление.** Если поменялись только «косметические» вещи — стиль,
   название слоя, видимость, zoom-диапазон, прозрачность, добавились новые поля
   или псевдонимы, флаги редактирования и синхронизации — обновление применяется
   на месте, без повторной загрузки всех объектов. Карта перерисовывается, форма
   подстраивается под новую схему.
4. **«Жёсткое» обновление.** Если изменился тип геометрии или тип существующего
   поля, локальную таблицу нельзя безопасно подправить «на лету». Приложение
   сначала создаёт полную резервную копию слоя; если backup не удался — слой
   остаётся нетронутым. При успешном backup слой пересоздаётся и заново
   загружается с сервера уже с новой схемой.
5. **Обновление формы.** Скачанный пакет формы проверяется по контрольной сумме
   до и после распаковки. Установка идёт как атомарная замена файлов: при сбое
   в середине процесса восстанавливается прежняя рабочая форма.

**Collector-проекты.** Для слоёв, входящих в импортированный Collector project,
конфигурация проверяется ещё и при сверке состава проекта: добавились ли новые
слои, изменился ли порядок, обновилась ли форма или Description. Если сервер
отдал неполный снимок проекта (обрыв сети, не все ресурсы прочитаны), такой
снимок **не применяется** — локальный проект остаётся в прежнем согласованном
состоянии. Слои, которые пользователь добавил вручную, помечаются отдельно и не
удаляются при обновлении серверной композиции.

Для project-managed слоя решение о редактировании берётся из галочки элемента
Collector и исходящего направления синхронизации. Значение `is_editable` из
Description не перекрывает это решение; для обычного или вручную
импортированного слоя оно, как и право `data.write`, остаётся обязательным.
Та же политика (`isEditingAllowed`) управляет карандашом на панели выбора и
кнопкой формы атрибутов в окне идентификации объекта.

Форк дополнительно не трактует начальное событие выбора на вкладке
«Синхронизация» как изменение пользователя. Для project-managed слоя выбор
направления остаётся доступным по Collector editable policy даже при generic
`is_editable=false`; это сохраняет двусторонний режим при простом просмотре
свойств и позволяет восстановить его после случайного server-only состояния
без повторной загрузки слоя.

**Что видит пользователь на практике.**

- После синхронизации на карте может измениться цвет, толщина линий или набор
  подписей — без переустановки APK.
- В карточке объекта могут появиться новые поля или другие подписи атрибутов.
- При крупном изменении схемы приложение предупредит о резервной копии и
  перезагрузке слоя; локальные данные при этом не теряются безвозвратно, пока
  backup успешен.
- Read-only слой продолжает «подтягивать» стиль с сервера, хотя объекты в него
  не синхронизируются.

**Ограничения, важные для администратора.**

- Удалённые на сервере поля автоматически не исчезают из локальной таблицы —
  меняется только то, что явно описано в новом конфиге.
- Расширенные ключи MapLibre (см. раздел ниже) доставляются через Description
  только там, где их поддерживает мобильный рендерер форка.
- Локальные правки стиля на устройстве для управляемого слоя могут быть
  перезаписаны при следующей синхронизации, если администратор изменил Description
  на сервере.

### Расширенная стилизация MapLibre

**Что это.** Расширенный редактор оформления точек, линий, полигонов, правил и
подписей. Он опирается на paint/layout-свойства MapLibre (`CircleLayer`,
`LineLayer`, `FillLayer`, `SymbolLayer`) и сериализует их в JSON конфигурации
слоя. В официальном NextGIS Mobile 3.1.2 базовый редактор уже умеет простой
рендерер (цвет, толщина, несколько форм маркера, сплошная/штриховая линия,
контур) и rule-based стили по значению поля, но не выводит в UI большую часть
параметров MapLibre. Форк добавляет эти параметры в `StyleFragment` и применяет
их через `MPLFeaturesUtils` / `*LayerFactory` с горячей перезагрузкой style.

**Для чего.** Полевую карту можно приблизить к принятой в организации
картографии: различать категории объектов не только цветом, делать подписи
читаемыми на сложной подложке и управлять плотностью отображения на разных
масштабах — без экспорта стиля в QGIS и без отдельного APK.

**Базовый уровень (есть и в official).** Простой рендерер: цвет заливки и
обводки, толщина, прозрачность слоя, min/max zoom слоя. Точки — круг, ромб,
крест, треугольник, квадрат. Линии — сплошная, штриховая, с контуром. Подписи
— одно поле атрибута или фиксированный текст, цвет и размер. Rule-based
рендерер — стиль на каждое значение выбранного поля.

**Что добавляет форк — точки.** Помимо встроенных фигур MapLibre доступны
PNG-маркеры из `MarkerIconRegistry` (встроенные и пользовательские): размер,
поворот, смещение по X/Y, якорь (9 позиций), `icon-allow-overlap` и
`icon-ignore-placement`. Пользовательские PNG грузятся из
`app/src/main/assets/marker_icons/*.png`. Для полевых точек «ПГС» используется
`pgs.png` с жёлтым самосвалом. Карта рисует белый круг с синей обводкой, список
типов показывает PNG с прозрачным фоном. Для круговых маркеров доступны отдельная
прозрачность заливки и обводки, `circle-blur` (пресеты 0–3) и масштабирование радиуса по zoom с
пользовательскими остановками (`interpolate` на `circle-radius` / `icon-size`).

**Что добавляет форк — линии.** Типы: сплошная, штриховая, с контуром, штрих с
контуром. Штрих — пресеты (короткий, длинный, точка-тире, точки) или
произвольный `line-dasharray`. Окончание (`line-cap`: round/butt/square), стык
(`line-join`: round/miter/bevel) и `line-miter-limit` при прямом стыке.
Дополнительно: `line-offset`, `line-gap-width`, множитель ширины контура,
`line-blur`, отдельная прозрачность линии и контура, масштабирование толщины по
zoom. В rule-based режиме для разных значений поля создаются отдельные dash-
подслои.

**Что добавляет форк — полигоны.** Включение/выключение заливки, отдельная
прозрачность заливки и контура. Штриховые заливки через `fill-pattern`:
штриховка, крест, точки, кирпич, лес, болото; также имя пользовательского
растрового шаблона. Смещение заливки (`fill-translate` по X/Y). Масштабирование
толщины контура по zoom.

**Что добавляет форк — подписи.** Помимо одного поля — шаблон `${поле}` из
нескольких атрибутов (`LabelTemplate`). Текст: размер, цвет, прозрачность,
`text-halo-color` / `text-halo-width` / `text-halo-blur`, шрифт (`text-font`),
выравнивание (`text-justify`), регистр (`text-transform`: none/uppercase/
lowercase), межбуквенный интервал, высота строки, максимальная ширина переноса.
Для точек — `text-anchor`. Управление коллизиями: `text-allow-overlap`,
`text-optional`, `text-padding`, `text-keep-upright`, `text-max-angle`. Для
линий — повтор подписи вдоль геометрии (`symbol-placement: line` vs
`line-center`, `symbol-spacing`) и режим «горизонтально» vs «вдоль линии»
(`text-rotation-alignment`). Собственный диапазон видимости подписи
(`label_min_zoom` / `label_max_zoom`), независимый от zoom слоя: в простом
рендерере — через `minzoom`/`maxzoom` SymbolLayer; в «По правилу» — через
per-feature props и data-driven `text-opacity` (разные категории могут иметь
разные диапазоны). Масштабирование размера текста по zoom с пользовательскими
остановками; по умолчанию — плавная кривая 0.35×…2.2× между zoom 6 и 22.

**Что добавляет форк — rule-based стили.** Режим «По правилу» сохранён, но для
каждого значения поля и для **«Стиль для прочих (по умолчанию)»** открывается
полный редактор со всеми расширенными параметрами выше, а не урезанный набор.
«Прочие» — fallback для несовпавших значений, источник слойных MapLibre-дефолтов
(zoom-stops, scale-with-zoom, opacity подписей, clamp SymbolLayer) и merge для
type-default полей категории (зум подписей, stops, флаги scale, opacity=255,
шаблон/поле, иконка, dash array и т.п.). Кривая zoom-stops на слое одна
(ordinary GeoJSON категории могут иметь свои кривые: общий top-level interpolate
с объединением breakpoints выбирает per-feature multiplier); explicit scale=false
и explicit cleared curve сохраняются. Configured tile renderer не расширяется.
Сопоставление значений можно делать без учёта регистра (`key_ignore_case`).
При рендеринге расширенные свойства (включая `labelminzoom`/`labelmaxzoom`)
записываются в GeoJSON feature props и участвуют в per-feature стилизации
MapLibre.

**Как используется.** В настройках векторного слоя (`VectorLayerSettingsActivity`)
пользователь выбирает простой или rule-based рендерер, затем открывает диалог
стиля (`StyleFragment`). Для полигонов, линий и точек показываются отдельные
вкладки геометрии, подписей, прозрачности и (при необходимости) масштабирования
по zoom. Изменения сериализуются в JSON слоя и применяются через
`MapDrawable.reloadVectorLayerStyleToMaplibre` без полного перезапуска приложения.
Серверная конфигурация слоя (см. раздел выше) может доставлять те же ключи на
устройство; контрольная сумма предотвращает лишние пересборки style.

### Большие слои, загрузка и порядок на карте

**Что это.** Набор доработок производительности и согласованности карты: дисковый
render cache для векторных слоёв, опциональный режим локальных vector tiles для
тяжёлых read-only полигонов и простых точечных слоёв, пакетная загрузка слоёв с отложенной перезагрузкой
карты, явный контракт порядка `LayerGroup` ↔ MapLibre style, верхний overlay
курсора местоположения и политика `immutable_local` для распакованных `.ngrc`-
подложек. В official NextGIS Mobile классический путь всегда читает все объекты
слоя из SQLite, строит Java `FeatureCollection` и отдаёт её в `GeoJsonSource`;
пакетный импорт часто требует перезапуска, а порядок слоёв после hot-add может
расходиться между списком и картой.

**Для чего.** Сократить время повторного открытия карты и стоимость отрисовки
десятков тысяч полигонов, не ломая редактирование и identify. Выборка линий
идёт по пересечению с допуском тапа (±20dp), а не по прямоугольнику экстента
объекта (буквы «Г» больше не выбираются тапом в пустом углу bbox). Одновременно —
чтобы добавление растра, `.ngrc` или пакета NGW-слоёв во время работы давало
предсказуемый результат без перезапуска приложения.

#### Render cache (`VectorLayerRenderCache`)

Классический путь при cold start: `MapDrawable.loadLayersToMaplibreMap()` на
worker-потоке для каждого видимого `VectorLayer` читает все строки SQLite,
конвертирует геометрию в GeoJSON `Feature`, применяет стиль (включая rule-based
и подписи) и кладёт результат в `GeoJsonSource`. На слоях с десятками тысяч
объектов это доминирует во времени запуска.

Render cache хранит подготовленную геометрию на диске в
`<cacheDir>/maplibre_vector_render/v2/<layerId>/`:

| Файл | Назначение |
|------|------------|
| `features-geom.geojson` | geometry-only shells (schema 3) |
| `features-styled.geojson` | полный набор для опционального native URI |
| `meta.json` | schema, `geomGeneration`, `styleFp`, `featureCount` |

**Попадание в cache (hit).** При открытии карты `tryLoadFeatures()` читает
`features-geom.geojson`, затем в памяти вызывает
`MPLFeaturesUtils.refreshMaplibreStyleOnFeatures()` — стиль накладывается поверх
геометрии без повторного полного скана SQLite. Смена только стиля
(`invalidateOnStyleChange`) не сбрасывает geometry cache; меняется лишь
`features-styled.geojson`.

Hot style refresh не изменяет `Feature` из live `sourceFeaturesHashMap` на
worker-потоке. Он загружает независимый geometry snapshot из render cache,
применяет props в общей последовательной vector-reload очереди и публикует
готовый список на main thread; cache miss переводит операцию в полный data
reload. Так Gson `LinkedTreeMap` одного MapLibre feature не записывается
одновременно из двух потоков.

**Промах (miss) и запись.** Если cache отсутствует, устарел или `geomGeneration`
в `meta.json` не совпадает с `KEY_PREF_GEOM_CACHE_GENERATION` слоя — данные
снова читаются из БД, после чего `save()` атомарно пишет tmp-файлы и meta.
Любое изменение данных (`invalidateOnDataChange`) инкрементирует
`geomGeneration` и удаляет каталог cache.

**Ограничения.** Cache hit всё ещё парсит GeoJSON в Java и для rule-style /
шаблонов подписей может дочитывать атрибуты из SQLite. Экспериментальный путь
`USE_MAPLIBRE_NATIVE_GEOJSON_URI` (передача file URI в MapLibre для native parse)
в production выключен (`false`) из-за риска пустых слоёв на части устройств.
Флаг `VECTOR_RENDER_DISK_CACHE_ENABLED` сейчас также false и отключает весь
legacy whole-layer механизм. Новый bounded complete-PBF кэш local MVT независим
от него. Native handoff проходит через компактный payload, поэтому старый
styled URI не может обойти проекцию.

#### Прямые SQLite vector tiles и старые render flags

Обычные Simple/Field Rule векторы всех шести геометрий используют RTree → full
original SQLite reads → NativeVectorTileEncoder → CustomVectorSource13.7.1.
Сохранённый mobile_render_mode/local_vector_tiles не влияет на этот выбор.
Старые HTTP server/provider/encoder, request policy и URL factories удалены;
MapLibre.setConnected(true) больше не нужен. Shared cache/admission, полные
оригиналы редактора, ID/geometry/labels, epochs и style order сохраняются.
Незнакомые custom renderer extensions имеют явный classic converter без сервера.

Идентификация по тапу и долгому нажатию включает загруженные векторные слои
при любом состоянии видимости. LayerIdentifyPolicy применяет это правило
и к слоям со старым local_vector_tiles. Точные опубликованные
kvartal/vydel/vertexfeature_recent config inputs закреплены с hash/provenance
в DirectVectorTilesTest; живые style/offline/pixel проверки ещё NOT_RUN.
Официальный upstream не содержит нашего прямого SQLite native backend;
актуальные upstream heads и дата read-only сверки фиксируются при доставке PR.

#### Пакетная загрузка и hot-add

Импорт одного или нескольких слоёв идёт через foreground-сервис
`LayerFillService` с очередью задач (`drainLoop` на worker executor).

**Вставка в модель.** После успешного fill слой попадает в `LayerGroup` с учётом
типа:

| Тип импорта | Позиция в `LayerGroup` |
|-------------|------------------------|
| `.ngrc` (LocalTMSFillTask) | сразу над OSM (index 0 = низ стека), если OSM есть; иначе вниз |
| Collector project layer | `LayerGroup.computeCollectorOrderedInsertIndex()` по `collector_order`, ниже «Мои треки» |
| Восстановление после rebuild | сохранённый `mLayerRestoreInsertIndex` |
| Обычный слой | `addLayer()` в конец |

**Отложенная перезагрузка карты.** При пакетном импорте (Collector, несколько
NGW-слоёв) каждая задача ставится с флагом
`KEY_DEFER_MAP_RELOAD_UNTIL_QUEUE_EMPTY`. Пока очередь не пуста, карта не
пересобирает style — это избегает N полных reload подряд. После drain:
`finalizeCollectorImportVerifyAndRepairIfNeeded()` →
`requestMapReloadAfterLayerFillBatch()` →
`MapFragment.reloadMapStyleAndLayersAfterLayerFillBatch()` → полный
`loadLayersToMaplibreMap()` с `ngwstyle.json`.

**Общие ассеты.** Оба маршрута загрузки стиля используют `ngwstyle.json`.
Lisa Debug, Lisa Release и Belka Release наследуют его из `main/assets`.
Пустой `geo.json` выведен из общего набора в рамках MOB-DEV-02.

**Hot-add без пакета.** Одиночный растр после вставки вызывает
`loadLayersLite()` (`loadLayersToMaplibreMapLite`) — пересоздаёт MapLibre layers
из уже подготовленных `sourceFeaturesHashMap`, не перечитывая SQLite. Для
растра `MPLFeaturesUtils.resolveRasterSiblingAnchorOrNull()` выбирает anchor
относительно соседей в `LayerGroup`, чтобы TMS-слой оказался в том же месте
стека, что и в списке слоёв (в т.ч. над OSM, но не поверх всего пользовательского
стека).

**Контракт порядка.** Индекс `0` в `LayerGroup` — низ карты. Порядок UI
(`ReorderedLayerView`), модели и MapLibre style должны сходиться после cold
start, hot add, reorder и batch fill. Инварианты: `INV-LAYER-ORDER`,
`INV-HOT-ADD-CONSISTENCY`. Слой «Мои треки» хранится последним во внутреннем
порядке и потому отображается первым в перевёрнутом списке; Collector fill не
может вставлять project-managed слои выше него.

#### Курсор местоположения (`user-location-layer`)

Курсор — служебный MapLibre `SymbolLayer`, **не** элемент `LayerGroup`.
`MapDrawable.ensureUserLocationLayerOnTop()` после cold load, lite reload, hot
style update и batch reload проверяет, что `user-location-layer` — последний
layer в style (MapLibre рисует снизу вверх). У слоя включены
`iconAllowOverlap` и `iconIgnorePlacement`, чтобы collision detection не прятал
значок под треками и плотными векторами. Источник `user-location-source`
обновляется из свежего GPS/network snapshot. «Орбита» использует центрированные
векторные ресурсы «Орбиты-кольца»: прозрачное окно диаметром 21 dp, синюю
центральную точку 5 dp с белой обводкой 2 dp и синий обод с внешним радиусом 13 dp. Обод утолщён
на 1 dp наружу за счёт белого обода; сохранены внешний радиус 15.2 dp, тёмная кромка и
треугольник 16 × 14 dp с двойной обводкой. Общий центр canvas 72 dp совпадает
с координатой фикса. `has_direction`
выбирает ресурс; bearing — истинный компасный heading, а при недоступном,
отсутствующем, UNRELIABLE или старше 500 мс компасе — валидный курс движения.
Компас приоритетен даже на месте; без обоих направлений треугольник скрывается.
Legacy type=stand/go остаётся свойством feature. Круг точности — геодезическая заливка `user-location-accuracy`
(`role=accuracy`). Сектор направления — `user-location-heading` (`role=heading`)
между кругом и символом: ось — истинный курс телефона, ширина — оценка
неопределённости heading (не константа `values[4]`/SENSOR_STATUS), длина — 56
логических пикселей карты при текущем масштабе. Поверх полупрозрачной
заливки сектор имеет отдельные белый halo и синий outline, читаемые на светлой
карте и текстурном снимке. GPS bearing не создаёт сектор. Отверстие в accuracy
имеет радиус 10.5 логических пикселей, внутренний радиус сектора — 13 пикселей:
его halo скрыт под непрозрачным ободом. Малый accuracy, помещающийся в окно,
не рисуется; наружная метрическая граница GPS сохранена. Заливки не подкрашивают
меньший точечный объект, лежащий под курсором. Legacy overload геометрии без
масштаба сохраняют полный круг и сектор.
Таймер активно переключает маркер на движение, если компас замолк; смена камеры
пересчитывает длину сектора. Свежесть позиции
проверяется по времени измерения; устаревшие Point и Polygon очищаются, а
отсутствие heading скрывает сектор и оставляет курс движения, если он доступен.

Сверено через GitHub API 2026-10-11: official maplib master
[`b8f3e3e6bf4bad56f8ce910c885ea6af1b898998`](https://github.com/nextgis/android_maplib/commit/b8f3e3e6bf4bad56f8ce910c885ea6af1b898998)
по-прежнему выбирает standing/moving ресурсы и GPS-bearing; official app master
[`f11d38f77e4caf1b569526c5f620b2ec513c5f9d`](https://github.com/nextgis/nextgis_mobile_android/commit/f11d38f77e4caf1b569526c5f620b2ec513c5f9d).
«Орбита», сектор неопределённости и приоритет компаса — локальный контракт
maplib + app, который нужно сохранить при upstream sync.
Consumer pin обновлён после Merge Commit maplib #48:
`f2c676a6ea0e35dfb97f539ee3b5a9b653b273ab`. Merge содержит прежний #47 и
контрастное оформление; дерево совпадает с протестированным `f548831`.
Повторная проверка official master через GitHub API 2026-10-11 подтвердила
оба SHA выше; пользовательские отличия сохраняются. App #57 закрепляет fetched
remote merge-коммит библиотеки перед своей release-сборкой.

«Орбита-кольцо» и production maplib 3.1.2.28 вошли через Merge Commit #49
`4abe395e01a97bdc91c79c8f54223c39d13e68ee`; дерево равно tested head `0be3058`.
App #58 закрепляет fetched merge SHA и поднимает обе production flavors до
3.1.2.28 / 222. Debug сохраняет 3.1.2.23 / 218 и не публикуется.

Локальный графический smoke `com.nextgis.mobile.rendering.LocationOrbitTest`
проверяет реальные пиксели синей точки 5 dp и её белой обводки, прозрачного окна и утолщённого
обода, видимость красного символа 14 dp под всеми служебными слоями без
подкрашивания GPS/компасом, anchor, включение/выключение сектора настройкой при сохранённой геометрии и резервный курс на отдельном
Debug API 36 эмуляторе с работающим EGL (`-gpu host`). Он запускается явно,
отдельно от headless CI package `reliability`: использованный SwiftShader не
выводил также контрольные bitmap icons. Обычный reliability CI не подтверждает
визуальную проверку «Орбиты» и не заменяет её проверку на физическом устройстве.

#### `.ngrc` и политика `immutable_local`

Распаковка `.ngrc` идёт только в новый каталог слоя с защитой от path traversal
в архиве. В `config.json` TMS-слоя записывается `ngrc_provenance`:
`source_name`, SHA-256 архива, `imported_at`, `update_policy: immutable_local`.

Collector composition sync **не** удаляет и не заменяет такую подложку: тяжёлые
тайлы остаются на устройстве при обновлениях APK и сверке проекта. Серверный
протокол обновления `.ngrc` намеренно не реализован до отдельного согласованного
контракта.

#### Raster MBTiles и перенос старого Debug

Поддержка растрового MBTiles сама по себе не является новым отличием форка:
официальный NextGIS Mobile добавил её в `3.2.0` (app routing
[`3a2676f`](https://github.com/nextgis/nextgis_mobile_android/commit/3a2676f),
maplib implementation
[`3853686`](https://github.com/nextgis/android_maplib/commit/3853686) и validation
fix [`ba4523c`](https://github.com/nextgis/android_maplib/commit/ba4523c),
maplibui integration
[`36f3f5f`](https://github.com/nextgis/android_maplibui/commit/36f3f5f)). Форк
переносит совместимый raster MBTiles path на свою базу `3.1.2`, сохраняя
OpenGL backend и действующий layer-order contract.

Отдельная продуктовая возможность форка — подписанный bridge между пакетами
`com.nextgis.mobile.debug` и `com.nextgis.mobile.geonical`. Он переносит только
локальные растровые подложки в уже выбранный активный проект. Старые
`3.0.3.2`/`3.0.3.3` не дают надёжной identity исходного проекта, поэтому project,
accounts, credentials, vectors и tracks не переносятся и целевой проект не
угадывается. Распакованные тайлы потоково конвертируются прямо в MBTiles без
второго дерева файлов; source остаётся rollback-копией, а provenance исключает
дубликаты при retry. Экран показывает текущую подложку, объём и число тайлов и
позволяет отменить перенос. Toolbar Back и системный Back во время активного
переноса спрашивают подтверждение: отказ оставляет поток, подтверждение
отменяет его и освобождает lease. Обновлённый pre-registry Debug не
преобразует исходную карту в shared catalog до явного экспорта. Если old-app
pipe перестал отдавать байты, приложение закрывает его через 90 секунд
после последней активности,
один раз повторяет source и в любом исходе освобождает project-operation lease,
чтобы последующая синхронизация не была заблокирована зависшим переносом.

Все включённые raster-подложки доступны с zoom `7`; выключенные остаются
скрытыми. Локальные MBTiles подключаются к MapLibre напрямую, без proxy и
преобразования тайлов. Режим фона карты «Светлый» использует сплошной
`#FFFFFF` без повторяемой текстуры.

**Как используется (итог для пользователя).** Render cache и vector tiles
работают автоматически, без настроек в UI. Пакетный импорт Collector показывает
единый прогресс и одну финальную перезагрузку карты. После добавления растра
или `.ngrc` слой появляется в ожидаемом месте списка и на карте. Курсор
остаётся видимым поверх любых слоёв. Подложка `.ngrc`, развёрнутая один раз,
сохраняется между синхронизациями проекта.

### Координаты и время на фотографиях

**Что это.** Приложение может наносить на новую фотографию-вложение видимую
плашку с координатами и, при необходимости, временем съёмки. Координаты также
записываются в EXIF итогового JPEG.

**Для чего.** Снимок остаётся привязанным к месту даже после выгрузки из базы или
отправки как обычного файла. Это полезно для актов, обследований и ситуаций, где
координаты должны быть видны без специализированного GIS-приложения.

**Как используется.** В настройках карты включается нанесение координат на
фото. Там же выбирается источник: текущее положение устройства либо координаты
редактируемого объекта, а также включается отображение времени. После съёмки или
добавления нового фото приложение исправляет ориентацию изображения, формирует
плашку в выбранном формате координат и сохраняет обработанную копию как
вложение. Нанесение координат и использование координаты объекта включены по умолчанию;
одноразовая миграция включает их и на уже установленной версии, после чего ручной выбор
пользователя сохраняется.

### Экран карты не гаснет по умолчанию

**Что это.** В настройках карты пункт «Не отключать экран» включён по умолчанию:
пока карта на экране, системный таймаут не гасит дисплей.

**Для чего.** Полевая работа с картой в руках не должна прерываться спящим экраном.

**Как используется.** После обновления существующей установки галочка включается
один раз. Дальше её можно выключить вручную; сброс настроек снова включает пункт.

### Магнитный азимут, расстояние и вынос координат

**Что это.** Для выбранной точки, линии или полигона запускается foreground-режим
«Слежение». Он показывает стрелку, точность GPS и расстояние до ближайшей точки объекта
и подаёт мягкие звуковые сигналы с возрастающим темпом. Для полигона целью является
ближайшая внешняя или внутренняя граница, в том числе при нахождении внутри. На
карте также есть самостоятельный инструмент для измерения от текущего положения
до выбранной точки либо между двумя произвольными точками.

**Для чего.** Полевой сотрудник с геодезическим GNSS/RTK-приёмником может вынести
на местность существующую проектную точку или границу, не следя непрерывно за
цифрами на экране. Звук рассчитан на длительную работу: короткий отчётливый «деревянный» щелчок
меняет только частоту повторения, а достижение допуска обозначается однократным двойным щелчком.

**Как используется.** Пользователь выбирает объект любого векторного слоя и
нажимает «Слежение» либо открывает общую кнопку «Измерения» и выбирает
«Азимут от местоположения»/«Азимут между точками», затем указывает одну/две точки.
В том же меню доступна «Линейка»; отдельные кнопки объединены, режим выбирается
одним нажатием в меню. Настройка линейки скрывает только её пункт, сохраняя азимут. Вынос имеет отдельную панель со стрелкой, расстоянием,
Android-точностью, звуком и Close, без числового магнитного азимута. Измерение
имеет собственную панель с расстоянием, магнитным азимутом, D+C и коррекцией C;
стрелки, звука и GPS-точности в ней нет. Live-измерение запускает controller
без звука, сохраняя предпочтение обычного выноса. Пороги настраиваются в разделе местоположения, по умолчанию `5 / 1 / 0,5 / 0,1 м`.
Звуковые зоны выбираются по расстоянию и не глушатся грубой accuracy-заглушкой mock-поставщика;
финальный сигнал требует два свежих GPS/mock-fix внутри допуска. Network-fix не включает точные
звуковые зоны. Истинный начальный курс считается на WGS84, затем восточное
склонение WMM2025 плюс сохранённая коррекция вычитаются для получения магнитного азимута. Rotation-vector
телефона используется как магнитный heading и сглаживается круговым фильтром;
GNSS course не используется. Без компаса стрелка использует истинный курс и
учитывает bearing явно повёрнутой карты. Статический режим A→B не запускает GPS,
foreground service и звук; временная линия/точки не записываются в проект. Обе
точки A/B корректируются перетаскиванием, а в режиме от текущего положения можно
перетащить цель; GPS-начало пользователь не подменяет.

Пока вынос активен, location foreground service с постоянным тихим уведомлением сохраняет
частый GPS и звуковое наведение при выключенном экране и после нажатия Home. Явная остановка
режима убирает уведомление и освобождает ресурсы; после process death аудионаведение само не запускается.
Стандартный Android location stream должен уже содержать исправленную WGS84
координату нужной точки вехи; NMEA/vendor SDK, вертикальный вынос и cut/fill в
эту возможность не входят.

Отсутствие отдельного выноса и инструмента магнитного азимута повторно сверено
8 сентября 2026 года по актуальному official `MapFragment`: там остаются штатная
линейка и GPS-инструменты без stakeout/azimuth action, WMM-модели и соответствующего
foreground lifecycle.

### Рисование объекта обходом

Официальное приложение уже умеет записывать линии и полигоны сервисом
`WalkEditService`. В форке обход выполняется независимо от обычного редактора:
меню карты остаются доступны, а отдельная панель показывает состояние и даёт
управление записью. Можно создать точечный объект, пока та же единственная
сессия продолжает получать GNSS и сохранять геометрию.

С начала выбора слоя точки и до её успешного сохранения либо явной отмены
все команды обхода заблокированы, включая команды уведомления.
Камера, выключение экрана, ошибка сохранения и перезапуск не снимают блокировку.
GPS-разрыв не ставит обход на паузу: следующие пригодные координаты продолжают
ту же сессию. Ручные Pause/Resume по-прежнему ждут окончания создания точки.

Карта показывает отдельный пассивный контур MapLibre, включая незавершённый
полигон и его части. Полная геометрия хранится у сервиса; редактор точки не
подменяет её своим скетчем. Перезагрузка style восстанавливает контур. Приватная
копия явно сохраняет CRS перед переводом метров в WGS84, поэтому линия видна
во время обхода, а не только после окончательного сохранения объекта.

Панель у нижнего края карты содержит только название слоя и три значка в
одной строке 48 dp: дискета, пауза/плей, крестик. Все действия подтверждаются;
зоны нажатия 48 dp, подсказки и TalkBack, цвета бренда в обеих темах. Ручная
пауза сохраняет геометрию и запрещает добавление точек до явного продолжения.
Точность GPS и выпадающее меню отсутствуют. Создание по местоположению или
обходом перемещает карту к своей GPS-опоре с прежним масштабом.
При раскрытии меню создания панель временно поднимается, сохраняя доступ к кнопкам.
Дискета запрашивает подтверждение завершения и получает финальную геометрию от сервиса.
Если сервис уже остановлен, а контрольная точка ещё записывается, черновик
остаётся доступным. Приложение предлагает повторить сохранение.
Если в линии нет двух разных точек или в кольце трёх, приложение сообщает
«Собрано недостаточно точек, выхожу без сохранения» и закрывает обход без объекта.
Иначе сразу открываются атрибуты нового или существующего объекта; завершённая
геометрия сохраняется до успешного Save формы. Общие toolbar icons имеют отдельные
alpha/tint states; при перестроении меню Save/Undo/Redo получают текущую доступность.
Проверены official app master `f11d38f77e4caf1b569526c5f620b2ec513c5f9d` и maplibui
master `d9f5241c0e8a4904b6359bba9fae4a56bd62dd33` 9 октября 2026: в official
maplibui нет `WalkRecordingPanel`/`WalkSessionStore`, `ControlHelper` меняет alpha
общего drawable без `mutate()`. Эти изменения пока принадлежат форку.
Ошибка валидации или формы сохраняет
черновик. При неожиданной остановке полная геометрия и владелец точки остаются
в журнале; устаревшая команда не может остановить новую сессию. Старые черновики
переносятся с сохранением частей и колец. Новый обход использует свежий
проверенный GNSS; Network и камера не дописывают маршрут. Дополнение существующей
геометрии сохраняет выбранный узел и следующие позиции вставки.

Cold-start reconciliation отличает пустой неподтверждённый запуск от реально
сохранённого обхода. Первый очищается тихо, второй предлагает Continue/Discard;
сессия другой карты не прячется, а предлагает аварийный сброс. Тот же точечный
сброс доступен в общих настройках и не затрагивает проекты, слои или учётные записи.

Устройство проверено на отдельном Debug-приложении с временными слоями;
полевую приёмку описывают `SMOKE-WALK-POINT-SESSION` и `SMOKE-GPS-RECORDING`.
Подробный контракт находится в [crash recovery](../architecture/crash-recovery.md).

#### Исправление самопересечений мультиполигона при сохранении

Если контур слоя с точным типом `GTMultiPolygon` после обхода или ручного
редактирования невалиден, форк перед открытием формы атрибутов проверяет и
исправляет его через JTS `GeometryFixer`. Самопересекающееся кольцо может стать
несколькими частями, а перекрывающиеся части — объединиться, но это остаётся
одним feature и одним `GeoMultiPolygon`: форма открывается один раз, поэтому
атрибуты не дублируются между частями.

При ручном редактировании конвертер MapLibre явно сохраняет Web Mercator CRS на
контейнере мультиполигона и его кольцах. Если старый edit/draft-объект содержит
CRS только на дочернем полигоне или точках, repair восстанавливает его до
обратной конвертации из JTS. Поэтому ветка работает для любого количества вершин,
а не только для заранее подготовленных геометрий с CRS на верхнем уровне.

Пустой, неполигональный или всё ещё невалидный результат не сохраняется:
пользователь остаётся в редакторе с исходной геометрией. Автоматическая ветка
намеренно не включена для простого `GTPolygon`, `LineString` и
`MultiLineString`; их прежнее поведение не меняется. Контракт проверяется
`SMOKE-MULTIPOLYGON-REPAIR`.

#### Crash recovery обычного редактора геометрии

Помимо обхода, форк сохраняет последний результат обычного `MODE_EDIT` в
отдельном `geometry_edit_draft`. Запись выполняется синхронно после изменения
MapLibre-вершин, добавления тапом, undo/redo, окончания перемещения вершины и в
`onPause()`. Старый draft режима касания (`5`) мигрирует в `MODE_EDIT`. После
process/task death recovery hub предлагает
Continue/Discard между черновиком обхода и черновиком формы.

Независимый walk draft сосуществует с черновиком создаваемой точки. Их UUID
разделяют владельцев; переданный в форму скетч не открывается повторно. Начальный
черновик формы точки сохраняется до запуска Activity и имеет приоритет при recovery.

Черновик содержит WKT и идентификаторы активной карты, слоя, объекта и режима.
При Continue существующий объект заново читается из SQLite (атрибуты не
заменяются), а его геометрия подменяется черновиком; новый объект возвращается
с id `-1`. Совпадение map path и типа геометрии обязательно, поэтому одинаковые
`layer_id` в разных Collector workspaces не смешиваются. Полный undo/redo stack
не сериализуется — сохраняется только последняя видимая геометрия. Перед
восстановлением Polygon/MultiPolygon конвертер явно замыкает GeoJSON-кольца,
поэтому заливка и порядок вершин не расходятся после перемещения узла.

Если после восстановления геометрии процесс прерван уже на форме нового
объекта, успешный Save возвращает карте `layer_id`, новый `feature_id` и признак
insert. Карта повторно разрешает слой из активного workspace и перезагружает
сохранённый объект, не полагаясь на уничтоженные вместе с процессом
`mSelectedLayer`, `editingObject` и `originalSelectedFeature`. Новый id ещё
отсутствует в process-local GeoJSON-списке, поэтому эта ветка перечитывает данные
слоя из SQLite, а не ограничивается обновлением стиля старого списка; объект
становится виден без перезапуска приложения.

### Более надёжная запись трека

Native-проверки режимов подают известный маршрут в настоящий recorder и
проверяют точки и сегменты SQLite. На время такого сценария системный GPS
эмулятора отключён выбором внешнего источника без устройства: посторонние
координаты не должны подменять проверяемую последовательность. Проверка общего
GNSS-фильтра выполняется отдельно.

В списке внешних Bluetooth GNSS-приёмников показывается измеренный уровень
сигнала в дБм, чтобы различать базу и ровер с одинаковым именем PiGo Lite.
BLE и сопряжённый Classic обновляют отдельные строки по адресу, без перемещения
строк при изменении сигнала. Неизмеренный сигнал явно обозначен; повторный поиск
обновляет данные, а RSSI не меняет сохранённое имя/адрес подключения.

**Что это.** Запись трека дополнена фильтрацией GPS-измерений, восстановлением
незавершённой записи и защитой от повторного выполнения команд start, stop и
split.

**Для чего.** Случайный повтор команды, временная потеря процесса или плохой
GPS-fix не должны создавать несколько активных треков, оставлять незакрытую
запись или добавлять очевидно ошибочную точку. Отдельный процесс recorder также
не должен отложить Start до момента, когда пользователь уже нажал Stop: в таком
сценарии курсор карты движется, но сервис не получает ни одной координаты.

**Как используется.** Кнопка трека раскрывает «Пешеход» и «Пешеход + машина».
Первый режим пропускает движение быстрее 30 км/ч и после замедления автоматически
начинает новый сегмент, без прямой линии через поездку. Второй сохраняет обычную
запись ходьбы и автомобиля. Во время записи повторное нажатие сразу завершает её;
активный значок — оранжевый человек с увеличенной красной точкой. Выбор режима
сохраняется при перезапуске, старые сеансы остаются смешанными. В official
TrackerService на указанной голове такого выбора и track-only порога нет.
Во время записи карта показывает текущую позицию отдельно от линии;
геометрия содержит только проверенные и сохранённые GNSS-точки.
Если процесс был остановлен системой, приложение проверяет сохранённый track ID
и либо продолжает действующую запись, либо безопасно очищает устаревшее
состояние. Отдельные start/end flag layers намеренно не создаются, чтобы не
загромождать карту. В форке `TrackerService` выполняется в основном процессе
приложения: Android lifecycle команд Start/Stop упорядочен с панелью карты,
durable-флаг не зависит от deprecated multi-process preferences, а запоздалый
Start после уже сохранённого Stop отбрасывается без создания пустого трека.

Общий источник сохраняет GPS-подписку при выключенном экране. Глобальное
энергосбережение Android всё же может остановить или замедлить доставку GPS.
Перед записью форк предупреждает о действующем ограничении и предлагает
настройки батареи; при изменении режима во время записи обновляет её постоянное
уведомление. Разрешение фоновой работы и прежнее «не спрашивать» не скрывают
это предупреждение. Внешний приёмник, читаемый напрямую, не получает предупреждение
об отключении GPS телефона. Предупреждение для системного GPS пересчитывается
при возврате на карту и снимается после отключения ограничения.
Сверка с официальными головами выше повторена
6 октября: такой проверки политики GPS и уведомления записи в upstream нет.
Карта не
перерегистрирует спутниковую подписку при уходе/возврате; wake lock записи
не зависит от включённого звука. Акселерометр дополняет проверку стоянки,
согласованное движение GPS сохраняет возможность ходьбы и езды с телефоном
в держателе. Устойчивое уточнение стоянки исправляет одну собственную вершину
без добавления ложного пути. Сырые cadence/accuracy и число GPS-перерегистраций
фиксируются в GPS health для проверки реального фона на устройстве. На карте
доступна позиция GPS (чип, mock или native NMEA) с кругом точности; сеть Wi‑Fi/соты — только
если GPS нет или старше 8 с, и никогда вместо живого грубого GNSS. При внешнем NMEA
Network не запрашивается, а сам NMEA-фикс не отбрасывается как чип. Старый экранный
кэш не выдаётся за текущие координаты. HUD внешнего GNSS справа от компаса, с короткими
подписями качества. В запись попадает GNSS чипа, mock
приёмника (extras `hdop`/`diffStatus`) или native NMEA; заглушка 47 м без extras и сеть не пишутся.
Mock и native NMEA не сглаживаются пешеходным фильтром и прореживаются не грубее 2 с / 1 м.
Внешний GNSS читается приложением по Bluetooth Classic/LE, USB или TCP/IP без Mock Location.
PiGoLite/ComNav по BLE по умолчанию отдаёт CNB, не `$GGA`: координаты берутся
из BESTPOSB (сообщение 42). `unlogall` не отправляется. ASCII GGA — дополнение,
не условие фикса. BLE UART Pigo `3A20` имеет write `3A21` / notify `3A22`;
тихая сессия добавляет только BESTPOSB, без `unlogall` и смены поправок.
Подписка и фрагменты write подтверждаются; ошибки и таймаут восстанавливают
соединение. Старые callbacks игнорируются, качество HUD сбрасывается при обрыве
или 8 с тишины. Профиль и failure paths проверены на API 26/36;
физический Pigo/PiRat smoke остаётся непроверенным.
Пока выбран внешний приёмник, соединение не рвётся при сворачивании карты: процесс
удерживает foreground-сервис connected-device и wake lock. Диагностический
`verbose_log` пишет GNSS/NMEA в локальный HyperLog только по явному чекбоксу.

Адаптивный фильтр сглаживает шум, удерживает остановку и отбрасывает одиночные
выбросы, учитывая скорость, точность и изменение курса автомобиля. Общий источник
сохраняет движение до 160 км/ч и повороты; ограничение режима «Пешеход» применяется
отдельно в recorder и не меняет курсор или обход геометрии.
Движение телефона в руках не считается началом пути: требуется подтверждённое
удаление за пределы погрешности. Начало пути временно буферизуется и добавляется
после подтверждения с исходными временами и поворотами. GPX шарится с именем
`.gpx`; Intent остаётся `application/gpx+xml`. FileProvider отдаёт `text/xml`,
чтобы клиент с `MimeTypeMap` не дописывал `.bin` и не превращал неизвестный GPX
MIME в `.null`; MAX может показать `.gpx.xml`.
Текущая сглаженная позиция отделена от удерживаемой вершины стоянки. Ожидание
подтверждения линии не удерживает курсор в начале маршрута и не превращает
пройденное расстояние в радиус accuracy. Короткие окна для хорошего сигнала и
медианные части окна для обычной уличной точности уменьшают задержку начала
ходьбы, сохраняя ранние повороты из буфера. Реальные пределы требуют полевой
проверки; синтетические регрессии не являются измерением всех устройств.

После потери GPS трек продолжается отдельным сегментом, включая экспорт GPX;
обход автоматически принимает следующий пригодный fix в ту же геометрию,
сохраняя owner/point lock. Sticky restart восстанавливает пользовательскую
Pause/Resume, а не создаёт паузу. Сверка official maplibui
`d9f5241c0e8a4904b6359bba9fae4a56bd62dd33` 2026-10-10: его
`WalkEditService.onProviderDisabled` пуст, поэтому автоматическое продолжение
после GPS gap само по себе не заявляется как уникальное отличие. Контракт
независимого владельца и пределы проверки: [GPS pipeline](../architecture/location-pipeline.md).

Фоновый звуковой контроль получает общий проверенный поток до прореживания и
сигнализирует раз в 10 секунд только при свежих пригодных измерениях.
Сигнал идёт в Android alarm stream, поэтому минимальная громкость уведомлений его
не глушит. Нулевая/выключенная громкость будильника переключает heartbeat на
короткую вибрацию, а ошибку сохранения — на двойную; выключенная настройка
фонового контроля подавляет оба вида обратной связи.

### Расширенный импорт NGW-ресурса по ссылке

**Что это.** Базовый импорт по ссылке уже есть в официальном приложении. Форк
расширяет его до универсального входа для конкретного NGW vector, PostGIS или
raster resource.

**Для чего.** Пользователю можно отправить одну ссылку на нужный слой, не
заставляя его вручную создавать аккаунт и искать ресурс в дереве Web GIS. При
этом приложение не должно создавать лишние аккаунты или давать права
редактирования, которых нет на сервере.

**Как используется.** В меню добавления слоя пользователь выбирает «Добавить
слой NGW по URL» и вставляет адрес вида `<server>/resource/<id>`. Поддерживаются
NextGIS Cloud и произвольные HTTP(S) self-hosted серверы, в том числе с портом
или префиксом пути. Если аккаунт этого сервера уже настроен, используются его
учётные данные. Иначе гостевой аккаунт создаётся только после успешной проверки
адреса, существования ресурса, его типа и права чтения.

Ссылка непосредственно на QGIS-стиль автоматически разрешается до родительского
слоя. Vector/PostGIS layer загружается через обычную очередь импорта, raster
добавляется на карту сразу. Если сервер не даёт `data.write`, слой создаётся
read-only и получает только направление синхронизации server-to-device.

### Устойчивость фоновой работы

**Что это.** Пакетная загрузка слоёв и периодическая NGW-синхронизация имеют
отдельные очереди и явную идентичность фоновой работы.

**Для чего.** При импорте большого проекта кратковременная ошибка сети не должна
отменять весь проект, а параллельные системные процессы не должны запускать одну
и ту же синхронизацию несколько раз.

**Как работает.** Слои проекта ставятся в последовательную очередь. Сетевые
ошибки повторяются ограниченное число раз, прогресс показывается для всего
пакета, а карта перезагружается один раз после завершения очереди. Если Android
выгрузил приложение, незавершённый Collector‑пакет восстанавливается через
проверку фактически созданных слоёв. Journal закреплён за project UID: при
открытом чужом workspace он сохраняется без verify/repair и продолжает работу
после возврата в целевой проект.

Один process-wide lease удерживает активный workspace от нажатия ручной sync до
завершения всех её аккаунтов и зависимых fill/rebuild стадий. На этом интервале
переключение, создание, переименование и удаление проекта запрещены; повторный
полный sync также не стартует. Ручная sync обходит только NGW-слои активной карты,
а не все сохранённые проекты.

Даже если fill-задачи готовятся параллельно, каждая атомарно резервирует
уникальный UUID-каталог слоя до создания SQLite-таблицы. Первая ошибка batch
insert откатывает неполный слой вместо тысяч повторных запросов к неверной
таблице. Перезагрузка карты считается завершённой только после проверки, что
видимые vector sources и style layers действительно появились в MapLibre;
неполный apply автоматически получает один полный повтор.
Если слой был намеренно выключен во время импорта, его последующее локальное
включение проверяет live MapLibre style и при отсутствии source/layer загружает
их сразу — серверный `visible`, синхронизация и перезапуск для этого не нужны.

Каждый новый fill-каталог до обращения к данным получает marker незавершённой
публикации. После process death удаляются только помеченные каталоги, которых нет
в сохранённом `LayerGroup`, и их таблицы в `layers.db` этого же workspace.
Referenced stage считается уже опубликованным, а старые каталоги без marker не
удаляются автоматически. Новый слой до create/insert привязывается к target
group; map database разрешается по владельцу слоя и map-файлу, а не по последней
глобальной project preference. Это исключает каталоги в одном проекте и таблицы
в другом после ручного restart или switch.

Полный NGW fill Polygon/MultiPolygon использует JTS-проверку каждого polygon
member вместо legacy квадратичного сравнения всех пар сегментов кольца. Поэтому
15 features, содержащие около 140 тысяч координат и один объект примерно на 60
тысяч координат, не превращаются в видимое зависание; progress по-прежнему
считает server features, а не polygon parts или вершины.

При неизменной причине schema mismatch тяжёлый слой перестраивается не более
двух раз за 24 часа и не чаще раза в 10 минут. Новая копия сначала полностью
строится отдельно, затем одним main-thread commit заменяет прежние копии той же
project identity; состояние old+new не сохраняется. Перед account sync старые
дубликаты без pending changes/attachments проходят backup gate и схлопываются
до одной копии. Edited-копии не объединяются автоматически и блокируют sync.
Счётчик остановленных rebuild и ручной сброс защиты находятся в
настройках проекта. Пустой повторный запуск и системный timeout fill-service
останавливают foreground service, сохраняя durable import journal для resume.
Map/layer JSON сохраняется через `AtomicFile`, поэтому убийство процесса во
время commit не оставляет обрезанный `default.ngm` или `config.json`.

NGW schema сверяется по трём представлениям: authoritative resource class,
geometry и fields; serialized mobile config; physical SQLite columns/affinities.
Если SQLite уже совпадает с NGW, отсутствующее в description поле вроде `idqgs`
чинится только в metadata без скачивания слоя. Ошибочный vector/PostGIS class в
config также чинится in-place; staged refill нужен для geometry/physical
mismatch. Импортированный mobile config не перезаписывает authoritative
class/geometry/fields. Legacy config без `ngw_layer_type` не классифицируется как
PostGIS по совпавшему числовому значению константы.
Для пересборки слой с формой сохраняет исходную позицию. Если остаются
локальные правки, замена ждёт их подтверждения или сверки. Если предыдущая
версия оставила дубли слоя, синхронизация сохраняет копию с правками и
после резервного копирования убирает дубли с подтверждённо пустыми очередями.
Для проектов со старым исчерпанным лимитом пересборки открывается новая попытка.

Периодическая NGW-синхронизация получает уникальную задачу для каждого аккаунта и не
планируется из отдельного процесса сервиса трека. После перезапуска Android
оставшаяся работа либо корректно продолжается, либо заменяется новой задачей с
тем же назначением, а не дублируется. При ручной синхронизации активный
Collector‑проект обслуживается первым; ошибка или зависшее соединение другого
аккаунта не переносит ошибочный результат на остальные аккаунты.

Тяжёлая часть ручного и системного account sync работает как `dataSync`
foreground service. App-private journal хранит начатый account/workspace и после
process death запрашивает один повтор только если тот же проект активен; clean
finish снимает marker. Локальные изменения отправляются перед большим remote
pull, а ошибка push не допускает apply snapshot для этого слоя.
`NGWSyncService.onDestroy()` больше не ждёт worker десять секунд на Android main
thread: состояние незавершённого прохода восстанавливается через journal.

Начиная с 231 два последовательных отказа подключения к ВебГИС останавливают
обход её слоёв до следующей синхронизации. На подключение по-прежнему отводится 45 секунд.
Для доступной ВебГИС временный сбой чтения, HTTP `408`/`429`/`5xx` или
`ExternalDatabaseError` после трёх быстрых попыток откладывает только проблемный
векторный слой. Основной проход продолжает остальные слои, затем ждёт минимум
15 секунд и повторяет очередь ошибок ещё максимум по три раза на слой. Успешные
слои повторно не читаются. Если второй проход исчерпан, интерфейс сообщает, что сервер или
внешняя база временно недоступны, вместо общего сообщения об ошибке подключения.

Состояние sync также выставляется непосредственно адаптером во всех путях
завершения. Поэтому пропущенный lifecycle-зависимый broadcast не оставляет
бесконечно вращающийся индикатор: layer drawer сверяет анимацию с фактическим
process state.

Инкрементальный pull большого векторного слоя в форке подавляет построчные
insert/update/delete broadcast и после SQLite-apply выполняет одну пересборку
R-tree и один reload слоя. Операции `GeometryRTree` сериализованы; незавершённый
envelope не разыменовывает `null`, а ошибка cache receiver не завершает main
thread. В проверенном official `nextgis/android_maplib` на 26 августа 2026 года
incremental bulk-защиты нет, операции add/remove R-tree не сериализованы, а
`tighten()` по-прежнему глотает `ConcurrentModificationException` после
`unInit()`.

Full untracked snapshot в форке не удерживает весь JSON и список feature в heap:
HTTP body временно хранится на диске, сканируется потоково для backup/delete
плана и вторым проходом применяется одной SQLite-транзакцией. MapLibre reload
схлопывается до одного после account sync; выключенный слой не строит GeoJSON до
включения. Отдельная feature с отсутствующей или невалидной геометрией
пропускается: её remote ID остаётся в плане snapshot, поэтому прежняя локальная копия
не удаляется, а остальной слой завершает синхронизацию. Диагностика таких
объектов ограничена по количеству записей. Это также сохраняет защиту от наблюдавшегося
пика RSS и Java OOM на больших геометриях.

## Продуктовые решения форка

Эти отличия важны для понимания сборки GeonicalSystem, но не обязательно являются
кандидатами на перенос в официальный продукт.

### OpenGL backend для совместимости устройств

Начиная с MapLibre Android 13 generic artifact `org.maplibre.gl:android-sdk`
использует Vulkan. Официальный NextGIS Mobile `3.1.2` подключает именно его.
Форк использует MapLibre `13.7.1` и во всех consuming-модулях
явно выбирает `org.maplibre.gl:android-sdk-opengl`.

Решение принято после воспроизводимого завершения процесса с сообщением
`No Vulkan compatible GPU found` на планшете Samsung с Android 9. Тот же
release-код, собранный с OpenGL artifact, прошёл авторизацию, открыл карту и
повторно запустился на этом устройстве. Форматы карт, слоёв и локальных данных
не меняются; отличие относится только к native rendering backend. Возможное
преимущество Vulkan по производительности сознательно уступает совместимости
всего целевого парка устройств.

### Два независимых бренда

Из одного проекта выпускаются «ЛИСА» и «Белка». У них разные названия, иконки,
цветовые ресурсы и идентификатор канала обновления. Manifest, intro и about
разрешают общую ссылку `app_launcher_icon` через flavor: Lisa использует
`ic_launcher_lisa`, Belka — отдельный `ic_launcher_belka`, подготовленный для
всех пяти Android density buckets. Artwork Belka не разделяется с Lisa и не
берётся из `app/src/main`. Release-пакеты имеют
GeonicalSystem application ID, поэтому могут устанавливаться отдельно от
официального NextGIS Mobile. Debug-сборка также отделена от production и может
использоваться на том же устройстве для проверки изменений.

Production и debug используют отдельные Android account/provider identities.
Внутри каждого variant runtime, authenticator и sync adapter обязаны публиковать
один account type, поэтому установленный рядом официальный пакет не перехватывает
аккаунты Веб ГИС форка.

### Самостоятельное обновление APK

Пользователь может проверить обновления из приложения; после свежего запуска
также выполняется тихая проверка при наличии сети. Неудачная попытка повторяется
после восстановления сети или возврата к карте с ограниченной частотой.
Восстановление окна в новом процессе не отключает проверку; системный признак
VALIDATED не блокирует запрос к доступному серверу. Причины ожидания/ошибок и
результат записываются в локальный журнал. GitHub API 2026-10-13: official app
master `04d57c9fd843db6745c170147d6a2863da807352` не содержит self-hosted updater
и startup scheduler. Для Lisa, Belka и Debug
используются отдельные ветки репозитория `apps-geonical.ru/lisa-mobile`. Перед
предложением установки приложение сверяет schema, ветку/channel, package ID,
версию и versioned URL, а после скачивания — размер, SHA-256, реальные
versionCode/versionName и сертификат подписи APK. APK другого бренда или
неподтверждённый файл не передаётся системному установщику.

При сборке ЛИСЫ и БЕЛКИ проверяется идентификатор клиента NextGIS ID.
Издатель дополнительно проверяет этот идентификатор в запросе входа внутри
подписанного stable APK до отправки. Формат публичного манифеста прежний.

На Android 9–10 PackageManager может не заполнить современный `SigningInfo` для
скачанного archive APK. Форк одновременно запрашивает legacy `signatures` и
использует его только как источник тех же SHA-256 сертификатов; package/flavor,
версия, hash и совпадение сертификата с установленным приложением не ослабляются.

Если Android требует отдельно разрешить установку из этого источника,
приложение открывает системные настройки и после возврата автоматически
продолжает установку уже скачанного и повторно проверенного APK. Повторно
запускать проверку обновлений или перезапускать приложение не требуется.

### Ограниченная телеметрия и локальная диагностика

Google Analytics и автоматическая отправка событий удалены. Подробный HyperLog
хранится на устройстве и отправляется только явным действием пользователя.
Форк отправляет диагностические ошибки в собственный GlitchTip. Отчёт включает
stack trace, версию/бренд, устройство и фиксированные стадии работы. Private SDK
envelopes переживают offline/process restart; транспорт сохраняет 5xx/429 вместо
удаления, connected WorkManager повторяет отправку без Activity и GIS sync.
Screenshots, иерархия экранов и performance payloads отключены; полный HyperLog
и файлы проекта/фото не прикладываются. Контракт 2 сохраняет уже предоставленные
URL/query/HTTP headers/cookies/response, extras/custom contexts и frame paths,
включая пароли и значения, без маскирования, с ограничением размера. HTTP streams
и business storage для этого не читаются. Новая реализация не меняет fatal
delegation или восстановление черновиков. В проверенном official app master
`f11d38f7` такой transport/cache retry policy и фонового задания нет.
[Контракт](../architecture/error-reporting.md),
[разбор отчётов](../guides/bug-reports-user-guide.md).

Форк формирует также итоговые события о неуспешной, частичной и прерванной
синхронизации. В контексте сохраняются участвующие аккаунты и серверы NGW,
проект, проблемный этап и уже подтверждённые операции.

Повторно проверено 10 октября 2026 через GitHub API: official app `f11d38f7`,
maplib `b8f3e3e6`, maplibui `d9f5241c`. Logger официального app и GISApplication
официального maplibui сохраняют прямой HyperLog initialize;
общего local-only initializer и фильтра автоматических HTTP 5xx там нет.
Форк мигрирует устаревший endpoint до первого initialize, сохраняет локальные
логи и ограничивает HTTP-бурсты, сохраняя request и status/source теги первого события.
Original HTTP context берётся из SDK hint до маскирования userinfo/headers самим SDK.
Проверка Battery Saver, user background restriction и Doze exemption также
выполняется при открытии/Resume без записи; «Настроить» предлагает необходимые
системные переходы без автоматического запуска трека. При одном доступном действии
системный запрос или страница открывается сразу; при нескольких ограничениях
сохраняется выбор настройки. В official app `542f69f9`
таких launch/resume проверок и сохранения диагностического HTTP hint нет.
Повторная проверка official app HEAD и MainActivity через GitHub API 2026-10-12
подтвердила `542f69f9`; upstream по-прежнему использует отдельный Doze-диалог
при запуске записи.
Исправление BackgroundLocationWarningTest использует Back для возврата из
тестового helper при запрещённой фоновой работе UID; production contract прежний.
Collector NGFP в форке сравнивается по JSON с упорядоченными ключами обеих частей,
с сохранением значений/порядка массивов и транзакционного hash guard. Официальный
NGW formbuilder `bdcdb3b1` строит legacy attributes из set; это объясняет возможность
разного порядка ключей у workers, но не является доказательством содержимого
конкретных двух скачиваний на рабочем устройстве.

Указатели библиотек форка после Merge Commit в master: maplib
`7525d38d79e9e6201a64f1fc404c9d6eff4e2d41`, maplibui
`acd9b3c82ec9bf66befd59c382e88ef7eba231ad`. Сравнение с official refs этого дня
не менялось: поведение форка то же, что описано выше. Версия приложения не менялась.

## Что намеренно не включено

- Возможности, уже присутствующие в official, даже если в форке они появились
  раньше или были реализованы иначе.
- Перенесённые upstream-исправления без дополнительного пользовательского
  поведения.
- Отменённые эксперименты, неиспользуемый код и незавершённые пункты roadmap.
- Брендовые изображения, номера версий и внутреннее устройство документации.

## Поддержание актуальности

Документ описывает только текущее состояние. При изменении пользовательского
поведения приложения или указателей библиотек агент обязан заново обновить
официальные refs, проверить реализацию по коду и отредактировать этот файл. Если
возможность появилась в official или была удалена из форка, она удаляется отсюда,
а не помечается как историческая.


## Общие подложки и перенос из Debug

Офлайн-NGRc/MBTiles хранятся один раз в каталоге приложения и подключаются к нескольким проектам. Новый NGRc сразу превращается в MBTiles без дерева файлов; старые распакованные тайлы переносятся без перекодирования. Удаление слоя снимает ссылку, удаление файла доступно из хранилища с перечнем проектов. Geonical предлагает обновить доверенный старый Debug для переноса подложек; обычное самообновление сохраняет отдельные проверки. Пока перенос идёт, выход из хранилища спрашивает подтверждение; обновлённый Debug с картой без project registry не трогает исходные папки до явного экспорта.

Объединение одинакового архива, представленного деревом тайлов и MBTiles,
сохраняет отображение и проектные настройки. Ссылки старых сборок с неверным
форматом восстанавливаются при загрузке слоя.
Управление общими подложками открывается прямо из настроек, рядом с управлением
проектом; выбор сохранённой подложки доступен из меню добавления слоя. «Открыть локальный»
и «Новая подложка из файла» кладут NGRc, raster MBTiles и ZIP с MBTiles/NGRc
в то же хранилище. Диалог загрузки показывает имя файла и прогресс, а не
идентификатор документа Android. Перенос
из старого Debug запускается в хранилище пунктом «Импортировать из старого
приложения», только в Geonical при установленном доверенном Debug и не в режиме
выбора слоя.

Потоковый импорт принимает штатный `Mapnik.json` и тайлы JPEG/PNG/WebP;
ошибка импорта не обрушает карту при удалении незавершённого слоя. Отсутствие
exporter старого доверенного Debug проверяется по установленной Activity,
поэтому запуск и хранилище подложек показывают предложение обновления.

Official HEAD четырёх репозиториев повторно прочитаны через git ls-remote 2026-09-14 и совпали с перечисленными выше e098196 / 21578af / a426e0a / 36ba558. Новых upstream реализаций этих сценариев относительно ранее изученных исходников не появилось. Root закрепляет maplib #36 `f9ab155` и maplibui #24 `d79f2e98`; выпуск Lisa/Belka `3.1.2.26` / `220`, Debug `3.1.2.22` / `217`.

## Дополнения аудита надёжности PR45

Сверены актуальные official NGIDUtils, NGWResourcesListAdapter,
ModifyAttributesActivity, TrackerService, FeatureChanges и app MainActivity.
В [official NGIDUtils](https://github.com/nextgis/android_maplibui/blob/90cf6769aed0a5aa835b142977b9d31f89270e82/src/main/java/com/nextgis/maplibui/util/NGIDUtils.java)
getToken передаёт login без нормализации; форк принимает email/username и
приводит только identifier к Locale.ROOT lowercase.
В [official selector](https://github.com/nextgis/android_maplibui/blob/90cf6769aed0a5aa835b142977b9d31f89270e82/src/main/java/com/nextgis/maplibui/dialog/NGWResourcesListAdapter.java)
folder icon назначается внутри создания view; форк назначает его при каждой bind,
включая recycled account/add row.

[Official form](https://github.com/nextgis/android_maplibui/blob/90cf6769aed0a5aa835b142977b9d31f89270e82/src/main/java/com/nextgis/maplibui/activity/ModifyAttributesActivity.java)
по-прежнему сохраняет feature и вызывает attachment/sign обработку в исходном
UI workflow; fork worker проверяет ошибки, удерживает durable checkpoint/UUID и
повторяет частичное Save без дубликата.
[Official tracker](https://github.com/nextgis/android_maplibui/blob/90cf6769aed0a5aa835b142977b9d31f89270e82/src/main/java/com/nextgis/maplibui/service/TrackerService.java)
ловит ошибку point insert без такой durable retry queue.
[Official FeatureChanges](https://github.com/nextgis/android_maplib/blob/f260631d4f4c2c7ea4ccaa8c0d28311507e30040/src/main/java/com/nextgis/maplib/util/FeatureChanges.java)
сохраняет legacy глобальную database routing и catch/read defaults; fork добавляет
строгие owning-DB overloads и atomic feature/outbox writes.

Immediate editable selection, density-aware tap tolerance, width-bounded rail,
AndroidX Back, guarded URL launch и service timeout fixes описаны в
[отчёте](mobile-reliability-audit.md). Это проверка затронутых путей по текущим
heads, не новый полный upstream merge и не утверждение уникальности всех
AndroidX/timeout решений. Production исходники подготовлены для3.1.2.27/221,
Debug подготовлен для3.1.2.23/218. Library PR38/26 слиты; root закрепляет fetched
remote merge commits1b1f4e8/159f0bcf. Проверенные official heads совпали с
перечисленными в основе сравнения; нового upstream merge здесь не выполнялось.

## Проверки мобильного проекта

В подготовленных исходниках форка Collector доставляет versioned пакет правил,
а форма выполняет его в изолированном обработчике. Встроенный ограниченный API
читает локальные данные своего проекта; JS выдаёт предупреждение или запрет Save.
GIS-выборка и календарное месячное окно реализованы в APK и переиспользуются
пакетами; пространственные операции и нормативные таблицы пока не реализованы.
Первая проверка сообщает о прежних аудитах подрядчика с замечаниями за месяц.
Открытая форма/черновик закрепляют версию. Подготовка debug использует уже
слитые библиотеки и сохраняет номер версии приложения. Production APK с этой
возможностью ещё не опубликован.
[Контракт](../architecture/project-scripts.md).

## Отправка треков без повторного включения после регистрации UID

В форке track_send имеет default=true и доступен до регистрации. Runtime /registered
проверяется при доставке и не меняет намерение пользователя. Повторная отправка
через unique immediate/periodic WorkManager jobs продолжается после Stop/restart
для сохранённого workspace. Непринятые точки остаются sent=0; ACK пакета ограничен
его rowid, поэтому совпавший timestamp другой точки не означает успех.
Жёлтая отметка строки треков и общего sync использует один фоновый снимок только
при включённой отправке и подтверждении регистрации текущего server/UID.
До регистрации отметка скрыта; временный offline сохраняет прежнее подтверждение,
явный registered=false отзывает его. Official app f11d38f77e4caf1b569526c5f620b2ec513c5f9d,
maplibui d9f5241c0e8a4904b6359bba9fae4a56bd62dd33 и maplib
b8f3e3e6bf4bad56f8ce910c885ea6af1b898998 проверены 9 октября 2026.

## Уведомления синхронизации

Без активной сети ручной запуск форка сообщает «Отсутствует подключение к
интернету» до запуска очереди; при исчезновении сети диалог/уведомление ошибки
сообщает то же. При connected LAN/VPN проверка не требует внешней Internet validation.
Фоновая синхронизация аккаунтов и отправка треков ждут сети; guards перед
dispatch/queue/track packets закрывают потерю подключения после network constraint.

При сверке 2026-10-10 official `nextgis/nextgis_mobile_android` остаётся на
`f11d38f77e4caf1b569526c5f620b2ec513c5f9d`. Форк сохраняет выключенные по умолчанию
сообщения start/finish, но ошибка общей очереди уведомляет независимо от этой
настройки. Inactive progress и late callbacks закрытых sync-служб не возвращают
уже удалённый индикатор; основной process startup убирает orphan 519/520.
Тихий индикатор действует до завершения foreground-службы. В сборке 231
при запрете перевода из фона системный адаптер продолжает работу без него.
Описание поведения и проверок приведено в документах
[NGW sync](../architecture/ngw-sync-and-storage.md) и
[проверка уведомлений](../history/sync-notifications-verification-2026-10-10.md).

Для сборки с этими исправлениями app закрепляет fetched Merge Commit maplibui
#35 `795f2c681fbed53e0ef496775a10a05e1a6a7124`, содержащий GPS continuity и
network guards. Повторная сверка official app/maplibui/maplib 2026-10-10
подтвердила прежние upstream SHA, приведённые выше; это фиксация доставки,
без новых runtime зависимостей или повышения версии.

## Исправление chooser и автоматическая приёмка

FittedDialogs — fork UI fitting; он теперь распознаёт scrolling adapters и в
custom `setView`, сохраняя native bounded viewport. Это исправление fork
регрессии, без изменения editability или NGW wire contract. Сверка official
maplibui master: `29390d0331b9ef7cebcfadbc59d084c4de1e326c`.

Fork добавляет isolated opt-in verification APK, phone/emulator routing,
полную публикационную приёмку с source receipt и проверку разрешённого проекта
1403 с запросом замены при отсутствии. Обычные release identities/версии и
публичные серверные протоколы сохраняются.

Phone acceptance дополнительно выявила fork script-client гонку повторного
bind на Android 16. API 29+ теперь дают каждому QuickJS выполнению уникальный
isolated service instance; прежняя sandbox/host/wire isolation сохраняется.
Seven native script cases прошли на Samsung после исправления.

Fork test fixtures ожидают attached MapView с готовым текущим MapLibre instance,
явный synthetic fix и enabled creation action. Stateful map/sync cases получают
отдельный процесс и чистую verification базу; diagnostic restart chain сохраняет
данные намеренно. Legacy CI повторно выдаёт background location permission после
переустановки и denied сценария, а map/layers проверяет тем же runner. Эти
изменения стабилизируют проверку Android lifecycle и не меняют production GPS
permissions или поведение карты. Полный phone/emulator прогон подтвердил все
177 native cases и 36 chooser UI profiles; доказательства и границы проверки
приведены в [истории приёмки](../history/2026-10-14-layer-chooser-tests.md).

## Безопасный Stop и история треков

Ручная остановка через карту, меню и уведомление требует подтверждения.
Durable UUID защищает новый сеанс от старого диалога/уведомления. Прежние треки
без индивидуального цвета однократно получают сохранённые насыщенные оттенки,
собственные цвета остаются прежними. Линия уменьшена до 2 px со свечением 6 px.
Контракт: [track-controls](../architecture/track-controls.md).

## Прямые подписи видимых линий

Одна цельная подпись на текущую видимую часть LineString/MultiLineString поворачивается по преобладающему направлению видимых сегментов и может пересекать изгибы. Точка остаётся на линии; native styles/categories/zoom/collision и исходная геометрия сохранены. Обработка идёт в фоне после settle, без нового SQLite-чтения. Контракт: [visible-line-labels](../architecture/visible-line-labels.md).

Автоматический OS restart fallback и отдельный hardware render-stress gate
добавлены по MOB-02/MOB-03. Ограничения и точные свидетельства —
[разбор224](mobile-crash-224-2026-10-27.md). Публичная224 отозвана; приватная диагностическая сборка без
публикации не является обычным release PASS.

## Приватное исследование холодной отрисовки, 28 октября 2026

MOB-04: добавлен default-OFF локальный сборщик потребителей, включаемый только
`-PprivateResourceProfiling=true` в приватной сборке. Подробные tile wall/same-TID
CPU/counts, SDK frame/texture/buffer stats и процессная память сохраняются с явными
потерями/лимитами. Нативные allocations и CPU samples собираются отдельными
ограниченными окнами. Это диагностика, без долгосрочного кеша/изменения геометрии,
бизнес-данных или новой приёмки. Full/публикация остаются отложенными.
Контракт/ограничения: [производительность карты](../architecture/map-performance.md#приватное-исследование-холодной-отрисовки-28-октября-2026).
Порядок ручного сеанса: [runbook](../runbooks/manual-resource-profiling.md).

## Source-backed разбор существующих NGFP — 2026-10-30

Документированы действующие форматы legacy2.2 и форк-контракты required/cascade/draft, без изменения APK или объявления нового отличия upstream. Канонический default classobj/typeobj, nullable PostgreSQL и connected NGW Field.required имеют самостоятельные источники. TextEdit line cap сохранён как presentation scalar. Пины официальных producer sources и root clone source-fix acceptance принадлежат единому LISA owner report; native/tenant/deployed версия здесь не принимается.

## Lookup key-set и source-контракт цели — 30 октября2026

Собственный maplib сравнивает equal-count lookup через nonnull remote value:
новый ключ вызывает штатную замену содержимого кеша вместо null dereference.
Обработанные IOException/NGException/JSONException сохраняют прежний sync кеш;
valid-but-incomplete/silent partial snapshot остаётся UNKNOWN в существующем
Root AUDIT-TODO-NGW-PARTIAL-SNAPSHOT.
Кеш сохраняет объект, unchanged/reordered no-write и прежние failure/savefalse
ветви; retry/disk гарантии не добавлены. Отдельные9 App JVM PASS и BelkaRelease
source compile37с не подтверждают upstream delta, merged pointer или native NGW.
Подробности: [обмен и хранение](../architecture/ngw-sync-and-storage.md),
android-20261030-lookup-cache-regression и maplib-20261030-lookup-cache-keys.

Для выноса документация/source pins различают selected snapshot, текущую DB
строку/FID, device fix и camera; nearest facet выбирается в3857, после4326
обычная inverse-ветка эллипсоидальна, при nonconvergence есть sphere fallback.
Это уточнение existing реализации, без изменения default/boundary/restore policy
или утверждения новой функции official/fork. UI39/142/19 сохраняет старые
ожидания/F61; device/process/replacement policy остаётся в общем FID TODO.


## Текущий scoped NGW admission и save-signal —30 октября2026

Собственный Draft Core #63 отклоняет206 только в полном streamed pull без Range
и сборки диапазонов; другие2xx,404/transient/tracked routes, ранний push и prefix
cleanup прежние. Две lookup ветви теперь добавляют IO на false save при уже новой
памяти/одной записи/прежнем throws/equal-next no-write. Это локальная source-правка,
не новый upstream comparison, repin или сертификат полноты NGW/disk/retry.

Actual shared19/Core4+App15 GREEN, Belka source0/39с и set100/orderdifferent относятся
к текущим c0a4/ca59 и7d697/7ae829. Первый dry observer nativeunknown/NOT_PASS и
recovery сохранены; allgatesPASS нет. Исторические keyset9/37с, clock19/journal22/
storage21/prefetch12 не повторялись. Core Merge Commit до App pointer, затем обычный
выпуск; UI39/142/19/F61 и native/device/release границы сохранены.

Карточки: maplib-20261030-full-snapshot-http206,
maplib-20261030-lookup-save-failure и android-20261030-sync-admission-regression.
Полная recipe: [Core PR63](https://github.com/GeonicalSys/android_maplib/pull/63),
файл `update-reports/entries/maplib-20261030-full-snapshot-http206.md`.
[Точный контракт и открытые риски](../architecture/ngw-sync-and-storage.md).


## Safe user-facing NGW error delivery — source Draft30 октября2026

Fork сохраняет типизированную server cause через owned account/queue и выдаёт
resource-only explanation вместо потерянной причины/generic fallback там, где
cause положительно известна. Numeric IO/Parse policy сохранена у producers;
отдельно закрыт отсутствовавший final late-child project outcome. Это не новый
remote transaction/retry/idempotency protocol и не гарантия доставки notification.

Additive Core APIs: typed local result output, structured child-load result и
typed HTTP exception сохраняют старые checked/void/raw String callers. App владеет
safe notification/manual Intent; UI — browser/fill/form messages. Main Lisa/Belka
исходники общие, merged APK/device/locale/large-window результат NOT_RUN.
Library Merge Commit63/46 до App pointer/clock semantic review, затем обычный App86
Squash по отдельной команде. Новые local source tests не принимают committed F61/E66
как готовый APK и не закрывают неясные200/TUS/remote-commit/disk/restart риски.

Проверено в текущем source-срезе: Actual89 PASS/0fail/errors/skips: Core46 (37 API28 models+9 plain JUnit), App43 API28 models,11 XML10.995s, Gradle process0/BUILD50s. Reviewed153 actual task set and68 source/runtime inputs exact; all15 observed unit-owned PIDs settled absent. BelkaRelease Java/Kotlin source compile process0/BUILD59s (61.275s observed), actual100 task SET equals reviewed100 while order differs; CoreJava/UIJava/AppJava+Kotlin executed. Four Java JARs28/535/670/45 classes, required typed classes present and no dex/so/APK/AAB/AAR.68 inputs unchanged; all13 observed compile-owned PIDs settled absent. These are source/model results, not native/device/window/Service/SQLite/server/APK acceptance.
First85 remains historical NOT_PASS:81PASS/4assertFAIL/0errors/skips. One producer stale-cohort oracle8 was explicitly corrected to original knownSERVER|OTHER12; Core16/App13/all other fixture bodies stayed unchanged. Product repair was only the independent body-only422 gate preventing408 externalDB text from claiming server maintenance; retry classification unchanged. Literal4 independent old-source baseline3assertFAIL/1control/0errors and exact same6eb9 GREEN are separate, not89+4 methods.


## Spatial cache после local/NGW import — 30 октября2026

Fork сохраняет прежний RTree binary layout, но public clear сбрасывает size и
остаётся dirty для same-path save. Load privately resets clean и отклоняет частичный
или несовместимый header/actual Entry count/child kind без нового getAll allocation.
Fresh VectorLayer.create допускает только verified zero/zero index/table с cache identity/
data generation recheck; native/bulk/cancel guards прежние. Это не новый формат, не
модификация business data/schema и не гарантия произвольной same-count ID/envelope
целостности. См. INV-VECTOR-SPATIAL-CACHE-RECOVERY и Core usercard
maplib-20261030-vector-spatial-cache-recovery. Core29 фактически исполнен: исходный код —15 assertion FAIL/14 control PASS, после двух исправлений —29 PASS/0 failures/errors/skips; те же пять наборов и все Core test bytes/oracles сохранены. Это23 новые проверки (12 lifecycle +11 RTree) и6 прежних контролей (legacy1, concurrency1, spatial4):16 Robolectric API28 с технической SQLite и13 plain JUnit. Финальный запуск:5 XML/5.653s, Gradle exit0/BUILD40s (наблюдалось42.537s),105 входов неизменны во время запуска,10 собственных процессов завершены и отсутствие подтверждено. Финальная consumer source compile Belka: Gradle exit0, BUILD SUCCESSFUL in 1m 23s, 86.8108238s observed, 100 source-only tasks,120 inputs unchanged/all12 owned processes naturally stopped. Java/Kotlin source compilation; no APK/AAB/AAR/dex/NDK/install/publish or native Android/GPU/device acceptance. Receipt Q:\Codex\Scratch\lisa-ecosystem-depth-audit-20261029\evidence\resume-20261031-source-checkpoint\belka-resume-compile\final-result-source-stop.json SHA256 be7f54baa369662c2cd44a509c745fbc099f357a0df91c9a30a7d69a12008d1c. Это не55 PASS; App legacy25 PASS/1 path assertion не воспроизвёл обрезание подписей. Device/installed30/real GPX20wpt/NGW import/restart/native map acceptance не выполнялись.


###30 октября2026 — GPX из нижней панели трека

Обе марки используют Share выбранного track ID через прежний GPX exporter списка.
Действия переносятся по available width; XML-valid имя сериализуется как текст,
а path separators не выходят из отдельного export cache. Shared store/segment
порядок/MIME/URI grants/recording остаются прежними. Source/JVM и CPU-font модели
не означают installed/native/device/recipient acceptance или новый APK.

## Подготовка2ноября: прямые тайлы и перенос Debug

Read-only GitHub API сверка master2ноября: app
`6113485be698606240b9bc7f0740a18ecc084aaa`, maplib
`9f4e1884134783610136baaac1a317f71d93c618`, maplibui
`749c008ee8fe5cfc93452f9a27c832e7104cf145`. Это сравнение source,
без upstream merge. Наши direct SQLite/custom styles/editor/epoch контракты
сохраняются при удалении старого HTTP renderer и SDK connected override.

Клиент переноса подложек показывает phase/elapsed/bytes/tiles до завершения
локальной проверки и подключения. Cancel фиксирован вне scroll, queued cancel
освобождает lease, late/canceled updates игнорируются. Exporter/provider/URI
schema и Debug версия3.1.2.23 не меняются: нового companion APK не требуется
для этих client-only правок. Синхронная подготовка карты в старом Debug до
возврата URI остаётся отдельным местом наблюдения при реальном повторе.
Причина жалобы о10мин ожидания UNKNOWN, live перенос NOT_RUN.
Скомпилированы LisaDebug/LisaRelease/BelkaRelease и unit/native test sources;
новые JVM/native execution, Full, version matrix на финальных merged pins и
publisher gate ещё обязательны. Ни одна сборка не опубликована.
