package com.callreminder.app.ui

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callreminder.app.alarm.AlarmActionReceiver
import com.callreminder.app.alarm.AlarmNotificationHelper
import com.callreminder.app.alarm.AlarmRingService
import com.callreminder.app.alarm.AlarmScheduler
import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.data.ReminderDatabase
import com.callreminder.app.data.ReminderStatus
import com.callreminder.app.ui.components.ContactAvatar
import com.callreminder.app.ui.theme.CallGreenDark
import com.callreminder.app.ui.theme.CallReminderTheme
import com.callreminder.app.util.TimeFormatter

class AlarmActivity : ComponentActivity() {
    private var initialReminder by mutableStateOf<CallReminder?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWindow()
        loadReminderFromIntent(intent)

        val prefs = PreferencesManager(this)
        setContent {
            CallReminderTheme(darkTheme = true) {
                val activeFromService by AlarmRingService.activeReminder.collectAsState()
                val reminder = activeFromService ?: initialReminder
                if (reminder == null) {
                    finish()
                    return@CallReminderTheme
                }

                AlarmAlertScreen(
                    reminder = reminder,
                    defaultSnoozeMins = prefs.defaultSnoozeMinutes,
                    onCallNow = {
                        if (prefs.autoCompleteOnCall || reminder.isTest) {
                            AlarmScheduler.completeOrAdvanceRepeat(this, reminder)
                        } else {
                            AlarmNotificationHelper.cancelNotification(this, reminder.id)
                            AlarmRingService.stopIfMatching(this, reminder.id)
                        }
                        dismissKeyguardAndRun {
                            AlarmActionReceiver.openDialer(this, reminder.phoneNumber)
                            finish()
                        }
                    },
                    onMessage = {
                        AlarmNotificationHelper.cancelNotification(this, reminder.id)
                        AlarmRingService.stopIfMatching(this, reminder.id)
                        dismissKeyguardAndRun {
                            AlarmActionReceiver.openSms(this, reminder.phoneNumber)
                            finish()
                        }
                    },
                    onSnooze = { mins ->
                        AlarmScheduler.snooze(this, reminder, mins)
                        finish()
                    },
                    onDismiss = {
                        AlarmScheduler.completeOrAdvanceRepeat(this, reminder)
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        loadReminderFromIntent(intent)
    }

    private fun loadReminderFromIntent(intent: Intent?) {
        val reminderId = intent?.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L) ?: -1L
        if (reminderId != -1L) {
            initialReminder = ReminderDatabase.getInstance(this).getById(reminderId)
        }
    }

    private fun configureLockScreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun dismissKeyguardAndRun(action: () -> Unit) {
        val km = getSystemService(KeyguardManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km != null && km.isKeyguardLocked) {
            km.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() = action()
                    override fun onDismissCancelled() = action()
                    override fun onDismissError() = action()
                }
            )
        } else {
            action()
        }
    }
}

@Composable
private fun AlarmAlertScreen(
    reminder: CallReminder,
    defaultSnoozeMins: Int,
    onCallNow: () -> Unit,
    onMessage: () -> Unit,
    onSnooze: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "alarmPulse")
    val outerScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outerScale"
    )
    val outerAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outerAlpha"
    )
    val innerScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, delayMillis = 200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "innerScale"
    )
    val innerAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, delayMillis = 200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "innerAlpha"
    )

    val snoozeOptions = listOf(5, 10, 30).let { base ->
        if (defaultSnoozeMins in base) base else (listOf(defaultSnoozeMins) + base).take(3).sorted()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1628),
                        Color(0xFF12233F),
                        Color(0xFF091322)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Pill badge
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF1E3A8A).copy(alpha = 0.55f),
                border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = Color(0xFF93C5FD),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            reminder.isTest -> "TEST CALL ALARM"
                            reminder.status == ReminderStatus.SNOOZED || reminder.snoozeCount > 0 -> "SNOOZED CALL REMINDER"
                            else -> "CALL REMINDER"
                        },
                        color = Color(0xFFDBEAFE),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Time to call",
                color = Color(0xFF94A3B8),
                fontSize = 15.sp
            )

            Spacer(modifier = Modifier.weight(0.7f))

            // Pulsing Contact Avatar
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(180.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .scale(outerScale)
                        .background(CallGreenDark.copy(alpha = outerAlpha), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .scale(innerScale)
                        .background(CallGreenDark.copy(alpha = innerAlpha), CircleShape)
                )
                ContactAvatar(
                    initials = reminder.initials,
                    seedKey = reminder.displayName + reminder.phoneNumber,
                    size = 112.dp,
                    fontSize = 38.sp
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = reminder.displayName,
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = reminder.phoneNumber,
                color = Color(0xFFCBD5E1),
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Scheduled for ${TimeFormatter.formatTime(reminder.scheduledTimeMillis)}",
                color = Color(0xFF94A3B8),
                fontSize = 14.sp
            )

            if (reminder.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = "\"${reminder.note}\"",
                        color = Color(0xFFE2E8F0),
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Primary Call Now CTA
            Button(
                onClick = onCallNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CallGreenDark,
                    contentColor = Color(0xFF022C22)
                ),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
            ) {
                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Call Now",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Snooze pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                snoozeOptions.forEach { mins ->
                    OutlinedButton(
                        onClick = { onSnooze(mins) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFF475569)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(0xFFE2E8F0)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${mins}m", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMessage,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFFCBD5E1)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Message")
                }

                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF7F1D1D)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFFFCA5A5)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dismiss")
                }
            }
        }
    }
}
