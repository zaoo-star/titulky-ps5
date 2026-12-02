package cz.recaption.core

/**
 * Části konverzace v telefonu GTA VI, aby panel v TV vypadal jako telefon ve hře (Titulky PS5, 2. 12. 2026; nápad podle
 * ReCaption 1.4.3.6 „telefon po částech“, jejich data GTA VI ale nejsou veřejná – tady vlastní pravidla podle záznamů
 * majitele z 26. 11. 2026):
 * - skupina: „Vicki, Jason, Lucia“ + „3 Members“ (samostatný řádek nebo slitý s nadpisem „…Lucia 3Members“) → počet členů
 *   jako podnadpis, ne jako zpráva („3 Členové“ byla bublina),
 * - jméno odesílatele nad příchozí zprávou ve skupině („Vicki“ byla samostatná bublina „Vicki → Vicki“) → malý štítek nad
 *   bublinou, nepřekládá se a mluvčí zprávy je on (rod),
 * - systémové hlášky („Map Pin Expired“, „X started a group chat“) → štítek uprostřed v oválku,
 * - článek („By Rusty Travers“) → podpis menším písmem, nadpis nad ním tučně.
 * [kinds] po odstavcích: null = zpráva jako dřív, „stitek“, „nadpis“, „podpis“; skryté: „clenove“, „odesilatel“.
 */
data class PhoneParts(
    val title: String?,
    /** Počet členů skupiny (null = není skupina / nevíme). */
    val members: Int?,
    val kinds: List<String?>,
    /** Jméno odesílatele u příchozí zprávy ve skupině (u odstavce zprávy), jinak null. */
    val senders: List<String?>,
) {
    fun hidden(i: Int) = kinds.getOrNull(i) in HIDDEN
    val group: Boolean get() = members != null || senders.any { it != null }

    /** Podnadpis „3 členové“ v jazyce [lang] (čeština / slovenština s tvary podle čísla), nebo null. */
    fun subtitle(lang: String): String? {
        val n = members ?: return null
        return when (lang) {
            "cs" -> "$n " + when (n) { 1 -> "člen"; in 2..4 -> "členové"; else -> "členů" }
            "sk" -> "$n " + when (n) { 1 -> "člen"; in 2..4 -> "členovia"; else -> "členov" }
            "de" -> "$n Mitglieder"
            "pl" -> "$n " + when { n == 1 -> "członek"; n % 10 in 2..4 && n % 100 !in 12..14 -> "członkowie"; else -> "członków" }
            else -> "$n members"
        }
    }

    companion object {
        val HIDDEN = setOf("clenove", "odesilatel")

        /** Podpis článku bez překladače („By Rusty Travers“ → „Autor: Rusty Travers“; jméno se nepřekládá). */
        fun byline(text: String, lang: String): String {
            val name = text.trim().replace(Regex("^(?i)by\\s+"), "")
            return when (lang) { "cs", "sk", "pl" -> "Autor: $name"; "de" -> "Von $name"; "fr" -> "Par $name"; "es" -> "Por $name"; else -> "By $name" }
        }

        private val MEMBERS = Regex("(?i)^\\s*(\\d{1,3})\\s*(members?|participants?)\\s*$")
        private val TITLE_MEMBERS = Regex("(?i)^(.*?)[\\s,]*(\\d{1,3})\\s*(members?|participants?)\\s*$")
        private val SYSTEM = listOf(
            Regex("(?i)^map pin (expired|shared|sent|removed)[.!]?$"),
            Regex("(?i)^location (expired|shared)[.!]?$"),
            Regex("(?i)^.{1,40}\\s(started|created|named|renamed) (a|the) group( chat)?.*$"),
            Regex("(?i)^.{1,40}\\s(joined|left) (the )?(group|chat|group chat)[.!]?$"),
            Regex("(?i)^messages? (are |is )?(now )?(end-to-end )?encrypted.*$"),
            Regex("(?i)^(today|yesterday)$"),
            Regex("(?i)^(missed|declined) call$"),
            Regex("(?i)^call ended$"),
        )
        private val BYLINE = Regex("^(?:By|BY|by)\\s+[A-Z][\\p{L}.'-]+(\\s+[A-Z][\\p{L}.'-]+){0,3}$")

        /** Jména členů z nadpisu skupiny („Vicki,Jason,Lucia“). */
        fun names(title: String?): List<String> =
            title?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() && it.length <= 20 }?.takeIf { it.size >= 2 } ?: emptyList()

        fun of(read: PhoneRead): PhoneParts {
            val n = read.paragraphs.size
            val kinds = MutableList<String?>(n) { null }
            val senders = MutableList<String?>(n) { null }
            if (read.card || read.feed) return PhoneParts(read.title, null, kinds, senders)
            var title = read.title
            var members: Int? = null
            title?.let { t -> TITLE_MEMBERS.matchEntire(t) }?.let { m ->
                if (m.groupValues[1].isNotBlank()) { title = m.groupValues[1].trim().trimEnd(','); members = m.groupValues[2].toIntOrNull() }
            }
            for (i in 0 until minOf(n, 3)) {
                MEMBERS.matchEntire(read.paragraphs[i])?.let { m -> kinds[i] = "clenove"; if (members == null) members = m.groupValues[1].toIntOrNull() }
            }
            val jmena = names(title)
            val skupina = members != null || jmena.isNotEmpty()
            for (i in 0 until n) {
                if (kinds[i] != null) continue
                val p = read.paragraphs[i].trim()
                if (SYSTEM.any { it.matches(p) }) { kinds[i] = "stitek"; continue }
                // odesílatel nad příchozí zprávou ve skupině: samotné jméno člena z nadpisu a pod ním příchozí zpráva
                // (jen členové z nadpisu – jednoslovná zpráva „Okay“ nad další zprávou jméno není)
                if (skupina && i + 1 < n && read.sides.getOrNull(i + 1) == 'l' && read.attach.getOrNull(i + 1) != true &&
                    jmena.any { it.equals(p, ignoreCase = true) } && read.sides.getOrNull(i) != 'p'
                ) { kinds[i] = "odesilatel"; senders[i + 1] = jmena.first { it.equals(p, ignoreCase = true) }; continue }
            }
            // článek: podpis „By Jméno“ mezi prvními odstavci, žádná bublina; nadpis je odstavec nad ním
            if (read.sides.none { it == 'p' || it == 'l' }) {
                val b = (0 until minOf(n, 4)).firstOrNull { kinds[it] == null && BYLINE.matches(read.paragraphs[it].trim()) }
                if (b != null) {
                    kinds[b] = "podpis"
                    if (b > 0 && kinds[b - 1] == null) kinds[b - 1] = "nadpis"
                }
            }
            return PhoneParts(title, members, kinds, senders)
        }
    }
}
