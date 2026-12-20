---
id: android-20261220-attempt
area: Синхронизация
kind: user
at: '2026-12-20T10:03:00+04:00'
title: Сколько объектов и файлов удалось отправить
why: Сотруднику нужно отличать результат предыдущей попытки от текущего остатка.
covers:
  - app/src/androidTest/java/com/nextgis/mobile/reliability/LocalChangesUploadTest.java
  - app/src/main/java/com/nextgis/mobile/activity/ChangesCentreActivity.kt
  - app/src/main/java/com/nextgis/mobile/util/ProjectSyncRunner.java
  - app/src/main/res/values-ru/local_changes.xml
  - app/src/main/res/values/local_changes.xml
  - agent-system/knowledge/ui-contracts/ui-sources-wf-sync-run.json
  - agent-system/knowledge/ui-contracts/ui-sources-wf-changes-centre-view.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-4a8815f9c3c363b96babbbb1.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-3db31b92c0f93b8f2c7b3148.json
  - agent-system/knowledge/ui-contracts/ui-non-method-evidence-changes-copy-ru.json
  - tools/mobile-test-plan.json
  - docs/registry/ui-contracts.json
  - agent-system/provenance/structured-views.json
  - maplib
---

Экран изменений отдельно показывает план и результат последней отправки и текущую очередь. Старые итоги без исходного плана остаются без знаменателя. При отказе доступа, ошибке соединения или сервера доступны подсказки. Обновлена привязка библиотеки карты.
