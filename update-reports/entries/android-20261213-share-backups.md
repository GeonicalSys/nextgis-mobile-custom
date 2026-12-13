---
id: android-20261213-share-backups
area: ЛИСА Mobile
kind: user
at: '2026-12-13T19:39:31+04:00'
title: Во время подготовки резервных копий можно продолжать работу
why: Упаковка большого архива на главном экране могла задерживать нажатия.
covers:
- app/src/main/java/com/nextgis/mobile/activity/MainActivity.kt
- app/src/main/res/values-ru/strings.xml
- app/src/main/res/values/strings.xml
---

При отправке резервных копий программа готовит ZIP в фоне. Повторное нажатие не создаёт вторую задачу. Если экран закрыт, окно отправки само не откроется.
