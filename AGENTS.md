# AGENTS.md — Правила работы с репозиторием `lura`

Этот файл фиксирует обязательные правила разработки, тестирования, оформления интерфейса, ведения
`CHANGELOG.md` и публикации релизов для **Lura** (бывший `tvhistory`; `package` остаётся `com.nsof.tvhistory` для совместимости обновлений).

## 1. О проекте и стеке

- **О проекте:** быстрый и чистый лаунчер (главный экран) для Android TV / Google TV с полками «Продолжить просмотр» и «Избранное», поиском и блоком «Где смотреть» (`LAMPA`, `NUM`, `FreeZona`, `Кинопоиск`, `Okko`, `Plex`, `AniXart`), погодой, переключением HDMI-CEC входов и автообновлением из GitHub Releases.
- **Репозиторий:** https://github.com/korobcov/lura (публичный, лицензия MIT).
- **Единственная активная ветка:** `main` (ветка `launcher` объединена в `main` и удалена).
- **Стек:** чистый Java (классические Android Views / Canvas), **без Gradle** и тяжёлых сторонних UI-фреймворков.
- **Сборка:** `./build.sh` (`aapt2` + `javac` + `d8` + `zipalign` + `apksigner` → `out/app.apk`).
  - `VERSION_CODE` вычисляется из `VERSION_NAME` (`0.8.77` → `877`), чтобы локальные и CI-сборки совпадали по коду версии.
  - В CI (`.github/workflows/release.yml`) APK собирается и подписывается релизным ключом при пуше тега `v*`, текст релиза берётся из секции `## [X.Y.Z]` в `CHANGELOG.md`.

## 2. Карта ключевых файлов

| Файл | Назначение |
|---|---|
| `src/com/nsof/tvhistory/MainActivity.java` | Главный экран лаунчера: жизненный цикл, `ContentObserver`, `TvInputCallback`, маршрутизация D-pad и координация контроллеров |
| `src/com/nsof/tvhistory/HeaderBar.java` | Шапка главного экрана: часы, дата, погода на всю ширину и pill-кнопки (`Поиск`, `ТВ и входы`, `Настройки ТВ`, `Lura`) |
| `src/com/nsof/tvhistory/AppsShelfController.java` | Полка приложений: плитки, счётчик «История • Избранное», меню по долгому ОК и режим перемещения |
| `src/com/nsof/tvhistory/ShelfModel.java` | Загрузка данных полок из `ProgramStore`, сортировка, фильтрация по приложению и инвентарь полок |
| `src/com/nsof/tvhistory/ShelfRenderer.java` | Рендер полок контента, гидрация постеров/названий TMDB, фон полки приложений и диалог скрытия карточки |
| `src/com/nsof/tvhistory/ProgramStore.java` | Чтение системных провайдеров `watch_next_program` и `preview_program` и подсчёт записей |
| `src/com/nsof/tvhistory/Card.java` | Карточка фильма/сериала (`2:3`) или YouTube (`16:9`), прогресс-бар, рамка фокуса и скролл длинных названий через `Choreographer` |
| `src/com/nsof/tvhistory/Row.java` | Горизонтальный ряд с выравниванием по границам карточек, правым клиппингом и перехватом `DPAD_RIGHT` |
| `src/com/nsof/tvhistory/Panel.java` | Правая стеклянная панель деталей, полноэкранный фон TMDB и `Panel.glassColor(dim)` |
| `src/com/nsof/tvhistory/DetailActivity.java` | Полноэкранная страница фильма/сериала с прокручиваемым описанием, прогрессом и метаданными |
| `src/com/nsof/tvhistory/WhereToWatch.java` | Блок «Где смотреть» на странице фильма: кнопки, перенос строк и deep-link запросы (LAMPA, NUM, Кинопоиск, Okko, Plex, AniXart, FreeZona, поиск) |
| `src/com/nsof/tvhistory/SearchActivity.java` | Экран поиска: голосовой ввод, локальный и глобальный (TMDB) поиск и рендер результатов |
| `src/com/nsof/tvhistory/TvKeyboard.java` | Экранная клавиатура для ТВ (RU / EN / AR / символы) |
| `src/com/nsof/tvhistory/Plex.java`, `JustWatch.java`, `Kinopoisk.java`, `Anixart.java`, `FreeZona.java` | Интеграции блока «Где смотреть»: Plex (OAuth PIN + поиск по серверам), Okko/сверка через JustWatch, Кинопоиск, AniXart для аниме, FreeZona |
| `src/com/nsof/tvhistory/AppsActivity.java` | Отцентрованная сетка «Все приложения» (6 колонок, отступы 48 dp) |
| `src/com/nsof/tvhistory/TvInputsActivity.java` | Модальное окно «Входы и сигналы ТВ» с поддержкой HDMI-CEC и запуском системного ТВ-плеера |
| `src/com/nsof/tvhistory/SettingsActivity.java` | Выезжающая справа панель настроек: навигация по уровням, фабрики строк и диалогов |
| `src/com/nsof/tvhistory/SettingsSections.java` | Сборка 5 разделов настроек (Главный экран, Поиск, Приложения и полки, Метаданные и сеть, Система) и хелперы индексов |
| `src/com/nsof/tvhistory/SettingsLists.java` | Подэкраны списков: приложения на полке, порядок приложений, поля погоды, приложения в поиске |
| `src/com/nsof/tvhistory/SettingsDialogs.java`, `HomeChooser.java` | Модальные диалоги настроек (ввод, прокси, подтверждение, Plex PIN) и выбор главного экрана ТВ |
| `src/com/nsof/tvhistory/Weather.java` | Фасад и дисковый кеш (`weather_v6.txt`) погоды в шапке |
| `src/com/nsof/tvhistory/WeatherData.java`, `WeatherGeo.java`, `WeatherProviders.java`, `WeatherFormat.java` | Модель/JSON v2, IP-геолокация и геокодинг, провайдеры (Яндекс, Yr.no, Open-Meteo, wttr.in), форматирование с «без осадков» |
| `src/com/nsof/tvhistory/Tmdb.java`, `Omdb.java`, `Proxy.java`, `RatingLine.java` | Метаданные TMDB, рейтинги IMDb / Rotten Tomatoes / Metacritic через OMDb, работа через прокси |
| `src/com/nsof/tvhistory/Http.java`, `Io.java` | Общие HTTP-запросы и пулы фоновых/UI-потоков |
| `src/com/nsof/tvhistory/ImageLoader.java`, `DiskCache.java`, `PosterStore.java` | Загрузка изображений (память → `files/cache/img` → сеть), скругление на воркере, кеш метаданных (`files/cache/meta`) |
| `src/com/nsof/tvhistory/Prefs.java`, `HideStore.java`, `AppList.java`, `Youtube.java` | Настройки, скрытые элементы, список и порядок приложений, определение YouTube |
| `src/com/nsof/tvhistory/T.java`, `Ui.java`, `Wallpaper.java`, `Screensaver.java` | Локализация (RU / EN / AR + RTL), темы/`Ui.dp`/`Ui.round`/`Ui.roundStroke`, обои и заставка |
| `src/com/nsof/tvhistory/Updater.java`, `UpdateUi.java`, `ApkProvider.java` | Автообновление из GitHub Releases с прокручиваемым списком изменений и установкой через `ContentProvider` |
| `build.sh`, `.github/workflows/release.yml` | Скрипт сборки без Gradle и GitHub Actions релиз |

