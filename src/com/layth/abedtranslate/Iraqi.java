package com.layth.abedtranslate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Modest Iraqi-dialect -> Modern Standard Arabic whole-word normalization,
 * applied only when the source is Iraqi Arabic, so free translation
 * engines (trained mostly on MSA) keep the meaning. The user's original
 * text is never changed on screen; only the text sent for translation.
 */
public final class Iraqi {
    private static final Map<String, String> MAP = new LinkedHashMap<String, String>();

    static {
        // greetings / common
        put("شلونك", "كيف حالك"); put("شلونكم", "كيف حالكم");
        put("شلوني", "كيف حالي"); put("شخبارك", "ما أخبارك");
        put("هلا", "مرحباً"); put("حبيبي", "عزيزي"); put("حبيبتي", "عزيزتي");
        put("عفية", "أحسنت"); put("فدوة", "أرجوك"); put("خوش", "جيد");
        put("زين", "جيد"); put("مو زين", "ليس جيداً"); put("تمام", "حسناً");
        // question words
        put("شنو", "ماذا"); put("ليش", "لماذا"); put("وين", "أين");
        put("شكد", "كم"); put("شوكت", "متى"); put("منو", "من");
        put("شلون", "كيف"); put("بيش", "بكم");
        // time
        put("هسه", "الآن"); put("باجر", "غداً"); put("البارحة", "أمس");
        put("عكب باجر", "بعد غد"); put("اليوم", "اليوم");
        // verbs / want / need
        put("أريد", "أريد"); put("اريد", "أريد"); put("نريد", "نريد");
        put("تريد", "تريد"); put("أحتاج", "أحتاج"); put("احتاج", "أحتاج");
        put("أروح", "أذهب"); put("اروح", "أذهب"); put("نروح", "نذهب");
        put("أجي", "آتي"); put("اجي", "آتي"); put("أكدر", "أستطيع");
        put("اكدر", "أستطيع"); put("تكدر", "تستطيع"); put("أعرف", "أعرف");
        put("اعرف", "أعرف"); put("أشوف", "أرى"); put("اشوف", "أرى");
        put("أحجي", "أتكلم"); put("احجي", "أتكلم"); put("أكل", "آكل");
        put("أشرب", "أشرب"); put("اشرب", "أشرب"); put("أشتري", "أشتري");
        put("اشتري", "أشتري"); put("أدفع", "أدفع"); put("ادفع", "أدفع");
        put("أنتظر", "أنتظر"); put("انتظر", "أنتظر");
        // negation / existence
        put("ماكو", "لا يوجد"); put("أكو", "يوجد"); put("اكو", "يوجد");
        put("مو", "ليس");
        // quantity / manner
        put("هواية", "كثيراً"); put("هواي", "كثير"); put("شوية", "قليلاً");
        put("هيج", "هكذا"); put("هيجي", "هكذا"); put("كلش", "جداً");
        put("بس", "فقط"); put("هم", "أيضاً");
        // things / travel
        put("فلوس", "نقود"); put("سيارة", "سيارة"); put("تكسي", "سيارة أجرة");
        put("مطار", "مطار"); put("فندق", "فندق"); put("غرفة", "غرفة");
        put("أكل", "طعام"); put("مي", "ماء"); put("چاي", "شاي");
        put("قهوة", "قهوة"); put("حساب", "فاتورة"); put("سعر", "سعر");
        put("غالي", "غالي"); put("رخيص", "رخيص"); put("قريب", "قريب");
        put("بعيد", "بعيد"); put("يمين", "يمين"); put("يسار", "يسار");
        put("كدام", "أمام"); put("ورا", "خلف"); put("يم", "بجانب");
        // people / help
        put("ساعدني", "ساعدني"); put("شرطة", "شرطة"); put("مستشفى", "مستشفى");
        put("طبيب", "طبيب"); put("وجع", "ألم"); put("تعبان", "متعب");
        put("جوعان", "جائع"); put("عطشان", "عطشان");
        put("شكراً", "شكراً"); put("ممنون", "شكراً جزيلاً");
        put("آسف", "آسف"); put("عفواً", "عفواً");
        put("إي", "نعم"); put("اي", "نعم"); put("لا", "لا");
    }

    private static void put(String k, String v) { MAP.put(k, v); }

    private Iraqi() {}

    /** Whole-word replacement; punctuation around words is preserved. */
    public static String normalize(String text) {
        if (text == null || text.isEmpty()) return text;
        // multi-word first
        String out = text;
        for (Map.Entry<String, String> e : MAP.entrySet()) {
            if (e.getKey().contains(" ")) out = replaceWord(out, e.getKey(), e.getValue());
        }
        for (Map.Entry<String, String> e : MAP.entrySet()) {
            if (!e.getKey().contains(" ") && !e.getKey().equals(e.getValue())) {
                out = replaceWord(out, e.getKey(), e.getValue());
            }
        }
        return out;
    }

    private static String replaceWord(String text, String word, String repl) {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            int idx = text.indexOf(word, i);
            if (idx < 0) { sb.append(text.substring(i)); break; }
            boolean leftOk = idx == 0 || !isArabicLetter(text.charAt(idx - 1));
            int end = idx + word.length();
            boolean rightOk = end >= text.length() || !isArabicLetter(text.charAt(end));
            sb.append(text.substring(i, idx));
            if (leftOk && rightOk) {
                sb.append(repl);
            } else {
                sb.append(word);
            }
            i = end;
        }
        return sb.toString();
    }

    private static boolean isArabicLetter(char c) {
        return (c >= '\u0621' && c <= '\u064A') || (c >= '\u066E' && c <= '\u06D3');
    }
}
