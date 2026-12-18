package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Launcher settings in a unified frosted-glass drawer on the right.
 * Top level lists the 6 launcher sections with short summaries; each drills into uniform rows,
 * and Back steps up one level at a time.
 */
public class SettingsActivity extends Activity {

    private static final int PANEL_DP = 396;
    private static final int REQ_WALLPAPER = 41;

    private static final String LANG_RU = "Русский";
    private static final String LANG_EN = "English";
    private static final String LANG_AR = "العربية";

    private Prefs prefs;
    private LinearLayout rows;
    private ScrollView scroller;
    private TextView title;
    private View panel;

    /** 0 = sections, 1 = section rows, 2 = option picker, 4 = app visibility, 5 = app order. */
    private int level;
    private int section;
    private String focusRow;
    private int focusSectionItem = -1;
    private View firstRow;

    private String choiceLabel;
    private String[] choiceOptions;
    private int choiceCurrent;
    private Picker choicePicker;
    private final List<View> optionViews = new ArrayList<>();

    private String appMovingPkg;
    private final Map<String, View> appOrderRows = new HashMap<>();
    private final Map<String, View> appOrderMarks = new HashMap<>();
    private LinearLayout appOrderBox;

    private final Map<String, View> rowViews = new HashMap<>();

    private String[] sections() {
        return new String[]{
                T.of("Главный экран"),
                T.of("Приложения и полки"),
                T.of("Пульт"),
                T.of("Метаданные и сеть"),
                T.of("Скрытое"),
                T.of("Система")
        };
    }

