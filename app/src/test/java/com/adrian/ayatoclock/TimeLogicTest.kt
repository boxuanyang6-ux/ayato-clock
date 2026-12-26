package com.adrian.ayatoclock

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class TimeLogicTest {
    @Test fun nextTriggerToday() {
        val now = LocalDateTime.of(2026, 12, 26, 6, 0)
        assertEquals(LocalDateTime.of(2026, 12, 26, 7, 30),
            TimeLogic.nextTrigger(7, 30, emptySet(), now))
    }
    @Test fun nextTriggerTomorrowWhenPassed() {
        val now = LocalDateTime.of(2026, 12, 26, 8, 0)
        assertEquals(LocalDateTime.of(2026, 12, 27, 7, 30),
            TimeLogic.nextTrigger(7, 30, emptySet(), now))
    }
    @Test fun nextTriggerWeekday() {
        // 2026-12-26 是周六, 只在周一响 -> 12-28
        val now = LocalDateTime.of(2026, 12, 26, 6, 0)
        assertEquals(LocalDateTime.of(2026, 12, 28, 7, 0),
            TimeLogic.nextTrigger(7, 0, setOf(1), now))
    }
    @Test fun formatDuration() {
        assertEquals("05:00", TimeLogic.formatDuration(300000))
        assertEquals("1:01:01", TimeLogic.formatDuration(3661000))
        assertEquals("01:01.23", TimeLogic.formatStopwatch(61230))
    }
    @Test fun parseLrc() {
        val lines = TimeLogic.parseLrc("[00:01.50]第一句\n[00:05.00]第二句\n无时间戳")
        assertEquals(2, lines.size)
        assertEquals(1500L, lines[0].first)
        assertEquals("第二句", lines[1].second)
        assertEquals(0, TimeLogic.lyricIndexAt(lines, 2000))
        assertEquals(1, TimeLogic.lyricIndexAt(lines, 6000))
        assertEquals(-1, TimeLogic.lyricIndexAt(lines, 100))
    }
}
