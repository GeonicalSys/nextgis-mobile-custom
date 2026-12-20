---
id: android-20261220-exit-evidence
area: Диагностика Android
kind: user
at: '2026-12-20T12:07:00+04:00'
title: Обычное освобождение памяти отделено от сбоев, мешающих работе
why: Android часто завершает неактивное приложение. Среди этих сообщений трудно заметить прерванный обмен и другие проблемы.
covers:
  - agent-system/knowledge/app-module-manifest/app-module-key-components-diagnosticsprocessexitreporter-3e754bd4b4.json
  - agent-system/knowledge/change-impact/change-impact-error-reporting.json
  - agent-system/knowledge/config-keys/config-keys-storage-diagnostic-process-owner.json
  - agent-system/knowledge/dependencies/dependencies-runtime-contracts-historical-process-exit.json
  - agent-system/knowledge/documentation/app-module-readme-diagnostic-filter-episode-and-exit-boundaries.json
  - agent-system/knowledge/documentation/bug-reports-user-guide.json
  - agent-system/knowledge/documentation/error-reporting-restart-fallback-owner-and-durable-ack.json
  - agent-system/knowledge/documentation/official-differences-glitchtip-triage-diagnostics.json
  - agent-system/knowledge/documentation/settings-and-config.json
  - agent-system/knowledge/invariants/invariants-inv-diagnostic-delivery.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-run.json
  - agent-system/provenance/structured-views.json
  - app/docs/README.md
  - app/docs/manifest.yaml
  - app/src/main/java/com/nextgis/mobile/util/DiagnosticsExitInfo.java
  - app/src/main/java/com/nextgis/mobile/util/DiagnosticsProcessExitReporter.java
  - app/src/main/java/com/nextgis/mobile/util/ProjectSyncRunner.java
  - app/src/main/java/com/nextgis/mobile/util/SyncAttemptDiagnostics.java
  - docs/architecture/error-reporting.md
  - docs/guides/bug-reports-user-guide.md
  - docs/reference/official-differences.md
  - docs/reference/settings-and-config.md
  - docs/registry/change-impact.yaml
  - docs/registry/config-keys.yaml
  - docs/registry/dependencies.yaml
  - docs/registry/invariants.yaml
  - docs/registry/ui-contracts.json
  - app/src/main/java/com/nextgis/mobile/util/DiagnosticsExitPolicy.java
  - app/src/main/java/com/nextgis/mobile/util/DiagnosticsExitStats.java
  - app/src/test/java/com/nextgis/mobile/util/DiagnosticsExitPolicyTest.java
  - app/src/test/java/com/nextgis/mobile/util/DiagnosticsExitStatsTest.java
  - tools/replay_exit_diagnostics.py
  - tools/test_replay_exit_diagnostics.py
---

Завершения неактивных процессов без признаков незаконченной работы учитываются в сводке. Если прервалась синхронизация, её отчёт сохраняет системную причину. Когда тот же проект и учётная запись успешно завершили полный обмен, в сводке отмечается восстановление. Сообщения о падениях и зависаниях сохраняются.
