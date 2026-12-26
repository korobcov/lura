package com.nsof.tvhistory;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * The launcher's detail layer: a backdrop of the focused title with a panel of its facts on the
 * right. Nothing here is focusable — the focus stays on the card the viewer is looking at.
 */
final class Panel {

    private final Activity host;
    private final ImageView backdrop;
    private final View scrim;
    private final View leftScrim;
    private final View topScrim;
    private final View bottomScrim;
    private final LinearLayout panel;
    private final TextView title;
    private final TextView meta;
    private final TextView genres;
    private final TextView overview;
    private final TextView progress;
    private final View divider;
    private final FrameLayout barTrack;
    private final View bar;
    private final Handler ui = new Handler(Looper.getMainLooper());

    /** Told when the panel appears or goes: the shelves give it room. */
    interface Listener {
        void onPanelVisible(boolean visible);
    }

    private Listener listener;

    void setListener(Listener l) {
        listener = l;
    }

    private int panelWidth;

    /** Width the shelves must keep free on the right while the panel is open. */
    int width() {
        return panelWidth;
    }

    int width(Prefs prefs) {
        return prefs == null || prefs.showDetailsPanel() ? panelWidth : 0;
    }

    void placeAbove(View content) {
        backdrop.bringToFront();
        scrim.bringToFront();
        leftScrim.bringToFront();
        topScrim.bringToFront();
        bottomScrim.bringToFront();
        content.bringToFront();
        panel.bringToFront();
    }

    private String shownKey;
    private String backdropKey;
    private int token;
    private boolean currentHasProgress;

