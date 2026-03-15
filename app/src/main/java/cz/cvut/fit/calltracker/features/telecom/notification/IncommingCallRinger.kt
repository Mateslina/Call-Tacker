package cz.cvut.fit.calltracker.features.telecom.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IncomingCallRinger @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private var ringtone: Ringtone? = null
    private var isRinging: Boolean = false
    private var isSilenced: Boolean = false

    fun start() {
        if (isRinging || isSilenced) return

        isRinging = true
        startRingtone()
        startVibration()
    }

    fun silence() {
        if (!isRinging && isSilenced) return

        isSilenced = true
        stopPlaybackOnly()
    }

    fun stop() {
        isRinging = false
        isSilenced = false
        stopPlaybackOnly()
    }

    private fun stopPlaybackOnly() {
        runCatching {
            ringtone?.stop()
        }
        ringtone = null

        vibrator()?.cancel()
        isRinging = false
    }

    private fun startRingtone() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        val newRingtone = RingtoneManager.getRingtone(context, uri) ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            newRingtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            newRingtone.isLooping = true
        }

        ringtone = newRingtone

        runCatching {
            newRingtone.play()
        }
    }

    private fun startVibration() {
        val vibrator = vibrator() ?: return
        if (!vibrator.hasVibrator()) return

        val pattern = longArrayOf(0L, 700L, 900L)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createWaveform(pattern, 1),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, 1)
        }
    }

    private fun vibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}