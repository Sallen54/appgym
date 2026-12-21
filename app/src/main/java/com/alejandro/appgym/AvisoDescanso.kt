package com.alejandro.appgym

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * El aviso de fin de descanso, también con la pantalla apagada.
 *
 * La cuenta atrás de la barra de descanso solo sirve con la app delante: con la
 * pantalla apagada el móvil duerme la CPU, y además Android descarta la vibración
 * de una app en segundo plano salvo que sea de alarma, notificación o tono. Así que
 * al empezar el descanso se programa una alarma exacta a la hora de fin. Cuando
 * salta, si la app está a la vista no hace nada (ya vibra la barra) y si no, vibra
 * como alarma, que Android sí deja pasar.
 *
 * No pide nada al usuario: USE_EXACT_ALARM se concede al instalar en Android 13 o
 * más, en Android 12 SCHEDULE_EXACT_ALARM viene concedido, y antes no hace falta.
 */
object AvisoDescanso {

    /** Si la app está a la vista. Lo pone [MainActivity] en onStart y onStop. */
    @Volatile
    var enPantalla: Boolean = false

    /** Dos toques cortos con el móvil en la mano; tres largos para notarlo en el bolsillo. */
    private val CORTA = longArrayOf(0, 180, 120, 180)
    private val LARGA = longArrayOf(0, 350, 150, 350, 150, 350)

    /** Programa el aviso para [finMs] (hora del reloj). Si ya había uno, lo sustituye. */
    fun programar(context: Context, finMs: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, finMs, intento(context))
            } else {
                // Si alguien quitó el permiso en Android 12: llega, aunque algo tarde.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, finMs, intento(context))
            }
        }
    }

    /** Quita el aviso pendiente: se ha saltado el descanso o ya avisó la barra. */
    fun cancelar(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching { am.cancel(intento(context)) }
    }

    private fun intento(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, FinDescansoReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /**
     * @param comoAlarma vibración más larga y con uso de alarma, la única que Android
     *   deja pasar si la app no está delante. Con la app a la vista basta la normal.
     */
    @Suppress("DEPRECATION")
    fun vibrar(context: Context, comoAlarma: Boolean) {
        // Si el móvil no tiene vibración, o no se puede, no pasa nada: queda el aviso visual.
        runCatching {
            val vibrador: Vibrator = (
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            ) ?: return
            val efecto = VibrationEffect.createWaveform(if (comoAlarma) LARGA else CORTA, -1)
            when {
                !comoAlarma -> vibrador.vibrate(efecto)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> vibrador.vibrate(
                    efecto,
                    VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
                )
                else -> vibrador.vibrate(
                    efecto,
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                )
            }
        }
    }
}

/** Salta a la hora de fin del descanso. Solo vibra si la app no está a la vista. */
class FinDescansoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!AvisoDescanso.enPantalla) AvisoDescanso.vibrar(context, comoAlarma = true)
    }
}