    private String[] sectionSubtitles() {
        return new String[]{
                T.of("Фон, шапка, тема, постеры"),
                T.of("Порядок приложений, история, избранное"),
                T.of("Нажатие ОК и быстрые действия"),
                T.of("TMDB, рейтинги, прокси, кеш"),
                T.of("Убранные фильмы и сериалы"),
                T.of("Главный экран ТВ, обновления, о приложении")
        };
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(0xF2161A22);
        GradientDrawable edgeLine = new GradientDrawable();
        edgeLine.setColor(0x26FFFFFF);
        LayerDrawable panelDrawable = new LayerDrawable(new Drawable[]{panelBg, edgeLine});
        panelDrawable.setLayerGravity(1, Gravity.START);
        panelDrawable.setLayerWidth(1, dp(1));
        box.setBackground(panelDrawable);
        box.setElevation(dp(16));
        box.setPadding(0, dp(26), 0, 0);

        title = new TextView(this);
        title.setText(T.of("Настройки"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setTextColor(0xFFF2F2F5);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(28), 0, dp(28), dp(14));
        box.addView(title);

        View titleDivider = new View(this);
        titleDivider.setBackgroundColor(0x1FFFFFFF);
        box.addView(titleDivider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(0, dp(6), 0, dp(36));
        scroller = new ScrollView(this);
        scroller.setFocusable(false);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(rows, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        box.addView(scroller, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        panel = box;

        android.widget.FrameLayout host = new android.widget.FrameLayout(this);
        host.setBackgroundColor(0x66000000);
        host.setFocusable(false);
        host.addView(box, new android.widget.FrameLayout.LayoutParams(
                dp(PANEL_DP), android.widget.FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END));
        setContentView(host);

        android.view.Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT);
        }
        box.setTranslationX(dp(PANEL_DP));
        box.post(new Runnable() {
            @Override public void run() {
                box.setTranslationX(dp(PANEL_DP));
                box.animate().translationX(0f).setDuration(220).start();
            }
        });
        rebuild();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (level == 5 && appMovingPkg != null && e.getAction() == KeyEvent.ACTION_DOWN) {
            int code = e.getKeyCode();
            if (code == KeyEvent.KEYCODE_DPAD_UP) {
                moveAppOrderRow(appMovingPkg, -1);
                return true;
            }
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                moveAppOrderRow(appMovingPkg, 1);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private void pickWallpaper() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_WALLPAPER);
        } catch (Throwable e) {
            Toast.makeText(this, T.of("Не удалось открыть выбор файла"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQ_WALLPAPER || result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            boolean ok = Wallpaper.save(this, getContentResolver().openInputStream(data.getData()));
            Toast.makeText(this, ok ? T.of("Обои сохранены") : T.of("Не удалось сохранить"),
                    Toast.LENGTH_SHORT).show();
            rebuild();
        } catch (Throwable e) {
            Toast.makeText(this, T.of("Не удалось сохранить"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override public void onBackPressed() {
        if (level == 2) {
            level = 1;
            focusRow = choiceLabel;
            rebuild();
            return;
        }
        if (level == 5) {
            if (appMovingPkg != null) {
                View line = appOrderRows.get(appMovingPkg);
                View marks = appOrderMarks.get(appMovingPkg);
                appMovingPkg = null;
                if (marks != null) marks.setVisibility(View.GONE);
                if (line != null) line.setBackground(face(line.isFocused()));
                return;
            }
            level = 1;
            focusRow = T.of("Порядок приложений");
            rebuild();
            return;
        }
        if (level == 4) {
            level = 1;
            focusRow = T.of("Приложения на полке");
            rebuild();
            return;
        }
        if (level == 1) {
            focusSectionItem = section;
            level = 0;
            rebuild();
            return;
        }
        View v = panel;
        v.animate().translationX(dp(PANEL_DP))
                .setDuration(180).start();
        v.postDelayed(new Runnable() {
            @Override public void run() { finish(); }
        }, 190);
    }

    // — building —

    private void rebuild() {
        rows.removeAllViews();
        rowViews.clear();
        optionViews.clear();
        firstRow = null;
        Ui.rtl(panel);
        String[] secs = sections();
        String[] subs = sectionSubtitles();

        if (level == 0) {
            title.setText(T.of("Настройки"));
            for (int i = 0; i < secs.length; i++) sectionRow(i, secs[i], subs[i]);
        } else if (level == 2) {
            title.setText(choiceLabel != null ? choiceLabel : T.of("Выбрать"));
            for (int i = 0; i < choiceOptions.length; i++) optionRow(i);
        } else if (level == 4) {
            title.setText(T.of("Приложения на полке"));
            buildAppsRows();
        } else if (level == 5) {
            title.setText(T.of("Порядок приложений"));
            buildAppOrderRows();
        } else {
            title.setText(secs[section]);
            buildSectionRows();
        }

        View target = null;
        if (focusRow != null) target = rowViews.get(focusRow);
        focusRow = null;
        if (target == null && level == 0 && focusSectionItem >= 0 && focusSectionItem < secs.length) {
            target = rowViews.get(secs[focusSectionItem]);
        }
        focusSectionItem = -1;
        if (target == null) target = firstRow;
        if (level == 2 && !optionViews.isEmpty()) {
            target = optionViews.get(Math.max(0, Math.min(choiceCurrent, optionViews.size() - 1)));
        }
        if (target != null) {
            final View f = target;
            f.post(new Runnable() {
                @Override public void run() { f.requestFocus(); }
            });
        }
    }

    private void sectionRow(final int index, String label, String summary) {
        drillRow(label, summary, new Runnable() {
            @Override public void run() {
                section = index;
                level = 1;
                rebuild();
            }
        });
    }

    private void buildSectionRows() {
        switch (section) {
            case 0:
                group(T.of("Фон"));
                row(T.of("Обои"), Wallpaper.has(this) ? T.of("выбраны") : T.of("нет"),
                        new Runnable() {
                            @Override public void run() { pickWallpaper(); }
                        });
                if (Wallpaper.has(this)) {
                    row(T.of("Убрать обои"), null, new Runnable() {
                        @Override public void run() {
                            Wallpaper.clear(SettingsActivity.this);
                            focusRow = T.of("Обои");
                            rebuild();
                        }
                    });
                }
                switchRow(T.of("Фоновый кадр фильма"), prefs.showBackdrop(), new Setter() {
                    @Override public void set(boolean v) { prefs.showBackdrop(v); }
                });
                choice(T.of("Затемнение фона"),
                        new String[]{T.of("Слабое"), T.of("Среднее"), T.of("Сильное")},
                        dimIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.backdropDim(i == 0 ? Prefs.DIM_LOW
                                        : i == 2 ? Prefs.DIM_HIGH : Prefs.DIM_MEDIUM);
                            }
                        });

                group(T.of("Шапка и погода"));
                switchRow(T.of("Погода в шапке"), prefs.showWeather(), new Setter() {
                    @Override public void set(boolean v) { prefs.showWeather(v); }
                });
                row(T.of("Город"), prefs.geoCity().isEmpty() ? T.of("по сети") : prefs.geoCity(),
                        new Runnable() {
                            @Override public void run() {
                                askKey(T.of("Город для погоды"), T.of("Пусто — определяется по сети"),
                                        prefs.geoCity(), new KeySaver() {
                                            @Override public void save(final String city) {
                                                final SettingsActivity host = SettingsActivity.this;
                                                new Thread(new Runnable() {
                                                    @Override public void run() {
                                                        final boolean ok = Weather.setCity(host, city);
                                                        host.runOnUiThread(new Runnable() {
                                                            @Override public void run() {
                                                                Toast.makeText(host,
                                                                        ok ? T.of("Город сохранён")
                                                                                : T.of("Город не найден"),
                                                                        Toast.LENGTH_SHORT).show();
                                                                focusRow = T.of("Город");
                                                                rebuild();
                                                            }
                                                        });
                                                    }
                                                }).start();
                                            }
                                        }, T.of("Город"));
                            }
                        });
                choice(T.of("Кнопка «ТВ и входы»"),
                        new String[]{T.of("Авто"), T.of("Всегда"), T.of("Скрыть")},
                        tvInputsIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.tvInputsMode(i == 1 ? Prefs.TV_INPUTS_SHOW
                                        : i == 2 ? Prefs.TV_INPUTS_HIDE : Prefs.TV_INPUTS_AUTO);
                            }
                        });

                group(T.of("Интерфейс"));
                choice(T.of("Язык интерфейса"),
                        new String[]{T.of("Как в системе"), LANG_RU, LANG_EN, LANG_AR},
                        uiLangIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.uiLang(i == 1 ? Prefs.LANG_RU
                                        : i == 2 ? Prefs.LANG_EN
                                        : i == 3 ? Prefs.LANG_AR : Prefs.LANG_SYSTEM);
                                T.init(prefs);
                            }
                        });
                choice(T.of("Цветовая схема"), Ui.names(), Ui.indexOf(prefs.theme()), new Picker() {
                    @Override public void pick(int i) { prefs.theme(Ui.THEMES[i].id); }
                });
                choice(T.of("Размер постеров"),
                        new String[]{T.of("Маленькие"), T.of("Средние"), T.of("Большие")},
                        sizeIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.posterSize(i == 0 ? Prefs.SMALL : i == 2 ? Prefs.LARGE : Prefs.MEDIUM);
                            }
                        });
                switchRow(T.of("Панель описания справа"), prefs.showDetailsPanel(), new Setter() {
                    @Override public void set(boolean v) { prefs.showDetailsPanel(v); }
                });
                switchRow(T.of("Сезон и серия на карточке"), prefs.showEpisode(), new Setter() {
                    @Override public void set(boolean v) { prefs.showEpisode(v); }
                });
                break;

            case 1:
                group(T.of("Полка приложений"));
                drillRow(T.of("Порядок приложений"), null, new Runnable() {
                    @Override public void run() {
                        level = 5;
                        rebuild();
                    }
                });
                drillRow(T.of("Приложения на полке"), null, new Runnable() {
                    @Override public void run() {
                        level = 4;
                        rebuild();
                    }
                });

                group(T.of("Полки контента"));
                switchRow(T.of("«Продолжить просмотр»"), prefs.showContinue(), new Setter() {
                    @Override public void set(boolean v) { prefs.showContinue(v); }
                });
                switchRow(T.of("«Избранное»"), prefs.showFavourites(), new Setter() {
                    @Override public void set(boolean v) { prefs.showFavourites(v); }
                });
                choice(T.of("Сначала показывать"),
                        new String[]{T.of("Продолжить просмотр"), T.of("Избранное")},
                        prefs.continueFirst() ? 0 : 1, new Picker() {
                            @Override public void pick(int i) { prefs.continueFirst(i == 0); }
                        });
                choice(T.of("Сортировка карточек"),
                        new String[]{T.of("По свежести"), T.of("По названию")},
                        Prefs.SORT_NAME.equals(prefs.itemSort()) ? 1 : 0, new Picker() {
                            @Override public void pick(int i) {
                                prefs.itemSort(i == 1 ? Prefs.SORT_NAME : Prefs.SORT_RECENT);
                            }
                        });
                switchRow(T.of("Прятать рекламу Кинопоиска"), prefs.hideKinopoiskAds(), new Setter() {
                    @Override public void set(boolean v) { prefs.hideKinopoiskAds(v); }
                });
                break;

            case 2:
                choice(T.of("ОК на карточке"),
                        new String[]{T.of("Страница фильма"), T.of("Сразу в сервис")},
                        prefs.clickOpensService() ? 1 : 0, new Picker() {
                            @Override public void pick(int i) { prefs.clickOpensService(i == 1); }
                        });
                switchRow(T.of("Долгое ОК: меню «Скрыть»"), prefs.longPressHide(), new Setter() {
                    @Override public void set(boolean v) { prefs.longPressHide(v); }
                });
                break;

            case 3:
                group(T.of("TMDB и прокси"));
                choice(T.of("Язык данных TMDB"),
                        new String[]{T.of("Как в системе"), LANG_RU, LANG_EN, LANG_AR},
                        langIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.langSetting(i == 1 ? Prefs.LANG_RU
                                        : i == 2 ? Prefs.LANG_EN
                                        : i == 3 ? Prefs.LANG_AR : Prefs.LANG_SYSTEM);
                            }
                        });
                choice(T.of("Прокси TMDB"),
                        new String[]{T.of("Автоматически"), T.of("Только через прокси"), T.of("Выключено")},
                        proxyIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.tmdbProxy(i == 1 ? Proxy.MODE_ON
                                        : i == 2 ? Proxy.MODE_OFF : Proxy.MODE_AUTO);
                            }
                        });
                row(T.of("Источник данных"),
                        sourceName(Proxy.currentApi(prefs) != null && !Proxy.currentApi(prefs).isEmpty()
                                ? Proxy.currentApi(prefs) : prefs.goodApiBase()), null);
                row(T.of("Ключ TMDB"), prefs.hasOwnKey() ? T.of("свой") : T.of("встроенный"), new Runnable() {
                    @Override public void run() {
                        askKey("Ключ TMDB API", "Пусто — используется встроенный из сборки",
                                prefs.hasOwnKey() ? prefs.sp.getString("tmdb_key", "") : "",
                                new KeySaver() {
                                    @Override public void save(String key) { prefs.tmdbKey(key); }
                                }, "Ключ TMDB");
                    }
                });
                row(T.of("Ключ OMDb"), prefs.omdbKey().isEmpty() ? T.of("нет") : T.of("свой"),
                        new Runnable() {
                            @Override public void run() {
                                askKey("Ключ OMDb API", "Пусто — рейтинги IMDb и Rotten Tomatoes не показываются",
                                        prefs.omdbKey(), new KeySaver() {
                                            @Override public void save(String key) { prefs.omdbKey(key); }
                                        }, "Ключ OMDb");
                            }
                        });
                if (prefs.hasOwnKey()) {
                    row(T.of("Проверить ключ"), T.of("запрос"), new Runnable() {
                        @Override public void run() { checkKey(); }
                    });
                }
                row(T.of("Свой прокси API"),
                        prefs.tmdbApiProxy().isEmpty() ? T.of("не задан") : prefs.tmdbApiProxy(),
                        new Runnable() {
                            @Override public void run() { askProxy(false); }
                        });
                row(T.of("Свой прокси картинок"),
                        prefs.tmdbImageProxy().isEmpty() ? T.of("не задан") : prefs.tmdbImageProxy(),
                        new Runnable() {
                            @Override public void run() { askProxy(true); }
                        });

                group(T.of("Рейтинги"));
                switchRow("TMDB", prefs.showTmdb(), new Setter() {
                    @Override public void set(boolean v) { prefs.showTmdb(v); }
                });
                switchRow("IMDb", prefs.showImdb(), new Setter() {
                    @Override public void set(boolean v) { prefs.showImdb(v); }
                });
                switchRow("Rotten Tomatoes", prefs.showRt(), new Setter() {
                    @Override public void set(boolean v) { prefs.showRt(v); }
                });
                switchRow("Metacritic", prefs.showMeta(), new Setter() {
                    @Override public void set(boolean v) { prefs.showMeta(v); }
                });

                group(T.of("Кеш"));
                choice(T.of("Описания обновлять"),
                        new String[]{T.of("7 дней"), T.of("14 дней"), T.of("30 дней"), T.of("Никогда")},
                        ttlIndex(), new Picker() {
                            @Override public void pick(int i) {
                                prefs.metaTtlDays(i == 0 ? 7 : i == 1 ? 14 : i == 2 ? 30 : 0);
                            }
                        });
                row(T.of("Кеш картинок"), T.cacheSize(usedCacheMb(), prefs.imageCacheMb()),
                        new Runnable() {
                            @Override public void run() { askClearCache(); }
                        });
                break;

            case 4:
                final HideStore hiddenStore = new HideStore(this);
                if (hiddenStore.countAll() == 0) {
                    hint(T.of("Ничего не скрыто: всё, что нашли сервисы, показывается на полках"));
                } else {
                    hiddenGroup(hiddenStore, true, T.of("Скрытое из истории"),
                            T.of("Вернуть всё из истории"));
                    hiddenGroup(hiddenStore, false, T.of("Скрытое из избранного"),
                            T.of("Вернуть всё из избранного"));
                    hint(T.of("Скрытые позиции остаются в сервисе, но не показываются на полках"));
                }
                break;

            default:
                row(T.of("Сделать главным экраном"), null, new Runnable() {
                    @Override public void run() {
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
                        } catch (Throwable e) {
                            Toast.makeText(SettingsActivity.this,
                                    T.of("Откройте «Настройки ТВ → Приложения → Главный экран»"),
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
                row(T.of("Проверить обновления"), null, new Runnable() {
                    @Override public void run() {
                        Updater.check(SettingsActivity.this, new Updater.Callback() {
                            @Override public void onResult(final Updater.Release release, final String notes) {
                                if (release == null) {
                                    Toast.makeText(SettingsActivity.this, T.of("У вас последняя версия"),
                                            Toast.LENGTH_SHORT).show();
                                } else {
                                    UpdateUi.offer(SettingsActivity.this, release, notes);
                                }
                            }
                        });
                    }
                });
                switchRow(T.of("Проверять при запуске"), prefs.checkUpdates(), new Setter() {
                    @Override public void set(boolean v) { prefs.checkUpdates(v); }
                });

                group(T.of("О приложении"));
                row(T.of("Версия"), versionName(), null);
                row(T.of("Продолжить просмотр"), countRows("content://android.media.tv/watch_next_program")
                        + " " + T.of("записей"), null);
                row(T.of("Избранное"), countRows("content://android.media.tv/preview_program")
                        + " " + T.of("записей"), null);
                row(T.of("GitHub"), "github.com/korobcov/tvhistory", new Runnable() {
                    @Override public void run() {
                        try {
                            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://github.com/korobcov/tvhistory")));
                        } catch (Exception ignored) {
                        }
                    }
                });
                break;
        }
        hint(T.of("Назад — к списку настроек"));
    }

    // — sub-screens —

    private void hiddenGroup(final HideStore store, final boolean fromContinue,
                             String title, String restoreAll) {
        int count = store.count(fromContinue);
        if (count == 0) return;
        group(title);
        row(restoreAll, String.valueOf(count), new Runnable() {
            @Override public void run() {
                store.clear(fromContinue);
                rebuild();
            }
        });
        for (final String key : store.hiddenKeys(fromContinue)) {
            row(store.label(key, fromContinue), T.of("вернуть"), new Runnable() {
                @Override public void run() {
                    store.unhide(key, fromContinue);
                    rebuild();
                }
            });
        }
    }

    private void buildAppsRows() {
        final List<AppList.App> apps = AppList.launchers(this, true, prefs.appOrder(), prefs.appHidden());
        for (final AppList.App app : apps) {
            final boolean shown = !prefs.appHidden().contains(app.pkg);

            final LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setFocusable(true);
            line.setClickable(true);
            line.setBackground(face(false));
            line.setPaddingRelative(dp(28), dp(11), dp(28), dp(11));

            if (app.icon != null) {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(app.icon);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(26), dp(26));
                ilp.setMarginEnd(dp(12));
                line.addView(icon, ilp);
            }

            TextView name = new TextView(this);
            name.setText(app.label);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
            name.setTextColor(0xFFEDEDF0);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(name);

            final Switch sw = styledSwitch(shown);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.setMarginStart(dp(10));
            sw.setLayoutParams(slp);
            line.addView(sw);

            line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    line.setBackground(face(focused));
                }
            });
            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean next = !sw.isChecked();
                    sw.setChecked(next);
                    prefs.appHide(app.pkg, !next);
                }
            });

            rows.addView(line, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            rowViews.put(app.pkg, line);
            if (firstRow == null) firstRow = line;
        }
        hint(T.of("ОК — показать или скрыть приложение на полке"));
    }

    private void buildAppOrderRows() {
        appOrderRows.clear();
        appOrderMarks.clear();
        appOrderBox = new LinearLayout(this);
        appOrderBox.setOrientation(LinearLayout.VERTICAL);
        rows.addView(appOrderBox);
        final List<AppList.App> apps = AppList.launchers(this, true, prefs.appOrder(), prefs.appHidden());
        for (final AppList.App app : apps) {
            final String pkg = app.pkg;
            final LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setFocusable(true);
            line.setClickable(true);
            line.setPaddingRelative(dp(28), dp(12), dp(28), dp(12));
            line.setBackground(face(false));

            if (app.icon != null) {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(app.icon);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(26), dp(26));
                ilp.setMarginEnd(dp(12));
                line.addView(icon, ilp);
            }

            TextView name = new TextView(this);
            name.setText(app.label);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
            name.setTextColor(0xFFEDEDF0);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(name);

            final TextView marks = new TextView(this);
            marks.setText("▲▼");
            marks.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            marks.setTextColor(Ui.accent(prefs));
            marks.setPadding(dp(10), 0, 0, 0);
            marks.setVisibility(pkg.equals(appMovingPkg) ? View.VISIBLE : View.GONE);
            line.addView(marks);
            appOrderMarks.put(pkg, marks);

            line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    boolean moving = pkg.equals(appMovingPkg);
                    line.setBackground(moving ? movingFace() : face(focused));
                }
            });
            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (appMovingPkg != null && !pkg.equals(appMovingPkg)) {
                        View prevLine = appOrderRows.get(appMovingPkg);
                        View prevMarks = appOrderMarks.get(appMovingPkg);
                        if (prevMarks != null) prevMarks.setVisibility(View.GONE);
                        if (prevLine != null) prevLine.setBackground(face(false));
                    }
                    appMovingPkg = pkg.equals(appMovingPkg) ? null : pkg;
                    marks.setVisibility(pkg.equals(appMovingPkg) ? View.VISIBLE : View.GONE);
                    line.setBackground(pkg.equals(appMovingPkg) ? movingFace() : face(true));
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(2);
            line.setLayoutParams(lp);
            appOrderBox.addView(line);
            appOrderRows.put(pkg, line);
            if (firstRow == null) firstRow = line;
        }
        hint(T.of("ОК — взять приложение, ▲▼ — двигать, ОК — готово"));
    }

    private void moveAppOrderRow(String pkg, int delta) {
        List<AppList.App> all = AppList.launchers(this, true, prefs.appOrder(), prefs.appHidden());
        List<String> order = new ArrayList<>();
        for (AppList.App app : all) order.add(app.pkg);
        int from = order.indexOf(pkg);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= order.size()) return;
        java.util.Collections.swap(order, from, to);
        prefs.appOrder(order);

        View line = appOrderRows.get(pkg);
        if (line == null || appOrderBox == null) return;
        int childIndex = appOrderBox.indexOfChild(line);
        if (childIndex < 0) return;
        appOrderBox.removeView(line);
        int target = Math.max(0, Math.min(to, appOrderBox.getChildCount()));
        appOrderBox.addView(line, target);
        line.requestFocus();
    }

    // — row builders —

    private void switchRow(String label, boolean value, final Setter setter) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPaddingRelative(dp(28), dp(11), dp(28), dp(11));
        line.setBackground(face(false));

        final TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        name.setTextColor(0xFFEDEDF0);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        final Switch sw = styledSwitch(value);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMarginStart(dp(10));
        sw.setLayoutParams(slp);
        line.addView(sw);

        line.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !sw.isChecked();
                sw.setChecked(next);
                setter.set(next);
            }
        });
        line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                name.setTextColor(focused ? 0xFFFFFFFF : 0xFFEDEDF0);
            }
        });

        rows.addView(line, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (firstRow == null) firstRow = line;
        rowViews.put(label, line);
    }

    private Switch styledSwitch(boolean checked) {
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setFocusable(false);
        sw.setClickable(false);
        int accent = Ui.accent(prefs);
        int trackOn = (accent & 0x00FFFFFF) | 0x66000000;
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{accent, 0xFF6B6B74}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{trackOn, 0xFF34333A}));
        return sw;
    }

    private void choice(final String label, final String[] options, final int current, final Picker picker) {
        final int safe = Math.max(0, Math.min(current, options.length - 1));
        drillRow(label, options[safe], new Runnable() {
            @Override public void run() {
                choiceLabel = label;
                choiceOptions = options;
                choiceCurrent = safe;
                choicePicker = picker;
                level = 2;
                rebuild();
            }
        });
    }

    private void optionRow(final int index) {
        String text = choiceOptions[index];
        boolean checked = index == choiceCurrent;

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPaddingRelative(dp(28), dp(14), dp(28), dp(14));
        line.setBackground(face(false));

        TextView name = new TextView(this);
        name.setText(text);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        name.setTextColor(checked ? 0xFFFFFFFF : 0xFFEDEDF0);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(name);

        if (checked) {
            TextView tick = new TextView(this);
            tick.setText("✓");
            tick.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
            tick.setTextColor(Ui.accent(prefs));
            line.addView(tick);
        }

        line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });
        line.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                choicePicker.pick(index);
                level = 1;
                focusRow = choiceLabel;
                rebuild();
            }
        });
        line.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        rows.addView(line);
        optionViews.add(line);
        if (firstRow == null) firstRow = line;
    }

    private void drillRow(String label, String value, Runnable action) {
        rowInternal(label, value, action, true);
    }

    private void row(String label, String value, final Runnable action) {
        rowInternal(label, value, action, false);
    }

    private void rowInternal(String label, String value, final Runnable action, boolean chevron) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setGravity(Gravity.CENTER_VERTICAL);
        outer.setFocusable(action != null);
        outer.setClickable(action != null);
        outer.setPaddingRelative(dp(28), dp(12), dp(28), dp(12));
        outer.setBackground(face(false));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final TextView name = new TextView(this);
        name.setText(label);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        name.setTextColor(action != null ? 0xFFEDEDF0 : 0xFFAAB2BE);
        textCol.addView(name);

        final TextView val = new TextView(this);
        if (value != null && !value.isEmpty()) {
            val.setText(value);
            val.setSingleLine(true);
            val.setEllipsize(android.text.TextUtils.TruncateAt.END);
            val.setPadding(0, dp(2), 0, 0);
            val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            val.setTextColor(0xFF8F98A6);
            textCol.addView(val);
        }
        outer.addView(textCol);

        final TextView arrow;
        if (chevron) {
            arrow = new TextView(this);
            arrow.setText(T.isArabic() ? "‹" : "›");
            arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            arrow.setTextColor(0xFF7C8594);
            arrow.setPaddingRelative(dp(12), 0, 0, 0);
            outer.addView(arrow);
        } else {
            arrow = null;
        }

        if (action != null) {
            outer.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
            outer.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    v.setBackground(face(focused));
                    name.setTextColor(focused ? 0xFFFFFFFF : 0xFFEDEDF0);
                    val.setTextColor(focused ? 0xFFCBD5E1 : 0xFF8F98A6);
                    if (arrow != null) arrow.setTextColor(focused ? Ui.accent(prefs) : 0xFF7C8594);
                }
            });
        }

        outer.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        rows.addView(outer);
        rowViews.put(label, outer);
        if (firstRow == null && action != null) firstRow = outer;
    }

    private void hint(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        h.setTextColor(0xFF7C8594);
        h.setPadding(dp(28), dp(14), dp(28), dp(4));
        h.setLineSpacing(dp(3), 1f);
        rows.addView(h);
    }

    private void group(String text) {
        TextView g = new TextView(this);
        g.setText(text);
        g.setAllCaps(true);
        g.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        g.setTextColor(0xFF838C9B);
        g.setLetterSpacing(0.08f);
        g.setPadding(dp(28), dp(18), dp(28), dp(6));
        rows.addView(g);
    }

    // — dialogs —

    private void styleInput(EditText input) {
        GradientDrawable field = new GradientDrawable();
        field.setColor(0xFF232834);
        field.setCornerRadius(dp(8));
        field.setStroke(dp(1), 0x38FFFFFF);
        input.setBackground(field);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
    }

    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(22), dp(28), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF5181C24);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0x29FFFFFF);
        box.setBackground(bg);
        Ui.rtl(box);
        return box;
    }

    private void askProxy(final boolean images) {
        final String rowLabel = T.of(images ? "Свой прокси картинок" : "Свой прокси API");
        final Dialog d = new Dialog(this);
        LinearLayout box = dialogBox();

        TextView t = new TextView(this);
        t.setText(rowLabel);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView hint = new TextView(this);
        hint.setText(T.of(images
                ? "Например https://imagetmdb.com — адрес, к которому дописывается путь картинки"
                : "Например https://apitmdb.cub.red/3 — адрес, к которому дописывается путь запроса"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C96A6);
        hint.setPadding(0, dp(6), 0, dp(12));
        box.addView(hint);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(images ? prefs.tmdbImageProxy() : prefs.tmdbApiProxy());
        input.setSelection(input.getText().length());
        input.setTextColor(0xFFE6E1E6);
        styleInput(input);
        box.addView(input);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(16), 0, 0);

        View save = dialogButton(T.of("Сохранить"));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String value = Proxy.trimEnd(input.getText().toString());
                if (images) prefs.tmdbImageProxy(value); else prefs.tmdbApiProxy(value);
                d.dismiss();
                focusRow = rowLabel;
                rebuild();
            }
        });
        buttons.addView(save);

        View cancel = dialogButton(T.of("Отмена"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(14);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        buttons.addView(cancel);
        box.addView(buttons);

        d.setContentView(box);
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setGravity(Gravity.CENTER);
            d.getWindow().setLayout(dp(700), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        input.requestFocus();
    }

    private void askKey(final String heading, String hintText, String current, final KeySaver saver,
                        final String focusLabel) {
        final Dialog d = new Dialog(this);
        LinearLayout box = dialogBox();

        TextView t = new TextView(this);
        t.setText(T.of(heading));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView hint = new TextView(this);
        hint.setText(T.of(hintText));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0xFF8C96A6);
        hint.setPadding(0, dp(6), 0, dp(12));
        box.addView(hint);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(current == null ? "" : current);
        input.setSelection(input.getText().length());
        input.setHint("0123456789abcdef0123456789abcdef");
        input.setTextColor(0xFFE8E8EA);
        input.setHintTextColor(0xFF6E7685);
        styleInput(input);
        box.addView(input);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(16), 0, 0);

        View save = dialogButton(T.of("Сохранить"));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                saver.save(input.getText().toString());
                d.dismiss();
                focusRow = T.of(focusLabel);
                rebuild();
            }
        });
        buttons.addView(save);

        View cancel = dialogButton(T.of("Отмена"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(12);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        buttons.addView(cancel);
        box.addView(buttons);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setLayout(dp(720), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        input.requestFocus();
    }

    private void checkKey() {
        Toast.makeText(this, T.of("Проверяю…"), Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                final boolean ok = Tmdb.checkKey(SettingsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(SettingsActivity.this,
                                ok ? T.of("Ключ рабочий") : T.of("Ключ не принят TMDB"), Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void askClearCache() {
        final Dialog d = new Dialog(this);
        LinearLayout box = dialogBox();

        TextView t = new TextView(this);
        t.setText(T.of("Очистить кеш картинок?"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(0xFFF2F2F5);
        box.addView(t);

        TextView sub = new TextView(this);
        sub.setText(T.of("Постеры загрузятся заново при следующем запуске"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setTextColor(0xFF9C9CA6);
        sub.setPadding(0, dp(8), 0, dp(16));
        box.addView(sub);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);

        View ok = dialogButton(T.of("Очистить"));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                clearImageCache();
                d.dismiss();
                focusRow = T.of("Кеш картинок");
                rebuild();
            }
        });
        buttons.addView(ok);

        View cancel = dialogButton(T.of("Отмена"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(12);
        cancel.setLayoutParams(lp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        buttons.addView(cancel);
        box.addView(buttons);

        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            d.getWindow().setLayout(dp(640), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        d.show();
        ok.requestFocus();
    }

    private View dialogButton(String label) {
        final TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(24), dp(12), dp(24), dp(12));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(dialogBtnFace(false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(dialogBtnFace(focused));
                b.setTextColor(focused ? 0xFFFFFFFF : 0xFFE6E1E6);
            }
        });
        return b;
    }

    private Drawable dialogBtnFace(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(10));
        if (focused) {
            d.setColor(0xFF283442);
            d.setStroke(dp(2), Ui.accent(prefs));
        } else {
            d.setColor(0xFF222630);
            d.setStroke(dp(1), 0x26FFFFFF);
        }
        return d;
    }

    // — helpers —

    private void clearImageCache() {
        File dir = new File(getCacheDir(), "img");
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        ImageLoader.clearMemory();
    }

    private int countRows(String uri) {
        android.database.Cursor c = null;
        try {
            c = getContentResolver().query(android.net.Uri.parse(uri),
                    new String[]{"package_name"}, null, null, null);
            return c == null ? -1 : c.getCount();
        } catch (Exception e) {
            return -1;
        } finally {
            if (c != null) c.close();
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private long usedCacheMb() {
        File dir = new File(getCacheDir(), "img");
        File[] files = dir.listFiles();
        long total = 0;
        if (files != null) for (File f : files) total += f.length();
        return total / (1024 * 1024);
    }

    private int dimIndex() {
        String v = prefs.backdropDim();
        return Prefs.DIM_LOW.equals(v) ? 0 : Prefs.DIM_HIGH.equals(v) ? 2 : 1;
    }

    private int tvInputsIndex() {
        String v = prefs.tvInputsMode();
        return Prefs.TV_INPUTS_SHOW.equals(v) ? 1 : Prefs.TV_INPUTS_HIDE.equals(v) ? 2 : 0;
    }

    private int sizeIndex() {
        String v = prefs.posterSize();
        return Prefs.SMALL.equals(v) ? 0 : Prefs.LARGE.equals(v) ? 2 : 1;
    }

    private String sourceName(String base) {
        if (base == null || base.isEmpty()) base = "https://api.themoviedb.org/3";
        try {
            return android.net.Uri.parse(base).getHost();
        } catch (Exception e) {
            return base;
        }
    }

    private int proxyIndex() {
        String mode = prefs.tmdbProxy();
        return Proxy.MODE_ON.equals(mode) ? 1 : Proxy.MODE_OFF.equals(mode) ? 2 : 0;
    }

    private int uiLangIndex() {
        String v = prefs.uiLang();
        return Prefs.LANG_RU.equals(v) ? 1
                : Prefs.LANG_EN.equals(v) ? 2
                : Prefs.LANG_AR.equals(v) ? 3 : 0;
    }

    private int langIndex() {
        String v = prefs.langSetting();
        return Prefs.LANG_RU.equals(v) ? 1
                : Prefs.LANG_EN.equals(v) ? 2
                : Prefs.LANG_AR.equals(v) ? 3 : 0;
    }

    private int ttlIndex() {
        int d = prefs.metaTtlDays();
        return d == 7 ? 0 : d == 14 ? 1 : d == 30 ? 2 : 3;
    }

    private Drawable movingFace() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF2D3948);
        GradientDrawable bar = new GradientDrawable();
        bar.setColor(Ui.accent(prefs));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{bg, bar});
        ld.setLayerGravity(1, T.isArabic() ? Gravity.END : Gravity.START);
        ld.setLayerWidth(1, dp(4));
        return ld;
    }

    private Drawable face(boolean focused) {
        if (!focused) return new ColorDrawable(0x00000000);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF232F3D);
        GradientDrawable bar = new GradientDrawable();
        bar.setColor(Ui.accent(prefs));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{bg, bar});
        ld.setLayerGravity(1, T.isArabic() ? Gravity.END : Gravity.START);
        ld.setLayerWidth(1, dp(4));
        return ld;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    interface Setter { void set(boolean value); }

    interface KeySaver { void save(String key); }

    interface Picker { void pick(int index); }
}
