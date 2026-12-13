---
title: Управление треками и приоритет точечных слоёв
type: architecture
last_verified: 2026-10-29
related_code:
  - maplib/src/main/java/com/nextgis/maplib/map/TrackColorPalette.java
  - maplib/src/main/java/com/nextgis/maplib/map/TrackMapStyle.java
  - maplib/src/main/java/com/nextgis/maplib/map/MapDrawable.java
  - maplibui/src/main/java/com/nextgis/maplibui/util/TrackActions.java
  - maplibui/src/main/java/com/nextgis/maplibui/view/TrackSelectionPanel.java
  - app/src/main/java/com/nextgis/mobile/fragment/MapFragment.kt
  - app/src/androidTest/java/com/nextgis/mobile/rendering/TrackControlsTest.java
  - app/src/androidTest/java/com/nextgis/mobile/rendering/NativeSqliteVectorRenderingTest.java
  - maplib/src/main/java/com/nextgis/maplib/map/LayerDisplayPriority.java
---

# Треки на карте и в списке

В списке выбранный одиночный трек можно переименовать. Название обрезается по
краям, пустое значение не сохраняется; одинаковые названия допустимы. ID, время,
точки, сегменты и очередь отправки при переименовании сохраняются. GPX берёт
актуальное название из общей базы, как прежде.

Обычный тап собирает все допустимые векторные объекты и видимые треки
в одном списке. Векторы проходят прежний SQL/RTree поиск и уточнение геометрии;
сегменты трека объединяются по track_id из native query. Один кандидат
выбирается сразу. Для нескольких показывается общий прокручиваемый список:
имя слоя/описание объекта и «Трек: название» различают типы. В списке только
треков прежние названия сохранены. Feature ID привязан к собственному слою,
track ID имеет отдельную ветвь выбора. Точки не запрещают выбор треков,
треки не прерывают поиск линий, полигонов или точек. После уже выбранного
объекта/трека доступны все кандидаты следующего тапа. Cancel не меняет выбор;
callback старой карты игнорируется, диалог закрывается вместе с view.
Строки переносятся полностью при крупном шрифте. Метаданные треков читаются
одним снимком; скрытые треки исключены.
Редактирование, линейка, азимут и другие инструменты не выбирают
треки. При переходе в инструмент панель закрывается.

Нижняя панель даёт цвет, название, скрыть/показать и удалить. Скрытый выбранный
трек остаётся в панели, в том числе после пересоздания Activity, чтобы его можно
было снова показать. Скрытие не останавливает запись. Удаление требует
подтверждения. Исторический трек удаляется без остановки другого текущего сеанса.
Для текущего сеанса сохраняются pending_delete_track + pending_stop; recorder
дописывает очередь, закрывает и удаляет ровно этот ID в одной транзакции.
Ошибка оставляет намерение для повтора; до успешного удаления оно не очищается.

## Подтверждение остановки

Кнопка карты и Stop в уведомлении открывают один FittedDialogs confirm. Пункт выбора режима трека удалён из главного меню; выбор обоих режимов остаётся на карте.
До положительного ответа запись/очередь не меняются; Cancel/Back оставляют
сеанс активным. Notification PendingIntent напрямую открывает неэкспортируемую
TrackStopConfirmationActivity. Durable track_recording_session — UUID
пользовательского сеанса, сохраняемый через recovery/midnight split.
Положительный ответ проверяет UUID, checkpoint pending_stop и лишь затем
отправляет Stop. Старый диалог/уведомление не останавливают новый сеанс.
Уже подтверждённый Stop при SQLite retry не запрашивает согласие повторно.
HyperLog различает map/menu/notification, подтверждение и отмену.

## Цвет и отрисовка

TrackLayer.insert назначает цвет, если при создании он не задан. Палитра из
12 насыщенных оттенков имеет HSV saturation не ниже 80% и контраст к белому
не ниже 2:1; случайный выбор избегает непосредственного повтора последнего
цвета. Цвет сохраняется один раз, а не генерируется при открытии карты.
SharedTrackStore schema 2 однократно раскрашивает прежние SQL NULL цвета.
Используется перемешанный полный цикл 12 оттенков; значения сохраняются в одной
транзакции с версией базы. Поздний импорт старого проекта раскрашивается в
транзакции импорта. Ошибка откатывает всю операцию для повтора. Явно заданные
цвета, включая #5f789c, автоматически не меняются.
Изменение desktop-палитры отложено по указанию пользователя.

Каждый сегмент GeoJSON получает track_id, track_name, track_color и производный
track_core_color. Последний уменьшает каждый sRGB-канал исходного цвета до
27% с округлением (выбранное пользователем затемнение 73%); сохранённый цвет
в БД и цвет в диалоге выбора остаются исходными. Начальные и
конечные флажки остаются отключены. Общие saved/current sources имеют по одному
проходу свечения исходного оттенка (6.5 px, blur 3, opacity .83), белому выделению
(4 px, только выбранный ID) и тёмной сердцевине (1.4 px). В обычном состоянии
видимы два уровня; прежнее выделение не меняется. Число style layers постоянно при росте числа
треков. Данные берутся из прежней общей SQLite; смена GeoJSON/тайлов и протокола
отправки не входит в эту задачу. OpenGL и MapLibre 13.7.1 сохраняются.

