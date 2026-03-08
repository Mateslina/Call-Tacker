package cz.cvut.fit.calltracker.core.telecom.reciever

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cz.cvut.fit.calltracker.core.telecom.controller.CallController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallActionReceiver : BroadcastReceiver() {

    @Inject lateinit var callController: CallController

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Actions.ANSWER -> callController.answer()
            Actions.DECLINE -> callController.decline()
            Actions.HANGUP -> callController.disconnect()
        }
    }

    object Actions {
        const val ANSWER = "cz.cvut.fit.calltracker.action.ANSWER"
        const val DECLINE = "cz.cvut.fit.calltracker.action.DECLINE"
        const val HANGUP = "cz.cvut.fit.calltracker.action.HANGUP"
    }
}