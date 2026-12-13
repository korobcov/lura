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
import android.widget.ScrollView;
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
    private final TextView overview;
    private final TextView progress;
    private final View divider;
    private final FrameLayout barTrack;
    private final View bar;
    private final ScrollView overviewScroll;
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

    Panel(Activity host, FrameLayout frame) {
        this.host = host;

        backdrop = new ImageView(host);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdrop.setAlpha(0f);
        // At the very bottom of the frame: the picture and its scrim sit under the shelves, not over.
        frame.addView(backdrop, 0, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Two layers: the whole screen dimmed a little, and the left edge darkened more so the
        // clock, the date and the app row always read over a bright frame.
        scrim = new View(host);
        scrim.setBackgroundColor(0x4D0D1015);
        scrim.setAlpha(0f);
        frame.addView(scrim, 1, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        leftScrim = new View(host);
        GradientDrawable leftFade = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xE60D1015, 0x800D1015, 0x000D1015});
        leftScrim.setBackground(leftFade);
        leftScrim.setAlpha(0f);
        frame.addView(leftScrim, 2, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        topScrim = new View(host);
        GradientDrawable topFade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x8C0D1015, 0x260D1015, 0x000D1015});
        topScrim.setBackground(topFade);
        topScrim.setAlpha(0f);
        frame.addView(topScrim, 3, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        bottomScrim = new View(host);
        GradientDrawable bottomFade = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xB30D1015, 0x330D1015, 0x000D1015});
        bottomScrim.setBackground(bottomFade);
        bottomScrim.setAlpha(0f);
        frame.addView(bottomScrim, 4, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        panel = new LinearLayout(host);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(20), dp(24), dp(24));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE6181C24);   // 90%: the text stays readable over any frame
        bg.setCornerRadius(dp(13));
        bg.setStroke(dp(1), 0x33FFFFFF);
        panel.setBackground(bg);
        panel.setAlpha(0f);

        title = new TextView(host);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        title.setTextColor(0xFFF2F2F5);
        title.setMaxLines(2);   // long titles wrap instead of being chopped
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        panel.addView(title);

        meta = new TextView(host);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        meta.setTextColor(0xFF94A3B8);
        meta.setPadding(0, dp(8), 0, dp(12));
        panel.addView(meta);

        overviewScroll = new ScrollView(host);
        overviewScroll.setFocusable(false);
        overviewScroll.setVerticalScrollBarEnabled(false);
        overview = new TextView(host);
        overview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        overview.setTextColor(0xFFCBD5E1);
        overview.setLineSpacing(dp(2), 1f);
        overview.setMaxLines(6);
        overview.setEllipsize(android.text.TextUtils.TruncateAt.END);
        overviewScroll.addView(overview);
        panel.addView(overviewScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        divider = new View(host);
        GradientDrawable line = new GradientDrawable();
        line.setColor(0x33FFFFFF);
        divider.setBackground(line);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dlp.topMargin = dp(14);
        panel.addView(divider, dlp);

        progress = new TextView(host);
        progress.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        progress.setTextColor(0xFF94A3B8);
        progress.setPadding(0, dp(14), 0, dp(4));
        panel.addView(progress);

        barTrack = new FrameLayout(host);
        GradientDrawable track = new GradientDrawable();
        track.setCornerRadius(dp(2));
        track.setColor(0x55FFFFFF);
        barTrack.setBackground(track);
        bar = new View(host);
        bar.setBackgroundColor(0xFF7FD8C9);
        barTrack.addView(bar, new FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT));
        panel.addView(barTrack, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(3)));

        // Only reserve the height that the available facts actually use. An empty overview must not
        // leave a tall blank card over the shelf below.
        panelWidth = dp(300);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                panelWidth, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.END | Gravity.BOTTOM;
        lp.rightMargin = dp(48);
        lp.bottomMargin = dp(48);
        frame.addView(panel, lp);
        panel.setVisibility(View.GONE);
        backdrop.setVisibility(View.GONE);
        scrim.setVisibility(View.GONE);
    }

    /** Only the picture behind the shelves: shown at start and while the focus is on an app. */
    void showBackdrop(final Card.Item item) {
        if (item == null) return;
        final String key = itemKey(item);
        if (key.equals(backdropKey) && backdrop.getVisibility() == View.VISIBLE) return;
        backdropKey = key;
        final int mine = ++token;
        revealBackdrop();
        loadPicture(item, mine);
    }

    /** Facts for the focused card; TMDB fills in the rest when it answers. */
    void show(final Card.Item item) {
        final String key = itemKey(item);
        if (key.equals(shownKey) && panel.getVisibility() == View.VISIBLE) return;
        shownKey = key;
        backdropKey = key;
        final int mine = ++token;

        title.setText(item.title);
        String kind = Youtube.isYoutube(item.pkg) ? null : item.series ? T.of("сериал") : T.of("фильм");
        meta.setText(RatingLine.make(host, null, kind,
                item.season, item.episode, item.app, 0, null));
        overview.setText("");
        overviewScroll.setVisibility(View.GONE);
        String progressText = progressLine(item);
        boolean hasProgress = !progressText.isEmpty();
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
        if (item.poster != null && !item.poster.isEmpty()) paintBackdrop(item.poster);

        Tmdb.find(host, item.title, item.series, new Tmdb.Callback() {
            @Override public void onResult(JSONObject json) {
                if (mine != token || host.isFinishing()) return;
                if (json == null) {
                    loadYoutubeOverview(item, mine);
                    return;
                }
                String name = Tmdb.localizedTitle(json);
                if (name != null && !name.isEmpty()) title.setText(name);
                showMeta(item, json, null);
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
                String text = Tmdb.text(json, "overview");
                if (text != null && !text.isEmpty()) {
                    overview.setText(text);
                    overviewScroll.setVisibility(View.VISIBLE);
                }
                loadYoutubeOverview(item, mine);
                String bg = Tmdb.backdropUrl(json);
                if (bg != null) paintBackdrop(bg);
            }
        });
    }

    private void showMeta(Card.Item item, JSONObject json, String ratings) {
        double tmdb = new Prefs(host).showTmdb() ? Tmdb.rating(json) : 0;
        String kind = Youtube.isYoutube(item.pkg) ? null : Tmdb.kind(json);
        meta.setText(RatingLine.make(host, Tmdb.year(json), kind,
                item.season, item.episode, item.app, tmdb, ratings));
    }

    private void loadYoutubeOverview(Card.Item item, final int mine) {
        if (!Youtube.isYoutube(item.pkg)) return;
        Youtube.overview(host, item.intentUri, new Youtube.Callback() {
            @Override public void onResult(String text) {
                if (mine == token && !host.isFinishing() && text != null && !text.isEmpty()) {
                    overview.setText(text);
                    overviewScroll.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    void hide() {
        if (shownKey == null) return;
        shownKey = null;
        token++;
        reveal(false);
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
        if (item.poster != null && !item.poster.isEmpty()) paintBackdrop(item.poster);
        Tmdb.find(host, item.title, item.series, new Tmdb.Callback() {
            @Override public void onResult(JSONObject json) {
                if (mine != token || json == null) return;
                String bg = Tmdb.backdropUrl(json);
                if (bg != null) paintBackdrop(bg);
            }
        });
    }

    private void paintBackdrop(String url) {
        android.graphics.ColorMatrix brighten = new android.graphics.ColorMatrix();
        brighten.setScale(1.12f, 1.12f, 1.12f, 1f);
        backdrop.setColorFilter(new android.graphics.ColorMatrixColorFilter(brighten));
        ImageLoader.loadBackdrop(host, url, backdrop);
        if (backdrop.getAlpha() < 1f) {
            backdrop.animate().alpha(1f).setDuration(220).start();
            fadeScrims(1f, 220);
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
            panel.setVisibility(View.VISIBLE);
            backdrop.setVisibility(View.VISIBLE);
            scrim.setVisibility(View.VISIBLE);
            leftScrim.setVisibility(View.VISIBLE);
            topScrim.setVisibility(View.VISIBLE);
            bottomScrim.setVisibility(View.VISIBLE);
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
                + item.season + "|" + item.episode + "|" + item.position + "|" + item.duration;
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
