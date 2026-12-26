package com.nsof.tvhistory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Weather provider dispatch and response mapping: Yandex, Yr.no (MET Norway), Open-Meteo, wttr.in. */
final class WeatherProviders {

    private static final Set<String> MET_NO_REGIONS = new HashSet<>(Arrays.asList(
            "RU", "BY", "KZ", "UA", "FI", "NO", "SE", "DE", "PL", "FR", "GB",
            "IT", "ES", "NL", "CZ", "AT", "CH", "LV", "LT", "EE", "GE", "AM"
    ));

    private WeatherProviders() {}

    static boolean usesYandex(Prefs prefs) {
        if (prefs.yandexWeatherKey().isEmpty()) return false;
        String selected = prefs.weatherProvider();
        if (Prefs.WEATHER_YANDEX.equals(selected)) return true;
        if (!Prefs.WEATHER_AUTO.equals(selected)) return false;
        String cc = prefs.geoCountry().toUpperCase(Locale.US);
        return cc.isEmpty() || "RU".equals(cc) || "BY".equals(cc) || "KZ".equals(cc);
    }

    static WeatherData fetch(Prefs prefs, double lat, double lon, String country) {
        String selected = prefs.weatherProvider();
        String yandexKey = prefs.yandexWeatherKey();
        List<String> order = new ArrayList<>();

        if (Prefs.WEATHER_YANDEX.equals(selected)) {
            order.add(Prefs.WEATHER_YANDEX);
            order.add(Prefs.WEATHER_MET_NO);
            order.add(Prefs.WEATHER_OPEN_METEO);
            order.add(Prefs.WEATHER_WTTR);
        } else if (Prefs.WEATHER_MET_NO.equals(selected)) {
            order.add(Prefs.WEATHER_MET_NO);
            order.add(Prefs.WEATHER_OPEN_METEO);
            order.add(Prefs.WEATHER_WTTR);
        } else if (Prefs.WEATHER_OPEN_METEO.equals(selected)) {
            order.add(Prefs.WEATHER_OPEN_METEO);
            order.add(Prefs.WEATHER_MET_NO);
            order.add(Prefs.WEATHER_WTTR);
        } else if (Prefs.WEATHER_WTTR.equals(selected)) {
            order.add(Prefs.WEATHER_WTTR);
            order.add(Prefs.WEATHER_OPEN_METEO);
            order.add(Prefs.WEATHER_MET_NO);
        } else {
            String cc = country == null ? "" : country.toUpperCase(Locale.US);
            if (!yandexKey.isEmpty() && ("RU".equals(cc) || "BY".equals(cc) || "KZ".equals(cc))) {
                order.add(Prefs.WEATHER_YANDEX);
            }
            if (MET_NO_REGIONS.contains(cc) || cc.isEmpty()) {
                order.add(Prefs.WEATHER_MET_NO);
                order.add(Prefs.WEATHER_OPEN_METEO);
            } else {
                order.add(Prefs.WEATHER_OPEN_METEO);
                order.add(Prefs.WEATHER_MET_NO);
            }
            order.add(Prefs.WEATHER_WTTR);
        }

        for (String provider : order) {
            WeatherData d = null;
            if (Prefs.WEATHER_YANDEX.equals(provider)) d = fetchYandex(lat, lon, yandexKey);
            else if (Prefs.WEATHER_MET_NO.equals(provider)) d = fetchMetNo(lat, lon);
            else if (Prefs.WEATHER_OPEN_METEO.equals(provider)) d = fetchOpenMeteo(lat, lon);
            else if (Prefs.WEATHER_WTTR.equals(provider)) d = fetchWttr(lat, lon);
            if (d != null) return d;
        }
        return null;
    }

