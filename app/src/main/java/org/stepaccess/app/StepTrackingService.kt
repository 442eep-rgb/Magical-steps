package org.stepaccess.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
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
import org.stepaccess.core.StepSnapshot
import org.stepaccess.core.StepWriteResult
import java.time.Instant
import java.util.UUID

class StepTrackingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushMutex = Mutex()
    private val stepSink by lazy { HealthConnectStepSink(this) }
    private var generator: StepGenerator? = null
    private var tickJob: Job? = null
    private var sessionId = ""
    private var sequence = 0L
    private var flushedSteps = 0L
    private var lastFlushTime = Instant.EPOCH
    private var lastFlushElapsed = 0L
    private var pendingBatch: StepBatch? = null
    private var lastWriteError: String? = null
    private var stopRequested = false
    private var foregroundStarted = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                try {
                    startSession(intent.getIntExtra(EXTRA_RATE, StepGenerator.DEFAULT_RATE))
                } catch (_: Exception) {
                    generator = null
                    if (foregroundStarted) stopForeground(STOP_FOREGROUND_REMOVE)
                    sendState(false, startFailed = true)
                    stopSelf()
                }
            }
            ACTION_STOP -> stopSession()
            ACTION_QUERY -> {
                sendState(generator != null)
                if (generator == null) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startSession(rate: Int) {
        if (generator != null) {
            sendState(true)
            return
        }
        sessionId = UUID.randomUUID().toString()
        sequence = 0L
        flushedSteps = 0L
        lastFlushTime = Instant.now()
        lastFlushElapsed = SystemClock.elapsedRealtime()
        pendingBatch = null
        lastWriteError = null
        stopRequested = false
        generator = StepGenerator(rate, SystemClock::elapsedRealtimeNanos).also { it.start() }
        startAsForeground()
        sendState(true)
        tickJob = serviceScope.launch {
            var lastNotificationElapsed = lastFlushElapsed
            while (generator != null) {
                delay(1_000)
                sendState(true)
                val now = SystemClock.elapsedRealtime()
                val flushDue = stopRequested || now - lastFlushElapsed >= FLUSH_INTERVAL_MILLIS
                if (flushDue) {
                    val saved = flushPending()
                    if (saved) {
                        lastFlushElapsed = SystemClock.elapsedRealtime()
                        if (stopRequested) {
                            finishService()
                            break
                        }
                    } else {
                        updateNotification()
                        delay(RETRY_INTERVAL_MILLIS)
                    }
                } else if (now - lastNotificationElapsed >= NOTIFICATION_INTERVAL_MILLIS) {
                    updateNotification()
                    lastNotificationElapsed = now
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
        sendState(true)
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

        when (val result = stepSink.write(requireNotNull(pendingBatch))) {
            StepWriteResult.Success -> {
                val batch = requireNotNull(pendingBatch)
                flushedSteps += batch.count
                lastFlushTime = batch.endTime
                sequence++
                pendingBatch = null
                lastWriteError = null
                true
            }
            is StepWriteResult.Failure -> {
                lastWriteError = result.reason
                false
            }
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
            foregroundStarted = true
        } else {
            startForeground(NOTIFICATION_ID, notification)
            foregroundStarted = true
        }
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification())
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
        val message = if (lastWriteError == null) {
            getString(R.string.notification_steps, steps)
        } else {
            getString(R.string.notification_save_retry, steps)
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(message)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_media_pause),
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

    private fun sendState(serviceActive: Boolean, startFailed: Boolean = false) {
        val state = generator?.snapshot() ?: StepSnapshot(
            steps = 0L,
            activeDurationMillis = 0L,
            ratePerMinute = StepGenerator.DEFAULT_RATE,
            isRunning = false
        )
        sendBroadcast(
            Intent(ACTION_STATE).setPackage(packageName)
                .putExtra(EXTRA_STEPS, state.steps)
                .putExtra(EXTRA_DURATION, state.activeDurationMillis)
                .putExtra(EXTRA_RATE, state.ratePerMinute)
                .putExtra(EXTRA_RUNNING, state.isRunning)
                .putExtra(EXTRA_SERVICE_ACTIVE, serviceActive)
                .putExtra(EXTRA_START_FAILED, startFailed)
        )
    }

    private fun finishService() {
        sendState(false)
        generator = null
        tickJob?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        foregroundStarted = false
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
        const val ACTION_QUERY = "org.stepaccess.app.action.QUERY"
        const val ACTION_STATE = "org.stepaccess.app.action.STATE"
        const val EXTRA_RATE = "rate"
        const val EXTRA_STEPS = "steps"
        const val EXTRA_DURATION = "duration"
        const val EXTRA_RUNNING = "running"
        const val EXTRA_SERVICE_ACTIVE = "service_active"
        const val EXTRA_START_FAILED = "start_failed"
        private const val CHANNEL_ID = "step_tracking"
        private const val NOTIFICATION_ID = 41
        private const val STOP_REQUEST_CODE = 42
        private const val FLUSH_INTERVAL_MILLIS = 60_000L
        private const val RETRY_INTERVAL_MILLIS = 5_000L
        private const val NOTIFICATION_INTERVAL_MILLIS = 10_000L
    }
}
