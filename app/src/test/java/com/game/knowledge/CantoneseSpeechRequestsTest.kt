package com.game.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CantoneseSpeechRequestsTest {
    @Test fun restartingTheSameLineKeepsOneFetchAndOnlyTheLatestListener() {
        val requests=CantoneseSpeechRequests()
        val heard=mutableListOf<String>()
        val first=requests.submit("a"){heard.add("old")}!!
        val detached=requests.detach()!!
        assertNull(detached.deliver)
        assertNull(requests.submit("a"){heard.add("new")})
        assertFalse(first.cancelled)
        assertTrue(requests.finish(first))
        first.deliver?.invoke(null)
        assertEquals(listOf("new"),heard)
        assertFalse(requests.finish(first))
    }

    @Test fun rapidSelectionChangesSuppressLateCompletionsEvenWhenTheKeyRepeats() {
        val requests=CantoneseSpeechRequests()
        val a=requests.submit("a"){}!!
        val b=requests.submit("b"){}!!
        val again=requests.submit("a"){}!!
        assertTrue(a.cancelled)
        assertTrue(b.cancelled)
        assertFalse(requests.finish(a))
        assertFalse(requests.finish(b))
        assertFalse(again.cancelled)
        assertTrue(requests.finish(again))
    }

    @Test fun leavingOrDisablingSpeechCannotDeliverTheAbandonedLine() {
        val requests=CantoneseSpeechRequests()
        val previous=requests.submit("first"){error("old callback")}!!
        requests.detach()
        assertNull(previous.deliver)
        val second=requests.submit("second"){}!!
        assertFalse(requests.finish(previous))
        requests.cancel()
        assertTrue(second.cancelled)
        assertFalse(requests.finish(second))
        assertTrue(requests.finish(requests.submit("third"){}!!))
    }
}
