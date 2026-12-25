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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** JustWatch lookup: by TMDB id and type, find Okko's deep-link. */
final class JustWatch {
    static final class Result {
        String okko; // okko://movie?uid=<uuid>&type=movie|serial&referrer=okkoweb
    }

    interface Callback { void onResult(Result r); }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final String ENDPOINT = "https://apis.justwatch.com/graphql";
    // Same request the LAMPA plugin uses; server only accepts this exact shape.
    private static final String QUERY =
            "query($q:String!){popularTitles(country:RU,first:10,filter:{searchQuery:$q,packages:[\"okk\",\"kpk\"]})"
            + "{edges{node{objectType content(country:RU,language:\"ru\"){externalIds{imdbId tmdbId}}"
            + " offers(country:RU,platform:WEB){standardWebURL deeplinkURL(platform:ANDROID_TV) package{shortName}}}}}}";

    static void lookup(final Context ctx, final String title, final String tmdbId,
                       final boolean series, final Callback cb) {
        if (title == null || title.trim().isEmpty() || tmdbId == null || tmdbId.isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String t = title.trim();
        final String id = tmdbId.trim();
        POOL.execute(new Runnable() {
            @Override public void run() {
                final Result r = find(t, id, series);
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.onResult(r); }
                });
            }
        });
    }

    private static Result find(String title, String tmdbId, boolean series) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("query", QUERY);
            JSONObject vars = new JSONObject();
            vars.put("q", title);
            payload.put("variables", vars);
            String body = post(payload.toString());
            if (body.isEmpty()) return null;

            String wantType = series ? "SHOW" : "MOVIE";
            JSONObject root = new JSONObject(body);
            JSONArray edges = root.getJSONObject("data").getJSONObject("popularTitles").getJSONArray("edges");
            for (int i = 0; i < edges.length(); i++) {
                JSONObject node = edges.getJSONObject(i).getJSONObject("node");
                String objType = node.optString("objectType", "");
                if (!objType.isEmpty() && !wantType.equalsIgnoreCase(objType)) continue;
                JSONObject content = node.optJSONObject("content");
                if (content == null) continue;
                JSONObject ids = content.optJSONObject("externalIds");
                if (ids == null) continue;
                if (!tmdbId.equals(ids.optString("tmdbId", ""))) continue;

                Result r = new Result();
                JSONArray offers = node.optJSONArray("offers");
                if (offers != null) {
                    for (int j = 0; j < offers.length(); j++) {
                        JSONObject o = offers.getJSONObject(j);
                        JSONObject pkg = o.optJSONObject("package");
                        if (pkg == null) continue;
                        if ("okk".equals(pkg.optString("shortName", "")) && r.okko == null) {
                            r.okko = okkoFrom(o.optString("deeplinkURL", ""));
                        }
                    }
                }
                if (r.okko != null) return r;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** intent://movie?uid=..&type=MOVIE#Intent;… → okko://movie?uid=..&type=movie&referrer=okkoweb */
    private static String okkoFrom(String deeplink) {
        if (deeplink == null || !deeplink.startsWith("intent://")) return null;
        int hash = deeplink.indexOf("#Intent");
        if (hash < 0) return null;
        String body = deeplink.substring("intent://".length(), hash);
        if (body.isEmpty()) return null;
        body = body.replace("&type=MOVIE", "&type=movie").replace("&type=SERIAL", "&type=serial");
        return "okko://" + body + "&referrer=okkoweb";
    }

    private static String post(String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("User-Agent", "Mozilla/5.0");
            c.setDoOutput(true);
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.close();
            if (c.getResponseCode() != 200) return "";
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            r.close();
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }
}
