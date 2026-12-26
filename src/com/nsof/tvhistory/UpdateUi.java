package com.nsof.tvhistory;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/**
 * The update offer, download progress, and install permission dialogs in the launcher's
 * frosted-glass aesthetic with full D-pad scrolling over release notes.
 */
final class UpdateUi {

    private UpdateUi() {}

    static void offer(final Activity host, final Updater.Release release, final String notes) {
        final Prefs prefs = new Prefs(host);
        T.init(prefs);

        final Dialog dialog = new Dialog(host);

        FrameLayout backdrop = new FrameLayout(host);
        backdrop.setBackgroundColor(0x99080B10);

        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(glassFace(host, 0xF2161A22, 16, 0x29FFFFFF));
        box.setElevation(Ui.dp(host, 16));
        box.setPadding(Ui.dp(host, 32), Ui.dp(host, 26), Ui.dp(host, 32), Ui.dp(host, 24));

        TextView title = new TextView(host);
        title.setText(T.of("Доступно обновление ") + release.version);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(0xFFFFFFFF);
        title.setPadding(0, 0, 0, Ui.dp(host, 18));
        box.addView(title);

        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout left = new LinearLayout(host);
        left.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 0.85f);
        llp.setMarginEnd(Ui.dp(host, 28));
        body.addView(left, llp);

        TextView installed = new TextView(host);
        installed.setText(T.of("Установленная версия: ") + Updater.installedVersion(host));
        installed.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        installed.setTextColor(0xFF9EA8B8);
        installed.setLineSpacing(Ui.dp(host, 3), 1f);
        left.addView(installed);

        TextView found = new TextView(host);
        found.setText(T.of("Найдена новая версия: ") + release.version);
        found.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        found.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        found.setTextColor(0xFFFFFFFF);
        found.setLineSpacing(Ui.dp(host, 3), 1f);
        found.setPadding(0, Ui.dp(host, 8), 0, 0);
        left.addView(found);

