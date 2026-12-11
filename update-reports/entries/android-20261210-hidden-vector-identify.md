---
id: android-20261210-hidden-vector-identify
area: Мобильное приложение
kind: user
at: '2026-12-10T00:23:21+04:00'
title: Выбор объектов выключенных слоёв по тапу
why: На карте нужно смотреть данные векторного слоя, не включая его отображение.
covers:
- "agent-system/knowledge/documentation/app-module-readme-diagnose-identify-and-geometry-repair.json"
- "agent-system/knowledge/documentation/documentation-changelog-2026-12-10-hidden-layer-identify.json"
- "agent-system/knowledge/documentation/documentation-changelog.json"
- "agent-system/knowledge/documentation/lisa-ecosystem-direct-sqlite-vector-producer-and-consumer-identity.json"
- "agent-system/knowledge/documentation/map-rendering-visible-only-identify.json"
- "agent-system/knowledge/documentation/official-differences-direct-vector-tiles-and-render-flags.json"
- "agent-system/knowledge/documentation/ui-contracts-identify-visible-vectors-and-activate-source-guards.json"
- "agent-system/knowledge/ecosystem/ecosystem-contracts-eco-ngw-resource-exchange.json"
- "agent-system/knowledge/invariants/invariants-inv-hidden-vector-tile-identify.json"
- "agent-system/knowledge/invariants/invariants-inv-local-vector-tile-resource-bounds.json"
- "agent-system/knowledge/smoke-tests/smoke-tests-smoke-hidden-vector-tile-identify.json"
- "agent-system/knowledge/ui-contracts/ui-contracts-ui-map-identify-visible-vectors.json"
- "agent-system/knowledge/ui-contracts/ui-sources-visible-vector-identify.json"
- "agent-system/provenance/structured-views.json"
- "app/docs/README.md"
- "app/src/androidTest/java/com/nextgis/mobile/rendering/DirectVectorTilesTest.java"
- "app/src/androidTest/java/com/nextgis/mobile/rendering/TrackControlsTest.java"
- "docs/architecture/lisa-ecosystem.md"
- "docs/architecture/map-rendering.md"
- "docs/architecture/ui-contracts.md"
- "docs/changelog.md"
- "docs/reference/official-differences.md"
- "docs/registry/ecosystem.yaml"
- "docs/registry/invariants.yaml"
- "docs/registry/smoke-tests.yaml"
- "docs/registry/ui-contracts.json"
---

Тап и долгое нажатие находят объекты выключенных векторных слоёв. Выбор открывает исходный объект с его атрибутами и сохраняет положение переключателя слоя.
