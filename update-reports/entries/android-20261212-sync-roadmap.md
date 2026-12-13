---
id: android-20261212-sync-roadmap
area: Мобильное приложение
kind: internal
at: '2026-12-12T23:52:00+04:00'
title: Уточнены этапы проверки обмена с PostgreSQL
why: После прямых испытаний на планшете нужно сохранить исходные замеры, границы проверки районов и последовательность перехода к хранению состояния.
covers:
  - agent-system/knowledge/documentation/mobile-roadmap-field-measurement-baseline.json
  - agent-system/knowledge/documentation/mobile-roadmap-incremental-server-sync.json
  - agent-system/knowledge/documentation/mobile-roadmap-retry-pending-changes.json
  - agent-system/knowledge/documentation/mobile-roadmap-roadmap-review-process.json
  - agent-system/knowledge/documentation/mobile-roadmap-skip-unchanged-postgres-layers.json
  - docs/roadmap/mobile.md
---

Зафиксированы замеры полного чтения через Азимут и результат сравнения районов одного входа. Следующий этап связывает локальные данные и отметку в SQLite при обязательной полной загрузке. Выборочная передача по истории и автоматическое повторение отправки остаются отдельными задачами.
