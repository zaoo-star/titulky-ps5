package cz.recaption.pc

import cz.recaption.core.GameProfile
import cz.recaption.core.MenuLine
import cz.recaption.core.TvSender

/**
 * Obrazovky menu GTA VI s lištou záložek nahoře (JASON & LUCIA · MAP · BRIEF · PROGRESS – majitel 25. 11. 2026:
 * „tohle bych chtěl taky celé překládat“): když jsou v horním pásu aspoň dvě známé záložky, přečte se celá obrazovka,
 * řádky se spojí do odstavců a každý přeložený odstavec se v TV položí přes svůj originál (zpráva `telefon` s „vedle“ –
 * tmavé pozadí, bílé písmo; panel telefonu a menu nejsou nikdy vidět zároveň). Lišta záložek a ovládání vpravo dole
 * se nepřekládají.
 */
internal class MenuPc(
    private val profil: GameProfile,
    private val preloz: (texty: List<String>, mluvci: List<String?>) -> List<String>,
    private val log: (String) -> Unit,
    private val celyObraz: Boolean = false,
) {
    val zapnuto = celyObraz || profil.id == "gta6"
    private var posledniOcr = 0L
    private var chybiOd: Long? = null

    fun schovej(send: (String) -> Unit) {
        if (shown) send(TvSender.PHONE_HIDE)
        shown = false
        key = ""
        grid = null
        chybiOd = null
    }
    private var checkAt = 0L
    private var key = ""
    private var grid: IntArray? = null
    private val words = HashMap<String, String>()
    /** Při kolísání mezer dát přednost čitelnější variantě. */
    private val stejne = HashMap<String, String>()
    var shown = false
        private set

    fun tick(now: Long, helper: PhoneHelper, send: (String) -> Unit) {
        if (!zapnuto || now - checkAt < (if (celyObraz) 250 else if (shown) 700 else 1500)) return
        checkAt = now
        if (!celyObraz) {
            val horni = helper.telefon(floatArrayOf(0.2f, 0f, 0.8f, 0.12f), 1f) ?: return
            if (horni.lines.count { (l, _) -> jednoduse(l.text) in ZALOZKY } < 2) {
                schovej(send)
                return
            }
        }
        // obsah beze změny (otisk jasu celé obrazovky) → znovu nečíst: celé čtení obrazovky je drahé a brzdilo titulky
        val g = helper.mrizka(floatArrayOf(0f, 0f, 1f, 1f), 24, 16)
        // Drobné změny textu mohou uniknout mřížce.
        if (chybiOd == null && now - posledniOcr < 2000 && !cz.recaption.core.PhoneScreen.changed(grid, g, 8)) return
        val cele = helper.telefon(floatArrayOf(0f, 0f, 1f, 1f), 1f)
        if (cele == null) {
            if (chybiOd == null) chybiOd = now
            if (now - (chybiOd ?: now) >= 500) schovej(send)
            return
        }
        grid = g
        posledniOcr = now
        val w = cele.w.toFloat(); val h = cele.h.toFloat()
        val radky = cele.lines.map { it.first }.filter { l ->
            l.text.count { it.isLetter() } >= 2 && (celyObraz ||
                (jednoduse(l.text) !in ZALOZKY && l.top > h * 0.09f &&
                !(l.left > w * 0.8f && l.top > h * 0.88f) && jednoduse(l.text) !in TLACITKA))
        }
        if (radky.isEmpty()) {
            if (shown && chybiOd == null) {
                chybiOd = now
                return
            }
            if (shown) schovej(send) else chybiOd = null
            return
        }
        chybiOd = null
        val odstavce = seskup(radky, w, h).map { (t, b) ->
            val id = t.filterNot { it.isWhitespace() }
            val stare = stejne[id]
            if (stare == null || (' ' !in stare && ' ' in t)) stejne[id] = t
            stejne.getValue(id) to b
        }
        val k = odstavce.joinToString("|") { (t, b) -> t + ":" + b.joinToString { (it * 200).toInt().toString() } }
        if (k == key && shown) return
        val chybi = odstavce.map { it.first }.filter { it !in words && pevne(it) == null }.distinct()
        if (chybi.isNotEmpty()) {
            if (words.size > 2000) words.keys.retainAll(odstavce.map { it.first }.toSet())
            if (stejne.size > 2000) stejne.clear()
            val out = try { preloz(chybi, chybi.map { null }) } catch (_: Exception) { emptyList() }
            chybi.forEachIndexed { i, t -> out.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { words[t] = it } }
        }
        key = if (chybi.all { it in words }) k else ""
        val vyska = radky.map { it.bottom - it.top }.sorted().let { if (it.isEmpty()) 24 else it[it.size / 2] }
        val px = (vyska * 1080f / h * 0.8f).toInt().coerceIn(14, 48)
        send(zprava(sloucit(odstavce.map { (t, b) -> (pevne(t) ?: words[t] ?: t) to b }, MAX_KUSU), px))
        shown = true
        log("MENU " + odstavce.joinToString(" ¦ ") { (t, _) -> t.take(60) + " → " + (pevne(t) ?: words[t] ?: "").take(60) }.take(700))
    }

    /** Řádky pod sebou se stejným levým okrajem a malou mezerou = jeden odstavec (víceřádkový popis). */
    private fun seskup(radky: List<MenuLine>, w: Float, h: Float): List<Pair<String, FloatArray>> {
        val out = ArrayList<Pair<StringBuilder, IntArray>>()
        for (l in radky.sortedWith(compareBy({ it.top }, { it.left }))) {
            val lh = l.bottom - l.top
            val p = out.lastOrNull { (_, b) -> kotlin.math.abs(b[0] - l.left) < w * 0.02f && l.top - b[3] in -lh / 2..lh }
            if (p != null) {
                p.first.append(' ').append(l.text.trim())
                p.second[1] = minOf(p.second[1], l.top); p.second[2] = maxOf(p.second[2], l.right); p.second[3] = maxOf(p.second[3], l.bottom)
            } else out += StringBuilder(l.text.trim()) to intArrayOf(l.left, l.top, l.right, l.bottom)
        }
        return out.map { (t, b) -> t.toString() to floatArrayOf(b[0] / w, b[1] / h, b[2] / w, b[3] / h) }
    }

    /**
     * TV ukáže přes text nejvýš [max] kousků – dřív se další odstavce prostě zahodily (dlouhý seznam v Brief). Teď se
     * spojí sousední odstavce pod sebou ve stejném sloupci (nejmenší mezera napřed), nic se neztratí.
     */
    private fun sloucit(items: List<Pair<String, FloatArray>>, max: Int): List<Pair<String, FloatArray>> {
        val l = items.map { it.first to it.second.copyOf() }.toMutableList()
        while (l.size > max) {
            var best = -1; var bestI = -1; var bestJ = -1; var bestGap = Float.MAX_VALUE
            for (i in l.indices) for (j in l.indices) {
                if (i == j) continue
                val a = l[i].second; val b = l[j].second
                val gap = b[1] - a[3]
                if (gap < -0.005f) continue
                // stejný sloupec (levé okraje blízko) má přednost před čímkoli jiným
                val sloupec = kotlin.math.abs(a[0] - b[0]) < 0.03f
                val cena = gap + (if (sloupec) 0f else 1f)
                if (cena < bestGap) { bestGap = cena; bestI = i; bestJ = j; best = 1 }
            }
            if (best < 0) { // nic pod sebou – spoj poslední dva
                bestI = l.size - 2; bestJ = l.size - 1
            }
            val a = l[bestI]; val b = l[bestJ]
            val box = floatArrayOf(minOf(a.second[0], b.second[0]), minOf(a.second[1], b.second[1]),
                maxOf(a.second[2], b.second[2]), maxOf(a.second[3], b.second[3]))
            val spojene = (a.first + "\n" + b.first) to box
            l.removeAt(maxOf(bestI, bestJ)); l.removeAt(minOf(bestI, bestJ))
            l.add(minOf(bestI, bestJ), spojene)
        }
        return l
    }

    private fun zprava(items: List<Pair<String, FloatArray>>, px: Int): String {
        val z = items.joinToString(",") { (t, b) ->
            val m = b.joinToString(",") { String.format(java.util.Locale.ROOT, "%.4f", it.coerceIn(0f, 1f)) }
            "{\"text\":${TvSender.json(t)},\"misto\":[$m]}"
        }
        return "{\"typ\":\"telefon\",\"rezim\":\"pres\",\"vedle\":true,\"pismo\":$px,\"zpravy\":[$z]}"
    }

    /** Pevný překlad krátkých položek menu (překladač je překládá doslova: „Objective Text“ → „Objektivní text“). */
    private fun pevne(t: String): String? = PEVNE[jednoduse(t)]

    private companion object {
        /** Kolik kousků přes text TV ukáže (`SubtitleOverlay.showPhoneOver`). */
        const val MAX_KUSU = 10
        fun jednoduse(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
        val PEVNE = mapOf("all" to "Vše", "dialogue" to "Dialogy", "helptext" to "Nápověda", "objectivetext" to "Úkoly",
            "map" to "Mapa", "brief" to "Přehled", "progress" to "Postup", "stats" to "Statistiky", "settings" to "Nastavení",
            "norecententriestodisplayhere" to "Žádné nedávné záznamy", "missions" to "Mise", "activities" to "Aktivity",
            "contacts" to "Kontakty", "legend" to "Legenda")
        /** Záložky horní lišty obrazovek mapy / deníku a menu pauzy GTA VI. */
        val ZALOZKY = setOf("jasonlucia", "jason", "lucia", "map", "brief", "progress", "stats", "settings", "gallery",
            "online", "store", "game", "photos", "collectibles", "help")
        /** Ovládání (vpravo dole) – nepřekládá se. */
        val TLACITKA = setOf("exit", "back", "select", "scroll", "zoom", "waypoint", "legend", "navigate", "close")
    }
}
