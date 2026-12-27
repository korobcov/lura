package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/**
 * Full-screen title page in the launcher's frosted-glass aesthetic: backdrop + directional scrims,
 * rounded poster on the left, scrollable TMDB/YouTube details + progress on the right, and clear
 * remote-friendly action buttons.
 */
public class DetailActivity extends Activity {

    private Prefs prefs;
    private ImageView poster;
    private ImageView backdrop;
    private TextView meta;
    private TextView genres;
    private TextView overview;
    private ScrollView description;
    private WhereToWatch whereToWatch;
    private String intentUri;
    private String appName;
    private String channel;
    private int season, episode;
    private long position, duration;
    private String providerPoster;
    private String appPackage;
    private boolean hasOverview;

    /** Build an intent to open this unified title page from any screen (home shelves or search). */
    static Intent intent(Context ctx, Card.Item item) {
        Intent detail = new Intent(ctx, DetailActivity.class);
        detail.putExtra("title", item.title);
        detail.putExtra("intent", item.intentUri);
        detail.putExtra("app", item.app);
        detail.putExtra("poster", item.poster);
        detail.putExtra("series", item.series);
        detail.putExtra("season", item.season);
        detail.putExtra("episode", item.episode);
        detail.putExtra("episodeTitle", item.episodeTitle);
        detail.putExtra("pkg", item.pkg);
        detail.putExtra("position", item.position);
        detail.putExtra("duration", item.duration);
        if (item.year != null) detail.putExtra("year", item.year);
        if (item.overview != null) detail.putExtra("overview", item.overview);
        if (item.tmdbRating > 0) detail.putExtra("rating", item.tmdbRating);
        if (item.backdrop != null) detail.putExtra("backdrop", item.backdrop);
        if (item.tmdbId != null) detail.putExtra("tmdbId", item.tmdbId);
        return detail;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        final String title = getIntent().getStringExtra("title");
        intentUri = getIntent().getStringExtra("intent");
        appName = getIntent().getStringExtra("app");
        providerPoster = getIntent().getStringExtra("poster");
        appPackage = getIntent().getStringExtra("pkg");
        season = getIntent().getIntExtra("season", 0);
        episode = getIntent().getIntExtra("episode", 0);
        position = getIntent().getLongExtra("position", 0L);
        duration = getIntent().getLongExtra("duration", 0L);

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0D1015);

