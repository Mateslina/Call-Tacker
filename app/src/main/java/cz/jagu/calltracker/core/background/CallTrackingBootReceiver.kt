package cz.jagu.calltracker.core.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cz.jagu.calltracker.core.di.BackgroundTrackingEntryPoint
import dagger.hilt.android.EntryPointAccessors

class CallTrackingBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action.orEmpty()
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            BackgroundTrackingEntryPoint::class.java
        )
        entryPoint.callTrackingServiceController().startIfEligible()
    }
}