package cz.recaption.pc

import cz.recaption.core.OcrLine
import cz.recaption.core.Picked
import cz.recaption.core.TextLogic

// Dva chybně přečtené znaky v HUD nesmějí zahodit anglickou repliku uprostřed.
internal fun radkyDialogu(radky: List<OcrLine>) = radky.filterNot { TextLogic.looksForeign(it.text) }

// GTA VI má spodní okraj dialogu kolem 92 % výšky. Velké nápisy nad dialogem
// bez mluvčího a koncové interpunkce bývají vývěsní štíty v herní scéně.
internal fun napisVeScene(v: Picked, y0: Int, h: Int): Boolean {
    if (v.bottom < 0 || y0 + v.bottom >= h * 0.86 || v.text.isBlank()) return false
    val t = v.text.trim()
    return t.none { it.isLowerCase() || it == ':' } && t.count { it.isLetter() } >= 7 &&
        t.last().isLetterOrDigit() && !TextLogic.hasChoices(t)
}
