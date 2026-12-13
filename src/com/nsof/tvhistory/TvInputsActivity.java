package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.media.tv.TvView;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Full-screen source picker for the tuner, HDMI and the TV's other physical inputs. */
public class TvInputsActivity extends Activity {

    private Prefs prefs;
    private TvInputManager manager;
    private FrameLayout screen;
    private TvView live;
    private TextView status;
    private final List<TvInputInfo> inputs = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);
        manager = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (manager != null) inputs.addAll(manager.getTvInputList());
        java.util.Collections.sort(inputs, new java.util.Comparator<TvInputInfo>() {
            @Override public int compare(TvInputInfo a, TvInputInfo b) {
                int rank = Integer.compare(rank(a), rank(b));
                if (rank != 0) return rank;
                int physical = Boolean.compare(isVirtual(a), isVirtual(b));
                if (physical != 0) return physical;
                int port = Integer.compare(port(a), port(b));
                if (port != 0) return port;
                return labelOf(a).compareToIgnoreCase(labelOf(b));
            }
        });
        deduplicate();
        screen = new FrameLayout(this);
        setContentView(screen);
        buildList();

        String wanted = getIntent() == null ? null : getIntent().getStringExtra("inputId");
        if (wanted != null) {
            for (TvInputInfo input : inputs) {
                if (input.getId().equals(wanted)) {
                    watch(input);
                    break;
                }
            }
        }
    }

    private void deduplicate() {
        java.util.Set<String> physicalServices = new java.util.HashSet<>();
        for (TvInputInfo input : inputs) {
            if (input.getType() == TvInputInfo.TYPE_HDMI && !isVirtual(input)) {
                physicalServices.add(serviceOf(input));
            }
        }
        Map<String, TvInputInfo> unique = new LinkedHashMap<>();
        for (TvInputInfo input : inputs) {
            if (input.getType() == TvInputInfo.TYPE_HDMI && isVirtual(input)
                    && physicalServices.contains(serviceOf(input))) continue;
            String key = input.getType() == TvInputInfo.TYPE_TUNER ? "tuner"
                    : input.getType() + "|" + labelOf(input).toLowerCase(Locale.ROOT);
            TvInputInfo old = unique.get(key);
            if (old == null || (isVirtual(old) && !isVirtual(input))) unique.put(key, input);
        }
        inputs.clear();
        inputs.addAll(unique.values());
    }

    private String serviceOf(TvInputInfo input) {
        String id = input.getId();
        int slash = id.lastIndexOf('/');
        return slash < 0 ? id : id.substring(0, slash);
    }

    private void buildList() {
        if (live != null) {
            TvView old = live;
            live = null;
            old.reset();
        }
        status = null;
        screen.removeAllViews();
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF17232B, 0xFF0D1015, 0xFF10151C});
        screen.setBackground(background);

        ScrollView scroller = new ScrollView(this);
        scroller.setFillViewport(true);
        scroller.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(24), dp(48), dp(24));

        TextView eyebrow = text(T.of("ТЕЛЕВИЗОР"), 12, Ui.accent(prefs));
        eyebrow.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(eyebrow);

        TextView title = text(T.of("Источник сигнала"), 32, 0xFFF2F5F8);
        title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        title.setPadding(0, dp(2), 0, dp(3));
        root.addView(title);

        TextView subtitle = text(T.of("ТВ-каналы и подключённые устройства"), 15, 0xFF9DAAB7);
        subtitle.setPadding(0, 0, 0, dp(20));
        root.addView(subtitle);

        List<TvInputInfo> tuners = new ArrayList<>();
        List<TvInputInfo> external = new ArrayList<>();
        for (TvInputInfo input : inputs) {
            if (input.getType() == TvInputInfo.TYPE_TUNER) tuners.add(input);
            else external.add(input);
        }

        int cardWidth = (getResources().getDisplayMetrics().widthPixels - dp(96) - dp(36)) / 4;
        View first = null;
        if (!tuners.isEmpty()) {
            root.addView(section(T.of("ТЕЛЕВИДЕНИЕ")));
            View tile = inputTile(tuners.get(0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    cardWidth * 2 + dp(12), dp(96));
            lp.bottomMargin = dp(20);
            root.addView(tile, lp);
            first = tile;
        }

        if (!external.isEmpty()) {
            root.addView(section(T.of("ВНЕШНИЕ УСТРОЙСТВА")));
            LinearLayout row = null;
            for (int i = 0; i < external.size(); i++) {
                if (i % 4 == 0) {
                    row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = dp(12);
                    root.addView(row, rlp);
                }
                View tile = inputTile(external.get(i));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardWidth, dp(120));
                if (i % 4 != 3) lp.rightMargin = dp(12);
                row.addView(tile, lp);
                if (first == null) first = tile;
            }
        }

        if (inputs.isEmpty()) {
            TextView none = text(T.of("Телевизор не сообщил ни одного доступного входа"), 17, 0xFFCBD5E1);
            none.setPadding(0, dp(24), 0, dp(24));
            root.addView(none);
        }

        TextView hint = text(T.of("← → ↑ ↓  Выбор     •     OK  Включить     •     Назад  Закрыть"),
                13, 0xFF82909E);
        hint.setPadding(0, dp(8), 0, 0);
        root.addView(hint);

        scroller.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        screen.addView(scroller, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Ui.rtl(screen);
        if (first != null) {
            final View focus = first;
            scroller.post(new Runnable() {
                @Override public void run() {
                    scroller.scrollTo(0, 0);
                    focus.requestFocus();
                }
            });
        }
    }

    private View section(String value) {
        TextView label = text(value, 12, 0xFF9DAAB7);
        label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        label.setPadding(0, 0, 0, dp(8));
        return label;
    }

    private View inputTile(final TvInputInfo input) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setPadding(dp(17), dp(14), dp(14), dp(14));
        tile.setBackground(face(false));

        ImageView icon = new ImageView(this);
        icon.setImageResource(input.getType() == TvInputInfo.TYPE_TUNER ? R.drawable.ic_source_tv
                : input.getType() == TvInputInfo.TYPE_HDMI ? R.drawable.ic_source_hdmi
                : R.drawable.ic_source_av);
        icon.setColorFilter(0xFFE7F0F5);
        tile.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        wlp.leftMargin = dp(13);
        tile.addView(words, wlp);

        TextView name = text(labelOf(input), 16, 0xFFF0F3F6);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(name);

        TextView subtitle = text(subtitleOf(input), 12, subtitleColor(input));
        subtitle.setPadding(0, dp(5), 0, 0);
        subtitle.setMaxLines(2);
        words.addView(subtitle);

        tile.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                v.setElevation(focused ? dp(5) : 0);
            }
        });
        tile.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { watch(input); }
        });
        return tile;
    }

    private void watch(final TvInputInfo input) {
        if (input.getType() == TvInputInfo.TYPE_TUNER) {
            openTuner();
            return;
        }
        screen.removeAllViews();
        live = new TvView(this);
        final TvView current = live;
        screen.addView(live, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        status = text(T.of("Подключение к ") + labelOf(input) + "…", 22, 0xFFF2F5F8);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(32), dp(24), dp(32), dp(24));
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        slp.leftMargin = dp(48);
        slp.rightMargin = dp(48);
        screen.addView(status, slp);

        TextView back = text(T.of("Назад — к источникам"), 14, 0xFFD6DEE6);
        back.setGravity(Gravity.CENTER);
        back.setPadding(dp(20), dp(10), dp(20), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xB30D1015);
        bg.setCornerRadius(dp(20));
        back.setBackground(bg);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        blp.bottomMargin = dp(24);
        screen.addView(back, blp);

        live.setCallback(new TvView.TvInputCallback() {
            @Override public void onVideoAvailable(String inputId) {
                if (live != current) return;
                if (status != null) status.setVisibility(View.GONE);
            }

            @Override public void onVideoUnavailable(String inputId, int reason) {
                if (live != current || status == null) return;
                status.setVisibility(View.VISIBLE);
                status.setText(T.of("Нет сигнала") + "\n" + labelOf(input) + "\n\n"
                        + T.of("Проверьте кабель и включите подключённое устройство"));
            }

            @Override public void onConnectionFailed(String inputId) {
                if (live == current) connectionFailed();
            }

            @Override public void onDisconnected(String inputId) {
                if (live == current) connectionFailed();
            }
        });
        try {
            live.tune(input.getId(), Uri.EMPTY);
        } catch (Throwable e) {
            if (live == current) connectionFailed();
        }
    }

    private void openTuner() {
        Intent intent = new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI)
                .setPackage("com.mediatek.wwtv.tvcenter");
        if (intent.resolveActivity(getPackageManager()) == null) {
            intent = getPackageManager().getLeanbackLaunchIntentForPackage("com.mediatek.wwtv.tvcenter");
        }
        if (intent == null) intent = new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI);
        try {
            startActivity(intent);
            finish();
        } catch (Throwable e) {
            Toast.makeText(this, T.of("Не удалось открыть ТВ-каналы"), Toast.LENGTH_LONG).show();
        }
    }

    private void connectionFailed() {
        buildList();
        Toast.makeText(this, T.of("Не удалось открыть источник. Попробуйте ещё раз."),
                Toast.LENGTH_LONG).show();
    }

    private String labelOf(TvInputInfo input) {
        if (input.getType() == TvInputInfo.TYPE_TUNER) return T.of("ТВ-каналы");
        if (input.getType() == TvInputInfo.TYPE_HDMI && port(input) != Integer.MAX_VALUE) {
            String arc = rawLabelOf(input).toUpperCase(Locale.ROOT).contains("ARC") ? " (ARC)" : "";
            return "HDMI " + port(input) + arc;
        }
        String value = rawLabelOf(input);
        if (!value.isEmpty()) return value;
        if (input.getType() == TvInputInfo.TYPE_HDMI) return "HDMI";
        if (input.getType() == TvInputInfo.TYPE_COMPOSITE) return "AV";
        if (input.getType() == TvInputInfo.TYPE_SVIDEO) return "S-Video";
        if (input.getType() == TvInputInfo.TYPE_SCART) return "SCART";
        if (input.getType() == TvInputInfo.TYPE_COMPONENT) return "YPbPr";
        if (input.getType() == TvInputInfo.TYPE_VGA) return "VGA";
        return T.of("Другой вход");
    }

    private String rawLabelOf(TvInputInfo input) {
        CharSequence custom = android.os.Build.VERSION.SDK_INT >= 24 ? input.loadCustomLabel(this) : null;
        CharSequence label = custom == null ? input.loadLabel(this) : custom;
        String value = label == null ? "" : label.toString().trim();
        return "null".equalsIgnoreCase(value) ? "" : value;
    }

    private String subtitleOf(TvInputInfo input) {
        if (input.getType() == TvInputInfo.TYPE_TUNER) return T.of("Эфирное и кабельное ТВ");
        if (input.getType() == TvInputInfo.TYPE_HDMI && manager != null) {
            String device = rawLabelOf(input);
            if (device.toUpperCase(Locale.ROOT).startsWith("HDMI")) device = "";
            String state = manager.getInputState(input.getId()) == TvInputManager.INPUT_STATE_CONNECTED
                    ? T.of("подключено") : T.of("нет активного устройства");
            return device.isEmpty() ? (manager.getInputState(input.getId())
                    == TvInputManager.INPUT_STATE_CONNECTED ? T.of("Устройство подключено")
                    : T.of("Нет активного устройства")) : device + " • " + state;
        }
        if (input.getType() == TvInputInfo.TYPE_COMPOSITE) return T.of("Аналоговый видеовход");
        return T.of("Внешний источник сигнала");
    }

    private int subtitleColor(TvInputInfo input) {
        return input.getType() == TvInputInfo.TYPE_HDMI && manager != null
                && manager.getInputState(input.getId()) == TvInputManager.INPUT_STATE_CONNECTED
                ? 0xFF80CBC4 : 0xFF91A0AE;
    }

    private int rank(TvInputInfo input) {
        if (input.getType() == TvInputInfo.TYPE_TUNER) return 0;
        if (input.getType() == TvInputInfo.TYPE_HDMI) return 1;
        if (input.getType() == TvInputInfo.TYPE_COMPOSITE || input.getType() == TvInputInfo.TYPE_SVIDEO) return 2;
        return 3;
    }

    private int port(TvInputInfo input) {
        if (input.getType() == TvInputInfo.TYPE_HDMI && !isVirtual(input)
                && input.getId().toLowerCase(Locale.ROOT).contains(".hdmi")) {
            java.util.regex.Matcher hardware = java.util.regex.Pattern.compile("/HW(\\d+)$")
                    .matcher(input.getId());
            if (hardware.find()) {
                try { return Math.max(1, Integer.parseInt(hardware.group(1)) - 1); }
                catch (Exception ignored) {}
            }
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\d+")
                .matcher(rawLabelOf(input));
        if (matcher.find()) {
            try { return Integer.parseInt(matcher.group()); } catch (Exception ignored) {}
        }
        return Integer.MAX_VALUE;
    }

    private boolean isVirtual(TvInputInfo input) {
        return !input.getId().matches(".*/HW\\d+$");
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        return view;
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(16));
        shape.setColor(focused ? Ui.focusSurface(prefs) : 0xB3212932);
        shape.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x334B5A68);
        return shape;
    }

    @Override public void onBackPressed() {
        if (live != null) {
            buildList();
            return;
        }
        super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (live != null) {
            TvView old = live;
            live = null;
            old.reset();
        }
        super.onDestroy();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
