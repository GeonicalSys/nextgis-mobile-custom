---
id: android-20261217-sync-retry-roadmap
area: Документация Android
kind: internal
at: '2026-12-17T17:44:00+04:00'
title: План проверки и исправления повторной отправки после сбоя
why: При восстановлении старой очереди одна запись может получить несколько серверных ID, а фотографии могут попасть к разным копиям.
covers:
  - agent-system/knowledge/documentation/mobile-roadmap-layout.json
  - agent-system/knowledge/documentation/mobile-roadmap-roadmap-overview-and-authority.json
  - agent-system/knowledge/documentation/mobile-roadmap-development-direction.json
  - agent-system/knowledge/documentation/mobile-roadmap-queue-order.json
  - agent-system/knowledge/documentation/mobile-roadmap-sync-retry-without-duplicates.json
  - agent-system/knowledge/documentation/mobile-roadmap-sync-duplicate-observation-20261217.json
  - docs/roadmap/mobile.md
---

В карту ЛИСЫ и БЕЛКИ добавлена SYNC-04. Разделены проверка причины на копии очереди, исправление повторной отправки и сверка уже созданных дублей. Итоги SYNC-03 в выпуске 230 сохранены. Изменение касается только плана и критериев проверки.