    private static WeatherData fetchYandex(double lat, double lon, String key) {
        if (key == null || key.trim().isEmpty()) return null;
        String url = String.format(Locale.US,
                "https://api.weather.yandex.ru/v2/forecast?lat=%.4f&lon=%.4f&limit=1&hours=false&extra=false",
                lat, lon);
        JSONObject root = WeatherGeo.getJson(url, "X-Yandex-Weather-Key", key.trim());
        JSONObject fact = root == null ? null : root.optJSONObject("fact");
        if (fact == null || !fact.has("temp")) return null;
        int temp = (int) Math.round(fact.optDouble("temp", Double.NaN));
        String cond = fact.optString("condition", "");
        boolean day = !"n".equals(fact.optString("daytime", "d"));
        double precip = fact.optDouble("prec_mm", 0.0);
        int feelsLike = fact.has("feels_like") && !fact.isNull("feels_like")
                ? (int) Math.round(fact.optDouble("feels_like", Double.NaN)) : Integer.MIN_VALUE;
        double windMs = fact.has("wind_speed") && !fact.isNull("wind_speed")
                ? Math.max(0.0, fact.optDouble("wind_speed", Double.NaN)) : Double.NaN;
        String windDir = yandexWindDir(fact.optString("wind_dir", ""));
        int humidity = fact.has("humidity") && !fact.isNull("humidity") ? fact.optInt("humidity", -1) : -1;
        int pressureMm = fact.has("pressure_mm") && !fact.isNull("pressure_mm") ? fact.optInt("pressure_mm", -1) : -1;
        return mapYandexCondition(temp, cond, day, precip)
                .withExtras(feelsLike, windMs, windDir, humidity, pressureMm);
    }

    private static WeatherData fetchMetNo(double lat, double lon) {
        String url = String.format(Locale.US,
                "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=%.4f&lon=%.4f",
                lat, lon);
        JSONObject root = WeatherGeo.getJson(url, "User-Agent", WeatherGeo.UA);
        JSONObject props = root == null ? null : root.optJSONObject("properties");
        JSONArray series = props == null ? null : props.optJSONArray("timeseries");
        if (series == null || series.length() == 0) return null;
        JSONObject data = series.optJSONObject(0).optJSONObject("data");
        JSONObject instant = data == null ? null : data.optJSONObject("instant");
        JSONObject details = instant == null ? null : instant.optJSONObject("details");
        if (details == null || !details.has("air_temperature")) return null;

        int temp = (int) Math.round(details.optDouble("air_temperature", 0.0));
        double windMs = details.has("wind_speed") && !details.isNull("wind_speed")
                ? Math.max(0.0, details.optDouble("wind_speed", Double.NaN)) : Double.NaN;
        String windDir = details.has("wind_from_direction") && !details.isNull("wind_from_direction")
                ? degWindDir(details.optDouble("wind_from_direction", Double.NaN)) : "";
        int humidity = details.has("relative_humidity") && !details.isNull("relative_humidity")
                ? (int) Math.round(details.optDouble("relative_humidity", -1)) : -1;
        double hpa = details.has("air_pressure_at_sea_level") && !details.isNull("air_pressure_at_sea_level")
                ? details.optDouble("air_pressure_at_sea_level", -1) : -1;
        int pressureMm = hpa > 0 ? (int) Math.round(hpa * 0.750062) : -1;
        JSONObject period = data.optJSONObject("next_1_hours");
        if (period == null) period = data.optJSONObject("next_6_hours");

        String symbol = "";
        double precip = 0.0;
        if (period != null) {
            JSONObject summary = period.optJSONObject("summary");
            if (summary != null) symbol = summary.optString("symbol_code", "");
            JSONObject pDetails = period.optJSONObject("details");
            if (pDetails != null) precip = Math.max(0.0, pDetails.optDouble("precipitation_amount", 0.0));
        }
        return mapMetSymbol(temp, symbol, precip)
                .withExtras(Integer.MIN_VALUE, windMs, windDir, humidity, pressureMm);
    }

