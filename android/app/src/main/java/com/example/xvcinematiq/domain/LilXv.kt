package com.example.xvcinematiq.domain

/** Lil XV: the Claude-powered assistant. Pure rules here (no Android), so JVM tests cover them. */

enum class LilMode(val label: String) { CONCIERGE("Concierge"), CREATIVE("Creative"), STRATEGY("Strategy"), COACH("Coach") }
enum class LilDepth(val label: String) { CONCISE("Concise"), BALANCED("Balanced"), DEEP("Deep Dive") }

/** One studio tool on the server (/v1/ai/{name}) and the main input it needs. */
enum class LilTool(val label: String, val endpoint: String, val mainField: String, val hint: String) {
    SCRIPT("Script", "script", "idea", "Your idea in a sentence or two"),
    HOOKS("Hooks & titles", "hooks", "topic", "What the video is about"),
    CAPTIONS("Captions", "captions", "topic", "Describe the video"),
    CLIPS("Clip picker", "clips", "text", "Paste your script or transcript"),
    MONEY("Money plan", "monetize", "assets", "What you have: followers, music, merch, skills"),
}

/** Script formats the server's script tool accepts. */
enum class LilScriptFormat(val label: String, val paidOnly: Boolean = false) {
    SHORTFORM("Short Form"), LONGFORM("Long Form"), MUSIC_VIDEO("Music Video"), SERIES("Series"), FEATURE_FILM("Feature Film", paidOnly = true),
}

data class LilTurn(val id: Long, val role: String, val text: String)

/** What the server streams back: text pieces, then exactly one done or error. */
sealed interface LilEvent {
    data class Text(val text: String) : LilEvent
    data class Done(val stopReason: String?, val model: String?, val remainingToday: Int?) : LilEvent
    data class Error(val message: String) : LilEvent
}

object LilXv {
    const val MAX_SENT = 40
    const val SUMMARIZE_WHEN_UNSUMMARIZED_OVER = 30
    const val KEEP_AFTER_SUMMARY = 10
    const val AI_NOTICE = "Lil XV is AI and can make mistakes. Check anything important."
    val REPORT_REASONS = listOf("harmful" to "Harmful or dangerous", "hateful" to "Hateful or harassing", "sexual" to "Sexual content",
        "false" to "False or misleading", "copyright" to "Copies someone's work", "other" to "Something else")

    /** Messages to send: only those after the summary point, newest last, at most MAX_SENT. */
    fun window(turns: List<LilTurn>, summarizedUpTo: Long): List<LilTurn> =
        turns.filter { it.id > summarizedUpTo && it.text.isNotBlank() }.takeLast(MAX_SENT)

    /** When a thread grows past the threshold, which older turns to fold into the summary (empty if none). */
    fun turnsToSummarize(turns: List<LilTurn>, summarizedUpTo: Long): List<LilTurn> {
        val open = turns.filter { it.id > summarizedUpTo }
        if (open.size <= SUMMARIZE_WHEN_UNSUMMARIZED_OVER) return emptyList()
        return open.dropLast(KEEP_AFTER_SUMMARY)
    }

    /** A short thread title from the creator's first message. */
    fun titleFrom(firstMessage: String): String {
        val t = firstMessage.trim().replace(Regex("\\s+"), " ")
        return if (t.length <= 40) t.ifBlank { "New chat" } else t.take(37).trimEnd() + "…"
    }

    /** Memory only syncs when it actually changed (no timers, no empty saves). */
    fun memoryFingerprint(pins: List<String>, summary: String): String =
        (pins.joinToString("\u0001") + "\u0002" + summary).hashCode().toString(16)

    fun cleanPin(text: String): String? = text.trim().replace(Regex("\\s+"), " ").take(300).ifBlank { null }

    /** Parses one SSE line ("data: {...}") from /v1/chat. Ignores anything else. */
    fun parseSseLine(line: String): LilEvent? {
        if (!line.startsWith("data:")) return null
        val obj = FlatJson.parse(line.removePrefix("data:").trim()) ?: return null
        return when (obj["type"]) {
            "text" -> (obj["text"] as? String)?.let { LilEvent.Text(it) }
            "done" -> LilEvent.Done(obj["stop_reason"] as? String, obj["model"] as? String, (obj["remaining_today"] as? Number)?.toInt())
            "error" -> LilEvent.Error((obj["message"] as? String) ?: "Lil XV hit a snag. Try again in a minute.")
            else -> null
        }
    }

    /** Request body for /v1/chat, built without org.json so it runs in plain JVM tests too. */
    fun chatBody(turns: List<LilTurn>, mode: LilMode, depth: LilDepth, pins: List<String>, summary: String, model: String?): String = buildString {
        append("{\"messages\":[")
        turns.forEachIndexed { i, t ->
            if (i > 0) append(',')
            append("{\"role\":").append(FlatJson.quote(t.role)).append(",\"content\":").append(FlatJson.quote(t.text)).append('}')
        }
        append("],\"mode\":").append(FlatJson.quote(mode.name))
        append(",\"depth\":").append(FlatJson.quote(depth.name))
        append(",\"pins\":[").append(pins.joinToString(",") { FlatJson.quote(it) }).append(']')
        append(",\"summary\":").append(FlatJson.quote(summary))
        if (!model.isNullOrBlank()) append(",\"model\":").append(FlatJson.quote(model))
        append('}')
    }
}

/** Minimal JSON for flat objects (strings, numbers, booleans, null). Enough for the chat stream. */
object FlatJson {
    fun quote(s: String): String = buildString {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            '\b' -> append("\\b")
            '\u000C' -> append("\\f")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
        append('"')
    }

    fun parse(s: String): Map<String, Any?>? {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun str(): String? {
            if (i >= s.length || s[i] != '"') return null
            i++
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) return null
                        when (val e = s[i++]) {
                            'n' -> sb.append('\n'); 'r' -> sb.append('\r'); 't' -> sb.append('\t')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000C')
                            'u' -> { if (i + 4 > s.length) return null; sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return null
        }
        fun value(): Any? {
            ws()
            if (i >= s.length) throw IllegalArgumentException()
            return when {
                s[i] == '"' -> str() ?: throw IllegalArgumentException()
                s.startsWith("null", i) -> { i += 4; null }
                s.startsWith("true", i) -> { i += 4; true }
                s.startsWith("false", i) -> { i += 5; false }
                else -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
                    s.substring(start, i).toDoubleOrNull() ?: throw IllegalArgumentException()
                }
            }
        }
        return try {
            ws(); if (i >= s.length || s[i] != '{') return null
            i++
            val out = LinkedHashMap<String, Any?>()
            ws()
            if (i < s.length && s[i] == '}') return out
            while (true) {
                ws(); val k = str() ?: return null
                ws(); if (i >= s.length || s[i] != ':') return null
                i++
                out[k] = value()
                ws()
                if (i < s.length && s[i] == ',') { i++; continue }
                if (i < s.length && s[i] == '}') return out
                return null
            }
            @Suppress("UNREACHABLE_CODE") null
        } catch (e: IllegalArgumentException) { null }
    }
}
