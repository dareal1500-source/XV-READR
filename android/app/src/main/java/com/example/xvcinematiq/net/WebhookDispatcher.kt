package com.example.xvcinematiq.net

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface DispatchResult {
    /** Private Stealth Mode: nothing left the device; the caller keeps it staged in Room. */
    data object StagedPrivate : DispatchResult
    data class Sent(val code: Int) : DispatchResult
    data class Failed(val reason: String, val code: Int? = null) : DispatchResult
}

/** Posts JSON to Make.com / n8n webhooks over HTTPS. Never sends anything while the app is private. */
class WebhookDispatcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .build(),
) {
    fun post(url: String, json: String, isPublic: Boolean): DispatchResult {
        if (!isPublic) return DispatchResult.StagedPrivate
        if (!isAllowedUrl(url)) return DispatchResult.Failed("Webhook URL must be https://")
        val request = Request.Builder()
            .url(url)
            .post(json.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", "XV-Cinematiq/1.0")
            .build()
        return try {
            client.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) DispatchResult.Sent(resp.code) else DispatchResult.Failed("HTTP ${resp.code}", resp.code)
            }
        } catch (e: IOException) {
            DispatchResult.Failed(e.message ?: "Network error")
        }
    }

    companion object {
        fun isAllowedUrl(url: String): Boolean =
            url.startsWith("https://") || url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost")
    }
}
