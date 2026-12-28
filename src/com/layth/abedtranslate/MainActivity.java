package com.layth.abedtranslate;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** «المترجم العراقي» — voice + text translator for travel. */
public class MainActivity extends Activity {
    private static final int TAB_TEXT = 0, TAB_VOICE = 1, TAB_PHRASES = 2, TAB_PACKS = 3;

    private int src = Lang.AR, dst = Lang.EN, tab = TAB_TEXT;
    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private int requestSeq = 0;

    // text tab
    private LinearLayout srcChips, dstChips, historyBox;
    private EditText input;
    private TextView output, statusLine, charCount;
    private ProgressBar spinner;
    private String lastTranslation = "", lastEngine = "";
    private Runnable pendingAuto;

    // voice tab
    private TextView voiceHeard, voiceResult, voiceStatus;
    private Button micMine, micTheirs;
    private String voiceLastText = "";
    private int voiceLastLang = Lang.EN;

    // phrases tab
    private LinearLayout phraseBox;

    // packs tab
    private TextView packsStatus;
    private TextView voiceModelState;
    private Button voiceModelBtn;
    private volatile boolean downloadingVoiceModel = false;
    private TextView[] packState = new TextView[Lang.COUNT];
    private Button[] packBtn = new Button[Lang.COUNT];
    private volatile boolean downloadingPacks = false;
    private TextView phraseBig, phraseSub;
    private int phraseCat = 0;

