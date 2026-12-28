package com.layth.abedtranslate;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.TranslateRemoteModel;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * On-device translation with Google ML Kit Translate (specialized NMT
 * models, ~30MB per language). Works fully offline once the language
 * packs are downloaded. All methods block; call from a background thread.
 */
public final class Offline {

    /** ML Kit language codes, same order as Lang indexes. */
    public static final String[] ML_CODE = {
            TranslateLanguage.ARABIC,
            TranslateLanguage.ENGLISH,
            TranslateLanguage.SPANISH,
            TranslateLanguage.FRENCH,
            TranslateLanguage.TURKISH,
            TranslateLanguage.CHINESE,
            TranslateLanguage.JAPANESE,
            TranslateLanguage.KOREAN};

    private static final Map<String, com.google.mlkit.nl.translate.Translator> CACHE =
            new HashMap<>();
    private static volatile Set<String> downloaded = null;

    private Offline() {}

    /** Refresh the set of downloaded language codes. Blocking. */
    public static synchronized Set<String> refreshDownloaded() {
        try {
            Set<TranslateRemoteModel> models = Tasks.await(
                    RemoteModelManager.getInstance()
                            .getDownloadedModels(TranslateRemoteModel.class),
                    30, TimeUnit.SECONDS);
            Set<String> codes = new HashSet<>();
            for (TranslateRemoteModel m : models) codes.add(m.getLanguage());
            downloaded = codes;
        } catch (Exception e) {
            if (downloaded == null) downloaded = new HashSet<>();
        }
        return downloaded;
    }

    public static boolean isDownloaded(int langIdx) {
        Set<String> d = downloaded;
        return d != null && d.contains(ML_CODE[langIdx]);
    }

    public static boolean pairReady(int src, int dst) {
        return isDownloaded(src) && isDownloaded(dst);
    }

    public static int downloadedCount() {
        Set<String> d = downloaded;
        if (d == null) return 0;
        int n = 0;
        for (String c : ML_CODE) if (d.contains(c)) n++;
        return n;
    }

    /** Download one language pack. Blocking; throws on failure. */
    public static void download(int langIdx, boolean wifiOnly) throws Exception {
        TranslateRemoteModel model =
                new TranslateRemoteModel.Builder(ML_CODE[langIdx]).build();
        DownloadConditions.Builder b = new DownloadConditions.Builder();
        if (wifiOnly) b.requireWifi();
        Tasks.await(RemoteModelManager.getInstance().download(model, b.build()),
                10, TimeUnit.MINUTES);
        refreshDownloaded();
    }

    /** Delete one language pack. Blocking. */
    public static void delete(int langIdx) throws Exception {
        TranslateRemoteModel model =
                new TranslateRemoteModel.Builder(ML_CODE[langIdx]).build();
        Tasks.await(RemoteModelManager.getInstance().deleteDownloadedModel(model),
                60, TimeUnit.SECONDS);
        refreshDownloaded();
    }

    /** Translate on-device. Blocking; Iraqi glossary applied for Arabic source. */
    public static String translate(String text, int src, int dst) throws Exception {
        String prepared = (src == Lang.AR) ? Iraqi.normalize(text) : text;
        com.google.mlkit.nl.translate.Translator t = client(src, dst);
        String out = Tasks.await(t.translate(prepared), 60, TimeUnit.SECONDS);
        if (out == null || out.trim().isEmpty()) {
            throw new Exception("empty offline result");
        }
        return out;
    }

    private static synchronized com.google.mlkit.nl.translate.Translator client(
            int src, int dst) {
        String key = ML_CODE[src] + ">" + ML_CODE[dst];
        com.google.mlkit.nl.translate.Translator t = CACHE.get(key);
        if (t == null) {
            TranslatorOptions options = new TranslatorOptions.Builder()
                    .setSourceLanguage(ML_CODE[src])
                    .setTargetLanguage(ML_CODE[dst])
                    .build();
            t = Translation.getClient(options);
            CACHE.put(key, t);
        }
        return t;
    }
}
