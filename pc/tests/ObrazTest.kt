package cz.recaption.pc

import cz.recaption.core.GameProfiles
import cz.recaption.core.MenuLine
import cz.recaption.core.TvSender
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ObrazTest {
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
        assertEquals(TvSender.PHONE_HIDE, zpravy.last())
    }
}
