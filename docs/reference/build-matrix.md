---
title: Матрица сборки и версий
type: reference
last_verified: 2026-12-20
related_code:
  - build.gradle
  - gradle/wrapper/gradle-wrapper.properties
  - app/build.gradle
  - maplib/build.gradle
  - maplibui/build.gradle
  - tools/verify-apk-version-matrix.ps1
  - tools/mobile-test-plan.json
  - .github/workflows/android-reliability.yml
  - .github/workflows/docs-validate.yml
  - docs/scripts/check_change_impact.py
  - docs/scripts/validate_docs.py
  - docs/scripts/change_impact_knowledge.py
  - docs/scripts/module_manifest_knowledge.py
  - docs/scripts/prose_knowledge.py
  - docs/tests/test_change_impact_ci.py
  - docs/scripts/structured_view_proof.py
  - tools/docs-check.ps1
---

# Матрица сборки и версий

## Проверка кандидата 231

Проверьте установку ЛИСЫ и БЕЛКИ 3.1.2.37 / 231 поверх своей подписанной версии 3.1.2.36 / 230.
Проверяйте данные aapt и apksigner, открытие своей карты после перезапуска,
фактическую доставку ранее сохранённого изменения и хеши фотографий.
Затем сопоставьте номер отчёта с событием поддержки и закрытым ZIP.
Полный выпускной допуск выдаётся по действующему [регламенту](../runbooks/release-apk.md).

## Проверка документации

Записи точки входа, чеклиста, оглавлений, руководства по сопровождению и
пяти пользовательских руководств находятся в `agent-system/knowledge/documentation/`.
После правки записи обновить Markdown командой
`python -B docs/scripts/prose_knowledge.py --write` и включить обновлённое
представление в тот же коммит. Валидатор сверяет представление с записью.

При изменении реестра UI сначала сверить затронутые контракты с кодом и выполнить
`python -B docs/scripts/ui_catalogue_knowledge.py --write`. Затем обновить
квитанцию `python -B docs/scripts/structured_view_proof.py --write` и проверить
сгенерированный реестр и исходные записи через `tools/docs-check.ps1 -RunTests`.
При точечной правке UI-свидетельств в квитанции меняются хеши представления
`docs/registry/ui-contracts.json` и его упорядоченных записей. Остальные
разделы квитанции сверяются с исходной версией.

Для реестров зависимостей, инвариантов и smoke-сценариев сначала выполнить
`python -B docs/scripts/keyed_registry_knowledge.py --write`.
Затем обновить ту же квитанцию structured views. Она подтверждает согласованность
записей и YAML. При изменении ожиданий на экране входа эта проверка покрывает
формулировки инварианта и smoke-сценария. Сборка APK и проверки на устройствах
подтверждаются отдельно.

Отдельные темы в сравнении с official редактируются в записях
`official-differences-*.json`. Запись `official-differences.json` хранит
frontmatter и порядок тем в связях `contains`. После правки темы обновить
`docs/reference/official-differences.md` той же командой генерации.
Исторические результаты сохраняют дату, исходную версию и объём проверки.

Правка генератора, валидатора или их тестов проходит строгую проверку
`DOCUMENTATION-CI`. Автономная документация использует прежний Markdown-адрес.
Та же проверка сверяет дорожную карту, порядок её задач и свидетельств.
Регрессия проверяет независимое редактирование двух задач с прежним ID MOB-02.

README модуля App собирается из его тематических записей той же командой.
Проверка пакета сверяет представление, frontmatter и ссылки.

Манифест модуля App собирается из записей в
`agent-system/knowledge/app-module-manifest/`. После правки выполнить
`python -B docs/scripts/prose_knowledge.py --write`.
Оба представления входят в штатную проверку пакета App.

Изменение стандартных полевых точек проверяет
`tools/verify-mobile-tests.ps1 -Scope Related -Area persistence-catalog`.
Тест проверяет PNG из проверочного APK, значок в списке типов и значения
класса и типа в открытой форме.

