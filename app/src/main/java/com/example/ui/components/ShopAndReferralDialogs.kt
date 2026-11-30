package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RewardShopCatalog
import com.example.data.model.UserProfile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFocusColors

@Composable
fun RewardShopDialog(
    profile: UserProfile,
    onPurchaseItem: (String, Long) -> Unit,
    onToggleCyberpunkTheme: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val focusColors = LocalFocusColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Reward Shop")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.MonetizationOn,
                        contentDescription = null,
                        tint = focusColors.gold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "${profile.coins}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = focusColors.gold
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Spend Focus Coins earned from Focus Lock & AI Quizzes to unlock perks:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                RewardShopCatalog.items.forEach { item ->
                    val unlocked = profile.hasItem(item.id)
                    val icon = when (item.id) {
                        UserProfile.ITEM_CYBERPUNK_THEME -> Icons.Default.Palette
                        UserProfile.ITEM_UNLIMITED_SCANNER -> Icons.Default.AutoAwesome
                        else -> Icons.Default.Shield
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (unlocked) focusColors.success.copy(alpha = 0.5f) else focusColors.borderSubtle,
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(icon, contentDescription = item.title, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        item.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (unlocked) {
                                if (item.id == UserProfile.ITEM_CYBERPUNK_THEME) {
                                    val active = profile.activeTheme == UserProfile.THEME_CYBERPUNK_NEON
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Theme Active",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = focusColors.success
                                        )
                                        Switch(
                                            checked = active,
                                            onCheckedChange = onToggleCyberpunkTheme,
                                            modifier = Modifier.testTag("toggle_cyberpunk_switch")
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = focusColors.success,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            "Unlocked & Active",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = focusColors.success
                                        )
                                    }
                                }
                            } else {
                                Button(
                                    onClick = { onPurchaseItem(item.id, item.costCoins) },
                                    enabled = profile.coins >= item.costCoins,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("buy_${item.id}"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Unlock for ${item.costCoins} Coins")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun ReferralDialog(
    profile: UserProfile,
    isGuest: Boolean,
    onClaimCode: (String) -> Unit,
    onSignInClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val focusColors = LocalFocusColors.current
    var inputCode by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = focusColors.gold)
                Text("Refer & Earn 100 Coins")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isGuest) {
                    Text(
                        "Referral codes are protected by Google Sign-In to prevent self-referrals and duplicate claims.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            onDismiss()
                            onSignInClick()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sign in with Google")
                    }
                } else {
                    Text("Your Unique Referral Code", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = profile.referralCode.ifBlank { "Generating..." },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row {
                            IconButtonCopy(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Referral Code", profile.referralCode))
                                    copiedNotice = true
                                }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join me on FocusStudy AI (100% ad-free)! Use my referral code ${profile.referralCode} for 100 bonus Focus Coins."
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Referral Code"))
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share code", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (copiedNotice) {
                        Text("Code copied to clipboard!", style = MaterialTheme.typography.labelSmall, color = focusColors.success)
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Redeem a Friend's Code (One-time)", style = MaterialTheme.typography.labelLarge)

                    if (profile.referralClaimed) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = focusColors.success.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = focusColors.success)
                                Text(
                                    "Referral bonus already claimed for your account.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = focusColors.success
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = inputCode,
                            onValueChange = { inputCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(16) },
                            label = { Text("Enter friend's referral code") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("referral_code_input")
                        )
                        val isSelfCode = inputCode.isNotBlank() && inputCode.equals(profile.referralCode, ignoreCase = true)
                        if (isSelfCode) {
                            Text(
                                "You cannot redeem your own referral code.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = { onClaimCode(inputCode) },
                            enabled = inputCode.length >= 6 && !isSelfCode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("claim_referral_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Claim +100 Focus Coins")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun IconButtonCopy(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) {
        Icon(Icons.Default.ContentCopy, contentDescription = "Copy code", modifier = Modifier.size(16.dp))
    }
}

@Composable
fun AccountSettingsDialog(
    profile: UserProfile,
    isGuest: Boolean,
    darkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleCyberpunkTheme: (Boolean) -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Account & Appearance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isGuest) "Guest Mode (Local Room Cache)" else (profile.email ?: "Signed in with Google"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.DarkMode, contentDescription = null)
                        Text("Dark Slate Mode", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(
                        checked = darkMode,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("dark_mode_switch")
                    )
                }

                if (profile.hasItem(UserProfile.ITEM_CYBERPUNK_THEME)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Cyberpunk Neon", style = MaterialTheme.typography.bodyLarge)
                        }
                        Switch(
                            checked = profile.activeTheme == UserProfile.THEME_CYBERPUNK_NEON,
                            onCheckedChange = onToggleCyberpunkTheme
                        )
                    }
                }

                if (isGuest) {
                    Button(
                        onClick = {
                            onDismiss()
                            onSignInClick()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sign in with Google to Sync")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSignOutClick()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
