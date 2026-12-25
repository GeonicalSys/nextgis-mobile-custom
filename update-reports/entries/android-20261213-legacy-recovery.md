---
id: android-20261213-legacy-recovery
area: ЛИСА Mobile
kind: user
at: '2026-12-13T19:39:16+04:00'
title: После обновления программа сама проверяет оставшиеся правки и фотографии
why: Раньше потеря ответа или ошибка старого сервера могла требовать ручной сверки каждой записи.
covers:
- agent-system/knowledge/app-module-manifest/app-module-key-components-localchangesuploadtest-e392c98820.json
- agent-system/knowledge/dependencies/dependencies-runtime-contracts-local-write-commit.json
- agent-system/knowledge/documentation/app-module-readme-owning-project-outbox-and-full-clock.json
- agent-system/knowledge/documentation/automated-tests.json
- agent-system/knowledge/documentation/mobile-roadmap-retry-pending-changes.json
- agent-system/knowledge/documentation/ngw-sync-and-storage-local-crud-and-outbox-transaction.json
- agent-system/knowledge/documentation/project-synchronization-user-guide.json
- app/docs/README.md
- app/docs/manifest.yaml
- app/src/androidTest/java/com/nextgis/mobile/reliability/LocalChangesUploadTest.java
- app/src/androidTest/java/com/nextgis/mobile/reliability/UpgradeRecoveryTest.java
- app/src/main/java/com/nextgis/mobile/activity/ChangesCentreActivity.kt
- app/src/main/res/values-ru/local_changes.xml
- app/src/main/res/values/local_changes.xml
- docs/architecture/ngw-sync-and-storage.md
- docs/guides/project-synchronization-user-guide.md
- docs/registry/dependencies.yaml
- docs/roadmap/mobile.md
- docs/runbooks/automated-tests.md
- tools/mobile-test-plan.json
---

Установите обновление поверх прежней версии. Когда вернутся связь и права на запись, программа проверит старые операции во всех сохранённых проектах. При конфликте полевая версия может сохраниться отдельной копией. В «Изменениях и синхронизации» видны причины задержки и результат. Выбор отправителя для восстановленного архива сохраняется.
