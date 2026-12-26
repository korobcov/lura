package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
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
 * Top level lists the 5 launcher sections with short summaries; each drills into uniform rows,
 * and Back steps up one level at a time.
 */
public class SettingsActivity extends Activity {

    private static final int PANEL_DP = 396;
    private static final int REQ_WALLPAPER = 41;
    private static final int REQ_HOME_ROLE = 42;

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

    private SettingsLists lists;
    private SettingsSections sectionBuilder;

    private final Map<String, View> rowViews = new HashMap<>();
    private boolean refreshOnResume;

    private String[] sections() {
        return new String[]{
                T.of("Главный экран"),
                T.of("Поиск"),
                T.of("Приложения и полки"),
                T.of("Метаданные и сеть"),
                T.of("Система")
        };
    }

    private String[] sectionSubtitles() {
        return new String[]{
                T.of("Фон, шапка, тема, постеры"),
                T.of("Область поиска, «Где смотреть», Plex"),
                T.of("Порядок приложений, история, избранное"),
                T.of("TMDB, рейтинги, прокси, кеш"),
                T.of("Главный экран ТВ, обновления, о приложении")
        };
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LayerDrawable panelDrawable = new LayerDrawable(new Drawable[]{
                Ui.round(0xF2161A22, 0),
                Ui.round(0x26FFFFFF, 0)
        });
        panelDrawable.setLayerGravity(1, Gravity.START);
        panelDrawable.setLayerWidth(1, Ui.dp(SettingsActivity.this, 1));
        box.setBackground(panelDrawable);
        box.setElevation(Ui.dp(SettingsActivity.this, 16));
        box.setPadding(0, Ui.dp(SettingsActivity.this, 26), 0, 0);

        title = new TextView(this);
        title.setText(T.of("Настройки"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        title.setTextColor(0xFFF2F2F5);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(Ui.dp(SettingsActivity.this, 28), 0, Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 14));
        box.addView(title);

        View titleDivider = new View(this);
        titleDivider.setBackgroundColor(0x1FFFFFFF);
        box.addView(titleDivider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(SettingsActivity.this, 1)));

        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(0, Ui.dp(SettingsActivity.this, 6), 0, Ui.dp(SettingsActivity.this, 36));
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
                Ui.dp(SettingsActivity.this, PANEL_DP), android.widget.FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END));
        setContentView(host);

        android.view.Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT);
        }
        box.setTranslationX(Ui.dp(SettingsActivity.this, PANEL_DP));
        box.post(new Runnable() {
            @Override public void run() {
                box.setTranslationX(Ui.dp(SettingsActivity.this, PANEL_DP));
                box.animate().translationX(0f).setDuration(220).start();
            }
        });
        lists = new SettingsLists(new SettingsLists.Host() {
            @Override public Activity activity() { return SettingsActivity.this; }
            @Override public Prefs prefs() { return prefs; }
            @Override public LinearLayout rows() { return rows; }
            @Override public void registerRow(String key, View row) {
                if (key != null) rowViews.put(key, row);
                if (firstRow == null) firstRow = row;
            }
            @Override public void addSwitchRow(String label, boolean value, final SettingsLists.BoolSetter setter) {
                switchRow(label, value, new Setter() {
                    @Override public void set(boolean v) { setter.set(v); }
                });
            }
            @Override public void addHint(String text) { hint(text); }
            @Override public Switch newStyledSwitch(boolean checked) { return styledSwitch(checked); }
            @Override public Drawable rowFace(boolean focused) { return face(focused); }
            @Override public Drawable movingFace() { return SettingsActivity.this.movingFace(); }
            @Override public boolean isLevelActive(int expectedLevel) { return level == expectedLevel; }
            @Override public void clearForAsyncReload() {
                rows.removeAllViews();
                rowViews.clear();
                firstRow = null;
            }
            @Override public void focusFirstRow() {
                if (firstRow != null) {
                    final View f = firstRow;
                    f.post(new Runnable() {
                        @Override public void run() { f.requestFocus(); }
                    });
                }
            }
        });
        sectionBuilder = new SettingsSections(new SettingsSections.Host() {
            @Override public Activity activity() { return SettingsActivity.this; }
            @Override public Prefs prefs() { return prefs; }
            @Override public void group(String text) { SettingsActivity.this.group(text); }
            @Override public void row(String label, String value, Runnable action) { SettingsActivity.this.row(label, value, action); }
            @Override public void drillRow(String label, String value, Runnable action) { SettingsActivity.this.drillRow(label, value, action); }
            @Override public void switchRow(String label, boolean value, Setter setter) { SettingsActivity.this.switchRow(label, value, setter); }
            @Override public void choice(String label, String[] options, int current, Picker picker) { SettingsActivity.this.choice(label, options, current, picker); }
            @Override public void openLevel(int nextLevel) {
                level = nextLevel;
                rebuild();
            }
            @Override public void rebuildWithFocus(String focusLabel) {
                focusRow = focusLabel;
                rebuild();
            }
            @Override public void pickWallpaper() { SettingsActivity.this.pickWallpaper(); }
            @Override public void askPlexLogin() { SettingsActivity.this.askPlexLogin(); }
            @Override public void askProxy(boolean images) { SettingsActivity.this.askProxy(images); }
            @Override public void askKey(String heading, String hintText, String current, String placeholder,
                                       KeySaver saver, String focusLabel) {
                SettingsActivity.this.askKey(heading, hintText, current, placeholder, saver, focusLabel);
            }
            @Override public void checkKey() { SettingsActivity.this.checkKey(); }
            @Override public void askClearCache() { SettingsActivity.this.askClearCache(); }
            @Override public void askClearMetaCache() { SettingsActivity.this.askClearMetaCache(); }
            @Override public String homeStatus() { return SettingsActivity.this.homeStatus(); }
            @Override public void openHomeChooser() { SettingsActivity.this.openHomeChooser(); }
        });
        rebuild();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (lists != null && lists.handleKey(level, e)) return true;
        return super.dispatchKeyEvent(e);
    }

    private void pickWallpaper() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_WALLPAPER);
            return;
        } catch (Throwable e) {
            android.util.Log.w("TVHISTORY", "ACTION_OPEN_DOCUMENT failed", e);
        }
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_WALLPAPER);
        } catch (Throwable e) {
            Toast.makeText(this, T.of("Не удалось открыть выбор файла"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (refreshOnResume) {
            refreshOnResume = false;
            focusRow = T.of("Сделать главным экраном");
            rebuild();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQ_HOME_ROLE) {
            focusRow = T.of("Сделать главным экраном");
            rebuild();
            return;
        }
        if (request != REQ_WALLPAPER || result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            boolean ok = Wallpaper.save(this, getContentResolver().openInputStream(data.getData()));
            if (ok) prefs.bumpWallpaperVersion();
            Toast.makeText(this, ok ? T.of("Обои сохранены") : T.of("Не удалось сохранить"),
                    Toast.LENGTH_SHORT).show();
            focusRow = T.of("Фон экрана");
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
            if (lists.cancelMoveIfActive()) return;
            level = 1;
            focusRow = T.of("Порядок приложений");
            rebuild();
            return;
        }
        if (level == 6) {
            level = 1;
            focusRow = T.of("Поля погоды");
            rebuild();
            return;
        }
        if (level == 8) {
            level = 1;
            focusRow = T.of("Приложения в поиске");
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
        v.animate().translationX(Ui.dp(SettingsActivity.this, PANEL_DP))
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
            lists.buildAppsRows();
        } else if (level == 5) {
            title.setText(T.of("Порядок приложений"));
            lists.buildAppOrderRows();
        } else if (level == 6) {
            title.setText(T.of("Поля погоды"));
            lists.buildWeatherFieldsRows();
        } else if (level == 8) {
            title.setText(T.of("Приложения в поиске"));
            lists.buildBlockedAppsRows();
        } else {
            title.setText(secs[section]);
            sectionBuilder.build(section);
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

    // — row builders —

    private void switchRow(String label, boolean value, final Setter setter) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setFocusable(true);
        line.setClickable(true);
        line.setPaddingRelative(Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 11), Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 11));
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
        slp.setMarginStart(Ui.dp(SettingsActivity.this, 10));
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
        line.setPaddingRelative(Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 14), Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 14));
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
        outer.setPaddingRelative(Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 12), Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 12));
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
            val.setPadding(0, Ui.dp(SettingsActivity.this, 2), 0, 0);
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
            arrow.setPaddingRelative(Ui.dp(SettingsActivity.this, 12), 0, 0, 0);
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
        h.setPadding(Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 14), Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 4));
        h.setLineSpacing(Ui.dp(SettingsActivity.this, 3), 1f);
        rows.addView(h);
    }

    private void group(String text) {
        TextView g = new TextView(this);
        g.setText(text);
        g.setAllCaps(true);
        g.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        g.setTextColor(0xFF838C9B);
        g.setLetterSpacing(0.08f);
        g.setPadding(Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 18), Ui.dp(SettingsActivity.this, 28), Ui.dp(SettingsActivity.this, 6));
        rows.addView(g);
    }

    // — dialogs —

    private final SettingsDialogs.FocusRefresher dialogDone = new SettingsDialogs.FocusRefresher() {
        @Override public void onDone(String focusLabel) {
            focusRow = focusLabel;
            rebuild();
        }
    };

    private void askPlexLogin() {
        SettingsDialogs.askPlexLogin(this, prefs, dialogDone);
    }

    private void askProxy(boolean images) {
        SettingsDialogs.askProxy(this, prefs, images, dialogDone);
    }

    private void askKey(String heading, String hintText, String current, String placeholder,
                        final KeySaver saver, String focusLabel) {
        SettingsDialogs.askText(this, prefs, heading, hintText, current, placeholder,
                new SettingsDialogs.TextSaver() {
                    @Override public void save(String value) { saver.save(value); }
                }, focusLabel, dialogDone);
    }

    private void checkKey() {
        Toast.makeText(this, T.of("Проверяю…"), Toast.LENGTH_SHORT).show();
        Io.net(new Runnable() {
            @Override public void run() {
                final boolean ok = Tmdb.checkKey(SettingsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(SettingsActivity.this,
                                ok ? T.of("Ключ рабочий") : T.of("Ключ не принят TMDB"), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void askClearCache() {
        SettingsDialogs.askConfirm(this, prefs,
                T.of("Очистить кеш картинок?"),
                T.of("Постеры загрузятся заново при следующем запуске"),
                T.of("Кеш картинок"),
                new Runnable() {
                    @Override public void run() {
                        DiskCache.clearImages(SettingsActivity.this);
                        ImageLoader.clearMemory();
                    }
                }, dialogDone);
    }

    private void askClearMetaCache() {
        SettingsDialogs.askConfirm(this, prefs,
                T.of("Очистить кеш описаний?"),
                T.of("Описания и метаданные TMDB загрузятся заново"),
                T.of("Кеш описаний"),
                new Runnable() {
                    @Override public void run() {
                        DiskCache.clearMeta(SettingsActivity.this);
                        new PosterStore(SettingsActivity.this).clear();
                    }
                }, dialogDone);
    }

    // — helpers —

    private String homeStatus() {
        return HomeChooser.status(this);
    }

    private void openHomeChooser() {
        if (HomeChooser.open(this, REQ_HOME_ROLE)) {
            refreshOnResume = true;
        }
    }

    private Drawable movingFace() {
        LayerDrawable ld = new LayerDrawable(new Drawable[]{
                Ui.round(0xFF2D3948, 0),
                Ui.round(Ui.accent(prefs), 0)
        });
        ld.setLayerGravity(1, T.isArabic() ? Gravity.END : Gravity.START);
        ld.setLayerWidth(1, Ui.dp(SettingsActivity.this, 4));
        return ld;
    }

    private Drawable face(boolean focused) {
        if (!focused) return new ColorDrawable(0x00000000);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{
                Ui.round(0xFF232F3D, 0),
                Ui.round(Ui.accent(prefs), 0)
        });
        ld.setLayerGravity(1, T.isArabic() ? Gravity.END : Gravity.START);
        ld.setLayerWidth(1, Ui.dp(SettingsActivity.this, 4));
        return ld;
    }

    interface Setter { void set(boolean value); }

    interface KeySaver { void save(String key); }

    interface Picker { void pick(int index); }
}
