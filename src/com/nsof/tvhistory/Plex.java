package com.nsof.tvhistory;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Plex integration: find a title on the user's servers via the Plex API and build a deep-link. */
final class Plex {
    interface Callback { void onResult(String deepLink); }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static void search(final Context ctx, final List<String> titles, final String year,
                       final String token, final Callback cb) {
        if (titles == null || titles.isEmpty() || token == null || token.trim().isEmpty()) {
            cb.onResult(null);
            return;
        }
        final List<String> q = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String s : titles) {
            if (s == null) continue;
            String trimmed = s.trim();
            if (trimmed.isEmpty()) continue;
            if (seen.add(norm(trimmed))) q.add(trimmed);
        }
        if (q.isEmpty()) {
            cb.onResult(null);
            return;
        }
        final String t = token.trim();
        final int wantYear = parseYear(year);
        POOL.execute(new Runnable() {
            @Override public void run() {
                final String link = find(q, wantYear, t);
                MAIN.post(new Runnable() {
                    @Override public void run() { cb.onResult(link); }
                });
            }
        });
    }

    /** Creates a Plex OAuth PIN. Returns [pinId, code], or null on failure. */
    static String[] createPin(String clientId) {
        try {
            String body = pinRequest("https://plex.tv/api/v2/pins", clientId, true);
            if (body.isEmpty()) return null;
            JSONObject o = new JSONObject(body);
            String id = o.optString("id", "");
            String code = o.optString("code", "");
            if (id.isEmpty() || code.isEmpty()) return null;
            return new String[]{id, code};
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Polls a Plex OAuth PIN. Returns the authToken, or null while not yet authorized. */
    static String pollPin(String clientId, String pinId) {
        try {
            String body = pinRequest("https://plex.tv/api/v2/pins/" + pinId, clientId, false);
            if (body.isEmpty()) return null;
            JSONObject o = new JSONObject(body);
            if (o.isNull("authToken")) return null;
            String token = o.optString("authToken", "");
            return token.isEmpty() ? null : token;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String pinRequest(String urlStr, String clientId, boolean post) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("X-Plex-Client-Identifier", clientId);
            c.setRequestProperty("X-Plex-Product", "Lura");
            if (post) {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(0);
                c.getOutputStream().close();
            }
            int code = c.getResponseCode();
            if (code != 200 && code != 201) return "";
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

    private static String find(List<String> titles, int wantYear, String token) {
        List<String[]> serverList;
        try {
            serverList = servers(token);
        } catch (Throwable ignored) {
            return null;
        }
        for (String[] s : serverList) {
            for (String title : titles) {
                try {
                    String key = searchServer(s[0], token, title, wantYear);
                    if (key != null) {
                        return "plex://libraries/" + s[1] + "/unmatched/"
                                + URLEncoder.encode("/library/metadata/" + key, "UTF-8");
                    }
                } catch (Throwable ignored) {
                    // This connection failed (e.g. unreachable IP); try next connection/server.
                    break;
                }
            }
        }
        return null;
    }

    /** Returns [connectionUri, machineIdentifier] for each server connection, local addresses first. */
    private static List<String[]> servers(String token) throws Exception {
        List<String[]> local = new ArrayList<>();
        List<String[]> remote = new ArrayList<>();
        String xml = http("https://plex.tv/api/resources?X-Plex-Token=" + URLEncoder.encode(token, "UTF-8"));
        if (xml.isEmpty()) return local;
        XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser();
        p.setInput(new StringReader(xml));
        int ev;
        String curId = null;
        boolean curServer = false;
        while ((ev = p.next()) != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                String name = p.getName();
                if ("Device".equals(name)) {
                    curId = p.getAttributeValue(null, "clientIdentifier");
                    String provides = p.getAttributeValue(null, "provides");
                    curServer = provides != null && provides.contains("server");
                } else if ("Connection".equals(name) && curServer && curId != null) {
                    String uri = p.getAttributeValue(null, "uri");
                    String isLocal = p.getAttributeValue(null, "local");
                    if (uri != null && !uri.isEmpty()) {
                        if ("1".equals(isLocal)) local.add(new String[]{uri, curId});
                        else remote.add(new String[]{uri, curId});
                    }
                }
            } else if (ev == XmlPullParser.END_TAG && "Device".equals(p.getName())) {
                curServer = false;
                curId = null;
            }
        }
        local.addAll(remote);
        return local;
    }

    private static String searchServer(String serverUri, String token, String title, int wantYear) throws Exception {
        String xml = http(serverUri + "/search?query=" + URLEncoder.encode(title, "UTF-8")
                + "&type=1,2&X-Plex-Token=" + URLEncoder.encode(token, "UTF-8"));
        if (xml.isEmpty()) return null;
        XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser();
        p.setInput(new StringReader(xml));
        String want = norm(title);
        String nearKey = null;
        String noYearKey = null;
        int ev;
        while ((ev = p.next()) != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG
                    && ("Video".equals(p.getName()) || "Directory".equals(p.getName()))) {
                String t = p.getAttributeValue(null, "title");
                String orig = p.getAttributeValue(null, "originalTitle");
                String key = p.getAttributeValue(null, "ratingKey");
                if (key == null) continue;
                boolean titleMatch = (t != null && norm(t).equals(want))
                        || (orig != null && norm(orig).equals(want));
                if (!titleMatch) continue;
                int gotYear = parseYear(p.getAttributeValue(null, "year"));
                if (wantYear > 0 && gotYear > 0) {
                    int diff = Math.abs(gotYear - wantYear);
                    if (diff == 0) return key;
                    if (diff == 1 && nearKey == null) nearKey = key;
                } else if (noYearKey == null) {
                    noYearKey = key;
                }
            }
        }
        return nearKey != null ? nearKey : noYearKey;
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

    private static String http(String urlStr) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestProperty("Accept", "application/xml");
            int code = c.getResponseCode();
            if (code != 200) return "";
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

    private static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
