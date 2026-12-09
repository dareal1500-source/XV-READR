package com.example.xvcinematiq.domain

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Owner-only "Motherboard" access. Hidden from customers; unlocked with an owner passcode.
 * Only a salted SHA-256 hash of the passcode is stored on the device.
 */
object OwnerAccess {
    const val MIN_LENGTH = 6

    fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    fun hash(passcode: String, salt: String): String {
        var d = (salt + passcode).toByteArray()
        repeat(10_000) { d = MessageDigest.getInstance("SHA-256").digest(d) }
        return d.joinToString("") { "%02x".format(it) }
    }

    fun isValidNew(passcode: String) = passcode.length >= MIN_LENGTH && passcode.all(Char::isDigit) && passcode.toSet().size > 1

    fun verify(passcode: String, salt: String, storedHash: String) = storedHash.isNotEmpty() && hash(passcode, salt) == storedHash
}

/**
 * Owner payouts. Bank routing and account numbers are never entered into or stored by the app:
 * the owner adds them in the payment processor (Stripe), which pays out to that account.
 */
object OwnerPayouts {
    const val STRIPE_PAYOUT_SETTINGS = "https://dashboard.stripe.com/settings/payouts"
    const val STRIPE_BALANCE = "https://dashboard.stripe.com/balance/overview"
    const val INSTANT_PAYOUTS_NOTE =
        "Stripe Instant Payouts can send your available balance to an eligible debit card or bank account within minutes, for a small fee. Standard payouts are free and arrive in about 2 business days."

    /** What the owner is owed from the ledger: owner share + app treasury share. */
    fun ownerBalance(ownerCents: Long, appCents: Long) = Cents(ownerCents + appCents)
}
