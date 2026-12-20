---
id: android-20261220-server-pass
area: Синхронизация ВебГИС
kind: user
at: '2026-12-20T12:54:00+04:00'
title: Повторное подключение к ВебГИС видно в списке слоёв и уведомлении
why: При недоступности одной ВебГИС приложение долго повторяло запросы для каждого слоя, задерживая остальные проекты.
covers:
  - agent-system/knowledge/app-module-manifest/app-module-key-components-syncservice-9b0c474b25.json
  - agent-system/knowledge/change-impact/change-impact-sync-network-feedback.json
  - agent-system/knowledge/documentation/app-module-readme-visible-sync-progress-and-lifecycle.json
  - agent-system/knowledge/documentation/ngw-sync-and-storage-remote-retry-and-push-before-pull.json
  - agent-system/knowledge/documentation/ngw-sync-and-storage-sync-timeouts-and-cancellation.json
  - agent-system/knowledge/documentation/official-differences-transient-feature-sync-retry.json
  - agent-system/knowledge/documentation/project-synchronization-user-guide.json
  - agent-system/knowledge/documentation/settings-and-config.json
  - agent-system/knowledge/invariants/invariants-inv-sync-account-isolation.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-19f48f661ab5529f558d301d.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-4a8815f9c3c363b96babbbb1.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-80fdf706924e32dcb0bf064b.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-ad65786f5c8dc1bb165ea348.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-clock.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-error-account-capture.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-ring.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-run.json
  - agent-system/provenance/structured-views.json
  - app/docs/README.md
  - app/docs/manifest.yaml
  - app/src/main/java/com/nextgis/mobile/datasource/SyncService.java
  - app/src/main/java/com/nextgis/mobile/fragment/LayersFragment.java
  - app/src/main/java/com/nextgis/mobile/util/OfflineSyncIntentService.java
  - app/src/main/java/com/nextgis/mobile/util/ProjectSyncRunner.java
  - app/src/main/res/values-ru/sync_recovery_strings.xml
  - app/src/main/res/values/sync_recovery_strings.xml
  - docs/architecture/ngw-sync-and-storage.md
  - docs/guides/project-synchronization-user-guide.md
  - docs/reference/official-differences.md
  - docs/reference/settings-and-config.md
  - docs/registry/change-impact.yaml
  - docs/registry/invariants.yaml
  - docs/registry/ui-contracts.json
  - maplib
---

Вторая попытка подключения отображается в списке слоёв и в действующем уведомлении. Очередь продолжает обмен с другими серверами. Пропуск недоступной ВебГИС сохраняет неотправленные данные и прежнее время полного обмена. При следующем запуске приложение снова проверит соединение.
