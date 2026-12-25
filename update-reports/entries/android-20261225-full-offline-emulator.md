---
id: android-20261225-full-offline-emulator
area: Проверки Android
kind: internal
at: '2026-12-25T04:18:00+04:00'
title: Проверка автономной отрисовки на эмуляторе для сборки 232
why: На этот выпуск владелец исключил включение авиарежима на телефоне. Остальные сценарии и нагрузка сохраняются.
covers:
  - agent-system/knowledge/documentation/automated-tests-full-and-check-publication-entry.json
  - docs/runbooks/automated-tests.md
  - tools/mobile_full_retry.py
  - tools/mobile_full_scope.py
  - tools/run_mobile_tests.py
  - tools/tests/test_mobile_full_retry.py
  - tools/tests/test_mobile_full_scope.py
---

Полный прогон переносит единственную проверку автономных векторных тайлов на эмулятор с отключённой сетью. Проверка квитанции и повтор после исправления тестов учитывают устройство. Повтор SYNC-06 требует обе пары перезапуска и доказательство со стенда. На новом эмуляторе перед первым запуском приложения проверяется нагрузка системных служб. Ожидание ограничено двумя минутами. Таймауты приложения и учёт отказов сохранены.
