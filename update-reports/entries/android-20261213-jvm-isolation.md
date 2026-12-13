---
id: android-20261213-jvm-isolation
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:54:08+04:00'
title: Описаны контроль версии 230 и разделение процессов Robolectric
why: Проверки больших наборов требуют воспроизводимого состояния тестовой среды.
covers:
  - agent-system/knowledge/documentation/automated-tests.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-66447f73f07d22eb763cd5f7.json
  - agent-system/provenance/structured-views.json
  - docs/registry/ui-contracts.json
  - docs/runbooks/automated-tests.md
---

В инструкции приведены адресные проверки и границы изоляции. Отдельно проверены блок настройки только тестовых процессов и неизменность зависимостей геометрии, отрисовки и порогов памяти.
