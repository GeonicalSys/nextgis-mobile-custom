---
id: android-20261213-sync03
area: ЛИСА Mobile
kind: user
at: '2026-12-13T09:20:00+04:00'
title: После сбоя отправки ЛИСА повторно проверяет полевые точки и фотографии
why: После ошибки сервера приходилось сверять каждую точку и фотографию вручную.
covers:
  - agent-system/knowledge/documentation/mobile-roadmap-retry-pending-changes.json
  - agent-system/knowledge/documentation/ngw-sync-and-storage-local-crud-and-outbox-transaction.json
  - agent-system/knowledge/documentation/project-synchronization-user-guide.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-4a8815f9c3c363b96babbbb1.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-changes-copy-ru.json
  - agent-system/provenance/structured-views.json
  - app/src/androidTest/java/com/nextgis/mobile/reliability/LocalChangesUploadTest.java
  - app/src/main/java/com/nextgis/mobile/activity/ChangesCentreActivity.kt
  - app/src/main/res/values-ru/local_changes.xml
  - app/src/main/res/values/local_changes.xml
  - docs/architecture/ngw-sync-and-storage.md
  - docs/guides/project-synchronization-user-guide.md
  - docs/registry/ui-contracts.json
  - docs/roadmap/mobile.md
---

Запустите обычную синхронизацию. ЛИСА проверит, принял ли сервер точку, и продолжит отправку фотографий. Если совпали несколько точек, ЛИСА сохранит их все и прикрепит оставшиеся фотографии к точке с наибольшим ID среди совпавших. При неполной проверке или конфликте данные останутся на устройстве. Причину можно увидеть в разделе «Изменения и синхронизация». Другие точки отправляются независимо.
