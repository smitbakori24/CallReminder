package com.callreminder.app.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.callreminder.app.alarm.AlarmScheduler
import com.callreminder.app.alarm.ReliabilityChecker
import com.callreminder.app.alarm.ReliabilityStatus
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.ui.theme.AlarmAmber
import com.callreminder.app.ui.theme.CallGreen
import com.callreminder.app.util.CallLogHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReliabilitySettingsSheet(
    status: ReliabilityStatus,
    preferences: PreferencesManager,
    onRequestNotificationPermission: () -> Unit,
    onTestAlarmScheduled: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var defaultSnooze by remember { mutableIntStateOf(preferences.defaultSnoozeMinutes) }
    var ringTimeout by remember { mutableIntStateOf(preferences.ringTimeoutSeconds) }
    var soundEnabled by remember { mutableStateOf(preferences.playSoundEnabled) }
    var vibrateEnabled by remember { mutableStateOf(preferences.vibrateEnabled) }
    var autoComplete by remember { mutableStateOf(preferences.autoCompleteOnCall) }

    var missedPrompt by remember { mutableStateOf(preferences.missedCallPromptEnabled) }
    var afterCallPrompt by remember { mutableStateOf(preferences.afterCallPromptEnabled) }
    var directCall by remember { mutableStateOf(preferences.directCallEnabled) }

    var hasCallLog by remember {
        mutableStateOf(
            CallLogHelper.hasCallLogPermission(context) && CallLogHelper.hasPhoneStatePermission(context)
        )
    }
    var hasCallPhone by remember { mutableStateOf(CallLogHelper.hasCallPhonePermission(context)) }

    val callIntegrationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasCallLog = CallLogHelper.hasCallLogPermission(context) && CallLogHelper.hasPhoneStatePermission(context)
        hasCallPhone = CallLogHelper.hasCallPhonePermission(context)
    }

    val directCallLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCallPhone = granted
        if (granted) {
            directCall = true
            preferences.directCallEnabled = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Alarm Reliability & Phone Integration",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Keep these enabled so reminders ring on time and work smoothly with Phone by Google.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            ReliabilityCheckRow(
                title = "Notifications",
                subtitle = if (status.notificationsGranted) "Allowed" else "Required to show alerts",
                ok = status.notificationsGranted,
                onFix = onRequestNotificationPermission
            )
            ReliabilityCheckRow(
                title = "Exact Alarms",
                subtitle = if (status.exactAlarmsGranted) "Allowed — wakes device on time" else "Grant for exact-minute alarm triggering",
                ok = status.exactAlarmsGranted,
                onFix = { ReliabilityChecker.openExactAlarmSettings(context) }
            )
            ReliabilityCheckRow(
                title = "Full-Screen Alerts",
                subtitle = if (status.fullScreenIntentGranted) "Allowed — alarm pops up on lock screen" else "Optional on Android 14+ for lock-screen alert",
                ok = status.fullScreenIntentGranted,
                onFix = { ReliabilityChecker.openFullScreenIntentSettings(context) }
            )
            ReliabilityCheckRow(
                title = "Unrestricted Battery",
                subtitle = if (status.batteryUnrestricted) "No battery throttling" else "Recommended to stop OS from delaying alarms",
                ok = status.batteryUnrestricted,
                onFix = { ReliabilityChecker.openBatteryOptimizationSettings(context) }
            )

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PhoneInTalk,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Phone by Google integration",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            ReliabilityCheckRow(
                title = "Recent Calls & Call Prompts",
                subtitle = if (hasCallLog) {
                    "Enabled — detects missed & ended calls for 1–24h reminders"
                } else {
                    "Enable to show 1-tap 1–24h callback prompts after calls"
                },
                ok = hasCallLog,
                onFix = {
                    callIntegrationLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_CALL_LOG,
                            Manifest.permission.READ_PHONE_STATE
                        )
                    )
                }
            )

            PreferenceSwitchRow(
                title = "Missed-call 1–24h prompt",
                subtitle = "Notify with In 1h / In 3h / Pick 1–24h after missed calls",
                checked = missedPrompt,
                onCheckedChange = {
                    missedPrompt = it
                    preferences.missedCallPromptEnabled = it
                }
            )
            PreferenceSwitchRow(
                title = "After-call 1–24h prompt",
                subtitle = "Offer a quick callback reminder when a call ends",
                checked = afterCallPrompt,
                onCheckedChange = {
                    afterCallPrompt = it
                    preferences.afterCallPromptEnabled = it
                }
            )
            PreferenceSwitchRow(
                title = "Direct one-tap calling",
                subtitle = if (hasCallPhone) {
                    "Calls immediately without an extra dialer tap"
                } else {
                    "Allow Phone permission to call directly on tap"
                },
                checked = directCall && hasCallPhone,
                onCheckedChange = { enabled ->
                    if (enabled && !hasCallPhone) {
                        directCallLauncher.launch(Manifest.permission.CALL_PHONE)
                    } else {
                        directCall = enabled
                        preferences.directCallEnabled = enabled
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    AlarmScheduler.scheduleTestAlarm(context, delaySeconds = 5)
                    onTestAlarmScheduled()
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Send Test Alarm (in 5 sec)", fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            Text("Default snooze duration", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { mins ->
                    FilterChip(
                        selected = defaultSnooze == mins,
                        onClick = {
                            defaultSnooze = mins
                            preferences.defaultSnoozeMinutes = mins
                        },
                        label = { Text("${mins}m") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text("Alarm ring timeout", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 120).forEach { secs ->
                    FilterChip(
                        selected = ringTimeout == secs,
                        onClick = {
                            ringTimeout = secs
                            preferences.ringTimeoutSeconds = secs
                        },
                        label = { Text("${secs}s") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            PreferenceSwitchRow(
                title = "Alarm sound",
                subtitle = "Play your device alarm tone while ringing",
                checked = soundEnabled,
                onCheckedChange = {
                    soundEnabled = it
                    preferences.playSoundEnabled = it
                }
            )
            PreferenceSwitchRow(
                title = "Vibration",
                subtitle = "Vibrate continuously during alarm alerts",
                checked = vibrateEnabled,
                onCheckedChange = {
                    vibrateEnabled = it
                    preferences.vibrateEnabled = it
                }
            )
            PreferenceSwitchRow(
                title = "Auto-complete on call",
                subtitle = "Marks reminder done when you call that contact",
                checked = autoComplete,
                onCheckedChange = {
                    autoComplete = it
                    preferences.autoCompleteOnCall = it
                }
            )
        }
    }
}

@Composable
private fun ReliabilityCheckRow(
    title: String,
    subtitle: String,
    ok: Boolean,
    onFix: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (ok) CallGreen else AlarmAmber,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!ok) {
                TextButton(onClick = onFix) {
                    Text("Enable", fontWeight = FontWeight.Bold)
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.AlarmOn,
                    contentDescription = null,
                    tint = CallGreen.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PreferenceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
