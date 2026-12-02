package cz.recaption.core

import org.junit.Assert.*
import org.junit.Test

/** Části telefonu z PC do Android TV (stejná zpráva jako pro LG / Samsung) a „…“ při načítání. */
class PhonePartsWireTest {
    @Test fun phoneMessageRoundTrip() {
        val json = TvSender.phoneMessage("Vicki, Jason, Lucia", listOf("Platnost vypršela" to 's', "díky" to 'p', "Ještě jednou díky" to 'l'),
            floatArrayOf(0.1f, 0.1f, 0.3f, 0.8f), 22, 92, podnadpis = "3 členové",
            druhy = listOf("stitek", null, "neznamy"), od = listOf(null, null, "Vicki"), nacita = true)
        assertTrue(json.contains("\"podnadpis\":\"3 členové\""))
        assertTrue(json.contains("\"nacita\":true"))
        assertFalse("neznámý druh se neposílá", json.contains("neznamy"))
        val m = PcMessage.parse(json) as PcMessage.Phone
        assertEquals("3 členové", m.subtitle)
        assertEquals(listOf("stitek", null, null), m.kinds)
        assertEquals(listOf(null, null, "Vicki"), m.senders)
        assertTrue(m.loading)
        // bez částí jako dřív
        val old = PcMessage.parse(TvSender.phoneMessage("Lucia", listOf("Ahoj" to 'l'), floatArrayOf(0.1f, 0.1f, 0.3f, 0.8f), 22, 92)) as PcMessage.Phone
        assertNull(old.subtitle); assertFalse(old.loading); assertEquals(listOf<String?>(null), old.kinds)
    }

    @Test fun loadingWhileConversationGrows() {
        val l = PhoneLoading()
        assertFalse(l.shown("Donnie", 40, 0)); assertFalse(l.on)
        assertTrue(l.shown("Donnie", 90, 1500)); assertTrue(l.on)          // přibyly zprávy do 5 s → „…“
        assertFalse(l.read(false, false, 2000))
        assertTrue(l.read(false, false, 4500)); assertFalse(l.on)          // 2 čtení beze změny a 2,5 s → pryč
        l.shown("Donnie", 120, 5000); assertTrue(l.on)
        assertTrue(l.tick(5000 + PhoneLoading.MAX_MS)); assertFalse(l.on)  // pojistka
        assertFalse(l.shown("Lucia", 200, 20000))                          // jiná konverzace → ne
    }
}
