---
id: android-20261213-selective-full
area: Автоматическая приёмка
kind: internal
at: '2026-12-14T00:38:52+04:00'
title: Выборочный повтор незачтённых проверок Full
why: Из-за ошибки в одном методе повторно запускались пройденные проверки на обоих устройствах.
covers:
  - AGENTS.md
  - agent-system/authored-policy.json
  - agent-system/knowledge/change-impact/change-impact-layer-chooser-and-mobile-acceptance.json
  - agent-system/knowledge/documentation/app-module-readme-verification-runner-and-publication-receipt.json
  - agent-system/knowledge/documentation/automated-tests-check-publication-fingerprint-and-complete-native-membership.json
  - agent-system/knowledge/documentation/automated-tests-full-and-check-publication-entry.json
  - agent-system/knowledge/documentation/automated-tests-full-and-related-failures-continue-only-independent-cases.json
  - agent-system/knowledge/documentation/automated-tests-full-result-and-raw-production-data-exclusion.json
  - agent-system/knowledge/documentation/automated-tests-publication-build-basis-and-apk-identity-limits.json
  - agent-system/knowledge/documentation/automated-tests-render-stress-publication-matrix-boundary.json
  - agent-system/knowledge/documentation/release-apk-full-and-check-publication-order.json
  - agent-system/knowledge/invariants/invariants-inv-mobile-publication-acceptance.json
  - agent-system/knowledge/policy/application.local-verification-isolation.json
  - agent-system/knowledge/policy/workspace.full-before-publication.json
  - agent-system/knowledge/policy/workspace.local-checks-and-cloud-boundary.json
  - agent-system/knowledge/policy/workspace.publication-receipt-freshness.json
  - agent-system/knowledge/smoke-tests/smoke-tests-auto-mobile-publication-gate.json
  - agent-system/provenance/structured-views.json
  - app/docs/README.md
  - docs/registry/change-impact.yaml
  - docs/registry/invariants.yaml
  - docs/registry/smoke-tests.yaml
  - docs/runbooks/automated-tests.md
  - docs/runbooks/release-apk.md
  - tools/mobile_full_retry.py
  - tools/mobile_test_support.py
  - tools/run_mobile_tests.py
  - tools/tests/test_mobile_full_retry.py
  - tools/verify-mobile-tests.ps1
---

Для последующих выпусков после исправления только тестов можно продолжить неуспешный Full. Инструмент заново читает журналы каждой попытки и учитывает успешно завершённые методы, даже если соседний метод в том же классе упал. Повторяются незачтённые методы и оконные профили на требуемом устройстве. Этапы с исходным состоянием другого процесса проверяются вместе.

Проверка допуска сверяет приложение, APK, маршруты, нагрузку, офлайн, журналы, результаты и очистку. Переход на другую программу или новый состав испытаний требует нового Full. В истории сохраняются исходные ошибки и причина правки. Первоначальные результаты версии 230 оставлены без изменений.
