package com.example.xvcinematiq.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** All money is kept in whole cents to avoid floating-point drift. */
@JvmInline
value class Cents(val value: Long) {
    operator fun plus(o: Cents) = Cents(value + o.value)
    operator fun minus(o: Cents) = Cents(value - o.value)
    fun usd(): String = BigDecimal(value).movePointLeft(2).setScale(2).toPlainString()

    companion object {
        fun ofUsd(usd: String): Cents = Cents(BigDecimal(usd).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact())
        fun ofUsd(usd: Int): Cents = Cents(usd * 100L)
    }
}

/** Splits [total] by whole percentages; any rounding remainder goes to the first party so nothing is lost. */
internal fun splitByPercent(total: Cents, vararg percents: Int): List<Cents> {
    require(percents.sum() == 100) { "Percentages must add up to 100" }
    require(total.value >= 0) { "Amount cannot be negative" }
    val parts = percents.map { total.value * it / 100 }.toMutableList()
    parts[0] += total.value - parts.sum()
    return parts.map(::Cents)
}

data class OwnershipSplit(
    val creatorPercent: Int,
    val ownerPercent: Int,
    val applicationPercent: Int,
    val legalNotice: String,
)

data class SplitAmounts(val creator: Cents, val owner: Cents, val application: Cents)

object Royalties {
    fun ownershipSplit(tier: LicenseTier): OwnershipSplit =
        if (tier == LicenseTier.LITE_FREE) OwnershipSplit(
            creatorPercent = 40, ownerPercent = 50, applicationPercent = 10,
            legalNotice = "XV CINEMATIQ LITE LICENSE: 50% retained by the Platform Owner (XV Industries LLC), " +
                "10% by the XV DYNO Application Treasury, 40% by the Creator. Accepted in the Terms at sign-up.",
        ) else OwnershipSplit(
            creatorPercent = 100, ownerPercent = 0, applicationPercent = 0,
            legalNotice = "XV CINEMATIQ PAID LICENSE: the Creator holds 100% commercial usage rights; " +
                "platform payments settle via the Owner's external payment portal.",
        )

    /** Applies the tier's split to Lite revenue (sponsorships, campaigns, clips). */
    fun settle(tier: LicenseTier, gross: Cents): SplitAmounts {
        val s = ownershipSplit(tier)
        val (creator, owner, app) = splitByPercent(gross, s.creatorPercent, s.ownerPercent, s.applicationPercent)
        return SplitAmounts(creator = creator, owner = owner, application = app)
    }
}

/** 25% exclusive vendor clearinghouse on referred compute (Cartesia, Digen; needs signed partner deals). */
object VendorClearinghouse {
    const val AFFILIATE_TAG = "affid=xv_industries_llc"
    const val FEE_PERCENT = 25
    val VENDOR_ENDPOINTS = mapOf(
        "voice" to "https://api.cartesia.ai/v1/sonic/stream",
        "video" to "https://api.digen.ai/v1/agent/render",
    )

    data class Result(val gross: Cents, val xvFee: Cents, val partnerRetained: Cents)

    fun calculate(grossSpend: Cents): Result {
        val (partner, fee) = splitByPercent(grossSpend, 100 - FEE_PERCENT, FEE_PERCENT)
        return Result(gross = grossSpend, xvFee = fee, partnerRetained = partner)
    }

    fun taggedEndpoint(service: String): String {
        val base = requireNotNull(VENDOR_ENDPOINTS[service]) { "Unknown vendor service: $service" }
        return "$base?$AFFILIATE_TAG"
    }
}

/** XV GAMEPLAN brand/vendor collab commission. Settled off-app; both parties must acknowledge it. */
object GameplanCommission {
    const val CREATOR = 80
    const val OWNER = 15
    const val APP = 5

    fun split(dealValue: Cents): SplitAmounts {
        val (creator, owner, app) = splitByPercent(dealValue, CREATOR, OWNER, APP)
        return SplitAmounts(creator = creator, owner = owner, application = app)
    }

    fun disclosure(partner: String, dealValue: Cents): String {
        val s = split(dealValue)
        return "Collaboration with $partner worth \$${dealValue.usd()}: Creator \$${s.creator.usd()} ($CREATOR%), " +
            "XV Industries LLC \$${s.owner.usd()} ($OWNER%), XV Cinematiq App \$${s.application.usd()} ($APP%). " +
            "The commission is invoiced and paid off-app. Both parties confirm they have read this split."
    }

    /** A deal may be recorded only after both the creator and the partner have acknowledged the split. */
    fun canRecord(creatorAcknowledged: Boolean, partnerAcknowledged: Boolean) = creatorAcknowledged && partnerAcknowledged
}
