package com.nsof.tvhistory;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Manages the "Где смотреть" button block and external service deep-link lookups on DetailActivity. */
final class WhereToWatch {

    interface Host {
        Activity activity();
        Prefs prefs();
        String appPackage();
        String intentUri();
        boolean isSeries();
        String fallbackTitle();
        boolean hasOverview();
        void focusDescription();
        void onOpenService();
    }

    private static final class SearchEntry {
        final String label;
        final String lampaTmdbId;
        final String numTmdbId;
        final ComponentName searchActivity;

        SearchEntry(String label, String lampaTmdbId, String numTmdbId, ComponentName searchActivity) {
            this.label = label;
            this.lampaTmdbId = lampaTmdbId;
            this.numTmdbId = numTmdbId;
            this.searchActivity = searchActivity;
        }
    }

    private final Host host;
    private final LinearLayout container;
    private LinearLayout buttonLine;
    private int buttonLineWidth;
    private View openButton;
    private View firstAppButton;
    private boolean focusedAnyButton;
    private String searchQuery;
    private boolean resolvedSeries;

    WhereToWatch(Host host) {
        this.host = host;
        Activity act = host.activity();
        container = new LinearLayout(act);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.START);
        container.setPadding(0, Ui.dp(act, 14), 0, 0);
        container.setClipChildren(false);
        container.setClipToPadding(false);
    }

    LinearLayout view() {
        return container;
    }

    void addPrimaryButton(String appName) {
        String intentUri = host.intentUri();
        if (intentUri == null || intentUri.isEmpty()) return;
        String openLabel = appName == null
                ? T.of("Смотреть") : T.of("Смотреть в ") + appName;
        openButton = makeButton(openLabel, new Runnable() {
            @Override public void run() { host.onOpenService(); }
        });
        addButton(openButton);
    }

    void focusPrimaryButton() {
        if (openButton != null) {
            focusedAnyButton = true;
            openButton.requestFocus();
        } else if (firstAppButton != null) {
            focusedAnyButton = true;
            firstAppButton.requestFocus();
        }
    }

    void loadForTmdb(JSONObject item, String fallbackTitle, String localized,
                     String year, String effTmdbId, boolean seriesExtra) {
        searchQuery = buildSearchQuery(item, fallbackTitle);
        boolean isSeries = "tv".equals(item.optString("media_type"))
                || item.has("first_air_date")
                || seriesExtra;
        resolvedSeries = isSeries;
        populateSearchApps(effTmdbId);
        String original = Tmdb.text(item, "original_title");
        if (original == null) original = Tmdb.text(item, "original_name");
        String intentUri = host.intentUri();
        String appPackage = host.appPackage();
        boolean hasOpen = intentUri != null && !intentUri.isEmpty();
        String queryTitle = localized != null ? localized : fallbackTitle;
        if (!hasOpen || !SearchApps.PKG_OKKO.equals(appPackage)) {
            queryJustWatch(queryTitle, effTmdbId);
        }
        if (!hasOpen || !SearchApps.PKG_KINOPOISK.equals(appPackage)) {
            queryKinopoisk(queryTitle, year, original, effTmdbId, isSeries);
        }
        if (!hasOpen || !SearchApps.PKG_PLEX.equals(appPackage)) {
            queryPlex(queryTitle, original, year, effTmdbId,
                    item.optString("original_language", ""), isSeries);
        }
        if (!hasOpen || !SearchApps.PKG_ANIXART.equals(appPackage)) {
            queryAnixart(queryTitle, original, year, Tmdb.isAnime(item));
        }
        if (!hasOpen || !SearchApps.PKG_FREEZONA.equals(appPackage)) {
            queryFreeZona(queryTitle, original, year, isSeries);
        }
    }

    private View makeButton(String label, final Runnable action) {
        final Activity act = host.activity();
        final TextView b = new TextView(act);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(act, 24), Ui.dp(act, 12), Ui.dp(act, 24), Ui.dp(act, 12));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(buttonFace(false));
        b.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                b.setBackground(buttonFace(focused));
                b.setTextColor(focused ? 0xFFFFFFFF : 0xFFCBD5E1);
            }
        });
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        b.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int code, KeyEvent e) {
                if (e.getAction() == KeyEvent.ACTION_DOWN
                        && code == KeyEvent.KEYCODE_DPAD_UP && host.hasOverview()) {
                    host.focusDescription();
                    return true;
                }
                return false;
            }
        });
        return b;
    }

    /** Wrap a button into horizontal lines so several «Смотреть в …» buttons don't run off-screen. */
    private void addButton(View b) {
        final Activity act = host.activity();
        b.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int w = b.getMeasuredWidth();
        int maxW = container.getWidth();
        if (maxW <= 0) {
            maxW = Math.max(Ui.dp(act, 320),
                    act.getResources().getDisplayMetrics().widthPixels - Ui.dp(act, 48 * 2 + 300 + 32 + 28 * 2));
        }
        int margin = buttonLine != null && buttonLine.getChildCount() > 0 ? Ui.dp(act, 12) : 0;
        if (buttonLine == null || buttonLineWidth + margin + w > maxW) {
            buttonLine = new LinearLayout(act);
            buttonLine.setOrientation(LinearLayout.HORIZONTAL);
            buttonLine.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (container.getChildCount() > 0) lineLp.topMargin = Ui.dp(act, 10);
            container.addView(buttonLine, lineLp);
            buttonLineWidth = 0;
            margin = 0;
        }
        if (b.getParent() != null) ((ViewGroup) b.getParent()).removeView(b);
        buttonLine.addView(b);
        if (firstAppButton == null) firstAppButton = b;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) b.getLayoutParams();
        lp.setMarginStart(margin);
        b.setLayoutParams(lp);
        buttonLineWidth += margin + w;
        if (!focusedAnyButton) {
            focusedAnyButton = true;
            final View target = b;
            target.post(new Runnable() {
                @Override public void run() {
                    if (!act.isFinishing() && target.isAttachedToWindow()) target.requestFocus();
                }
            });
        }
    }

    private GradientDrawable buttonFace(boolean focused) {
        Activity act = host.activity();
        return Ui.roundStroke(
                focused ? 0xCC223344 : 0x99232934,
                Ui.dp(act, 12),
                Ui.dp(act, focused ? 2 : 1),
                focused ? Ui.accent(host.prefs()) : 0x33FFFFFF);
    }

    private String buildSearchQuery(JSONObject item, String fallback) {
        String original = Tmdb.text(item, "original_title");
        if (original == null) original = Tmdb.text(item, "original_name");
        if (original == null) original = Tmdb.text(item, "title");
        if (original == null) original = Tmdb.text(item, "name");
        if (original == null) original = fallback;
        if (!host.prefs().searchYear()) return original;
        String year = Tmdb.year(item);
        return year == null ? original : original + " (" + year + ")";
    }

    private String currentSearchQuery() {
        return searchQuery != null && !searchQuery.isEmpty()
                ? searchQuery : host.fallbackTitle();
    }

    private void launchExternal(Intent intent, String pkg) {
        host.prefs().recordAppLaunch(pkg);
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            host.activity().startActivity(intent);
        } catch (Throwable e) {
            Log.w("TVHISTORY", "launch external failed: " + pkg, e);
        }
    }

    private void searchIn(ComponentName searchActivity) {
        Intent intent = new Intent(Intent.ACTION_SEARCH);
        intent.setComponent(searchActivity);
        String q = currentSearchQuery();
        intent.putExtra(SearchManager.QUERY, q);
        intent.putExtra(Intent.EXTRA_TEXT, q);
        launchExternal(intent, searchActivity != null ? searchActivity.getPackageName() : null);
    }

    /** The installed apps that really support search, in the order the launcher lists them. */
    private void populateSearchApps(final String tmdbId) {
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();
        String intentUri = host.intentUri();
        final boolean hasOpen = intentUri != null && !intentUri.isEmpty();
        final String skipPkg = hasOpen ? host.appPackage() : null;
        Io.net(new Runnable() {
            @Override public void run() {
                final List<SearchEntry> entries = new ArrayList<>();
                for (SearchApps.Candidate cand : SearchApps.candidates(act)) {
                    AppList.App app = cand.app;
                    if (!SearchApps.isEnabled(act, prefs, app.pkg)) continue;
                    if (skipPkg != null && skipPkg.equals(app.pkg)) continue;
                    // LAMPA and NUM can deep-link to the exact title by TMDB id — better than opening search.
                    if (tmdbId != null && !tmdbId.isEmpty() && SearchApps.PKG_LAMPA.equals(app.pkg)) {
                        entries.add(new SearchEntry(T.of("Смотреть в ") + app.label, tmdbId, null, null));
                        continue;
                    }
                    if (tmdbId != null && !tmdbId.isEmpty() && SearchApps.PKG_NUM.equals(app.pkg)) {
                        entries.add(new SearchEntry(T.of("Смотреть в ") + app.label, null, tmdbId, null));
                        continue;
                    }
                    if (cand.searchActivity == null) continue;
                    entries.add(new SearchEntry(T.of("Искать в ") + app.label, null, null, cand.searchActivity));
                }
                act.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (act.isFinishing()) return;
                        for (final SearchEntry entry : entries) {
                            if (entry.lampaTmdbId != null) {
                                addButton(makeButton(entry.label, new Runnable() {
                                    @Override public void run() { openInLampa(entry.lampaTmdbId); }
                                }));
                            } else if (entry.numTmdbId != null) {
                                addButton(makeButton(entry.label, new Runnable() {
                                    @Override public void run() { openInNum(entry.numTmdbId); }
                                }));
                            } else {
                                addButton(makeButton(entry.label, new Runnable() {
                                    @Override public void run() { searchIn(entry.searchActivity); }
                                }));
                            }
                        }
                    }
                });
            }
        });
    }

    /** Open the exact title inside LAMPA via its search-provider deep-link (content://…/video/<id>). */
    private void openInLampa(String id) {
        Intent intent = new Intent("GLOBALSEARCH",
                Uri.parse("content://top.rootu.lampa.atvsearch/video/" + id));
        intent.setComponent(new ComponentName("top.rootu.lampa", "top.rootu.lampa.MainActivity"));
        intent.putExtra(SearchManager.EXTRA_DATA_KEY, (resolvedSeries || host.isSeries()) ? "tv" : "movie");
        launchExternal(intent, SearchApps.PKG_LAMPA);
    }

    /** Open the exact title inside NUM directly by TMDB id (movie/<id> or tv/<id>). */
    private void openInNum(String id) {
        String kind = (resolvedSeries || host.isSeries()) ? "tv" : "movie";
        Intent intent = new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.themoviedb.org/" + kind + "/" + id));
        intent.setComponent(new ComponentName(SearchApps.PKG_NUM,
                "ru.yourok.num.activity.details.DetailsActivity"));
        launchExternal(intent, SearchApps.PKG_NUM);
    }

    private void queryFreeZona(final String q, final String original, final String year, final boolean series) {
        Activity act = host.activity();
        if (!hasApp(SearchApps.PKG_FREEZONA) || !SearchApps.isEnabled(act, host.prefs(), SearchApps.PKG_FREEZONA)) return;
        FreeZona.lookup(act, q, original, year, series, new FreeZona.Callback() {
            @Override public void onResult(String deepLink) {
                if (!host.activity().isFinishing() && deepLink != null) addFreeZonaButton(deepLink);
            }
        });
    }

    private void addFreeZonaButton(final String deepLink) {
        addButton(makeButton(T.of("Смотреть в ") + "FreeZona", new Runnable() {
            @Override public void run() { openInFreeZona(deepLink); }
        }));
    }

    private void openInFreeZona(String deepLink) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(deepLink));
        intent.setPackage(SearchApps.PKG_FREEZONA);
        launchExternal(intent, SearchApps.PKG_FREEZONA);
    }

    /** Look the title up on JustWatch by TMDB id; add «Смотреть в Okko» if Okko is installed. */
    private void queryJustWatch(final String q, final String tmdbId) {
        Activity act = host.activity();
        if (!hasApp(SearchApps.PKG_OKKO) || !SearchApps.isEnabled(act, host.prefs(), SearchApps.PKG_OKKO)) return;
        JustWatch.lookup(act, q, tmdbId, host.isSeries(), new JustWatch.Callback() {
            @Override public void onResult(JustWatch.Result r) {
                if (host.activity().isFinishing() || r == null) return;
                if (r.okko != null) addOkkoButton(r.okko);
            }
        });
    }

    private boolean hasApp(String pkg) {
        try {
            host.activity().getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** KinoPoisk deep-links by its own id; find it via its search provider (full coverage)
     *  and match by title + original name. For ambiguous single-word Russian titles (where the
     *  provider returns neither year nor original title), cross-check via JustWatch by exact TMDB id. */
    private void queryKinopoisk(final String q, final String year, final String original,
                                final String tmdbId, final boolean series) {
        Activity act = host.activity();
        if (!hasApp(SearchApps.PKG_KINOPOISK) || !SearchApps.isEnabled(act, host.prefs(), SearchApps.PKG_KINOPOISK)) return;
        Kinopoisk.lookup(act, q, year, original, tmdbId, series, new Kinopoisk.Callback() {
            @Override public void onResult(String deepLink) {
                if (!host.activity().isFinishing() && deepLink != null) addKinopoiskButton(deepLink);
            }
        });
    }

    private void addKinopoiskButton(final String deepLink) {
        addButton(makeButton(T.of("Смотреть в ") + "Кинопоиск", new Runnable() {
            @Override public void run() { openInKinopoisk(deepLink); }
        }));
    }

    private void openInKinopoisk(String deepLink) {
        launchExternal(new Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)), SearchApps.PKG_KINOPOISK);
    }

    private void addOkkoButton(final String deepLink) {
        addButton(makeButton(T.of("Смотреть в ") + "Okko", new Runnable() {
            @Override public void run() { openInOkko(deepLink); }
        }));
    }

    private void openInOkko(String deepLink) {
        launchExternal(new Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)), SearchApps.PKG_OKKO);
    }

    /** Look the title up on the user's Plex servers (token from settings) and add "Смотреть в Plex".
     *  If not found by original/localized title and original_language != en (e.g. Japanese anime),
     *  fetch the English TMDB title by id and retry. */
    private void queryPlex(final String localized, final String original, final String year,
                           final String tmdbId, final String origLang, final boolean series) {
        final Activity act = host.activity();
        final String token = host.prefs().plexToken();
        if (!SearchApps.isEnabled(act, host.prefs(), SearchApps.PKG_PLEX)) return;
        if (!hasApp(SearchApps.PKG_PLEX)) return;
        if (token == null || token.trim().isEmpty()) return;
        // The library often keeps the original title (e.g. English), not the localized one.
        final List<String> titles = new ArrayList<>();
        if (original != null && !original.trim().isEmpty()) titles.add(original.trim());
        if (localized != null && !localized.trim().isEmpty()) titles.add(localized.trim());
        if (titles.isEmpty()) return;
        Plex.search(act, titles, year, token, new Plex.Callback() {
            @Override public void onResult(String deepLink) {
                if (act.isFinishing()) return;
                if (deepLink != null) {
                    addPlexButton(deepLink);
                    return;
                }
                if (tmdbId == null || tmdbId.isEmpty() || "en".equalsIgnoreCase(origLang)) return;
                Tmdb.englishTitle(act, tmdbId, series, new Tmdb.TextCallback() {
                    @Override public void onResult(String english) {
                        if (act.isFinishing() || english == null || english.trim().isEmpty()) return;
                        String en = english.trim();
                        if (en.equalsIgnoreCase(original) || en.equalsIgnoreCase(localized)) return;
                        Plex.search(act, Collections.singletonList(en), year, token, new Plex.Callback() {
                            @Override public void onResult(String enLink) {
                                if (!act.isFinishing() && enLink != null) addPlexButton(enLink);
                            }
                        });
                    }
                });
            }
        });
    }

    private void addPlexButton(final String deepLink) {
        addButton(makeButton(T.of("Смотреть в ") + "Plex", new Runnable() {
            @Override public void run() { openInPlex(deepLink); }
        }));
    }

    private void openInPlex(String deepLink) {
        launchExternal(new Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)), SearchApps.PKG_PLEX);
    }

    /** Look the anime up on AniXart (api.anixart.tv) and add "Смотреть в AniXart". */
    private void queryAnixart(final String q, final String original, final String year, final boolean anime) {
        if (!anime) return;
        if (q == null || q.trim().isEmpty()) return;
        Activity act = host.activity();
        if (!SearchApps.isEnabled(act, host.prefs(), SearchApps.PKG_ANIXART)) return;
        if (!hasApp(SearchApps.PKG_ANIXART)) return;
        Anixart.search(act, q.trim(), original, year, new Anixart.Callback() {
            @Override public void onResult(String deepLink) {
                if (host.activity().isFinishing() || deepLink == null) return;
                addAnixartButton(deepLink);
            }
        });
    }

    private void addAnixartButton(final String deepLink) {
        addButton(makeButton(T.of("Смотреть в ") + "AniXart", new Runnable() {
            @Override public void run() { openInAnixart(deepLink); }
        }));
    }

    private void openInAnixart(String deepLink) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(deepLink));
        intent.setPackage(SearchApps.PKG_ANIXART);
        launchExternal(intent, SearchApps.PKG_ANIXART);
    }
}
