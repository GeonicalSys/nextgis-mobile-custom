---
id: android-20261206-form-calendar-autosave
area: Мобильное приложение
kind: internal
at: '2026-12-06T22:25:00+04:00'
title: Проверка календаря форм при автосохранении и отправке даты
why: В обеих формах выбранная дата аудита должна сохраняться после паузы в календаре, восстановления формы и синхронизации.
covers:
- maplibui
- app/src/androidTest/java/com/nextgis/mobile/reliability/LocalChangesUploadTest.java
- agent-system/knowledge/ui-contracts/ui-contracts-ui-form-date-ngfp-value.json
- agent-system/knowledge/ui-contracts/ui-contracts-ui-form-date-standard-value.json
- agent-system/knowledge/ui-contracts/ui-non-method-evidence-107763d2a1ea23b0d368d483.json
- agent-system/knowledge/ui-contracts/ui-non-method-evidence-23da708d6d3f13108bfc03c3.json
- agent-system/knowledge/ui-contracts/ui-sources-wf-date-ngfp-state.json
- agent-system/knowledge/ui-contracts/ui-sources-wf-date-std-state.json
- agent-system/knowledge/documentation/official-differences-cascading-lists-rules.json
- agent-system/knowledge/documentation/build-matrix.json
- agent-system/provenance/structured-views.json
- docs/registry/ui-contracts.json
- docs/reference/official-differences.md
- docs/reference/build-matrix.md
---

Регрессии открывают системный календарь в двух вариантах формы, дожидаются
периодической записи черновика и подтверждают выбранный день. После
пересоздания формы тест проверяет день в поле и отменяет второе изменение.
Затем приложение сохраняет объект, отправляет его через обычную очередь
синхронизации и читает поле `date_audit` с тестового сервера по HTTP.

Контракты обеих форм фиксируют, что запись черновика сохраняет значение,
а управление календарём связано с жизненным циклом поля.
