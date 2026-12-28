package com.acf.standalone.ai;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;

/**
 * Lightweight zero-dependency Markdown formatter for SUSHANT AI chat bubbles.
 * Handles headings, bold (**text**), inline code (`code`), fenced code blocks (```),
 * and bullet lists (- / *), safely tolerating unclosed delimiters during streaming.
 */
public final class MarkdownFormatter {
    private MarkdownFormatter() {}

    /**
     * Pure-JVM normalization helper used by both Android UI rendering and unit tests.
     */
    public static String normalizePlainPreview(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String[] lines = raw.replace("\r\n", "\n").split("\n", -1);
        StringBuilder out = new StringBuilder();
        boolean inCode = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                inCode = !inCode;
                if (inCode && trimmed.length() > 3) {
                    out.append("[").append(trimmed.substring(3).trim()).append("]\n");
                }
                continue;
            }
            if (!inCode) {
                if (trimmed.startsWith("### ")) line = trimmed.substring(4);
                else if (trimmed.startsWith("## ")) line = trimmed.substring(3);
                else if (trimmed.startsWith("# ")) line = trimmed.substring(2);
                else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                    line = "• " + trimmed.substring(2);
                }
                line = line.replace("**", "").replace("`", "");
            }
            out.append(line);
            if (i < lines.length - 1) out.append('\n');
        }
        return out.toString().trim();
    }

    public static CharSequence format(String raw, int accentColor, int codeBgColor) {
        if (raw == null || raw.isEmpty()) return "";
        SpannableStringBuilder sb = new SpannableStringBuilder();
        String[] lines = raw.replace("\r\n", "\n").split("\n", -1);
        boolean inCodeBlock = false;
        int codeBlockStart = -1;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();

            if (trimmed.startsWith("```")) {
                if (!inCodeBlock) {
                    inCodeBlock = true;
                    String lang = trimmed.length() > 3 ? trimmed.substring(3).trim() : "";
                    if (!lang.isEmpty()) {
                        int ls = sb.length();
                        sb.append(lang.toUpperCase(java.util.Locale.US)).append('\n');
                        sb.setSpan(new ForegroundColorSpan(accentColor), ls, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        sb.setSpan(new RelativeSizeSpan(0.78f), ls, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        sb.setSpan(new StyleSpan(Typeface.BOLD), ls, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    codeBlockStart = sb.length();
                } else {
                    inCodeBlock = false;
                    applyCodeBlockSpans(sb, codeBlockStart, sb.length(), codeBgColor);
                    codeBlockStart = -1;
                }
                continue;
            }

            if (inCodeBlock) {
                sb.append(line).append('\n');
                continue;
            }

            int lineStart = sb.length();
            if (trimmed.startsWith("### ")) {
                appendInline(sb, trimmed.substring(4), accentColor, codeBgColor);
                sb.setSpan(new StyleSpan(Typeface.BOLD), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(1.06f), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.startsWith("## ")) {
                appendInline(sb, trimmed.substring(3), accentColor, codeBgColor);
                sb.setSpan(new StyleSpan(Typeface.BOLD), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(1.12f), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new ForegroundColorSpan(accentColor), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.startsWith("# ")) {
                appendInline(sb, trimmed.substring(2), accentColor, codeBgColor);
                sb.setSpan(new StyleSpan(Typeface.BOLD), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(1.20f), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new ForegroundColorSpan(accentColor), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                sb.append("• ");
                sb.setSpan(new ForegroundColorSpan(accentColor), lineStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                appendInline(sb, trimmed.substring(2), accentColor, codeBgColor);
            } else {
                appendInline(sb, line, accentColor, codeBgColor);
            }

            if (i < lines.length - 1) sb.append('\n');
        }

        // Safely close unclosed fenced block while streaming
        if (inCodeBlock && codeBlockStart >= 0 && codeBlockStart < sb.length()) {
            applyCodeBlockSpans(sb, codeBlockStart, sb.length(), codeBgColor);
        }

        // Trim trailing extra newline
        while (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\n') {
            sb.delete(sb.length() - 1, sb.length());
        }
        return sb;
    }

    private static void applyCodeBlockSpans(SpannableStringBuilder sb, int start, int end, int bgColor) {
        if (end <= start) return;
        sb.setSpan(new TypefaceSpan("monospace"), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new BackgroundColorSpan(bgColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(0.90f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void appendInline(SpannableStringBuilder sb, String text, int accentColor, int codeBgColor) {
        int i = 0;
        int n = text.length();
        while (i < n) {
            // Bold: **...**
            if (i + 1 < n && text.charAt(i) == '*' && text.charAt(i + 1) == '*') {
                int end = text.indexOf("**", i + 2);
                if (end > i + 2) {
                    int s = sb.length();
                    sb.append(text, i + 2, end);
                    sb.setSpan(new StyleSpan(Typeface.BOLD), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 2;
                    continue;
                }
            }
            // Inline code: `...`
            if (text.charAt(i) == '`') {
                int end = text.indexOf('`', i + 1);
                if (end > i + 1) {
                    int s = sb.length();
                    sb.append(text, i + 1, end);
                    sb.setSpan(new TypefaceSpan("monospace"), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new BackgroundColorSpan(codeBgColor), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new ForegroundColorSpan(accentColor), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 1;
                    continue;
                }
            }
            sb.append(text.charAt(i));
            i++;
        }
    }
}
