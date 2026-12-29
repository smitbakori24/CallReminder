package com.callreminder.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.callreminder.app.alarm.AlarmActionReceiver
import com.callreminder.app.alarm.AlarmNotificationHelper
import com.callreminder.app.alarm.AlarmScheduler
import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.ReminderDatabase
import com.callreminder.app.data.ReminderStatus
import com.callreminder.app.data.RepeatRule
import com.callreminder.app.ui.components.ContactAvatar
import com.callreminder.app.ui.components.QuickHourPicker
import com.callreminder.app.ui.theme.CallGreen
import com.callreminder.app.ui.theme.CallReminderTheme
import com.callreminder.app.util.ContactShareParser
import com.callreminder.app.util.TimeFormatter

class QuickRemindActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val resolved = resolveContactFromIntent(intent)
        val promptNotifId = intent?.getIntExtra(AlarmActionReceiver.EXTRA_PROMPT_NOTIFICATION_ID, -1) ?: -1
        val isMissed = intent?.getBooleanExtra(EXTRA_IS_MISSED, false) ?: false

        if (resolved == null) {
            Toast.makeText(this, "Couldn't find a phone number to remind.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val (contactName, phoneNumber) = resolved
        val tempReminder = CallReminder(
            contactName = contactName,
            phoneNumber = phoneNumber,
            scheduledTimeMillis = System.currentTimeMillis()
        )

        setContent {
            CallReminderTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() }
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ContactAvatar(
                                    initials = tempReminder.initials,
                                    seedKey = tempReminder.displayName + phoneNumber,
                                    size = 46.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isMissed) "Call back missed call" else "Remind to call",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = tempReminder.displayName,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = phoneNumber,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "One-tap reminder (1–24 hours)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            QuickHourPicker(
                                showSliderConfirmButton = true,
                                onSelectHours = { hours ->
                                    if (promptNotifId != -1) {
                                        AlarmNotificationHelper.cancelNotificationById(this@QuickRemindActivity, promptNotifId)
                                    }
                                    val triggerAt = System.currentTimeMillis() + hours * 3_600_000L
                                    val saved = ReminderDatabase.getInstance(this@QuickRemindActivity).insert(
                                        CallReminder(
                                            contactName = contactName,
                                            phoneNumber = phoneNumber,
                                            note = if (isMissed) "Missed call callback (+${hours}h)" else "Call back reminder (+${hours}h)",
                                            scheduledTimeMillis = triggerAt,
                                            originalTimeMillis = triggerAt,
                                            repeatRule = RepeatRule.NONE,
                                            status = ReminderStatus.SCHEDULED
                                        )
                                    )
                                    AlarmScheduler.schedule(this@QuickRemindActivity, saved)
                                    Toast.makeText(
                                        this@QuickRemindActivity,
                                        "Reminder set for ${saved.displayName} at ${TimeFormatter.formatTime(triggerAt)}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    finish()
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (promptNotifId != -1) {
                                            AlarmNotificationHelper.cancelNotificationById(this@QuickRemindActivity, promptNotifId)
                                        }
                                        AlarmActionReceiver.openDialer(this@QuickRemindActivity, phoneNumber)
                                        finish()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CallGreen),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Call Now instead", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveContactFromIntent(intent: Intent?): Pair<String, String>? {
        if (intent == null) return null

        // Direct launch from CallStateReceiver notification
        val explicitPhone = intent.getStringExtra(AlarmActionReceiver.EXTRA_PHONE_NUMBER)
        if (!explicitPhone.isNullOrBlank() && TimeFormatter.isValidPhoneNumber(explicitPhone)) {
            val explicitName = intent.getStringExtra(AlarmActionReceiver.EXTRA_CONTACT_NAME).orEmpty().trim()
            return explicitName to explicitPhone.trim()
        }

        // Share sheet launch from Phone by Google / Google Contacts (text/plain or vCard)
        if (intent.action == Intent.ACTION_SEND) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val parsedText = ContactShareParser.parseSharedText(sharedText)
            if (parsedText != null) {
                return parsedText.name to parsedText.phoneNumber
            }

            @Suppress("DEPRECATION")
            val streamUri: Uri? = intent.getParcelableExtra(Intent.EXTRA_STREAM)
            if (streamUri != null) {
                try {
                    val vcardText = contentResolver.openInputStream(streamUri)?.bufferedReader()?.use { it.readText() }
                    val parsedCard = vcardText?.let { ContactShareParser.parseVCard(it) }
                    if (parsedCard != null) {
                        return parsedCard.name to parsedCard.phoneNumber
                    }
                } catch (_: Exception) {
                }
            }
        }

        return null
    }

    companion object {
        const val EXTRA_IS_MISSED = "extra_is_missed"
    }
}
