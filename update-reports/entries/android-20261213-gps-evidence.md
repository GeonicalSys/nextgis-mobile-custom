---
id: android-20261213-gps-evidence
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:36+04:00'
title: Диагностика разделяет время наблюдения и время чтения кэша GPS
why: Измерение в кэше может быть новее последнего принятого приложением.
covers:
- app/src/main/java/com/nextgis/mobile/util/AppDiagnostics.java
- app/src/main/java/com/nextgis/mobile/util/DiagnosticsGpsFixWitness.java
- app/src/test/java/com/nextgis/mobile/util/DiagnosticsGpsFixWitnessTest.java
---

Отмечено, относится ли время измерения к периоду до наблюдения, до вызова чтения или к самому чтению. Недостающие отметки остаются неизвестными.
