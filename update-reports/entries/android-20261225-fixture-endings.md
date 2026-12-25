---
id: android-20261225-fixture-endings
area: Проверки Android
kind: internal
at: '2026-12-25T18:04:28+04:00'
title: Явная обработка окончаний строк в тестах диагностики и полного прогона
why: Проверочные файлы должны создаваться с одинаковыми переводами строк в разных системах.
covers:
  - tools/test_replay_exit_diagnostics.py
  - tools/tests/test_mobile_full_retry.py
  - tools/tests/test_mobile_full_scope.py
---

Тесты записывают примеры событий и версии сборки с LF. При чтении плана проверок нормализация переводов строк задана явно. Состав проверок и код приложения сохранены.
