package com.nsof.tvhistory;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The apps the viewer can start from here: launchers of this box, once each, by name. */
final class AppList {

    static final class App {
        final String pkg;
        final String label;
        final Drawable icon;
        final Intent launch;

        App(String pkg, String label, Drawable icon, Intent launch) {
            this.pkg = pkg;
            this.label = label;
            this.icon = icon;
            this.launch = launch;
        }
    }

    private AppList() {}

    static List<App> launchers(Context ctx) {
        return launchers(ctx, false, (List<String>) null, null);
    }

    /** Launchers sorted according to the viewer's appSort preference (name / launch count / manual). */
    static List<App> launchers(Context ctx, boolean includeHidden, final Prefs prefs) {
        if (prefs == null) return launchers(ctx, includeHidden, (List<String>) null, null);
        String sort = prefs.appSort();
        java.util.Set<String> hidden = prefs.appHidden();
        if (Prefs.SORT_MANUAL.equals(sort)) {
            return launchers(ctx, includeHidden, prefs.appOrder(), hidden);
        }
        List<App> apps = launchers(ctx, includeHidden, (List<String>) null, hidden);
        if (Prefs.SORT_COUNT.equals(sort)) {
            Collections.sort(apps, new Comparator<App>() {
                @Override public int compare(App a, App b) {
                    int ca = prefs.appLaunchCount(a.pkg);
                    int cb = prefs.appLaunchCount(b.pkg);
                    if (ca != cb) return cb - ca;
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
        }
        return apps;
    }

    /** All launchers, or only the ones shown on the shelf, in the order the viewer set. */
    static List<App> launchers(Context ctx, boolean includeHidden, List<String> order, java.util.Set<String> hidden) {
        PackageManager pm = ctx.getPackageManager();
        Map<String, ResolveInfo> found = new LinkedHashMap<>();

        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(tv, 0)) {
            found.put(ri.activityInfo.packageName, ri);
        }
        Intent phone = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(phone, 0)) {
            if (!found.containsKey(ri.activityInfo.packageName)) found.put(ri.activityInfo.packageName, ri);
        }

        List<App> apps = new ArrayList<>();
        for (Map.Entry<String, ResolveInfo> e : found.entrySet()) {
            String pkg = e.getKey();
            if (ctx.getPackageName().equals(pkg)) continue;
            ResolveInfo ri = e.getValue();
            CharSequence label = ri.loadLabel(pm);
            Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
            if (launch == null) continue;
            apps.add(new App(pkg, label == null ? pkg : label.toString().trim(), ri.loadIcon(pm), launch));
        }
        if (hidden != null && !includeHidden) {
            List<App> shown = new ArrayList<>();
            for (App app : apps) if (!hidden.contains(app.pkg)) shown.add(app);
            apps = shown;
        }
        final List<String> preferred = order == null ? Collections.<String>emptyList() : order;
        Collections.sort(apps, new Comparator<App>() {
            @Override public int compare(App a, App b) {
                int ia = preferred.indexOf(a.pkg);
                int ib = preferred.indexOf(b.pkg);
                if (ia >= 0 && ib >= 0) return ia - ib;
                if (ia >= 0) return -1;
                if (ib >= 0) return 1;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return apps;
    }
}
