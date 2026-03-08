package cz.cvut.fit.calltracker.core.telecom.notification

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

object FullScreenIntentGate {

    fun canUse(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        return if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true
    }

    fun openSettings(context: Context) {
        if (Build.VERSION.SDK_INT < 34) return
        val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}