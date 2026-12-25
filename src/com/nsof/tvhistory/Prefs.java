package com.nsof.tvhistory;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/** Everything the settings screen can change. One place, so the rest of the app only asks for values. */
final class Prefs {

    static final String SMALL = "small", MEDIUM = "medium", LARGE = "large";
    static final String SORT_NAME = "name", SORT_COUNT = "count", SORT_RECENT = "recent";
    static final String SORT_MANUAL = "manual";
    static final String LANG_SYSTEM = "system", LANG_RU = "ru", LANG_EN = "en", LANG_AR = "ar";
    static final String DIM_LOW = "low", DIM_MEDIUM = "medium", DIM_HIGH = "high";
    static final String TV_INPUTS_AUTO = "auto", TV_INPUTS_SHOW = "show", TV_INPUTS_HIDE = "hide";
    static final String WEATHER_AUTO = "auto", WEATHER_YANDEX = "yandex",
            WEATHER_MET_NO = "met_no", WEATHER_OPEN_METEO = "open_meteo", WEATHER_WTTR = "wttr";
    static final String BG_BING = "bing", BG_CINEMA = "cinema", BG_NATURE = "nature",
            BG_SPACE = "space", BG_CITY = "city", BG_MOUNTAINS = "mountains",
            BG_OCEAN = "ocean", BG_MINIMAL = "minimal", BG_NONE = "none";
    static final String SCOPE_LOCAL = "local", SCOPE_BOTH = "both", SCOPE_GLOBAL = "global";
    static final String SEARCH_BG_BLACK = "black", SEARCH_BG_WALLPAPER = "wallpaper";

    private static final String FILE = "settings";

    final SharedPreferences sp;

