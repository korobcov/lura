package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

/** Resolves the current default TV home screen and launches the appropriate system chooser. */
final class HomeChooser {

    private HomeChooser() {}

    static String currentHomePackage(Context ctx) {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo ri = ctx.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return ri == null || ri.activityInfo == null ? null : ri.activityInfo.packageName;
    }

    static String status(Context ctx) {
        String pkg = currentHomePackage(ctx);
        if (ctx.getPackageName().equals(pkg)) return T.of("уже выбран");
        if (pkg == null || "android".equals(pkg)) return T.of("не выбран");
        try {
            CharSequence label = ctx.getPackageManager().getApplicationLabel(
                    ctx.getPackageManager().getApplicationInfo(pkg, 0));
            return T.of("сейчас: ") + (label == null ? pkg : label.toString());
        } catch (Exception e) {
            return T.of("сейчас: ") + pkg;
        }
    }

    private static boolean hasRealHandler(Context ctx, Intent intent) {
        ResolveInfo ri = ctx.getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        return ri != null && ri.activityInfo != null && !ri.activityInfo.name.contains("EmptyStub");
    }

    /** Returns true when an external chooser or settings screen was launched (caller should refresh on resume). */
    static boolean open(Activity host, int reqHomeRole) {
        String cur = currentHomePackage(host);
        if (host.getPackageName().equals(cur)) {
            Intent homeSettings = new Intent(Settings.ACTION_HOME_SETTINGS);
            if (hasRealHandler(host, homeSettings)) {
                try {
                    host.startActivity(homeSettings);
                    return true;
                } catch (Throwable e) {
                    android.util.Log.w("TVHISTORY", "open home settings failed", e);
                }
            }
            Toast.makeText(host, T.of("Уже установлен главным экраном"), Toast.LENGTH_SHORT).show();
            return false;
        }

        if (cur == null || "android".equals(cur)) {
            try {
                Intent home = new Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                host.startActivity(home);
                return true;
            } catch (Throwable e) {
                android.util.Log.w("TVHISTORY", "open home intent failed", e);
            }
        }

        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Object rm = host.getSystemService("role");
                if (rm != null) {
                    Boolean available = (Boolean) rm.getClass()
                            .getMethod("isRoleAvailable", String.class)
                            .invoke(rm, "android.app.role.HOME");
                    if (Boolean.TRUE.equals(available)) {
                        Intent roleIntent = (Intent) rm.getClass()
                                .getMethod("createRequestRoleIntent", String.class)
                                .invoke(rm, "android.app.role.HOME");
                        if (roleIntent != null && hasRealHandler(host, roleIntent)) {
                            host.startActivityForResult(roleIntent, reqHomeRole);
                            return true;
                        }
                    }
                }
            } catch (Throwable e) {
                android.util.Log.w("TVHISTORY", "request home role failed", e);
            }
        }

        Intent homeSettings = new Intent(Settings.ACTION_HOME_SETTINGS);
        if (hasRealHandler(host, homeSettings)) {
            try {
                host.startActivity(homeSettings);
                return true;
            } catch (Throwable e) {
                android.util.Log.w("TVHISTORY", "open home settings fallback failed", e);
            }
        }

        if (cur != null && !cur.isEmpty()) {
            Toast.makeText(host,
                    T.of("Нажмите «Удалить настройки по умолчанию», затем кнопку «Домой»"),
                    Toast.LENGTH_LONG).show();
            try {
                host.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + cur)));
                return true;
            } catch (Throwable e) {
                android.util.Log.w("TVHISTORY", "open current home details failed", e);
            }
        }

        try {
            host.startActivity(new Intent(Settings.ACTION_APPLICATION_SETTINGS));
            return true;
        } catch (Throwable e) {
            Toast.makeText(host,
                    T.of("Откройте «Настройки ТВ → Приложения → Главный экран»"),
                    Toast.LENGTH_LONG).show();
            return false;
        }
    }
}
