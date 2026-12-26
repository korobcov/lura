package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.widget.Toast;

/** Builds the 5 top-level settings sections and their index/summary helpers. */
final class SettingsSections {

    private static final String LANG_RU = "Русский";
    private static final String LANG_EN = "English";
    private static final String LANG_AR = "العربية";

    interface Host {
        Activity activity();
        Prefs prefs();
        void group(String text);
        void row(String label, String value, Runnable action);
        void drillRow(String label, String value, Runnable action);
        void switchRow(String label, boolean value, SettingsActivity.Setter setter);
        void choice(String label, String[] options, int current, SettingsActivity.Picker picker);
        void openLevel(int nextLevel);
        void rebuildWithFocus(String focusLabel);
        void pickWallpaper();
        void askPlexLogin();
        void askProxy(boolean images);
        void askKey(String heading, String hintText, String current, String placeholder,
                    SettingsActivity.KeySaver saver, String focusLabel);
        void checkKey();
        void askClearCache();
        void askClearMetaCache();
        String homeStatus();
        void openHomeChooser();
    }

    private final Host host;

    SettingsSections(Host host) {
        this.host = host;
    }

    void build(int section) {
        switch (section) {
            case 0: buildHome(); break;
            case 1: buildSearch(); break;
            case 2: buildApps(); break;
            case 3: buildMeta(); break;
            default: buildSystem(); break;
        }
    }