    private static WeatherData fetchOpenMeteo(double lat, double lon) {
        String url = String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,surface_pressure,"
                        + "weather_code,precipitation,wind_speed_10m,wind_direction_10m,is_day"
                        + "&wind_speed_unit=ms&timezone=auto",
                lat, lon);
        JSONObject root = WeatherGeo.getJson(url, null, null);
        JSONObject current = root == null ? null : root.optJSONObject("current");
        if (current == null) return null;
        double t = current.optDouble("temperature_2m", Double.NaN);
        if (Double.isNaN(t)) return null;
        int temp = (int) Math.round(t);
        int code = current.optInt("weather_code", 0);
        boolean day = current.optInt("is_day", 1) != 0;
        double precip = Math.max(0.0, current.optDouble("precipitation", 0.0));
        int feelsLike = current.has("apparent_temperature") && !current.isNull("apparent_temperature")
                ? (int) Math.round(current.optDouble("apparent_temperature", Double.NaN)) : Integer.MIN_VALUE;
        double windMs = current.has("wind_speed_10m") && !current.isNull("wind_speed_10m")
                ? Math.max(0.0, current.optDouble("wind_speed_10m", Double.NaN)) : Double.NaN;
        String windDir = current.has("wind_direction_10m") && !current.isNull("wind_direction_10m")
                ? degWindDir(current.optDouble("wind_direction_10m", Double.NaN)) : "";
        int humidity = current.has("relative_humidity_2m") && !current.isNull("relative_humidity_2m")
                ? (int) Math.round(current.optDouble("relative_humidity_2m", -1)) : -1;
        double hpa = current.has("surface_pressure") && !current.isNull("surface_pressure")
                ? current.optDouble("surface_pressure", -1) : -1;
        int pressureMm = hpa > 0 ? (int) Math.round(hpa * 0.750062) : -1;
        return mapWmoCode(temp, code, day, precip)
                .withExtras(feelsLike, windMs, windDir, humidity, pressureMm);
    }

    private static WeatherData fetchWttr(double lat, double lon) {
        String url = String.format(Locale.US, "https://wttr.in/%.4f,%.4f?format=j1", lat, lon);
        JSONObject root = WeatherGeo.getJson(url, "User-Agent", WeatherGeo.UA);
        JSONArray cc = root == null ? null : root.optJSONArray("current_condition");
        if (cc == null || cc.length() == 0) return null;
        JSONObject first = cc.optJSONObject(0);
        if (first == null) return null;
        double t = WeatherGeo.parseDouble(first.optString("temp_C", ""), Double.NaN);
        if (Double.isNaN(t)) return null;
        int temp = (int) Math.round(t);
        int code = (int) WeatherGeo.parseDouble(first.optString("weatherCode", "113"), 113);
        double precip = Math.max(0.0, WeatherGeo.parseDouble(first.optString("precipMM", "0"), 0.0));
        double fl = WeatherGeo.parseDouble(first.optString("FeelsLikeC", ""), Double.NaN);
        int feelsLike = Double.isNaN(fl) ? Integer.MIN_VALUE : (int) Math.round(fl);
        double kmh = WeatherGeo.parseDouble(first.optString("windspeedKmph", ""), Double.NaN);
        double windMs = Double.isNaN(kmh) ? Double.NaN : Math.max(0.0, kmh / 3.6);
        String windDir = degWindDir(WeatherGeo.parseDouble(first.optString("winddirDegree", ""), Double.NaN));
        double hum = WeatherGeo.parseDouble(first.optString("humidity", ""), Double.NaN);
        int humidity = Double.isNaN(hum) ? -1 : (int) Math.round(hum);
        double hpa = WeatherGeo.parseDouble(first.optString("pressure", ""), Double.NaN);
        int pressureMm = (!Double.isNaN(hpa) && hpa > 0) ? (int) Math.round(hpa * 0.750062) : -1;
        return mapWwoCode(temp, code, precip)
                .withExtras(feelsLike, windMs, windDir, humidity, pressureMm);
    }

    private static String yandexWindDir(String code) {
        if (code == null) return "";
        String c = code.trim().toLowerCase(Locale.US);
        if ("n".equals(c)) return T.of("С");
        if ("ne".equals(c)) return T.of("СВ");
        if ("e".equals(c)) return T.of("В");
        if ("se".equals(c)) return T.of("ЮВ");
        if ("s".equals(c)) return T.of("Ю");
        if ("sw".equals(c)) return T.of("ЮЗ");
        if ("w".equals(c)) return T.of("З");
        if ("nw".equals(c)) return T.of("СЗ");
        return "";
    }

    private static String degWindDir(double deg) {
        if (Double.isNaN(deg)) return "";
        String[] dirs = {"С", "СВ", "В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ"};
        double norm = ((deg % 360.0) + 360.0) % 360.0;
        int idx = (int) Math.round(norm / 45.0) % 8;
        return T.of(dirs[idx]);
    }

    private static WeatherData mapYandexCondition(int temp, String cond, boolean day, double precip) {
        String c = cond == null ? "" : cond;
        if (c.contains("thunder")) return new WeatherData(temp, "⛈", T.of("гроза"), precip, false);
        if (c.contains("hail")) return new WeatherData(temp, "⛈", T.of("град"), precip, false);
        if (c.contains("wet-snow")) return new WeatherData(temp, "🌨", T.of("мокрый снег"), precip, false);
        if ("snow-showers".equals(c)) return new WeatherData(temp, "❄", T.of("снегопад"), precip, false);
        if ("light-snow".equals(c)) return new WeatherData(temp, "❄", T.of("небольшой снег"), precip, false);
        if (c.contains("snow")) return new WeatherData(temp, "❄", T.of("снег"), precip, false);
        if ("heavy-rain".equals(c) || "showers".equals(c)) {
            return new WeatherData(temp, "🌧", T.of("сильный дождь"), precip, false);
        }
        if ("light-rain".equals(c)) return new WeatherData(temp, "🌦", T.of("небольшой дождь"), precip, false);
        if (c.contains("rain")) return new WeatherData(temp, "🌧", T.of("дождь"), precip, false);
        if ("drizzle".equals(c)) return new WeatherData(temp, "🌦", T.of("морось"), precip, false);
        if ("overcast".equals(c)) return new WeatherData(temp, "☁", T.of("пасмурно"), precip, true);
        if ("cloudy".equals(c)) return new WeatherData(temp, "☁", T.of("облачно"), precip, true);
        if ("partly-cloudy".equals(c)) return new WeatherData(temp, day ? "⛅" : "☁", T.of("малооблачно"), precip, true);
        return new WeatherData(temp, day ? "☀" : "☾", T.of("ясно"), precip, true);
    }

    private static WeatherData mapMetSymbol(int temp, String symbol, double precip) {
        String s = symbol == null ? "" : symbol.toLowerCase(Locale.US);
        if (s.contains("thunder")) return new WeatherData(temp, "⛈", T.of("гроза"), precip, false);
        if (s.contains("sleet")) return new WeatherData(temp, "🌨", T.of("мокрый снег"), precip, false);
        if (s.contains("lightsnow")) return new WeatherData(temp, "❄", T.of("небольшой снег"), precip, false);
        if (s.contains("snow")) return new WeatherData(temp, "❄", T.of("снег"), precip, false);
        if (s.contains("heavyrain")) return new WeatherData(temp, "🌧", T.of("сильный дождь"), precip, false);
        if (s.contains("lightrain")) return new WeatherData(temp, "🌦", T.of("небольшой дождь"), precip, false);
        if (s.contains("rain") || s.contains("drizzle")) return new WeatherData(temp, "🌧", T.of("дождь"), precip, false);
        if (s.contains("fog")) return new WeatherData(temp, "🌫", T.of("туман"), precip, false);
        if (s.contains("partlycloudy")) return new WeatherData(temp, s.contains("night") ? "☁" : "⛅", T.of("малооблачно"), precip, true);
        if (s.contains("cloudy")) return new WeatherData(temp, "☁", T.of("облачно"), precip, true);
        if (s.contains("fair")) return new WeatherData(temp, s.contains("night") ? "☾" : "⛅", T.of("малооблачно"), precip, true);
        if (s.contains("clearsky")) return new WeatherData(temp, s.contains("night") ? "☾" : "☀", T.of("ясно"), precip, true);
        return new WeatherData(temp, "☁", T.of("облачно"), precip, true);
    }

    private static WeatherData mapWmoCode(int temp, int code, boolean day, double precip) {
        if (code == 0) return new WeatherData(temp, day ? "☀" : "☾", T.of("ясно"), precip, true);
        if (code == 1 || code == 2) return new WeatherData(temp, day ? "⛅" : "☁", T.of("малооблачно"), precip, true);
        if (code == 3) return new WeatherData(temp, "☁", T.of("пасмурно"), precip, true);
        if (code == 45 || code == 48) return new WeatherData(temp, "🌫", T.of("туман"), precip, false);
        if (code >= 51 && code <= 55) return new WeatherData(temp, "🌦", T.of("морось"), precip, false);
        if (code == 56 || code == 57 || code == 66 || code == 67) return new WeatherData(temp, "🌨", T.of("мокрый снег"), precip, false);
        if (code == 61 || code == 80) return new WeatherData(temp, "🌦", T.of("небольшой дождь"), precip, false);
        if (code == 65 || code == 82) return new WeatherData(temp, "🌧", T.of("сильный дождь"), precip, false);
        if (code >= 61 && code <= 65 || code == 81) return new WeatherData(temp, "🌧", T.of("дождь"), precip, false);
        if (code == 71) return new WeatherData(temp, "❄", T.of("небольшой снег"), precip, false);
        if (code == 75 || code == 86) return new WeatherData(temp, "❄", T.of("снегопад"), precip, false);
        if ((code >= 72 && code <= 77) || code == 85) return new WeatherData(temp, "❄", T.of("снег"), precip, false);
        if (code == 96 || code == 99) return new WeatherData(temp, "⛈", T.of("град"), precip, false);
        if (code >= 95) return new WeatherData(temp, "⛈", T.of("гроза"), precip, false);
        return new WeatherData(temp, "☁", T.of("облачно"), precip, true);
    }

    private static WeatherData mapWwoCode(int temp, int code, double precip) {
        if (code == 113) return new WeatherData(temp, "☀", T.of("ясно"), precip, true);
        if (code == 116) return new WeatherData(temp, "⛅", T.of("малооблачно"), precip, true);
        if (code == 119) return new WeatherData(temp, "☁", T.of("облачно"), precip, true);
        if (code == 122) return new WeatherData(temp, "☁", T.of("пасмурно"), precip, true);
        if (code == 143 || code == 248 || code == 260) return new WeatherData(temp, "🌫", T.of("туман"), precip, false);
        if (code == 263 || code == 266 || code == 281 || code == 284) return new WeatherData(temp, "🌦", T.of("морось"), precip, false);
        if (code == 179 || code == 182 || code == 185 || code == 317 || code == 320 || code == 362 || code == 365) {
            return new WeatherData(temp, "🌨", T.of("мокрый снег"), precip, false);
        }
        if (code == 200 || code >= 386) return new WeatherData(temp, "⛈", T.of("гроза"), precip, false);
        if (code == 227 || code == 230 || code == 323 || code == 326 || code == 329 || code == 332
                || code == 335 || code == 338 || code == 368 || code == 371) {
            return new WeatherData(temp, "❄", T.of("снег"), precip, false);
        }
        if (code == 176 || (code >= 293 && code <= 314) || (code >= 353 && code <= 359)) {
            return new WeatherData(temp, "🌧", T.of("дождь"), precip, false);
        }
        return new WeatherData(temp, "☁", T.of("облачно"), precip, true);
    }
}
