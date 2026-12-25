---
title: Автоматические проверки Android на устройстве и эмуляторе
type: runbook
last_verified: 2026-12-13
related_code:
  - tools/verify-mobile-tests.ps1
  - tools/run_mobile_tests.py
  - tools/mobile_test_support.py
  - tools/mobile_build_identity.py
  - tools/tests/test_mobile_build_identity.py
  - tools/mobile-test-plan.json
  - app/src/androidTest/java/com/nextgis/mobile/util/VerificationTestRunner.java
  - app/src/androidTest/java/com/nextgis/mobile/util/VerificationTestApplication.java
  - app/src/androidTest/java/com/nextgis/mobile/util/VerificationEnvironment.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/LayerSelectionDialogTest.java
---

# Автоматические проверки

## Локальные проверки версии 230

Для проверки каталога и многострочных подписей на программном эмуляторе выберите области project-catalog и multiline-label, для окна импорта и жизненного цикла карты — glitchtip-lifecycle. Сценарий с занятой строкой на устройстве входит в upgrade-recovery. В diagnostic-artifacts проверяются сохранение повреждённого файла и доставка следующих ZIP после перезапуска.

В модуле maplib после 20 тестовых классов Gradle запускает новый процесс JVM. Изоляция ограничивает накопление состояния разных версий Android в Robolectric. Состав испытаний, бюджет памяти приложения, отсечки по ресурсам, тайм-ауты, обязательный Full и проверка публикации сохраняются.

## Автоматическое решение конфликтов SYNC-02

На программном эмуляторе запустите `tools\verify-mobile-tests.ps1 -Scope Related -Area sync02-editable -AllowEmulator`.
Проверка создаёт точки, линии и мультиполигоны, сверяет черновики и контрольную выборку раздельно.
Она проверяет копии, восстановление после удаления, повтор с тем же идентификатором, файлы,
прерывание записи и отключение настройки. Права, проверка версии при записи и повторная выдача
ответа по идентификатору операции моделируются в тестовом процессе. Рабочий канал не подключён.

## Проверка SYNC-02 для двух слоёв чтения

На разрешённом программном эмуляторе запустите `tools\verify-mobile-tests.ps1 -Scope Related -Area sync02-pair -AllowEmulator`. Проверочный APK создаёт искусственные лесосеки и углы. Локальный источник выдаёт страницы изменений и объекты по HTTP на 127.0.0.1. Получатель сверяет оба слоя с независимым полным чтением и проверяет запись в SQLite, повтор, отказ и обновление карты. Контрольные запросы учитываются отдельно. Обычный APK не содержит этот получатель. Результат не подтверждает доступ к рабочим ресурсам или скорость сети заказчика.

## Обновление старой очереди и тестовый вход

Для проверки на программном эмуляторе запустите `tools\verify-mobile-tests.ps1 -Scope Related -Area upgrade-recovery -AllowEmulator`. Сценарий открывает отдельную базу с прежней структурой и настоящими файлами через LocalChangesWorker. Сверьте количество и содержимое фотографий, родительские ID, подтверждения и повторный проход. Для обновления подписанных программ нужны два отдельных чистых профиля и штатная установка поверх прежней версии того же бренда.

Для входа в NextGIS ID выделена демонстрационная учётная запись `demo.geonical`. На компьютере владельца её профиль Windows хранится вне проекта в `Q:\Codex\Private\mobile-production\ngid-demo-geonical.windows.xml`. В том же профиле используйте `Import-Clixml` и штатное окно `https://my.nextgis.com`. Пароль и токены не выводите в журнал. Для Web GIS используется отдельное подключение. Вход в NextGIS ID выполняется до импорта проекта, иначе слой может остаться без синхронизации.

## Проверки DIAG-01

Проверить RecorderPolicyTest и тесты пакета com.nextgis.mobile.diagnostics. Для изолированной инструментальной проверки выбрать области `field-diagnostics` и `diagnostic-artifacts` в штатном запуске related. Проверяются ускоренное достижение предела, независимость GPS, содержимое архива и локальная доставка. Для анализа отчёта выполнить `py -3.13 -B tools/test_field_diagnostics.py`. Отдельно нужны наблюдение реальных 30 минут со сном устройства, проблемная модель и проверка доступа поддержки к тестовому событию в рабочей инфраструктуре.

## PERF-01: адресные замеры технических карт

Related area `perf01-map-baseline` содержит только Perf01MapBenchmarkTest. Два emulator-only метода по умолчанию выполняют самодостаточный smoke с удалением собственных fixtures. В phone catalogue они не включены. Исходные selectors, phone areas, изоляция, startup/APK/source checks, ANGLE/WHPX/RAM/Job и штатная очистка сохранены.

Для короткого прогона: `py -3.13 -B tools/perf01_emulator_benchmark.py --samples 1 --output Q:/Codex/Scratch/<task>/evidence/perf01-smoke`. Для baseline заменить1 на20 и выбрать новый каталог. Скрипт запускает только новую Related area, seed и новые процессы для первой сцены, двадцать возвратов в одном процессе для второй. Это44 native attempts и80 измерений при20 повторениях; два различных JUnit cases.

После завершения native чтения хешей выполняется штатная очистка двух собственных слоёв; перед следующим seed очищаются только данные отдельного verification APK. Host сохраняет четыре синтетических снимка и ограниченные JSON, проверяет phase/run identity и не принимает старый файл за результат упавшей попытки. Успех отчёта устанавливается только после завершения guarded driver и его cleanup.

Адресные unit: `py -3.13 -B -m unittest discover -s tools/tests -p test_perf01_emulator_benchmark.py -v`. Семь методов проверяют известные медиану/p95, отсутствие p95 у smoke, отбраковку NaN/boolean/пропусков/дублей, другую геометрию/окно, независимые fresh/warm process/provider fences и отказ до запуска при отсутствии проверенного GuestAngle profile.

