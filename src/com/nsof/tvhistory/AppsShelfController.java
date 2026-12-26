package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** App shelf controller: tiles, badge counter, long-OK context menu, and tile reordering mode. */
final class AppsShelfController {

    interface Host {
        Activity activity();
        Prefs prefs();
        FrameLayout frame();
        Handler handler();
        ScrollView scroller();
        Panel details();
        boolean isBuilding();
        boolean isSuppressAppSelect();
        void cancelPendingSelect();
        void scheduleSelectApp(String pkg);
        void onAllAppsClicked();
        void onAppHidden();
        void onFirstFocusable(View v);
        void setFocusAppPkg(String pkg);
    }

    private final Host host;
    private final Map<String, View> appTiles = new HashMap<>();
    private final Map<String, Drawable> appIcons = new HashMap<>();
    private final Map<String, View[]> appArrows = new HashMap<>();
    private final Map<String, String> appLabels = new HashMap<>();
    private TextView appBadge;
    private View allAppsView;
    private Row allAppsRow;
    private String firstAppPkg;
    private String lastFocusedAppPkg;
    private boolean lastFocusedAllApps;
    /** The tile picked up for reordering: arrows move it, OK puts it down. */
    private String movePkg;
    private boolean moveOkDown;
    private long moveGuardUntil;
    private PopupWindow appMenuWindow;
    private long appMenuGuardUntil;
    private int appScrollVersion;

    AppsShelfController(Host host) {
        this.host = host;
    }

    boolean isMoving() {
        return movePkg != null;
    }

    boolean cancelMoveIfActive() {
        if (movePkg == null) return false;
        endMove();
        return true;
    }

