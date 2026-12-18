package org.stepaccess.core

data class StepSnapshot(
    val steps: Long,
    val activeDurationMillis: Long,
    val ratePerMinute: Int,
    val isRunning: Boolean
)
