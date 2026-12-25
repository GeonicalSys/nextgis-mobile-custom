---
id: android-20261213-sync-journal
area: ЛИСА Mobile
kind: internal
at: '2026-12-13T19:39:29+04:00'
title: Отчёт о записи очереди указывает на точный вид отказа
why: У прежнего исключения не было признака, менялся ли уже кэш настроек.
covers:
- app/src/main/java/com/nextgis/mobile/util/SyncAttemptDiagnostics.java
- app/src/main/java/com/nextgis/mobile/util/SyncRecoveryJournal.java
- app/src/test/java/com/nextgis/mobile/util/SyncRecoveryJournalConfirmationTest.java
- app/src/test/java/com/nextgis/mobile/util/SyncRecoveryJournalTest.java
---

Добавлены источник состояния, стадия отказа и время. Неподтверждённая запись не меняет подтверждённый состав ожидающих операций.
