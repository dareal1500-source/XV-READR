package com.example.xvcinematiq

import com.example.xvcinematiq.domain.OwnerAccess
import com.example.xvcinematiq.domain.OwnerPayouts
import org.junit.Assert.*
import org.junit.Test

class OwnerTest {
    @Test fun passcodeIsHashedAndVerified() {
        val salt = OwnerAccess.newSalt()
        val h = OwnerAccess.hash("150015", salt)
        assertFalse(h.contains("150015"))
        assertTrue(OwnerAccess.verify("150015", salt, h))
        assertFalse(OwnerAccess.verify("150016", salt, h))
        assertFalse(OwnerAccess.verify("150015", salt, ""))
    }

    @Test fun weakPasscodesRejected() {
        assertFalse(OwnerAccess.isValidNew("12345"))
        assertFalse(OwnerAccess.isValidNew("111111"))
        assertFalse(OwnerAccess.isValidNew("abcdef"))
        assertTrue(OwnerAccess.isValidNew("150015"))
    }

    @Test fun ownerBalanceIsOwnerPlusApp() {
        assertEquals("60.00", OwnerPayouts.ownerBalance(5000, 1000).usd())
        assertTrue(OwnerPayouts.STRIPE_PAYOUT_SETTINGS.startsWith("https://dashboard.stripe.com"))
    }
}
