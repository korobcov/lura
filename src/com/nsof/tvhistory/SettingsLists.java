package com.nsof.tvhistory;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** List sub-screens extracted from SettingsActivity: shelf apps, app order, weather fields, search apps. */
final class SettingsLists {

    interface BoolSetter {
        void set(boolean value);
    }

    interface Host {
        Activity activity();
        Prefs prefs();
        LinearLayout rows();
        void registerRow(String key, View row);
        void addSwitchRow(String label, boolean value, BoolSetter setter);
        void addHint(String text);
        Switch newStyledSwitch(boolean checked);
        Drawable rowFace(boolean focused);
        Drawable movingFace();
        boolean isLevelActive(int expectedLevel);
        void clearForAsyncReload();
        void focusFirstRow();
    }

    private final Host host;
    private String appMovingPkg;
    private final Map<String, View> appOrderRows = new HashMap<>();
    private final Map<String, View> appOrderMarks = new HashMap<>();
    private LinearLayout appOrderBox;

    SettingsLists(Host host) {
        this.host = host;
    }

    boolean handleKey(int level, KeyEvent e) {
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
        return false;
    }

    boolean cancelMoveIfActive() {
        if (appMovingPkg == null) return false;
        View line = appOrderRows.get(appMovingPkg);
        View marks = appOrderMarks.get(appMovingPkg);
        appMovingPkg = null;
        if (marks != null) marks.setVisibility(View.GONE);
        if (line != null) line.setBackground(host.rowFace(line.isFocused()));
        return true;
    }

