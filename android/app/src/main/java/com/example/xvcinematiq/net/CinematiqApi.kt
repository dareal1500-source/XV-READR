package com.example.xvcinematiq.net

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import com.example.xvcinematiq.domain.MusicTrack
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

data class MusicFeed(val tracks: List<MusicTrack>, val spotifyUrl: String?, val youtube: List<String> = emptyList())
data class DeviceRegistration(val deviceId: String, val token: String, val tier: String)

sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data class Err(val message: String, val code: Int? = null) : ApiResult<Nothing>
}

/** Stock choices customers can render with. The owner's own voice clone and avatars are never offered here. */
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
    /** Customer avatars come from the server catalog (picked by the owner); none are built in. */
    val AVATARS: List<Choice> = emptyList()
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

    /** The Mi$ta1500 playlist the owner manages in the admin console. Only https songs are kept. */
    fun music(): ApiResult<MusicFeed> =
        call(Request.Builder().url("$baseUrl/v1/music").get().build()) { o -> MusicFeed(parseMusic(o), parseSpotify(o), parseYoutube(o)) }

    /** Reports that a song started in XV Player (counted in the owner's console). */
    fun reportPlay(token: String, trackId: Long, muted: Boolean): ApiResult<Boolean> =
        call(Request.Builder().url("$baseUrl/v1/music/play").header("Authorization", "Bearer $token")
            .post(JSONObject().put("track_id", trackId).put("muted", muted).toString().toRequestBody(JSON)).build()) { o -> o.optBoolean("counted") }

    /** Stock avatars customers may render with (the owner picks them; never the owner's own). */
    fun avatars(): ApiResult<List<RenderCatalog.Choice>> =
        call(Request.Builder().url("$baseUrl/v1/catalog").get().build()) { o ->
            val arr = o.optJSONArray("avatars") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val a = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = a.optString("id"); val name = a.optString("name")
                if (id.isBlank() || name.isBlank()) null else RenderCatalog.Choice(id, name)
            }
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

        fun parseMusic(o: JSONObject): List<MusicTrack> {
            val arr = o.optJSONArray("tracks") ?: JSONArray()
            return (0 until arr.length()).mapNotNull { i ->
                val t = arr.optJSONObject(i) ?: return@mapNotNull null
                val url = t.optString("url")
                val title = t.optString("title").trim()
                if (!url.startsWith("https://") || title.isEmpty()) null
                else MusicTrack(t.optLong("id"), title.take(100), t.optString("artist", "Mi\$ta1500").ifBlank { "Mi\$ta1500" }, url)
            }
        }

        /** The owner's Spotify link, only when it really is an open.spotify.com link. */
        fun parseSpotify(o: JSONObject): String? =
            o.optString("spotify_url").takeIf { Regex("^https://open\\.spotify\\.com/(artist|playlist|album|track)/[A-Za-z0-9]{22}$").matches(it) }

        /** The YouTube videos the owner picked, as watch links (only real youtube.com video IDs). */
        fun parseYoutube(o: JSONObject): List<String> {
            val arr = o.optJSONArray("youtube") ?: return emptyList()
            val id = Regex("^[A-Za-z0-9_-]{11}$")
            return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.optString("id")?.takeIf { id.matches(it) } }
                .map { "https://www.youtube.com/watch?v=$it" }
        }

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
