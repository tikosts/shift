package com.shiftpuzzle.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayClockTest {

    private fun seconds(s: Long) = s * 1_000_000_000L

    @Test
    fun `a new clock reads zero and does not run`() {
        val clock = PlayClock()
        assertEquals(0L, clock.elapsedMillis(seconds(100)))
        assertFalse(clock.isRunning)
        assertFalse(clock.started)
    }

    @Test
    fun `pause and resume before the first slide do nothing`() {
        val clock = PlayClock().pause(seconds(1)).resume(seconds(2))
        assertEquals(PlayClock(), clock)
        assertEquals(0L, clock.elapsedMillis(seconds(50)))
    }

    @Test
    fun `starting counts from the first slide`() {
        val clock = PlayClock().start(seconds(10))
        assertTrue(clock.isRunning)
        assertEquals(2_500L, clock.elapsedMillis(seconds(10) + 2_500_000_000L))
    }

    @Test
    fun `starting again does not reset the time`() {
        val clock = PlayClock().start(seconds(10)).start(seconds(20))
        assertEquals(5_000L, clock.elapsedMillis(seconds(15)))
    }

    @Test
    fun `pausing freezes the time and resuming continues it`() {
        val running = PlayClock().start(seconds(0))
        val paused = running.pause(seconds(4))
        assertFalse(paused.isRunning)
        assertEquals(4_000L, paused.elapsedMillis(seconds(100))) // time passing while paused is not counted
        val resumed = paused.resume(seconds(100))
        assertEquals(6_000L, resumed.elapsedMillis(seconds(102)))
    }

    @Test
    fun `pausing twice does not count time twice`() {
        val paused = PlayClock().start(seconds(0)).pause(seconds(3))
        assertEquals(paused, paused.pause(seconds(9)))
    }

    @Test
    fun `stopping freezes the time for good`() {
        val stopped = PlayClock().start(seconds(0)).stop(seconds(7))
        assertTrue(stopped.stopped)
        assertEquals(7_000L, stopped.elapsedMillis(seconds(500)))
        assertEquals(stopped, stopped.resume(seconds(600)))
        assertEquals(stopped, stopped.start(seconds(600)))
    }

    @Test
    fun `a clock that went backwards never reads negative`() {
        val clock = PlayClock().start(seconds(10))
        assertEquals(0L, clock.elapsedMillis(seconds(5)))
        assertEquals(0L, clock.pause(seconds(5)).elapsedMillis(seconds(5)))
    }

    @Test
    fun `formats minutes and seconds then hours`() {
        assertEquals("0:00", formatElapsed(0))
        assertEquals("0:59", formatElapsed(59_999))
        assertEquals("1:01", formatElapsed(61_000))
        assertEquals("59:59", formatElapsed(3_599_000))
        assertEquals("1:00:00", formatElapsed(3_600_000))
        assertEquals("1:02:03", formatElapsed(3_723_000))
        assertEquals("0:00", formatElapsed(-5))
    }

    @Test
    fun `a restored clock holds its time, is paused and continues on resume`() {
        val clock = PlayClock.restored(elapsedMillis = 12_000, started = true)
        assertFalse(clock.isRunning)
        assertEquals(12_000L, clock.elapsedMillis(seconds(999)))
        assertEquals(15_000L, clock.resume(seconds(100)).elapsedMillis(seconds(103)))
    }

    @Test
    fun `a restored game with no play yet still waits for the first slide`() {
        val clock = PlayClock.restored(elapsedMillis = 0, started = false)
        assertEquals(clock, clock.resume(seconds(5)))
        assertTrue(clock.start(seconds(5)).isRunning)
    }
}
