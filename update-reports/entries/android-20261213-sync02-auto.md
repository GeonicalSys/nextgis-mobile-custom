---
id: android-20261213-sync02-auto
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T12:06:00+04:00'
title: Автоматическое решение конфликтов при сравнении версий полевых объектов
why: Одновременные правки должны сохраняться без ручного выбора и повторного создания копий после обрыва.
covers:
  - agent-system/knowledge/app-module-manifest/app-module-settings-refs.json
  - agent-system/knowledge/config-keys/config-keys-preferences-sync-auto-conflicts.json
  - agent-system/knowledge/config-keys/config-keys-registry.json
  - agent-system/knowledge/documentation/automated-tests.json
  - agent-system/knowledge/documentation/settings-and-config.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-0ed0ee2713f50e370bccb359.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-20aaf5149bbb09a7f0f8ae10.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-35ee898c245f227828c0176f.json
  - agent-system/provenance/structured-views.json
  - app/docs/manifest.yaml
  - app/src/androidTest/java/com/nextgis/mobile/reliability/Sync02EditableSource.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/Sync02EditableTest.java
  - app/src/main/java/com/nextgis/mobile/util/AppSettingsConstants.java
  - app/src/main/java/com/nextgis/mobile/util/FieldConflictPolicy.java
  - app/src/main/java/com/nextgis/mobile/util/FieldConflictSync.java
  - app/src/main/res/values-ru/strings.xml
  - app/src/main/res/values/strings.xml
  - app/src/main/res/xml/preferences_general.xml
  - docs/reference/settings-and-config.md
  - docs/registry/config-keys.yaml
  - docs/registry/ui-contracts.json
  - docs/runbooks/automated-tests.md
  - tools/mobile-test-plan.json
---

В общих настройках синхронизации добавлен флажок «Автоматическое решение конфликтов». По умолчанию он включён. При подтверждённом сравнении версий независимые правки объединяются. Если совместить изменения нельзя, серверный объект сохраняется, а местная правка получает отдельную копию. При одновременном удалении и изменении сохраняется изменённый объект.

В этой версии подключение к источнику с проверкой версии и повторной выдачей результата операции проверяется в автотестах на эмуляторе. Обычная синхронизация проектов NGW продолжает работать по прежним правилам.
