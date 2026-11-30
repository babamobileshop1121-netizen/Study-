package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.UserStudySettings
import com.example.notifications.InAppNotificationItem
import com.example.ui.theme.LocalFocusColors
import com.example.ui.viewmodel.PendingRecoverySession

@Composable
fun NotificationCenterDialog(
    notifications: List<InAppNotificationItem>,
    settings: UserStudySettings,
    onNavigateRoute: (String) -> Unit,
    onSaveSettings: (UserStudySettings) -> Unit,
    onDismiss: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    var showPrefs by remember { mutableStateOf(false) }

    var notifySessions by remember(settings) { mutableStateOf(settings.notifySessions) }
    var notifyRevisions by remember(settings) { mutableStateOf(settings.notifyRevisions) }
    var notifyExams by remember(settings) { mutableStateOf(settings.notifyExams) }
    var notifyPlanning by remember(settings) { mutableStateOf(settings.notifyDailyPlanning) }
    var quietStart by remember(settings) { mutableStateOf(settings.quietHoursStartHour.toString()) }
    var quietEnd by remember(settings) { mutableStateOf(settings.quietHoursEndHour.toString()) }
    var prefHour by remember(settings) { mutableStateOf(settings.preferredReminderHour.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text("Notification Center")
                }
                TextButton(onClick = { showPrefs = !showPrefs }) {
                    Text(if (showPrefs) "Alerts" else "Settings")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!showPrefs) {
                    if (notifications.isEmpty()) {
                        Text(
                            "All clear! No overdue revisions or pending alerts right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        notifications.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onNavigateRoute(item.targetRoute)
                                        onDismiss()
                                    }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(item.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                        Text(item.priorityLabel, style = MaterialTheme.typography.labelSmall, color = focusColors.gold)
                                    }
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(item.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                } else {
                    NotificationToggleRow("Upcoming Sessions", notifySessions) { notifySessions = it }
                    NotificationToggleRow("Overdue Revisions", notifyRevisions) { notifyRevisions = it }
                    NotificationToggleRow("Exam Countdowns", notifyExams) { notifyExams = it }
                    NotificationToggleRow("Daily Planning Check-in", notifyPlanning) { notifyPlanning = it }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quietStart,
                            onValueChange = { quietStart = it.filter { c -> c.isDigit() } },
                            label = { Text("Quiet From (0-23)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = quietEnd,
                            onValueChange = { quietEnd = it.filter { c -> c.isDigit() } },
                            label = { Text("Quiet Until (0-23)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = prefHour,
                        onValueChange = { prefHour = it.filter { c -> c.isDigit() } },
                        label = { Text("Preferred Daily Hour (0-23)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    notifySessions = notifySessions,
                                    notifyRevisions = notifyRevisions,
                                    notifyExams = notifyExams,
                                    notifyDailyPlanning = notifyPlanning,
                                    quietHoursStartHour = (quietStart.toIntOrNull() ?: 22).coerceIn(0, 23),
                                    quietHoursEndHour = (quietEnd.toIntOrNull() ?: 7).coerceIn(0, 23),
                                    preferredReminderHour = (prefHour.toIntOrNull() ?: 8).coerceIn(0, 23)
                                )
                            )
                            showPrefs = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Notification Preferences") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun NotificationToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun InterruptedSessionRecoveryDialog(
    pending: PendingRecoverySession,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit
) {
    val eval = pending.evaluation
    AlertDialog(
        onDismissRequest = {},
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Interrupted Focus Session")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Your ${eval.plannedDurationMinutes}-minute ${pending.subject} session was interrupted.",
                    style = MaterialTheme.typography.bodyLarge
                )
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Verified active study time: ${eval.activeVerifiedMinutes} min", fontWeight = FontWeight.Bold)
                        Text("Wall clock elapsed: ${eval.wallElapsedMinutes} min", style = MaterialTheme.typography.bodySmall)
                        Text(
                            if (eval.finishedWhileAway) "Target timer ended while away — credit verified minutes cleanly."
                            else "${eval.remainingSeconds / 60} min remaining in your focus shield.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                if (!eval.finishedWhileAway) {
                    Button(
                        onClick = onResume,
                        modifier = Modifier.fillMaxWidth().testTag("recovery_resume_button")
                    ) { Text("Resume Session") }
                }
                OutlinedButton(
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth().testTag("recovery_finish_button")
                ) {
                    Text("Finish & Credit ${maxOf(eval.activeVerifiedMinutes, 1)} Verified Min")
                }
                TextButton(
                    onClick = onDiscard,
                    modifier = Modifier.fillMaxWidth().testTag("recovery_discard_button")
                ) { Text("Discard Session") }
            }
        }
    )
}
