package com.callreminder.app.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.data.ReminderDatabase
import com.callreminder.app.ui.AlarmActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AlarmRingService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var currentReminderId: Long = -1L

    private val handler = Handler(Looper.getMainLooper())
    private val timeoutRunnable = Runnable {
        handleRingTimeout()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val targetId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
                if (targetId == -1L || targetId == currentReminderId) {
                    stopRingingAndSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
                if (reminderId == -1L) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startRinging(reminderId)
                return START_NOT_STICKY
            }
            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun startRinging(reminderId: Long) {
        val db = ReminderDatabase.getInstance(this)
        val reminder = db.getById(reminderId)
        if (reminder == null) {
            stopRingingAndSelf()
            return
        }

        // Stop any previous alarm audio/timeout cleanly before starting the new one
        stopMediaAndVibration()
        handler.removeCallbacks(timeoutRunnable)

        currentReminderId = reminderId
        _activeReminder.value = reminder

        val notification = AlarmNotificationHelper.buildAlarmNotification(this, reminder)
        val notificationId = AlarmNotificationHelper.alarmNotificationId(reminderId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(notificationId, notification)
        }

        acquireWakeLock()

        val prefs = PreferencesManager(this)
        if (prefs.playSoundEnabled) {
            startAlarmSound()
        }
        if (prefs.vibrateEnabled) {
            startVibration()
        }

        // Safety auto-stop after configured timeout so alarm doesn't drain battery indefinitely
        val timeoutMs = prefs.ringTimeoutSeconds.coerceIn(15, 300) * 1_000L
        handler.postDelayed(timeoutRunnable, timeoutMs)

        // Proactively launch AlarmActivity if screen is unlocked or allowed by OS
        try {
            val activityIntent = Intent(this, AlarmActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
            }
            startActivity(activityIntent)
        } catch (_: Exception) {
            // Full-screen intent on the notification serves as the OS-sanctioned fallback
        }
    }

    private fun handleRingTimeout() {
        val reminderId = currentReminderId
        if (reminderId != -1L) {
            val reminder = ReminderDatabase.getInstance(this).getById(reminderId)
            if (reminder != null) {
                AlarmScheduler.markMissedOrAdvanceRepeat(this, reminder)
            }
            AlarmNotificationHelper.cancelNotification(this, reminderId)
        }
        stopRingingAndSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "CallReminder::AlarmWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(3 * 60 * 1_000L)
        }
    }

    private fun startAlarmSound() {
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val audioManager = getSystemService(AudioManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioManager != null) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttributes)
                .setWillPauseWhenDucked(false)
                .build()
            audioFocusRequest = request
            audioManager.requestAudioFocus(request)
        }

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(audioAttributes)
                setDataSource(this@AlarmRingService, alarmUri)
                isLooping = true
                prepare()
                start()
            }
        } catch (_: Exception) {
            // Device may lack alarm tone file; vibration + visual notification still alert user
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    private fun startVibration() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        }

        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val pattern = longArrayOf(0, 600, 300, 600, 600)
        vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
    }

    private fun stopMediaAndVibration() {
        try {
            mediaPlayer?.stop()
        } catch (_: IllegalStateException) {
            // Already stopped
        }
        mediaPlayer?.release()
        mediaPlayer = null

        val audioManager = getSystemService(AudioManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioManager != null) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        }

        vibrator?.cancel()
        vibrator = null
    }

    private fun stopRingingAndSelf() {
        handler.removeCallbacks(timeoutRunnable)
        stopMediaAndVibration()
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
        wakeLock = null

        if (currentReminderId != -1L) {
            AlarmNotificationHelper.cancelNotification(this, currentReminderId)
        }
        currentReminderId = -1L
        _activeReminder.value = null

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeoutRunnable)
        stopMediaAndVibration()
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
        if (_activeReminder.value?.id == currentReminderId) {
            _activeReminder.value = null
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.callreminder.app.action.START_RING"
        const val ACTION_STOP = "com.callreminder.app.action.STOP_RING"

        private val _activeReminder = MutableStateFlow<CallReminder?>(null)
        val activeReminder: StateFlow<CallReminder?> = _activeReminder.asStateFlow()

        fun start(context: Context, reminderId: Long) {
            val intent = Intent(context, AlarmRingService::class.java).apply {
                action = ACTION_START
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopIfMatching(context: Context, reminderId: Long) {
            val activeId = _activeReminder.value?.id
            if (activeId != null && activeId != reminderId) return
            val intent = Intent(context, AlarmRingService::class.java)
            try {
                context.stopService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