    private void buildHome() {
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();

        host.group(T.of("Фон"));
        host.choice(T.of("Фон экрана"),
                new String[]{
                        T.of("Фото дня (Bing)"), T.of("Кадры из кино"),
                        T.of("Природа"), T.of("Космос"),
                        T.of("Ночной город"), T.of("Горы"),
                        T.of("Океан"), T.of("Минимализм"),
                        T.of("Своя картинка"), T.of("Нет (тёмный)")
                },
                defaultBgThemeIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        if (i == 8) {
                            host.pickWallpaper();
                            return;
                        }
                        String[] keys = {
                                Prefs.BG_BING, Prefs.BG_CINEMA,
                                Prefs.BG_NATURE, Prefs.BG_SPACE,
                                Prefs.BG_CITY, Prefs.BG_MOUNTAINS,
                                Prefs.BG_OCEAN, Prefs.BG_MINIMAL,
                                Prefs.BG_BING, Prefs.BG_NONE
                        };
                        Wallpaper.clear(act);
                        prefs.defaultBgTheme(keys[Math.max(0, Math.min(i, keys.length - 1))]);
                        prefs.defaultBgForceRefresh(true);
                    }
                });
        if (!Wallpaper.has(act) && !Prefs.BG_NONE.equals(prefs.defaultBgTheme())) {
            host.row(T.of("Обновить фон"), T.of("новая картинка"), new Runnable() {
                @Override public void run() {
                    Toast.makeText(act, T.of("Загрузка…"), Toast.LENGTH_SHORT).show();
                    Io.net(new Runnable() {
                        @Override public void run() {
                            final boolean ok = Wallpaper.refreshOnlineSync(act);
                            act.runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    if (ok) prefs.bumpWallpaperVersion();
                                    Toast.makeText(act,
                                            ok ? T.of("Фон обновлён") : T.of("Не удалось загрузить фон"),
                                            Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    });
                }
            });
        }
        String appRowMode = prefs.appRowBackdropMode();
        int appRowIdx = Prefs.APP_ROW_BG_FIRST.equals(appRowMode) ? 1
                : Prefs.APP_ROW_BG_RANDOM.equals(appRowMode) ? 2 : 0;
        host.choice(T.of("Фон полки приложений"),
                new String[]{
                        T.of("Стандартный фон"),
                        T.of("Кадр первого фильма"),
                        T.of("Случайный кадр приложения")
                },
                appRowIdx, new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        String mode = i == 1 ? Prefs.APP_ROW_BG_FIRST
                                : i == 2 ? Prefs.APP_ROW_BG_RANDOM
                                : Prefs.APP_ROW_BG_DEFAULT;
                        prefs.appRowBackdropMode(mode);
                    }
                });
        host.switchRow(T.of("Фоновый кадр фильма"), prefs.showBackdrop(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showBackdrop(v); }
        });
        host.choice(T.of("Затемнение фона"),
                new String[]{T.of("Слабое"), T.of("Среднее"), T.of("Сильное")},
                dimIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.backdropDim(i == 0 ? Prefs.DIM_LOW
                                : i == 2 ? Prefs.DIM_HIGH : Prefs.DIM_MEDIUM);
                    }
                });

        host.group(T.of("Шапка и погода"));
        host.switchRow(T.of("Погода в шапке"), prefs.showWeather(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showWeather(v); }
        });
        host.drillRow(T.of("Поля погоды"), SettingsLists.weatherFieldsSummary(prefs), new Runnable() {
            @Override public void run() { host.openLevel(6); }
        });
        host.row(T.of("Город"), citySummary(),
                new Runnable() {
                    @Override public void run() {
                        host.askKey(T.of("Город для погоды"), T.of("Пусто — определяется по сети"),
                                prefs.geoManual() ? prefs.geoCity() : "", T.of("Москва"),
                                new SettingsActivity.KeySaver() {
                                    @Override public void save(final String city) {
                                        Io.net(new Runnable() {
                                            @Override public void run() {
                                                final boolean ok = Weather.setCity(act, city);
                                                act.runOnUiThread(new Runnable() {
                                                    @Override public void run() {
                                                        Toast.makeText(act,
                                                                ok ? T.of("Город сохранён")
                                                                        : T.of("Город не найден"),
                                                                Toast.LENGTH_SHORT).show();
                                                        host.rebuildWithFocus(T.of("Город"));
                                                    }
                                                });
                                            }
                                        });
                                    }
                                }, T.of("Город"));
                    }
                });
        host.choice(T.of("Источник погоды"),
                new String[]{T.of("Авто"), T.of("Яндекс Погода"),
                        "Yr.no (MET Norway)", "Open-Meteo", "wttr.in"},
                weatherProviderIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        String[] codes = {Prefs.WEATHER_AUTO, Prefs.WEATHER_YANDEX,
                                Prefs.WEATHER_MET_NO, Prefs.WEATHER_OPEN_METEO, Prefs.WEATHER_WTTR};
                        prefs.weatherProvider(codes[Math.max(0, Math.min(i, codes.length - 1))]);
                        Weather.invalidate(act);
                    }
                });
        if (Prefs.WEATHER_YANDEX.equals(prefs.weatherProvider())
                || Prefs.WEATHER_AUTO.equals(prefs.weatherProvider())) {
            host.row(T.of("Ключ Яндекс Погоды"),
                    prefs.yandexWeatherKey().isEmpty() ? T.of("не задан") : T.of("задан"),
                    new Runnable() {
                        @Override public void run() {
                            host.askKey(T.of("Ключ API Яндекс Погоды"),
                                    T.of("Для точной погоды в РФ (X-Yandex-Weather-Key). Без ключа работает Yr.no / Open-Meteo"),
                                    prefs.yandexWeatherKey(),
                                    "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx",
                                    new SettingsActivity.KeySaver() {
                                        @Override public void save(String key) {
                                            prefs.yandexWeatherKey(key);
                                            Weather.invalidate(act);
                                        }
                                    }, T.of("Ключ Яндекс Погоды"));
                        }
                    });
        }
        host.choice(T.of("Кнопка «ТВ и входы»"),
                new String[]{T.of("Авто"), T.of("Всегда"), T.of("Скрыть")},
                tvInputsIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.tvInputsMode(i == 1 ? Prefs.TV_INPUTS_SHOW
                                : i == 2 ? Prefs.TV_INPUTS_HIDE : Prefs.TV_INPUTS_AUTO);
                    }
                });

        host.group(T.of("Интерфейс"));
        host.choice(T.of("Язык интерфейса"),
                new String[]{T.of("Как в системе"), LANG_RU, LANG_EN, LANG_AR},
                uiLangIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.uiLang(i == 1 ? Prefs.LANG_RU
                                : i == 2 ? Prefs.LANG_EN
                                : i == 3 ? Prefs.LANG_AR : Prefs.LANG_SYSTEM);
                        T.init(prefs);
                        Weather.invalidate(act);
                    }
                });
        host.choice(T.of("Цветовая схема"), Ui.names(), Ui.indexOf(prefs.theme()),
                new SettingsActivity.Picker() {
                    @Override public void pick(int i) { prefs.theme(Ui.THEMES[i].id); }
                });
        host.choice(T.of("Размер постеров"),
                new String[]{T.of("Маленькие"), T.of("Средние"), T.of("Большие")},
                sizeIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.posterSize(i == 0 ? Prefs.SMALL : i == 2 ? Prefs.LARGE : Prefs.MEDIUM);
                    }
                });
        host.switchRow(T.of("Панель описания справа"), prefs.showDetailsPanel(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showDetailsPanel(v); }
        });
        host.switchRow(T.of("Жанры в панели описания"), prefs.showPanelGenres(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showPanelGenres(v); }
        });
        host.switchRow(T.of("Жанры на странице фильма"), prefs.showDetailGenres(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showDetailGenres(v); }
        });
        host.switchRow(T.of("Сезон и серия на карточке"), prefs.showEpisode(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showEpisode(v); }
        });
    }

    private void buildSearch() {
        final Prefs prefs = host.prefs();
        host.switchRow(T.of("Кнопка «Поиск» в шапке"), prefs.showSearch(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showSearch(v); }
        });
        host.choice(T.of("Область поиска"),
                new String[]{
                        T.of("Только локальный"), T.of("Локальный + глобальный"),
                        T.of("Только глобальный")
                },
                scopeIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.searchScope(i == 0 ? Prefs.SCOPE_LOCAL
                                : i == 2 ? Prefs.SCOPE_GLOBAL : Prefs.SCOPE_BOTH);
                    }
                });
        host.choice(T.of("Фон поиска"),
                new String[]{T.of("Тёмный"), T.of("Как на главном")},
                searchBgIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.searchBackground(i == 0 ? Prefs.SEARCH_BG_BLACK : Prefs.SEARCH_BG_WALLPAPER);
                    }
                });
        host.switchRow(T.of("Добавлять год в поиск"), prefs.searchYear(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.searchYear(v); }
        });
        final String plex = prefs.plexToken();
        host.row(T.of("Plex"),
                plex == null || plex.trim().isEmpty() ? T.of("не подключён") : T.of("подключён"),
                new Runnable() {
                    @Override public void run() { host.askPlexLogin(); }
                });
        host.drillRow(T.of("Приложения в поиске"), null, new Runnable() {
            @Override public void run() { host.openLevel(8); }
        });
    }

    private void buildApps() {
        final Prefs prefs = host.prefs();
        host.group(T.of("Полка приложений"));
        host.choice(T.of("Сортировка приложений"),
                new String[]{
                        T.of("По имени"),
                        T.of("По частоте запуска"),
                        T.of("Вручную")
                },
                appSortIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.appSort(i == 1 ? Prefs.SORT_COUNT
                                : i == 2 ? Prefs.SORT_MANUAL : Prefs.SORT_NAME);
                    }
                });
        host.drillRow(T.of("Порядок приложений"), null, new Runnable() {
            @Override public void run() { host.openLevel(5); }
        });
        host.drillRow(T.of("Приложения на полке"), null, new Runnable() {
            @Override public void run() { host.openLevel(4); }
        });

        host.group(T.of("Полки контента"));
        host.switchRow(T.of("«Продолжить просмотр»"), prefs.showContinue(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showContinue(v); }
        });
        host.switchRow(T.of("«Избранное»"), prefs.showFavourites(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showFavourites(v); }
        });
        host.choice(T.of("Сначала показывать"),
                new String[]{T.of("Продолжить просмотр"), T.of("Избранное")},
                prefs.continueFirst() ? 0 : 1, new SettingsActivity.Picker() {
                    @Override public void pick(int i) { prefs.continueFirst(i == 0); }
                });
        host.choice(T.of("Сортировка карточек"),
                new String[]{T.of("По свежести"), T.of("По названию")},
                Prefs.SORT_NAME.equals(prefs.itemSort()) ? 1 : 0, new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.itemSort(i == 1 ? Prefs.SORT_NAME : Prefs.SORT_RECENT);
                    }
                });
        host.switchRow(T.of("Прятать рекламу Кинопоиска"), prefs.hideKinopoiskAds(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.hideKinopoiskAds(v); }
        });
    }

    private void buildMeta() {
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();

        host.group(T.of("TMDB и прокси"));
        host.choice(T.of("Язык данных TMDB"),
                new String[]{T.of("Как в системе"), LANG_RU, LANG_EN, LANG_AR},
                langIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.langSetting(i == 1 ? Prefs.LANG_RU
                                : i == 2 ? Prefs.LANG_EN
                                : i == 3 ? Prefs.LANG_AR : Prefs.LANG_SYSTEM);
                    }
                });
        host.choice(T.of("Прокси TMDB"),
                new String[]{T.of("Автоматически"), T.of("Только через прокси"), T.of("Выключено")},
                proxyIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.tmdbProxy(i == 1 ? Proxy.MODE_ON
                                : i == 2 ? Proxy.MODE_OFF : Proxy.MODE_AUTO);
                    }
                });
        host.row(T.of("Источник данных"),
                sourceName(Proxy.currentApi(prefs) != null && !Proxy.currentApi(prefs).isEmpty()
                        ? Proxy.currentApi(prefs) : prefs.goodApiBase()), null);
        host.row(T.of("Ключ TMDB"), prefs.hasOwnKey() ? T.of("свой") : T.of("встроенный"), new Runnable() {
            @Override public void run() {
                host.askKey("Ключ TMDB API", "Пусто — используется встроенный из сборки",
                        prefs.hasOwnKey() ? prefs.sp.getString("tmdb_key", "") : "",
                        "0123456789abcdef0123456789abcdef",
                        new SettingsActivity.KeySaver() {
                            @Override public void save(String key) { prefs.tmdbKey(key); }
                        }, "Ключ TMDB");
            }
        });
        host.row(T.of("Ключ OMDb"), prefs.omdbKey().isEmpty() ? T.of("нет") : T.of("свой"),
                new Runnable() {
                    @Override public void run() {
                        host.askKey("Ключ OMDb API", "Пусто — рейтинги IMDb и Rotten Tomatoes не показываются",
                                prefs.omdbKey(), "0123456789abcdef0123456789abcdef",
                                new SettingsActivity.KeySaver() {
                                    @Override public void save(String key) { prefs.omdbKey(key); }
                                }, "Ключ OMDb");
                    }
                });
        if (prefs.hasOwnKey()) {
            host.row(T.of("Проверить ключ"), T.of("запрос"), new Runnable() {
                @Override public void run() { host.checkKey(); }
            });
        }
        host.row(T.of("Свой прокси API"),
                prefs.tmdbApiProxy().isEmpty() ? T.of("не задан") : prefs.tmdbApiProxy(),
                new Runnable() {
                    @Override public void run() { host.askProxy(false); }
                });
        host.row(T.of("Свой прокси картинок"),
                prefs.tmdbImageProxy().isEmpty() ? T.of("не задан") : prefs.tmdbImageProxy(),
                new Runnable() {
                    @Override public void run() { host.askProxy(true); }
                });

        host.group(T.of("Рейтинги"));
        host.switchRow("TMDB", prefs.showTmdb(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showTmdb(v); }
        });
        host.switchRow("IMDb", prefs.showImdb(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showImdb(v); }
        });
        host.switchRow("Rotten Tomatoes", prefs.showRt(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showRt(v); }
        });
        host.switchRow("Metacritic", prefs.showMeta(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.showMeta(v); }
        });

        host.group(T.of("Кеш"));
        host.choice(T.of("Описания обновлять"),
                new String[]{T.of("7 дней"), T.of("14 дней"), T.of("30 дней"), T.of("Никогда")},
                ttlIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        prefs.metaTtlDays(i == 0 ? 7 : i == 1 ? 14 : i == 2 ? 30 : 0);
                    }
                });
        host.row(T.of("Кеш картинок"),
                T.cacheSizeBytes(DiskCache.imagesBytes(act), prefs.imageCacheMb()),
                new Runnable() {
                    @Override public void run() { host.askClearCache(); }
                });
        host.choice(T.of("Лимит кеша картинок"),
                new String[]{"128 " + T.of("МБ"), "256 " + T.of("МБ"),
                        "512 " + T.of("МБ"), "1024 " + T.of("МБ")},
                cacheLimitIndex(), new SettingsActivity.Picker() {
                    @Override public void pick(int i) {
                        int[] limits = {128, 256, 512, 1024};
                        prefs.imageCacheMb(limits[Math.max(0, Math.min(i, limits.length - 1))]);
                    }
                });
        host.row(T.of("Кеш описаний"),
                T.metaCacheSize(DiskCache.metaBytes(act), DiskCache.metaCount(act)),
                new Runnable() {
                    @Override public void run() { host.askClearMetaCache(); }
                });
    }

    private void buildSystem() {
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();

        host.row(T.of("Сделать главным экраном"), host.homeStatus(), new Runnable() {
            @Override public void run() { host.openHomeChooser(); }
        });
        host.row(T.of("Проверить обновления"), null, new Runnable() {
            @Override public void run() {
                Updater.check(act, new Updater.Callback() {
                    @Override public void onResult(final Updater.Release release, final String notes) {
                        if (release == null) {
                            Toast.makeText(act, T.of("У вас последняя версия"),
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            UpdateUi.offer(act, release, notes);
                        }
                    }
                });
            }
        });
        host.switchRow(T.of("Проверять при запуске"), prefs.checkUpdates(), new SettingsActivity.Setter() {
            @Override public void set(boolean v) { prefs.checkUpdates(v); }
        });

        host.group(T.of("О приложении"));
        host.row(T.of("Версия"), versionName(), null);
        host.row(T.of("Продолжить просмотр"), countRows(ProgramStore.WATCH_NEXT)
                + " " + T.of("записей"), null);
        host.row(T.of("Избранное"), countRows(ProgramStore.PREVIEW)
                + " " + T.of("записей"), null);
        host.row(T.of("GitHub"), "github.com/korobcov/lura", new Runnable() {
            @Override public void run() {
                try {
                    act.startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/korobcov/lura")));
                } catch (Exception e) {
                    Log.w("TVHISTORY", "open github url failed", e);
                }
            }
        });
    }

    private int cacheLimitIndex() {
        int mb = host.prefs().imageCacheMb();
        return mb <= 128 ? 0 : mb <= 256 ? 1 : mb <= 512 ? 2 : 3;
    }

    private int countRows(String uri) {
        return ProgramStore.countRows(host.activity(), uri);
    }

    private String versionName() {
        Activity act = host.activity();
        try {
            return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private String citySummary() {
        Prefs prefs = host.prefs();
        String city = prefs.geoCity();
        if (prefs.geoManual() && !city.isEmpty()) return city;
        return city.isEmpty() ? T.of("по сети") : T.of("по сети") + " (" + city + ")";
    }

    private int weatherProviderIndex() {
        String p = host.prefs().weatherProvider();
        if (Prefs.WEATHER_YANDEX.equals(p)) return 1;
        if (Prefs.WEATHER_MET_NO.equals(p)) return 2;
        if (Prefs.WEATHER_OPEN_METEO.equals(p)) return 3;
        if (Prefs.WEATHER_WTTR.equals(p)) return 4;
        return 0;
    }

    private int dimIndex() {
        String v = host.prefs().backdropDim();
        return Prefs.DIM_LOW.equals(v) ? 0 : Prefs.DIM_HIGH.equals(v) ? 2 : 1;
    }

    private int appSortIndex() {
        String s = host.prefs().appSort();
        if (Prefs.SORT_COUNT.equals(s)) return 1;
        if (Prefs.SORT_MANUAL.equals(s)) return 2;
        return 0;
    }

    private int scopeIndex() {
        String v = host.prefs().searchScope();
        return Prefs.SCOPE_LOCAL.equals(v) ? 0 : Prefs.SCOPE_GLOBAL.equals(v) ? 2 : 1;
    }

    private int searchBgIndex() {
        return Prefs.SEARCH_BG_WALLPAPER.equals(host.prefs().searchBackground()) ? 1 : 0;
    }

    private int defaultBgThemeIndex() {
        if (Wallpaper.has(host.activity())) return 8;
        String v = host.prefs().defaultBgTheme();
        if (Prefs.BG_CINEMA.equals(v)) return 1;
        if (Prefs.BG_NATURE.equals(v)) return 2;
        if (Prefs.BG_SPACE.equals(v)) return 3;
        if (Prefs.BG_CITY.equals(v)) return 4;
        if (Prefs.BG_MOUNTAINS.equals(v)) return 5;
        if (Prefs.BG_OCEAN.equals(v)) return 6;
        if (Prefs.BG_MINIMAL.equals(v)) return 7;
        if (Prefs.BG_NONE.equals(v)) return 9;
        return 0;
    }

    private int tvInputsIndex() {
        String v = host.prefs().tvInputsMode();
        return Prefs.TV_INPUTS_SHOW.equals(v) ? 1 : Prefs.TV_INPUTS_HIDE.equals(v) ? 2 : 0;
    }

    private int sizeIndex() {
        String v = host.prefs().posterSize();
        return Prefs.SMALL.equals(v) ? 0 : Prefs.LARGE.equals(v) ? 2 : 1;
    }

    private String sourceName(String base) {
        if (base == null || base.isEmpty()) base = "https://api.themoviedb.org/3";
        try {
            return Uri.parse(base).getHost();
        } catch (Exception e) {
            return base;
        }
    }

    private int proxyIndex() {
        String mode = host.prefs().tmdbProxy();
        return Proxy.MODE_ON.equals(mode) ? 1 : Proxy.MODE_OFF.equals(mode) ? 2 : 0;
    }

    private int uiLangIndex() {
        String v = host.prefs().uiLang();
        return Prefs.LANG_RU.equals(v) ? 1
                : Prefs.LANG_EN.equals(v) ? 2
                : Prefs.LANG_AR.equals(v) ? 3 : 0;
    }

    private int langIndex() {
        String v = host.prefs().langSetting();
        return Prefs.LANG_RU.equals(v) ? 1
                : Prefs.LANG_EN.equals(v) ? 2
                : Prefs.LANG_AR.equals(v) ? 3 : 0;
    }

    private int ttlIndex() {
        int d = host.prefs().metaTtlDays();
        return d == 7 ? 0 : d == 14 ? 1 : d == 30 ? 2 : 3;
    }
}
