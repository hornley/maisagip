package com.maisagip.app.inference

import java.util.concurrent.CancellationException
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ParallelEarsTest {
    private val gigabyte = 1024L * 1024 * 1024

    @Test
    fun workerCountStaysSequentialForOneEar() {
        assertEquals(1, earWorkerCount(1, cores = 8, availableMemoryBytes = 4 * gigabyte))
        assertEquals(1, earWorkerCount(0, cores = 8, availableMemoryBytes = 4 * gigabyte))
    }

    @Test
    fun workerCountIsBoundedByEarsCoresMemoryAndCap() {
        assertEquals(2, earWorkerCount(2, cores = 8, availableMemoryBytes = 4 * gigabyte))
        assertEquals(MAX_EAR_WORKERS, earWorkerCount(10, cores = 8, availableMemoryBytes = 4 * gigabyte))
        assertEquals(2, earWorkerCount(10, cores = 4, availableMemoryBytes = 4 * gigabyte))
        assertEquals(1, earWorkerCount(10, cores = 2, availableMemoryBytes = 4 * gigabyte))
        assertEquals(1, earWorkerCount(10, cores = 8, availableMemoryBytes = 100L * 1024 * 1024))
        assertEquals(1, earWorkerCount(10, cores = 8, availableMemoryBytes = 0L))
        assertEquals(3, earWorkerCount(10, cores = 8, availableMemoryBytes = gigabyte))
    }

    @Test
    fun workerLimitCanForceSequential() {
        assertEquals(1, earWorkerCount(10, cores = 8, availableMemoryBytes = 4 * gigabyte, limit = 1))
        assertEquals(2, earWorkerCount(10, cores = 8, availableMemoryBytes = 4 * gigabyte, limit = 2))
    }

    @Test
    fun resultsKeepInputOrderWhenEarlierItemsFinishLast() {
        val items = (0 until 10).toList()
        val results = mapInParallel(items, listOf("a", "b", "c")) { _, index, item ->
            Thread.sleep(((10 - index) * 5).toLong())
            item * 10
        }
        assertEquals(items.map { it * 10 }, results)
    }

    @Test
    fun progressIsMonotonicAndOncePerItem() {
        val completed = mutableListOf<Int>()
        val seen = mutableListOf<Int>()
        val callers = mutableSetOf<Thread>()
        mapInParallel(
            items = (0 until 8).toList(),
            handles = listOf(1, 2, 3),
            onResult = { done, total, value ->
                completed += done
                seen += value
                callers += Thread.currentThread()
                assertEquals(8, total)
            },
        ) { _, _, item -> Thread.sleep(3); item }
        assertEquals((1..8).toList(), completed)
        assertEquals((0 until 8).toList(), seen.sorted())
        assertEquals(setOf(Thread.currentThread()), callers)
    }

    @Test
    fun itemsRunConcurrentlyOnDifferentHandles() {
        val barrier = CyclicBarrier(2)
        val handlesSeen = java.util.Collections.synchronizedSet(mutableSetOf<String>())
        mapInParallel(listOf(0, 1), listOf("a", "b")) { handle, _, _ ->
            handlesSeen += handle
            barrier.await(5, TimeUnit.SECONDS)
        }
        assertEquals(setOf("a", "b"), handlesSeen)
    }

    @Test
    fun aHandleIsNeverUsedByTwoThreadsAtOnce() {
        val handles = List(3) { AtomicInteger() }
        val overlaps = AtomicInteger()
        mapInParallel((0 until 30).toList(), handles) { handle, _, _ ->
            if (handle.incrementAndGet() > 1) overlaps.incrementAndGet()
            Thread.sleep(2)
            handle.decrementAndGet()
        }
        assertEquals(0, overlaps.get())
    }

    @Test
    fun singleHandleRunsInOrderOnTheCallingThread() {
        val threads = mutableSetOf<Thread>()
        val order = mutableListOf<Int>()
        val results = mapInParallel(listOf(5, 6, 7), listOf("only")) { _, index, item ->
            threads += Thread.currentThread()
            order += index
            item
        }
        assertEquals(listOf(5, 6, 7), results)
        assertEquals(listOf(0, 1, 2), order)
        assertEquals(setOf(Thread.currentThread()), threads)
    }

    @Test
    fun emptyInputReturnsEmptyResult() {
        assertEquals(emptyList<Int>(), mapInParallel(emptyList<Int>(), listOf("a", "b")) { _, _, item -> item })
    }

    @Test
    fun failureSurfacesTheOriginalException() {
        val original = IllegalStateException("ear 3 failed")
        try {
            mapInParallel((0 until 6).toList(), listOf("a", "b")) { _, index, item ->
                if (index == 3) throw original
                item
            }
            fail("Expected the failure to propagate")
        } catch (error: IllegalStateException) {
            assertSame(original, error)
        }
    }

    @Test
    fun lowestIndexFailureWinsWhenSeveralEarsFail() {
        val barrier = CyclicBarrier(2)
        try {
            mapInParallel(listOf(0, 1), listOf("a", "b")) { _, index, _ ->
                barrier.await(5, TimeUnit.SECONDS)
                if (index == 1) Thread.sleep(20)
                throw IllegalArgumentException("ear $index")
            }
            fail("Expected the failure to propagate")
        } catch (error: IllegalArgumentException) {
            assertEquals("ear 0", error.message)
        }
    }

    @Test
    fun failureStopsStartingNewEars() {
        val started = AtomicInteger()
        try {
            mapInParallel((0 until 40).toList(), listOf("a", "b")) { _, index, item ->
                started.incrementAndGet()
                if (index == 0) throw IllegalStateException("boom")
                Thread.sleep(40)
                item
            }
            fail("Expected the failure to propagate")
        } catch (error: IllegalStateException) {
            assertEquals("boom", error.message)
        }
        assertTrue("started ${started.get()} of 40", started.get() < 40)
    }

    @Test
    fun cancellationStopsWorkAndThrows() {
        val started = AtomicInteger()
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        try {
            mapInParallel(
                items = (0 until 40).toList(),
                handles = listOf("a", "b"),
                isCancelled = { cancelled.get() },
                onResult = { done, _, _ -> if (done >= 2) cancelled.set(true) },
            ) { _, _, item ->
                started.incrementAndGet()
                Thread.sleep(20)
                item
            }
            fail("Expected cancellation")
        } catch (error: CancellationException) {
            assertTrue(started.get() < 40)
        }
    }

    @Test
    fun cancellationIsCheckedBetweenEarsOnTheSequentialPath() {
        val started = AtomicInteger()
        try {
            mapInParallel(
                items = (0 until 10).toList(),
                handles = listOf("only"),
                isCancelled = { started.get() >= 3 },
            ) { _, _, item -> started.incrementAndGet(); item }
            fail("Expected cancellation")
        } catch (error: CancellationException) {
            assertEquals(3, started.get())
        }
    }

    @Test
    fun noWorkerThreadsOutliveACompletedFailedOrCancelledRun() {
        mapInParallel((0 until 6).toList(), listOf("a", "b", "c")) { _, _, item -> item }
        runCatching { mapInParallel((0 until 6).toList(), listOf("a", "b", "c")) { _, index, _ -> if (index == 1) error("x") else index } }
        runCatching { mapInParallel((0 until 6).toList(), listOf("a", "b"), isCancelled = { true }) { _, _, item -> item } }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        fun alive() = Thread.getAllStackTraces().keys.count { it.name.startsWith("ear-worker") && it.isAlive }
        while (alive() > 0 && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(0, alive())
    }
}
