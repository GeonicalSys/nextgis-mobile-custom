---
title: Flavors и версионирование форка
type: reference
last_verified: 2026-12-20
related_code:
  - app/build.gradle
  - maplib/build.gradle
  - tools/verify-apk-version-matrix.ps1
  - app/src/main/AndroidManifest.xml
  - app/src/lisa/res
  - app/src/belka/res
---

# Flavors и версионирование форка

Обновление MapLibre до `13.7.1` сохраняет явный OpenGL artifact во всех трёх
модулях и не меняет версии Lisa/Belka, application IDs, provider authorities,
NGW account identities или signing. Матрица APK отдельно проверяет прежнюю
variant identity и отсутствие generic/Vulkan/dual-backend MapLibre в runtime.

GlitchTip reports содержат release/versionCode, environment и тег brand текущего
variant. `diagnosticDeliveryChecks=true` выбирает отдельный emulator-only runner
только для test APK; обычные Debug/Lisa/Belka IDs, версии и подпись сохраняются.
[Контракт диагностики](../architecture/error-reporting.md).

## Product flavors

| Flavor | Product name | Назначение |
|---|---|---|
| `lisa` | NextGIS ЛИСА | Основной бренд форка |
| `belka` | NextGIS Белка | Второй бренд с отдельными brand resources |

`APP_NAME`/`app_name` принадлежат product flavor. Release build type не должен
перезаписывать их одним общим значением. Debug может иметь отдельное тестовое
имя и application ID suffix.

`app_launcher_icon` также разрешается на уровне flavor и используется manifest,
intro и about. Lisa ссылается на `ic_launcher_lisa`, Belka — на собственный
`ic_launcher_belka`; для обеих иконок поддерживаются `mdpi`, `hdpi`, `xhdpi`,
`xxhdpi` и `xxxhdpi`. Artwork Belka живёт только в `app/src/belka/res/drawable-*`
и не должна попадать в Lisa. Общая `app/src/main`-иконка не должна подменять
branding release-варианта.

## Variant identity

| Variants | Application ID | GIS provider authority | NGW account type |
|---|---|---|---|
| `lisaRelease`, `belkaRelease` | `com.nextgis.mobile.geonical` | `com.nextgis.mobile.geonical.provider` | `com.nextgis.account.geonical` |
| `lisaDebug` | `com.nextgis.mobile.debug` | `com.nextgis.mobile.provider.debug` | `com.nextgis.account.debug` |

Account type — единый контракт runtime/authenticator/sync adapter. При изменении
`applicationIdSuffix` необходимо проверить также provider authority, FileProvider,
service permission, updater identity и оба account resource keys в merged APK.
Durable sync-recovery journal хранит account name и active workspace, но account
type и authority всегда получает через текущий `IGISApplication`; новых variant
identity или меж-flavor данных он не вводит.

Разные application ID образуют разные Android sandboxes. Для одноразового
переноса старых локальных подложек `lisaDebug` публикует отдельный read-only
content bridge, а production Geonical вызывает его явным intent. Обе стороны
сверяют точное имя пакета и SHA-256 signing certificate; grant действует только
на выбранные content URI и не открывает весь каталог приложения. Публичные
fingerprints допустимы в коде проверки, private signing key — нет. Старый Debug
можно обновить bridge-сборкой только APK, подписанным тем же Debug-сертификатом;
production APK не может обновить пакет Debug и не получает его private files
напрямую.

## Версия

- 20.12.2026. Кандидат ЛИСЫ и БЕЛКИ 3.1.2.37 / 231. Сверить обе подписи со сборкой 230 и версию maplib в каждом варианте. Lisa Debug остаётся 3.1.2.23 / 218.

- 13.12.2026. Для ЛИСЫ и БЕЛКИ выбран следующий Release 3.1.2.36 / 230 с прежним сертификатом. Обе публичные ветки перед сборкой выдавали 3.1.2.35 / 229. Debug остаётся 3.1.2.23 / 218. Карта версии проверяет оба Release и согласованность maplib.
- Далее приведены исторические исходные условия выпуска 229.

- В исходниках подготовлены Lisa/Belka Release `3.1.2.35` / `versionCode 229`; публикация ещё не выполнена.
  Lisa Debug сохраняет `3.1.2.23` / `versionCode 218`; maplib сообщает соответствующее
  variant-specific значение.
- На момент подготовки публичная ЛИСА — `3.1.2.32` / `226`, БЕЛКА — `3.1.2.33` / `227`.
  ЛИСА `3.1.2.33` / `227` отозвана; старый versionCode повторно не используется.
- Локальный кандидат `3.1.2.34` / `228` сохранён в истории; выпуск 229 обновляет и этот установленный кандидат.
- Только для 229 пользователь 26.11.2026 разрешил emulator-only приёмку; её результат ещё ожидается.
  Физическое устройство, USB-офлайн и физическая нагрузка — WAIVED; стандартный Full — NOT_RUN.
  Общее требование Full и Check-Publication для следующих выпусков не меняется.