Подробные условия и границы — [производительность карты](../architecture/map-performance.md#perf-01-технический-baseline-на-эмуляторе). Full/телефон/планшет/сеть/энергия этой командой не принимаются.

### Адресные проверки на устройствах 17 ноября 2026

Область `night-mvt` проверяет фактические вставку, обновление и удаление через провайдер SQLite при неподвижной камере. Тест сверяет геометрию, FID, подписи и пиксели кадра. Он переключает два синтетических проекта с совпадающими ID слоя и объекта и проверяет кадр каждого проекта при повторном входе. Сценарий прошёл на смартфоне, планшете и CPU-эмуляторе.

Области `night-auth` и `night-script` проверяют локальную диагностику входа и читаемость прокручиваемых сообщений скриптов в отдельном проверочном приложении. Для `night-sync` приняты четыре серии по 20 наблюдений входящего и исходящего обмена для 1 и 10 объектов. Серия на 100 объектов прервалась на HTTP 500. У длительного прогона `night-map` на смартфоне осталась ошибка ожидания полного кадра. Подробности и границы приёмки сохранены в [дорожной карте](../roadmap/mobile.md).

## Адресные проверки выпуска3.1.2.31

`Related -Area editing-source -AllowEmulator` проверяет два сценария
MapEditingToolsTest с ожиданием current SQLite provider и его actual
CustomVectorSource по native generation ID. Все form/gesture/Undo expectations
сохранены; область не разрешена на физическом телефоне.

`Related -Area memory-dialog` выбирает RenderMemorySafetyTest без повторения
всего stress workload. На A56 допустим только отдельный opt-in verification
package (`-PhoneSerial ... -PhoneOnly`); software emulator требует отдельного
разрешения и `-AllowEmulator`. Layout failure сохраняет точный theme/font/
viewport, widget и line bounds. Проверяется видимый текст Layout.getLineMax,
а не конечные wrap-boundary пробелы getLineWidth; каждый символ должен иметь
layout line, ellipsis запрещён, scroll/buttons gates сохранены.

`Related -Area orbit-structure -AllowEmulator` сохраняет внешний SDK слой и
проверяет cursor stack после настоящего model hot-add, а не требует полной
перестройки от sensor tick. Эти области не сокращают Full и не являются
допуском к публикации.

## Адресная SQLite priority регрессия29 октября

После сообщения владельца о полевых линиях/точках под треками разрешена отдельная
focused проверка `sqlite-priority` на явно выбранном стационарном устройстве.
Это новый этап после build-only поручения28 октября ниже; Full, profiler и
публикация остаются отложенными. Команда из Android root:

```powershell
tools\verify-mobile-tests.ps1 -Scope Related -Area sqlite-priority -PhoneOnly -PhoneSerial <явный-serial> -OutputPath <новый-owned-каталог-на-Q>
```

Область выбирает только
`NativeSqliteVectorRenderingTest#sqliteFieldLinesAndWholePointGroupsStayAboveSavedAndCurrentTracks`;
не передавать весь класс, который содержит другие независимые методы. Case также
входит в `track-candidates`. Нужна свежая fingerprint-bound app/test APK пара
после изменения source; `SkipBuild` не является способом принять старую пару.
Мутации и reset ограничены `com.nextgis.mobile.verification.debug` и его test
package, provider/storage/техническими fixture rows. Production приложение,
его проекты и accounts не очищаются. Full-only read-only metadata проекта1403
этому методу не требуется; radio/font/density системные настройки не меняются.

Проверять exact current SQLite alias и CustomVectorSource, пустой global Java
cache, native ranges целых field/point групп и всех saved/current track passes,
canonical bottom-to-top model relative order, placed literal labels, отдельный
Firefly Symbol body/rule icon, background pixel patches и полные SQL originals/
row hashes. Full/lite/reorder, style/data generation, завершённый literal
track-name refresh, unchanged-source style apply и hide/Undo не должны ломать
cached provider/source/promoted wrappers или исходные filters. Не добавлять
GPS/вызов private order helper для прохождения теста; order repair имеет явный
публичный source-reapply trigger. JSON/PNG failure capture выполняется внутри
fixture до cleanup, затем штатный runner сохраняет bounded evidence до reset.

Первый source batch81 JVM/20 Python PASS относится к исходному варианту;
первый actual native run FAIL по реальному defect reverse source-cache insertion.
Oracle сохранён, canonical model traversal исправлен;13 planner unit PASS,
затем exact final83 JVM/10classes PASS, 0fail/error/skip (`focused-units03`,
`unit-results03`).
Focused native case1/1 PASS на T40/API30 (`priority-related-t40-02`), source
fingerprint `ebb3b78d81a45c2b1a95e634369d6e2e4768a16129f0fc795a31fc58b290617f`.
Затем весь NativeSqliteVectorRenderingTest10 distinct методов PASS на T40,
та же source fingerprint: `sqlite-related-t40-03/result.json`, `native-run03.log`.
T40 logcat отвергает `--uid`, поэтому UID collector остаётся diagnostic gap;
class PASS не означает all-green всего Related/Full. Root-child corpus не покрывает nested groups и Activity
recreation, historical4/4 classic PASS их не заменяет.

После этого собраны три обычных variant (LisaDebug/LisaRelease/BelkaRelease,
PASS71с) и version matrix PASS. Обычный Lisa Release224/3.1.2.30:
70580085 bytes, SHA256
`57a495854c9c18a5265bf42074101b9dd6d5750ad0fe5e3d6e606c5ef10984bd`,
прежний signing certificate. Release DEBUG/FIELD_VERIFICATION/
PRIVATE_RESOURCE_PROFILING false, profileable отсутствует; APK не проходил
postprocessing. Сборка выполнена до task commits, поэтому SOURCE_REVISION
`5e85446a088868e8055c6b802e697c94031a5822+dirty`; это не утверждение нового Git
tip. Runtime1658-file fingerprint до/после сборки один:
`2b10b4707b0e9b4ed72b0c6874464ea2a3f25657e557fa3403456803da555eb6`.

Этот точный APK установлен `-r` на T40 без очистки пользовательских данных;
установленный SHA совпал. Восстановлены прежний проект и viewport14.2,
просмотрен `tablet-final-settled.png`; редактор/Tracker/Walk не запускались.
Это normal install/launch/view smoke, отдельно от10 verification native методов,
не полнота/pixel приёмка реальной карты или Full. Сохраняемый APK:
`Q:/Codex/Deliverables/mobile-field-order-fix-20261029/LISA-3.1.2.30-field-order-fix.apk`.
Receipts: `Q:/Codex/Scratch/mobile-field-order-fix-20261028-01a1817f/`
(`apk-receipt.json`, `tablet-final-installed.json`, `source-before-build.json`,
`source-after-build.json`). Публикация не выполнялась.

Для MOB-04 cache/queue follow-up28октября — адресный source batch
`AUTO-LOCAL-TILE-CACHE-ADMISSION`: реальные временные Q filesystem fixtures,
25 cache и7 новых admission cases плюс прежние provider/lifecycle/gate/full-PBF
ожидания. Canceled waiter, noncooperative unwind, blocked Main и predispatch
cancel проверяются без SDK/устройства. Это не географическая/нативная приёмка.
Владелец поручил обычный APK без подготовки/установки замерщика: privateResourceProfiling,
fieldVerificationChecks и diagnosticDeliveryChecks false; не запускать ADB,
эмулятор, profiler tooling, Related native или Full для этого шага. Compiler и
JVM/doc checks, package/signature/manifest/BuildConfig readback остаются частью
сборки; пользователь сам устанавливает APK на свой смартфон.

## Final D101 closure gates — 2026-10-28

ONE final `:maplib:testDebugUnitTest -Pkotlin.incremental=false -PciReliabilityChecks=true`
дал750PASS/132classes/0fail/error/skip59s, sourcefp62de8740…59ec91 unchanged.
71focused входят в эту suite, не складывать counts. Full logs и132JUnit XML
сохранены; ADB/emulator/source changes в этом прогоне отсутствовали.
Независимое видео dense1403/11.7z приняло один named positive fullscene gate:
32.45–34.09s843d→13.68–15.65s6039→10.33–12.27sD101 с clockmargin, lateROI MAE0.
Это не FPS/повторная статистика/fullcatalogue; sharp17→12/newextent и latestDB
after-proof отдельные gates. TrackLayer fullGeoJSON excluded, trackRAM неизвестна.

## Small-BLOB window — отдельный RED/GREEN и API gate

До small-window реализации source/PFD baseline сохранил RED34tests/2expected
failures:65small originals дали65PFD вместо0, full-byte boundary набор
1/16383/16384/16385/3MiB дал5PFD вместо2; остальные32PASS. Сохранять также
RED01 test-compilation failure, не называть его expected RED. Focused команда
проверяет Reader/Provider/Bridge/Spatial/Diagnostics; отдельные API26/27 методы
не открывают geometry cursor, API30 real SQLite проверяет nestedCASE и отсутствие
large/TEXT/NULL payload в small-column. Отдельны cancel между queries,
mid-window fallback без повторной доставки, exact length/ID/order/cardinality
и three-resource cleanup; ошибки SQLite/resources не должны дать PFD success.
GREEN01 PASS71/0fail/error/skip за1m58s (Reader26/Provider9/Bridge13/Spatial4/
Diagnostics19); исходный RED34 и все5GREEN XML сохранены отдельно. Sourcefp
62de8740ff56ee0abd76b880000a6049f2825d0bfe9d118f8c94e975c659ec91.
Geometry query/prefill/refill входит в BLOB_READ, attrs projection прежняя;
inline/PFD/BLOB_BYTES counts логические consumed buffers, не physical prefetch.

Durable6039 сохранять как предыдущий ordinary PRIVATE baseline. Новый
API28+1MiB window/<=512KiBsmall payload физически проверен coldD101/API30:
1350inline+2PFD среди10terminal representatives;0retained read/window failures,
same9counter121/110-feature cohorts сохранили объёмы и дали меньший BLOBstage.
Полный кадр/PSS/sharp17→12/fullynewextent — отдельная приёмка, SDKreturn её не
заменяет. Sorter/Java/decoded/native allocations отдельно,
общий RAM прирост1MiB не обещать. Без normal build/native evidence focused JVM
не принимают скорость или reported2–3s target.

## Bounded SQLite original reads — RED/GREEN и tablet gate

До оптимизации source extraction прежнего per-ID цикла дала RED9 tests с двумя
независимыми failure:65 attributes queries вместо3 и5 BLOB statement opens
вместо1. Остальные7 typed/order/NULL/fullBLOB/cancel/error checks прошли.
Первый GREEN55 tests PASS24s по reader/provider/bridge/spatial/diagnostics;
final GREEN02 —56 PASS17s, включая large multipart/hole/3001 vertices exact
BLOB regression,0fail/error/skip. После исправления admission-before-read порядка
final GREEN03 —57 PASS20s (reader13/provider9/bridge13/spatial4/diagnostics18):
первый guard refusal даёт0queries/0BLOB/0statement, следующий row закрывает
ресурсы. Independent helper/wiring review не нашёл блокеров; native descriptor,
обычная новая сборка и тот же tablet speed/content route ещё pending.
Это технические fixtures; Android BLOB descriptor/native speed отдельно не приняты.

Сохранять исходный diagnostic843d APK и все RED receipts. Для нового private
кандидата повторить на том же T40/Collector1403 именно sharp17→12 и полностью
новую область с теми же полными геометриями/подписями. Сверять objects/BLOB bytes,
тот же typed phase contract и независимое время полного содержимого, не только
SDK return.39 unobserved scopes первого capture — diagnostic cap loss в
опубликованных слоях, не потерянные render requests. Полностью unobserved слой
может не иметь snapshot/counters; process-global denominator неизвестен.
Небольшие warm11.7 pans не опровергают reported3–10s.

## SQLite phase diagnostics — focused source и ordinary tablet

Для typed phases выполнены39 JVM tests: `MapRuntimeDiagnosticsTest`18,
`SqliteVectorTileProviderTest`8, `SqliteVectorSourceBridgeTest`13; failures,
errors и skipped —0. Тесты проверяют timing/privacy, delayed outcomes,
active/layer bounds и overflow/reuse, clock/writer/watch fail-open cleanup,
совместимый backend overload и прежние bytes/cancellation. Команда из app root:

```powershell
.\gradlew.bat '-Pkotlin.incremental=false' '-PciReliabilityChecks=true' '--console=plain' ':maplib:testDebugUnitTest' '--tests' 'com.nextgis.maplib.util.MapRuntimeDiagnosticsTest' '--tests' 'com.nextgis.maplib.map.SqliteVectorTileProviderTest' '--tests' 'com.nextgis.maplib.map.SqliteVectorSourceBridgeTest'
```

Обычная приватная сборка и tablet capture остаются отдельной проверкой.
Перед повтором зафиксировать SHA APK, package/version, serial/model/API,
project identity, scale/camera route и effective labels. Сохранить bounded
UID logcat с `LISA-SqlitePhase` и независимое наблюдение времени полного
содержимого карты. Здесь фактическая tablet задача — Collector1403, не787.
Сравнивать отдельно active phase, cumulative returned/cancelled/failed и
observation loss: `returned_to_sdk` не устанавливает native content ready.
Не менять scoped-storage permissions и не добавлять heap capture в memory run.
Эти source checks не заменяют native/tablet/Full/2GiB acceptance и не разрешают
приостановленные AVD/GUI stages.

## MOB-04: чтение SQLite без полной GeoJSON копии

Related сохраняет каждый завершённый assertion/protocol FAIL и исполняет
остальные независимые isolated методы после собственного reset; общий статус
остаётся FAIL. Setup/transport/неизвестная runtime ошибка останавливает прогон,
seed-dependent шаги не продолжаются без seed. SQLite методы дополнительно
получают ограниченный UID-only logcat с начала instrumentation; собственный
host adb client останавливается в finally до artifacts/reset. Ошибка сбора
отмечается отдельно и не подменяет исходный результат теста.

Related `-Area sqlite-render` проверяет новый production reload в отдельном
verification APK. NativeSqliteVectorRenderingTest создаёт129 технических
полигонов по65 координат; сравнивает все native ID, каждый Rule/NULL/Other
paint, три размещённые подписи и pixel patches, полные DB originals и whole-row
hash. Перед свёрткой FID проверяется каждый raw hit: Fill только Polygon без
anchor роли, Symbol только Point anchor. Смешанные роли нельзя скрыть фильтром
самого теста. Отдельно проверяются data/style invalidation, hide/show и поздние
запросы после teardown. Edit/cancel/temporary hide проходят штатный UI путь;
это не полная Walk service/Save/sync или787 speed/memory приёмка.

Failure-only JSON≤64KiB и PNG≤2MiB сохраняются versioned collector до очистки
fixture/verification package, с хешами/source fingerprint/serial. Transport
failure, отсутствие файла и malformed media различаются; сбор не маскирует
исходный native FAIL. Первый software01 подтвердил правильные129 polygon ID и
paint, но лишние Point hits в FillLayer; FAIL сохранён, ожидается повтор после
production role filter. Наличие девяти методов в каталоге не означает PASS.

## MOB-04: полнота native payload и уведомление о свободных ресурсах

Related `-Area render-memory` включает RenderMemorySafetyTest, тяжёлый MVT stress
и выбранный случай GPS/heading overlay. Проверки выполняются только в отдельном
verification APK; телефон выбирается явно, emulator требует действующее
software-only разрешение и `-AllowEmulator`. Аппаратный GPU не разрешён.

RenderMemorySafetyTest использует129изолированных технических полигонов по65
координат. Независимые ожидания проверяют все ID и координаты SQLite, полного
rich Java input и фактической compact projection перед SDK tiling, полный набор
native source ID и неизменность whole-row hashes. Это проверка сохранения
исходного содержания, а не сравнение с результатом той же compaction-функции.
Первое автоматическое окно должно прийти через production callback после
запроса cache economy, без ручного вызова host callback. После закрытия повторные
callbacks, Activity recreation и другой слой не показывают его снова в том же
процессе. Ручной статус проверяется отдельно в8локальных русских component
профилях; они не заменяют Full real-window matrix. Остальные gesture/layout
классы подтверждают только это известное окно в verification Application;
dedicated memory suite сохраняет production delivery.

Последнее поручение владельца: economy/предупреждение определяются только
фактическим свободным остатком system RAM/Java headroom и OS low-memory state.
Номинальный объём RAM, Android low-RAM class и абсолютные used/native/RSS сами
по себе не включают warning, cache degradation или сериализацию. RAM class
может задавать обычный размер disk cache и резерв свободной памяти;
неизвестный счётчик не считается нулевым остатком. RSS/used/native сохраняются только
как диагностика, без hard cap. Переполненная очередь сама по себе не означает
нехватку памяти и не вызывает memory warning. RenderMemorySafetyTest
запрашивает технический режим для проверки доставки и сохранности данных;
он не воспроизводит реальное исчерпание памяти на2GiB.

NativeFeaturePayload сохраняет полную геометрию/IDs/bbox/unknowns и rich Java
features редактора, но убирает из native input только доказанно неиспользуемые
поля. Polygon label points без подписи не создаются; point paint+labels и line
query fallback сохраняют нужные поля, rule layout keys, curves и zoom gates.
У всех6MLP constructors background тоже проходит projection; selected/tool
данные остаются rich. Смена source content требует новых source fingerprints
и native checks; прежние style/pixel/picking/Save/Cancel assertions не ослабляются.

Stress подтверждает 6480 технических полигонов, 2 настоящих MVT sources,
90 секунд нагрузки, минимум 50 изменений pan и 15 pinch реальной камеры,
2 recreate, минимум 300 обновлений heading, peak PSS/RSS/Java/native.
Check-Publication требует результат нагрузки на выбранном для Full смартфоне
или планшете. Серийный номер, устройство, исходники и проверенные APK должны
совпадать с финальной квитанцией Full.
Фактическую RAM и приёмку физического 2 GiB устройства фиксируют отдельно.
Unit/build, visible_feature>0, позднее восстановление или сниженный RSS
сохраняются как наблюдения. Full продолжает независимые проверки после
содержательного FAIL и сохраняет этот FAIL в результате. Сбои подготовки
и подключения прерывают запуск. Прошлые FAIL и неполные прогоны сохраняются.

На checkpoint до последних MLP/free-headroom правок были выполнены963JVMunits,
93Python harness checks и AndroidTest build29s; отдельно после MLP handoff
зафиксирован maplib651/651PASS. Это исторические source/build свидетельства,
не native GPU/эмулятор/2GiB/Full приёмка последнего содержимого. Native
RenderMemorySafetyTest/style/geometry acceptance остаётся pending до отдельной
квитанции. Факты и ограничения обновляются в
[разборе224](../reference/mobile-crash-224-2026-10-27.md).

После последней free-only/queue правки отдельно прошли23focused JVM/Robolectric
tests: Guard2,Policy8,MapRuntime13,0failures/errors/skips,11s; квитанция
free-memory-notice-units01.json. Это не повтор полного651-набора и не native
приёмка. При4GiB свободной RAM queue_full не даёт ложное memory warning;
новые free counters переживают restart, старые process-budget/private keys
в диагностическую allowlist не проходят.

## Ручной диагностический маршрут native heap

`tools/native_heap_map_route.py` не входит в Full и не выполняется как приёмка.
Оператор заранее проверяет фактический проект787/экран выбранного телефона,
измеряет map rectangle и zoom controls и передаёт их вместе с active owned
capture receipt. Скрипт требует project_id787/serial в receipt и перед каждым
input проверяет foreground приложения, неизменный app PID и принадлежность
Perfetto command/config/trace. Он посылает3zoom-out taps,32pan swipes и3zoom-in
taps, сохраняя38действий в `map-route.json`; при потере ownership останавливается.
Настройки, business features, установка APK и завершение процесса сюда не входят.

Пример формы команды, только с уже проверенными текущими значениями:

```powershell
python tools/native_heap_map_route.py --adb <existing-adb> --serial <selected-phone> --capture <active-owned-capture.json> --map-rect <left,top,right,bottom> --zoom-controls <plus-x,plus-y,minus-x,minus-y>
```

`completed` означает лишь завершённую input sequence: этот script не проверяет
реальное изменение camera, pixels, полноту объектов или качество heap trace.
Trace отдельно проверяют по source/build identity, dumps/callsites/stacks,
lost/overrun/client-error признакам. Наблюдение candidateRSSоколо1GB с5dumps
без allocation stacks остаётся неполным свидетельством и не qualified attribution
или PASS. Существующий complete-PBF disk cache не является файлом подкачки для
native GeoJSONVT index. Direct SQLite CustomVectorSource paging реализован;
его performance/полная style/editor/2GiB приёмка остаются отдельными gates.

## Остановка запусков AVD после зависаний Windows — 27 октября

На рабочем компьютере подтверждены три аварийных завершения Windows; два дневных
совпадают с началом AVD в аппаратном режиме. Позднее27 октября владелец явно
разрешил продолжение с программной графикой и запретил аппаратный режим.
Stress09 остаётся оборванным, не PASS. Новые запуски выполняются только через
software admission; первый boot подтвердил actual Google SwiftShader.
Software-related01 прошёл настоящий pan/pinch workload, но FAIL по отсутствию
MVT объектов в конце; software-full01 оборвался при следующем запуске AVD из-за
нового зависания Windows. После него владелец отключил андервольтинг и явно
поручил продолжить с прежними условиями. Причина host hang не установлена;
software не объявляется исправлением. Незавершённые прогоны сохраняются отдельно.

Runner требует явный `-AllowEmulator` (`--allow-emulator`) для любого
эмуляторного исполнения. Без разрешения остановка происходит до ADB/start.
Режим Auto использует проверенный локальный `build/verification/emulator-profile.json`,
если он существует; иначе сохраняется Native `swiftshader_indirect -feature -Vulkan`.
Аппаратный GPU запрещён. Заимствованный Native AVD должен подтвердить software GLES
через SurfaceFlinger. GuestAngle допускает только новый owned read-only AVD.

На Windows обязательны usable WHPX и actual WHPX execution в startup log.
AEHD и CPU acceleration fallback отклоняются. CPU2; Native RAM2048MiB/admission4.5GiB,
GuestAngle RAM2560MiB/admission6GiB; commit<=75% и нет Windows low-memory signal.
SDK не может молча поднять guest RAM сверх лимита. Во время работы проверяются
Windows low-memory и резерв RAM1.5GiB/commit82%; устойчивое давление3 samples по2s
или немедленный OS low-memory останавливает только собственное дерево SDK.
Это ограничение данного профиля, а не установленная причина исторического hard hang.

Проверенный Windows GuestAngle: Emulator37.2.13/build16740729, API36 Google APIs
x86_64 revision7 (BE2A.250530.026.F3/13894323), `-gpu lavapipe -feature Vulkan,GuestAngle`.
Приложение сохраняет OpenGL ES. Системный ANGLE переводит его вызовы в CPU Vulkan
Lavapipe; Android HWUI/compositor используют SkiaVK. Драйвер NVIDIA не используется.
Runtime, image и actual system ANGLE hashes зафиксированы в `tools/emulator-angle-driver.json`.
Другое сочетание runtime/image требует отдельной проверки и обновления контракта.

```powershell
tools\verify-mobile-tests.ps1 -Scope Related -Area polygon-styles,line-labels -AllowEmulator
```

Локальный профиль (не добавлять в Git): schema_version1, runtime — каталог с emulator.exe,
avd — имя отдельного AVD, avd_home и emulator_home — его каталоги на Q,
runtime_exe_sha256 — проверенный SHA256. SDK/ADB/build-tools задаются отдельно через SdkPath.
Явные `-EmulatorGraphics GuestAngle -EmulatorRuntime PATH -Avd NAME` также поддерживаются;
Angle оставлен как совместимый alias GuestAngle. Native игнорирует локальный профиль.
На Windows требуется установленный pywin32. Новый системный image устанавливается штатным
SDKmanager; существующие проверенные runtime/cache используются повторно. GuestAngle не
скачивает и не устанавливает внешний ANGLE package и не меняет per-app driver settings.

До native workload проверяются host selected llvmpipe, единственный guest Vulkan CPU device
(type4), boot-properties GuestAngle/SkiaVK, actual GLES renderer и путь загруженной
libGLESv2_angle.so из /proc/self/maps с SHA256. Отдельная GLSL ES3 probe различает
известный classic SwiftShader UBO дефект: fragment-first, reverse order и constant control.
Ожидания пикселей и native tests сохранены; имя renderer само по себе не считается proof.
Raw proof и crash/exit evidence сохраняются при ошибке.

Builder собирает один probe APK установленными SDK/JDK и обычным debug key.
`build/verification/emulator-gles-cache` связывает recipe, fixture/toolchain и APK hashes;
на данной машине build физически находится на Q. Временная сборка удаляется своим lifecycle.
Чужая package identity не заменяется; удаляется только probe, установленная этим запуском.

SDK запускается suspended и помещается в Windows Job до первого дочернего процесса.
Закрытие runner останавливает собственное дерево; shutdown ограничен по времени, перед
ADB emu kill проверяется принадлежность console-процесса этому Job. Чужие процессы и ADB
server не завершаются. Исходные emulator settings, включая screen timeout, восстанавливаются.
Cleanup failure не подменяет primary failure; native attempt записывается до команды,
поэтому обрыв сохраняется как незавершённая/неуспешная попытка без ложного PASS.

Full маршрутизирует native cases по `mobile-test-plan.json`. Выбранный физический
смартфон или планшет проходит графические сценарии, нагрузку и реальный офлайн.
Для офлайн-проверки он остаётся подключён по USB с выключенным Wi-Fi.
Эмулятор выполняет свой набор. Related PhoneOnly требует явный serial и не запускает AVD.
Software run не подтверждает hardware GPU/performance и не заменяет выпускной Full.
Независимая запись T40 сохраняется отдельно при диагностике прежних hard hangs.

Real-window test получает текущие transformed screen bounds непосредственно перед физическим
DOWN/UP и подтверждает доставку обоих событий кнопке. Между чтением координат и касанием
не сохраняется PNG. Synthetic first GPS fix после PNG воспроизводит reflow панели статуса;
исходные проверки закрытия режима/диалога сохраняются, прямого performClick и retries нет.

Основания: [режимы Android Emulator](https://developer.android.com/studio/run/emulator-acceleration),
[Windows Event41](https://learn.microsoft.com/en-us/troubleshoot/windows-client/performance/event-id-41-restart),
[факты и ограничения](../reference/mobile-crash-224-2026-10-27.md).

## Адресная проверка инцидента 224

Related -Area crash-startup выполняет новый empty-handles native case,
существующий сценарий линейки и MapRuntimeDiagnosticsNativeTest, включая
явный OS exit export. Оба новых метода входят в Full через прежние классы
каталога; новый каталог содержит262 методов. Это технические fixtures отдельного
verification APK, не пользовательский проект и не воспроизведение вылета224.
[Разбор и фактические исходы](../reference/mobile-crash-224-2026-10-27.md).

Related -Area render-stress сохраняет seed PID и требует другой workload PID:
два actual direct SQLite CustomVectorSource,6480 технических полигонов по65
вершин и подписи, не менее90s взаимодействия после source admission и два
recreate. Каждый цикл проверяет effective native ID, current provider и пустой
совместимый global Java feature list обоих слоёв. Schema2 evidence отвергает
прежний logical-path/VectorSource counter и warm-process запуск. Финальная
длительность записывается после последней паузы, startup/total отделены.
Сохраняются native кадры, UI responsiveness,
данные, actual GPU и peak PSS/Java/native memory. Независимое чтение native
camera подтверждает минимум50 реально изменивших центр pan и15 изменивших
zoom pinch: отправленные MotionEvent сами по себе не считаются нагрузкой.
Стартовый viewport задаётся в private preferences fixture, без изменения
GPS/производственной карты. После возврата actual camera zoom11/center0 из
четырёх viewport corners и независимой сетки/radius140 вычисляется неизменный
набор полностью видимых полигонов; каждый FID обязан присутствовать в Fill
queries. Пограничные пересечения допустимы, неизвестные FID/Point label roles
отклоняются. Малый слой может быть целиком вне viewport; это явно отражается
в coverage, а не заменяется выдуманным ожиданием. Число кадров/peak memory —
наблюдения живучести, не FPS benchmark, memory plateau/leak proof или парный787
замер. При assertion owned AVD
сохраняет снимок до закрытия Activity, native camera/lifecycle/style state,
ограниченный logcat и ещё два отсчёта через5/10s. Поздний recovery не отменяет FAIL.
Check-Publication требует актуальный результат нагрузки на том же физическом
устройстве, которое прошло свою часть Full. Приёмка разрешённого проекта
и эмуляторная часть Full сохраняются.

В цепочке после исправления теста измерения нагрузки проверяются по отпечатку
их исходной попытки и идентичности устройства. Переписывать отпечаток старого
измерения под новую сборку тестов нельзя. Повтор проваленной нагрузки включает
начальную подготовку и запуск после остановки процесса.

Related `-Area sqlite-marker` выбирает только существующий MultiPoint/custom-icon
метод SQL класса, включая PhoneOnly; Full по-прежнему содержит этот класс один
раз. Его failure PNG сохраняется в исходном разрешении (текущий AVD1080×2274)
с encoded cap2MiB,
а bounded JSON содержит global cyan/blue/magenta/red/green pixel counts и local
sample matches/dimensions. Это диагностические свидетельства, не ослабление
pixel assertions и не доказательство исправления исчезающего значка.

С26 октября2026 основной маршрут полностью локальный. Android reliability и
docs Actions оставлены только workflow_dispatch: push/PR не расходуют минуты
GitHub. Облачный запуск допустим только по отдельному запросу пользователя.
Локальный Full собирает все variants, выполняет unit/native/docs/version
проверки,36 chooser profiles и6 бывших cloud-only реальных окон при620dpi,
font200%, portrait/landscape, native/compat и settings. Успех последних хранит
обязательный `real_window_matrix`; его отсутствие блокирует публикацию.

`tools/docs-check.ps1 -RunTests` выполняет report-card guard с его unit tests,
строгий change-impact по всему task diff от fetched origin target вместе с
рабочими/новыми файлами, validator и docs tests. GitHub API/token для этого
локального сравнения не нужны. До команды сохраняется обязательный preflight.
Linux Mesa/Xvfb остаётся отдельным ручным окружением; Windows host OpenGL и
реальные Android устройства не выдаются за проверку того же Linux driver.

После release fixes26 октября каталог содержит254 метода: новый обязательный
emulator-only offline MVT случай выполняет тот же live fallback с выключенными
Wi-Fi/data и реальной native отрисовкой. Related `-Area offline-tiles` запускает
его отдельно; `-Area azimuth-text`, `persistence-catalog` и `track-delivery`
адресно проверяют соответствующие прежние методы. На Android11 capture
диалогов ждёт attach, потоковые readers не требуют InputStream API33.
Исторические отчёты253 методов не принимают новый каталог автоматически.

Related `-Area track-map-actions` адресно выполняет исходную последовательность
color/rename/hide/recreate/overlap/delete. Перед pointer сохраняются bounds,
центр и Snackbar overlap под TrackTouchQA; ошибка включает предыдущее нажатие.
Это диагностика, без повторной инъекции жеста или увеличения таймаута.
Track UI перед pointer закрывает только известный startup GPS/battery Snackbar
его штатным accessibility ACTION_DISMISS и ждёт исчезновения. Это проверка
действий фонового экрана после закрытия уведомления; dedicated power-warning
native case не исключается, системные ограничения устройства не меняются.

Full сохраняет каждую ошибку и продолжает независимые сценарии после сброса
изолированного приложения. Неразрешённый отказ или пропуск не дают допуска.
После исправления только тестов используйте выборочный повтор из предыдущего
каталога Full. Если не прошла часть сценариев на обоих устройствах, каждое
выполнит только свою оставшуюся часть. Прежние отказы остаются в истории.
Сбой сборки, подготовки, транспорта или блокировка устройства прерывают запуск.
При отсутствии проверяемых журналов и успешной очистки повторный зачёт невозможен.
При обычной проверке Related независимые сценарии продолжаются после ошибки
утверждения, а сбои транспорта и подготовки завершают проверку.

Предел загрузки программного эмулятора составляет 540 секунд. На первый
сигнал о начале теста отводится 180 секунд на эмуляторе и 60 секунд на
физическом устройстве. Инструмент сохраняет сведения об истечении срока,
завершает только свой клиент ADB и отмечает отказ. Общий предел команды
остаётся 900 секунд. Обе отдельные проверочные программы останавливаются
при независимом сбросе и завершении. Для связанных фаз с reset=False
состояние сохраняется между вызовами.

На эмуляторе после включения или восстановления Wi-Fi можно ждать до
45 секунд. Состояние адаптера и фактическое подключение проверяются отдельно.
При проверке жестов, записи и живой отрисовки ранее истекавшие ожидания
готовности окна, источника или кадра увеличены втрое. Проверяемая геометрия,
количество жестов, допуски изображения, сетевые настройки самой программы,
условия нагрузки и ожидание действий владельца телефона не меняются.

После merge на clean target пустой diff не передаётся как --enforce-diff без
путей: полный validator и unit suites продолжают выполняться. Регрессия
проверяет настоящий Windows wrapper на owned clean/changed Git fixture.

Owned AVD финализируется через собственную console даже при потере ADB;
ожидаются закрытие порта и выход launcher. cleanup.json хранит фактический
результат. PASS/gate записываются после cleanup; заимствованный AVD и общий
ADB server не останавливаются.

Если разрешённого проекта на устройстве нет, сначала согласовать проект либо
использование сохранённого policy snapshot. Только после явного выбора можно
передать `-TestProject 1403 -TestProjectFixture <approved-policy.json>` в Full
или Related `-Area project-policy`. Это ограниченный metadata-only schema1 JSON,
без accounts/features/coordinates; ID должен совпадать, source/output hashes
и explicit-policy-fixture provenance сохраняются. Без параметра прежний
discovery и обязательное уточнение остаются. Наличие проекта на новом
production устройстве из такого теста не следует.

Согласованный policy JSON передаётся через UTF-8 stdin `adb exec-in run-as`
в private files verification APK. Проверяются точный package/private parent
и SHA-256 после записи; native тест требует canonical getFilesDir. Общедоступные
копии и доступ shell к Android/data не нужны. На некоторых Android11 прошивках
внешний каталог закрыт даже для ADB; это не доказательство отсутствия проекта.

Related `-Area form-layout` проверяет оба native класса форм на эмуляторе
либо stationary verification APK. Жест сначала раскрывает touch band в
прокрученной области. Выбранное имя проверяется полностью на реальной ширине
и со строгим wrap на 320/280dp компонентах; одна строка допустима, если текст
помещается в широком окне. Camera/heading isolation accuracy fixture сохраняет
native radius tolerance .08m и 30-секундное ожидание с подробным sample state.

Related `-Area offline-sync` выполняет весь SyncOfflineAndWalkGpsTest только
на эмуляторе. Ожидание после возврата Wi-Fi допускает один штатный WorkManager
backoff и scheduler latency (60 секунд); offline zero-attempt/no-sync и final
SUCCEEDED assertions сохранены. Ошибка содержит attempts/stop reason/eligible
time и network connected/validated. Production worker не меняется.

Related `-Area form-navigation` запускает весь CascadingFormsTest в том же
порядке, что Full; с явным PhoneSerial доступен stationary verification APK.
Перед реальным жестом fixture ждёт фокуса окна, завершённой раскладки и
стабильной видимой области; сам жест не переигрывает при ошибке. Сбой содержит
геометрию контрола/родителей и состояние окна. Внешнее системное окно означает
FAIL проверки окружения, не право нажимать за пределами UID тестового APK.
Для blank-area subcase создаётся отдельная некликабельная область вне Tabs:
центр ScrollView не считается доказательством пустого места. Перед единственным
свайпом цель раскрывается штатной прокруткой; проверка значений сохраняется.

Related `-Area map-teardown` адресно воспроизводит отложенный SDK тап при
закрытии/пересоздании MapView и исходный сценарий линейки. Проверка идёт на
эмуляторе с strict mode; оба метода входят в Full через MapEditingToolsTest.

Адресная проверка управления треками: `tools/verify-mobile-tests.ps1 -Scope Related -Area track-controls`.
Она использует verification APK и включает виджеты/жесты, native pixels/order,
Save/Cancel, пересоздание и отказ удаления активного трека. Stationary поднабор
доступен с явным PhoneSerial; recorder/retry выполняется на эмуляторе. Полная
регрессия записи/выгрузки — Related tracks, редактора — Related feature-editing.

## Новые стили полигонов

Для полного адресного покрытия стилей: Related -Area styles. Быстрый пакет polygon-styles включает три новых класса с шестью методами. Явные -PhoneSerial и -PhoneOnly используют только отдельный verification APK. Текущую сборку проверять до -SkipBuild; runner сохраняет fingerprint всех владельцев. Full не запускается при обычной сборке и остаётся обязательным перед публикацией. Контракт: [настройки полигонов](../architecture/polygon-style-controls.md).

## Точечные стили и «Светлячок»

`tools\verify-mobile-tests.ps1 -Scope Related -Area styles` выполняет 16 native
rendering cases, сценарий редактора с 72 локальными профилями и отдельный переход
живого точечного tile-слоя к classic fallback (18 native cases). Явные
`-PhoneSerial <serial> -PhoneOnly` разрешают только неподвижные проверки в
verification APK. Тесты не меняют системные font/display настройки смартфона.
Pixel evidence сохраняется в `files/firefly-qa` изолированного приложения;
квитанция runner содержит точные исходы. [Контракт](../architecture/point-firefly.md).
Full по-прежнему выполняется отдельно перед публикацией.

## Проверки копирования и преобразований

Недельные напоминания: Related `-Area maintenance` проверяет новый native UI и
существующий updater transfer/ready/non-roaming путь на эмуляторе. Неподвижные
новые проверки доступны с явным PhoneSerial в verification APK. Новый класс
входит в физический набор Full; системные настройки устройства сохраняются. Контракт:
[напоминания](../architecture/maintenance-reminders.md).

`tools\verify-mobile-tests.ps1 -Scope Related -Area feature-editing` проверяет новые команды на эмуляторе. Добавить `-PhoneSerial <serial>` для трёх неподвижных проверок на verification APK смартфона; `-PhoneOnly` выполняет только эту разрешённую часть с обязательным serial. Системные настройки смартфона не меняются. Native исходы/полнота сохраняются по каждому сценарию; Related не заменяет Full. Каталог/маршрутизация находятся в mobile-test-plan.json. [Контракт и покрытие](../architecture/feature-copy-transform.md).


## Ускорение эмулятора в Windows

Если `emulator -accel-check` сообщает об отсутствии Android Emulator hypervisor
driver, проверить и WHPX: это может быть сообщение о fallback после отключения
основного Windows hypervisor. Read-only диагностика:

```powershell
Get-CimInstance Win32_ComputerSystem | Select-Object HypervisorPresent
Get-CimInstance Win32_Processor | Select-Object VirtualizationFirmwareEnabled
Get-CimInstance Win32_OptionalFeature -Filter "Name='HypervisorPlatform'" | Select-Object InstallState
(Get-ItemProperty 'HKLM:\SYSTEM\CurrentControlSet\Control').SystemStartOptions
```

На проверенном ноутбуке 2026-10-23: BIOS virtualization=true, WHP InstallState=1,
но HypervisorPresent=false и текущие boot options содержат
`HYPERVISORLAUNCHTYPE=OFF`. Журнал Hyper-V-Hypervisor фиксирует успешный запуск
2026-10-09; текущая Windows загружена 2026-10-20 с запретом запуска. Момент и
инициатор изменения boot option не установлены. SDK emulator 35.6.11 установлен
с 2025-07-25; свидетельств его недавнего обновления нет.

Возврат `bcdedit /set hypervisorlaunchtype auto` требует Administrator/UAC и
последующей перезагрузки. Выполнять по явному выбору пользователя, затем повторить
`emulator -accel-check` и изолированный Related. До повторного запуска не считать
ускорение восстановленным. Не заменять это установкой AEHD или отключением
защитных функций вслепую. [Android WHPX](https://developer.android.com/studio/run/emulator-acceleration#vm-windows),
[Microsoft BCDEdit](https://learn.microsoft.com/en-us/windows-hardware/drivers/devtest/bcdedit--set).

По явному выбору пользователя 2026-10-23 выполнен возврат Auto через Windows UAC;
BCDEdit readback подтвердил `Off → Auto`. Перезагрузка отложена пользователем.
Текущий загруженный сеанс сохраняет Off/HypervisorPresent=false до перезапуска;
проверка ускорения и emulator Related после перезагрузки остаются открытыми.

Актуализация 2026-10-26: после последующих настроек/перезагрузок WHP,
VirtualMachinePlatform и WSL фактически Disabled, Hyper-V/VBS не работают.
По явному выбору пользователя сохраняется выключенный Windows hypervisor:
в BCD закреплён `hypervisorlaunchtype Off`, установлен уже имеющийся подписанный
AEHD2.2. `emulator -accel-check` подтвердил usable/exit0 без новой перезагрузки.
Следующая загрузка требует readback BCD/HypervisorPresent/AEHD; обычный reboot
не должен считаться новой настройкой Auto. Google объявил sunset AEHD
31 декабря2026 и рекомендует WHPX; будущий переход согласовывается отдельно.
Подробности и Full06 environment failure:
[квитанция](../reference/mobile-full-2026-10-25.md#шестой-full-блок-среды-после-перезагрузки-26-октября).

## Регрессии GlitchTip 2026-10-23

`bugreports` включает технический `CompassTouchTest`: actual CompassImage touch
rotation при null Vibrator, отдельный verification APK, без GPS/учётных записей
и изменения системных настроек. Класс внесён в phone roster. GPS native tests
сохраняются на эмуляторе: ordinary no-fix не создаёт отчёт даже после долгого
ожидания и восстановления; sustained callback stall сохраняет retry/recording
и snapshot v3 timing. С учётом копирования и преобразований каталог — 43 classes / 223 methods.
Unit policy/OS matching и CLI protocol tests не заменяют native delivery/release gate.
Подключение к сервису и безопасный export: [runbook](glitchtip-triage.md).

Updater transfer regression удерживает ответ до явного DESTROYED ActivityScenario,
проверяет terminal state, затем отпускает байты и сверяет файл/отсутствие .part.
Первый MainActivity может закончить startup route самостоятельно: тест больше
не пытается перевести уничтоженный экземпляр в CREATED или RESUMED. Это проверка
технического transfer helper, а не фактического скачивания production APK через Doze.

VerificationTestRunner начинает native scenarios после реальных отложенных
startup callbacks (+3 секунды), pending миграции подложек и workspace leases.
Отдельный marker тестового Application стоит за callback восстановления журнала,
поэтому recovery не удаляет synthetic project/account pairs, создаваемые тестом.
Проверочная программа ждёт до 90 секунд на эмуляторе и до 30 секунд на физическом
устройстве. Превышение срока остаётся ошибкой. Startup workers
продолжают выполняться, production Application и рабочие данные не меняются.

Адресная область `recovery-cold-sync` запускает ProjectRecoveryColdSyncTest
по одному методу в свежем процессе отдельного verification APK. Только при
выборе этого класса runner снимает probe до Application.onCreate: активной
модели ещё нет, прежний MapBase.getInstance действительно недоступен, а
ProjectRecoveryGuard читает detached layer без исключения и создания карты.
Остальные сценарии ждут прежний startup barrier и не открывают Activity.
Проверяются реальные SQLite/архив/очередь, parent и thread-scope isolation,
запрет pull/push удержанной копии, один отправитель после review и read-only
сверка позднего ACK исходника. Endpoint только 127.0.0.1; проекты, аккаунт,
фото и form sidecar синтетические. Закрываются свои jobs/workspace/account,
реестр восстанавливается. Системные radio/font/display настройки не меняются.
Область включена в физическую часть Full и Related stationary routing; прежние
emulator-only fixtures и их admission assertions сохранены. Это адресная
приёмка механизма, не Full, живой NGW или выпуск.

В 229 общий barrier дополнен awaitIdle DefaultBasemapInitializer: instrumentation
ожидает worker вне главного потока в пределах общего срока подготовки,
а ошибка извлечения завершает запуск ошибкой. Cold case DefaultBasemapStartupTest
включён в isolated_methods/emulator и область startup-basemap. Он обязан увидеть
реальную scheduled распаковку mapnik.zip с 1436 entries, main heartbeat во время I/O,
совпадение встроенного tile и освобождение временного каталога/lease.
Предварительное создание OSM или подмена ресурса не удовлетворяют этому oracle.
Результат последней полной 229 матрицы ожидается; прежние failed startup receipts
сохраняются и не превращаются в пропущенные либо успешно выполненные сценарии.

Единственное исключение ожидания полного ZIP в runner — выбранный cold basemap case:
он сам наблюдает активный worker после настоящих startup callbacks, до завершения
распаковки. Он не создаёт synthetic проекты и не отменяет workspace lease.
Повторные main heartbeats ограничены 5 секундами. Watchdog допускает не более 30
секунд без изменения монотонной callback revision; полный test ограничен 120 секундами
в пределах общей команды в 900 секунд. Маркер начала теста обязателен за 180 секунд
на эмуляторе или за 60 секунд на устройстве. Готовая подложка не подставляется.
Callback revision отслеживает продвижение setValue, чьё значение — cumulative compressed
bytes. Отдельные oracle 1436 ZIP entries, file count, tile hash, successful publication,
staging cleanup и lease finish сохраняются. Worker failure остаётся failed test.

ProjectSyncRunnerTest ждёт завершения pending стартовой миграции подложек и
активных workspace leases до подготовки синтетических проектов, с лимитом
30 секунд. Проверка только isBusy недостаточна: миграция запланирована на
три секунды после старта и может ещё не получить lease. Таймаут — ошибка,
а не пропуск проверок; реальные migration/sync/creation функции не подменяются.

Методы LocationOrbitTest запускаются отдельно с очисткой verification workspace,
как остальные независимые графические fixtures. Orbit smoke пересоздаёт Activity,
меняет камеру и оставляет MapDrawable в Application; следующий тест точности не
должен получить прежний renderer/style до готовности нового экрана. Все методы,
проверки пикселей, native circle и исходного Location остаются обязательными.
Ожидание переключения сектора проверяет также radius native source geometry
56 dp (прежний допуск 1,5 dp). При выключении layers исчезают раньше завершения
setGeoJson, поэтому пустая rendered query сама по себе не означает готовность
скрытой геометрии. Утверждения о сохранности geometry и видимости не ослаблены.

Перед каждым классом физической части runner проверяет deviceLocked текущего Android
пользователя через dumpsys trust. При блокировке он выводит WAIT и до десяти минут
ждёт ручной разблокировки до очистки verification workspace и старта UI-тестов.
PIN не обходится, системные timeout/font/display/radio настройки устройства не
меняются. Неизвестный формат lock state завершает проверку явной ошибкой.
Full сначала выполняет независимые emulator suites, diagnostics и UI matrix,
затем классы выбранного физического устройства. Блокировка устройства не
останавливает эмуляторную часть. Квитанция требует обе части Full.

Linux CI компилирует Kotlin внутри build daemon и завершает его перед запуском
эмулятора. Host OpenGL/Mesa сохраняется для glyph/image assertions, Vulkan
эмулятора отключён через -feature -Vulkan по
[официальной рекомендации для GLES](https://developer.android.com/studio/run/emulator-troubleshooting).
Это настройка среды тестирования; все native cases и pixel assertions обязательны.
Emulator binary закреплён на 35.6.11 / build 13610412, используемом в local Full.
Незакреплённый 37.2.12 / 16428233 терял host EGL process после native suite
при переходе к enlarged-UI profile. Обновлять pin только с полным graphics/UI
прогоном; параметр emulator-build описан в
[android-emulator-runner](https://github.com/ReactiveCircus/android-emulator-runner#configurations).

BackgroundGpsNativeTest проверяет Home без остановки GPS, двойной Back,
настоящее удаление задачи из recents, disarm до повторного открытия и сохранность
отдельного recording listener, реальных TrackerService и WalkEditService.
Возврат после Home использует AppTask.moveToFront для настоящего фокуса задачи.
Новые методы этого существующего emulator-класса автоматически входят в
Related gps-recovery/location и Full; их пропуск не допускает публикацию.

Один runner разделяет связанные проверки после доработки и обязательную полную
приёмку перед публикацией. Рабочий проект телефона не является тестовой базой.
Опциональный `fieldVerificationChecks=true` создаёт отдельный Debug APK «ЛИСА
автотесты»: `com.nextgis.mobile.verification.debug`, отдельные provider/account
IDs, пустой production DSN и собственные SQLite/preferences/files. Profile не
создаёт Release variants. Обычные Lisa/Belka/Debug и их версии сохраняются.

VerificationTestRunner допускает физический смартфон или планшет с явным serial и
`verificationPhone=true`; его Application проверяет BuildConfig и точный package.
Runner устанавливает/очищает только эту фиксированную identity. Между классами
восстанавливается пустая синтетическая база; реальные accounts не импортируются.
Стационарные native suites физической части не переключают radios, глобальный
font/display и не требуют настоящего движения. Эти сценарии идут на эмулятор.
Для офлайн-тайлов оператор отдельно отключает сеть на выбранном USB-устройстве.

## Треки и обычные стили

Related поддерживает область `styles`; она проверяет synthetic обычные векторы
после сохранения rule JSON, native properties и pixels с bundled fonts/images.
Configured local-vector-tiles исключены по режиму и GeoJsonSource guard.
Ранее host OpenGL и отдельный Linux Xvfb/Mesa использовались для graphical
smoke; эти исторические условия не разрешают нынешний `-gpu host`. Текущий
локальный admission допускает только подтверждённый software renderer с
явным разрешением; glyph/bitmap pixels всё равно должны пройти native assertions,
иначе сохраняется FAIL/непроверено. В styles fixture стартовый
geo-dialog отключён только в verification preferences, camera и скрытый
underlay синхронизированы с моделью карты.
SharedTracksTest проверяет общую историю треков и запрет смены проекта при записи.
Перед переключением или удалением проверка повторно убеждается в доступности
проекта в потоке интерфейса. Фоновый обмен может занять проект, пока действие
стоит в очереди. Тест ждёт в пределах исходных 30 секунд и вызывает действие
один раз. Отказ остаётся ошибкой. Отдельная проверка запрета переключения
во время записи вызывает операцию напрямую и ожидает отказа.
Проверяются также настоящая база `layers.db` из DatabaseHelper, сохранность новых
треков при импорте старой истории, восстановление записи и запроса остановки,
импорт из неактивных проектов с совпадающими ID. Методам SharedTracksTest
назначены отдельные запуски в Related tracks/map и на эмуляторе в Full.
Пример: `tools\verify-mobile-tests.ps1 -Scope Related -Area tracks,styles`.
Контракты: [треки](../architecture/shared-tracks.md),
[матрица стилей](../architecture/classic-style-verification.md).

## После доработки

Related `-Area updater` запускает `AppUpdateNativeTest` на изолированном эмуляторе:
сохранение проверенного файла при остановленном Activity, сетевую политику и
диалог «Обновление готово» с одной кнопкой «Установить» при крупном интерфейсе и жест «Назад».
Unit `AppUpdate*` дополнительно проверяют Range, обрывы/роуминг, размер/hash,
сертификат и offline ready state. Эти технические проверки не заменяют
`SMOKE-SELF-UPDATE` с опубликованным APK и системным установщиком реального телефона.

Отдельный `LocalVectorTileLabelTest` в Related `map` проверяет локальные MVT:
одна подпись исходного квартала на границе тайлов, zoom/style reapply, реальные
пиксели текста/заливки/контура и один VectorSource с прежними тремя style layers.
Это не часть матрицы classic стилей. Общий native каталог содержит 198 cases.

```powershell
.\tools\verify-mobile-tests.ps1 -Scope Related -Area layers
```

Это собирает verification APK, выбирает/запускает read-only API 36 эмулятор,
выполняет нужные классы и для выбора слоёв проверяет крупный интерфейс.
Область `gps-recovery` проверяет GPS episode snapshots, парное восстановление и bounded listener retry, затем native background lifecycle; новые cases включены в Full.

Области: `cursor` (графический smoke курсора поверх синего трека, переключение сектора компаса после resume/hot/lite reload и настоящий чекбокс местоположения в обеих темах), `accuracy` (порог встроенного GPS в панели/круге и крупный интерфейс), `help` (ссылки помощи и крупный интерфейс), `layers`, `forms`, `sync`, `location`, `tracks`, `styles`, `map`, `scripts`,
`diagnostics`. Можно передать несколько `-Area`, явный `-EmulatorSerial`,
`-Avd`, `-SdkPath`, `-PythonPath` и `-OutputPath`. Для локального повтора уже
собранного тестового APK существует `-SkipBuild`; он не разрешён для Full.
Не нужно повторять весь Full после каждого небольшого изменения.

## Перед публикацией

Подключить выбранный смартфон или планшет по USB с разрешённой отладкой,
разблокировать его и оставить подключённым для UI-тестов. Нужны Python 3, Android SDK/API 36 AVD и JDK сборки; Windows wrapper
использует установленный Python launcher и при необходимости JBR Android Studio.

```powershell
.\tools\verify-mobile-tests.ps1 -Scope Full -PhoneSerial SERIAL -AllowEmulator
.\tools\verify-mobile-tests.ps1 -Scope Check-Publication
```

**Только для 3.1.2.38 (232).** Владелец 25 декабря 2026 года исключил ручное включение
авиарежима на телефоне. Для этой версии Full и Check-Publication назначают
единственный метод DirectVectorTilesOfflineTest эмулятору. Он отключает сеть,
проверяет её отсутствие и автономную отрисовку. В квитанции указывается
`checks.offline_routing`. Физический авиарежим не засчитывается как пройденный.
На смартфоне остаются остальные проверки, включая нагрузку. Для других версий
действует обычное распределение. Состав Related сохраняется. Для проверки
возврата из настроек фоновой геолокации используйте область `track-permission`
на эмуляторе. SYNC-06 выполняется на настоящем стенде, после исправления теста
четыре этапа принимаются вместе с серверным подтверждением.

### Повтор после исправления тестов

Если Full завершился с ошибками в самих тестах, сначала установите причину.
Сохраните исходный каталог с журналами, результатом, очисткой и файлом
`full-attempt.json`. Исправьте только тесты и связанные с ними пояснения.
После этого используйте отдельный каталог результата.

```powershell
.\tools\verify-mobile-tests.ps1 -Scope Full -RetryFailedFrom 'Q:\Codex\Scratch\<задача>\full-01' -TestFixReason 'Исправили ожидание доступной сети в тесте' -AllowEmulator -OutputPath 'Q:\Codex\Scratch\<задача>\full-02'
.\tools\verify-mobile-tests.ps1 -Scope Check-Publication
```

- Не подключайте смартфон повторно, когда на нём всё прошло. Обратный случай
  работает так же. Для повтора только на смартфоне укажите `-PhoneSerial`
  того же устройства. Эмулятор в этом случае не запускается. Для повторов
  на эмуляторе по-прежнему нужно разрешение `-AllowEmulator`.
- Сохраняются успешно завершённые методы из группы, в которой упал другой метод.
  Подтверждение требует парных записей начала и успеха и согласованного итога JUnit.
  Пропуск, оборванный журнал или отсутствующее подтверждение не дают зачёта.
  При следующем отказе передайте каталог последней попытки.
- Пройденные профили окна сохраняются по отдельности. Если не прошла зависимая
  последовательность, например подготовка и холодный запуск карты, выполните
  её полностью. Необходимо реальное состояние предыдущего процесса. Отдельную
  проверку ответа HTTP можно повторить независимо от аварийной доставки.
- При каждом повторе проверяются сборка, документация и версии. Контроль входов
  охватывает все репозитории. Повтор разрешён при документированной правке тестов,
  если остались прежними код программ, версии, зависимости, состав тестов,
  маршрутизация и файлы приложений. При изменении продукта требуется новый Full.
- Итоговая квитанция содержит происхождение каждого зачёта и предыдущие отказы.
  Храните каталоги всех попыток до конца публикации. Check-Publication вновь
  проверяет их контрольные суммы, журналы, условия USB-офлайна, нагрузку,
  подтверждение доставки после остановки процессов и оба набора окон.
  Related, CI и частично выполненный Full не заменяют эти доказательства.

`-PhoneSerial` принимает серийный номер выбранного смартфона или планшета.
Если эмуляторов несколько, передайте `-EmulatorSerial SERIAL`.
Полный прогон включает все unit tests app/maplib/maplibui, tests самого runner,
APK version matrix Lisa Debug/Lisa Release/Belka Release и документационный
validator. Native `@Test` маршрутизируются по `mobile-test-plan.json`.
Выбранный смартфон или планшет проверяет формы, выбор, SQLite, стили карты,
курсор, офлайн-тайлы и нагрузку на карту. Эмулятор проверяет mock GNSS, трек,
обход, permissions, radio, диагностику и оконные профили. В Related графические
сценарии можно запускать на эмуляторе.
Все устройства используют одинаковую verification identity. Удаляются только
данные отдельного тестового приложения.

Для офлайн-тайлов выбранное устройство должно быть единственным USB-устройством
Android в ADB. В конце физической части Full по запросу runner вручную включите
авиарежим и выключите Wi-Fi, оставив USB-кабель и разблокированный экран.
После проверки верните прежние настройки.

Diagnostic delivery полностью локальный: offline handled/fatal/restart/reconnect
и HTTP 503 retry, synthetic DSN и loopback receiver через временный adb reverse.
Crash phase считается пройденной только в заранее выбранном сценарии вместе
с последующим подтверждением сохранённого отчёта. Реальные серверы не нужны.
Эмулятор для screenshot graphics использует working EGL/GPU host. GNSS fixes,
speed gates, gap/pause/recovery проверяются синтетическими координатами; RF,
глушение спутников, реальный холодный старт и расход аккумулятора требуют
отдельной полевой проверки.

Выбор слоя проверяется при density 420/540/617, font 1.0/1.3/2.0, обеих темах
и ориентациях: native viewport, полный текст, последняя строка, реальные выбор
и Cancel. Стандартные matrices панелей/настроек/форм проходят соответствующие
native классы. Эмуляторные системные настройки восстанавливаются в finally;
автоматически созданный runner эмулятор завершается без сохранения snapshot.

## Результат и gate

Перед первым device/ADB действием runner собирает либо проверяет точную пару
verification app/test APK. Успешный normal/Full assemble сохраняет atomic
`build/verification/apk-build.json`: fingerprint до/после сборки должен совпасть,
фиксируются полные SHA256/размер/package/path обоих APK, точные verification
Gradle flags/tasks и hashes wrapper/launcher. После ошибки/interruption сборки
прежний basis этого assemble не остаётся зелёным. Секретные Gradle properties,
keystore и credentials в receipt не копируются.

`-SkipBuild` разрешён только для Related с существующим успешным basis,
совпадающими текущими исходниками/recipe и той же byte-exact парой APK.
Legacy/missing/stale/mixed/tampered receipt/APK отклоняются до выбора устройства.
После введения guard первый запуск выполняется без `-SkipBuild`; известную
ручную прошлую сборку нельзя задним числом объявить build basis. Далее один
проверенный build переиспользуется для разных методов без повторной компиляции.
Full по-прежнему сам собирает APK и запрещает SkipBuild.

Пара повторно проверяется перед/после установки и до/после финализации прогона.
Новые schema2 progress/result включают build_basis с его digest и hashes APK.
Check-Publication требует basis внутри успешного Full и сверяет сохранённую
пару с текущими файлами APK; прежний source fingerprint сам по себе недостаточен.
Эта локальная цепочка доверяет штатному успешному Gradle и проверке package
через aapt. Она не является подписью воспроизводимой/hermetic сборки и сама
не подтверждает bytes установленного PackageManager APK. Публикация production
release остаётся отдельным запрещённым без команды действием; связывание
release candidate hash с Full/publisher — явный следующий delivery follow-up.

При выборочном повторе сохраняется отпечаток каждой пары APK. Новая версия
тестового APK разрешена после исправления тестов. Сравниваются контрольные
суммы проверочного приложения и двух подписанных файлов выпуска. Смена
любого из этих трёх приложений исключает заимствование прежних результатов.

Логи каждого класса и профиля, `progress.json` и `result.json` находятся в
игнорируемом `build/verification/<UTC-run>/`. Только полностью успешный Full
пишет `build/verification/full-passed.json`. В отчёте записаны device SDK/hardware,
source fingerprint, выполненные cases и unit/docs/version/UI acceptance.
Raw production базы/credentials не входят в отчёт или Git.

Для выборочного повтора сохраняются контрольные суммы и список незачтённых
сценариев. Исходные файлы попытки остаются в её собственном каталоге.
Файл `round.json` содержит результаты только текущего повтора. При полном
покрытии `result.json` и `full-passed.json` содержат историю и номера попыток,
в которых подтверждены методы и профили. В режиме проверки допуска файлы
исходных попыток должны оставаться доступными.

`Check-Publication` сверяет отчёт с текущим кодом, тестами и build recipe всех
потребляемых модулей. Изменение версии, программы или плана требует нового Full.
При исправлении только тестов можно подтвердить покрытие по цепочке попыток.
Source fingerprint учитывает рабочие правки, не только Git HEAD; doc-only
правки не инвалидируют выполненную проверку кода. Зелёный Related/CI, `adb`
exit code или `OK (0 tests)` не подтверждают Full. Assumption skip не является
выполненным case: все требуемые cases должны пройти хотя бы в одном запуске.
Новый класс без маршрутизации блокируется сразу, новые методы класса входят
в ожидаемый набор автоматически.

Gate дополняет существующий аудит merge/dependency closure. Review pins
незамерженных библиотек по-прежнему блокируют выпуск даже при зелёном Full.
APK publication этим runner не выполняется.

## Разрешённый проект для интеграционной проверки

По разрешению пользователя используется проект 1403 «Для инженеров Геоникл».
Full ищет его в Collector workspaces выбранного физического устройства, читает только
`project.json`, состав `map.ngm` и политики векторных слоёв. Whitelist snapshot
содержит названия, geometry type и edit/sync flags: без accounts, endpoints,
credentials, features, координат и форм. ProjectLayerSelectionTest создаёт
пустые локальные аналоги и вызывает штатный `MapFragment.addNewGeometry`;
проверяет все разрешённые слои, исключение read-only, многорядный viewport и
реальное касание Cancel. Проект на устройстве остаётся исходным тестовым источником.

Если 1403 отсутствует или совпал в нескольких workspaces, runner **спрашивает,
на каком проекте можно протестировать**. Интерактивный терминал принимает
ID/название/каталог; non-interactive возвращает вопрос до проектных действий.
Агент должен передать вопрос пользователю и после ответа повторить:
`tools\verify-mobile-tests.ps1 -Scope Full -TestProject <разрешённый-проект>`.
Не подставлять другой проект автоматически. Явный выбор хранится локально в
игнорируемом `build/verification/authorized-test-project.json`. Полный receipt
содержит ID и checksum snapshot. Related на эмуляторе использует синтетические
fixtures и не зависит от доступности телефонного проекта.

Перед каждым классом runner будит тестовый экран и пытается закрыть уже
доступный keyguard; защищённый PIN не обходится. Только verification Activities
удерживают экран включённым до закрытия; системный timeout телефона не меняется.

Сопутствующие source guards и parser/selection tests проверяют отсутствие
неявной замены проекта, неоднозначный remote ID, incomplete instrumentation,
assumption skips, explicit fatal phase и stale full receipt.

ProjectScriptsTest запускает настоящие JNI/Binder правила на смартфоне,
включая быстрые последовательные вызовы. Test Application обязана сохранить
ранний isolated-process guard до prefs/permissions/diagnostic initialization;
script services не получают основную GIS Application initialization.

Классы из isolated_methods в mobile-test-plan.json выполняются по одному методу
в новом процессе с чистой verification базой. MapEditingToolsTest использует
этот режим: служебные prefs/сервисы и состояние камеры предыдущего сценария
не должны определять следующий тест. Все 17 assertions остаются обязательными;
это разделение тестовых fixtures, без пропуска сценариев или ослабления проверок.

ProjectSyncRunnerTest также использует per-method isolation: изменения схемы
и outbox одной фикстуры не наследуются следующим сценарием. Межпроцессная
диагностическая цепочка остаётся исключением и сохраняет данные намеренно.

Emulator-only Android reliability CI запускает связанные map/layers проверки
через этот же runner, вместо наследования map state между методами. Проверка
разрешённого проекта на выбранном физическом устройстве остаётся обязательной в local Full и не
подменяется CI.

CI reliability invokes Related map/layers/tracks/styles. SharedTracksTest runs
only through its per-method verification profile; the broad legacy CI package
excludes it. The loopback delivery suite now requires nine successful cases,
including the delayed-ACK/replacement-point scenario. Current Full catalog has
194 required native cases; historical 177-case receipts cannot admit this runtime.

## Регрессии из GlitchTip — 2026-10-17

`tools/verify-mobile-tests.ps1 -Scope Related -Area bugreports` запускает isolated
SyncRecoveryJournalNativeTest, MapRuntimeDiagnosticsNativeTest и DiagnosticsNoiseTest.
Проверяются interrupted disk enqueue/ACK, blocked startup/query, реальная local
queue_full, envelope HTTP details и cold-start backlog. Runner выполняет seed и
restart отдельно, а остальные HTTP cases — с чистым cache. Область включена в
штатный GitHub related runner; дублирующиеся cases map/bugreports не повторяются.
Full catalogue содержит 207 native cases; прежние Full receipts это новое
содержимое не подтверждают. APK пока не опубликован.

Native runner после каждого rendering case сохраняет bounded PNG из фиксированных QA-папок verification-приложения: до 4 MiB на файл и 16 MiB на case, только безопасные PNG-имена, SHA-256 index. Рабочие файлы приложения не читаются. Отдельный case живого образца проверяет реальные pixels точек/линий/полигонов и изменение alpha настоящим жестом до Save.

Адресная область style-categories проверяет настоящую строку категории, наследованные настройки, Cancel/Save и отдельную кнопку удаления. NativeStyleTouch перед targeted инъекцией ждёт фокус окна и стабильную видимую область в физических координатах. Касание высокой кнопки допускается только внутри пересечения с viewport прокрутки и экраном; для SeekBar дополнительно видима настоящая точка минимального значения. Регрессия создаёт частично обрезанную кнопку и проверяет доставку реального касания. UID guard Android сохраняется.

Адресная область `style-editors` запускает FireflyStyleEditorTest и PolygonStyleEditorTest: обе матрицы и два отдельных случая живого образца/реальной категории, 4 native метода. Она предназначена для изменения тестового ввода и не заменяет остальные rendering-сценарии `styles` или Full перед публикацией.

## Треки: подтверждение Stop и прежние цвета

Related `-Area track-followup` запускает TrackStopConfirmationTest (map/menu/
notification, Cancel/Back, stale UUID, split и 24 профиля окна),
LegacyTrackColorsNativeTest (реальный v1→v2), TrackControlsTest (native GPU),
а на эмуляторе также прежние Stop/retry и shared-track сценарии. Для stationary
проверки на разрешённом устройстве указать `-PhoneSerial`; используется только
отдельная verification-установка, системные настройки телефона не меняются.

Матрица Stop дожидается стабилизации окна после поворота экрана.
Целевое касание вычисляется по видимой кнопке Cancel с учётом
преобразований её контейнеров и границ окна. Тест проверяет один DOWN и UP на
кнопке, фактическое закрытие диалога и продолжение записи текущего трека.

Related `-Area line-labels` включает VisibleLineLabelsTest и cross-geometry regression VectorStyleRenderingTest. `-Area firefly-editor-ui` проверяет текущий редактор без кнопки пресета в 72 профилях Save/Cancel. Обе области имеют stationary verification phone routing. PNG `line-label-qa` сохраняются bounded collector перед reset. Фактические результаты фиксируются в квитанции задачи.

Related `-Area cursor-rendering` запускает оба LocationOrbitTest метода
отдельно с очисткой verification workspace. Scene barrier предшествует
техническому fix; timeout включает source/cache/camera/loading diagnostics.
Это не отменяет обязательный полный набор и исходные native assertions.

Related `-Area track-candidates`: четыре stationary native сценария общего
выбора, прежних track actions, длинного списка (72 UI profiles) и group order
полевая линия/точки после reload/reorder. Явный PhoneSerial использует только
verification APK. Два новых метода TrackControlsTest обязательны в Full;
текущий catalogue — 53 класса /253 native methods.

## MOB-03: холодная тяжёлая карта и аварийная доставка

Related render-stress сохраняет техническую карту в одном процессе, открывает её
в другом и проверяет90s pan/pinch, два Activity recreate,6480 полигонов по65 вершин,
живой UI/кадры/финальную отрисовку. Родитель сохраняет crash/exit/activity/workload
свидетельства AVD до reset/finalization при assertion. Fixtures остаются только в
verification APK. Related crash-delivery выполняет настоящий SIGKILL без SDK
capture и SIGABRT с OS tombstone, затем replay/offline/reconnect через настоящий
durable transport и локальный receiver. Нормальные User/update stops — отрицательный
контроль. Неполный run либо сбой последнего case не становится PASS из-за успеха
предыдущих фаз.

Full выполняет графические сценарии и нагрузку на одном выбранном физическом
устройстве, смартфоне или планшете, подключённом по USB. Check-Publication
сверяет успешную фактическую нагрузку с серийным номером этого устройства,
идентичностью ОС и оборудования, исходниками и APK из той же квитанции Full.
Эмулятор выполняет собственный набор сценариев.

## Приватное исследование холодной отрисовки, 28 октября 2026

MOB-04: добавлен default-OFF локальный сборщик потребителей, включаемый только
`-PprivateResourceProfiling=true` в приватной сборке. Подробные tile wall/same-TID
CPU/counts, SDK frame/texture/buffer stats и процессная память сохраняются с явными
потерями/лимитами. Нативные allocations и CPU samples собираются отдельными
ограниченными окнами. Это диагностика, без долгосрочного кеша/изменения геометрии,
бизнес-данных или новой приёмки. Full/публикация остаются отложенными.
Контракт/ограничения: [производительность карты](../architecture/map-performance.md#приватное-исследование-холодной-отрисовки-28-октября-2026).
Порядок ручного сеанса: [runbook](../runbooks/manual-resource-profiling.md).

## Подготовленные Related области —2ноября2026

`Related -Area direct-vector-tiles` выбирает direct old-config/schema/rights,
живые Firefly/polygon edits, classic matrix, polygon pixels и mixed chooser.
На том этапе офлайн-проверка выполнялась на эмуляторе. Текущий адресный
офлайн на USB-смартфоне запускается через `Related -Area offline-tiles -PhoneOnly`.
`Related -Area underlay-migration` выбирает exact-control/queued-cancel и RU
progress/Cancel layout. Это UI/session coverage, не реальный перенос Debug.

Перед cleanup collector сохраняет PNG из фиксированных QA folders и единственный
allowlisted `firefly-qa/classic-binding.json` (валидный JSON object, <=64KiB).
Остальной JSON не извлекается; PNG<=4MiB, общий budget16MiB и fixed package
сохраняются. `underlay-qa` содержит только технические скриншоты прогресса.

Пользователь отключил телефон и отложил живые проверки. После source changes
выполнена только компиляция main и unit/native test sources и static docs/source
checks; JVM/Related/Full не запускались заново. SM-X115 исключён владельцем,
GitHub Actions запрещены, software emulator ждёт новой команды. Исторические
FAIL и b165 APK не относятся к current-source acceptance.
