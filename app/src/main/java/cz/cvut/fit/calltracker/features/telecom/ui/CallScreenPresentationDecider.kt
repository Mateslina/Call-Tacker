package cz.cvut.fit.calltracker.features.telecom.ui

import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

object CallScreenPresentationDecider {

    fun shouldShowIncomingFullScreen(context: Context): Boolean {
        if (isDeviceLocked(context)) return true
        return isLauncherVisible(context)
    }

    private fun isDeviceLocked(context: Context): Boolean {
        val keyguardManager = context.getSystemService(KeyguardManager::class.java)
        return keyguardManager?.isKeyguardLocked == true
    }

    private fun isLauncherVisible(context: Context): Boolean {
        val homePackage = resolveDefaultHomePackage(context) ?: return false
        val topPackage = resolveTopPackage(context) ?: return false

        if (topPackage == context.packageName) {
            return false
        }

        return topPackage == homePackage
    }

    private fun resolveDefaultHomePackage(context: Context): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }

        val resolveInfo = context.packageManager.resolveActivity(
            homeIntent,
            PackageManager.MATCH_DEFAULT_ONLY
        ) ?: return null

        return resolveInfo.activityInfo?.packageName
    }

    @Suppress("DEPRECATION")
    private fun resolveTopPackage(context: Context): String? {
        val activityManager = context.getSystemService(ActivityManager::class.java) ?: return null
        val task = activityManager.getRunningTasks(1).firstOrNull() ?: return null
        return task.topActivity?.packageName
    }
}