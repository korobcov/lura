package com.nsof.tvhistory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.Collections;
import java.util.Map;

/** Multi-provider IP geolocation, Open-Meteo geocoding, and shared HTTP/JSON helpers for Weather. */
final class WeatherGeo {

    static final double DEFAULT_LAT = 55.7558;
    static final double DEFAULT_LON = 37.6173;
    static final String DEFAULT_CITY = "Москва";
    static final String UA = "Lura/0.8 (https://github.com/korobcov/lura)";

    private WeatherGeo() {}

    /** Looks up a city name via Open-Meteo geocoding and returns {lat, lon, city, countryCode}. */
    static String[] geocode(String name) {
        try {
            String url = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=" + T.code()
                    + "&format=json&name=" + URLEncoder.encode(name.trim(), "UTF-8");
            JSONObject o = getJson(url, null, null);
            if (o == null) return null;
            JSONArray list = o.optJSONArray("results");
            if (list == null || list.length() == 0) return null;
            JSONObject first = list.getJSONObject(0);
            return new String[]{
                    String.valueOf(first.optDouble("latitude", DEFAULT_LAT)),
                    String.valueOf(first.optDouble("longitude", DEFAULT_LON)),
                    first.optString("name", name.trim()),
                    first.optString("country_code", "")
            };
        } catch (Exception e) {
            return null;
        }
    }

    /** Returns {lat, lon, city, countryCode} from multi-provider IP lookup, or null on failure. */
    static String[] locate() {
        String lang = T.isRussian() ? "ru" : "en";
        String[] res = locateIpApi(lang);
        if (res == null) res = locateIpWho(lang);
        if (res == null) res = locateGeoJs();
        if (res == null) res = locateIpApiCo();
        if (res == null) return null;

        if (T.isRussian() && res[2].matches("[\\p{ASCII}]+")) {
            String ruCity = localizeCity(res[2], "ru");
            if (ruCity != null && !ruCity.isEmpty()) res[2] = ruCity;
        }
        return res;
    }

    private static String[] locateIpApi(String lang) {
        JSONObject o = getJson("http://ip-api.com/json/?fields=status,countryCode,city,lat,lon&lang=" + lang, null, null);
        if (o == null || !"success".equals(o.optString("status"))) return null;
        return geoTuple(o.optDouble("lat", Double.NaN), o.optDouble("lon", Double.NaN),
                o.optString("city", ""), o.optString("countryCode", ""));
    }

    private static String[] locateIpWho(String lang) {
        JSONObject o = getJson("https://ipwho.is/?lang=" + lang, null, null);
        if (o == null || !o.optBoolean("success", false)) return null;
        return geoTuple(o.optDouble("latitude", Double.NaN), o.optDouble("longitude", Double.NaN),
                o.optString("city", ""), o.optString("country_code", ""));
    }

    private static String[] locateGeoJs() {
        JSONObject o = getJson("https://get.geojs.io/v1/ip/geo.json", null, null);
        if (o == null) return null;
        return geoTuple(parseDouble(o.optString("latitude", ""), Double.NaN),
                parseDouble(o.optString("longitude", ""), Double.NaN),
                o.optString("city", ""), o.optString("country_code", ""));
    }

    private static String[] locateIpApiCo() {
        JSONObject o = getJson("https://ipapi.co/json/", "User-Agent", UA);
        if (o == null) return null;
        return geoTuple(o.optDouble("latitude", Double.NaN), o.optDouble("longitude", Double.NaN),
                o.optString("city", ""), o.optString("country_code", ""));
    }

    private static String[] geoTuple(double lat, double lon, String city, String country) {
        if (Double.isNaN(lat) || Double.isNaN(lon)) return null;
        String cleanCity = city == null ? "" : city.trim();
        if (cleanCity.isEmpty()) cleanCity = T.of(DEFAULT_CITY);
        return new String[]{String.valueOf(lat), String.valueOf(lon), cleanCity,
                country == null ? "" : country.trim()};
    }

    private static String localizeCity(String asciiName, String lang) {
        try {
            String url = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=" + lang
                    + "&format=json&name=" + URLEncoder.encode(asciiName, "UTF-8");
            JSONObject o = getJson(url, null, null);
            JSONArray list = o == null ? null : o.optJSONArray("results");
            if (list == null || list.length() == 0) return null;
            return list.getJSONObject(0).optString("name", "");
        } catch (Exception ignored) {
            return null;
        }
    }

    static double parseDouble(String raw, double fallback) {
        if (raw == null || raw.trim().isEmpty()) return fallback;
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    static JSONObject getJson(String url, String headerName, String headerValue) {
        try {
            Map<String, String> headers = (headerName != null && headerValue != null)
                    ? Collections.singletonMap(headerName, headerValue) : null;
            String body = Http.get(url, 5000, 5000, headers);
            return body == null ? null : new JSONObject(body);
        } catch (Exception ignored) {
            return null;
        }
    }
}
