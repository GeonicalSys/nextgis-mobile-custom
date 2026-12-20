---
id: android-20261220-null-geometry
area: Синхронизация ВебГИС
kind: user
at: '2026-12-20T13:37:00+04:00'
title: Загрузка слоя продолжается при пустой геометрии
why: Объект с пустой геометрией в ответе ВебГИС мог прервать загрузку всего слоя.
covers:
  - agent-system/knowledge/documentation/ngw-sync-and-storage-untracked-streamed-snapshot.json
  - app/src/androidTest/java/com/nextgis/mobile/reliability/LocalChangesUploadTest.java
  - docs/architecture/ngw-sync-and-storage.md
  - maplib
---

Приложение пропускает объект без геометрии и продолжает загрузку остальных. Если объект уже был на устройстве, его запись сохраняется. После появления геометрии объект снова можно получить при синхронизации.
