package com.alejandro.appgym.util

import com.alejandro.appgym.data.SetEntry
import com.alejandro.appgym.data.WorkoutSession
import java.time.LocalDate
import java.time.YearMonth

/**
 * Qué se hizo cada día (epochDay): los puntos de la semana en Hoy y los del calendario.
 * Un mismo día puede tener varios, por ejemplo gym por la mañana y estirar por la noche.
 */
data class Marcas(
    /** Con alguna serie hecha: abrir una rutina y no hacerla no cuenta. */
    val gym: Set<Long> = emptySet(),
    /** Con los estiramientos o la banda hechos. */
    val casa: Set<Long> = emptySet(),
    /** Marcados como descanso a propósito. */
    val descanso: Set<Long> = emptySet()
) {
    /** Solo las que caen entre dos fechas, contando las dos. */
    fun entre(desde: LocalDate, hasta: LocalDate): Marcas {
        val dias = desde.toEpochDay()..hasta.toEpochDay()
        return Marcas(
            gym = gym.filter { it in dias }.toSet(),
            casa = casa.filter { it in dias }.toSet(),
            descanso = descanso.filter { it in dias }.toSet()
        )
    }

    companion object {
        fun de(sesiones: List<WorkoutSession>, series: List<SetEntry>, casa: Set<Long>): Marcas {
            val conSeries = series.filter { it.done }.map { it.sessionId }.toSet()
            return Marcas(
                gym = sesiones.filter { it.id in conSeries }.map { it.date }.toSet(),
                casa = casa,
                descanso = sesiones.filter { it.restDay }.map { it.date }.toSet()
            )
        }
    }
}

/** Cuántos de los últimos [n] días están en [dias], contando [hoy]. */
fun hechosEn(dias: Set<Long>, hoy: LocalDate, n: Int): Int {
    val ultimo = hoy.toEpochDay()
    return dias.count { it in (ultimo - n + 1)..ultimo }
}

/** El mes por semanas de lunes a domingo, con null en los huecos del principio y del final. */
fun semanasDe(mes: YearMonth): List<List<LocalDate?>> {
    val huecos = mes.atDay(1).dayOfWeek.value - 1
    val dias = buildList<LocalDate?> {
        repeat(huecos) { add(null) }
        for (d in 1..mes.lengthOfMonth()) add(mes.atDay(d))
        while (size % 7 != 0) add(null)
    }
    return dias.chunked(7)
}
