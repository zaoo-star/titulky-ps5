package cz.recaption.core

import org.junit.Assert.*
import org.junit.Test

class DeeplContextTest {
    @Test fun previousLinesOfConversation() {
        val c = DeeplContext()
        assertNull(c.before("Hi", 0))
        c.add("You gotta tip him out", 1000)
        c.add("or he won't let you on stage.", 3000)
        assertEquals("You gotta tip him out\nor he won't let you on stage.", c.before("Stage fee is fifty.", 4000))
        c.add("Stage fee is fifty.", 4000)
        // nejvýš MAX posledních, ne ta sama
        assertEquals("or he won't let you on stage.\nStage fee is fifty.", c.before("Fine.", 5000))
        assertEquals("or he won't let you on stage.", c.before("Stage fee is fifty.", 5000))
        // po pauze nový rozhovor
        assertNull(c.before("Later.", 4000 + DeeplContext.GAP_MS + 1))
    }

    @Test fun contextInRequestOnlyWhenGiven() {
        assertFalse(Deepl.requestJson(listOf("Hi"), "CS").contains("context"))
        val j = Deepl.requestJson(listOf("Hi"), "CS", context = "Line \"one\"\nLine two")
        assertTrue(j.contains("\"context\":\"Line \\\"one\\\"\\nLine two\""))
        assertTrue(j.endsWith("}"))
    }
}
