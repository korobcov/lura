package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Renders media shelves, hydrates card metadata/posters, picks app-row backdrop, and shows hide dialogs. */
final class ShelfRenderer {

    interface Host {
        Activity activity();
        Prefs prefs();
        HideStore hideStore();
        PosterStore posterStore();
        Panel details();
        Drawable appIcon(String pkg);
        void onCardClick(Card.Item item);
        void onCardFocused(Card card, Card.Item item);
        void onFirstFocusable(View v);
        void onRebuildNeeded();
    }

    private final Host host;
    private final Map<String, View> blocks = new HashMap<>();
    private final Map<String, List<View>> shelfCards = new HashMap<>();
    private final Random bgRandom = new Random();
    private String lastAppRandomBgKey;

    ShelfRenderer(Host host) {
        this.host = host;
    }

    void clear() {
        blocks.clear();
        shelfCards.clear();
    }

    boolean hasBlock(String shelfId) {
        return shelfId != null && blocks.containsKey(shelfId);
    }

    View blockOf(String shelfId) {
        return shelfId == null ? null : blocks.get(shelfId);
    }

    int topOf(String shelfId) {
        View block = blockOf(shelfId);
        return block == null ? -1 : block.getTop();
    }

    boolean isTopShelf(LinearLayout root, View card) {
        return root != null && root.getChildCount() > 1 && blocks.get(card.getTag()) == root.getChildAt(1);
    }

    /** First card of the topmost media shelf (below the apps row), or null if none exist. */
    View firstTopShelfCard(LinearLayout root) {
        if (root == null || root.getChildCount() <= 1) return null;
        View topBlock = root.getChildAt(1);
        for (Map.Entry<String, View> e : blocks.entrySet()) {
            if (e.getValue() == topBlock) {
                List<View> cards = shelfCards.get(e.getKey());
                if (cards != null && !cards.isEmpty()) return cards.get(0);
            }
        }
        return null;
    }

    View cardAt(String shelfId, int index) {
        List<View> cards = shelfCards.get(shelfId);
        if (cards == null || cards.isEmpty()) return null;
        int i = Math.max(0, Math.min(index, cards.size() - 1));
        return cards.get(i);
    }

    void addEmptyState(LinearLayout root) {
        Activity act = host.activity();
        TextView none = new TextView(act);
        none.setText(T.of("Пока нечего показывать.\n\nЗапустите фильм или серию в Кинопоиске или Plex — ")
                + T.of("просмотр появится здесь, а приложения добавят своё в избранное."));
        none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        none.setTextColor(0xFF9C9CA6);
        none.setLineSpacing(Ui.dp(act, 6), 1f);
        none.setPadding(Ui.dp(act, 8), Ui.dp(act, 40), Ui.dp(act, 40), 0);
        root.addView(none);
    }

