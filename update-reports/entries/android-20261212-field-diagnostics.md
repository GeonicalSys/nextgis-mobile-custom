---
id: android-20261212-field-diagnostics
area: Мобильное приложение
kind: user
at: '2026-12-12T12:04:00+04:00'
title: Запись проблемы и отправка отчёта с телефона
why: На разных моделях ошибки могут проявляться только при определённой последовательности действий
covers:
  - agent-system/knowledge/dependencies/dependencies-runtime-contracts-app-error-diagnostics.json
  - agent-system/knowledge/documentation/automated-tests.json
  - agent-system/knowledge/documentation/bug-reports-user-guide.json
  - agent-system/knowledge/documentation/error-reporting.json
  - agent-system/knowledge/documentation/map-rendering-tap-tolerance-and-placement.json
  - agent-system/knowledge/documentation/mobile-roadmap-field-diagnostic-session.json
  - agent-system/knowledge/documentation/ngw-sync-and-storage-account-identity-and-variants.json
  - agent-system/knowledge/documentation/official-differences.json
  - agent-system/knowledge/documentation/release-apk-manifest-network-and-log-diagnostics.json
  - agent-system/knowledge/documentation/ui-contracts.json
  - agent-system/knowledge/ui-contracts/ui-contracts-registry.json
  - agent-system/knowledge/ui-contracts/ui-contracts-ui-field-diagnostics.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-0f2bde2988c58932bc54041c.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-35ee898c245f227828c0176f.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-3db31b92c0f93b8f2c7b3148.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-4a8815f9c3c363b96babbbb1.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-7ba14f0c9d6c71b1093a02b2.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-cf6d88239faca089e51547bf.json
  - agent-system/knowledge/ui-contracts/ui-sources-field-controls.json
  - agent-system/knowledge/ui-contracts/ui-sources-field-deadline.json
  - agent-system/knowledge/ui-contracts/ui-sources-field-sink.json
  - agent-system/knowledge/ui-contracts/ui-sources-map-click-actions.json
  - agent-system/knowledge/ui-contracts/ui-sources-memory-warning-menu.json
  - agent-system/knowledge/ui-contracts/ui-sources-visible-vector-long-press.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-form-save.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-map-storage-map-prefs.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-map-storage-menu.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-map-storage-result-consumer.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-clock-publish.json
  - agent-system/provenance/structured-views.json
  - app/src/androidTest/java/com/nextgis/mobile/diagnostics/FieldDiagnosticsTest.java
  - app/src/main/AndroidManifest.xml
  - app/src/main/java/com/nextgis/mobile/MainApplication.java
  - app/src/main/java/com/nextgis/mobile/activity/MainActivity.kt
  - app/src/main/java/com/nextgis/mobile/diagnostics/DiagnosticActivity.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/FieldDelivery.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/FieldObserver.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/FieldPanel.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/FieldProfile.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/FieldRecorder.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/FieldReport.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/FieldWorker.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/LegacyReport.java
  - app/src/main/java/com/nextgis/mobile/diagnostics/RecorderPolicy.java
  - app/src/main/java/com/nextgis/mobile/fragment/MapFragment.kt
  - app/src/main/java/com/nextgis/mobile/fragment/SettingsFragment.java
  - app/src/main/java/com/nextgis/mobile/location/BackgroundLocationController.kt
  - app/src/main/java/com/nextgis/mobile/stakeout/SharedStakeoutSession.kt
  - app/src/main/java/com/nextgis/mobile/util/AppDiagnostics.java
  - app/src/main/java/com/nextgis/mobile/util/AppUpdateWorker.java
  - app/src/main/java/com/nextgis/mobile/util/CustomLogMessageFormat.java
  - app/src/main/java/com/nextgis/mobile/util/DiagnosticsTransport.java
  - app/src/main/java/com/nextgis/mobile/util/SyncAttemptDiagnostics.java
  - app/src/main/res/values-ru/field_diagnostics.xml
  - app/src/main/res/values/field_diagnostics.xml
  - app/src/main/res/xml/preferences_general.xml
  - app/src/test/java/com/nextgis/mobile/diagnostics/FieldDeliveryTest.java
  - app/src/test/java/com/nextgis/mobile/diagnostics/RecorderPolicyTest.java
  - docs/architecture/error-reporting.md
  - docs/architecture/map-rendering.md
  - docs/architecture/ngw-sync-and-storage.md
  - docs/architecture/ui-contracts.md
  - docs/guides/bug-reports-user-guide.md
  - docs/reference/official-differences.md
  - docs/registry/dependencies.yaml
  - docs/registry/field-diagnostics.json
  - docs/registry/ui-contracts.json
  - docs/roadmap/mobile.md
  - docs/runbooks/automated-tests.md
  - docs/runbooks/release-apk.md
  - maplib
  - maplibui
  - tools/field_diagnostics.py
  - tools/mobile-test-plan.json
  - tools/test_field_diagnostics.py
---

В общих настройках ЛИСА и БЕЛКА появилась «Полная диагностика». Запись запускается вручную, останавливается через 30 минут и сохраняется на телефоне. Можно поставить отметку, добавить комментарий при отправке, сохранить ZIP или передать отчёт в поддержку из рабочей сборки. Координаты операций могут попасть в отчёт. Подробный GPS-журнал включается отдельно.
