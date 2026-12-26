package com.nsof.tvhistory;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * Header weather coordinator with disk cache and background refresh.
 * Delegates parsing/JSON to WeatherData, geolocation to WeatherGeo,
 * remote APIs to WeatherProviders, and display formatting to WeatherFormat.
 */
final class Weather {

    interface Callback {
        /** Formatted header summary like "☁ +1° · Москва" or "🌧 +4°, дождь 1.2 мм · Москва". */
        void onResult(String line);
    }

    private static final long TTL_MS = 30 * 60 * 1000L;
    private static final long YANDEX_TTL_MS = 6 * 60 * 60 * 1000L;
    private static final long GEO_TTL_MS = 6 * 60 * 60 * 1000L;

    private Weather() {}

    static void invalidate(Context ctx) {
        File f = file(ctx);
        if (f.isFile()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    static String cached(Context ctx) {
        File f = file(ctx);
        if (!f.isFile()) return null;
        Prefs prefs = new Prefs(ctx);
        long ttl = WeatherProviders.usesYandex(prefs) ? YANDEX_TTL_MS : TTL_MS;
        if (System.currentTimeMillis() - f.lastModified() > ttl) return null;
        String text = read(f);
        if (text == null || text.isEmpty() || !text.trim().startsWith("{")) return null;
        WeatherData.Cached cached = WeatherData.fromJson(text);
        return cached == null ? null : WeatherFormat.format(cached.data, cached.city, prefs);
    }

    static void load(final Context ctx, final Callback cb) {
        Io.net(new Runnable() {
            @Override public void run() {
                final String line = fetch(ctx);
                Io.ui(new Runnable() {
                    @Override public void run() { cb.onResult(line); }
                });
            }
        });
    }

    /** Looks the city name up and saves its coordinates; empty resets to IP auto-detection. */
    static boolean setCity(Context ctx, String name) {
        Prefs prefs = new Prefs(ctx);
        if (name == null || name.trim().isEmpty()) {
            prefs.geoPlace("", "", "", "", false);
            invalidate(ctx);
            return true;
        }
        String[] place = WeatherGeo.geocode(name);
        if (place == null) return false;
        prefs.geoPlace(place[2], place[0], place[1], place[3], true);
        invalidate(ctx);
        return true;
    }

    private static String fetch(Context ctx) {
        Prefs prefs = new Prefs(ctx);
        double lat = WeatherGeo.DEFAULT_LAT;
        double lon = WeatherGeo.DEFAULT_LON;
        String city = T.of(WeatherGeo.DEFAULT_CITY);
        String country = prefs.geoCountry();

        boolean needAutoGeo = !prefs.geoManual()
                && (prefs.geoLat().isEmpty()
                || prefs.geoLon().isEmpty()
                || prefs.geoCountry().isEmpty()
                || prefs.geoUpdatedAt() == 0L
                || System.currentTimeMillis() - prefs.geoUpdatedAt() > GEO_TTL_MS);

        if (needAutoGeo) {
            String[] place = WeatherGeo.locate();
            if (place != null) {
                lat = Double.parseDouble(place[0]);
                lon = Double.parseDouble(place[1]);
                city = place[2];
                country = place[3];
                prefs.geoPlace(city, place[0], place[1], country, false);
            } else if (!prefs.geoLat().isEmpty() && !prefs.geoLon().isEmpty()) {
                lat = WeatherGeo.parseDouble(prefs.geoLat(), WeatherGeo.DEFAULT_LAT);
                lon = WeatherGeo.parseDouble(prefs.geoLon(), WeatherGeo.DEFAULT_LON);
                if (!prefs.geoCity().isEmpty()) city = prefs.geoCity();
            }
        } else if (!prefs.geoLat().isEmpty() && !prefs.geoLon().isEmpty()) {
            lat = WeatherGeo.parseDouble(prefs.geoLat(), WeatherGeo.DEFAULT_LAT);
            lon = WeatherGeo.parseDouble(prefs.geoLon(), WeatherGeo.DEFAULT_LON);
            if (!prefs.geoCity().isEmpty()) city = prefs.geoCity();
        }

        WeatherData data = WeatherProviders.fetch(prefs, lat, lon, country);
        if (data == null) return null;
        String json = WeatherData.toJson(data, city);
        if (json != null) write(file(ctx), json);
        return WeatherFormat.format(data, city, prefs);
    }

    private static File file(Context ctx) {
        return new File(new File(ctx.getFilesDir(), "cache"), "weather_v6.txt");
    }

    private static String read(File f) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = in.read(buf);
            return new String(buf, 0, Math.max(0, n), "UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
        }
    }

    private static void write(File f, String text) {
        File dir = f.getParentFile();
        if (dir != null && !dir.isDirectory()) dir.mkdirs();
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(f);
            out.write(text.getBytes("UTF-8"));
        } catch (Exception e) {
            android.util.Log.w("TVHISTORY", "weather cache write failed", e);
        } finally {
            if (out != null) try { out.close(); } catch (Exception ignored) {}
        }
    }
}
