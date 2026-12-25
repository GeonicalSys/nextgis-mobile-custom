---
id: android-20261225-diagnostic-replay
area: Диагностика
kind: user
at: '2026-12-25T14:59:00+04:00'
title: Повторная доставка отчёта об обмене после обрыва
why: После прерывания отправки мог пропасть отчёт, а при нескольких предупреждениях в одной попытке терялась промежуточная причина.
covers:
  - app/src/main/java/com/nextgis/mobile/util/SyncAttemptDiagnostics.java
  - app/src/main/java/com/nextgis/mobile/util/DiagnosticsTransport.java
  - app/src/test/java/com/nextgis/mobile/util/SyncAttemptDiagnosticsTest.java
  - app/src/main/java/com/nextgis/mobile/util/DiagnosticsRetryWorker.java
---

Отчёт об обмене хранится до подтверждения приёма и повторяется с исходным идентификатором. Диагностика сохраняет до восьми первых причин, последнюю причину и число предупреждений сверх лимита.
