---
id: android-20261213-test-wait-budgets
area: Подготовка Android-тестов
kind: internal
at: '2026-12-14T00:38:53+04:00'
title: Увеличено время ожидания готовности эмулятора и отдельных экранов
why: Холодная загрузка эмулятора и подготовка проверяемых экранов иногда не укладывались в прежние пределы.
covers:
  - agent-system/knowledge/documentation/app-module-readme-location-orbit-layer-readiness.json
  - agent-system/knowledge/documentation/app-module-readme-radio-fixture-ready-and-restored-state.json
  - agent-system/knowledge/documentation/app-module-readme-verification-startup-and-underlay-lease-barrier.json
  - agent-system/knowledge/documentation/automated-tests-instrumentation-start-timeout-and-package-reset.json
  - agent-system/knowledge/documentation/automated-tests-verification-startup-recovery-and-lease-barrier.json
  - agent-system/knowledge/documentation/map-rendering-cursor-fixture-readiness.json
  - agent-system/knowledge/documentation/track-controls-stop-tap-window-and-uid-delivery.json
  - agent-system/provenance/structured-views.json
  - app/docs/README.md
  - app/src/androidTest/java/com/nextgis/mobile/reliability/CascadingFormsTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/EmulatorNetworkFixture.java
  - app/src/androidTest/java/com/nextgis/mobile/rendering/LocationOrbitTest.java
  - app/src/androidTest/java/com/nextgis/mobile/rendering/NativeSqliteVectorRenderingTest.java
  - app/src/androidTest/java/com/nextgis/mobile/rendering/NativeStyleTouch.java
  - app/src/androidTest/java/com/nextgis/mobile/rendering/TrackControlsTest.java
  - app/src/androidTest/java/com/nextgis/mobile/rendering/TrackStopConfirmationTest.java
  - app/src/androidTest/java/com/nextgis/mobile/rendering/VectorStyleRenderingTest.java
  - app/src/androidTest/java/com/nextgis/mobile/util/VerificationTestRunner.java
  - docs/architecture/map-rendering.md
  - docs/architecture/track-controls.md
  - docs/runbooks/automated-tests.md
  - tools/run_mobile_tests.py
  - tools/tests/test_mobile_retry_timeouts.py
---

Для следующих проверок эмулятору отводится до 540 секунд на загрузку, 180 секунд на начало теста, 90 секунд на подготовку приложения и 45 секунд на возврат Wi-Fi. Для проверок интерфейса, треков и кадра, где зафиксированы истечения срока, предусмотрено втрое больше времени ожидания готовности. Условия геометрии, проверки изображения, ручной офлайн, сетевые ограничения самой программы и предел команды не менялись.
