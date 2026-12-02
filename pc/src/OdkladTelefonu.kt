package cz.recaption.pc

/**
 * Odklad překladu telefonu při rychlém čtení (Windows OCR, desítky ms). Hra přidává zprávy do otevřené konverzace postupně
 * (7 → 17 řádků za ~14 s) a každý přírůstek by se hned překládal znovu – panel by „skákal“ (majitel 2. 12. 2026).
 * Už ukázaný panel se proto při rychlém čtení mění až po [cekatMs] beze změny obsahu. Nečeká se:
 * - na první zobrazení (nic ukázané), při pomalém čtení (RapidOCR), ani na schování (obsah zmizel – telefon zavřený).
 * Ukáže se jen potvrzený obsah: dokud čtečka čeká na druhé shodné čtení ([waiting]) nebo jedno čtení telefon nenašlo
 * ([prazdne] beze změny), odklad trvá.
 */
internal class OdkladTelefonu(private val cekatMs: Long = 1_200L) {
    enum class Krok {
        /** Ukázat (přeložit) aktuální obsah. */
        UKAZ,
        /** Obsah se mění – nic neukazovat, číst dál. */
        CEKEJ,
        /** Beze změny – běžná cesta pro nezměněný obsah. */
        NIC,
    }

    /** Od kdy se obsah mění (0 = neodkládá se). */
    var od = 0L
        private set

    val odklada: Boolean get() = od != 0L

    fun krok(now: Long, shown: Boolean, rychle: Boolean, changed: Boolean, prazdne: Boolean, waiting: Boolean): Krok {
        if (!shown || !rychle || (changed && prazdne)) { od = 0L; return if (changed) Krok.UKAZ else Krok.NIC }
        if (changed) { od = now; return Krok.CEKEJ }
        if (od != 0L && !waiting && !prazdne && now - od >= cekatMs) { od = 0L; return Krok.UKAZ }
        return Krok.NIC
    }

    fun reset() { od = 0L }
}
