---
id: android-20261213-diagnostics-delivery
area: ЛИСА Mobile
kind: user
at: '2026-12-13T19:39:19+04:00'
title: Проблему можно записать на карте и отправить в поддержку
why: Для поиска ошибки координат нужно знать, как выбранная точка дошла до формы, базы и карты.
covers:
- agent-system/knowledge/dependencies/dependencies-runtime-contracts-app-error-diagnostics.json
- agent-system/knowledge/documentation/automated-tests.json
- agent-system/knowledge/documentation/bug-reports-user-guide.json
- agent-system/knowledge/documentation/error-reporting.json
- agent-system/knowledge/documentation/mobile-roadmap-field-diagnostic-session.json
- app/src/androidTest/java/com/nextgis/mobile/diagnostics/FieldDiagnosticsTest.java
- app/src/main/java/com/nextgis/mobile/MainApplication.java
- app/src/main/java/com/nextgis/mobile/diagnostics/DiagnosticActivity.java
- app/src/main/java/com/nextgis/mobile/diagnostics/FieldDelivery.java
- app/src/main/java/com/nextgis/mobile/diagnostics/FieldProfile.java
- app/src/main/java/com/nextgis/mobile/diagnostics/FieldRecorder.java
- app/src/main/java/com/nextgis/mobile/diagnostics/FieldReport.java
- app/src/main/java/com/nextgis/mobile/diagnostics/FieldWorker.java
- app/src/main/java/com/nextgis/mobile/diagnostics/PointSummary.java
- app/src/main/java/com/nextgis/mobile/diagnostics/RecorderPolicy.java
- app/src/main/java/com/nextgis/mobile/fragment/MapFragment.kt
- app/src/main/java/com/nextgis/mobile/util/AppDiagnostics.java
- app/src/main/java/com/nextgis/mobile/util/SyncAttemptDiagnostics.java
- app/src/main/res/values-ru/field_diagnostics.xml
- app/src/main/res/values/field_diagnostics.xml
- app/src/test/java/com/nextgis/mobile/diagnostics/FieldDeliveryTest.java
- app/src/test/java/com/nextgis/mobile/diagnostics/PointSummaryTest.java
- docs/architecture/error-reporting.md
- docs/guides/bug-reports-user-guide.md
- docs/registry/dependencies.yaml
- docs/registry/field-diagnostics.json
- docs/roadmap/mobile.md
- docs/runbooks/automated-tests.md
- tools/field_diagnostics.py
- tools/mobile-test-plan.json
- tools/test_field_diagnostics.py
---

В настройках выберите «Полная диагностика». Начните запись, повторите действия, отметьте нужный момент и остановите запись. Перед отправкой посмотрите состав отчёта. Он содержит координаты операции. Отчёт передаётся только по вашей команде и остаётся в очереди, пока не подтверждены обе части.
