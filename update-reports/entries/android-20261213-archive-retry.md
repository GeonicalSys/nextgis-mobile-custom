---
id: android-20261213-archive-retry
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:30+04:00'
title: Очередь автоматических архивов продолжает обработку после отказов
why: Восемь ранних отказов или повреждение ZIP могли задержать остальные отчёты.
covers:
- agent-system/knowledge/documentation/error-reporting.json
- app/src/androidTest/java/com/nextgis/mobile/util/DiagnosticArtifactsNativeTest.java
- app/src/main/java/com/nextgis/mobile/util/DiagnosticArtifacts.java
- docs/architecture/error-reporting.md
---

Позиция следующей группы сохраняется независимо от подтверждения. Архив с неверным ответом остаётся в очереди. Проверены перезапуск, восстановление файла и контроль хешей.
