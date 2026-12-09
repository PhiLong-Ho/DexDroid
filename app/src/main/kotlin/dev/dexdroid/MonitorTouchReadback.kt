package dev.dexdroid

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/** Bounds local dumpsys execution without waiting for an output pipe to close. */
internal object MonitorTouchReadback {
    const val CONTACT_BUDGET_MS = 500L
    private const val MAX_REPORT_BYTES = 2 * 1024 * 1024L
    private val exitPollNanos = TimeUnit.MILLISECONDS.toNanos(4)

    fun capture(directory: File, timeoutMs: Long, start: (File) -> Process): String? {
        if (timeoutMs <= 0) return null
        val started = System.nanoTime()
        val output = Files.createTempFile(directory.toPath(), "dexdroid-input-", ".txt").toFile()
        var process: Process? = null
        try {
            process = start(output)
            val deadline = started + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
            while (true) {
                val remaining = deadline - System.nanoTime()
                if (remaining <= 0) return null
                // Legacy Java Process may check exit only every 100 ms on one long wait.
                if (process.waitFor(minOf(remaining, exitPollNanos), TimeUnit.NANOSECONDS)) break
            }
            if (
                deadline - System.nanoTime() <= 0 ||
                    process.exitValue() != 0 ||
                    output.length() > MAX_REPORT_BYTES
            )
                return null
            return output.readText(Charsets.UTF_8)
        } finally {
            try {
                if (process?.isAlive == true) process.destroyForcibly()
            } finally {
                Files.deleteIfExists(output.toPath())
            }
        }
    }
}
