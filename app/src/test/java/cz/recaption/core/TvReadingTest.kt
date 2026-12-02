package cz.recaption.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Titulky PS5 (2. 12. 2026): čtení textu na PC jde přepnout i z TV – zpráva PC → TV a žádost TV → PC. */
class TvReadingTest {
    @Test fun pcPosilaCteni() {
        val m = TvSettings.message(90, 22, true, ScreenLayout.Position.ABOVE_TEXT, false, reading = "vse")
        assertTrue(m.endsWith(",\"cteni\":\"vse\"}"))
        assertEquals(PcMessage.Settings("vse"), PcMessage.parse(m))
        // bez čtení (Android v telefonu) ani pole, a nepovolená hodnota se nepošle
        assertFalse(TvSettings.message(90, 22, true, ScreenLayout.Position.ABOVE_TEXT, false).contains("cteni"))
        assertFalse(TvSettings.message(90, 22, true, ScreenLayout.Position.ABOVE_TEXT, false, reading = "x").contains("cteni"))
        assertEquals(PcMessage.Settings(null), PcMessage.parse("{\"typ\":\"nastaveni\",\"cteni\":\"nesmysl\"}"))
    }

    @Test fun tvZadaOZmenu() {
        for (r in TvSettings.READINGS) assertEquals(TvSettings.Change.Reading(r), TvSettings.parse(PcMessage.readingChange(r)))
        assertNull(TvSettings.parse("{\"typ\":\"zmen\",\"klic\":\"cteni\",\"hodnota\":\"rychle\"}"))
        assertNull(TvSettings.parse("{\"typ\":\"zmen\",\"klic\":\"cteni\",\"hodnota\":1}"))
    }
}
