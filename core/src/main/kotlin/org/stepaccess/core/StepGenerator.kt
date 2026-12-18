package org.stepaccess.core

class StepGenerator(
    ratePerMinute: Int = DEFAULT_RATE,
    private val clockNanos: () -> Long = System::nanoTime
) {
    var ratePerMinute: Int = ratePerMinute
        private set

    private var running = false
    private var lastUpdateNanos = 0L
    private var activeNanos = 0L
    private var steps = 0L
    private var fractionalNumerator = 0L

    init {
        require(ratePerMinute in MIN_RATE..MAX_RATE) {
            "Rate must be between $MIN_RATE and $MAX_RATE steps per minute"
        }
    }

    @Synchronized
    fun start(): StepSnapshot {
        if (!running) {
            lastUpdateNanos = clockNanos()
            running = true
        }
        return snapshot()
    }

    @Synchronized
    fun stop(): StepSnapshot {
        if (running) {
            advanceTo(clockNanos())
            running = false
        }
        return snapshot()
    }

    @Synchronized
    fun reset(): StepSnapshot {
        running = false
        lastUpdateNanos = 0L
        activeNanos = 0L
        steps = 0L
        fractionalNumerator = 0L
        return snapshot()
    }

    @Synchronized
    fun setRate(stepsPerMinute: Int): StepSnapshot {
        require(stepsPerMinute in MIN_RATE..MAX_RATE) {
            "Rate must be between $MIN_RATE and $MAX_RATE steps per minute"
        }
        if (running) advanceTo(clockNanos())
        ratePerMinute = stepsPerMinute
        return snapshot()
    }

    @Synchronized
    fun snapshot(): StepSnapshot {
        if (running) advanceTo(clockNanos())
        return StepSnapshot(
            steps = steps,
            activeDurationMillis = activeNanos / NANOS_PER_MILLI,
            ratePerMinute = ratePerMinute,
            isRunning = running
        )
    }

    private fun advanceTo(nowNanos: Long) {
        val delta = (nowNanos - lastUpdateNanos).coerceAtLeast(0L)
        if (delta == 0L) return

        activeNanos += delta
        val wholeMinutes = delta / NANOS_PER_MINUTE
        val remainingNanos = delta % NANOS_PER_MINUTE
        val numerator = remainingNanos * ratePerMinute + fractionalNumerator

        steps += wholeMinutes * ratePerMinute + numerator / NANOS_PER_MINUTE
        fractionalNumerator = numerator % NANOS_PER_MINUTE
        lastUpdateNanos = nowNanos
    }

    companion object {
        const val DEFAULT_RATE = 90
        const val MIN_RATE = 10
        const val MAX_RATE = 200
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val NANOS_PER_MINUTE = 60_000_000_000L
    }
}
