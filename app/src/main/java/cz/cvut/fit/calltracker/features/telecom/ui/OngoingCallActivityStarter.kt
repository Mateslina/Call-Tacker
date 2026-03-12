package cz.cvut.fit.calltracker.features.telecom.ui

import android.content.Context
import android.content.Intent

fun OngoingCallActivity.Companion.start(context: Context) {
    val intent = Intent(context, OngoingCallActivity::class.java).apply {
        addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
    }
    context.startActivity(intent)
}