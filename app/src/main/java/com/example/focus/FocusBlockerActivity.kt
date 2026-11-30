package com.example.focus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.ui.theme.FocusStudyTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.random.Random

class FocusBlockerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedPkg = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE) ?: ""
        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(blockedPkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrElse { blockedPkg.ifBlank { "Distracting App" } }

        val fallbackSubject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Deep Study"
        val fallbackStrict = intent.getBooleanExtra(EXTRA_STRICT_MODE, false)

        setContent {
            FocusStudyTheme(darkTheme = true) {
                val runtimeState by FocusLockStateHolder.state.collectAsStateWithLifecycle()
                val remaining = runtimeState.remainingSeconds
                val subject = if (runtimeState.active) runtimeState.subject else fallbackSubject
                val strictMode = if (runtimeState.active) runtimeState.strictMode else fallbackStrict

                FocusBlockerScreen(
                    blockedAppName = appLabel,
                    subject = subject,
                    remainingSeconds = remaining,
                    strictMode = strictMode,
                    onReturnToStudy = {
                        val backIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        startActivity(backIntent)
                        finish()
                    },
                    onEmergencyUnlock = {
                        startService(FocusLockService.emergencyStopIntent(this))
                        finish()
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_REMAINING_SEC = "extra_remaining_sec"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
    }
}

@Composable
private fun FocusBlockerScreen(
    blockedAppName: String,
    subject: String,
    remainingSeconds: Long,
    strictMode: Boolean,
    onReturnToStudy: () -> Unit,
    onEmergencyUnlock: () -> Unit
) {
    var showUnlockDialog by remember { mutableStateOf(false) }
    val numA = remember { Random.nextInt(12, 29) }
    val numB = remember { Random.nextInt(7, 19) }
    var answerInput by remember { mutableStateOf("") }
    var challengeError by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                        )
                    )
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (strictMode) Icons.Default.Lock else Icons.Default.Shield,
                        contentDescription = "Focus shield active",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Text(
                    text = if (strictMode) "VIP Strict Focus Shield" else "Distraction Blocked",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "$blockedAppName is paused while you study $subject.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                        .padding(horizontal = 28.dp, vertical = 18.dp)
                ) {
                    val mm = remainingSeconds / 60L
                    val ss = remainingSeconds % 60L
                    Text(
                        text = "%02d:%02d".format(mm, ss),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onReturnToStudy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("blocker_return_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Back to FocusStudy AI", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { showUnlockDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("blocker_emergency_unlock_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Emergency Unlock")
                }
            }
        }
    }

    if (showUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showUnlockDialog = false },
            title = {
                Text(if (strictMode) "VIP Lock Challenge" else "End Focus Lock Early?")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (strictMode) {
                            "Solve $numA + $numB to confirm emergency unlock. Ending early forfeits session Focus Coins."
                        } else {
                            "Ending Focus Lock early will forfeit the Focus Coins for this session."
                        }
                    )
                    if (strictMode) {
                        OutlinedTextField(
                            value = answerInput,
                            onValueChange = {
                                answerInput = it
                                challengeError = false
                            },
                            label = { Text("Answer") },
                            isError = challengeError,
                            singleLine = true
                        )
                        if (challengeError) {
                            Text(
                                "Incorrect answer — stay focused!",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!strictMode || answerInput.trim().toIntOrNull() == numA + numB) {
                            showUnlockDialog = false
                            onEmergencyUnlock()
                        } else {
                            challengeError = true
                        }
                    }
                ) {
                    Text("Unlock", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnlockDialog = false }) {
                    Text("Keep Studying")
                }
            }
        )
    }
}
