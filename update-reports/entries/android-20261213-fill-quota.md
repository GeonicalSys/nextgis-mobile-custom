---
id: android-20261213-fill-quota
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:40+04:00'
title: Проверена обработка исчерпания времени службы Android
why: Отказ системы мог произойти как до запуска службы, так и после передачи команды.
covers:
- app/src/androidTest/java/com/nextgis/mobile/util/ProjectSyncRunnerTest.java
- app/src/test/java/com/nextgis/mobile/util/ProjectServiceDenialTest.java
- tools/mobile-test-plan.json
---

Проверка создаёт настоящий объект системного исключения. Контролируются освобождение блокировки, сохранность задания и отсутствие ложного успеха.
