package org.stepaccess.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepGeneratorTest {
    @Test
    fun ninetyStepsPerMinuteProducesFortyFiveInThirtySeconds() {
        val clock = TestClock()
        val generator = StepGenerator(90, clock::now)

        generator.start()
        clock.advanceSeconds(30)

        val result = generator.snapshot()
        assertEquals(45L, result.steps)
        assertEquals(30_000L, result.activeDurationMillis)
    }

    @Test
    fun fractionalStepsCarryAcrossSnapshots() {
        val clock = TestClock()
        val generator = StepGenerator(10, clock::now)

        generator.start()
        clock.advanceSeconds(3)
        assertEquals(0L, generator.snapshot().steps)
        clock.advanceSeconds(3)
        assertEquals(1L, generator.snapshot().steps)
    }

    @Test
    fun stoppedTimeDoesNotIncreaseStepsOrDuration() {
        val clock = TestClock()
        val generator = StepGenerator(60, clock::now)

        generator.start()
        clock.advanceSeconds(10)
        generator.stop()
        clock.advanceSeconds(20)

        val result = generator.snapshot()
        assertEquals(10L, result.steps)
        assertEquals(10_000L, result.activeDurationMillis)
        assertFalse(result.isRunning)
    }

    @Test
    fun restartingContinuesThePreviousSession() {
        val clock = TestClock()
        val generator = StepGenerator(60, clock::now)

        generator.start()
        clock.advanceSeconds(5)
        generator.stop()
        generator.start()
        clock.advanceSeconds(5)

        assertEquals(10L, generator.snapshot().steps)
        assertEquals(10_000L, generator.snapshot().activeDurationMillis)
    }

    @Test
    fun changingRateAppliesOnlyAfterTheChange() {
        val clock = TestClock()
        val generator = StepGenerator(60, clock::now)

        generator.start()
        clock.advanceSeconds(10)
        generator.setRate(120)
        clock.advanceSeconds(10)

        assertEquals(30L, generator.snapshot().steps)
    }

    @Test
    fun resetClearsTheSessionAndStopsGeneration() {
        val clock = TestClock()
        val generator = StepGenerator(90, clock::now)

        generator.start()
        clock.advanceSeconds(30)
        val result = generator.reset()

        assertEquals(0L, result.steps)
        assertEquals(0L, result.activeDurationMillis)
        assertFalse(result.isRunning)
    }

    @Test
    fun rateMustStayWithinSupportedRange() {
        val clock = TestClock()
        assertInvalidRate { StepGenerator(9, clock::now) }
        assertInvalidRate { StepGenerator(201, clock::now) }
        val generator = StepGenerator(60, clock::now)
        assertInvalidRate { generator.setRate(0) }
        assertTrue(generator.setRate(200).ratePerMinute == 200)
    }

    private fun assertInvalidRate(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    private class TestClock {
        private var nanos = 0L
        fun now(): Long = nanos
        fun advanceSeconds(seconds: Long) {
            nanos += seconds * 1_000_000_000L
        }
    }
}