        final ScrollView scroll = new ScrollView(host);
        scroll.setFocusable(true);
        scroll.setClickable(true);
        scroll.setClipChildren(true);
        scroll.setClipToPadding(true);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        scroll.setPadding(Ui.dp(host, 18), Ui.dp(host, 14), Ui.dp(host, 18), Ui.dp(host, 14));
        scroll.setBackground(scrollFace(host, prefs, false));
        scroll.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(scrollFace(host, prefs, focused));
            }
        });

        TextView changes = new TextView(host);
        changes.setText(notes.isEmpty() ? T.of("Список изменений пуст") : notes);
        changes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        changes.setTextColor(0xFFD4DBE5);
        changes.setLineSpacing(Ui.dp(host, 4), 1f);
        scroll.addView(changes, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        scroll.post(new Runnable() {
            @Override public void run() { scroll.scrollTo(0, 0); }
        });
        body.addView(scroll, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1.35f));

        box.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        row.setPadding(0, Ui.dp(host, 20), 0, 0);

        final View cancel = button(host, prefs, T.of("Отмена"));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Do not nag about the same version again; the settings row still offers it.
                prefs.offeredVersion(release.version);
                dialog.dismiss();
            }
        });
        row.addView(cancel);

        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ulp.setMarginStart(Ui.dp(host, 14));
        final View update = button(host, prefs, T.of("Установить"));
        update.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                prefs.offeredVersion(release.version);
                download(host, release);
            }
        });
        update.setLayoutParams(ulp);
        row.addView(update);
        box.addView(row);

        scroll.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int code, KeyEvent e) {
                if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
                int step = Ui.dp(host, 140);
                if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (scroll.canScrollVertically(1)) {
                        scroll.smoothScrollBy(0, step);
                    } else {
                        update.requestFocus();
                    }
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_UP) {
                    if (scroll.canScrollVertically(-1)) {
                        scroll.smoothScrollBy(0, -step);
                    }
                    return true;
                }
                return false;
            }
        });

        View.OnKeyListener upToScroll = new View.OnKeyListener() {
            @Override public boolean onKey(View v, int code, KeyEvent e) {
                if (e.getAction() == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_DPAD_UP) {
                    scroll.requestFocus();
                    return true;
                }
                return false;
            }
        };
        cancel.setOnKeyListener(upToScroll);
        update.setOnKeyListener(upToScroll);

        DisplayMetrics dm = host.getResources().getDisplayMetrics();
        int cardW = Math.round(dm.widthPixels * 0.88f);
        int cardH = Math.round(dm.heightPixels * 0.82f);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(cardW, cardH, Gravity.CENTER);
        backdrop.addView(box, cardLp);

        Ui.rtl(backdrop);
        dialog.setContentView(backdrop);
        dialog.setCancelable(true);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            dialog.getWindow().setGravity(Gravity.CENTER);
            dialog.getWindow().setLayout(dm.widthPixels, dm.heightPixels);
        }
        update.requestFocus();
    }

    private static void download(final Activity host, final Updater.Release release) {
        final Dialog progress = new Dialog(host);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(host, 28), Ui.dp(host, 24), Ui.dp(host, 28), Ui.dp(host, 24));
        box.setBackground(glassFace(host, 0xF5161A22, 14, 0x29FFFFFF));
        final TextView text = new TextView(host);
        text.setText(T.of("Скачиваю обновление…"));
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        text.setTextColor(0xFFFFFFFF);
        text.setGravity(Gravity.START);
        box.addView(text);
        progress.setContentView(box);
        if (progress.getWindow() != null) {
            progress.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        }
        progress.setCancelable(false);
        progress.show();

        Updater.download(host, release, new Updater.DownloadCallback() {
            @Override public void onProgress(String status) {
                text.setText(status);
            }

            @Override public void onDone(final File apk) {
                progress.dismiss();
                if (!Updater.canInstall(host)) {
                    askPermission(host, apk);
                    return;
                }
                Updater.install(host, apk);
            }

            @Override public void onError(String message) {
                progress.dismiss();
                Toast.makeText(host, T.of("Не удалось скачать обновление: ") + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Android 8+ needs the viewer to allow installs from this app once. */
    private static void askPermission(final Activity host, final File apk) {
        final Prefs prefs = new Prefs(host);
        final Dialog dialog = new Dialog(host);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(host, 28), Ui.dp(host, 24), Ui.dp(host, 28), Ui.dp(host, 22));
        box.setBackground(glassFace(host, 0xF5161A22, 14, 0x29FFFFFF));

        TextView title = new TextView(host);
        title.setText(T.of("Разрешите установку"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(0xFFFFFFFF);
        box.addView(title);

        TextView text = new TextView(host);
        text.setText(T.of("Android просит разрешить этому приложению устанавливать обновления. "
                + "Включите переключатель и вернитесь сюда."));
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        text.setTextColor(0xFFD4DBE5);
        text.setLineSpacing(Ui.dp(host, 3), 1f);
        text.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 18));
        box.addView(text);

        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);

        View allow = button(host, prefs, T.of("Разрешить"));
        allow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                Updater.requestInstallPermission(host);
            }
        });
        row.addView(allow);

        View cancel = button(host, prefs, T.of("Отмена"));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMarginStart(Ui.dp(host, 14));
        cancel.setLayoutParams(clp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        row.addView(cancel);
        box.addView(row);

        Ui.rtl(box);
        dialog.setContentView(box);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            dialog.getWindow().setGravity(Gravity.CENTER);
            dialog.getWindow().setLayout(Ui.dp(host, 700), LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        allow.requestFocus();
    }

    private static View button(final Activity host, final Prefs prefs, String label) {
        final TextView b = new TextView(host);
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(Ui.dp(host, 180));
        b.setPadding(Ui.dp(host, 24), Ui.dp(host, 12), Ui.dp(host, 24), Ui.dp(host, 12));
        b.setFocusable(true);
        b.setClickable(true);
        b.setTextColor(0xFFCBD5E1);
        b.setBackground(face(host, prefs, false));
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(host, prefs, focused));
                b.setTextColor(focused ? 0xFFFFFFFF : 0xFFCBD5E1);
            }
        });
        return b;
    }

    private static android.graphics.drawable.Drawable face(Activity host, Prefs prefs, boolean focused) {
        return Ui.roundStroke(
                focused ? 0xCC223344 : 0x99232934,
                Ui.dp(host, 12),
                Ui.dp(host, focused ? 2 : 1),
                focused ? Ui.accent(prefs) : 0x33FFFFFF);
    }

    private static android.graphics.drawable.Drawable scrollFace(Activity host, Prefs prefs, boolean focused) {
        return Ui.roundStroke(
                focused ? 0x661E2936 : 0x4D10141C,
                Ui.dp(host, 12),
                Ui.dp(host, focused ? 2 : 1),
                focused ? Ui.accent(prefs) : 0x22FFFFFF);
    }

    private static android.graphics.drawable.Drawable glassFace(Activity host, int color, int radiusDp, int strokeColor) {
        return Ui.roundStroke(color, Ui.dp(host, radiusDp), Ui.dp(host, 1), strokeColor);
    }
}
