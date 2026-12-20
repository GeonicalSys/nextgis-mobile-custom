---
id: android-20261220-background
area: Синхронизация проектов
kind: user
at: '2026-12-20T11:23:00+04:00'
title: Фоновый обмен продолжается при запрете на показ индикатора службы
why: Когда Android запрещал перевести работающую службу в режим foreground, приложение само прерывало синхронизацию.
covers:
  - agent-system/knowledge/app-module-manifest/app-module-key-components-syncservice-9b0c474b25.json
  - agent-system/knowledge/documentation/app-module-readme-sync-notification-preference-and-service-indicator.json
  - agent-system/knowledge/documentation/ngw-sync-and-storage-foreground-service-and-notifications.json
  - agent-system/knowledge/documentation/official-differences-october-sync-notification-comparison.json
  - agent-system/knowledge/documentation/project-synchronization-user-guide.json
  - agent-system/knowledge/documentation/settings-and-config.json
  - app/src/main/java/com/nextgis/mobile/datasource/SyncService.java
  - docs/architecture/ngw-sync-and-storage.md
  - docs/guides/project-synchronization-user-guide.md
  - docs/reference/settings-and-config.md
  - app/src/test/java/com/nextgis/mobile/datasource/SyncForegroundPolicyTest.java
  - docs/reference/official-differences.md
---

Если Android ограничил запуск службы из фона, уже запущенный адаптер продолжает обмен без повторных попыток включить индикатор. Отмена системой, истечение времени и исчерпание квоты по-прежнему останавливают работу.
