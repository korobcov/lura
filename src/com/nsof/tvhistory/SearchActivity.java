package com.nsof.tvhistory;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Search: a query field and, in later steps, a list of results (apps, shelves, live TMDB).
 * Built by hand on classic Views — no leanback, no Gradle. Step 1 is the frame only: the header
 * button opens it, the field takes focus, BACK finishes. The on-screen keyboard, local search
 * and live TMDB come next.
 */
public class SearchActivity extends Activity {

    private Prefs prefs;
    private String query = "";
    private TextView queryView;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0D1015);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(28), dp(48), dp(44));

        TextView title = new TextView(this);
        title.setText(T.of("Поиск"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(0xFFFFFFFF);
        root.addView(title);

        queryView = new TextView(this);
        queryView.setSingleLine(true);
        queryView.setEllipsize(TextUtils.TruncateAt.END);
        queryView.setFocusable(true);
        queryView.setClickable(true);
        queryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        queryView.setPadding(dp(20), dp(16), dp(20), dp(16));
        queryView.setBackground(field(false));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(20);
        root.addView(queryView, ilp);

        queryView.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(field(focused));
            }
        });
        queryView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Step 2: open the on-screen keyboard.
            }
        });

        View divider = new View(this);
        divider.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dlp.topMargin = dp(20);
        dlp.bottomMargin = dp(18);
        root.addView(divider, dlp);

        TextView empty = new TextView(this);
        empty.setText(T.of("Начните вводить запрос"));
        empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        empty.setTextColor(0xFF9C9CA6);
        empty.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(200));
        elp.gravity = Gravity.CENTER;
        root.addView(empty, elp);

        screen.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        setContentView(screen);

        updateQueryView();
        queryView.post(new Runnable() {
            @Override public void run() { queryView.requestFocus(); }
        });
    }

    private void updateQueryView() {
        boolean empty = query == null || query.isEmpty();
        queryView.setText(empty ? T.of("Введите запрос") : query);
        queryView.setTextColor(empty ? 0xFF9C9CA6 : 0xFFFFFFFF);
    }

    private GradientDrawable field(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(14));
        d.setColor(focused ? 0xF224303D : 0xCC1E2430);
        d.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x22FFFFFF);
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
