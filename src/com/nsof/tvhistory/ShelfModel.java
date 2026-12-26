package com.nsof.tvhistory;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.net.Uri;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Shelf data model, loading from ProgramStore, sorting, and per-app filtering. */
final class ShelfModel {

    static final String CONTINUE_ID = "continue";

    /** A shelf: stable id for storage, the title the viewer reads, and its cards. */
    static final class Shelf {
        final String id;
        final String title;
        final List<Card.Item> items;
        final boolean continueShelf;

        Shelf(String id, String title, List<Card.Item> items, boolean continueShelf) {
            this.id = id;
            this.title = title;
            this.items = items;
            this.continueShelf = continueShelf;
        }
    }

    private ShelfModel() {}

    static List<Shelf> load(Context ctx, Prefs prefs, HideStore hideStore,
                            Map<String, ApplicationInfo> appCache) {
        List<Shelf> shelves = new ArrayList<>();

        List<Card.Item> cont = ProgramStore.read(ctx, ProgramStore.WATCH_NEXT, ProgramStore.WATCH_NEXT_COLS,
                true, false, hideStore, true, appCache);
        List<Card.Item> favs = ProgramStore.read(ctx, ProgramStore.PREVIEW, ProgramStore.PREVIEW_COLS,
                true, prefs.hideKinopoiskAds(), hideStore, false, appCache);

        if (prefs.showContinue()) {
            shelves.add(new Shelf(CONTINUE_ID, T.of("Продолжить просмотр"), cont, true));
        }
        if (prefs.showFavourites()) {
            // grouped by package, so the shelf id stays the same even if the label is worded differently
            TreeMap<String, List<Card.Item>> byPkg =
                    new TreeMap<>(Collator.getInstance(new Locale("ru", "RU")));
            Map<String, String> labels = new HashMap<>();
            for (Card.Item item : favs) {
                String pkg = item.pkg == null ? (item.app == null ? "other" : item.app) : item.pkg;
                List<Card.Item> bucket = byPkg.get(pkg);
                if (bucket == null) {
                    bucket = new ArrayList<>();
                    byPkg.put(pkg, bucket);
                }
                bucket.add(item);
                if (!labels.containsKey(pkg)) labels.put(pkg, item.app == null ? pkg : item.app);
            }
            for (Map.Entry<String, List<Card.Item>> e : byPkg.entrySet()) {
                String pkg = e.getKey();
                shelves.add(new Shelf("app:" + pkg, T.of("Избранное · ") + labels.get(pkg), e.getValue(), false));
            }
        }

        orderShelves(shelves, prefs);
        for (Shelf s : shelves) orderItems(s, prefs);
        return shelves;
    }

    /** Launcher mode shows at most Continue Watching and one Favourites shelf for the active app. */
    static void orderShelves(List<Shelf> shelves, Prefs prefs) {
        for (int i = 0; i < shelves.size(); i++) {
            if (shelves.get(i).continueShelf) {
                Shelf s = shelves.remove(i);
                if (prefs.continueFirst()) shelves.add(0, s);
                else shelves.add(s);
                break;
            }
        }
    }

    static void orderItems(Shelf shelf, Prefs prefs) {
        if (Prefs.SORT_MANUAL.equals(prefs.itemSort())) {
            final List<String> order = prefs.itemOrder(shelfTitleKey(shelf));
            if (!order.isEmpty()) {
                Collections.sort(shelf.items, new Comparator<Card.Item>() {
                    @Override public int compare(Card.Item a, Card.Item b) {
                        int ia = order.indexOf(HideStore.keyOf(a));
                        int ib = order.indexOf(HideStore.keyOf(b));
                        if (ia < 0 && ib < 0) return 0;
                        if (ia < 0) return 1;
                        if (ib < 0) return -1;
                        return Integer.compare(ia, ib);
                    }
                });
            }
            return;
        }
        if (Prefs.SORT_NAME.equals(prefs.itemSort())) {
            final Collator ru = Collator.getInstance(new Locale("ru", "RU"));
            Collections.sort(shelf.items, new Comparator<Card.Item>() {
                @Override public int compare(Card.Item a, Card.Item b) { return ru.compare(a.title, b.title); }
            });
        } else {
            Collections.sort(shelf.items, new Comparator<Card.Item>() {
                @Override public int compare(Card.Item a, Card.Item b) {
                    return Long.compare(b.engagement, a.engagement);
                }
            });
        }
    }

    /** Item order is stored per shelf; the old storage used the shelf label, so keep that key. */
    static String shelfTitleKey(Shelf shelf) {
        return shelf.continueShelf ? "" : shelf.title.replace(T.of("Избранное · "), "");
    }

    /** Every shelf, or only the two that belong to the app in focus. */
    static List<Shelf> shelvesFor(List<Shelf> shelves, String pkg, String label) {
        List<Shelf> result = new ArrayList<>();
        if (pkg == null) {
            // No app chosen yet: only the shared history, no per-app favourites.
            for (Shelf shelf : shelves) {
                if (shelf.continueShelf) result.add(shelf);
            }
            return result;
        }
        String appLabel = label != null ? label : pkg;
        for (Shelf shelf : shelves) {
            if (shelf.continueShelf) {
                List<Card.Item> items = new ArrayList<>();
                for (Card.Item item : shelf.items) {
                    if (pkg.equals(item.pkg)) items.add(item);
                }
                if (!items.isEmpty()) {
                    result.add(new Shelf(shelf.id, T.of("Продолжить просмотр в ") + appLabel, items, true));
                }
            } else if (("app:" + pkg).equals(shelf.id)) {
                result.add(new Shelf(shelf.id, T.of("Избранное из ") + appLabel, shelf.items, false));
            }
        }
        return result;
    }

    static boolean allEmpty(List<Shelf> shelves) {
        for (Shelf s : shelves) if (!s.items.isEmpty()) return false;
        return true;
    }

    /** Shelf ids and labels the provider knows right now — used by the settings screen. */
    static List<String[]> shelfInventory(Context ctx) {
        List<String[]> out = new ArrayList<>();
        out.add(new String[]{CONTINUE_ID, T.of("Продолжить просмотр")});
        TreeMap<String, String> apps = new TreeMap<>(
                Collator.getInstance(new Locale("ru", "RU")));
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(Uri.parse(ProgramStore.PREVIEW),
                    new String[]{"package_name"}, null, null, null);
            while (c != null && c.moveToNext()) {
                String pkg = ProgramStore.str(c, "package_name");
                if (pkg == null || ProgramStore.NOISE.contains(pkg) || apps.containsKey(pkg)) continue;
                ApplicationInfo ai = ProgramStore.appInfo(ctx.getPackageManager(), pkg, null);
                if (ai == null) continue;
                CharSequence name = ctx.getPackageManager().getApplicationLabel(ai);
                apps.put(pkg, name == null ? pkg : name.toString());
            }
        } catch (Exception e) {
            android.util.Log.w("TVHISTORY", "shelf inventory query failed", e);
        } finally {
            if (c != null) c.close();
        }
        for (Map.Entry<String, String> e : apps.entrySet()) {
            out.add(new String[]{"app:" + e.getKey(), T.of("Избранное · ") + e.getValue()});
        }
        return out;
    }
}
