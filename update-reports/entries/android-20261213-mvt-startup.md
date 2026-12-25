---
id: android-20261213-mvt-startup
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:46+04:00'
title: Проверка карты учитывает подготовку подложки каждого проекта
why: Переключение тестовых проектов могло совпасть с распаковкой подложки.
covers:
- app/src/androidTest/java/com/nextgis/mobile/rendering/MvtCommittedFreshnessTest.java
---

Проверка дожидается завершения владельца и требует успешного переключения. Проверки пикселей, геометрии, подписей, совпадающих ID и очистки сохранены.
