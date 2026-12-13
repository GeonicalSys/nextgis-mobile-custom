---
id: android-20261213-location-promotion
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:35+04:00'
title: Состояние разрешений GPS передаётся только с соответствующим отказом
why: В архиве отказа Android отсутствовали сведения о состоянии при запросе и запуске.
covers:
- app/src/main/java/com/nextgis/mobile/location/BackgroundLocationService.kt
- app/src/main/java/com/nextgis/mobile/util/AppDiagnostics.java
- app/src/main/java/com/nextgis/mobile/util/DiagnosticsBackgroundLocationStart.java
- app/src/test/java/com/nextgis/mobile/util/DiagnosticsBackgroundLocationStartTest.java
---

Данные привязываются к одному событию без переноса в следующий отчёт. Запрос прав и логика получения координат не изменены.
