package com.nsof.tvhistory;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.ContentObserver;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The launcher home screen: coordinates HeaderBar, AppsShelfController, ShelfModel,
 * ShelfRenderer, and Panel while owning lifecycle, observers, focus routing, and scrolling.
 */
public class MainActivity extends Activity {

    private static final String PERM = "android.permission.READ_TV_LISTINGS";

    private Prefs prefs;
    private HideStore hideStore;
    private PosterStore posterStore;
    private ScrollView scroller;
    private LinearLayout root;
    private View firstCard;

    private final List<ShelfModel.Shelf> shelves = new ArrayList<>();
    private HeaderBar headerBar;
    private Panel details;
    private View headerView;
    private ImageView wallpaperView;
    private View wallpaperScrim;
    private AppsShelfController appsShelf;
    private ShelfRenderer shelfRenderer;

    /** The app whose shelves are shown; null means every shelf. */
    private String selectedPkg;
    private String focusAppPkg;
    private boolean building;
    /** A focus given by the code is not the viewer choosing an app. */
    private boolean suppressAppSelect;
    /** Quick passes over the tiles must not rebuild the shelves on every step. */
    private Runnable pendingSelect;
    private int verticalScrollVersion;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateClock();
            showWeather();
            clockHandler.postDelayed(this, 20_000);
        }
    };
    private FrameLayout frame;
    /** Where the focus must land after a rebuild: the card that was opened. */
    private String returnShelfId;
    private int returnIndex = -1;
    /** Set when the title page is opened: coming back must not rebuild the shelves. */
    private boolean skipRebuildOnce;
    private final Map<String, ApplicationInfo> appCache = new LinkedHashMap<>();

    private View focusAfterRebuild;
    private boolean returnToAllApps;
    private boolean initialFocusDone;
    private boolean resumed;
    private boolean tvListingsPermAsked;
    private boolean livePrefsNeedRebuild;
    private boolean livePrefsPending;
    private final Runnable livePrefsApply = new Runnable() {
        @Override public void run() {
            boolean full = livePrefsNeedRebuild;
            livePrefsNeedRebuild = false;
            livePrefsPending = false;
            if (isFinishing()) return;
            if (full) {
                T.init(prefs);
                updateClock();
                updateHeaderPrefs();
                showWeather();
                if (details != null) details.applyPrefs(prefs);
                paintWallpaper();
                rebuild();
            } else {
                updateHeaderPrefs();
                showWeather();
                if (details != null) details.applyPrefs(prefs);
                paintWallpaper();
            }
        }
    };

    /** Keys that belong strictly to Search / Detail / background internals and must never touch Home. */
    private static boolean isIgnoredHomePref(String key) {
        return key.equals("default_bg_refresh")
                || key.equals("geo_ts")
                || key.equals("search_scope")
                || key.equals("search_bg")
                || key.equals("search_year")
                || key.equals("blocked_search_apps")
                || key.equals("allowed_search_apps")
                || key.equals("plex_token")
                || key.equals("plex_client_id")
                || key.equals("show_detail_genres")
                || key.equals("click_opens_service")
                || key.equals("check_updates")
                || key.equals("last_update_check")
                || key.equals("good_api_base")
                || key.equals("meta_ttl_days")
                || key.equals("image_cache_mb")
                || key.startsWith("app_launches_");
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
                    if (key == null || resumed || isFinishing()) return;
                    if (isIgnoredHomePref(key)) return;
                    boolean light = key.equals("show_weather")
                            || key.startsWith("weather_")
                            || key.startsWith("geo_")
                            || key.equals("tv_inputs_mode")
                            || key.equals("show_search")
                            || key.equals("default_bg_theme")
                            || key.equals("wallpaper_ver")
                            || key.equals("backdrop_dim")
                            || key.equals("show_backdrop")
                            || key.equals("show_tmdb")
                            || key.equals("show_imdb")
                            || key.equals("show_rt")
                            || key.equals("show_meta")
                            || key.equals("show_panel_genres")
                            || key.equals("omdb_key")
                            || key.startsWith("tmdb_");
                    if (!light) livePrefsNeedRebuild = true;
                    livePrefsPending = true;
                    clockHandler.removeCallbacks(livePrefsApply);
                    clockHandler.postDelayed(livePrefsApply, 60);
                }
            };
    private TvInputManager tvInputManager;
    private final TvInputManager.TvInputCallback tvInputCallback =
            new TvInputManager.TvInputCallback() {
                @Override public void onInputAdded(String inputId) {
                    clockHandler.post(new Runnable() {
                        @Override public void run() { updateHeaderPrefs(); }
                    });
                }

                @Override public void onInputRemoved(String inputId) {
                    clockHandler.post(new Runnable() {
                        @Override public void run() { updateHeaderPrefs(); }
                    });
                }
            };
    private final Runnable listingsReload = new Runnable() {
        @Override public void run() {
            if (!resumed || appsShelf.isMoving()) return;
            View cur = getCurrentFocus();
            if (cur != null && cur.getTag() instanceof String && appsShelf.hasTile((String) cur.getTag())) {
                focusAppPkg = (String) cur.getTag();
            }
            rebuild();
        }
    };
    private final ContentObserver listingsObserver =
            new ContentObserver(clockHandler) {
                @Override public void onChange(boolean selfChange) {
                    clockHandler.removeCallbacks(listingsReload);
                    clockHandler.postDelayed(listingsReload, 800);
                }
            };

    private static final class ShelfScrollView extends ScrollView {
        ShelfScrollView(Context context) {
            super(context);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int fromY = getScrollY();
            super.onLayout(changed, l, t, r, b);
            if (findFocus() instanceof Card) {
                // ScrollView may defer its automatic focus scroll until this layout pass.
                scrollTo(0, fromY);
            }
        }

        @Override public void requestChildFocus(View child, View focused) {
            int fromY = getScrollY();
            super.requestChildFocus(child, focused);
            if (focused instanceof Card) {
                // Card focus owns the final centered position. Cancel the system's preliminary jump;
                // the pending smooth scroll then starts from the position currently on screen.
                scrollTo(0, fromY);
            }
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);
        hideStore = new HideStore(this);
        posterStore = new PosterStore(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 48), 0, Ui.dp(this, 48),
                getResources().getDisplayMetrics().heightPixels / 2);
        root.setClipChildren(false);       // a focused card grows, the frame must not be cut
        root.setClipToPadding(false);

        scroller = new ShelfScrollView(this);
        // Transparent: the backdrop of the focused title is painted behind the shelves.
        scroller.setBackgroundColor(0x00000000);
        scroller.setFocusable(false);
        // The list must not paint over the header when it scrolls under it.
        scroller.setClipChildren(true);
        scroller.setClipToPadding(true);
        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        frame = new FrameLayout(this);
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF12151C, 0xFF0D1015});
        frame.setBackground(base);
        final FrameLayout.LayoutParams scrollerLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        scrollerLp.topMargin = Ui.dp(this, 150);
        frame.addView(scroller, scrollerLp);
        // The wallpaper sits under everything; the detail backdrop covers it while a card is in focus.
        wallpaperView = new ImageView(this);
        wallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(wallpaperView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        wallpaperScrim = new View(this);
        wallpaperScrim.setBackgroundColor(0xB30E0E10);
        wallpaperScrim.setVisibility(View.GONE);
        frame.addView(wallpaperScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        details = new Panel(this, frame);
        details.setListener(new Panel.Listener() {
            @Override public void onPanelVisible(final boolean visible) {}
        });
        details.placeAbove(scroller);

        appsShelf = new AppsShelfController(new AppsShelfController.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public Prefs prefs() { return prefs; }
            @Override public FrameLayout frame() { return frame; }
            @Override public Handler handler() { return clockHandler; }
            @Override public ScrollView scroller() { return scroller; }
            @Override public Panel details() { return details; }
            @Override public boolean isBuilding() { return building; }
            @Override public boolean isSuppressAppSelect() { return suppressAppSelect; }
            @Override public void cancelPendingSelect() { MainActivity.this.cancelPendingSelect(); }
            @Override public void scheduleSelectApp(final String pkg) {
                pendingSelect = new Runnable() {
                    @Override public void run() {
                        pendingSelect = null;
                        selectApp(pkg);
                    }
                };
                clockHandler.postDelayed(pendingSelect, 220);
            }
            @Override public void onAllAppsClicked() {
                returnToAllApps = true;
                startActivity(new Intent(MainActivity.this, AppsActivity.class));
            }
            @Override public void onAppHidden() { rebuild(); }
            @Override public void onFirstFocusable(View v) {
                if (firstCard == null) firstCard = v;
            }
            @Override public void setFocusAppPkg(String pkg) { focusAppPkg = pkg; }
        });

        shelfRenderer = new ShelfRenderer(new ShelfRenderer.Host() {
            @Override public Activity activity() { return MainActivity.this; }
            @Override public Prefs prefs() { return prefs; }
            @Override public HideStore hideStore() { return hideStore; }
            @Override public PosterStore posterStore() { return posterStore; }
            @Override public Panel details() { return details; }
            @Override public Drawable appIcon(String pkg) { return appsShelf.iconOf(pkg); }
            @Override public void onCardClick(Card.Item item) { open(item); }
            @Override public void onCardFocused(Card card, Card.Item item) {
                details.show(item);
                centerCardVertically(card);
            }
            @Override public void onFirstFocusable(View v) {
                if (firstCard == null) firstCard = v;
            }
            @Override public void onRebuildNeeded() { rebuild(); }
        });

        headerBar = new HeaderBar(this, prefs, new HeaderBar.Actions() {
            @Override public void onSearch() {
                markReturnToAppsTile();
                skipRebuildOnce = true;
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
            }
            @Override public void onTvInputs() { openLiveTv(); }
            @Override public void onSystemSettings() { openSystemSettings(); }
            @Override public void onSettings() {
                markReturnToAppsTile();
                skipRebuildOnce = true;
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
            @Override public void onButtonFocused() {
                cancelPendingSelect();
                if (details != null) details.hide();
            }
            @Override public void onHeightChanged() {
                if (headerView != null && scroller != null) {
                    headerView.post(new Runnable() {
                        @Override public void run() {
                            int h = headerView.getHeight();
                            if (h > 0 && scroller.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) scroller.getLayoutParams();
                                if (lp.topMargin != h) {
                                    lp.topMargin = h;
                                    scroller.setLayoutParams(lp);
                                }
                            }
                        }
                    });
                }
            }
        });
        final View header = headerBar.root;
        headerView = header;
        // Soft top scrim: scrolled shelves are already clipped at scrollerLp.topMargin, so the
        // right side of the header stays translucent and lets the backdrop shine behind the pills.
        GradientDrawable fade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB80D1015, 0x700D1015, 0x000D1015});
        header.setBackground(fade);
        frame.addView(header, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        header.post(new Runnable() {
            @Override public void run() {
                if (header.getHeight() > 0) {
                    scrollerLp.topMargin = header.getHeight();
                    scroller.setLayoutParams(scrollerLp);
                }
            }
        });
        setContentView(frame);
        clockHandler.postDelayed(tick, 20_000);
        prefs.register(prefListener);
        try {
            tvInputManager = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
            if (tvInputManager != null) {
                tvInputManager.registerCallback(tvInputCallback, clockHandler);
            }
        } catch (Throwable e) {
            Log.w("TVHISTORY", "register tv input callback failed", e);
        }
        try {
            ContentResolver cr = getContentResolver();
            cr.registerContentObserver(Uri.parse(ProgramStore.WATCH_NEXT), true, listingsObserver);
            cr.registerContentObserver(Uri.parse(ProgramStore.PREVIEW), true, listingsObserver);
        } catch (Throwable e) {
            Log.w("TVHISTORY", "register listings observer failed", e);
        }
    }

    @Override protected void onDestroy() {
        clockHandler.removeCallbacks(tick);
        clockHandler.removeCallbacks(listingsReload);
        clockHandler.removeCallbacks(livePrefsApply);
        try {
            prefs.unregister(prefListener);
        } catch (Throwable e) {
            Log.w("TVHISTORY", "unregister pref listener failed", e);
        }
        try {
            if (tvInputManager != null) tvInputManager.unregisterCallback(tvInputCallback);
        } catch (Throwable e) {
            Log.w("TVHISTORY", "unregister tv input callback failed", e);
        }
        try {
            getContentResolver().unregisterContentObserver(listingsObserver);
        } catch (Throwable e) {
            Log.w("TVHISTORY", "unregister listings observer failed", e);
        }
        super.onDestroy();
    }

    @Override protected void onPause() {
        resumed = false;
        clockHandler.removeCallbacks(listingsReload);
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || initialFocusDone || firstCard == null) return;
        initialFocusDone = true;
        View cur = getCurrentFocus();
        if (cur == null || (headerBar != null && headerBar.isButton(cur))) {
            restoreFocus(firstCard, selectedPkg, false);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        T.init(prefs);   // the interface language may have been changed in the settings panel
        if (!tvListingsPermAsked && checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED) {
            tvListingsPermAsked = true;
            requestPermissions(new String[]{PERM}, 1);
        }
        updateClock();
        if (details != null) details.applyPrefs(prefs);
        updateHeaderPrefs();
        showWeather();
        paintWallpaper();
        if (skipRebuildOnce) {
            skipRebuildOnce = false;
            if (livePrefsPending) {
                clockHandler.removeCallbacks(livePrefsApply);
                livePrefsApply.run();
                return;
            }
            if (returnToAllApps) {
                returnToAllApps = false;
                View all = appsShelf.allAppsView();
                if (all != null) restoreFocus(all, null, false);
            } else if (focusAppPkg != null) {
                String pkg = focusAppPkg;
                focusAppPkg = null;
                View tile = appsShelf.tileOf(pkg);
                if (tile != null) restoreFocus(tile, pkg, false);
            }
            return;
        }
        rebuild();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] g) {
        super.onRequestPermissionsResult(code, p, g);
        rebuild();
    }

    private void cancelPendingSelect() {
        if (pendingSelect != null) {
            clockHandler.removeCallbacks(pendingSelect);
            pendingSelect = null;
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (appsShelf.handleMoveKey(event)) return true;
        int code = event.getKeyCode();
        if (event.getAction() == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_DOWN) {
            View focus = getCurrentFocus();
            if (headerBar != null && headerBar.isButton(focus)) {
                cancelPendingSelect();
                View all = appsShelf.allAppsView();
                if (appsShelf.lastFocusedAllApps() && all != null) {
                    all.requestFocus();
                    appsShelf.keepAllAppsVisible(all);
                    return true;
                }
                String lastPkg = appsShelf.lastFocusedAppPkg();
                View tile = appsShelf.tileOf(lastPkg);
                if (tile != null) {
                    if (!lastPkg.equals(selectedPkg)) selectApp(lastPkg);
                    tile.requestFocus();
                    appsShelf.centerAppTile(lastPkg);
                    return true;
                }
            } else if (appsShelf.isInAppsRow(focus)) {
                cancelPendingSelect();
                if (focus.getTag() instanceof String) {
                    String pkg = (String) focus.getTag();
                    if (!pkg.equals(selectedPkg)) selectApp(pkg);
                }
                View first = shelfRenderer.firstTopShelfCard(root);
                if (first != null) first.requestFocus();
                // Always consume Down from the apps row: if the selected app has no shelves,
                // ScrollView must not scroll the ПРИЛОЖЕНИЯ header off-screen.
                return true;
            } else if (focus != null && Ui.isDescendant(root, focus)) {
                View next = focus.focusSearch(View.FOCUS_DOWN);
                if (next == null || next == focus || !Ui.isDescendant(root, next)) {
                    // Bottom-most focusable item: do not let ScrollView scroll into empty padding.
                    return true;
                }
            }
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_UP) {
            View focus = getCurrentFocus();
            if (focus instanceof Card && shelfRenderer.isTopShelf(root, focus)) {
                // Up from the first poster shelf returns to the app that was left, whichever poster
                // was selected afterwards. Lower shelves keep their normal vertical navigation.
                String pkg = appsShelf.lastFocusedAppPkg();
                if (pkg == null) pkg = selectedPkg;
                if (pkg == null) pkg = ((Card) focus).pkg();
                View tile = appsShelf.tileOf(pkg);
                if (tile == null) tile = appsShelf.allAppsView();
                if (tile != null) {
                    tile.requestFocus();
                    if (scroller != null && scroller.getScrollY() > 0) scroller.smoothScrollTo(0, 0);
                    if (pkg != null) appsShelf.centerAppTile(pkg);
                    return true;
                }
            }
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN
                && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            View focus = getCurrentFocus();
            if (focus != null && headerView instanceof ViewGroup
                    && Ui.isDescendant(headerView, focus)) {
                int dir = code == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
                View next = FocusFinder.getInstance()
                        .findNextFocus((ViewGroup) headerView, focus, dir);
                if (next == null) return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public void onBackPressed() {
        if (appsShelf.cancelMoveIfActive()) return;
        // As a home screen there is nothing behind this activity: Back must not leave a black screen.
        if (isDefaultHome()) return;
        super.onBackPressed();
    }

    private boolean isDefaultHome() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo r = getPackageManager().resolveActivity(home, 0);
            return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
        } catch (Throwable e) {
            return false;
        }
    }

    /** Never leave a black screen: any failure falls back to a minimal, working screen. */
    private void showFallback() {
        try {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setBackgroundColor(0xFF0D1015);
            box.setPadding(Ui.dp(this, 60), Ui.dp(this, 60), Ui.dp(this, 60), Ui.dp(this, 60));

            TextView text = new TextView(this);
            text.setText(T.of("Не удалось загрузить историю просмотра"));
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            text.setTextColor(0xFFEDF1F6);
            text.setGravity(Gravity.CENTER);
            box.addView(text);

            TextView apps = HeaderBar.pill(this, prefs, "", T.of("Открыть приложения"), new Runnable() {
                @Override public void run() {
                    startActivity(new Intent(MainActivity.this, AppsActivity.class));
                }
            }, false, null);
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            al.topMargin = Ui.dp(this, 24);
            apps.setLayoutParams(al);
            box.addView(apps);

            TextView settings = HeaderBar.pill(this, prefs, "", T.of("Системные настройки"), new Runnable() {
                @Override public void run() { openSystemSettings(); }
            }, false, null);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sl.topMargin = Ui.dp(this, 12);
            settings.setLayoutParams(sl);
            box.addView(settings);

            frame.removeAllViews();
            frame.setBackgroundColor(0xFF0D1015);
            frame.addView(box, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            apps.requestFocus();
        } catch (Throwable e) {
            Log.w("TVHISTORY", "fallback screen failed", e);
        }
    }

    private void rebuild() {
        try {
            rebuildInner();
        } catch (Throwable e) {
            Log.w("TVHISTORY", "rebuild failed", e);
            showFallback();
        }
    }

    private void rebuildInner() {
        shelves.clear();
        shelves.addAll(ShelfModel.load(this, prefs, hideStore, appCache));
        renderShelves(null, false);
        getWindow().getDecorView().postDelayed(new Runnable() {
            @Override public void run() {
                if (prefs.checkUpdates()) checkUpdates(false);
            }
        }, 2500);
    }

    private void renderShelves(String animateId, boolean keepApps) {
        cancelPendingSelect();
        int oldTop = animateId != null ? shelfRenderer.topOf(animateId) : -1;

        if (keepApps && root.getChildCount() > 0) {
            while (root.getChildCount() > 1) root.removeViewAt(1);
            shelfRenderer.clear();
            firstCard = null;
            focusAfterRebuild = null;
        } else {
            root.removeAllViews();
            shelfRenderer.clear();
            firstCard = null;
            focusAfterRebuild = null;

            building = true;
            try {
                appsShelf.addAppsRow(root);
            } finally {
                building = false;
            }
        }

        String restoreAppPkg = null;
        if (returnToAllApps) {
            returnToAllApps = false;
            focusAfterRebuild = appsShelf.allAppsView();
        } else if (focusAppPkg != null) {
            restoreAppPkg = focusAppPkg;
            focusAppPkg = null;
            View tile = appsShelf.tileOf(restoreAppPkg);
            if (tile != null) {
                focusAfterRebuild = tile;
                if (appsShelf.isMoving()) appsShelf.showArrows(restoreAppPkg, true);
            }
        }

        if (!keepApps) {
            if (focusAfterRebuild != null && focusAfterRebuild.getTag() instanceof String) {
                selectedPkg = (String) focusAfterRebuild.getTag();
                appsShelf.setLastFocusedApp(selectedPkg, false);
            } else if ((selectedPkg == null || !appsShelf.hasTile(selectedPkg)) && appsShelf.firstAppPkg() != null) {
                selectedPkg = appsShelf.firstAppPkg();
                appsShelf.setLastFocusedApp(selectedPkg, false);
            }
        }

        if (shelves.isEmpty() || ShelfModel.allEmpty(shelves)) {
            if (details != null) details.clearBackdrop();
            shelfRenderer.addEmptyState(root);
            View target = focusAfterRebuild != null ? focusAfterRebuild : firstCard;
            focusAfterRebuild = null;
            restoreFocus(target, restoreAppPkg, !keepApps);
            return;
        }

        List<ShelfModel.Shelf> shown = ShelfModel.shelvesFor(shelves, selectedPkg, appsShelf.labelOf(selectedPkg));
        appsShelf.updateBadge(selectedPkg, shelves);
        if (shown.isEmpty()) {
            if (details != null) details.clearBackdrop();
            View target = focusAfterRebuild != null ? focusAfterRebuild : firstCard;
            focusAfterRebuild = null;
            restoreFocus(target, restoreAppPkg, !keepApps);
            return;
        }
        for (int i = 0; i < shown.size(); i++) shelfRenderer.addShelfBlock(root, shown.get(i), selectedPkg);
        shelfRenderer.updateAppRowBackdrop(shown);
        shelfRenderer.addHiddenUndoButton(root);

        // The moved shelf slides into its new place.
        if (animateId != null && oldTop >= 0 && shelfRenderer.hasBlock(animateId)) {
            final View block = shelfRenderer.blockOf(animateId);
            final int delta = oldTop - block.getTop();
            if (delta != 0) {
                block.setTranslationY(delta);
                block.animate().translationY(0f).setDuration(180).start();
            }
        }

        View target = focusAfterRebuild;
        focusAfterRebuild = null;
        if (target == null && returnShelfId != null) {
            target = shelfRenderer.cardAt(returnShelfId, returnIndex);
            returnShelfId = null;
            returnIndex = -1;
        }
        if (target == null) target = firstCard;
        restoreFocus(target, restoreAppPkg, !keepApps);
    }

    private void restoreFocus(final View target, final String appPkg, final boolean centerTile) {
        if (target == null) return;
        suppressAppSelect = true;
        target.post(new Runnable() {
            @Override public void run() {
                try {
                    // ScrollView brings a focused child into view by itself; asking twice made it jump.
                    target.requestFocus();
                } finally {
                    suppressAppSelect = false;
                }
            }
        });
        if (target == appsShelf.allAppsView()) {
            appsShelf.keepAllAppsVisible(target);
        } else if (centerTile && appPkg != null) {
            appsShelf.centerAppTile(appPkg);
        }
    }

    /** Aligns the focused shelf cleanly to the top of the viewport so no orphaned lines peek above it. */
    private void centerCardVertically(final View card) {
        final int mine = ++verticalScrollVersion;
        card.post(new Runnable() {
            @Override public void run() {
                if (mine != verticalScrollVersion || !card.hasFocus() || scroller == null) return;
                View content = scroller.getChildCount() > 0 ? scroller.getChildAt(0) : null;
                if (content == null) return;

                View block = card.getTag() instanceof String ? shelfRenderer.blockOf((String) card.getTag()) : null;
                int target;
                if (block != null) {
                    target = block.getTop();
                } else {
                    int cardTop = card.getTop();
                    View parent = (View) card.getParent();
                    while (parent != null && parent != scroller) {
                        cardTop += parent.getTop();
                        parent = (View) parent.getParent();
                    }
                    if (parent == null) return;
                    target = cardTop + card.getHeight() / 2 - scroller.getHeight() / 2;
                }

                int viewport = scroller.getHeight();
                int maxScroll = Math.max(0, content.getHeight() - viewport);
                int y = Math.max(0, Math.min(target, maxScroll));
                if (Math.abs(y - scroller.getScrollY()) > Ui.dp(MainActivity.this, 2)) {
                    scroller.smoothScrollTo(0, y);
                }
            }
        });
    }

    private void selectApp(String pkg) {
        if (pkg == null ? selectedPkg == null : pkg.equals(selectedPkg)) return;
        selectedPkg = pkg;
        focusAppPkg = pkg;
        try {
            renderShelves(null, true);
        } catch (Throwable e) {
            Log.w("TVHISTORY", "shelf selection failed", e);
            showFallback();
        }
    }

    /** Asks GitHub for a newer release; offers it once per version unless asked by hand. */
    private void checkUpdates(final boolean manual) {
        Updater.check(this, new Updater.Callback() {
            @Override public void onResult(Updater.Release release, String notes) {
                if (release == null) {
                    if (manual) {
                        Toast.makeText(MainActivity.this,
                                T.of("У вас последняя версия"), Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                if (!manual && release.version.equals(prefs.offeredVersion())) return;
                UpdateUi.offer(MainActivity.this, release, notes);
            }
        });
    }

    private void open(Card.Item item) {
        for (ShelfModel.Shelf s : shelves) {
            int i = s.items.indexOf(item);
            if (i >= 0) {
                returnShelfId = s.id;
                returnIndex = i;
                break;
            }
        }
        Intent detail = DetailActivity.intent(this, item);
        if (prefs.clickOpensService()) detail.putExtra("openNow", true);
        // Coming back from a title page changes nothing on the shelves: rebuilding them made every
        // poster blink while it was fetched again.
        skipRebuildOnce = true;
        startActivity(detail);
    }

    private void updateHeaderPrefs() {
        if (headerBar != null) headerBar.updatePrefs();
    }

    private void updateClock() {
        if (headerBar != null) headerBar.updateClock();
    }

    private void showWeather() {
        if (headerBar != null) headerBar.showWeather();
    }

    private void markReturnToAppsTile() {
        if (appsShelf.lastFocusedAllApps()) {
            returnToAllApps = true;
            focusAppPkg = null;
        } else if (appsShelf.lastFocusedAppPkg() != null) {
            focusAppPkg = appsShelf.lastFocusedAppPkg();
            returnToAllApps = false;
        }
    }

    private void openLiveTv() {
        markReturnToAppsTile();
        startActivity(new Intent(this, TvInputsActivity.class));
    }

    private void openSystemSettings() {
        markReturnToAppsTile();
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Throwable e) {
            try {
                startActivity(new Intent("com.android.tv.settings.MainSettings"));
            } catch (Throwable e2) {
                Log.w("TVHISTORY", "open system settings fallback failed", e2);
            }
        }
    }

    private void paintWallpaper() {
        Wallpaper.apply(this, wallpaperView, wallpaperScrim, prefs);
    }
}
