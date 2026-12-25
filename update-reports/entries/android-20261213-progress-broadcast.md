---
id: android-20261213-progress-broadcast
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:44+04:00'
title: Потеря системного уведомления не прерывает завершение очереди
why: Перезапуск системного процесса Android затрагивал отправку прогресса.
covers:
- app/src/main/java/com/nextgis/mobile/util/ProjectSyncRunner.java
- app/src/test/java/com/nextgis/mobile/util/ProjectServiceDenialTest.java
---

Отказы при показе уведомлений изолированы от завершения синхронизации. Блокировка возвращается даже при ошибке завершающего уведомления.
