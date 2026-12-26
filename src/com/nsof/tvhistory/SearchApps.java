package com.nsof.tvhistory;

import android.app.SearchManager;
import android.app.SearchableInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Single source of truth for which apps participate in "Where to watch" / search.
 * Defaults: direct integrations + Android CATEGORY_VIDEO apps + known video services are enabled;
 * app stores, file managers and non-video utilities are off by default unless enabled by the user.
 */
final class SearchApps {

    static final String PKG_LAMPA = "top.rootu.lampa";
    static final String PKG_NUM = "ru.yourok.num";
    static final String PKG_FREEZONA = "free.zona";
    static final String PKG_KINOPOISK = "ru.kinopoisk.tv";
    static final String PKG_OKKO = "tv.okko.androidtv";
    static final String PKG_PLEX = "com.plexapp.android";
    static final String PKG_ANIXART = "com.swiftsoft.anixartd";

    private static final Set<String> DIRECT_PKGS = new HashSet<>(Arrays.asList(
            PKG_LAMPA, PKG_NUM, PKG_FREEZONA, PKG_KINOPOISK, PKG_OKKO, PKG_PLEX, PKG_ANIXART
    ));

    private static final Set<String> NON_VIDEO_PKGS = new HashSet<>(Arrays.asList(
            "ru.vk.store",
            "com.android.vending",
            "com.aurora.store",
            "org.fdroid.fdroid",
            "com.cxinventor.file.explorer",
            "com.lonelycatgames.Xplore",
            "nextapp.fx",
            "com.ghisler.android.TotalCommander",
            "com.android.tv.settings",
            "com.android.settings"
    ));

    private static final String[] KNOWN_VIDEO_PREFIXES = {
            "com.google.android.youtube",
            "com.liskovsoft.smarttubetv",
            "com.teamsmart.videomanager",
            "app.rvx.android.youtube",
            "ru.ivi.",
            "ru.wink",
            "ru.rt.video",
            "ru.tnt_premier",
            "ru.premier",
            "ru.start.",
            "ru.mts.mtstv",
            "ru.kion",
            "ru.more.play",
            "ru.amediateka",
            "ru.rutube",
            "com.vk.vkvideo",
            "tv.viju",
            "com.netflix.",
            "com.amazon.amazonvideo",
            "com.disney.",
            "com.hbo",
            "org.xbmc.kodi",
            "org.videolan.vlc",
            "com.mxtech.videoplayer",
            "tv.twitch.",
            "com.fgl27.twitch",
            "ru.zona",
            "com.zappcaz.zona",
            "com.kinopub",
            "com.hdrezka",
            "com.lazymedia",
            "com.filmix",
            "org.jellyfin",
            "com.emby",
            "com.stremio"
    };

    static final class Candidate {
        final AppList.App app;
        final ComponentName searchActivity; // null for direct-only integrations without SearchableInfo

        Candidate(AppList.App app, ComponentName searchActivity) {
            this.app = app;
            this.searchActivity = searchActivity;
        }
    }

    /** Installed apps that can actually appear in "Where to watch" (direct integrations + SearchableInfo). */
    static List<Candidate> candidates(Context ctx) {
        List<Candidate> out = new ArrayList<>();
        SearchManager sm = (SearchManager) ctx.getSystemService(Context.SEARCH_SERVICE);
        for (AppList.App app : AppList.launchers(ctx)) {
            ComponentName launch = app.launch != null ? app.launch.getComponent() : null;
            if (launch == null) continue;
            if (DIRECT_PKGS.contains(app.pkg)) {
                out.add(new Candidate(app, null));
                continue;
            }
            if (sm == null) continue;
            SearchableInfo info;
            try {
                info = sm.getSearchableInfo(launch);
            } catch (Exception e) {
                continue;
            }
            if (info == null) continue;
            ComponentName sa = info.getSearchActivity();
            if (sa == null) continue;
            out.add(new Candidate(app, sa));
        }
        return out;
    }

    static boolean isEnabled(Context ctx, Prefs prefs, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (prefs.blockedSearchApps().contains(pkg)) return false;
        if (prefs.allowedSearchApps().contains(pkg)) return true;
        return defaultEnabled(ctx, pkg);
    }

    static void setEnabled(Prefs prefs, String pkg, boolean enabled) {
        if (pkg == null || pkg.isEmpty()) return;
        prefs.blockSearchApp(pkg, !enabled);
        prefs.allowSearchApp(pkg, enabled);
    }

    static boolean defaultEnabled(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (DIRECT_PKGS.contains(pkg)) return true;
        if (NON_VIDEO_PKGS.contains(pkg)) return false;
        String low = pkg.toLowerCase(Locale.ROOT);
        if (low.contains(".store") || low.contains(".market")
                || low.contains(".explorer") || low.contains(".filemanager")
                || low.contains(".launcher")) {
            return false;
        }
        if (Youtube.isYoutube(pkg)) return true;
        for (String prefix : KNOWN_VIDEO_PREFIXES) {
            if (low.startsWith(prefix)) return true;
        }
        try {
            ApplicationInfo ai = ctx.getPackageManager().getApplicationInfo(pkg, 0);
            if (ai.category == ApplicationInfo.CATEGORY_VIDEO) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }
}
