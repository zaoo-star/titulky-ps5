package cz.recaption.pc

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.FutureTask
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Pouze úspěšné dávky v rámci jedné hry a jazyka. Jiný kontext může změnit význam věty. */
internal class PametDavky(private val limit: Int = 256) {
    private data class Klic(val texty: List<String>, val kontext: String?)
    private val davky = LinkedHashMap<Klic, List<String>>(16, 0.75f, true)

    @Synchronized fun najdi(texty: List<String>, kontext: String?) = davky[Klic(texty, kontext)]

    @Synchronized fun uloz(texty: List<String>, kontext: String?, preklady: List<String>) {
        if (preklady.size != texty.size || preklady.any { it.isBlank() }) return
        davky[Klic(texty.toList(), kontext)] = preklady.toList()
        if (davky.size > limit) davky.remove(davky.keys.first())
    }
}

/** Čtečka je jediný vlastník požadavků i zobrazení. Překladač počítá na jednom vedlejším vlákně. */
internal class DialogPreklady<T> : AutoCloseable {
    private val cteni = java.util.concurrent.Executors.newSingleThreadExecutor {
        Thread(it, "OCR během překladu").apply { isDaemon = true }
    }

    /** Během pomalého čtení dalšího snímku může být předchozí replika už přeložená.
     * Zobrazení i změny stavu stále provádí jen hlavní smyčka. */
    fun <R> cti(prace: () -> R, ukaz: (String, T) -> Unit): R {
        if (task == null) return prace()
        val snimek = cteni.submit(java.util.concurrent.Callable { prace() })
        while (task != null && !snimek.isDone) prevez(10, ukaz)
        val vysledek = snimek.get()
        prevez(0, ukaz)
        return vysledek
    }
    private val worker = ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, LinkedBlockingQueue<Runnable>(1)) {
        task -> Thread(task, "překlad dialogu").apply { isDaemon = true }
    }
    private var task: FutureTask<T>? = null
    var text: String? = null
        private set

    fun zrus() {
        task?.let { it.cancel(false); worker.remove(it) }
        task = null
        text = null
    }

    fun zadej(veta: String, preloz: () -> T) {
        if (veta == text) return
        zrus()
        val nova = FutureTask(java.util.concurrent.Callable { preloz() })
        task = nova
        text = veta
        worker.execute(nova)
    }

    fun prevez(cekaniMs: Long, ukaz: (String, T) -> Unit) {
        val aktualni = task ?: return
        val veta = text ?: return
        val vysledek = try {
            aktualni.get(cekaniMs, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            return
        }
        task = null
        text = null
        ukaz(veta, vysledek)
    }

    override fun close() {
        zrus()
        cteni.shutdownNow()
        worker.shutdownNow()
    }

    fun pockejNaKonec() {
        worker.awaitTermination(10, TimeUnit.SECONDS)
    }
}
