package com.nsof.tvhistory;

import org.json.JSONObject;

/** Immutable weather snapshot and v2 JSON cache serialization. */
final class WeatherData {

    static final class Cached {
        final WeatherData data;
        final String city;

        Cached(WeatherData data, String city) {
            this.data = data;
            this.city = city == null ? "" : city;
        }
    }

    final int temp;
    final String icon;
    final String condition;
    final double precipMm;
    final int feelsLike;
    final double windMs;
    final String windDir;
    final int humidity;
    final int pressureMm;
    final boolean dryCondition;

    WeatherData(int temp, String icon, String condition, double precipMm, boolean dryCondition) {
        this(temp, icon, condition, precipMm, dryCondition, Integer.MIN_VALUE, Double.NaN, "", -1, -1);
    }

    WeatherData(int temp, String icon, String condition, double precipMm, boolean dryCondition,
                int feelsLike, double windMs, String windDir, int humidity, int pressureMm) {
        this.temp = temp;
        this.icon = icon;
        this.condition = condition;
        this.precipMm = precipMm;
        this.dryCondition = dryCondition;
        this.feelsLike = feelsLike;
        this.windMs = windMs;
        this.windDir = windDir == null ? "" : windDir;
        this.humidity = humidity;
        this.pressureMm = pressureMm;
    }

    WeatherData withExtras(int feelsLike, double windMs, String windDir, int humidity, int pressureMm) {
        return new WeatherData(temp, icon, condition, precipMm, dryCondition,
                feelsLike, windMs, windDir, humidity, pressureMm);
    }

    static String toJson(WeatherData d, String city) {
        try {
            JSONObject o = new JSONObject();
            o.put("v", 2);
            o.put("city", city == null ? "" : city);
            o.put("temp", d.temp);
            o.put("icon", d.icon == null ? "" : d.icon);
            o.put("condition", d.condition == null ? "" : d.condition);
            o.put("precipMm", d.precipMm);
            o.put("dry", d.dryCondition);
            o.put("feels", d.feelsLike);
            if (!Double.isNaN(d.windMs)) o.put("windMs", d.windMs);
            o.put("windDir", d.windDir == null ? "" : d.windDir);
            o.put("humidity", d.humidity);
            o.put("pressure", d.pressureMm);
            return o.toString();
        } catch (Exception e) {
            return null;
        }
    }

    static Cached fromJson(String text) {
        try {
            JSONObject o = new JSONObject(text);
            if (o.optInt("v", 0) != 2) return null;
            double windMs = o.isNull("windMs") ? Double.NaN : o.optDouble("windMs", Double.NaN);
            WeatherData d = new WeatherData(
                    o.optInt("temp", 0),
                    o.optString("icon", ""),
                    o.optString("condition", ""),
                    o.optDouble("precipMm", 0.0),
                    o.optBoolean("dry", false),
                    o.optInt("feels", Integer.MIN_VALUE),
                    windMs,
                    o.optString("windDir", ""),
                    o.optInt("humidity", -1),
                    o.optInt("pressure", -1));
            return new Cached(d, o.optString("city", ""));
        } catch (Exception e) {
            return null;
        }
    }
}
