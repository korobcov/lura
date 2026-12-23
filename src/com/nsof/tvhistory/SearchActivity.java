package com.nsof.tvhistory;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONObject;

/**
 * Search: a query field (clear + search buttons), a full-screen on-screen keyboard for input and,
 * after the search button is pressed, the results as poster cards. Built by hand on classic Views —
 * no leanback, no Gradle. Keyboard and results take turns: the keyboard fills the screen while
 * typing, the cards fill it once the search runs. Step 3 is local search; live TMDB comes next.
 */
public class SearchActivity extends Activity {

    private static final int LAYOUT_RU = 0, LAYOUT_EN = 1, LAYOUT_SYM = 2;
    private static final int REQ_RECORD_AUDIO = 2;

    private static final String WATCH_NEXT = "content://android.media.tv/watch_next_program";
    private static final String PREVIEW = "content://android.media.tv/preview_program";
    private static final String[] MEDIA_COLS = {
            "title", "package_name", "type", "poster_art_uri", "thumbnail_uri", "intent_uri",
            "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis",
            "season_display_number", "episode_display_number", "episode_title"
    };
    private static final Set<String> NOISE = new HashSet<>(java.util.Arrays.asList(
            "com.google.android.tvlauncher",
            "com.google.android.tvrecommendations",
            "com.google.android.videos",
            "com.android.vending"));

    private static final String[] DIGITS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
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
    private static final String[][] ROWS_SYM = {
            {"!", "@", "#", "$", "%", "^", "&", "*", "(", ")"},
            {"-", "_", "+", "=", "/", "\\", ":", ";", "\"", "'"},
            {"<", ">", "[", "]", "{", "}", "|", "~", ",", ".", "?"}
    };

    private Prefs prefs;
    private String query = "";
    private int layout = LAYOUT_RU;
    private int lastLetters = LAYOUT_RU;
    private boolean keyboardMode = true;

    private TextView queryView;
    private LinearLayout keyboard;
    private ScrollView resultsScroller;
    private LinearLayout results;
    private View firstKey;
    private View firstResult;
    private Panel panel;
    private View micView;
    private boolean systemIme;
    private SpeechRecognizer recognizer;
    private ImageView wallpaperView;
    private View wallpaperScrim;

