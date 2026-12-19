package org.stepaccess.app

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.StepsRecord
import kotlinx.coroutines.CancellationException
import androidx.health.connect.client.records.metadata.Metadata
import org.stepaccess.core.StepBatch
import org.stepaccess.core.StepSink
import org.stepaccess.core.StepWriteResult
import java.time.ZoneId

class HealthConnectStepSink(context: Context) : StepSink {
    private val client = HealthConnectClient.getOrCreate(context.applicationContext)

    override suspend fun write(batch: StepBatch): StepWriteResult {
        return try {
            val zone = ZoneId.systemDefault()
            client.insertRecords(
                listOf(
                    StepsRecord(
                        count = batch.count,
                        startTime = batch.startTime,
                        startZoneOffset = zone.rules.getOffset(batch.startTime),
                        endTime = batch.endTime,
                        endZoneOffset = zone.rules.getOffset(batch.endTime),
                        metadata = Metadata.manualEntry(
                            clientRecordId = batch.clientRecordId
                        )
                    )
                )
            )
            StepWriteResult.Success
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            StepWriteResult.Failure(error.message ?: error.javaClass.simpleName)
        }
    }
}
