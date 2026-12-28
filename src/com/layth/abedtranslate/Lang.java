package com.layth.abedtranslate;

import java.util.Locale;

/** Supported languages. Index 0 is Iraqi Arabic. */
public final class Lang {
    public static final int AR = 0, EN = 1, ES = 2, FR = 3, TR = 4, ZH = 5, JA = 6, KO = 7;
    public static final int COUNT = 8;

    /** Arabic display name. */
    public static final String[] NAME_AR = {
            "العربية العراقية", "الإنكليزية", "الإسبانية", "الفرنسية",
            "التركية", "الصينية", "اليابانية", "الكورية"};
    /** Short label for chips. */
    public static final String[] SHORT = {
            "عراقي", "English", "Español", "Français", "Türkçe", "中文", "日本語", "한국어"};
    /** Code for Google endpoint. */
    public static final String[] CODE = {"ar", "en", "es", "fr", "tr", "zh-CN", "ja", "ko"};
    /** Code for MyMemory endpoint. */
    public static final String[] MM_CODE = {"ar", "en", "es", "fr", "tr", "zh-CN", "ja", "ko"};
    /** Speech-recognition locale tag. */
    public static final String[] SPEECH = {
            "ar-IQ", "en-US", "es-ES", "fr-FR", "tr-TR", "zh-CN", "ja-JP", "ko-KR"};

    private Lang() {}

    public static Locale ttsLocale(int i) {
        switch (i) {
            case AR: return new Locale("ar");
            case EN: return Locale.US;
            case ES: return new Locale("es", "ES");
            case FR: return Locale.FRANCE;
            case TR: return new Locale("tr", "TR");
            case ZH: return Locale.SIMPLIFIED_CHINESE;
            case JA: return Locale.JAPAN;
            case KO: return Locale.KOREA;
            default: return Locale.US;
        }
    }

    public static boolean isRtl(int i) { return i == AR; }
}
