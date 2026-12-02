package cz.recaption.core

import org.junit.Assert.*
import org.junit.Test

/** Části konverzace podle záznamů majitele z 26. 11. 2026 (GTA VI). */
class PhonePartsTest {
    private fun read(title: String?, paras: List<String>, sides: String, attach: List<Boolean>? = null) =
        PhoneRead(paras, 0.4f, 0.1f, 0.6f, 0.9f, sides.toList(), title, attach = attach ?: paras.map { false })

    @Test fun groupChatMembersAndSenders() {
        // „Vicki,Jason,Lucia → Vicki, Jason, Lucia ¦ 3 Members ¦ sweet.thx ¦ Vicki ¦ thanks again for everything…“
        val r = read("Vicki,Jason,Lucia", listOf("3 Members", "sweet.thx", "Vicki", "thanks again for everything guys."), "spll")
        val p = PhoneParts.of(r)
        assertEquals(3, p.members)
        assertEquals(listOf("clenove", null, "odesilatel", null), p.kinds)
        assertEquals("Vicki", p.senders[3])
        assertTrue(p.hidden(0) && p.hidden(2) && !p.hidden(3))
        assertEquals("3 členové", p.subtitle("cs"))
        assertEquals("7 členů", p.copy(members = 7).subtitle("cs"))
        assertEquals("1 člen", p.copy(members = 1).subtitle("cs"))
    }

    @Test fun membersMergedIntoTitle() {
        val p = PhoneParts.of(read("Cal,Jason,Lucia 3Members", listOf("You guys still alive? CALL"), "l"))
        assertEquals("Cal,Jason,Lucia", p.title)
        assertEquals(3, p.members)
        assertEquals(listOf<String?>(null), p.kinds)
    }

    @Test fun oneWordMessageIsNotSender() {
        // jednoslovná zpráva nad další příchozí zprávou ve skupině – není to člen z nadpisu
        val p = PhoneParts.of(read("Vicki,Jason,Lucia", listOf("Okay", "See you there"), "ll"))
        assertEquals(listOf<String?>(null, null), p.kinds)
        // ani v rozhovoru dvou lidí (bez skupiny) se jméno nehledá
        assertEquals(listOf<String?>(null, null), PhoneParts.of(read("Donnie", listOf("Donnie", "Left you another package"), "ll")).kinds)
    }

    @Test fun systemLabels() {
        val p = PhoneParts.of(read("Donnie", listOf("Map Pin Expired", "I'll smooth this shit over.", "Good luck", "Cal started a group chat"), "llps"))
        assertEquals(listOf("stitek", null, null, "stitek"), p.kinds)
        assertNull(p.members)
        assertFalse(p.group)
    }

    @Test fun articleByline() {
        val p = PhoneParts.of(read(null, listOf("Bodies Found in Trunk", "By Rusty Travers", "Police are investigating a grisly discovery…"), "sss"))
        assertEquals(listOf("nadpis", "podpis", null), p.kinds)
        assertEquals("Autor: Rusty Travers", PhoneParts.byline("By Rusty Travers", "cs"))
        // „By the pier“ v konverzaci podpis není
        assertEquals(listOf<String?>(null), PhoneParts.of(read("Lucia", listOf("By the pier"), "l")).kinds)
    }
}
