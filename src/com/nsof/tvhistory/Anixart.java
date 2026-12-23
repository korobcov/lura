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

    static void search(final Context ctx, final String title, final String original, final Callback cb) {
        if (title == null || title.trim().isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String t = title.trim();
        final String o = original == null ? "" : original.trim();
        POOL.execute(new Runnable() {
            @Override public void run() {
                final String link = find(t, o);
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.onResult(link); }
                });
            }
        });
    }

    private static String find(String title, String original) {
        try {
            JSONArray content = searchReleases(title);
            if (content == null) return null;
            String want = norm(title);
            String wantOriginal = norm(original);
            // A foreign anime keeps an original title different from the localized one: match both.
            boolean foreign = !wantOriginal.isEmpty() && !wantOriginal.equals(want);
            for (int i = 0; i < content.length(); i++) {
                JSONObject r = content.getJSONObject(i);
                String ru = r.optString("title_ru", "");
                String orig = r.optString("title_original", "");
                if (!norm(ru).equals(want)) continue;
                boolean ok = !foreign || norm(orig).equals(wantOriginal);
                if (ok) {
                    int id = r.optInt("id", 0);
                    if (id > 0) return "anixart://release/" + id;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static JSONArray searchReleases(String query) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.anixart.tv/search/releases/0").openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        c.setDoOutput(true);
        OutputStream os = c.getOutputStream();
        os.write(("{\"query\":\"" + json(query) + "\"}").getBytes("UTF-8"));
        os.close();
        if (c.getResponseCode() != 200) return null;
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        c.disconnect();
        JSONObject root = new JSONObject(sb.toString());
        JSONArray a = root.optJSONArray("content");
        return a != null ? a : root.optJSONArray("releases");
    }

    private static String json(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
