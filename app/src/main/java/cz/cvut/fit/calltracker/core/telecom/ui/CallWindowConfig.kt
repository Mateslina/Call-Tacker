package cz.cvut.fit.calltracker.core.telecom.ui

import android.app.Activity
import android.os.Build
import android.view.WindowManager

fun Activity.configureCallWindow() {

    setShowWhenLocked(true)
    setTurnScreenOn(true)

    @Suppress("DEPRECATION")
    window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
    )
}