Календарь обычной формы и формы аудита проверяет
`tools/verify-mobile-tests.ps1 -Scope Related -Area reliable-changes`.
Сценарии ждут автосохранения черновика при открытом календаре и сверяют
выбранную дату, которую приложение отправило тестовому серверу.

В репозитории App валидатор читает записи change-impact из
`agent-system/knowledge/change-impact/` и проверяет актуальность производного
`docs/registry/change-impact.yaml`. Поставка документации без `agent-system/`
использует YAML. Порядок триггеров и условия strict review общие для обоих входов.

Пути триггеров отсчитываются от корня репозитория. Точный путь файла
или указателя сабмодуля совпадает сам с собой. Для всех файлов внутри
каталога используется суффикс `/**`. Похожий путь внутри другого
репозитория не запускает правило исходного владельца.

В общем реестре областей применения шаблон `*` совпадает внутри одного
сегмента пути. Например, `res/values*/strings.xml` включает перевод в
`res/values-ru/strings.xml`. Область с суффиксом `/**` охватывает и файлы,
которые появятся позднее. Так сохраняется регистрация каталога
`app/src/main/java/com/nextgis/mobile/adapter/` до появления исходника.

`Validate documentation` передаёт в strict change-impact проверку итоговые
изменения всего PR, а не только последнего push. Поэтому документация,
обновлённая предыдущим коммитом того же PR, удовлетворяет требованию.
Откат документации к исходному состоянию больше не считается обновлением.

