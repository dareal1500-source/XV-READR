package com.example.xvcinematiq

import com.example.xvcinematiq.domain.KeyVault
import com.example.xvcinematiq.domain.LicenseTier
import com.example.xvcinematiq.domain.PortalAnnex
import com.example.xvcinematiq.net.DispatchResult
import com.example.xvcinematiq.net.WebhookDispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class VaultAndNetworkTest {
    @Test fun keyVaultStoresOnlyFingerprintAndMask() {
        val b = KeyVault.bind("ANTHROPIC_API_KEY", "sk-test-1234567890abcdef")
        assertEquals(12, b.fingerprint.length)
        assertEquals("sk-t••••••cdef", b.masked)
        assertFalse(b.masked.contains("1234567890"))
        assertEquals(KeyVault.REQUIRED - "ANTHROPIC_API_KEY", KeyVault.missing(listOf("ANTHROPIC_API_KEY")))
        assertFalse(KeyVault.envTemplate().contains("sk-"))
    }

    @Test fun portalUrlCarriesTierPriceAndAffiliateTag() {
        val url = PortalAnnex.checkoutUrl("https://store.xv-cinematiq.com/annex", LicenseTier.ENTERPRISE_2500, "cust 1", "tok")
        assertTrue(url.contains("tier=ENTERPRISE_2500"))
        assertTrue(url.contains("price_usd=2500"))
        assertTrue(url.contains("customer=cust+1"))
        assertTrue(url.endsWith("affid=xv_industries_llc"))
    }

    @Test fun webhookStagesWhilePrivateAndPostsWhenPublic() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200))
        server.start()
        try {
            val url = server.url("/hook").toString()
            val d = WebhookDispatcher()
            assertEquals(DispatchResult.StagedPrivate, d.post(url, "{}", isPublic = false))
            assertEquals(0, server.requestCount)
            assertEquals(DispatchResult.Sent(200), d.post(url, "{\"a\":1}", isPublic = true))
            assertEquals("{\"a\":1}", server.takeRequest().body.readUtf8())
            assertTrue(d.post("http://example.com/x", "{}", true) is DispatchResult.Failed)
        } finally {
            server.shutdown()
        }
    }
}
