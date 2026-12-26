package com.nsof.tvhistory;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.util.Log;

/** FreeZona integration: finds a title deep-link via FreeZona's Android TV search provider. */
final class FreeZona {

    interface Callback {
        void onResult(String deepLink);
    }

    private static final Uri SEARCH_URI =
            Uri.parse("content://free.zona.TvSearchProvider/search_suggest_query");

    static void lookup(final Context ctx, final String title, final String original,
                       final String year, final Callback cb) {
        if (title == null || title.trim().isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String want = title.trim();
        final String wantNorm = stripYearSuffix(Kinopoisk.normalizeTitle(want));
        final String wantOriginal = original == null ? "" : stripYearSuffix(Kinopoisk.normalizeTitle(original));
        final int wantYear = Kinopoisk.parseYear(year);

        Io.net(new Runnable() {
            @Override public void run() {
                String link = queryProvider(ctx, want, wantNorm, wantOriginal, wantYear);
                if (link == null && original != null && !original.trim().isEmpty()) {
                    String origTrim = original.trim();
                    if (!origTrim.equalsIgnoreCase(want)) {
                        link = queryProvider(ctx, origTrim, wantNorm, wantOriginal, wantYear);
                    }
                }
                final String found = link;
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(found); }
                });
            }
        });
    }

    private static String queryProvider(Context ctx, String query, String wantNorm,
                                        String wantOriginal, int wantYear) {
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(SEARCH_URI, null, " ?", new String[]{query}, null);
            if (c == null) {
                Log.i("TVHISTORY", "freezona query returned null cursor for: " + query);
                return null;
            }
            int i1 = c.getColumnIndex("suggest_text_1");
            int i2 = c.getColumnIndex("suggest_text_2");
            int iData = c.getColumnIndex("suggest_intent_data");
            int iDataId = c.getColumnIndex("suggest_intent_data_id");
            int iYear = c.getColumnIndex("suggest_production_year");
            if (i1 < 0 || iData < 0) {
                Log.i("TVHISTORY", "freezona missing cols (i1=" + i1 + ", iData=" + iData
                        + ", count=" + c.getCount() + ")");
                return null;
            }
            String nearLink = null;
            String noYearLink = null;
            int noYearCount = 0;
            int rows = 0;
            while (c.moveToNext()) {
                rows++;
                String t = c.getString(i1);
                String t2 = i2 >= 0 ? c.getString(i2) : null;
                String data = c.getString(iData);
                String dataId = iDataId >= 0 ? c.getString(iDataId) : null;
                String py = iYear >= 0 ? c.getString(iYear) : null;
                String link = buildLink(data, dataId);
                if (rows == 1) {
                    Log.i("TVHISTORY", "freezona sample[0] q=" + query + " t1=" + t
                            + " t2=" + t2 + " y=" + py + " data=" + data + " id=" + dataId);
                }
                if (t == null || link == null) continue;
                String norm1 = stripYearSuffix(Kinopoisk.normalizeTitle(t));
                String norm2 = t2 == null ? "" : stripYearSuffix(Kinopoisk.normalizeTitle(t2));
                boolean titleMatch = norm1.equals(wantNorm)
                        || (!wantOriginal.isEmpty() && (norm1.equals(wantOriginal) || norm2.equals(wantOriginal)));
                if (!titleMatch) continue;
                int gotYear = Kinopoisk.parseYear(py);
                if (wantYear > 0 && gotYear > 0) {
                    int diff = Math.abs(gotYear - wantYear);
                    if (diff == 0) {
                        Log.i("TVHISTORY", "freezona match: " + t + " (" + gotYear + ") -> " + link);
                        return link;
                    }
                    if (diff == 1 && nearLink == null) nearLink = link;
                } else {
                    if (noYearLink == null) noYearLink = link;
                    noYearCount++;
                }
            }
            Log.i("TVHISTORY", "freezona rows=" + rows + " for q=" + query);
            String best = nearLink != null ? nearLink : (noYearCount == 1 ? noYearLink : null);
            if (best != null) Log.i("TVHISTORY", "freezona fallback match: " + best);
            return best;
        } catch (Throwable e) {
            Log.w("TVHISTORY", "freezona query failed for: " + query, e);
            return null;
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
        }
    }

    private static String buildLink(String data, String dataId) {
        if (data == null) return null;
        String base = data.trim();
        if (base.isEmpty()) return null;
        if (dataId != null && !dataId.trim().isEmpty()) {
            String id = dataId.trim();
            if (!base.endsWith("/" + id) && !base.endsWith("=" + id)) {
                base = base.endsWith("/") ? base + id : base + "/" + id;
            }
        }
        // On cold launch FreeZona opens the home screen for /home_screen/(movie|serial)/<id>,
        // whereas /(movie|serial)/<id> reliably opens the exact title card.
        return base.replace("://mobi.zona/home_screen/", "://mobi.zona/");
    }

    private static String stripYearSuffix(String norm) {
        if (norm == null) return "";
        return norm.replaceFirst("\\s+(19|20)\\d{2}$", "").trim();
    }

    private FreeZona() {}
}
