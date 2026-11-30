package cz.recaption.pc

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.FutureTask
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Čtečka je jediný vlastník požadavků i zobrazení. Překladač počítá na jednom vedlejším vlákně. */
internal class DialogPreklady<T> : AutoCloseable {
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
        worker.shutdownNow()
    }

    fun pockejNaKonec() {
        worker.awaitTermination(10, TimeUnit.SECONDS)
    }
}
