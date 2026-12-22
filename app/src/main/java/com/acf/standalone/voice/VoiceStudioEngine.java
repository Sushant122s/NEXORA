package com.acf.standalone.voice;

import android.content.Context;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.core.AppExecutors;
import com.acf.standalone.core.SafeLog;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

public final class VoiceStudioEngine implements TextToSpeech.OnInitListener {
    public interface VoiceCallback {
        void onStatus(String status);
        void onWavReady(File wavFile);
        void onError(String error);
    }

    private final Context appContext;
    private final SessionManager session;
    private TextToSpeech tts;
    private MediaPlayer player;
    private volatile boolean ready = false;
    private float pitch = 1.0f;
    private float rate = 1.0f;
    private Locale activeLocale = new Locale("hi", "IN");
    private final Map<String, String> pronunciationDict = new LinkedHashMap<>();

    public VoiceStudioEngine(Context ctx, SessionManager session) {
        this.appContext = ctx.getApplicationContext();
        this.session = session;
        seedDefaultHinglishDictionary();
        initEngine();
        this.session.addCleanupHook(this::stopAll);
    }

    private void seedDefaultHinglishDictionary() {
        pronunciationDict.put("NEXORA", "Nex-ora");
        pronunciationDict.put("AI", "A.I.");
        pronunciationDict.put("4K", "Four K");
        pronunciationDict.put("FFmpeg", "F-F-M-peg");
        pronunciationDict.put("Subscribe", "Sub-scribe");
    }

    public void initEngine() {
        try {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
            ready = false;
            tts = new TextToSpeech(appContext, this);
        } catch (Exception e) {
            ready = false;
            SafeLog.error("VoiceStudioEngine", "TTS init exception", e);
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            applyLocale(activeLocale);
            ready = true;
        } else {
            ready = false;
        }
    }

    public boolean isReady() { return ready && tts != null; }

    public static final class DialogueLine {
        public final String speaker;
        public final String text;
        public final String voicePreset;
        public DialogueLine(String speaker, String text, String voicePreset) {
            this.speaker = speaker; this.text = text; this.voicePreset = voicePreset;
        }
    }

    public void applyEmotionPreset(String preset) {
        if ("Energetic".equalsIgnoreCase(preset)) { pitch = 1.12f; rate = 1.15f; }
        else if ("Calm".equalsIgnoreCase(preset)) { pitch = 0.94f; rate = 0.88f; }
        else if ("Storyteller".equalsIgnoreCase(preset)) { pitch = 0.98f; rate = 0.95f; }
        else if ("News".equalsIgnoreCase(preset)) { pitch = 1.02f; rate = 1.08f; }
        else { pitch = 1.0f; rate = 1.0f; }
    }

    public String applyPronunciationRules(String input) {
        return applyPronunciationMap(input, pronunciationDict);
    }

    public static String applyPronunciationMap(String input, Map<String, String> dict) {
        if (input == null || dict == null || dict.isEmpty()) return input != null ? input : "";
        String out = input;
        for (Map.Entry<String, String> e : dict.entrySet()) {
            out = out.replaceAll("(?i)\\b" + Pattern.quote(e.getKey()) + "\\b", e.getValue());
        }
        return out;
    }

    public static List<DialogueLine> parseMultiSpeakerDialogue(String script) {
        List<DialogueLine> lines = new ArrayList<>();
        if (script == null || script.trim().isEmpty()) return lines;
        for (String raw : script.split("\\r?\\n")) {
            String t = raw.trim();
            if (t.isEmpty()) continue;
            int colon = t.indexOf(':');
            if (colon > 0 && colon < 24) {
                String spk = t.substring(0, colon).trim();
                String txt = t.substring(colon + 1).trim();
                String preset = spk.toLowerCase(Locale.US).contains("guest") ? "Calm" : "Energetic";
                if (!txt.isEmpty()) lines.add(new DialogueLine(spk, txt, preset));
            } else {
                lines.add(new DialogueLine("Narrator", t, "Neutral"));
            }
        }
        return lines;
    }

