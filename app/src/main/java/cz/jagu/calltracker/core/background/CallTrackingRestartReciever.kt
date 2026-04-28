package cz.jagu.calltracker.core.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cz.jagu.calltracker.core.di.BackgroundTrackingEntryPoint
import dagger.hilt.android.EntryPointAccessors

class CallTrackingRestartReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            BackgroundTrackingEntryPoint::class.java
        )
        entryPoint.callTrackingServiceController().startIfEligible()
    }
}