- `versionName = <upstream-base>.<fork-patch>`.
- `versionCode` увеличивается для каждого публикуемого APK.
- Production constants приложения находятся в `defaultConfig`; debug-only
  constants применяются к `lisaDebug` через публичный
  `androidComponents.onVariants` API.
- В AGP `9.1.0` `versionCode`/`versionName` нельзя задавать в application
  `buildTypes`. Для maplib debug не задаётся library `versionName`: меняется
  только явный `BuildConfig.VERSION_NAME`.
- `maplib` BuildConfig version синхронизируется с app для каждого variant,
  поскольку используется в user-agent/диагностике.
- Обе flavors одного релиза должны иметь согласованную версию.
- Общая зависимость `maplib` от JTS Core `1.20.0` входит во все варианты
  одинаково; исправление мультиполигонов не является flavor-specific feature.
- Debug-only bump обязан оставить обе production release metadata без
  изменений. Проверка — `tools\verify-apk-version-matrix.ps1` из root.

Имя локального APK не является version contract: общий
`base.archivesName` основан на production default и может дать debug APK
basename с production version. `output-metadata.json`, `aapt dump badging` и
publisher являются источниками истины; publisher формирует каноническое имя по
фактической metadata.

## Update flavor

Flavor передаётся updater через manifest metadata
`com.nextgis.mobile.UPDATE_FLAVOR` и сверяется с update manifest и APK archive.
Нельзя разрешать установку APK другого бренда через автоматическое обновление.

Repository branches: Lisa Release — `lisa`, Belka Release — `belka`, Lisa Debug
— `debug`. Для production manifest содержит `channel=stable`, для Debug —
`channel=debug`. URL manifest имеет вид
`https://apps-geonical.ru/lisa-mobile/<branch>/manifest.json` без отдельного
сегмента `stable`.


## Отдельный установщик Debug

Production Geonical может обновить доверенный установленный Debug перед переносом подложек. DebugCompanionInstaller не использует flavor self-updater: разрешены только debug package/channel, pinned/current Debug signer и APK с exporter. Lisa Debug и Belka не показывают это предложение. Перенос запускается из хранилища подложек, а не с экрана «Проект». Версии этой задачей не изменяются; серверный канал и continuation описаны в [контракте](../architecture/shared-underlays.md).

Geonical читает granted URI через отменяемый descriptor. Отсутствие новых
байтов ограничено inactivity timeout с одним retry; пользовательская отмена,
подтверждённый выход из хранилища и timeout завершают I/O до освобождения
project-operation lease. Обновлённый pre-registry Debug не запускает фоновую
shared-catalog migration, чтобы исходные папки оставались источником экспорта.
Это target-side поведение совместимо с уже опубликованным Debug exporter и не
требует смены stream schema либо версии.

Готовность установленного Debug определяется реальным enabled/exported exporter
из `PackageManager`, а не только номером версии либо явным ComponentName.
На 2026-09-14 сервер отдаёт `3.1.2.17/212`; эта версия уже содержит exporter
и может обновить старый `3.0.3.5/183`. Наличие более нового локального APK
`3.1.2.22/217` не является условием переноса; серверный APK всё равно проходит
полную проверку capability и подписи перед установкой.
Продолжение установки привязано к результату внешнего Android-экрана;
переключение фокуса между собственными диалогами не считается возвратом.

## Project scripts в обоих брендах

Один изолированный runtime используется Lisa/Belka. Он не добавляет account type,
application ID или версию APK и не читает AccountManager в isolated UID. Версия
пакета из Collector независима от версии приложения; неподдерживаемый API/capability
отклоняется. Автоматические Sentry app-start metrics отключены из-за вызова до
sandbox guard; crash reporting основного приложения сохранён.

## Identity автоматических проверок

`fieldVerificationChecks=true` — false-by-default test profile обычного Debug,
без нового product flavor и без Release variants. Отдельные verification
application/provider/account identities перечислены в [build matrix](build-matrix.md).
Ни Lisa, ни Belka, ни обычный companion Debug не очищаются/переустанавливаются
сценарии выбранного физического смартфона или планшета. Изменение версии
после Full делает receipt неактуальным;
перед публикацией требуются новый Full и Check-Publication.

Подготовка2ноября: progress/cancel исправлены только в принимающем клиенте
LegacyUnderlayImporter/UnderlayCatalogActivity. Exporter/provider/IPC schema
не меняются, поэтому production3.1.2.31/225 и Debug3.1.2.23/218 сохраняются.
Это не новый APK и не native acceptance старого Debug transfer. Финальные
version checks выполняются после разрешённых merge и live проверки.
