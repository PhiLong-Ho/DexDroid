package dev.dexdroid

import org.junit.Assert.*
import org.junit.Test

class MediaLevelTest {
    private val level = MediaLevel(4, 9, 2, 12, 7, false)

    @Test
    fun displayAndMediaRanges() {
        assertEquals(0, MediaLevel.alpha(-1))
        assertEquals(128, MediaLevel.alpha(50))
        assertEquals(179, MediaLevel.alpha(100))
        assertEquals(50, level.percent)
        assertEquals(0, level.copy(value = 2).percent)
        assertEquals(100, level.copy(value = 12).percent)
    }

    @Test
    fun rejectStaleWritesAndCheckEffect() {
        assertTrue(level.accepts(level, 8))
        assertFalse(level.accepts(null, 8))
        assertFalse(level.accepts(level.copy(port = 5), 8))
        assertFalse(level.accepts(level.copy(type = 2), null))
        assertFalse(level.accepts(level.copy(value = 9), 8))
        assertFalse(level.accepts(level.copy(max = 14), 8))
        assertFalse(level.accepts(level, 14))
        val muted = level.copy(muted = true)
        assertFalse(muted.accepts(muted, 8))
        assertTrue(muted.accepts(muted, null))
        assertFalse(level.confirmed(level, 8))
        assertFalse(level.confirmed(null, null))
        assertFalse(level.confirmed(level.copy(port = 5, value = 8), 8))
        assertTrue(level.confirmed(level.copy(value = 8), 8))
        assertTrue(level.confirmed(muted, null))
        assertTrue(muted.confirmed(level, null))
    }
}