    Panel(Activity host, FrameLayout frame) {
        this.host = host;

        backdrop = new ImageView(host);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdrop.setAlpha(0f);
        android.graphics.ColorMatrix brighten = new android.graphics.ColorMatrix();
        brighten.setScale(1.12f, 1.12f, 1.12f, 1f);
        backdrop.setColorFilter(new android.graphics.ColorMatrixColorFilter(brighten));
        // At the very bottom of the frame: the picture and its scrim sit under the shelves, not over.
        frame.addView(backdrop, 0, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Two layers: the whole screen dimmed a little, and the left edge darkened more so the
        // clock, the date and the app row always read over a bright frame.
        scrim = new View(host);
        scrim.setBackgroundColor(0x240D1015);
        scrim.setAlpha(0f);
        frame.addView(scrim, 1, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        leftScrim = new View(host);
        GradientDrawable leftFade = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xBF0D1015, 0x590D1015, 0x000D1015});
        leftScrim.setBackground(leftFade);
        leftScrim.setAlpha(0f);
        frame.addView(leftScrim, 2, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        topScrim = new View(host);
        GradientDrawable topFade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x520D1015, 0x180D1015, 0x000D1015});
        topScrim.setBackground(topFade);
        topScrim.setAlpha(0f);
        frame.addView(topScrim, 3, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        bottomScrim = new View(host);
        GradientDrawable bottomFade = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0x800D1015, 0x260D1015, 0x000D1015});
        bottomScrim.setBackground(bottomFade);
        bottomScrim.setAlpha(0f);
        frame.addView(bottomScrim, 4, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        panel = new LinearLayout(host);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22), dp(18), dp(22), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xDE161A22);   // ~87% dark frosted glass, as on the reference
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0x29FFFFFF);
        panel.setBackground(bg);
        panel.setElevation(dp(10));
        panel.setAlpha(0f);

        title = new TextView(host);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        title.setTextColor(0xFFFFFFFF);
        title.setSingleLine(false);
        title.setMaxLines(2);
        title.setLineSpacing(dp(1), 1f);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        panel.addView(title);

        meta = new TextView(host);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        meta.setTextColor(0xFF94A3B8);
        meta.setMaxLines(2);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        meta.setPadding(0, dp(6), 0, dp(10));
        panel.addView(meta);

        genres = new TextView(host);
        genres.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        genres.setTextColor(0xFFA5B4C8);
        genres.setSingleLine(true);
        genres.setEllipsize(android.text.TextUtils.TruncateAt.END);
        genres.setPadding(0, 0, 0, dp(8));
        genres.setVisibility(View.GONE);
        panel.addView(genres);

        overview = new TextView(host);
        overview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        overview.setTextColor(0xFFCBD5E1);
        overview.setLineSpacing(dp(2), 1f);
        overview.setMaxLines(4);
        overview.setEllipsize(android.text.TextUtils.TruncateAt.END);
        panel.addView(overview, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        divider = new View(host);
        GradientDrawable line = new GradientDrawable();
        line.setColor(0x26FFFFFF);
        divider.setBackground(line);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dlp.topMargin = dp(12);
        panel.addView(divider, dlp);

        progress = new TextView(host);
        progress.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        progress.setTextColor(0xFFCBD5E1);
        progress.setSingleLine(true);
        progress.setEllipsize(android.text.TextUtils.TruncateAt.END);
        progress.setPadding(0, dp(10), 0, dp(6));
        panel.addView(progress);

        barTrack = new FrameLayout(host);
        GradientDrawable track = new GradientDrawable();
        track.setCornerRadius(dp(2));
        track.setColor(0x38FFFFFF);
        barTrack.setBackground(track);
        bar = new View(host);
        GradientDrawable fill = new GradientDrawable();
        fill.setCornerRadius(dp(2));
        fill.setColor(0xFF5CE1E6);
        bar.setBackground(fill);
        barTrack.addView(bar, new FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT));
        panel.addView(barTrack, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(4)));

        // Responsive ~35% width on 1080p TVs, with safe overscan margins so it never crowds the
        // bottom screen edge or rises into the apps row above.
        int screenW = host.getResources().getDisplayMetrics().widthPixels;
        panelWidth = Math.max(dp(316), Math.min(dp(356), (int) (screenW * 0.35f)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                panelWidth, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.END | Gravity.BOTTOM;
        lp.rightMargin = dp(48);
        lp.bottomMargin = dp(36);
        frame.addView(panel, lp);
        applyPrefs(new Prefs(host));
        panel.setVisibility(View.GONE);
        backdrop.setVisibility(View.GONE);
        scrim.setVisibility(View.GONE);
        leftScrim.setVisibility(View.GONE);
        topScrim.setVisibility(View.GONE);
        bottomScrim.setVisibility(View.GONE);
    }

    void applyPrefs(Prefs prefs) {
        if (prefs == null) return;
        GradientDrawable fill = new GradientDrawable();
        fill.setCornerRadius(dp(2));
        fill.setColor(Ui.accent(prefs));
        bar.setBackground(fill);

        String dim = prefs.backdropDim();
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(glassColor(dim));
        panelBg.setCornerRadius(dp(16));
        panelBg.setStroke(dp(1), 0x29FFFFFF);
        panel.setBackground(panelBg);

        if (Prefs.DIM_LOW.equals(dim)) {
            scrim.setBackgroundColor(0x140D1015);
            leftScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0x990D1015, 0x3D0D1015, 0x000D1015}));
            bottomScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                    new int[]{0x590D1015, 0x180D1015, 0x000D1015}));
        } else if (Prefs.DIM_HIGH.equals(dim)) {
            scrim.setBackgroundColor(0x590D1015);
            leftScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xE00D1015, 0x800D1015, 0x000D1015}));
            bottomScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                    new int[]{0xB80D1015, 0x4D0D1015, 0x000D1015}));
        } else {
            scrim.setBackgroundColor(0x240D1015);
            leftScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xBF0D1015, 0x590D1015, 0x000D1015}));
            bottomScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                    new int[]{0x800D1015, 0x260D1015, 0x000D1015}));
        }

        if (!prefs.showBackdrop()) {
            backdropKey = null;
            backdrop.setImageDrawable(null);
            backdrop.setVisibility(View.GONE);
            scrim.setVisibility(View.GONE);
            leftScrim.setVisibility(View.GONE);
            topScrim.setVisibility(View.GONE);
            bottomScrim.setVisibility(View.GONE);
        }
        if (!prefs.showDetailsPanel()) {
            shownKey = null;
            panel.setVisibility(View.GONE);
        }
    }

    static int glassColor(String dim) {
        if (Prefs.DIM_LOW.equals(dim)) return 0xA6161A22;
        if (Prefs.DIM_HIGH.equals(dim)) return 0xDE161A22;
        return 0xBF161A22;
    }

    /** Only the picture behind the shelves: shown at start and while the focus is on an app. */
    void showBackdrop(final Card.Item item) {
        if (item == null) return;
        Prefs p = new Prefs(host);
        if (!p.showBackdrop()) {
            applyPrefs(p);
            return;
        }
        final String key = itemKey(item);
        if (key.equals(backdropKey) && backdrop.getVisibility() == View.VISIBLE) return;
        backdropKey = key;
        final int mine = ++token;
        revealBackdrop();
        loadPicture(item, mine);
    }

    /** Facts for the focused card; TMDB fills in the rest when it answers. */
    void show(final Card.Item item) {
        Prefs p = new Prefs(host);
        applyPrefs(p);
        boolean wantPanel = p.showDetailsPanel();
        boolean wantBackdrop = p.showBackdrop();
        if (!wantPanel && !wantBackdrop) return;

        final String key = itemKey(item);
        if (key.equals(shownKey) && (!wantPanel || panel.getVisibility() == View.VISIBLE)) return;
        shownKey = key;
        backdropKey = wantBackdrop ? key : null;
        final int mine = ++token;

        String progressText = progressLine(item);
        boolean hasProgress = !progressText.isEmpty();
        currentHasProgress = hasProgress;

        if (wantPanel) {
            setTitleText(item.title);
            String kind = Youtube.isYoutube(item.pkg) ? null : item.series ? T.of("сериал") : T.of("фильм");
            if (Youtube.isYoutube(item.pkg)) {
                meta.setText(youtubeMeta(item));
                loadYoutubeChannel(item, mine);
            } else {
                meta.setText(RatingLine.make(host, null, kind,
                        item.season, item.episode, item.app, 0, null));
            }
            genres.setText("");
            genres.setVisibility(View.GONE);
            setOverviewText("", hasProgress ? 4 : 5);
            progress.setText(progressText);
            progress.setVisibility(hasProgress ? View.VISIBLE : View.GONE);
            divider.setVisibility(hasProgress ? View.VISIBLE : View.GONE);
            if (hasProgress) {
                final int percent = Math.max(0, Math.min(100,
                        Math.round(100f * item.position / item.duration)));
                barTrack.setVisibility(View.VISIBLE);
                barTrack.post(new Runnable() {
                    @Override public void run() {
                        if (mine != token) return;
                        int width = barTrack.getWidth();
                        if (width <= 0) width = panelWidth - panel.getPaddingLeft() - panel.getPaddingRight();
                        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bar.getLayoutParams();
                        lp.width = Math.max(percent == 0 ? 0 : 1, width * percent / 100);
                        lp.height = FrameLayout.LayoutParams.MATCH_PARENT;
                        bar.setLayoutParams(lp);
                    }
                });
            } else {
                barTrack.setVisibility(View.GONE);
            }
            reveal(true);
        } else {
            if (wantBackdrop) revealBackdrop();
        }

        if (wantBackdrop && item.poster != null && !item.poster.isEmpty()) paintBackdrop(item.poster);

        Tmdb.find(host, item.title, item.series, new Tmdb.Callback() {
            @Override public void onResult(JSONObject json) {
                if (mine != token || host.isFinishing()) return;
                if (json == null) {
                    if (wantPanel) {
                        loadYoutubeOverview(item, mine);
                        loadAnixartOverview(item, item.year, currentHasProgress ? 4 : 5, mine);
                    }
                    return;
                }
                if (wantPanel) {
                    String name = Tmdb.localizedTitle(json);
                    if (name != null && !name.isEmpty()) setTitleText(name);
                    showMeta(item, json, null);
                    boolean showGenres = false;
                    if (new Prefs(host).showPanelGenres() && !Youtube.isYoutube(item.pkg)) {
                        String g = Tmdb.genres(json, 3);
                        if (!g.isEmpty()) {
                            genres.setText(g);
                            genres.setVisibility(View.VISIBLE);
                            showGenres = true;
                        }
                    }
                    if (!showGenres) {
                        genres.setText("");
                        genres.setVisibility(View.GONE);
                    }
                    if (!Youtube.isYoutube(item.pkg)) {
                        String omdbTitle = Tmdb.text(json, "original_title");
                        if (omdbTitle == null) omdbTitle = Tmdb.text(json, "original_name");
                        if (omdbTitle == null) omdbTitle = Tmdb.text(json, "title");
                        if (omdbTitle == null) omdbTitle = Tmdb.text(json, "name");
                        Omdb.ratings(host, omdbTitle, Tmdb.year(json), item.series, new Omdb.Callback() {
                            @Override public void onResult(String ratings) {
                                if (mine == token && !host.isFinishing()) showMeta(item, json, ratings);
                            }
                        });
                    }
                    String ov = (item.year != null && item.overview != null)
                            ? item.overview : Tmdb.text(json, "overview");
                    int ovLines = showGenres ? (currentHasProgress ? 3 : 4) : (currentHasProgress ? 4 : 5);
                    if (title.getMaxLines() > 2 && ovLines > 3) ovLines--;
                    setOverviewText(ov, ovLines);
                    loadYoutubeOverview(item, mine);
                    if (ov == null || ov.trim().isEmpty()) {
                        loadAnixartOverview(item, item.year != null ? item.year : Tmdb.year(json), ovLines, mine);
                    }
                }
                if (wantBackdrop) {
                    String bg = (item.year != null && item.backdrop != null)
                            ? item.backdrop : Tmdb.backdropUrl(json);
                    if (bg != null) paintBackdrop(bg);
                }
            }
        });
    }

    private void setTitleText(String raw) {
        final String clean = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
        final int maxLines;
        final float sp;
        if (clean.length() > 72) {
            sp = 15f;
            maxLines = 4;
        } else if (clean.length() > 38) {
            sp = 17f;
            maxLines = 3;
        } else {
            sp = 20f;
            maxLines = 2;
        }
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        title.setMaxLines(maxLines);
        title.setText(clean);
        final int mine = token;
        title.post(new Runnable() {
            @Override public void run() {
                if (mine != token || host.isFinishing()) return;
                android.text.Layout layout = title.getLayout();
                if (layout == null || layout.getLineCount() == 0) return;
                int lines = layout.getLineCount();
                int last = Math.min(maxLines, lines) - 1;
                if (lines <= maxLines && layout.getEllipsisCount(last) == 0) return;
                int cut = layout.getEllipsisCount(last) > 0
                        ? layout.getLineStart(last) + layout.getEllipsisStart(last)
                        : layout.getLineVisibleEnd(last);
                cut = Math.max(0, Math.min(cut, clean.length()));
                if (cut < clean.length()) {
                    int spIdx = clean.lastIndexOf(' ', Math.max(0, cut - 1));
                    if (spIdx > 0) cut = spIdx;
                }
                String trimmed = clean.substring(0, cut).replaceAll("[,;:\\-—–(\\[\\s]+$", "");
                if (!trimmed.isEmpty()) title.setText(trimmed + "…");
            }
        });
    }

    private void loadAnixartOverview(final Card.Item item, final String year,
                                     final int maxLines, final int mine) {
        if (!SearchApps.PKG_ANIXART.equals(item.pkg)) return;
        Anixart.overview(host, item.title, item.intentUri, year, new Anixart.Callback() {
            @Override public void onResult(String text) {
                if (mine == token && !host.isFinishing() && text != null && !text.trim().isEmpty()) {
                    setOverviewText(text, maxLines);
                }
            }
        });
    }

    /** Normalizes whitespace and trims at a clean word boundary instead of chopping mid-word. */
    private void setOverviewText(String raw, final int maxLines) {
        final String clean = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) {
            overview.setText("");
            overview.setVisibility(View.GONE);
            return;
        }
        overview.setMaxLines(maxLines);
        overview.setVisibility(View.VISIBLE);
        overview.setText(clean);
        final int mine = token;
        overview.post(new Runnable() {
            @Override public void run() {
                if (mine != token || host.isFinishing()) return;
                android.text.Layout layout = overview.getLayout();
                if (layout == null) return;
                int lines = layout.getLineCount();
                if (lines == 0) return;
                int last = Math.min(maxLines, lines) - 1;
                if (lines <= maxLines && layout.getEllipsisCount(last) == 0) return;
                int cut = layout.getEllipsisCount(last) > 0
                        ? layout.getLineStart(last) + layout.getEllipsisStart(last)
                        : layout.getLineVisibleEnd(last);
                cut = Math.max(0, Math.min(cut, clean.length()));
                if (cut < clean.length()) {
                    int sp = clean.lastIndexOf(' ', Math.max(0, cut - 1));
                    if (sp > cut / 2) cut = sp;
                }
                String trimmed = clean.substring(0, cut).replaceAll("[,;:\\-—–(\\[\\s]+$", "");
                if (!trimmed.isEmpty()) overview.setText(trimmed + "…");
            }
        });
    }

    private void showMeta(Card.Item item, JSONObject json, String ratings) {
        double tmdb = new Prefs(host).showTmdb()
                ? (item.year != null ? item.tmdbRating : Tmdb.rating(json)) : 0;
        String kind = Youtube.isYoutube(item.pkg) ? null : Tmdb.kind(json);
        String year = item.year != null && !item.year.isEmpty() ? item.year : Tmdb.year(json);
        meta.setText(RatingLine.make(host, year, kind,
                item.season, item.episode, item.app, tmdb, ratings));
    }

    private void loadYoutubeOverview(Card.Item item, final int mine) {
        if (!Youtube.isYoutube(item.pkg)) return;
        Youtube.overview(host, item.intentUri, new Youtube.Callback() {
            @Override public void onResult(String text) {
                if (mine == token && !host.isFinishing() && text != null && !text.isEmpty()) {
                    setOverviewText(text, currentHasProgress ? 4 : 5);
                }
            }
        });
    }

    /** The YouTube meta line: the app name and, once known, the channel the video came from. */
    private CharSequence youtubeMeta(Card.Item item) {
        String app = item.app == null || item.app.isEmpty() ? "YouTube" : item.app;
        String channel = item.channel == null || item.channel.isEmpty() ? null : item.channel;
        return RatingLine.make(host, null, null, 0, 0,
                channel == null ? app : app + " • " + channel, 0, null);
    }

    private void loadYoutubeChannel(final Card.Item item, final int mine) {
        if (!Youtube.isYoutube(item.pkg)) return;
        Youtube.channel(host, item.intentUri, new Youtube.Callback() {
            @Override public void onResult(String channel) {
                if (mine == token && !host.isFinishing() && channel != null && !channel.isEmpty()) {
                    item.channel = channel;
                    meta.setText(youtubeMeta(item));
                }
            }
        });
    }

    void hide() {
        if (shownKey != null) {
            shownKey = null;
            token++;
            reveal(false);
        }
        if (!new Prefs(host).appRowMovieBackdrop()) {
            clearBackdrop();
        }
    }

    void clearBackdrop() {
        backdropKey = null;
        token++;
        backdrop.animate().cancel();
        backdrop.setTag(null);
        backdrop.setImageDrawable(null);
        backdrop.setVisibility(View.GONE);
        scrim.setVisibility(View.GONE);
        leftScrim.setVisibility(View.GONE);
        topScrim.setVisibility(View.GONE);
        bottomScrim.setVisibility(View.GONE);
    }

    private void revealBackdrop() {
        backdrop.setVisibility(View.VISIBLE);
        scrim.setVisibility(View.VISIBLE);
        leftScrim.setVisibility(View.VISIBLE);
        topScrim.setVisibility(View.VISIBLE);
        bottomScrim.setVisibility(View.VISIBLE);
    }

    /** The card's own still is the fallback when TMDB has no backdrop for it. */
    private void loadPicture(final Card.Item item, final int mine) {
        final boolean hasPoster = item.poster != null && !item.poster.isEmpty();
        Tmdb.find(host, item.title, item.series, new Tmdb.Callback() {
            @Override public void onResult(JSONObject json) {
                if (mine != token) return;
                String bg = json == null ? null : Tmdb.backdropUrl(json);
                if (bg != null) {
                    paintBackdrop(bg);
                } else if (hasPoster) {
                    paintBackdrop(item.poster);
                } else {
                    clearBackdrop();
                }
            }
        });
    }

    private void paintBackdrop(String url) {
        ImageLoader.loadBackdrop(host, url, backdrop);
        if (backdrop.getAlpha() < 1f) {
            backdrop.animate().alpha(1f).setDuration(180).start();
            fadeScrims(1f, 180);
        }
    }

    private void fadeScrims(float alpha, long duration) {
        scrim.animate().alpha(alpha).setDuration(duration).start();
        leftScrim.animate().alpha(alpha).setDuration(duration).start();
        topScrim.animate().alpha(alpha).setDuration(duration).start();
        bottomScrim.animate().alpha(alpha).setDuration(duration).start();
    }

    private void reveal(boolean visible) {
        if (listener != null) listener.onPanelVisible(visible);
        if (visible) {
            if (new Prefs(host).showDetailsPanel()) panel.setVisibility(View.VISIBLE);
            if (new Prefs(host).showBackdrop()) revealBackdrop();
            panel.setAlpha(1f);
            panel.setTranslationX(0f);
        } else {
            panel.animate().alpha(0f).setDuration(140).withEndAction(new Runnable() {
                @Override public void run() { panel.setVisibility(View.GONE); }
            }).start();
            panel.setTranslationX(dp(24));
        }
    }

    private String itemKey(Card.Item item) {
        return item.title + "|" + item.app + "|" + item.intentUri + "|"
                + item.season + "|" + item.episode + "|" + item.position + "|" + item.duration
                + "|" + item.poster;
    }

    private String progressLine(Card.Item item) {
        if (item.duration <= 0 || item.position <= 0) return "";
        int done = (int) (item.position / 60000L);
        int total = (int) (item.duration / 60000L);
        return T.of("Продолжить просмотр · осталось ") + Math.max(0, total - done) + T.of(" мин");
    }

    private int dp(int v) {
        return (int) (v * host.getResources().getDisplayMetrics().density + 0.5f);
    }
}