        backdrop = new ImageView(this);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ColorMatrix brighten = new ColorMatrix();
        brighten.setScale(1.08f, 1.08f, 1.08f, 1f);
        backdrop.setColorFilter(new ColorMatrixColorFilter(brighten));
        if (!prefs.showBackdrop()) backdrop.setVisibility(View.GONE);
        screen.addView(backdrop, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        String dim = prefs.backdropDim();
        int baseScrim = Prefs.DIM_LOW.equals(dim) ? 0x330D1015
                : Prefs.DIM_HIGH.equals(dim) ? 0x730D1015 : 0x4D0D1015;
        scrim.setBackgroundColor(baseScrim);
        screen.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View leftScrim = new View(this);
        leftScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xC80D1015, 0x550D1015, 0x180D1015}));
        screen.addView(leftScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View bottomScrim = new View(this);
        bottomScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xB80D1015, 0x000D1015}));
        screen.addView(bottomScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(Ui.dp(DetailActivity.this, 48), Ui.dp(DetailActivity.this, 36), Ui.dp(DetailActivity.this, 48), Ui.dp(DetailActivity.this, 36));

        FrameLayout posterBox = buildPosterBox();
        root.addView(posterBox);
        ImageLoader.loadFill(this, providerPoster, poster);
        if (prefs.showBackdrop()) {
            String initialBg = getIntent().getStringExtra("backdrop");
            if (initialBg != null && !initialBg.isEmpty()) {
                ImageLoader.loadBackdrop(this, initialBg, backdrop);
            }
        }

        LinearLayout card = buildDetailsCard(title);
        root.addView(card);

        screen.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        setContentView(screen);
        whereToWatch.focusPrimaryButton();

        if (getIntent().getBooleanExtra("openNow", false)) {
            getWindow().getDecorView().postDelayed(new Runnable() {
                @Override public void run() {
                    openService();
                    finish();
                }
            }, 350);
        }

        loadMetadata(title, card.findViewById(android.R.id.text1));
    }

    private FrameLayout buildPosterBox() {
        FrameLayout posterBox = new FrameLayout(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        plp.setMarginEnd(Ui.dp(DetailActivity.this, 32));
        plp.gravity = Gravity.CENTER_VERTICAL;
        posterBox.setLayoutParams(plp);

        posterBox.setBackground(Ui.roundStroke(0x66161A22, Ui.dp(DetailActivity.this, 14), Ui.dp(DetailActivity.this, 1), 0x2EFFFFFF));
        posterBox.setPadding(Ui.dp(DetailActivity.this, 1), Ui.dp(DetailActivity.this, 1), Ui.dp(DetailActivity.this, 1), Ui.dp(DetailActivity.this, 1));
        posterBox.setElevation(Ui.dp(DetailActivity.this, 12));

        poster = new ImageView(this);
        poster.setAdjustViewBounds(true);
        poster.setMaxWidth(Ui.dp(DetailActivity.this, 300));
        poster.setMaxHeight(Ui.dp(DetailActivity.this, 460));
        poster.setScaleType(ImageView.ScaleType.FIT_CENTER);
        final int r = Ui.dp(DetailActivity.this, 13);
        poster.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline out) {
                out.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
            }
        });
        poster.setClipToOutline(true);
        posterBox.addView(poster, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        return posterBox;
    }

    private LinearLayout buildDetailsCard(String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(DetailActivity.this, 28), Ui.dp(DetailActivity.this, 24), Ui.dp(DetailActivity.this, 28), Ui.dp(DetailActivity.this, 24));
        card.setElevation(Ui.dp(DetailActivity.this, 12));
        card.setBackground(Ui.roundStroke(Panel.glassColor(prefs.backdropDim()), Ui.dp(DetailActivity.this, 16), Ui.dp(DetailActivity.this, 1), 0x29FFFFFF));
        if (T.isArabic()) {
            card.setGravity(Gravity.END);
            card.setLayoutDirection(LinearLayout.LAYOUT_DIRECTION_RTL);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        card.setLayoutParams(clp);

        TextView name = new TextView(this);
        name.setId(android.R.id.text1);
        if (T.isArabic()) name.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setTextColor(0xFFFFFFFF);
        name.setEllipsize(TextUtils.TruncateAt.END);
        setDetailTitle(name, title);
        card.addView(name);

        meta = new TextView(this);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        meta.setTextColor(0xFFB8C0CC);
        meta.setPadding(0, Ui.dp(DetailActivity.this, 8), 0, Ui.dp(DetailActivity.this, 6));
        card.addView(meta);

        genres = new TextView(this);
        genres.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        genres.setTextColor(0xFFA5B4C8);
        genres.setSingleLine(true);
        genres.setEllipsize(TextUtils.TruncateAt.END);
        genres.setPadding(0, 0, 0, Ui.dp(DetailActivity.this, 12));
        genres.setVisibility(View.GONE);
        card.addView(genres);

        card.addView(dividerLine(0x1FFFFFFF, 0, 0));

        overview = new TextView(this);
        overview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        overview.setTextColor(0xFFD4DBE5);
        overview.setGravity(T.isArabic() ? Gravity.END : Gravity.START);
        overview.setLineSpacing(Ui.dp(DetailActivity.this, 5), 1f);

        description = new ScrollView(this);
        description.setFocusable(true);
        description.setClickable(true);
        description.setClipChildren(true);
        description.setClipToPadding(true);
        description.setVerticalScrollBarEnabled(true);
        description.setScrollbarFadingEnabled(false);
        description.setPadding(Ui.dp(DetailActivity.this, 14), Ui.dp(DetailActivity.this, 10), Ui.dp(DetailActivity.this, 14), Ui.dp(DetailActivity.this, 10));
        description.setBackground(descriptionFace(false));
        description.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(descriptionFace(focused));
            }
        });
        description.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int code, KeyEvent e) {
                if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
                int step = Ui.dp(DetailActivity.this, 140);
                if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (description.canScrollVertically(1)) {
                        description.smoothScrollBy(0, step);
                    } else {
                        whereToWatch.focusPrimaryButton();
                    }
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_UP) {
                    if (description.canScrollVertically(-1)) {
                        description.smoothScrollBy(0, -step);
                    }
                    return true;
                }
                return false;
            }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        dlp.topMargin = Ui.dp(DetailActivity.this, 12);
        dlp.bottomMargin = Ui.dp(DetailActivity.this, 12);
        description.setLayoutParams(dlp);
        description.addView(overview, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        card.addView(description);

        addProgressBlock(card);

        whereToWatch = new WhereToWatch(new WhereToWatch.Host() {
            @Override public Activity activity() { return DetailActivity.this; }
            @Override public Prefs prefs() { return prefs; }
            @Override public String appPackage() { return appPackage; }
            @Override public String intentUri() { return intentUri; }
            @Override public boolean isSeries() { return getIntent().getBooleanExtra("series", false); }
            @Override public String fallbackTitle() { return getIntent().getStringExtra("title"); }
            @Override public boolean hasOverview() { return hasOverview; }
            @Override public void focusDescription() { description.requestFocus(); }
            @Override public void onOpenService() { openService(); }
        });
        card.addView(whereToWatch.view());
        whereToWatch.addPrimaryButton(appName);
        return card;
    }

    private void addProgressBlock(LinearLayout card) {
        if (duration <= 0 || position <= 0) return;
        card.addView(dividerLine(0x1AFFFFFF, 0, Ui.dp(DetailActivity.this, 10)));

        long leftMin = Math.max(1, (duration - position) / 60_000L);
        TextView status = new TextView(this);
        status.setText(T.of("Продолжить просмотр · осталось ") + leftMin + T.of(" мин"));
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        status.setTextColor(0xFFC4CCD6);
        status.setSingleLine(true);
        status.setEllipsize(TextUtils.TruncateAt.END);
        status.setPadding(0, 0, 0, Ui.dp(DetailActivity.this, 8));
        card.addView(status);

        final FrameLayout track = new FrameLayout(this);
        track.setBackground(Ui.round(0x33FFFFFF, Ui.dp(DetailActivity.this, 2)));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(DetailActivity.this, 4));
        track.setLayoutParams(tlp);

        final View bar = new View(this);
        bar.setBackground(Ui.round(Ui.accent(prefs), Ui.dp(DetailActivity.this, 2)));
        track.addView(bar, new FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT));
        card.addView(track);

        final int percent = Math.max(0, Math.min(100, Math.round(100f * position / duration)));
        track.post(new Runnable() {
            @Override public void run() {
                int width = track.getWidth();
                if (width <= 0) return;
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bar.getLayoutParams();
                lp.width = Math.max(percent == 0 ? 0 : 1, width * percent / 100);
                bar.setLayoutParams(lp);
            }
        });
    }

    private GradientDrawable descriptionFace(boolean focused) {
        return Ui.roundStroke(
                focused ? 0x451E2936 : 0x00000000,
                Ui.dp(DetailActivity.this, 10),
                Ui.dp(DetailActivity.this, focused ? 2 : 1),
                focused ? Ui.accent(prefs) : 0x14FFFFFF);
    }

    private View dividerLine(int color, int topMargin, int bottomMargin) {
        View line = new View(this);
        line.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(DetailActivity.this, 1));
        lp.topMargin = topMargin;
        lp.bottomMargin = bottomMargin;
        line.setLayoutParams(lp);
        return line;
    }

    private void loadMetadata(final String title, final View titleView) {
        final TextView name = (TextView) titleView;
        final String yearOverride = getIntent().getStringExtra("year");
        final String overviewOverride = getIntent().getStringExtra("overview");
        final double ratingOverride = getIntent().getDoubleExtra("rating", 0);
        final String backdropOverride = getIntent().getStringExtra("backdrop");
        final String tmdbId = getIntent().getStringExtra("tmdbId");
        final boolean seriesExtra = getIntent().getBooleanExtra("series", false);
        Tmdb.Callback onTmdb = new Tmdb.Callback() {
            @Override public void onResult(JSONObject item) {
                if (isFinishing()) return;
                if (item == null) {
                    if (prefs.showBackdrop()) ImageLoader.loadBackdrop(DetailActivity.this, providerPoster, backdrop);
                    if (Youtube.isYoutube(appPackage)) {
                        meta.setText(youtubeMeta());
                        loadYoutubeChannel();
                    } else {
                        meta.setText(metaLine(null, null, 0, null));
                    }
                    setOverview(T.of("Описание не найдено."));
                    loadYoutubeOverview();
                    loadAnixartOverview(title, yearOverride);
                    return;
                }
                String localized = Tmdb.localizedTitle(item);
                if (localized != null) setDetailTitle(name, localized);
                if (T.isArabic() && localized != null && !Tmdb.hasArabic(localized)) {
                    Tmdb.findIn(DetailActivity.this, title, seriesExtra,
                            "en-US", new android.os.Handler(getMainLooper()), new Tmdb.Callback() {
                                @Override public void onResult(JSONObject en) {
                                    String english = Tmdb.localizedTitle(en);
                                    if (english != null) setDetailTitle(name, english);
                                }
                            });
                }
                String url = (yearOverride != null && providerPoster != null)
                        ? providerPoster : Tmdb.posterUrl(item);
                if (url != null) ImageLoader.loadFill(DetailActivity.this, url, poster);
                if (prefs.showBackdrop()) {
                    String bg = (yearOverride != null && backdropOverride != null)
                            ? backdropOverride : Tmdb.backdropUrl(item);
                    ImageLoader.loadBackdrop(DetailActivity.this, bg != null ? bg : providerPoster, backdrop);
                }
                final String year = yearOverride != null ? yearOverride : Tmdb.year(item);
                final String kind = Youtube.isYoutube(appPackage) ? null : Tmdb.kind(item);
                final double tmdb = prefs.showTmdb()
                        ? (yearOverride != null ? ratingOverride : Tmdb.rating(item)) : 0;
                meta.setText(metaLine(year, kind, tmdb, null));
                if (prefs.showDetailGenres() && !Youtube.isYoutube(appPackage)) {
                    String g = Tmdb.genres(item, 4);
                    if (!g.isEmpty()) {
                        genres.setText(g);
                        genres.setVisibility(View.VISIBLE);
                    }
                }
                final int itemId = item.optInt("id", 0);
                final String effTmdbId = (tmdbId != null && !tmdbId.isEmpty())
                        ? tmdbId : (itemId > 0 ? String.valueOf(itemId) : null);
                whereToWatch.loadForTmdb(item, title, localized, year, effTmdbId, seriesExtra);
                if (!Youtube.isYoutube(appPackage)) {
                    String omdbTitle = Tmdb.text(item, "original_title");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "original_name");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "title");
                    if (omdbTitle == null) omdbTitle = Tmdb.text(item, "name");
                    Omdb.ratings(DetailActivity.this, omdbTitle, year,
                            seriesExtra, new Omdb.Callback() {
                                @Override public void onResult(String ratings) {
                                    if (!isFinishing()) meta.setText(metaLine(year, kind, tmdb, ratings));
                                }
                            });
                }
                String text = (yearOverride != null && overviewOverride != null)
                        ? overviewOverride : Tmdb.text(item, "overview");
                boolean noText = text == null || text.trim().isEmpty();
                setOverview(noText ? T.of("Описание не найдено.") : text);
                loadYoutubeOverview();
                loadYoutubeChannel();
                if (noText) loadAnixartOverview(localized != null ? localized : title, year);
            }
        };
        if (tmdbId != null && !tmdbId.isEmpty()) {
            Tmdb.findById(this, tmdbId, seriesExtra, onTmdb);
        } else {
            Tmdb.find(this, title, seriesExtra, onTmdb);
        }
    }

    private void setOverview(String text) {
        String clean = text == null ? "" : text.trim();
        hasOverview = !clean.isEmpty();
        overview.setText(clean);
        description.setFocusable(hasOverview);
        description.post(new Runnable() {
            @Override public void run() { description.scrollTo(0, 0); }
        });
    }

    private void setDetailTitle(TextView name, String raw) {
        String clean = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
        if (clean.length() > 75) {
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f);
            name.setMaxLines(4);
        } else if (clean.length() > 40) {
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
            name.setMaxLines(3);
        } else {
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
            name.setMaxLines(2);
        }
        name.setText(clean);
    }

    private void loadAnixartOverview(final String title, final String year) {
        if (!SearchApps.PKG_ANIXART.equals(appPackage)) return;
        Anixart.overview(this, title, intentUri, year, new Anixart.Callback() {
            @Override public void onResult(String text) {
                if (text != null && !text.trim().isEmpty() && !isFinishing()) setOverview(text);
            }
        });
    }

    /** A YouTube row gets the video's own description; the provider leaves its columns empty. */
    private void loadYoutubeOverview() {
        if (!Youtube.isYoutube(appPackage)) return;
        Youtube.overview(this, intentUri, new Youtube.Callback() {
            @Override public void onResult(String text) {
                if (text != null && !text.trim().isEmpty() && !isFinishing()) setOverview(text);
            }
        });
    }

    /** The YouTube meta line: the app name and, once known, the channel the video came from. */
    private CharSequence youtubeMeta() {
        String app = appName == null || appName.isEmpty() ? "YouTube" : appName;
        String ch = channel == null || channel.isEmpty() ? null : channel;
        return RatingLine.make(this, null, null, 0, 0,
                ch == null ? app : app + " • " + ch, 0, null);
    }

    private void loadYoutubeChannel() {
        if (!Youtube.isYoutube(appPackage)) return;
        Youtube.channel(this, intentUri, new Youtube.Callback() {
            @Override public void onResult(String ch) {
                if (ch != null && !ch.isEmpty() && !isFinishing()) {
                    channel = ch;
                    meta.setText(youtubeMeta());
                }
            }
        });
    }

    private CharSequence metaLine(String year, String kind, double rating, String ratings) {
        return RatingLine.make(this, year, kind, season, episode, appName, rating, ratings);
    }

    private boolean pageSupported() {
        if (intentUri == null) return false;
        if (intentUri.contains("/library/metadata/")) return false;
        return intentUri.contains("kpatv");
    }

    private void openService() {
        if (intentUri == null || intentUri.isEmpty()) {
            Toast.makeText(this, T.of("Этот сервис не дал ссылку на запуск"), Toast.LENGTH_SHORT).show();
            return;
        }
        String uri = FreeZona.normalizeLink(intentUri);
        Intent intent;
        try {
            intent = pageSupported() ? pageIntent(uri)
                    : Intent.parseUri(uri, Intent.URI_INTENT_SCHEME);
        } catch (Exception e) {
            Toast.makeText(this, T.of("Не удалось открыть: ") + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        if (SearchApps.PKG_FREEZONA.equals(appPackage)
                && intent.getPackage() == null && intent.getComponent() == null) {
            intent.setPackage(SearchApps.PKG_FREEZONA);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        prefs.recordAppLaunch(appPackage);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, T.of("Не удалось открыть: ") + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private Intent pageIntent(String uri) throws Exception {
        Intent parsed = Intent.parseUri(uri, Intent.URI_INTENT_SCHEME);
        android.net.Uri data = parsed.getData();
        if (data != null && "kpatv".equals(data.getScheme())) {
            String filmId = data.getQueryParameter("filmId");
            if (filmId != null) {
                Intent page = new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("kpatv://seasons?filmId=" + filmId));
                page.setPackage("ru.kinopoisk.tv");
                return page;
            }
        }
        return parsed;
    }
}
