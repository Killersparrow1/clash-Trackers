package com.killersparrow1.clashtrackers.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeveloperGateTest {
    // RFC 6238 test secret "12345678901234567890" in base32.
    private val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    @Test
    fun matchesTheRfcVector() {
        // At 59 s the RFC gives 94287082; the 6 digit code is its last six digits.
        assertEquals("287082", DeveloperGate.code(DeveloperGate.decodeBase32(secret)!!, 1))
    }

    @Test
    fun acceptsTheCurrentWindowAndItsNeighboursOnly() {
        assertTrue(DeveloperGate.accepts(secret, "287082", 59_000))
        assertTrue(DeveloperGate.accepts(secret, "287082", 59_000 + 30_000))
        assertFalse(DeveloperGate.accepts(secret, "287082", 59_000 + 120_000))
    }

    @Test
    fun rejectsBadInputAndAnEmptySecret() {
        assertFalse(DeveloperGate.accepts(secret, "12345", 59_000))
        assertFalse(DeveloperGate.accepts(secret, "abcdef", 59_000))
        assertFalse(DeveloperGate.accepts("", "287082", 59_000))
        assertFalse(DeveloperGate.accepts("not base32!", "287082", 59_000))
    }
}
