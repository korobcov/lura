package com.nsof.tvhistory;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** AniXart integration: find an anime by title via api.anixart.tv and build the release deep-link. */
final class Anixart {
    interface Callback { void onResult(String deepLink); }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static void search(final Context ctx, final String title, final String original,
                       final String year, final Callback cb) {
        if (title == null || title.trim().isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String t = title.trim();
        final String o = original == null ? "" : original.trim();
        final int wantYear = parseYear(year);
        POOL.execute(new Runnable() {
            @Override public void run() {
                final String link = find(t, o, wantYear);
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.onResult(link); }
                });
            }
        });
    }

    private static String find(String title, String original, int wantYear) {
        try {
            JSONArray content = searchReleases(title);
            if (content == null) return null;
            String want = norm(stripYear(title));
            String wantOrig = norm(stripYear(original));
            String nearMatch = null;
            String noYearMatch = null;
            for (int i = 0; i < content.length(); i++) {
                JSONObject r = content.getJSONObject(i);
                int id = r.optInt("id", 0);
                if (id <= 0) continue;
                String ru = r.optString("title_ru", "");
                String orig = r.optString("title_original", "");
                boolean titleMatch = norm(stripYear(ru)).equals(want)
                        || (!wantOrig.isEmpty() && norm(stripYear(orig)).equals(wantOrig));
                if (!titleMatch) continue;
                String url = "https://anixart.tv/release/" + id;
                int gotYear = parseYear(r.optString("year", ""));
                if (wantYear > 0 && gotYear > 0) {
                    int diff = Math.abs(gotYear - wantYear);
                    if (diff == 0) return url;
                    if (diff == 1 && nearMatch == null) nearMatch = url;
                } else if (noYearMatch == null) {
                    noYearMatch = url;
                }
            }
            if (nearMatch != null) return nearMatch;
            return noYearMatch;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static JSONArray searchReleases(String query) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.anixart.tv/search/releases/0").openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("User-Agent", "Mozilla/5.0");
            c.setDoOutput(true);
            JSONObject payload = new JSONObject();
            payload.put("query", query);
            OutputStream os = c.getOutputStream();
            os.write(payload.toString().getBytes("UTF-8"));
            os.close();
            if (c.getResponseCode() != 200) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            r.close();
            JSONObject root = new JSONObject(sb.toString());
            JSONArray a = root.optJSONArray("content");
            return a != null ? a : root.optJSONArray("releases");
        } finally {
            c.disconnect();
        }
    }

    private static String stripYear(String s) {
        if (s == null) return "";
        return s.replaceAll("\\s*\\((?:19|20)\\d{2}\\)\\s*$", "").trim();
    }

    private static int parseYear(String s) {
        if (s == null) return 0;
        String t = s.trim();
        if (t.length() >= 4) t = t.substring(0, 4);
        try {
            int y = Integer.parseInt(t);
            return (y >= 1900 && y <= 2100) ? y : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
