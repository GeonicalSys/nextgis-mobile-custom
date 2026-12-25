---
id: android-20261220-sync04
area: Синхронизация
kind: user
at: '2026-12-20T08:01:00+04:00'
title: Сверка спорных отправок и фотографий
why: При повторной отправке важно отличить подтверждение от совпадения значений.
covers:
  - app/src/androidTest/java/com/nextgis/mobile/reliability/LocalChangesUploadTest.java
  - app/src/androidTest/java/com/nextgis/mobile/reliability/UpgradeRecoveryTest.java
  - app/src/main/java/com/nextgis/mobile/activity/ChangesCentreActivity.kt
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-4a8815f9c3c363b96babbbb1.json
---

В разделе изменений показана причина приостановки. Проверки имитируют потерю ответа и подтверждение выбранной записи, контролируют отсутствие повторных созданий и сохранность файлов.

Для обычного слоя и PostGIS добавлена проверка потери ответа на первую транзакцию и временной недоступности её результата. После повторного открытия слоя проверяются число запросов, серверная запись и локальный ID.