    private boolean loaded;
    private final List<AppList.App> apps = new ArrayList<>();
    private final List<Card.Item> media = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        T.init(prefs);
        systemIme = hasSystemIme();
        boolean wallpaperBg = Prefs.SEARCH_BG_WALLPAPER.equals(prefs.searchBackground());

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0xFF0D1015);

        if (wallpaperBg) {
            wallpaperView = new ImageView(this);
            wallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            screen.addView(wallpaperView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            wallpaperScrim = new View(this);
            wallpaperScrim.setBackgroundColor(0xB30E0E10);
            wallpaperScrim.setVisibility(View.GONE);
            screen.addView(wallpaperScrim, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(20), dp(48), dp(20));

        TextView title = new TextView(this);
        title.setText(T.of("Поиск"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(0xFFFFFFFF);
        root.addView(title);

        root.addView(fieldRow());

        resultsScroller = new ScrollView(this);
        resultsScroller.setFocusable(false);
        resultsScroller.setVerticalScrollBarEnabled(false);
        resultsScroller.setFillViewport(true);
        LinearLayout.LayoutParams rslp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        rslp.topMargin = dp(12);
        root.addView(resultsScroller, rslp);

        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        resultsScroller.addView(results, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        if (!systemIme) {
            keyboard = new LinearLayout(this);
            keyboard.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            klp.topMargin = dp(12);
            root.addView(keyboard, klp);
            buildKeyboard();
        }

        screen.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        panel = new Panel(this, screen);
        panel.setListener(new Panel.Listener() {
            @Override public void onPanelVisible(boolean visible) { }
        });
        panel.placeAbove(root);
        boolean showPanel = prefs.showDetailsPanel();
        results.setPadding(0, 0, showPanel ? panel.width(prefs) + dp(28) : 0, 0);

        Ui.rtl(screen);
        setContentView(screen);

        paintWallpaper();
        updateQueryView();
        showKeyboard();
        queryView.post(new Runnable() {
            @Override public void run() { queryView.requestFocus(); }
        });
    }

    private void paintWallpaper() {
        if (wallpaperView == null) return;
        Wallpaper.loadActive(this, new Wallpaper.Callback() {
            @Override public void onReady(android.graphics.Bitmap bmp) {
                if (wallpaperView == null || isFinishing()) return;
                if (bmp == null) {
                    wallpaperView.setImageDrawable(null);
                    if (wallpaperScrim != null) wallpaperScrim.setVisibility(View.GONE);
                    return;
                }
                wallpaperView.setImageBitmap(bmp);
                if (wallpaperScrim != null) {
                    String dim = prefs.backdropDim();
                    int color = Prefs.DIM_LOW.equals(dim) ? 0x730E0E10
                            : Prefs.DIM_HIGH.equals(dim) ? 0xD90E0E10 : 0xB30E0E10;
                    wallpaperScrim.setBackgroundColor(color);
                    wallpaperScrim.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    @Override public void onBackPressed() {
        if (systemIme) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && imm.hideSoftInputFromWindow(queryView.getWindowToken(), 0)) return;
            super.onBackPressed();
            return;
        }
        if (!keyboardMode) {
            showKeyboard();
            return;
        }
        super.onBackPressed();
    }

    // — modes —

    private void showKeyboard() {
        if (systemIme) {
            keyboardMode = true;
            if (panel != null) panel.hide();
            hideIme();
            queryView.requestFocus();
            return;
        }
        keyboardMode = true;
        resultsScroller.setVisibility(View.GONE);
        keyboard.setVisibility(View.VISIBLE);
        if (panel != null) panel.hide();
        if (firstKey != null) firstKey.requestFocus();
    }

    private void showResults() {
        keyboardMode = false;
        if (keyboard != null) keyboard.setVisibility(View.GONE);
        resultsScroller.setVisibility(View.VISIBLE);
        if (systemIme) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(queryView.getWindowToken(), 0);
        }
        final View target = firstResult;
        if (target != null) {
            target.post(new Runnable() {
                @Override public void run() { target.requestFocus(); }
            });
        }
    }

    // — query field + buttons —

    private View fieldRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(12);
        row.setLayoutParams(rlp);

        micView = key("🎤", new Runnable() {
            @Override public void run() { startVoice(); }
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(60), dp(52));
        mlp.rightMargin = dp(8);
        row.addView(micView, mlp);
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            micView.setVisibility(View.GONE);
        }

        View search = key("🔍", new Runnable() {
            @Override public void run() { search(); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(60), dp(52));
        slp.rightMargin = dp(8);
        row.addView(search, slp);

        if (systemIme) {
            EditText edit = new EditText(this);
            edit.setSingleLine(true);
            edit.setInputType(InputType.TYPE_CLASS_TEXT);
            edit.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            edit.setShowSoftInputOnFocus(false);
            edit.setHint(T.of("Введите запрос"));
            edit.setHintTextColor(0xFF9C9CA6);
            edit.setTextColor(0xFFFFFFFF);
            edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            edit.setPadding(dp(20), dp(14), dp(20), dp(14));
            edit.setBackground(face(false));
            edit.setFocusable(true);
            edit.setClickable(true);
            edit.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    v.setBackground(face(focused));
                    if (focused) {
                        if (panel != null) panel.hide();
                        v.postDelayed(new Runnable() {
                            @Override public void run() { hideIme(); }
                        }, 150);
                    }
                }
            });
            edit.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT);
                }
            });
            edit.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                    query = s.toString();
                }
                @Override public void afterTextChanged(Editable s) { }
            });
            edit.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                    if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                        search();
                        return true;
                    }
                    return false;
                }
            });
            queryView = edit;
        } else {
            queryView = new TextView(this);
            queryView.setSingleLine(true);
            queryView.setEllipsize(TextUtils.TruncateAt.END);
            queryView.setFocusable(true);
            queryView.setClickable(true);
            queryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            queryView.setPadding(dp(20), dp(14), dp(20), dp(14));
            queryView.setBackground(face(false));
            queryView.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean focused) {
                    v.setBackground(face(focused));
                    if (focused && panel != null) panel.hide();
                }
            });
            queryView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showKeyboard(); }
            });
        }
        row.addView(queryView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View clear = key("✕", new Runnable() {
            @Override public void run() { clear(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(60), dp(52));
        clp.leftMargin = dp(8);
        row.addView(clear, clp);

        return row;
    }

    private void startVoice() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
            return;
        }
        hideIme();
        try {
            if (recognizer != null) stopVoice();
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) { }
                @Override public void onBeginningOfSpeech() { }
                @Override public void onRmsChanged(float rmsdB) { }
                @Override public void onBufferReceived(byte[] buffer) { }
                @Override public void onEndOfSpeech() { }
                @Override public void onError(int error) {
                    stopVoice();
                }
                @Override public void onResults(Bundle results) {
                    List<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        query = matches.get(0);
                        updateQueryView();
                    }
                    stopVoice();
                    hideIme();
                }
                @Override public void onPartialResults(Bundle partialResults) { }
                @Override public void onEvent(int eventType, Bundle params) { }
            });
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            String lang = T.isRussian() ? "ru-RU" : T.isArabic() ? "ar-SA" : "en-US";
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
            recognizer.startListening(intent);
            Toast.makeText(this, T.of("Слушаю…"), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            stopVoice();
            micView.setVisibility(View.GONE);
        }
    }

    private void hideIme() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(queryView.getWindowToken(), 0);
        } catch (Exception ignored) { }
    }

    private void stopVoice() {
        if (recognizer == null) return;
        SpeechRecognizer r = recognizer;
        recognizer = null;
        try { r.stopListening(); } catch (Exception ignored) { }
        try { r.destroy(); } catch (Exception ignored) { }
    }

    @Override protected void onStop() {
        stopVoice();
        super.onStop();
    }

    @Override protected void onDestroy() {
        stopVoice();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_RECORD_AUDIO && grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            startVoice();
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    // — keyboard —

    private void buildKeyboard() {
        keyboard.removeAllViews();
        firstKey = null;
        keyboard.addView(keyRow(DIGITS));
        for (String[] row : contentRows()) {
            keyboard.addView(keyRow(row));
        }
        keyboard.addView(actionRow());
    }

    private String[][] contentRows() {
        switch (layout) {
            case LAYOUT_EN: return ROWS_EN;
            case LAYOUT_SYM: return ROWS_SYM;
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
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(dp(62), dp(58));
            if (i > 0) klp.leftMargin = dp(6);
            line.addView(k, klp);
        }
        return line;
    }

    private LinearLayout actionRow() {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.CENTER_HORIZONTAL);

        View lang = key(langLabel(), new Runnable() {
            @Override public void run() { toggleLang(); }
        });
        line.addView(lang, new LinearLayout.LayoutParams(dp(92), dp(58)));

        View space = key(T.of("Пробел"), new Runnable() {
            @Override public void run() { append(" "); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(58), 1f);
        slp.leftMargin = dp(8);
        slp.rightMargin = dp(8);
        line.addView(space, slp);

        View backspace = key("⌫", new Runnable() {
            @Override public void run() { backspace(); }
        });
        line.addView(backspace, new LinearLayout.LayoutParams(dp(92), dp(58)));

        View sym = key(symLabel(), new Runnable() {
            @Override public void run() { toggleSym(); }
        });
        LinearLayout.LayoutParams sylp = new LinearLayout.LayoutParams(dp(92), dp(58));
        sylp.leftMargin = dp(5);
        line.addView(sym, sylp);
        return line;
    }

    private View key(String label, final Runnable action) {
        TextView k = new TextView(this);
        k.setText(label);
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        k.setTextColor(0xFFF5F7FA);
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

    private String langLabel() {
        if (layout == LAYOUT_RU) return "EN";
        if (layout == LAYOUT_EN) return "RU";
        return lastLetters == LAYOUT_RU ? "RU" : "EN";
    }

    private String symLabel() {
        if (layout == LAYOUT_SYM) return lastLetters == LAYOUT_RU ? "АБВ" : "ABC";
        return "?!#";
    }

    private void toggleLang() {
        if (layout == LAYOUT_SYM) {
            layout = lastLetters;
        } else {
            layout = layout == LAYOUT_RU ? LAYOUT_EN : LAYOUT_RU;
            lastLetters = layout;
        }
        buildKeyboard();
        if (firstKey != null) firstKey.requestFocus();
    }

    private void toggleSym() {
        if (layout == LAYOUT_SYM) {
            layout = lastLetters;
        } else {
            lastLetters = layout;
            layout = LAYOUT_SYM;
        }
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
        showKeyboard();
    }

    private void search() {
        if (query == null || query.trim().isEmpty()) return;
        ensureLoaded();
        results.removeAllViews();
        firstResult = null;

        String scope = prefs.searchScope();
        boolean wantLocal = !Prefs.SCOPE_GLOBAL.equals(scope);
        boolean wantGlobal = !Prefs.SCOPE_LOCAL.equals(scope);

        if (wantLocal) renderMediaSection();
        if (wantGlobal) {
            tmdbSearch(wantLocal);
            lampaSearch();
        } else {
            renderAppsSection();
            maybeNothingFound();
        }
        showResults();
    }

    /** Live TMDB: titles not in the local shelves. Apps render after it, once the network answers. */
    private void tmdbSearch(final boolean wantLocal) {
        final String q = query.trim();
        final Set<String> local = new HashSet<>();
        for (Card.Item it : media) {
            if (it.title != null) local.add(it.title.toLowerCase(java.util.Locale.ROOT));
        }
        Tmdb.searchList(this, q, new Tmdb.ListCallback() {
            @Override public void onResults(java.util.List<JSONObject> found) {
                if (isFinishing()) return;
                if (!q.equals(query.trim())) return;
                if (found != null && !found.isEmpty()) {
                    java.util.List<Card.Item> items = new java.util.ArrayList<>();
                    for (JSONObject o : found) {
                        String t = Tmdb.localizedTitle(o);
                        if (t == null || local.contains(t.toLowerCase(java.util.Locale.ROOT))) continue;
                        items.add(itemFromTmdb(o));
                    }
                    if (!items.isEmpty()) renderTmdbSection(items);
                }
                if (wantLocal) renderAppsSection();
                maybeNothingFound();
            }
        });
    }

    private void renderMediaSection() {
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        java.util.List<Card.Item> hits = new java.util.ArrayList<>();
        for (Card.Item item : media) {
            String t = item.title == null ? "" : item.title.toLowerCase(java.util.Locale.ROOT);
            String a = item.app == null ? "" : item.app.toLowerCase(java.util.Locale.ROOT);
            if (t.contains(q) || a.contains(q)) hits.add(item);
        }
        if (hits.isEmpty()) return;
        results.addView(sectionHeader(T.of("История и избранное")));
        results.addView(mediaShelf(hits), shelfLp());
    }

    private void renderTmdbSection(java.util.List<Card.Item> items) {
        results.addView(sectionHeader(T.of("Глобальный поиск")));
        results.addView(mediaShelf(items), shelfLp());
    }

    /** Search another app's search provider (LAMPA) and show its hits in their own shelf. */
    private void lampaSearch() {
        final String q = query.trim();
        new Thread(new Runnable() {
            @Override public void run() {
                final java.util.List<Card.Item> items = queryLampa(q);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || !q.equals(query.trim())) return;
                        if (!items.isEmpty()) renderLampaSection(items);
                    }
                });
            }
        }).start();
    }

    private java.util.List<Card.Item> queryLampa(String q) {
        java.util.List<Card.Item> out = new java.util.ArrayList<>();
        Cursor c = null;
        try {
            Uri uri = Uri.parse("content://top.rootu.lampa.atvsearch/search/search_suggest_query/"
                    + Uri.encode(q));
            c = getContentResolver().query(uri, null, null, null, null);
            if (c == null) return out;
            while (c.moveToNext()) {
                String title = c.getString(c.getColumnIndex("suggest_text_1"));
                String id = c.getString(c.getColumnIndex("suggest_intent_data_id"));
                if (title == null || id == null) continue;
                String type = c.getString(c.getColumnIndex("suggest_intent_extra_data"));
                Card.Item item = new Card.Item(title,
                        c.getString(c.getColumnIndex("suggest_result_card_image")),
                        "content://top.rootu.lampa.atvsearch/video/" + id,
                        0, 0, "LAMPA", "tv".equals(type), 0, 0, null, "top.rootu.lampa");
                int year = c.getInt(c.getColumnIndex("suggest_production_year"));
                if (year > 0) item.year = String.valueOf(year);
                item.tmdbRating = c.getDouble(c.getColumnIndex("suggest_rating_score"));
                item.searchExtra = type;
                out.add(item);
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    private void renderLampaSection(java.util.List<Card.Item> items) {
        results.addView(sectionHeader("LAMPA"));
        results.addView(mediaShelf(items), shelfLp());
    }

    /** Open the exact title inside another app via its search-provider deep-link. */
    private void openProvider(Card.Item item) {
        try {
            // LAMPA's provider returns suggest_intent_action=GLOBALSEARCH and the deep-link is
            // content://top.rootu.lampa.atvsearch/video/<id> with EXTRA_DATA_KEY = movie|tv.
            Intent intent = new Intent("GLOBALSEARCH", Uri.parse(item.intentUri));
            intent.setComponent(new android.content.ComponentName(item.pkg, item.pkg + ".MainActivity"));
            if (item.searchExtra != null) {
                intent.putExtra(android.app.SearchManager.EXTRA_DATA_KEY, item.searchExtra);
            }
            startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    private void renderAppsSection() {
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        java.util.List<AppList.App> hits = new java.util.ArrayList<>();
        for (AppList.App app : apps) {
            if (app.label != null && app.label.toLowerCase(java.util.Locale.ROOT).contains(q)) hits.add(app);
        }
        if (hits.isEmpty()) return;
        results.addView(sectionHeader(T.of("Приложения")));
        results.addView(appsShelf(hits), shelfLp());
    }

    private LinearLayout.LayoutParams shelfLp() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private TextView sectionHeader(String label) {
        TextView h = new TextView(this);
        h.setText(label);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        h.setTextColor(0xFFE2E8F0);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setSingleLine(true);
        h.setEllipsize(TextUtils.TruncateAt.END);
        h.setPadding(0, dp(12), 0, dp(8));
        return h;
    }

    private void maybeNothingFound() {
        if (results.getChildCount() == 0) {
            results.addView(hint(T.of("Ничего не найдено")));
        }
    }

    private Card.Item itemFromTmdb(JSONObject o) {
        String title = Tmdb.localizedTitle(o);
        String poster = Tmdb.posterUrl(o);
        boolean series = "tv".equals(o.optString("media_type"));
        Card.Item item = new Card.Item(title, poster, null, 0, 0, null, series, 0, 0, null, null);
        item.year = Tmdb.year(o);
        item.tmdbRating = Tmdb.rating(o);
        item.overview = Tmdb.text(o, "overview");
        item.backdrop = Tmdb.backdropUrl(o);
        return item;
    }

    private void updateQueryView() {
        boolean empty = query == null || query.isEmpty();
        if (systemIme) {
            queryView.setText(empty ? "" : query);
        } else {
            queryView.setText(empty ? T.of("Введите запрос") : query);
            queryView.setTextColor(empty ? 0xFF9C9CA6 : 0xFFFFFFFF);
        }
    }

    /** We keep our own keyboard: the system IME on TV grabs the D-pad and hides the mic. */
    private boolean hasSystemIme() {
        return false;
    }

    // — local search —

    private void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        apps.addAll(AppList.launchers(this));
        Set<String> seen = new HashSet<>();
        for (Card.Item it : loadMedia(WATCH_NEXT)) {
            if (it.title != null && seen.add(it.title.toLowerCase(java.util.Locale.ROOT))) media.add(it);
        }
        for (Card.Item it : loadMedia(PREVIEW)) {
            if (it.title != null && seen.add(it.title.toLowerCase(java.util.Locale.ROOT))) media.add(it);
        }
    }

    private List<Card.Item> loadMedia(String uri) {
        List<Card.Item> out = new ArrayList<>();
        ContentResolver cr = getContentResolver();
        Cursor c = null;
        try {
            c = cr.query(Uri.parse(uri), MEDIA_COLS, null, null, null);
            if (c == null) return out;
            while (c.moveToNext()) {
                String pkg = str(c, "package_name");
                if (pkg != null && NOISE.contains(pkg)) continue;
                ApplicationInfo ai = appInfo(pkg);
                if (pkg != null && !pkg.isEmpty() && ai == null) continue;
                String title = str(c, "title");
                if (title != null && ai != null && ai.packageName != null
                        && ai.packageName.contains("youtube")) {
                    title = title.replaceAll("\\s+@[\\p{L}\\p{N}_.-]+\\s*$", "").trim();
                }
                String intent = str(c, "intent_uri");
                if (title == null && intent == null) continue;
                String art = str(c, "poster_art_uri");
                if (art == null) art = str(c, "thumbnail_uri");
                int type = (int) num(c, "type");
                long duration = num(c, "duration_millis");
                boolean series = type == 1 || type == 2 || type == 4
                        || (duration > 0 && duration < 45L * 60L * 1000L);
                Card.Item item = new Card.Item(title, art, intent,
                        num(c, "last_playback_position_millis"), duration,
                        ai == null ? T.of("Другое") : label(ai), series,
                        (int) num(c, "season_display_number"), (int) num(c, "episode_display_number"),
                        str(c, "episode_title"), pkg);
                out.add(item);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    private Row mediaShelf(List<Card.Item> items) {
        boolean hasPortrait = false;
        for (Card.Item it : items) {
            if (!Youtube.isYoutube(it.pkg)) {
                hasPortrait = true;
                break;
            }
        }
        boolean showPanel = prefs.showDetailsPanel();
        int panelReserve = showPanel ? panel.width(prefs) + dp(28) : 0;
        int margin = dp(14);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int avail = Math.max(dp(260), screenW - dp(48) - dp(48) - panelReserve);
        int count = hasPortrait ? 3 : 2;
        int cardW = Math.max(dp(106), (avail - (count - 1) * margin) / count);

        Row scroll = new Row(this);
        scroll.setStep(cardW + margin);
        scroll.setStrictRightClip(showPanel);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.TOP);
        line.setClipChildren(false);
        line.setClipToPadding(false);
        line.setPadding(0, dp(4), 0, dp(4));

        for (final Card.Item item : items) {
            final Card card = new Card(this, item, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (item.searchExtra != null) openProvider(item);
                    else openDetail(item);
                }
            }, null, prefs, Youtube.isYoutube(item.pkg), cardW, hasPortrait);
            card.setFocusListener(new Card.FocusListener() {
                @Override public void onFocusChange(boolean focused) {
                    if (focused && panel != null) panel.show(item);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    cardW, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = margin;
            card.setLayoutParams(lp);
            line.addView(card);
            if (firstResult == null) firstResult = card;
        }
        scroll.addView(line, new HorizontalScrollView.LayoutParams(
                HorizontalScrollView.LayoutParams.WRAP_CONTENT,
                HorizontalScrollView.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private Row appsShelf(List<AppList.App> items) {
        Row scroll = new Row(this);
        int margin = dp(12);
        int tileW = dp(140);
        scroll.setStep(tileW + margin);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(Gravity.TOP);
        line.setClipChildren(false);
        line.setClipToPadding(false);
        line.setPadding(0, dp(4), 0, dp(4));

        for (final AppList.App app : items) {
            View tile = appTile(app);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    tileW, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = margin;
            tile.setLayoutParams(lp);
            line.addView(tile);
            if (firstResult == null) firstResult = tile;
        }
        scroll.addView(line, new HorizontalScrollView.LayoutParams(
                HorizontalScrollView.LayoutParams.WRAP_CONTENT,
                HorizontalScrollView.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private View appTile(final AppList.App app) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setFocusable(true);
        box.setClickable(true);
        box.setPadding(dp(10), dp(12), dp(10), dp(12));
        box.setBackground(face(false));
        box.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(face(focused));
                if (focused && panel != null) panel.hide();
            }
        });
        box.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openApp(app); }
        });

        Bitmap bmp = toBitmap(app.icon, dp(52));
        if (bmp != null) {
            ImageView icon = new ImageView(this);
            icon.setImageBitmap(bmp);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(52), dp(52));
            ilp.bottomMargin = dp(8);
            box.addView(icon, ilp);
        }
        TextView label = new TextView(this);
        label.setText(app.label);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        label.setTextColor(0xFFDCE2EA);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        box.addView(label, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private TextView hint(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        h.setTextColor(0xFF9C9CA6);
        h.setGravity(Gravity.CENTER);
        h.setPadding(0, dp(24), 0, 0);
        return h;
    }

    private void openApp(AppList.App app) {
        try {
            startActivity(app.launch);
        } catch (Throwable ignored) {
        }
    }

    private void openDetail(Card.Item item) {
        Intent detail = new Intent(this, DetailActivity.class);
        detail.putExtra("title", item.title);
        detail.putExtra("intent", item.intentUri);
        detail.putExtra("app", item.app);
        detail.putExtra("poster", item.poster);
        detail.putExtra("series", item.series);
        detail.putExtra("season", item.season);
        detail.putExtra("episode", item.episode);
        detail.putExtra("episodeTitle", item.episodeTitle);
        detail.putExtra("pkg", item.pkg);
        detail.putExtra("position", item.position);
        detail.putExtra("duration", item.duration);
        detail.putExtra("year", item.year);
        detail.putExtra("overview", item.overview);
        detail.putExtra("rating", item.tmdbRating);
        detail.putExtra("backdrop", item.backdrop);
        if (prefs.clickOpensService()) detail.putExtra("openNow", true);
        startActivity(detail);
    }

    // — helpers —

    private ApplicationInfo appInfo(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        try {
            ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            return ai.enabled ? ai : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String label(ApplicationInfo ai) {
        if (ai == null) return null;
        CharSequence cs = getPackageManager().getApplicationLabel(ai);
        return cs == null ? null : cs.toString();
    }

    private static String str(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 || c.isNull(i) ? null : c.getString(i);
    }

    private static long num(Cursor c, String col) {
        int i = c.getColumnIndex(col);
        return i < 0 || c.isNull(i) ? 0L : c.getLong(i);
    }

    private Bitmap toBitmap(Drawable drawable, int size) {
        if (drawable == null) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private GradientDrawable face(boolean focused) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(14));
        d.setColor(focused ? 0xFF263647 : 0xD91E2630);
        d.setStroke(dp(focused ? 3 : 1), focused ? Ui.accent(prefs) : 0x26FFFFFF);
        return d;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