## 3. Скилы проекта

Перед изменением интерфейса, логики фокуса или тестированием на телевизоре обязательно читай соответствующий скил в `.agents/skills/`:

| Скил | Когда читать |
|---|---|
| [lura-launcher-ui](.agents/skills/lura-launcher-ui/SKILL.md) | Дизайн, геометрия, стеклянный стиль, полки, поиск, «Где смотреть», погода, входы HDMI-CEC, `DetailActivity`, `UpdateUi`, настройки |
| [android-tv-ui](.agents/skills/android-tv-ui/SKILL.md) | Общие правила 10-foot UI: фокус и D-pad, края рядов, пропорции, палитра, локализация, производительность |
| [android-tv-tester](.agents/skills/android-tv-tester/SKILL.md) | Сборка, установка по `adb`, скриншоты, проверка перезагрузки, скролла и HDMI-CEC на телевизоре |

При изменении интерфейса, навигации, настроек, интеграций или инвариантов тестирования обновляй
соответствующий скил в `.agents/skills/` **в том же коммите** (и синхронизируй локальную копию в
`~/.gemini/config/plugins/dsh-migrated/skills/`).

## 4. Правила разработки, тестирования и деплоя

- **Тестовое устройство:** тестировать и ставить сборки **только** на телевизор в спальне (`192.168.1.50:5555`, Mi TV, Android 9). ТВ-приставки (Mi Box и др.) не трогать и не обновлять.
- **Скриншоты с ТВ:** снимать **только** через файл:
  `adb shell screencap -p /sdcard/x.png` + `adb pull` (никогда `exec-out screencap` — он отдаёт битые байты).
- **Скриншоты в документации:** всякий раз, когда меняется интерфейс, обновлять скриншоты в `docs/screenshots/` и коммитить их в том же коммите.
- **README и языки:** основной — `README.md` (RU), плюс `README.en.md` (EN) и `README.ar.md` (AR); скриншоты в каждом README на его языке (`*-en.png`, `*-ar.png`). В тексте README **не писать номер версии вручную** — использовать бейдж `img.shields.io/github/v/release/...`, ссылку на Releases и `vX.Y.Z` в примерах команд.
- **Локализация интерфейса:** русский / английский / арабский (RTL), по умолчанию — язык системы. Новые строки добавлять в `T.java` и вызывать через `T.of(...)`.
- **Секреты и ключи:** никогда не коммитить API-ключи (`tmdb.key`, OMDb, Яндекс Погода и т. п.) — репозиторий публичный.

