package cz.recaption.pc

import java.io.File
import kotlin.concurrent.thread

/**
 * Jakou čtečku textu bude program používat: vestavěnou čtečku Windows (Windows OCR, desítky ms), nebo RapidOCR
 * (pomalejší, zato všude). Windows OCR potřebuje v systému jazyk „angličtina – rozpoznávání textu“; zjistí se
 * dotazem na pomocníka (`cteni.py --ocr-info`), jednou při spuštění programu a znovu po doplnění angličtiny.
 */
internal object OcrStav {
    /** „Windows OCR (en-US)“ / „RapidOCR (Windows OCR: …)“ – nebo null, dokud se to zjišťuje. */
    @Volatile var popis: String? = null
        private set

    /** Chybí jen angličtina (ostatní je v pořádku) – to jde doplnit v nastavení Windows. */
    val chybiAnglictina: Boolean get() = popis?.contains("chybí angličtina") == true

    val windowsOcr: Boolean get() = popis?.startsWith("Windows OCR") == true

    /** Zjistí stav na pozadí; [hotovo] se zavolá z jiného vlákna. */
    fun zjisti(hotovo: () -> Unit) {
        if (!Os.windows) { popis = "RapidOCR"; hotovo(); return }
        thread(isDaemon = true, name = "ocr-stav") {
            popis = runCatching { ptejSe() }.getOrElse { "RapidOCR (Windows OCR: ${it.message ?: "chyba"})" }
            hotovo()
        }
    }

    private fun ptejSe(): String {
        if (!Nastroje.python.exists() || !Nastroje.pomocnik.exists()) return "RapidOCR (Windows OCR: chybí příprava)"
        val pb = ProcessBuilder(Nastroje.python.absolutePath, Nastroje.pomocnik.absolutePath, "--ocr-info").redirectErrorStream(true)
        pb.environment()["PYTHONUTF8"] = "1"
        val p = pb.start()
        val vystup = p.inputStream.bufferedReader(Charsets.UTF_8).readText()
        if (!p.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); return "RapidOCR (Windows OCR: neodpovědělo)" }
        val radek = vystup.lineSequence().firstOrNull { it.startsWith("OCR\t") } ?: return "RapidOCR (Windows OCR: nejde zjistit)"
        val text = radek.removePrefix("OCR\t").trim()
        return if (text.startsWith("Windows OCR")) text else "RapidOCR (Windows OCR: $text)"
    }

    /** Otevře v nastavení Windows jazyky (doplnění angličtiny pro čtení textu). */
    fun otevriNastaveniJazyka() {
        runCatching { ProcessBuilder("cmd", "/c", "start", "", "ms-settings:regionlanguage").start() }
    }
}
