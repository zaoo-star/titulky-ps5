package cz.recaption.core

/**
 * Předchozí repliky téhož rozhovoru pro DeepL (parametr `context`, od 1.4-rc13, hlášení DR5P-8666): věta rozdělená do dvou
 * titulků a slang („tip him out“, „stage fee“) se bez souvislosti překládaly špatně. Pamatuje si nejvýš [MAX] posledních
 * ukázaných replik; po pauze delší než [GAP_MS] začíná nový rozhovor. Oprava téhož titulku (jiné čtení) nahradí poslední.
 * Převzato z ReCaption 1.4 (ReCaptionAS/ReCaption, AGPL-3.0) do Titulky PS5 2. 12. 2026; test `DeeplContextTest`.
 */
class DeeplContext {
    private val lines = ArrayDeque<String>()
    private var lastAt = Long.MIN_VALUE

    /** Ukázaná replika [text] v čase [now]; [correction] = jiné čtení téhož titulku (nahradí poslední). */
    @Synchronized fun add(text: String, now: Long, correction: Boolean = false) {
        val t = text.trim()
        if (t.isEmpty()) return
        if (lastAt != Long.MIN_VALUE && now - lastAt > GAP_MS) lines.clear()
        if (correction && lines.isNotEmpty()) lines.removeLast()
        if (lines.lastOrNull() != t) lines.addLast(t)
        while (lines.size > MAX) lines.removeFirst()
        lastAt = now
    }

    /** Kontext pro repliku [current] v čase [now] (předchozí repliky bez ní samotné), nebo null. */
    @Synchronized fun before(current: String, now: Long): String? {
        if (lastAt == Long.MIN_VALUE || now - lastAt > GAP_MS) return null
        val c = current.trim()
        val prev = lines.filter { it != c && !TextLogic.similar(it, c) }
        return prev.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    @Synchronized fun reset() { lines.clear(); lastAt = Long.MIN_VALUE }

    companion object {
        const val MAX = 2
        const val GAP_MS = 8000L
    }
}