Эти значения выбраны пользователем 25 октября в интерактивном сравнении;
масштаб образца ×1 и его фон не являются параметрами Android. Для этой
правки пользователь разрешил пропустить тестовые прогоны. Предыдущие native
результаты относятся к прежним параметрам, а не подтверждают новый вид.

## Порядок

Служебный слой «Мои треки» остаётся первым в списке. Native порядок данных:
обычные полигоны/линии/растры → треки → «Полевые линейные» → Point/MultiPoint →
временные инструменты → GPS. Для каждого точечного слоя вместе переносятся
тело, ореолы, изображения и подписи, с сохранением порядка слоёв в списке.
Определение идёт по VectorLayer geometry type и source identity; polygon-label
sources и произвольные SymbolLayer не считаются точечными слоями. Точки внутри
растровых серверных изображений отдельно поднять невозможно.

Один общий порядок восстанавливается после полной и lite-загрузки, hot/style
обновлений и перестановки слоёв. Уже правильный стек не перестраивается.

Для ordinary SQLite native route группа связывается с точным current alias,
полученным у style-scoped SqliteVectorLayerController. Одного logical path или
поиска по префиксу поколения недостаточно. Line labels сохраняют отдельный
известный logical source. Порядок самих групп берётся из canonical flattened
модели LayerGroup снизу вверх, а не из порядка вставки source cache: standalone
load/hot-add могут приходить в ином порядке. Это относится к Point/MultiPoint
и именованным field LineString/MultiLineString, но не к Point label anchors
полигонов. Переносит группы тот же cached `Style.getLayer(id)` wrapper, который
владеет controller hide/edit filter; `getLayers()` используется лишь для чтения
метаданных. Таким образом порядок не меняет скрытие/Undo и source ownership.

Отдельные style-props, source-update, data-reload и private SQLite refresh
завершаются восстановлением общего порядка. Full/lite делают это после batch.
Track-only snapshot refresh обновляет GeoJSON трека без пересоздания vector
providers, aliases и wrappers; сам по себе он не является order-repair hook.

## Проверки

`tools/verify-mobile-tests.ps1 -Scope Related -Area track-controls` проверяет
список/Save/Cancel, цвета в native source, реальные тапы, скрытие/возврат,
пересоздание экрана, совпадающие треки, подтверждение удаления, GPU пиксели и
Point/MultiPoint над линиями. Отдельная native регрессия провоцирует отказ
удаления активного сеанса и проверяет повтор без потери намерения. Русская
панель проверяется в двух темах, portrait/landscape, fontScale 1/1.3/2 и
viewport 320/280 dp. Related feature-editing проверяет прежний редактор.
Диалоги Rename/Color/Delete дополнительно проверяются в 24 профилях native
окна (72 настоящих открытия и нажатия Cancel), с реальной сменой ориентации
Activity и локальными font/density overrides; системные настройки телефона
не меняются.
После поворота тест ждёт стабилизации окна. После единственного физического
касания Cancel он ждёт фактического закрытия диалога и проверяет исходный трек.
Related track-followup добавляет Stop/Cancel/Back во всех ручных входах,
stale notification/dialog, split, 24 профиля Stop и native SQLite upgrade.
Разбор сегодняшнего журнала и фактические проверки:
[квитанция доработки](../reference/track-followup-2026-10-25.md).

Новая регрессия `Related -Area sqlite-priority` проходит production SQLite
reload с CustomVectorSource и пустым global feature cache: две field-line,
Point/Firefly, MultiPoint/rule icon, обычная линия и polygon-label negative
контроль, saved/current tracks. Она требует literal placed labels, полные SQL
геометрии/row hashes, все SDK pass ranges, background pixels и сохранение
bindings/filters при order repair и hide/Undo. Firefly body — Symbol sprite,
его Circle baseline намеренно исключает Firefly; body query учитывает реальный
sprite отдельно от label/icon roles. Первый native запуск29 октября выявил
реальный дефект relative order из reverse source-cache insertion; oracle не
ослаблялся. Первые81 JVM/20 Python PASS относятся к исходному варианту;
canonical traversal затем получил13 planner unit PASS; final83 JVM/10classes
PASS, 0fail/error/skip. Focused native case1/1 PASS на T40/API30
(`priority-related-t40-02`), затем весь native класс10 distinct методов PASS
(`sqlite-related-t40-03/result.json`). T40 logcat не поддержал UID collector `--uid`; это diagnostic gap,
не повод объявлять весь Related/Full зелёным. Corpus содержит прямых детей root:
nested groups и Activity recreation пока не проверены.

## Полевые линейные и единый выбор — 25 октября

