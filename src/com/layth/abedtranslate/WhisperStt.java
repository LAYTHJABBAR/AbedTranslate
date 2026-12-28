package com.layth.abedtranslate;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * Fully offline speech recognition: whisper.cpp (multilingual base model,
 * q5_1 quantized, ~57MB) running on the phone. The model downloads once
 * on Wi-Fi (like the ML Kit translation packs), then voice input works
 * with no internet at all, e.g. airplane mode.
 */
public final class WhisperStt {
    public static final String MODEL_NAME = "ggml-base-q5_1.bin";
    public static final long MODEL_SIZE = 59707625L;
    public static final String MODEL_SHA256 =
            "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898";
    public static final String MODEL_URL =
            "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/" + MODEL_NAME;

    /** Whisper language code per Lang index. */
    public static final String[] WHISPER_LANG =
            {"ar", "en", "es", "fr", "tr", "zh", "ja", "ko"};

    private static boolean libLoaded = false;
    private static long ctxHandle = 0;

    private WhisperStt() {}

    public interface Progress {
        void onProgress(int percent);
    }

    public interface Listener {
        /** Recording finished and transcribed (may be empty if nothing heard). */
        void onText(String text);
        /** Arabic user-facing error. */
        void onError(String arabicMessage);
    }

    public static File modelFile(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "whisper");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, MODEL_NAME);
    }

    public static boolean isReady(Context ctx) {
        File f = modelFile(ctx);
        return f.exists() && f.length() == MODEL_SIZE;
    }

    /** Blocking download with SHA-256 verification. Call off the UI thread. */
    public static void download(Context ctx, Progress progress) throws Exception {
        File target = modelFile(ctx);
        if (isReady(ctx)) return;
        File tmp = new File(target.getParentFile(), MODEL_NAME + ".part");
        HttpURLConnection conn = (HttpURLConnection) new URL(MODEL_URL).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setInstanceFollowRedirects(true);
        conn.connect();
        if (conn.getResponseCode() != 200) {
            throw new Exception("HTTP " + conn.getResponseCode());
        }
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        long done = 0;
        int lastPct = -1;
        try (InputStream in = new BufferedInputStream(conn.getInputStream());
             FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r);
                sha.update(buf, 0, r);
                done += r;
                int pct = (int) (done * 100 / MODEL_SIZE);
                if (progress != null && pct != lastPct) {
                    lastPct = pct;
                    progress.onProgress(pct);
                }
            }
        } finally {
            conn.disconnect();
        }
        String hex = toHex(sha.digest());
        if (done != MODEL_SIZE || !MODEL_SHA256.equals(hex)) {
            tmp.delete();
            throw new Exception("model checksum mismatch");
        }
        if (target.exists()) target.delete();
        if (!tmp.renameTo(target)) throw new Exception("cannot save model");
    }

    public static void delete(Context ctx) {
        synchronized (WhisperStt.class) {
            if (ctxHandle != 0) {
                nativeFree(ctxHandle);
                ctxHandle = 0;
            }
        }
        File f = modelFile(ctx);
        if (f.exists()) f.delete();
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static synchronized boolean ensureLoaded(Context ctx) {
        if (ctxHandle != 0) return true;
        if (!isReady(ctx)) return false;
        try {
            if (!libLoaded) {
                System.loadLibrary("whisper_jni");
                libLoaded = true;
            }
            ctxHandle = nativeLoad(modelFile(ctx).getAbsolutePath());
            return ctxHandle != 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Blocking transcription of 16kHz mono float PCM. Call off the UI thread. */
    public static String transcribe(Context ctx, float[] pcm16k, int langIdx)
            throws Exception {
        if (!ensureLoaded(ctx)) throw new Exception("whisper model not ready");
        String prompt = langIdx == Lang.AR ? "كلام باللهجة العراقية." : null;
        synchronized (WhisperStt.class) {
            String text = nativeTranscribe(ctxHandle, pcm16k,
                    WHISPER_LANG[langIdx], prompt);
            return text == null ? "" : text.trim();
        }
    }

    // ---------- recording with silence endpointing ----------
    private static volatile boolean recording = false;
    private static volatile boolean stopRequested = false;

    public static boolean isRecording() {
        return recording;
    }

    /** Ask the current recording to finish now (tap-to-stop). */
    public static void stopRecording() {
        stopRequested = true;
    }

    /**
     * Records from the mic (16kHz PCM), auto-stops after ~1.2s of silence
     * following speech (or tap-to-stop, or 30s max), then transcribes
     * offline. Callbacks fire on the recording thread; post to UI yourself.
     */
    public static void recordAndTranscribe(final Context ctx, final int langIdx,
                                           final Listener listener) {
        if (recording) return;
        recording = true;
        stopRequested = false;
        new Thread(() -> {
            AudioRecord rec = null;
            try {
                int rate = 16000;
                int minBuf = AudioRecord.getMinBufferSize(rate,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        rate, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, Math.max(minBuf, rate * 2));
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                    listener.onError("ما كدرت أشغّل الميكروفون");
                    return;
                }
                List<Short> samples = new ArrayList<>();
                short[] buf = new short[1600]; // 100ms
                rec.startRecording();
                long start = System.currentTimeMillis();
                long lastSpeech = start;
                boolean heardSpeech = false;
                while (!stopRequested) {
                    int r = rec.read(buf, 0, buf.length);
                    if (r <= 0) continue;
                    double sum = 0;
                    for (int i = 0; i < r; i++) {
                        samples.add(buf[i]);
                        sum += (double) buf[i] * buf[i];
                    }
                    double rms = Math.sqrt(sum / r);
                    long now = System.currentTimeMillis();
                    if (rms > 500) { // speech energy threshold
                        heardSpeech = true;
                        lastSpeech = now;
                    }
                    if (heardSpeech && now - lastSpeech > 1200
                            && samples.size() > rate / 2) break;
                    if (!heardSpeech && now - start > 8000) break;
                    if (now - start > 30000) break;
                }
                rec.stop();
                if (!heardSpeech || samples.size() < rate / 4) {
                    listener.onError("ما سمعت شي، جرّب مرة ثانية وقرّب التليفون");
                    return;
                }
                int n = Math.max(samples.size(), rate); // pad to >=1s
                float[] pcm = new float[n];
                for (int i = 0; i < samples.size(); i++) {
                    pcm[i] = samples.get(i) / 32768.0f;
                }
                String text = transcribe(ctx, pcm, langIdx);
                // Strip common whisper silence hallucinations.
                if (text.equals("شكرا لكم") || text.equals("شكراً لكم")
                        || text.equalsIgnoreCase("thank you")
                        || text.equalsIgnoreCase("thanks for watching")) {
                    text = "";
                }
                if (text.isEmpty()) {
                    listener.onError("ما فهمت الكلام، جرّب مرة ثانية واحجي بوضوح");
                } else {
                    listener.onText(text);
                }
            } catch (Exception e) {
                listener.onError("صار خطأ بالتعرف على الصوت أوفلاين، جرّب مرة ثانية");
            } finally {
                recording = false;
                if (rec != null) {
                    try { rec.release(); } catch (Exception ignored) {}
                }
            }
        }, "whisper-record").start();
    }

    private static native long nativeLoad(String path);
    private static native String nativeTranscribe(long handle, float[] samples,
                                                  String lang, String prompt);
    private static native void nativeFree(long handle);
}
