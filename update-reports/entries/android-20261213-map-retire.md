---
id: android-20261213-map-retire
area: ЛИСА Mobile
kind: user
at: '2026-12-13T19:39:33+04:00'
title: Исправлено закрытие карты при обновлении направления
why: После пересоздания экрана прежняя карта могла получить запоздалый сигнал датчика.
covers:
- app/src/androidTest/java/com/nextgis/mobile/rendering/LocationOrbitTest.java
- app/src/main/java/com/nextgis/mobile/fragment/MapFragment.kt
- tools/mobile-test-plan.json
---

Программа проверяет, какому экрану принадлежит карта, прежде чем менять значок положения. Проверены пересоздание и закрытие экрана.
