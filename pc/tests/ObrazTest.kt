package cz.recaption.pc

import cz.recaption.core.GameProfiles
import cz.recaption.core.MenuLine
import cz.recaption.core.OcrLine
import cz.recaption.core.Picked
import cz.recaption.core.TvSender
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ObrazTest {
    @Test fun neztratitDokoncenyPrekladPriPomalemCteni() {
        val prijato = java.util.concurrent.CountDownLatch(1)
        val zacalo = java.util.concurrent.CountDownLatch(1)
        DialogPreklady<String>().use { dialog ->
            dialog.zadej("Stop!") {
                check(zacalo.await(3, java.util.concurrent.TimeUnit.SECONDS))
                "Stůj!"
            }
            val vcas = dialog.cti({
                zacalo.countDown()
                prijato.await(3, java.util.concurrent.TimeUnit.SECONDS)
            }) { text, preklad ->
                assertEquals("Stop!", text)
                assertEquals("Stůj!", preklad)
                prijato.countDown()
            }
            assertTrue(vcas)
            assertEquals(null, dialog.text)
        }
    }

    @Test fun oddelitDialogOdOkoli() {
        val veta = OcrLine("Worker: Stop!", 822, 889, 1099, 919)
        val hud = OcrLine("品品", 181, 967, 200, 983)
        assertEquals(listOf(veta), radkyDialogu(listOf(veta, hud)))
        val napis = Picked("PARTSBOUGHT SULD AYMAN'S WORLS", 2, bottom = 174)
        assertTrue(napisVeScene(napis, 667, 1001))
        assertTrue(!napisVeScene(napis.copy(text = "GET OUT!"), 667, 1001))
        assertTrue(!napisVeScene(napis.copy(text = "GET OUT NOW", bottom = 252), 667, 1001))
    }

    @Test fun stejnaVetaVJinemKontextu() {
        val pamet = PametDavky(2)
        val veta = listOf("Right.")
        pamet.uloz(veta, "Which direction?", listOf("Doprava."))
        pamet.uloz(veta, "Do you agree?", listOf("Přesně."))
        assertEquals(null, pamet.najdi(veta, null))
        assertEquals(listOf("Přesně."), pamet.najdi(veta, "Do you agree?"))
        pamet.uloz(veta, "Do you agree?", listOf(""))
        pamet.uloz(veta, null, listOf("Dobře."))
        assertEquals(null, pamet.najdi(veta, "Which direction?"))
        assertEquals(listOf("Přesně."), pamet.najdi(veta, "Do you agree?"))
    }

    @Test fun obrazBezZalozek() {
        var radky = listOf(MenuLine("Level 1", 10, 5, 120, 25, 255))
        var cteni = 0
        val helper = object : PhoneHelper {
            override fun rozmer() = null
            override fun pixely(box: FloatArray) = null
            override fun mrizka(box: FloatArray, cols: Int, rows: Int) = IntArray(cols * rows)
            override fun telefon(box: FloatArray, zvetseni: Float?): PhoneCrop {
                assertTrue(box.contentEquals(floatArrayOf(0f, 0f, 1f, 1f)))
                cteni++
                return PhoneCrop(radky.map { it to intArrayOf() }, 1920, 1080, 1L)
            }
        }
        val preklady = mutableListOf<String>()
        val zpravy = mutableListOf<String>()
        val obraz = MenuPc(GameProfiles.of(null), { t, _ -> preklady.addAll(t); t }, {}, true)
        fun tick(t: Long) = obraz.tick(t, helper) { zpravy.add(it) }
        tick(3000)
        tick(3500)
        assertEquals(1, cteni)
        radky = listOf(radky.single().copy(top = 500, bottom = 520))
        tick(5100)
        assertEquals(2, zpravy.distinct().size)
        radky = listOf(radky.single().copy(text = "Level 2"))
        tick(7200)
        assertEquals(listOf("Level 1", "Level 2"), preklady)
        radky = emptyList()
        tick(9300)
        assertTrue(obraz.shown)
        tick(9600)
        assertEquals(TvSender.PHONE_HIDE, zpravy.last())
        radky = listOf(MenuLine("Findthekey", 10, 5, 120, 25, 255))
        tick(9900)
        radky = listOf(radky.single().copy(text = "Find the key"))
        tick(12000)
        assertEquals("Find the key", preklady.last())
        radky = listOf(radky.single().copy(text = "Findthekey"))
        tick(14100)
        assertEquals(4, preklady.size)
    }
}