## 5. Правила Git, `CHANGELOG.md` и релизов

- **`CHANGELOG.md`:** вести человеческим языком (что изменилось для зрителя, без лишних внутренностей) и обновлять **в том же коммите**, что и правку приложения.
- **Релизы и теги — только по прямой просьбе пользователя** («релизь» / «зарелизь»).
  - Обычные правки: коммит и пуш в `main` **без тега**, **без релиза** и без обязательного поднятия `VERSION_NAME` в `build.sh` (иначе на все устройства прилетает автообновление на каждый коммит).
  - При релизе: поднять `VERSION_NAME` в `build.sh`, закоммитить, создать тег `vX.Y.Z`, запушить `main` и тег. GitHub Actions сам соберёт и опубликует подписанный APK; **вручную релизный APK на ТВ не ставить**, обновление должно прилететь внутри приложения.
- **Публикация на 4PDA:** при выкладывании новой версии в тему на 4PDA (`https://4pda.to/forum/index.php?showtopic=1132106`) обязательно обновлять историю изменений (блок «Изменения» в шапке и список изменений для пользователей).
- **Версионирование (`major.minor.patch`):** мелкая правка поднимает третью цифру, новая возможность — вторую, крупная переработка — первую.

## 6. Ключевые технические инварианты

Не ломай следующие исправленные поведения при будущих правках:

- **Холодный старт и перезагрузка (`MainActivity`):**
  - При холодном старте `selectedPkg` сразу выбирается на первую плитку приложения (`firstAppPkg`), чтобы сразу отображались счётчик, «Продолжить просмотр» и «Избранное» (а не общая нефильтрованная полка).
  - `onWindowFocusChanged()` страхует стартовый фокус на первой плитке приложения, если он попал в шапку; `suppressAppSelect` сбрасывается в `try/finally`.
  - Кнопка «ТВ и входы» проверяет `FEATURE_LIVE_TV`, `TvInputManager`, обработчик `TvContract.Channels.CONTENT_URI` и подписана на `TvInputCallback`.
  - `ContentObserver` на `watch_next_program` и `preview_program` обновляет полки с задержкой 800 мс после загрузки провайдера (только когда экран активен и не открыто меню/перемещение).
- **Прокрутка, края и фокус (`Row`, `MainActivity`, `DetailActivity`, `UpdateUi`):**
  - В `Row.align()` и `centerAppTile()` при отсутствии кратного шагу значения в `[lo, hi]` прижимать `target = hi` (не откатывать `target -= step`), чтобы последняя плитка «Все приложения» не обрезалась.
  - `KEYCODE_DPAD_RIGHT` на последнем элементе ряда поглощается в `Row.dispatchKeyEvent()`.
  - `KEYCODE_DPAD_DOWN` на самом нижней фокусируемой карточке в `root` поглощается в `MainActivity.dispatchKeyEvent()`, чтобы `ScrollView` не уезжал в пустой нижний отступ.
  - У предков прокручиваемых `ScrollView` (`DetailActivity`, `UpdateUi`) **нельзя** ставить `clipChildren=false`; на самом `ScrollView` — `clipChildren=true` и `clipToPadding=true`.
- **HDMI-CEC входы (`TvInputsActivity`):**
  - `deduplicate()` сохраняет дочерние CEC-входы (`getParentId() != null`) вместо пустых физических портов и показывает имя устройства главным заголовком, а `HDMI N • статус` — строкой ниже.
  - Переключение на HDMI/AV-входы идёт через системный ТВ-плеер (`Intent.ACTION_VIEW` с `TvContract.buildChannelUriForPassthroughInput(input.getId())`), а встроенный `TvView` остаётся только fallback-вариантом.
- **Погода (`Weather`):**
  - Если осадков нет, явно отображается `без осадков` (`T.of("без осадков")`).
  - При изменении формата строки погоды обновлять имя файла кеша (`weather_vN.txt`).
- **Кеш (`DiskCache`):**
  - Картинки хранятся в `<filesDir>/cache/img`, метаданные — в `<filesDir>/cache/meta` (не в `getCacheDir()`).
- **Производительность и визуал:**
  - Никакой сети, диска и разбора JSON в главном потоке.
  - Скругление углов постеров — маской в битмапе на воркере (не `clipToOutline`).
  - Без `scale`-анимации на кнопках шапки, карточках входов и в диалогах.
