package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AudioQualityOption
import com.example.data.AudioSourceOption
import com.example.data.CallDirection
import com.example.data.CallRecording
import com.example.data.MumuDatabase
import com.example.data.RecorderPreferences
import com.example.data.RecordingRepository
import com.example.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.sqrt

class CallRecordingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var currentDirection: CallDirection = CallDirection.MANUAL
    private var currentCallerLabel: String = ""
    private var currentPhoneNumber: String? = null
    private var currentAudioSourceKey: String = AudioSourceOption.VOICE_COMMUNICATION.key

    private var recordingStartRealtimeMs: Long = 0L
    private var accumulatedDurationMs: Long = 0L
    private var isPaused: Boolean = false
    private var isRecording: Boolean = false

    private var startDelayJob: Job? = null
    private var meterJob: Job? = null

    private lateinit var preferences: RecorderPreferences
    private lateinit var repository: RecordingRepository

    override fun onCreate() {
        super.onCreate()
        preferences = RecorderPreferences(applicationContext)
        repository = RecordingRepository(MumuDatabase.getInstance(applicationContext).callRecordingDao())
        ensureNotificationChannels(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_RECORDING -> {
                val direction = CallDirection.fromCode(intent.getStringExtra(EXTRA_DIRECTION))
                val callerLabel = intent.getStringExtra(EXTRA_CALLER_LABEL).orEmpty()
                val phoneNumber = intent.getStringExtra(EXTRA_PHONE_NUMBER)
                val delaySeconds = intent.getIntExtra(EXTRA_DELAY_SECONDS, 0)
                handleStartRequest(direction, callerLabel, phoneNumber, delaySeconds)
            }

            ACTION_PAUSE_RECORDING -> pauseRecording()
            ACTION_RESUME_RECORDING -> resumeRecording()
            ACTION_STOP_RECORDING -> stopAndSaveRecording()
            ACTION_STOP_IF_CALL_RECORDING -> {
                if (isRecording && currentDirection != CallDirection.MANUAL) {
                    stopAndSaveRecording()
                } else if (startDelayJob?.isActive == true) {
                    startDelayJob?.cancel()
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun handleStartRequest(
        direction: CallDirection,
        callerLabel: String,
        phoneNumber: String?,
        delaySeconds: Int
    ) {
        if (isRecording) return

        val hasAudioPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasAudioPerm) {
            RecordingStateHolder.onRecordingError(getString(R.string.error_recording_failed))
            stopSelf()
            return
        }

        cancelIncomingCallNotification(this)

        val resolvedLabel = callerLabel.ifBlank {
            when (direction) {
                CallDirection.INCOMING -> getString(R.string.direction_incoming)
                CallDirection.OUTGOING -> getString(R.string.direction_outgoing)
                CallDirection.MANUAL -> getString(R.string.direction_manual)
            }
        }

        val notification = buildRecordingNotification(
            title = getString(R.string.notif_recording_title),
            subtitle = resolvedLabel
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID_RECORDING,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID_RECORDING, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to enter foreground microphone service", e)
            RecordingStateHolder.onRecordingError(getString(R.string.error_recording_failed))
            stopSelf()
            return
        }

        startDelayJob?.cancel()
        startDelayJob = serviceScope.launch {
            if (delaySeconds > 0) {
                delay(delaySeconds * 1000L)
            }
            beginMediaRecorder(direction, resolvedLabel, phoneNumber)
        }
    }

    private suspend fun beginMediaRecorder(
        direction: CallDirection,
        callerLabel: String,
        phoneNumber: String?
    ) {
        val settings = preferences.getCurrentSettings()
        val recordingsDir = File(filesDir, RECORDINGS_FOLDER).apply { mkdirs() }
        val fileName = "mumu_${FormatUtils.formatFileTimestamp(System.currentTimeMillis())}.m4a"
        val targetFile = File(recordingsDir, fileName)

        val preferredSource = settings.audioSource
        val fallbackSources = buildList {
            add(preferredSource.mediaRecorderSource)
            if (preferredSource.mediaRecorderSource != MediaRecorder.AudioSource.MIC) {
                add(MediaRecorder.AudioSource.MIC)
            }
        }

        var startedRecorder: MediaRecorder? = null
        var usedSource = preferredSource.mediaRecorderSource

        for (source in fallbackSources) {
            val candidate = createMediaRecorder()
            try {
                configureRecorder(candidate, source, settings.audioQuality, targetFile)
                candidate.prepare()
                candidate.start()
                startedRecorder = candidate
                usedSource = source
                break
            } catch (e: Exception) {
                Log.w(TAG, "MediaRecorder start failed for source=$source", e)
                runCatching { candidate.reset() }
                runCatching { candidate.release() }
            }
        }

        if (startedRecorder == null) {
            runCatching { if (targetFile.exists()) targetFile.delete() }
            RecordingStateHolder.onRecordingError(getString(R.string.error_recording_failed))
            stopForegroundCompat()
            stopSelf()
            return
        }

        mediaRecorder = startedRecorder
        outputFile = targetFile
        currentDirection = direction
        currentCallerLabel = callerLabel
        currentPhoneNumber = phoneNumber?.takeIf { it.isNotBlank() }
        currentAudioSourceKey = AudioSourceOption.entries
            .firstOrNull { it.mediaRecorderSource == usedSource }?.key
            ?: preferredSource.key

        accumulatedDurationMs = 0L
        recordingStartRealtimeMs = SystemClock.elapsedRealtime()
        isPaused = false
        isRecording = true

        RecordingStateHolder.onRecordingStarted(direction, callerLabel)
        startMeteringLoop()
    }

    private fun createMediaRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
    }

    private fun configureRecorder(
        recorder: MediaRecorder,
        audioSource: Int,
        quality: AudioQualityOption,
        output: File
    ) {
        recorder.setAudioSource(audioSource)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        recorder.setAudioEncodingBitRate(quality.bitRate)
        recorder.setAudioSamplingRate(quality.sampleRate)
        recorder.setAudioChannels(1)
        recorder.setOutputFile(output.absolutePath)
    }

    private fun startMeteringLoop() {
        meterJob?.cancel()
        meterJob = serviceScope.launch {
            while (isActive && isRecording) {
                if (!isPaused) {
                    val elapsed = accumulatedDurationMs + (SystemClock.elapsedRealtime() - recordingStartRealtimeMs)
                    val maxAmp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val normalized = sqrt((maxAmp / 32767f).coerceIn(0f, 1f))
                    RecordingStateHolder.onAmplitudeSample(
                        elapsedMs = elapsed,
                        normalizedAmplitude = normalized.coerceAtLeast(0.08f)
                    )
                }
                delay(85L)
            }
        }
    }

    private fun pauseRecording() {
        if (!isRecording || isPaused) return
        try {
            mediaRecorder?.pause()
            accumulatedDurationMs += SystemClock.elapsedRealtime() - recordingStartRealtimeMs
            isPaused = true
            RecordingStateHolder.onRecordingPaused()
            updateNotification(
                title = getString(R.string.notif_recording_paused_title),
                subtitle = currentCallerLabel
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to pause recording", e)
        }
    }

    private fun resumeRecording() {
        if (!isRecording || !isPaused) return
        try {
            mediaRecorder?.resume()
            recordingStartRealtimeMs = SystemClock.elapsedRealtime()
            isPaused = false
            RecordingStateHolder.onRecordingResumed()
            updateNotification(
                title = getString(R.string.notif_recording_title),
                subtitle = currentCallerLabel
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume recording", e)
        }
    }

    private fun stopAndSaveRecording() {
        startDelayJob?.cancel()
        meterJob?.cancel()

        if (!isRecording) {
            stopForegroundCompat()
            stopSelf()
            return
        }

        val finalDurationMs = if (isPaused) {
            accumulatedDurationMs
        } else {
            accumulatedDurationMs + (SystemClock.elapsedRealtime() - recordingStartRealtimeMs)
        }.coerceAtLeast(500L)

        val recorder = mediaRecorder
        val file = outputFile
        mediaRecorder = null
        outputFile = null
        isRecording = false
        isPaused = false

        var stoppedCleanly = false
        if (recorder != null) {
            try {
                recorder.stop()
                stoppedCleanly = true
            } catch (e: Exception) {
                Log.w(TAG, "MediaRecorder stop threw exception (short recording)", e)
            } finally {
                runCatching { recorder.reset() }
                runCatching { recorder.release() }
            }
        }

        val savedDirection = currentDirection
        val savedCallerLabel = currentCallerLabel
        val savedPhone = currentPhoneNumber
        val savedSourceKey = currentAudioSourceKey

        serviceScope.launch(Dispatchers.IO) {
            if (file != null && file.exists() && file.length() > 0L && stoppedCleanly) {
                val now = System.currentTimeMillis()
                val title = if (!savedPhone.isNullOrBlank()) {
                    savedPhone
                } else {
                    FormatUtils.formatDefaultTitle(savedCallerLabel, now)
                }
                val entity = CallRecording(
                    title = title,
                    phoneNumber = savedPhone,
                    direction = savedDirection.code,
                    filePath = file.absolutePath,
                    durationMs = finalDurationMs,
                    fileSizeBytes = file.length(),
                    createdAt = now,
                    isFavorite = false,
                    notes = "",
                    audioSourceKey = savedSourceKey
                )
                repository.insertRecording(entity)
                val settings = preferences.getCurrentSettings()
                if (settings.autoDeleteDays > 0) {
                    repository.cleanupOldRecordings(settings.autoDeleteDays)
                }
                RecordingStateHolder.onRecordingSaved()
            } else {
                runCatching { file?.delete() }
                RecordingStateHolder.onRecordingSaved()
            }
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun updateNotification(title: String, subtitle: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val notification = buildRecordingNotification(title, subtitle)
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID_RECORDING, notification)
    }

    private fun buildRecordingNotification(title: String, subtitle: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_RECORDER, true)
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, CallRecordingService::class.java).apply {
            action = ACTION_STOP_RECORDING
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_RECORDING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.notif_recording_stop_action),
                stopPendingIntent
            )
            .build()
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        meterJob?.cancel()
        startDelayJob?.cancel()
        runCatching {
            mediaRecorder?.release()
            mediaRecorder = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CallRecordingService"
        private const val RECORDINGS_FOLDER = "recordings"

        const val CHANNEL_RECORDING = "mumu_recording_channel"
        const val CHANNEL_INCOMING = "mumu_incoming_call_channel"
        const val NOTIFICATION_ID_RECORDING = 2001
        const val NOTIFICATION_ID_INCOMING = 2002

        const val ACTION_START_RECORDING = "com.example.action.START_RECORDING"
        const val ACTION_PAUSE_RECORDING = "com.example.action.PAUSE_RECORDING"
        const val ACTION_RESUME_RECORDING = "com.example.action.RESUME_RECORDING"
        const val ACTION_STOP_RECORDING = "com.example.action.STOP_RECORDING"
        const val ACTION_STOP_IF_CALL_RECORDING = "com.example.action.STOP_IF_CALL_RECORDING"

        const val EXTRA_DIRECTION = "extra_direction"
        const val EXTRA_CALLER_LABEL = "extra_caller_label"
        const val EXTRA_PHONE_NUMBER = "extra_phone_number"
        const val EXTRA_DELAY_SECONDS = "extra_delay_seconds"

        fun ensureNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return

                val recordingChannel = NotificationChannel(
                    CHANNEL_RECORDING,
                    context.getString(R.string.notif_channel_recording_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.notif_channel_recording_desc)
                    setShowBadge(false)
                }

                val incomingChannel = NotificationChannel(
                    CHANNEL_INCOMING,
                    context.getString(R.string.notif_channel_incoming_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notif_channel_incoming_desc)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }

                manager.createNotificationChannel(recordingChannel)
                manager.createNotificationChannel(incomingChannel)
            }
        }

        fun showIncomingCallNotification(context: Context, callerLabel: String) {
            ensureNotificationChannels(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                putExtra(MainActivity.EXTRA_OPEN_RECORDER, true)
                putExtra(MainActivity.EXTRA_INCOMING_CALLER, callerLabel)
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                202,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val subtitle = if (callerLabel.isNotBlank()) {
                "$callerLabel • ${context.getString(R.string.notif_incoming_body)}"
            } else {
                context.getString(R.string.notif_incoming_body)
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_INCOMING)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(context.getString(R.string.notif_incoming_title))
                .setContentText(subtitle)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)
                .addAction(
                    android.R.drawable.ic_btn_speak_now,
                    context.getString(R.string.notif_open_action),
                    openPendingIntent
                )
                .build()

            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_INCOMING, notification)
        }

        fun cancelIncomingCallNotification(context: Context) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_INCOMING)
        }

        fun startRecording(
            context: Context,
            direction: CallDirection,
            callerLabel: String = "",
            phoneNumber: String? = null,
            delaySeconds: Int = 0
        ) {
            val intent = Intent(context, CallRecordingService::class.java).apply {
                action = ACTION_START_RECORDING
                putExtra(EXTRA_DIRECTION, direction.code)
                putExtra(EXTRA_CALLER_LABEL, callerLabel)
                putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
                putExtra(EXTRA_DELAY_SECONDS, delaySeconds)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseRecording(context: Context) {
            val intent = Intent(context, CallRecordingService::class.java).apply {
                action = ACTION_PAUSE_RECORDING
            }
            context.startService(intent)
        }

        fun resumeRecording(context: Context) {
            val intent = Intent(context, CallRecordingService::class.java).apply {
                action = ACTION_RESUME_RECORDING
            }
            context.startService(intent)
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, CallRecordingService::class.java).apply {
                action = ACTION_STOP_RECORDING
            }
            context.startService(intent)
        }

        fun stopIfCallRecording(context: Context) {
            val intent = Intent(context, CallRecordingService::class.java).apply {
                action = ACTION_STOP_IF_CALL_RECORDING
            }
            runCatching { context.startService(intent) }
        }
    }
}
