---
title: app — Android-приложение Lisa/Belka
module_id: app
last_verified: 2026-11-16
---

# app — Android-приложение Lisa/Belka

## PERF-01: технические карты и наблюдение кадра

Perf01MapBenchmarkTest и tools/perf01_emulator_benchmark.py создают отдельные480/6480-object fixtures в verification APK, проверяют видимые исходные ID/подписи и измеряют новый процесс/возврат в живом provider. Ordinary APK startup, реальные проекты и энергия этим не принимаются. [Методика и адресная команда](../../docs/architecture/map-performance.md#perf-01-технический-baseline-на-эмуляторе); Related area perf01-map-baseline, телефонная матрица прежняя.

## Предупреждения при подготовке3.1.2.31

`ScrollableAlertDialogs` сохраняет полные заголовок и действия прежде
прокручиваемого сообщения. Общий алгоритм выделен из MaintenanceReminders;
MapFragment использует его для сообщения об экономии памяти, где native
проверка воспроизвела кнопку за границей тесного окна. Частота напоминаний об
обновлении/полной синхронизации и обработчики действий не меняются. Контракты:
`UI-RENDER-MEMORY-WARNING` и `UI-MAINTENANCE-REMINDERS` в общем UI registry.
Текущие результаты и ограничения — [подготовка выпуска](../../docs/reference/mobile-release-3.1.2.31-2026-11-01.md).

Знания о показателях и действиях карты начинаются с
[`../../docs/architecture/ui-contracts.md`](../../docs/architecture/ui-contracts.md)
и source-реестра `../../docs/registry/ui-contracts.json`. Они различают device
location, camera/viewport, selected feature, права записи и состояние доставки.
Сначала подтвердить producer/binding/условия по текущему коду; missing contract
исследовать и сохранить в этой же задаче. Source fingerprint требует review
при изменении, но не означает Android GUI-приёмку.

## Приватный сбор ресурсов карты — MOB-04, 2026-10-28

Только явный `-PprivateResourceProfiling=true` включает
`PrivateRenderResourceProfiler`; обычные сборки оставляют его выключенным.
Он не меняет rendering/cache policy, бизнес-данные, слои, координаты и Sentry.
Profileable/shell добавляет отдельный проверенный developer helper к приватной
копии release APK, основной manifest остаётся прежним.

Локальный JSONL `Download/LISA-Diagnostics/lisa-resources-<32hex-session>.jsonl`
создаётся новым MediaStore item. Включены идентичность процесса/сборки, BOOTTIME,
numeric scene boundaries без координат, числовые SDK frame stats, heap/RSS/CPU,
PSS и Graphics. SDK encoding/rendering seconds переводятся в milliseconds и
не называются GPU time или thread CPU. Aggregate memory и её vertex/index/uniform
подкатегории не складываются; отрицательные counters остаются invalid/unknown.
RenderedFeatureInfo и списки feature IDs/XYZ не запрашиваются.

Frame stats агрегируются раз в секунду, первый fully callback и ограниченное
число slow frames сохраняются отдельно. `fully`, camera-idle, SDK-idle и
returned-to-SDK различаются; они не принимают полноту бизнес-содержимого.
Writer работает в фоне: очередь до 512 записей/2 МиБ estimated data, файл до
64 МиБ, до 60 минут без wakelock (file limit может наступить раньше).
Первые ручные сеансы планируются примерно на 30 минут. Потери очереди, file limit, probe/writer/frame
overhead и интервалы сна явны. Итоговые maplib totals хранятся в footer вне
raw очереди с резервом 256 КиБ. Убийство процесса может оставить JSONL без
footer; такой сегмент неполон. При MediaStore failure приватный fallback явно
помечается `export_available=false`, это не успешный доступный export.
После первых 10 секунд и затем каждые 30 секунд writer сохраняет отдельный
bounded aggregate checkpoint вне raw очереди. Он сохраняет статистику до
последней полной записи при process kill, но не заменяет terminal footer.
Header сообщает фактическую process 64-bit identity, kernel `/proc/self/stat`
field22 start ticks и фактический `_SC_CLK_TCK`. Они связывают сегмент с PID без
округления и позволяют обнаружить PID reuse. Process start elapsed ms остаётся
контекстом, а не заменой kernel birth identity; недоступные значения — unknown.
В рамках одного session
предпочтителен один проект: scene/time correlation не устанавливает отдельное
владение нативной памятью каждого слоя или проекта.

Динамический STOP receiver существует только в приватной сборке, требует от
отправителя `android.permission.DUMP` и точное session ID. Он завершает сборщик,
не приложение. Удаление профилей, установка, cold start и external CPU/native
traces принадлежат developer tooling. Unit проверки границ, numeric conversion,
invalid counters, queue/storage failure не заменяют smoke на T40 или Full.

## Локальные SQLite phase timings — MOB-04, 2026-10-28

Ordinary app использует maplib `MapRuntimeDiagnostics.SqliteScope` и локальный
logcat `LISA-SqlitePhase`; нового app sender, preference, permission или UI нет.
Scope охватывает очередь IO, lock/gate/cache, SQLite attributes/BLOB/full
decode, style/clip/labels, PBF и Main dispatch без дополнительных reads.
Максимум16 active scopes/32 layer summaries,10s/слой и bounded writer; dropped
наблюдения, cancellation и недоступное timing явны. Только числовые
layer/source/content IDs и counts, без URI/координат/полей. SDK return означает
только Java provider return. Независимый tablet content-ready замер обязателен;
телефон787 не принимает фактический Collector1403 планшета.

39 focused maplib JVM tests PASS; normal build/tablet qualification проверяются
отдельно. [Протокол](../../docs/runbooks/automated-tests.md) и
[границы диагностики](../../docs/architecture/error-reporting.md).

## Ограниченный UID logcat verification APK — MOB-04, 2026-10-28

`tools/mobile_native_log.py` начинает непрерывный host capture перед native
instrumentation только для UID точного `com.nextgis.mobile.verification.debug`.
Сначала read-only определяется текущий Android user, затем package query получает
явный `--user`. Из substring-ответа выбирается ровно один точный app package;
известный instrumentation `.test` допускается отдельно, его UID не читается.
Дубликаты/конфликты/другие строки/несовпадающий user отвергаются. Logcat получает `--uid`, `-T1`, `-vthreadtime`, без очистки журналов
и whole-system capture. Caller передаёт новый owned output на Q.

Файл сохраняет первые2MiB и последние2MiB. Во время исполнения tail — bounded
disk ring; `capture.stop()` останавливает только свой host ADB client, join/close
reader, один раз упорядочивает tail и возвращает metadata с UID/path/times,
retained/dropped bytes, layout, errors и состоянием закрытия. Partial file остаётся
при ошибке; diagnostic outcome не меняет исходный native assertion. При start
failure caller получает только fixed code/type. Runner integration — отдельная
часть текущей задачи.14 fake-process unit tests PASS. На SM-A566B проверены
реальные current-user0/verification UID10426 и корректная остановка клиента;
пустой probe не запускал приложение и не доказывает сбор нового stack. Native05
ещё имел9 ошибок прежнего UID query; они сохранены. Production APK не меняется.

## Независимый PBF witness — MOB-04, 2026-10-28

Test-only `SqliteMvtEvidence` декодирует готовые bytes от SQLite provider без
encoder helpers и выводит counts Point/Line/Polygon и allowlisted свойства
технических FID31/62/99. Input≤4MiB, JSON≤12KiB; coordinates/geometry и произвольные
атрибуты не экспортируются. Это средство локализовать расхождение mapper/PBF/SDK,
а не отдельный тест или native PASS. Интеграция и запуск принадлежат NativeSQL
instrumentation test; production APK helper не содержит.

## OS trace после завершения сигналом — MOB-03, 2026-10-28

Restart fallback теперь запрашивает OS trace и для `REASON_SIGNALED` на Android11+.
`DiagnosticsTracePolicy` выбирает AUTO: прежний bounded parser распознаёт native
protobuf с crashing-thread frames либо текст прежнего ANR с main-thread frames.
Android может приложить восстановленный ANR к более позднему завершению по другой
причине, поэтому `association=may_precede_exit` не позволяет считать этот стек
доказательством причины сигнала. Reason/status остаются исходными; SIGABRT не
объявляется OOM. Null, IO failure и неизвестный формат различаются явно.

Предел чтения остаётся1MiB плюс один sentinel byte, до24 frames; registers,
memory/log buffers, open files и другие потоки не передаются. Чтение происходит
в прежнем restart worker, без изменений fatal handlers, ZIP metadata export,
процессного owner marker или durable ACK.16 unit cases прошли в fullbuild06;
реальная OS-проверка нового reason2 пути ещё не выполнена.

## Память карты — MOB-04, 2026-10-28

App использует библиотечную экономию кэшей по фактической свободной RAM,
системному порогу/OS low-memory state и Java headroom. Занятая память процесса,
RSS и native heap — только диагностика. Номинальные2GiB сами по себе не
вызывают предупреждение/замедление, а занятое другими приложениями устройство8GiB
может перейти к экономии по текущему остатку. `MapFragment` передаёт lifecycle текущего
MapView, включает/отключает SDK tile cache и принимает owner-fenced callback.
`RenderMemoryNotice` даёт одно автоматическое предупреждение за процесс,
включая другую карту/слой и Activity recreation; ручной статус доступен повторно.
«Повторить» пересматривает cache policy, без полной повторной загрузки всех
GeoJSON. Нет сохранённой настройки ограничений или записи visibility/data.

Rich Java features редактора, все исходные координаты и объекты остаются полными.
`NativeFeaturePayload` передаёт SDK отдельную компактную проекцию свойств без
дублирования уже заданных констант layout; сохраняет используемые paint/labels,
zoom gates, IDs/bbox/unknowns и line label fallback. Непустые polygon labels
получают только нужные label свойства. Текстуры штриховки уменьшаются только
до пиксельно точного повторяемого ARGB мотива. Geometry/style JSON, SQLite,
sync/outbox, draft и видимость не меняются; новые LOD и ID thinning не вводятся.

Local MVT сохраняет два worker/очередь16 и один builder при малом измеренном
свободном system/Java остатке. Coarse prefetch выключен; полный derived PBF read-only
слоёв имеет private disk limit32/128MiB,1024 файлов и4MiB на запись с
process/map/content/style ключом. Это не подкачка native heap. Неполный тайл
не становится200 или записью кэша; явный503 требует отдельной проверки SDK
recovery после освобождения памяти.

`MapRenderStressTest` проверяет отдельные6480technical polygons по65координат,
другой PID после seed,90s взаимодействия, реальные pan/pinch/recreate/heading
и current direct SQLite sources с пустыми global feature lists. Schema2 требует
все независимо ожидаемые полностью видимые FID из заранее известной сетки,
без смешивания Fill geometry с Point label anchors; offscreen/edge объекты
не получают выдуманных ожиданий. Итоговый таймер измеряется после workload,
а прежние logical VectorSource counters/receipts не принимаются. Это stress
живучести и полноты, не парный benchmark787 или доказательство отсутствия OOM.

Адресный Related `sqlite-marker` использует один прежний MultiPoint/custom-icon
метод, без дубля в Full. Failure artifact хранит исходный PNG с bounded encoded
cap2MiB и full-resolution global/local pixel counts в JSON; наличие этих данных
не означает PASS отображения значка и не меняет цветовые/пиксельные ожидания.

Профиль787 показал большой retained GeoJSONVT property payload, но высокий
уровень памяти не доказывает монотонную утечку. Внутренний index SDK остаётся
без добавленного eviction; порогов used/RSS и hard cap нет. Триггер223→224
и гарантированная работа2GiB не установлены. Точные sample доли и контракт —
[производительность](../../docs/architecture/map-performance.md), карточки
[cache economy](../../maplib/update-reports/entries/maplib-20261027-render-memory-budget.md),
[payload](../../maplib/update-reports/entries/maplib-20261028-native-geojson-payload.md),
[мотивы](../../maplib/update-reports/entries/maplib-20261027-pattern-exact-motif.md).

`RenderMemorySafetyTest` проверяет129 технических SQLite полигонов по65coords,
точные ID/Java координаты, native ID set и полный hash строк, warning across
recreation/second layer/manual status. Его8 component dialog profiles не
заменяют Full real-window matrix и не имитируют настоящий OOM. Related/Full
на устройстве/эмуляторе и финальный free-only A/B787 остаются незавершённой
приёмкой. Измерение experimentalec71 относится к прежней RSS-policy;
его результаты и ограничения приведены в контракте производительности. Эти правки
не выпущены; текущая документация не является разрешением публикации.

## Разбор завершений 224 — 2026-10-27

Явная отправка логов включает process-exits.json с ограниченной системной
историей основного процесса. Полный контракт и границы —
[диагностика](../../docs/architecture/error-reporting.md); подтверждённые ANR,
неподтверждённые вылеты 224 и проверки —
[разбор](../../docs/reference/mobile-crash-224-2026-10-27.md).
Related crash-startup проверяет пустые edit handles, линейку и OS/observer export
на изолированном эмуляторе. Рабочие данные пользователей не участвуют.

Автоматические Actions Android/docs переведены в manual-only по поручению
пользователя ради лимитов GitHub. Related/Full и docs/report impact выполняются
локально;6 прежних cloud-only real-window profiles включены в Full. Перед
публикацией нужен нынешний Full254 с `real_window_matrix`, старого gate мало.

Новая стадия по поручению пользователя: устранение выявленных блокеров и
публикация ЛИСЫ после зависимостей и свежего Full смартфона/планшета.
API30 проверки читают потоки без API33 методов и снимают диалог после attach.
Добавлен offline MVT метод Full (теперь254 метода); результаты прежнего
253-методного набора остаются историческими, новый Full ещё не принят.

Исходная приёмка 26 октября: Full09 смартфон/API36+AVD253/253 PASS; после отключения VPN
планшет/API30 завершил Full02:249 PASS/4 FAIL, missing/effective skips=0.
Три ошибки — API30 test capture/readers, одна — unresolved azimuth word wrap.
Код/набор253 методов после67f0125 не менялся. Отдельно подтверждён offline local
MVT defect, CIbbceec8 failed TrackUpload assertion не закрыт. Публикация заблокирована.
Состояние и ограничения: [квитанция](../../docs/reference/mobile-full-2026-10-25.md).
Новая исправляющая стадия: [квитанция выпуска](../../docs/reference/mobile-release-fixes-2026-10-26.md).

Track map-action fixture сохраняет фактическую точку pointer и Snackbar overlap;
Related track-map-actions проверяет одну полную последовательность действий.
Перед фоновой кнопкой подтверждаются только известные startup GPS/battery
warnings штатным ACTION_DISMISS; повторной инъекции потерянного pointer нет.

Blank-area gesture fixture использует некликабельную область вне Tabs,
а не предполагаемый пустым центр ScrollView. Проверки переключения и
сохранности значений не меняются; это не изменение production формы.

Adaptive form fixtures раскрывают контрол перед свайпом и проверяют полное
имя на default/320/280dp ширине. Accuracy graphics fixture изолирует heading,
ждёт камеру/сцену и сохраняет sample/radius diagnostics. Адресно пройдены
26 form cases на T40 Plus/API30 и 28 form/cursor cases на API36 AVD; текущий
Full остаётся отдельным обязательным этапом. Runner48 проверяет также owned
AVD cleanup перед PASS, явно выбранный policy-fixture input и его передачу
через verification UID в private files с проверкой SHA-256. Android/data
рабочего приложения и системные storage permissions не меняются.

Full сохраняет JUnit/native failures и завершает остальные независимые проверки;
ошибка остаётся FAIL даже после успешного повтора. Build/setup/transport failures
прерывают запуск. Offline sync fixture использует общий EmulatorNetworkFixture
с ожиданием готового Wi-Fi и восстановлением в finally; bounded budget учитывает
один штатный backoff, без изменения production SyncAccountWorker/constraints.

MaintenanceReminders предупреждает о недельной давности полного успешного sync
онлайн-проекта, проверки updater и известного обновления до/после загрузки.
Локальным картам sync не нужен. Offline/частичная отправка не обновляют часы;
новое издание не сбрасывает срок. Старой неизвестной истории дана неделя
наблюдения; нет выдуманного успеха. В постоянно живом процессе следующее
открытие через сутки повторяет review без нового фонового job.
Контракт: consuming docs/architecture/maintenance-reminders.md; Related maintenance.

MapFragment отменяет ожидающие SDK gestures до уничтожения MapView. Native
Related map-teardown проверяет линейку и три пересоздания Activity после тапа
при включённом strict mode; Full включает регрессию автоматически.

MapFragment выбирает трек обычным тапом, показывает TrackSelectionPanel и
сохраняет выбор скрытого трека при пересоздании. Инструменты очищают выбор;
Треки и все допустимые векторные объекты входят в единый выбор; визуальный
приоритет точек не исключает кандидатов. Related track-candidates / track-controls.
Контракт: `docs/architecture/track-controls.md`.

Текущий двухслойный образец трека: сердцевина 1.4 px / затемнение 73%, свечение
6.5 px / blur 3 / opacity .83. Native pixel expectations обновлены под этот
выбор; по новому поручению пользователя выполняется полный прогон смартфона, затем планшета.

## Штриховки, контуры и живой образец

Related styles включает native PolygonStyleRenderingTest, PolygonStyleEditorTest и PolygonStyleTileFallbackTest. Они проверяют actual pixels, сохранённые категории, lifecycle и 72 русских локальных профиля редактора с Save/Cancel. Full выполняется перед публикацией. Контракт — consuming docs/architecture/polygon-style-controls.md.

Высокие действия в прокрутке проверяются реальным касанием видимой области после стабилизации окна; отдельный регрессионный сценарий покрывает частичное обрезание кнопки viewport. Системная защита ввода Android сохранена.

## Проверки «Светлячка»

Related styles включает два новых native pixel/lifecycle случая и настоящий
редактор в 72 локальных конфигурациях крупного интерфейса. На явно выбранном
смартфоне используется только verification APK; системные настройки и рабочее
приложение сохраняются. Контракт — consuming docs/architecture/point-firefly.md.

Отдельный FireflyTileFallbackTest проверяет переход уже загруженного точечного
VectorSource к GeoJsonSource при выборе сложного стиля через штатный reload.

Production подготавливается к 3.1.2.31/225, Lisa Debug сохраняет 3.1.2.23/218.
Состав, проверки и незакрытые условия публикации:
[подготовка 3.1.2.31](../../docs/reference/mobile-release-3.1.2.31-2026-11-01.md).
По запросу 2026-10-23 собирается только подписанный Lisa Release; Belka APK
и публикация отложены. Проверки и состав — в consuming release runbook.

## Копирование, сдвиг и поворот

MapFragment предлагает копирование выбранного объекта в совместимый редактируемый слой с выбором категории, затем открывает новую форму. В MODE_EDIT доступен сдвиг/поворот жестами с неподвижной камерой и штатным Save/Cancel/Undo. Related feature-editing выполняет сценарии на изолированном эмуляторе; с явным PhoneSerial также на verification APK, PhoneOnly допускает только неподвижную phone-часть. [Контракт](../../docs/architecture/feature-copy-transform.md).


## Разбор GlitchTip 2026-10-23

`tools/glitchtip.py` подключается к собственному GlitchTip по сохранённой
несекретной конфигурации; пароль остаётся в приватном файле. Команды и закрытие:
[runbook](../../docs/runbooks/glitchtip-triage.md).
Подтверждённый local GET /tiles/...pbf 503 с queue_full/heap_headroom остаётся
в bounded MapRuntime journal. Неизвестные причины и remote HTTP failures сохраняются.
GPS snapshot v3 добавляет длительность текущей причины и разрывы проверок/сна;
обычный no-fix/acquisition/filter wait больше не отправляется как bug report.
Длительные сбои доставки GPS остаются с парным исходом.
Native scope сохраняет operation/phase; historical events получают близкую
по времени OS process_exit metadata только вне главного потока, с проверкой
имени процесса. На Android ниже 11 этих OS сведений нет.
Диагностика Android 11+ отдельно считает обычные завершения кэшированных процессов
по причинам OTHER и LOW_MEMORY. Прерванный обмен сохраняет системную причину
в записи попытки. Подтверждение восстановления требует полного обмена того же
проекта и учётной записи. Правила проверяются на частной выгрузке GlitchTip
через `tools/replay_exit_diagnostics.py` без отправки отчётов.
Компас библиотеки безопасно вращается без сервиса/оборудования вибрации.
Технический native regression `CompassTouchTest` доступен в verification APK.
На SM-A566B / Android 16 прошли четыре technical native checks: null-vibrator
touch rotation, transfer после DESTROYED Activity, ready-dialog actions в 36
configurations и network constraints. Это отдельный verification APK; реальный
production APK install, GPS/radio native suite и полный release gate не проверены.

## Настройка сектора точности компаса

В «Настройки → Местоположение» есть чекбокс «Показывать сектор точности
компаса» (`show_compass_accuracy_sector`, default false). Выбор сохраняется;
MapFragment применяет его при возврате на карту через
`MapDrawable.setCompassAccuracySectorVisible(boolean)`. Заливка и оба
контура переключаются вместе, выбранная видимость сохраняется при reload.
Расчёт и стили сектора сохранены для доработки. Стрелка направления, круг GPS
и синяя точка 5 dp с белой каймой 2 dp независимы от чекбокса.
Related `cursor` проверяет default off, включение/выключение после resume,
hot-add/lite reload, реальные rendered features и русскую подпись чекбокса
в обеих темах при крупном интерфейсе.

## GPS diagnostic episodes

Snapshot v4 сохраняет прежние причины, пороги,24-sample history, episode UUID и
парные recovery/cancel, добавляя время текущего rawGps измерения и пассивное
сравнение с системным GPS cache. RawGps может происходить из существующего seed;
это не точное время входа callback. Только при уже отправляемом recovery report
app читает системный GPS cache не более одного раза и сохраняет10 фиксированных
numeric/enum полей без координат, extras или текста исключений. Clock/read/
permission failures остаются явными unknown; старые replay события не получают
новое наблюдение задним числом. Ни классификация no-fix/callback_stalled, ни
retry, фильтр, recording/Network/precision leases/wake lock не меняются.
Показания usedInFix и более новый cache не устанавливают причину сбоя. Это
улучшение диагностики, не исправленная GPS-пауза и не выполненная vendor/native
приёмка. Контракт и границы синхронного чтения —
[диагностика GPS](../../docs/architecture/error-reporting.md#пассивное-сравнение-с-системным-gps-cache--29-октября-2026).

## Статистика использования

Release с локальным `usage.properties` передаёт модель/ID устройства,
аккаунты, состав проектов и даты открытий в отдельный серверный сервис.
Offline outbox сохраняет UUID/seq до подтверждения; Debug и verification
не отправляют production-статистику. Длительность работы не собирается.
[Контракт и ограничения](../../docs/architecture/mobile-usage.md).

## Отображение точности встроенного GPS

В нижней панели и круге карты встроенный GPS имеет нижний порог 3 м:
0,5 м отображаются как 3 м, 8 м остаются 8 м. Общий helper
`LocationDisplayAccuracy` не меняет `Location`, координаты, фильтры или запись.
Внешний input, native NMEA/mock GPS и Network сохраняют свои значения.
Related `-Area accuracy` проверяет панель и реальный круг MapLibre, неизменность
исходного fix и обе темы/ориентации при крупном интерфейсе.
В Full оба метода LocationOrbitTest получают отдельные process/workspace:
проверка точности не наследует renderer и камеру после Orbit smoke.
После переключения сектора smoke ждёт не только видимость layers, но и
сохранённую native geometry радиусом 56 dp, включая скрытый сектор.
На явно выбранном телефоне Orbit smoke вводит координаты и направление
только внутри изолированного verification APK. Проверки пикселей сохраняются.
ProjectSyncRunnerTest перед созданием синтетических проектов ждёт завершения
pending стартовой миграции подложек и активных workspace operations, до 30 секунд.
При повторном запуске основной процесс открывает карту в очереди MobileStartup.
Пока карта загружается, MainActivity показывает индикатор и откладывает
восстановление фрагментов. StartupMapNativeTest проверяет отклик окна,
его пересоздание и открытие карты после задержки. При первом запуске
начальные слои по-прежнему создаются до открытия главного окна.
VerificationTestRunner ждёт завершения постановки фоновых задач и проверки
журнала восстановления в этой очереди до создания тестовых проектов.
Только выбранный ProjectRecoveryColdSyncTest дополнительно снимает probe
ProjectRecoveryGuard до Application.onCreate и создания первой модели карты.
Область recovery-cold-sync проверяет фоновые SQLite/restore/delivery пути
без открытия Activity, на loopback и собственных данных verification APK.
Класс изолирован по методам и включён в stationary Related и физическую часть Full;
старые emulator-only сценарии и системные настройки устройства не меняются.

DefaultBasemapInitializer распаковывает настоящий mapnik.zip с 1436 записями
на отдельном worker в принадлежащий ему временный каталог. Главный поток
повторно проверяет исходные map/layer/path/URL/TMS identity, переносит готовые
верхние каталоги и сохраняет config; распаковка и cleanup остаются на worker.
ProjectOperationCoordinator LAYER_FILL lease удерживается до cleanup/finally.
Смена владельца отменяет публикацию; существующий OSM и уже загруженные tiles
не заменяются. Скрытый нижний OSM, URL и диапазон масштабов сохраняются.
На ожидание готовности вне главного потока отводится общий срок подготовки.
DefaultBasemapInitializerTest проверяет worker/main, отказ/замену владельца и lease;
DefaultBasemapStartupTest проверяет реальный холодный ZIP, heartbeat main, tile hash
и завершённый cleanup, без preseed или обхода production initialization.

Для отдельного DefaultBasemapStartupTest runner после реальных startup callbacks
запускает наблюдение ещё работающего bootstrap, сохраняя начальную карту и lease.
Счётчик archiveProgressRevision меняется на callback IProgressor.setValue;
значение setValue является суммой compressed bytes, а revision не считается числом entry.
Cold case повторно проверяет dispatch main, монотонный прогресс и завершение
настоящего ZIP: не более 30 секунд без прогресса и 120 секунд на весь cold test.
Для остальных сценариев общий срок подготовки на эмуляторе составляет 90 секунд,
на физическом устройстве — 30 секунд.

## Контакты и руководство пользователя

Вкладка «Помощь» в ЛИСА и БЕЛКА показывает geonical.system@yandex.ru,
https://geonical-system.ru/ и «Руководство пользователя» со ссылкой
https://wiki-geonical.ru/books/mobilnoe-prilozenie. Telegram удалён вместе
с обработчиком. «Связаться с нами» в «О программе» открывает
https://geonical-system.ru/contact/ во всех локализациях.
Проверка: Related `-Area help`, ссылки и крупный интерфейс в обеих темах/ориентациях.

## Одна подпись квартала в локальных тайлах

`DirectVectorTilesOfflineTest` проверяет технический NGW-backed SQLite слой
через прямой CustomVectorSource и native MapLibre. На границах тайлов и после
смены зума должна оставаться одна Point-подпись с исходным ID, glyph/fill/outline
pixels и общий source без дополнительного объектного слоя. Отдельно проверяются
live style edits без HTTP/classic перехода. На выделенном эмуляторе
сетевой fixture восстанавливает настройки. Для физического прогона по USB
оператор включает авиарежим и выключает Wi-Fi, тест проверяет отсутствие
подключения до и после сценария. Режим `manualOffline` требует отдельный verification APK.

## Общая история треков и проверки обычных стилей

«Мои треки» — общая история установки, одно служебное представление на карте.
MainApplication импортирует старые источники до открытия map helpers. Switch
во время записи запрещён. SharedTracksTest проверяет общую историю и native
отрисовку; VectorStyleRenderingTest использует обычные synthetic SQL/GeoJSON
слои и исключает configured vector tiles. Related styles добавлен в каталог.
Исправление переноса читает настоящий `layers.db` и повторяет пропущенную
историю рядом с новыми общими треками. Native SharedTracksTest проверяет все
поля исходника, remap незавершённого сеанса и pending Stop после обновления.
Графический fixture отключает стартовый geo-dialog и синхронизирует camera и
видимость underlay с моделью. CI использует Xvfb/Mesa host OpenGL вместо
SwiftShader, который не отображает проверяемые подписи.

## Немедленная отправка и часы открытого проекта

После обновления 230 приложение ставит отдельную локальную задачу защиты очереди для каждого проекта. Проверка сохранённых правок не зависит от флажка новых конфликтов или от расписания полного обмена. Для испытаний на собственных синтетических данных служит UpgradeRecoveryTest.

MainApplication восстанавливает LocalChangesWorker всех downloaded workspaces.
Отдельный worker отправляет saved edits/outbox без полного sync и без изменения
его времени. ProjectSyncRunner подтверждает clock только после полного успеха
owning project со всеми account/children и пустой готовой очередью. LayersFragment
показывает ProjectSyncState активной карты и явное отсутствие подтверждения;
не использует старый общий timestamp. См. project-synchronization-user-guide.

Азимут и вынос имеют отдельные layout_azimuth_panel/layout_stakeout_panel.
Первый содержит расстояние, магнитный азимут, склонение и коррекцию, без стрелки,
звука или точности GPS; live measurement запускает controller без звука.
Второй восстанавливает состав исходного выноса b4c860d (2026-08-15): стрелка,
расстояние, точность, стороны света без компаса, звук и Close. Магнитных чисел и
строки коррекции в окне выноса нет; compass guidance/пороги сохраняются.
Обе панели используют адаптивное вписывание и независимые видимые действия.

## Перенос карты и сброс настроек — MOB-02, 29 октября2026

`SettingsFragment` использует существующий `ProjectOperationCoordinator.PROJECT_SWITCH`
до любых изменений storage/reset: даже вычисление Android default directory может
создать папку. Занятый sync/fill/schema owner или walk оставляет прежнее состояние;
отказ не отменяет чужую операцию. Успешно взятый lease удерживается до завершения
worker и его UI callback, включая обычный отказ, отмену и освобождение ресурсов.
Это исключительное владение, а не ожидание после `ContentResolver.cancelSync`.

Preference change listener возвращает false также при принятой задаче: выбранные path/card
не сохраняются до результата. Worker проверяет exact captured map, запрещает новые
renderer requests и перемещает одну карту; затем сохраняет её actual path.
`MainApplication` проверяет поле mMap напрямую, без побочного создания карты через
getMap. Проверка cached path/owner и rebind выполняются под одним application
monitor. Card label берётся от фактического storage root, прежний label сохраняется
при отсутствии соответствия. Сохранённые preference keys и публичные void-входы
moveMap/resetSettings прежние.

Reset defaults, district/base layer setup и существующее удаление слоёв отложены
до окончания перемещения в запрошенный каталог и успешного commit actual path.
Обычный отказ или отмена после retirement перепривязывает UI только при совпадении
actual path, cached prefs и exact owner; Reset defaults/delete при этом не запускаются.
RESULT_OK для request777 означает перезагрузку Activity/drawable, а не успех переноса.
MapFragment также имеет identity-based onResume fallback, но тот же retired object
не восстанавливается этим сравнением. Неожиданные worker Runtime/Error сохраняют
прежнее распространение с завершением собственного lease, без mutating post callback.

На прежнем коде6 actual-body Robolectric-проверок дали5 FAIL и1 штатный PASS;
окончательные JVM-проверки и source compile фиксируются в
[карточке](../../update-reports/entries/android-20261029-storage-move-ownership.md).
Тестовые map/renderer/database probes не запускают GIS/SQLite engine или business
данные. AGP unit-resource archive нужен для Robolectric; ordinary APK, устройство,
Related/Full и реальный перенос не принимались.

Retirement — nonblocking cancellation/publication fence, не renderer DB drain.
`MapBase.moveTo` использует renameTo и может попытаться частично откатить файлы;
успех файловой миграции, durable prefs после false/restart и перенос registry,
очередей/черновиков отдельно не приняты. AOSP commit false следует за изменением
cache, поэтому actual cached path и durable path нельзя отождествлять. Эта доработка
не заменяет библиотечный clock fix и его отдельную Git-доставку.

## Проверка жизненного цикла вкладок

CascadingFormsTest переключает вкладку при уже сохранённом FragmentManager state,
возобновляет экран и проверяет реальную видимость новой страницы и прежний выбор
подрядчика. Закрытие сразу после выбора вкладки не оставляет транзакцию в очереди.
Сценарий входит в Related forms и физическую часть обязательного Full.

Related form-navigation повторяет весь класс в исходном порядке. Физические
свайпы ждут фокуса, завершения layout и стабильной видимой области; направление,
число жестов и проверки сохранности значений не ослаблены. При ошибке доступны
границы и горизонтальная прокрутка контрола/родителей. Это test-only ожидание,
а не изменение обработки жестов рабочего приложения.

## GPS после запуска и диагностика восстановления

«GPS в фоне» включён по умолчанию и запускает отдельный location foreground service
после открытия приложения. Гашение экрана и формы не снимают shared GPS lease;
через два часа вне приложения lease и тихое уведомление исчезают. Возврат
возобновляет получение, если сеанс не отключён действием уведомления. Выключение опции снимает только lease сервиса: открытые
экраны приложения, включая формы, продолжают владеть GPS через контроллер.
Track/Walk/stakeout сохраняют независимые lease.
Смахивание последней задачи завершает только автоматический сеанс. Действие уведомления отключает его фон до следующего запуска, сохраняя foreground lease и постоянную настройку; старые PendingIntent защищены UUID пользовательского сеанса.

Двойной Back на основном экране завершает задачу, а смахивание вызывает
onTaskRemoved службы: оба пути снимают только автоматические lease до нового
Activity start. Home сохраняет фоновый GPS. BackgroundGpsNativeTest проверяет
также сохранность настоящих TrackerService и WalkEditService после закрытия UI.
Долгое восстановление автоматически попадает в существующую очередь диагностики
с raw/filtered/GNSS/power snapshot. Сетевая точка между обновлениями остаётся
видимой с ±accuracy и приблизительным возрастом, сохраняя исходный timestamp.
Проверки: BackgroundLocationPolicyTest, BackgroundGpsNativeTest и native
LargeTextLayoutTest для возраста сетевого измерения и настройки местоположения.

Native Home/Back/recent-task probe читает Stage на main thread и допускает
прохождение промежуточного RESTARTED без ошибки getState. Графическая Orbit
fixture согласует сохранённую app camera с native viewport. Stop-dialog layout
ждёт OnDismiss и подтверждает единственный DOWN/UP на Cancel. Ui.tap проверяет
системное активное окно и повторно измеряет bounds только после отклонённого
до доставки DOWN; ошибка после принятого DOWN сохраняется. Все функциональные
assertions,254 метода и device routing сохраняются.


Завершение перетаскивания слоёв безопасно обрабатывает строку, ушедшую за
пределы видимой части списка, или обновлённый список. Если анимации не к чему
вернуться, жест завершается без падения: hover и ожидание прокрутки очищаются,
список остаётся доступен. Перестановки сохраняются прежним endDrag; порядок
модели и карты не меняется.

## Назначение

Общие панели и подписи адаптируются к крупному системному шрифту и display size:
перенос, понятное сокращение, затем локальное уменьшение при переполнении.
Азимут/вынос сохраняют X внутри доступной области, GPS-статус переносит значения,
а длинное название обхода — строку действий. Полный native Layout и реальные
touch targets проверяет `LargeTextLayoutTest`. Контракт:
[крупный интерфейс](../../docs/architecture/ui-accessibility.md).

Нижняя панель при обычном масштабе остаётся компактной: координаты/масштаб
в первой строке, GPS/спутники и точность — во второй. Когда координаты переносятся,
масштаб переходит к коротким GPS/точности и помещается с ними на одной строке.
Высота и скорость удалены.
Дополнительный 40 dp footer не резервируется. Значок MapLibre скрыт. При
включённом штатном слое OSM короткая строка «© OpenStreetMap» стоит у левого
края над статусом и поднимается над нижними панелями; линейка остаётся выше неё.
Текст лицензии MapLibre находится в диалоге «Лицензии». Прозрачные слоты свёрнутого меню добавления
передают карте тапы и жесты. Native LargeTextLayoutTest проверяет стандартную
высоту панели на разных DPI, полный touch stream и видимый плюс.

Нажатие на широту или долготу открывает «Копировать координаты» и «Поделиться координатами». `CoordinateActions` проверяет текущую позицию при открытии и выборе. Копирование помещает в буфер широту и долготу WGS84 с шестью десятичными знаками. Отправка открывает системный выбор приложения с текстом, доступной точностью и ссылкой на Яндекс Карты. До выбора действия данные остаются внутри приложения.

Ручной sync без активной сети сообщает «Отсутствует подключение к интернету»
до запуска очереди. При пропаже соединения диалог/уведомление ошибки использует
тот же текст. LAN/VPN не требует внешнего validated Internet. Обход продолжает
ожидать свежий GNSS после потери сигнала без автоматической паузы; пауза остаётся
явным пользовательским действием. Native `SyncOfflineAndWalkGpsTest` проверяет
реальный диалог, очередь, геометрию, point lock и сохранение ручной паузы.

Фоновая синхронизация аккаунтов и отправка треков ждут сеть без ошибки/багрепорта.
Guards перед dispatch/queue/upload закрывают отключение после network constraint;
recovery journal и SQLite sent=0 остаются для повтора при подключении.

EmulatorNetworkFixture работает только на изолированном эмуляторе.
При восстановлении Wi-Fi после включения адаптера оснастка один раз запрашивает
поиск сети. В течение 45 секунд должен появиться активный Wi-Fi.
Включённого адаптера или мобильного интернета для успеха недостаточно.
Перед следующим тестом восстанавливаются исходные настройки радиомодулей.
TrackUploadTest проверяет передачу трека отдельно от проверок записи.

BackgroundLocationWarningTest возвращает ограниченное приложение из фонового
состояния системной кнопкой Back. Внутренний broadcast ActivityScenario может
задерживаться при RUN_ANY_IN_BACKGROUND=ignore; тест по-прежнему ждёт RESUMED,
проверяет реальное предупреждение и отсутствие автоматической записи.

Сообщения о начале/успешном завершении синхронизации выключены по умолчанию
(`show_sync=false`); явный выбор пользователя сохраняется. Ошибка очереди
показывает понятное уведомление независимо от этой настройки. При успешном
переходе службы в режим dataSync тихий индикатор виден до её завершения.
Если Android запретил переход из фона, уже запущенный адаптер продолжает
работу без индикатора. Поздние события его не возвращают. При запуске
основного процесса убираются оставшиеся индикаторы 519/520, сохраняя ошибки,
GPS и остальные уведомления. `SyncNotificationsTest` проверяет lifecycle
на API 26/36 и на изолированном Android 16 эмуляторе.

Запуск локального журнала проходит через общий `LocalLogInitializer` без
фиктивного URL и повторной подготовки backlog к отправке. Локальные логи,
пользовательский формат и delegating crash handler сохраняются. Автоматические
HTTP 5xx в GlitchTip ограничены десятью минутами; первый отчёт сохраняет адрес,
query, HTTP headers/response и предоставленный контекст без маскирования.
`DiagnosticsPayloadLimiter` ограничивает размер/глубину данных; HTTP streams и
хранилища проекта для этого не читаются. Fatal и disk replay проходят прежним путём. NGFP сравнивается по
каноническому JSON, чтобы порядок ключей сервера не вызывал ложную ошибку sync.
Проверки: `DiagnosticsHttpPolicyTest`, `LocalLogInitializerTest`,
`LayerFormHashUtilTest` и emulator-only `DiagnosticsNoiseTest`.

В «Мои треки» отправка на сервер включена по умолчанию; UID можно зарегистрировать
позже, без повторного включения галочки. Жёлтая отметка общего sync и строки
«Мои треки» учитывает sent=0 только при включённой отправке и подтверждённой
регистрации UID на выбранном сервере. До регистрации отметка скрыта;
сетевой сбой у уже зарегистрированного трекера её не снимает. Точки остаются
на устройстве до регистрации и успешной доставки, включая остановленный трек.
Контракт: docs/architecture/ngw-sync-and-storage.md.

Одна кнопка «Измерения» со значком линейки заменяет отдельные кнопки линейки
и азимута. Она открывает компактное меню: «Линейка», «Азимут от местоположения»,
«Азимут между точками», каждый режим запускается сразу. Кнопка скрыта во время
редактирования/измерения и возвращается после завершения. Существующий
show_ruler_measuring выключает только пункт линейки, сохраняя оба входа азимута.

Карандаш, создание по местоположению и обходом после выбора слоя предлагают
конкретную категорию с символом из стиля проекта. MapFragment сохраняет явные
начальные значения в geometry draft, для фонового обхода — в WalkSessionStore,
и передаёт их штатной форме. Отмена категории точки освобождает point lock
и сохраняет текущую фоновую запись. Тип и его родители уже заполнены;
повторное восстановление формы сохраняет последующие изменения пользователя.
Контракт: [выбор типа](../../docs/architecture/feature-type-creation.md).
StandardFeatureTypesTest проверяет все 41 категории и связанные классы на
копиях стандартных форм и стилей без подключений и полевых данных.
CascadingFormsTest также проверяет видимую отмену для 40 категорий и понятное
сообщение при ошибке подготовки списка, без создания объекта.

NGFP-вкладки закреплены сверху и переключаются взмахом по содержимому. Общие
условные требования (`lisa_form_rules`) работают offline и перед Save/Back Save.
V2 добавляет visibility по тем же условиям: комментарий появляется при снятой
отметке, скрывается без очистки и восстанавливается из draft. Скрытые поля не
блокируют Save. Чёткие подписи, рамки, перенос названий и нижняя кнопка Save
применяются ко всем формам; FormAppearanceTest проверяет обе темы.
`ConditionalRequiredFieldsTest` проверяет маркеры, inactive fields, SQLite,
статический required, pin/recreate/durable recovery и повреждённые настройки.
[Руководство](../../docs/guides/form-behavior-user-guide.md).

Каскадные поля отображаются отдельно: каждый список имеет собственную подпись,
полную ширину и отступ. Старые сдвоенные элементы с декларативным каскадом
разворачиваются при открытии, без обновления серверной формы. Native regression
проверяет многократные свайпы над включёнными списками, флажком, комментарием
и пустой областью, сохранение выбора и исключение выделения текста/подписи.

В списке слоёв жёлтая точка отмечает несинхронизированные изменения конкретного
слоя. Она и общий индикатор sync обновляются из одного фонового снимка outbox,
включая удаления и скрытые слои. После подтверждённой отправки отметка исчезает.
Native `LayerPendingChangesTest` проверяет изоляцию слоёв, переиспользование
строк, поворот и удаление последнего объекта до очистки синтетического outbox.

Приложение использует встроенные зависимые NGFP-списки из maplib/maplibui;
`CascadingFormsTest` проверяет реальные UI/SQLite, очистку обеих ветвей,
черновик и восстановление после обновления метаданных. Пользовательский workflow:
`docs/guides/cascading-form-lists-user-guide.md` consuming root.

В выборе внешнего GNSS Bluetooth Classic/LE показывает последнее измерение
сигнала в дБм под именем устройства. −45 дБм сильнее −80 дБм; недоступное значение
подписано «Сигнал не измерен». Повторный поиск обновляет измерения, одинаковые
имена сохраняют отдельные строки и прежнюю адресную идентичность. Это Bluetooth,
а не качество спутникового фикса; USB/TCP не показывают RSSI.

Продуктовый Android-модуль: запускает GISApplication, предоставляет основной
UI и Map host, управляет брендами, preferences, release и self-hosted update.
Launcher и экраны intro/about получают иконку через flavor-ресурс
`app_launcher_icon`: Lisa использует `ic_launcher_lisa`, Belka — отдельный
`ic_launcher_belka` во всех пяти Android density buckets. PNG-символы точечных
стилей лежат в `src/main/assets/marker_icons/*.png`; имя файла без расширения —
id изображения в MapLibre. Карта использует MapLibre Android `13.7.1` с явным
OpenGL backend вместо Vulkan-default artifact.

Текущий production выпуск Lisa/Belka — `3.1.2.29` / `223`, сопряжённая
maplib — `3.1.2.29`. Lisa Debug и maplib debug остаются `3.1.2.23` / `218`.
APK version matrix выполняется после закрытия library/app PRs; в этом цикле
публикуются только Lisa Release и Belka Release, Debug не публикуется.

Внешний Pigo по BLE использует собственную пару UART-каналов и может получать
BESTPOSB без предварительного запуска PiMock. HUD сбрасывает старое качество
через 8 секунд без данных. Холодный старт Pigo/PiRat требует физического smoke.

## Основные сценарии

- Поля, отмеченные обязательными в настройках NGW-слоя, проверяются при Save
  и при сохранении через выход из стандартной/NGFP формы, в том числе offline.
  «Нет значения» считается заглушкой только при проверке обязательности;
  «не применимо» допустимо. После изменения флага на сервере нужна успешная
  синхронизация настроек слоя. Старые APK флаг игнорируют. Native
  RequiredFieldsTest использует синтетические формы и локальную SQLite.

- До ручной записи `TrackPowerWarning` проверяет политику GPS в энергосбережении.
  При ограничении на погашенном экране предлагает настройки батареи или явное
  продолжение. Resume и сообщение живого сервиса обновляют предупреждение;
  Doze «не спрашивать» его не скрывает. Настройки не запускают запись автоматически.
  Отдельный `BackgroundLocationWarning` проверяет эти ограничения при открытии
  карты и Resume без активного recorder, включая запрет фоновой работы и Doze
  оптимизацию. Полоса предупреждения с «Настроить» ведёт к соответствующим
  системным настройкам. При одном доступном действии системный запрос или
  страница открывается сразу; список выбора показывается только при нескольких
  ограничениях. Неизменная ситуация не повторяется до нового запуска;
  изменение ограничений вызывает новое предупреждение, устранение убирает его.

- GPS callback карты не проверяет незавершённые треки через SQLite: использует
  durable `track_recording_enabled` и фоновый incremental track reload maplib.
  Геодезия, частота координат и запись точек не изменены.
- При создании карты и возврате из системных настроек `MainActivity` проверяет
  геолокацию, доступ к учётным записям и legacy storage. Уведомления не входят
  в обязательную проверку: их разрешение запрашивается только при включении
  соответствующей функции в настройках. Повторный
  отказ ведёт к странице разрешений приложения. `GET_ACCOUNTS` не читает
  содержимое контактов; Bluetooth, background location и установку APK
  приложение запрашивает по контексту действия. Пока служба не создала трек,
  меню не утверждает, что запись идёт; явный отказ сопровождается предупреждением.
- запуск приложения и открытие карты;
- прямой импорт raster MBTiles и явный перенос локальных TMS-подложек из
  установленного старого Lisa Debug в активный Geonical-проект; «Новая подложка
  из файла» показывает имя файла и прогресс, не SAF document id; bridge проверяет
  оба package/signing certificate, не переносит project/account/vector/track
  data и не удаляет источник; перенос показывает текущий объём/тайлы, допускает
  явную отмену и подтверждённый выход, а после inactivity timeout один раз
  повторяет зависший source, не оставляя sync заблокированным; обновлённый
  pre-registry Debug не преобразует исходные папки до экспорта;
- сохранение отрисовки карты после возврата из настроек/другого приложения,
  выключения экрана и пересоздания view: `MapFragment` передаёт MapLibre полный
  lifecycle, освобождает старый native renderer и запрашивает repaint при resume;
  после фактического применения project style выполняется короткий continuous-
  render burst с presentation invalidation и камерой без смещения; recovery
  считается успешным только после реально исчезнувшего foreground, а оставшийся
  загрузочный foreground снимается без full style reload;
  все поддерживаемые версии используют `SurfaceView`, который умеет пересоздать
  потерянный EGL-контекст; на Android 8–9 выключен tile prefetch. Искусственный
  потолок 5/30 FPS и постоянный `CONTINUOUS` на Android 8–9 не используются:
  в покое renderer остаётся в `WHEN_DIRTY`, recovery на всех API — короткий
  burst и возврат к прежнему dirty-режиму. Позднее касание уничтоженного
  view отбрасывается до обращения к MapLibre;
- вращение карты двумя пальцами только после явного разрешения кнопкой рядом с
  текущим местоположением; состояние и bearing сохраняются, запрет возвращает
  север вверх, а разрешённый rotate начинается сразу при одновременном
  двухпальцевом касании и не отключается начавшимся pinch. Камера не опускается
  ниже `7.5`. Кнопка местоположения также возвращает север, поднимает zoom до
  `12`, если он был меньше, а без координаты переходит к охвату первого
  пригодного слоя, центрирует карту по нему и выставляет zoom `12`;
  все включённые raster-подложки доступны с zoom `7`, а режим фона карты
  «Светлый» использует сплошную заливку `#FFFFFF` без повторяемой текстуры,
  в том числе после переключения с нейтрального или тёмного фона;
- управление слоями, edit/walk/track через библиотеки;
- якоря подписей полигонов располагаются внутри заливки, а для MultiPolygon —
  внутри одной из его частей, с учётом отверстий;
- меню добавления слоя начинается с «Загрузить проект»: radio-список с
  разделителями и прокруткой, загрузка по кнопке; «Добавить слой NGW по
  URL» скрыт;
  это внутренний импорт мобильного проекта из каталога WebGIS `lisa` в наше
  приложение, без запуска отдельного Collector. Пользовательские списки и
  сообщения называют его мобильным проектом; API `collector_project`, resource
  IDs и keys остаются прежними. Связь меню, выбора `remoteId`, NGW GET и owning
  workspace закреплена в `UI-MOBILE-PROJECT-LOAD`; она отличается от выбора
  уже сохранённого проекта в `UI-PROJECT-CHOOSER`.
- в настройках карты «Не отключать экран» включён по умолчанию;
- обычные векторы обслуживаются прямым SQLite CustomVectorSource с bounded
  admission/cache/epoch guards; old render metadata не выбирает backend,
  локальный HTTP server удалён;
- новый скетч начинается сразу после выбора слоя: точка или первый узел линии/
  полигона ставится в экранную проекцию центра камеры, следующие узлы добавляются
  тапами; midpoint-вставка работает для линий, полигонов и линейки, дополнения
  касанием/overflow и дублирующей нижней кнопки `+` нет;
  кнопка формы активна после появления геометрии и проходит тот же путь
  проверки/сохранения, что верхняя кнопка «Сохранить»; повторное нажатие не
  открывает вторую форму; успешное сохранение нового или существующего объекта,
  включая подтверждение формы атрибутов, полностью завершает редактирование,
  снимает выделение и возвращает стандартный экран карты; Undo/Redo отменяет
  или возвращает одну реальную правку за одно нажатие и хранит до 100 изменений
  без служебных снимков выбора узла
  и callback-снимков, отличающихся только CRS; в инструменте измерения те же
  кнопки по одной отменяют и возвращают добавление или перенос точки активной
  MapLibre-линейки и сохраняют её состояние при пересоздании экрана;
- ручное создание редактируемых точечных, линейных и площадных слоёв, импорт
  редактируемого локального GeoJSON в WGS 84, включая стандартные записи EPSG:4326,
  и упрощённый импорт каждой координаты KML/GPX как отдельной точки одного слоя;
  выбор слоя для нового объекта не скрывает выключенные редактируемые слои, а выбранный
  выключенный слой автоматически становится видимым и сохраняет это состояние;
- вынос выбранной точки, линии или границы полигона показывает собственную
  стрелку, расстояние, Android-точность, звук и Close. Числовой магнитный азимут
  и коррекция находятся в отдельной панели измерений «текущее положение → точка»/
  «точка A → точка B», без звука, стрелки и GPS-точности. Геодезия WGS84 и WMM2025
  сохраняются; compass heading сглаживается круговым фильтром, без компаса
  стрелка выноса учитывает поворот карты. A/B и live-цель перетаскиваются;
  временная линия не записывается в проект. Пороги звука и отдельные GPS lease
  выноса продолжают работать при выключенном экране;
- обычный азимут и вынос не требуют Bluetooth-разрешений. При отказе Android
  запустить измерение приложение показывает сообщение, завершает live-режим и
  освобождает GPS, звук и уведомление; после выдачи доступа к местоположению
  измерение можно начать заново;
- карта показывает свежую позицию GPS (чип, mock или native NMEA) с кругом точности в метрах и
  сектором точности компаса (истинный курс, без коррекции выноса); ширина
  сектора следует за неопределённостью компаса, длина сохраняет 56 логических
  пикселей при смене масштаба. «Орбита-кольцо» оставляет прозрачное окно 21 dp
  с синей центральной точкой диаметром 5 dp и белой обводкой толщиной 2 dp. Синий обод утолщён наружу на 1 dp
  до радиуса 13 dp за счёт белого обода; внешний радиус 15.2 dp и тёмная кромка
  сохранены. Заливки GPS и компаса не перекрывают окно, поэтому небольшой
  точечный объект на текущем месте виден под курсором. Сектор имеет белый и
  синий контуры поверх полупрозрачной заливки. Курсор — кольцо и вращающийся по его краю
  треугольник: компас приоритетен даже на месте; без него используется курс
  движения, а на остановке остаётся круг. Heading старше 500 мс или UNRELIABLE
  сразу отключает сектор и переключает направление без нового GPS. Компас
  слушается только пока карта в foreground. Network — запас без GPS. Поддерживает approximate permission
  и скрывает позицию после 8 секунд без
  пригодных измерений. Resume читает snapshot общего источника записи, без
  возврата к координате выключения экрана. Трек и обход сохраняют GNSS чипа, mock приёмника или native NMEA;
  чип сглаживается с учётом остановок, пешеходов и автомобилей до 160 км/ч, mock и NMEA — как есть, не грубее 2 с / 1 м.
  Внешний GNSS читается из NMEA или ComNav BESTPOSB (Bluetooth Classic/LE, USB, TCP/IP) без Mock Location; HUD справа от компаса показывает фикс/плав/авто.
  Пока приёмник выбран, соединение переживает Home и выключенный экран.
  Общие → «Расширенное логирование» пишет GNSS/NMEA в HyperLog, включая координаты.
  Пропуски GPS разделяют трек на сегменты, а обход требует явного продолжения.
  `gnss_input` выбирает системный или внешний источник; старые переключатели остаются пояснениями.
  Кнопка человека под линейкой раскрывает «Пешеход» / «Пешеход + машина».
  Пешеходный трек пропускает движение быстрее 30 км/ч и автоматически продолжается
  новым сегментом после замедления. Повторное нажатие при записи сразу завершает её.
  Активный человек оранжевый, красная точка увеличена; режим сохраняется при перезапуске.
  Цвет различает запуск, подтверждённую запись и ошибку. При выключенной системной
  геопозиции Start сначала предлагает открыть настройки Android.
  См. [контракт GPS](../../docs/architecture/location-pipeline.md).
- crash recovery: запись трека возобновляется без диалога, затем recovery hub
  последовательно предлагает черновик обхода, обычной геометрии и формы атрибутов;
  пустой обход, чей сервис не подтвердил первый snapshot, очищается тихо, а
  реальный stopped/foreign-map owner предлагается продолжить, удалить или
  аварийно сбросить; подтверждённый сброс есть также в общих настройках и
  затрагивает только состояние обхода;
  восстановленный Polygon сохраняет заливку, внешнее кольцо и только реальные
  отверстия без удвоения узлов; после cold Continue дополнения обходом красный
  контур и заливка не мерцают, а Stop возвращает редактируемые вершины; раннее
  Continue ждёт принадлежности edit sources текущему MapLibre style, а вход в
  обход удаляет параллельный черновик обычного редактора того же скетча;
  восстановленные LineString/MultiLineString показываются без polygon fill;
  явный Discard после восстановления согласует форму/геометрию с редактором и lock именно её слоя; operation identity защищает новый сеанс от старого callback; карандаш строки ведёт к её владельцу либо снимает доказанно осиротевший lock;
  REL-03 сохраняет короткий журнал координат и пишет полный checkpoint на одном worker; Finish ждёт его барьер. Предпросмотр учитывает принятую последовательность сразу, а ошибка чтения журнала оставляет видимый owner без небезопасного завершения.

  ProjectRecoveryActivity откладывает refresh списка пока открыто подтверждение
  восстановления. Callback положительной кнопки входит в прежний restore, а
  dismiss асинхронно запрашивает обновление после callback. Это сохраняет
  active-work, workspace, busy/loading и host-lifecycle guards; форматы архива,
  исходник и отдельная активация копии не меняются. Детерминированный native case
  удерживает executor и вызывает refresh во время подтверждения; результат
  обновлённой приёмки ещё ожидается.

- редактирование геометрии: выход крестиком на нижней панели (`cancelEdits`),
  причём для нового объекта сначала требуется подтвердить удаление скетча; после
  подтверждения приложение возвращает сразу на карту, а не в пустую панель
  выбора действия; у линии/полигона выбранная вершина красная, а её следующая
  вершина и редактируемый сегмент в пределах той же части/кольца оранжевые;
- измерение площади линейкой всегда подписывается в гектарах;
- сохранение `GTMultiPolygon`: невалидный контур исправляется в один
  многокомпонентный feature до единственной формы атрибутов; простой Polygon и
  линии автоматически не исправляются; ручной MapLibre-конвертер сохраняет CRS
  контейнера и колец; одноточечный/слишком короткий контур останавливается до
  repair с сообщением «Недостаточно точек»;
- невалидный обычный Polygon остаётся в редакторе; самопересечение получает
  отдельное сообщение «Обнаружено самопересечение», а не ложное «Недостаточно точек»;
- идентификация объекта: список совпадений и верхняя панель используют
  `feature_label_field`; форма атрибутов в нижней панели доступна только если
  слой допускает редактирование (`isEditingAllowed`); map identify включает
  только видимые слои независимо от old render metadata;
- выбор и переключение проектов по списку только из имён: строка выбирает
  radio, «Открыть» открывает карту, «Отмена» оставляет текущий проект; раздел
  «Настройки → Проект» с Web GIS-реквизитами, созданием пустого local workspace,
  локальным переименованием и удалением локальной копии; создание и активация
  выполняются под одним lease, а при сбое прежний workspace восстанавливается
  до удаления неактивного stage. Чистая установка до
  первой карты уже имеет активный «Локальный проект», а обновление один раз
  добавляет туда прежние standalone-слои без удаления их исходной копии;
- сохранение «Мои треки» наверху списка слоёв при создании и открытии карты;
- сохранение дефолтного `OpenStreetMap Standard aka Mapnik` внизу списка каждой
  карты, включая новый Collector workspace;
- завершение batch import только после фактического MapLibre style/source apply;
- продолжение незавершённого Collector import только внутри записанного project
  UID: чужой workspace не получает его SQLite-таблиц, а после возврата удаляются
  только app-marked unpublished layer stages; legacy unmarked каталоги остаются;
- индикатор синхронизации всё время видимого lifecycle двусторонне сверяется с
  worker/lease state: запускается либо останавливается даже при пропущенном
  start/finish broadcast; вокруг иконки кольцо без процентов отражает взвешенные
  слои и реальные фазы push/download/apply, скрывается вместе со spinner;
- при втором подключении к ВебГИС список слоёв временно показывает номер
  попытки. Затем снова видна дата полного обмена открытого проекта. Тот же статус
  передаётся в действующие уведомления ручной и фоновой синхронизации.
- проверка несинхронизированных правок для точки на sync-кнопке выполняется
  последовательно в фоне, а результат старой карты или уничтоженного view
  отбрасывается. Чужой early finish не останавливает spinner/foreground worker;
- длительное нажатие sync-кнопки с подтверждением перепроверяет пропущенные
  серверные геометрии, обходя часовой checkpoint `SYNC_NONE`; обычное нажатие
  сохраняет стандартный режим и всё ещё получает новые server counts;
- ручная и scheduled синхронизация по умолчанию обходят все загруженные проекты; общая настройка может ограничить их открытой картой;
  все account обрабатываются одним serial foreground worker под одним lease,
  без параллельного дублирования через `ContentResolver.requestSync`; повторный
  запуск отклоняется. При попытке переключить, создать, переименовать или удалить
  проект, загрузить слой или подложку во время sync приложение предупреждает и
  предлагает корректно прервать её. Read-only сетевое ожидание закрывается сразу,
  tracked apply откатывается транзакцией, а один уже отправленный server write
  получает однозначный ответ перед освобождением lease. Запросы во время
  fill/rebuild по-прежнему ждут завершения фоновой операции;
- перед account sync приложение безопасно сводит старые managed-дубликаты слоя
  к одной копии только после backup и только при отсутствии pending changes;
  edited-копии блокируют sync без автоматического удаления;
- ручной и системный sync используют `dataSync` foreground execution, а
  durable marker после process death запрашивает повтор только для того же
  account/workspace; clean finish снимает marker;
- массовый incremental pull не создаёт построчные spatial-cache уведомления:
  R-tree перестраивается один раз, а style props применяются к отдельному
  snapshot, не к live MapLibre feature;
- полный untracked snapshot потоково применяется из временного файла одной
  SQLite-транзакцией, отдельные невалидные геометрии пропускаются без удаления
  их прежних локальных копий, а MapLibre получает один reload после account-pass;
- добавление vector/raster NGW-слоя по прямому URL, включая проверенный guest fallback;
- получение ресурсов, подготовленных desktop QGIS-плагинами, только через
  NextGIS Web/Collector или явный import поддерживаемого portable artifact, без
  чтения desktop workspace;
- настройки приложения и Android permissions/services;
- фоновая проверка Lisa/Belka updates раз в шесть часов и проверка после запуска;
  загрузка по Wi-Fi и мобильному интернету без роуминга с продолжением после обрыва;
  проверенный APK сохраняется во внутренней папке приложения и предлагается даже
  offline: «Обновление готово» с одной кнопкой «Установить». После отмены в Android окно возвращается;
  с продолжением после выдачи Android-разрешения;
- экспорт/очистка сохранённых layer backups.

UX-06: очистка журнала и резервных копий находится в общих настройках, раздел «Обслуживание». Непостоянные Preference-действия используют MaintenanceActions без зависимости от MainActivity; Cancel/Back ничего не удаляют. Очистка затрагивает только HyperLog/LogFiles или LayerBackupManager root, не проекты, вложения и очередь. Повторная очистка пустого хранилища безопасна, ошибки удаления не выдаются за успех. Экспорт и квота сохраняют прежние маршруты.

## Ограничения

- Geonical не может читать private storage Debug напрямую. Перенос доступен
  только после установки совместимой Debug bridge-сборки с прежним сертификатом
  и только в уже выбранный активный проект. Версии `3.0.3.2`/`3.0.3.3` не дают
  надёжной source-project identity для автоматического сопоставления.
- Export provider отдаёт только перечисленные локальные TMS-подложки через
  read-only content URI; accounts, credentials, registry, vector layers, tracks
  и feature data не входят в контракт.
- Cross-package stream может быть отменён пользователем или watchdog после
  отсутствия новых байтов; это завершает worker и освобождает lease до следующей
  операции с проектом.
- `lisa` и `belka` — отдельные product flavors.
- `app`, `maplibui` и `maplib` должны разрешать один MapLibre backend:
  `org.maplibre.gl:android-sdk-opengl:13.7.1`; generic `android-sdk` версии 13
  использует Vulkan и возвращать его в production нельзя.
- `MapFragment` должен реализовывать актуальный `MaplibreMapInteraction`.
- Каждый созданный MapLibre `MapView` должен получить согласованную пару
  `onCreate/onStart/onResume` и `onPause/onStop/onDestroy`; старый view нельзя
  оставлять привязанным к `MapDrawable` после `onDestroyView`.
  `maplibre_renderTextureMode=false` на всех API; на API 26–28 tile prefetch
  выключен. Потолок FPS и постоянный `CONTINUOUS` на Android 8–9 не
  используются.
- Не дублировать GIS model/storage из `maplib`.
- Не читать `Q:\standart_profiles`, `variables.py` или QGIS plugin mirrors:
  межпроектный runtime contract — NGW API/Collector либо явный portable import.
- Self-hosted update принимается только для того же flavor/application/signing
  identity и с увеличенным versionCode. На Android 9–10 пустой archive
  `SigningInfo` дополняется legacy `signatures`, после чего сертификат всё равно
  сверяется по SHA-256 с manifest и установленным пакетом.
- Ожидание специального разрешения на установку хранится как одноразовый
  app-private pending manifest; после возврата manifest и APK проверяются снова.
- Production version принадлежит `defaultConfig`; Lisa Debug переопределяет
  version через `androidComponents.onVariants`. `versionCode`/`versionName` в
  `buildTypes` запрещены на AGP 9.x.
- Update repository использует ветки `lisa`, `belka`, `debug` непосредственно
  под `https://apps-geonical.ru/lisa-mobile`; сегмента `stable` в URL нет.
- Для каждого build variant один account type обязан одновременно использоваться
  в runtime `MainApplication`, `AccountAuthenticator` и `SyncAdapter`; release
  использует `com.nextgis.account.geonical`, debug — `com.nextgis.account.debug`.
- Реальные DSN, client secrets и signing credentials не входят в docs.
- GlitchTip получает автоматические error reports со stack/device/version и
  структурированными стадиями работы. SDK cache сохраняется при offline/5xx;
  WorkManager повторяет отправку без открытого экрана. Screenshots, view hierarchy
  и performance payloads отключены. [Доставка](../../docs/architecture/error-reporting.md),
  [руководство](../../docs/guides/bug-reports-user-guide.md).

## Диагностика

Slow/blocked touch queries и local tile pressure имеют bounded map_runtime
снимок, независимый observer и private journal для AppExitInfo после restart.
Local 503 указывает queue_full/heap_headroom и request id. Sync queue failure
сохраняет первопричину, этап, объём очереди и доступное место; данные очереди
не удаляются. [Контракт](../../docs/architecture/error-reporting.md).

Открытые GlitchTip issue и подтверждённые границы диагноза:
[разбор 2026-10-13](../../docs/reference/glitchtip-triage-2026-10-13.md).
У старого Debug AppExitInfo проверять source revision отдельно от времени доставки;
handled HTTP/permission report не считать uncaught crash.

- Карта/слои: сначала проверить callbacks `MapFragment` и состояние
  `GISApplication`, затем rendering docs.
- Чёрная карта при видимых Android-кнопках после возврата с другого экрана:
  проверить последовательность `MapLibreMapView.onStart/onResume`, первый кадр
  после resume, `MapLibre render recovery started/completed`, последующие
  `onPause/onStop/onDestroy` и отсутствие старой ссылки `MapDrawable` на
  уничтоженный view. `completed` не должен содержать одновременно
  `fully=false` и `loadingForeground=true`. Запись
  `cleared stale loading foreground` означает, что
  project layers уже были применены, но MapLibre не снял свой loading foreground
  после ограниченной серии repaint.
- На Android 8–9 после recovery не должно быть постоянного `CONTINUOUS` и
  `setMaximumFps`; в логе остаётся `tilePrefetch=false` и общий burst
  `MapLibre render recovery started/completed`.
- Полностью чёрный экран вместе с Android-панелями на Android 8–9: проверить
  `onLowMemory`, системные `GL_OUT_OF_MEMORY`/`EGL_CONTEXT_LOST`, запись
  `MapLibreMapView renderer=SurfaceViewMapRenderer` и `tilePrefetch=false`.
  `TextureViewMapRenderer` на этих API является неверной конфигурацией: его
  render thread не пересоздаёт surface после потери EGL-контекста.
- Crash `No Vulkan compatible GPU found` при открытии карты означает неверный
  MapLibre runtime artifact: штатный APK использует OpenGL и не требует Vulkan.
- Карта не вращается: проверить состояние кнопки вращения рядом с геолокацией и
  `map_rotation_enabled`; запрет вращения является штатным значением по умолчанию.
- Кнопка геолокации не перешла к слою без GPS: проверить, что хотя бы один слой
  имеет конечный и инициализированный `GeoEnvelope`; пустой проект сохраняет
  обычное сообщение об отсутствии местоположения.
- Неправильный бренд или launcher: проверить `app/build.gradle`,
  `app/src/<flavor>/res/values/launcher_icon.xml`, соответствующие
  `drawable-*` flavor resources и manifest metadata.
- Version change: запускать `tools\verify-apk-version-matrix.ps1`; не определять
  версию debug по basename APK.
- Update отклонён: проверить schema, branch/channel, identity, version,
  versioned URL, size/hash/certificate и доступность branch manifest; не
  отключать проверку для обхода ошибки. Запись `Updater APK validation rejected`
  показывает этап отказа; нулевое число archive certificates на Android 9–10
  означает сбой обоих PackageManager-представлений подписи.
- Обновление не предложено: сопоставить `Updater startup` (restore, focus,
  busy/companion, retry) и `Updater check`/`Updater manifest` по `id`. Журнал
  содержит branch, текущую/серверную версии, active/internet/validated и transports,
  HTTP status, elapsedMs и exception со stack trace. Нет системного VALIDATED —
  запрос всё равно выполняется при active+INTERNET; результат даёт сам сервер.
  Неудачная/отложенная попытка сохраняется до валидного результата; повторы
  выполняются только в resumed окне с фокусом через 10/30/120/300 секунд, после
  изменения сети или Resume — через 2,5 секунды. Bundle completion принимается
  только в том же процессе; rotation не повторяет уже показанное предложение.
  Очищенный ошибочный/устаревший pending manifest не подавляет новую проверку.
  Проверки: `StartupUpdateCheckSchedulerTest`, `AppUpdateNetworkStateTest`,
  `AppUpdatePendingInstallationTest`.
- После выдачи разрешения update не продолжился: проверить
  `AppUpdateManager.resumePendingInstallation()`, `app_update_state` и вызов из
  `MainActivity.onResume()`/`SettingsActivity.onResume()`.
- Collector переключается неверно: `CollectorProjectRegistry` и project UID/map
  path, а не только UI dialog.
- После зависшего/оборванного Collector fill появились лишние `layer_*` или
  таблицы другого проекта: проверить project UID import journal, parent target
  group, `.layer-fill-partial` и обе `layers.db`; автоматически очищаются только
  новые помеченные unpublished stages, не legacy каталоги.
- После чистой установки нет «Локального проекта» или старые ручные слои не
  появились в его workspace: проверить ранний вызов
  `ensureInitialLocalProject()` до `GISApplication.onCreate()`, migration marker,
  `project.json` и наличие исходной `default.ngm`.
- Переключение, загрузка слоя или подложки во время sync: проверить
  предупреждение `ProjectSyncInterruption`, отмену foreground/manual sync,
  освобождение lease и продолжение исходного действия только после остановки
  worker. Запросы во время fill/rebuild должны оставаться отложенными.
- Импорт Collector во время sync показывает предупреждение с возможностью
  прервать sync; до освобождения lease новая запись проекта не создаётся.
- Удалённый проект исчез, но показана ошибка: fallback-карта не должна повторно
  открываться executor-потоком удаления; переход на `MainActivity` открывает её
  в UI-потоке после успешного результата.
- Вылет `notify_insert → GeoEnvelope.width/GeometryRTree`: это регрессия bulk
  incremental pull; проверить единственную итоговую cache rebuild и отсутствие
  `LinkedTreeMap` ошибок при обновлении style.
- Удаление проекта затронуло Web GIS: это регрессия — штатный путь удаляет только
  active workspace после backup gate и не вызывает remote delete/account API.
- «Мои треки» оказался внизу: проверить прямой порядок `LayerGroup` и
  `MainApplication.checkTracksLayerExist()`.
- Курсор положения движется, но линия трека не появляется: сначала проверить
  `TrackerService.onStartCommand`. Если до Stop нет фактического Start и
  `accepted=0`, это lifecycle запуска сервиса, а не отбрасывание GPS-фильтром.
- Форма точки поверх активного обхода восстанавливается первой по UUID владельца.
  Проверить `MainActivity.maybeOfferCrashRecovery()` и `WalkSessionStore`; старый
  part-only обход отдельно проходит legacy adoption.
- После crash пропала линия из обычного редактора: проверить HyperLog-события
  `MapFragment mode`, `GeometryDraft saved`, `CrashRecovery` и
  `GeometryDraft resumed`; координаты в журнал намеренно не попадают.
- Crash `GeoJsonSource.setGeoJson` сразу после раннего Continue означает регрессию
  current-style readiness: в журнале сначала допустим `renderer attach deferred`,
  затем обязателен `renderer attached after style load` без второго recovery prompt.
- Трек или обход перестал расти в автомобиле: проверить причины
  `LocationTrackFilter` и наличие свежего GNSS. Network никогда не записывается;
  проверить пригодность следующих fix и автоматическое продолжение обхода после
  потери GPS; ручная пауза сохраняется до явного Resume.
- Вынос молчит или показывает «Ожидание GPS»: проверить возраст fix, provider/mock-флаг,
  системную громкость навигации, уведомление активного выноса и owner lease частого потока;
  accuracy mock GPS отображается, но не блокирует звуковую зону. Координаты и расширенные
  поля mock `Location` в прикладной debug-журнал не записываются.
- Save восстановленной формы упал после успешного insert: проверить
  `FormSave result ready`, `FormSave result received` и разрешение `layer_id`
  из активной карты; cold restore не должен требовать старый `mSelectedLayer`.
- Форма предлагается сразу после успешного Save: проверить terminal guard
  `ModifyAttributesActivity.clearFormDraft()` перед последующим `onPause()`.
- OSM исчез из Collector-проекта или поднялся выше остальных слоёв: проверить
  `MainApplication.ensureBaseOsmLayerAtBottom()` и индекс `0` активной карты.
- Sync завершён в журнале, но иконка продолжает вращаться: проверить
  `NGWSyncService.isSyncStarted()` и reconciliation в `LayersFragment`; состояние
  адаптера не должно зависеть от доставки broadcast. Кольцо прогресса читает
  `NgwSyncProgress.snapshot()` и не показывает проценты.
- Полевые точки выбираются, но появились только после restart: проверить
  completion post-fill reload и `MapLibre post-load verification`; pending-флаг
  очищается только из `MapFragment.setMapLayersLoaded()`.
- Объекты выключенного векторного слоя доступны по тапу и долгому нажатию.
  Выбор использует исходные геометрию и атрибуты и сохраняет видимость слоя.
- Самопересекающийся мультиполигон не перешёл к форме: проверить
  `MultiPolygon geometry repair failed`; при отказе пользователь должен остаться
  в редактировании геометрии без частично созданного объекта. Сообщение
  `converted repair is empty or invalid` для обычной «бабочки» означает
  регрессию передачи CRS.
- URL не импортируется: проверить parser, совпадение server URL с аккаунтом,
  response code, тип ресурса и `data.read`; отсутствие `data.write` — read-only,
  а не ошибка импорта.
- Локальный GeoJSON сообщает о неподдерживаемой системе координат: проверить
  `crs.properties.name`; отсутствие `crs`, CRS84 и распространённые имена
  EPSG:4326 являются WGS 84 и должны импортироваться.
- На Android 16 локальный GeoJSON дошёл до SQLite, но импорт прерван сообщением
  о safety level/transaction: проверить порядок bulk-write PRAGMA в `maplib`;
  настройки БД должны применяться до транзакции.
- Ручной или импортированный локальный слой нельзя редактировать: проверить его
  `is_editable` в конфигурации; для нового обычного слоя значение должно быть `true`.
- NGW-слой стал read-only после простого просмотра свойств: направление sync не
  должно меняться от начального события списка; managed Collector-слой с
  разрешённым редактированием можно вернуть из «только с сервера» в режим «в
  обе стороны» без удаления.
- KML/GPX не загружается: проверить расширение документа и `CoordinatePointParser`.
  Поддерживаются KML `coordinates` и GPX `wpt`/`rtept`/`trkpt`; пустой или
  повреждённый XML должен дать обычное сообщение и не оставить неполный слой.
- Веб ГИС принимает логин, но не появляется: сверить merged-значения
  `nextgis_accounts_auth`, `nextgis_accounts_auth_type` и runtime account type.
  Локальный отказ `AccountManager` должен оставить форму открытой и попасть в HyperLog.

## Проверки

`StakeoutForegroundServiceTest` проверяет настоящий Android foreground lifecycle
без Bluetooth: фон/Stop, синхронный отказ, быстрый restart, stale requests и
восстановление старого Intent без GPS/audio. Второй запуск с отозванными Fine и
Coarse permissions проверяет асинхронный отказ и освобождение GPS lease/listener.
Только изолированный Android 14+ эмулятор; CI выполняет оба режима.

Структурированный список: [manifest.yaml](manifest.yaml). При изменении app API
или общих resources обязательны обе release-сборки; при изменении версии —
полная debug/release version matrix.

Экспорт трека идёт через FileProvider: URI MIME `text/xml`, share Intent
`application/gpx+xml`. `ExportFileProvider` отдаёт `text/xml` в `getType` и
anonymous lookup, чтобы получатель не дописывал `.bin` или `.null`. MAX может
показать `.gpx.xml`; QGIS такой файл открывает.

## Независимый обход и создание точки

Телефон, landscape и планшет используют единый `layout_map_content`:
кнопка трека и панель обхода обязательны во всех конфигурациях. `MapControlRail`
перекомпоновывает инструменты в столбцы справа по фактической высоте view,
включая поворот без пересоздания Activity. Меню создания раскрывается влево
в отдельной нижней строке; компактная панель обхода прижата к низу карты,
слева от инструментов, и временно поднимается при раскрытии меню создания.
При достаточном месте панель — одна строка: название слоя и три значка
«Сохранить», «Пауза/Продолжить», «Отменить». Все нажатия требуют подтверждения;
назначения доступны по долгому нажатию и для TalkBack. Естественные цели — 48 dp;
длинное название переносится над действиями, которые при необходимости тоже
переносятся. После вписывания проверяются реальные области нажатия. Тематическая поверхность,
скругление и цвет основной кнопки соответствуют ЛИСА/БЕЛКА. Сообщение появляется
только при ошибке сохранения или блокировке управления создаваемой точкой.
Точность GPS и выпадающее меню отсутствуют.
Регрессии структуры resources и расчёта столбцов проверяются unit-тестами;
реальные нажатия и повороты требуют device smoke.

`MapFragment` возвращает обычные меню после передачи геометрии сервису,
подключает пассивный preview и отдельную `WalkRecordingPanel`.
Preview обновляется также прямым получателем событий сервиса и при `onResume`,
поэтому наличие или видимость панели не управляет показом записанной геометрии.
UUID точки записывается до выбора слоя; все walk-команды остаются закрыты до Save/Cancel.
После подтверждения дискеты сервис завершает запись, затем автоматически открывается
форма атрибутов. После подтверждённого FINISHED линия требует две разные вершины, каждое кольцо
полигона — три. При нехватке обход завершается без объекта и формы, с сообщением
«Собрано недостаточно точек, выхожу без сохранения». При достаточной геометрии
атрибуты нового или существующего объекта открываются через общий Save gate. Иконки toolbar получают независимое состояние;
после пересоздания меню доступность и прозрачность Save/Undo/Redo обновляются вместе.
`MainActivity` восстанавливает принадлежащую этой сессии форму раньше
дублирующего черновика геометрии. Полный контракт и ограничения проверки:
[crash recovery](../../docs/architecture/crash-recovery.md).

Курсор следует текущей сглаженной позиции независимо от ожидания начала линии;
круг не обозначает расстояние от стоянки. Подтверждение ходьбы и новые регрессии:
[GPS pipeline](../../docs/architecture/location-pipeline.md).

## Хранилище и обновление Debug

`UnderlayCatalogActivity` доступна из настроек и меню добавления: имя, формат, размер, проекты, переименование и подтверждённое удаление. В Geonical при установленном доверенном Debug каталог (не режим выбора слоя) показывает «Импортировать из старого приложения» в активный проект. `DebugCompanionInstaller` отдельно от self-updater обновляет доверенный старый Debug, продолжает после install permission и возвращает к подтверждению переноса в хранилище только для исходного проекта. Кэш и preferences разделены; обычный updater сохраняет свои identity checks. Контракт и ограничение текущего публичного канала: [shared-underlays](../../docs/architecture/shared-underlays.md).

Оба режима `UnderlayCatalogActivity` используют явную `AppTheme.UnderlayCatalog`
в manifest: у приложения нет общей AppCompat-темы. Отдельный layout размещает
штатный Toolbar над списком, а системные insets отводят место status/navigation
bars и вырезам экрана, включая Android 16. «Хранилище подложек» расположено
на первом экране настроек, сразу
после «Проект»; `SettingsActivity` открывает каталог так же, как управление
проектом. В «Общие» дублирующего пункта нет. При smoke проверять переход
«Настройки → Хранилище подложек», возврат и выбор подложки из меню добавления.

Проверка старого Debug запрашивает реальный exporter у `PackageManager`,
включая enabled/exported состояние; явное имя Activity в Intent не доказывает
её наличие. На старой доверенной сборке кнопка «Импортировать из старого приложения»
в хранилище подложек должна открывать предложение обновления. Отдельно проверяется пригодность опубликованного APK:
старый серверный канал сам по себе не гарантирует доступность exporter.
Busy сохраняется до перехода от проверки к следующему окну. Видимый диалог
блокирует повторное продолжение по focus, а возврат из Android Settings и
Package Installer явно маршрутизируется из `onActivityResult` MainActivity и
хранилища подложек.
Smoke должен пройти выдачу разрешения и установку без повторного permission
диалога и без новой ручной проверки обновления.

## Надёжность и инструменты — 2026-10-03

Выбор редактируемого объекта сразу открывает действия формы, удаления и
геометрии. Сброс выбора завершает этот режим; read-only слой остаётся просмотром.
Рисование, линейка и азимут принимают короткий тап со смещением до 12dp либо
системного touch slop, если он больше. Перетаскивание, долгий тап и несколько
пальцев не добавляют точку. Панель учитывает доступную ширину и высоту, а
непоместившиеся действия доступны через меню с исходными обработчиками.
`MainActivity` использует AndroidX Back dispatcher; внешние ссылки атрибутов
проверяются и отказ обработчика сопровождается обычным сообщением.

[Результаты аудита и проверки](../../docs/reference/mobile-reliability-audit.md),
[долговечные формы и трек](../../docs/architecture/crash-recovery.md),
[матрица сборки и CI](../../docs/reference/build-matrix.md).

## Project scripts

Владеет ранним Application guard изолированного процесса, pinned native build и тестовым примером contractor-audit. Правила не меняют flavors/версии/accounts. Sentry app-start injection отключён; остальные crash/tracing hooks сохранены.

[Архитектура](../../docs/architecture/project-scripts.md),
[руководство](../../docs/guides/project-scripts-user-guide.md).

## Изоляция общей синхронизации

Настройка sync_all_projects включена по умолчанию. ProjectSyncRunner сериализует
project/account passes, а SyncWorkspaceSession связывает owning map с каждым
callback, provider URI и service ticket до фактического завершения. Закрытая карта
не активируется; открытая форма/черновик и preferences остаются прежними.
Полный контракт: consuming root docs/architecture/ngw-sync-and-storage.md;
пользовательская инструкция: docs/guides/project-synchronization-user-guide.md.
Перед изменениями читать оба документа. Нельзя заменить изоляцию временным
переключением глобальной карты или prefs, либо закрыть БД по timeout при живом child.

## Автоматическая приёмка на двух устройствах

`tools/verify-mobile-tests.ps1` разделяет Related на эмуляторе и обязательный
Full перед публикацией. Opt-in `fieldVerificationChecks=true` собирает только
отдельную Debug identity «ЛИСА автотесты», собственные provider/account/storage
и VerificationTestRunner. Static suites проходят на одном явно выбранном смартфоне или планшете.
GPS/radio/crash сценарии проходят на эмуляторе. Новый тест автоматически входит
в required catalog, отсутствие маршрута блокирует runner. Полный receipt
проверяется Check-Publication по содержимому всех четырёх checkout.

Проверенный Windows software profile использует WHPX/CPU Lavapipe, системный GuestAngle
и SkiaVK на API36 Google APIs revision7. Приложение продолжает использовать OpenGL ES.
До native workload проверяются actual loaded system library, CPU identities и независимые
pixel oracles. Windows Job ограничивает собственное дерево SDK; settings/probe восстанавливаются.
Full graphics/stress выполняются на выбранном физическом устройстве. Профиль, cache и ограничения:
[руководство по автотестам](../../docs/runbooks/automated-tests.md).

Если в Full отказали проверки и исправлены только тесты, используй
`-Scope Full -RetryFailedFrom <каталог предыдущей попытки> -TestFixReason <причина>`.
Сохраняй пройденные методы и профили на обоих устройствах. Запускай только
незачтённые проверки на нужном устройстве и необходимые связанные этапы.
Если вся часть устройства зачтена, повторно подключать его не нужно.
При изменении приложения, версии, зависимостей, схемы сборки или перечня
проверок нужен новый Full. Сохрани исходные отказы и журналы всех попыток.
Check-Publication должен принять полное покрытие перед репетицией.

LayerSelectionDialogTest проверяет три строки/геометрии и настоящие touches,
36 enlarged UI profiles. ProjectLayerSelectionTest проверяет штатное создание
со snapshot разрешённого проекта 1403; при отсутствии проекта нужно спросить
пользователя. Команды и ограничения: [автотесты](../../docs/runbooks/automated-tests.md).

Shared track/style native fixtures, MapEditingToolsTest and WalkCheckpointTest
wait for startup underlay migration to finish before acquiring recording leases.
SharedTracksTest also checks workspace availability on the UI thread before
the requested switch or deletion. It never retries a rejected mutation.
TrackPersistenceTest disables sending while synthetic shared points exist, then
cleans its rows before restoring the preference.

LargeTextLayoutTest awaits the focused input window and a committed frame before
physical map taps after rotation, retaining actual touch/visible geometry checks.
MapEditingToolsTest waits for the recreated MapView's own map and sources before
creation actions, then checks camera coordinates after the form returns to the
visible map instead of reading a stopped SurfaceView. Geometry and saved SQL values remain checked.
Creation pans update native and model camera state together; regression checks
invoke the delayed legacy redraw and preserve the actual GPS centre and fractional zoom.

Разбор 2026-10-17: SyncJournalCommit выполняет durable enqueue/ACK на собственном
writer и сохраняет caller cancellation. PersistenceFailure сохраняет structured
sync_journal и cause. Contract 3 резервирует payload budget, actual SDK scope tags
для NDK и фиксирует startup stages. Cached/Backfillable reports сохраняют original
identity; report_origin содержит отправителя. Related bugreports включён в CI.
[Группы и ограничения вывода](../../docs/reference/glitchtip-triage-2026-10-17.md).

Фактический результат: [проверка 2026-10-24](../../docs/reference/polygon-style-verification-2026-10-24.md).

MainActivity требует общий confirm Stop с map/menu; notification использует
TrackStopConfirmationActivity. Related track-followup проверяет реальные входы
и Cancel/Back, stale session UUID и legacy SQLite colors на verification-установке.

Related line-labels verifies winding Russian labels, one anchor per visible SQL ID, pan/zoom/rotation, category paint and geometry picking. Related firefly-editor-ui keeps manual settings/preview/Save/Cancel and proves the removed field-points preset stays absent.

Graphics LocationOrbitTest теперь ждёт завершения текущего app layer apply
перед подстановкой технической позиции; одного ненулевого Style недостаточно.
При таймауте выводятся camera, source/cache и loading flags. Related cursor-rendering
запускает оба обязательных метода отдельно; ожидание готовности ограничено 90 секундами, проверки сохранены.

MapSelectionDialog переносит длинные строки общего списка, оставляет прокрутку
и Cancel. Полевые линейные рисуются над треками/обычными данными, но под точками,
включая отдельные подписи. Related track-candidates 4/4 native PASS; Full обязателен.

Регрессия29 октября после перехода ordinary SQLite vectors на CustomVectorSource
разбирается отдельным этапом MOB-01/MOB-04. Приоритет должен использовать точный
alias текущего style/controller, а взаимный порядок групп — canonical flattened
LayerGroup с индексом0 снизу, независимо от порядка загрузки и вставки в cache.
Перенос сохраняет cached SDK wrappers и владельца hide/Undo filters. Четыре
standalone rebind пути восстанавливают общий порядок без полной перезагрузки.
Related `sqlite-priority` адресно запускает новый production-SQLite native case
в отдельном verification APK; он проверяет тела, Firefly sprite, rule icon,
подписи, native ranges, пиксели и исходные SQL rows после full/lite/reorder,
style/data generation и hide/Undo. Первые81 JVM и20 Python checks PASS;
первый native запуск выявил реальную зависимость порядка от cache insertion.
После canonical traversal исправления focused case1/1 PASS на T40/API30
(`priority-related-t40-02`), затем весь NativeSqliteVectorRenderingTest10/10
distinct PASS (`sqlite-related-t40-03/result.json`). Final83 JVM/10classes PASS,
0fail/error/skip; исходный81-test batch остаётся историческим. UID logcat
collector на T40 не поддерживает `--uid`, диагностический пробел остаётся.
Вложенные группы и Activity recreation
в этом новом native case не проверены. Старый4/4 PASS их не подтверждает.
Новых замеров производительности, Full и публикации этот этап не заменяет.

Обычный Lisa Release224/3.1.2.30 собран и установлен поверх прежнего приложения
на T40 с тем же сертификатом подписи и сохранением данных. SHA256 APK
`57a495854c9c18a5265bf42074101b9dd6d5750ad0fe5e3d6e606c5ef10984bd`;
70580085 bytes. Три обычных variant и version matrix PASS; в установленном
Release DEBUG/FIELD_VERIFICATION/PRIVATE_RESOURCE_PROFILING выключены,
profileable отсутствует, postprocessing не применялся. Карта восстановлена
на масштабе14.2, просмотрен итоговый screenshot. Это normal launch/view smoke,
не content/pixel приёмка всего реального проекта или Full; отдельные10 native
методов выполнены в verification APK. Точные build/install receipts —
в [runbook](../../docs/runbooks/automated-tests.md#адресная-sqlite-priority-регрессия29-октября).

## Автоматическая диагностика после закрытия процесса

Новый restart fallback восстанавливает OS exit reason и доступные native/ANR
frames даже при отсутствии исходного SDK envelope. Контракт, ограничения и
исходная identity — docs/architecture/error-reporting.md. По поручению пользователя
передан приватный подписанный APK030f303 поверх224, без публичного выпуска и без
изменения renderer13.7.1. Публичная224 отдельно отозвана: latest/manifest223;
исправлен и портал. Приёмка клиента Samsung ещё не выполнена.


К классифицированным редким GPS отчётам добавлен platform snapshot: fine/coarse/
background permission, GPS/global location enabled, app standby bucket,
background restriction, process importance и observer_on_main. Это данные
недостающие в provider_silent после screen off; они не устанавливают причину.
Координаты/accounts/storage не читаются; необязательная ошибка сбора не теряет
исходный отчёт. Пороги, retry и подавление нормального no_fix/acquisition/filter
wait не изменены. Card android-20261027-gps-provider-evidence; первый ручной
crash APK030f303 этого GPS addon ещё не содержит.

## Подтверждение recovery journal — 2026-10-30

Ошибка записи подтверждения пары project/account больше не должна незаметно
исключать её из следующего плана внутри процесса. Journal использует один
точный preferences owner и согласованный snapshot семи собственных ключей;
только true от существующего disk writer публикует следующий принятый состав.
После false/throw последующая обычная запись переносит полный принятый cohort,
а не ошибочное удаление пары или legacy marker из raw cache. Unknown keys,
JSON/identity, manual OR, scoped recovery и interruption policy сохранены.

Начальный raw snapshot имеет неизвестную disk provenance. Защита API не
откатывает raw cache/файл и не устанавливает политику restart или повторной
отправки уже успешных account passes. Проверки и ограничения:
[android-20261030-sync-journal-confirmation](../../update-reports/entries/android-20261030-sync-journal-confirmation.md).

## Источники NGFP defaults и лимита строк

MOB-02 source audit различает каноническую classobj/typeobj пару, actual first-form selection, remote required metadata и raw restored values. Действующий default Прочие / прочие не объявляется сломанным. TextEdit cap4 — число отображаемых строк из max_string_count, не лимит символов или NGW ID.39-й UI контракт использует XML class и dynamic field binding без выдуманного widget ID. Подробности: [правила формы](../../docs/architecture/conditional-form-rules.md), [UI значения](../../docs/architecture/ui-contracts.md); native acceptance и старые артефакты отдельно.

### Источник цели выноса

Shared panel отображает distance/true→magnetic guidance от копии выбранной
геометрии; camera, current DB row/FID и device fix — отдельные источники.
`maplibui` supplies selection/panel input, `maplib` chooses nearest3857 facet
and inverse result, `app` owns controller/restore/UI. Source pins уточняют
constructor/Bundle/fallback без product change. Текущая граница полигона и
freeze/follow/invalidate после sync не переопределяются этим описанием.
Подробности: [вынос](../../docs/architecture/stakeout.md); native acceptance NOT_RUN.

## Регрессия lookup-кеша: полный набор ключей и значения — исторический срез8ca/9

`NGWLookupTable.sync` обновляет существующий map при изменении полного
содержимого; одинаковое число строк не доказывает равенство ключей. Сравнение
использует ненулевое remote значение из Hashtable, поэтому новый ключ не
разыменовывает отсутствующее локальное значение. SYNC_NONE и сохранность
старого кеша при обработанных IOException/NGException/JSONException оставлены.
Синтаксически valid-but-incomplete/silent partial snapshot не проверен на
полноту. Вопрос полноты остаётся UNKNOWN в
[центральном контракте](../../docs/architecture/ngw-sync-and-storage.md). Порядок
неизменённого кеша, API/version/clock и прежний save(false) оставлены.
Actual public sync защищён9 App JVM методами; baseline1→0 AssertionFAIL,
GREEN9 PASS, LisaDebug current-source compile и BelkaRelease PASS37с.
Это контракт own live8ca; committed App F61 ещё не содержит исправление
и не является принятой поставкой. Нативная/NGW/дисковая приёмка не выполнялась.
В центральном контракте отдельно разобраны публикация памяти при save(false),
повтор записи и жизненный цикл prefetch/delete/account; эти вопросы открыты.

[Источник и границы](../../docs/architecture/ngw-sync-and-storage.md); actual offline recipe находится в новой карточке android-20261030-lookup-cache-regression.


## Регрессии подготовки справочников NGFP — 30 октября2026

NgfpLookupPrefetchTest исполняет actual helper на технических Q JSON без map/account/
SQLite/network: nested pages, оба orientations, autocomplete и normalized repeats;
четыре legacy controls сохраняют старый public reader. Baseline12:3 AssertionFAIL/9PASS;
тот же test86e3 после A3:12PASS/0errors/skips, XML2.149с, Gradle0/49с, LisaDebug compile
включён. BelkaRelease Java/Kotlin0/41с подтверждён отдельно. Failed classifier и
launch-order остаются NOT_PASS; exact100/Java JAR postproof и exit7 fail-fast отдельно,
без повторного JVM для сокрытия события.

Own-live maplibui source не является acceptance App с committed UI E66/maplib F61;
Library Merge Commit до App pointer. UI39/142/19/F61 целиком сохранён. Старые9/19/22/21
и desktop1117/1192 не запускались. Новые metadata official docs/report checks после
C-интеграции NOT_RUN, общего PASS нет. [Контракт и риски](../../docs/architecture/ngw-sync-and-storage.md)
и android-20261030-ngfp-lookup-prefetch-regression отделяют helper от installed-cache
repair, shared deletion, account backup и реальной form Save.


## Текущая регрессия15 в совместном19 —30 октября2026

NgwLookupCacheSyncTest содержит15 actual-public-sync методов:8 прежних controls,
один revised false-save и6 новых. Две false-save ветви добавляют IO без отката
новой памяти, второй записи или подавления throws; старый equal-next no-write
сохранён. Это сигнал ошибки прохода, а не disk/retry/installed-cache acceptance.
[Центральный контракт](../../docs/architecture/ngw-sync-and-storage.md) разделяет риски.

Новые результаты получены только в shared19 с Core4: baseline4 meaningful assertion
FAIL/15 controls/0technical, затем19PASS/0errors/skips (Core1.905с/App2.298с,
Gradle35с). Standalone15 отдельно не исполнялся. Belka source compile0/39с,
100 задач совпадают как множество, не как порядок;7 owned процессов завершились.
Первый compile dry capture UNKNOWN/NOT_PASS сохранён отдельно от успешного recovery
dry и единственного actual compile. Это не общее прохождение всех gates.

[Новая App internal карточка](../../update-reports/entries/android-20261030-sync-admission-regression.md)
ссылается на стабильный Core Draft PR #63 и точный recipe path. UI39/142/19/F61,
старые9/19/22/21/12 и desktop1117/1192 сохранены; они не являются новыми прогонами.
Source Draft не равен merged pointer/APK/release/native. Полные metadata checks
после этой интеграции ещё не выполнены; прежние clock/wiki ограничения сохранены.


## Понятные сообщения об ошибках ВебГИС

App принимает только safe resource-backed presentation: known server-only cohort
показывает возможные техработы/перегрузку и повтор позже. current offline имеет
приоритет. Старая raw String notification API остаётся sanitized. Manual alert
строит новый package-scoped Intent только с двумя human strings; account output
Bundle/owner/raw diagnostics в него не передаются. См. UI-SYNC-FAILURE-MESSAGES и
INV-NGW-USER-MESSAGES в центральных registries.

SyncFailurePresentationTest13 и ProjectSyncLateFailureTest7 проверяют реальные
builder/Intent factory и late outcome helper без карты/SQLite/сервера. App также
владеет library regressions FormLegacyListMessagesTest4, ResourceChildrenMessagesTest9
и LayerFillErrorMessageTest10. Actual shared89 source/model checks PASS; эти случаи не являются native
диалогами/всеми формами/полным sync. Belka source compile0/59с проверен отдельно.


### Поделиться треком с карты

Нижняя панель выбранного трека использует прежний GPX exporter списка с одним
shared track ID. Скрытие трека не убирает действие; запись не останавливается,
а GPX содержит сохранённые точки и сегменты. Панель переносит действия по
доступной ширине. Полное имя остаётся XML-текстом; basename не является путём.
Согласованность snapshot, конкурентные экспорты, жизнь cache/recipient и
короткие окна остаются отдельными границами проверки.

2ноября: obsolete HTTP vector fixtures заменены DirectVectorTilesTest с точными
source-конфигами и provenance, исходными SQL row hashes, live style/epoch и
offline glyph/fill/outline expectations. LegacyUnderlayImporter и экран каталога
показывают phase/elapsed до attach, сохраняют fixed Cancel и exact-control
guards; queued cancel освобождает lease. Session/UI регрессии скомпилированы,
но не исполнялись после пользовательской остановки. Реальная задержка миграции
UNKNOWN. Старый Debug exporter/provider/version и схема IPC не менялись.