Для `pull_request` используются base/head SHA из события; diff начинается от
их общего предка. Служебный merge commit checkout и посторонние изменения
целевой ветки в этот список не входят. Для push рабочей ветки helper
`docs/scripts/check_change_impact.py` читает открытые PR этой ветки через
[GitHub API](https://docs.github.com/en/rest/pulls/pulls#list-pull-requests),
сверяет репозиторий источника и проверяет диапазон каждого PR отдельно.
Это сохраняет базу вложенного PR и поддерживает несколько PR одной ветки.
Токен workflow имеет только `contents: read` и `pull-requests: read`.

Если PR ещё не открыт, сравнение идёт от общего предка с fetched default
branch, включая первый push новой ветки. Push в default branch и tag сохраняет
диапазон `before..head`; начальный push проверяется от пустого дерева.
Ручной запуск для рабочей ветки выбирает базу тем же способом, что и push.
Ошибка API или недоступная Git-история завершает проверку ошибкой.
Требования `--enforce-diff` и структурный validator остаются обязательными.

Регрессии запускаются общей командой `tools\docs-check.ps1 -RunTests`:
на временных Git-историях проверяются ранний docs commit, отсутствие/откат
документации, изменения только в base, вложенные PR, checkout merge,
новая ветка, default/tag/manual события и имена с пробелами/кириллицей.
Отдельно проверяются pagination API, точный head repository и отказ API.
Тесты подставляют переменные GitHub в проверяемый модуль.
Временные Git-репозитории получают исходное окружение процесса Windows.
Эти проверки не требуют сборки APK, телефона или эмулятора.

Полная проверка App сверяет одиннадцать YAML и JSON представлений с
обычными генераторами и упорядоченными записями. После регенерации
обнови квитанцию командой `python -B docs/scripts/structured_view_proof.py --write`.

Проверка REL-02 от 14.11.2026 обновляет responsibility verification runner
в App manifest и его structured proof. Рецепт fieldVerification APK,
версии, identities и submodule pins сохранены. Область recovery-cold-sync
добавлена в stationary Related и физическую часть Full; планшетные адресные результаты
не заменяют Full или publication receipt. Описание и границы — в
[протоколе автотестов](../runbooks/automated-tests.md).

Для пакетов библиотек с производным манифестом валидатор сверяет обязательные
README, YAML и квитанцию с записями владельца. У maplib к обязательным адресам
относятся и оба руководства SQLite. При объявленном адресе
`agent-system/README.md` валидатор проверяет содержимое и ссылки этой страницы.
Из корня App обнови представления командой
`python -B docs/scripts/prose_knowledge.py --write --module easypicker-module`
и квитанцию командой
`python -B docs/scripts/structured_view_proof.py --write --module easypicker-module`.
Для maplib и maplibui передай соответствующий ID модуля. Старые закреплённые
ревизии App используют обычные README и YAML из своих библиотек.

Локальный `tools/docs-check.ps1 -RunTests` получает JSON путей из того же
`check_change_impact.py --local-paths --base origin/my-maplibre`, без GitHub API
и токена. От общего предка учитываются подготовленные, закоммиченные,
неподготовленные, новые и удалённые файлы с сохранением Unicode/пробелов.
PowerShell и проверка диапазона PR передают валидатору полный JSON-массив
через стандартный ввод. Такой вызов укладывается в ограничение Windows
на командную строку даже для сотен путей. Отдельный `--changed-file`
остаётся доступен для ручной проверки.
Внутренняя работа в сабмодуле и его незакреплённый child HEAD не являются
изменением parent pin. Подготовленный или закоммиченный gitlink по-прежнему
запускает обязательный review official differences; отсутствующая база остаётся
ошибкой. Это источник scope для проверки документации, не признание pin
доставленным, не приёмка библиотеки и не разрешение merge или публикации.

## Android reliability

Для отчётов о неполной синхронизации `SyncAttemptDiagnosticsTest` проверяет
классификацию результата, идентичность аккаунта и исходную сборку при
повторе события. Сценарий с оборванной попыткой передаёт событие по HTTP
на локальный приёмник через тот же SDK-транспорт и сверяет содержимое.
Отдельная проверка чтения события из тестового проекта GlitchTip остаётся
условием приёмки доставки нового отчёта.

Linux CI выполняет Kotlin compilation in-process и завершает build daemon до
запуска API 36 эмулятора, чтобы не удерживать память сборки во время native suite.
Эмулятор сохраняет host OpenGL/Mesa для glyph/image assertions и получает
`-feature -Vulkan`; это не меняет runtime MapLibre OpenGL artifact или версии APK.
Binary закреплён через `emulator-build: 13610412` (35.6.11), как в local Full:
незакреплённый 37.2.12 / 16428233 терял EGL process при переходе к крупному UI.
Обновление pin требует повторной graphics/UI приёмки со всеми assertions.
CI job имеет лимит 75 минут для полного native/Related/UI набора, включая
ожидание реальных startup callbacks в каждом отдельном verification process.
Полный каталог и все assertions сохраняются. Local Full перед UI-классом выбранного устройства
ожидает ручной разблокировки текущего пользователя вместо запуска за keyguard.

Android reliability CI включает русский UI при font scale 2.0 и density 620, обе ориентации и native/AppCompat диалоги. Тест подтверждает фактическую русскую локаль, ориентацию и закрытую клавиатуру, нажимает X и нижнюю кнопку отмены; отдельный проход открывает меню/разделы настроек и окна аккаунтов, входа, проекта и подложек; PNG сохраняются в артефакт. Дополнительно проверяется матрица fontScale 1.0/1.3/2.0 и узкие окна обоих themes. Контракт: [крупный интерфейс](../architecture/ui-accessibility.md).

App lifecycle unit tests используют Robolectric `4.16.1` (как maplib) и Android
resources на API 26/36. Это test-only dependency; runtime APK зависимости и
версии не меняются. Отсутствующие SHA-256 test artifacts добавляются в
`gradle/verification-metadata.xml`, dependency verification остаётся включённой.

Диагностика использует Sentry Android `8.37.1` и WorkManager `2.11.2`, одинаково
в Debug/Lisa/Belka. `diagnosticDeliveryChecks=true` меняет только instrumentation
runner test APK для изолированной проверки доставки; версии, application/account
IDs, signing и production APK от этого флага не меняются.

`SyncOfflineAndWalkGpsTest`, `ProjectSyncRunnerTest` и `TrackUploadTest` проверяют
на изолированном API 36 эмуляторе ручной offline запуск, ожидание сети account
worker, сохранность очереди/track outbox и продолжение после reconnect, GPS gaps
и ручную паузу. `EmulatorNetworkFixture` временно меняет только radios эмулятора.
Для этой задачи проверены Debug/test APK и compile Lisa/Belka Release sources.
Maplibui #35 слит Merge Commit `795f2c681fbed53e0ef496775a10a05e1a6a7124`;
app #55 закрепляет именно этот fetched remote commit. По отдельному подтверждению
пользователя после Squash app #55 собирается локальный Lisa Release APK и
проверяется version matrix; публикация и установка на рабочий телефон не запрошены.
Версии и runtime зависимости не меняются.

TrackUploadTest проверяет отметку строки «Мои треки» и согласованность общего
индикатора со всеми строками слоёв. Он не предполагает, что другой тест не
оставил неотправленные изменения векторного слоя: выключение отправки треков
не должно скрывать такие изменения. Это исправление изоляции native fixture.
В CI остальные reliability-тесты выполняются через connected tests, затем
после удаления UTP и новой установки Debug/test APK все девять TrackUploadTest
запускаются отдельным instrumentation pass. Остаточный отправитель из recorder
fixtures иначе конкурирует с тестом за loopback HTTP и вызывает долгие таймауты.
Проверка требует `OK (9 tests)` и сохраняет `build/track-delivery.log`; ни одна
проверка отправки не пропускается. Перед отдельной проверкой отказа GPS процесс
Debug останавливается. Граница изоляции действует только в CI на его эмуляторе.
При подключении EmulatorNetworkFixture ждёт именно активный connected Wi-Fi.
Старое mobile-data соединение после асинхронного `svc data disable` не считается
готовностью: оно исчезает во время тестового upload. Offline по-прежнему требует
отсутствия активной сети и полностью выключенного Wi-Fi adapter. Восстановление
исходных radios ждёт окончания перехода Wi-Fi adapter, прежде чем следующий
тест изменит его обратно. Принятая shell-команда ещё не означает готовность radios.
`BuildConfig.SOURCE_REVISION` фиксирует Git HEAD и dirty marker для багрепортов;
изменение этого поля не повышает versionName/versionCode.

Общая база треков и матрица обычных стилей проверяются через isolated verification
APK. Stateful SharedTracksTest и VectorStyleRenderingTest очищают verification
данные между методами; broad connected reliability pass исключает SharedTracksTest,
а затем штатный runner выполняет области map/layers/tracks/styles/usage/bugreports с дедупликацией.
UsageDeliveryTest проверяет долговечную очередь, точные ACK, HTTP 503/retry и
снимок аккаунтов/проектов на этом же изолированном эмуляторе. Production
endpoint/token в verification APK отсутствуют; длительность не собирается.
Styles проверяют собственные SQL/GeoJSON слои и фактические пиксели; настроенные
в Web GIS vector-tile слои явно исключены. CI использует `-gpu host`, Xvfb и
Mesa llvmpipe: прежний `swiftshader_indirect` не рисует glyph/bitmap symbols,
поэтому его пустой снимок не проверяет настройки подписей. `graphics-host.txt`
и `xvfb.log` входят в artifacts; styles cases и pixel assertions не исключаются.
Текущий Full каталог содержит 207
обязательных native cases. Предыдущий Full не подтверждает это новое содержимое;
после merge библиотек и обновления root pins перед публикацией нужен новый Full.
В этой задаче локально прошли 779 core unit tests и обе release validation builds,
без изменения версий и установки production APK. Контракты:
[общие треки](../architecture/shared-tracks.md),
[обычные стили](../architecture/classic-style-verification.md).

Корректирующий production выпуск — `3.1.2.32` / `226`, Debug — `3.1.2.23` / `218`.
История предыдущего выпуска:
[подготовка 3.1.2.31](mobile-release-3.1.2.31-2026-11-01.md).

Предыдущий цикл 3.1.2.30/224:
По запросу 2026-10-23 собирается только локальный подписанный Lisa Release,
без публикации. `verify-apk-version-matrix.ps1 -LisaOnly` проверяет Lisa Debug,
Lisa Release и обе версии maplib; Belka APK отложен пользователем. Default
matrix и Full перед публикацией сохраняют обе production flavors.
Состав и закрытие PR: [матрица 3.1.2.30](../history/mobile-release-3.1.2.30-2026-10-23.md).
Публикация обеих release: maplib #49 (Merge Commit) → fetched pin в app #58 →
зелёный CI → app #58 (Squash) → APK version matrix → dry-run → `lisa`/`belka`.
Debug не публикуется. [Матрица](../history/orbit-ring-delivery-2026-10-11.md).

Предыдущая задача: Merge Commit maplib #45 → maplibui #33 → app #53
с fetched remote library pins, затем Squash app и APK version matrix.
Запрошен только локальный Lisa Release APK, без публикации и повышения версии.
Состав: [матрица закрытия](../history/feature-type-delivery-2026-10-09.md).
Исправление пустых списков поверх этого выпуска: maplibui #34 → app #54;
[матрица исправления](../history/feature-type-empty-lists-2026-10-09.md).
Предыдущая цепочка форм/sync сохранена в [исторической матрице](../history/mobile-form-sync-delivery-2026-10-08.md).
14.11.2026: обычные подписанные Lisa и Belka 3.1.2.33/227 собраны локально и
прошли штатный положительный APK-допуск статистики, SDK/архивов, NextGIS ID,
подписи, версии и бренда. Приватные входы найдены и сверены с работающим сервисом.
Debug 3.1.2.23/218 сохраняет пустые production-параметры даже при заполненных входах.
Публикация, Full и физическая приёмка новой версии ещё не выполнены.

Предыдущий debug-only цикл сохранён в [исторической матрице](debug-3.1.2.23-delivery.md).

| Компонент | Текущее значение |
|---|---|
| Gradle wrapper | `9.3.1` |
| Android Gradle Plugin | `9.1.0` |
| Kotlin plugin | `2.2.10` |
| compileSdk | `36` |
| targetSdk | `36` |
| minSdk | `26` |
| App versionCode (release) | `227` |
| App versionName (release) | `3.1.2.33` |
| App versionCode (debug) | `218` |
| App versionName (debug) | `3.1.2.23` |
| maplib VERSION_NAME (release) | `3.1.2.33` |
| maplib VERSION_NAME (debug) | `3.1.2.23` |
| MapLibre Android SDK | `13.7.1`, `android-sdk-opengl` (OpenGL ES) |
| JTS Core | `1.20.0` |
| OkHttp | `5.3.2` |
| Release application/account | `com.nextgis.mobile.geonical` / `com.nextgis.account.geonical` |
| Debug application/account | `com.nextgis.mobile.debug` / `com.nextgis.account.debug` |
| Lisa launcher resource | `@drawable/ic_launcher_lisa` |
| Belka launcher resource | `@drawable/ic_launcher_belka` |

Значения фиксируют проверенное состояние на `last_verified`, но код остаётся
источником истины. Production version задаётся `defaultConfig`, debug app
override — `androidComponents.onVariants`, debug maplib version — отдельным
`buildConfigField`. Application version DSL внутри `buildTypes` для AGP 9.1.0
запрещён.

`org.locationtech.jts:jts-core:1.20.0` — общая runtime-зависимость `maplib`,
используемая при сохранении для проверки и исправления топологии только
`GTMultiPolygon`. Она одинакова для Lisa/Belka и debug/release и не меняет
variant identity.

MapLibre `13.7.1` подключается во всех трёх consuming-модулях через
`org.maplibre.gl:android-sdk-opengl`. Generic `android-sdk` начиная с MapLibre
13 использует Vulkan и не входит в production runtime: на устройствах без
совместимого Vulkan-драйвера он завершает процесс при открытии карты.

Все API26–36 используют `SurfaceView` с восстановлением EGL и коротким render
burst после возвращения. API26–28 не включают tile prefetch. Постоянные ограничения
5/30FPS и прежняя TextureView ветка удалены; backend остаётся OpenGL.

## Основные задачи

```powershell
.\gradlew.bat :maplib:testDebugUnitTest
.\gradlew.bat :maplibui:assembleDebug
.\gradlew.bat :app:assembleLisaRelease
.\gradlew.bat :app:assembleBelkaRelease
```

Любое изменение app/maplib version проверяется одной матрицей из корня:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools\verify-apk-version-matrix.ps1
```

Она собирает все три поддерживаемых APK и проверяет реальные package/version
через `aapt`, а также debug/release `maplib.BuildConfig.VERSION_NAME`.
При изменении flavor resources дополнительно собираются обе release-flavors и
вручную проверяются launcher, intro и about каждого бренда.

## Проверки надёжности и воспроизводимость

Дополнение 2026-10-08: `StakeoutForegroundServiceTest` проверяет location-only
тип службы, работу без Bluetooth, фон, освобождение GPS, отказ запуска и
устаревшие команды. На API36 локально прошли пять сценариев с разрешённым GPS;
сценарий отказа GPS в этом проходе пропущен по предусловию и отдельно успешно
выполнен после фактического отзыва coarse/fine location. CI повторяет этот
отдельный проход и проверяет instrumentation output, поскольку код возврата
`adb` сам по себе не доказывает успех. Разрешения после проверки восстанавливаются.
После connected suite UTP удаляет app/test packages. Перед отдельным проходом
workflow повторно устанавливает оба APK и возвращает доступ к тестовому
хранилищу и уведомлениям; затем отзывает fine/coarse и проверяет результат.
Без повторной установки весь workflow падал с package not found при успешно
пройденных 87 native tests (один ожидаемый permission skip).
Проверка на физическом устройстве Android15 остаётся ручной.

Дополнение 2026-10-04: Pigo BLE/GATT/session regressions проверены на API 26/36.
Локально прошли 574 unit tests (451 maplib, 82 maplibui, 41 app), 28 native
API36/WHPX checks и Lisa/Belka release Kotlin/Java source compilation. То же
содержимое прошло Linux CI f580bd8: 574 units, 28 native checks, без пропусков
или ошибок. После library merges подтверждено совпадение Git trees с этими
протестированными source heads. Это не release APK matrix; её запуск следует
за app merge и повторной проверкой всей цепочки.

JDK21 обязателен. Gradle wrapper distributionSha256Sum фиксирует проверенный
дистрибутив9.3.1. Hyperlog master-SNAPSHOT заменён **теми же байтами AAR** из
`com.github.barsrb:hyperlog-android:master-0.0.10-g855ebf8-12@aar` (JitPack build
commit855ebf83b373cade434939f5279bf6b138f753af). Root exclusiveContent repository
использует artifact-only metadata: старый POM сам объявляет master-SNAPSHOT.
SHA256 AAR: `6d05f3da6b5d6bd05bb14c416c6d68ea47f2115c39b31121409cf96adc20c996`.
Standalone consumer библиотек обязан повторить эту artifact-only настройку.

`gradle/verification-metadata.xml` фиксирует SHA256 разрешённых Gradle artifacts
и metadata. Первичный набор создан из проверяемой локальной сборки: это baseline
первого доверия, не независимая проверка происхождения каждого артефакта.
Linux aapt2 classifier дополнительно сверен по artifact и опубликованному
checksum Google Maven для CI. Чистый Linux build также потребовал parent POM
Guava33.4.8-jre: он добавлен после сверки с опубликованным checksum Maven Central;
бинарные зависимости и версии не менялись. Robolectric SDK downloads имеют
отдельный механизм и не охватываются Gradle XML.
Обычная проверка выполняется без --write-verification-metadata; новые checksum
добавляются только после проверки конкретного источника/изменения зависимости.

`.github/workflows/android-reliability.yml` запускает unit suites трёх owners,
maplibui/debug APK, обе release source sets и native API36 suite. Скрипт
эмулятора выполняет каждую строку отдельно, поэтому проверки крупного
интерфейса — отдельные команды для portrait/landscape и native/compat/settings. Отдельного цикла shell нет.
Наборы тестов выбирают задачи Gradle и фильтры runner. Workflow по-прежнему
передаёт `-PciReliabilityChecks=true`. У текущего Gradle нет чтения этого ключа.
Debug и field verification содержат пустые production параметры. Обе Release
source sets требуют утверждённую конфигурацию. SDK setup запрашивает platform-tools.
Устаревший пакет SDK tools исключён. PR запускает regression один раз, push — только на
my-maplibre. Удалён устаревший MaxPermSize JVM flag, мешавший чистому JDK21
запустить Gradle daemon; local user properties ранее скрывали эту ошибку.
Workflow не собирает/не публикует release APK.
После сборки workflow требует ровно один app APK и один test APK в отдельных
Lisa Debug output directories и передаёт их пути через `GITHUB_ENV` для обеих
установок. Номер production-версии в basename больше не закреплён в CI;
реальные debug package/version проверяет отдельная APK version matrix.
Перед native UI suite выдаются location и GET_ACCOUNTS: обязательное стартовое
окно доступа к учётным записям не должно перекрывать сценарии карты. Новый
`BackgroundLocationWarningTest` проверяет реальные Battery Saver/background/Doze
настройки на API36 без записи и после screen-off/on; ограничения меняются после
Pause, как при переходе пользователя в системные настройки. Диагностические
native проверки SDK HTTP URL/query/headers и limiter выполняются отдельно с
opt-in runner и явным loopback DSN. См.
[проверку 10 октября](../history/mobile-diagnostics-verification-2026-10-10.md).

Library dependency closure завершена; приложение закрепляет оба remote merge
commits. На Windows и в чистой Linux CI выполнены обе release Kotlin/Java
compilation, debug APK,574 units и28 native API36 fault/UI checks. Release
APK проверяются отдельно после app merge; точный успешный run, delivery matrix
и runtime versions в [отчёте](mobile-reliability-audit.md).

## Native project-script runtime

Добавлены NDK `28.2.13676358` и CMake `3.22.1` для QuickJS `2026-06-04`.
CI устанавливает эти pinned SDK packages. Сборка четырёх ABI использует 16 KiB
ELF alignment. AGP/Kotlin/SDK/версии APK не изменены. Debug/native и обе release
source sets проверяются до merge; APK release matrix выполняется после закрытия
библиотечных PR. [Результаты](project-scripts-verification.md).

## Отдельный opt-in verification APK

`-PfieldVerificationChecks=true` создаёт только Debug application
`com.nextgis.mobile.verification.debug`, provider
`com.nextgis.mobile.verification.provider.debug`, account type
`com.nextgis.account.verification.debug` и account token resource
`com.nextgis.mobile.verification.account.debug`. Имя — «ЛИСА автотесты».
Release variants для этого флага отключены; production DSN пуст.
Version override обычного Debug и production Lisa/Belka не меняется.

Перед публикацией [Full](../runbooks/automated-tests.md) собирает обычную version
matrix, все core units, документацию и отдельные verification APK. Последующий
Check-Publication связывает результат с текущим содержимым исходников.
Незакрытая зависимость Draft PR по-прежнему блокирует выпуск.

Android reliability CI отдельно вызывает Related для map/layers на verification
APK. Stateful map cases идут по одному методу, chooser получает 36 UI profiles.
ProjectLayerSelectionTest требует разрешённый проект на выбранном физическом устройстве и
выполняется только local Full; emulator-only CI его не запрашивает.
Обычные legacy UI/track этапы и их identities сохраняются.

Legacy UI этап выдаёт ACCESS_BACKGROUND_LOCATION после fine/coarse grants:
иначе новый GPS owner вызывает системное предупреждение, закрывающее touch
targets теста. Устройства пользователей этот CI шаг не затрагивает.

Background grant в CI повторяется после UTP reinstall и после deny-location
сценария, поскольку удаление APK/отзыв fine-coarse снимает и этот grant.

GlitchTip triage 2026-10-17 добавил две emulator disk-journal регрессии и startup
observer regression. Related bugreports выполняется штатным CI после connected
suite. Диагностика contract 3 не повышает release/debug versions; выпуск APK
не входит в этот разбор. Linked library/root Draft PR имеют незакрытую
зависимость до Merge Commit maplib и замены временного feature pin в root.


## Локальный software profile эмулятора — 2026-11-11

Проверенный runtime/image и независимая GLES probe описаны в
[автотестах](../runbooks/automated-tests.md). Один probe APK собирается установленными
SDK/JDK; production dependency и Gradle module не добавляются. Кэш
`build/verification/emulator-gles-cache` проверяет recipe/toolchain/fixture/APK hashes.
Системный ANGLE используется из API36 Google APIs revision7, внешний пакет не устанавливается.
Windows Job, фактическая принадлежность console, pressure guard и сохранение interrupted
attempt проверяются отдельно от native graphics. Runtime37.2.13 и API36r7 имеют pinned hashes;
пути конкретной машины находятся только в private local profile. Версии APK не изменяются.

13.11.2026 для GEO-02 / UX-06 / REL-04 семантически сверены изменённые UI producers,
их прежние consumers и XML; затем обновлены owner records, проекции и structured-view
proof штатными генераторами. Границы проверок: целевые JVM17 PASS, Related на
изолированном эмуляторе48 и шесть real-window profiles PASS; после обновления
строки слоёв повторены четыре recovery-сценария, PASS. Это локальные проверки;
телефон, Full и допуск к публикации остаются отдельной стадией. Генераторы,
проверяющие программы и обязательные правила не менялись.

## Подготовка выпуска 3.1.2.35 / 229 — 26 ноября 2026

Обычные Lisa/Belka Release используют versionCode 229 и versionName 3.1.2.35;
Lisa Debug остаётся 218/3.1.2.23, диагностическая версия maplib зависит от variant.
Независимый oracle tools/verify-apk-version-matrix.ps1 проверяет обе Release
и Debug metadata. Обычные подписанные APK отдельно проверяются по пакету,
бренду, production signer, стабильному NextGIS ID и активным telemetry DEX paths.

DefaultBasemapStartupTest добавлен в emulator roster и isolated_methods;
он проверяет настоящий холодный mapnik.zip, работу main во время распаковки
и завершение worker/cleanup. VerificationTestRunner ждёт readiness в остатке
прежнего startup deadline. Backend MapLibre 13.7.1/OpenGL и admitted
Emulator 37.2.13/API36r7 GuestAngle/Lavapipe этим исправлением не меняются.
Семантический review 5 UI tripwires сохраняет прежние условия, происхождение
значений и неподтверждённые runtime области; обновлены их проекция и proof.

Исходники 229 подготовлены, публикация и итоговая emulator-only приёмка ожидаются.
Текущее поручение пользователя разрешает только для 229 отсутствие физического
устройства, USB-офлайна и физической нагрузки: WAIVED. Стандартный Full остаётся
NOT_RUN; его shared gate и требования последующих выпусков не изменяются.

Cold basemap case начинает наблюдать реальную фоновую подготовку до её завершения:
он проверяет повторные main heartbeats и монотонный archive callback progress.
Watchdog 30 секунд без прогресса и общий cold-test bound 120 секунд отличают
работающий background I/O от зависания. Для остальных fixtures readiness 30 секунд
и прежние host budgets сохраняются; завершение настоящего ZIP с 1436 entry ZIP обязательно.
