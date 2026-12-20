---
id: android-20261220-radio-value
area: Формы объектов
kind: user
at: '2026-12-20T13:37:00+04:00'
title: Сохранение формы без выбранного переключателя
why: Пустой выбор мог прервать работу с формой. Устаревший код мог потеряться при обновлении справочника.
covers:
  - agent-system/knowledge/documentation/ngw-sync-and-storage-required-fields-metadata-and-save.json
  - app/src/androidTest/java/com/nextgis/mobile/reliability/RequiredFieldsTest.java
  - app/src/test/java/com/nextgis/mobile/util/RadioGroupValueTest.java
  - docs/architecture/ngw-sync-and-storage.md
  - maplibui
---

Пустое обязательное поле нужно заполнить перед сохранением. Если прежнего варианта уже нет в справочнике, его код сохраняется до выбора нового значения.
