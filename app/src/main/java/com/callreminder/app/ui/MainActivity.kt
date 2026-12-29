package com.callreminder.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.callreminder.app.CallReminderApp
import com.callreminder.app.alarm.AlarmActionReceiver
import com.callreminder.app.alarm.AlarmNotificationHelper
import com.callreminder.app.alarm.AlarmScheduler
import com.callreminder.app.alarm.ReliabilityChecker
import com.callreminder.app.alarm.ReliabilityStatus
import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.data.ReminderDatabase
import com.callreminder.app.data.ReminderStatus
import com.callreminder.app.data.RepeatRule
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import com.callreminder.app.ui.components.ContactAvatar
import com.callreminder.app.ui.components.QuickHourPicker
import com.callreminder.app.ui.components.ReliabilitySettingsSheet
import com.callreminder.app.ui.components.ReminderEditorSheet
import com.callreminder.app.ui.theme.AlarmAmber
import com.callreminder.app.ui.theme.CallGreen
import com.callreminder.app.ui.theme.CallReminderTheme
import com.callreminder.app.ui.theme.MissedRed
import com.callreminder.app.util.TimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as CallReminderApp
        setContent {
            CallReminderTheme {
                CallReminderHomeScreen(
                    database = app.database,
                    preferences = app.preferences
                )
            }
        }
    }
}

