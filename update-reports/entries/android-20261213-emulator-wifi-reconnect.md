---
id: android-20261213-emulator-wifi-reconnect
area: Связь на испытательном эмуляторе
kind: internal
at: '2026-12-13T22:40:47+04:00'
title: Поиск сети после включения Wi-Fi в проверках передачи данных
why: Автоматическое подключение могло начаться после истечения времени проверки, хотя адаптер уже включился.
covers:
  - app/src/androidTest/java/com/nextgis/mobile/reliability/EmulatorNetworkFixture.java
  - agent-system/knowledge/documentation/app-module-readme-radio-fixture-ready-and-restored-state.json
  - app/docs/README.md
---

В проверочном приложении на эмуляторе при повторном включении Wi-Fi один раз запрашивается поиск сети. Состояние подключения по-прежнему определяет Android. За прежние 15 секунд должна появиться активная сеть Wi-Fi. Отключение мобильных данных, проверка отсутствия связи и восстановление исходного состояния сохранены. Настройки физического устройства и логика отправки данных не менялись.
