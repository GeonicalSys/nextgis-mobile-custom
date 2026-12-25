---
id: android-20261220-project-layers
area: Проекты и слои
kind: user
at: '2026-12-20T09:09:00+04:00'
title: Список слоёв при загрузке проекта поверх открытого
why: После загрузки нового проекта в списке оставались слои предыдущего до перезапуска приложения.
covers:
  - app/src/main/java/com/nextgis/mobile/fragment/MapFragment.kt
  - app/src/androidTest/java/com/nextgis/mobile/reliability/LayerPendingChangesTest.java
  - tools/mobile-test-plan.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-cf6d88239faca089e51547bf.json
  - docs/registry/ui-contracts.json
  - agent-system/provenance/structured-views.json
---

При смене активного проекта приложение сверяет карту на экране с картой загруженного проекта. Если они различаются, экран карты и список слоёв создаются заново. Команды списка используют слои активного проекта. Перезапуск приложения не требуется.
