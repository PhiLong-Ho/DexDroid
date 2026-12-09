package dev.dexdroid

import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MonitorTouchReadbackTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun timedOutProcessIsTerminatedAndReportIsRemoved() {
        val process = ProbeProcess(completionAfterWaits = Int.MAX_VALUE)
        val result =
            MonitorTouchReadback.capture(temp.root, 40) { output ->
                output.writeText("partial snapshot", Charsets.UTF_8)
                process
            }
        assertNull(result)
        assertTrue(process.killed)
        assertTrue(temp.root.list().orEmpty().isEmpty())
    }

    @Test
    fun expiredContactDoesNotStartProcessAndCompleteTextIsRead() {
        assertNull(MonitorTouchReadback.capture(temp.root, 0) { error("Start after deadline") })
        val process = ProbeProcess(completionAfterWaits = 2)
        val display = "Display: propriétaire"
        assertEquals(
            display,
            MonitorTouchReadback.capture(temp.root, 500) { output ->
                output.writeText(display, Charsets.UTF_8)
                process
            },
        )
        assertEquals(2, process.waits)
        assertTrue(process.longestWaitNanos in 1..TimeUnit.MILLISECONDS.toNanos(5))
        assertFalse(process.killed)
        assertTrue(temp.root.list().orEmpty().isEmpty())
    }

    private class ProbeProcess(private val completionAfterWaits: Int) : Process() {
        var waits = 0
        var longestWaitNanos = 0L
        var killed = false

        override fun waitFor(timeout: Long, unit: TimeUnit): Boolean {
            longestWaitNanos = maxOf(longestWaitNanos, unit.toNanos(timeout))
            waits++
            if (!isAlive()) return true
            unit.sleep(timeout)
            return false
        }

        override fun isAlive() = waits < completionAfterWaits && !killed

        override fun destroy() {
            killed = true
        }

        override fun exitValue() = if (isAlive()) error("Process is alive") else 0

        override fun waitFor(): Int = error("Unbounded wait")

        override fun getErrorStream() = error("Blocking process pipe")

        override fun getInputStream() = error("Blocking process pipe")

        override fun getOutputStream() = error("Unexpected process stdin")
    }
}
