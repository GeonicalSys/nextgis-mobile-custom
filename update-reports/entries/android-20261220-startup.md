---
id: android-20261220-startup
area: Запуск приложения
kind: user
at: '2026-12-20T11:23:00+04:00'
title: Окно карты отвечает во время загрузки сохранённого проекта
why: Чтение слоёв и постановка фоновых заданий могли задержать открытие приложения.
covers:
  - agent-system/knowledge/app-module-manifest/app-module-key-components-mainapplication-99f515b4e8-2.json
  - agent-system/knowledge/documentation/app-module-readme-verification-startup-and-underlay-lease-barrier.json
  - app/docs/README.md
  - app/docs/manifest.yaml
  - app/src/androidTest/java/com/nextgis/mobile/util/VerificationTestApplication.java
  - app/src/main/java/com/nextgis/mobile/MainApplication.java
  - app/src/main/java/com/nextgis/mobile/activity/MainActivity.kt
  - app/src/main/java/com/nextgis/mobile/usage/UsageAnalytics.java
  - maplibui
  - tools/mobile-test-plan.json
  - app/src/androidTest/java/com/nextgis/mobile/reliability/StartupMapNativeTest.java
  - app/src/main/java/com/nextgis/mobile/util/StartupMapGate.java
  - app/src/test/java/com/nextgis/mobile/util/StartupMapGateTest.java
---

При повторном запуске карта загружается в фоновом потоке. Пока идёт чтение, окно показывает индикатор. После загрузки приложение восстанавливает карту. Проверка фоновых заданий выполняется в той же очереди после чтения проекта.
