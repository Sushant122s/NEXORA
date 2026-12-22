package com.acf.standalone.media;

import android.graphics.Color;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import java.util.Locale;

public final class ProNleKaraokeCaptionsHelper {

    public static final String[] CAPTION_STYLES = {
        "Yellow Pop", "Neon Cyan", "Bold White", "Rose Glow"
    };

    private ProNleKaraokeCaptionsHelper() {}

    public static int highlightColorForStyle(String style) {
        if ("Neon Cyan".equalsIgnoreCase(style)) return Color.parseColor("#22D3EE");
        if ("Rose Glow".equalsIgnoreCase(style)) return Color.parseColor("#FB7185");
        if ("Bold White".equalsIgnoreCase(style)) return Color.WHITE;
        return Color.parseColor("#FACC15"); // Yellow Pop default
    }

    /** Builds a live highlighted SpannableString for on-canvas preview at globalSec. */
    public static CharSequence buildLiveHighlightedLine(
            String text,
            double startSec,
            double endSec,
            double globalSec,
            String styleName
    ) {
        if (text == null || text.trim().isEmpty()) return "";
        String clean = text.trim();
        String[] words = clean.split("\\s+");
        if (words.length == 0) return clean;

        double dur = Math.max(0.2, endSec - startSec);
        double progress = Math.max(0.0, Math.min(0.999, (globalSec - startSec) / dur));
        int activeIdx = Math.min(words.length - 1, (int) Math.floor(progress * words.length));

        SpannableString span = new SpannableString(clean);
        int cursor = 0;
        int hiColor = highlightColorForStyle(styleName);
        int dimColor = Color.parseColor("#E5E7EB");

        for (int i = 0; i < words.length; i++) {
            int start = clean.indexOf(words[i], cursor);
            if (start < 0) break;
            int end = start + words[i].length();
            span.setSpan(
                new ForegroundColorSpan(i == activeIdx ? hiColor : dimColor),
                start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
            cursor = end;
        }
        return span;
    }

    /** Generates ASS karaoke line text using \k tags (centiseconds per word) for FFmpeg burn-in. */
    public static String toAssKaraokeText(String text, double startSec, double endSec) {
        if (text == null || text.trim().isEmpty()) return "";
        String[] words = text.trim().split("\\s+");
        if (words.length == 0) return "";
        int totalCs = Math.max(20, (int) Math.round((endSec - startSec) * 100.0));
        int perWordCs = Math.max(5, totalCs / words.length);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            int cs = (i == words.length - 1) ? Math.max(5, totalCs - (perWordCs * i)) : perWordCs;
            sb.append("{\\k").append(cs).append("}").append(words[i]);
            if (i < words.length - 1) sb.append(" ");
        }
        return sb.toString();
    }

    /** Exports cues as SRT with clean timestamps. */
    public static String formatSrtTime(double sec) {
        long ms = Math.max(0L, Math.round(sec * 1000.0));
        long h = ms / 3600000L;
        long m = (ms % 3600000L) / 60000L;
        long s = (ms % 60000L) / 1000L;
        long rem = ms % 1000L;
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, rem);
    }
}