    Prefs(Context ctx) {
        sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // — display —

    String posterSize() { return sp.getString("poster_size", MEDIUM); }

    void posterSize(String v) { sp.edit().putString("poster_size", v).apply(); }

    boolean showSearch() { return sp.getBoolean("show_search", true); }

    void showSearch(boolean v) { sp.edit().putBoolean("show_search", v).apply(); }

    String searchScope() { return sp.getString("search_scope", SCOPE_BOTH); }

    void searchScope(String v) { sp.edit().putString("search_scope", v).apply(); }

    String searchBackground() { return sp.getString("search_bg", SEARCH_BG_BLACK); }

    void searchBackground(String v) { sp.edit().putString("search_bg", v).apply(); }

    boolean searchYear() { return sp.getBoolean("search_year", false); }

    void searchYear(boolean v) { sp.edit().putBoolean("search_year", v).apply(); }

    String plexToken() {
        String t = sp.getString("plex_token", "");
        return (t == null || "null".equals(t)) ? "" : t;
    }

    void plexToken(String v) { sp.edit().putString("plex_token", v).apply(); }

    String plexClientId() {
        String id = sp.getString("plex_client_id", "");
        if (id.isEmpty()) {
            id = java.util.UUID.randomUUID().toString();
            sp.edit().putString("plex_client_id", id).apply();
        }
        return id;
    }

    java.util.Set<String> blockedSearchApps() {
        java.util.Set<String> s = sp.getStringSet("blocked_search_apps", null);
        return s == null ? new java.util.HashSet<String>() : new java.util.HashSet<String>(s);
    }

    void blockSearchApp(String pkg, boolean blocked) {
        java.util.Set<String> s = blockedSearchApps();
        if (blocked) s.add(pkg); else s.remove(pkg);
        sp.edit().putStringSet("blocked_search_apps", s).apply();
    }

    java.util.Set<String> allowedSearchApps() {
        java.util.Set<String> s = sp.getStringSet("allowed_search_apps", null);
        return s == null ? new java.util.HashSet<String>() : new java.util.HashSet<String>(s);
    }

    void allowSearchApp(String pkg, boolean allowed) {
        java.util.Set<String> s = allowedSearchApps();
        if (allowed) s.add(pkg); else s.remove(pkg);
        sp.edit().putStringSet("allowed_search_apps", s).apply();
    }

    boolean showAppLabel() { return sp.getBoolean("show_app", false); }

    void showAppLabel(boolean v) { sp.edit().putBoolean("show_app", v).apply(); }

    boolean showEpisode() { return sp.getBoolean("show_episode", true); }

    void showEpisode(boolean v) { sp.edit().putBoolean("show_episode", v).apply(); }

    /** Shelves switched off by id: "continue" or "app:<package>". */
    java.util.Set<String> hiddenShelves() {
        java.util.Set<String> out = new java.util.HashSet<>();
        String raw = sp.getString("hidden_shelves", "");
        for (String line : raw.split("\n")) {
            if (!line.trim().isEmpty()) out.add(line.trim());
        }
        return out;
    }

    boolean shelfHidden(String id) { return hiddenShelves().contains(id); }

    void shelfHidden(String id, boolean hidden) {
        java.util.Set<String> set = hiddenShelves();
        if (hidden) set.add(id); else set.remove(id);
        StringBuilder sb = new StringBuilder();
        for (String s : set) sb.append(s).append('\n');
        sp.edit().putString("hidden_shelves", sb.toString()).apply();
    }

    boolean showContinue() { return sp.getBoolean("show_continue", true); }

    void showContinue(boolean v) { sp.edit().putBoolean("show_continue", v).apply(); }

    boolean showFavourites() { return sp.getBoolean("show_favourites", true); }

    void showFavourites(boolean v) { sp.edit().putBoolean("show_favourites", v).apply(); }

    boolean hideKinopoiskAds() { return sp.getBoolean("hide_kp_ads", true); }

    void hideKinopoiskAds(boolean v) { sp.edit().putBoolean("hide_kp_ads", v).apply(); }

    boolean checkUpdates() { return sp.getBoolean("check_updates", true); }

    void checkUpdates(boolean v) { sp.edit().putBoolean("check_updates", v).apply(); }

    String offeredVersion() { return sp.getString("offered_version", ""); }

    void offeredVersion(String v) { sp.edit().putString("offered_version", v).apply(); }

    String uiLang() { return sp.getString("ui_lang", LANG_SYSTEM); }

    void uiLang(String v) { sp.edit().putString("ui_lang", v).apply(); }

    String theme() { return sp.getString("theme", "teal"); }

    void theme(String v) { sp.edit().putString("theme", v).apply(); }

    boolean showBackdrop() { return sp.getBoolean("show_backdrop", true); }

    void showBackdrop(boolean v) { sp.edit().putBoolean("show_backdrop", v).apply(); }

    static final String APP_ROW_BG_DEFAULT = "default";
    static final String APP_ROW_BG_FIRST = "first";
    static final String APP_ROW_BG_RANDOM = "random";

    boolean appRowMovieBackdrop() {
        return !APP_ROW_BG_DEFAULT.equals(appRowBackdropMode());
    }

    String appRowBackdropMode() {
        String v = sp.getString("app_row_backdrop_mode", null);
        if (v != null) return v;
        return sp.getBoolean("app_row_movie_backdrop", false) ? APP_ROW_BG_FIRST : APP_ROW_BG_DEFAULT;
    }

    void appRowBackdropMode(String v) {
        sp.edit()
                .putString("app_row_backdrop_mode", v)
                .putBoolean("app_row_movie_backdrop", !APP_ROW_BG_DEFAULT.equals(v))
                .apply();
    }

    String backdropDim() { return sp.getString("backdrop_dim", DIM_MEDIUM); }

    void backdropDim(String v) { sp.edit().putString("backdrop_dim", v).apply(); }

    String defaultBgTheme() { return sp.getString("default_bg_theme", BG_BING); }

    void defaultBgTheme(String v) { sp.edit().putString("default_bg_theme", v).apply(); }

    boolean defaultBgForceRefresh() { return sp.getBoolean("default_bg_refresh", false); }

    void defaultBgForceRefresh(boolean v) { sp.edit().putBoolean("default_bg_refresh", v).apply(); }

    void bumpWallpaperVersion() { sp.edit().putLong("wallpaper_ver", System.currentTimeMillis()).apply(); }

    void register(SharedPreferences.OnSharedPreferenceChangeListener l) {
        sp.registerOnSharedPreferenceChangeListener(l);
    }

    void unregister(SharedPreferences.OnSharedPreferenceChangeListener l) {
        sp.unregisterOnSharedPreferenceChangeListener(l);
    }

    boolean showWeather() { return sp.getBoolean("show_weather", true); }

    void showWeather(boolean v) { sp.edit().putBoolean("show_weather", v).apply(); }

    String tvInputsMode() { return sp.getString("tv_inputs_mode", TV_INPUTS_AUTO); }

    void tvInputsMode(String v) { sp.edit().putString("tv_inputs_mode", v).apply(); }

    boolean showDetailsPanel() { return sp.getBoolean("show_details_panel", true); }

    void showDetailsPanel(boolean v) { sp.edit().putBoolean("show_details_panel", v).apply(); }

    boolean showPanelGenres() { return sp.getBoolean("show_panel_genres", false); }

    void showPanelGenres(boolean v) { sp.edit().putBoolean("show_panel_genres", v).apply(); }

    boolean showDetailGenres() { return sp.getBoolean("show_detail_genres", true); }

    void showDetailGenres(boolean v) { sp.edit().putBoolean("show_detail_genres", v).apply(); }

    // — shelves —

    String shelfSort() { return sp.getString("shelf_sort", SORT_NAME); }

    void shelfSort(String v) { sp.edit().putString("shelf_sort", v).apply(); }

    boolean continueFirst() { return sp.getBoolean("continue_first", true); }

    void continueFirst(boolean v) { sp.edit().putBoolean("continue_first", v).apply(); }

    String itemSort() { return sp.getString("item_sort", SORT_RECENT); }

    // — manual order, as the owner arranged it with the remote —

    /** Shelf ids in the order they were placed, saved on every change. */
    java.util.List<String> shelfOrder() {
        return split(sp.getString("shelf_order_ids", ""));
    }

    void shelfOrder(java.util.List<String> order) {
        sp.edit().putString("shelf_order_ids", join(order)).apply();
    }

    /** Old, title-based order: only read once, to carry an existing arrangement over to ids. */
    java.util.List<String> legacyShelfOrder() {
        return split(sp.getString("shelf_order", ""));
    }

    /** Item keys inside one shelf, in the placed order. */
    java.util.List<String> itemOrder(String shelf) {
        return split(sp.getString("item_order_" + shelf, ""));
    }

    void itemOrder(String shelf, java.util.List<String> order) {
        sp.edit().putString("item_order_" + shelf, join(order)).apply();
    }

    private static java.util.List<String> split(String raw) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String part : raw.split("\n")) if (!part.isEmpty()) out.add(part);
        return out;
    }

    private static String join(java.util.List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.indexOf('\n') >= 0) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(p);
        }
        return sb.toString();
    }

    void itemSort(String v) { sp.edit().putString("item_sort", v).apply(); }

    // — presses —

    boolean clickOpensService() { return sp.getBoolean("click_service", false); }

    void clickOpensService(boolean v) { sp.edit().putBoolean("click_service", v).apply(); }

    boolean longPressHide() { return sp.getBoolean("long_hide", true); }

    void longPressHide(boolean v) { sp.edit().putBoolean("long_hide", v).apply(); }

    // — tmdb and cache —

    /** The key typed on the TV; empty means the one compiled in at build time. */
    String tmdbKey() {
        String own = sp.getString("tmdb_key", "").trim();
        return own.isEmpty() ? TmdbKey.KEY : own;
    }

    boolean hasOwnKey() { return !sp.getString("tmdb_key", "").trim().isEmpty(); }

    void tmdbKey(String v) { sp.edit().putString("tmdb_key", v == null ? "" : v.trim()).apply(); }

    /** OMDb key for IMDb / Rotten Tomatoes / Metacritic ratings; empty turns them off. */
    String omdbKey() { return sp.getString("omdb_key", "").trim(); }

    void omdbKey(String v) { sp.edit().putString("omdb_key", v == null ? "" : v.trim()).apply(); }

    // — which ratings to show —

    // — apps on the shelf —

    String appSort() {
        String saved = sp.getString("app_sort", null);
        if (saved != null) return saved;
        return sp.getString("app_order", "").trim().isEmpty() ? SORT_NAME : SORT_MANUAL;
    }

    void appSort(String v) { sp.edit().putString("app_sort", v).apply(); }

    int appLaunchCount(String pkg) {
        return pkg == null || pkg.isEmpty() ? 0 : sp.getInt("app_launches_" + pkg, 0);
    }

    void recordAppLaunch(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        int n = sp.getInt("app_launches_" + pkg, 0) + 1;
        sp.edit().putInt("app_launches_" + pkg, n).apply();
    }

    java.util.List<String> appOrder() {
        return new java.util.ArrayList<>(java.util.Arrays.asList(
                sp.getString("app_order", "").split("\n")));
    }

    void appOrder(java.util.List<String> order) {
        StringBuilder sb = new StringBuilder();
        for (String pkg : order) {
            if (pkg == null || pkg.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(pkg);
        }
        sp.edit().putString("app_order", sb.toString()).putString("app_sort", SORT_MANUAL).apply();
    }

    java.util.Set<String> appHidden() {
        return new java.util.HashSet<>(sp.getStringSet("app_hidden", new java.util.HashSet<String>()));
    }

    void appHide(String pkg, boolean hidden) {
        java.util.Set<String> set = appHidden();
        if (hidden ? set.add(pkg) : set.remove(pkg)) {
            sp.edit().putStringSet("app_hidden", set).apply();
        }
    }

    // — weather —

    String geoCity() { return sp.getString("geo_city", ""); }
    String geoLat() { return sp.getString("geo_lat", ""); }
    String geoLon() { return sp.getString("geo_lon", ""); }
    String geoCountry() { return sp.getString("geo_country", ""); }
    boolean geoManual() { return sp.getBoolean("geo_manual", false); }
    long geoUpdatedAt() { return sp.getLong("geo_ts", 0L); }

    void geoPlace(String city, String lat, String lon) {
        geoPlace(city, lat, lon, "", false);
    }

    void geoPlace(String city, String lat, String lon, String country, boolean manual) {
        sp.edit().putString("geo_city", city == null ? "" : city)
                .putString("geo_lat", lat == null ? "" : lat)
                .putString("geo_lon", lon == null ? "" : lon)
                .putString("geo_country", country == null ? "" : country)
                .putBoolean("geo_manual", manual)
                .putLong("geo_ts", System.currentTimeMillis()).apply();
    }

    String weatherProvider() { return sp.getString("weather_provider", WEATHER_AUTO); }
    void weatherProvider(String v) { sp.edit().putString("weather_provider", v).apply(); }
    String yandexWeatherKey() { return sp.getString("yandex_weather_key", ""); }
    void yandexWeatherKey(String v) { sp.edit().putString("yandex_weather_key", v == null ? "" : v.trim()).apply(); }

    boolean weatherShowCity() { return sp.getBoolean("weather_show_city", true); }
    void weatherShowCity(boolean v) { sp.edit().putBoolean("weather_show_city", v).apply(); }
    boolean weatherShowCondition() { return sp.getBoolean("weather_show_condition", true); }
    void weatherShowCondition(boolean v) { sp.edit().putBoolean("weather_show_condition", v).apply(); }
    boolean weatherShowFeels() { return sp.getBoolean("weather_show_feels", true); }
    void weatherShowFeels(boolean v) { sp.edit().putBoolean("weather_show_feels", v).apply(); }
    boolean weatherShowWind() { return sp.getBoolean("weather_show_wind", true); }
    void weatherShowWind(boolean v) { sp.edit().putBoolean("weather_show_wind", v).apply(); }
    boolean weatherShowHumidity() { return sp.getBoolean("weather_show_humidity", true); }
    void weatherShowHumidity(boolean v) { sp.edit().putBoolean("weather_show_humidity", v).apply(); }
    boolean weatherShowPressure() { return sp.getBoolean("weather_show_pressure", true); }
    void weatherShowPressure(boolean v) { sp.edit().putBoolean("weather_show_pressure", v).apply(); }

    boolean showTmdb() { return sp.getBoolean("rating_tmdb", true); }
    void showTmdb(boolean v) { sp.edit().putBoolean("rating_tmdb", v).apply(); }
    boolean showImdb() { return sp.getBoolean("rating_imdb", true); }
    void showImdb(boolean v) { sp.edit().putBoolean("rating_imdb", v).apply(); }
    boolean showRt() { return sp.getBoolean("rating_rt", true); }
    void showRt(boolean v) { sp.edit().putBoolean("rating_rt", v).apply(); }
    boolean showMeta() { return sp.getBoolean("rating_meta", true); }
    void showMeta(boolean v) { sp.edit().putBoolean("rating_meta", v).apply(); }

    /** auto (real host, then mirrors), on (mirrors only) or off (real host only). */
    String tmdbProxy() { return sp.getString("tmdb_proxy", Proxy.MODE_AUTO); }

    void tmdbProxy(String v) { sp.edit().putString("tmdb_proxy", v).apply(); }

    String goodApiBase() { return sp.getString("tmdb_api_base", ""); }

    void goodApiBase(String v) { sp.edit().putString("tmdb_api_base", v).apply(); }

    String goodImageBase() { return sp.getString("tmdb_image_base", ""); }

    void goodImageBase(String v) { sp.edit().putString("tmdb_image_base", v).apply(); }

    String tmdbApiProxy() { return sp.getString("tmdb_api_proxy", ""); }

    void tmdbApiProxy(String v) { sp.edit().putString("tmdb_api_proxy", v).apply(); }

    String tmdbImageProxy() { return sp.getString("tmdb_image_proxy", ""); }

    void tmdbImageProxy(String v) { sp.edit().putString("tmdb_image_proxy", v).apply(); }

    String langSetting() { return sp.getString("tmdb_lang", LANG_SYSTEM); }

    void langSetting(String v) { sp.edit().putString("tmdb_lang", v).apply(); }

    /** What TMDB should answer in: the chosen language, or — by default — the interface language. */
    String tmdbLanguage() {
        String set = langSetting();
        if (LANG_SYSTEM.equals(set)) set = T.code();
        if (LANG_RU.equals(set)) return "ru-RU";
        if (LANG_EN.equals(set)) return "en-US";
        if (LANG_AR.equals(set)) return "ar-SA";
        String sys = Locale.getDefault().getLanguage();
        return "ru".equals(sys) ? "ru-RU" : "en-US";
    }

    /** Two letters, for keys that must not be shared between languages. */
    String tmdbLangCode() { return tmdbLanguage().substring(0, 2); }

    int metaTtlDays() { return sp.getInt("meta_ttl_days", 14); }

    void metaTtlDays(int v) { sp.edit().putInt("meta_ttl_days", v).apply(); }

    long metaTtlMs() {
        int days = metaTtlDays();
        return days <= 0 ? Long.MAX_VALUE : days * 24L * 60L * 60L * 1000L;
    }

    int imageCacheMb() { return sp.getInt("cache_mb", 256); }

    void imageCacheMb(int v) { sp.edit().putInt("cache_mb", v).apply(); }
}
