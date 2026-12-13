package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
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

/** Every app installed on the box, in a grid: the card at the end of the apps row opens this. */
public class AppsActivity extends Activity {

    private static final int COLUMNS = 6;

    private Prefs prefs;
    private FrameLayout screen;
    private final java.util.List<View> tiles = new java.util.ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0E0E10);

        ScrollView scroller = new ScrollView(this);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(24), dp(48), dp(36));
        root.setClipChildren(false);
        root.setClipToPadding(false);

        TextView title = new TextView(this);
        title.setText(T.of("Все приложения"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTextColor(0xFFF2F2F5);
        title.setPadding(0, 0, 0, dp(16));
        root.addView(title);

        List<AppList.App> apps = AppList.launchers(this);
        LinearLayout row = null;
        for (int i = 0; i < apps.size(); i++) {
            if (i % COLUMNS == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                root.addView(row);
            }
            row.addView(tile(apps.get(i)));
        }
        if (apps.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(T.of("Приложений не найдено"));
            none.setTextColor(0xFF9C9CA6);
            root.addView(none);
        }

        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        screen.addView(scroller, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        setContentView(screen);

        if (!tiles.isEmpty()) tiles.get(0).requestFocus();
    }

    private View tile(final AppList.App app) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setFocusable(true);
        box.setClickable(true);
        box.setLongClickable(true);
        box.setPadding(dp(8), dp(10), dp(8), dp(10));
        box.setBackground(face(false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(150),
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(6), dp(10));
        box.setLayoutParams(lp);

        ImageView icon = new ImageView(this);
        Bitmap bmp = toBitmap(app.icon, dp(64));
        if (bmp != null) icon.setImageBitmap(bmp);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(64), dp(64));
        ilp.bottomMargin = dp(8);
        box.addView(icon, ilp);

        TextView label = new TextView(this);
        label.setText(app.label);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        label.setTextColor(0xFFCAC4CE);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(label, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) { v.setBackground(face(focused)); }
        });
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(app.launch);
                } catch (Throwable ignored) {
                }
            }
        });
        box.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                showAppMenu(app, v);
                return true;
            }
        });
        box.setOnKeyListener(new View.OnKeyListener() {
            private long downAt;

            @Override public boolean onKey(View v, int keyCode, android.view.KeyEvent event) {
                if (keyCode != android.view.KeyEvent.KEYCODE_DPAD_CENTER
                        && keyCode != android.view.KeyEvent.KEYCODE_ENTER) return false;
                if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) downAt = android.os.SystemClock.elapsedRealtime();
                    if ((event.getFlags() & android.view.KeyEvent.FLAG_LONG_PRESS) != 0) {
                        downAt = 0;
                        showAppMenu(app, v);
                        return true;
                    }
                    return false;
                }
                if (event.getAction() == android.view.KeyEvent.ACTION_UP && downAt != 0
                        && android.os.SystemClock.elapsedRealtime() - downAt > 600) {
                    downAt = 0;
                    showAppMenu(app, v);
                    return true;
                }
                return false;
            }
        });
        tiles.add(box);
        return box;
    }

    private void showAppMenu(final AppList.App app, View anchor) {
        final boolean onShelf = !prefs.appHidden().contains(app.pkg);
        String[] items = onShelf
                ? new String[]{T.of("Открыть"), T.of("О приложении"), T.of("Удалить")}
                : new String[]{T.of("Открыть"), T.of("Добавить на полку"),
                        T.of("О приложении"), T.of("Удалить")};
        final int[] actions = onShelf ? new int[]{0, 2, 3} : new int[]{0, 1, 2, 3};

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(0xF5181C24);
        glass.setCornerRadius(dp(14));
        glass.setStroke(dp(1), 0x33FFFFFF);
        box.setBackground(glass);
        box.setElevation(dp(16));

        final android.widget.PopupWindow window = new android.widget.PopupWindow(
                box, dp(250), ViewGroup.LayoutParams.WRAP_CONTENT, true);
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
            row.setPadding(dp(16), dp(12), dp(16), dp(12));
            row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    GradientDrawable shape = new GradientDrawable();
                    shape.setCornerRadius(dp(10));
                    shape.setColor(focused ? 0x552E8B9E : 0x00000000);
                    shape.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x00000000);
                    v.setBackground(shape);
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
            @Override public void onDismiss() { screen.removeView(dim); }
        });
        window.showAsDropDown(anchor, 0, dp(6));
        if (first != null) first.requestFocus();
    }

    private void runAppAction(AppList.App app, int action) {
        if (action == 0) {
            try { startActivity(app.launch); } catch (Throwable ignored) {}
            return;
        }
        if (action == 1) {
            prefs.appHide(app.pkg, false);
            Toast.makeText(this, T.of("Добавлено на полку"), Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent;
        if (action == 2) {
            intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + app.pkg));
        } else {
            intent = new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:" + app.pkg));
        }
        try {
            startActivity(intent);
        } catch (Throwable e) {
            Toast.makeText(this, T.of("Не удалось открыть"), Toast.LENGTH_SHORT).show();
        }
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(12));
        d.setColor(focused ? 0x1AFFFFFF : 0x00000000);
        d.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x333F3E46);
        return d;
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

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
