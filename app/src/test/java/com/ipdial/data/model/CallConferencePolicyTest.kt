package com.ipdial.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallConferencePolicyTest {

    @Test
    fun buildMultiCallSummary_handlesConferenceAndMultiCallStates() {
        val single = MultiCallState(
            participants = listOf(
                ConferenceParticipant(id = "1", displayName = "Alice", number = "101")
            ),
            isConference = false
        )
        assertEquals("", CallConferencePolicy.buildMultiCallSummary(single))

        val twoUnmerged = MultiCallState(
            participants = listOf(
                ConferenceParticipant(id = "1", displayName = "Alice", number = "101"),
                ConferenceParticipant(id = "2", displayName = "Bob", number = "102", isOnHold = true)
            ),
            isConference = false
        )
        assertEquals("2 calls active • Ready to merge", CallConferencePolicy.buildMultiCallSummary(twoUnmerged))

        val merged = twoUnmerged.copy(isConference = true)
        assertEquals("Conference (2 callers)", CallConferencePolicy.buildMultiCallSummary(merged))
    }

    @Test
    fun canMergeCalls_requiresTwoConfirmedParticipantsWhenNotYetMerged() {
        val dialingSecond = listOf(
            ConferenceParticipant(id = "1", displayName = "Alice", number = "101", state = CallState.CONFIRMED),
            ConferenceParticipant(id = "2", displayName = "Bob", number = "102", state = CallState.CALLING)
        )
        assertFalse(CallConferencePolicy.canMergeCalls(dialingSecond, isAlreadyFullConference = false))

        val bothConfirmed = listOf(
            ConferenceParticipant(id = "1", displayName = "Alice", number = "101", state = CallState.CONFIRMED),
            ConferenceParticipant(id = "2", displayName = "Bob", number = "102", state = CallState.CONFIRMED, isOnHold = true)
        )
        assertTrue(CallConferencePolicy.canMergeCalls(bothConfirmed, isAlreadyFullConference = false))
        assertFalse(
            CallConferencePolicy.canMergeCalls(
                bothConfirmed.map { it.copy(isOnHold = false) },
                isAlreadyFullConference = true
            )
        )
    }

    @Test
    fun canSwapTwoCalls_disabledDuringConferenceAndEnabledForTwoLegs() {
        val participants = listOf(
            ConferenceParticipant(id = "1", displayName = "Alice", number = "101", state = CallState.CONFIRMED),
            ConferenceParticipant(id = "2", displayName = "Bob", number = "102", state = CallState.CONFIRMED, isOnHold = true)
        )
        assertTrue(CallConferencePolicy.canSwapTwoCalls(participants, isConference = false))
        assertFalse(CallConferencePolicy.canSwapTwoCalls(participants, isConference = true))
    }
}
