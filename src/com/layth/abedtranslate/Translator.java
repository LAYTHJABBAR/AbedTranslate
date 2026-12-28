package com.layth.abedtranslate;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Free translation, no API key. Engine chain:
 * 1) Google Translate unofficial gtx endpoint
 * 2) Google clients5 endpoint
 * 3) MyMemory free endpoint
 * Long text is chunked on sentence/space boundaries.
 */
public final class Translator {

    public static final class Result {
        public final String text;
        public final String engine; // "Google" or "MyMemory"
        Result(String text, String engine) { this.text = text; this.engine = engine; }
    }

    private Translator() {}

    public static Result translate(String text, int src, int dst) throws Exception {
        String prepared = (src == Lang.AR) ? Iraqi.normalize(text) : text;
        Exception last = null;
        try {
            return new Result(chunked(prepared, src, dst, 0), "Google");
        } catch (Exception e) { last = e; }
        try {
            return new Result(chunked(prepared, src, dst, 1), "Google");
        } catch (Exception e) { last = e; }
        try {
            return new Result(chunked(prepared, src, dst, 2), "MyMemory");
        } catch (Exception e) { last = e; }
        throw last != null ? last : new Exception("translation failed");
    }

    private static String chunked(String text, int src, int dst, int engine) throws Exception {
        final int MAX = engine == 2 ? 450 : 1200;
        if (text.length() <= MAX) return one(text, src, dst, engine);
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            int end = Math.min(text.length(), i + MAX);
            if (end < text.length()) {
                int cut = Math.max(text.lastIndexOf(". ", end),
                        Math.max(text.lastIndexOf("؟", end),
                        Math.max(text.lastIndexOf("\n", end),
                                 text.lastIndexOf(' ', end))));
                if (cut > i + MAX / 3) end = cut + 1;
            }
            String piece = text.substring(i, end).trim();
            if (!piece.isEmpty()) {
                if (out.length() > 0) out.append(' ');
                out.append(one(piece, src, dst, engine));
            }
            i = end;
        }
        return out.toString();
    }

    private static String one(String text, int src, int dst, int engine) throws Exception {
        String q = URLEncoder.encode(text, "UTF-8");
        if (engine == 0) {
            String url = "https://translate.googleapis.com/translate_a/single"
                    + "?client=gtx&sl=" + Lang.CODE[src] + "&tl=" + Lang.CODE[dst]
                    + "&dt=t&q=" + q;
            JSONArray root = new JSONArray(get(url));
            JSONArray segs = root.getJSONArray(0);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < segs.length(); i++) {
                JSONArray seg = segs.optJSONArray(i);
                if (seg != null && !seg.isNull(0)) sb.append(seg.getString(0));
            }
            if (sb.length() == 0) throw new Exception("empty result");
            return sb.toString();
        } else if (engine == 1) {
            String url = "https://clients5.google.com/translate_a/t"
                    + "?client=dict-chrome-ex&sl=" + Lang.CODE[src]
                    + "&tl=" + Lang.CODE[dst] + "&q=" + q;
            String body = get(url).trim();
            // Response is a JSON array like [["translated","detected",...]]
            JSONArray root = new JSONArray(body);
            Object first = root.opt(0);
            if (first instanceof JSONArray) {
                String t = ((JSONArray) first).optString(0, "");
                if (!t.isEmpty()) return t;
            } else if (first instanceof String && !((String) first).isEmpty()) {
                return (String) first;
            }
            throw new Exception("empty result");
        } else {
            String pair = Lang.MM_CODE[src] + "|" + Lang.MM_CODE[dst];
            String url = "https://api.mymemory.translated.net/get?q=" + q
                    + "&langpair=" + URLEncoder.encode(pair, "UTF-8");
            JSONObject root = new JSONObject(get(url));
            JSONObject data = root.optJSONObject("responseData");
            String t = data != null ? data.optString("translatedText", "") : "";
            if (t.isEmpty() || t.toUpperCase().contains("QUERY LENGTH LIMIT")
                    || t.toUpperCase().contains("INVALID")) {
                throw new Exception("MyMemory: " + t);
            }
            return t;
        }
    }

    private static String get(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
        conn.setRequestProperty("Accept", "application/json, text/plain, */*");
        int code = conn.getResponseCode();
        InputStream in = code >= 200 && code < 300
                ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            char[] buf = new char[4096];
            int n;
            while ((n = br.read(buf)) > 0) sb.append(buf, 0, n);
            br.close();
        }
        conn.disconnect();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        return sb.toString();
    }
}
