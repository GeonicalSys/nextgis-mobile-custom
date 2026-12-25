---
id: android-20261213-track-fixture-ui-owner
area: Общие треки
kind: internal
at: '2026-12-13T22:40:47+04:00'
title: Проверка доступности проекта в потоке интерфейса перед сменой карты
why: Фоновая отправка могла занять проект между проверкой в тестовом потоке и выполнением действия в интерфейсе.
covers:
  - app/src/androidTest/java/com/nextgis/mobile/reliability/SharedTracksTest.java
  - agent-system/knowledge/documentation/app-module-readme-native-fixture-lease-and-shared-track-cleanup.json
  - agent-system/knowledge/documentation/automated-tests-shared-track-native-fixtures-and-related-route.json
  - app/docs/README.md
  - docs/runbooks/automated-tests.md
---

В проверке сохранности общей истории тест ждёт освобождения проекта до вызова переключения или удаления. Состояние проверяется повторно в потоке интерфейса. Операция выполняется один раз, отказ приводит к ошибке. Сохранены прежний предел ожидания, проверка цвета, видимости и точек, а также отдельный сценарий реального запрета смены карты во время записи.
