package com.luisjadiel.pkfiles.ops

import com.luisjadiel.pkfiles.data.OperationCancelledException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.*
import org.junit.Test

class OperationsManagerTest {
    private fun manager() = OperationsManager(CoroutineScope(SupervisorJob()), Dispatchers.Default)

    private fun OperationsManager.awaitFinished(): OperationState {
        val end = System.currentTimeMillis() + 3000
        while (System.currentTimeMillis() < end) { state.value?.takeIf { it.finished }?.let { return it }; Thread.sleep(5) }
        fail("La operación no terminó"); throw IllegalStateException()
    }

    @Test fun runPublishesProgressThenFinished() {
        val m = manager()
        assertTrue(m.run("Copiando") { progress, _ -> progress.onProgress(5, 10, "a.txt"); Result.success(Unit) })
        val s = m.awaitFinished()
        assertEquals("Copiando", s.title); assertNull(s.error); assertEquals(5L, s.doneBytes); assertEquals(10L, s.totalBytes); assertEquals("a.txt", s.currentName)
    }

    @Test fun secondRunWhileBusyIsRejected() {
        val m = manager(); val release = CountDownLatch(1)
        assertTrue(m.run("Uno") { _, _ -> release.await(3, TimeUnit.SECONDS); Result.success(Unit) })
        assertFalse(m.run("Dos") { _, _ -> Result.success(Unit) })
        release.countDown(); m.awaitFinished()
        assertTrue(m.run("Tres") { _, _ -> Result.success(Unit) })
    }

    @Test fun cancelSetsFlagAndEndsWithCancelledMessage() {
        val m = manager(); val started = CountDownLatch(1)
        m.run("Larga") { _, cancelled -> started.countDown(); while (!cancelled()) Thread.sleep(2); Result.failure<Unit>(OperationCancelledException()) }
        assertTrue(started.await(2, TimeUnit.SECONDS))
        m.cancel()
        assertEquals("Operación cancelada", m.awaitFinished().error)
    }

    @Test fun errorIsExposedInState() {
        val m = manager()
        m.run("Falla") { _, _ -> Result.failure<Unit>(IllegalStateException("Disco lleno")) }
        assertEquals("Disco lleno", m.awaitFinished().error)
    }

    @Test fun thrownExceptionsBecomeErrors() {
        val m = manager()
        m.run("Explota") { _, _ -> throw RuntimeException("boom") }
        assertEquals("boom", m.awaitFinished().error)
    }

    @Test fun dismissClearsFinishedState() {
        val m = manager()
        m.run("X") { _, _ -> Result.success(Unit) }; m.awaitFinished(); m.dismiss()
        assertNull(m.state.value)
    }
}
