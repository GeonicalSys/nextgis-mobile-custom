---
id: android-20261213-sync02-pair
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T11:00:00+04:00'
title: Выборочная загрузка лесосек и углов проверяется на эмуляторе
why: Перед подключением истории нужны проверка полноты данных и восстановление после обрыва.
covers:
  - agent-system/knowledge/documentation/automated-tests.json
  - docs/runbooks/automated-tests.md
  - app/src/androidTest/java/com/nextgis/mobile/reliability/Sync02Receiver.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/Sync02Source.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/Sync02PairTest.java
  - tools/mobile-test-plan.json
---

В проверочном пакете для эмулятора доступны два искусственных слоя только для чтения.
Проверка сравнивает результат выборочных запросов с полной загрузкой, сохраняет пару и позицию в одной транзакции и проверяет обновление карты. Штатная синхронизация и выпуск приложения не изменены.