    void buildAppsRows() {
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();
        final List<AppList.App> apps = AppList.launchers(act, true, prefs.appOrder(), prefs.appHidden());
        for (final AppList.App app : apps) {
            final boolean shown = !prefs.appHidden().contains(app.pkg);

            final LinearLayout line = new LinearLayout(act);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setFocusable(true);
            line.setClickable(true);
            line.setBackground(host.rowFace(false));
            line.setPaddingRelative(Ui.dp(act, 28), Ui.dp(act, 11), Ui.dp(act, 28), Ui.dp(act, 11));

            if (app.icon != null) {
                ImageView icon = new ImageView(act);
                icon.setImageDrawable(app.icon);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(act, 26), Ui.dp(act, 26));
                ilp.setMarginEnd(Ui.dp(act, 12));
                line.addView(icon, ilp);
            }

            TextView name = new TextView(act);
            name.setText(app.label);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
            name.setTextColor(0xFFEDEDF0);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(name);

            final Switch sw = host.newStyledSwitch(shown);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.setMarginStart(Ui.dp(act, 10));
            sw.setLayoutParams(slp);
            line.addView(sw);

            line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    line.setBackground(host.rowFace(focused));
                }
            });
            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean next = !sw.isChecked();
                    sw.setChecked(next);
                    prefs.appHide(app.pkg, !next);
                }
            });

            host.rows().addView(line, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            host.registerRow(app.pkg, line);
        }
    }

    void buildAppOrderRows() {
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();
        appOrderRows.clear();
        appOrderMarks.clear();
        appOrderBox = new LinearLayout(act);
        appOrderBox.setOrientation(LinearLayout.VERTICAL);
        host.rows().addView(appOrderBox);
        final List<AppList.App> apps = AppList.launchers(act, true, prefs.appOrder(), prefs.appHidden());
        for (final AppList.App app : apps) {
            final String pkg = app.pkg;
            final LinearLayout line = new LinearLayout(act);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setFocusable(true);
            line.setClickable(true);
            line.setPaddingRelative(Ui.dp(act, 28), Ui.dp(act, 12), Ui.dp(act, 28), Ui.dp(act, 12));
            line.setBackground(host.rowFace(false));

            if (app.icon != null) {
                ImageView icon = new ImageView(act);
                icon.setImageDrawable(app.icon);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(act, 26), Ui.dp(act, 26));
                ilp.setMarginEnd(Ui.dp(act, 12));
                line.addView(icon, ilp);
            }

            TextView name = new TextView(act);
            name.setText(app.label);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
            name.setTextColor(0xFFEDEDF0);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            line.addView(name);

            final TextView marks = new TextView(act);
            marks.setText("▲▼");
            marks.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            marks.setTextColor(Ui.accent(prefs));
            marks.setPadding(Ui.dp(act, 10), 0, 0, 0);
            marks.setVisibility(pkg.equals(appMovingPkg) ? View.VISIBLE : View.GONE);
            line.addView(marks);
            appOrderMarks.put(pkg, marks);

            line.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    boolean moving = pkg.equals(appMovingPkg);
                    line.setBackground(moving ? host.movingFace() : host.rowFace(focused));
                }
            });
            line.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (appMovingPkg != null && !pkg.equals(appMovingPkg)) {
                        View prevLine = appOrderRows.get(appMovingPkg);
                        View prevMarks = appOrderMarks.get(appMovingPkg);
                        if (prevMarks != null) prevMarks.setVisibility(View.GONE);
                        if (prevLine != null) prevLine.setBackground(host.rowFace(false));
                    }
                    appMovingPkg = pkg.equals(appMovingPkg) ? null : pkg;
                    marks.setVisibility(pkg.equals(appMovingPkg) ? View.VISIBLE : View.GONE);
                    line.setBackground(pkg.equals(appMovingPkg) ? host.movingFace() : host.rowFace(true));
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(act, 2);
            line.setLayoutParams(lp);
            appOrderBox.addView(line);
            appOrderRows.put(pkg, line);
            host.registerRow(null, line);
        }
    }

    private void moveAppOrderRow(String pkg, int delta) {
        Activity act = host.activity();
        Prefs prefs = host.prefs();
        List<AppList.App> all = AppList.launchers(act, true, prefs.appOrder(), prefs.appHidden());
        List<String> order = new ArrayList<>();
        for (AppList.App app : all) order.add(app.pkg);
        int from = order.indexOf(pkg);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= order.size()) return;
        Collections.swap(order, from, to);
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

    void buildWeatherFieldsRows() {
        final Prefs prefs = host.prefs();
        host.addSwitchRow(T.of("Город"), prefs.weatherShowCity(), new BoolSetter() {
            @Override public void set(boolean v) { prefs.weatherShowCity(v); }
        });
        host.addSwitchRow(T.of("Условия и осадки"), prefs.weatherShowCondition(), new BoolSetter() {
            @Override public void set(boolean v) { prefs.weatherShowCondition(v); }
        });
        host.addSwitchRow(T.of("Ощущается как"), prefs.weatherShowFeels(), new BoolSetter() {
            @Override public void set(boolean v) { prefs.weatherShowFeels(v); }
        });
        host.addSwitchRow(T.of("Ветер"), prefs.weatherShowWind(), new BoolSetter() {
            @Override public void set(boolean v) { prefs.weatherShowWind(v); }
        });
        host.addSwitchRow(T.of("Влажность"), prefs.weatherShowHumidity(), new BoolSetter() {
            @Override public void set(boolean v) { prefs.weatherShowHumidity(v); }
        });
        host.addSwitchRow(T.of("Давление"), prefs.weatherShowPressure(), new BoolSetter() {
            @Override public void set(boolean v) { prefs.weatherShowPressure(v); }
        });
    }

    static String weatherFieldsSummary(Prefs prefs) {
        int count = 0;
        if (prefs.weatherShowCity()) count++;
        if (prefs.weatherShowCondition()) count++;
        if (prefs.weatherShowFeels()) count++;
        if (prefs.weatherShowWind()) count++;
        if (prefs.weatherShowHumidity()) count++;
        if (prefs.weatherShowPressure()) count++;
        if (count == 6) return T.of("все");
        if (count == 0) return T.of("только температура");
        return count + " / 6";
    }

    void buildBlockedAppsRows() {
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();
        host.addHint(T.of("Загрузка…"));
        Io.net(new Runnable() {
            @Override public void run() {
                final List<SearchApps.Candidate> list = SearchApps.candidates(act);
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (act.isFinishing() || !host.isLevelActive(8)) return;
                        host.clearForAsyncReload();
                        if (list.isEmpty()) {
                            host.addHint(T.of("Ничего не найдено"));
                            return;
                        }
                        for (SearchApps.Candidate cand : list) {
                            final String pkg = cand.app.pkg;
                            boolean on = SearchApps.isEnabled(act, prefs, pkg);
                            host.addSwitchRow(cand.app.label, on, new BoolSetter() {
                                @Override public void set(boolean v) {
                                    SearchApps.setEnabled(prefs, pkg, v);
                                }
                            });
                        }
                        host.focusFirstRow();
                    }
                });
            }
        });
    }
}
