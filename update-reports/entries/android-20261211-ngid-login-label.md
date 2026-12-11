---
id: android-20261211-ngid-login-label
area: Авторизация Android
kind: user
at: '2026-12-11T21:00:00+04:00'
title: Проверка поля «Логин» на экране NextGIS ID
why: Экран должен принимать имя пользователя и сохранять совместимость с почтой
covers:
  - maplibui
  - app/src/androidTest/java/com/nextgis/mobile/reliability/NGIDLoginTest.java
  - agent-system/knowledge/invariants/invariants-inv-ngid-login.json
  - docs/registry/invariants.yaml
  - docs/registry/smoke-tests.yaml
  - agent-system/knowledge/smoke-tests/smoke-tests-smoke-ngid-and-resource-icons.json
  - agent-system/provenance/structured-views.json
  - agent-system/knowledge/documentation/official-differences.json
  - agent-system/knowledge/documentation/build-matrix.json
  - docs/reference/build-matrix.md
  - docs/reference/official-differences.md
---

Сценарий первого входа проверяет обычный текстовый ввод без подсказок,
автозаполнение имени пользователя и отправку логина в запросе авторизации.
Текущая обработка логина и пароля сохранена.
