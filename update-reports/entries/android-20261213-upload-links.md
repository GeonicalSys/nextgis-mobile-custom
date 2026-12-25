---
id: android-20261213-upload-links
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:24+04:00'
title: Проверена двусторонняя связь при совпадении локального и серверного номера
why: Подтверждённый сервером номер мог принадлежать другой местной записи.
covers:
- agent-system/knowledge/documentation/ngw-sync-and-storage-local-crud-and-outbox-transaction.json
- app/src/androidTest/java/com/nextgis/mobile/reliability/UpgradeRecoveryTest.java
- docs/architecture/ngw-sync-and-storage.md
---

Проверка закрывает и открывает базу, имитирует потерю ответа на фото, передаёт следующую правку и получает офисную редакцию. Прежняя строка, геометрия и файл сравниваются отдельно.
