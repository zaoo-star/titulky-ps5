package cz.recaption.pc

import java.io.File
import kotlin.concurrent.thread

/** Přenosný EXE zůstává spouštěčem. Nový balíček se aktivuje až při dalším startu. */
internal object AktualizacePc {
    private val cache get() = File(Nastroje.slozka, "aktualizace-pc")
    private val format = Regex("[1-9][0-9]{0,15}-[0-9a-f]{40}")
    private val build by lazy {
        javaClass.getResourceAsStream("/pc-build.txt")?.bufferedReader()?.use { it.readText().trim() }
            ?.takeIf(format::matches)
    }
    private fun povoleno() = Os.windows && System.getProperty("jpackage.app-path") != null &&
        System.getProperty("recaption.snimek") == null && build != null

    fun spustPripravenou(): Boolean {
        if (!povoleno()) return false
        return runCatching {
            val cil = File(cache, "aktivni.txt").readText().trim()
            if (!format.matches(cil) || cil.substringBefore('-').toLong() <= build!!.substringBefore('-').toLong()) return false
            val slozka = File(cache, cil)
            val exe = File(slozka, "TitulkyPS5.exe")
            if (!exe.isFile || !File(slozka, "app/recaption-pc.jar").isFile || !File(slozka, "runtime/bin/server/jvm.dll").isFile) return false
            val spust = ProcessBuilder(exe.absolutePath).directory(slozka)
            spust.environment().putIfAbsent("TITULKY_PS5_SPOUSTEC", System.getProperty("jpackage.app-path"))
            spust.start()
            true
        }.getOrDefault(false)
    }

    fun kontroluj(zapis: (String) -> Unit) {
        if (!povoleno()) return
        thread(name = "aktualizace PC", isDaemon = true) {
            val kod = javaClass.getResourceAsStream("/aktualizace_pc.py")?.bufferedReader()?.use { it.readText() } ?: return@thread
            while (true) {
                val uspech = runCatching {
                    val p = ProcessBuilder(Nastroje.pribaleny.absolutePath, "-I", "-X", "utf8", "-", cache.absolutePath, build!!)
                        .redirectErrorStream(true).start()
                    p.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(kod) }
                    val vystup = p.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
                    if (p.waitFor() == 0 && vystup == "READY") zapis("Nová verze je připravená. Spustí se při příštím otevření programu.")
                    else if (p.exitValue() != 0) zapis("Aktualizaci se nepodařilo připravit. Kontrola se zopakuje.")
                    p.exitValue() == 0
                }.onFailure { zapis("Kontrola aktualizací se nezdařila.") }.getOrDefault(false)
                Thread.sleep(if (uspech) 6 * 60 * 60 * 1000L else 15 * 60 * 1000L)
            }
        }
    }
}
