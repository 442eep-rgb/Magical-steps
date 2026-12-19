package org.stepaccess.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.health.connect.client.HealthConnectClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.stepaccess.core.StepBatch
import org.stepaccess.core.StepGenerator
import org.stepaccess.core.StepWriteResult
import java.time.Instant
import java.util.UUID

class StepTrackingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushMutex = Mutex()
    private var generator: StepGenerator? = null
    private var tickJob: Job? = null
    private var sessionId = ""
    private var sequence = 0L
    private var flushedSteps = 0L
    private var lastFlushTime = Instant.EPOCH
    private var pendingBatch: StepBatch? = null
    private var stopRequested = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startSession(intent.getIntExtra(EXTRA_RATE, StepGenerator.DEFAULT_RATE))
            ACTION_STOP -> stopSession()
        }
        return START_NOT_STICKY
    }

    private fun startSession(rate: Int) {
        if (generator != null) return
        sessionId = UUID.randomUUID().toString()
        sequence = 0L
        flushedSteps = 0L
        lastFlushTime = Instant.now()
        pendingBatch = null
        stopRequested = false
        generator = StepGenerator(rate, SystemClock::elapsedRealtimeNanos).also { it.start() }
        startAsForeground()
        tickJob = serviceScope.launch {
            while (generator != null) {
                delay(FLUSH_INTERVAL_MILLIS)
                val saved = flushPending()
                updateNotification()
                if (stopRequested && saved) {
                    finishService()
                    break
                }
            }
        }
    }

    private fun stopSession() {
        val activeGenerator = generator ?: run {
            stopSelf()
            return
        }
        activeGenerator.stop()
        stopRequested = true
        serviceScope.launch {
            while (generator != null) {
                if (flushPending()) {
                    finishService()
                    break
                }
                updateNotification()
                delay(RETRY_INTERVAL_MILLIS)
            }
        }
    }

    private suspend fun flushPending(): Boolean = flushMutex.withLock {
        val activeGenerator = generator ?: return@withLock true
        val snapshot = activeGenerator.snapshot()
        if (pendingBatch == null) {
            val unflushed = snapshot.steps - flushedSteps
            if (unflushed <= 0L) return@withLock true
            val end = Instant.now().let {
                if (it.isAfter(lastFlushTime)) it else lastFlushTime.plusMillis(1)
            }
            pendingBatch = StepBatch(
                count = unflushed,
                startTime = lastFlushTime,
                endTime = end,
                clientRecordId = "$sessionId-$sequence"
            )
        }

        when (HealthConnectStepSink(this).write(requireNotNull(pendingBatch))) {
            StepWriteResult.Success -> {
                val batch = requireNotNull(pendingBatch)
                flushedSteps += batch.count
                lastFlushTime = batch.endTime
                sequence++
                pendingBatch = null
                true
            }
            is StepWriteResult.Failure -> false
        }
    }

    private fun startAsForeground() {
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, StepTrackingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val steps = generator?.snapshot()?.steps ?: 0L
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_steps, steps))
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(R.string.stop),
                    stopPendingIntent
                ).build()
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun finishService() {
        generator = null
        tickJob?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        generator = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "org.stepaccess.app.action.START"
        const val ACTION_STOP = "org.stepaccess.app.action.STOP"
        const val EXTRA_RATE = "rate"
        private const val CHANNEL_ID = "step_tracking"
        private const val NOTIFICATION_ID = 41
        private const val STOP_REQUEST_CODE = 42
        private const val FLUSH_INTERVAL_MILLIS = 60_000L
        private const val RETRY_INTERVAL_MILLIS = 5_000L
    }
}
