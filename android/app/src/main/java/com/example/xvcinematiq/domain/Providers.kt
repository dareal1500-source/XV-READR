package com.example.xvcinematiq.domain

/** One of the two API providers the owner settles on, with its wholesale cost per customer key bundle. */
data class ApiProvider(val name: String, val category: String, val wholesalePerKey: Cents)

/**
 * Owner dual-provider procurement. The customer pays one flat price per key bundle:
 * combined wholesale cost + 50%. The contract is locked for 36 months, then renegotiated
 * for a wholesale rate at least 15% lower; the customer's flat price stays the same.
 */
data class ProviderContract(
    val providers: List<ApiProvider>,
    val lockedAtMonth: Int? = null,
) {
    init {
        require(providers.size <= MAX_PROVIDERS) { "Settle on at most $MAX_PROVIDERS providers" }
    }

    val isTwoProviderContractLocked: Boolean get() = lockedAtMonth != null
    val combinedWholesale: Cents get() = providers.fold(Cents(0)) { acc, p -> acc + p.wholesalePerKey }

    /** Flat customer price = combined wholesale x 1.50, rounded up to the cent. */
    val customerFlatPrice: Cents get() = Cents((combinedWholesale.value * 3 + 1) / 2)

    fun lock(currentMonth: Int): ProviderContract {
        require(providers.size == MAX_PROVIDERS) { "Pick exactly $MAX_PROVIDERS providers before locking" }
        require(!isTwoProviderContractLocked) { "Contract already locked" }
        return copy(lockedAtMonth = currentMonth)
    }

    fun monthsUntilRenegotiation(currentMonth: Int): Int? =
        lockedAtMonth?.let { (it + TERM_MONTHS - currentMonth).coerceAtLeast(0) }

    fun renegotiationDue(currentMonth: Int): Boolean = monthsUntilRenegotiation(currentMonth) == 0

    /** Highest new combined wholesale the owner should accept at Month 36 (at least 15% lower). */
    val renegotiationTargetWholesale: Cents
        get() = Cents(combinedWholesale.value * (100 - MIN_REDUCTION_PERCENT) / 100)

    /** True if [newCombinedWholesale] meets the at-least-15%-lower rule. */
    fun meetsRenegotiationTarget(newCombinedWholesale: Cents): Boolean =
        newCombinedWholesale.value <= renegotiationTargetWholesale.value

    /** Owner margin per bundle after renegotiation (customer price unchanged). */
    fun marginAfter(newCombinedWholesale: Cents): Cents = customerFlatPrice - newCombinedWholesale

    companion object {
        const val MAX_PROVIDERS = 2
        const val TERM_MONTHS = 36
        const val MIN_REDUCTION_PERCENT = 15
        const val MARKUP_PERCENT = 50
    }
}

object ProviderRfp {
    const val OFFER_SHEET_EMAIL = "XVINDUSTRIESLLC@GMAIL.COM"

    fun subject() = "Enterprise / reseller API partnership request - XV Cinematiq (XV Industries LLC)"

    fun body(needs: List<String>, campaignSummary: String?): String = buildString {
        appendLine("Hello,")
        appendLine()
        appendLine("XV Industries LLC is building XV Cinematiq, an AI video studio app powered by the XV DYNO Master Engine.")
        appendLine("We are selecting two API providers and would like your offer sheet. We need:")
        needs.forEachIndexed { i, n -> appendLine("${i + 1}. $n") }
        appendLine("- Volume / reseller pricing, a sub-account or key per customer, usage reporting per key.")
        appendLine("- A ${ProviderContract.TERM_MONTHS}-month agreement with a rate review at the end of the term.")
        if (!campaignSummary.isNullOrBlank()) {
            appendLine()
            appendLine("Current campaign results: $campaignSummary")
        }
        appendLine()
        appendLine("If interested, please send your offer sheet to $OFFER_SHEET_EMAIL.")
        appendLine()
        appendLine("Marc Liggins, Owner, XV Industries LLC")
    }
}
