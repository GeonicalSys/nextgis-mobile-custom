---
id: android-20261220-field-reader
area: Диагностика
kind: user
at: '2026-12-20T11:23:00+04:00'
title: Подробные отчёты читаются при неполных сведениях о сетевых запросах
why: В отчётах с потоковой передачей мог отсутствовать идентификатор запроса. Длительность этапа могла заменить отметку времени.
covers:
  - agent-system/knowledge/documentation/error-reporting.json
  - agent-system/knowledge/ui-contracts/ui-sources-field-sink.json
  - agent-system/provenance/structured-views.json
  - app/src/main/java/com/nextgis/mobile/diagnostics/FieldRecorder.java
  - docs/architecture/error-reporting.md
  - docs/registry/ui-contracts.json
  - tools/field_diagnostics.py
  - tools/test_field_diagnostics.py
  - app/src/test/java/com/nextgis/mobile/diagnostics/FieldRecorderStageTest.java
---

Анализатор отдельно учитывает потоки без идентификатора и длительности в старых отчётах. Новые записи синхронизации сохраняют время события и длительность этапа в разных полях.
