---
id: android-20261225-track-location-settings
area: Запись трека
kind: user
at: '2026-12-25T04:18:00+04:00'
title: Возврат из настроек фонового местоположения
why: На некоторых телефонах системный запрос сразу закрывался, а приложение повторяло прежний вопрос.
covers:
  - agent-system/knowledge/documentation/location-pipeline-map-track-start-mode-and-state-colour.json
  - app/src/androidTest/java/com/nextgis/mobile/reliability/TrackPermissionSettingsTest.java
  - app/src/main/java/com/nextgis/mobile/activity/MainActivity.kt
  - app/src/main/res/values-ja-v30/track_permissions.xml
  - app/src/main/res/values-ru-v30/track_permissions.xml
  - app/src/main/res/values-v30/track_permissions.xml
  - docs/architecture/location-pipeline.md
  - tools/mobile-test-plan.json
  - tools/run_mobile_tests.py
---

На Android 11 и выше кнопка «Настройки» открывает карточку приложения. В разделе «Разрешения» выберите «Местоположение» и разрешите постоянный доступ. Когда вы вернётесь на карту, приложение продолжит запрошенный запуск, если геопозиция включена и доступ разрешён. Если вы вернулись без разрешения, начать запись можно повторно с карты.