    boolean handleMoveKey(KeyEvent event) {
        int code = event.getKeyCode();
        if (movePkg != null) {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT
                    || code == KeyEvent.KEYCODE_DPAD_RIGHT
                    || isOkKey(code)) {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) moveApp(movePkg, -1);
                } else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN) moveApp(movePkg, 1);
                } else if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) moveOkDown = true;
                } else if (event.getAction() == KeyEvent.ACTION_UP && moveOkDown) {
                    endMove();
                }
                return true;
            }
        } else if (isOkKey(code) && SystemClock.elapsedRealtime() < moveGuardUntil) {
            return true;
        }
        return false;
    }

    boolean isInAppsRow(View v) {
        return Ui.isDescendant(allAppsRow, v);
    }

    View tileOf(String pkg) {
        return pkg == null ? null : appTiles.get(pkg);
    }

    Drawable iconOf(String pkg) {
        return pkg == null ? null : appIcons.get(pkg);
    }

    String labelOf(String pkg) {
        return pkg == null ? null : appLabels.get(pkg);
    }

    boolean hasTile(String pkg) {
        return pkg != null && appTiles.containsKey(pkg);
    }

    View allAppsView() {
        return allAppsView;
    }

    String firstAppPkg() {
        return firstAppPkg;
    }

    String lastFocusedAppPkg() {
        return lastFocusedAppPkg;
    }

    boolean lastFocusedAllApps() {
        return lastFocusedAllApps;
    }

    void setLastFocusedApp(String pkg, boolean allApps) {
        this.lastFocusedAppPkg = pkg;
        this.lastFocusedAllApps = allApps;
    }

    /** The first shelf is the box itself: the apps, with "all apps" as the last tile. */
    void addAppsRow(LinearLayout root) {
        Activity act = host.activity();
        final Prefs prefs = host.prefs();
        appTiles.clear();
        appIcons.clear();
        appArrows.clear();
        appLabels.clear();
        firstAppPkg = null;
        allAppsView = null;
        allAppsRow = null;
        final List<AppList.App> apps = AppList.launchers(act, false, prefs);
        if (apps.isEmpty()) return;

        LinearLayout block = new LinearLayout(act);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setClipChildren(false);
        block.setClipToPadding(false);
        // Apps use the full screen width; the three-card limit belongs only to the movie shelves.
        LinearLayout.LayoutParams blockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blockLp.topMargin = Ui.dp(act, 18);
        block.setLayoutParams(blockLp);
        root.addView(block);

        TextView title = new TextView(act);
        title.setText(T.of("Приложения"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setTextColor(0xFF94A3B8);
        title.setAllCaps(true);
        title.setLetterSpacing(0.08f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(Ui.dp(act, 6), Ui.dp(act, 10), 0, Ui.dp(act, 8));
        title.setLayoutParams(hlp);
        block.addView(title);

        Row row = new Row(act);
        allAppsRow = row;
        // Set step so align() snaps the row to tile boundaries and the tiles do not jump.
        row.setStep(Ui.dp(act, 196) + Ui.dp(act, 10));
        row.setHorizontalScrollBarEnabled(false);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = Ui.dp(act, 14);
        row.setLayoutParams(rlp);
        LinearLayout line = new LinearLayout(act);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setClipChildren(false);
        row.addView(line, new HorizontalScrollView.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        block.addView(row);

        for (final AppList.App app : apps) {
            if (firstAppPkg == null) firstAppPkg = app.pkg;
            line.addView(appTile(app.pkg, app.label, app.icon, new Runnable() {
                @Override public void run() {
                    prefs.recordAppLaunch(app.pkg);
                    try {
                        host.activity().startActivity(app.launch);
                    } catch (Throwable e) {
                        Log.w("TVHISTORY", "launch app tile failed: " + app.pkg, e);
                    }
                }
            }));
        }
        line.addView(appTile(null, T.of("Все приложения"), null, new Runnable() {
            @Override public void run() { host.onAllAppsClicked(); }
        }));
        allAppsView = line.getChildAt(line.getChildCount() - 1);
        row.setPadding(0, 0, Ui.dp(act, 2), 0);

        appBadge = new TextView(act);
        appBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        appBadge.setTextColor(0xFF7FD8C9);
        appBadge.setPadding(Ui.dp(act, 6), Ui.dp(act, 10), 0, Ui.dp(act, 18));
        appBadge.setVisibility(View.GONE);
        block.addView(appBadge);
    }

    /** "История • N · Избранное • M" for the app in focus, the way the mockup shows it. */
    void updateBadge(String pkg, List<ShelfModel.Shelf> shelves) {
        if (appBadge == null) return;
        if (pkg == null) {
            appBadge.setVisibility(View.GONE);
            return;
        }
        int history = 0;
        int favourites = 0;
        for (ShelfModel.Shelf shelf : shelves) {
            if (shelf.continueShelf) {
                for (Card.Item item : shelf.items) if (pkg.equals(item.pkg)) history++;
            } else if (("app:" + pkg).equals(shelf.id)) {
                favourites += shelf.items.size();
            }
        }
        if (history == 0 && favourites == 0) {
            appBadge.setVisibility(View.GONE);
            return;
        }
        // A zero counter fades: the line stays readable without shouting "0".
        String left = T.of("История") + " • " + history;
        String right = T.of("Избранное") + " • " + favourites;
        String gap = "    ";
        SpannableStringBuilder line = new SpannableStringBuilder(left + gap + right);
        int accent = Ui.accent(host.prefs());
        line.setSpan(new ForegroundColorSpan(history > 0 ? accent : 0x4DFFFFFF),
                0, left.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        line.setSpan(new ForegroundColorSpan(favourites > 0 ? accent : 0x4DFFFFFF),
                left.length() + gap.length(), line.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        appBadge.setText(line);
        appBadge.setVisibility(View.VISIBLE);
    }

    void keepAllAppsVisible(final View target) {
        if (target != allAppsView || allAppsRow == null) return;
        allAppsRow.post(new Runnable() {
            @Override public void run() { allAppsRow.fullScroll(View.FOCUS_RIGHT); }
        });
    }

    void centerAppTile(String pkg) {
        if (movePkg != null) return;
        final View tile = pkg == null ? null : appTiles.get(pkg);
        if (tile == null) return;
        final int mine = ++appScrollVersion;
        final Activity act = host.activity();
        tile.post(new Runnable() {
            @Override public void run() {
                if (mine != appScrollVersion) return;
                View line = tile.getParent() instanceof View ? (View) tile.getParent() : null;
                View row = line != null && line.getParent() instanceof View ? (View) line.getParent() : null;
                if (!(row instanceof HorizontalScrollView)) return;
                HorizontalScrollView strip = (HorizontalScrollView) row;
                View content = strip.getChildCount() > 0 ? strip.getChildAt(0) : null;
                int width = strip.getWidth();
                int max = content == null ? 0 : Math.max(0, content.getWidth() - width);
                int step = Ui.dp(act, 196) + Ui.dp(act, 10);
                int ideal = tile.getLeft() + tile.getWidth() / 2 - width / 2;
                int lo = Math.max(0, tile.getRight() - width);
                int hi = Math.min(max, Math.max(0, tile.getLeft()));
                int snapped = Math.round((float) Math.max(0, ideal) / step) * step;
                if (snapped < lo) snapped = ((lo + step - 1) / step) * step;
                if (snapped > hi) snapped = hi;
                int x = Math.max(0, Math.min(snapped, max));
                if (Math.abs(x - strip.getScrollX()) > Ui.dp(act, 2)) strip.smoothScrollTo(x, 0);
            }
        });
    }

    void showArrows(String pkg, boolean visible) {
        View[] arrows = appArrows.get(pkg);
        if (arrows == null) return;
        for (View arrow : arrows) arrow.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    /** Long OK on an app tile: a small transparent menu right under the tile. */
    private void showAppMenu(final String pkg, String label, View anchor) {
        if (movePkg != null || SystemClock.elapsedRealtime() < moveGuardUntil) return;
        if (appMenuWindow != null && appMenuWindow.isShowing()) return;
        if (SystemClock.elapsedRealtime() < appMenuGuardUntil) return;
        final Activity act = host.activity();
        final FrameLayout frame = host.frame();
        try {
            LinearLayout box = new LinearLayout(act);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(Ui.dp(act, 8), Ui.dp(act, 8), Ui.dp(act, 8), Ui.dp(act, 8));
            box.setBackground(Ui.roundStroke(0xF5181C24, Ui.dp(act, 14), Ui.dp(act, 1), 0x33FFFFFF));   // 96%: nothing shows through the menu
            box.setElevation(Ui.dp(act, 16));

            String[] items = {T.of("Переместить"), T.of("Скрыть с полки"),
                    T.of("О приложении"), T.of("Удалить")};
            final PopupWindow window = new PopupWindow(
                    box, Ui.dp(act, 210), ViewGroup.LayoutParams.WRAP_CONTENT, true);
            appMenuWindow = window;
            window.setBackgroundDrawable(new ColorDrawable(0x00000000));
            window.setOutsideTouchable(true);

            View first = null;
            for (final String item : items) {
                TextView row = new TextView(act);
                row.setText(item);
                row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                row.setTextColor(0xFFEDF1F6);
                row.setFocusable(true);
                row.setClickable(true);
                row.setPadding(Ui.dp(act, 16), Ui.dp(act, 12), Ui.dp(act, 16), Ui.dp(act, 12));
                row.setBackgroundColor(0x00000000);
                row.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                    @Override public void onFocusChange(View v, boolean focused) {
                        v.setBackground(Ui.roundStroke(
                                focused ? 0x552E8B9E : 0x00000000,
                                Ui.dp(act, 10),
                                Ui.dp(act, focused ? 2 : 1),
                                focused ? 0xFF4CC9F0 : 0x00000000));
                    }
                });
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        window.dismiss();
                        if (item.equals(T.of("Переместить"))) beginMove(pkg);
                        else if (item.equals(T.of("Скрыть с полки"))) hideApp(pkg);
                        else openAppSettings(pkg, item.equals(T.of("Удалить")));
                    }
                });
                box.addView(row);
                if (first == null) first = row;
            }

            final View dim = new View(act);
            dim.setBackgroundColor(0x80000000);
            dim.setFocusable(false);
            dim.setClickable(true);
            dim.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { window.dismiss(); }
            });
            frame.addView(dim, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            window.setOnDismissListener(new PopupWindow.OnDismissListener() {
                @Override public void onDismiss() {
                    frame.removeView(dim);
                    if (appMenuWindow == window) appMenuWindow = null;
                    appMenuGuardUntil = SystemClock.elapsedRealtime() + 350;
                }
            });
            window.showAsDropDown(anchor, 0, Ui.dp(act, 6));
            if (first != null) first.requestFocus();
        } catch (Throwable e) {
            Log.w("TVHISTORY", "app menu failed", e);
        }
    }

    /** Move mode: the tile is picked up, the arrows shuffle it, OK puts it down. */
    private void beginMove(String pkg) {
        hideAllArrows();
        moveOkDown = false;
        moveGuardUntil = 0;
        movePkg = pkg;
        host.setFocusAppPkg(pkg);
        View tile = appTiles.get(pkg);
        if (tile != null) {
            tile.setBackground(tileFace(host.activity(), host.prefs(), true));
            tile.requestFocus();
        }
        showArrows(pkg, true);
    }

    private void hideAllArrows() {
        for (View[] arrows : appArrows.values()) {
            for (View arrow : arrows) arrow.setVisibility(View.GONE);
        }
    }

    private void endMove() {
        // The order was saved on every step; putting the tile down must not rebuild (the row would
        // be recreated under the finger and the held OK would fire the menu again).
        hideAllArrows();
        moveOkDown = false;
        moveGuardUntil = SystemClock.elapsedRealtime() + 450;
        movePkg = null;
    }

    /** Shuffles the tile inside its row without rebuilding the row: the focus stays put. */
    private void moveApp(String pkg, int delta) {
        final View tile = appTiles.get(pkg);
        if (tile == null || !(tile.getParent() instanceof LinearLayout)) return;
        LinearLayout line = (LinearLayout) tile.getParent();
        int from = line.indexOfChild(tile);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= line.getChildCount()) return;
        if (!(line.getChildAt(to).getTag() instanceof String)) return;
        line.removeViewAt(from);
        line.addView(tile, to);

        List<String> order = new ArrayList<>();
        for (int i = 0; i < line.getChildCount(); i++) {
            Object tag = line.getChildAt(i).getTag();
            if (tag instanceof String) order.add((String) tag);
        }
        // Keep the apps hidden from this row (and not seen at all) at the end of the order.
        for (AppList.App app : AppList.launchers(host.activity(), true, host.prefs())) {
            if (!order.contains(app.pkg)) order.add(app.pkg);
        }
        host.prefs().appOrder(order);
        tile.requestFocus();
        // Keep the moving tile in view: at the edge of the row it used to slide out of sight.
        if (line.getParent() instanceof HorizontalScrollView) {
            final HorizontalScrollView strip = (HorizontalScrollView) line.getParent();
            strip.post(new Runnable() {
                @Override public void run() {
                    int target = tile.getLeft() + tile.getWidth() / 2 - strip.getWidth() / 2;
                    strip.smoothScrollTo(Math.max(0, target), 0);
                }
            });
        }
    }

    private void hideApp(String pkg) {
        host.prefs().appHide(pkg, true);
        host.onAppHidden();
    }

    private void openAppSettings(String pkg, boolean uninstall) {
        Activity act = host.activity();
        Intent intent = uninstall
                ? new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:" + pkg))
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + pkg));
        try {
            act.startActivity(intent);
        } catch (Throwable e) {
            Toast.makeText(act, T.of("Не удалось открыть"), Toast.LENGTH_SHORT).show();
        }
    }

    private View appTile(final String pkg, final String label, Drawable icon, final Runnable action) {
        final Activity act = host.activity();
        // A wide tile, as on the reference: the brand mark on the left, the name beside it.
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setFocusable(true);
        box.setClickable(true);
        box.setLongClickable(true);
        box.setPadding(Ui.dp(act, 14), Ui.dp(act, 10), Ui.dp(act, 14), Ui.dp(act, 10));
        box.setBackground(tileFace(act, host.prefs(), false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(act, 196), Ui.dp(act, 96));
        lp.rightMargin = Ui.dp(act, 10);
        box.setLayoutParams(lp);

        ImageView art = new ImageView(act);
        if (icon != null) {
            Bitmap bmp = drawableToBitmap(icon, Ui.dp(act, 46));
            if (bmp != null) art.setImageBitmap(bmp);
        } else {
            art.setImageResource(R.drawable.icon);
        }
        TextView leftEdge = new TextView(act);
        leftEdge.setText("◀");
        leftEdge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        leftEdge.setTextColor(0xFF4CC9F0);
        leftEdge.setVisibility(View.GONE);
        leftEdge.setPadding(0, 0, Ui.dp(act, 8), 0);
        box.addView(leftEdge, 0);

        box.addView(art, new LinearLayout.LayoutParams(Ui.dp(act, 46), Ui.dp(act, 46)));

        TextView name = new TextView(act);
        name.setText(label);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        name.setTextColor(0xFFE7EBF1);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        nlp.leftMargin = Ui.dp(act, 12);
        box.addView(name, nlp);

        // Arrows that appear while the tile is picked up for moving.
        TextView left = new TextView(act);
        left.setText("◀");
        left.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        left.setTextColor(0xFF4CC9F0);
        left.setVisibility(View.GONE);
        left.setPadding(0, 0, Ui.dp(act, 8), 0);
        box.addView(left);

        TextView right = new TextView(act);
        right.setText("▶");
        right.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        right.setTextColor(0xFF4CC9F0);
        right.setVisibility(View.GONE);
        right.setPadding(Ui.dp(act, 8), 0, 0, 0);
        box.addView(right);

        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(tileFace(act, host.prefs(), focused));
                if (focused) {
                    if (pkg != null) {
                        lastFocusedAppPkg = pkg;
                        lastFocusedAllApps = false;
                    } else {
                        lastFocusedAllApps = true;
                    }
                }
                Panel details = host.details();
                if (focused && details != null) details.hide();
                ScrollView scroller = host.scroller();
                if (focused && scroller != null && scroller.getScrollY() > 0) {
                    scroller.smoothScrollTo(0, 0);
                }
                host.cancelPendingSelect();
                if (focused && !host.isBuilding() && !host.isSuppressAppSelect() && pkg != null) {
                    host.scheduleSelectApp(pkg);
                }
            }
        });
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (movePkg != null || SystemClock.elapsedRealtime() < moveGuardUntil) return;
                action.run();
            }
        });
        if (pkg != null) {
            final long[] downAt = {0};
            box.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (movePkg != null || SystemClock.elapsedRealtime() < moveGuardUntil) {
                        downAt[0] = 0;
                        return true;
                    }
                    if (appMenuWindow != null && appMenuWindow.isShowing()) {
                        downAt[0] = 0;
                        return true;
                    }
                    downAt[0] = 0;
                    showAppMenu(pkg, label, v);
                    return true;
                }
            });
            // A held OK: remotes report the hold through timing, not always through the flag.
            box.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                    if (!isOkKey(keyCode)) return false;
                    if (movePkg != null || SystemClock.elapsedRealtime() < moveGuardUntil) {
                        downAt[0] = 0;
                        return true;
                    }
                    if (appMenuWindow != null && appMenuWindow.isShowing()) {
                        downAt[0] = 0;
                        return true;
                    }
                    if (event.getAction() == KeyEvent.ACTION_DOWN) {
                        if (event.getRepeatCount() == 0) downAt[0] = SystemClock.elapsedRealtime();
                        if ((event.getFlags() & KeyEvent.FLAG_LONG_PRESS) != 0) {
                            downAt[0] = 0;
                            showAppMenu(pkg, label, v);
                            return true;
                        }
                        return false;
                    }
                    if (event.getAction() == KeyEvent.ACTION_UP) {
                        long started = downAt[0];
                        downAt[0] = 0;
                        if (started != 0 && SystemClock.elapsedRealtime() - started > 600) {
                            showAppMenu(pkg, label, v);
                            return true;
                        }
                    }
                    return false;
                }
            });
        }
        if (pkg != null) {
            box.setTag(pkg);
            appTiles.put(pkg, box);
            appLabels.put(pkg, label);
            if (icon != null) appIcons.put(pkg, icon);
            appArrows.put(pkg, new View[]{leftEdge, right});
        }
        host.onFirstFocusable(box);
        return box;
    }

    private static Bitmap drawableToBitmap(Drawable drawable, int size) {
        if (drawable == null) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    static boolean isOkKey(int code) {
        return code == KeyEvent.KEYCODE_DPAD_CENTER
                || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER
                || code == KeyEvent.KEYCODE_BUTTON_A;
    }

    /** Frosted dark glass roles: focus is an accent-outlined glass surface, text stays bright. */
    static GradientDrawable tileFace(Context ctx, Prefs prefs, boolean focused) {
        return Ui.roundStroke(
                focused ? 0xEB222A36 : 0xBA181C24,
                Ui.dp(ctx, 12),
                Ui.dp(ctx, focused ? 2 : 1),
                focused ? Ui.accent(prefs) : 0x24FFFFFF);
    }
}
