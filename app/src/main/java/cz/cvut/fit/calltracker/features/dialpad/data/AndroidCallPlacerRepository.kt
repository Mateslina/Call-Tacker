package cz.cvut.fit.calltracker.features.dialpad.data

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.annotation.RequiresPermission
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import cz.cvut.fit.calltracker.features.dialpad.domain.CallPlacerRepository

class AndroidCallPlacerRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : CallPlacerRepository {

    @RequiresPermission(Manifest.permission.CALL_PHONE)
    override fun placeCall(number: String) {
        val telecom = context.getSystemService(TelecomManager::class.java)

        val uri = Uri.fromParts("tel", number, null)

        telecom.placeCall(uri, Bundle())
    }
}