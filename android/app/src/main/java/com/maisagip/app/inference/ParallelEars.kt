package com.maisagip.app.inference

import java.util.concurrent.CancellationException
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReferenceArray

internal const val MAX_EAR_WORKERS = 3
private const val EXTRA_WORKER_MEMORY_BYTES = 384L * 1024 * 1024

internal fun earWorkerCount(earCount: Int, cores: Int, availableMemoryBytes: Long, limit: Int? = null): Int {
    if (earCount <= 1) return 1
    val byCores = (cores / 2).coerceAtLeast(1)
    val byMemory = 1 + (availableMemoryBytes.coerceAtLeast(0L) / EXTRA_WORKER_MEMORY_BYTES).toInt()
    return minOf(earCount, MAX_EAR_WORKERS, byCores, byMemory, limit ?: Int.MAX_VALUE).coerceAtLeast(1)
}

private sealed interface Outcome<out R> {
    data class Done<R>(val value: R) : Outcome<R>
    data class Failed(val error: Throwable) : Outcome<Nothing>
    data object Skipped : Outcome<Nothing>
}

internal fun <H, T, R> mapInParallel(
    items: List<T>,
    handles: List<H>,
    isCancelled: () -> Boolean = { false },
    onResult: (completed: Int, total: Int, result: R) -> Unit = { _, _, _ -> },
    task: (handle: H, index: Int, item: T) -> R,
): List<R> {
    require(handles.isNotEmpty()) { "At least one worker handle is required." }
    if (handles.size == 1 || items.size <= 1) {
        val handle = handles.first()
        return items.mapIndexed { index, item ->
            if (isCancelled()) throw CancellationException()
            task(handle, index, item).also { onResult(index + 1, items.size, it) }
        }
    }

    val workers = minOf(handles.size, items.size)
    val idle = LinkedBlockingQueue(handles.take(workers))
    val outcomes = AtomicReferenceArray<Outcome<R>>(items.size)
    val finished = LinkedBlockingQueue<Int>()
    val stop = AtomicBoolean(false)
    val threadNumber = AtomicInteger()
    val executor = Executors.newFixedThreadPool(workers) { runnable ->
        Thread(runnable, "ear-worker-${threadNumber.incrementAndGet()}").apply { isDaemon = true }
    }
    var cancelled = false
    var interrupted: InterruptedException? = null
    try {
        items.forEachIndexed { index, item ->
            executor.execute {
                val outcome: Outcome<R> = if (stop.get()) {
                    Outcome.Skipped
                } else {
                    try {
                        val handle = idle.take()
                        try {
                            Outcome.Done(task(handle, index, item))
                        } finally {
                            idle.put(handle)
                        }
                    } catch (error: Throwable) {
                        stop.set(true)
                        Outcome.Failed(error)
                    }
                }
                outcomes.set(index, outcome)
                finished.put(index)
            }
        }
        var received = 0
        var delivered = 0
        while (received < items.size) {
            if (!stop.get() && isCancelled()) {
                cancelled = true
                stop.set(true)
            }
            val index = try {
                finished.poll(50, TimeUnit.MILLISECONDS)
            } catch (error: InterruptedException) {
                interrupted = error
                stop.set(true)
                finished.take()
            } ?: continue
            received++
            val outcome = outcomes.get(index)
            if (outcome is Outcome.Done && !stop.get()) {
                delivered++
                onResult(delivered, items.size, outcome.value)
            }
        }
    } finally {
        stop.set(true)
        executor.shutdown()
        while (!executor.awaitTermination(1, TimeUnit.SECONDS)) Unit
    }
    interrupted?.let {
        Thread.currentThread().interrupt()
        throw CancellationException().apply { initCause(it) }
    }
    if (cancelled || isCancelled()) throw CancellationException()
    val failure = (0 until items.size).firstNotNullOfOrNull { (outcomes.get(it) as? Outcome.Failed)?.error }
    if (failure != null) throw failure
    return (0 until items.size).map { (outcomes.get(it) as Outcome.Done<R>).value }
}
