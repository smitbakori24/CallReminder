package com.callreminder.app.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.ReminderStatus
import com.callreminder.app.data.RepeatRule
import com.callreminder.app.ui.theme.CallGreen
import com.callreminder.app.ui.theme.MissedRed
import com.callreminder.app.util.CallLogHelper
import com.callreminder.app.util.RecentCallEntry
import com.callreminder.app.util.RecentCallType
import com.callreminder.app.util.TimeFormatter
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderEditorSheet(
    editingReminder: CallReminder?,
    onDismiss: () -> Unit,
    onSave: (CallReminder) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialMillis = remember(editingReminder) {
        val now = System.currentTimeMillis()
        when {
            editingReminder != null && editingReminder.scheduledTimeMillis > now + 60_000L ->
                editingReminder.scheduledTimeMillis
            else -> ((now + 60 * 60_000L) / 60_000L) * 60_000L
        }
    }

    var contactName by remember(editingReminder) { mutableStateOf(editingReminder?.contactName ?: "") }
    var phoneNumber by remember(editingReminder) { mutableStateOf(editingReminder?.phoneNumber ?: "") }
    var note by remember(editingReminder) { mutableStateOf(editingReminder?.note ?: "") }
    var repeatRule by remember(editingReminder) { mutableStateOf(editingReminder?.repeatRule ?: RepeatRule.NONE) }
    var scheduledMillis by remember(editingReminder) { mutableStateOf(initialMillis) }
    var selectedQuickHours by remember { mutableStateOf<Int?>(if (editingReminder == null) 1 else null) }
    var hourSlider by remember { mutableFloatStateOf(1f) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showRecentCallsDialog by remember { mutableStateOf(false) }
    var recentCalls by remember { mutableStateOf<List<RecentCallEntry>>(emptyList()) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var timeError by remember { mutableStateOf<String?>(null) }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val contactUri = result.data?.data ?: return@rememberLauncherForActivityResult
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    if (nameIdx >= 0) contactName = cursor.getString(nameIdx).orEmpty()
                    if (numIdx >= 0) {
                        phoneNumber = cursor.getString(numIdx).orEmpty()
                        phoneError = null
                    }
                }
            }
        }
    }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allowed = grants[Manifest.permission.READ_CALL_LOG] == true ||
            CallLogHelper.hasCallLogPermission(context)
        if (allowed) {
            recentCalls = CallLogHelper.getRecentCalls(context)
            showRecentCallsDialog = true
        }
    }

    val applyQuickHours: (Int) -> Unit = { hours ->
        val h = hours.coerceIn(1, 24)
        selectedQuickHours = h
        hourSlider = h.toFloat()
        scheduledMillis = System.currentTimeMillis() + h * 3_600_000L
        timeError = null
    }

    val isPastTime = scheduledMillis <= System.currentTimeMillis() + 5_000L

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
                .imePadding()
        ) {
            Text(
                text = if (editingReminder == null) "Schedule Call Reminder" else "Edit Call Reminder",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pick from Contacts or Phone by Google Recent Calls, then tap 1–24h or pick a date.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Contact + Recent Calls Picker row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_PICK,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                        )
                        contactPickerLauncher.launch(intent)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Contacts", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        if (CallLogHelper.hasCallLogPermission(context)) {
                            recentCalls = CallLogHelper.getRecentCalls(context)
                            showRecentCallsDialog = true
                        } else {
                            callLogPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_CALL_LOG,
                                    Manifest.permission.READ_PHONE_STATE
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recent Calls", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = contactName,
                onValueChange = { contactName = it },
                label = { Text("Contact name") },
                placeholder = { Text("e.g. Mom, Dr. Patel") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = phoneNumber,
                onValueChange = {
                    phoneNumber = it
                    phoneError = null
                },
                label = { Text("Phone number *") },
                placeholder = { Text("+91 98765 43210") },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                isError = phoneError != null,
                supportingText = phoneError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Simple one-tap 1–24 hour selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick remind (1–24 hours)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                selectedQuickHours?.let { h ->
                    Text(
                        text = "+$h ${if (h == 1) "hr" else "hrs"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            CompactHourChipsRow(
                selectedHours = selectedQuickHours,
                onSelectHours = applyQuickHours
            )

            Slider(
                value = hourSlider,
                onValueChange = { applyQuickHours(it.roundToInt()) },
                valueRange = 1f..24f,
                steps = 22,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = TimeFormatter.formatDate(scheduledMillis),
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = TimeFormatter.formatTime(scheduledMillis),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live countdown preview
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isPastTime || timeError != null) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = if (isPastTime || timeError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            timeError != null -> timeError!!
                            isPastTime -> "Selected time is in the past. Please pick a future time."
                            else -> "Alarm rings ${TimeFormatter.formatRelativeCountdown(scheduledMillis).lowercase()} (${TimeFormatter.formatDateTime(scheduledMillis)})"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isPastTime || timeError != null) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Repeat",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RepeatRule.entries.forEach { rule ->
                    FilterChip(
                        selected = repeatRule == rule,
                        onClick = { repeatRule = rule },
                        label = { Text(rule.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Confirm appointment, wish birthday") },
                leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null) },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = {
                        val cleanedPhone = phoneNumber.trim()
                        if (!TimeFormatter.isValidPhoneNumber(cleanedPhone)) {
                            phoneError = "Enter a valid phone number"
                            return@Button
                        }
                        if (scheduledMillis <= System.currentTimeMillis() + 5_000L) {
                            timeError = "Please choose a time in the future."
                            return@Button
                        }
                        val reminder = if (editingReminder != null) {
                            editingReminder.copy(
                                contactName = contactName.trim(),
                                phoneNumber = cleanedPhone,
                                note = note.trim(),
                                scheduledTimeMillis = scheduledMillis,
                                originalTimeMillis = scheduledMillis,
                                repeatRule = repeatRule,
                                status = ReminderStatus.SCHEDULED,
                                snoozeCount = 0
                            )
                        } else {
                            CallReminder(
                                contactName = contactName.trim(),
                                phoneNumber = cleanedPhone,
                                note = note.trim(),
                                scheduledTimeMillis = scheduledMillis,
                                originalTimeMillis = scheduledMillis,
                                repeatRule = repeatRule,
                                status = ReminderStatus.SCHEDULED
                            )
                        }
                        onSave(reminder)
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (editingReminder == null) "Set Call Reminder" else "Save Changes",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showRecentCallsDialog) {
        RecentCallsDialog(
            entries = recentCalls,
            onSelect = { entry ->
                contactName = entry.name
                phoneNumber = entry.phoneNumber
                phoneError = null
                showRecentCallsDialog = false
            },
            onDismiss = { showRecentCallsDialog = false }
        )
    }

    if (showDatePicker) {
        val localCal = remember(scheduledMillis) {
            Calendar.getInstance().apply { timeInMillis = scheduledMillis }
        }
        val todayStartUtc = remember {
            val nowLocal = Calendar.getInstance()
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    nowLocal.get(Calendar.YEAR),
                    nowLocal.get(Calendar.MONTH),
                    nowLocal.get(Calendar.DAY_OF_MONTH)
                )
            }.timeInMillis
        }
        val initialSelectedUtc = remember(scheduledMillis) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    localCal.get(Calendar.YEAR),
                    localCal.get(Calendar.MONTH),
                    localCal.get(Calendar.DAY_OF_MONTH)
                )
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialSelectedUtc,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= todayStartUtc
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedUtc = datePickerState.selectedDateMillis
                        if (selectedUtc != null) {
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtc
                            }
                            val merged = Calendar.getInstance().apply {
                                timeInMillis = scheduledMillis
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            scheduledMillis = merged.timeInMillis
                            selectedQuickHours = null
                            timeError = null
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = remember(scheduledMillis) {
            Calendar.getInstance().apply { timeInMillis = scheduledMillis }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        Dialog(onDismissRequest = { showTimePicker = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Select call time",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    )
                    TimePicker(state = timePickerState)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTimePicker = false }) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                scheduledMillis = TimeFormatter.combineDateAndTime(
                                    dateMillis = scheduledMillis,
                                    hourOfDay = timePickerState.hour,
                                    minute = timePickerState.minute
                                )
                                selectedQuickHours = null
                                timeError = null
                                showTimePicker = false
                            }
                        ) {
                            Text("Set Time")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentCallsDialog(
    entries: List<RecentCallEntry>,
    onSelect: (RecentCallEntry) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Recent Calls",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "From Phone by Google call history",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (entries.isEmpty()) {
                    Text(
                        text = "No recent calls found.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        items(entries) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(entry) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (entry.type) {
                                        RecentCallType.MISSED -> Icons.Rounded.CallMissed
                                        RecentCallType.INCOMING -> Icons.Rounded.CallReceived
                                        RecentCallType.OUTGOING -> Icons.Rounded.CallMade
                                        RecentCallType.OTHER -> Icons.Rounded.Phone
                                    },
                                    contentDescription = null,
                                    tint = when (entry.type) {
                                        RecentCallType.MISSED -> MissedRed
                                        RecentCallType.OUTGOING -> CallGreen
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${entry.phoneNumber} • ${TimeFormatter.formatDateTime(entry.dateMillis)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
