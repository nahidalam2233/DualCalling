package com.ipdial.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallBlockMatcherTest {

    @Test
    fun normalizeNumber_preservesLeadingPlusAndStripsFormatting() {
        assertEquals("+8801712345678", CallBlockMatcher.normalizeNumber("+880 1712-345678"))
        assertEquals("01712345678", CallBlockMatcher.normalizeNumber("01712 345 678"))
        assertEquals("anonymous", CallBlockMatcher.normalizeNumber(" Anonymous "))
    }

    @Test
    fun matchesEntry_exactMatchesFormattedAndInternationalVariants() {
        val rule = BlockedNumber(id = "r1", number = "01712345678", isPrefix = false)

        assertTrue(CallBlockMatcher.matchesEntry("01712345678", rule))
        assertTrue(CallBlockMatcher.matchesEntry("+880 1712-345678", rule))
        assertTrue(CallBlockMatcher.matchesEntry("8801712345678", rule))
        assertFalse(CallBlockMatcher.matchesEntry("01712345679", rule))
    }

    @Test
    fun matchesEntry_prefixMatchesLocalAndCountryPrefixedNumbers() {
        val localPrefix = BlockedNumber(id = "p1", number = "0171", isPrefix = true)
        val intlPrefix = BlockedNumber(id = "p2", number = "+88018", isPrefix = true)

        assertTrue(CallBlockMatcher.matchesEntry("01712345678", localPrefix))
        assertTrue(CallBlockMatcher.matchesEntry("+8801712345678", localPrefix))
        assertFalse(CallBlockMatcher.matchesEntry("+8801912345678", localPrefix))

        assertTrue(CallBlockMatcher.matchesEntry("01812345678", intlPrefix))
        assertTrue(CallBlockMatcher.matchesEntry("+8801812345678", intlPrefix))
        assertFalse(CallBlockMatcher.matchesEntry("01712345678", intlPrefix))
    }

    @Test
    fun matchesEntry_handlesNonDigitSipUsernames() {
        val exactSip = BlockedNumber(id = "s1", number = "telemarketer", isPrefix = false)
        val prefixSip = BlockedNumber(id = "s2", number = "spam", isPrefix = true)

        assertTrue(CallBlockMatcher.matchesEntry("Telemarketer", exactSip))
        assertFalse(CallBlockMatcher.matchesEntry("telemarketer2", exactSip))
        assertTrue(CallBlockMatcher.matchesEntry("spam-bot-9", prefixSip))
    }

    @Test
    fun isBlocked_respectsUnknownCallerToggle() {
        val emptyList = emptyList<BlockedNumber>()

        assertFalse(
            CallBlockMatcher.isBlocked(
                rawNumber = "Anonymous",
                displayName = "Anonymous",
                blockedList = emptyList,
                blockUnknownCallers = false
            )
        )
        assertTrue(
            CallBlockMatcher.isBlocked(
                rawNumber = "Anonymous",
                displayName = "",
                blockedList = emptyList,
                blockUnknownCallers = true
            )
        )
        assertTrue(
            CallBlockMatcher.isBlocked(
                rawNumber = "",
                displayName = "Restricted",
                blockedList = emptyList,
                blockUnknownCallers = true
            )
        )
        assertFalse(
            CallBlockMatcher.isBlocked(
                rawNumber = "01712345678",
                displayName = "Friend",
                blockedList = emptyList,
                blockUnknownCallers = true
            )
        )
    }

    @Test
    fun findMatchingRule_fallsBackToDisplayNameWhenRawNumberIsBlank() {
        val rule = BlockedNumber(id = "r1", number = "01911223344", label = "Spam", isPrefix = false)
        val matched = CallBlockMatcher.findMatchingRule(
            rawNumber = "",
            displayName = "+8801911223344",
            blockedList = listOf(rule)
        )
        assertNotNull(matched)
        assertEquals("r1", matched?.id)

        val unmatched = CallBlockMatcher.findMatchingRule(
            rawNumber = "01800000000",
            displayName = "+8801911223344",
            blockedList = listOf(rule)
        )
        assertNull(unmatched)
    }
}
