package com.nsof.tvhistory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Formats weather snapshots into the two-line header string respecting display preferences. */
final class WeatherFormat {

    private WeatherFormat() {}

    static String format(WeatherData d, String city, Prefs prefs) {
        StringBuilder sb = new StringBuilder();
        if (d.icon != null && !d.icon.isEmpty()) sb.append(d.icon).append(' ');
        sb.append(fmtTemp(d.temp));
        if (prefs.weatherShowCity() && city != null && !city.isEmpty()) {
            sb.append(" · ").append(city);
        }

        List<String> parts = new ArrayList<>();
        if (prefs.weatherShowCondition()) {
            boolean hasCond = d.condition != null && !d.condition.isEmpty();
            boolean hasMm = d.precipMm >= 0.1;
            if (hasCond) {
                if (!d.dryCondition && hasMm) {
                    parts.add(d.condition + ' ' + fmtMm(d.precipMm));
                } else if (d.dryCondition && hasMm) {
                    parts.add(d.condition + ", " + T.of("осадки") + ' ' + fmtMm(d.precipMm));
                } else if (d.dryCondition) {
                    parts.add(d.condition + ", " + T.of("без осадков"));
                } else {
                    parts.add(d.condition);
                }
            } else if (hasMm) {
                parts.add(T.of("осадки") + ' ' + fmtMm(d.precipMm));
            } else {
                parts.add(T.of("без осадков"));
            }
        }
        if (prefs.weatherShowFeels() && d.feelsLike != Integer.MIN_VALUE) {
            parts.add(T.of("Ощущается") + ' ' + fmtTemp(d.feelsLike));
        }
        if (prefs.weatherShowWind() && !Double.isNaN(d.windMs)) {
            String wind = T.of("Ветер") + ' ' + fmtWind(d.windMs);
            if (!d.windDir.isEmpty()) wind += ' ' + d.windDir;
            parts.add(wind);
        }
        if (prefs.weatherShowHumidity() && d.humidity >= 0 && d.humidity <= 100) {
            parts.add("💧 " + d.humidity + '%');
        }
        if (prefs.weatherShowPressure() && d.pressureMm > 0) {
            parts.add(d.pressureMm + " " + T.of("мм"));
        }
        if (!parts.isEmpty()) {
            StringBuilder sub = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sub.append(" · ");
                sub.append(parts.get(i));
            }
            String line2 = sub.toString();
            if (!line2.isEmpty() && Character.isLetter(line2.charAt(0))) {
                line2 = line2.substring(0, 1).toUpperCase(Locale.forLanguageTag(T.code())) + line2.substring(1);
            }
            sb.append('\n').append(line2);
        }
        return sb.toString();
    }

    private static String fmtTemp(int temp) {
        return (temp > 0 ? "+" : "") + temp + "°";
    }

    private static String fmtWind(double ms) {
        String val = (ms >= 10.0 || Math.abs(ms - Math.round(ms)) < 0.05)
                ? String.valueOf(Math.round(ms))
                : String.format(Locale.US, "%.1f", ms);
        return val + " " + T.of("м/с");
    }

    private static String fmtMm(double mm) {
        String val = mm >= 10.0
                ? String.valueOf(Math.round(mm))
                : String.format(Locale.US, "%.1f", mm);
        return val + " " + T.of("мм");
    }
}
