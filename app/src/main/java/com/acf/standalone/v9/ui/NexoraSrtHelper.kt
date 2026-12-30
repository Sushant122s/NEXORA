package com.acf.standalone.v9.ui

object NexoraSrtHelper {

    fun parseSrt(raw: String): List<EditorTextItem> {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (normalized.isEmpty()) return emptyList()

        val blocks = normalized.removePrefix("\uFEFF").split(Regex("\n\\s*\n"))
        val result = mutableListOf<EditorTextItem>()
        val htmlTagRegex = Regex("</?[a-zA-Z][^>]*>")
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size < 2) continue
            val timeLineIdx = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIdx < 0) continue

            val parts = lines[timeLineIdx].split("-->").map { it.trim() }
            if (parts.size != 2) continue
            val startMs = parseTimestampMs(parts[0]) ?: continue
            val endMs = parseTimestampMs(parts[1]) ?: continue
            if (endMs <= startMs) continue
            val durMs = (endMs - startMs).coerceAtLeast(300L)

            val textBody = lines.drop(timeLineIdx + 1)
                .joinToString(" ")
                .replace(htmlTagRegex, "")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (textBody.isEmpty()) continue

            result.add(
                EditorTextItem(
                    text = textBody,
                    startTimelineMs = startMs,
                    durationMs = durMs,
                    xNorm = 0f,
                    yNorm = 0.30f,
                    fontSizeSp = 18f,
                    animation = TextAnimType.NONE
                )
            )
        }
        return result
    }

    fun formatSrt(items: List<EditorTextItem>): String {
        val sorted = items.filter { it.text.isNotBlank() }.sortedBy { it.startTimelineMs }
        if (sorted.isEmpty()) return ""
        val sb = StringBuilder()
        sorted.forEachIndexed { idx, item ->
            sb.append(idx + 1).append("\n")
            sb.append(formatTimestampMs(item.startTimelineMs))
                .append(" --> ")
                .append(formatTimestampMs(item.endTimelineMs))
                .append("\n")
            sb.append(item.text.trim()).append("\n\n")
        }
        return sb.toString().trimEnd() + "\n"
    }

    private fun parseTimestampMs(ts: String): Long? {
        val match = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""").find(ts) ?: return null
        val (h, m, s, msRaw) = match.destructured
        val ms = msRaw.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return (h.toLong() * 3600L + m.toLong() * 60L + s.toLong()) * 1000L + ms
    }

    private fun formatTimestampMs(totalMs: Long): String {
        val safe = totalMs.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val mins = (safe % 3_600_000L) / 60_000L
        val secs = (safe % 60_000L) / 1_000L
        val ms = safe % 1_000L
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", hours, mins, secs, ms)
    }
}
