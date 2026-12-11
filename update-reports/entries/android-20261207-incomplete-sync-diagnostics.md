---
id: android-20261207-incomplete-sync-diagnostics
area: Мобильное приложение
kind: internal
at: '2026-12-07T13:55:00+04:00'
title: Отчёты GlitchTip о неполной синхронизации
why: Поддержке нужно видеть, какие проекты, аккаунты и слои обменялись изменениями до ошибки или прерывания.
covers:
- app/src/main/java/com/nextgis/mobile/util/AppDiagnostics.java
- app/src/main/java/com/nextgis/mobile/util/ProjectSyncRunner.java
- app/src/main/java/com/nextgis/mobile/util/SyncAttemptDiagnostics.java
- app/src/test/java/com/nextgis/mobile/util/SyncAttemptDiagnosticsTest.java
- agent-system/knowledge/dependencies/dependencies-runtime-contracts-app-error-diagnostics.json
- agent-system/knowledge/documentation/build-matrix.json
- agent-system/knowledge/documentation/error-reporting-sync-journal-persistence-diagnostics.json
- agent-system/knowledge/documentation/ngw-sync-and-storage-pre-sync-integrity-repair-and-diagnostics.json
- agent-system/knowledge/documentation/official-differences-local-telemetry-and-diagnostics.json
- agent-system/knowledge/ui-contracts/ui-non-method-evidence-4a8815f9c3c363b96babbbb1.json
- agent-system/knowledge/ui-contracts/ui-sources-wf-sync-run.json
- agent-system/provenance/structured-views.json
- docs/architecture/error-reporting.md
- docs/architecture/ngw-sync-and-storage.md
- docs/reference/build-matrix.md
- docs/reference/official-differences.md
- docs/registry/dependencies.yaml
- docs/registry/ui-contracts.json
- maplib
---

Приложение присваивает ID фактически начатой синхронизации и записывает этапы
по проектам и аккаунтам. Отчёт содержит логин NGW, имя аккаунта в ЛИСА,
базовый адрес сервера, наблюдаемые статусы и операции, подтверждённые отправки
и остаток готовых правок. Снимок содержит участвующие аккаунты. Базовый адрес
очищается от userinfo, query и fragment.

Прерывание процесса восстанавливается по последней сохранённой записи
и видимому состоянию очереди. При отсутствии подтверждения отдельно показаны
неизвестный исход и правки, требующие сверки. Прогресс и окончательный итог
используют разные события. Повторная доставка сохраняет ID события.
Запись этапов и отправка отчёта используют отдельное хранилище приложения.

При сверке UI-контрактов проверены условия показа сообщения о сбое, ожидание
дочерних операций, сохранение времени полного обмена и передача HTTP-причины.
Данные для GlitchTip собираются отдельно от текста системного уведомления.
