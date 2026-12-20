package com.example.xvcinematiq.net

import com.example.xvcinematiq.domain.LilEvent
import com.example.xvcinematiq.domain.LilXv
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Lil XV client. The app only sends its device token; the Claude key lives on the server.
 * Chat replies stream back as server-sent events and arrive piece by piece in [onEvent].
 */
class LilXvApi(
    private val baseUrl: String = CinematiqApi.BASE_URL,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(false)
        .build(),
) {
    private fun req(path: String, token: String, ownerKey: String?) = Request.Builder().url("$baseUrl$path")
        .header("Authorization", "Bearer $token")
        .apply { if (!ownerKey.isNullOrBlank()) header("X-Owner-Key", ownerKey) }

    /** Streams one chat reply. Blocks until done; call off the main thread. Always ends with a Done or Error event. */
    fun chat(token: String, ownerKey: String?, body: String, onEvent: (LilEvent) -> Unit) {
        val request = req("/v1/chat", token, ownerKey).header("Accept", "text/event-stream").post(body.toRequestBody(JSON)).build()
        try {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(resp.body?.string().orEmpty()).optString("error") }.getOrNull()
                    onEvent(LilEvent.Error(err?.takeIf { it.isNotBlank() } ?: "Lil XV is unavailable right now (HTTP ${resp.code})."))
                    return
                }
                val source = resp.body?.source() ?: run { onEvent(LilEvent.Error("Empty reply from Lil XV.")); return }
                var finished = false
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    val ev = LilXv.parseSseLine(line) ?: continue
                    onEvent(ev)
                    if (ev is LilEvent.Done || ev is LilEvent.Error) { finished = true; break }
                }
                if (!finished) onEvent(LilEvent.Error("The connection dropped before Lil XV finished. Try again."))
            }
        } catch (e: IOException) {
            onEvent(LilEvent.Error("No connection. Check your internet and try again."))
        }
    }

    fun summarize(token: String, ownerKey: String?, priorSummary: String, turns: List<Pair<String, String>>): ApiResult<String> {
        val msgs = JSONArray().apply { turns.forEach { (role, text) -> put(JSONObject().put("role", role).put("content", text)) } }
        val body = JSONObject().put("summary", priorSummary).put("messages", msgs).toString()
        return call(req("/v1/chat/summarize", token, ownerKey).post(body.toRequestBody(JSON)).build()) { it.getString("summary") }
    }

    fun report(token: String, reason: String, excerpt: String, note: String): ApiResult<String> {
        val body = JSONObject().put("reason", reason).put("excerpt", excerpt.take(2000)).put("note", note).toString()
        return call(req("/v1/chat/report", token, null).post(body.toRequestBody(JSON)).build()) { it.optString("message", "Thanks. We'll review this reply.") }
    }

    fun saveMemory(token: String, pins: List<String>, summary: String): ApiResult<Int> {
        val body = JSONObject().put("pins", JSONArray(pins)).put("summary", summary).toString()
        return call(req("/v1/memory", token, null).put(body.toRequestBody(JSON)).build()) { it.optInt("pins") }
    }

    /** Runs one studio tool (/v1/ai/{endpoint}) and returns its JSON result. */
    fun tool(token: String, ownerKey: String?, endpoint: String, input: JSONObject): ApiResult<JSONObject> =
        call(req("/v1/ai/$endpoint", token, ownerKey).post(input.toString().toRequestBody(JSON)).build()) { it.getJSONObject("result") }

    /** Owner: launch dashboard numbers from the server. */
    fun launchStats(ownerKey: String): ApiResult<LaunchStats> =
        call(Request.Builder().url("$baseUrl/v1/admin/launch").header("X-Owner-Key", ownerKey).get().build()) { o ->
            val tiers = o.optJSONObject("tiers")
            val ai = o.optJSONObject("lil_xv_today")
            LaunchStats(
                installs = o.optInt("installs"), installsToday = o.optInt("installs_today"),
                tiers = tiers?.keys()?.asSequence()?.associateWith { tiers.optInt(it) } ?: emptyMap(),
                lilXvCallsToday = ai?.keys()?.asSequence()?.sumOf { ai.optInt(it) } ?: 0,
                lilXvCreatorsToday = o.optInt("lil_xv_creators_today"),
                reportsTotal = o.optInt("reports_total"), rendersToday = o.optInt("renders_today"),
                keySet = o.optBoolean("key_set"),
            )
        }

    /** Owner: live test of the Claude key (reports credits/auth problems in plain words). */
    fun checkClaude(ownerKey: String): ApiResult<String> =
        call(Request.Builder().url("$baseUrl/v1/admin/ai/check").header("X-Owner-Key", ownerKey).post("{}".toRequestBody(JSON)).build()) { o ->
            if (o.optBoolean("ok")) "Lil XV is online (${o.optString("model")})."
            else o.optString("error").let { e ->
                when {
                    e.contains("credit balance", true) -> "Key works, but Anthropic credits are empty. Add credits in the Anthropic Console."
                    e.contains("not set", true) -> "No Claude key on the server yet."
                    else -> e.take(200)
                }
            }
        }

    /** Owner: AI replies creators reported. */
    fun reports(ownerKey: String): ApiResult<List<String>> =
        call(Request.Builder().url("$baseUrl/v1/admin/ai").header("X-Owner-Key", ownerKey).get().build()) { o ->
            val arr = o.optJSONArray("reports") ?: JSONArray()
            (0 until arr.length()).map { i -> arr.getJSONObject(i).let { "${it.optString("reason")}: ${it.optString("excerpt").take(160)}" } }
        }

    private fun <T> call(request: Request, parse: (JSONObject) -> T): ApiResult<T> = try {
        client.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (resp.isSuccessful && json != null) ApiResult.Ok(parse(json))
            else ApiResult.Err(json?.optString("error")?.takeIf { it.isNotBlank() } ?: "Lil XV is unavailable right now (HTTP ${resp.code}).", resp.code)
        }
    } catch (e: IOException) {
        ApiResult.Err("No connection. Check your internet and try again.")
    } catch (e: org.json.JSONException) {
        ApiResult.Err("Unexpected reply from Lil XV.")
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

data class LaunchStats(
    val installs: Int, val installsToday: Int, val tiers: Map<String, Int>, val lilXvCallsToday: Int,
    val lilXvCreatorsToday: Int, val reportsTotal: Int, val rendersToday: Int, val keySet: Boolean,
)

/** Turns a studio tool's JSON result into plain text a creator can read, copy and share. */
object LilToolFormat {
    fun readable(o: JSONObject): String = buildString { render(o, 0, this) }.trim()

    private fun label(key: String) = key.replace('_', ' ').replaceFirstChar { it.uppercase() }

    private fun render(v: Any?, depth: Int, sb: StringBuilder) {
        val pad = "  ".repeat(depth)
        when (v) {
            is JSONObject -> v.keys().forEach { k ->
                when (val x = v.get(k)) {
                    is JSONObject, is JSONArray -> { sb.append(pad).append(label(k)).append(":\n"); render(x, depth + 1, sb) }
                    else -> sb.append(pad).append(label(k)).append(": ").append(x).append('\n')
                }
            }
            is JSONArray -> for (i in 0 until v.length()) {
                when (val x = v.get(i)) {
                    is JSONObject -> { sb.append(pad).append("${i + 1}.\n"); render(x, depth + 1, sb) }
                    is JSONArray -> render(x, depth + 1, sb)
                    else -> sb.append(pad).append("• ").append(x).append('\n')
                }
            }
            else -> sb.append(pad).append(v).append('\n')
        }
    }
}