    void addHiddenUndoButton(LinearLayout root) {
        final HideStore hideStore = host.hideStore();
        if (hideStore.countAll() <= 0) return;
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();
        final TextView undo = new TextView(act);
        undo.setText(T.hiddenCount(hideStore.countAll()));
        undo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        undo.setTextColor(0xFFE6E1E6);
        undo.setGravity(Gravity.CENTER);
        undo.setPadding(Ui.dp(act, 26), Ui.dp(act, 13), Ui.dp(act, 26), Ui.dp(act, 13));
        undo.setBackground(AppsShelfController.tileFace(act, prefs, false));
        undo.setFocusable(true);
        undo.setClickable(true);
        undo.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                undo.setBackground(AppsShelfController.tileFace(act, prefs, focused));
            }
        });
        undo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideStore.clearAll();
                host.onRebuildNeeded();
            }
        });
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ulp.setMargins(Ui.dp(act, 8), Ui.dp(act, 22), 0, Ui.dp(act, 8));
        undo.setLayoutParams(ulp);
        root.addView(undo);
    }

    /** Show first or random card's backdrop on the apps row if enabled; otherwise keep the standard background. */
    void updateAppRowBackdrop(List<ShelfModel.Shelf> shown) {
        Panel details = host.details();
        if (details == null) return;
        boolean found = false;
        String bgMode = host.prefs().appRowBackdropMode();
        if (Prefs.APP_ROW_BG_RANDOM.equals(bgMode)) {
            List<Card.Item> pool = new ArrayList<>();
            for (ShelfModel.Shelf shelf : shown) {
                for (Card.Item item : shelf.items) {
                    if (item != null) pool.add(item);
                }
            }
            if (!pool.isEmpty()) {
                Card.Item picked = pickRandomBackdropItem(pool);
                if (picked != null) {
                    details.showBackdrop(picked);
                    found = true;
                }
            }
        } else if (Prefs.APP_ROW_BG_FIRST.equals(bgMode)) {
            for (ShelfModel.Shelf shelf : shown) {
                if (!shelf.items.isEmpty()) {
                    details.showBackdrop(shelf.items.get(0));
                    found = true;
                    break;
                }
            }
        }
        if (!found) details.clearBackdrop();
    }

    private Card.Item pickRandomBackdropItem(List<Card.Item> pool) {
        if (pool == null || pool.isEmpty()) return null;
        List<Card.Item> candidates = pool;
        if (pool.size() > 1 && lastAppRandomBgKey != null) {
            List<Card.Item> fresh = new ArrayList<>(pool.size() - 1);
            for (Card.Item item : pool) {
                String k = item.pkg + "|" + item.title + "|" + item.poster;
                if (!k.equals(lastAppRandomBgKey)) fresh.add(item);
            }
            if (!fresh.isEmpty()) candidates = fresh;
        }
        Card.Item picked = candidates.get(bgRandom.nextInt(candidates.size()));
        lastAppRandomBgKey = picked.pkg + "|" + picked.title + "|" + picked.poster;
        return picked;
    }

    void addShelfBlock(LinearLayout root, final ShelfModel.Shelf shelf, String selectedPkg) {
        final Activity act = host.activity();
        final Prefs prefs = host.prefs();
        final PosterStore posterStore = host.posterStore();
        Panel details = host.details();

        LinearLayout block = new LinearLayout(act);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setClipChildren(false);
        block.setClipToPadding(false);
        boolean showPanel = prefs.showDetailsPanel();
        int panelGap = showPanel ? Ui.dp(act, 28) : 0;
        int panelReserve = showPanel ? ((details != null ? details.width(prefs) : Ui.dp(act, 336)) + panelGap) : 0;
        // Fixed right inset for the detail panel when enabled: neither titles nor posters ever enter its zone.
        block.setPadding(0, 0, panelReserve, Ui.dp(act, 10));

        LinearLayout header = new LinearLayout(act);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        // The app's own icon in front of its shelf title, as the reference shows.
        String iconPkg = shelf.id != null && shelf.id.startsWith("app:") ? shelf.id.substring(4)
                : (shelf.continueShelf ? selectedPkg : null);
        Drawable shelfIcon = iconPkg == null ? null : host.appIcon(iconPkg);
        if (shelfIcon != null) {
            ImageView icon = new ImageView(act);
            icon.setImageDrawable(shelfIcon);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(act, 22), Ui.dp(act, 22));
            ilp.rightMargin = Ui.dp(act, 8);
            header.addView(icon, ilp);
        }

        TextView title = new TextView(act);
        title.setText(shelf.title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTextColor(0xFFE2E8F0);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(title);

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(Ui.dp(act, 6), Ui.dp(act, 12), 0, Ui.dp(act, 8));
        header.setLayoutParams(hlp);
        block.addView(header);

        if (shelf.items.isEmpty()) {
            TextView none = new TextView(act);
            none.setText(T.of("Пока пусто. Запустите фильм — он появится здесь."));
            none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            none.setTextColor(0xFF7C7C85);
            none.setPadding(Ui.dp(act, 8), 0, 0, Ui.dp(act, 12));
            block.addView(none);
        } else {
            boolean hasPortrait = false;
            for (Card.Item it : shelf.items) {
                if (!Youtube.isYoutube(it.pkg)) {
                    hasPortrait = true;
                    break;
                }
            }
            // Fit whole cards strictly inside the left zone (or full width when panel is hidden).
            final int margin = Ui.dp(act, 14);
            int screenW = act.getResources().getDisplayMetrics().widthPixels;
            int avail = Math.max(Ui.dp(act, 260), screenW - Ui.dp(act, 48) - Ui.dp(act, 48) - panelReserve);
            String sizePref = prefs.posterSize();
            int count;
            if (!showPanel) {
                if (hasPortrait) {
                    count = Prefs.SMALL.equals(sizePref) ? 6 : Prefs.LARGE.equals(sizePref) ? 4 : 5;
                } else {
                    count = Prefs.SMALL.equals(sizePref) ? 4 : 3;
                }
            } else if (hasPortrait) {
                count = Prefs.SMALL.equals(sizePref) ? 4 : Prefs.LARGE.equals(sizePref) ? 2 : 3;
            } else {
                count = Prefs.SMALL.equals(sizePref) ? 3 : 2;
            }
            int computedW = Math.max(Ui.dp(act, 106), (avail - (count - 1) * margin) / count);
            if (showPanel && hasPortrait && count == 2) computedW = Math.min(computedW, Ui.dp(act, 192));
            final int cardW = computedW;

            Row scroll = new Row(act);
            scroll.setStep(cardW + margin);
            scroll.setStrictRightClip(showPanel);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.setClipChildren(false);
            scroll.setClipToPadding(false);
            LinearLayout line = new LinearLayout(act);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.TOP);
            line.setClipChildren(false);
            line.setClipToPadding(false);
            line.setPadding(0, Ui.dp(act, 4), 0, Ui.dp(act, 4));
            List<View> cardsOfShelf = new ArrayList<>();
            shelfCards.put(shelf.id, cardsOfShelf);

            for (int i = 0; i < shelf.items.size(); i++) {
                final Card.Item item = shelf.items.get(i);
                final Card card = new Card(act, item, new View.OnClickListener() {
                    @Override public void onClick(View v) { host.onCardClick(item); }
                }, new Runnable() {
                    @Override public void run() { askCardMenu(item, shelf); }
                }, prefs, Youtube.isYoutube(item.pkg), cardW, hasPortrait);
                card.setTag(shelf.id);

                card.setFocusListener(new Card.FocusListener() {
                    @Override public void onFocusChange(boolean focused) {
                        if (focused) host.onCardFocused(card, item);
                    }
                });

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        cardW, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = margin;
                card.setLayoutParams(lp);
                line.addView(card);
                cardsOfShelf.add(card);

                host.onFirstFocusable(card);

                final String itemKey = HideStore.keyOf(item) + "|" + prefs.tmdbLangCode();
                // A poster already known from an earlier launch is painted straight away: no still,
                // no swap, no blink. Its title is painted too — but if an older build cached only the
                // poster, the name is still looked up, in the background.
                final String cachedPoster = item.tmdbPoster != null ? item.tmdbPoster
                        : posterStore.known(itemKey) ? posterStore.get(itemKey) : null;
                String cachedTitle = posterStore.getTitle(itemKey);
                // A language without its own translation gets the English title from the cache.
                if (T.isArabic() && cachedTitle != null && !cachedTitle.isEmpty()
                        && !Tmdb.hasArabic(cachedTitle)) {
                    String english = posterStore.getEnglish(itemKey);
                    if (english != null && !english.isEmpty()) cachedTitle = english;
                }
                if (cachedPoster != null) {
                    item.tmdbPoster = cachedPoster;
                    if (!cachedPoster.isEmpty()) card.setPoster(cachedPoster);
                    if (cachedTitle != null && !cachedTitle.isEmpty()) {
                        card.setTitle(cachedTitle);
                        englishTitleIfNeeded(card, itemKey, item.title, item.series, cachedTitle);
                    }
                }
                if (cachedTitle == null || cachedTitle.isEmpty()) {
                    final String titleText = item.title;
                    final boolean series = item.series;
                    Tmdb.find(act, titleText, series, new Tmdb.Callback() {
                        @Override public void onResult(JSONObject found) {
                            String url = Tmdb.posterUrl(found);
                            String loc = Tmdb.localizedTitle(found);
                            item.tmdbPoster = url == null ? "" : url;
                            posterStore.put(itemKey, item.tmdbPoster, loc);
                            if (url != null && cachedPoster == null) card.setPoster(url);
                            card.setTitle(loc);
                        }
                    });
                }
            }
            scroll.addView(line);
            // Exactly `count` whole posters fit to the left of the detail panel. A wider viewport
            // exposes a misleading sliver of the next card at the panel's edge.
            int rowW = Math.min(avail, count * cardW + (count - 1) * margin);
            block.addView(scroll, new LinearLayout.LayoutParams(rowW,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            // At the end of a row the scroll stops a few pixels short of a card boundary, which
            // leaves the first card cut at the edge. A tail on the right makes the end land on a
            // boundary too, so the last cards keep the same margin as everywhere else.
            final Row row = scroll;
            final LinearLayout content = line;
            scroll.post(new Runnable() {
                @Override public void run() {
                    int view = row.getWidth();
                    int width = content.getWidth();
                    if (view <= 0 || width <= view) return;
                    int step = cardW + margin;
                    int rest = (width - view) % step;
                    if (rest == 0) return;
                    content.setPadding(0, Ui.dp(act, 4), step - rest, Ui.dp(act, 4));
                }
            });
        }

        blocks.put(shelf.id, block);
        root.addView(block);
    }

    /**
     * TMDB often has no Arabic title and answers with the original script (Korean, Japanese).
     * English reads better there, so it is looked up once and painted over.
     */
    private void englishTitleIfNeeded(final Card card, final String itemKey, final String title,
                                      final boolean series, final String shown) {
        if (!T.isArabic() || shown == null || Tmdb.hasArabic(shown)) return;
        final PosterStore posterStore = host.posterStore();
        final String cachedEnglish = posterStore.getEnglish(itemKey);
        if (cachedEnglish != null && !cachedEnglish.isEmpty()) {
            card.setTitle(cachedEnglish);
            return;
        }
        Activity act = host.activity();
        Tmdb.findIn(act, title, series, "en-US", new Handler(act.getMainLooper()),
                new Tmdb.Callback() {
                    @Override public void onResult(JSONObject en) {
                        String name = Tmdb.localizedTitle(en);
                        if (name == null) return;
                        posterStore.putEnglish(itemKey, name);
                        card.setTitle(name);
                    }
                });
    }

    void askCardMenu(final Card.Item item, final ShelfModel.Shelf shelf) {
        final Activity act = host.activity();
        final Dialog dialog = new Dialog(act);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(act, 28), Ui.dp(act, 24), Ui.dp(act, 28), Ui.dp(act, 22));
        box.setBackground(Ui.round(0x00000000, Ui.dp(act, 14)));

        // The dialog names the title the viewer saw on the card, not the service's own spelling.
        String knownTitle = host.posterStore().getTitle(HideStore.keyOf(item) + "|" + host.prefs().tmdbLangCode());
        if (knownTitle == null || knownTitle.isEmpty()) knownTitle = item.title;

        TextView title = new TextView(act);
        title.setText(knownTitle);
        title.setMaxLines(2);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(0xFFF2F2F5);
        box.addView(title);

        TextView sub = new TextView(act);
        sub.setText(shelf.title);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setTextColor(0xFF9C9CA6);
        sub.setPadding(0, Ui.dp(act, 6), 0, Ui.dp(act, 16));
        box.addView(sub);

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        row.setPadding(Ui.dp(act, 2), Ui.dp(act, 2), Ui.dp(act, 2), Ui.dp(act, 2));

        View hide = dialogButton(act, host.prefs(), T.of("Скрыть"));
        hide.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int index = shelf.items.indexOf(item);
                host.hideStore().hide(item, shelf.continueShelf);
                dialog.dismiss();
                host.onRebuildNeeded();
                // Hiding one card must not throw the viewer back to the top of the screen.
                View next = cardAt(shelf.id, index);
                if (next != null) {
                    final View target = next;
                    target.post(new Runnable() {
                        @Override public void run() { target.requestFocus(); }
                    });
                }
            }
        });
        row.addView(hide);

        View cancel = dialogButton(act, host.prefs(), T.of("Отмена"));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = Ui.dp(act, 12);
        cancel.setLayoutParams(clp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        row.addView(cancel);

        box.addView(row);
        Ui.rtl(box);
        dialog.setContentView(box);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            dialog.getWindow().setLayout(Ui.dp(act, 760), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
        hide.requestFocus();
    }

    private static View dialogButton(final Activity act, final Prefs prefs, String label) {
        final TextView b = new TextView(act);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(act, 24), Ui.dp(act, 13), Ui.dp(act, 24), Ui.dp(act, 13));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFE6E1E6);
        b.setBackground(AppsShelfController.tileFace(act, prefs, false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                // No scale in dialogs: the grown button is clipped by its row and the frame gets cut.
                b.setBackground(AppsShelfController.tileFace(act, prefs, focused));
            }
        });
        return b;
    }
}
