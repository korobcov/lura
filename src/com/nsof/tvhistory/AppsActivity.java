package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Every app installed on the box, in a centered 6-column frosted-glass grid. */
public class AppsActivity extends Activity {

    private static final int COLUMNS = 6;

    private Prefs prefs;
    private FrameLayout screen;
    private final java.util.List<View> tiles = new java.util.ArrayList<>();
    private android.widget.PopupWindow appMenuWindow;
    private long appMenuGuardUntil;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        screen = new FrameLayout(this);
        screen.setBackgroundColor(0xC2090C11);

        ScrollView scroller = new ScrollView(this);
        scroller.setFocusable(false);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(AppsActivity.this, 48), Ui.dp(AppsActivity.this, 28), Ui.dp(AppsActivity.this, 48), Ui.dp(AppsActivity.this, 44));
        root.setClipChildren(false);
        root.setClipToPadding(false);

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int gap = Ui.dp(AppsActivity.this, 12);
        int availW = screenW - Ui.dp(AppsActivity.this, 96);
        int tileW = Math.max(Ui.dp(AppsActivity.this, 110), (availW - (COLUMNS - 1) * gap) / COLUMNS);
        int rowW = COLUMNS * tileW + (COLUMNS - 1) * gap;

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                rowW, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.gravity = Gravity.CENTER_HORIZONTAL;

        TextView title = new TextView(this);
        title.setText(T.of("Все приложения"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(0xFFFFFFFF);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);

        root.addView(header, hlp);

        View divider = new View(this);
        divider.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(rowW, Ui.dp(AppsActivity.this, 1));
        dlp.gravity = Gravity.CENTER_HORIZONTAL;
        dlp.topMargin = Ui.dp(AppsActivity.this, 14);
        dlp.bottomMargin = Ui.dp(AppsActivity.this, 18);
        root.addView(divider, dlp);

        List<AppList.App> apps = AppList.launchers(this, true, prefs);
        LinearLayout row = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % COLUMNS == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        rowW, LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.gravity = Gravity.CENTER_HORIZONTAL;
                rlp.bottomMargin = gap;
                root.addView(row, rlp);
            }
            View card = tile(apps.get(i));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(tileW, Ui.dp(AppsActivity.this, 124));
            if (i % COLUMNS != COLUMNS - 1) clp.setMarginEnd(gap);
            row.addView(card, clp);
        }
        if (apps.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(T.of("Приложений не найдено"));
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            none.setTextColor(0xFF9C9CA6);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    rowW, LinearLayout.LayoutParams.WRAP_CONTENT);
            nlp.gravity = Gravity.CENTER_HORIZONTAL;
            root.addView(none, nlp);
        }

        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        screen.addView(scroller, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        setContentView(screen);

        if (!tiles.isEmpty()) {
            final View first = tiles.get(0);
            first.post(new Runnable() {
                @Override public void run() { first.requestFocus(); }
            });
        }
    }

    private View tile(final AppList.App app) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setFocusable(true);
        box.setClickable(true);
        box.setLongClickable(true);
        box.setPadding(Ui.dp(AppsActivity.this, 10), Ui.dp(AppsActivity.this, 12), Ui.dp(AppsActivity.this, 10), Ui.dp(AppsActivity.this, 12));
        box.setBackground(face(false));

        ImageView icon = new ImageView(this);
        Bitmap bmp = toBitmap(app.icon, Ui.dp(AppsActivity.this, 52));
        if (bmp != null) icon.setImageBitmap(bmp);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(AppsActivity.this, 52), Ui.dp(AppsActivity.this, 52));
        ilp.bottomMargin = Ui.dp(AppsActivity.this, 10);
        box.addView(icon, ilp);

        final TextView label = new TextView(this);
        label.setText(app.label);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        label.setTextColor(0xFFDCE2EA);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        box.addView(label, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                v.setElevation(focused ? Ui.dp(AppsActivity.this, 8) : 0);
                label.setTextColor(focused ? 0xFFFFFFFF : 0xFFDCE2EA);
            }
        });
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.recordAppLaunch(app.pkg);
                try {
                    startActivity(app.launch);
                } catch (Throwable e) {
                    android.util.Log.w("TVHISTORY", "launch app failed: " + app.pkg, e);
                }
            }
        });
        final long[] downAt = {0};
        box.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                downAt[0] = 0;
                showAppMenu(app, v);
                return true;
            }
        });
        box.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, android.view.KeyEvent event) {
                if (keyCode != android.view.KeyEvent.KEYCODE_DPAD_CENTER
                        && keyCode != android.view.KeyEvent.KEYCODE_ENTER) return false;
                if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) downAt[0] = android.os.SystemClock.elapsedRealtime();
                    if ((event.getFlags() & android.view.KeyEvent.FLAG_LONG_PRESS) != 0) {
                        downAt[0] = 0;
                        showAppMenu(app, v);
                        return true;
                    }
                    return false;
                }
                if (event.getAction() == android.view.KeyEvent.ACTION_UP) {
                    long started = downAt[0];
                    downAt[0] = 0;
                    if (started != 0 && android.os.SystemClock.elapsedRealtime() - started > 600) {
                        showAppMenu(app, v);
                        return true;
                    }
                }
                return false;
            }
        });
        tiles.add(box);
        return box;
    }

    private void showAppMenu(final AppList.App app, View anchor) {
        if (appMenuWindow != null && appMenuWindow.isShowing()) return;
        if (android.os.SystemClock.elapsedRealtime() < appMenuGuardUntil) return;
        final boolean onShelf = !prefs.appHidden().contains(app.pkg);
        String[] items = onShelf
                ? new String[]{T.of("Открыть"), T.of("О приложении"), T.of("Удалить")}
                : new String[]{T.of("Открыть"), T.of("Добавить на полку"),
                        T.of("О приложении"), T.of("Удалить")};
        final int[] actions = onShelf ? new int[]{0, 2, 3} : new int[]{0, 1, 2, 3};

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(AppsActivity.this, 8), Ui.dp(AppsActivity.this, 8), Ui.dp(AppsActivity.this, 8), Ui.dp(AppsActivity.this, 8));
        box.setBackground(Ui.roundStroke(0xF5181C24, Ui.dp(AppsActivity.this, 14), Ui.dp(AppsActivity.this, 1), 0x33FFFFFF));
        box.setElevation(Ui.dp(AppsActivity.this, 16));

        final android.widget.PopupWindow window = new android.widget.PopupWindow(
                box, Ui.dp(AppsActivity.this, 250), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        appMenuWindow = window;
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
        window.setOutsideTouchable(true);
        View first = null;
        for (int action = 0; action < items.length; action++) {
            final int selected = actions[action];
            TextView row = new TextView(this);
            row.setText(items[action]);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            row.setTextColor(0xFFEDF1F6);
            row.setFocusable(true);
            row.setClickable(true);
            row.setPadding(Ui.dp(AppsActivity.this, 16), Ui.dp(AppsActivity.this, 12), Ui.dp(AppsActivity.this, 16), Ui.dp(AppsActivity.this, 12));
            row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    v.setBackground(Ui.roundStroke(
                            focused ? 0xFF232F3D : 0x00000000,
                            Ui.dp(AppsActivity.this, 10),
                            Ui.dp(AppsActivity.this, focused ? 2 : 1),
                            focused ? Ui.accent(prefs) : 0x00000000));
                }
            });
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    window.dismiss();
                    runAppAction(app, selected);
                }
            });
            box.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (first == null) first = row;
        }

        final View dim = new View(this);
        dim.setBackgroundColor(0x80000000);
        dim.setFocusable(false);
        dim.setClickable(true);
        dim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { window.dismiss(); }
        });
        screen.addView(dim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        window.setOnDismissListener(new android.widget.PopupWindow.OnDismissListener() {
            @Override public void onDismiss() {
                screen.removeView(dim);
                if (appMenuWindow == window) appMenuWindow = null;
                appMenuGuardUntil = android.os.SystemClock.elapsedRealtime() + 350;
            }
        });
        window.showAsDropDown(anchor, 0, Ui.dp(AppsActivity.this, 6));
        if (first != null) first.requestFocus();
    }

    private void runAppAction(AppList.App app, int action) {
        if (action == 0) {
            prefs.recordAppLaunch(app.pkg);
            try {
                startActivity(app.launch);
            } catch (Throwable e) {
                android.util.Log.w("TVHISTORY", "launch app action failed: " + app.pkg, e);
            }
            return;
        }
        if (action == 1) {
            prefs.appHide(app.pkg, false);
            Toast.makeText(this, T.of("Добавлено на полку"), Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent;
        boolean uninstall = action != 2;
        if (!uninstall) {
            intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + app.pkg));
        } else {
            intent = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.pkg));
        }
        try {
            startActivity(intent);
        } catch (Throwable e) {
            if (uninstall) {
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + app.pkg)));
                    return;
                } catch (Throwable ignored) {}
            }
            Toast.makeText(this, T.of("Не удалось открыть"), Toast.LENGTH_SHORT).show();
        }
    }

    private Drawable face(boolean focused) {
        return Ui.roundStroke(
                focused ? 0xF224303D : 0xCC1E2430,
                Ui.dp(AppsActivity.this, 14),
                Ui.dp(AppsActivity.this, focused ? 2 : 1),
                focused ? Ui.accent(prefs) : 0x22FFFFFF);
    }

    private Bitmap toBitmap(Drawable drawable, int size) {
        if (drawable == null) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }
}
