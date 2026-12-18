package org.stepaccess.core

import java.time.Instant

data class StepBatch(
    val count: Long,
    val startTime: Instant,
    val endTime: Instant,
    val clientRecordId: String
)

sealed interface StepWriteResult {
    data object Success : StepWriteResult
    data class Failure(val reason: String) : StepWriteResult
}

fun interface StepSink {
    suspend fun write(batch: StepBatch): StepWriteResult
}
