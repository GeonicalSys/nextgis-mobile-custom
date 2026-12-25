---
id: android-20261220-coordinate-actions
area: Карта
kind: user
at: '2026-12-20T13:37:00+04:00'
title: Копирование и отправка текущих координат
why: Для передачи своего местоположения приходилось вручную переписывать координаты с карты.
covers:
  - agent-system/knowledge/app-module-manifest/app-module-key-components-mapfragment-6658bbfb0c.json
  - agent-system/knowledge/documentation/app-module-readme-map-status-attribution-and-transparent-actions.json
  - agent-system/knowledge/documentation/location-pipeline-application-gps-source-and-shared-subscribers.json
  - agent-system/knowledge/documentation/mobile-roadmap-feature-expansion-candidates.json
  - agent-system/knowledge/documentation/ui-contracts-map-status-device-camera-and-control-matrix.json
  - agent-system/knowledge/ui-contracts/ui-contracts-ui-map-status-coordinates.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-cf6d88239faca089e51547bf.json
  - agent-system/knowledge/ui-contracts/ui-sources-map-status-bind.json
  - agent-system/provenance/structured-views.json
  - app/docs/README.md
  - app/docs/manifest.yaml
  - app/src/androidTest/java/com/nextgis/mobile/reliability/GpsRecoveryNativeTest.java
  - app/src/main/java/com/nextgis/mobile/fragment/MapFragment.kt
  - app/src/main/java/com/nextgis/mobile/location/CoordinateActions.kt
  - app/src/main/res/values-ru/coordinate_actions.xml
  - app/src/main/res/values/coordinate_actions.xml
  - app/src/test/java/com/nextgis/mobile/location/CoordinateActionsTest.kt
  - docs/architecture/location-pipeline.md
  - docs/architecture/ui-contracts.md
  - docs/registry/ui-contracts.json
  - docs/roadmap/mobile.md
---

Нажмите на широту или долготу на карте. Можно скопировать координаты либо выбрать приложение для отправки текста со ссылкой на Яндекс Карты. Если актуальной позиции нет, приложение предупредит об этом.
