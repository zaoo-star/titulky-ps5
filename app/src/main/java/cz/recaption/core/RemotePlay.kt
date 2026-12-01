package cz.recaption.core

/**
 * Hlášky Remote Play a programu chiaki-ng, kterým čte PC (Titulky PS5).
 *
 * [reason]: kód důvodu, proč PS5 spojení odmítla (`RP-Application-Reason`, v chiaki-ng výstupu jako 0x80108bXX),
 * srozumitelně česky. 0x80108b12 = na PS5 není pro účet zapnutý Remote Play (Samsung TV kamaráda, 11/2026 – PC jen
 * dokola zkoušelo spojení a ukázalo obecné „spojení se nepovedlo“).
 *
 * [clientHint]: nápověda chiaki-ng na začátku spojení („Press Ctrl+O to open stream menu“, „Press L1+R1+D-Pad Up…“)
 * není titulek hry – u kamaráda se brala jako titulek a překládala.
 */
object RemotePlay {
    data class Reason(val code: Long, val text: String, val help: String, val permanent: Boolean)

    private val CODE = Regex("(?i)(?:0x)?(80108b[0-9a-f]{2})")

    fun reason(lines: List<String>): Reason? {
        for (l in lines.asReversed()) {
            val c = CODE.find(l)?.groupValues?.get(1)?.toLongOrNull(16) ?: continue
            return reason(c)
        }
        return null
    }

    fun reason(code: Long): Reason = when (code) {
        0x80108b12L -> Reason(code, "PS5 · Remote Play není zapnutý",
            "Na PS5 přihlas účet pro Titulky PS5 a zapni Nastavení → Systém → Vzdálené přehrávání → Povolit vzdálené přehrávání.", true)
        0x80108b10L -> Reason(code, "PS5 · Remote Play používá jiné zařízení",
            "Odpoj jiné Remote Play (aplikace v TV v samostatném režimu, mobil, jiný počítač) a zkus to znovu.", false)
        0x80108b09L, 0x80108b02L -> Reason(code, "PS5 · spárování neplatí",
            "V Nastavení spáruj PS5 znovu (na PS5 nový kód ve Vzdáleném přehrávání).", true)
        0x80108b11L -> Reason(code, "PS5 · nepodporovaná verze Remote Play",
            "Aktualizuj systém PS5 a chiaki-ng.", true)
        0x80108b15L -> Reason(code, "PS5 · Remote Play na konzoli spadl",
            "Restartuj PS5 a zkus to znovu.", false)
        else -> Reason(code, "PS5 · spojení odmítnuto (0x${code.toString(16)})", "Zkus PS5 restartovat a spárovat znovu.", false)
    }

    private val HINT = Regex("(?i)^\\s*press\\s+(ctrl\\s*\\+\\s*o|l1\\s*\\+\\s*r1)\\b.*")

    fun clientHint(text: String) = HINT.matches(text)
}