    private LinearLayout[] tabPages = new LinearLayout[4];
    private Button[] tabButtons = new Button[4];

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private SpeechRecognizer recognizer;
    private boolean listening = false;
    private int listenLang = Lang.AR;
    private boolean listenForVoiceTab = false;
    private boolean triedArFallback = false;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("abedtranslate", MODE_PRIVATE);
        src = prefs.getInt("src", Lang.AR);
        dst = prefs.getInt("dst", Lang.EN);
        if (src == dst) dst = src == Lang.AR ? Lang.EN : Lang.AR;

        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
        });

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = Ui.column(this);
        root.setBackground(Ui.background());
        root.setPadding(Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 24));
        scroll.addView(root);
        scroll.setBackground(Ui.background());
        setContentView(scroll);

        TextView title = Ui.text(this, "المترجم العراقي", 28, Ui.GOLD, true);
        root.addView(title);
        TextView sub = Ui.text(this, "صوت وكتابة • مجاني وسريع • للسفر", 14, Ui.MUTED, false);
        root.addView(sub);
        root.addView(spacer(12));

        // language pickers (shared by all tabs)
        root.addView(label("من:"));
        srcChips = chipRow(true);
        root.addView(hscroll(srcChips));
        LinearLayout swapRow = Ui.row(this);
        swapRow.setGravity(Gravity.CENTER);
        Button swap = pillButton("⇄ بدّل اللغات", Ui.TEAL, Color.BLACK);
        swap.setOnClickListener(v -> {
            int t = src; src = dst; dst = t;
            saveLangs(); refreshChips(); refreshPhraseList();
            String cur = input.getText().toString();
            if (!lastTranslation.isEmpty()) {
                input.setText(lastTranslation);
                input.setSelection(input.getText().length());
            } else if (!cur.isEmpty()) {
                scheduleTranslate(0);
            }
            updateVoiceLabels();
        });
        swapRow.addView(swap);
        root.addView(swapRow);
        root.addView(label("إلى:"));
        dstChips = chipRow(false);
        root.addView(hscroll(dstChips));
        root.addView(spacer(10));

        // tabs
        LinearLayout tabRow = Ui.row(this);
        String[] names = {"✍️ ترجمة", "🎙️ محادثة", "🧳 عبارات", "📴 أوفلاين"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            tabButtons[i] = pillButton(names[i], Color.argb(40, 255, 255, 255), Color.WHITE);
            tabButtons[i].setOnClickListener(v -> showTab(idx));
            LinearLayout.LayoutParams lp = Ui.lpWeight(1);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            tabRow.addView(tabButtons[i], lp);
        }
        root.addView(tabRow);
        root.addView(spacer(12));

        tabPages[TAB_TEXT] = buildTextTab();
        tabPages[TAB_VOICE] = buildVoiceTab();
        tabPages[TAB_PHRASES] = buildPhrasesTab();
        tabPages[TAB_PACKS] = buildPacksTab();
        for (LinearLayout p : tabPages) root.addView(p);
        showTab(TAB_TEXT);
        refreshChips();
        refreshHistory();
        refreshPhraseList();
        updateVoiceLabels();
        initOfflinePacks();
    }

    // ---------- text tab ----------
    private LinearLayout buildTextTab() {
        LinearLayout page = Ui.column(this);

        LinearLayout inCard = card();
        input = new EditText(this);
        input.setHint("اكتب هنا… أو اضغط الميكروفون واحجي");
        input.setHintTextColor(Ui.MUTED);
        input.setTextColor(Color.WHITE);
        input.setTextSize(20);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                charCount.setText(s.length() + " حرف");
                if (s.length() == 0) {
                    output.setText("");
                    lastTranslation = "";
                    statusLine.setText("");
                } else {
                    scheduleTranslate(600);
                }
            }
        });
        inCard.addView(input);
        LinearLayout inBtns = Ui.row(this);
        Button mic = pillButton("🎙️ احجي", Ui.GOLD, Color.BLACK);
        mic.setOnClickListener(v -> startListening(src, false));
        Button speakIn = pillButton("🔊 اسمع", Color.argb(40, 255, 255, 255), Color.WHITE);
        speakIn.setOnClickListener(v -> speak(input.getText().toString(), src));
        Button clear = pillButton("مسح", Color.argb(40, 255, 255, 255), Color.WHITE);
        clear.setOnClickListener(v -> { input.setText(""); output.setText(""); });
        charCount = Ui.text(this, "0 حرف", 12, Ui.MUTED, false);
        inBtns.addView(mic); inBtns.addView(gap()); inBtns.addView(speakIn);
        inBtns.addView(gap()); inBtns.addView(clear);
        inBtns.addView(charCount, Ui.lpWeight(1));
        inCard.addView(inBtns);
        page.addView(inCard);
        page.addView(spacer(10));

        LinearLayout goRow = Ui.row(this);
        goRow.setGravity(Gravity.CENTER);
        Button go = pillButton("ترجم", Ui.TEAL, Color.BLACK);
        go.setTextSize(18);
        go.setOnClickListener(v -> scheduleTranslate(0));
        spinner = new ProgressBar(this);
        spinner.setVisibility(View.GONE);
        goRow.addView(go); goRow.addView(gap()); goRow.addView(spinner);
        page.addView(goRow);
        page.addView(spacer(10));

        LinearLayout outCard = card();
        output = new TextView(this);
        output.setTextSize(24);
        output.setTextColor(Color.WHITE);
        output.setMinLines(3);
        output.setGravity(Gravity.TOP | Gravity.START);
        output.setTextIsSelectable(true);
        outCard.addView(output);
        LinearLayout outBtns = Ui.row(this);
        Button speakOut = pillButton("🔊 اسمع الترجمة", Ui.GOLD, Color.BLACK);
        speakOut.setOnClickListener(v -> speak(lastTranslation, dst));
        Button copy = pillButton("نسخ", Color.argb(40, 255, 255, 255), Color.WHITE);
        copy.setOnClickListener(v -> copyText(lastTranslation));
        Button share = pillButton("مشاركة", Color.argb(40, 255, 255, 255), Color.WHITE);
        share.setOnClickListener(v -> shareText(lastTranslation));
        Button fav = pillButton("⭐", Color.argb(40, 255, 255, 255), Color.WHITE);
        fav.setOnClickListener(v -> toggleFavorite());
        outBtns.addView(speakOut); outBtns.addView(gap()); outBtns.addView(copy);
        outBtns.addView(gap()); outBtns.addView(share); outBtns.addView(gap());
        outBtns.addView(fav);
        outCard.addView(outBtns);
        statusLine = Ui.text(this, "", 12, Ui.MUTED, false);
        statusLine.setGravity(Gravity.START);
        outCard.addView(statusLine);
        page.addView(outCard);
        page.addView(spacer(14));

        page.addView(label("الأخيرة والمفضلة (اضغط للاستعمال):"));
        historyBox = Ui.column(this);
        page.addView(historyBox);
        return page;
    }

    // ---------- voice conversation tab ----------
    private LinearLayout buildVoiceTab() {
        LinearLayout page = Ui.column(this);
        TextView hint = Ui.text(this,
                "للسفر: اضغط الزر الكبير واحجي، الترجمة تطلع كبيرة وتنطق وحدها.\n"
                        + "والزر الثاني خلي الشخص الثاني يحجي بلغته.",
                15, Ui.MUTED, false);
        page.addView(hint);
        page.addView(spacer(12));

        micMine = bigMicButton();
        micMine.setOnClickListener(v -> startListening(src, true));
        page.addView(micMine);
        page.addView(spacer(10));

        LinearLayout resCard = card();
        voiceHeard = new TextView(this);
        voiceHeard.setTextSize(17);
        voiceHeard.setTextColor(Ui.MUTED);
        voiceHeard.setGravity(Gravity.CENTER);
        resCard.addView(voiceHeard);
        voiceResult = new TextView(this);
        voiceResult.setTextSize(34);
        voiceResult.setTextColor(Color.WHITE);
        voiceResult.setTypeface(Typeface.DEFAULT_BOLD);
        voiceResult.setGravity(Gravity.CENTER);
        voiceResult.setMinLines(2);
        voiceResult.setOnClickListener(v -> speak(voiceLastText, voiceLastLang));
        resCard.addView(voiceResult);
        voiceStatus = Ui.text(this, "", 13, Ui.MUTED, false);
        resCard.addView(voiceStatus);
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER);
        Button again = pillButton("🔊 انطقها مرة ثانية", Ui.GOLD, Color.BLACK);
        again.setOnClickListener(v -> speak(voiceLastText, voiceLastLang));
        Button copy = pillButton("نسخ", Color.argb(40, 255, 255, 255), Color.WHITE);
        copy.setOnClickListener(v -> copyText(voiceLastText));
        row.addView(again); row.addView(gap()); row.addView(copy);
        resCard.addView(row);
        page.addView(resCard);
        page.addView(spacer(12));

        micTheirs = bigMicButton();
        micTheirs.setOnClickListener(v -> startListening(dst, true));
        page.addView(micTheirs);
        return page;
    }

    private Button bigMicButton() {
        Button b = new Button(this);
        b.setTextSize(20);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.BLACK);
        b.setBackground(Ui.pill(this, Ui.GOLD));
        b.setPadding(Ui.dp(this, 16), Ui.dp(this, 22), Ui.dp(this, 16), Ui.dp(this, 22));
        b.setAllCaps(false);
        return b;
    }

    private void updateVoiceLabels() {
        if (micMine != null) {
            micMine.setText("🎙️ أنا أحجي بـ" + Lang.NAME_AR[src]
                    + "\nوترجمها إلى " + Lang.NAME_AR[dst]);
        }
        if (micTheirs != null) {
            micTheirs.setText("🎙️ هو يحجي بـ" + Lang.NAME_AR[dst]
                    + "\nوترجمها إلى " + Lang.NAME_AR[src]);
            micTheirs.setBackground(Ui.pill(this, Ui.TEAL));
        }
    }

    // ---------- phrases tab ----------
    private LinearLayout buildPhrasesTab() {
        LinearLayout page = Ui.column(this);
        TextView hint = Ui.text(this,
                "عبارات سفر جاهزة، تشتغل بدون إنترنت. اضغط العبارة حتى تطلع كبيرة وتنطق.",
                14, Ui.MUTED, false);
        page.addView(hint);
        page.addView(spacer(8));

        LinearLayout big = card();
        phraseBig = new TextView(this);
        phraseBig.setTextSize(32);
        phraseBig.setTextColor(Color.WHITE);
        phraseBig.setTypeface(Typeface.DEFAULT_BOLD);
        phraseBig.setGravity(Gravity.CENTER);
        phraseBig.setMinLines(2);
        big.addView(phraseBig);
        phraseSub = Ui.text(this, "", 16, Ui.MUTED, false);
        big.addView(phraseSub);
        page.addView(big);
        page.addView(spacer(10));

        LinearLayout cats = Ui.row(this);
        for (int i = 0; i < Phrases.CATEGORIES.length; i++) {
            final int idx = i;
            Button b = pillButton(Phrases.CATEGORIES[i],
                    Color.argb(40, 255, 255, 255), Color.WHITE);
            b.setTag("cat" + i);
            b.setOnClickListener(v -> { phraseCat = idx; refreshPhraseList(); });
            LinearLayout.LayoutParams lp = Ui.lp(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            cats.addView(b, lp);
        }
        page.addView(hscroll(cats));
        page.addView(spacer(8));
        phraseBox = Ui.column(this);
        page.addView(phraseBox);
        return page;
    }

    private void refreshPhraseList() {
        if (phraseBox == null) return;
        // recolor category chips
        View parent = (View) phraseBox.getParent();
        if (parent instanceof LinearLayout) {
            LinearLayout page = (LinearLayout) parent;
            for (int i = 0; i < page.getChildCount(); i++) {
                View c = page.getChildAt(i);
                if (c instanceof HorizontalScrollView) {
                    LinearLayout cats = (LinearLayout) ((HorizontalScrollView) c).getChildAt(0);
                    for (int j = 0; j < cats.getChildCount(); j++) {
                        Button b = (Button) cats.getChildAt(j);
                        boolean sel = j == phraseCat;
                        b.setBackground(Ui.pill(this, sel ? Ui.GOLD
                                : Color.argb(40, 255, 255, 255)));
                        b.setTextColor(sel ? Color.BLACK : Color.WHITE);
                    }
                }
            }
        }
        phraseBox.removeAllViews();
        for (int i = 0; i < Phrases.ROWS.length; i++) {
            if (Phrases.CAT[i] != phraseCat) continue;
            final String[] row = Phrases.ROWS[i];
            LinearLayout item = card();
            TextView ar = new TextView(this);
            ar.setText(row[Lang.AR]);
            ar.setTextSize(19);
            ar.setTextColor(Color.WHITE);
            ar.setGravity(Gravity.START);
            item.addView(ar);
            TextView tr = new TextView(this);
            tr.setText(row[dst]);
            tr.setTextSize(17);
            tr.setTextColor(Ui.GOLD_SOFT);
            tr.setGravity(Gravity.START);
            item.addView(tr);
            item.setOnClickListener(v -> {
                phraseBig.setText(row[dst]);
                phraseSub.setText(row[Lang.AR] + "  •  " + Lang.NAME_AR[dst]);
                speak(row[dst], dst);
            });
            LinearLayout.LayoutParams lp = Ui.lp(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, Ui.dp(this, 8));
            phraseBox.addView(item, lp);
        }
    }

    // ---------- translation flow ----------
    private void scheduleTranslate(long delayMs) {
        if (pendingAuto != null) ui.removeCallbacks(pendingAuto);
        pendingAuto = () -> doTranslate(input.getText().toString(), src, dst, false);
        ui.postDelayed(pendingAuto, delayMs);
    }

    private void doTranslate(String text, int from, int to, boolean voiceMode) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return;
        final int seq = ++requestSeq;
        if (voiceMode) {
            voiceStatus.setText("دا أترجم…");
        } else {
            spinner.setVisibility(View.VISIBLE);
            statusLine.setText("دا أترجم…");
        }
        net.execute(() -> {
            try {
                Translator.Result tmp;
                if (Offline.pairReady(from, to)) {
                    try {
                        tmp = new Translator.Result(
                                Offline.translate(trimmed, from, to), "أوفلاين 📴");
                    } catch (Exception offlineErr) {
                        tmp = onlineResult(trimmed, from, to);
                    }
                } else {
                    tmp = onlineResult(trimmed, from, to);
                }
                final Translator.Result r = tmp;
                ui.post(() -> {
                    if (seq != requestSeq) return;
                    if (voiceMode) {
                        voiceResult.setText(r.text);
                        voiceLastText = r.text;
                        voiceLastLang = to;
                        voiceStatus.setText(r.engine + " • اضغط النص حتى ينطق مرة ثانية");
                        speak(r.text, to);
                    } else {
                        spinner.setVisibility(View.GONE);
                        lastTranslation = r.text;
                        lastEngine = r.engine;
                        output.setText(r.text);
                        output.setGravity(Lang.isRtl(to)
                                ? Gravity.TOP | Gravity.END
                                : Gravity.TOP | Gravity.START);
                        statusLine.setText(r.engine);
                    }
                    addHistory(from, to, trimmed, r.text);
                });
            } catch (Exception e) {
                ui.post(() -> {
                    if (seq != requestSeq) return;
                    String msg = Offline.pairReady(from, to)
                            ? "ما كدرت أترجم، جرّب مرة ثانية."
                            : "ما كدرت أترجم. نزّل حزم اللغات من تبويب «أوفلاين» على الواي فاي حتى تترجم بدون نت، أو تأكد من الإنترنت.";
                    if (voiceMode) {
                        voiceStatus.setText(msg);
                    } else {
                        spinner.setVisibility(View.GONE);
                        statusLine.setText(msg);
                    }
                });
            }
        });
    }

    private Translator.Result onlineResult(String text, int from, int to)
            throws Exception {
        Translator.Result r = Translator.translate(text, from, to);
        return new Translator.Result(r.text, "أونلاين 🌐");
    }

    // ---------- offline language packs ----------
    private LinearLayout buildPacksTab() {
        LinearLayout page = Ui.column(this);
        TextView hint = Ui.text(this,
                "حزم اللغات الأوفلاين: كل لغة حوالي ٣٠ ميغا، والثمان لغات حوالي ٢٤٠ ميغا. "
                        + "تنزّل مرة وحدة على الواي فاي، وبعدها الترجمة تشتغل بدون إنترنت نهائياً "
                        + "والنص ما يطلع من تليفونك.",
                15, Ui.MUTED, false);
        page.addView(hint);
        page.addView(spacer(10));
        packsStatus = Ui.text(this, "", 15, Ui.GOLD_SOFT, true);
        page.addView(packsStatus);
        page.addView(spacer(10));
        Button all = pillButton("⬇️ تنزيل الكل (الثمان لغات)", Ui.TEAL, Color.BLACK);
        all.setTextSize(17);
        all.setOnClickListener(v -> downloadAllPacks(true));
        page.addView(all);
        page.addView(spacer(12));

        // Offline voice-recognition model (whisper.cpp)
        LinearLayout vm = card();
        TextView vmTitle = new TextView(this);
        vmTitle.setText("🎙️ مودل التعرف على الصوت (أوفلاين)");
        vmTitle.setTextSize(17);
        vmTitle.setTextColor(Color.WHITE);
        vmTitle.setTypeface(Typeface.DEFAULT_BOLD);
        vmTitle.setGravity(Gravity.START);
        vm.addView(vmTitle);
        TextView vmHint = Ui.text(this,
                "مودل Whisper متعدد اللغات (حوالي ٥٧ ميغا) يشتغل على تليفونك، "
                        + "حتى المحادثة الصوتية تشتغل بدون إنترنت نهائياً، حتى بوضع الطيران. "
                        + "ينزّل مرة وحدة على الواي فاي.",
                13, Ui.MUTED, false);
        vm.addView(vmHint);
        voiceModelState = Ui.text(this, "…", 13, Ui.GOLD_SOFT, false);
        vm.addView(voiceModelState);
        voiceModelBtn = pillButton("تنزيل مودل الصوت", Ui.GOLD, Color.BLACK);
        voiceModelBtn.setOnClickListener(v -> toggleVoiceModel());
        vm.addView(voiceModelBtn);
        LinearLayout.LayoutParams vmLp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        vmLp.setMargins(0, 0, 0, Ui.dp(this, 12));
        page.addView(vm, vmLp);

        // TTS voices guidance
        LinearLayout ttsCard = card();
        TextView ttsTitle = new TextView(this);
        ttsTitle.setText("🔊 أصوات النطق");
        ttsTitle.setTextSize(17);
        ttsTitle.setTextColor(Color.WHITE);
        ttsTitle.setTypeface(Typeface.DEFAULT_BOLD);
        ttsTitle.setGravity(Gravity.START);
        ttsCard.addView(ttsTitle);
        ttsCard.addView(Ui.text(this,
                "النطق يستخدم أصوات التليفون. حتى ينطق أوفلاين بكل اللغات الثمان، "
                        + "نزّل أصواتها مرة وحدة من إعدادات تحويل النص إلى كلام "
                        + "(اختر محرك Google ثم تنزيل الأصوات).",
                13, Ui.MUTED, false));
        Button ttsBtn = pillButton("فتح إعدادات أصوات النطق", Ui.TEAL, Color.BLACK);
        ttsBtn.setOnClickListener(v -> openTtsSettings());
        ttsCard.addView(ttsBtn);
        LinearLayout.LayoutParams ttsLp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        ttsLp.setMargins(0, 0, 0, Ui.dp(this, 12));
        page.addView(ttsCard, ttsLp);
        for (int i = 0; i < Lang.COUNT; i++) {
            final int idx = i;
            LinearLayout item = card();
            LinearLayout row = Ui.row(this);
            TextView name = new TextView(this);
            name.setText(Lang.NAME_AR[i] + "  (" + Lang.SHORT[i] + ")");
            name.setTextSize(17);
            name.setTextColor(Color.WHITE);
            name.setGravity(Gravity.START);
            row.addView(name, Ui.lpWeight(1));
            packBtn[i] = pillButton("تنزيل", Ui.GOLD, Color.BLACK);
            packBtn[i].setOnClickListener(v -> togglePack(idx));
            row.addView(packBtn[i]);
            item.addView(row);
            packState[i] = Ui.text(this, "…", 13, Ui.MUTED, false);
            item.addView(packState[i]);
            LinearLayout.LayoutParams lp = Ui.lp(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, Ui.dp(this, 8));
            page.addView(item, lp);
        }
        return page;
    }

    private void refreshPackStates() {
        int done = Offline.downloadedCount();
        if (packsStatus != null) {
            packsStatus.setText(done == Lang.COUNT
                    ? "✅ كل الحزم جاهزة — الترجمة تشتغل أوفلاين بالكامل"
                    : "الحزم الجاهزة: " + done + " من " + Lang.COUNT);
        }
        refreshVoiceModelState();
        for (int i = 0; i < Lang.COUNT; i++) {
            if (packState[i] == null) continue;
            boolean has = Offline.isDownloaded(i);
            packState[i].setText(has ? "✅ جاهزة أوفلاين" : "مو منزّلة بعد (~٣٠ ميغا)");
            packBtn[i].setText(has ? "حذف" : "تنزيل");
        }
    }

    private boolean onWifi() {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null || cm.getActiveNetwork() == null) return false;
            NetworkCapabilities nc =
                    cm.getNetworkCapabilities(cm.getActiveNetwork());
            return nc != null && (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
        } catch (Exception e) {
            return false;
        }
    }

    private boolean online() {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null || cm.getActiveNetwork() == null) return false;
            NetworkCapabilities nc =
                    cm.getNetworkCapabilities(cm.getActiveNetwork());
            return nc != null
                    && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            return false;
        }
    }

    /** First open: auto-download all 8 packs (missing ones, e.g. Korean after update) (Wi-Fi preferred). */
    private void initOfflinePacks() {
        net.execute(() -> {
            Offline.refreshDownloaded();
            ui.post(this::refreshPackStates);
            if (onWifi() && !WhisperStt.isReady(this)) {
                ui.post(this::downloadVoiceModel);
            }
            if (Offline.downloadedCount() == Lang.COUNT) return;
            if (onWifi()) {
                ui.post(() -> downloadAllPacks(false));
            } else if (online()) {
                ui.post(() -> {
                    if (packsStatus != null) packsStatus.setText(
                            "حتى تشتغل الترجمة أوفلاين، نزّل الحزم من تبويب «أوفلاين» "
                                    + "— يفضل على الواي فاي (حوالي ٢٤٠ ميغا للكل)");
                    toast("نزّل حزم اللغات من تبويب أوفلاين حتى تترجم بدون نت");
                });
            } else {
                ui.post(() -> {
                    if (packsStatus != null) packsStatus.setText(
                            "ماكو إنترنت هسه. من يتوفر واي فاي، افتح تبويب «أوفلاين» "
                                    + "واضغط تنزيل الكل");
                });
            }
        });
    }

    private void downloadAllPacks(boolean userTapped) {
        if (downloadingPacks) return;
        if (!online()) {
            toast("ماكو إنترنت، التنزيل يحتاج اتصال مرة وحدة");
            if (packsStatus != null) packsStatus.setText(
                    "ماكو إنترنت هسه — التنزيل يحتاج اتصال مرة وحدة، يفضل واي فاي");
            return;
        }
        downloadingPacks = true;
        downloadVoiceModel();
        net.execute(() -> {
            Offline.refreshDownloaded();
            int failed = 0;
            for (int i = 0; i < Lang.COUNT; i++) {
                final int idx = i;
                if (Offline.isDownloaded(idx)) {
                    ui.post(this::refreshPackStates);
                    continue;
                }
                ui.post(() -> {
                    if (packState[idx] != null) {
                        packState[idx].setText("⬇️ دا تنزّل… (" + (idx + 1)
                                + " من " + Lang.COUNT + ")");
                    }
                    if (packsStatus != null) packsStatus.setText(
                            "دا أنزّل حزمة " + Lang.NAME_AR[idx] + "… خليك على الواي فاي");
                });
                boolean ok = false;
                for (int attempt = 0; attempt < 2 && !ok; attempt++) {
                    try {
                        Offline.download(idx, false);
                        ok = true;
                    } catch (Exception e) {
                        // retry once (resume/retry on failure)
                    }
                }
                if (!ok) failed++;
                ui.post(this::refreshPackStates);
            }
            downloadingPacks = false;
            final int f = failed;
            ui.post(() -> {
                refreshPackStates();
                if (f == 0) {
                    toast("✅ كل حزم اللغات جاهزة أوفلاين");
                } else if (packsStatus != null) {
                    packsStatus.setText("ما نزلت " + f
                            + " حزمة، تأكد من الواي فاي واضغط تنزيل الكل مرة ثانية");
                }
            });
        });
    }

    private void refreshVoiceModelState() {
        if (voiceModelState == null) return;
        boolean ready = WhisperStt.isReady(this);
        voiceModelState.setText(ready
                ? "✅ جاهز — المحادثة الصوتية تشتغل أوفلاين بالكامل"
                : "مو منزّل بعد (~٥٧ ميغا، مرة وحدة على الواي فاي)");
        if (voiceModelBtn != null) {
            voiceModelBtn.setText(ready ? "حذف مودل الصوت" : "تنزيل مودل الصوت");
        }
    }

    private void toggleVoiceModel() {
        if (downloadingVoiceModel) return;
        if (WhisperStt.isReady(this)) {
            net.execute(() -> {
                WhisperStt.delete(this);
                ui.post(this::refreshVoiceModelState);
            });
            return;
        }
        downloadVoiceModel();
    }

    private void downloadVoiceModel() {
        if (downloadingVoiceModel || WhisperStt.isReady(this)) return;
        if (!online()) {
            toast("ماكو إنترنت، تنزيل مودل الصوت يحتاج اتصال مرة وحدة");
            return;
        }
        downloadingVoiceModel = true;
        if (voiceModelState != null) voiceModelState.setText("⬇️ دا ينزّل مودل الصوت… ٠٪");
        net.execute(() -> {
            try {
                WhisperStt.download(this, pct -> ui.post(() -> {
                    if (voiceModelState != null) {
                        voiceModelState.setText("⬇️ دا ينزّل مودل الصوت… " + pct + "٪");
                    }
                }));
                ui.post(() -> toast("✅ مودل الصوت جاهز أوفلاين"));
            } catch (Exception e) {
                ui.post(() -> toast("ما نزل مودل الصوت، تأكد من الواي فاي وجرّب مرة ثانية"));
            }
            downloadingVoiceModel = false;
            ui.post(this::refreshVoiceModelState);
        });
    }

    private void openTtsSettings() {
        try {
            Intent i = new Intent("com.android.settings.TTS_SETTINGS");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA);
                startActivity(i);
            } catch (Exception e2) {
                toast("افتح الإعدادات ← إمكانية الوصول ← تحويل النص إلى كلام ونزّل الأصوات");
            }
        }
    }

    private void togglePack(int idx) {
        if (downloadingPacks) return;
        if (Offline.isDownloaded(idx)) {
            net.execute(() -> {
                try { Offline.delete(idx); } catch (Exception ignored) {}
                ui.post(this::refreshPackStates);
            });
        } else {
            if (!online()) {
                toast("ماكو إنترنت، التنزيل يحتاج اتصال مرة وحدة");
                return;
            }
            downloadingPacks = true;
            if (packState[idx] != null) packState[idx].setText("⬇️ دا تنزّل…");
            net.execute(() -> {
                try {
                    Offline.download(idx, false);
                } catch (Exception e) {
                    ui.post(() -> toast("ما نزلت الحزمة، تأكد من الواي فاي وجرّب مرة ثانية"));
                }
                downloadingPacks = false;
                ui.post(this::refreshPackStates);
            });
        }
    }

    // ---------- speech recognition ----------
    private void startListening(int langIdx, boolean voiceMode) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
            toast("اسمح بالميكروفون حتى يشتغل الصوت");
            return;
        }
        // Tap again while recording = stop and transcribe.
        if (WhisperStt.isRecording()) {
            WhisperStt.stopRecording();
            if (voiceMode) voiceStatus.setText("⏳ دا أتعرف على كلامك أوفلاين…");
            else statusLine.setText("⏳ دا أتعرف على كلامك أوفلاين…");
            return;
        }
        // Offline-first: whisper.cpp on-device when its model is downloaded.
        if (WhisperStt.isReady(this)) {
            listenLang = langIdx;
            listenForVoiceTab = voiceMode;
            if (voiceMode) voiceStatus.setText("🎙️ دا أسمعك أوفلاين… احجي هسه، واضغط الزر مرة ثانية حتى توقف");
            else statusLine.setText("🎙️ دا أسمعك أوفلاين… احجي هسه، واضغط الميكروفون مرة ثانية حتى توقف");
            WhisperStt.recordAndTranscribe(this, langIdx, new WhisperStt.Listener() {
                public void onText(String heard) {
                    ui.post(() -> {
                        if (listenForVoiceTab) {
                            voiceHeard.setText(heard);
                            int to = (listenLang == src) ? dst : src;
                            doTranslate(heard, listenLang, to, true);
                        } else {
                            input.setText(heard);
                            input.setSelection(heard.length());
                            scheduleTranslate(0);
                        }
                    });
                }
                public void onError(String msg) {
                    ui.post(() -> {
                        if (listenForVoiceTab) voiceStatus.setText(msg);
                        else statusLine.setText(msg);
                    });
                }
            });
            return;
        }
        if (!online()) {
            String msg = "الصوت الأوفلاين يحتاج تنزيل مودل التعرف على الصوت مرة وحدة على الواي فاي من تبويب «أوفلاين»";
            if (voiceMode) voiceStatus.setText(msg);
            else statusLine.setText(msg);
            toast(msg);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("ما أكو خدمة تعرف على الصوت بالتليفون. حدّث تطبيق Google");
            return;
        }
        listenLang = langIdx;
        listenForVoiceTab = voiceMode;
        triedArFallback = false;
        beginListen(Lang.SPEECH[langIdx]);
    }

    private void beginListen(String localeTag) {
        stopRecognizer();
        recognizer = createRecognizer();
        if (recognizer == null) {
            toast("ما كدرت أشغّل الميكروفون");
            return;
        }
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) {
                listening = true;
                if (listenForVoiceTab) voiceStatus.setText("🎙️ دا أسمعك… احجي هسه");
                else statusLine.setText("🎙️ دا أسمعك… احجي هسه");
            }
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float v) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() {}
            public void onError(int error) {
                listening = false;
                if ((error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                        || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
                        && "ar-IQ".equals(localeTag) && !triedArFallback) {
                    triedArFallback = true;
                    beginListen("ar-SA");
                    return;
                }
                String msg;
                switch (error) {
                    case SpeechRecognizer.ERROR_NO_MATCH:
                    case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                        msg = "ما سمعت شي، جرّب مرة ثانية وقرّب التليفون";
                        break;
                    case SpeechRecognizer.ERROR_NETWORK:
                    case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                        msg = "الصوت يحتاج إنترنت أو مودل الأوفلاين من تبويب «أوفلاين»";
                        break;
                    case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                        msg = "اسمح بالميكروفون من الإعدادات";
                        break;
                    default:
                        msg = "صار خطأ بالميكروفون، جرّب مرة ثانية";
                }
                if (listenForVoiceTab) voiceStatus.setText(msg);
                else statusLine.setText(msg);
            }
            public void onResults(Bundle results) {
                listening = false;
                ArrayList<String> list = results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);
                if (list == null || list.isEmpty()) return;
                String heard = list.get(0);
                if (listenForVoiceTab) {
                    voiceHeard.setText(heard);
                    int to = (listenLang == src) ? dst : src;
                    doTranslate(heard, listenLang, to, true);
                } else {
                    input.setText(heard);
                    input.setSelection(heard.length());
                    scheduleTranslate(0);
                }
            }
            public void onPartialResults(Bundle p) {
                ArrayList<String> list = p.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);
                if (list != null && !list.isEmpty() && listenForVoiceTab) {
                    voiceHeard.setText(list.get(0));
                }
            }
            public void onEvent(int t, Bundle p) {}
        });
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            recognizer.startListening(intent);
        } catch (Exception e) {
            toast("ما كدرت أشغّل الميكروفون");
        }
    }

    /** Prefer Google's recognition service (Samsung/Bixby disconnects third parties). */
    private SpeechRecognizer createRecognizer() {
        String[] preferred = {
                "com.google.android.googlequicksearchbox",
                "com.google.android.tts",
                "com.google.android.as"};
        try {
            List<ResolveInfo> services = getPackageManager().queryIntentServices(
                    new Intent(RecognitionService.SERVICE_INTERFACE), 0);
            if (services != null) {
                for (String pkg : preferred) {
                    for (ResolveInfo info : services) {
                        if (info.serviceInfo != null
                                && pkg.equals(info.serviceInfo.packageName)) {
                            try {
                                SpeechRecognizer r = SpeechRecognizer
                                        .createSpeechRecognizer(this, new ComponentName(
                                                pkg, info.serviceInfo.name));
                                if (r != null) return r;
                            } catch (Exception ignored) {}
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        try {
            return SpeechRecognizer.createSpeechRecognizer(this);
        } catch (Exception e) {
            return null;
        }
    }

    private void stopRecognizer() {
        if (recognizer != null) {
            try { recognizer.cancel(); } catch (Exception ignored) {}
            try { recognizer.destroy(); } catch (Exception ignored) {}
            recognizer = null;
        }
        listening = false;
    }

    // ---------- TTS ----------
    private void speak(String text, int langIdx) {
        if (text == null || text.trim().isEmpty()) return;
        if (!ttsReady || tts == null) {
            toast("النطق بعده ما جاهز، جرّب بعد ثواني");
            return;
        }
        int res = tts.setLanguage(Lang.ttsLocale(langIdx));
        if (res == TextToSpeech.LANG_MISSING_DATA
                || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            toast("صوت " + Lang.NAME_AR[langIdx]
                    + " مو مثبّت بالتليفون. ثبّته من إعدادات تحويل النص إلى كلام");
            return;
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "abedtranslate");
    }

    // ---------- history / favorites ----------
    private JSONArray loadList(String key) {
        try {
            return new JSONArray(prefs.getString(key, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void addHistory(int from, int to, String orig, String trans) {
        try {
            JSONArray arr = loadList("history");
            JSONArray out = new JSONArray();
            JSONObject item = new JSONObject();
            item.put("f", from); item.put("t", to);
            item.put("o", orig); item.put("x", trans);
            out.put(item);
            for (int i = 0; i < arr.length() && out.length() < 30; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !(o.optString("o").equals(orig)
                        && o.optInt("f") == from && o.optInt("t") == to)) {
                    out.put(o);
                }
            }
            prefs.edit().putString("history", out.toString()).apply();
            refreshHistory();
        } catch (Exception ignored) {}
    }

    private void toggleFavorite() {
        String orig = input.getText().toString().trim();
        if (orig.isEmpty() || lastTranslation.isEmpty()) {
            toast("ترجم شي أول حتى تضيفه للمفضلة");
            return;
        }
        try {
            JSONArray favs = loadList("favorites");
            JSONArray out = new JSONArray();
            boolean removed = false;
            for (int i = 0; i < favs.length(); i++) {
                JSONObject o = favs.optJSONObject(i);
                if (o != null && o.optString("o").equals(orig)
                        && o.optInt("f") == src && o.optInt("t") == dst) {
                    removed = true;
                } else if (o != null) {
                    out.put(o);
                }
            }
            if (!removed) {
                JSONObject item = new JSONObject();
                item.put("f", src); item.put("t", dst);
                item.put("o", orig); item.put("x", lastTranslation);
                JSONArray withNew = new JSONArray();
                withNew.put(item);
                for (int i = 0; i < out.length() && withNew.length() < 30; i++) {
                    withNew.put(out.get(i));
                }
                out = withNew;
                toast("انضافت للمفضلة ⭐");
            } else {
                toast("انشالت من المفضلة");
            }
            prefs.edit().putString("favorites", out.toString()).apply();
            refreshHistory();
        } catch (Exception ignored) {}
    }

    private void refreshHistory() {
        if (historyBox == null) return;
        historyBox.removeAllViews();
        addHistoryItems(loadList("favorites"), true);
        addHistoryItems(loadList("history"), false);
        if (historyBox.getChildCount() == 0) {
            historyBox.addView(Ui.text(this, "بعد ماكو ترجمات سابقة", 13, Ui.MUTED, false));
        }
    }

    private void addHistoryItems(JSONArray arr, boolean fav) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final int f = o.optInt("f"), t = o.optInt("t");
            final String orig = o.optString("o"), trans = o.optString("x");
            LinearLayout item = card();
            TextView a = new TextView(this);
            a.setText((fav ? "⭐ " : "") + Lang.SHORT[f] + " ← " + Lang.SHORT[t]
                    + "   " + orig);
            a.setTextSize(15);
            a.setTextColor(Color.WHITE);
            a.setGravity(Gravity.START);
            item.addView(a);
            TextView b = new TextView(this);
            b.setText(trans);
            b.setTextSize(15);
            b.setTextColor(Ui.GOLD_SOFT);
            b.setGravity(Gravity.START);
            item.addView(b);
            item.setOnClickListener(v -> {
                src = f; dst = t; saveLangs(); refreshChips();
                refreshPhraseList(); updateVoiceLabels();
                input.setText(orig);
                input.setSelection(orig.length());
                output.setText(trans);
                lastTranslation = trans;
            });
            LinearLayout.LayoutParams lp = Ui.lp(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, Ui.dp(this, 8));
            historyBox.addView(item, lp);
        }
    }

    // ---------- small UI helpers ----------
    private void showTab(int idx) {
        tab = idx;
        for (int i = 0; i < 4; i++) {
            tabPages[i].setVisibility(i == idx ? View.VISIBLE : View.GONE);
            tabButtons[i].setBackground(Ui.pill(this,
                    i == idx ? Ui.GOLD : Color.argb(40, 255, 255, 255)));
            tabButtons[i].setTextColor(i == idx ? Color.BLACK : Color.WHITE);
        }
    }

    private LinearLayout chipRow(boolean isSrc) {
        LinearLayout row = Ui.row(this);
        for (int i = 0; i < Lang.COUNT; i++) {
            final int idx = i;
            Button b = pillButton(Lang.SHORT[i],
                    Color.argb(40, 255, 255, 255), Color.WHITE);
            b.setTag((isSrc ? "s" : "d") + i);
            b.setOnClickListener(v -> {
                if (isSrc) {
                    if (idx == dst) dst = src;
                    src = idx;
                } else {
                    if (idx == src) src = dst;
                    dst = idx;
                }
                saveLangs(); refreshChips(); refreshPhraseList();
                updateVoiceLabels();
                if (!input.getText().toString().trim().isEmpty()) scheduleTranslate(0);
            });
            LinearLayout.LayoutParams lp = Ui.lp(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 2), Ui.dp(this, 3), Ui.dp(this, 2));
            row.addView(b, lp);
        }
        return row;
    }

    private void refreshChips() {
        colorChips(srcChips, src);
        colorChips(dstChips, dst);
    }

    private void colorChips(LinearLayout row, int selected) {
        if (row == null) return;
        for (int i = 0; i < row.getChildCount(); i++) {
            Button b = (Button) row.getChildAt(i);
            boolean sel = i == selected;
            b.setBackground(Ui.pill(this, sel ? Ui.GOLD
                    : Color.argb(40, 255, 255, 255)));
            b.setTextColor(sel ? Color.BLACK : Color.WHITE);
            b.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private HorizontalScrollView hscroll(View child) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(child);
        return h;
    }

    private LinearLayout card() {
        LinearLayout c = Ui.column(this);
        c.setBackground(Ui.glass(this, 26));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        return c;
    }

    private Button pillButton(String text, int bg, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setBackground(Ui.pill(this, bg));
        b.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        b.setAllCaps(false);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }

    private TextView label(String s) {
        TextView t = Ui.text(this, s, 14, Ui.MUTED, true);
        t.setGravity(Gravity.START);
        return t;
    }

    private View spacer(int dp) {
        View v = new View(this);
        v.setLayoutParams(Ui.lp(1, Ui.dp(this, dp)));
        return v;
    }

    private View gap() {
        View v = new View(this);
        v.setLayoutParams(Ui.lp(Ui.dp(this, 8), 1));
        return v;
    }

    private void saveLangs() {
        prefs.edit().putInt("src", src).putInt("dst", dst).apply();
    }

    private void copyText(String text) {
        if (text == null || text.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("translation", text));
            toast("اننسخت ✓");
        }
    }

    private void shareText(String text) {
        if (text == null || text.isEmpty()) return;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(i, "مشاركة الترجمة"));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        stopRecognizer();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        net.shutdownNow();
        super.onDestroy();
    }
}
