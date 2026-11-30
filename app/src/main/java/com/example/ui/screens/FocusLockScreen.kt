package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserProfile
import com.example.focus.FocusLockService
import com.example.focus.FocusLockStateHolder
import com.example.focus.FocusPermissionHelper
import com.example.focus.InstalledAppInfo
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFocusColors
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun FocusLockScreen(
    currentUserId: String,
    profile: UserProfile,
    blockedPackages: Set<String>,
    onToggleBlockedPackage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusColors = LocalFocusColors.current
    val runtimeState by FocusLockStateHolder.state.collectAsStateWithLifecycle()

    var hasUsageStats by remember { mutableStateOf(FocusPermissionHelper.hasUsageStatsPermission(context)) }
    var hasOverlay by remember { mutableStateOf(FocusPermissionHelper.hasOverlayPermission(context)) }
    var hasNotifications by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifications = granted
    }

    // Re-check special permissions when user returns from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsageStats = FocusPermissionHelper.hasUsageStatsPermission(context)
                hasOverlay = FocusPermissionHelper.hasOverlayPermission(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    hasNotifications = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var durationMinutes by remember { mutableIntStateOf(25) }
    var sliderVal by remember { mutableFloatStateOf(25f) }
    val subjects = remember { listOf("Deep Study", "Physics", "Math", "Chemistry", "Biology", "Coding") }
    var selectedSubject by remember { mutableStateOf("Deep Study") }
    var strictMode by remember { mutableStateOf(profile.hasItem(UserProfile.ITEM_VIP_SHIELD)) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var appSearchQuery by remember { mutableStateOf("") }
    var showEmergencyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        installedApps = FocusPermissionHelper.loadLaunchableApps(context)
    }

    val filteredApps = remember(installedApps, appSearchQuery) {
        if (appSearchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(appSearchQuery, ignoreCase = true) ||
                it.packageName.contains(appSearchQuery, ignoreCase = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (runtimeState.lastCompletedCoins != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = focusColors.success.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .border(1.dp, focusColors.success.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Focus completed! +${runtimeState.lastCompletedCoins} Focus Coins earned.",
                                style = MaterialTheme.typography.titleMedium,
                                color = focusColors.success,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { FocusLockStateHolder.clearLastCompletedBanner() }) {
                                Text("Nice!")
                            }
                        }
                    }
                }
            }

            // Circular Timer Ring Card
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(26.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        val totalSec = if (runtimeState.active) runtimeState.totalSeconds.coerceAtLeast(1L) else (durationMinutes * 60L)
                        val remainingSec = if (runtimeState.active) runtimeState.remainingSeconds else (durationMinutes * 60L)
                        val sweepProgress = (remainingSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)

                        val primaryCol = MaterialTheme.colorScheme.primary
                        val secondaryCol = MaterialTheme.colorScheme.secondary
                        val trackCol = MaterialTheme.colorScheme.surfaceVariant

                        Box(
                            modifier = Modifier.size(216.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokePx = 14.dp.toPx()
                                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                                drawArc(
                                    color = trackCol,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(listOf(primaryCol, secondaryCol, primaryCol)),
                                    startAngle = -90f,
                                    sweepAngle = 360f * sweepProgress,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (runtimeState.active) runtimeState.subject else selectedSubject,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                val mm = remainingSec / 60L
                                val ss = remainingSec % 60L
                                Text(
                                    text = "%02d:%02d".format(mm, ss),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 40.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (runtimeState.active) {
                                        if (runtimeState.strictMode) "VIP Strict Shield Active" else "Focus Shield Active"
                                    } else {
                                        "+${(durationMinutes * 2) + if (strictMode) 15 else 0} Coins reward"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = focusColors.gold
                                )
                            }
                        }

                        if (!runtimeState.active) {
                            // Duration presets
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                listOf(15, 25, 45, 60, 90).forEach { mins ->
                                    FilterChip(
                                        selected = durationMinutes == mins,
                                        onClick = {
                                            durationMinutes = mins
                                            sliderVal = mins.toFloat()
                                        },
                                        label = { Text("${mins}m") }
                                    )
                                }
                            }

                            Slider(
                                value = sliderVal,
                                onValueChange = {
                                    sliderVal = it
                                    durationMinutes = it.roundToInt().coerceIn(5, 120)
                                },
                                valueRange = 5f..120f,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Subject selector
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                subjects.forEach { sub ->
                                    FilterChip(
                                        selected = selectedSubject == sub,
                                        onClick = { selectedSubject = sub },
                                        label = { Text(sub) }
                                    )
                                }
                            }

                            // Strict / VIP Shield toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = if (strictMode) focusColors.gold else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column {
                                        Text(
                                            text = if (profile.hasItem(UserProfile.ITEM_VIP_SHIELD)) {
                                                "VIP Scholar Strict Mode"
                                            } else {
                                                "Strict Lock Mode (+15 bonus)"
                                            },
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            "Requires math challenge for emergency unlock",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = strictMode,
                                    onCheckedChange = { strictMode = it },
                                    modifier = Modifier.testTag("strict_mode_switch")
                                )
                            }

                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifications) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    val intent = FocusLockService.startIntent(
                                        context = context,
                                        durationMinutes = durationMinutes,
                                        subject = selectedSubject,
                                        strictMode = strictMode,
                                        userId = currentUserId,
                                        blockedPackages = blockedPackages
                                    )
                                    ContextCompat.startForegroundService(context, intent)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("start_focus_lock_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Start Focus Lock (${blockedPackages.size} apps blocked)")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { showEmergencyDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("emergency_stop_focus_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Emergency Unlock")
                            }
                        }
                    }
                }
            }

            // Permission Onboarding Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("App Blocker Permissions", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Grant Usage Access and Overlay permission so Focus Lock detects and blocks selected apps while studying.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        PermissionRow(
                            title = "Usage Access (Detect distracting apps)",
                            granted = hasUsageStats,
                            onGrantClick = { FocusPermissionHelper.openUsageStatsSettings(context) }
                        )
                        PermissionRow(
                            title = "Display Over Apps (Focus Shield overlay)",
                            granted = hasOverlay,
                            onGrantClick = { FocusPermissionHelper.openOverlaySettings(context) }
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            PermissionRow(
                                title = "Notifications (Live countdown timer)",
                                granted = hasNotifications,
                                onGrantClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                            )
                        }
                    }
                }
            }

            // Installed App Blocker Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "Select Distracting Apps (${blockedPackages.size} selected)",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    OutlinedTextField(
                        value = appSearchQuery,
                        onValueChange = { appSearchQuery = it },
                        placeholder = { Text("Search installed apps...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (filteredApps.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No matching launchable apps found on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredApps, key = { it.packageName }) { app ->
                    val isBlocked = blockedPackages.contains(app.packageName)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleBlockedPackage(app.packageName) }
                    ) {
                        Row(
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (isBlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else focusColors.borderSubtle,
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val iconBmp = remember(app.packageName) {
                                runCatching { app.icon?.toBitmap(84, 84)?.asImageBitmap() }.getOrNull()
                            }
                            if (iconBmp != null) {
                                Image(
                                    bitmap = iconBmp,
                                    contentDescription = app.label,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Apps, contentDescription = app.label)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isBlocked,
                                onCheckedChange = { onToggleBlockedPackage(app.packageName) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showEmergencyDialog) {
        val a = remember { Random.nextInt(11, 28) }
        val b = remember { Random.nextInt(6, 17) }
        var ans by remember { mutableStateOf("") }
        var wrong by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showEmergencyDialog = false },
            title = { Text(if (runtimeState.strictMode) "Strict Mode Unlock Challenge" else "Stop Focus Lock?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (runtimeState.strictMode) {
                            "Solve $a + $b to unlock early. Session coins will be forfeited."
                        } else {
                            "Stopping early will forfeit Focus Coins for this session."
                        }
                    )
                    if (runtimeState.strictMode) {
                        OutlinedTextField(
                            value = ans,
                            onValueChange = { ans = it; wrong = false },
                            label = { Text("Result") },
                            isError = wrong,
                            singleLine = true
                        )
                        if (wrong) {
                            Text("Incorrect sum — stay locked in!", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!runtimeState.strictMode || ans.trim().toIntOrNull() == a + b) {
                            showEmergencyDialog = false
                            context.startService(FocusLockService.emergencyStopIntent(context))
                        } else {
                            wrong = true
                        }
                    }
                ) {
                    Text("End Session", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyDialog = false }) {
                    Text("Keep Focusing")
                }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onGrantClick: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (granted) focusColors.success else focusColors.gold,
                modifier = Modifier.size(18.dp)
            )
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
        if (!granted) {
            TextButton(onClick = onGrantClick) {
                Text("Enable")
            }
        } else {
            Text("Ready", style = MaterialTheme.typography.labelSmall, color = focusColors.success)
        }
    }
}
