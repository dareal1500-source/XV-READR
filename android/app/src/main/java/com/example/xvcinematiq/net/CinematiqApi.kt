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

/** A paid advertiser's ad. Always shown with the "Sponsored" label. */
data class SponsoredAd(val adId: String, val advertiser: String, val headline: String, val body: String, val url: String)

/** An ad as the owner sees it in the review queue. */
data class AdReview(
    val adId: String, val advertiser: String, val email: String, val headline: String, val body: String, val url: String,
    val pkg: String, val status: String, val impressionsServed: Long, val impressionsBought: Long, val clicks: Long,
)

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

    /** Next sponsored ad for a Lite device, or null when none is running. Counts one impression. */
    fun nextAd(token: String): ApiResult<SponsoredAd?> =
        call(Request.Builder().url("$baseUrl/v1/ads/next").header("Authorization", "Bearer $token").get().build()) { o ->
            o.optJSONObject("ad")?.let { a ->
                SponsoredAd(a.getString("ad_id"), a.optString("advertiser"), a.optString("headline"), a.optString("body"), a.getString("url"))
            }?.takeIf { it.url.startsWith("https://") }
        }

    /** Records a click and returns the advertiser's link. */
    fun clickAd(token: String, adId: String): ApiResult<String> =
        call(Request.Builder().url("$baseUrl/v1/ads/$adId/click").header("Authorization", "Bearer $token")
            .post("{}".toRequestBody(JSON)).build()) { o -> o.getString("url") }

    /** Owner: ads waiting for review (or another status). */
    fun adsForReview(ownerKey: String, status: String = "pending_review"): ApiResult<List<AdReview>> =
        call(Request.Builder().url("$baseUrl/v1/admin/ads?status=$status").header("X-Owner-Key", ownerKey).get().build()) { o ->
            val arr = o.getJSONArray("ads")
            (0 until arr.length()).map { i ->
                val a = arr.getJSONObject(i)
                AdReview(a.getString("ad_id"), a.optString("advertiser"), a.optString("email"), a.optString("headline"), a.optString("body"),
                    a.optString("url"), a.optString("package"), a.optString("status"), a.optLong("impressions_served"), a.optLong("impressions_bought"), a.optLong("clicks"))
            }
        }

    /** Owner: approve or reject a paid ad. */
    fun reviewAd(ownerKey: String, adId: String, approve: Boolean, note: String = ""): ApiResult<String> =
        call(Request.Builder().url("$baseUrl/v1/admin/ads/review").header("X-Owner-Key", ownerKey)
            .post(JSONObject().put("ad_id", adId).put("approve", approve).put("note", note).toString().toRequestBody(JSON)).build()) { o -> o.getString("status") }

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
        const val ADVERTISE_URL = "$BASE_URL/advertise"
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
