package com.example.xvcinematiq.net

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** One cloud render, as the XV Cinematiq API reports it. */
data class RenderJob(
    val jobId: String,
    val title: String,
    val status: String,
    val videoUrl: String?,
    val error: String?,
    val createdAt: Long,
) {
    val isFinal get() = status == "ready" || status == "failed"
    val statusLabel get() = when (status) {
        "queued" -> "Queued (renders start within the hour)"
        "rendering" -> "Rendering…"
        "ready" -> "Ready"
        "failed" -> "Failed"
        else -> status.replaceFirstChar { it.uppercase() }
    }
}

data class DeviceRegistration(val deviceId: String, val token: String, val tier: String)

sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data class Err(val message: String, val code: Int? = null) : ApiResult<Nothing>
}

/** Stock choices customers can render with. The owner's own clone is never offered here. */
object RenderCatalog {
    data class Choice(val id: String, val name: String)
    val VOICES = listOf(
        Choice("TX3LPaxmHKxFdv7VOQHJ", "Liam"),
        Choice("EXAVITQu4vr4xnSDxMaL", "Sarah"),
        Choice("CwhRBWXzGAHq8TQ4Fs17", "Roger"),
        Choice("FGY2WhTYpPnrIDTdsKH5", "Laura"),
        Choice("JBFqnCBsd6RMkjVDRZzb", "George"),
        Choice("SAz9YHcvj6GT2YYXdXww", "River"),
    )
    val AVATARS = listOf(
        Choice("6b435879784e41fcbdcb8c036234fef9", "XV Host A"),
        Choice("532f14972001496b817a866b713be7a0", "XV Host B"),
    )
}

/**
 * Client for the XV Cinematiq API (Cloudflare Worker). The app holds only a random device token;
 * provider keys and the Make webhook stay on the server.
 */
class CinematiqApi(
    private val baseUrl: String = BASE_URL,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(false)
        .build(),
) {
    fun register(): ApiResult<DeviceRegistration> =
        call(Request.Builder().url("$baseUrl/v1/devices").post("{}".toRequestBody(JSON)).build()) { o ->
            DeviceRegistration(o.getString("device_id"), o.getString("token"), o.optString("tier", "LITE_FREE"))
        }

    fun createRender(
        token: String, title: String, script: String, voiceId: String?, avatarId: String?, ownerKey: String? = null,
    ): ApiResult<RenderJob> {
        val body = JSONObject().put("title", title).put("script", script)
        if (!voiceId.isNullOrBlank()) body.put("voice_id", voiceId)
        if (!avatarId.isNullOrBlank()) body.put("avatar_id", avatarId)
        val req = Request.Builder().url("$baseUrl/v1/renders")
            .header("Authorization", "Bearer $token")
            .apply { if (!ownerKey.isNullOrBlank()) header("X-Owner-Key", ownerKey) }
            .post(body.toString().toRequestBody(JSON)).build()
        return call(req, ::parseJob)
    }

    fun getRender(token: String, jobId: String): ApiResult<RenderJob> =
        call(Request.Builder().url("$baseUrl/v1/renders/$jobId").header("Authorization", "Bearer $token").get().build(), ::parseJob)

    /** The tier the server has on file for this device (paid tiers are set by Stripe checkout). */
    fun me(token: String): ApiResult<String> =
        call(Request.Builder().url("$baseUrl/v1/me").header("Authorization", "Bearer $token").get().build()) { o -> o.getString("tier") }

    fun listRenders(token: String): ApiResult<List<RenderJob>> =
        call(Request.Builder().url("$baseUrl/v1/renders").header("Authorization", "Bearer $token").get().build()) { o ->
            val arr: JSONArray = o.getJSONArray("renders")
            (0 until arr.length()).map { parseJob(arr.getJSONObject(it)) }
        }

    private fun <T> call(request: Request, parse: (JSONObject) -> T): ApiResult<T> = try {
        client.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (resp.isSuccessful && json != null) ApiResult.Ok(parse(json))
            else ApiResult.Err(json?.optString("error")?.takeIf { it.isNotBlank() } ?: "Server error (HTTP ${resp.code}).", resp.code)
        }
    } catch (e: IOException) {
        ApiResult.Err("No connection. Check your internet and try again.")
    } catch (e: org.json.JSONException) {
        ApiResult.Err("Unexpected server reply.")
    }

    companion object {
        const val BASE_URL = "https://xv-cinematiq-api.xvindustries.workers.dev"
        const val PRIVACY_URL = "$BASE_URL/privacy"
        const val ANNEX_URL = "$BASE_URL/annex"
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun parseJob(o: JSONObject) = RenderJob(
            jobId = o.getString("job_id"),
            title = o.optString("title"),
            status = o.optString("status", "queued"),
            videoUrl = o.optString("video_url").takeIf { it.startsWith("https://") },
            error = o.optString("error").takeIf { it.isNotBlank() && it != "null" },
            createdAt = o.optLong("created_at"),
        )
    }
}
