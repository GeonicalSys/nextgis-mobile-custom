---
id: android-20261225-sync-recovery
area: Синхронизация
kind: user
at: '2026-12-25T02:36:00+04:00'
title: Состояние правок и автоматическая проверка результата отправки
why: После обрыва связи сотруднику приходилось указывать номер объекта на сервере или подтверждать повтор.
covers:
  - agent-system/knowledge/documentation/mobile-roadmap-development-direction.json
  - agent-system/knowledge/documentation/mobile-roadmap-queue-order.json
  - agent-system/knowledge/documentation/mobile-roadmap-sync-retry-without-duplicates.json
  - agent-system/knowledge/documentation/ngw-sync-and-storage-local-crud-and-outbox-transaction.json
  - agent-system/knowledge/documentation/project-synchronization-user-guide.json
  - agent-system/knowledge/ui-contracts/ui-contracts-ui-changes-centre.json
  - agent-system/knowledge/ui-contracts/ui-contracts-ui-sync-completion-clock.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-3db31b92c0f93b8f2c7b3148.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-4a8815f9c3c363b96babbbb1.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-changes-centre-screen.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-changes-copy-ru.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-changes-centre-actions.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-changes-centre-view.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-clock-publish.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-clock-store.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-run.json
  - agent-system/knowledge/ui-contracts/ui-widget-evidence-reliability-changes-project.json
  - agent-system/knowledge/ui-contracts/ui-widget-evidence-reliability-changes-recovery.json
  - agent-system/knowledge/ui-contracts/ui-widget-evidence-reliability-changes-release.json
  - agent-system/knowledge/ui-contracts/ui-widget-evidence-reliability-changes-send.json
  - agent-system/provenance/structured-views.json
  - app/src/androidTest/java/com/nextgis/mobile/reliability/ChangesCentreNativeTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/IsolatedSyncStandTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/LocalChangesUploadTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/ProjectRecoveryColdSyncTest.java
  - app/src/main/java/com/nextgis/mobile/MainApplication.java
  - app/src/main/java/com/nextgis/mobile/activity/ChangesCentreActivity.kt
  - app/src/main/java/com/nextgis/mobile/util/ProjectSyncRunner.java
  - app/src/main/java/com/nextgis/mobile/util/SyncAttemptDiagnostics.java
  - app/src/main/res/layout/activity_changes_centre.xml
  - app/src/main/res/values-ru/local_changes.xml
  - app/src/main/res/values/local_changes.xml
  - app/src/test/java/com/nextgis/mobile/util/SyncAttemptDiagnosticsTest.java
  - docs/architecture/ngw-sync-and-storage.md
  - docs/guides/project-synchronization-user-guide.md
  - docs/registry/ui-contracts.json
  - docs/roadmap/mobile.md
  - tools/mobile-test-plan.json
  - tools/mobile_sync_acceptance.py
  - tools/mobile_test_support.py
  - tools/run_mobile_tests.py
  - tools/tests/test_mobile_sync_acceptance.py
---

Экран показывает результат обмена и сохранённые правки. Кнопки выбора серверного номера и разрешения повтора убраны. Отчёт о спорной попытке содержит причины и счётчики подтверждений. Добавлены проверки на изолированных данных, включая обмен с тестовыми слоями ВебГИС и PostgreSQL.