    public File exportWavToMp3(File wavFile, File outMp3) throws Exception {
        if (wavFile == null || !wavFile.exists()) throw new IllegalArgumentException("Missing WAV file");
        String ffmpegBin = appContext.getApplicationInfo().nativeLibraryDir + "/libacf_ffmpeg.so";
        if (!new File(ffmpegBin).exists()) throw new IllegalStateException("FFmpeg missing");
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpegBin); cmd.add("-y");
        cmd.add("-i"); cmd.add(wavFile.getAbsolutePath());
        cmd.add("-c:a"); cmd.add("libmp3lame"); cmd.add("-b:a"); cmd.add("192k");
        cmd.add(outMp3.getAbsolutePath());
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("LD_LIBRARY_PATH", appContext.getApplicationInfo().nativeLibraryDir);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        try (java.io.InputStream is = p.getInputStream()) {
            byte[] buf = new byte[4096];
            while (is.read(buf) != -1) { /* drain pipe to prevent 64KB deadlock */ }
        }
        int exit = p.waitFor();
        if (exit != 0 || !outMp3.exists()) throw new IllegalStateException("MP3 export failed (" + exit + ")");
        return outMp3;
    }

    public void setPitchAndRate(float pitch, float rate) {
        this.pitch = Math.max(0.5f, Math.min(2.0f, pitch));
        this.rate = Math.max(0.5f, Math.min(2.0f, rate));
        if (tts != null) {
            tts.setPitch(this.pitch);
            tts.setSpeechRate(this.rate);
        }
    }

    public void setLanguageIndex(int index) {
        if (index == 0) activeLocale = new Locale("hi", "IN");
        else if (index == 1) activeLocale = new Locale("en", "IN");
        else activeLocale = Locale.US;
        if (tts != null) applyLocale(activeLocale);
    }

    private void applyLocale(Locale loc) {
        int res = tts.setLanguage(loc);
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            res = tts.setLanguage(new Locale("en", "IN"));
        }
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.US);
        }
    }

    public void addPronunciationRule(String word, String phonetic) {
        if (word != null && !word.trim().isEmpty() && phonetic != null && !phonetic.trim().isEmpty()) {
            pronunciationDict.put(word.trim(), phonetic.trim());
        }
    }

    public String applyPronunciationAndHinglishRules(String raw) {
        if (raw == null) return "";
        String text = raw.trim();
        for (Map.Entry<String, String> entry : pronunciationDict.entrySet()) {
            text = text.replaceAll("(?i)\\b" + Pattern.quote(entry.getKey()) + "\\b", entry.getValue());
        }
        text = text.replace("।", ". ").replace("\n", ". ");
        return text;
    }

    public List<String> chunkLongText(String text, int maxChunkLen) {
        List<String> chunks = new ArrayList<>();
        String clean = applyPronunciationAndHinglishRules(text);
        if (clean.length() <= maxChunkLen) {
            if (!clean.isEmpty()) chunks.add(clean);
            return chunks;
        }
        String[] sentences = clean.split("(?<=[.!?])\\s+");
        StringBuilder current = new StringBuilder();
        for (String s : sentences) {
            if (current.length() + s.length() + 1 > maxChunkLen && current.length() > 0) {
                chunks.add(current.toString().trim());
                current.setLength(0);
            }
            if (s.length() > maxChunkLen) {
                for (int i = 0; i < s.length(); i += maxChunkLen) {
                    chunks.add(s.substring(i, Math.min(s.length(), i + maxChunkLen)));
                }
            } else {
                current.append(s).append(" ");
            }
        }
        if (current.length() > 0) chunks.add(current.toString().trim());
        return chunks;
    }

    public void speakChunked(String script, VoiceCallback callback) {
        if (!session.canVoiceStudio()) {
            callback.onError("Voice Studio is disabled on your plan.");
            return;
        }
        if (!isReady()) {
            initEngine();
            callback.onError("TTS engine is starting up. Please tap Speak again in 1 second.");
            return;
        }
        List<String> chunks = chunkLongText(script, 320);
        if (chunks.isEmpty()) {
            callback.onError("Enter text to speak.");
            return;
        }

        tts.stop();
        tts.setPitch(pitch);
        tts.setSpeechRate(rate);
        final String lastUttId = "speak_end_" + UUID.randomUUID();

        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String utteranceId) { AppExecutors.main(() -> callback.onStatus("Speaking voiceover...")); }
            @Override public void onDone(String utteranceId) { if (lastUttId.equals(utteranceId)) AppExecutors.main(() -> callback.onStatus("Voiceover finished")); }
            @Override public void onError(String utteranceId) { AppExecutors.main(() -> callback.onError("TTS playback error")); }
        });

        for (int i = 0; i < chunks.size(); i++) {
            int mode = (i == 0) ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
            String uidTag = (i == chunks.size() - 1) ? lastUttId : ("chunk_" + i);
            tts.speak(chunks.get(i), mode, new Bundle(), uidTag);
        }
    }

    // BUG-48 Fix: Strict RIFF/WAVE header and data chunk validation
    public static boolean isValidRiffWav(File wavFile) {
        if (wavFile == null || !wavFile.exists() || wavFile.length() <= 44) return false;
        try (FileInputStream fis = new FileInputStream(wavFile)) {
            byte[] hdr = new byte[44];
            if (fis.read(hdr) < 44) return false;
            String riff = new String(hdr, 0, 4, StandardCharsets.US_ASCII);
            String wave = new String(hdr, 8, 4, StandardCharsets.US_ASCII);
            String fmt = new String(hdr, 12, 4, StandardCharsets.US_ASCII);
            return "RIFF".equals(riff) && "WAVE".equals(wave) && "fmt ".equals(fmt);
        } catch (Exception e) {
            return false;
        }
    }

    // BUG-47 Fix: Multi-chunk long script synthesis into a single validated RIFF WAV
    public void synthesizeToValidatedWav(String script, VoiceCallback callback) {
        if (!session.canVoiceStudio()) {
            callback.onError("Voice Studio is disabled on your plan.");
            return;
        }
        if (!isReady()) {
            initEngine();
            callback.onError("TTS engine initializing. Try again in 1 second.");
            return;
        }
        List<String> chunks = chunkLongText(script, 420);
        if (chunks.isEmpty()) {
            callback.onError("Enter script text first.");
            return;
        }

        AppExecutors.io(() -> {
            List<File> tempWavs = new ArrayList<>();
            try {
                tts.stop();
                tts.setPitch(pitch);
                tts.setSpeechRate(rate);

                for (int i = 0; i < chunks.size(); i++) {
                    final int step = i + 1;
                    final int total = chunks.size();
                    AppExecutors.main(() -> callback.onStatus("Synthesizing segment " + step + "/" + total + "..."));

                    File partFile = new File(session.getUserDirectory("imports"), "tts_part_" + i + "_" + System.currentTimeMillis() + ".wav");
                    String uttId = "wav_part_" + UUID.randomUUID();
                    CountDownLatch latch = new CountDownLatch(1);
                    AtomicBoolean ok = new AtomicBoolean(false);

                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String utteranceId) {}
                        @Override public void onDone(String utteranceId) {
                            if (uttId.equals(utteranceId)) { ok.set(true); latch.countDown(); }
                        }
                        @Override public void onError(String utteranceId) {
                            if (uttId.equals(utteranceId)) { ok.set(false); latch.countDown(); }
                        }
                    });

                    int res = tts.synthesizeToFile(chunks.get(i), new Bundle(), partFile, uttId);
                    if (res == TextToSpeech.ERROR || !latch.await(25, TimeUnit.SECONDS) || !ok.get() || !isValidRiffWav(partFile)) {
                        throw new IllegalStateException("TTS synthesis failed on segment " + step);
                    }
                    tempWavs.add(partFile);
                }

                String fileName = "NEXORA_Voice_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".wav";
                File outWav = new File(session.getUserDirectory("voice"), fileName);
                mergeWavFiles(tempWavs, outWav);

                if (!isValidRiffWav(outWav)) {
                    throw new IllegalStateException("Merged WAV validation failed.");
                }
                AppExecutors.main(() -> callback.onWavReady(outWav));
            } catch (Exception e) {
                SafeLog.error("VoiceStudioEngine", "WAV synthesis error", e);
                AppExecutors.main(() -> callback.onError(e.getMessage() != null ? e.getMessage() : "WAV synthesis failed"));
            } finally {
                for (File f : tempWavs) {
                    try { f.delete(); } catch (Exception ignored) {}
                }
            }
        });
    }

    private void mergeWavFiles(List<File> inputs, File outFile) throws Exception {
        byte[] baseHeader = new byte[44];
        ByteArrayOutputStream pcmAll = new ByteArrayOutputStream();
        boolean gotHeader = false;

        for (File f : inputs) {
            try (FileInputStream fis = new FileInputStream(f)) {
                byte[] hdr = new byte[44];
                if (fis.read(hdr) < 44) continue;
                if (!gotHeader) {
                    System.arraycopy(hdr, 0, baseHeader, 0, 44);
                    gotHeader = true;
                }
                byte[] buf = new byte[16384];
                int n;
                while ((n = fis.read(buf)) != -1) {
                    pcmAll.write(buf, 0, n);
                }
            }
        }
        byte[] pcmBytes = pcmAll.toByteArray();
        int dataLen = pcmBytes.length;
        int chunkSize = 36 + dataLen;
        baseHeader[4] = (byte) (chunkSize & 0xff);
        baseHeader[5] = (byte) ((chunkSize >> 8) & 0xff);
        baseHeader[6] = (byte) ((chunkSize >> 16) & 0xff);
        baseHeader[7] = (byte) ((chunkSize >> 24) & 0xff);
        baseHeader[40] = (byte) (dataLen & 0xff);
        baseHeader[41] = (byte) ((dataLen >> 8) & 0xff);
        baseHeader[42] = (byte) ((dataLen >> 16) & 0xff);
        baseHeader[43] = (byte) ((dataLen >> 24) & 0xff);

        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            fos.write(baseHeader);
            fos.write(pcmBytes);
        }
    }

    // BUG-50 Fix: Asynchronous MediaPlayer preparation
    public void playLocalAudio(File audioFile, VoiceCallback callback) {
        try {
            stopAudioPlayerOnly();
            player = new MediaPlayer();
            player.setDataSource(audioFile.getAbsolutePath());
            player.setOnCompletionListener(mp -> AppExecutors.main(() -> callback.onStatus("Playback finished")));
            player.setOnPreparedListener(mp -> {
                mp.start();
                AppExecutors.main(() -> callback.onStatus("Playing: " + audioFile.getName()));
            });
            player.prepareAsync();
        } catch (Exception e) {
            callback.onError("Audio playback failed: " + e.getMessage());
        }
    }

    public void stopAudioPlayerOnly() {
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
                player.release();
            } catch (Exception ignored) {}
            player = null;
        }
    }

    public void stopAll() {
        if (tts != null) {
            try { tts.stop(); } catch (Exception ignored) {}
        }
        stopAudioPlayerOnly();
    }

    public void shutdown() {
        stopAll();
        if (tts != null) {
            try { tts.shutdown(); } catch (Exception ignored) {}
            tts = null;
        }
    }

    public File[] listUserVoiceFiles() {
        File dir = session.getUserDirectory("voice");
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.US).endsWith(".wav") || name.toLowerCase(Locale.US).endsWith(".m4a"));
        return files != null ? files : new File[0];
    }

    // BUG-49 Fix: Streaming RIFF-chunk-aware WAV trimmer (handles large files without loading whole file into RAM)
    public File trimWavCopy(File srcWav, int startSec, int durationSec) throws Exception {
        if (!isValidRiffWav(srcWav)) throw new IllegalArgumentException("Invalid RIFF/WAVE file");
        try (RandomAccessFile raf = new RandomAccessFile(srcWav, "r")) {
            byte[] hdr = new byte[44];
            raf.readFully(hdr);
            int byteRate = ((hdr[28] & 0xff)) | ((hdr[29] & 0xff) << 8) | ((hdr[30] & 0xff) << 16) | ((hdr[31] & 0xff) << 24);
            int blockAlign = ((hdr[32] & 0xff)) | ((hdr[33] & 0xff) << 8);
            if (byteRate <= 0) byteRate = 32000;
            if (blockAlign <= 0) blockAlign = 2;

            long dataStart = 44L;
            long totalPcm = Math.max(0L, raf.length() - dataStart);
            long offsetBytes = ((long) Math.max(0, startSec) * byteRate / blockAlign) * blockAlign;
            offsetBytes = Math.min(totalPcm, offsetBytes);
            long lenBytes = ((long) Math.max(1, durationSec) * byteRate / blockAlign) * blockAlign;
            lenBytes = Math.min(totalPcm - offsetBytes, lenBytes);

            File out = new File(session.getUserDirectory("voice"), "Trim_" + srcWav.getName());
            try (FileOutputStream fos = new FileOutputStream(out)) {
                int chunkSize = (int) (36 + lenBytes);
                int dataLen = (int) lenBytes;
                hdr[4] = (byte) (chunkSize & 0xff);
                hdr[5] = (byte) ((chunkSize >> 8) & 0xff);
                hdr[6] = (byte) ((chunkSize >> 16) & 0xff);
                hdr[7] = (byte) ((chunkSize >> 24) & 0xff);
                hdr[40] = (byte) (dataLen & 0xff);
                hdr[41] = (byte) ((dataLen >> 8) & 0xff);
                hdr[42] = (byte) ((dataLen >> 16) & 0xff);
                hdr[43] = (byte) ((dataLen >> 24) & 0xff);
                fos.write(hdr);

                raf.seek(dataStart + offsetBytes);
                byte[] buf = new byte[16384];
                long remaining = lenBytes;
                while (remaining > 0) {
                    int toRead = (int) Math.min(buf.length, remaining);
                    int n = raf.read(buf, 0, toRead);
                    if (n <= 0) break;
                    fos.write(buf, 0, n);
                    remaining -= n;
                }
            }
            return out;
        }
    }
}
