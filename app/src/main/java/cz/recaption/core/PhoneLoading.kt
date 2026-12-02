package cz.recaption.core

/**
 * (Převzato z ReCaption 1.4.3, ReCaptionAS/ReCaption, AGPL-3.0, do Titulky PS5 2. 12. 2026.)
 * Konverzace v telefonu se ještě načítá (od 1.4.3, přání majitele 29. 11. 2026): hra zprávy v otevřené konverzaci přidává
 * postupně (dávka 32RE-T9AD: 7 → 17 řádků za ~14 s) a překlad naskakuje po kouscích. Dokud obsah roste, ukáže se u panelu
 * nenápadně „…“; jakmile se konverzace ustálí, zmizí. Nikdy nesvítí pořád: bez další změny nejdéle [MAX_MS].
 *
 * [shown] volá služba po každém ukázání nového obsahu (počet znaků originálu), [read] po každém čtení
 * (změna / čeká na ustálení / beze změny), [hidden] po schování panelu. [on] = ukázat indikaci.
 */
class PhoneLoading {
    var on = false; private set
    private var lastChars = -1
    private var lastTitle: String? = null
    private var changedAt = 0L
    private var sameReads = 0

    /** Ukázaný nový obsah; vrací true, když se změnilo [on]. */
    fun shown(title: String?, chars: Int, now: Long): Boolean {
        val same = lastChars >= 0 && title == lastTitle
        val growing = same && chars > lastChars && now - changedAt <= GROW_MS
        lastChars = chars; lastTitle = title; changedAt = now; sameReads = 0
        return set(growing || (on && same))
    }

    /** Čtení: [changed] nový obsah, [waiting] obsah se mění a čeká na ustálení. Vrací true, když se změnilo [on]. */
    fun read(changed: Boolean, waiting: Boolean, now: Long): Boolean {
        if (changed) return false
        if (waiting) { sameReads = 0; return false }
        sameReads++
        if (!on) return false
        return if (now - changedAt >= MAX_MS || (sameReads >= STABLE_READS && now - changedAt >= STABLE_MS)) set(false) else false
    }

    fun hidden(): Boolean { lastChars = -1; lastTitle = null; sameReads = 0; return set(false) }

    /** Pojistka i bez čtení (telefon zavřený, čtení stojí): po [MAX_MS] od poslední změny zhasne. */
    fun tick(now: Long): Boolean = if (on && now - changedAt >= MAX_MS) set(false) else false

    private fun set(v: Boolean): Boolean { if (on == v) return false; on = v; return true }

    companion object {
        /** Další zprávy přibyly nejdéle za tolik od minulých = konverzace se načítá. */
        const val GROW_MS = 5_000L
        /** Ustáleno: aspoň tolik čtení beze změny a aspoň tolik ms od poslední změny. */
        const val STABLE_READS = 2
        const val STABLE_MS = 2_500L
        /** Nejdéle svítí bez další změny. */
        const val MAX_MS = 6_000L
    }
}
