---
id: android-20261213-import-recovery
area: ЛИСА Mobile
kind: user
at: '2026-12-13T19:39:42+04:00'
title: Незавершённая загрузка проекта сохраняется до следующей синхронизации
why: После временного отказа сервера не все слои могли загрузиться.
covers:
- app/src/androidTest/java/com/nextgis/mobile/util/ProjectSyncRunnerTest.java
- app/src/main/java/com/nextgis/mobile/util/SyncAttemptDiagnostics.java
- app/src/test/java/com/nextgis/mobile/util/SyncAttemptDiagnosticsTest.java
- tools/mobile-test-plan.json
---

Если сервер снова доступен, программа проверит недостающие слои и повторит загрузку. Уже сохранённые данные остаются на устройстве. Отказ запуска загрузки не подтверждает завершение проекта.
