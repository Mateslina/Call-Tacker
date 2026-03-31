package cz.cvut.fit.calltracker.core.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cz.cvut.fit.calltracker.core.di.BackgroundTrackingEntryPoint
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
