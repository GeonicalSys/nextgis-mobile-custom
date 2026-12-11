---
id: android-20261210-required-ready-update
area: Обновление мобильного приложения
kind: user
at: '2026-12-10T09:31:31+04:00'
title: Устанавливать уже скачанное обновление без возможности отложить
why: Проверенный APK можно было отложить и продолжить работу с прежней версией
covers:
  - agent-system/knowledge/documentation/documentation-changelog-2026-12-10-required-ready-update.json
  - agent-system/knowledge/documentation/documentation-changelog.json
  - docs/changelog.md
  - agent-system/knowledge/app-module-manifest/app-module-key-components-appupdatemanager-0212f5ec15.json
  - agent-system/knowledge/app-module-manifest/app-module-key-components-startupupdatecheckscheduler-bfa9759d9d.json
  - agent-system/knowledge/documentation/app-module-readme-settings-updater-and-layer-backups.json
  - agent-system/knowledge/documentation/automated-tests-updater-related-versus-published-device-smoke.json
  - agent-system/knowledge/documentation/maintenance-reminders-foreground-presentation-and-pending-retry.json
  - agent-system/knowledge/documentation/maintenance-reminders-seven-day-state-to-action-table.json
  - agent-system/knowledge/documentation/maintenance-reminders-verification-clock-and-dialog-matrix.json
  - agent-system/knowledge/documentation/mobile-roadmap-stale-data-and-update-reminders.json
  - agent-system/knowledge/documentation/official-differences-scheduled-update-discovery.json
  - agent-system/knowledge/documentation/release-apk-verified-apk-ready-state-and-user-install.json
  - agent-system/knowledge/invariants/invariants-inv-maintenance-reminders.json
  - agent-system/knowledge/invariants/invariants-inv-updater-background.json
  - agent-system/knowledge/ui-contracts/ui-contracts-ui-maintenance-reminders.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-0ed0ee2713f50e370bccb359.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-20aaf5149bbb09a7f0f8ae10.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-6d85f82729a98167e15e9a92.json
  - agent-system/knowledge/ui-contracts/ui-sources-maintenance-warning-foreground.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-map-storage-result-consumer.json
  - agent-system/provenance/structured-views.json
  - app/docs/manifest.yaml
  - app/docs/README.md
  - app/src/androidTest/java/com/nextgis/mobile/util/AppUpdateNativeTest.java
  - app/src/androidTest/java/com/nextgis/mobile/util/MaintenanceRemindersNativeTest.java
  - app/src/main/java/com/nextgis/mobile/activity/MainActivity.kt
  - app/src/main/java/com/nextgis/mobile/activity/ProjectSettingsActivity.kt
  - app/src/main/java/com/nextgis/mobile/activity/SettingsActivity.java
  - app/src/main/java/com/nextgis/mobile/util/AppUpdateManager.java
  - app/src/main/java/com/nextgis/mobile/util/StartupUpdateCheckScheduler.java
  - app/src/main/res/values-ru/strings.xml
  - app/src/main/res/values/strings.xml
  - app/src/test/java/com/nextgis/mobile/util/AppUpdateReadyStateTest.java
  - docs/architecture/maintenance-reminders.md
  - docs/reference/official-differences.md
  - docs/registry/invariants.yaml
  - docs/registry/ui-contracts.json
  - docs/roadmap/mobile.md
  - docs/runbooks/automated-tests.md
  - docs/runbooks/release-apk.md
---

Когда приложение завершает загрузку и проверку APK, в окне «Обновление готово» доступна только кнопка «Установить». Если отменить установку в Android, приложение снова покажет это окно и предложит тот же файл.
