package cz.cvut.fit.calltracker.core.calling.util

import android.content.Context
import android.os.Build
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager

object EmergencyNumberUtils {

    fun isEmergencyNumber(
        context: Context,
        rawNumber: String
    ): Boolean {
        val number = sanitize(rawNumber)
        if (number.isBlank()) return false

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val telephonyManager = context.getSystemService(TelephonyManager::class.java)
            telephonyManager?.isEmergencyNumber(number) == true
        } else {
            @Suppress("DEPRECATION")
            PhoneNumberUtils.isEmergencyNumber(number)
        }
    }

    private fun sanitize(value: String): String {
        return value
            .trim()
            .filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
    }
}