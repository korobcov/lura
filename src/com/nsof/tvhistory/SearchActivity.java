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
 * Search: a query field, an on-screen keyboard (no system IME on TV is guaranteed) and, in later
 * steps, a list of results (apps, shelves, live TMDB). Built by hand on classic Views — no leanback,
 * no Gradle. Step 2 adds the keyboard; local search and live TMDB come next.
 */
public class SearchActivity extends Activity {

    private static final int LAYOUT_RU = 0, LAYOUT_EN = 1, LAYOUT_NUM = 2;

    private static final String[][] ROWS_RU = {
            {"Й", "Ц", "У", "К", "Е", "Н", "Г", "Ш", "Щ", "З", "Х", "Ъ"},
            {"Ф", "Ы", "В", "А", "П", "Р", "О", "Л", "Д", "Ж", "Э"},
            {"Я", "Ч", "С", "М", "И", "Т", "Ь", "Б", "Ю"}
    };
    private static final String[][] ROWS_EN = {
            {"Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"},
            {"A", "S", "D", "F", "G", "H", "J", "K", "L"},
            {"Z", "X", "C", "V", "B", "N", "M"}
    };
    private static final String[][] ROWS_NUM = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"-", "/", ":", ".", "(", ")", "&", "!", "?", "+"}
    };

    private Prefs prefs;
    private String query = "";
    private int layout = LAYOUT_RU;
    private TextView queryView;
    private LinearLayout keyboard;
    private View firstKey;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0D1015);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(28), dp(48), dp(28));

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
        queryView.setPadding(dp(20), dp(14), dp(20), dp(14));
        queryView.setBackground(face(false));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(16);
        root.addView(queryView, ilp);

        queryView.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });
        queryView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (firstKey != null) firstKey.requestFocus();
            }
        });

        keyboard = new LinearLayout(this);
        keyboard.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        klp.topMargin = dp(18);
        root.addView(keyboard, klp);
        buildKeyboard();

        View divider = new View(this);
        divider.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dlp.topMargin = dp(18);
        dlp.bottomMargin = dp(14);
        root.addView(divider, dlp);

        TextView empty = new TextView(this);
        empty.setText(T.of("Начните вводить запрос"));
        empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        empty.setTextColor(0xFF9C9CA6);
        empty.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(120));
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

    private void buildKeyboard() {
        keyboard.removeAllViews();
        firstKey = null;

        String[][] rows = currentRows();
        for (String[] row : rows) {
            keyboard.addView(keyRow(row));
        }
        keyboard.addView(actionRow());
    }

    private String[][] currentRows() {
        switch (layout) {
            case LAYOUT_EN: return ROWS_EN;
            case LAYOUT_NUM: return ROWS_NUM;
            default: return ROWS_RU;
        }
    }

    private LinearLayout keyRow(String[] row) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_HORIZONTAL);
        line.setPadding(0, 0, 0, dp(6));
        for (int i = 0; i < row.length; i++) {
            final String ch = row[i];
            View k = key(ch, new Runnable() {
                @Override public void run() { append(ch); }
            });
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(dp(56), dp(44));
            if (i > 0) klp.leftMargin = dp(4);
            line.addView(k, klp);
        }
        return line;
    }

    private LinearLayout actionRow() {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_HORIZONTAL);

        View toggle = key(toggleLabel(), new Runnable() {
            @Override public void run() { switchLayout(); }
        });
        line.addView(toggle, new LinearLayout.LayoutParams(dp(72), dp(44)));

        View space = key(T.of("Пробел"), new Runnable() {
            @Override public void run() { append(" "); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        slp.leftMargin = dp(8);
        slp.rightMargin = dp(8);
        line.addView(space, slp);

        View backspace = key("⌫", new Runnable() {
            @Override public void run() { backspace(); }
        });
        line.addView(backspace, new LinearLayout.LayoutParams(dp(72), dp(44)));

        View clear = key("✕", new Runnable() {
            @Override public void run() { clear(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(60), dp(44));
        clp.leftMargin = dp(4);
        line.addView(clear, clp);
        return line;
    }

    private View key(String label, final Runnable action) {
        TextView k = new TextView(this);
        k.setText(label);
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        k.setTextColor(0xFFEDF1F7);
        k.setGravity(Gravity.CENTER);
        k.setFocusable(true);
        k.setClickable(true);
        k.setBackground(face(false));
        k.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
            }
        });
        k.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        if (firstKey == null) firstKey = k;
        return k;
    }

    private String toggleLabel() {
        switch (layout) {
            case LAYOUT_RU: return "EN";
            case LAYOUT_EN: return "123";
            default: return "RU";
        }
    }

    private void switchLayout() {
        layout = layout == LAYOUT_RU ? LAYOUT_EN : layout == LAYOUT_EN ? LAYOUT_NUM : LAYOUT_RU;
        buildKeyboard();
        if (firstKey != null) firstKey.requestFocus();
    }

    private void append(String s) {
        query = (query == null ? "" : query) + s;
        updateQueryView();
    }

    private void backspace() {
        if (query != null && !query.isEmpty()) {
            query = query.substring(0, query.length() - 1);
            updateQueryView();
        }
    }

    private void clear() {
        query = "";
        updateQueryView();
    }

    private void updateQueryView() {
        boolean empty = query == null || query.isEmpty();
        queryView.setText(empty ? T.of("Введите запрос") : query);
        queryView.setTextColor(empty ? 0xFF9C9CA6 : 0xFFFFFFFF);
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(12));
        d.setColor(focused ? 0xF224303D : 0xCC1E2430);
        d.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x22FFFFFF);
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