Повышенный приоритет получают LineString/MultiLineString с именем «Полевые
линейные» или field_lines, без учёта регистра и крайних пробелов. Критерий
явный, без привязки к ID конкретного сервера: после переименования в другое
имя слой становится обычным. Вверх перемещаются тело, style children и подписи
из отдельного source_polygon_text. Точки сохраняют свой относительный порядок;
инструменты и GPS остаются выше. Проверка correct-stack не перестраивает
уже правильный native порядок. Данные объектов при этом не обходятся.

Related track-candidates: **4/4 native PASS** на API36 emulator — два трека
+ Point/Line/Polygon со всеми пятью вариантами выбора в обоих направлениях,
lone/hidden cases, прежние Color/Rename/Hide/Delete, 72 локальных профиля
длинного списка и native pixels/order после full/lite/reorder. Maplib unit
политики имени/геометрии и compilation consumers прошли. Это адресная
проверка; полный набор смартфона/планшета выполняется после фиксации кода.

## Завершение native проверки Stop dialog

В24 enlarged Stop-dialog profiles Cancel отправляется одним физическим жестом.
Непоглощающие observers считают DOWN/UP на настоящей кнопке; проверка ждёт
штатный OnDismiss, затем читает isShowing в main thread и сверяет запись.
Это подтверждает завершение асинхронного dismiss без повторения input.
При сбое сохраняются ширина/высота, density, тема, font scale и input witnesses.

Ui.tap берёт координаты из активного focused/unobscured accessibility window.
На поиск и повторное измерение после явного отказа Android по UID отведено
90 секунд. Повтор допустим только для события
DOWN, который Android не доставил ни одной кнопке. После принятого DOWN сбой
остаётся FAIL. Прежние UID guards и единственный принятый жест сохраняются.


### Поделиться выбранным треком

В нижней панели выбранного трека доступно «Поделиться». Действие передаёт один
shared track ID в тот же GPX exporter, которым пользуется список треков. Выбор
на карте не является FID векторного объекта, ID слоя или текущим сеансом записи.
Скрытый выбранный трек сохраняет действие; отправляется сохранённая история,
без остановки записи и без обещания дописать ещё не сохранённый хвост.

Непосредственно перед запуском проверяются текущие Activity, view, selected ID
и обычный режим карты. Список по-прежнему умеет выбирать несколько треков и
использует прежний вопрос об одном/отдельных GPX. XML-valid имя сохраняется в
GPX без потери Unicode, XML metacharacters и CR/LF/tab; path separators меняют
только basename отдельного файла. Обычные имена файлов и GPX segments/order
сохранены. Intent, FileProvider, MIME и read grant остаются у прежнего exporter.

Панель распределяет пять действий по `floor(available/48dp)` колонкам, от одной
до пяти, перед внешним fitting. Это ограничение горизонтального unscaled target,
а не обещание вписать весь map stack: очень узкий header title/Close и scaling
короткого окна требуют отдельной проверки. Адресные JVM проверки различают
actual binding, exporter и CPU-font widget layout; device/touch/OEM/receiver и
установленный APK не принимаются по этим моделям.

Неподтверждённые async/cache/snapshot границы: `AUDIT-TODO-MOBILE-TRACK-GPX-EXPORT-OWNERSHIP` в едином Root реестре.


Action rows disable text baseline alignment: wrapped labels stay inside measuredrowheight. Actualgeometry/acceptance: Actual acceptance is compositional: Binding8 andExporter10 all18PASS inearlierfirstgreen23 on637a; itsfourPaneloverlapfailures werekept. Diagnostic-only64ac changedfailuremessage/helper only, notfivepredicates/oracles/setup.31Octactualcohort10 hadCaption5PASS+Panel1PASS4FAIL andexit1, NOTwhole10PASS; observedRename/Visibilityrowoverflow3px. Oneproductionline disablesbaselinealignment onlyownedactionRows. FinalONLYsamePanel5/64ac on0069 PASS0fail/errors/skips, XML19.913s, Gradle0/BUILD1m17s,81.6374157sobserved,120unchangedinputs/all13ownedsettledabsent. Thus23distinctmethodsacceptedACROSS18+5batches; noonefinal23rerun, no18/Caption5rerun, noMIME2executionclaim. Финальная consumer source compile Belka: Gradle exit0, BUILD SUCCESSFUL in 1m 23s, 86.8108238s observed, 100 source-only tasks,120 inputs unchanged/all12 owned processes naturally stopped. Java/Kotlin source compilation; no APK/AAB/AAR/dex/NDK/install/publish or native Android/GPU/device acceptance. Receipt Q:\Codex\Scratch\lisa-ecosystem-depth-audit-20261029\evidence\resume-20261031-source-checkpoint\belka-resume-compile\final-result-source-stop.json SHA256 be7f54baa369662c2cd44a509c745fbc099f357a0df91c9a30a7d69a12008d1c.; CPUfont/JVM isnotnativeAndroid/device/OEM/wholewindow/GPU/recipientacceptance.
