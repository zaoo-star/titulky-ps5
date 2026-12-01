package cz.recaption.core

import org.junit.Assert.*
import org.junit.Test

class RemotePlayTest {
    @Test fun reasonFromChiakiOutput() {
        val r = RemotePlay.reason(listOf("[I] Session request", "[E] Session request failed: RP-Application-Reason 0x80108B12"))!!
        assertEquals(0x80108b12L, r.code)
        assertTrue(r.permanent)
        assertTrue(r.text.contains("Remote Play není zapnutý"))
        assertFalse(RemotePlay.reason(0x80108b10L).permanent)
        assertNull(RemotePlay.reason(listOf("Stream ended", "Quit")))
        // poslední kód vyhrává, i bez 0x
        assertEquals(0x80108b10L, RemotePlay.reason(listOf("reason 80108b12", "reason 80108b10"))!!.code)
    }

    @Test fun chiakiHintIsNotSubtitle() {
        assertTrue(RemotePlay.clientHint("Press Ctrl+O to open stream menu"))
        assertTrue(RemotePlay.clientHint("Press L1+R1+D-Pad Up to toggle between regular dpad and dpad touch"))
        assertFalse(RemotePlay.clientHint("Press the button, Jason!"))
        assertFalse(RemotePlay.clientHint("Lucia: Press on, we're almost there."))
    }
}
