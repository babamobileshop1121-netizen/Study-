package com.example.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.local.FocusPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = FocusPreferences(context.applicationContext)
                val persisted = prefs.getFocusLockOnce()
                if (persisted.active && persisted.endTimeMs > System.currentTimeMillis()) {
                    ContextCompat.startForegroundService(
                        context.applicationContext,
                        FocusLockService.restoreIntent(context.applicationContext)
                    )
                }
                // If expired while powered off, keep persisted.active=true so the app shows the Recovery dialog
                // for verified active time without silently discarding effort.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
