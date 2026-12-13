---
id: android-20261213-process-exit
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:26+04:00'
title: Системные отчёты отделяют последний замер завершённого процесса от повторного запуска
why: Системная причина сама по себе не объясняет прежнее действие пользователя.
covers:
- agent-system/knowledge/documentation/error-reporting.json
- app/src/main/java/com/nextgis/mobile/MainApplication.java
- app/src/main/java/com/nextgis/mobile/datasource/SyncService.java
- app/src/main/java/com/nextgis/mobile/fragment/MapFragment.kt
- app/src/main/java/com/nextgis/mobile/location/BackgroundLocationService.kt
- app/src/main/java/com/nextgis/mobile/util/AppDiagnostics.java
- app/src/main/java/com/nextgis/mobile/util/DiagnosticsExitInfo.java
- app/src/main/java/com/nextgis/mobile/util/DiagnosticsProcessExitReporter.java
- app/src/main/java/com/nextgis/mobile/util/ProcessWitness.java
- app/src/test/java/com/nextgis/mobile/util/DiagnosticsProcessExitReporterTest.java
- app/src/test/java/com/nextgis/mobile/util/ProcessWitnessTest.java
- docs/architecture/error-reporting.md
---

Ограниченный замер Android содержит этап, возраст наблюдения и числовые показатели памяти. При разборе проверяется принадлежность снимка процессу. Сведения нового запуска не подставляются вместо предыдущих.
