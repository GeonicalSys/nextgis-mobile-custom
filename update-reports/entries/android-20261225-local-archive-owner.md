---
id: android-20261225-local-archive-owner
area: Синхронизация
kind: user
at: '2026-12-25T04:44:00+04:00'
title: Автоматическое восстановление архива на том же устройстве
why: После удаления исходной папки сохранённые правки могли остаться без отправителя.
covers:
  - agent-system/knowledge/documentation/ngw-sync-and-storage-local-crud-and-outbox-transaction.json
  - agent-system/knowledge/documentation/project-synchronization-user-guide.json
  - agent-system/knowledge/ui-contracts/ui-contracts-ui-project-recovery.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-4a8815f9c3c363b96babbbb1.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-project-recovery-confirmation.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-project-recovery-restore.json
  - app/src/androidTest/java/com/nextgis/mobile/reliability/ChangesCentreNativeTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/LocalChangesUploadTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/ProjectRecoveryColdSyncTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/ProjectRecoveryNativeTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/ReliableChangesNativeTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/UpgradeRecoveryTest.java
  - app/src/main/java/com/nextgis/mobile/activity/ProjectRecoveryActivity.kt
---

Приложение распознаёт собственный архив на этом устройстве. При отсутствии исходного проекта оно проверяет адресата и перед передачей ищет уже принятые записи. Если проект ещё доступен, он продолжает отправку. Вводить идентификаторы и разрешать повтор не требуется.
