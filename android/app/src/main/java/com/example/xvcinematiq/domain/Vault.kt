package com.example.xvcinematiq.domain

import java.net.URLEncoder
import java.security.MessageDigest

/** BYO-API key binding. Raw keys are never stored by the app: only a SHA-256 fingerprint and a masked preview. */
object KeyVault {
    val REQUIRED = listOf("ANTHROPIC_API_KEY", "VIDEO_ENGINE_KEY", "VOICE_ENGINE_KEY", "SOCIAL_POSTING_KEY")
    val OPTIONAL = listOf("SUPERMEMORY_API_KEY", "FASTIO_API_KEY", "AWS_S3_BUCKET")

    data class Bound(val name: String, val fingerprint: String, val masked: String)

    fun bind(name: String, rawKey: String): Bound {
        val key = rawKey.trim()
        require(key.length >= 8) { "$name looks too short to be a real key" }
        val fp = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }.take(12)
        val masked = key.take(4) + "•".repeat(6) + key.takeLast(4)
        return Bound(name, fp, masked)
    }

    fun missing(bound: Collection<String>): List<String> = REQUIRED.filterNot { it in bound }

    /** .env template the customer fills in on their own machine/server. Never contains real values. */
    fun envTemplate(): String = buildString {
        appendLine("# XV Cinematiq / XV DYNO environment — fill in your own keys, never share this file")
        (REQUIRED + OPTIONAL).forEach { appendLine("$it=") }
        appendLine("MEMORY_SYNC_POLICY=${MemorySyncPolicy.NAME}")
        appendLine("XV_AFFILIATE_TAG=${VendorClearinghouse.AFFILIATE_TAG}")
    }
}

/** External Web Portal Annex: all payments and USD/USDC settlement happen there, never inside the app. */
object PortalAnnex {
    const val ASSET = "xv_portal_annex.html"

    fun checkoutUrl(baseUrl: String, tier: LicenseTier, customerRef: String, sessionToken: String): String {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        return "$baseUrl?tier=${enc(tier.name)}&price_usd=${tier.priceUsd}&customer=${enc(customerRef)}" +
            "&session=${enc(sessionToken)}&${VendorClearinghouse.AFFILIATE_TAG}"
    }
}
