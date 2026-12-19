package com.example.xvcinematiq

import com.example.xvcinematiq.domain.*
import org.junit.Assert.*
import org.junit.Test

class LilXvTest {
    private fun turns(n: Int) = (1..n).map { LilTurn(it.toLong(), if (it % 2 == 1) "user" else "assistant", "m$it") }

    @Test fun parsesStreamEvents() {
        assertEquals(LilEvent.Text("Hi \"you\"\nthere"), LilXv.parseSseLine("data: {\"type\":\"text\",\"text\":\"Hi \\\"you\\\"\\nthere\"}"))
        val done = LilXv.parseSseLine("data: {\"type\":\"done\",\"stop_reason\":\"end_turn\",\"model\":\"claude-haiku-5-5\",\"remaining_today\":29}") as LilEvent.Done
        assertEquals("claude-haiku-5-5", done.model)
        assertEquals(29, done.remainingToday)
        assertEquals(LilEvent.Error("busy"), LilXv.parseSseLine("data: {\"type\":\"error\",\"message\":\"busy\"}"))
        assertNull(LilXv.parseSseLine(": keep-alive"))
        assertNull(LilXv.parseSseLine("data: not json"))
        assertNull(LilXv.parseSseLine("data: {\"type\":\"mystery\"}"))
    }

    @Test fun unicodeAndEmojiSurviveTheStream() {
        val ev = LilXv.parseSseLine("data: {\"type\":\"text\",\"text\":\"caf\\u00e9 🔥\"}") as LilEvent.Text
        assertEquals("café 🔥", ev.text)
    }

    @Test fun chatBodyRoundTripsTrickyText() {
        val body = LilXv.chatBody(listOf(LilTurn(1, "user", "Say \"hi\"\\ now\n\ttab")), LilMode.CREATIVE, LilDepth.DEEP, listOf("Brand: \"XV\""), "sum", null)
        assertTrue(body.startsWith("{\"messages\":[{\"role\":\"user\",\"content\":\"Say \\\"hi\\\"\\\\ now\\n\\ttab\"}]"))
        assertTrue(body.contains("\"mode\":\"CREATIVE\"") && body.contains("\"depth\":\"DEEP\""))
        assertTrue(body.contains("\"pins\":[\"Brand: \\\"XV\\\"\"]"))
        assertFalse(body.contains("\"model\""))
        assertTrue(LilXv.chatBody(emptyList(), LilMode.CONCIERGE, LilDepth.BALANCED, emptyList(), "", "claude-opus-5-5").contains("\"model\":\"claude-opus-5-5\""))
    }

    @Test fun windowSendsOnlyUnsummarizedTurnsCapped() {
        val w = LilXv.window(turns(100), summarizedUpTo = 50)
        assertEquals(40, w.size)
        assertEquals(100L, w.last().id)
        assertTrue(w.all { it.id > 50 })
    }

    @Test fun summarizesOnlyPastTheThresholdAndKeepsRecentTurns() {
        assertTrue(LilXv.turnsToSummarize(turns(30), 0).isEmpty())
        val fold = LilXv.turnsToSummarize(turns(31), 0)
        assertEquals(21, fold.size)
        assertEquals(21L, fold.last().id)
        assertTrue(LilXv.turnsToSummarize(turns(40), 21).isEmpty())
    }

    @Test fun memoryOnlySyncsWhenChanged() {
        val a = LilXv.memoryFingerprint(listOf("gold", "blue"), "")
        assertEquals(a, LilXv.memoryFingerprint(listOf("gold", "blue"), ""))
        assertNotEquals(a, LilXv.memoryFingerprint(listOf("gold"), ""))
        assertNull(LilXv.cleanPin("   "))
        assertEquals(300, LilXv.cleanPin("x".repeat(500))!!.length)
    }

    @Test fun threadTitlesAreShort() {
        assertEquals("Write hooks", LilXv.titleFrom("  Write   hooks "))
        assertTrue(LilXv.titleFrom("a".repeat(100)).length <= 40)
        assertEquals("New chat", LilXv.titleFrom(" "))
    }

    @Test fun everyReplyCanBeReportedAndToolsCoverTheStudio() {
        assertTrue(LilXv.REPORT_REASONS.map { it.first }.containsAll(listOf("harmful", "hateful", "sexual", "false", "copyright", "other")))
        assertEquals(listOf("script", "hooks", "captions", "clips", "monetize"), LilTool.values().map { it.endpoint })
        assertTrue(LilScriptFormat.FEATURE_FILM.paidOnly && !LilScriptFormat.MUSIC_VIDEO.paidOnly)
    }
}
