package com.example.xvcinematiq

import com.example.xvcinematiq.domain.LicenseTier
import com.example.xvcinematiq.domain.ReleaseState
import com.example.xvcinematiq.net.ApiResult
import com.example.xvcinematiq.net.CinematiqApi
import com.example.xvcinematiq.net.RenderCatalog
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class CinematiqApiTest {
    private fun server(vararg bodies: Pair<Int, String>) = MockWebServer().apply {
        bodies.forEach { (code, body) -> enqueue(MockResponse().setResponseCode(code).setBody(body)) }
        start()
    }

    @Test fun registerReturnsDeviceToken() {
        val s = server(201 to """{"device_id":"dev_abc","token":"${"a".repeat(64)}","tier":"LITE_FREE"}""")
        val r = CinematiqApi(s.url("").toString().trimEnd('/')).register()
        assertTrue(r is ApiResult.Ok)
        assertEquals("dev_abc", (r as ApiResult.Ok).value.deviceId)
        assertEquals("/v1/devices", s.takeRequest().path)
        s.shutdown()
    }

    @Test fun createRenderSendsTokenOwnerKeyAndScript() {
        val s = server(202 to """{"job_id":"job_1","title":"Ep","status":"queued","video_url":null,"error":null,"created_at":5}""")
        val r = CinematiqApi(s.url("").toString().trimEnd('/')).createRender("tok", "Ep", "Hello world script", null, null, ownerKey = "ok")
        val job = (r as ApiResult.Ok).value
        assertEquals("queued", job.status)
        assertNull(job.videoUrl)
        assertFalse(job.isFinal)
        val req = s.takeRequest()
        assertEquals("Bearer tok", req.getHeader("Authorization"))
        assertEquals("ok", req.getHeader("X-Owner-Key"))
        val sent = JSONObject(req.body.readUtf8())
        assertEquals("Hello world script", sent.getString("script"))
        assertFalse(sent.has("voice_id"))
        s.shutdown()
    }

    @Test fun customerRenderNeverSendsOwnerKey() {
        val s = server(202 to """{"job_id":"job_2","title":"Ep","status":"queued","created_at":1}""")
        CinematiqApi(s.url("").toString().trimEnd('/')).createRender("tok", "Ep", "Hello world script", RenderCatalog.VOICES[1].id, "Abigail_expressive_2024112501")
        val req = s.takeRequest()
        assertNull(req.getHeader("X-Owner-Key"))
        val body = JSONObject(req.body.readUtf8())
        assertEquals(RenderCatalog.VOICES[1].id, body.getString("voice_id"))
        assertEquals("Abigail_expressive_2024112501", body.getString("avatar_id"))
        s.shutdown()
    }

    @Test fun stockAvatarsComeFromTheServerCatalog() {
        val s = server(200 to """{"voices":[],"avatars":[{"id":"Abigail_expressive_2024112501","name":"Abigail"},{"id":"","name":"skip"}]}""")
        val r = CinematiqApi(s.url("").toString().trimEnd('/')).avatars()
        assertTrue(r is ApiResult.Ok)
        assertEquals(listOf(RenderCatalog.Choice("Abigail_expressive_2024112501", "Abigail")), (r as ApiResult.Ok).value)
        s.shutdown()
    }

    @Test fun serverErrorMessageIsShown() {
        val s = server(403 to """{"error":"XV Cinematiq is in Private Stealth Mode until 2026-12-31. Renders open at launch."}""")
        val r = CinematiqApi(s.url("").toString().trimEnd('/')).createRender("tok", "Ep", "Hello world script", null, null)
        assertTrue(r is ApiResult.Err)
        assertTrue((r as ApiResult.Err).message.contains("Private Stealth Mode"))
        assertEquals(403, r.code)
        s.shutdown()
    }

    @Test fun readyJobCarriesHttpsVideoUrl() {
        val s = server(200 to """{"renders":[{"job_id":"job_3","title":"Ep","status":"ready","video_url":"https://files2.heygen.ai/v.mp4","created_at":1}]}""")
        val r = CinematiqApi(s.url("").toString().trimEnd('/')).listRenders("tok")
        val job = (r as ApiResult.Ok).value.single()
        assertTrue(job.isFinal)
        assertEquals("https://files2.heygen.ai/v.mp4", job.videoUrl)
        s.shutdown()
    }

    @Test fun ownerCloneIsNotInCustomerCatalog() {
        assertFalse(RenderCatalog.VOICES.any { it.id == "yEf9bHTYZwVmU2tKh8yS" })
        assertFalse(RenderCatalog.AVATARS.any { it.id == "c97bea51ec034a28a7ac347f83996373" })
    }

    @Test fun renderLimitsMatchServerTiers() {
        assertEquals(600, renderCharLimit(LicenseTier.LITE_FREE, false))
        assertEquals(3000, renderCharLimit(LicenseTier.CREATOR_SUPREME_500, false))
        assertEquals(6000, renderCharLimit(LicenseTier.ENTERPRISE_2500, false))
        assertEquals(10000, renderCharLimit(LicenseTier.LITE_FREE, true))
        assertEquals(1, rendersPerDay(LicenseTier.LITE_FREE))
    }

    @Test fun launchGateOpensAtMidnightCentralDec31() {
        assertFalse(ReleaseState.isLaunched(Instant.parse("2026-12-31T05:59:59Z")))
        assertTrue(ReleaseState.isLaunched(Instant.parse("2026-12-31T06:00:00Z")))
        assertTrue(CinematiqApi.PRIVACY_URL.startsWith("https://"))
    }

    @Test fun sponsoredAdParsesAndRejectsNonHttpsLinks() {
        val s = server(200 to """{"ad":{"ad_id":"ad_1","advertiser":"Joe","headline":"Tacos","body":"10% off","url":"https://example.com","label":"Sponsored"}}""",
            200 to """{"ad":{"ad_id":"ad_2","advertiser":"Bad","headline":"x","body":"y","url":"http://evil.example"}}""",
            200 to """{"ad":null}""")
        val api = CinematiqApi(s.url("").toString().trimEnd('/'))
        assertEquals("ad_1", (api.nextAd("tok") as ApiResult.Ok).value?.adId)
        assertNull((api.nextAd("tok") as ApiResult.Ok).value)
        assertNull((api.nextAd("tok") as ApiResult.Ok).value)
        assertEquals("/v1/ads/next", s.takeRequest().path)
        s.shutdown()
    }

    @Test fun adReviewSendsOwnerKey() {
        val s = server(200 to """{"ad_id":"ad_1","status":"active"}""")
        val r = CinematiqApi(s.url("").toString().trimEnd('/')).reviewAd("ok", "ad_1", true)
        assertEquals("active", (r as ApiResult.Ok).value)
        val req = s.takeRequest()
        assertEquals("ok", req.getHeader("X-Owner-Key"))
        assertTrue(JSONObject(req.body.readUtf8()).getBoolean("approve"))
        s.shutdown()
    }
}
