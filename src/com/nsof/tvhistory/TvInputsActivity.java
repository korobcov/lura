package com.nsof.tvhistory;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.media.tv.TvView;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Centered frosted-glass source picker over the dimmed launcher for tuner, HDMI and AV inputs.
 */
public class TvInputsActivity extends Activity {

    private Prefs prefs;
    private TvInputManager manager;
    private FrameLayout screen;
    private TvView live;
    private TextView status;
    private final List<TvInputInfo> inputs = new ArrayList<>();
    private final Map<String, TvInputInfo> byId = new LinkedHashMap<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);
        manager = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (manager != null) {
            List<TvInputInfo> all = manager.getTvInputList();
            for (TvInputInfo input : all) {
                byId.put(input.getId(), input);
            }
            inputs.addAll(all);
        }
        deduplicate();
        java.util.Collections.sort(inputs, new java.util.Comparator<TvInputInfo>() {
            @Override public int compare(TvInputInfo a, TvInputInfo b) {
                int rank = Integer.compare(rank(a), rank(b));
                if (rank != 0) return rank;
                int port = Integer.compare(port(a), port(b));
                if (port != 0) return port;
                int physical = Boolean.compare(isVirtual(a), isVirtual(b));
                if (physical != 0) return physical;
                return labelOf(a).compareToIgnoreCase(labelOf(b));
            }
        });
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
        List<TvInputInfo> visible = new ArrayList<>();
        for (TvInputInfo input : inputs) {
            if (android.os.Build.VERSION.SDK_INT >= 24 && input.isHidden(this)) continue;
            visible.add(input);
        }
        Set<String> parentsWithChildren = new HashSet<>();
        Set<String> physicalServices = new HashSet<>();
        for (TvInputInfo input : visible) {
            String parentId = input.getParentId();
            if (parentId != null && byId.containsKey(parentId)) {
                parentsWithChildren.add(parentId);
            }
            if (input.getType() == TvInputInfo.TYPE_HDMI && !isVirtual(input)) {
                physicalServices.add(serviceOf(input));
            }
        }
        Map<String, TvInputInfo> unique = new LinkedHashMap<>();
        for (TvInputInfo input : visible) {
            if (parentsWithChildren.contains(input.getId())) continue;
            if (input.getType() == TvInputInfo.TYPE_HDMI && isVirtual(input)
                    && input.getParentId() == null
                    && physicalServices.contains(serviceOf(input))) continue;
            String key;
            if (input.getType() == TvInputInfo.TYPE_TUNER) {
                key = "tuner";
            } else if (input.getType() == TvInputInfo.TYPE_HDMI && input.getParentId() != null) {
                key = "cec|" + input.getId();
            } else {
                String name = input.getType() == TvInputInfo.TYPE_HDMI
                        ? portLabelOf(input) : labelOf(input);
                key = input.getType() + "|" + name.toLowerCase(Locale.ROOT);
            }
            TvInputInfo old = unique.get(key);
            if (old == null || (isVirtual(old) && !isVirtual(input))) unique.put(key, input);
        }
        inputs.clear();
        inputs.addAll(unique.values());
    }

    private TvInputInfo parentOf(TvInputInfo input) {
        if (input == null) return null;
        String parentId = input.getParentId();
        return parentId == null ? null : byId.get(parentId);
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
        screen.setBackgroundColor(0x99090C11);

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int modalW = Math.min(dp(820), screenW - dp(96));
        int modalInnerW = modalW - dp(56);

        final LinearLayout modal = new LinearLayout(this);
        modal.setOrientation(LinearLayout.VERTICAL);
        modal.setPadding(dp(28), dp(24), dp(28), dp(22));
        modal.setClipChildren(false);
        modal.setClipToPadding(false);
        GradientDrawable modalBg = new GradientDrawable();
        modalBg.setColor(0xEE161A22);
        modalBg.setCornerRadius(dp(20));
        modalBg.setStroke(dp(1), 0x29FFFFFF);
        modal.setBackground(modalBg);
        modal.setElevation(dp(18));

        // Header: icon badge + title + subtitle
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout badge = new FrameLayout(this);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(0xFF212834);
        badgeBg.setCornerRadius(dp(12));
        badgeBg.setStroke(dp(1), 0x22FFFFFF);
        badge.setBackground(badgeBg);
        ImageView badgeIcon = new ImageView(this);
        badgeIcon.setImageResource(R.drawable.ic_source_tv);
        badgeIcon.setColorFilter(Ui.accent(prefs));
        FrameLayout.LayoutParams bilp = new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.CENTER);
        badge.addView(badgeIcon, bilp);
        header.addView(badge, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(dp(14));
        TextView title = text(T.of("Входы и сигналы ТВ"), 22, 0xFFFFFFFF);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(title);
        TextView subtitle = text(T.of("Выберите источник сигнала или ТВ-каналы"), 13.5f, 0xFF94A3B8);
        subtitle.setPadding(0, dp(2), 0, 0);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(subtitle);
        header.addView(titles, tlp);
        modal.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        dlp.topMargin = dp(16);
        dlp.bottomMargin = dp(18);
        modal.addView(divider, dlp);

        // Cards grid
        ScrollView scroller = new ScrollView(this);
        scroller.setFocusable(false);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        grid.setPadding(dp(2), dp(2), dp(2), dp(2));

        View first = null;
        if (inputs.isEmpty()) {
            TextView none = text(T.of("Телевизор не сообщил ни одного доступного входа"), 16, 0xFFCBD5E1);
            none.setPadding(0, dp(16), 0, dp(16));
            grid.addView(none);
        } else {
            int cols = Math.min(4, Math.max(1, inputs.size()));
            if (inputs.size() > 4 && inputs.size() <= 6) cols = 3;
            int gap = dp(14);
            int cardW = (modalInnerW - dp(4) - (cols - 1) * gap) / cols;
            int rowCount = (inputs.size() + cols - 1) / cols;
            LinearLayout row = null;
            for (int i = 0; i < inputs.size(); i++) {
                if (i % cols == 0) {
                    row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setClipChildren(false);
                    row.setClipToPadding(false);
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    if (i / cols < rowCount - 1) rlp.bottomMargin = gap;
                    grid.addView(row, rlp);
                }
                View tile = inputTile(inputs.get(i));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(cardW, dp(136));
                if (i % cols != cols - 1) clp.setMarginEnd(gap);
                row.addView(tile, clp);
                if (first == null) first = tile;
            }
        }

        scroller.addView(grid, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        modal.addView(scroller, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView hint = text(T.of("← → ↑ ↓  Выбор   •   OK  Включить   •   Назад  Закрыть"),
                12.5f, 0xFF7C8594);
        hint.setPadding(0, dp(16), 0, 0);
        modal.addView(hint);

        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                modalW, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        screen.addView(modal, mlp);
        Ui.rtl(screen);

        modal.setAlpha(0f);
        modal.setTranslationY(dp(10));
        modal.animate().alpha(1f).translationY(0f).setDuration(170).start();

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

    private View inputTile(final TvInputInfo input) {
        final int accent = Ui.accent(prefs);
        final boolean connected = isConnected(input);

        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setPadding(dp(16), dp(14), dp(16), dp(14));
        tile.setBackground(face(false));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout iconBox = new FrameLayout(this);
        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setColor(0xFF262E3C);
        iconBg.setCornerRadius(dp(10));
        iconBox.setBackground(iconBg);

        final ImageView icon = new ImageView(this);
        icon.setImageResource(input.getType() == TvInputInfo.TYPE_TUNER ? R.drawable.ic_source_tv
                : input.getType() == TvInputInfo.TYPE_HDMI ? R.drawable.ic_source_hdmi
                : R.drawable.ic_source_av);
        icon.setColorFilter(0xFFDCE4EC);
        iconBox.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        topRow.addView(iconBox, new LinearLayout.LayoutParams(dp(40), dp(40)));

        View spacer = new View(this);
        topRow.addView(spacer, new LinearLayout.LayoutParams(0, 0, 1f));

        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(connected || input.getType() == TvInputInfo.TYPE_TUNER ? accent
                : isStandbyCec(input) ? 0x88F59E0B : 0x4494A3B8);
        dot.setBackground(dotBg);
        topRow.addView(dot, new LinearLayout.LayoutParams(dp(8), dp(8)));

        tile.addView(topRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        final TextView name = text(labelOf(input), 16, 0xFFF2F5F8);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(0, dp(14), 0, 0);
        tile.addView(name);

        TextView subtitle = text(subtitleOf(input), 12.5f, connected ? accent : 0xFF8F98A6);
        subtitle.setPadding(0, dp(4), 0, 0);
        subtitle.setMaxLines(2);
        subtitle.setEllipsize(TextUtils.TruncateAt.END);
        tile.addView(subtitle);

        tile.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                v.setElevation(focused ? dp(8) : 0);
                icon.setColorFilter(focused ? accent : 0xFFDCE4EC);
                name.setTextColor(focused ? 0xFFFFFFFF : 0xFFF2F5F8);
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
        Uri passthrough = TvContract.buildChannelUriForPassthroughInput(input.getId());
        Intent intent = new Intent(Intent.ACTION_VIEW, passthrough);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ResolveInfo ri = getPackageManager().resolveActivity(intent, 0);
        if (ri != null && ri.activityInfo != null
                && !getPackageName().equals(ri.activityInfo.packageName)) {
            try {
                startActivity(intent);
                finish();
                return;
            } catch (Throwable ignored) {}
        }
        watchInApp(input, passthrough);
    }

    private void watchInApp(final TvInputInfo input, Uri passthrough) {
        screen.removeAllViews();
        screen.setBackgroundColor(0xFF000000);
        live = new TvView(this);
        final TvView current = live;
        screen.addView(live, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        status = text(T.of("Подключение к ") + labelOf(input) + "…", 20, 0xFFF2F5F8);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(28), dp(20), dp(28), dp(20));
        GradientDrawable statusBg = new GradientDrawable();
        statusBg.setColor(0xE6161A22);
        statusBg.setCornerRadius(dp(16));
        statusBg.setStroke(dp(1), 0x29FFFFFF);
        status.setBackground(statusBg);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        slp.leftMargin = dp(48);
        slp.rightMargin = dp(48);
        screen.addView(status, slp);

        TextView back = text(T.of("Назад — к источникам"), 13.5f, 0xFFD6DEE6);
        back.setGravity(Gravity.CENTER);
        back.setPadding(dp(18), dp(9), dp(18), dp(9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xBF161A22);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), 0x29FFFFFF);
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
            live.tune(input.getId(), passthrough);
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

    private boolean isConnected(TvInputInfo input) {
        return input.getType() == TvInputInfo.TYPE_HDMI && manager != null
                && manager.getInputState(input.getId()) == TvInputManager.INPUT_STATE_CONNECTED;
    }

    private boolean isStandbyCec(TvInputInfo input) {
        return input.getType() == TvInputInfo.TYPE_HDMI && manager != null
                && manager.getInputState(input.getId()) == TvInputManager.INPUT_STATE_CONNECTED_STANDBY
                && !deviceNameOf(input).isEmpty();
    }

    private String deviceNameOf(TvInputInfo input) {
        String device = rawLabelOf(input);
        return device.toUpperCase(Locale.ROOT).startsWith("HDMI") ? "" : device;
    }

    private String portLabelOf(TvInputInfo input) {
        if (input.getType() != TvInputInfo.TYPE_HDMI) return "";
        if (port(input) != Integer.MAX_VALUE) {
            TvInputInfo parent = parentOf(input);
            boolean isArc = rawLabelOf(input).toUpperCase(Locale.ROOT).contains("ARC")
                    || (parent != null && rawLabelOf(parent).toUpperCase(Locale.ROOT).contains("ARC"));
            String arc = isArc ? " (ARC)" : "";
            return "HDMI " + port(input) + arc;
        }
        return "HDMI";
    }

    private String labelOf(TvInputInfo input) {
        if (input.getType() == TvInputInfo.TYPE_TUNER) return T.of("ТВ-каналы");
        if (input.getType() == TvInputInfo.TYPE_HDMI) {
            String device = deviceNameOf(input);
            return device.isEmpty() ? portLabelOf(input) : device;
        }
        String value = rawLabelOf(input);
        if (!value.isEmpty()) return value;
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
            String device = deviceNameOf(input);
            String portLabel = portLabelOf(input);
            int state = manager.getInputState(input.getId());
            String stateText;
            String emptyFallback;
            if (state == TvInputManager.INPUT_STATE_CONNECTED) {
                stateText = T.of("подключено");
                emptyFallback = T.of("Устройство подключено");
            } else if (state == TvInputManager.INPUT_STATE_CONNECTED_STANDBY) {
                stateText = T.of("в режиме ожидания");
                emptyFallback = T.of("Нет активного устройства");
            } else {
                stateText = T.of("нет активного устройства");
                emptyFallback = T.of("Нет активного устройства");
            }
            if (!device.isEmpty()) {
                return portLabel.isEmpty() ? stateText : portLabel + " • " + stateText;
            }
            return emptyFallback;
        }
        if (input.getType() == TvInputInfo.TYPE_COMPOSITE) return T.of("Аналоговый видеовход");
        return T.of("Внешний источник сигнала");
    }

    private int rank(TvInputInfo input) {
        if (input.getType() == TvInputInfo.TYPE_TUNER) return 0;
        if (input.getType() == TvInputInfo.TYPE_HDMI) return 1;
        if (input.getType() == TvInputInfo.TYPE_COMPOSITE || input.getType() == TvInputInfo.TYPE_SVIDEO) return 2;
        return 3;
    }

    private int port(TvInputInfo input) {
        TvInputInfo parent = parentOf(input);
        if (parent != null) {
            return port(parent);
        }
        if (input.getType() == TvInputInfo.TYPE_HDMI && !isVirtual(input)
                && input.getId().toLowerCase(Locale.ROOT).contains(".hdmi")) {
            java.util.regex.Matcher hardware = java.util.regex.Pattern.compile("/HW(\\d+)$")
                    .matcher(input.getId());
            if (hardware.find()) {
                try { return Math.max(1, Integer.parseInt(hardware.group(1)) - 1); }
                catch (Exception ignored) {}
            }
        }
        java.util.regex.Matcher cec = java.util.regex.Pattern.compile("/HDMI([1-9])[0-9A-Fa-f]{5}$")
                .matcher(input.getId());
        if (cec.find()) {
            try { return Integer.parseInt(cec.group(1)); }
            catch (Exception ignored) {}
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

    private TextView text(String value, float size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTextColor(color);
        return view;
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(14));
        shape.setColor(focused ? 0xF224303D : 0xCC1E2430);
        shape.setStroke(dp(focused ? 2 : 1), focused ? Ui.accent(prefs) : 0x22FFFFFF);
        return shape;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (live != null && event.getKeyCode() != KeyEvent.KEYCODE_BACK
                && event.getKeyCode() != KeyEvent.KEYCODE_HOME) {
            if (live.dispatchUnhandledInputEvent(event)) return true;
        }
        return super.dispatchKeyEvent(event);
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
