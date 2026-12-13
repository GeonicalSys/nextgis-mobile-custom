---
id: android-20261213-collector-window
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:38+04:00'
title: Диалог загрузки проекта закрывается только у владельца
why: Запоздалый ответ мог попытаться закрыть уже удалённое окно Android.
covers:
- app/src/test/java/com/nextgis/mobile/util/CollectorProgressWindowTest.java
---

Проверены быстрый ответ до первого кадра, исчезновение окна и завершение экрана во время запроса.