private enum class ReminderTab(val title: String) {
    UPCOMING("Upcoming"),
    MISSED("Missed"),
    DONE("Done")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallReminderHomeScreen(
    database: ReminderDatabase,
    preferences: PreferencesManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val allReminders by database.reminders.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<CallReminder?>(null) }
    var quickHourTarget by remember { mutableStateOf<CallReminder?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var reliability by remember { mutableStateOf(ReliabilityChecker.check(context)) }

    // Keep countdown chips fresh every 30 seconds
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    // Re-check system permissions whenever returning from Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reliability = ReliabilityChecker.check(context)
                nowMillis = System.currentTimeMillis()
                database.refreshFlow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        reliability = ReliabilityChecker.check(context)
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !reliability.notificationsGranted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ReliabilityChecker.openAppNotificationSettings(context)
        }
    }

    // Request POST_NOTIFICATIONS politely on first Android 13+ launch
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !reliability.notificationsGranted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val upcomingReminders = remember(allReminders) {
        allReminders.filter {
            it.status == ReminderStatus.SCHEDULED ||
                it.status == ReminderStatus.SNOOZED ||
                it.status == ReminderStatus.RINGING ||
                it.status == ReminderStatus.DISABLED
        }.sortedWith(
            compareBy<CallReminder> { it.status == ReminderStatus.DISABLED }
                .thenBy { it.scheduledTimeMillis }
        )
    }
    val missedReminders = remember(allReminders) {
        allReminders.filter { it.status == ReminderStatus.MISSED }
            .sortedByDescending { it.scheduledTimeMillis }
    }
    val doneReminders = remember(allReminders) {
        allReminders.filter { it.status == ReminderStatus.COMPLETED }
            .sortedByDescending { it.updatedAtMillis }
    }

    val nextActive = upcomingReminders.firstOrNull { it.status.isActive }
    val currentTab = ReminderTab.entries[selectedTab]
    val rawList = when (currentTab) {
        ReminderTab.UPCOMING -> upcomingReminders
        ReminderTab.MISSED -> missedReminders
        ReminderTab.DONE -> doneReminders
    }
    val displayedReminders = remember(rawList, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) rawList
        else rawList.filter {
            it.contactName.lowercase().contains(q) ||
                it.phoneNumber.lowercase().contains(q) ||
                it.note.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingReminder = null
                    showEditor = true
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Schedule Call", fontWeight = FontWeight.SemiBold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Call Reminder",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            nextActive != null ->
                                "Next: ${nextActive.displayName} • ${TimeFormatter.formatRelativeCountdown(nextActive.scheduledTimeMillis, nowMillis).lowercase()}"
                            missedReminders.isNotEmpty() ->
                                "${missedReminders.size} missed call ${if (missedReminders.size == 1) "reminder" else "reminders"}"
                            else -> "No upcoming call reminders"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (missedReminders.isNotEmpty() && nextActive == null) {
                            MissedRed
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = {
                    searchVisible = !searchVisible
                    if (!searchVisible) searchQuery = ""
                }) {
                    Icon(
                        imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search reminders"
                    )
                }

                Box {
                    IconButton(onClick = {
                        reliability = ReliabilityChecker.check(context)
                        showSettings = true
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Alarm reliability",
                            tint = if (reliability.allGood) CallGreen else AlarmAmber
                        )
                    }
                    if (!reliability.allGood) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(AlarmAmber)
                        )
                    }
                }

                IconButton(onClick = {
                    reliability = ReliabilityChecker.check(context)
                    showSettings = true
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Settings"
                    )
                }
            }

            // Inline Reliability Warning Banner (shown only for critical missing permissions)
            AnimatedVisibility(visible = reliability.criticalIssueCount > 0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, AlarmAmber.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                        .clickable { showSettings = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ensure alarms ring on time",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = when {
                                    !reliability.notificationsGranted -> "Allow notifications so alerts can appear."
                                    !reliability.exactAlarmsGranted -> "Allow Exact Alarms for on-the-minute calls."
                                    else -> "Enable full-screen alerts for lock-screen alarms."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(
                            onClick = {
                                when {
                                    !reliability.notificationsGranted -> requestNotificationPermission()
                                    !reliability.exactAlarmsGranted -> ReliabilityChecker.openExactAlarmSettings(context)
                                    else -> ReliabilityChecker.openFullScreenIntentSettings(context)
                                }
                            }
                        ) {
                            Text("Fix", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Search bar
            AnimatedVisibility(visible = searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, number, or note") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                )
            }

            // Tabs
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                val counts = listOf(upcomingReminders.size, missedReminders.size, doneReminders.size)
                ReminderTab.entries.forEachIndexed { index, tab ->
                    val count = counts[index]
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = if (count > 0) "${tab.title} ($count)" else tab.title,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            // Clear done button
            if (currentTab == ReminderTab.DONE && doneReminders.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            database.deleteCompleted()
                            scope.launch {
                                snackbarHostState.showSnackbar("Cleared completed reminders")
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear Done")
                    }
                }
            }

            // List or Empty State
            if (displayedReminders.isEmpty()) {
                EmptyState(
                    tab = currentTab,
                    hasSearchQuery = searchQuery.isNotBlank(),
                    onCreateClick = {
                        editingReminder = null
                        showEditor = true
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = displayedReminders, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            nowMillis = nowMillis,
                            defaultSnoozeMins = preferences.defaultSnoozeMinutes,
                            onCall = {
                                if (preferences.autoCompleteOnCall && reminder.status != ReminderStatus.COMPLETED) {
                                    AlarmScheduler.completeOrAdvanceRepeat(context, reminder)
                                }
                                AlarmActionReceiver.openDialer(context, reminder.phoneNumber)
                            },
                            onSnooze = {
                                AlarmScheduler.snooze(context, reminder, preferences.defaultSnoozeMinutes)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        "Snoozed ${reminder.displayName} by ${preferences.defaultSnoozeMinutes} min"
                                    )
                                }
                            },
                            onQuickHours = {
                                quickHourTarget = reminder
                            },
                            onEdit = {
                                editingReminder = reminder
                                showEditor = true
                            },
                            onToggleEnabled = { enabled ->
                                if (enabled) {
                                    val newTime = if (reminder.scheduledTimeMillis > System.currentTimeMillis() + 5_000L) {
                                        reminder.scheduledTimeMillis
                                    } else {
                                        System.currentTimeMillis() + 15 * 60_000L
                                    }
                                    val updated = database.update(
                                        reminder.copy(
                                            status = ReminderStatus.SCHEDULED,
                                            scheduledTimeMillis = newTime,
                                            originalTimeMillis = newTime
                                        )
                                    )
                                    AlarmScheduler.schedule(context, updated)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Reminder turned on for ${TimeFormatter.formatDateTime(updated.scheduledTimeMillis)}"
                                        )
                                    }
                                } else {
                                    AlarmScheduler.cancel(context, reminder.id)
                                    AlarmNotificationHelper.cancelNotification(context, reminder.id)
                                    database.update(reminder.copy(status = ReminderStatus.DISABLED))
                                }
                            },
                            onDelete = {
                                val deletedCopy = reminder
                                AlarmScheduler.cancel(context, reminder.id)
                                AlarmNotificationHelper.cancelNotification(context, reminder.id)
                                database.delete(reminder.id)
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Deleted ${deletedCopy.displayName}",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        val restored = database.insert(deletedCopy.copy(id = 0L))
                                        if (restored.status.isActive && restored.scheduledTimeMillis > System.currentTimeMillis()) {
                                            AlarmScheduler.schedule(context, restored)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        ReminderEditorSheet(
            editingReminder = editingReminder,
            onDismiss = {
                showEditor = false
                editingReminder = null
            },
            onSave = { reminder ->
                val saved = if (reminder.id == 0L) {
                    database.insert(reminder)
                } else {
                    AlarmScheduler.cancel(context, reminder.id)
                    database.update(reminder)
                }
                val exact = AlarmScheduler.schedule(context, saved)
                showEditor = false
                editingReminder = null
                selectedTab = 0
                reliability = ReliabilityChecker.check(context)

                val message = if (exact) {
                    "Call reminder set for ${TimeFormatter.formatDateTime(saved.scheduledTimeMillis)}"
                } else {
                    "Reminder saved — enable Exact Alarms for on-the-minute alerts"
                }
                scope.launch {
                    snackbarHostState.showSnackbar(message)
                }
            }
        )
    }

    if (showSettings) {
        ReliabilitySettingsSheet(
            status = reliability,
            preferences = preferences,
            onRequestNotificationPermission = requestNotificationPermission,
            onTestAlarmScheduled = {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Test alarm will ring in 5 seconds — you can lock your screen to preview!",
                        duration = SnackbarDuration.Long
                    )
                }
            },
            onDismiss = {
                showSettings = false
                reliability = ReliabilityChecker.check(context)
            }
        )
    }

    quickHourTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { quickHourTarget = null },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Remind to call ${target.displayName}",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tap 1–24 hours to reschedule this alarm",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                QuickHourPicker(
                    showSliderConfirmButton = true,
                    onSelectHours = { hours ->
                        val triggerAt = System.currentTimeMillis() + hours * 3_600_000L
                        AlarmScheduler.cancel(context, target.id)
                        AlarmNotificationHelper.cancelNotification(context, target.id)
                        val updated = database.update(
                            target.copy(
                                scheduledTimeMillis = triggerAt,
                                originalTimeMillis = triggerAt,
                                status = ReminderStatus.SCHEDULED,
                                snoozeCount = 0
                            )
                        )
                        AlarmScheduler.schedule(context, updated)
                        quickHourTarget = null
                        selectedTab = 0
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Rescheduled ${updated.displayName} in ${hours}h (${TimeFormatter.formatTime(triggerAt)})"
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: CallReminder,
    nowMillis: Long,
    defaultSnoozeMins: Int,
    onCall: () -> Unit,
    onSnooze: () -> Unit,
    onQuickHours: () -> Unit,
    onEdit: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val isDisabled = reminder.status == ReminderStatus.DISABLED
    val isMissed = reminder.status == ReminderStatus.MISSED
    val isDone = reminder.status == ReminderStatus.COMPLETED
    val isSnoozed = reminder.status == ReminderStatus.SNOOZED
    val isRinging = reminder.status == ReminderStatus.RINGING

    val badgeContainerColor = when {
        isMissed || isRinging -> MaterialTheme.colorScheme.errorContainer
        isSnoozed -> MaterialTheme.colorScheme.tertiaryContainer
        isDone -> MaterialTheme.colorScheme.secondaryContainer
        isDisabled -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeContentColor = when {
        isMissed || isRinging -> MaterialTheme.colorScheme.onErrorContainer
        isSnoozed -> MaterialTheme.colorScheme.onTertiaryContainer
        isDone -> MaterialTheme.colorScheme.onSecondaryContainer
        isDisabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val badgeText = when {
        isRinging -> "Ringing now"
        isMissed -> "Missed • ${TimeFormatter.formatRelativeCountdown(reminder.scheduledTimeMillis, nowMillis)}"
        isDone -> "Completed"
        isDisabled -> "Paused"
        isSnoozed -> "Snoozed • ${TimeFormatter.formatRelativeCountdown(reminder.scheduledTimeMillis, nowMillis)}"
        else -> TimeFormatter.formatRelativeCountdown(reminder.scheduledTimeMillis, nowMillis)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isMissed) MissedRed.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (isDisabled) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ContactAvatar(
                    initials = reminder.initials,
                    seedKey = reminder.displayName + reminder.phoneNumber,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isDisabled) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = reminder.phoneNumber,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (!isDone && !isMissed) {
                    Switch(
                        checked = reminder.status != ReminderStatus.DISABLED,
                        onCheckedChange = onToggleEnabled
                    )
                }
            }

            if (reminder.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = reminder.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeContainerColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = badgeContentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeContentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (reminder.repeatRule != RepeatRule.NONE) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = reminder.repeatRule.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = TimeFormatter.formatDateTime(reminder.scheduledTimeMillis, nowMillis),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onCall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CallGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call", style = MaterialTheme.typography.labelLarge)
                }

                if (!isDone) {
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = onSnooze,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("+${defaultSnoozeMins}m")
                    }
                }

                Spacer(modifier = Modifier.width(2.dp))
                TextButton(
                    onClick = onQuickHours,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("1–24h")
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit reminder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete reminder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(
    tab: ReminderTab,
    hasSearchQuery: Boolean,
    onCreateClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.size(84.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when (tab) {
                        ReminderTab.UPCOMING -> Icons.Rounded.Alarm
                        ReminderTab.MISSED -> Icons.Rounded.CheckCircle
                        ReminderTab.DONE -> Icons.Rounded.Call
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = when {
                hasSearchQuery -> "No matching reminders"
                tab == ReminderTab.UPCOMING -> "Never forget an important call"
                tab == ReminderTab.MISSED -> "All caught up!"
                else -> "No completed calls yet"
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when {
                hasSearchQuery -> "Try a different name, phone number, or note."
                tab == ReminderTab.UPCOMING -> "Pick a contact, date, and time to get an alarm-style call reminder."
                tab == ReminderTab.MISSED -> "Any missed call alarms will appear here so you can call back."
                else -> "Finished call reminders will be archived here."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasSearchQuery && tab == ReminderTab.UPCOMING) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onCreateClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Schedule your first call", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
